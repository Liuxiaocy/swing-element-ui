# 发布与 CI 实施计划（批次一 · 子项目 3）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 把发布固化为一条命令，去掉脚本里写死的 JDK 路径，给门禁加版本一致性检查，修好 CI，并修掉「发布的 jar 缺 `pinyin.txt`」这个缺陷。

**Architecture:** 打包逻辑从 `package-jar.bat` 移植进 `tools/release.py`，bat 变成薄包装；出 bundle 继续用现成的 `tools/make-central-bundle.py`。JDK 8 的探测收敛到两个单点：bat 用 `tools/jdk8.bat`，Python 用 `tools/run-checks.py` 的 `find_java()`。版本一致性由 `tools/VersionCheck.java` 断言，同时挂进门禁和快检。

**Tech Stack:** Python 3 标准库、Windows 批处理、Java 8、GitHub Actions、Maven（只用来验证 pom）。

**Spec:** `docs/superpowers/specs/2026-12-07-standards-revision-and-remediation-design.md` §5「批次一 · 1. 发布与 CI」；规范 `docs/superpowers/specs/component-design-guidelines.md` §9.3、§12.4、§14。

## Global Constraints

- JDK 8 是基准工具链。迭代用 `python tools/quick-checks.py`；提交前必须跑全量门禁 `python tools/run-checks.py`（约 9 分钟，后台运行，看输出最后一行 `ALL N CHECKS PASSED`，不要只看退出码）。
- **不按任务单独提交。** 项目规定提交前必须全量门禁，所以各任务只做针对性验证，由最后的任务统一跑门禁、统一提交。
- `.bat` 文件必须保持 CRLF、纯 ASCII（GBK 控制台会把 UTF-8 注释弄乱）。改 `.bat` 用 Python 按字节读写，不要用会改换行符的工具。
- 其它 CRLF 文件（`pom.xml` 不是，`CONTRIBUTING.md`、`CHANGELOG.md`、`README.md` 以外的大多数 md 是）用 Python 改，先探测换行符再写回。
- Shell 里用 `python`，不要用 `python3`（这台 Windows 上 `python3` 是静默失败的占位程序）。
- 不要结束任何不是自己启动的 Java 进程，尤其不要碰 `org.swelement.mcp.McpServer`。
- 文档和注释里不要写死门禁项数（「224 项」这类），写「以 run-checks.bat 清单为准」。
- 提交格式 `<type>(<scope>): 中文描述`，在 main 上提交，不推送，除非用户要求。
- 新增用户可见文案才需要同步 i18n 四处；本计划没有新增文案。

## 文件结构

| 文件 | 职责 | 任务 |
|---|---|---|
| `tools/jdk8.bat`（新） | bat 脚本共用的 JDK 8 探测，设置 `JAVAC`/`JRUN`/`JAR` | 1 |
| `tools/run-checks.py` | `find_java()` 改成同一条探测链，去掉写死路径 | 1 |
| `tools/VersionCheck.java`（新） | 版本一致性断言 | 2 |
| `tools/gate-renumber.py`（新） | 把 `run-checks.bat` 的编号分母改成真实块数 | 2 |
| `tools/release.py`（新） | `check` / `bump` / `package` / `build` / `verify` | 3 |
| `package-jar.bat` | 变成调用 `release.py package` 的薄包装 | 3 |
| `tools/make-central-bundle.py` | 去掉写死的 JDK 路径，其余不动 | 3 |
| `pom.xml` | 资源收 `*.txt`；manifest 条目；japicmp 基线 | 2、3、4 |
| `.github/workflows/ci.yml` | 矩阵修复、加 Linux、加 Maven 校验 | 5 |
| 规范、CONTRIBUTING、决策日志、CHANGELOG | 文档对齐 | 6 |

---

### Task 1: 统一 JDK 8 探测，去掉写死的路径

**Files:**
- Create: `tools/jdk8.bat`
- Modify: `build.bat:3-12`、`run-checks.bat:3-12`、`setup-idea.bat:3-10`、`run-tests.bat:4-8`、`mcp-server/build-mcp.bat:13-16`、`run-visual.bat:16-20` 与 `29-30`
- Modify: `tools/run-checks.py:60-80`（`find_java`）、`tools/reverse-verify.py:31-33`
- Modify: `src/org/swelement/agent/UiVerifyTool.java:50-69`（`defaultJava`）
- Modify: `CONTRIBUTING.md:7`、`docs/framework/ci.md:13`、`mcp-server/README.md:17`

**Interfaces:**
- Produces（bat）：`call "%~dp0tools\jdk8.bat"` 之后可用 `JAVAC`、`JRUN`、`JAR` 三个变量。
- Produces（Python）：`run-checks.py` 的 `find_java()` 返回 `(java, javac)`，探测链与 bat 相同；`make-central-bundle.py`（任务 3）和 `reverse-verify.py` 复用它。

探测链（两个实现必须一致）：`JAVA8_HOME` → `JAVA8`（旧约定）→ `JAVA_HOME`（仅当它是 JDK 8）→ `%ProgramFiles%\Java\jdk1.8*` → PATH（打印 WARN）。不写死任何带具体版本号的绝对路径。

- [ ] **Step 1: 写 `tools/jdk8.bat`**

CRLF、纯 ASCII，内容如下：

```bat
@echo off
rem ---- Shared JDK 8 locator.
rem ---- From a repo-root script:   call "%~dp0tools\jdk8.bat"
rem ---- From mcp-server:           call "%~dp0..\tools\jdk8.bat"
rem ---- Sets JAVAC, JRUN, JAR. Order:
rem ----   JAVA8_HOME -> JAVA8 -> JAVA_HOME (only when it is a JDK 8)
rem ----   -> %ProgramFiles%\Java\jdk1.8* -> PATH (with a WARN).
rem ---- Keep this file pure ASCII and CRLF.
rem ---- JAVA_HOME counts only when its release file says JAVA_VERSION="1.8
rem ---- (regex: the dot stands for the quote character).
set "JAVAC=javac"
set "JRUN=java"
set "JAR=jar"
set "JDK8_DIR="
if defined JAVA8_HOME if exist "%JAVA8_HOME%\bin\javac.exe" set "JDK8_DIR=%JAVA8_HOME%"
if not defined JDK8_DIR if defined JAVA8 if exist "%JAVA8%\bin\javac.exe" set "JDK8_DIR=%JAVA8%"
if not defined JDK8_DIR if defined JAVA_HOME if exist "%JAVA_HOME%\bin\javac.exe" findstr /B /R /C:"JAVA_VERSION=.1[.]8" "%JAVA_HOME%\release" >nul 2>nul && set "JDK8_DIR=%JAVA_HOME%"
if not defined JDK8_DIR for /d %%d in ("%ProgramFiles%\Java\jdk1.8*") do if not defined JDK8_DIR if exist "%%~d\bin\javac.exe" set "JDK8_DIR=%%~d"
if defined JDK8_DIR (
  set "JAVAC=%JDK8_DIR%\bin\javac.exe"
  set "JRUN=%JDK8_DIR%\bin\java.exe"
  set "JAR=%JDK8_DIR%\bin\jar.exe"
) else (
  echo WARN: JDK 8 not found; set JAVA8_HOME or JAVA_HOME; falling back to PATH javac/java
)
exit /b 0
```

不要改成「启动 `javac -version` 再解析输出」的写法：`for /f` 执行带空格路径的命令时引号处理不可靠。`findstr` 这一行已在本机实测：JDK 8 的 `release` 命中，JDK 26 不命中，文件不存在不命中。

- [ ] **Step 2: 验证探测链**

`cmd /c` 一行里的 `%JAVAC%` 会在解析时就展开（早于 `jdk8.bat` 运行），所以要用延迟展开 `!JAVAC!`：

```bash
cd "/d/Program Files/code/swing-element-ui"
cmd //v:on //c "call tools\jdk8.bat & echo JAVAC=!JAVAC!"
JAVA_HOME= cmd //v:on //c "call tools\jdk8.bat & echo JAVAC=!JAVAC!"
JAVA_HOME="C:\Program Files\Java\jdk-26.0.2" cmd //v:on //c "call tools\jdk8.bat & echo JAVAC=!JAVAC!"
```

预期：三条都打印 `...\jdk1.8.0_311\bin\javac.exe`。第二条模拟没设 `JAVA_HOME`，第三条模拟 `JAVA_HOME` 指向非 8 的 JDK，两种情况都应该跳到 `%ProgramFiles%` 扫描。

前两条分辨不出「`JAVA_HOME` 判定其实一直失败、只是被扫描兜住了」。再加两条把扫描堵死的判别用例：

