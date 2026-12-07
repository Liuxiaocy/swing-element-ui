#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""make-central-bundle.py — Maven Central 手动发布 bundle 构建器（D25 手动路径固化）。

背景（docs/decision-log.md D25 首发 + 2026-11-02 Central 1.9.1 坐标 404）：
  maven-gpg-plugin 在 Windows GnuPG 2.4.x 上不可靠（Exit code 2），且
  central-publishing-maven-plugin 曾把 .locks 打进 bundle 导致校验拒绝——
  手动路径（javac/jar/javadoc + gpg + Python zipfile）是已验证的可靠回退。

产出 dist/central-bundle.zip，内部结构（D25 教训 4：直根，无任何前缀目录；
路径前缀由 pom groupId 运行时派生——D26：portal 将 GitHub 命名空间规范为
全小写，当前为 io/github/liuxiaocy/）：
    <groupId 点换斜杠>/swing-element-ui/<VER>/
        swing-element-ui-<VER>.jar            （主件，由 python tools/release.py package 产出；package-jar.bat 是它的薄包装）
        swing-element-ui-<VER>-sources.jar    （本脚本产出）
        swing-element-ui-<VER>-javadoc.jar    （本脚本产出）
        swing-element-ui-<VER>.pom            （仓库根 pom.xml 直拷）
        每主件 .asc（--skip-sign 时省略）+ .md5 + .sha1

用法：
    python tools/make-central-bundle.py                # 完整签名模式（需 CENTRAL_GPG_PASSPHRASE）
    python tools/make-central-bundle.py --skip-sign    # 本地结构验证（12 件，无 .asc）

签名模式前置条件（缺一即清晰报错退出码 2，绝不交互阻塞）：
    * dist/swing-element-ui-<VER>.jar 已由 python tools/release.py package 产出
      （package-jar.bat 是它的薄包装，跑它也行）
    * gpg 在 PATH，且 `gpg --list-secret-keys --keyid-format short` 至少一把密钥
      （keyid 自动取首个 sec 行）
    * 环境变量 CENTRAL_GPG_PASSPHRASE 已设（--passphrase 参数传入，
      --pinentry-mode loopback，不弹 pinentry）

源清单口径与 tools/release.py 的 package 完全一致：`for /r src` 全部 .java，
排除 src/test/java、src/org/swelement/demo、src/org/swelement/agent。

