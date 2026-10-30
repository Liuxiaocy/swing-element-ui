# Agent-Ready Phase 1（P0：清障 + 机器可读索引）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 清除误导 Agent 的信息陷阱，建立由生成器产出、进门禁防漂移的机器可读组件目录与主题 token 清单。

**Architecture:** 纯删除/修复类改动（Task 1-4）+ 一个新生成器工具类 `tools/CatalogGen.java`（Task 5）+ 门禁挂载（Task 6）+ AGENTS.md 入口指引（Task 7）。不碰任何组件源码，不改公共 API。

**Tech Stack:** Java 8（`--release 8`）、bat 脚本、Python 3（仅被动兼容）、git。零新增依赖。

**Spec:** [2026-10-29-agent-ready-master-plan.md](2026-10-29-agent-ready-master-plan.md)（R1/R2/R3，Q1 决定"直接删除"）、
[../specs/2026-10-29-agent-ready-design-points.md](../specs/2026-10-29-agent-ready-design-points.md)（D1、A3、A5、H6）。

**分支:** `feature/agent-ready-p0`（自 main 切出，阶段末合并）

## Global Constraints（继承 Master Plan，本阶段重点）

- 运行时零依赖不破；本阶段全部改动不引入任何依赖
- `docs/generated/` 只由 CatalogGen 产出；门禁项 `CatalogGen --verify` 保证与源同步
- 删除文档前必须 grep 全部引用点并同步清理，DocSnippetCheck 跑通为证（它校验 markdown 死链）
- 提交格式 `type(scope): 中文描述`；每个 Task 一个提交

---

### Task 1: 修复 setup-idea.bat 转义损坏

**Files:**
- Modify: `setup-idea.bat:7-9`（`\b` 两字符被删，`%JAVA8%\bin\...` 变成 `%JAVA8%in\...`）
- Modify: `setup-idea.bat:34-35`（`\r` 两字符被删，`org\swelement\resources` 变成 `org\swelementesources`）

**Interfaces:**
- Consumes: 无
- Produces: 可用的 `setup-idea.bat`（Phase 1 内无其他任务依赖它；属独立清障项）

- [ ] **Step 1: 修复第 7-9 行**

用编辑器（非 echo 拼接，避免再次转义）把：

```bat
if exist "%JAVA8%in\javac.exe" (
  set "JAVAC=%JAVA8%in\javac.exe"
  set "JRUN=%JAVA8%in\java.exe"
)
```

改为：

```bat
if exist "%JAVA8%\bin\javac.exe" (
  set "JAVAC=%JAVA8%\bin\javac.exe"
  set "JRUN=%JAVA8%\bin\java.exe"
)
```

- [ ] **Step 2: 修复第 34-35 行**

把：

```bat
if not exist out\org\swelementesources mkdir out\org\swelementesources
copy /y src\org\swelementesources\*.properties out\org\swelementesources\ >nul
```

改为：

```bat
if not exist out\org\swelement\resources mkdir out\org\swelement\resources
copy /y src\org\swelement\resources\*.properties out\org\swelement\resources\ >nul
```

- [ ] **Step 3: 验证损坏消除**

Run: `grep -c "JAVA8%in\|swelementesources" setup-idea.bat`
Expected: `0`

- [ ] **Step 4: 全链验证（编译+资源+自检四段全 OK）**