```bash
ProgramFiles='C:\nope' JAVA_HOME='C:\Program Files\Java\jdk1.8.0_311' cmd //v:on //c "call tools\jdk8.bat & echo JAVAC=!JAVAC!"
ProgramFiles='C:\nope' JAVA_HOME='C:\Program Files\Java\jdk-26.0.2' cmd //v:on //c "call tools\jdk8.bat & echo JAVAC=!JAVAC!"
```

预期：第一条仍打印 `...\jdk1.8.0_311\bin\javac.exe`（证明 `JAVA_HOME` 指向 JDK 8 时被采纳）；第二条打印一行 `WARN: JDK 8 not found ...` 和 `JAVAC=javac`（证明非 8 被拒绝）。

- [ ] **Step 3: 六个 bat 改为调用共享探测**

每个文件删掉自己的探测块，换成一行调用。逐个说明：

- `build.bat`：删除第 3–12 行（从 `rem ---- 只允许原生 Java 8 编译/运行` 到 `)`），在原位置放：
  ```bat
  rem ---- JDK 8 toolchain (shared locator: JAVA8_HOME -> JAVA8 -> JAVA_HOME -> Program Files -> PATH) ----
  call "%~dp0tools\jdk8.bat"
  ```
  保留第 13 行 `"%JAVAC%" -version >nul 2>nul || (echo ERROR: javac not found & exit /b 1)`。
- `run-checks.bat`：删除第 3–12 行，放入同样两行（`rem` 行和 `call` 行）。保留第 13 行之后的一切。
- `setup-idea.bat`：删除第 4–10 行，放入同样的 `call` 行（`rem` 可省）。
- `run-tests.bat`：删除第 5–8 行（`set JAVAC=javac` 到第二个 `if exist "C:\...`），在第 4 行 `setlocal` 之后放 `call "%~dp0tools\jdk8.bat"`。
- `mcp-server/build-mcp.bat`：删除第 13–16 行，放入 `call "%~dp0..\tools\jdk8.bat"`。保留第 17 行的 `echo Using javac: %JAVAC%`。
- `run-visual.bat`：删除第 16–20 行和第 29–30 行里设置 `JAVAC`/`JRUN` 的语句，在文件开头（`@echo off` 之后）放 `call "%~dp0tools\jdk8.bat"`。保留 `tools-out` 的编译逻辑。

- [ ] **Step 4: 改 `tools/run-checks.py` 的 `find_java`**

把第 60–80 行（整个 `find_java` 函数）替换为下面三个函数（保持缩进，`import os` 已存在）：

```python
def _is_jdk8(base):
    """目录是不是 JDK 8：读 release 文件的 JAVA_VERSION（不启动进程）；没有 release 文件时看目录名。"""
    try:
        with open(os.path.join(base, "release"), encoding="ascii", errors="replace") as fh:
            for line in fh:
                if line.startswith("JAVA_VERSION="):
                    return line.split('"')[1].startswith("1.8")
    except OSError:
        pass
    return os.path.basename(os.path.normpath(base)).startswith("jdk1.8")


def _default_jdk8_dirs():
    """%ProgramFiles%\\Java 下的 jdk1.8* 目录（取代原先写死的 jdk1.8.0_311 绝对路径）。"""
    out = []
    for env in ("ProgramFiles", "ProgramFiles(x86)"):
        pf = os.environ.get(env)
        if not pf:
            continue
        java_dir = os.path.join(pf, "Java")
        if not os.path.isdir(java_dir):
            continue
        for name in sorted(os.listdir(java_dir)):
            if name.startswith("jdk1.8") and os.path.isfile(os.path.join(java_dir, name, "bin", "javac" + EXE)):
                out.append(os.path.join(java_dir, name))
    return out


def find_java(home_env="JAVA8_HOME"):
    """探测 JDK 8：JAVA8_HOME → 旧 JAVA8 目录约定 → JAVA_HOME（须为 1.8）→
    %ProgramFiles%\\Java\\jdk1.8* → PATH。返回 (java, javac)。
    不以 PATH 优先：PATH 上的 java 可能是别的 JDK，版本敏感的自检在非 JDK 8 下会断言失败，
    门禁的真值是 JDK 8（2026-10-29 实证）。"""
    cands = []
    for env in (home_env, "JAVA8"):
        v = os.environ.get(env)
        if v and os.path.isdir(v):
            cands.append(v)
    home = os.environ.get("JAVA_HOME")
    if home and _is_jdk8(home):
        cands.append(home)
    cands.extend(_default_jdk8_dirs())
    for base in cands:
        j = os.path.join(base, "bin", "java" + EXE)
        c = os.path.join(base, "bin", "javac" + EXE)
        if os.path.exists(j):
            return j, (c if os.path.exists(c) else j.replace("java", "javac"))
    return "java" + EXE, "javac" + EXE
```

- [ ] **Step 5: 改 `tools/reverse-verify.py`**

把第 31–33 行（`JAVA8 = ...`、`JAVAC = ...`、`JAVA = ...`）替换为：

```python
import importlib.util
_spec = importlib.util.spec_from_file_location(
    "run_checks_mod", os.path.join(ROOT, "tools", "run-checks.py"))
_rc = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(_rc)
JAVA, JAVAC = _rc.find_java()
```

然后执行 `grep -n "JAVA8" tools/reverse-verify.py`，把余下引用 `JAVA8` 的地方改用 `JAVA` 或 `JAVAC`。

- [ ] **Step 6: 改 `UiVerifyTool.defaultJava()`**

`src/org/swelement/agent/UiVerifyTool.java` 第 50–69 行整体替换为：

```java
    /** 子进程 JVM 解析——与门禁 tools/run-checks.py 的 find_java 同一条探测链：
     *  env JAVA8_HOME → env JAVA8（目录约定）→ env JAVA_HOME（仅当它是 JDK 8，看 release 文件）
     *  → Windows 下 %ProgramFiles%\Java\jdk1.8* → PATH "java"。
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
                for (File d : dirs) {
                    if (d.getName().startsWith("jdk1.8")) {
                        File j = new File(d, "bin" + File.separator + exe);
                        if (j.isFile()) return j.getAbsolutePath();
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
                for (String line : java.nio.file.Files.readAllLines(release.toPath())) {
                    if (line.startsWith("JAVA_VERSION=")) {
                        return line.split("\"")[1].startsWith("1.8");
                    }
                }
            } catch (java.io.IOException e) {
                // 读不到 release 文件：退到目录名判断
            }
        }
        return home.getName().startsWith("jdk1.8");
    }
```

- [ ] **Step 7: 改三处文档**

- `CONTRIBUTING.md` 第 7 行整行替换为：
  `- **JDK 1.8 定向**：脚本按 JAVA8_HOME → JAVA8 → JAVA_HOME（须为 JDK 8）→ %ProgramFiles%\Java\jdk1.8* 的顺序找 JDK 8，都找不到则回退 PATH 上的 javac/java（高版本 JDK 编译时自动加 --release 8 兜底）。bat 与 Python 脚本共用同一条探测链（tools/jdk8.bat、tools/run-checks.py 的 find_java）。`
- `docs/framework/ci.md` 第 13 行：去掉括号里写死的路径，改为「`build.bat` 等脚本经 `tools/jdk8.bat` 定位 JDK 8」。
- `mcp-server/README.md` 第 17 行：探测链改为 `JAVA8_HOME` → `JAVA8` → `JAVA_HOME`（须为 JDK 8）→ `%ProgramFiles%\Java\jdk1.8*` → PATH，并注明由 `tools/jdk8.bat` 统一实现。

- [ ] **Step 8: 验证**

```bash
python -c "import importlib.util as u; s=u.spec_from_file_location('rc','tools/run-checks.py'); m=u.module_from_spec(s); s.loader.exec_module(m); print(m.find_java())"
JAVA_HOME="C:\Program Files\Java\jdk-26.0.2" python -c "import importlib.util as u; s=u.spec_from_file_location('rc','tools/run-checks.py'); m=u.module_from_spec(s); s.loader.exec_module(m); print(m.find_java())"
python tools/run-checks.py --limit 3
cmd //c run-tests.bat
python tools/quick-checks.py
```

预期：前两条都返回 `jdk1.8.0_311` 下的 java 和 javac；后三条全部通过。另外确认没有残留：`grep -rn "jdk1.8.0_311" --include=*.bat --include=*.py --include=*.java . | grep -v "^./out\|^./dist\|^./target\|tmp-scratch"` 应当没有输出（`UiVerifyTool.java`、各脚本、各文档都已清理）。

---

### Task 2: 版本一致性门禁

