"""反向验证工具（项目通用）。

用途：按项目强制规约，写完断言后必须**临时回退修复**、确认断言真的会红（exit != 0 且报
AssertionError），再还原 —— 以证明断言不是空转。

本脚本把「破坏 → 编译 → 运行 → 判定 → 还原」封装成一次调用，避免手工来回改文件出错。

用法：
    python tools/reverse-verify.py \
        --file src/org/swelement/ui/AstForm.java \
        --find "                revalidate();" \
        --replace "                // REVERSE-VERIFY: revalidate();" \
        --class org.swelement.ui.AstForm

    # 多文件 / 多破坏点：--file 可重复；--find 与 --replace 按顺序配对，数量必须相等
    # 额外给被测程序传参：--args --selfcheck

要点：
- 以二进制读写并保留原有行尾（CRLF/LF），不会把整个文件重写成另一种行尾。
- Java 输出按 GBK 解码（中文 Windows 控制台默认字符集），否则断言文案是乱码。
- 无论成败都从备份还原；还原后会再跑一次，确认已回到全绿。
- 判定标准：`run_rc != 0` 且输出里出现 AssertionError/Exception → 断言有效。
"""
import argparse
import os
import shutil
import subprocess
import sys

# 输出按 UTF-8、与系统区域无关（英文 Windows 管道/重定向输出是 cp1252，中文 print 会崩）；
# 根因与实证见 run-checks.py 的同名守卫
for _stream in (sys.stdout, sys.stderr):
    _stream.reconfigure(encoding="utf-8", errors="replace")

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
import importlib.util
_spec = importlib.util.spec_from_file_location(
    "run_checks_mod", os.path.join(ROOT, "tools", "run-checks.py"))
_rc = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(_rc)
JAVA, JAVAC = _rc.find_java()


def decode(b):
    for enc in ("gbk", "utf-8"):
        try:
            return b.decode(enc)
        except Exception:
            continue
    return b.decode("utf-8", "replace")


def read_normalized(path):
    """返回 (文本, 原行尾)。文本统一为 \\n。"""
    raw = open(path, "rb").read()
    nl = b"\r\n" if b"\r\n" in raw else b"\n"
    return raw.decode("utf-8").replace("\r\n", "\n"), nl.decode("ascii")


def write_with_nl(path, text, nl):
    data = text.replace("\n", nl).encode("utf-8")
    open(path, "wb").write(data)


def run(cmd, timeout=180):
    try:
        p = subprocess.run(cmd, cwd=ROOT, capture_output=True, timeout=timeout)
        return p.returncode, decode((p.stdout or b"") + (p.stderr or b""))
    except subprocess.TimeoutExpired as e:
        return 124, decode((e.stdout or b"") + (e.stderr or b"")) + "\n[TIMEOUT]"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--file", action="append", required=True)
    ap.add_argument("--find", action="append", required=True)
    ap.add_argument("--replace", action="append", required=True)
    ap.add_argument("--class", dest="classes", action="append", required=True)
    ap.add_argument("--args", dest="extra", action="append", default=[])
    ap.add_argument("--only-first-failure", action="store_true", default=True)
    a = ap.parse_args()

    if len(a.find) != len(a.replace):
        print("ERROR: --find 与 --replace 数量必须相等")
        return 2

    # 备份
    backups = {}
    for f in a.file:
        p = os.path.join(ROOT, f)
        if not os.path.exists(p):
            print("ERROR: 文件不存在 " + p)
            return 2
        b = p + ".revbak"
        shutil.copyfile(p, b)
        backups[p] = b

    verdict = None
    try:
        # 施加破坏
        changed = 0
        for p in backups:
            text, nl = read_normalized(p)
            for find, repl in zip(a.find, a.replace):
                n = text.count(find)
                if n == 0:
                    print("WARN: %s 未找到破坏点片段: %r" % (os.path.basename(p), find[:60]))
                    continue
                text = text.replace(find, repl)
                changed += n
            write_with_nl(p, text, nl)
        print("已施加破坏点 %d 处（%d 个文件）" % (changed, len(a.file)))
        if changed == 0:
            verdict = "**破坏点未命中**：脚本参数需修正"
            return 3

        # 编译
        rc, out = run([JAVAC, "-encoding", "UTF-8", "-cp", "out", "-d", "out"] + a.file)
        print("compile rc=%d" % rc)
        if rc != 0:
            print(out[:800])
            verdict = "编译失败（破坏点写坏了语法）—— 请换一个破坏点"
            return 3

        # 运行
        for cls in a.classes:
            cmd = [JAVA, "-ea", "-cp", "out", cls] + a.extra
            rc, out = run(cmd)
            hits = [ln.strip() for ln in out.splitlines()
                    if "AssertionError" in ln or "Exception" in ln]
            print("[破坏后] %s rc=%d" % (cls, rc))
            if out.strip():
                print(out[:900])
            if rc != 0 and hits:
                verdict = "OK 断言有效（破坏后真实失败）"
                for ln in hits[:3]:
                    print("  " + ln)
            elif rc == 124:
                verdict = "**挂死**（超时）—— 破坏点导致 JVM 不退出，需修自检收尾"
            else:
                verdict = "**未抓到失败** —— 断言可能是空转，需升级为行为级断言"
            if verdict.startswith("OK"):
                break
    finally:
        for p, b in backups.items():
            shutil.copyfile(b, p)
            os.remove(b)
        print("已还原 %d 个文件" % len(backups))

    print("=" * 48)
    print("判定：" + str(verdict))

    # 还原后复核：应回到全绿
    rc, out = run([JAVAC, "-encoding", "UTF-8", "-cp", "out", "-d", "out"] + a.file)
    ok = True
    for cls in a.classes:
        r, o = run([JAVA, "-ea", "-cp", "out", cls] + a.extra)
        print("[还原后] %s rc=%d" % (cls, r))
        if r != 0:
            ok = False
            print(o[:500])
    print("还原后全绿" if (ok and rc == 0) else "**还原后未全绿，请检查**")
    return 0 if (verdict and verdict.startswith("OK") and ok) else 1


if __name__ == "__main__":
    sys.exit(main())
