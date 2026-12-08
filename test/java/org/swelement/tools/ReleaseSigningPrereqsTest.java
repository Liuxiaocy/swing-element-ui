package org.swelement.tools;

import org.junit.Assert;
import org.junit.Assume;
import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * 发布脚本的签名前置条件（2026-12-08）。黑盒检查 {@code tools/make-central-bundle.py} 与
 * {@code tools/release.py}：用临时的 gpg 桩和干净的环境变量驱动脚本，不接触机器上真实的钥匙串
 * （列出私钥会拉起 gpg-agent 和 keyboxd 守护进程）。
 * <p>
 * 背景：1.16.0 发布时签名失败。脚本只在 PATH 里找 gpg，而开发机上唯一的 gpg 是 Git for Windows
 * 自带的（git 安装目录下的 usr/bin），写进系统 PATH 的只有 Git 的 cmd 目录——Git Bash 里能用，
 * PowerShell 和 cmd 里找不到。并且签名的前置条件排在清空 {@code dist/}、编译打包之后才检查。
 * <p>
 * 不开窗口。子进程用解释器的绝对路径启动，环境只保留脚本运行必需的变量。PATH 里除了桩目录不放别的
 * 目录：Linux 的 CI runner 自带 gpg，系统目录一进 PATH，用例就会去查真实的钥匙串。
 */
public class ReleaseSigningPrereqsTest {

    /** 桩 gpg 对 {@code --list-secret-keys --keyid-format short} 的回答，照 GnuPG 2.4 的输出格式。 */
    private static final String STUB_KEY = "1A2B3C4D";
    private static final String SECRET_KEY_LINE = "sec   rsa3072/" + STUB_KEY + " 2026-10-28 [SC]";
    private static final String BUNDLE_SCRIPT = "tools/make-central-bundle.py";
    private static final String CHECK_FLAG = "--check-signing";
    private static final String NOT_FOUND = "gpg not found";
    private static final String PREREQUISITES_MISSING = "signing prerequisites missing";
    private static final String PASSPHRASE_ENV = "CENTRAL_GPG_PASSPHRASE";
    private static final boolean WINDOWS = System.getProperty("os.name", "").startsWith("Windows");

    /** PATH 上 Python 解释器的绝对路径：先 python，再 python3（macOS runner 只有后者）。 */
    private static volatile String python;

    // ==================== 找 gpg ====================

    /** 基准：gpg 在 PATH 上、有私钥、有口令——检查通过并报出密钥。 */
    @Test
    public void gpgOnPathPassesAndReportsKey() throws Exception {
        String py = requirePython();
        Path tmp = tempDir();
        try {
            Path bin = tmp.resolve("bin");
            gpgStub(bin, SECRET_KEY_LINE);
            Run r = checkSigning(py, tmp, withPassphrase(environment(bin)));
            Assert.assertEquals(r.output, 0, r.exit);
            Assert.assertTrue(r.output, r.output.contains(STUB_KEY));
        } finally {
            deleteRecursively(tmp);
        }
    }

    /** 1.16.0 发布时的故障：PATH 上没有 gpg（PowerShell 和 cmd 的常态），但 git 在 PATH 上——
     *  Git for Windows 自带的 gpg 在 git 安装目录的 usr/bin 下，应当被找到。 */
    @Test
    public void gpgBundledWithGitIsFoundWhenNotOnPath() throws Exception {
        String py = requirePython();
        Path tmp = tempDir();
        try {
            assertGpgNextToGitIsFound(py, tmp, tmp.resolve("Git").resolve("cmd"));
        } finally {
            deleteRecursively(tmp);
        }
    }

    /** git 装在 mingw64/bin 下时，离自带的 gpg 隔了三层——向上找的层数不能少。 */
    @Test
    public void gpgBundledWithGitIsFoundFromDeeperInstallLayout() throws Exception {
        String py = requirePython();
        Path tmp = tempDir();
        try {
            assertGpgNextToGitIsFound(py, tmp, tmp.resolve("Git").resolve("mingw64").resolve("bin"));
        } finally {
            deleteRecursively(tmp);
        }
    }