**Files:**
- Create: `tools/VersionCheck.java`、`tools/gate-renumber.py`
- Modify: `run-checks.bat`（第 396–401 行附近插入一项）、`tools/quick-checks.py:54-59` 与 `115-116`、`tools/run-checks.py` 里提到具体项数的两处注释（第 16、89 行）、`pom.xml:46-47`

**Interfaces:**
- Produces: `java -cp out VersionCheck [仓库根]`，一致时退出码 0 并打印 `VersionCheck OK: ...`，不一致时退出码 1。
- Consumes: 任务 3 的 `release.py check` 调用它。

断言内容：`pom.xml` 的工程版本 == `README.md` 引入片段里的版本 == `CHANGELOG.md` 最新的版本标题 == `pom.xml` 的 `<scm><tag>` 去掉 `v` 前缀；`api.diff.baseline` 是合法版本号且不等于工程版本（基线必须是另一个版本，否则 API 对比没有意义）。

- [ ] **Step 1: 写 `tools/VersionCheck.java`**

```java
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 版本一致性门禁（开发规范 §14.1）。
 * 断言：pom.xml 的工程版本 == README.md 引入片段的版本 == CHANGELOG.md 最新的版本标题
 * == scm tag 去掉 v 前缀；api.diff.baseline 是合法版本号且不等于工程版本。
 * 用法：java -cp out VersionCheck [仓库根目录]。不一致时退出码 1。
 */
public final class VersionCheck {
    private static final Pattern PROJECT_VERSION = Pattern.compile("^    <version>([^<]+)</version>");
    private static final Pattern SEMVER = Pattern.compile("^\\d+\\.\\d+\\.\\d+$");

    private VersionCheck() { }

    public static void main(String[] args) throws IOException {
        List<String> errors = new ArrayList<String>();
        String summary = check(args.length > 0 ? args[0] : ".", errors);
        if (!errors.isEmpty()) {
            for (String e : errors) {
                System.out.println("VERSION FAIL: " + e);
            }
            System.out.println("改版本号请用：python tools/release.py bump <版本号>");
            System.exit(1);
        }
        System.out.println("VersionCheck OK: " + summary);
    }

    /** 执行全部断言；返回成功时的摘要行，失败原因追加到 errors。 */
    static String check(String root, List<String> errors) throws IOException {
        List<String> pom = Files.readAllLines(Paths.get(root, "pom.xml"), StandardCharsets.UTF_8);
        String pomVersion = null;
        for (String line : pom) {
            if (line.contains("<dependencies>")) break;
            Matcher m = PROJECT_VERSION.matcher(line);   // 工程版本：行首恰 4 个空格
            if (m.find()) pomVersion = m.group(1).trim();
        }
        String pomAll = String.join("\n", pom);
        String tag = firstGroup(pomAll, "<tag>([^<]+)</tag>");
        String baseline = firstGroup(pomAll, "<api\\.diff\\.baseline>([^<]+)</api\\.diff\\.baseline>");

        String readmeVersion = null;
        List<String> readme = Files.readAllLines(Paths.get(root, "README.md"), StandardCharsets.UTF_8);
        for (int i = 0; i < readme.size() && readmeVersion == null; i++) {
            if (!readme.get(i).contains("<artifactId>swing-element-ui</artifactId>")) continue;
            for (int j = i + 1; j < readme.size(); j++) {
                readmeVersion = firstGroup(readme.get(j), "<version>([^<]+)</version>");
                if (readmeVersion != null) break;
            }
        }

        String changelogVersion = null;
        Pattern heading = Pattern.compile("^## \\[([^\\]]+)\\]");
        for (String line : Files.readAllLines(Paths.get(root, "CHANGELOG.md"), StandardCharsets.UTF_8)) {
            Matcher m = heading.matcher(line);
            if (!m.find()) continue;
            if (!"未发布".equals(m.group(1))) changelogVersion = m.group(1);
            break;
        }

        if (pomVersion == null) errors.add("pom.xml 里找不到工程版本（行首恰 4 个空格的 <version>）");
        if (readmeVersion == null) errors.add("README.md 的 Maven 引入片段里找不到 <version>");
        if (changelogVersion == null) errors.add("CHANGELOG.md 里找不到 '## [x.y.z]' 版本标题");
        if (pomVersion != null && readmeVersion != null && !pomVersion.equals(readmeVersion)) {
            errors.add("pom 版本 " + pomVersion + " != README 引入版本 " + readmeVersion);
        }
        if (pomVersion != null && changelogVersion != null && !pomVersion.equals(changelogVersion)) {
            errors.add("pom 版本 " + pomVersion + " != CHANGELOG 最新版本 " + changelogVersion);
        }
        if (pomVersion != null && tag != null && !tag.equals("v" + pomVersion)) {
            errors.add("pom scm tag " + tag + " != v" + pomVersion);
        }
        if (baseline == null || !SEMVER.matcher(baseline).matches()) {
            errors.add("pom api.diff.baseline 不是合法版本号: " + baseline);
        } else if (baseline.equals(pomVersion)) {
            errors.add("api.diff.baseline 不能等于工程版本（基线须是上一个发布版本）: " + baseline);
        }
        return pomVersion + " (pom = README = CHANGELOG; scm tag = " + tag
                + "; api-diff baseline = " + baseline + ")";
    }

    private static String firstGroup(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        return m.find() ? m.group(1).trim() : null;
    }
}
```

- [ ] **Step 2: 先看它在当前状态下失败**

```bash
"/c/Program Files/Java/jdk1.8.0_311/bin/javac" -encoding UTF-8 -d out tools/VersionCheck.java
"/c/Program Files/Java/jdk1.8.0_311/bin/java" -cp out VersionCheck .
echo "exit=$?"
```

预期：失败，输出里有一行 `VERSION FAIL: api.diff.baseline 不能等于工程版本（基线须是上一个发布版本）: 1.15.0`，`exit=1`。当前 pom 的基线和工程版本都是 1.15.0，这正是这条断言要抓的情况。

- [ ] **Step 3: 修正 pom 的基线，让它变绿**

`pom.xml` 第 46–47 行，把注释和取值改为：

```xml
        <!-- API 兼容性对比的基线：上一个「已发布到 Maven Central」的版本（发版时由 release.py verify 之后手动更新） -->
        <api.diff.baseline>1.11.0</api.diff.baseline>
```

然后重跑 Step 2 的第二条命令。预期：`VersionCheck OK: 1.15.0 (pom = README = CHANGELOG; scm tag = v1.15.0; api-diff baseline = 1.11.0)`，`exit=0`。

再做一次反向验证：把 `README.md` 第 54 行的版本临时改成 `1.15.1`，运行检查应当报 `pom 版本 1.15.0 != README 引入版本 1.15.1`；验证完改回 `1.15.0`，并用 `git diff --stat README.md` 确认没有残留改动。

- [ ] **Step 4: 写 `tools/gate-renumber.py`**

```python
#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""把 run-checks.bat 的编号分母改成真实的编号块数。

run-checks.bat 每个检查项以 echo [n/T] 开头，T 是写死的字面量。新增或删除检查项之后运行：
    python tools/gate-renumber.py
它按字节读写，保持 CRLF；只改 [n/T] 里的 T、头注释里的 [n/T] 和 "ALL T CHECKS PASSED"。
"""
import os
import re
import sys

BAT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "run-checks.bat")


def main():
    raw = open(BAT, "rb").read()
    text = raw.decode("utf-8")
    total = len(re.findall(r"^echo \[\d+/\d+\]", text, re.M))
    if total == 0:
        sys.exit("no numbered blocks found in " + BAT)
    text = re.sub(r"\[(\d+)/\d+\]", lambda m: "[%s/%d]" % (m.group(1), total), text)
    text = re.sub(r"ALL \d+ CHECKS PASSED", "ALL %d CHECKS PASSED" % total, text)
    open(BAT, "wb").write(text.encode("utf-8"))
    print("run-checks.bat: %d numbered blocks; denominators updated" % total)


if __name__ == "__main__":
    main()
```

- [ ] **Step 5: 挂进门禁**

`run-checks.bat` 第 401 行（文档一致性检查的 `set /a TOTAL+=1`）之后插入：

```bat
echo Compiling VersionCheck...
"%JAVAC%" -encoding UTF-8 -cp out -d out tools\VersionCheck.java >nul 2>nul
echo [93/224] Checking version consistency (pom / README / CHANGELOG / scm tag)...
"%JRUN%" -cp out VersionCheck . || set /a FAILED+=1
set /a TOTAL+=1
```

新块的编号先照抄 `[93/224]`，然后运行 `python tools/gate-renumber.py` 把所有分母改成真实块数。接着：

```bash
python tools/run-checks.py --single VersionCheck
```