退出码：0 成功；1 构建/自检失败；2 前置条件/环境缺失。
"""

import argparse
import hashlib
import importlib.util
import os
import re
import shutil
import subprocess
import sys
import zipfile

# 输出按 UTF-8、与系统区域无关（英文 Windows 管道/重定向输出是 cp1252，中文 print 会崩）；
# 根因与实证见 run-checks.py 的同名守卫
for _stream in (sys.stdout, sys.stderr):
    _stream.reconfigure(encoding="utf-8", errors="replace")

# ---- 常量 -------------------------------------------------------------
# GROUP_PATH 不再硬编码（D26 教训：portal 将 GitHub 命名空间规范为全小写，
# 硬编码 io/github/Liuxiaocy 与已验证命名空间 io.github.liuxiaocy 不一致致校验拒绝）
# ——运行时从 pom.xml groupId 派生（见 parse_group_id）。
ARTIFACT = "swing-element-ui"
EXCLUDE_SUBSTRINGS = ("src/test/java", "src/org/swelement/demo", "src/org/swelement/agent")
# JDK 工具目录：复用 tools/run-checks.py 的 find_java()（JAVA8_HOME → JAVA8 → JAVA_HOME →
# %ProgramFiles%\Java\jdk1.8* → PATH），不再写死带版本号的绝对路径。
_spec = importlib.util.spec_from_file_location(
    "run_checks_mod", os.path.join(os.path.dirname(os.path.abspath(__file__)), "run-checks.py"))
_rc = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(_rc)
JAVA8_BIN = os.path.dirname(_rc.JAVA)
PASSPHRASE_ENV = "CENTRAL_GPG_PASSPHRASE"


def fail(msg, code=1):
    print("ERROR: " + msg)
    sys.exit(code)


def find_tool(name):
    """优先 JDK8 绝对路径（run-checks.py find_java() 探测结果），否则 PATH 回退。"""
    candidate = os.path.join(JAVA8_BIN, name + _rc.EXE)
    if os.path.isfile(candidate):
        return candidate
    found = shutil.which(name)
    return found


def parse_version(pom_path):
    """与 tools/release.py 同法：取行首恰好 4 空格缩进的 <version> 行（工程版本，
    依赖/插件版本缩进更深不匹配）；bat 的 for /f 循环后写覆盖 → 取最后一个匹配。"""
    ver = None
    with open(pom_path, "r", encoding="utf-8") as fh:
        for line in pom_lines_until_dependencies(pom_path):
            m = re.match(r"^    <version>([^<]+)</version>", line)
            if m:
                ver = m.group(1).strip()
    return ver


def parse_group_id(pom_path):
    """取行首恰好 4 空格缩进的首个 <groupId> 行（工程 groupId；依赖/插件的
    groupId 缩进更深不匹配）。D26：bundle 路径由它派生——portal 将 GitHub
    命名空间规范为全小写（io.github.liuxiaocy），pom groupId 必须与已验证
    命名空间完全一致，本函数杜绝脚本侧硬编码漂移。"""
    with open(pom_path, "r", encoding="utf-8") as fh:
        for line in fh:
            m = re.match(r"^    <groupId>([^<]+)</groupId>", line)
            if m:
                return m.group(1).strip()
    return None


def pom_lines_until_dependencies(pom_path):
    """pom 头部工程坐标区行迭代器（到 <dependencies> 截止）——工程
    <groupId>/<version> 只出现在该区，供 parse_* 双函数共用。"""
    with open(pom_path, "r", encoding="utf-8") as fh:
        for line in fh:
            if "<dependencies>" in line:
                return
            yield line


def collect_sources():
    """os.walk 等价 tools/release.py 的 `for /r src ... findstr 排除` 口径。
    返回 (相对仓库根、正斜杠) 路径列表，排序保证可复现。"""
    out = []
    for root, _dirs, files in os.walk("src"):
        for name in files:
            if not name.endswith(".java"):
                continue
            rel = os.path.join(root, name).replace(os.sep, "/")
            if any(sub in rel for sub in EXCLUDE_SUBSTRINGS):
                continue
            out.append(rel)
    return sorted(out)


def run(cmd, **kw):
    """静默执行 + 失败时回显首段 stderr，统一退出码 1。"""
    print("  $ " + " ".join(cmd[:6]) + (" ..." if len(cmd) > 6 else ""))
    proc = subprocess.run(cmd, capture_output=True, text=True,
                          errors="replace", **kw)
    if proc.returncode != 0:
        tail = (proc.stderr or proc.stdout or "").strip().splitlines()
        for line in tail[-15:]:
            print("    | " + line)
        fail("command failed (%s): %s" % (os.path.basename(cmd[0]), " ".join(cmd[:4])))
    return proc


def detect_gpg_keyid(gpg):
    """`gpg --list-secret-keys --keyid-format short` 首个 sec 行的短 keyid。"""
    proc = subprocess.run([gpg, "--list-secret-keys", "--keyid-format", "short"],
                          capture_output=True, text=True, errors="replace")
    m = re.search(r"^\s*sec\s+\S*/([0-9A-Fa-f]+)\s", proc.stdout, re.MULTILINE)
    return m.group(1) if m else None


def write_checksum(path):
    """对单个文件生成 <path>.md5 与 <path>.sha1（小写 hex + 换行，Central 口径）。"""
    data = open(path, "rb").read()
    for algo, suffix in (("md5", ".md5"), ("sha1", ".sha1")):
        digest = hashlib.new(algo, data).hexdigest()
        with open(path + suffix, "w", encoding="ascii", newline="\n") as fh:
            fh.write(digest + "\n")


def main():
    ap = argparse.ArgumentParser(description="Build Maven Central bundle (D25 manual path)")
    ap.add_argument("--skip-sign", action="store_true",
                    help="skip gpg signing: main artifacts + checksums + zip only "
                         "(local structure verification; 12 entries instead of 16)")
    args = ap.parse_args()

    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    os.chdir(root)  # 一律仓库根执行，相对路径口径与 tools/release.py 对齐

    # ---- 1) VER + GROUP_PATH 解析（均出自 pom，杜绝硬编码漂移） --------
    ver = parse_version("pom.xml")
    if not ver:
        fail("cannot parse version from pom.xml (4-space <version> line)", 2)
    print("Bundle version: " + ver)

    group_id = parse_group_id("pom.xml")
    if not group_id:
        fail("cannot parse groupId from pom.xml (4-space <groupId> line)", 2)
    group_path = group_id.replace(".", "/")
    print("Bundle groupId:  " + group_id + "  ->  path " + group_path)

    main_jar = os.path.join("dist", "%s-%s.jar" % (ARTIFACT, ver))
    sources_jar = os.path.join("dist", "%s-%s-sources.jar" % (ARTIFACT, ver))
    javadoc_jar = os.path.join("dist", "%s-%s-javadoc.jar" % (ARTIFACT, ver))
    pom_in_bundle = os.path.join("dist", "%s-%s.pom" % (ARTIFACT, ver))

    # ---- 2) 前置条件（fail fast，退出码 2，不交互） --------------------
    if not os.path.isfile(main_jar):
        fail("missing %s — run `python tools/release.py package` first" % main_jar, 2)

    jar_tool = find_tool("jar")
    javadoc_tool = find_tool("javadoc")
    if not jar_tool or not javadoc_tool:
        fail("jar/javadoc not found (JDK8 %s nor PATH)" % JAVA8_BIN, 2)

    gpg = shutil.which("gpg")
    keyid = passphrase = None
    if not args.skip_sign:
        if not gpg:
            fail("gpg not found in PATH (required for signing; use --skip-sign for local "
                 "structure verification)", 2)
        keyid = detect_gpg_keyid(gpg)
        if not keyid:
            fail("no secret key found via `gpg --list-secret-keys --keyid-format short` "
                 "(use --skip-sign for local structure verification)", 2)
        passphrase = os.environ.get(PASSPHRASE_ENV)
        if not passphrase:
            fail("env %s not set — signing passphrase required (or use --skip-sign); "
                 "refusing to fall into interactive pinentry" % PASSPHRASE_ENV, 2)
        print("Signing with gpg key: " + keyid)

    # ---- 3) sources jar（清单口径 = tools/release.py 的 package） ------------------
    sources = collect_sources()
    if not sources:
        fail("no source files collected from src/", 2)
    print("Source manifest: %d files (excl. test/demo/agent)" % len(sources))
    argfile = os.path.join("dist", "sources.txt")
    with open(argfile, "w", encoding="ascii", newline="\n") as fh:
        fh.write("\n".join(sources) + "\n")
    # JDK8 jar.exe 不支持 @argfile（JDK9+ 才有）；直接传参数表，
    # cwd=src 使条目不带 src/ 前缀（sources jar 惯例：包路径直起）
    src_rel = [p[len("src/"):] for p in sources]
    sources_abs = os.path.abspath(sources_jar)
    run([jar_tool, "cf", sources_abs] + src_rel, cwd="src")

    # ---- 4) javadoc jar（失败重试 -Xdoclint:none） ---------------------
    javadoc_dir = os.path.join("dist", "javadoc")
    if os.path.isdir(javadoc_dir):
        shutil.rmtree(javadoc_dir)
    javadoc_cmd = [javadoc_tool, "-encoding", "UTF-8", "-charset", "UTF-8",
                   "-d", javadoc_dir, "-quiet", "@" + argfile]
    print("  $ " + " ".join(javadoc_cmd[:6]) + " ...")
    proc = subprocess.run(javadoc_cmd, capture_output=True, text=True, errors="replace")
    if proc.returncode != 0:
        print("  javadoc failed, retrying with -Xdoclint:none")
        retry = javadoc_cmd[:-1] + ["-Xdoclint:none", "@" + argfile]
        proc = subprocess.run(retry, capture_output=True, text=True, errors="replace")
        if proc.returncode != 0:
            for line in (proc.stderr or "").strip().splitlines()[-15:]:
                print("    | " + line)
            fail("javadoc failed even with -Xdoclint:none")
    javadoc_abs = os.path.abspath(javadoc_jar)
    run([jar_tool, "cf", javadoc_abs, "-C", os.path.abspath(javadoc_dir), "."])

    # ---- 5) pom 直拷进 dist（Central 要求 pom 在 bundle 内） -----------
    shutil.copyfile("pom.xml", pom_in_bundle)

    # ---- 6) gpg 签名（--skip-sign 时跳过） -----------------------------
    main_artifacts = [main_jar, sources_jar, javadoc_jar, pom_in_bundle]
    asc_files = []
    if not args.skip_sign:
        for art in main_artifacts:
            asc = art + ".asc"
            # --yes：重跑时 .asc 已存在，gpg 会问 Overwrite? 需 tty（2026-11-02 实证
            #        "cannot open 'no tty'" 即此）；--batch：绝不弹 pinentry 的双保险
            #        （D26 约定首次实操验证后固化——两项同日实证）
            run([gpg, "--batch", "--yes", "--detach-sign", "--armor",
                 "--pinentry-mode", "loopback",
                 "--local-user", keyid, "--passphrase", passphrase,
                 "--output", asc, art])
            asc_files.append(asc)

    # ---- 7) 校验和：每主件 .md5 + .sha1（.asc 不单独出校验和，        ----
    #    与自检件数口径 12/16 对齐）                                       ----
    for art in main_artifacts:
        write_checksum(art)

    # ---- 8) zipfile 打包：<groupId 路径>/<VER>/ 直根，无前缀（D25 教训 4） --
    bundle = os.path.join("dist", "central-bundle.zip")
    if os.path.isfile(bundle):
        os.remove(bundle)
    prefix = "%s/%s/%s/" % (group_path, ARTIFACT, ver)   # Maven 布局三段：groupId/artifactId/version
    entries = []
    for art in main_artifacts:
        entries.append((art, prefix + os.path.basename(art)))
    for asc in asc_files:
        entries.append((asc, prefix + os.path.basename(asc)))
    for art in main_artifacts:  # 校验和紧随对应主件之后
        for suffix in (".md5", ".sha1"):
            entries.append((art + suffix, prefix + os.path.basename(art + suffix)))
    with zipfile.ZipFile(bundle, "w", zipfile.ZIP_DEFLATED) as zf:
        for path, arcname in entries:
            zf.write(path, arcname)

    # ---- 9) 自检：解压回读断言（brief 第 7 点） -------------------------
    expected = 12 if args.skip_sign else 16
    failures = []
    with zipfile.ZipFile(bundle) as zf:
        names = zf.namelist()
        if zf.testzip() is not None:
            failures.append("zip integrity check (testzip) failed")
        for n in names:
            if not n.startswith(prefix):
                failures.append("entry outside prefix: %s" % n)
            if ".locks" in n:
                failures.append("unexpected .locks entry: %s" % n)
        if len(names) != expected:
            failures.append("entry count %d != expected %d" % (len(names), expected))
        # 回读校验和：主件内容重算 md5/sha1 与 bundle 内 .md5/.sha1 比对
        for art in main_artifacts:
            base = prefix + os.path.basename(art)
            payload = zf.read(base)
            for algo, suffix in (("md5", ".md5"), ("sha1", ".sha1")):
                in_zip = zf.read(base + suffix).decode("ascii").strip()
                recomputed = hashlib.new(algo, payload).hexdigest()
                if in_zip != recomputed:
                    failures.append("checksum mismatch for %s%s" % (base, suffix))
    if failures:
        for f in failures:
            print("SELF-CHECK FAILED: " + f)
        fail("bundle self-check failed (see above)")

    print("---- bundle listing (%s mode, %d entries) ----"
          % ("skip-sign" if args.skip_sign else "signed", expected))
    with zipfile.ZipFile(bundle) as zf:
        for info in zf.infolist():
            print("  %10d  %s" % (info.file_size, info.filename))
    print("---------------------------------------------------")
    print("Bundle OK: %s (%d bytes)" % (bundle, os.path.getsize(bundle)))
    print("Next (sign mode): manual upload at central.sonatype.com -> VALIDATED -> Publish")


if __name__ == "__main__":
    main()
