#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""把 run-checks.bat 的编号重排成 1..真实编号块数。

run-checks.bat 每个检查项以 echo [n/T] 开头，n/T 是写死的字面量。新增或删除检查项之后运行：
    python tools/gate-renumber.py
行首编号块按出现顺序把分子重排成 1..N、分母统一成 N；"ALL T CHECKS PASSED"（含头注释里
那句）改成 N。注释或别处出现的 [数字/数字] 不在行首 echo 上，不动其分子。
交叉校验：编号块数 != set /a TOTAL+=1 行数时打印两边数字并以非零退出码结束、不写文件——
防止增删检查项时漏写/多写计数自增导致无声漂移（编号与 TOTAL 统计对不上）。
按字节读写，保持 CRLF；幂等（连跑两次结果一致）。
"""
import os
import re
import sys

# 输出按 UTF-8、与系统区域无关（英文 Windows 管道/重定向输出是 cp1252，中文 print 会崩）；
# 根因与实证见 run-checks.py 的同名守卫
for _stream in (sys.stdout, sys.stderr):
    _stream.reconfigure(encoding="utf-8", errors="replace")

BAT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "run-checks.bat")


def main():
    raw = open(BAT, "rb").read()
    text = raw.decode("utf-8")
    total = len(re.findall(r"^echo \[\d+/\d+\]", text, re.M))
    if total == 0:
        sys.exit("no numbered blocks found in " + BAT)
    increments = len(re.findall(r"^set /a TOTAL\+=1\r?$", text, re.M))
    if increments != total:
        sys.exit("%s: 编号块数 %d != set /a TOTAL+=1 行数 %d——先补齐/删掉缺失的计数自增行，再重编号"
                 % (BAT, total, increments))
    counter = iter(range(1, total + 1))
    text = re.sub(r"^echo \[\d+/\d+\]",
                  lambda m: "echo [%d/%d]" % (next(counter), total),
                  text, flags=re.M)
    text = re.sub(r"ALL \d+ CHECKS PASSED", "ALL %d CHECKS PASSED" % total, text)
    open(BAT, "wb").write(text.encode("utf-8"))
    print("run-checks.bat: %d numbered blocks; renumbered 1..%d" % (total, total))


if __name__ == "__main__":
    main()