预期：PASS。如果提示不在清单里，检查插入位置是否在 `:chk` 子例程之前。

- [ ] **Step 6: 接入快检**

`tools/quick-checks.py`：

第 54–59 行的 `NONJAVA_MAP` 列表里追加三项（放在 `("docs/generated", ...)` 之后）：

```python
    ("README.md", {"VersionCheck"}),
    ("CHANGELOG.md", {"VersionCheck"}),
    ("pom.xml", {"VersionCheck"}),
```

第 116 行的元组加上 `"VersionCheck"`：

```python
                    or a in ("DocSnippetCheck", "CatalogGen", "CompositeBoundaryCheck", "VersionCheck"):
```

`tools/run-checks.py` 第 16 行和第 89 行的注释里写死了具体项数，改成不带数字的说法（例如「与 bat 清单同数」）。

验证：

```bash
python tools/quick-checks.py --files pom.xml --list-only
python tools/quick-checks.py --files README.md --list-only
```

预期：两处的检查列表里都出现 `VersionCheck`（后者还会带上 `DocSnippetCheck`、`SampleCodeCheck`）。

---

### Task 3: `tools/release.py`，一条命令发布

**Files:**
- Create: `tools/release.py`
- Modify: `package-jar.bat`（整体替换为薄包装）、`tools/make-central-bundle.py:52` 与 `61-67`、`pom.xml` 的 `<resources>`（第 72–79 行附近）

**Interfaces:**
- Consumes: `run-checks.py` 的 `find_java()`、`EXE`；`tools/VersionCheck.java`；`tools/make-central-bundle.py`。
- Produces（命令行）：`check`、`bump <版本号>`、`package`、`build [--skip-sign]`、`<版本号> [--skip-sign]`、`verify <版本号>`。Python 内部函数：`package()` 返回主 jar 路径；`accept_jar(jar_path, resource_names)` 资源与类路径验收，失败抛 `SystemExit`。

背景事实（实现时不要偏离）：

- 现有 `package-jar.bat` 只把 `messages*.properties` 拷进 jar，漏了 `pinyin.txt`。`PinyinTable` 在运行期用类加载器读它，读不到就静默降级成空表。Maven Central 上的 1.11.0 jar 因此缺这个文件，`AstMentions` 的拼音匹配对使用方不生效。新的打包必须拷 `src/org/swelement/resources/` 下的**全部**文件，并在验收里断言。
- 打包后的冒烟要覆盖会读资源文件的类，所以冒烟清单在原来的三项上加 `PinyinTable`。

- [ ] **Step 1: 写 `release.py` 的验收函数，先拿旧 jar 验证它能抓到缺陷**

创建 `tools/release.py`，先只放文件头、工具函数和 `accept_jar`：

```python
#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""一条命令发布（开发规范 §14.1；决策日志 D27 裁定 4）。

用法（仓库根目录执行）：
    python tools/release.py check                  版本一致性（门禁的 VersionCheck）
    python tools/release.py bump <版本号>            改 pom / README / CHANGELOG 的版本号
    python tools/release.py package                只打主 jar
    python tools/release.py build [--skip-sign]    package + make-central-bundle.py 出 bundle
    python tools/release.py <版本号> [--skip-sign]  还没 bump 就先 bump，然后 build
    python tools/release.py verify <版本号>          发布后核对 Maven Central，并提示打 tag

签名需要环境变量 CENTRAL_GPG_PASSPHRASE。上传 Central Portal 和点 Publish 是手工步骤，
脚本只在最后打印。bump 和 build 都不提交、不推送。
"""
import argparse
import datetime
import importlib.util
import os
import re
import shutil
import subprocess
import sys
import zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
ARTIFACT = "swing-element-ui"
EXCLUDE_SUBSTRINGS = ("src/test/java", "src/org/swelement/demo", "src/org/swelement/agent")
RESOURCES = os.path.join("src", "org", "swelement", "resources")
DIST = os.path.join(ROOT, "dist")
# 打包后「只用这个 jar」跑的自检。PinyinTable 必须在列：它读 jar 内资源，
# 1.11.0 的 jar 漏了 pinyin.txt 而当时的冒烟清单没覆盖到。
JAR_SMOKE = ("org.swelement.core.theme.ThemeManager", "org.swelement.ui.AstTag",
             "org.swelement.ui.AstQrCode", "org.swelement.framework.util.PinyinTable")


def fail(msg, code=1):
    print("ERROR: " + msg)
    sys.exit(code)


def load_run_checks():
    """复用 tools/run-checks.py 的 find_java()（文件名带连字符不能直接 import）。"""
    spec = importlib.util.spec_from_file_location("run_checks_mod", os.path.join(HERE, "run-checks.py"))
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


def run(cmd, **kw):
    """静默执行；失败时回显输出的最后几行并以退出码 1 结束。"""
    proc = subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                          universal_newlines=True, errors="replace", **kw)
    if proc.returncode != 0:
        for line in (proc.stdout or "").strip().splitlines()[-15:]:
            print("    | " + line)
        fail("command failed: " + " ".join(os.path.basename(c) for c in cmd[:3]))


def accept_jar(jar_path, resource_names):
    """jar 验收：不含测试、demo、agent 的类；src 资源目录下的每个文件都在 jar 里。"""
    with zipfile.ZipFile(jar_path) as zf:
        names = zf.namelist()
    classes = [n for n in names if n.endswith(".class")]
    for bad in ("Test.class", "/demo/", "/agent/"):
        hits = [n for n in classes if bad in n]
        if hits:
            fail("jar contains forbidden classes (%s): %s" % (bad, hits[0]))
    missing = [n for n in resource_names if "org/swelement/resources/" + n not in names]
    if missing:
        fail("jar is missing resources: " + ", ".join(missing))
    return len(classes)
```

验证它能抓到真实缺陷：

```bash
mkdir -p tmp-scratch/release && cp dist/swing-element-ui-1.11.0.jar tmp-scratch/release/old.jar
python -c "import sys; sys.path.insert(0,'tools'); import release; print(release.accept_jar('tmp-scratch/release/old.jar', ['pinyin.txt']))"
echo "exit=$?"
```

预期：`ERROR: jar is missing resources: pinyin.txt`，`exit=1`。这是 Central 上那个 jar 的真实缺陷。

- [ ] **Step 2: 补上 `check`、`bump`、`package`、`build`、`verify`**

在 `release.py` 末尾追加（`import urllib.request` 加到文件头的 import 里）：