Run: `cmd /c setup-idea.bat`
Expected: `[1/4]...OK (Java 8 bytecode)`、`[2/4] Copying resources... OK`（资源确实落到 `out\org\swelement\resources\`）、`[3/4]`、`[4/4]` 全部通过，退出码 0。

- [ ] **Step 5: Commit**

```bash
git add setup-idea.bat
git commit -m "fix(build): setup-idea.bat 转义损坏修复（\\b/\\r 两字符被删致 JDK 探测与资源拷贝失效）"
```

---

### Task 2: 构建产物出库（git 索引清理 + ignore 补齐）

**Files:**
- Modify: `.gitignore`（追加 `bin/`、`build/` 两行；`target/`、`manual-deploy/`、`out26/` 已在 28-30 行存在）
- Git 索引: `git rm --cached` 移除已跟踪的构建产物（**工作区文件保留**，仅退出索引）

**Interfaces:**
- Consumes: 无
- Produces: 干净的 git 索引（后续任何 Agent 的文件检索不再命中二进制产物）

- [ ] **Step 1: 盘点已跟踪的产物文件**

Run: `git ls-files | grep -E "^(target|manual-deploy|out26|bin|build)/"`
Expected: 列出已跟踪产物（探索阶段确认至少有 target 13 个、manual-deploy 24 个、out26 4 个；bin/ 与 build/ 逐一以实际输出为准，可能为空）

- [ ] **Step 2: 退出索引（保留工作区文件）**

```bash
git rm -r --cached target manual-deploy out26
# 若 Step 1 显示 bin/ 或 build/ 下有已跟踪文件，一并执行：
# git rm -r --cached bin build
```

- [ ] **Step 3: .gitignore 追加**

在 `.gitignore` 末尾追加：

```gitignore
# 陈旧编译输出（无脚本引用，2026-10-29 清理）
bin/
build/
```

- [ ] **Step 4: 验证**

Run: `git status --short | head -50`（应显示 D 状态的索引删除清单）；`git ls-files | grep -E "^(target|manual-deploy|out26|bin|build)/"` 输出为空；工作区目录仍在（`ls target manual-deploy` 正常）。

- [ ] **Step 5: Commit**

```bash
git add .gitignore && git commit -m "chore(repo): 构建产物退出 git 索引（target/manual-deploy/out26），补 bin/ build/ ignore"
```

---

### Task 3: 删除旧快照文档并同步引用

**Files:**
- Delete: `CodeWiki.md`（1085 行，停更 2026-09-22，仅覆盖 15 组件）
- Delete: `docs/components.md`（1478 行 v1.4.0 时代快照，文首已自认非权威）
- Modify: 全部引用点（Step 1 找全）

**Interfaces:**
- Consumes: 无
- Produces: 无旧文档噪声的检索环境（Agent 全文检索只命中现行 `docs/components/*.md`）

- [ ] **Step 1: 找全引用点**

Run: `grep -rln "CodeWiki\|docs/components\.md\|components\.md" README.md CONTRIBUTING.md CHANGELOG.md docs/ --include=*.md | grep -v superpowers`
Expected: 至少含 `README.md`、`docs/sidebar.md`、`docs/home.md`（以实际输出为准逐一处理；`docs/superpowers/` 历史稿豁免不改）

- [ ] **Step 2: 删除两个文件**

```bash
git rm CodeWiki.md docs/components.md
```

- [ ] **Step 3: 清理引用**

对 Step 1 每个引用文件：删除指向这两个文件的链接/表格行；若上下文需要替代物，指向现行权威源 `docs/components/`（README 组件表已是权威索引）。原则：只删引用，不新增内容。

- [ ] **Step 4: 验证（DocSnippetCheck 校验 markdown 链接无死链）**

Run: `java -ea -cp out DocSnippetCheck`（若命令形态不同，以 `run-checks.bat` 第 [90-91] 项原文为准复制执行）
Expected: 退出码 0（无死链、无失效命令引用）

- [ ] **Step 5: Commit**

```bash
git add -A && git commit -m "docs: 删除停更快照 CodeWiki.md 与 components.md（Agent 检索降噪，git 历史即归档）"
```

---

### Task 4: 自检计数口径收敛

**Files:**
- Modify: `README.md:48`（"168 项"）
- Modify: `CONTRIBUTING.md:21`（"195 项"）
- Modify: `all-gates.bat` 头注释（"183 项"）

**Interfaces:**
- Consumes: 无
- Produces: 唯一权威口径 = `run-checks.bat` 实际清单（Task 6 会把 TOTAL 从 208 → 210，本任务的写法必须不依赖具体数字）

- [ ] **Step 1: 三处文字统一为"指向权威源、不带死数字"**

`README.md:48` 的 `.\run-checks.bat      # 仅跑全部组件自检（168 项，含文档-代码一致性校验）` 改为：

```markdown
.\run-checks.bat       # 全量组件自检（项数以 run-checks.bat 清单为准，含文档-代码一致性校验）
```

`CONTRIBUTING.md:21` 同理：把具体数字替换为"以 run-checks.bat 清单为准（`tools/run-checks.py --discover` 防漏）"。
`all-gates.bat` 头注释同理：去掉"183 项/61 例"字样，改为"项数以 run-checks.bat 清单为准"。

- [ ] **Step 2: 验证无残留旧口径**

Run: `grep -n "168 项\|195 项\|183 项\|61 例" README.md CONTRIBUTING.md all-gates.bat`
Expected: 无输出

- [ ] **Step 3: Commit**

```bash
git add README.md CONTRIBUTING.md all-gates.bat
git commit -m "docs: 自检计数口径收敛——三处死数字改为指向 run-checks.bat 权威清单"
```

---

### Task 5: CatalogGen 生成器（components.json + tokens JSON + 四覆盖校验 v1）

**Files:**
- Create: `tools/CatalogGen.java`（default package，与 DocSnippetCheck/CompositeBoundaryCheck 同模式；编译进 `out/`，不进 src/ 故不进 jar）
- Create（生成产物，由工具产出后入库）: `docs/generated/components.json`、`docs/generated/tokens-light.json`、`docs/generated/tokens-dark.json`

**Interfaces:**
- Consumes: `org.swelement.framework.util.MiniJson.write(Object)`（Map 保序、整数归一）；`org.swelement.core.theme.ThemeTokenExporter.toJson(Theme)`；`org.swelement.core.theme.ElementLightTheme/ElementDarkTheme`
- Produces: `java -cp out CatalogGen`（生成）、`java -cp out CatalogGen --verify`（门禁校验，不一致 exit 1）、`java -ea -cp out CatalogGen --selfcheck`（断言自检）。Task 6 的两处清单项、Phase 2 CatalogTool 的数据源。

- [ ] **Step 1: 编写 tools/CatalogGen.java（完整代码）**

```java
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.swelement.core.theme.ElementDarkTheme;
import org.swelement.core.theme.ElementLightTheme;
import org.swelement.core.theme.ThemeTokenExporter;
import org.swelement.framework.util.MiniJson;

/**
 * CatalogGen —— 生成机器可读组件目录与主题 token 清单（docs/generated/）。
 *
 * 用法：
 *   java -cp out CatalogGen              生成/刷新 3 个 JSON（components.json + tokens 两份）
 *   java -cp out CatalogGen --verify     门禁：与库内文件逐字节比对，不一致 exit 1
 *   java -ea -cp out CatalogGen --selfcheck
 *
 * 设计约束（design-points D1/A3/A5/H6）：
 *  - 输出确定性：类名排序 + Map 保序（MiniJson.write 契约），无时间戳——同源必同文；
 *  - 只存路径引用（doc/selfCheck/screenshots），不复制文档内容（防双源漂移）；
 *  - 四覆盖校验 v1：每个 Ast* 组件必须有文档页 + selfCheck 已入 run-checks.bat 清单，
 *    缺一即 ERROR 并 exit 1（把 CONTRIBUTING 人规变机器门禁）。
 */