    /** 环境变量 GPG 指定 gpg 的位置：gpg 不在 PATH 上、也不是随 git 安装的时候用它。 */
    @Test
    public void gpgFromEnvironmentVariableIsUsed() throws Exception {
        String py = requirePython();
        Path tmp = tempDir();
        try {
            Path gpg = gpgStub(tmp.resolve("elsewhere"), SECRET_KEY_LINE);
            Map<String, String> env = withPassphrase(environment(tmp.resolve("empty")));
            env.put("GPG", gpg.toString());
            Run r = checkSigning(py, tmp, env);
            Assert.assertEquals(r.output, 0, r.exit);
            Assert.assertTrue(r.output, r.output.contains(STUB_KEY));
        } finally {
            deleteRecursively(tmp);
        }
    }

    /** 环境变量 GPG 指向不带扩展名的路径（Windows 上实际的文件是 gpg.exe）：按可执行文件的规则解析到它。 */
    @Test
    public void gpgEnvironmentVariableWithoutExtensionIsResolved() throws Exception {
        String py = requirePython();
        Path tmp = tempDir();
        try {
            gpgStub(tmp.resolve("elsewhere"), SECRET_KEY_LINE);
            Map<String, String> env = withPassphrase(environment(tmp.resolve("empty")));
            env.put("GPG", tmp.resolve("elsewhere").resolve("gpg").toString());
            Run r = checkSigning(py, tmp, env);
            Assert.assertEquals(r.output, 0, r.exit);
            Assert.assertTrue(r.output, r.output.contains(STUB_KEY));
        } finally {
            deleteRecursively(tmp);
        }
    }

    // ==================== 前置条件缺项 ====================

    /** 哪里都没有 gpg：退出码 2，错误信息点明可以用环境变量 GPG 指定位置。 */
    @Test
    public void missingGpgFailsWithExitCode2AndNamesTheOverride() throws Exception {
        String py = requirePython();
        Path tmp = tempDir();
        try {
            Run r = checkSigning(py, tmp, withPassphrase(environment(tmp.resolve("empty"))));
            Assert.assertEquals(r.output, 2, r.exit);
            Assert.assertTrue(r.output, r.output.contains(NOT_FOUND));
            Assert.assertTrue(r.output, r.output.contains("GPG"));
        } finally {
            deleteRecursively(tmp);
        }
    }

    /** gpg 在，但钥匙串里没有私钥：退出码 2，错误信息指向私钥。 */
    @Test
    public void gpgWithoutSecretKeyFailsWithExitCode2() throws Exception {
        String py = requirePython();
        Path tmp = tempDir();
        try {
            Path bin = tmp.resolve("bin");
            gpgStub(bin, null);
            Run r = checkSigning(py, tmp, withPassphrase(environment(bin)));
            Assert.assertEquals(r.output, 2, r.exit);
            Assert.assertTrue(r.output, r.output.contains("no secret key"));
        } finally {
            deleteRecursively(tmp);
        }
    }

    /** gpg 和私钥都在，但没设口令：退出码 2，不落入交互式的 pinentry。 */
    @Test
    public void missingPassphraseFailsWithExitCode2() throws Exception {
        String py = requirePython();
        Path tmp = tempDir();
        try {
            Path bin = tmp.resolve("bin");
            gpgStub(bin, SECRET_KEY_LINE);
            Run r = checkSigning(py, tmp, environment(bin));
            Assert.assertEquals(r.output, 2, r.exit);
            Assert.assertTrue(r.output, r.output.contains(PASSPHRASE_ENV));
        } finally {
            deleteRecursively(tmp);
        }
    }

    /** 环境变量 GPG 指向的文件不存在：退出码 2 并说明是这一项不对，不是一段 traceback。 */
    @Test
    public void gpgEnvironmentVariablePointingNowhereFailsWithExitCode2() throws Exception {
        String py = requirePython();
        Path tmp = tempDir();
        try {
            Map<String, String> env = withPassphrase(environment(tmp.resolve("empty")));
            env.put("GPG", tmp.resolve("no such gpg").toString());
            Run r = checkSigning(py, tmp, env);
            Assert.assertEquals(r.output, 2, r.exit);
            Assert.assertTrue(r.output, r.output.contains("GPG"));
            Assert.assertFalse(r.output, r.output.contains("Traceback"));
        } finally {
            deleteRecursively(tmp);
        }
    }

