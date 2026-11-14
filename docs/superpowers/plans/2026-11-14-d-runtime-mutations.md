# Wave10 批次 D 余项 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 10 组件约 25 个单方法——移除项 trio+final 解封三件+运行时参数四件。

**Architecture:** 每件在既有装配路径旁补运行时变更口：内部列表摘除与 UI 同步、final 字段解封（字段去 final+setter 重算/失效）、参数 setter 触发该件既有重建/重绘路径。全部纯新增零破坏。

**Tech Stack:** Java 8 Swing / selfCheck 钉（模型断言+像素/颜色断言）。

**Spec:** `docs/superpowers/specs/2026-11-14-d-runtime-mutations-design.md`

## Global Constraints

- 纯新增 API 零破坏；Image/Tag/Card final 解封与 Carousel 高度尊重均为审计定缺陷的修复口径；复合视图零改动
- 边界口径：越界 IOOBE（ContextMenu/Collapse/Segmented/Carousel removeItem 等）/ min≥max 或 ≤0 IAE（Gauge setRange/Carousel setInterval）/ 列数下界校验（Descriptions/Grid setColumns）/ null IAE 与各件既有先例对齐
- 选中/当前索引钳制语义：Segmented 删选中项→钳剩余末位或 -1；Carousel removeSlide 后当前索引钳制；Gauge 值钳制到新量程
- RED=编译红（新 API 钉先加→build.bat 记录首错→实现→转绿）；探针不入库；**变异日志落盘**（AssertionError 原文+md5 与 green 互异）
- offline 扫描收口用 **Python 字节精确口径**（W9 复审教训：MSYS grep -o 多字节邻接截断假幽灵）
- 重编译只走 `cmd //c build.bat`（JDK8）——绝不用 PATH 新 JDK 单文件 javac 污染 out/；门禁 `cmd //c run-checks.bat`（221 项；RETRY 后 PASS 合格；两次均败→BLOCKED）；杀冒烟进程 `jps -l` 差集只杀本次 PID（常驻 McpServer 绝不可杀）
- 分支 `feat/d-runtime-mutations`；提交信息中文随库内先例

---

### Task 1: 移除项 trio + final 解封三件

**Files:**
- Modify: `src/org/swelement/ui/AstContextMenu.java`（项列表+弹层装配区/selfCheck）
- Modify: `src/org/swelement/ui/AstCollapse.java`（私有 items+UI 面板区/selfCheck）
- Modify: `src/org/swelement/ui/AstSegmented.java`（选中索引区/selfCheck）
- Modify: `src/org/swelement/ui/AstImage.java`（image final 字段+paint/selfCheck）
- Modify: `src/org/swelement/ui/AstTag.java`（type 字段+paint/selfCheck）
- Modify: `src/org/swelement/ui/AstCard.java`（title 字区/selfCheck）
- Test: 各文件 selfCheck

**Interfaces:**
- Produces: `AstContextMenu.removeItem(int)/clear()/setItemEnabled(int,boolean)`；`AstCollapse.removeItem(int)/clearItems()`；`AstSegmented.removeItem(int)/clearItems()/setItems(String...)`；`AstImage.setImage(Image)/setIcon(Icon)`；`AstTag.setType(Type)`；`AstCard.setTitle(String)`——T3 文档引用面。

- [ ] **Step 1: RED——六件 selfCheck 各加钉（编译红）**

钉要点（spec §1/§2 逐条）：

```java
// ContextMenu：removeItem 后 getItemCount 减+重弹层装配（show 后项数一致）+越界 IOOBE；
//              clear 后空+键盘/宿主挂接保留（挂接宿主后 clear 再 addItem 仍可弹）；
//              setItemEnabled(0,false) 后该项不可触发（合成点击不派发——或以内部 enabled 态断言，取可观测口）
// Collapse：removeItem(0) 后 getItemCount 减+对应面板从 UI 消失（组件数断言）+展开索引重映射
//           （原展开 index 2 删 index 0 后 isOpen(1)==true）+clearItems 后空+越界 IOOBE
// Segmented：removeItem 删非选中→选中不变；删选中→钳剩余末位（或空时 -1）；
//            setItems("A","B") 后 getItemCount==2+选中复位；clearItems 后 -1；越界 IOOBE
// Image：setImage(新图) 后 getImage()==新引用+getPreferredSize()==新图尺寸+重绘（repaint 计数或脏区断言——取可观测口）
// Tag：setType(DANGER) 后 getType()==DANGER+前景/背景色按 DANGER token 派生断言（色等式）
// Card：setTitle("新标题") 后标题标签文本==新值+首选宽度变化方向正确（或标题组件文本断言）
```

