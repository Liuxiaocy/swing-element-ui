# P1-C③ 表头筛选漏斗 UI 实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 表头漏斗图标（FILTER_FILLED 双色态）→ AstPopover 筛选面板（输入+确定/清除），接通既有 RowFilter 列筛选内核；命中分流保证排序交互不受影响。

**Architecture:** ElementHeaderRenderer 扩展漏斗绘制（`x = w−30`，双色态）；表头 mousePressed 现有排序分支**之前**插漏斗命中分流（组行早退仍最优先）；面板 = AstPopover(DOWN) + AstInput + 确定/清除按钮，提交走既有 `setFilter`（空文本=清除语义）。门面只增一个只读访问器 `getColumnFilter(int)`。

**Tech Stack:** Java 8 Swing；AstIcon/AstPopover/AstInput/AstButton 均为库内既有组件，零新依赖、零新文件。

**Spec:** `docs/superpowers/specs/2026-09-24-table-filter-ui-design.md`（§2-6；本计划的裁权来源）

## Global Constraints

- 零新文件；改动限于 `AstTableCore.java`、`AstTable.java`、`CHANGELOG.md`（两脚本不动——无新自检入口）。
- 硬编码色禁令照旧：漏斗两态色 = `theme().getPrimary()` / `theme().getTextPlaceholder()`；对比度断言 primary vs headerBg ≥3:1（非文本）双主题。
- 命中分流**必须插在既有排序分支之前**且不破坏既有早退（resize/drag 优先、组行早退）；既有排序循环行为不得变。
- 遍历/命中遵守 P1-C① 裁定注记（本任务不涉及数据行遍历，仅表头）。
- 行号锚为 2026-09-24 快照（main@41a2838），执行以内容锚为准；AstPopover/AstInput/AstButton 的具体 API 现场对齐（Ruling-1），但 **§5 断言清单不得弱化**。
- 每任务一提交；快速循环两文件同编 + 对应 main；门禁 `cmd //c build.bat`；T2 收尾 `cmd //c run-checks.bat`。

## File Structure

- Modify: `src/org/swelement/ui/AstTableCore.java`（T1：漏斗渲染 + 命中分流 + 筛选面板 + getColumnFilter + selfCheck）
- Modify: `src/org/swelement/ui/AstTable.java`（T2：getColumnFilter 转发 + javadoc 债 + 门面 selfCheck）
- Modify: `CHANGELOG.md`（T2）

---

### Task 1: AstTableCore 漏斗渲染 + 命中分流 + 面板 + selfCheck

**Files:**
- Modify: `src/org/swelement/ui/AstTableCore.java`

**Interfaces:**
- Consumes: `AstIcon.paintIcon(Type.FILTER_FILLED, Color, int, float)`；AstPopover/AstInput/AstButton 构造与弹层 API（现场读）；既有 `filterQueries`（私有 Map，内核内直读）、`setFilter(int, String)`；表头 `mousePressed`（现场锚 L261-282）；`ElementHeaderRenderer.paintComponent`（现场锚 L1900-1934，chevron `cx = w − 14`）。
- Produces:
  - 表头漏斗渲染 + 命中分流 + 筛选面板（行为规格见 Step 2/3）
  - `public String getColumnFilter(int leafCol)`（内核层；T2 门面转发）

- [ ] **Step 1: 渲染——ElementHeaderRenderer.paintComponent 追加漏斗（chevron 绘制之前）**

在现有 chevron 逻辑之前插入（现场变量名对齐：`w/h`、`groupRowHeight()`、`leafForPaint`）：

```java
            // 漏斗入口（P1-C③）：右缘 w−30，为 chevron（w−14）让位；窄列（<44）不画
            if (w >= 44) {
                String q = filterQueries.get(leafForPaint);
                Color fc = (q != null) ? ThemeManager.getCurrent().getPrimary()
                        : ThemeManager.getCurrent().getTextPlaceholder();
                g2.setColor(fc);
                AstIcon.paintIcon(g2, AstIcon.Type.FILTER_FILLED, fc, 12, 0f);
                // paintIcon 以 (0,0) 为原点画 12px——需平移至目标位：
                Graphics2D gi = (Graphics2D) g2.create();
                gi.translate(w - 30, groupRowHeight() + (h - groupRowHeight() - 12) / 2);
                AstIcon.paintIcon(gi, AstIcon.Type.FILTER_FILLED, fc, 12, 0f);
                gi.dispose();
            }
```

⚠️ 上面片段同时写了 setColor 与 translate 两次调用示范——实现时保留 translate 版本（第一句 setColor 与 g2 直画删除）；
`AstIcon.paintIcon(Graphics2D, Type, Color, int, float)` 签名现场核对。漏斗 hit 区（命中用）= `[w−40, w−12]`。

- [ ] **Step 2: 命中分流（表头 mousePressed 现有"组行早退"之后、sortable 判定之前）**

```java
                // 漏斗命中（P1-C③）：先于排序分流；叶子行带内 x∈[w−40, w−12]
                java.awt.Rectangle hr = h.getHeaderRect(viewCol);
                int localX = e.getX() - hr.x;
                if (e.getY() >= groupRowHeight() && hr.width >= 44
                        && localX >= hr.width - 40 && localX <= hr.width - 12) {
                    openFilterPopover(viewCol, hr);
                    return;
                }
```

（`viewCol` 在既有代码中已求出；`getHeaderRect`/坐标换算按现场 JTableHeader API 核对。）

- [ ] **Step 3: 筛选面板（openFilterPopover 实现）**