public final class CatalogGen {

    private static final Path GEN_DIR = Paths.get("docs", "generated");
    private static final Path SRC_ROOT = Paths.get("src", "org", "swelement");
    private static final Path CHECKS_BAT = Paths.get("run-checks.bat");
    private static final Path SHOT_DIR = Paths.get("docs", "screenshots");
    private static final List<String> LAYERS =
            Collections.unmodifiableList(Arrays.asList("ui", "composite"));

    public static void main(String[] args) throws IOException {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        boolean verify = args.length > 0 && "--verify".equals(args[0]);

        List<String> errors = new ArrayList<String>();
        String components = buildComponentsJson(errors);
        if (!errors.isEmpty()) {
            for (String e : errors) System.out.println("ERROR: " + e);
            System.out.println("四覆盖校验失败 " + errors.size() + " 项（缺文档页或缺自检清单项）");
            System.exit(1);
        }

        if (verify) {
            verifySame("components.json", components);
            verifySame("tokens-light.json", ThemeTokenExporter.toJson(new ElementLightTheme()));
            verifySame("tokens-dark.json", ThemeTokenExporter.toJson(new ElementDarkTheme()));
            System.out.println("CatalogGen verify OK (3 files)");
        } else {
            write(GEN_DIR.resolve("components.json"), components);
            write(GEN_DIR.resolve("tokens-light.json"), ThemeTokenExporter.toJson(new ElementLightTheme()));
            write(GEN_DIR.resolve("tokens-dark.json"), ThemeTokenExporter.toJson(new ElementDarkTheme()));
            System.out.println("CatalogGen wrote 3 files under docs/generated/");
        }
    }

