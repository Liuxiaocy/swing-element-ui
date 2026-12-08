#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""quick-checks —— 变更驱动的快检入口（2026-12-05 验证提速）。

全量门禁 run-checks.bat（分钟级）在小改动迭代回路中占比过高：每修一个缺陷都要
等全部检查跑完。本入口按 git 变更只跑「变更类自身的自检」+ 文档/资源检查，
增量编译不跑 build.bat，把迭代回路从分钟级压到秒级。

**快检≠全量（语义边界，勿越）**：快检只覆盖变更类自身，不覆盖引用它的其它组件
（ui 自检大量内嵌按钮/输入框，引用拓扑圈定必然扩到上百项——引用方回归由提交前
全量门禁兜底）。因此提交/合并/推送前仍必须跑全量 run-checks.bat /
tools/run-checks.py（AGENTS.md 权威自检清单不变）；本入口尾行会显式提示。
基类/主题 token 等万向依赖（WIDE_BLAST 清单）的变更直接建议全量。

机制：
  1. 变更集：默认工作区未提交变更（git status，含未跟踪新文件）；--since <ref>
     取 <ref> 之后已提交变更 + 工作区变更的并集（验证刚提交的一批）；--files
     显式指定路径。
  2. 资源同步：src/org/swelement/resources/ 下变更文件复制到 out/ 对应路径
     （build.bat 全量时才复制——快检必须自己同步，否则 PinyinTable 等跑旧数据）。
  3. 增量编译：javac -encoding UTF-8 -cp out -d out <变更 .java> 一次批量
     （依赖未变时 out/ 旧类直接可用）；tools/、mcp-server/ 变更改走
     run-checks.bat 的内联编译步（bat_compile_steps，单一事实源）。
  4. 圈定：变更类 ∩ run-checks.bat 清单（parse_bat_commands 复用，两入口永不
     漂移）= 自身自检；文档 .md → DocSnippetCheck + SampleCodeCheck；资源 →
     静态映射；新增 src .java 未入清单 → discover 守卫补跑（与 --discover 同源）。
  5. 执行：复用 run-checks.py 的 run_one（同重试/超时/平台豁免语义）。
  6. 静态门禁与 JUnit 补跑：src/org/swelement/ 下产品源码有任何变更都补跑四个静态
     门禁（RuntimeAssertCheck / LogDirectWriteCheck / I18nKeyCheck / LayerBoundaryCheck，秒级）；test/java
     有变更则补跑整套 JUnit（复用 run-checks.py 的 cmd_junit，自编 test/ → out-test）。

用法：
    python tools/quick-checks.py                  # 未提交变更（含未跟踪）
    python tools/quick-checks.py --since HEAD~1   # 验证最近一次提交
    python tools/quick-checks.py --files src/org/swelement/ui/AstButton.java
    python tools/quick-checks.py --list-only      # 只显示圈定结果不执行