    /** 环境变量 GPG 指向的文件在、但跑不起来（没有执行位，或者根本不是可执行文件）：退出码 2，不是一段 traceback。 */
    @Test
    public void gpgEnvironmentVariablePointingAtUnrunnableFileFailsWithExitCode2() throws Exception {
        String py = requirePython();
        Path tmp = tempDir();
        try {
            // 一段普通文字冒充 gpg：Windows 上不是合法的可执行文件，类 Unix 平台上没有执行位
            Path gpg = tmp.resolve(WINDOWS ? "gpg.exe" : "gpg");
            Files.write(gpg, "this is not a program".getBytes(StandardCharsets.US_ASCII));
            Map<String, String> env = withPassphrase(environment(tmp.resolve("empty")));
            env.put("GPG", gpg.toString());
            Run r = checkSigning(py, tmp, env);
            Assert.assertEquals(r.output, 2, r.exit);
            Assert.assertFalse(r.output, r.output.contains("Traceback"));
        } finally {
            deleteRecursively(tmp);
        }
    }

    // ==================== release.py ====================

    /** release.py build：签名条件不满足时，在清空 dist/ 和编译之前就拒绝。 */
    @Test
    public void buildRefusesBeforeTouchingDistWhenGpgMissing() throws Exception {
        String py = requirePython();
        Path tmp = tempDir();
        try {
            Path repo = fakeRepo(tmp);
            Run r = run(Arrays.asList(py, "tools/release.py", "build"),
                    withPassphrase(environment(tmp.resolve("empty"))), repo.toFile());
            Assert.assertEquals(r.output, 2, r.exit);
            Assert.assertTrue(r.output, r.output.contains(NOT_FOUND));
            // package() 一进去就会建 out/ 目录去编译 VersionCheck——它没被建出来，才算真的没开工
            Assert.assertFalse("构建已经开工：package() 建了 out/ 目录", Files.exists(repo.resolve("out")));
        } finally {
            deleteRecursively(tmp);
        }
    }

    /** --skip-sign 是本地的结构演练：没有 gpg 也不能因为 gpg 被拒。 */
    @Test
    public void skipSignBuildIsNotBlockedByMissingGpg() throws Exception {
        String py = requirePython();
        Path tmp = tempDir();
        try {
            Path repo = fakeRepo(tmp);
            // 假仓库里没有源码和 JDK，build 会因为别的原因失败——这里只看它不是被 gpg 拦下的
            Run r = run(Arrays.asList(py, "tools/release.py", "build", "--skip-sign"),
                    environment(tmp.resolve("empty")), repo.toFile());
            Assert.assertFalse(r.output, r.output.contains(NOT_FOUND));
            Assert.assertNotEquals(r.output, 2, r.exit);
        } finally {
            deleteRecursively(tmp);
        }
    }

    /** 预检脚本自己崩了（不是前置条件缺失）：build 报“预检失败”并以退出码 1 结束，
     *  不冒充“前置条件缺失”的退出码 2。 */
    @Test
    public void buildReportsCrashingPreflightAsFailure() throws Exception {
        String py = requirePython();
        Path tmp = tempDir();
        try {
            Path repo = fakeRepo(tmp);
            // run-checks.py 是预检脚本启动时就要加载的：让它有语法错误，预检脚本一启动就崩
            Files.write(repo.resolve("tools").resolve("run-checks.py"),
                    "this is not python (\n".getBytes(StandardCharsets.US_ASCII));
            Run r = run(Arrays.asList(py, "tools/release.py", "build"),
                    withPassphrase(environment(tmp.resolve("empty"))), repo.toFile());
            Assert.assertEquals(r.output, 1, r.exit);
            Assert.assertFalse(r.output, r.output.contains(PREREQUISITES_MISSING));
        } finally {
            deleteRecursively(tmp);
        }
    }

    /** python tools/release.py <版本号>：签名条件不满足时不该先把版本号改掉——以退出码 2 退出，三个文件原样。 */
    @Test
    public void versionCommandLeavesVersionFilesUntouchedWhenGpgMissing() throws Exception {
        String py = requirePython();
        Path tmp = tempDir();
        try {
            Path repo = fakeRepo(tmp);
            // bump 先查工作树是否干净；假仓库不是 git 仓库，放一个什么都不输出的 git 桩让它过这一步
            gitStub(tmp.resolve("gitdir"));
            Map<String, byte[]> before = new HashMap<>();
            for (String name : new String[] {"pom.xml", "README.md", "CHANGELOG.md"}) {
                before.put(name, Files.readAllBytes(repo.resolve(name)));
            }
            Run r = run(Arrays.asList(py, "tools/release.py", "9.9.9"),
                    withPassphrase(environment(tmp.resolve("gitdir"))), repo.toFile());
            Assert.assertEquals(r.output, 2, r.exit);
            for (Map.Entry<String, byte[]> entry : before.entrySet()) {
                Assert.assertArrayEquals(entry.getKey() + " 不该被改动",
                        entry.getValue(), Files.readAllBytes(repo.resolve(entry.getKey())));
            }
        } finally {
            deleteRecursively(tmp);
        }
    }

