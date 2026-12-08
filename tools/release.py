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

签名需要 gpg（查找顺序见 make-central-bundle.py）和环境变量 CENTRAL_GPG_PASSPHRASE；build 在清空 dist/、
编译之前，带版本号的用法在改版本号之前，先检查这几项。上传 Central Portal 和点 Publish 是手工步骤，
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
import urllib.error
import urllib.request
import zipfile

# 输出按 UTF-8、与系统区域无关（英文 Windows 管道/重定向输出是 cp1252，中文 print 会崩）；
# 根因与实证见 run-checks.py 的同名守卫
for _stream in (sys.stdout, sys.stderr):
    _stream.reconfigure(encoding="utf-8", errors="replace")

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


def javac_major(rc):
    """javac 主版本号：1.8.0_311 → 8，17.0.2 → 17；取不到输出或解析不出 → None。
    用于决定编译失败后能不能用 --release 8 重试（JDK 8 的 javac 没有这个选项）。"""
    try:
        proc = subprocess.run([rc.JAVAC, "-version"], stdout=subprocess.PIPE,
                              stderr=subprocess.STDOUT, universal_newlines=True, errors="replace")
    except OSError:
        return None
    m = re.match(r"\s*javac\s+\"?(\d+)(?:\.(\d+))?", proc.stdout or "")
    if not m:
        return None
    if m.group(1) == "1" and m.group(2):     # 旧式版本串 1.8.0_311 → 8
        return int(m.group(2))
    return int(m.group(1))


def run(cmd, echo=False, **kw):
    """静默执行；失败时回显输出的最后几行并以退出码 1 结束。
    echo=True 时成功也回显输出（VersionCheck 的 OK 摘要行要给用户看）。"""
    proc = subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                          universal_newlines=True, errors="replace", **kw)
    if proc.returncode != 0:
        for line in (proc.stdout or "").strip().splitlines()[-15:]:
            print("    | " + line)
        fail("command failed: " + " ".join(os.path.basename(c) for c in cmd[:3]))
    if echo and (proc.stdout or "").strip():
        print((proc.stdout or "").strip())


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


def compute_bytes(path, fn):
    """按字节读入、保留原换行符地在内存里算出新内容；fn 接收 LF 文本、返回新文本。
    只算不写——调用方把所有文件都算完、确认无误后再统一落盘，中途失败不留半成品。"""
    raw = open(path, "rb").read()
    nl = "\r\n" if b"\r\n" in raw[:4000] else "\n"
    text = raw.decode("utf-8").replace("\r\n", "\n")
    return fn(text).replace("\n", nl).encode("utf-8")


def replace_once(text, old, new, where):
    if text.count(old) < 1:
        fail("%s 里找不到「%s」" % (where, old))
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
    """编译并运行门禁的 VersionCheck（版本一致性的单一实现）。
    类文件不存在、或比 tools/VersionCheck.java 旧（陈旧缓存）时重新编译。"""
    out = os.path.join(ROOT, "out")
    cls = os.path.join(out, "VersionCheck.class")
    src = os.path.join(HERE, "VersionCheck.java")
    rc = load_run_checks()
    if not os.path.exists(cls) or os.path.getmtime(cls) < os.path.getmtime(src):
        os.makedirs(out, exist_ok=True)
        run([rc.JAVAC, "-encoding", "UTF-8", "-d", out, src])
    run([rc.JAVA, "-cp", out, "VersionCheck", ROOT], echo=True)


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
        t = replace_once(t, "    <version>%s</version>" % old,
                         "    <version>%s</version>" % version, "pom.xml")
        return replace_once(t, "<tag>v%s</tag>" % old, "<tag>v%s</tag>" % version, "pom.xml")

    def edit_readme(t):
        return replace_once(t, "    <version>%s</version>" % old,
                            "    <version>%s</version>" % version, "README.md")

    def edit_changelog(t):
        marker = "## [未发布]"
        if marker not in t:            # 先校验存在再取位置（别抛裸 ValueError）
            fail("CHANGELOG.md 里找不到「%s」段落" % marker)
        i = t.index(marker)            # 第一个 [未发布] 就是当前版本段
        return t[:i] + "## [未发布]\n\n## [%s] —— %s" % (version, today) + t[i + len(marker):]

    # 先把三个文件都读进来、在内存里各自算出新内容；任何一个算不出来都还没动磁盘，
    # 不会留下 pom/README 已改而 CHANGELOG 没改的半成品
    computed = []
    for path, fn in ((os.path.join(ROOT, "pom.xml"), edit_pom),
                     (os.path.join(ROOT, "README.md"), edit_readme),
                     (os.path.join(ROOT, "CHANGELOG.md"), edit_changelog)):
        computed.append((path, compute_bytes(path, fn)))
    for path, data in computed:
        with open(path, "wb") as fh:
            fh.write(data)
    check()
    print("bumped %s -> %s" % (old, version))
    print("pom api.diff.baseline 没有自动改：请确认它是上一个已发布版本。")
    print("下一步：全量门禁通过后提交，提交信息可用  chore(release): bump version to %s" % version)


