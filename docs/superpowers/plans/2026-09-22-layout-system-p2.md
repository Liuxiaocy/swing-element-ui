# 布局体系 P2 实施计划（Layout System P2）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 落地 spec §10 P2 批次：Mac 主题退役（T10b，v1.0 breaking change）、AstListPage 列表页模板 + bind 分页联动（T8）、AstSplit 主从分栏（T9）、AstContainer 尺寸可配（T10a）、ComponentShowcase 新增"布局"分类页（T10，不新建独立 demo）。

**Architecture:** Mac 退役是纯机械清理（删类/删分支/收编断言矩阵），必须最先做（拆掉高度双轨，后续不再维护 mac 分支）；三个新组件复用 P1 的 token/原语（ListPage 内部用 AstColumn+AstSpace 组装、Split 基于 JSplitPane 主题化）；showcase 页消费全部 P1/P2 新组件作为验收。

**Tech Stack:** Java 8 Swing，零依赖；测试 = selfCheck 断言（`java -ea`），聚合 `run-checks.bat`（当前 147 条）+ `build.bat` 级联（105 项）。

**Spec:** `docs/superpowers/specs/2026-09-21-layout-system-design.md`（§8/§12/§10 的 T8/T9/T10/T10b）。

## Global Constraints

- JDK 8，零第三方依赖；间距只经 `Space`/Theme token（P1 确定性四律已生效）。
- 新组件：中文 javadoc + selfCheck 像素级几何断言 + main() 入口 + run-checks 条目（sed 后必须 `unix2dos run-checks.bat`）。
- 单类自检用 `C:\Program Files\Java\jdk1.8.0_311\bin\java.exe -ea -cp out <类>`；权威门禁 `cmd //c build.bat && cmd //c run-checks.bat`。
- 测试窗口必须 `setVisible(true)` 后 dispose（从未显示的窗口 dispose 不触发 AWT 退出 → EDT 挂死）；异常路径不得跳过 dispose。
- **不新建独立 demo 类**（spec §13）；本批不改 49 个既有 demo（Mac 退役波及的除外，那属删除非迁移）。
- 提交信息：`feat(layout): ...` / `refactor(theme): ...`，中文。

---

### Task 1: Mac 主题退役（T10b，先于一切）

**Files:**
- Delete: `src/org/swelement/core/theme/ElementMacTheme.java`、`ElementMacDarkTheme.java`
- Delete: `src/org/swelement/ui/MacTrafficLights.java`、`src/org/swelement/demo/MacTrafficLightsDemo.java`
- Modify: `src/org/swelement/core/theme/Theme.java`（删 `isMacStyle()` default 方法及其 javadoc）
- Modify: ~25 个 ui 组件（删 33 处 `isMacStyle()` 分支，保留非 mac 路径；删 MAC_RADIUS/MAC_HEIGHT/MAC_HPAD 等私有常量）
- Modify: `src/org/swelement/core/theme/ThemeManager.java`（删两主题注册；四主题断言矩阵收编为双主题：注册顺序 light→dark、size==2、builtIn 清单）
- Modify: `src/org/swelement/core/ElementTheme.java`、`core/AnimatedPopup.java`、`core/Easing.java`、`chart/ChartPalette.java`（grep "mac" 命中处按语义清理）
- Modify: `src/org/swelement/demo/ComponentShowcase.java`、`FrameworkDemo.java`（主题切换器删 mac 两项，共 6 处 element-mac 引用）
- Modify: `run-checks.bat`（删 MacTrafficLightsDemo 等 mac 条目，分母收编）
- Modify: `CHANGELOG.md`（[未发布] 段记 BREAKING：移除 element-mac/-mac-dark 主题与 MacTrafficLights）
- Modify: `README.md`/`progress.md` 若提及四主题则同步为双主题

**Interfaces:**
- Produces: 双主题世界（element-light/element-dark）；`Theme` 接口不再有 `isMacStyle()`；`getControlHeight` {40,32,28} 全主题唯一（P1 已定，无覆写残留）。

