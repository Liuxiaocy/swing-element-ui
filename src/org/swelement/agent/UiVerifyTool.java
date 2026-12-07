package org.swelement.agent;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.swelement.framework.util.MiniJson;

/** UiVerifyTool——子进程执行单组件 selfCheck 并返回结构化结果（D3/D10）。
 *  用法（须在仓库根执行，子进程 {@code <java8> -ea -cp out <FQCN>}）：
 *  <pre>java -cp out org.swelement.agent.UiVerifyTool &lt;FQCN&gt; [--java &lt;path&gt;] | --selfcheck</pre>
 *  输出：单行 JSON {ok, fqcn, java, exitCode, durationMs, failures[], hint}——
 *  java 为实际使用的子进程 JVM（来源见 {@link #defaultJava()}）；failures 为子进程输出中含
 *  Exception/AssertionError/FAILED 的行（前 20 条，已 trim，供失败回喂）；hint 为
 *  components.json 里该组件的文档页路径（可选，缺失为 null）。
 *  <p><b>failures 语义（A5 澄清）</b>：疑似失败行、宁滥勿缺——<b>判定以 ok/exitCode 为准</b>，
 *  failures 非空不等于失败（ok:true 时它是输出卫生的观察窗）。组件库纪律（B7/A5 落地）：
 *  被组件隔离吞掉的监听器异常只打不含异常类名的单行标记、构造中断实例经 null 守卫不冒栈——
 *  预期异常因此不再进 failures；自检负向路径请遵守同律（勿 printStackTrace）。
 *  三态均有定义：绿（ok:true + exitCode:0）、红（ok:false + 非零 exitCode + failures）、
 *  超时（ok:false + error:TIMEOUT，进程被 finally destroyForcibly）。
 *  <p>超时可达性（P2-2.1）：stdout 消费在后台守护线程——子进程若悬挂且不关流，
 *  主线程 readLine 会永久阻塞、waitFor(timeout) 永不可达；读流转后台后主线程
 *  waitFor(timeoutMs) 主导超时，finally 无条件 destroyForcibly（对已退出进程为 no-op）。 */