    /** 组件目录：ui/composite 两层的 Ast* 类，键为 fqcn（TreeMap 保证字典序稳定）。 */
    static String buildComponentsJson(List<String> errors) throws IOException {
        String bat = readFileIfExists(CHECKS_BAT);
        Map<String, Object> catalog = new TreeMap<String, Object>();
        int total = 0;
        for (String layer : LAYERS) {
            File dir = SRC_ROOT.resolve(layer).toFile();
            File[] files = dir == null ? null : dir.listFiles();
            if (files == null) continue;
            List<String> names = new ArrayList<String>();
            for (File f : files) {
                String n = f.getName();
                if (n.endsWith(".java") && n.startsWith("Ast")) names.add(n.substring(0, n.length() - 5));
            }
            Collections.sort(names);
            for (String cls : names) {
                String fqcn = "org.swelement." + layer + "." + cls;
                String docName = cls.substring(3).toLowerCase();   // AstCrudPage -> crudpage
                String docRel = "docs/components/" + docName + ".md";
                String selfCheckCmd = "java -ea -cp out " + fqcn;
                if (!new File(docRel).isFile()) errors.add(fqcn + " 缺文档页 " + docRel);
                if (bat == null || !bat.contains(fqcn)) errors.add(fqcn + " 的 selfCheck 未入 run-checks.bat 清单");
                Map<String, Object> m = new LinkedHashMap<String, Object>();
                m.put("name", cls);
                m.put("fqcn", fqcn);
                m.put("layer", layer);
                m.put("doc", docRel);
                m.put("selfCheck", selfCheckCmd);
                m.put("screenshots", screenshotsFor(docName));
                catalog.put(fqcn, m);
                total++;
            }
        }
        Map<String, Object> root = new LinkedHashMap<String, Object>();
        root.put("schemaVersion", 1);
        root.put("count", total);
        root.put("components", catalog);
        return MiniJson.write(root);
    }

    /** 截图引用：docs/screenshots/ 下以组件 docName 开头的 png（列表有序，可空）。 */
    private static List<String> screenshotsFor(String docName) {
        List<String> out = new ArrayList<String>();
        File[] fs = SHOT_DIR.toFile().listFiles();
        if (fs == null) return out;
        Arrays.sort(fs);
        for (File f : fs) {
            String n = f.getName();
            if (n.endsWith(".png") && (n.startsWith(docName + "-") || n.equals(docName + ".png"))) {
                out.add("docs/screenshots/" + n);
            }
        }
        return out;
    }

    private static void verifySame(String name, String expected) throws IOException {
        Path p = GEN_DIR.resolve(name);
        if (!p.toFile().isFile()) { System.out.println("ERROR: 缺文件 " + p); System.exit(1); }
        String actual = new String(Files.readAllBytes(p), StandardCharsets.UTF_8).replace("\r\n", "\n").trim();
        if (!actual.equals(expected.trim())) {
            System.out.println("ERROR: " + name + " 与源不同步——请运行 java -cp out CatalogGen 刷新");
            System.exit(1);
        }
    }

    private static void write(Path p, String content) throws IOException {
        Files.createDirectories(p.getParent());
        Files.write(p, (content + System.lineSeparator()).getBytes(StandardCharsets.UTF_8));
    }

    private static String readFileIfExists(Path p) throws IOException {
        return p.toFile().isFile() ? new String(Files.readAllBytes(p), StandardCharsets.UTF_8) : null;
    }