Run: `cmd //c build.bat` → 编译红（各 API 符号不存在）记录六件首错。

- [ ] **Step 2: 实现六件（每件读既有装配路径后落位）**

| 件 | 实现锚点与要点 |
|---|---|
| ContextMenu | 内部项列表（读字段名）remove+弹层内容重建（复用既有装配私有路径）；clear 清列表不清宿主挂接/键盘绑定；setItemEnabled 置项 enabled 标志（若 Item 无标志则补字段+渲染/触发守卫——读 Item 结构） |
| Collapse | items 列表与对应 UI 面板同步摘除（removeAll 不可用——审计：与内部列表对不上；逐面板 remove）；展开索引集按位移重映射（删 idx 前：>idx 减一，==idx 移除） |
| Segmented | 项列表+按钮组同步；选中钳制：删后 index>removed 减一、==removed 钳剩余末位（空→-1 且清通知？——钳制**不发**选择事件，javadoc 注明程序性复位）；setItems=clearItems+逐 add |
| Image | `image` 字段去 final+`setImage(Image)`（null IAE——对齐库内惯例）重算首选尺寸+revalidate+repaint；`setIcon(Icon)` 经 ImageIcon 包装走 setImage |
| Tag | `type` 字段去 final+setType（null IAE）——paint 已按 type 取 token 派生色则零特判（读 paint 核实，若色在构造期预计算则移到 paint 期或 setter 重算——取最小改动） |
| Card | `title` 字段去 final+setTitle（null→空串，对齐 setText 惯例）更新标题标签+revalidate（宽度可能变） |

- [ ] **Step 3: 转绿+变异抽查**

Run: 六件 selfCheck 全 OK。变异抽查三处（落盘）：Segmented 删钳制→钳制钉红；Collapse 删索引重映射→重映射钉红；Tag setType 不重派生色→色等式钉红；恢复复绿。

- [ ] **Step 4: 门禁+Commit**

Run: `cmd //c run-checks.bat`
```bash
git add src/org/swelement/ui/AstContextMenu.java src/org/swelement/ui/AstCollapse.java src/org/swelement/ui/AstSegmented.java src/org/swelement/ui/AstImage.java src/org/swelement/ui/AstTag.java src/org/swelement/ui/AstCard.java
git commit -m "feat(ui): W10-T1——移除项 trio（ContextMenu removeItem·clear·setItemEnabled/Collapse removeItem·clearItems+展开索引重映射/Segmented removeItem·clearItems·setItems+选中钳制）+final 解封三件（Image setImage·setIcon/Tag setType/Card setTitle——审计定缺陷修复口径）"
```

---

### Task 2: 运行时参数四件

**Files:**
- Modify: `src/org/swelement/ui/AstGauge.java`（min/max final+刻度缓存区/selfCheck）
- Modify: `src/org/swelement/ui/AstDescriptions.java`（columns final+栅格装配区/selfCheck）
- Modify: `src/org/swelement/ui/AstGrid.java`（columns final+栅格区/selfCheck）
- Modify: `src/org/swelement/ui/AstCarousel.java`（AUTO_INTERVAL/首选尺寸/slides 列表区/selfCheck）
- Test: 各文件 selfCheck

**Interfaces:**
- Produces: `AstGauge.setRange(double,double)`；`AstDescriptions.setColumns(int)`；`AstGrid.setColumns(int)`；`AstCarousel.setInterval(int)/setHeight(int)/setSlides(java.util.List)/addSlide(SlidePainter)/removeSlide(int)`——T3 文档引用面。

- [ ] **Step 1: RED——四件 selfCheck 各加钉（编译红）**