```python
def rewrite(path, fn):
    """按字节读写、保留原换行符地改文本文件；fn 接收 LF 文本、返回新文本。"""
    raw = open(path, "rb").read()
    nl = "\r\n" if b"\r\n" in raw[:4000] else "\n"
    text = raw.decode("utf-8").replace("\r\n", "\n")
    open(path, "wb").write(fn(text).replace("\n", nl).encode("utf-8"))


def replace_once(text, old, new):
    if text.count(old) < 1:
        fail("expected text not found: " + old)
    return text.replace(old, new, 1)


def pom_version():
    with open(os.path.join(ROOT, "pom.xml"), encoding="utf-8") as fh:
        for line in fh:
            if "<dependencies>" in line:
                break
            m = re.match(r"^    <version>([^<]+)</version>", line)
            if m:
                return m.group(1).strip()
    return None


def check():
    """编译并运行门禁的 VersionCheck（版本一致性的单一实现）。"""
    out = os.path.join(ROOT, "out")
    if not os.path.exists(os.path.join(out, "VersionCheck.class")):
        os.makedirs(out, exist_ok=True)
        rc = load_run_checks()
        run([rc.JAVAC, "-encoding", "UTF-8", "-d", out, os.path.join(HERE, "VersionCheck.java")])
        java = rc.JAVA
    else:
        java = load_run_checks().JAVA
    run([java, "-cp", out, "VersionCheck", ROOT])


def bump(version):
    if not re.match(r"^\d+\.\d+\.\d+$", version):
        fail("version must look like 1.16.0, got: " + version)
    dirty = subprocess.run(["git", "status", "--porcelain"], stdout=subprocess.PIPE,
                           universal_newlines=True, cwd=ROOT).stdout.strip()
    if dirty:
        fail("working tree is not clean; commit or stash first:\n" + dirty)
    old = pom_version()
    if old == version:
        print("already at " + version)
        return
    if old is None:
        fail("cannot read project version from pom.xml")
    today = datetime.date.today().isoformat()

    def edit_pom(t):
        t = replace_once(t, "    <version>%s</version>" % old, "    <version>%s</version>" % version)
        return replace_once(t, "<tag>v%s</tag>" % old, "<tag>v%s</tag>" % version)

    def edit_readme(t):
        return replace_once(t, "    <version>%s</version>" % old, "    <version>%s</version>" % version)

    def edit_changelog(t):
        marker = "## [未发布]"
        i = t.index(marker)            # 第一个 [未发布] 就是当前版本段
        return t[:i] + "## [未发布]\n\n## [%s] —— %s" % (version, today) + t[i + len(marker):]

    rewrite(os.path.join(ROOT, "pom.xml"), edit_pom)
    rewrite(os.path.join(ROOT, "README.md"), edit_readme)
    rewrite(os.path.join(ROOT, "CHANGELOG.md"), edit_changelog)
    check()
    print("bumped %s -> %s" % (old, version))
    print("pom api.diff.baseline 没有自动改：请确认它是上一个已发布版本。")
    print("下一步：全量门禁通过后提交，提交信息可用  chore(release): bump version to %s" % version)


def package():
    check()
    version = pom_version()
    rc = load_run_checks()
    jar_tool = os.path.join(os.path.dirname(rc.JAVAC), "jar" + rc.EXE)
    if not os.path.isfile(jar_tool):
        jar_tool = shutil.which("jar")
    if not jar_tool:
        fail("jar tool not found next to javac nor on PATH")
    if os.path.isdir(DIST):
        shutil.rmtree(DIST)
    classes = os.path.join(DIST, "classes")
    os.makedirs(classes)

    sources = []
    for dirpath, _dirs, files in os.walk(os.path.join(ROOT, "src")):
        for name in files:
            if not name.endswith(".java"):
                continue
            rel = os.path.relpath(os.path.join(dirpath, name), ROOT).replace(os.sep, "/")
            if any(sub in rel for sub in EXCLUDE_SUBSTRINGS):
                continue
            sources.append(rel)
    if not sources:
        fail("no sources collected from src/")
    sources.sort()
    argfile = os.path.join(DIST, "sources.txt")
    with open(argfile, "w", encoding="ascii", newline="\n") as fh:
        fh.write("\n".join(sources) + "\n")
    print("Compiling %d sources (excluding test/demo/agent)..." % len(sources))
    proc = subprocess.run([rc.JAVAC, "-encoding", "UTF-8", "-d", classes, "@" + argfile],
                          stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                          universal_newlines=True, errors="replace", cwd=ROOT)
    if proc.returncode != 0:
        print("  retry with --release 8")
        run([rc.JAVAC, "-encoding", "UTF-8", "--release", "8", "-d", classes, "@" + argfile], cwd=ROOT)

    res_src = os.path.join(ROOT, RESOURCES)
    res_dst = os.path.join(classes, "org", "swelement", "resources")
    os.makedirs(res_dst, exist_ok=True)
    resource_names = sorted(os.listdir(res_src))
    for name in resource_names:            # 全部资源：properties 之外还有 pinyin.txt
        shutil.copy2(os.path.join(res_src, name), os.path.join(res_dst, name))

    manifest = os.path.join(DIST, "manifest.mf")
    with open(manifest, "w", encoding="ascii", newline="\r\n") as fh:
        fh.write("Implementation-Title: Swing Element UI\r\n"
                 "Implementation-Version: %s\r\n"
                 "Specification-Title: swing-element-ui\r\n"
                 "Specification-Version: %s\r\n"
                 "Automatic-Module-Name: org.swelement\r\n"
                 "Build-Jdk-Spec: 1.8\r\n\r\n" % (version, version))
    jar_path = os.path.join(DIST, "%s-%s.jar" % (ARTIFACT, version))
    run([jar_tool, "cfm", jar_path, manifest, "-C", classes, "."])

    n = accept_jar(jar_path, resource_names)
    for cls in JAR_SMOKE:
        run([rc.JAVA, "-ea", "-cp", jar_path, cls], cwd=ROOT)
    print("Packaging OK: %s (%d classes, %d bytes)" % (jar_path, n, os.path.getsize(jar_path)))
    return jar_path


def build(skip_sign):
    jar_path = package()
    cmd = [sys.executable, os.path.join(HERE, "make-central-bundle.py")]
    if skip_sign:
        cmd.append("--skip-sign")
    proc = subprocess.run(cmd, cwd=ROOT)
    if proc.returncode != 0:
        fail("make-central-bundle.py failed")
    version = pom_version()
    print("-" * 60)
    if skip_sign:
        print("演练完成（未签名）：" + os.path.join(DIST, "central-bundle.zip"))
    else:
        print("bundle 已生成：" + os.path.join(DIST, "central-bundle.zip"))
        print("接下来的手工步骤：")
        print("  1. 上传到 https://central.sonatype.com/publishing/publishing")
        print("  2. 在页面上点 Publish（不点不会发布）")
        print("  3. python tools/release.py verify " + version)
    print("-" * 60)


def verify(version):
    url = "https://repo1.maven.org/maven2/io/github/liuxiaocy/%s/maven-metadata.xml" % ARTIFACT
    import urllib.request
    with urllib.request.urlopen(url, timeout=30) as resp:
        xml = resp.read().decode("utf-8")
    versions = re.findall(r"<version>([^<]+)</version>", xml)
    if version not in versions:
        fail("%s 还不在 Maven Central 上（发布后同步需要几分钟到几十分钟，可稍后重试）" % version, 2)
    print("Maven Central 上已有 " + version)
    tag = "v" + version
    exists = subprocess.run(["git", "tag", "-l", tag], stdout=subprocess.PIPE,
                            universal_newlines=True, cwd=ROOT).stdout.strip()
    if not exists:
        print("还没有打 tag。执行：")
        print("  git tag %s && git push origin %s" % (tag, tag))
        print("然后把 pom 的 api.diff.baseline 更新为 %s。".decode("utf-8") if False else
              "然后把 pom 的 api.diff.baseline 更新为 %s。" % version)


def main():
    ap = argparse.ArgumentParser(description="Swing Element UI release helper")
    ap.add_argument("command", nargs="?", help="check | bump | package | build | verify | <版本号>")
    ap.add_argument("arg", nargs="?", help="bump / verify 的版本号")
    ap.add_argument("--skip-sign", action="store_true", help="跳过 gpg 签名，只做本地演练")
    args = ap.parse_args()
    os.chdir(ROOT)
    cmd = args.command
    if cmd == "check":
        check()
    elif cmd == "bump":
        if not args.arg:
            fail("usage: python tools/release.py bump <版本号>", 2)
        bump(args.arg)
    elif cmd == "package":
        package()
    elif cmd == "build":
        build(args.skip_sign)
    elif cmd == "verify":
        if not args.arg:
            fail("usage: python tools/release.py verify <版本号>", 2)
        verify(args.arg)
    elif cmd and re.match(r"^\d+\.\d+\.\d+$", cmd):
        bump(cmd)
        build(args.skip_sign)
    else:
        ap.print_help()
        sys.exit(2)


if __name__ == "__main__":
    main()
```

注意：`verify` 里「然后把 pom 的 api.diff.baseline 更新为 …」那一行直接写成 `print("然后把 pom 的 api.diff.baseline 更新为 %s。" % version)`，不要照抄上面那个含 `if False` 的表达式。

- [ ] **Step 3: `package-jar.bat` 改成薄包装**

整个文件（CRLF、纯 ASCII）替换为：

```bat
@echo off
rem ---- Thin wrapper: packaging lives in tools\release.py (single implementation).
rem ---- Output: dist\swing-element-ui-<version>.jar (zero runtime deps).
rem ---- Needs Python 3 on PATH. Keep this file pure ASCII and CRLF.
cd /d "%~dp0"
python "%~dp0tools\release.py" package
exit /b %errorlevel%
```

- [ ] **Step 4: `tools/make-central-bundle.py` 去掉写死路径**

第 52 行 `JAVA8_BIN = r"C:\Program Files\Java\jdk1.8.0_311\bin"  # 与 package-jar.bat 同一 JDK` 替换为：

```python
# JDK 工具目录：复用 tools/run-checks.py 的 find_java()（JAVA8_HOME → JAVA8 → JAVA_HOME →
# %ProgramFiles%\Java\jdk1.8* → PATH），不再写死带版本号的绝对路径。
_spec = importlib.util.spec_from_file_location(
    "run_checks_mod", os.path.join(os.path.dirname(os.path.abspath(__file__)), "run-checks.py"))
_rc = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(_rc)
JAVA8_BIN = os.path.dirname(_rc.JAVA)
```

文件头的 import 里加上 `import importlib.util`。`find_tool`（第 61–67 行）里的 `name + ".exe"` 改为 `name + _rc.EXE`，第 184 行报错信息里的 `% JAVA8_BIN` 保持不变（变量名没变）。

