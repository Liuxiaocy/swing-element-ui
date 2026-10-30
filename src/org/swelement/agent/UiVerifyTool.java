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
 *  用法（须在仓库根执行，子进程 {@code java -ea -cp out <FQCN>}）：
 *  <pre>java -cp out org.swelement.agent.UiVerifyTool &lt;FQCN&gt; | --selfcheck</pre>
 *  输出：单行 JSON {ok, fqcn, exitCode, durationMs, failures[], hint}——
 *  failures 为子进程输出中含 Exception/AssertionError/FAILED 的行（前 20 条，已 trim，
 *  供失败回喂）；hint 为 components.json 里该组件的文档页路径（可选，缺失为 null）。
 *  三态均有定义：绿（ok:true + exitCode:0）、红（ok:false + 非零 exitCode + failures）、
 *  超时（ok:false + error:TIMEOUT，进程被 destroyForcibly）。 */
public final class UiVerifyTool {
    private static final long TIMEOUT_MS = 120_000L;

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        if (args.length < 1) {
            System.err.println("usage: UiVerifyTool <FQCN> | --selfcheck");
            System.exit(2);
        }
        System.out.println(MiniJson.write(verify(args[0])));
    }

    public static Map<String, Object> verify(String fqcn) {
        Map<String, Object> r = new LinkedHashMap<String, Object>();
        r.put("fqcn", fqcn);
        long t0 = System.currentTimeMillis();
        List<String> failures = new ArrayList<String>();
        Integer exitCode = null;
        String error = null;
        try {
            // 子进程 stdout/stderr 强制 UTF-8：中文 Windows 下重定向流默认 GBK，
            // 父进程按 UTF-8 读会把断言消息里的中文回喂成乱码（H4 实证）
            ProcessBuilder pb = new ProcessBuilder("java", "-ea",
                    "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8", "-cp", "out", fqcn);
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

    static void selfCheck() {
        Map<String, Object> green = verify("org.swelement.ui.AstButton");
        assert Boolean.TRUE.equals(green.get("ok")) : "AstButton selfCheck 应当绿: " + green;
        assert green.get("hint") != null : "hint 应解析出文档页: " + green;
        assert green.get("durationMs") instanceof Number : "durationMs 应有值: " + green;
        assert ((List<?>) green.get("failures")).isEmpty() : "绿项不应有 failures: " + green;
        Map<String, Object> red = verify("org.swelement.ui.NoSuchClassForSure");
        assert Boolean.FALSE.equals(red.get("ok")) : "不存在类应当红: " + red;
        assert red.get("exitCode") != null && ((Number) red.get("exitCode")).intValue() != 0
                : "红项应有非零退出码: " + red;
        assert !((List<?>) red.get("failures")).isEmpty() : "红项 failures 应捕获异常行: " + red;
        System.out.println("UiVerifyTool selfCheck OK");
    }
}
