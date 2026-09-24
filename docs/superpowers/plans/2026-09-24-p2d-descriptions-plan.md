# P2-D AstDescriptions 描述列表实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** `ui/AstDescriptions`（键值对高密度展示：N 列等宽网格/跨列 span/边框与无边框两形态/标签三档对齐/可选标题）。

**Architecture:** extends AstDisplayComponent 自绘（P2-A/P2-B 先例）：条目按加入序消费列槽（span 钳制 cols）、等宽列、行高 default 档 32；边框形态画表格线（label 底 fillBase/value 底 fillBlank），无边框形态以 Space 语义 token 排版（确定性四律）。i18n 零新增（label/value 全业务提供）。

**Tech Stack:** Java 8 Swing / Graphics2D；零新依赖、一个新文件。

**Spec:** `docs/superpowers/specs/2026-09-24-descriptions-design.md`（§2-5；排布算法与像素断言为其裁决）

## Global Constraints

- 零第三方依赖、JDK 8；一个新文件 `src/org/swelement/ui/AstDescriptions.java`；脚本挂项一次 /134→/135（python 字节安全重编号）。
- 间距/尺寸只用 Space 枚举与 SizeTier（确定性四律）：CELL_PAD 系现场对齐 AstTableCore 口径；行高 default 档 32。
- 对比度：label（fillBase 底与无边框底两形态）与 value ≥4.5 双主题 assertContrast。
- 像素断言 ⑴-⑺ 不可弱化（判据/容差可调需报告）；IAE 消息附违规值。
- 每任务一提交；快速循环 JDK8 + `-encoding UTF-8`；门禁 build.bat；T2 收尾 run-checks.bat。

## File Structure

- Create: `src/org/swelement/ui/AstDescriptions.java`（T1）
- Modify: `build.bat`、`run-checks.bat`（T1 挂项 /134→/135）
- Create: `docs/components/descriptions.md`、Modify: `CHANGELOG.md`（T2）

---

### Task 1: AstDescriptions 组件 + 脚本挂项（134→135）

**Files:**
- Create: `src/org/swelement/ui/AstDescriptions.java`
- Modify: `build.bat`、`run-checks.bat`

**Interfaces:**
- Produces:
  - `public AstDescriptions(int columns)`（<1 → IAE 附值）
  - `public void setTitle(String)`（null = 无标题）/ `public void setBorderVisible(boolean)` / `public void setLabelAlign(Align)`（枚举 LEFT/CENTER/RIGHT，null → IAE）
  - `public void addItem(String label, String value)` / `public void addItem(String label, String value, int span)`（label 非 null → IAE；span <1 → IAE 附值；span > columns 钳制为 columns——javadoc 声明）
  - `public void clearItems()`；`public int getItemCount()`

- [ ] **Step 1: RED**——`java -ea -cp out org.swelement.ui.AstDescriptions` → `ClassNotFoundException`。

- [ ] **Step 2: 实现 + selfCheck（GREEN；排布算法与渲染=规格）**

实现要点：
1. 排布：遍历条目消费槽位（行内剩余 < span 时换行；span > 剩余且 span ≤ cols 时也可换行腾出整段——**裁定：简单换行**，即槽不足即换行，行尾留白）；换行后 span 钳制为 min(span, cols)。selfCheck ⑵ 的期望位置按此口径断言。
2. 绘制序（边框形态）：外框 → 单元底（label fillBase / value fillBlank）→ 分隔线（label|value 与列间 borderBase 1px）→ label（对齐档）→ value（LEFT，省略号）。无边框形态：无底无线，label textSecondary + value textPrimary，行间 spaceSm。
3. 尺寸：`getPreferredSize` = 标题带(可选) + 行数×32 + 内边距（spaceMd 系）；宽度超用时文本省略号。
4. selfCheck 像素断言 ⑴-⑺（spec §4 逐条；离屏渲染助手现场对齐 AstControlChart/AstGantt 式样；固定样例：3 列、5 项含一个 span=2 项、特征文本）：
   - ⑴ 3 列 5 项两行排布（第二行 2 项），label/value 墨迹位置 ±2px
   - ⑵ span=2 项 value 墨迹起点在第二列槽且跨两列宽（对照单列项）
   - ⑶ 边框形态外框/分隔线墨迹；无边框形态无线 + label 色 = textSecondary
   - ⑷ 标题有/无两态墨迹
   - ⑸ RIGHT 对齐 label 墨迹靠右 ±2px
   - ⑹ label（fillBase 底/无边框底两形态）与 value ≥4.5 双主题
   - ⑺ 超长值省略号不出格（对照短值）
   - 另加：构造/校验 IAE 全套（columns<1、span<1、null label、null align 附值）

- [ ] **Step 3: 快速循环（GREEN）→ 脚本挂项 /134→/135 → `build.bat` → 0 → `run-checks.bat` → `ALL 135 CHECKS PASSED`**

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/ui/AstDescriptions.java build.bat run-checks.bat
git commit -m "feat(desc): AstDescriptions 描述列表——N 列/跨列/边框两态/标签对齐（P2-D）"
```

---

### Task 2: 组件页 + CHANGELOG + 收尾

**Files:**
- Create: `docs/components/descriptions.md`
- Modify: `CHANGELOG.md`

- [ ] **Step 1: 组件页**（照 wafermap/gantt 结构；片段真实编译）：构建（列数）、addItem/span、两形态切换、标签对齐、V1 边界（动态增删局部刷新/value renderer/loading = 不做）。

- [ ] **Step 2: CHANGELOG**（[未发布]）：

```markdown
- AstDescriptions 描述列表（P2-D）：N 列等宽网格键值对展示——跨列 span、边框/无边框两形态、标签三档对齐、可选标题；间距/尺寸全 token（确定性四律）。自检 134→135 项。
```

- [ ] **Step 3: `cmd //c run-checks.bat` → FAILED=0**

- [ ] **Step 4: 提交**

```bash
git add docs/components/descriptions.md CHANGELOG.md
git commit -m "docs(desc): 描述列表组件页与 CHANGELOG 条目（P2-D）"
```

## 验收标准（整计划）

1. 排布/钳制/校验全断言（columns/span/label/align IAE 附值）；像素 ⑴-⑺ 全在位。
2. 边框两形态与双主题对比度闭环；确定性四律（Space/SizeTier）落实。
3. 脚本 134→135 推进一致；`build.bat`/`run-checks.bat` 全绿（组件页片段真实编译）。
4. 每任务一提交，触及文件限定（T1：组件+两脚本；T2：组件页+CHANGELOG）。