- [ ] **Step 5: pom 的资源声明收进 `*.txt`**

`pom.xml` 的 `<resources>` 段里：

```xml
                    <includes>
                        <include>**/*.properties</include>
                        <include>**/*.txt</include>
                    </includes>
```

并在该 `<resource>` 上方的注释里补一句：`PinyinTable 运行期读取 org/swelement/resources/pinyin.txt，Maven 产物也必须带上它。`

- [ ] **Step 6: 验证打包与 bundle**

```bash
python tools/release.py check
python tools/release.py build --skip-sign
unzip -l dist/swing-element-ui-1.15.0.jar | grep -E "pinyin.txt|resources/"
unzip -l dist/central-bundle.zip | tail -16
cmd //c package-jar.bat
```

预期：
- `check` 打印 `VersionCheck OK: ...`。
- `build --skip-sign` 依次打印编译、`Packaging OK: ...`、bundle 自检通过、`演练完成（未签名）`。
- jar 里能看到 `org/swelement/resources/pinyin.txt` 和三个 properties。
- bundle 是 12 个条目。
- `package-jar.bat` 通过包装得到同样的 `Packaging OK`。

- [ ] **Step 7: 在临时工作树里验证 `bump`，不碰主工作区**

`bump` 要求工作树干净，而主工作区此时有未提交的改动。在 `tmp-scratch/`（已被忽略）里建一个临时工作树，把三个未提交的脚本拷进去并做一个临时提交，让它是干净的：

```bash
mkdir -p tmp-scratch/release
git worktree add --detach tmp-scratch/wt-release HEAD
cp tools/release.py tools/run-checks.py tools/VersionCheck.java tmp-scratch/wt-release/tools/
git -C tmp-scratch/wt-release add -A && git -C tmp-scratch/wt-release commit -q -m wip
python tmp-scratch/wt-release/tools/release.py bump 9.9.9
git -C tmp-scratch/wt-release diff --stat
git -C tmp-scratch/wt-release diff pom.xml README.md | grep '^[+-]' | grep -v '^+++\|^---'
head -5 tmp-scratch/wt-release/CHANGELOG.md
git worktree remove --force tmp-scratch/wt-release
```

`release.py` 以自身所在目录推仓库根，所以在临时工作树里运行时改的是那里的文件。预期：`pom.xml` 改了工程版本和 `<tag>v9.9.9</tag>`，`README.md` 的引入版本变成 `9.9.9`，`CHANGELOG.md` 头部变成一个新的空 `## [未发布]` 紧跟 `## [9.9.9] —— <今天>`。`api.diff.baseline` 没变。那个临时提交随工作树一起删除，不进 main 的历史。

---

### Task 4: pom 的 manifest 与 API 对比基线

**Files:**
- Modify: `pom.xml`（`<build><plugins>` 里新增 `maven-jar-plugin`；`api-diff` profile 的 `oldVersion` 与两个开关）

**Interfaces:**
- Produces: `mvn package` 产出的 jar 带与 `release.py` 相同的 manifest 条目；`mvn -Papi-diff compile` 的对比基线取自 `api.diff.baseline`，出现变更即失败。

- [ ] **Step 1: 加 `maven-jar-plugin`**

在 `pom.xml` 的 `<plugins>` 里、`maven-compiler-plugin` 之前插入：

```xml
            <!-- manifest 与 tools/release.py 写出的条目保持一致：
                 Automatic-Module-Name 供 JPMS 消费方，版本条目供排查。 -->
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-jar-plugin</artifactId>
                <version>3.4.1</version>
                <configuration>
                    <archive>
                        <manifestEntries>
                            <Implementation-Title>Swing Element UI</Implementation-Title>
                            <Specification-Title>swing-element-ui</Specification-Title>
                            <Automatic-Module-Name>org.swelement</Automatic-Module-Name>
                            <Build-Jdk-Spec>1.8</Build-Jdk-Spec>
                        </manifestEntries>
                        <addDefaultImplementationEntries>true</addDefaultImplementationEntries>
                        <addDefaultSpecificationEntries>true</addDefaultSpecificationEntries>
                    </archive>
                </configuration>
            </plugin>
```

- [ ] **Step 2: japicmp 基线改用属性，并打开「有变更即失败」**

`api-diff` profile 里：

```xml
                            <oldVersion>
                                <dependency>
                                    <groupId>${project.groupId}</groupId>
                                    <artifactId>${project.artifactId}</artifactId>
                                    <version>${api.diff.baseline}</version>
                                </dependency>
                            </oldVersion>
```

`<parameter>` 段改为：

```xml
                            <parameter>
                                <onlyModified>false</onlyModified>
                                <breakBuildOnModifications>true</breakBuildOnModifications>
                                <breakBuildOnBinaryIncompatibleModifications>true</breakBuildOnBinaryIncompatibleModifications>
                                <breakBuildOnSourceIncompatibleModifications>true</breakBuildOnSourceIncompatibleModifications>
                                <htmlOutputFile>${project.build.directory}/api-diff.html</htmlOutputFile>
                            </parameter>
```

同时把 profile 上方的注释从「用法：mvn -Papi-diff compile（需先 mvn install 旧版到本地仓）」改成「用法：mvn -Papi-diff compile（基线取 api.diff.baseline，须是 Maven Central 上已发布的版本）」。

- [ ] **Step 3: 用本机的 Maven 离线验证**

Maven 在 `D:\Program Files\apache-maven-3.10.0`，不在 PATH 上。`JAVA_HOME` 已指向 JDK 8。

```bash
export MVN="/d/Program Files/apache-maven-3.10.0/bin/mvn.cmd"
python -c "import xml.etree.ElementTree as E; E.parse('pom.xml'); print('pom.xml well-formed')"
# pom 的输出目录是 out/ 和 target/：在临时工作树里跑 Maven，不碰本检出的 out/
git worktree add --detach tmp-scratch/wt-mvn HEAD
cp pom.xml tmp-scratch/wt-mvn/pom.xml
"$MVN" -o -B -q -f tmp-scratch/wt-mvn/pom.xml -DskipTests package 2>&1 | tail -15
unzip -p tmp-scratch/wt-mvn/target/swing-element-ui-1.15.0.jar META-INF/MANIFEST.MF
unzip -l tmp-scratch/wt-mvn/target/swing-element-ui-1.15.0.jar | grep -c "pinyin.txt"
```

`-f` 让 Maven 以临时工作树为项目根，`out/`、`target/` 都落在那里。预期：
- XML 格式正确。
- `package` 成功（ `-q` 静默；如果因为本地仓库缺某个插件而离线失败，去掉 `-o` 联网重试一次，并把输出末尾记下来）。
- manifest 里出现 `Automatic-Module-Name: org.swelement`、`Implementation-Version: 1.15.0`、`Specification-Version: 1.15.0`。
- jar 里有 `pinyin.txt`（计数为 1）。

再对比两种构建的类集合是否一致：

```bash
python - <<'EOF'
import zipfile
a = set(n for n in zipfile.ZipFile('dist/swing-element-ui-1.15.0.jar').namelist() if n.endswith('.class'))
b = set(n for n in zipfile.ZipFile('tmp-scratch/wt-mvn/target/swing-element-ui-1.15.0.jar').namelist() if n.endswith('.class'))
print('release.py only:', len(a - b), 'maven only:', len(b - a))
print('sample maven-only:', sorted(b - a)[:5])
EOF
```

预期：两边只差极少数类（例如 Maven 多带内部类或 `module-info`）。如果 `maven only` 里有 `demo`、`agent` 或 `Test` 相关的类，说明 pom 的 excludes 没生效，要查。

API 对比只做一次观察，不要求通过：

```bash
"$MVN" -o -B -q -f tmp-scratch/wt-mvn/pom.xml -Papi-diff compile 2>&1 | tail -25
ls -la tmp-scratch/wt-mvn/target/api-diff.html 2>/dev/null
git worktree remove --force tmp-scratch/wt-mvn
```

预期要么生成 `target/api-diff.html` 并因存在变更而构建失败（基线 1.11.0 到当前版本之间本来就有很多改动），要么因为本地仓库没有 1.11.0 的构件而解析失败。两种结果都记下输出末尾，写进任务汇报。这个 profile 之后在 CI 里先以观察模式运行（任务 5）。

---

### Task 5: CI 矩阵修复

**Files:**
- Modify: `.github/workflows/ci.yml`（整体重写）

**Interfaces:**
- Consumes: `tools/run-checks.py`（`--all`、`--junit`）。
- 说明：仓库现在只有 gitee 远端，没有 GitHub 远端。CI 文件放在 `.github/`，所以要让它跑起来必须把镜像推到 GitHub。推送 GitHub 需要用户的凭据，属于对外操作，**执行前先向用户确认**。