钉要点（spec §3 逐条）：Gauge setRange(0,200) 后 getMin()==0/getMax()==200+**刻度缓存重建**（新量程刻度值断言——读缓存可观测口）+值 150 在量程内不动、原值超新量程钳制+min≥max IAE；Descriptions setColumns(2) 后栅格 2 列（子项位置断言）+下界 IAE（<1）；Grid 同构+重排后子项可见数不变；Carousel setInterval(10000) 后自动播放间隔==10000（计时器可观测口）+≤0 IAE+**重臂**（改间隔后仍自动切页——若 autoplay 开）；setHeight(300) 后 getPreferredSize().height==300（且 setPreferredSize 亦被尊重——行为修正钉）；setSlides(3 张) 后 getSlideCount()==3+当前索引钳制；removeSlide(当前) 钳制；removeSlide 后空列表空态（getCurrent()==-1 或既有空态口）；越界 IOOBE。

- [ ] **Step 2: 实现四件**

| 件 | 实现锚点与要点 |
|---|---|
| Gauge | min/max 去 final+setRange（min≥max IAE）——**刻度缓存失效重建**（读缓存字段/构建方法，setRange 后置失效或重建）+当前值钳到新量程+repaint |
| Descriptions | columns 去 final+setColumns（<1 IAE）——栅格重排（复用既有装配路径重建条目布局，条目数据不动） |
| Grid | columns 去 final+setColumns（<1 IAE）——重建栅格约束+子项重排（复用构造装配逻辑抽用） |
| Carousel | setInterval：字段+计时器重臂（读 autoplay Timer 管理）；setHeight：preferredSize 字段+**getPreferredSize 覆写尊重**（未显式设时回退既有 480×220 公式——审计：现忽略 setPreferredSize 属缺陷）；setSlides=清+批量（当前索引复位 0）；addSlide 追加；removeSlide 摘除+当前索引钳制+空列表空态 |

- [ ] **Step 3: 转绿+变异抽查**

变异抽查两处（落盘）：Gauge 删缓存重建→刻度钉红；Carousel 删高度尊重→preferredSize 钉红；恢复复绿。Run: 四件 selfCheck 全 OK。

- [ ] **Step 4: 门禁+Commit**

Run: `cmd //c run-checks.bat`
```bash
git add src/org/swelement/ui/AstGauge.java src/org/swelement/ui/AstDescriptions.java src/org/swelement/ui/AstGrid.java src/org/swelement/ui/AstCarousel.java
git commit -m "feat(ui): W10-T2——运行时参数四件（Gauge setRange+刻度缓存重建+值钳制/Descriptions·Grid setColumns 栅格重排/Carousel setInterval 重臂+setHeight 尊重首选尺寸（行为修正）+setSlides·addSlide·removeSlide 索引钳制空态）"
```

---

### Task 3: 交付面收口

**Files:**
- Modify: demo 各件并入既有页一景（Tag 换型按钮/Collapse 删分组/Gauge 量程切换/Carousel 间隔调整等——按组件注册页定）
- Modify: `docs/components/` 十篇（context-menu/collapse/segmented/image/tag/card/gauge/descriptions/grid/carousel——实际篇名 `ls docs/components/` 为准）
- Modify: `docs/offline.html`；`CHANGELOG.md`
- Test: 全量门禁

**Interfaces:**
- Consumes: T1/T2 全部 API（各任务 Produces）

- [ ] **Step 1: demo 实景**

十件各一景（按钮驱动的运行时变更——Tag setType「运行中→停机」/Collapse removeItem/Gauge setRange/Carousel setInterval+setHeight 等）；i18n 新键四源同步。

- [ ] **Step 2: docs+offline+CHANGELOG**

十篇补方法节（签名+示例真编译）；offline 各段同步+全量模式扫描收口（**Python 字节精确口径**：`re.findall(r'(set|add|remove|clear)[A-Z]\w*', text)` 对 offline 与 src 全量比对——幽灵=0+25 新名全入）；CHANGELOG [未发布] 段 feat 条目置段首。

- [ ] **Step 3: 全量门禁+Commit**

Run: `cmd //c run-checks.bat`（报告实际项数）
```bash
git status --short   # 核对清单
git add <按清单逐项>
git commit -m "docs(ui,demo): W10-T3——批次 D 余项交付面（demo 十景运行时变更/docs 十篇+offline 全量扫描同步/CHANGELOG feat 条目）"
```