"""
import argparse
import importlib.util
import os
import re
import shutil
import subprocess
import sys

# 输出按 UTF-8、与系统区域无关（英文 Windows 管道输出是 cp1252，中文 print 会崩）；
# 根因与实证见 run-checks.py 的同名守卫
for _stream in (sys.stdout, sys.stderr):
    _stream.reconfigure(encoding="utf-8", errors="replace")

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)

# 复用 run-checks.py（文件名带连字符不可直接 import；SourceFileLoader 载入——
# 模块级 JAVA/JAVAC=find_java() 随 exec_module 一并执行）
_spec = importlib.util.spec_from_file_location(
    "run_checks_mod", os.path.join(HERE, "run-checks.py"))
rc = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(rc)

# 非源码文件的静态映射（键匹配变更路径子串，值=追加进受影响集合的检查类标识）
NONJAVA_MAP = [
    ("pinyin.txt", {"org.swelement.framework.util.PinyinTable"}),
    ("messages", {"org.swelement.framework.util.AstMessages", "I18nKeyCheck"}),
    # README/CHANGELOG 须放在 ".md" 通配条目之前：查找首个命中即 break，放后面会被遮蔽
    ("README.md", {"VersionCheck", "DocSnippetCheck"}),
    ("CHANGELOG.md", {"VersionCheck"}),
    (".md", {"DocSnippetCheck", "org.swelement.demo.SampleCodeCheck"}),
    ("docs/generated", {"CatalogGen"}),
    ("pom.xml", {"VersionCheck"}),
]
# 万向依赖（基类/主题/全局安装）：引用方遍布全部组件，快检子集无意义——直接建议
# 全量（仍会跑变更类自身检查，但提示词升级）
WIDE_BLAST = ("src/org/swelement/core/theme/",
              "src/org/swelement/framework/AstAbstractComponent.java",
              "src/org/swelement/core/GlassPane.java")


def git_lines(args):
    p = subprocess.run(["git", "-C", ROOT] + args, capture_output=True,
                       encoding="utf-8", errors="replace")
    if p.returncode != 0:
        sys.stderr.write(p.stderr or "git 失败\n")
        sys.exit(2)
    return (p.stdout or "").splitlines()


def collect_changed_files(since=None, files=None):
    """变更路径集合（仓库相对、正斜杠）+ 新增文件集合（discover 守卫用）。"""
    if files:
        return set(f.replace("\\", "/") for f in files), set()
    out, added = set(), set()
    if since:
        out |= set(git_lines(["diff", "--name-only", since]))
    for line in git_lines(["status", "--porcelain"]):
        st, p = line[:2], line[3:].strip().strip('"')
        if " -> " in p:                      # rename 取新名
            p = p.split(" -> ", 1)[1]
        p = p.replace("\\", "/")
        if p.endswith("/") or "__pycache__" in p:
            continue                         # 目录项/字节码缓存：非变更实体
        out.add(p)
        if st.strip(" ") and set(st) & set("A?") and p.endswith(".java") \
                and p.startswith("src/"):
            added.add(p)                     # 新增未跟踪/已暂存源文件
    return out, added


def src_fqn(path):
    """仓库相对路径 → FQN。src/org/swelement/... 按包展开；tools/*.java（默认包）
    取简名；不属源码树返回 None。"""
    p = path.replace("\\", "/")
    if p.startswith("src/org/swelement/") and p.endswith(".java"):
        return ".".join(p[:-5].split("/")[1:])
    if p.startswith("tools/") and p.endswith(".java"):
        return os.path.basename(p)[:-5]      # 默认包类（DocSnippetCheck 等）
    return None


def bat_identities():
    """bat 清单检查标识（保序）：命令里的 org.swelement.* token 或默认包工具名
    （见下方元组）。返回 [(ident, cmd), ...]。"""
    out = []
    for cmd in rc.parse_bat_commands():
        ident = None
        for a in cmd[1:]:
            if re.match(r"^org\.swelement\.[\w.]+$", a) \
                    or a in ("DocSnippetCheck", "CatalogGen", "VersionCheck",
                             "RuntimeAssertCheck", "LogDirectWriteCheck", "I18nKeyCheck", "LayerBoundaryCheck"):
                ident = a
                break
        if ident:
            out.append((ident, cmd))
    return out


def sync_resources(changed):
    """resources 变更文件 → out/ 对应路径（快检路径自己的资源同步）。"""
    n = 0
    for p in sorted(changed):
        norm = p.replace("\\", "/")
        if not norm.startswith("src/org/swelement/resources/"):
            continue
        src = os.path.join(ROOT, norm)
        dst = os.path.join(ROOT, "out", norm[len("src/"):])
        if not os.path.exists(src):                  # src 已删的资源：out 里的旧拷贝一并清掉
            if os.path.exists(dst):
                os.remove(dst)
                print("清除已删资源的旧拷贝 out/%s" % norm[len("src/"):])
            continue
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        shutil.copy2(src, dst)
        print("资源同步 out/%s" % norm[len("src/"):])
        n += 1
    return n


def compile_changed(changed):
    """增量编译变更 .java（src/ 一次批量 javac；tools/、mcp-server/ 走 bat 内联
    编译步——步骤命令里含文件名，按子串匹配选取）。返回退出码。"""
    src_files, other = [], []
    for p in sorted(changed):
        norm = p.replace("\\", "/")
        if not norm.endswith(".java"):
            continue
        if not os.path.exists(os.path.join(ROOT, norm)):
            print("（已删除，跳过编译）%s" % norm)
            continue
        if norm.startswith("src/"):
            src_files.append(norm)
        else:
            other.append(norm)
    if src_files:
        print("增量编译 %d 个源文件..." % len(src_files))
        p = subprocess.run([rc.JAVAC, "-encoding", "UTF-8", "-nowarn",
                            "-cp", "out", "-d", "out"] + src_files,
                           cwd=ROOT, capture_output=True, encoding="utf-8",
                           errors="replace")
        if p.returncode != 0:
            sys.stderr.write((p.stderr or "") + "\n编译失败\n")
            return 2
    for p in other:
        base = os.path.basename(p)
        for step in rc.bat_compile_steps():
            if base in " ".join(step):
                print("重编（bat 编译步）：%s" % base)
                r = subprocess.run(step, cwd=ROOT, capture_output=True,
                                   encoding="utf-8", errors="replace")
                if r.returncode != 0:
                    sys.stderr.write((r.stderr or "") + "\n编译失败\n")
                    return 2
    return 0


def main():
    ap = argparse.ArgumentParser(description="变更驱动快检（快检≠全量，提交前仍须全量门禁）")
    ap.add_argument("--since", metavar="REF", help="git 基线（如 HEAD~1），含其后提交+工作区")
    ap.add_argument("--files", nargs="+", metavar="PATH", help="显式指定变更路径")
    ap.add_argument("--list-only", action="store_true", help="只显示圈定结果不执行")
    args = ap.parse_args()

    changed, added = collect_changed_files(since=args.since, files=args.files)
    if not changed:
        print("无变更（工作区干净）——无需快检")
        return 0

    wide = sorted(p for p in changed if p.startswith(WIDE_BLAST))
    for p in wide:
        print("⚠ 万向依赖变更（%s）——引用方遍布全部组件，本子集仅含自身检查，"
              "本次提交/合并前务必全量 run-checks.bat" % p)
    for p in sorted(changed):
        if p.startswith(("run-checks.bat", "build.bat", "tools/", "docs/generated/",
                         "mcp-server/")):
            print("⚠ 门禁/工具/目录口径变更（%s）——提交前务必全量" % p)

    idents = bat_identities()
    ident_set = set(i for i, _ in idents)
    affected = set()
    for p in sorted(changed):
        f = src_fqn(p)
        if f:
            f = rc.SELF_CHECK_FORWARDS.get(f, f)   # 转发别名（如废弃的旧类名）：自检在它转去的那个类里
            if f in ident_set:
                affected.add(f)
            continue
        for sub, adds in NONJAVA_MAP:
            if sub in p:
                affected |= {a for a in adds if a in ident_set}
                break
    # 静态门禁：产品源码有任何变更都重跑（秒级）
    if any(p.replace("\\", "/").startswith("src/org/swelement/") for p in changed):
        affected |= {t for t in ("RuntimeAssertCheck", "LogDirectWriteCheck", "I18nKeyCheck", "LayerBoundaryCheck")
                     if t in ident_set}
    junit_needed = any(p.replace("\\", "/").startswith("test/java/") for p in changed)
    # 新增 src .java 未入清单 → discover 守卫补跑（自检已写但清单漏登记的漂移口）
    disc_new = []
    if added:
        disc_new = sorted(rc.discover_selfcheck_classes() - ident_set - set(rc.SELF_CHECK_FORWARDS))

    print("变更 %d 个文件；快检子集 %d 项（全量清单 %d 项）：" % (
        len(changed), len(affected) + len(disc_new), len(idents)))
    for f in sorted(changed):
        print("  变更  %s" % f)
    for a in sorted(affected):
        print("  检查  %s" % a)
    for d in disc_new:
        print("  补跑  %s（新增自检未入 bat 清单——discover 守卫）" % d)

    selected = [cmd for i, cmd in idents if i in affected]
    selected += [[rc.JAVA, "-ea", "-cp", "out", d] for d in disc_new]
    skip = rc.skip_map()
    if skip:
        selected = [c for c in selected if not any(a in skip for a in c)]
        for k in skip:
            print("平台豁免（%s）：%s" % (sys.platform, k))
    if junit_needed:
        print("  补跑  JUnit 整套（test/java 有变更）")
    if args.list_only:
        return 0
    if not selected and not junit_needed:
        print("快检子集为空（变更无自身自检入口，如纯数据类/资源）——"
              "跨组件回归由提交前全量兜底")
        return 0

    cc = compile_changed(changed)
    if cc:
        return cc
    sync_resources(changed)

    failed = []
    for i, c in enumerate(selected, 1):
        r, _out, disp = rc.run_one("QUICK", i, len(selected), c, None)
        if r != 0:
            failed.append(disp)
    junit_failed = False
    if junit_needed:
        print("")
        print("变更涉及 test/java —— 补跑整套 JUnit：")
        cwd0 = os.getcwd()
        os.chdir(ROOT)
        try:
            junit_failed = bool(rc.cmd_junit())
        finally:
            os.chdir(cwd0)
    print("")
    if failed or junit_failed:
        if junit_failed:
            print("JUnit 补跑失败——test/java 编译或用例有失败（见上方 JUnit 输出）")
        if failed:
            print("%d of %d QUICK CHECKS FAILED: %s" % (len(failed), len(selected), failed))
        print("快检失败——修复后重跑；提交/合并前仍须全量 run-checks.bat")
        return 1
    if junit_needed and not selected:
        print("ALL 0 QUICK CHECKS PASSED（自检子集为空——本变更只动测试，整套 JUnit 已补跑并绿）")
    elif junit_needed:
        print("ALL %d QUICK CHECKS PASSED（变更类自身子集 + JUnit 整套已补跑）" % len(selected))
    else:
        print("ALL %d QUICK CHECKS PASSED（变更类自身子集）" % len(selected))
    print("提醒：快检只覆盖变更类自身，不覆盖引用方——提交/合并/推送前仍须全量 "
          "run-checks.bat")
    return 0


if __name__ == "__main__":
    sys.exit(main())