```java
        /** 打开列筛选面板（P1-C③）：AstPopover(DOWN) + 输入（预填当前 query）+ 确定/清除。 */
        private void openFilterPopover(int viewCol, java.awt.Rectangle headerRect) {
            int leaf = table.convertColumnIndexToModel(viewCol);
            // AstPopover/AstInput/AstButton 具体构造与 show/close API 现场读源码对齐（Ruling-1）；
            // 行为契约：
            //   1) 输入框预填 filterQueries.getOrDefault(leaf, "")，打开即获得焦点并全选
            //   2) 确定：setFilter(leaf, 输入文本)（空文本=清除，内核既有语义）→ 关闭面板
            //   3) 清除：setFilter(leaf, null) → 关闭面板；ENTER 等价确定
            //   4) 面板宿主 = 表头该列矩形（方向 DOWN）；关闭后表头重绘（漏斗态更新）
        }
```

实现须满足上述四条行为契约（selfCheck 断言它们）；AstPopover 无直接 close 则用其 dismiss/触发机制现场解法并在报告说明。

- [ ] **Step 4: getColumnFilter 访问器（filterQueries 区附近）**

```java
    /** 该列当前筛选 query（无筛选返回 null；P1-C③ 漏斗状态渲染与业务状态展示用）。 */
    public String getColumnFilter(int leafCol) {
        return filterQueries.get(leafCol);
    }
```

- [ ] **Step 5: 内核 selfCheck（挂进现有 selfCheck；离屏渲染与合成事件助手现场复用）**

断言清单（判据现场细化，**条目不可删**；冲突 → BLOCKED）：

```java
        // P1-C③：表头筛选漏斗
        // ⑴ 无 query：各列表头 w−30 附近 12px 区存在 placeholder 色（getTextPlaceholder 精确匹配）墨迹；
        //    有 query 后该列变为 primary 色墨迹（同法）
        // ⑵ 命中分流：合成表头 mousePressed 于漏斗区（w−30 中心）→ 面板打开（popover 可见性断言/现场判定）
        //    且排序 leaf/dir 不变；再于标题区点击 → 排序循环 NONE→ASC 照常（基线对照）
        // ⑶ 面板行为：面板输入"子串"→ 确定 → getRowCount() 按包含匹配变化且 getColumnFilter 返回该子串；
        //    清除 → 行数恢复、getColumnFilter 为 null
        // ⑷ 窄列（<44）与组列表头：窄列无漏斗墨迹、命中不触发面板；组列表头漏斗在叶子行带
        // ⑸ 对比度：primary vs headerBg ≥3:1（非文本，light/dark 双主题）
```

- [ ] **Step 6: 快速循环（GREEN）→ `cmd //c build.bat` → 0**

- [ ] **Step 7: 提交**

```bash
git add src/org/swelement/ui/AstTableCore.java
git commit -m "feat(table): 表头筛选漏斗——双色态图标/命中分流/AstPopover 筛选面板（P1-C③）"
```

---

### Task 2: 门面转发 + javadoc 债 + CHANGELOG + 收尾

**Files:**
- Modify: `src/org/swelement/ui/AstTable.java`、`CHANGELOG.md`

- [ ] **Step 1: 门面转发（setFilter/clearFilter 附近）**

```java
    /**
     * 该列当前筛选 query（无筛选返回 null）。表头漏斗入口设置的同源状态；
     * 亦可用于业务侧筛选状态展示。
     */
    public String getColumnFilter(int leafCol) {
        return core.getColumnFilter(leafCol);
    }
```

- [ ] **Step 2: javadoc 债清偿**

类 javadoc"筛选：……表头漏斗 UI 未随 2.0 重实现，筛选入口由业务经 API 挂接"条目改为已实现表述（漏斗入口 + 面板 + 双色态 + 窄列守卫 + V1 限制：无值域勾选/无 hover tooltip/键盘路径走 API——引用 spec §6）。setFilter javadoc 补一句"表头漏斗入口与本校验同源（getColumnFilter 可查）"。

- [ ] **Step 3: 门面 selfCheck**——`getColumnFilter` 与内核 setFilter/clearFilter 联动断言（设→查→清→null）。

- [ ] **Step 4: CHANGELOG**（[未发布]，照抄前两条目风格）：

```markdown
- 表头筛选漏斗（P1-C③）：表头每列漏斗图标（未筛选 placeholder 色/已筛选 primary 色）→ AstPopover 筛选面板（输入预填+确定/清除，ENTER 提交），走既有 RowFilter 列包含匹配、多列 AND 内核；命中分流不干扰表头排序；窄列（<44px）隐藏入口。门面新增 getColumnFilter(leafCol)。类 javadoc 同步清偿"漏斗 UI 未重实现"过时表述。
```

- [ ] **Step 5: 快速循环 → build.bat → 0 → run-checks.bat → FAILED=0**

- [ ] **Step 6: 提交**

```bash
git add src/org/swelement/ui/AstTable.java CHANGELOG.md
git commit -m "feat(table): getColumnFilter 门面转发与漏斗入口 javadoc 清偿（P1-C③）"
```

## 验收标准（整计划）

1. spec §2-§5 全部有实现 + selfCheck 断言（渲染/命中/面板/窄列/组列/对比度逐条；条目不可弱化）。
2. 既有表头交互零回归（排序循环、resize/drag 优先、组行早退均有基线对照断言）。
3. 类 javadoc"漏斗 UI 未重实现"表述清偿；CHANGELOG 准确。
4. 每任务一提交，触及文件限定（T1：AstTableCore；T2：AstTable+CHANGELOG）。
