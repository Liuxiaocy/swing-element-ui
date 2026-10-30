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
 *  三态均有定义：绿（ok:true + exitCode:0）、红（ok:false + 非零 exitCode + failures）、
 *  超时（ok:false + error:TIMEOUT，进程被 destroyForcibly）。 */
public final class UiVerifyTool {
    private static final long TIMEOUT_MS = 120_000L;

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        if (args.length < 1) {
            System.err.println("usage: UiVerifyTool <FQCN> [--java <path>] | --selfcheck");
            System.exit(2);
        }
        String override = flagValue(args, "--java");
        System.out.println(MiniJson.write(verify(args[0], override != null ? override : defaultJava())));
    }

    /** 子进程 JVM 解析——与门禁 tools/run-checks.py 的 find_java 同链复刻：
     *  env JAVA8_HOME → env JAVA8（目录约定）→ Windows 硬编码
     *  {@code C:\Program Files\Java\jdk1.8.0_311} → PATH "java"，逐级探测 bin/java(.exe)。
     *  不走 PATH 优先的原因（run-checks.py:60-64 实证）：PATH java 本机为 JDK26，
     *  AstTable/AstLineChart 等 5 个版本敏感自检在 JDK26 下断言失败——门禁真值是 JDK8，
     *  取 PATH 会输出假红，侵蚀回喂闭环信任。 */
    static String defaultJava() {
        String exe = File.separatorChar == '\\' ? "java.exe" : "java";
        String[] cands = { System.getenv("JAVA8_HOME"), System.getenv("JAVA8") };
        for (String base : cands) {
            if (base == null) continue;
            File j = new File(new File(base), "bin" + File.separator + exe);
            if (j.isFile()) return j.getAbsolutePath();
        }
        if (File.separatorChar == '\\') {   // run-checks.bat 同款硬编码首选路径
            File j = new File("C:\\Program Files\\Java\\jdk1.8.0_311\\bin\\java.exe");
            if (j.isFile()) return j.getAbsolutePath();
        }
        return "java";   // 最后回退：PATH
    }

    /** 兼容口径：verify(fqcn) 用默认 JVM 解析；--java 覆盖走重载。 */
    public static Map<String, Object> verify(String fqcn) {
        return verify(fqcn, defaultJava());
    }

    public static Map<String, Object> verify(String fqcn, String javaCmd) {
        Map<String, Object> r = new LinkedHashMap<String, Object>();
        r.put("fqcn", fqcn);
        r.put("java", javaCmd);
        long t0 = System.currentTimeMillis();
        List<String> failures = new ArrayList<String>();
        Integer exitCode = null;
        String error = null;
        try {
            // 子进程流强制 UTF-8：中文 Windows 下重定向流默认 GBK，父进程按 UTF-8 读会把
            // 断言消息里的中文回喂成乱码（H4 实证）。用 sun.* 形态——JDK8 引入、JEP 400
            //（JDK19+）仍作为 stdout/stderr.encoding 的兼容别名认领，两代子 JVM 通吃
            //（JDK19+ 专用的 -Dstdout.encoding 在 JDK8 是 no-op，GBK 乱码会静默复发）
            ProcessBuilder pb = new ProcessBuilder(javaCmd, "-ea",
                    "-Dsun.stdout.encoding=UTF-8", "-Dsun.stderr.encoding=UTF-8", "-cp", "out", fqcn);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
            String line;
            while ((line = in.readLine()) != null) {
                if (line.contains("Exception") || line.contains("AssertionError")
                        || line.contains("FAILED")) {
                    if (failures.size() < 20) failures.add(line.trim());
                }
            }
            long remaining = TIMEOUT_MS - (System.currentTimeMillis() - t0);
            if (!p.waitFor(Math.max(remaining, 1L), java.util.concurrent.TimeUnit.MILLISECONDS)) {
                p.destroyForcibly();
                error = "TIMEOUT";
            } else {
                exitCode = Integer.valueOf(p.exitValue());
            }
        } catch (Exception e) {
            error = "LAUNCH_FAILED: " + e;
        }
        r.put("ok", Boolean.valueOf(error == null && exitCode != null && exitCode.intValue() == 0));
        if (exitCode != null) r.put("exitCode", exitCode);
        if (error != null) r.put("error", error);
        r.put("failures", failures);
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

    /** 在 args 中取 "--k value" 形态的值（无则 null）。 */
    private static String flagValue(String[] a, String k) {
        for (int i = 0; i < a.length - 1; i++) if (k.equals(a[i])) return a[i + 1];
        return null;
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
        System.out.println("UiVerifyTool selfCheck OK");
    }
}