def package():
    # 护栏：DIST 必须在 ROOT 之内（ROOT 从脚本位置推出来的，脚本被挪窝时
    # DIST 可能指向仓库之外；下面要 rmtree 清空它，不能误删别处）
    try:
        inside = os.path.commonpath([ROOT, DIST]) == ROOT
    except ValueError:                     # Windows 跨盘符等无法比较的情形
        inside = False
    if not inside:
        fail("DIST (%s) 不在 ROOT (%s) 之内，拒绝清空 dist/" % (DIST, ROOT), 2)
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
        # 真正的编译错误要先让用户看到（之前被吞掉，JDK 8 下重试只会报
        # “无效的选项 --release”，一行编译错误都看不见）
        for line in (proc.stdout or "").strip().splitlines()[-15:]:
            print("    | " + line)
        major = javac_major(rc)
        if major is not None and major >= 9:
            print("  retry with --release 8")
            run([rc.JAVAC, "-encoding", "UTF-8", "--release", "8", "-d", classes, "@" + argfile], cwd=ROOT)
        else:
            fail("compilation failed")   # JDK 8（或版本解析不出）没有 --release 可用

    res_src = os.path.join(ROOT, RESOURCES)
    res_dst = os.path.join(classes, "org", "swelement", "resources")
    os.makedirs(res_dst, exist_ok=True)
    resource_names = sorted(os.listdir(res_src))
    for name in resource_names:            # 全部资源：properties 之外还有 pinyin.txt
        shutil.copy2(os.path.join(res_src, name), os.path.join(res_dst, name))

    manifest = os.path.join(DIST, "manifest.mf")
    # newline=""：串里已是 "\r\n"，不能再让 Python 做换行翻译（否则写成 CRCRLF，
    # JDK 8 的 jar cfm 读到 "invalid header field"——2026-12-07 实证）
    with open(manifest, "w", encoding="ascii", newline="") as fh:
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


def preflight_signing():
    """签名的前置条件（gpg、私钥、口令）先于一切。build 一进来就清空 dist/ 并重新编译，
    <版本号> 的用法还会先改版本号——签不了名时不该先做这些（1.16.0 发布时实证）。
    前置条件缺项时子脚本以退出码 2 结束，这里原样以 2 退出；子脚本自己崩溃则按 1 报，不冒充缺项。"""
    proc = subprocess.run([sys.executable, os.path.join(HERE, "make-central-bundle.py"),
                           "--check-signing"], cwd=ROOT)
    if proc.returncode == 2:
        fail("signing prerequisites missing (see above); nothing was built and dist/ was left "
             "as it was", 2)
    if proc.returncode != 0:
        fail("the signing prerequisites check itself failed with exit code %d (see above); "
             "nothing was built and dist/ was left as it was" % proc.returncode)


def build(skip_sign):
    if not skip_sign:
        preflight_signing()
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


def pom_group_id():
    """工程 groupId（pom 里行首恰 4 个空格的第一条）；verify 用它拼 Maven Central 的路径。"""
    with open(os.path.join(ROOT, "pom.xml"), encoding="utf-8") as fh:
        for line in fh:
            if "<dependencies>" in line:
                break
            m = re.match(r"^    <groupId>([^<]+)</groupId>", line)
            if m:
                return m.group(1).strip()
    return None


def verify(version):
    group = pom_group_id()
    if not group:
        fail("cannot read project groupId from pom.xml")
    url = "https://repo1.maven.org/maven2/%s/%s/maven-metadata.xml" % (group.replace(".", "/"), ARTIFACT)
    try:
        with urllib.request.urlopen(url, timeout=30) as resp:
            xml = resp.read().decode("utf-8")
    except (urllib.error.URLError, TimeoutError, OSError) as exc:
        fail("无法访问 Maven Central（网络不可达或超时），稍后重试：%s" % exc, 2)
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
    print("然后把 pom 的 api.diff.baseline 更新为 %s（改成刚发布的版本），跑一遍门禁后提交。" % version)


def main():
    ap = argparse.ArgumentParser(description="Swing Element UI release helper")
    ap.add_argument("command", nargs="?", help="check | bump | package | build | verify | <版本号>")
    ap.add_argument("arg", nargs="?", help="bump / verify 的版本号")
    ap.add_argument("--skip-sign", action="store_true", help="跳过 gpg 签名，只做本地演练")
    args = ap.parse_args()
    os.chdir(ROOT)
    # 护栏：ROOT 是从脚本自身位置推出来的，脚本被挪到仓库之外时，后续对
    # pom/README/CHANGELOG 的改写和 dist/ 的清空都会落到错误的地方
    if not os.path.isfile(os.path.join(ROOT, "pom.xml")):
        fail("在 %s 下找不到 pom.xml——本脚本必须放在仓库的 tools/ 目录里运行"
             % ROOT, 2)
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
        if not args.skip_sign:
            preflight_signing()   # 签不了名就不改版本号
        bump(cmd)
        try:
            build(args.skip_sign)
        except SystemExit:
            # bump 已落盘、build 失败：提醒版本号改了，按原退出码继续退出
            print("版本号已改为 %s；修复 build 的问题后可单独重跑：python tools/release.py build" % cmd)
            raise
    else:
        ap.print_help()
        sys.exit(2)


if __name__ == "__main__":
    main()