- [ ] **Step 1: 全量定位** —— `grep -rn "isMacStyle\|ElementMacTheme\|ElementMacDarkTheme\|MacTrafficLights\|element-mac\|MAC_RADIUS\|MAC_HEIGHT\|MAC_HPAD" src run-checks.bat docs README.md | sort` 输出存清单，逐类处理并在报告列出每处处置。
- [ ] **Step 2: 删 4 个文件 + Theme.isMacStyle()**。删文件用 `git rm`。
- [ ] **Step 3: 33 处 isMacStyle 分支**——模式一律"条件删、保非 mac 路径"：`boolean mac = theme().isMacStyle(); ...mac ? A : B...` → 直接用 B；`if (theme().isMacStyle()) {...}` 块整体删；仅 mac 路径引用的常量/字段/方法（如 macHeader、lights 相关）一并删。涉及 AstDialog/AstNotification 的交通灯逻辑：删 lights 组件与 applyHeaderMode 分支，固定非 mac 关闭 × 路径（保留 closeX）。
- [ ] **Step 4: ThemeManager 收编**——注册只剩 light/dark；selfCheck 中 `themes.size()==4`、`builtIn.get(2)/(3)`、`setCurrent("element-mac")` 等断言改为双主题等价断言；`ensureDefaultTheme` javadoc"四主题"改"双主题"。
- [ ] **Step 5: core/chart/demo 残留**——按 Step 1 清单逐处处理（ChartPalette/Easing/AnimatedPopup 的 mac 命中多为注释或色板微调，按语义删或改写）。
- [ ] **Step 6: run-checks.bat**——删 MacTrafficLights 条目（[4/147]）等 mac 相关，重排分母 147→N（sed + unix2dos）。
- [ ] **Step 7: 文档**——CHANGELOG.md 顶部加 `## [未发布]` 段：`### BREAKING CHANGES` 列移除项与迁移建议（element-mac 用户改用 element-light；交通灯标题栏回归标准关闭 ×）；README/progress 四主题表述改双主题。
- [ ] **Step 8: 验证**——`cmd //c build.bat && cmd //c run-checks.bat` 全绿（分母 N）；`grep -rn "isMacStyle\|ElementMac\|MacTrafficLights\|element-mac" src run-checks.bat` 零命中。
- [ ] **Step 9: Commit** `refactor(theme): Mac 主题退役——双主题收编，v1.0 breaking change（布局 T10b）`

### Task 2: AstListPage 列表页模板 + bind 分页联动（T8）

**Files:**
- Create: `src/org/swelement/ui/AstListPage.java`
- Modify: `run-checks.bat`（+1）

**Interfaces:**
- Consumes: P1 `Space`/`AstColumn`；既有 `AstTable.setRows(List<Object[]>)`（AstTable.java:448）、`AstPagination(int,int,int)`/`setTotal(int)`/`addPageChangeListener(IntConsumer)`/`getCurrentPage()`。
- Produces: `AstListPage()`；`setFilter(Component)`/`setToolbar(Component)`/`setTable(Component)`/`setPagination(Component)`；`static bind(AstTable, AstPagination, List<Object[]>, int pageSize)`。

核心实现（selfCheck 断言四槽间距精确值 + bind 切片正确）：

```java
public class AstListPage extends AstContainerComponent {
    private JComponent filter, toolbar, table, pager;
    private final AstColumn col;

    public AstListPage() {
        setLayout(new BorderLayout());
        col = new AstColumn(Space.SM); // 组装列：filter/toolbar 在 NORTH 区
        setOpaque(false);
    }
    /** 筛选区（建议 AstGrid）：与表格间距 GROUP(24)。 */
    public void setFilter(Component f) {
        if (f == null) throw new IllegalArgumentException("filter must not be null");
        filter = wrap(f); relayout();
    }
    /** 可选工具行（建议 AstRow）：与表格间距 INLINE(8)。 */
    public void setToolbar(Component b) {
        if (b == null) throw new IllegalArgumentException("toolbar must not be null");
        toolbar = wrap(b); relayout();
    }
    private JComponent wrap(Component c) {
        if (!(c instanceof JComponent)) { AstPanel p = new AstPanel(new BorderLayout()); p.add(c); return p; }
        return (JComponent) c;
    }
    private void relayout() {
        removeAll();
        if (filter != null || toolbar != null) {
            AstColumn head = new AstColumn(Space.SM);
            if (filter != null) head.add(filter);
            if (toolbar != null) head.add(toolbar, AstColumn.FILL_WIDTH);
            // filter-表格 = GROUP：head 自身与 CENTER 间距靠 head 底部补 (GROUP-SM)
            head.setBorder(BorderFactory.createEmptyBorder(0, 0, theme().getSpaceGroup() - theme().getSpaceSm(), 0));
            add(head, BorderLayout.NORTH);
        }
        if (table != null) add(table, BorderLayout.CENTER);
        if (pager != null) {
            JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
            south.setOpaque(false);
            south.setBorder(BorderFactory.createEmptyBorder(theme().getSpaceElement(), 0, 0, 0));
            south.add(pager);
            add(south, BorderLayout.SOUTH);
        }
        revalidate(); repaint();
    }
    /** 表格：居中拉伸填满剩余空间。 */
    public void setTable(Component t) { if (t == null) throw new IllegalArgumentException("table must not be null"); table = wrap(t); relayout(); }
    /** 分页器（建议 AstPagination）：右对齐，与表格间距 ELEMENT(16)。 */
    public void setPagination(Component p) { if (p == null) throw new IllegalArgumentException("pager must not be null"); pager = wrap(p); relayout(); }

    /** 全量数据翻页样板：pager.setTotal(页数)，翻页回调按页切片 table.setRows(...)。 */
    public static void bind(final AstTable table, final AstPagination pager, final List<Object[]> allRows, final int pageSize) {
        if (table == null || pager == null || allRows == null) throw new IllegalArgumentException("bind args must not be null");
        if (pageSize < 1) throw new IllegalArgumentException("pageSize: " + pageSize);
        final java.util.function.IntConsumer slice = new java.util.function.IntConsumer() {
            public void accept(int page) {
                int from = Math.min((page - 1) * pageSize, allRows.size());
                int to = Math.min(from + pageSize, allRows.size());
                table.setRows(new java.util.ArrayList<Object[]>(allRows.subList(from, to)));
            }
        };
        pager.setTotal(allRows.size());
        pager.addPageChangeListener(slice);
        slice.accept(pager.getCurrentPage()); // 首屏
    }
}
```
（javadoc/自检按本库惯例补全；selfCheck：filter-表格 24、toolbar-表格 8、表格-分页 16、bind 三页切片行数 10/10/5 之类精确断言；setFilter(null) IAE。）

