#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
生成离线单文件 HTML 文档（零外部依赖、零网络）。
用法：python generate-offline.py  → 生成 docs/offline.html
"""
import os, re, html, sys

# 输出按 UTF-8、与系统区域无关（英文 Windows 管道/重定向输出是 cp1252，中文 print 会崩）；
# 根因与实证见 tools/run-checks.py 的同名守卫
for _stream in (sys.stdout, sys.stderr):
    _stream.reconfigure(encoding="utf-8", errors="replace")

ROOT = os.path.dirname(os.path.abspath(__file__))

def read_md(path):
    fp = os.path.join(ROOT, path)
    if os.path.exists(fp):
        return open(fp, encoding="utf-8").read()
    return ""

def _wide(ch):
    """CJK/全角字符判定（含标点与表意文字）。"""
    return ord(ch) >= 0x2E80

def _punct(ch):
    """全角标点/类型尖括号：拼接边界不补空格的字符（源文本此处本无空格）。"""
    if ch == "<":
        return True
    o = ord(ch)
    return 0x3000 <= o <= 0x303F or 0xFF00 <= o <= 0xFFEF or o in (0x2014, 0x2026, 0x00B7)

def _need_space(a, b):
    """拼接边界空格取舍：西文逗号分号后照源文本补空格；全角标点/尖括号边界与
    CJK 对 CJK 不补；其余（CJK 与西文相接）按仓库行文惯例补一个空格。"""
    if a in ",;":
        return True
    if _punct(a) or _punct(b):
        return False
    if _wide(a) and _wide(b):
        return False
    return True

def strip_inline_marks(text):
    """剥掉行内已配对的 **/`/~~ 标记，残余即跨行配对口径（与 inline 同序同语义）。"""
    text = re.sub(r"\*\*(.+?)\*\*", "", text)
    text = re.sub(r"`[^`]+`", "", text)
    text = re.sub(r"~~(.+?)~~", "", text)
    return text

def _join_segs(left, right):
    """跨行拼接：引用续行剥行首「>」；续行去前导空白；空格取舍见 _need_space。"""
    right = right.lstrip()
    if right.startswith(">"):
        right = right[1:].lstrip()
    left = left.rstrip()
    if not left or not right:
        return left + right
    return left + (" " if _need_space(left[-1], right[0]) else "") + right

def merge_group(group):
    """归并组内跨行对：某标记残余奇数次即开/闭一个跨行对，取涉及行区间的并集逐段拼接；
    任一标记到组尾仍未闭合（真孤例）则整组原样返回，防孤立标记吞并后文。"""
    if len(group) < 2:
        return group
    open_at = {"**": -1, "`": -1}
    spans = []
    for k, line in enumerate(group):
        resid = strip_inline_marks(line)
        for mark in ("**", "`"):
            if resid.count(mark) % 2:
                if open_at[mark] < 0:
                    open_at[mark] = k
                else:
                    spans.append((open_at[mark], k))
                    open_at[mark] = -1
    if not spans or open_at["**"] >= 0 or open_at["`"] >= 0:
        return group
    spans.sort()
    merged = [list(spans[0])]
    for s, e in spans[1:]:
        if s <= merged[-1][1] + 1:
            merged[-1][1] = max(merged[-1][1], e)
        else:
            merged.append([s, e])
    out = list(group)
    for s, e in merged:
        folded = out[s]
        for k in range(s + 1, e + 1):
            folded = _join_segs(folded, out[k])
            out[k] = None
        out[s] = folded
    return [x for x in out if x is not None]

def merge_crossline(lines):
    """段内跨行归并预处理：硬换行段落里拆行的 **...** / 反引号对先拼回单行再交逐行转换，
    消除跨行强调/行内码渲染成字面标记的泄漏。
    组界定：空行/围栏/表格/标题行断组，列表项只可作组首；围栏内代码不参与。"""
    out = []
    i, n = 0, len(lines)
    in_code = False
    while i < n:
        line = lines[i]
        if line.strip().startswith("```"):
            in_code = not in_code
            out.append(line)
            i += 1
            continue
        st = line.strip()
        if in_code or not st or st.startswith("|") or re.match(r"^#{1,4}\s+", line):
            out.append(line)
            i += 1
            continue
        group = [line]
        first_is_list = bool(re.match(r"^\s*[-*]\s+", line))
        j = i + 1
        while j < n:
            nxt = lines[j]
            ns = nxt.strip()
            if ns.startswith("```") or not ns or ns.startswith("|") \
                    or re.match(r"^#{1,4}\s+", nxt) \
                    or (first_is_list and re.match(r"^\s*[-*]\s+", nxt)):
                break
            group.append(nxt)
            j += 1
        out.extend(merge_group(group))
        i = j
    return out

def md_to_html(md):
    """极简 markdown → HTML（标题/代码块/列表/表格/粗体/删除线/行内码/链接）"""
    lines = merge_crossline(md.split("\n"))
    out = []
    in_code = False
    in_list = False
    in_table = False
    code_buf = []
    table_buf = []

    def esc(s):
        return html.escape(s, quote=False)

    def inline(s):
        s = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", s)
        s = re.sub(r"`([^`]+)`", r"<code>\1</code>", s)
        s = re.sub(r"~~(.+?)~~", r"<del>\1</del>", s)
        s = re.sub(r"\[([^\]]+)\]\(([^)]+)\)", r'<a href="\2">\1</a>', s)
        return s

    for line in lines:
        # 代码块
        if line.strip().startswith("```"):
            if in_code:
                out.append('<pre><code>%s</code></pre>' % esc("\n".join(code_buf)))
                code_buf = []
                in_code = False
            else:
                if in_list: out.append("</ul>"); in_list = False
                if in_table: out.append("</table>"); in_table = False
                in_code = True
            continue
        if in_code:
            code_buf.append(line)
            continue

        # 表格
        if line.strip().startswith("|"):
            if not in_table:
                if in_list: out.append("</ul>"); in_list = False
                out.append('<table class="md-table">')
                in_table = True
            cells = [c.strip() for c in line.strip().strip("|").split("|")]
            if all(re.match(r"^[-:]+$", c) for c in cells):
                continue  # 分隔行
            tag = "th" if not table_buf else "td"
            table_buf.append(True)
            out.append("<tr>%s</tr>" % "".join("<%s>%s</%s>" % (tag, inline(esc(c)), tag) for c in cells))
            continue
        elif in_table:
            out.append("</table>")
            in_table = False
            table_buf = []

        # 标题
        m = re.match(r"^(#{1,4})\s+(.+)", line)
        if m:
            if in_list: out.append("</ul>"); in_list = False
            level = len(m.group(1))
            out.append("<h%d>%s</h%d>" % (level, inline(esc(m.group(2))), level))
            continue

        # 列表
        if re.match(r"^\s*[-*]\s+", line):
            if not in_list:
                out.append("<ul>")
                in_list = True
            item = re.sub(r"^\s*[-*]\s+", "", line)
            out.append("<li>%s</li>" % inline(esc(item)))
            continue
        elif in_list:
            out.append("</ul>")
            in_list = False

        # 空行
        if not line.strip():
            continue

        # 普通段落
        out.append("<p>%s</p>" % inline(esc(line)))

    if in_code: out.append('<pre><code>%s</code></pre>' % esc("\n".join(code_buf)))
    if in_list: out.append("</ul>")
    if in_table: out.append("</table>")
    return "\n".join(out)

def collect_pages():
    """收集所有页面：教程 + 技术内幕 + 交流 + 组件文档"""
    pages = []
    # 按序收集
    sections = [
        ("教程", "tutorial", [
            ("目录", "tutorial/README.md"),
            ("01 框架介绍", "tutorial/01-introduction.md"),
            ("02 快速开始", "tutorial/02-quick-start.md"),
            ("03 核心概念", "tutorial/03-core-concepts.md"),
            ("04 表单族实战", "tutorial/04-form-deep-dive.md"),
            ("05 表格与数据", "tutorial/05-data-table.md"),
            ("06 图表系统", "tutorial/06-chart-system.md"),
            ("07 聚合业务件", "tutorial/07-business.md"),
            ("08 主题定制", "tutorial/08-theming.md"),
            ("09 高级功能", "tutorial/09-advanced.md"),
            ("10 扩展指南", "tutorial/10-custom-component.md"),
            ("11 维护指南", "tutorial/11-selfcheck.md"),
            ("12 FAQ", "tutorial/12-faq.md"),
        ]),
        ("技术内幕", "deep-dive", [
            ("动画引擎", "deep-dive/animation.md"),
            ("弹层生命周期", "deep-dive/popup.md"),
            ("主题公式", "deep-dive/theme.md"),
            ("表格架构", "deep-dive/table-internals.md"),
            ("图表引擎", "deep-dive/chart-engine.md"),
            ("i18n 两级取值链", "deep-dive/i18n.md"),
            ("性能优化", "deep-dive/performance.md"),
        ]),
        ("技术交流", "community", [
            ("架构决策记录", "community/adr.md"),
            ("贡献指南", "community/contributing.md"),
            ("设计取舍", "community/design-notes.md"),
        ]),
        ("组件文档", "components", []),
    ]

    # 组件文档动态收集
    comp_dir = os.path.join(ROOT, "components")
    if os.path.isdir(comp_dir):
        files = sorted(f for f in os.listdir(comp_dir) if f.endswith(".md") and f != "README.md")
        for f in files:
            name = f.replace(".md", "").replace("-", " ").title()
            sections[3][2].append((name, "components/" + f))

    return sections

def generate():
    sections = collect_pages()

    # 生成侧栏 + 内容区
    sidebar_html = []
    content_html = []

    for sec_title, sec_id, pages in sections:
        sidebar_html.append('<div class="nav-section">%s</div>' % sec_title)
        for title, path in pages:
            page_id = path.replace("/", "_").replace(".md", "")
            sidebar_html.append('<a href="#" onclick="showPage(\'%s\');return false;" class="nav-link" data-page="%s">%s</a>' % (page_id, page_id, title))

            md = read_md(path)
            if md:
                content_html.append('<div class="page" id="page_%s">%s</div>' % (page_id, md_to_html(md)))

    css = """
    * { margin:0; padding:0; box-sizing:border-box; }
    body { font-family:'Segoe UI','Microsoft YaHei',sans-serif; background:#1e1e2e; color:#cdd6f4; display:flex; height:100vh; }
    .sidebar { width:240px; background:#181825; overflow-y:auto; padding:16px 0; flex-shrink:0; border-right:1px solid #313244; }
    .nav-section { padding:12px 16px 4px; font-size:11px; color:#89b4fa; text-transform:uppercase; letter-spacing:1px; font-weight:600; }
    .nav-link { display:block; padding:5px 16px 5px 24px; color:#a6adc8; text-decoration:none; font-size:13px; border-left:2px solid transparent; }
    .nav-link:hover { color:#cdd6f4; background:#313244; }
    .nav-link.active { color:#89b4fa; border-left-color:#89b4fa; background:#313244; }
    .main { flex:1; overflow-y:auto; padding:24px 40px; }
    .page { display:none; max-width:900px; margin:0 auto; }
    .page.active { display:block; }
    h1 { color:#89b4fa; margin:16px 0 12px; font-size:24px; border-bottom:1px solid #313244; padding-bottom:8px; }
    h2 { color:#b4befe; margin:20px 0 8px; font-size:18px; }
    h3 { color:#a6adc8; margin:16px 0 6px; font-size:15px; }
    p { margin:6px 0; line-height:1.7; font-size:14px; }
    ul { margin:6px 0 6px 20px; }
    li { margin:3px 0; font-size:14px; line-height:1.5; }
    a { color:#89b4fa; }
    code { background:#313244; padding:1px 5px; border-radius:3px; font-family:Consolas,monospace; font-size:13px; color:#f9e2af; }
    pre { background:#11111b; padding:12px 16px; border-radius:8px; overflow-x:auto; margin:8px 0; }
    pre code { background:none; padding:0; color:#cdd6f4; font-size:13px; line-height:1.5; }
    .md-table { border-collapse:collapse; margin:8px 0; width:100%; }
    .md-table th, .md-table td { border:1px solid #45475a; padding:6px 12px; text-align:left; font-size:13px; }
    .md-table th { background:#313244; color:#89b4fa; }
    strong { color:#f9e2af; }
    del { text-decoration:line-through; color:#a6adc8; }
    blockquote { border-left:3px solid #45475a; padding:4px 12px; margin:8px 0; color:#a6adc8; }
    """

    js = """
    function showPage(id) {
        document.querySelectorAll('.page').forEach(p => p.classList.remove('active'));
        document.querySelectorAll('.nav-link').forEach(a => a.classList.remove('active'));
        var page = document.getElementById('page_' + id);
        var link = document.querySelector('[data-page="' + id + '"]');
        if (page) page.classList.add('active');
        if (link) link.classList.add('active');
    }
    // 默认显示第一页
    document.addEventListener('DOMContentLoaded', function() {
        var first = document.querySelector('.nav-link');
        if (first) showPage(first.dataset.page);
    });
    """

    doc = """<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="UTF-8">
<title>Swing Element UI · 离线文档</title>
<style>%s</style>
</head>
<body>
<nav class="sidebar">%s</nav>
<main class="main">%s</main>
<script>%s</script>
</body>
</html>""" % (css, "\n".join(sidebar_html), "\n".join(content_html), js)

    out_path = os.path.join(ROOT, "offline.html")
    with open(out_path, "w", encoding="utf-8") as f:
        f.write(doc)
    size = os.path.getsize(out_path)
    print("生成完成: docs/offline.html (%.1f KB)" % (size / 1024))
    print("双击浏览器打开即可，零网络零依赖。")

if __name__ == "__main__":
    generate()
