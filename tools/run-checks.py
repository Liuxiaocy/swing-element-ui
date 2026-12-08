#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""run-checks 跨平台运行器（Windows/macOS/Linux 通用，2026-10-04 重写）。

取代旧版「写死 C:\\...\\java.exe」的沙箱专用实现。与 run-checks.bat 结果等价，并补齐
三件长期欠账（见 docs/enterprise-readiness-assessment.md M3-17 与 2026-10-04 盘点）：

  1. 依赖自动探测：JAVA8_HOME → JAVA8（旧目录约定）→ JAVA_HOME（须为 JDK 8）→
     %ProgramFiles%\\Java\\jdk1.8*（含 ProgramFiles(x86)）→ PATH 回退（打印 WARN）。
  2. --discover 动态发现：扫描 src/ 下含 ``static void selfCheck(`` 的类，与 bat
     清单 diff——新增组件的自检**不再依赖手工登记**（此前 AnimatedPopup/
     AstFilterBar/ShowcaseSections 长期漏跑即此因）。已知参数化入口（如
     ComponentShowcase --selfcheck）以特判表标注。
  3. --junit：编译 test/ 并跑 JUnitCore 全部测试（数据层单测体系入口）。

自检输出门（缺键/线程契约告警即失败）：AstMessages 缺键不再在 -ea 下断言，改为回落键名并
每键告警一次（行格式 `[WARN] AstMessages: …`，经 AstLog）；线程契约告警（`GlobalSwitch: `——自检在
非 EDT 上、有窗口显示时切主题/密度/语言）同罪。run_checked 在退出码之外逐行查 `AstMessages: ` 这个来源段（setLocale
监听器容错打印 `locale listener threw` 不算）——产品运行期宽容、自检跑到的路径上缺键按
构建期错误处理。

计数口径（W8-T2 收敛）：「检查」= run-checks.bat 的 [n/T] 编号段（call :chk
展开行与独立 java 校验行）；-version 探测、javac 编译行是前置步骤不计数——
parse_bat_commands() 返回条数与 bat 计数器 TOTAL 同源，两入口尾行
ALL N CHECKS PASSED 同数。前置不计数≠不受跟踪：编译步失败计入失败总数
（评审 I-1，对齐 bat `|| set /a FAILED+=1`），只是不进检查数 N。

用法：
    python tools/run-checks.py             # bat 清单全量（与 run-checks.bat 等价）
    python tools/run-checks.py --limit 5   # 冒烟
    python tools/run-checks.py --discover  # 仅输出动态发现与清单 diff
    python tools/run-checks.py --junit     # 仅编译并跑 JUnit
    python tools/run-checks.py --all       # bat 清单 + JUnit + discover 增量漏项
    python tools/run-checks.py --single org.swelement.ui.AstButton
                                          # 单项秒级回路：透传子进程退出码
                                          # （PASS=0/FAIL=1；类不在清单 → exit 2）
    python tools/run-checks.py --limit 3 --json
                                          # 结构化输出：stdout 仅最终 JSON 数组
                                          # [{idx,cmd,status,elapsed_ms,retries}]，进度行进 stderr
                                          #（retries=实际重试次数，Wave5 ①；0=一次通过未重试）
                                          #（--junit --json 为单元素数组，cmd=JUnitCore
                                          # 命令；--all --json 的 idx 跨段连续——junit/disc
                                          # 段起始偏移 = 前段累计长度，P2-2.3）

平台豁免（PLATFORM_SKIPS）：已知在特定平台环境性失败的自检（与组件自检「尽力断言」
同哲学——环境不可达时跳过而非误报）。豁免必须注明根因与备案出处。
"""
import json
import os
import re
import shlex
import subprocess
import sys
import time

# 输出编码与系统区域无关（2026-12-07 GitHub windows-latest 首跑实证）：stdout/stderr 被管道
# 或重定向接走时，Python 按系统区域选编码——英文 Windows 是 cp1252，第一条中文进度行
# （「bat 清单检查 …」/「JUnit: 编译 …」）就 UnicodeEncodeError，任何检查都没跑。本机
# 看不出来是因为全局设了 PYTHONUTF8=1/PYTHONIOENCODING=utf-8。统一按 UTF-8 输出，编不出
# 的字符替换成 ? 而不中断门禁（会打印中文的 tools/*.py 同此守卫）。
for _stream in (sys.stdout, sys.stderr):
    _stream.reconfigure(encoding="utf-8", errors="replace")

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
BAT = os.path.join(ROOT, "run-checks.bat")
TEST_DIR = os.path.join(ROOT, "test")
LIB_JUNIT = os.path.join(ROOT, "lib", "junit-4.13.2.jar")
LIB_HAMCREST = os.path.join(ROOT, "lib", "hamcrest-core-1.3.jar")

MISSING_KEY_MARK = "AstMessages: "   # 缺键告警行的来源段（"[WARN] AstMessages: …"，AstMessages.warnMissingKey）；ASCII，不受控制台编码影响
THREAD_CONTRACT_MARK = "GlobalSwitch: "     # 线程契约告警行（"[WARN] GlobalSwitch: …"）：自检在非 EDT 上、有窗口显示时切了主题/密度/语言；合法的演练自己接住 System.err
LISTENER_TOLERATED = "locale listener threw"   # AstMessages.setLocale 监听器容错告警（"[WARN] AstMessages: locale listener threw: …"，自检合法用例），不是缺键告警；ASCII

IS_WIN = os.name == "nt"
EXE = ".exe" if IS_WIN else ""


def _is_jdk8(base):
    """目录是不是 JDK 8：读 release 文件的 JAVA_VERSION（不启动进程）；没有 release 文件时看目录名。"""
    try:
        with open(os.path.join(base, "release"), encoding="ascii", errors="replace") as fh:
            for line in fh:
                if line.startswith("JAVA_VERSION="):
                    parts = line.split('"')
                    # 守卫：release 出现不带引号的 JAVA_VERSION 时不采纳（对齐 bat findstr
                    # 的引号要求），len(parts)<2 判非 8——否则 [1] 会 IndexError 崩掉模块导入
                    return len(parts) > 1 and parts[1].startswith("1.8")
    except OSError:
        pass
    return os.path.basename(os.path.normpath(base)).startswith("jdk1.8")


def _default_jdk8_dirs():
    """%ProgramFiles%\\Java 下的 jdk1.8* 目录（取代原先写死的 JDK 8 绝对路径）。"""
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
    门禁的真值是 JDK 8（2026-10-29 实证）。
    已知差异：JAVA_HOME 目录没有 release 文件时，本函数按目录名 jdk1.8* 采纳，
    tools/jdk8.bat 不采纳（JDK 8 发行版都带 release 文件）。"""
    cands = []
    for env in (home_env, "JAVA8"):
        v = os.environ.get(env)
        # 对齐 tools/jdk8.bat：这两个候选也必须有 bin/javac（指向 JRE 时不采纳）
        if v and os.path.isdir(v) and os.path.isfile(os.path.join(v, "bin", "javac" + EXE)):
            cands.append(v)
    home = os.environ.get("JAVA_HOME")
    if home and _is_jdk8(home) and os.path.isfile(os.path.join(home, "bin", "javac" + EXE)):   # 同样对齐 jdk8.bat
        cands.append(home)
    cands.extend(_default_jdk8_dirs())
    for base in cands:
        j = os.path.join(base, "bin", "java" + EXE)
        c = os.path.join(base, "bin", "javac" + EXE)
        if os.path.exists(j):
            return j, (c if os.path.exists(c) else j.replace("java", "javac"))
    sys.stderr.write("WARN: JDK 8 not found; set JAVA8_HOME or JAVA_HOME; falling back to PATH javac/java\n")
    return "java" + EXE, "javac" + EXE


JAVA, JAVAC = find_java()


def parse_bat_commands():
    """解析 run-checks.bat 的自检命令（与 bat 逐条等价）。

    W8-T2 计数口径：返回条数=bat 的 [n/T] 编号段数——call :chk 展开行与独立
    %JRUN% 校验行各计 1 条检查；-version 探测与全部 %JAVAC% 编译行是前置步骤，
    不计数（bat 侧同样不编号），编译前置由 bat_compile_steps() 收集执行。
    两入口尾行 ALL N CHECKS PASSED 的 N 同源于此。"""
    with open(BAT, encoding="utf-8", errors="replace") as f:
        lines = f.read().splitlines()
    cmds = []
    for line in lines:
        s = line.strip()
        if s.startswith(":"):
            break  # 标签行=主流程结束后的子例程区（:chk 等，Wave5 ①），其 %JRUN%/%1
            # 属子例程体，不是清单命令——不 break 会把字面 %1 当类名解析成必败命令
        if s.startswith("call :chk "):
            # Wave5 ①：统一模式自检在 bat 侧改走 :chk 子例程（失败重试一次）；
            # 此处展开回等价 java 命令，py 侧重试由 run_one 承担——双入口行为对齐
            cmds.append([JAVA, "-ea", "-cp", "out"] + s.split()[2:])
            continue
        if '"%JRUN%"' not in s:
            continue  # %JAVAC% 行=编译前置（W8-T2 起不计数，bat_compile_steps 收集执行）
        if "-version" in s:
            continue  # 运行时探测=前置非检查（py 入口自带同款探测，见 main 开头）
        s = s.split("||")[0].split(">")[0].strip()
        s = s.replace("\\", "/")
        s = s.replace('"%JRUN%"', JAVA)
        try:
            toks = shlex.split(s, posix=not IS_WIN)
        except ValueError:
            continue
        if IS_WIN:
            # posix=False 保留包裹引号——-cp "out;mcp-server/classes" 的 token 会带
            # 字面引号传给 java（类路径解析失败：MiniJson NoClassDefFoundError）。
            # cmd 语义是「引号包裹、内容不拆」：剥掉包裹引号即可（分号值不含空格，
            # subprocess 列表形态无需再引）。可执行路径 token 不带引号（replace 时
            # 连引号一起替换掉了），不受影响——CreateProcess 前缀回退仍按现行为工作。
            toks = [t.strip('"') for t in toks]
        cmds.append(toks)
    return cmds


def bat_compile_steps():
    """收集 run-checks.bat 的 %JAVAC% 编译前置行（W8-T2：不计数但仍须执行）。

    bat 内联 javac 行承担「把 build.bat 产物之外的源编进 out/」的前置职责
    （tools/*.java、mcp-server/src，及对 src 新件的即时重编）。计数口径收敛后
    它们不算检查（parse_bat_commands 不再返回），但 py 独立运行时缺了这一步，
    DocSnippetCheck/CatalogGen/McpServer 等检查在干净 out/ 上必红。"""
    with open(BAT, encoding="utf-8", errors="replace") as f:
        lines = f.read().splitlines()
    steps = []
    for line in lines:
        s = line.strip()
        if s.startswith(":"):
            break
        if '"%JAVAC%"' not in s:
            continue
        s = s.split("||")[0].split(">")[0].strip()
        s = s.replace("\\", "/")
        s = s.replace('"%JAVAC%"', JAVAC)
        try:
            toks = shlex.split(s, posix=not IS_WIN)
        except ValueError:
            continue
        if IS_WIN:
            toks = [t.strip('"') for t in toks]
        steps.append(toks)
    return steps


def bat_classes(cmds):
    """bat 清单里被执行的 org.swelement.* 类名。"""
    out = set()
    for args in cmds:
        for a in args:
            m = re.match(r"^org\.swelement\.[\w.]+$", a)
            if m:
                out.add(a)
    return out


DISCOVER_ARG = {
    # 已知参数化入口：类 main 需要 --selfcheck 参数（discover 特判表）
    "org.swelement.demo.ComponentShowcase": ["--selfcheck"],
}

# 自检的转发别名：类里声明了 selfCheck，但只是转给另一个类；那个类在 bat 清单里。
# discover 不再把别名报成「未入清单」（2026-12-08，AstScrollBarUI 下沉到 framework 时引入）。
# 与 CatalogGen.SELF_CHECK_BAT_ALIAS、run-checks.bat 的编译步保持同步：新增转发别名要三处一起改。
# discover 只用键（把别名从「未入清单」里排除）；quick-checks 用值把改到的别名文件映射到实现类的自检。
SELF_CHECK_FORWARDS = {
    "org.swelement.ui.AstScrollBarUI": "org.swelement.framework.AstScrollBarUI",
}

PLATFORM_SKIPS = {
    # 平台 → {类: 根因}。macOS：窗口缩放事件不向离屏/后台窗口派发（与键事件同族），
    # 该用例在 macOS 原版即失败（2026-10-04 stash 对照验证），非回归——待自适应回退
    #（progress.md 2026-10-04 备案）。
    "darwin": {"org.swelement.core.AnimatedPopup": "窗口缩放事件不派发（环境限制，已备案）"},
}


def discover_selfcheck_classes():
    """扫描 src/ 含 static void selfCheck( 的类 → FQCN 清单。"""
    found = set()
    pkg_re = re.compile(r"^\s*package\s+([\w.]+)\s*;")
    sc_re = re.compile(r"static\s+void\s+selfCheck\s*\(")
    for dirpath, _dirs, files in os.walk(os.path.join(ROOT, "src")):
        for fn in files:
            if not fn.endswith(".java"):
                continue
            path = os.path.join(dirpath, fn)
            try:
                with open(path, encoding="utf-8", errors="replace") as f:
                    src = f.read()
            except OSError:
                continue
            if not sc_re.search(src):
                continue
            m = pkg_re.search(src)
            if not m:
                continue
            found.add(m.group(1) + "." + fn[:-5])
    return found


def run_cmd(args, timeout=120, cwd=ROOT):
    try:
        p = subprocess.run(args, cwd=cwd, capture_output=True, timeout=timeout,
                           encoding="utf-8", errors="replace")
        return p.returncode, (p.stdout or "") + (p.stderr or "")
    except subprocess.TimeoutExpired:
        return 124, "TIMEOUT(%ds)" % timeout
    except FileNotFoundError:
        return 127, "not found: " + args[0]


def run_checked(args, timeout=120):
    """run_cmd 的自检包装：退出码为 0 但输出里出现缺键告警或线程契约告警时判失败。
    缺键逐行匹配：含 MISSING_KEY_MARK 且不含 LISTENER_TOLERATED（setLocale 监听器
    容错打印是合法自检用例）才算；线程契约告警（THREAD_CONTRACT_MARK）没有豁免——
    自检在非 EDT 上、有窗口显示时切主题/密度/语言就是违规，告警行带调用位置。
    AstMessages 缺键已改为回落键名并每键告警一次（不再 -ea 断言），自检拿同一键的
    两端比较、缺键时两端相等照样通过——构建期靠本包装拦住（告警行含键名/调用帧，
    原样打印供定位）。"""
    rc, out = run_cmd(args, timeout=timeout)
    if rc == 0:
        hits = [l for l in out.splitlines()
                if (MISSING_KEY_MARK in l and LISTENER_TOLERATED not in l)
                or THREAD_CONTRACT_MARK in l]
        if hits:
            print("[gate] 自检输出里出现缺键/线程契约告警（按构建期错误处理）：", flush=True)
            for line in hits:
                print("  " + line, flush=True)
            return 1, out
    return rc, out


def run_one(label, idx, total, args, records, timeout=120, retries=1):
    """执行单条自检命令的最小单元（single 与批量清单共用，P2-2.3）：
    进度行走 print（--json 时 stdout 已整体切到 stderr），records 非 None 时追加
    --json 结构化结果 {idx, cmd, status, elapsed_ms, retries}（records 构造唯一落点）。
    Wave5 ①：失败时重试 retries 次（默认 1）——Robot 合成交互探针（edtAwait 3s/hover）
    在满载门禁下偶发超时，一次复跑即绿（W4 合并前 3 轮实证）；两次均失败才算失败，
    RETRY 行显式标注不吞真失败。返回 (rc, out, display)——rc/取值为末次尝试。"""
    display = " ".join(args[1:6])
    t0 = time.time()
    rc, out = run_checked(args, timeout=timeout)
    status = "PASS" if rc == 0 else "FAIL"
    print("[%s %d/%d] %s  %s" % (label, idx, total, status, display), flush=True)
    retried = 0
    while rc != 0 and retried < retries:
        retried += 1
        print("[%s %d/%d] RETRY %s" % (label, idx, total, display), flush=True)
        rc, out = run_checked(args, timeout=timeout)
        status = "PASS" if rc == 0 else "FAIL"
        print("[%s %d/%d] %s  %s  (retry)" % (label, idx, total, status, display), flush=True)
    if records is not None:
        records.append({"idx": idx, "cmd": " ".join(args), "status": status,
                        "elapsed_ms": int(round((time.time() - t0) * 1000)),
                        "retries": retried})
    return rc, out, display


def run_check_list(label, cmds, records=None, idx_base=0):
    """批量执行自检命令。records 非 None 时逐条追加 --json 结构化结果
    [{idx, cmd, status, elapsed_ms}]（cmd 为完整命令行，与执行原语入参等价）。
    idx_base 为起始编号偏移：--all --json 跨段连续（junit/disc 段起始 =
    前段累计长度，P2-2.3）。"""
    failed = []
    for i, args in enumerate(cmds, 1 + idx_base):
        rc, _out, display = run_one(label, i, len(cmds) + idx_base, args, records)
        if rc != 0:
            failed.append(display)
    return failed


def cmd_junit(records=None, idx_base=0):
    print("JUnit: 编译 test/ → out-test/")
    os.makedirs("out-test", exist_ok=True)   # JDK8 javac 不自动建 -d 目录
    rc, out = run_cmd([JAVAC, "-encoding", "UTF-8",
                       "-cp", os.path.join("out") + os.pathsep + LIB_JUNIT + os.pathsep + LIB_HAMCREST,
                       "-d", "out-test"] +
                      [os.path.join(dp, f) for dp, _d, fs in os.walk(TEST_DIR)
                       for f in fs if f.endswith(".java")], timeout=180)
    if rc != 0:
        print(out[-2000:])
        return ["junit-compile"]   # 编译失败则 JUnitCore 未运行：records 不产出条目（[]），失败由退出码承载
    # 类清单从 test/java 下的 *Test.java 源文件推导（与 run-tests.bat 同源）：
    # out-test 里残留的已删除测试旧 class 不再被跑（编译仍覆盖 test/ 全部 .java）
    tests = []
    test_java = os.path.join(ROOT, "test", "java")
    for dp, _d, fs in os.walk(test_java):
        for f in fs:
            if f.endswith("Test.java"):
                rel = os.path.relpath(os.path.join(dp, f), test_java)
                tests.append(rel[:-5].replace(os.sep, "."))
    cp = os.pathsep.join(["out", "out-test", LIB_JUNIT, LIB_HAMCREST])
    junit_cmd = [JAVA, "-cp", cp, "org.junit.runner.JUnitCore"] + sorted(tests)
    rc, out, _display = run_one("junit", 1 + idx_base, 1 + idx_base, junit_cmd, records, timeout=300)
    print(out[-1500:])
    tail = [l for l in out.splitlines() if l.startswith(("OK", "FAILURES"))]
    print("JUnit: " + (tail[-1] if tail else "rc=%d" % rc))
    return [] if rc == 0 else ["junit"]


def cmd_discover():
    disc = discover_selfcheck_classes()
    bat = bat_classes(parse_bat_commands())
    missing = sorted(disc - bat - set(SELF_CHECK_FORWARDS))
    print("动态发现 selfCheck 类 %d 个；bat 清单 %d 个；未入清单 %d 个：" % (len(disc), len(bat), len(missing)))
    for c in missing:
        print("  - " + c + ("（参数化入口: %s）" % DISCOVER_ARG.get(c, []) if c in DISCOVER_ARG else ""))
    if not missing:
        print("  （无——bat 清单已覆盖全部 selfCheck 类）")
    return missing


def ensure_resources():
    """把 src 资源拷到 out（幂等；与 build.bat 的拷贝步骤等价）。
    2026-10-04 实测教训：out 资源缺失时 ResourceBundle 走 fallback（en→zh 基表），
    i18n 断言连锁假失败 17 项——运行器必须自愈而非依赖外部步骤。"""
    import glob
    import shutil
    src_dir = os.path.join(ROOT, "src", "org", "swelement", "resources")
    dst_dir = os.path.join(ROOT, "out", "org", "swelement", "resources")
    if not os.path.isdir(src_dir):
        return
    os.makedirs(dst_dir, exist_ok=True)
    # src 里已删的资源，out 里的旧拷贝一并清掉：2026-12-08 删 messages_zh_CN.properties 之后，
    # 老构建目录里残留的那份会让 AstMessagesTest 的「zh_CN 资源应不存在」变红，取值也会命中旧包
    for f in glob.glob(os.path.join(dst_dir, "messages*.properties")):
        if not os.path.exists(os.path.join(src_dir, os.path.basename(f))):
            os.remove(f)
    for f in glob.glob(os.path.join(src_dir, "messages*.properties")):
        dst = os.path.join(dst_dir, os.path.basename(f))
        # 无条件覆盖（幂等）：只判存在会漏「src 已更新、out 是旧文件」——2026-10-04
        # 实测新增 i18n 键后 AstMessages 自检因旧资源缺失键连锁失败
        shutil.copy2(f, dst)


def ensure_mcp_classes():
    """镜像 run-checks.bat McpServer 段的 `if not exist mcp-server\\classes mkdir` 守卫——
    py 解析只取 "%JAVAC%"/"%JRUN%" 行，该 mkdir 行不在清单内不会被执行；JDK8 javac
    不自动建 -d 目录（同 cmd_junit 的 out-test 教训），worktree/新克隆无此目录时
    McpServer javac 项必红（台账挂账项，2026-11-02 修复）。"""
    os.makedirs(os.path.join(ROOT, "mcp-server", "classes"), exist_ok=True)


def main():
    mode = "bat"
    if "--single" in sys.argv: mode = "single"
    elif "--all" in sys.argv: mode = "all"
    elif "--discover" in sys.argv: mode = "discover"
    elif "--junit" in sys.argv: mode = "junit"
    limit = int(sys.argv[sys.argv.index("--limit") + 1]) if "--limit" in sys.argv else None
    single = sys.argv[sys.argv.index("--single") + 1] if "--single" in sys.argv else None
    use_json = "--json" in sys.argv

    records = []  # --json 结构化结果（见 run_check_list docstring）
    real_stdout = sys.stdout
    if use_json:
        # stdout 只留给最终 JSON（保证可被 json.loads 直接解析），人类可读进度行
        # 全部改走 stderr——最小侵入方案：整体重定向 print 的默认流
        sys.stdout = sys.stderr

    def emit_json():
        if use_json:
            sys.stdout = real_stdout
            print(json.dumps(records, ensure_ascii=False))

    try:
        if not os.path.exists(JAVA):
            pass  # PATH 命中由 run 时发现
        rc, out = run_cmd([JAVA, "-version"])
        if rc != 0:
            print("ERROR: java not runnable: %s" % out[:300]); sys.exit(2)
        print("java: " + JAVA)
        ensure_resources()

        failed_total = []
        if mode == "single":
            # 精确匹配：FQCN 须与清单命令某 token 全等（Phase 1 教训——前缀/子串匹配
            # 有歧义）。token 全等同时覆盖带参数项（如 ComponentShowcase --selfcheck，
            # 其 FQCN 非末 token），且不会误中 javac 行（其中类名均带 src/ 前缀与
            # .java 后缀，不会与 FQCN 全等）。循环体经 run_one 收敛（P2-2.3）：
            # records 构造与批量清单同一落点，本分支只保留 single 特有的失败输出
            # 与退出码透传。
            matched = [c for c in parse_bat_commands() if single in c]
            if not matched:
                print("ERROR: %s not in checklist, run build first?" % single)
                sys.exit(2)
            first_fail_rc = None
            for i, args in enumerate(matched, 1):
                rc, out, display = run_one("single", i, len(matched), args, records)
                if rc != 0:
                    print(out[-2000:])
                    failed_total.append(display)
                    if first_fail_rc is None:
                        first_fail_rc = rc  # 多命中红绿混合时取首个非零，不被后续 PASS 覆盖
            if failed_total:
                sys.exit(first_fail_rc)  # 透传子进程退出码（自检断言失败 = 1）
        if mode in ("bat", "all"):
            cmds = parse_bat_commands()
            ensure_mcp_classes()  # 解析后、执行前：镜像 bat mkdir 守卫（见函数注释）
            compiles = bat_compile_steps()
            print("bat 清单检查 %d 条（另编译/探测前置 %d 步不计数，W8-T2 口径）"
                  % (len(cmds), len(compiles) + 1))
            for c in compiles:  # bat 内联 javac 行：tools/mcp 源不在 build.bat 产物内，须先就位
                rc, _out = run_cmd(c, timeout=180)  # 编译输出不打印——详错由复跑/对应检查承载
                if rc != 0:  # 失败计入失败总数（W8-T2 评审 I-1）：对齐 bat `|| set /a
                    # FAILED+=1` 失败路径；stale .class 时对应 java 检查可能仍绿，此处兜底封假绿
                    fail = "compile(rc=%d): %s" % (rc, " ".join(c[1:6]))
                    print("  " + fail)
                    failed_total.append(fail)
            if limit: cmds = cmds[:limit]
            skip = PLATFORM_SKIPS.get(sys.platform) or {}
            cmds = [c for c in cmds
                    if not any(a in skip for a in c)] if skip else cmds
            for k in skip:
                print("平台豁免（%s）：%s —— %s" % (sys.platform, k, skip[k]))
            failed_total += run_check_list("bat", cmds, records)
        if mode in ("all", "junit"):
            # idx 跨段连续（P2-2.3）：junit 段起始偏移 = 前段（bat）累计长度
            failed_total += cmd_junit(records, idx_base=len(records))
        if mode in ("all", "discover"):
            missing = cmd_discover()
            # --all 不因「未入清单」判失败（提示性），但逐个补跑 discover 增量
            extra_cmds = []
            for c in missing:
                if c in skip_map():
                    print("平台豁免：%s" % c)
                    continue
                extra_cmds.append([JAVA, "-ea", "-cp", "out", c] + DISCOVER_ARG.get(c, []))
            if extra_cmds:
                print("补跑 discover 增量 %d 条" % len(extra_cmds))
                # idx 跨段连续（P2-2.3）：disc 段起始偏移 = bat+junit 累计长度
                failed_total += run_check_list("disc", extra_cmds, records, idx_base=len(records))

        print("=" * 48)
        if not failed_total:
            print("ALL %d CHECKS PASSED" % len(records))
            sys.exit(0)
        print("%d of %d CHECKS FAILED: %s" % (len(failed_total), len(records), failed_total))
        sys.exit(1)
    finally:
        emit_json()


def skip_map():
    return PLATFORM_SKIPS.get(sys.platform) or {}


if __name__ == "__main__":
    main()
