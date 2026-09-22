package org.swelement.demo;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 示例代码签名校验（demo 收敛 T3，spec §5.2 防漂移门禁）：
 * 扫描 {@link ComponentShowcase} 注册表全部 {@code codeSample} 片段——
 * <ol>
 *   <li>代码中出现的 {@code Ast\w+} 类型名必须在编译产物（out/）的
 *       {@code org.swelement.ui} 包真实存在（Class.forName）；</li>
 *   <li>代码中 {@code \.(\w+)\(} 形式提及的方法名必须存在于被引用 Ast* 类型的公开方法集
 *       （含继承，忽略 java.lang.Object 继承方法）；接收者类型不做静态绑定，
 *       取全部被引用类型公开方法的并集判定——组件公开方法重命名/删除即红；
 *       嵌套类型引用（如 {@code AstSelect.Option(} / {@code AstDialog.ResultCallback}）按
 *       getDeclaredClasses 判定，不误报。</li>
 * </ol>
 * 行级豁免：行内含 {@code // sample: skip} 的行跳过 1/2（用于片段中组件之外的标准库调用）。
 * <p><b>误报面（已知，按需 skip）</b>：校验为「字面正则 + 并集」而非编译级分析——字符串字面量或
 * 注释内出现的 {@code .xxx(} 形态、以及与 java.lang.Object 方法重名的调用（toString/equals 等，
 * 本就从并集剔除）会被当作方法提及；遇到此类行在行尾加 {@code // sample: skip} 即可豁免。
 * 任一失败列明细并 exit 1；全绿打印 OK。挂载于 build.bat（DocSnippetCheck 之后）。
 *
 * <p>用法：{@code java -cp out org.swelement.demo.SampleCodeCheck}（无需 -ea）。
 
 * 漏报面：方法调用仅校验名称（同名任一重载即过），参数个数/顺序不受检——DIALOG 样本
 * 参数顺序错误曾漏过；构造器表达式先行剥离、完全不受检。升级为 DocSnippetCheck 式
 * 真实编译校验已立跟进项（见 spec/plan 跟进清单）。
*/
public class SampleCodeCheck {

    /** Ast* 类型名字面量。 */
    private static final Pattern TYPE = Pattern.compile("Ast\\w+");

    /** 形如 .method( 的方法提及。 */
    private static final Pattern CALL = Pattern.compile("\\.(\\w+)\\(");

    /** 构造表达式（new FQN(...)）：构造器签名由 ① 类型存在性兜底，不参与 ② 方法并集判定。 */
    private static final Pattern NEW_EXPR = Pattern.compile("\\bnew\\s+[A-Za-z_$][\\w.$]*");

    /** 行级豁免标记。 */
    static final String SKIP_MARK = "// sample: skip";

    /** 组件包（示例代码只用 ui 包公开组件）。 */
    static final String UI_PACKAGE = "org.swelement.ui.";

    private SampleCodeCheck() { }

    public static void main(String[] args) {
        List<String> errors = new ArrayList<String>();
        int samples = 0;
        int skippedLines = 0;
        int typeHits = 0;
        for (ComponentShowcase.Entry e : ComponentShowcase.allEntries()) {
            String code = e.codeSample;
            if (code == null || code.isEmpty()) continue;
            samples++;
            List<String> lines = Arrays.asList(code.split("\n", -1));

            // ---- ① 收集 Ast* 类型名（豁免行除外）并解析公开方法集 ----
            Set<String> typeNames = new LinkedHashSet<String>();
            for (String line : lines) {
                if (line.contains(SKIP_MARK)) { skippedLines++; continue; }
                Matcher m = TYPE.matcher(line);
                while (m.find()) typeNames.add(m.group());
            }
            Set<String> methodUnion = new HashSet<String>();
            Set<String> nestedUnion = new HashSet<String>();
            for (String tn : typeNames) {
                Class<?> c;
                try {
                    c = Class.forName(UI_PACKAGE + tn);
                } catch (Throwable ex) {
                    errors.add("[" + e.name + "] 类型不存在: org.swelement.ui." + tn
                            + "（示例代码引用了不存在的组件类）");
                    continue;
                }
                typeHits++;
                Set<String> names = new HashSet<String>();
                for (Method m : c.getMethods()) names.add(m.getName());
                for (Method om : Object.class.getMethods()) names.remove(om.getName());
                methodUnion.addAll(names);
                for (Class<?> nested : c.getDeclaredClasses()) {
                    String simple = nested.getName();
                    simple = simple.substring(simple.lastIndexOf('.') + 1);
                    int dollar = simple.indexOf('$');
                    if (dollar >= 0) simple = simple.substring(dollar + 1);
                    nestedUnion.add(simple);
                }
            }

            // ---- ② 方法提及必须落在公开方法/嵌套类型并集内（构造表达式先剔除，
            //      避免 new java.awt.event.ActionListener( 之类误报为 .ActionListener( 调用）----
            for (String line : lines) {
                if (line.contains(SKIP_MARK)) continue;
                Matcher m = CALL.matcher(NEW_EXPR.matcher(line).replaceAll(""));
                while (m.find()) {
                    String name = m.group(1);
                    if (methodUnion.contains(name) || nestedUnion.contains(name)) continue;
                    errors.add("[" + e.name + "] 方法 ." + name + "( 不在任何被引用 Ast* 类型"
                            + "（" + typeNames + "）的公开方法/嵌套类型中——示例代码与组件 API 漂移");
                }
            }
        }

        if (!errors.isEmpty()) {
            System.err.println("SampleCodeCheck FAILED — " + errors.size() + " 处漂移：");
            for (String err : errors) System.err.println("  " + err);
            System.exit(1);
        }
        System.out.println("SampleCodeCheck OK — " + samples + " 个示例片段、"
                + typeHits + " 个 Ast* 类型签名校验通过（豁免行 " + skippedLines + "）");
    }
}
