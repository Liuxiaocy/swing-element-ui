# i18n 资源包缓存键垫片 实施计划

> **Goal**：`AstMessages` 经私有垫片类加载器取资源包，把 `ResourceBundle` 缓存键与应用的隔开，
> 收口决策日志其六记录的「默认 `Control` 先加载、库里取值变乱码」的 JDK 8 隐患。
>
> **Spec**：`docs/superpowers/specs/2026-12-08-i18n-cache-shim-design.md`。

## 任务 1：测试先行（红）

`AstMessagesTest` 末尾加一个用例（不改既有用例）：

```java
    /**
     * 缓存键串味的防御（决策日志其六）：应用若抢在库之前用默认 Control 读过同一资源包，
     * JDK 8 上那份按 ISO-8859-1 解码的基础包进了缓存；ResourceBundle 的缓存键只含
     * （包名、语言、类加载器）不含 Control，库随后的 UTF-8 Control 查找会命中它，中文变乱码。
     * 修复后库经私有垫片加载器取包（键按加载器隔离），不再串味。JDK 9 起默认编码就是 UTF-8
     * （JEP 226），本用例在那些版本上无论修不修都绿——红只出现在 JDK 8 上。
     */
    @Test
    public void aDefaultControlLoadBeforehandDoesNotPoisonTheLookups() {
        java.util.ResourceBundle.getBundle(AstMessages.BUNDLE_BASE, Locale.ROOT);   // 默认 Control：JDK 8 上 ISO-8859-1
        Locale original = AstMessages.getLocale();
        try {
            AstMessages.setLocale(Locale.JAPANESE);   // 无 ja 包：父链落基础包，走一次新加载
            assertEquals("先被默认 Control 读过的资源包，库里取到的仍是 UTF-8 的中文",
                    "信息", AstMessages.get("common.title.info"));
        } finally {
            AstMessages.setLocale(original);
        }
    }
```

**偏差（执行中）**：上式写错了——基础包的缓存槽（包名 + ROOT + 加载器）全语言共享、先到先得，
套件里其他用例会先把干净的装进同一个槽，同 JVM 的污染调用命中已有条目、等于没污染，用例空过
（`OK (7 tests)`）。改成独立 JVM 的探针：`test/java/org/swelement/framework/util/CachePoisonProbe.java`
（先默认 `Control` 读基础包再让 AstMessages 走回落，打印 `RESULT=CLEAN/POISONED`，纯 ASCII），
用例起子进程断言 `CLEAN`（AstLogTest 的探针同款）。跑
`python tmp-scratch/run-test-multi.py "<工作树>" org.swelement.framework.util.AstMessagesTest <输出>
test/.../AstMessagesTest.java test/.../CachePoisonProbe.java`，期望恰好这一条失败、stdout 是
`RESULT=POISONED`——JDK 8 上实测如此。

## 任务 2：垫片（绿）

`src/org/swelement/framework/util/AstMessages.java:38` 一行 + javadoc：

```java
    /**
     * 取包用的类加载器。默认是一个私有垫片（父委托到真实加载器）：……（完整 javadoc 见源码，含
     * SecurityManager 降级与 getResourceAsStream 委托的说明）。
     * 包私有：检查换一个找不到资源的加载器，演练「资源包缺失」。
     */
    static volatile ClassLoader loader = defaultLoader();

    /** 垫片工厂：静态初始化期调用；SecurityManager 拦「createClassLoader」权限时降级为真实加载器。 */
    private static ClassLoader defaultLoader() {
        final ClassLoader real = AstMessages.class.getClassLoader();
        try {
            return new ClassLoader(real) {
                @Override
                public java.io.InputStream getResourceAsStream(String name) {
                    return real.getResourceAsStream(name);   // 与改造前「直接用真实加载器读流」等价
                }
            };
        } catch (SecurityException e) {
            LOG.warn("无法创建垫片类加载器（SecurityManager），资源包缓存键与应用共享，"
                    + "默认 Control 先读可能串味: " + e);
            return real;
        }
    }
```

编译后任务 1 的用例转绿；`AstMessagesTest` 整类在 8u311、8u514、JDK 26 各跑一遍绿；`AstMessages`
自检退出码 0。

## 任务 3：文档、审查、门禁、提交

1. 决策日志：其六条目末尾补一段评估结论（已修，指向设计文档）。
2. `CHANGELOG.md` `[未发布]` 加一条 `fix(framework)`（防御性修复，非行为变更）。
3. 两路只读审查（正确性 / 质量与规范）。
4. 全量门禁、`eol-check.py`、一次提交 `fix(framework): i18n 资源包经私有垫片加载器取，缓存键与应用隔离`，
   快进 `main`。不推送。

## 执行记录

（2026-12-08。

- **红**：按任务 1 的偏差一节——套件内污染用例空过一次后改探针，独立 JVM 里 `RESULT=POISONED`
  （`shim-red.txt`：恰好新用例一条失败）。**绿**：垫片上后 `OK (7 tests)`（8u311），Temurin 8u514、
  JDK 26.0.2 各一遍绿；`AstMessages` 自检退出码 0。
- 审查发现。正确性路零阻塞，两条应改全修：静态初始化里 `new ClassLoader(...)` 在启用 SecurityManager
  的环境会触发 `checkCreateClassLoader` 权限检查、没权限时整库类初始化失败——改成 `defaultLoader()`
  工厂，捕获 `SecurityException` 告警一次并退回真实加载器；垫片未覆写 `getResourceAsStream` 会绕过
  宿主仅在流级覆写的加载器（改造前直接用真实加载器没这个问题）——垫片覆写同名方法直接委托。
  另采纳建议：探针子进程加 30s 超时和 `destroyForcibly` 兜底、类名走 `.class.getName()`（AstLogTest
  先例）、`simplifiedChineseReadsTheBaseBundle` 里「会被 UTF-8 Control 命中变乱码」的旧注释按垫片后
  的现状改掉。规范路零阻塞零应改，三条建议（设计文档 §3 改探针版——同 JVM 方案被实证空过、
  `javaBin` 走 `File.getPath()` 与 `Scanner` 进 import、探针 `final` + 私有构造）一并落。
  本记录此前把未跑完的门禁结果预先写了进去（从上一批的记录复制时带入，评审指出）——已删，
  门禁按修复后的代码重跑、按实测回填。计划任务 2 的代码片段已与实落代码同步（按位置整体替换）。
- 门禁与收尾：审查修复后重跑全量门禁，四个阶段退出码全 0（清单以 `run-checks.bat` 为准），JUnit
  两个入口一致 `OK (218 tests)`（套件 217 -> 218：新增探针用例）。换行：7 个变更/新增文件全部纯
  CRLF、无混用。门禁跑完之后只改过本节（纯文字），改完用快检重跑了 `DocSnippetCheck`。
- 提交号：（待填）。
）