    static void selfCheck() throws IOException {
        List<String> errs1 = new ArrayList<String>();
        String a = buildComponentsJson(errs1);
        List<String> errs2 = new ArrayList<String>();
        String b = buildComponentsJson(errs2);
        assert a.equals(b) : "两次生成结果必须逐字节一致（确定性）";
        assert errs1.equals(errs2) : "两次校验结论必须一致";
        assert a.contains("\"schemaVersion\":1") : "schemaVersion 字段必须在";
        assert a.contains("org.swelement.ui.AstButton") : "AstButton 必须在目录中";
        assert a.contains("org.swelement.composite.AstCrudPage") : "AstCrudPage 必须在目录中";
        System.out.println("CatalogGen selfCheck OK");
    }
}
```

- [ ] **Step 2: 编译并跑自检**

Run: `javac -encoding UTF-8 --release 8 -cp out -d out tools/CatalogGen.java && java -ea -cp out CatalogGen --selfcheck`
Expected: `CatalogGen selfCheck OK`

- [ ] **Step 3: 生成并入库**

Run: `java -cp out CatalogGen && ls docs/generated/`
Expected: 3 个文件生成。若四覆盖校验报错（有组件缺文档页或未入清单），逐条处理：确属遗漏的补齐（遵循 CONTRIBUTING 四覆盖）；确属豁免的（如 `AstListPage` 薄别名）在生成器 LAYERS 扫描里加排除常量并注明原因，重跑至 0 错误。

- [ ] **Step 4: 确定性验证（H6）**

Run: `java -cp out CatalogGen && git diff --stat docs/generated/`
Expected: 第二次生成后无 diff（连跑同源零变化）

- [ ] **Step 5: 门禁反向红验证（reverse-verify 模式：--verify 必须真的能抓漂移）**

```bash
# 人为制造漂移
printf 'x' >> docs/generated/components.json
java -cp out CatalogGen --verify; echo "exit=$?"
# 预期 exit=1 且输出 ERROR: components.json 与源不同步
git checkout -- docs/generated/components.json
java -cp out CatalogGen --verify; echo "exit=$?"
# 预期 exit=0
```

- [ ] **Step 6: Commit**

```bash
git add tools/CatalogGen.java docs/generated/
git commit -m "feat(tools): CatalogGen 生成器——components.json + 主题 token JSON + 四覆盖校验 v1（D1/A3/A5）"
```

---

### Task 6: 门禁挂载（run-checks.bat 追加 2 项）

**Files:**
- Modify: `run-checks.bat`（清单末尾追加 2 项；头部/尾部 TOTAL 计数 208 → 210）

**Interfaces:**
- Consumes: Task 5 的 `CatalogGen --verify` 与 `--selfcheck` 入口
- Produces: run-checks 门禁含生成物同步校验；`tools/run-checks.py` 解析 bat 自动兼容（无需改动；`--discover` 只扫 src/，CatalogGen 在 tools/ 不干扰）

- [ ] **Step 1: 定位清单末尾与计数**

Run: `grep -n "\[208\|TOTAL\|FAILED" run-checks.bat | tail -10`
Expected: 看到末项编号与计数汇总行的确切写法（照抄同款格式追加）

- [ ] **Step 2: 追加 2 项（沿用现有条目格式）**

在清单末尾、计数汇总之前追加（编号顺延、TOTAL 改 210）：

```bat
echo [209/210] CatalogGen --verify（docs/generated 与源同步）
"%JRUN%" -cp out CatalogGen --verify
if errorlevel 1 set /a FAILED+=1
echo [210/210] CatalogGen selfCheck
"%JRUN%" -ea -cp out CatalogGen --selfcheck
if errorlevel 1 set /a FAILED+=1
```

（`FAILED+=1` 计数写法以 Step 1 看到的现有格式为准照抄；build.bat 若有独立编译 tools 的步骤同样把 CatalogGen.java 加入编译清单，先 `grep -n "DocSnippetCheck" build.bat` 找到现有挂载点照做。）

- [ ] **Step 3: 验证**

Run: `cmd /c run-checks.bat`（全量，或至少确认新增 2 项单独执行通过、末尾汇总 `FAILED=0 TOTAL=210`）
Expected: 全绿

- [ ] **Step 4: Commit**

```bash
git add run-checks.bat build.bat
git commit -m "feat(gates): run-checks 挂载 CatalogGen --verify 与 --selfcheck（生成物漂移即红）"
```

---

### Task 7: AGENTS.md 增「机器可读入口」节

**Files:**
- Modify: `AGENTS.md`（「组件设计规范」节之后追加一节）

**Interfaces:**
- Consumes: Task 5 产物路径
- Produces: 任何 Agent 进入本仓库的第一入口指引

- [ ] **Step 1: 追加内容**

```markdown
## 机器可读入口（Agent 优先读这里）