- [ ] **Step 1: 重写 `ci.yml`**

```yaml
# 持续集成（开发规范 §14.2）。GitHub Actions 语法；Gitee Go 开启 Actions 兼容时可直接生效。
#
# 矩阵口径：
# - JDK 8 + Windows 跑全量门禁（像素断言按 JDK 8 字体栅格校准，是行为基准）；
# - JDK 11 / 17 / 21 与 Linux 只跑「编译 + JUnit 数据层」——现代运行时兼容冒烟；
# - macOS 用 Apple Silicon runner（macos-13 已于 2025-12-04 退役）+ Zulu 8，首次跑绿之前
#   只观察不阻断；
# - Maven 任务验证 pom：能打包、manifest 与发布 jar 一致、资源齐全；API 对比先出报告不阻断。
name: CI
on: [push, pull_request]

jobs:
  checks:
    strategy:
      fail-fast: false
      matrix:
        include:
          - os: windows-latest
            java: '8'
            suite: full
          - os: windows-latest
            java: '11'
            suite: junit
          - os: windows-latest
            java: '17'
            suite: junit
          - os: windows-latest
            java: '21'
            suite: junit
          - os: ubuntu-latest
            java: '8'
            suite: junit
          - os: ubuntu-latest
            java: '17'
            suite: junit
          - os: macos-15
            java: '8'
            suite: junit
            distribution: zulu
            experimental: true
    runs-on: ${{ matrix.os }}
    continue-on-error: ${{ matrix.experimental == true }}
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: ${{ matrix.distribution || 'temurin' }}
          java-version: ${{ matrix.java }}
      - name: Build
        shell: bash
        run: |
          PY=python3
          python -c "import sys" >/dev/null 2>&1 && PY=python
          mkdir -p out/org/swelement/resources
          find src -name "*.java" > out/sources.txt
          javac -encoding UTF-8 -d out @out/sources.txt || javac -encoding UTF-8 --release 8 -d out @out/sources.txt
          cp src/org/swelement/resources/* out/org/swelement/resources/
      - name: Full checks (JDK 8)
        if: matrix.suite == 'full'
        shell: bash
        run: |
          PY=python3
          python -c "import sys" >/dev/null 2>&1 && PY=python
          $PY tools/run-checks.py --all
      - name: JUnit data layer
        if: matrix.suite == 'junit'
        shell: bash
        run: |
          PY=python3
          python -c "import sys" >/dev/null 2>&1 && PY=python
          $PY tools/run-checks.py --junit

  maven:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'
      - name: Package with Maven
        run: mvn -B -DskipTests package
      - name: Manifest and resources parity
        run: |
          unzip -p target/swing-element-ui-*.jar META-INF/MANIFEST.MF | grep -E "Automatic-Module-Name: org.swelement|Implementation-Version"
          unzip -l target/swing-element-ui-*.jar | grep "org/swelement/resources/pinyin.txt"
      - name: API diff against last release (report only)
        run: mvn -B -Papi-diff compile || echo "::warning::API diff found changes or could not run; see the api-diff artifact"
      - uses: actions/upload-artifact@v4
        if: always()
        with:
          name: api-diff
          path: target/api-diff.html
          if-no-files-found: ignore
```

- [ ] **Step 2: 本地能验证的部分**

```bash
python -c "import yaml" 2>/dev/null && python -c "import yaml; yaml.safe_load(open('.github/workflows/ci.yml', encoding='utf-8')); print('ci.yml parses')" || echo "PyYAML not installed; skip local parse"
git diff --stat .github/workflows/ci.yml
```

`on: [push, pull_request]` 里的 `on` 会被 PyYAML 解析成布尔值 `True`，这是 YAML 1.1 的已知行为，不影响 GitHub Actions，不用处理。

- [ ] **Step 3: 推送 GitHub 镜像（需要用户确认）**

向用户说明并征得同意后执行：

```bash
git remote add github https://github.com/Liuxiaocy/swing-element-ui.git
git push github main
```

如果本机没有 GitHub 凭据，推送会要求登录。登录由用户完成，不要代替用户输入凭据。推送后请用户在 `https://github.com/Liuxiaocy/swing-element-ui/actions` 查看结果，或用 `gh run list -R Liuxiaocy/swing-element-ui`（如果装了 `gh`）。把失败的任务名和日志末尾记下来，逐个修。

已知需要观察的点：
- Windows 的全量门禁任务：`python` 探测是否生效、`run-checks.py --all` 在 runner 的字体环境下是否有像素断言失败。
- macOS：Zulu 8 是否能在 `macos-15` 上装上；JUnit 是否通过。第一次不通过不阻塞，但要记录原因。
- Maven 任务：`maven-jar-plugin` 的 manifest、`api-diff` 的报告是否生成。

- [x] **Step 4: 第一次全绿之后换徽章**（2026-12-07 执行：提交 `eaae261c` 在 GitHub 上八个作业全部通过）

`README.md` 第 12 行的固定图片徽章换成实时状态：

```markdown
[![CI](https://github.com/Liuxiaocy/swing-element-ui/actions/workflows/ci.yml/badge.svg)](https://github.com/Liuxiaocy/swing-element-ui/actions/workflows/ci.yml)
```

如果到本计划结束时 CI 还没有跑绿，这一步不做，并在汇报里说明徽章仍是固定图片。

---

### Task 6: 文档对齐、全量门禁、提交

**Files:**
- Modify: `docs/superpowers/specs/component-design-guidelines.md`（§9.3、§14 标题与最后一条）、`CONTRIBUTING.md`（第 9 行的悬空引用，新增「发布」小节）、`docs/decision-log.md`（D27 末尾加落地记录）、`CHANGELOG.md`（`[未发布]` 下加一条）

- [ ] **Step 1: 规范正文**

`component-design-guidelines.md`：

- 标题 `## 14. 发布与 CI（2026-12-07 新增，迁移中）` 改为 `## 14. 发布与 CI（2026-12-07 新增，生效）`。
- §14.1 删除这一条：`- 迁移中：\`release.py\` 落地之前（整改批次一），发布仍按 \`docs/decision-log.md\` D25 记录的手工步骤。`
- §14.1 第一条改为：`- 用一条命令发布：\`python tools/release.py <版本号>\`。它先改版本号（pom、README、CHANGELOG），再干净编译、打 jar（带全部资源文件）、出 sources 和 javadoc jar、签名、生成校验和、打包、本地校验。上传 Central Portal 和点 Publish 是手工步骤，脚本会打印出来；发布后用 \`python tools/release.py verify <版本号>\` 核对。`
- §9.3 里 `出现破坏性变更时构建必须失败。迁移中：对比开关在整改批次一打开。` 改为 `出现破坏性变更时该 profile 的构建失败。CI 上先以只出报告的方式运行它，存量差异分诊之后再转为阻断。`

- [ ] **Step 2: CONTRIBUTING**

第 9 行末尾的 `见 README「构建」节` 改为 `见下文「构建与验证」`。在「## 提交规范」之前插入：

```markdown
## 发布

发布用一条命令（开发规范 §14.1），细节见 `docs/decision-log.md` D27：

```
python tools/release.py <版本号>            # 改版本号 + 打包 + 签名 + 出 bundle
python tools/release.py build --skip-sign  # 只演练，不签名
python tools/release.py verify <版本号>    # 上传并 Publish 之后核对
```

签名需要环境变量 `CENTRAL_GPG_PASSPHRASE`。上传到 Central Portal 和点 Publish 是手工步骤。门禁里的 `VersionCheck` 保证 pom、README、CHANGELOG 的版本号和 scm tag 一致；改版本号只用 `release.py bump`。
```

- [ ] **Step 3: 决策日志与 CHANGELOG**

`docs/decision-log.md` 的 D27 末尾追加一段：

```markdown
**D27 裁定 4 的落地记录（2026-12-07）**：发布固化为 `python tools/release.py <版本号>`，打包逻辑从 `package-jar.bat` 移入 `release.py`（bat 变成薄包装），出 bundle 仍用 `tools/make-central-bundle.py`。顺带修掉一个发布缺陷：此前打包只拷 `messages*.properties`，`PinyinTable` 运行期要读的 `pinyin.txt` 没进 jar，已发布的 1.11.0 因此拼音匹配静默失效；新的打包拷全部资源文件，并在验收里断言。JDK 8 的探测统一为 JAVA8_HOME → JAVA8 → JAVA_HOME（须为 1.8）→ `%ProgramFiles%\Java\jdk1.8*` → PATH，bat 和 Python 各有一个实现点（`tools/jdk8.bat`、`run-checks.py` 的 `find_java`），不再写死带版本号的绝对路径。
```