public final class UiVerifyTool {
    private static final long TIMEOUT_MS = 120_000L;

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        if (args.length < 1) {
            System.err.println("usage: UiVerifyTool <FQCN> [--java <path>] | --selfcheck");
            System.exit(2);
        }
        String override;
        try {
            override = flagValue(args, "--java");
        } catch (IllegalArgumentException e) {   // --java 悬挂值（末位无值）→ usage 提示
            System.err.println(e.getMessage());
            System.exit(2);
            return;
        }
        System.out.println(MiniJson.write(verify(args[0], override != null ? override : defaultJava())));
    }

    /** 子进程 JVM 解析——与门禁 tools/run-checks.py 的 find_java 同一条探测链：
     *  env JAVA8_HOME → env JAVA8（目录约定）→ env JAVA_HOME（仅当它是 JDK 8，看 release 文件）
     *  → Windows 下 %ProgramFiles%\Java\jdk1.8* → PATH "java"。
     *  三个环境变量环节只要求 java.exe（本工具不编译）；目录扫描环节同时要求 javac。
     *  不以 PATH 优先：PATH 上的 java 可能是别的 JDK，版本敏感的自检在非 JDK 8 下会断言失败。*/
    static String defaultJava() {
        String exe = File.separatorChar == '\\' ? "java.exe" : "java";
        String[] cands = { System.getenv("JAVA8_HOME"), System.getenv("JAVA8") };
        for (String base : cands) {
            if (base == null) continue;
            File j = new File(new File(base), "bin" + File.separator + exe);
            if (j.isFile()) return j.getAbsolutePath();
        }
        String home = System.getenv("JAVA_HOME");
        if (home != null && isJdk8(new File(home))) {
            File j = new File(new File(home), "bin" + File.separator + exe);
            if (j.isFile()) return j.getAbsolutePath();
        }
        if (File.separatorChar == '\\') {
            for (String env : new String[] {"ProgramFiles", "ProgramFiles(x86)"}) {
                String pf = System.getenv(env);
                if (pf == null) continue;
                File[] dirs = new File(pf, "Java").listFiles();
                if (dirs == null) continue;
                java.util.Arrays.sort(dirs);   // 字典序取第一个（对齐 bat / find_java 的排序遍历）
                for (File d : dirs) {
                    if (d.getName().startsWith("jdk1.8")) {
                        // 对齐 bat/Python：扫描同样要求 javac（只有 JRE 的目录不采纳）
                        File j = new File(d, "bin" + File.separator + exe);
                        File c = new File(d, "bin" + File.separator + "javac.exe");
                        if (j.isFile() && c.isFile()) return j.getAbsolutePath();
                    }
                }
            }
        }
        return "java";   // 最后回退：PATH
    }

    /** 目录是否为 JDK 8：release 文件的 JAVA_VERSION 以 1.8 开头，或目录名以 jdk1.8 开头。 */
    static boolean isJdk8(File home) {
        File release = new File(home, "release");
        if (release.isFile()) {
            try {
                // release 文件是纯 ASCII：显式 ISO_8859_1，不依赖平台默认字符集
                for (String line : java.nio.file.Files.readAllLines(
                        release.toPath(), StandardCharsets.ISO_8859_1)) {
                    if (line.startsWith("JAVA_VERSION=")) {
                        // 守卫：不带引号的 JAVA_VERSION 不采纳（对齐 bat/Python，防 IndexError）
                        String[] parts = line.split("\"");
                        return parts.length > 1 && parts[1].startsWith("1.8");
                    }
                }
            } catch (java.io.IOException e) {
                // 读不到 release 文件：退到目录名判断
            }
        }
        return home.getName().startsWith("jdk1.8");
    }

    /** 兼容口径：verify(fqcn) 用默认 JVM 解析；--java 覆盖走重载。 */
    public static Map<String, Object> verify(String fqcn) {
        return verify(fqcn, defaultJava());
    }

    public static Map<String, Object> verify(String fqcn, String javaCmd) {
        return verify(fqcn, javaCmd, TIMEOUT_MS);
    }

    /** 三参形态：timeoutMs 可注入短超时（selfCheck 的 TIMEOUT 回归用；生产入口恒
     *  {@link #TIMEOUT_MS}）。 */
    static Map<String, Object> verify(String fqcn, String javaCmd, long timeoutMs) {
        Map<String, Object> r = new LinkedHashMap<String, Object>();
        r.put("fqcn", fqcn);
        r.put("java", javaCmd);
        long t0 = System.currentTimeMillis();
        final List<String> failures = new ArrayList<String>();
        Integer exitCode = null;
        String error = null;
        Process p = null;
        try {
            // 子进程流强制 UTF-8：中文 Windows 下重定向流默认 GBK，父进程按 UTF-8 读会把
            // 断言消息里的中文回喂成乱码（H4 实证）。sun.* 形态系 JDK9+ 属性——原注释
            // 「JDK8 引入」有误，A6 实证 1.8.0_311 上 printStackTrace 仍走 GBK（中文异常
            // 消息混进 UTF-8 JSON 产出非法编码行）。补 -Dfile.encoding=UTF-8：JDK8 上
            // 决定 System.err 默认编码（真通吃），JDK18+ 该属性只读、UTF-8 已是缺省（no-op 无害）
            ProcessBuilder pb = new ProcessBuilder(javaCmd, "-ea",
                    "-Dfile.encoding=UTF-8",
                    "-Dsun.stdout.encoding=UTF-8", "-Dsun.stderr.encoding=UTF-8", "-cp", "out", fqcn);
            pb.redirectErrorStream(true);
            p = pb.start();
            // stdout 消费转后台守护线程：主线程 readLine 会被「子进程悬挂且不关流」
            // 卡死（waitFor 永不可达）——线程化后超时判定归还给主线程 waitFor
            final BufferedReader in = new BufferedReader(
                    new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
            Thread reader = new Thread(new Runnable() { public void run() {
                String line;
                try {
                    while ((line = in.readLine()) != null) {
                        if (line.contains("Exception") || line.contains("AssertionError")
                                || line.contains("FAILED")) {
                            synchronized (failures) {
                                if (failures.size() < 20) failures.add(line.trim());
                            }
                        }
                    }
                } catch (java.io.IOException ignore) {
                    // destroyForcibly 关流后 readLine 抛异常：读线程使命已尽，静默退出
                }
            }}, "uiverify-stdout-reader");
            reader.setDaemon(true);
            reader.start();
            if (!p.waitFor(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                error = "TIMEOUT";
            } else {
                reader.join(5_000L);   // 进程已亡，排干残余输出（EOF 很快）再取 exitCode
                exitCode = Integer.valueOf(p.exitValue());
            }
        } catch (Exception e) {
            error = "LAUNCH_FAILED: " + e;
        } finally {
            // 无条件强制回收：超时路径杀悬挂子进程；正常/红路径对已退出进程为 no-op
            if (p != null) p.destroyForcibly();
        }
        r.put("ok", Boolean.valueOf(error == null && exitCode != null && exitCode.intValue() == 0));
        if (exitCode != null) r.put("exitCode", exitCode);
        if (error != null) r.put("error", error);
        // 快照拷贝：TIMEOUT 路径读线程可能尚未退出，直接序列化原 list 有并发修改风险
        synchronized (failures) { r.put("failures", new ArrayList<String>(failures)); }
        r.put("durationMs", Long.valueOf(System.currentTimeMillis() - t0));
        r.put("hint", docHint(fqcn));
        return r;
    }

    /** 从 components.json 找该组件的文档页路径（找不到返回 null，不抛）。 */
    private static String docHint(String fqcn) {
        try {
            Object o = MiniJson.parse(new String(java.nio.file.Files.readAllBytes(
                    new File("docs/generated/components.json").toPath()), StandardCharsets.UTF_8));
            Object comp = ((Map<?, ?>) o).get("components");
            Object e = comp instanceof Map ? ((Map<?, ?>) comp).get(fqcn) : null;
            if (e instanceof Map) {
                Object d = ((Map<?, ?>) e).get("doc");
                return d == null ? null : d.toString();
            }
        } catch (Exception ignore) { /* hint 可选 */ }
        return null;
    }

    /** 在 args 中取 "--k value" 形态的值（无则 null）。悬挂形态（--k 居末位无值）抛
     *  IllegalArgumentException——按无值静默忽略会让调用方悄悄回退默认 JVM，与调用者
     *  显式指定 --java 的意图相悖（P2-2.1）。 */
    private static String flagValue(String[] a, String k) {
        for (int i = 0; i < a.length; i++) {
            if (k.equals(a[i])) {
                if (i + 1 >= a.length)
                    throw new IllegalArgumentException(k
                            + " 须跟一个值（悬挂在末位无值）。usage: UiVerifyTool <FQCN> [--java <path>] | --selfcheck");
                return a[i + 1];
            }
        }
        return null;
    }

    /** 生成悬挂子进程脚本（selfCheck 的 TIMEOUT 回归用，作 --java 目标）：先向 stdout
     *  吐一行（管道有数据、永不关闭）再长眠不退出——正是读流线程化要解的形态
     *  （主线程 readLine 会被此种子进程卡死）。仓库外临时目录，用后即删。 */
    static File hangingChildScript() throws java.io.IOException {
        boolean win = File.separatorChar == '\\';
        File f = File.createTempFile("uiverify-hang", win ? ".bat" : ".sh");
        String content = win
                ? "@echo uiverify-hanging-child\r\n@ping -n 60 127.0.0.1 >nul\r\n"
                : "#!/bin/sh\necho uiverify-hanging-child\nsleep 60\n";
        java.nio.file.Files.write(f.toPath(), content.getBytes(StandardCharsets.UTF_8));
        if (!win) f.setExecutable(true);
        return f;
    }

    static void selfCheck() {
        Map<String, Object> green = verify("org.swelement.ui.AstButton");
        assert Boolean.TRUE.equals(green.get("ok")) : "AstButton selfCheck 应当绿（JDK8 回退链）: " + green;
        assert green.get("java") != null : "结果应回喂实际使用的子进程 JVM: " + green;
        assert green.get("hint") != null : "hint 应解析出文档页: " + green;
        assert green.get("durationMs") instanceof Number : "durationMs 应有值: " + green;
        assert ((List<?>) green.get("failures")).isEmpty() : "绿项不应有 failures: " + green;
        Map<String, Object> red = verify("org.swelement.ui.NoSuchClassForSure");
        assert Boolean.FALSE.equals(red.get("ok")) : "不存在类应当红: " + red;
        assert red.get("exitCode") != null && ((Number) red.get("exitCode")).intValue() != 0
                : "红项应有非零退出码: " + red;
        // failures 结构须存在但允许为空：JDK8 启动器对缺类报「错误: 找不到或无法加载主类」
        //（本地化文案，不含 Exception/AssertionError/FAILED 关键字），结构化信号由
        // ok:false + exitCode 承载；真实断言行的捕获已由绿/红项实证（见报告 H4）
        assert red.get("failures") instanceof List : "failures 字段应存在: " + red;
        Map<String, Object> launchFail = verify("org.swelement.ui.AstButton", "Z:\\definitely\\not\\java.exe");
        assert Boolean.FALSE.equals(launchFail.get("ok"))
                && String.valueOf(launchFail.get("error")).startsWith("LAUNCH_FAILED")
                : "--java 指向不存在的 JVM 应走 LAUNCH_FAILED: " + launchFail;
        // TIMEOUT 路径回归（P2-2.1 核心改动）：悬挂子进程（输出一行后长眠、stdout 不关）
        // + 注入短超时——主线程须在 timeoutMs 附近返回（读流线程化后 waitFor 可达），
        // 结构化 {ok:false, error:TIMEOUT} 且无 exitCode；durationMs 上界断言「主进程
        // 不被 readLine 卡死」（卡死形态下 duration 会是子进程寿命 60s 量级）
        try {
            File script = hangingChildScript();
            try {
                Map<String, Object> tmo = verify("org.swelement.ui.AstButton",
                        script.getAbsolutePath(), 2_500L);
                assert Boolean.FALSE.equals(tmo.get("ok")) && "TIMEOUT".equals(tmo.get("error"))
                        : "悬挂子进程应走 TIMEOUT: " + tmo;
                assert !tmo.containsKey("exitCode") : "TIMEOUT 不应有 exitCode: " + tmo;
                long d = ((Number) tmo.get("durationMs")).longValue();
                assert d >= 2_400L && d < 20_000L
                        : "waitFor(timeoutMs) 须主导超时（可达且不被 readLine 卡死）: durationMs=" + d;
            } finally {
                script.delete();
            }
        } catch (java.io.IOException e) {
            throw new RuntimeException("悬挂子进程脚本生成失败: " + e, e);
        }
        // --java 悬挂值（末位无值）→ 参数错（main 转 stderr usage 提示 + exit 2）
        boolean dangling = false;
        try { flagValue(new String[] { "org.swelement.ui.AstButton", "--java" }, "--java"); }
        catch (IllegalArgumentException e) { dangling = true; }
        assert dangling : "--java 悬挂末位应抛参数错";
        assert flagValue(new String[] { "org.swelement.ui.AstButton", "--java", "C:/j/bin/java.exe" },
                "--java").equals("C:/j/bin/java.exe") : "成对 --java 须正常取值";
        assert flagValue(new String[] { "org.swelement.ui.AstButton" }, "--java") == null
                : "无 --java 应返回 null（走默认 JVM）";
        System.out.println("UiVerifyTool selfCheck OK");
    }
}