- [ ] 实现+自检+run-checks（N→N+1）→ `feat(layout): AstListPage 列表页模板+bind 分页联动（布局 T8）`

### Task 3: AstSplit 主从分栏（T9）

**Files:**
- Create: `src/org/swelement/ui/AstSplit.java`
- Modify: `run-checks.bat`（+1）

**Interfaces:** Produces: `AstSplit(Component first, Component second)`（水平，默认比例 0.3）；`setResizeWeight(double)`（0.0~1.0，越界 IAE）；`setOrientation(int)`（沿用 JSplitPane.HORIZONTAL/VERTICAL 常量）。

要点：包一层 JSplitPane（setOpaque(false)、continuousLayout(true)、oneTouch 不开、dividerSize 1、divider 背景色接 `theme().getBorderBase()`（UIManager put 或自定义 DividerPainter——实现从简：`setUI(null)` 保默认再覆 paintDivider 不可行，取 BasicSplitPaneUI 子类化 paint 不必要；**采用最简**：dividerSize=1 + setBackground(borderBase) + setBorder(null)），first 最小宽 160（setMinimumSize）。onThemeUpdated 刷新 divider 色。selfCheck：divider 宽 1、默认比例 0.3（getResizeWeight、dividerLocation/宽度≈0.3W±2）、setResizeWeight(1.5) IAE。

- [ ] 实现+自检+run-checks → `feat(layout): AstSplit 主题化主从分栏（布局 T9）`

### Task 4: AstContainer 尺寸可配（T10a）

**Files:**
- Modify: `src/org/swelement/ui/AstContainer.java`

**Interfaces:** Produces: `setHeaderHeight(int)`（默认 64，<40 IAE）、`setAsideWidth(int)`（默认 220，<160 IAE）、`setFooterHeight(int)`（默认 48，<32 IAE）。字段化三常量；setHeader/setAside/setFooter/setVertical 路径改读字段；selfCheck 补三 setter 正常/越界断言（现有断言用常量处改读默认字段值，行为零变化）。

- [ ] 实现+自检（run-checks 无新条目）→ `feat(layout): AstContainer 页头/侧栏/页脚尺寸可配（布局 T10a）`

### Task 5: ComponentShowcase"布局"分类页（T10b，不新建 demo）

**Files:**
- Modify: `src/org/swelement/demo/ComponentShowcase.java`

按该文件既有注册表模式新增"布局"分类，一页四节（AstSection 组织）：①原语演示（Row/Column/Space/Panel 透明与面板模式混排）；②AstGrid 两列筛选区 + AstForm 双列 + setActions；③AstListPage 实景（AstTable 3 列×25 行假数据 + AstGrid 筛选 + AstPagination bind 联动翻页可用）；④AstSplit 主从 + AstContainer 三 setter。内容自足（不依赖已退役 demo）。验证：编译过 + showcase main 人工目视（自检不自动化目视）+ 全量绿。

- [ ] 实现 → `feat(demo): ComponentShowcase 布局分类页——P1/P2 布局体系实景展示（布局 T10b）`

---

## 依赖与顺序

Task 1（Mac 退役）先行 → Task 2 → Task 3 → Task 4（互相独立，可并行但串行执行）→ Task 5（消费全部）。终审整分支后合并。

## 风险

| 风险 | 缓解 |
|---|---|
| Mac 分支删除改坏非 mac 路径 | 每步全量 run-checks；分支保留非 mac 路径的语义逐处核对 |
| AstDialog/AstNotification 交通灯删除后标题栏布局塌陷 | 两组件 selfCheck 必须全过；showcase 目视 |
| showcase 注册表结构未知 | Task 5 执行者先读 ComponentShowcase 既有分类注册模式再仿写 |