`CHANGELOG.md` 在 `## [未发布]` 下第一条位置插入：

```markdown
- **chore(release,ci): 发布固化为一条命令 + 修掉发布 jar 缺 pinyin.txt 的缺陷**——新增 `tools/release.py`
  （check / bump / package / build / verify，打包逻辑从 `package-jar.bat` 移入，bat 变薄包装）；
  **修复**：打包只拷 `messages*.properties`，`PinyinTable` 运行期读取的 `pinyin.txt` 没进 jar，
  已发布的 1.11.0 拼音匹配静默失效——现在拷全部资源文件并在验收里断言，pom 的资源声明同步收进
  `*.txt`；脚本不再写死 `jdk1.8.0_311`，JDK 8 探测统一为 JAVA8_HOME → JAVA8 → JAVA_HOME →
  `%ProgramFiles%\Java\jdk1.8*` → PATH；门禁新增 `VersionCheck`（pom / README / CHANGELOG / scm tag
  版本一致，基线不等于工程版本）与 `tools/gate-renumber.py`；pom 补 manifest 条目、japicmp 基线改用
  `api.diff.baseline` 并打开有变更即失败；CI 矩阵修复（Python 探测、`macos-13` 换 `macos-15`、加 Linux、
  加 Maven 校验任务）。
```

- [ ] **Step 4: 全量门禁**

```bash
python tools/run-checks.py 2>&1 | tail -6
```

约 9 分钟，后台运行。预期最后一行是 `ALL N CHECKS PASSED`（N 是改完之后的真实项数，比之前多 1）。有失败就修，修完重跑。

- [ ] **Step 5: 提交**

门禁通过后分两次提交。第一次是脚本与门禁：

```bash
git add tools/jdk8.bat tools/VersionCheck.java tools/gate-renumber.py tools/release.py package-jar.bat \
  tools/make-central-bundle.py tools/run-checks.py tools/quick-checks.py tools/reverse-verify.py \
  build.bat run-checks.bat setup-idea.bat run-tests.bat run-visual.bat mcp-server/build-mcp.bat \
  src/org/swelement/agent/UiVerifyTool.java CONTRIBUTING.md docs/framework/ci.md mcp-server/README.md pom.xml
git commit -F- <<'EOF'
chore(release): 发布固化为一条命令并修掉发布 jar 缺 pinyin.txt——新增 tools/release.py、
VersionCheck 与 gate-renumber，打包逻辑移入 release.py（package-jar.bat 变薄包装），
拷全部资源文件并在验收里断言；脚本不再写死 JDK 路径（tools/jdk8.bat + find_java 统一探测链）；
pom 资源收进 *.txt、补 manifest 条目、japicmp 基线改用 api.diff.baseline
EOF
```

第二次是 CI 与文档：

```bash
git add .github/workflows/ci.yml docs/superpowers/specs/component-design-guidelines.md CONTRIBUTING.md docs/decision-log.md CHANGELOG.md
git commit -m "docs(standards,ci): 规范 §9.3/§14 转为生效、CONTRIBUTING 增发布小节、决策日志 D27 落地记录、CI 矩阵修复"
```

`CONTRIBUTING.md` 两次都有改动，第二次提交前确认它的改动都已进入暂存区。提交后执行 `git status --short`，预期为空。不要推送。

---

## 修订记录（执行中发现，2026-12-07）

执行本计划时发现计划本身的问题，已按下表处理；以仓库里的实际代码为准。

| 位置 | 问题 | 处理 |
|---|---|---|
| 任务 1 Step 1 | `tools/jdk8.bat` 的模板只扫 `%ProgramFiles%`，与 Python、Java 两个实现不等价 | 补 `ProgramFiles(x86)` 的扫描；Python 的 `JAVA_HOME` 候选也要求 javac |
| 任务 2 Step 1 | `VersionCheck` 的 CHANGELOG 循环在第一个标题（`## [未发布]`）就跳出，永远报找不到版本标题 | 跳过「未发布」再取版本标题 |
| 任务 2 Step 1 | 基线断言「不等于工程版本」会让发布之后的门禁一直红 | 改为「合法版本号且不高于工程版本」；工程版本也须是 `x.y.z` |
| 任务 2 Step 4 | `gate-renumber.py` 只改分母，新插入的块与后面的块编号重复 | 分子按顺序重排；块数与 `set /a TOTAL+=1` 行数不一致时报错、不写文件 |
| 任务 2 Step 6 | 三条快检映射会被前面的 `.md` 条目遮蔽 | README、CHANGELOG 条目放在 `.md` 条目之前；README 条目扩为 {VersionCheck, DocSnippetCheck}，否则改动 README 时会丢掉文档检查 |
| `run-checks.bat` | `AstMenu` 块缺 `set /a TOTAL+=1`（上次提交起就有），bat 打印的通过数少 1 | 补上 |
| 任务 3 Step 2 | 写 manifest 文件用了 `newline="\r\n"`，会写出双回车，JDK 8 的 `jar` 报无效头字段；`run()` 在成功时吞掉输出，与 Step 6「check 打印 VersionCheck OK」互斥 | 改为 `newline=""`；`check()` 回显输出 |
| 任务 3 Step 2（复审） | 编译失败时吞掉第一次 `javac` 的输出，并在 JDK 8 上做无意义的 `--release 8` 重试，真正的编译错误看不到；`verify()` 不处理网络异常；`bump()` 按顺序改三个文件，中途失败会留半成品 | 回显错误尾部、仅 JDK 9+ 才重试；网络异常给出提示；三个文件先全部算好再写；清空 `dist/` 之前加护栏 |
| 任务 4 Step 1 | `addDefaultImplementationEntries` 两项的嵌套层级不对，Maven 打包直接失败；默认的 Specification 条目只取 major.minor，与发布脚本的 manifest 不一致 | 移到 `<archive><manifest>` 下；显式写 `Specification-Version` |
| 任务 4 Step 2 | `api-diff` profile 没有绑定执行阶段，`mvn -Papi-diff compile` 从不执行对比；新版本指向编译阶段还不存在的 jar；`breakBuildOnModifications=true` 连新增方法也会失败 | 绑定到 compile；只对不兼容变更失败 |
| 任务 4 Step 2（修订后） | japicmp 0.21.2 的 `newVersion` 只接受 jar 文件（指向编译输出目录不行，省略也不行），也没有 `htmlOutputFile` 参数 | profile 里先把主 jar 绑到 compile 阶段打出；报告路径以插件的实际输出 `target/japicmp/` 为准 |
| 任务 5 Step 1 | 包校验的通配符会先抓到 javadoc jar；没有超时、权限收敛、去重；报告上传路径与实际不符 | 钉死主 jar；加 `timeout-minutes`、`permissions`、`concurrency`；上传路径改为 `target/japicmp/api-diff.html` |
| 任务 6 Step 2 | 「见下文『构建与验证』」指向不存在的章节 | 改指「开发流程」 |
| 任务 6 Step 5 | `CONTRIBUTING.md`、`docs/framework/ci.md`、`mcp-server/README.md` 被拆在两次提交里 | 文档全部放进第二次提交 |
| 任务 5 | CI 第一次真实运行暴露两层问题：Windows 四个格因 Python 工具的输出编码首跑即败；修掉之后全量门禁在 runner 上有 6 项失败（系统语言、默认字符集、JDK 8 的小版本），不是字体 | 七个 Python 脚本启动时把输出切到 UTF-8；`AstMessages` 的回落不随系统语言；五处自检改为不依赖机器的默认设置。记录见决策日志「落地记录 · API 差异项与 CI 首跑」和 CHANGELOG |
| 任务 5 Step 3 | macOS 格放在矩阵里做不到「不阻断」：runner 排不上被平台取消，整次运行被判失败 | 拆成独立的 `ci-macos.yml`，步骤不变 |


## 自检记录

- 规格覆盖：设计文档 §5「批次一 · 1」列了六件事——一条命令发布（任务 3）、pom 补 `Automatic-Module-Name` 与 japicmp 基线（任务 4）、README 只写已发布版本（由 `release.py bump` 和 `VersionCheck` 保证，发布 1.16.0 时落实）、版本一致性门禁（任务 2）、脚本改用环境变量（任务 1）、CI 恢复推送与矩阵修复（任务 5）。额外发现并纳入：发布的 jar 缺 `pinyin.txt`（任务 3）。
- 不在本计划内：把 README 的版本从 1.15.0 改成已发布的 1.11.0。批次一结束时会发布 1.16.0，届时 README 自然变成已发布版本；如果发布推迟，需要单独决定。