- 组件目录（FQCN/分层/文档页/selfCheck 命令/截图路径）：`docs/generated/components.json`——
  由 `tools/CatalogGen.java` 生成，`run-checks.bat` 门禁防漂移，**禁止手工编辑**；刷新：`java -cp out CatalogGen`
- 主题 token（明/暗两份，Figma Tokens 兼容）：`docs/generated/tokens-light.json` / `tokens-dark.json`
- 查组件用法的顺序：`components.json` 定位 → 读 `docs/components/<name>.md`（示例经真编译校验）→ 需要实现细节再读 `src/org/swelement/**`
- 权威自检清单：`run-checks.bat`（跨平台等价入口 `python3 tools/run-checks.py`）；**不要引用任何写死的项数**
- 历史设计/计划存档在 `docs/superpowers/`（豁免文档门禁的历史稿，非现行 API 依据）
```

- [ ] **Step 2: 验证**

Run: `grep -n "机器可读入口" AGENTS.md`
Expected: 命中 1 处

- [ ] **Step 3: Commit**

```bash
git add AGENTS.md && git commit -m "docs(agents): AGENTS.md 增机器可读入口节——Agent 查组件先读 components.json"
```

---

### Task 8: 阶段收尾（全量门禁 + 登记 + 合并）

**Files:**
- Modify: `CHANGELOG.md`（[未发布] 段）、`progress.md`

- [ ] **Step 1: 全量门禁**

Run: `cmd /c all-gates.bat`
Expected: `[1/3] build`、`[2/3] run-checks`（210 项）、`[3/3] run-tests` 全绿，退出码 0

- [ ] **Step 2: 登记 CHANGELOG.md [未发布]**

沿用现有格式追加一条：

```markdown
### Agent-Ready Phase 1（P0）
- `chore(repo)` 清障：删停更快照文档两份、计数口径收敛、setup-idea.bat 转义修复、构建产物退出索引
- `feat(tools)` CatalogGen 生成器：`docs/generated/`（components.json + tokens × 2）+ 四覆盖校验 v1 + run-checks 门禁两项
```

- [ ] **Step 3: 登记 progress.md**（沿用现有"批次+证据+提交哈希"格式，记录 all-gates 输出摘要与本阶段任务哈希）

- [ ] **Step 4: 合并**

```bash
git checkout main && git merge --no-ff feature/agent-ready-p0 -m "merge: Agent-Ready Phase 1（清障 + 机器可读索引）"
```

- [ ] **Step 5: Commit**

```bash
git add CHANGELOG.md progress.md && git commit -m "docs(changelog): Agent-Ready Phase 1 登记（all-gates 210 项全绿）"
```

---

## Self-Review 记录

- **Spec 覆盖**：R1（Task 1-4）、R2（Task 5-6）、R3（Task 7）全部有任务；A3"只存路径引用"体现在 CatalogGen 字段设计；A5 四覆盖校验 v1 为 doc 页 + bat 清单两项（REGISTRY 项留待 Phase 2 R6 抽注册表后升级，已在 Master Plan 注明）；H6 由 Task 5 Step 4/5 双向验证。
- **占位符扫描**：Task 6 Step 2 的计数写法注明"以现有格式为准照抄"——run-checks.bat 内部格式存在变体，执行者需先看再改，非占位符（验证步骤给了定位命令）。
- **类型一致性**：`buildComponentsJson(List<String>)` / `selfCheck()` 签名在 Task 5 代码内自洽；Task 6 引用的命令行与 Task 5 Produces 完全一致。