    // ==================== 辅助 ====================

    private static String requirePython() throws IOException, InterruptedException {
        if (python == null) {
            for (String candidate : new String[] {"python", "python3"}) {
                // 取解释器的绝对路径：之后子进程都靠它启动，PATH 里就不必再放任何系统目录
                Run probe = run(Arrays.asList(candidate, "-c", "import sys; print(sys.executable)"),
                        System.getenv(), null);
                if (probe.exit == 0 && !probe.output.trim().isEmpty()) {
                    python = probe.output.trim();
                    break;
                }
            }
        }
        Assume.assumeTrue("PATH 上没有 Python，发布脚本无法运行，用例跳过", python != null);
        return python;
    }

    /** git 在 gitDir 下、自带的 gpg 在 <tmp>/Git/usr/bin 下：预检应当找到它并报出密钥。 */
    private static void assertGpgNextToGitIsFound(String py, Path tmp, Path gitDir) throws Exception {
        gitStub(gitDir);
        gpgStub(tmp.resolve("Git").resolve("usr").resolve("bin"), SECRET_KEY_LINE);
        Run r = checkSigning(py, tmp, withPassphrase(environment(gitDir)));
        Assert.assertEquals(r.output, 0, r.exit);
        Assert.assertTrue(r.output, r.output.contains(STUB_KEY));
    }

    /** 跑 make-central-bundle.py 的签名前置条件检查。 */
    private static Run checkSigning(String py, Path tmp, Map<String, String> env)
            throws IOException, InterruptedException {
        return run(Arrays.asList(py, repoRoot().resolve(BUNDLE_SCRIPT).toString(), CHECK_FLAG), env, tmp.toFile());
    }

    private static Run run(List<String> command, Map<String, String> env, File cwd)
            throws IOException, InterruptedException {
        ProcessBuilder pb = new ProcessBuilder(command).redirectErrorStream(true);
        pb.environment().clear();
        pb.environment().putAll(env);
        if (cwd != null) {
            pb.directory(cwd);
        }
        Process p = pb.start();
        // 输出放到另一个线程里读：在当前线程读到文件结束再计时的话，子进程不关管道时超时保护永远走不到
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        Thread reader = new Thread(() -> copy(p.getInputStream(), buf));
        reader.setDaemon(true);
        reader.start();
        if (!p.waitFor(120, TimeUnit.SECONDS)) {
            p.destroyForcibly();
            Assert.fail("子进程超时：" + command);
        }
        reader.join(TimeUnit.SECONDS.toMillis(10));
        return new Run(p.exitValue(), new String(buf.toByteArray(), StandardCharsets.UTF_8));
    }

    private static void copy(InputStream in, ByteArrayOutputStream buf) {
        try (InputStream stream = in) {
            byte[] chunk = new byte[8192];
            int n;
            while ((n = stream.read(chunk)) > 0) {
                buf.write(chunk, 0, n);
            }
        } catch (IOException ignored) {
            // 子进程被强制结束时管道会断：已经读到的内容照常返回
        }
    }

    /** 子进程的环境：PATH 只含给定的目录（Windows 另加 System32，批处理桩要经 cmd.exe 运行），
     *  其余按平台给最小集合。 */
    private static Map<String, String> environment(Path... pathDirs) {
        List<String> path = new ArrayList<>();
        for (Path dir : pathDirs) {
            path.add(dir.toString());
        }
        Map<String, String> env = new HashMap<>();
        if (WINDOWS) {
            String windows = windowsDir();
            path.add(windows + File.separator + "System32");
            env.put("SystemRoot", windows);
            env.put("ComSpec", windows + File.separator + "System32" + File.separator + "cmd.exe");
            env.put("PATHEXT", ".COM;.EXE;.BAT;.CMD");
            env.put("TEMP", System.getProperty("java.io.tmpdir"));
            env.put("TMP", System.getProperty("java.io.tmpdir"));
        }
        env.put("PATH", String.join(File.pathSeparator, path));
        return env;
    }

    private static String windowsDir() {
        String root = System.getenv("SystemRoot");
        return root != null ? root : "C:\\Windows";
    }

    private static Map<String, String> withPassphrase(Map<String, String> env) {
        Map<String, String> copy = new HashMap<>(env);
        copy.put(PASSPHRASE_ENV, "stub-passphrase");
        return copy;
    }

    /** gpg 桩：被问私钥时回答一行 sec；传 null 表示钥匙串里没有私钥。Windows 上是批处理，其余平台是 shell 脚本。 */
    private static Path gpgStub(Path dir, String secretKeyLine) throws IOException {
        String body = WINDOWS
                ? "@echo off\r\n"
                        + (secretKeyLine == null ? "rem no secret key\r\n" : "echo " + secretKeyLine + "\r\n")
                        + "exit /b 0\r\n"
                : "#!/bin/sh\n" + (secretKeyLine == null ? "" : "echo '" + secretKeyLine + "'\n");
        return executable(dir.resolve(WINDOWS ? "gpg.bat" : "gpg"), body);
    }

    /** git 桩：什么都不输出、退出码 0。找 gpg 时只需要它被找到；bump 查工作树时会真的运行它。 */
    private static Path gitStub(Path dir) throws IOException {
        return executable(dir.resolve(WINDOWS ? "git.bat" : "git"),
                WINDOWS ? "@echo off\r\nexit /b 0\r\n" : "#!/bin/sh\n");
    }

    private static Path executable(Path file, String body) throws IOException {
        Files.createDirectories(file.getParent());
        Files.write(file, body.getBytes(StandardCharsets.US_ASCII));
        if (!WINDOWS && !file.toFile().setExecutable(true)) {
            throw new IOException("cannot mark executable: " + file);
        }
        return file;
    }

    /** 假仓库：release.py 和它加载的两个脚本、最小的 pom，以及 bump 要改的 README 和 CHANGELOG 片段。 */
    private static Path fakeRepo(Path tmp) throws IOException {
        Path repo = Files.createDirectories(tmp.resolve("repo"));
        Path tools = Files.createDirectories(repo.resolve("tools"));
        for (String name : new String[] {"release.py", "make-central-bundle.py", "run-checks.py"}) {
            Files.copy(repoRoot().resolve("tools").resolve(name), tools.resolve(name));
        }
        Files.write(repo.resolve("pom.xml"), ("<project>\n"
                + "    <groupId>io.github.liuxiaocy</groupId>\n"
                + "    <artifactId>swing-element-ui</artifactId>\n"
                + "    <version>1.16.0</version>\n"
                + "    <tag>v1.16.0</tag>\n"
                + "</project>\n").getBytes(StandardCharsets.US_ASCII));
        Files.write(repo.resolve("README.md"), "    <version>1.16.0</version>\n"
                .getBytes(StandardCharsets.US_ASCII));
        Files.write(repo.resolve("CHANGELOG.md"), "## [未发布]\n".getBytes(StandardCharsets.US_ASCII));
        return repo;
    }

    /** 仓库根：从当前目录向上找 tools/make-central-bundle.py。 */
    private static Path repoRoot() {
        Path dir = Paths.get("").toAbsolutePath();
        while (dir != null && !Files.isRegularFile(dir.resolve(BUNDLE_SCRIPT))) {
            dir = dir.getParent();
        }
        if (dir == null) {
            throw new IllegalStateException("找不到 " + BUNDLE_SCRIPT + "，要在仓库内运行");
        }
        return dir;
    }

    private static Path tempDir() throws IOException {
        return Files.createTempDirectory("release-signing-");
    }

    /** 删除临时目录；个别文件被占用时忽略——临时目录留在磁盘上不该让用例失败。 */
    private static void deleteRecursively(Path dir) throws IOException {
        try (Stream<Path> walk = Files.walk(dir)) {
            for (Path p : (Iterable<Path>) walk.sorted(java.util.Comparator.reverseOrder())::iterator) {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                    // 见方法注释
                }
            }
        }
    }

    private static final class Run {
        final int exit;
        final String output;

        Run(int exit, String output) {
            this.exit = exit;
            this.output = output;
        }
    }
}
