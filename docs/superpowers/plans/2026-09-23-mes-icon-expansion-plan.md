# MES 图标扩展实施计划（AstIcon +27 枚）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `AstIcon.Type` 追加 27 枚 MES 行业矢量图标（设备状态/晶圆物料/工艺参数/批次操作/扫码流转五组），全部自绘、零新文件。

**Architecture:** 完全沿用 AstIcon 现有模式：`Type` 枚举常量 → `draw()` switch 分支 → 私有静态 `drawXxx(g2, s)` 绘制方法；0..1 归一化坐标 × s，`stroke(g2, s)` 统一笔画（`max(1.5, s×0.075)`、圆头线帽、圆角连接）。不引入颜色/动画/交互，图标颜色始终由调用方传主题 token，因此无新增对比度断言对象（对比度由消费方组件的 selfCheck 负责）。

**Tech Stack:** Java 8 Swing / Graphics2D（`java.awt.geom.*` 已在 AstIcon 导入），Maven/批处理双构建。

**Spec:**
- 需求基线：`docs/superpowers/specs/2026-09-23-mes-industry-gap-analysis.md`（§2.5/§4 P0"图标扩展"项）
- 总纲：`docs/superpowers/plans/2026-09-23-mes-roadmap.md`（P1-B）
- 设计文档说明：按 `component-design-guidelines.md` §6.1，重大修改需设计文档；本次扩展不涉及颜色方案/动画/新交互，几何规范与自检方案即本计划正文，本计划同时充当设计文档。

## Global Constraints

- 零第三方依赖，JDK 8 语法（`--release 8`），不新增任何文件，全部改动限于 `src/org/swelement/ui/AstIcon.java`（故无需改 build.bat 的 SOURCES）。
- **新枚举常量只能追加在 `DELETE_FILLED` 之后**：旧 20 个 int 常量与枚举序号锁定一致（selfCheck 断言），顺序即兼容性。
- 图标无固定颜色：一律 `g2` 当前色绘制，禁止在 draw 方法内取主题色或硬编码色值。
- 坐标全部走 0..1 归一化 × `s`；墨迹最大坐标 ≤ 0.96（留出笔画半宽，避免 16px 下裁边）。
- 禁止私建 `javax.swing.Timer`；本次为纯静态绘制，不涉及动画。
- 门禁：每任务提交前 `build.bat` 全绿；收尾 `run-checks.bat` 全绿。
- 注释/javadoc 中文，风格与 AstIcon 现有条目一致（一行为主）。

## File Structure

仅一个文件：

- Modify: `src/org/swelement/ui/AstIcon.java`
  - `Type` 枚举（约 L186-188）：追加 27 个常量（每组一个任务批次）
  - 类 javadoc 图标清单（L25-32）：计数与清单行
  - `Type` javadoc（L41-62）：计数与分组 `<ul>`
  - `draw(Graphics2D, Type, float)` switch（约 L474-547）：追加 27 个 case（在 `default: break;` 之前）
  - 绘制方法区末尾（`    // --- Self-check ---` 之前，约 L1243）：追加 27 个 draw 方法（每个新常量一个）
  - `selfCheck()`（L1343）：`TYPES.length == 60` 计数断言按任务推进 60→66→72→78→82→87

> 行号为 2026-09-23 快照，执行时以内容锚点为准（各任务给出精确 old/new 文本）。

## 验证命令（Git Bash 下）

- 快速循环（编译单文件 + 跑 AstIcon 自检）：
  `"/c/Program Files/Java/jdk1.8.0_311/bin/javac" -encoding UTF-8 -cp out -d out src/org/swelement/ui/AstIcon.java && "/c/Program Files/Java/jdk1.8.0_311/bin/java" -ea -cp out org.swelement.ui.AstIcon`
  > PATH 上的 javac 是 JDK 26 且默认 GBK 编码；本项目必须用 JDK 8 + `-encoding UTF-8`（与 build.bat 一致）。
- 全量门禁：`cmd //c build.bat`（编译全部 + 全组件 selfCheck，日志须含 `AstIcon self-check OK (NN icons)`）
- 收尾门禁：`cmd //c run-checks.bat`（121 项 + DocSnippetCheck）

---

### Task 1: MES 设备状态图标 6 枚（EQUIPMENT / RUN / STOP / IDLE / DOWN / MAINTENANCE）

**Files:**
- Modify: `src/org/swelement/ui/AstIcon.java`

**Interfaces:**
- Consumes: 私有助手 `stroke(Graphics2D, float s)`；`selfCheck()` 中"遍历全部 Type 渲染非白像素 > 3"的像素断言（新枚举自动被覆盖）。
- Produces: `Type.EQUIPMENT`(60) `Type.RUN`(61) `Type.STOP`(62) `Type.IDLE`(63) `Type.DOWN`(64) `Type.MAINTENANCE`(65)——后续设备看板/告警面板（P2 里程碑）按名消费；draw 方法 `drawEquipment/drawRun/drawStop/drawIdle/drawDown/drawMaintenance`。

- [ ] **Step 1: RED——追加枚举常量并更新计数断言（不加绘制）**

枚举追加。old_string（L186-188 区域）：

```java
        /** 实心垃圾桶：删除（危险操作、强调态） */
        DELETE_FILLED
    }
```

new_string：

```java
        /** 实心垃圾桶：删除（危险操作、强调态） */
        DELETE_FILLED,

        // ---------- MES 行业（设备/晶圆/工艺/批次/扫码，2026-09-23 扩展） ----------
        /** 机台设备：设备台账、机台列表 */
        EQUIPMENT,
        /** 运行（圆 + 实心三角）：设备运行态 */
        RUN,
        /** 停机（圆 + 实心方块）：设备停机态 */
        STOP,
        /** 待机（圆 + 双竖条）：设备待机/闲置态 */
        IDLE,
        /** 故障（八角 + 实心横杠）：设备故障/报警停机 */
        DOWN,
        /** 保养（扳手）：设备保养/维修（PM） */
        MAINTENANCE
    }
```

计数断言。old_string：

```java
        assert TYPES.length == 60 : "icon count, got " + TYPES.length;
```

new_string：

```java
        assert TYPES.length == 66 : "icon count, got " + TYPES.length;
```

Type javadoc 分组追加。old_string（分组 `<ul>` 末项）：

```java
     *   <li><b>内容与媒体</b>：{@link #CALENDAR} {@link #CLOCK} {@link #CAMERA} {@link #PHONE}
     *       {@link #LOCATION} {@link #UPLOAD} {@link #DOWNLOAD} {@link #DELETE_FILLED}</li>
     * </ul>
```

new_string：

```java
     *   <li><b>内容与媒体</b>：{@link #CALENDAR} {@link #CLOCK} {@link #CAMERA} {@link #PHONE}
     *       {@link #LOCATION} {@link #UPLOAD} {@link #DOWNLOAD} {@link #DELETE_FILLED}</li>
     *   <li><b>MES 设备状态</b>：{@link #EQUIPMENT} {@link #RUN} {@link #STOP}
     *       {@link #IDLE} {@link #DOWN} {@link #MAINTENANCE}</li>
     * </ul>
```

Type javadoc 计数。old_string：

```java
     * 图标类型，共 <b>60</b> 个，全部为矢量自绘（线宽随 {@code size} 缩放），下按用途分组：
```

new_string：

```java
     * 图标类型，共 <b>66</b> 个，全部为矢量自绘（线宽随 {@code size} 缩放），下按用途分组：
```

- [ ] **Step 2: 运行快速循环，确认 RED**

Run: `javac -cp out -d out src/org/swelement/ui/AstIcon.java && java -ea -cp out org.swelement.ui.AstIcon`
Expected: 编译通过，自检失败：`AssertionError: icon EQUIPMENT should draw visible pixels, nonWhite=0`

- [ ] **Step 3: GREEN——追加 switch 分支与 draw 方法**

switch 追加。old_string：

```java
            case DELETE_FILLED: drawDeleteFilled(g2, s); break;
            default: break;
```

new_string：

```java
            case DELETE_FILLED: drawDeleteFilled(g2, s); break;
            case EQUIPMENT: drawEquipment(g2, s); break;
            case RUN: drawRun(g2, s); break;
            case STOP: drawStop(g2, s); break;
            case IDLE: drawIdle(g2, s); break;
            case DOWN: drawDown(g2, s); break;
            case MAINTENANCE: drawMaintenance(g2, s); break;
            default: break;
```

draw 方法追加。old_string：

```java
    // --- Self-check ---
    @Override
    protected void selfCheck() {
```

new_string：

```java
    // ============ MES 行业图标（2026-09-23 扩展） ============

    /** 机台：方形机身 + 顶部主轴立柱 + 机身内主轴端圆 + 两条底脚。 */
    private static void drawEquipment(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new RoundRectangle2D.Float(s * 0.14f, s * 0.34f, s * 0.72f, s * 0.42f, s * 0.08f, s * 0.08f));
        Path2D p = new Path2D.Float();                       // 主轴立柱 + 底脚
        p.moveTo(s * 0.50f, s * 0.10f);
        p.lineTo(s * 0.50f, s * 0.34f);
        p.moveTo(s * 0.24f, s * 0.76f);
        p.lineTo(s * 0.24f, s * 0.86f);
        p.moveTo(s * 0.76f, s * 0.76f);
        p.lineTo(s * 0.76f, s * 0.86f);
        g2.draw(p);
        g2.draw(new Ellipse2D.Float(s * 0.42f, s * 0.47f, s * 0.16f, s * 0.16f)); // 主轴端
    }

    /** 运行：圆 + 内接实心三角（播放态）。 */
    private static void drawRun(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new Ellipse2D.Float(s * 0.10f, s * 0.10f, s * 0.80f, s * 0.80f));
        Path2D t = new Path2D.Float();
        t.moveTo(s * 0.40f, s * 0.32f);
        t.lineTo(s * 0.68f, s * 0.50f);
        t.lineTo(s * 0.40f, s * 0.68f);
        t.closePath();
        g2.fill(t);
    }

    /** 停机：圆 + 内接实心圆角方块。 */
    private static void drawStop(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new Ellipse2D.Float(s * 0.10f, s * 0.10f, s * 0.80f, s * 0.80f));
        g2.fill(new RoundRectangle2D.Float(s * 0.36f, s * 0.36f, s * 0.28f, s * 0.28f, s * 0.04f, s * 0.04f));
    }

    /** 待机：圆 + 两条实心竖条（暂停态）。 */
    private static void drawIdle(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new Ellipse2D.Float(s * 0.10f, s * 0.10f, s * 0.80f, s * 0.80f));
        g2.fill(new RoundRectangle2D.Float(s * 0.34f, s * 0.33f, s * 0.10f, s * 0.34f, s * 0.04f, s * 0.04f));
        g2.fill(new RoundRectangle2D.Float(s * 0.56f, s * 0.33f, s * 0.10f, s * 0.34f, s * 0.04f, s * 0.04f));
    }

    /** 故障：正八边形警示 + 中部实心横杠（禁止运行）。 */
    private static void drawDown(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D o = new Path2D.Float();
        o.moveTo(s * 0.30f, s * 0.10f);
        o.lineTo(s * 0.70f, s * 0.10f);
        o.lineTo(s * 0.90f, s * 0.30f);
        o.lineTo(s * 0.90f, s * 0.70f);
        o.lineTo(s * 0.70f, s * 0.90f);
        o.lineTo(s * 0.30f, s * 0.90f);
        o.lineTo(s * 0.10f, s * 0.70f);
        o.lineTo(s * 0.10f, s * 0.30f);
        o.closePath();
        g2.draw(o);
        Path2D bar = new Path2D.Float();
        bar.moveTo(s * 0.34f, s * 0.44f);
        bar.lineTo(s * 0.66f, s * 0.44f);
        bar.lineTo(s * 0.66f, s * 0.56f);
        bar.lineTo(s * 0.34f, s * 0.56f);
        bar.closePath();
        g2.fill(bar);
    }

    /** 保养：扳手——开口朝左上的圆弧钳头 + 朝右下的斜柄。 */
    private static void drawMaintenance(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new Arc2D.Float(s * 0.10f, s * 0.10f, s * 0.42f, s * 0.42f, 165f, 300f, Arc2D.OPEN));
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.42f, s * 0.42f);
        p.lineTo(s * 0.84f, s * 0.84f);
        g2.draw(p);
    }

    // --- Self-check ---
    @Override
    protected void selfCheck() {
```

- [ ] **Step 4: 运行快速循环，确认 GREEN**

Run: `javac -cp out -d out src/org/swelement/ui/AstIcon.java && java -ea -cp out org.swelement.ui.AstIcon`
Expected: 输出 `AstIcon self-check OK (66 icons)`

- [ ] **Step 5: 类 javadoc 图标清单同步**

old_string（类 javadoc 清单行，L30-32 区域）：

```java
 * CHEVRON_UP/DOWN/LEFT/RIGHT, DOUBLE_CHEVRON_LEFT/RIGHT, DELETE_FILLED。
```

new_string：

```java
 * CHEVRON_UP/DOWN/LEFT/RIGHT, DOUBLE_CHEVRON_LEFT/RIGHT, DELETE_FILLED,
 * EQUIPMENT, RUN, STOP, IDLE, DOWN, MAINTENANCE。
```

同文件类 javadoc 计数行。old_string：

```java
 * 图标清单（60 个，0..1 归一化坐标 ×size）：
```

new_string：

```java
 * 图标清单（66 个，0..1 归一化坐标 ×size）：
```

- [ ] **Step 6: 全量门禁 + 提交**

Run: `cmd //c build.bat`
Expected: 编译成功、全部组件 self-check 通过、日志含 `AstIcon self-check OK (66 icons)`

```bash
git add src/org/swelement/ui/AstIcon.java
git commit -m "feat(icon): MES 设备状态图标 6 枚（EQUIPMENT/RUN/STOP/IDLE/DOWN/MAINTENANCE）"
```

---

### Task 2: MES 晶圆物料图标 6 枚（WAFER / DIE / CASSETTE / LOT / MATERIAL / WAREHOUSE）

**Files:**
- Modify: `src/org/swelement/ui/AstIcon.java`

**Interfaces:**
- Consumes: 同 Task 1（stroke 助手 + 像素断言）。
- Produces: `Type.WAFER`(66) `Type.DIE`(67) `Type.CASSETTE`(68) `Type.LOT`(69) `Type.MATERIAL`(70) `Type.WAREHOUSE`(71)；draw 方法 `drawWafer/drawDie/drawCassette/drawLot/drawMaterial/drawWarehouse`。`WAFER/DIE` 为 P2-A Wafer Map 的图标素材。

- [ ] **Step 1: RED——追加枚举常量并更新计数断言 66→72**

枚举追加。old_string（Task 1 之后的枚举尾部）：

```java
        /** 保养（扳手）：设备保养/维修（PM） */
        MAINTENANCE
    }
```

new_string：

```java
        /** 保养（扳手）：设备保养/维修（PM） */
        MAINTENANCE,
        /** 晶圆（外圆 + die 网格 + 底部 notch）：硅片、晶圆相关页面 */
        WAFER,
        /** 芯粒（2×2 分格正方形）：die、颗粒 */
        DIE,
        /** 硅片盒（开口容器 + 晶圆侧视线）：cassette、花篮 */
        CASSETTE,
        /** 批次（叠放两层）：lot、批次列表 */
        LOT,
        /** 物料（纸箱 + 开盖）：物料、耗材 */
        MATERIAL,
        /** 仓库（山墙房形 + 门）：仓库、库存 */
        WAREHOUSE
    }
```

计数断言。old_string：`assert TYPES.length == 66 : "icon count, got " + TYPES.length;`
new_string：`assert TYPES.length == 72 : "icon count, got " + TYPES.length;`

Type javadoc 分组追加。old_string：

```java
     *   <li><b>MES 设备状态</b>：{@link #EQUIPMENT} {@link #RUN} {@link #STOP}
     *       {@link #IDLE} {@link #DOWN} {@link #MAINTENANCE}</li>
     * </ul>
```

new_string：

```java
     *   <li><b>MES 设备状态</b>：{@link #EQUIPMENT} {@link #RUN} {@link #STOP}
     *       {@link #IDLE} {@link #DOWN} {@link #MAINTENANCE}</li>
     *   <li><b>MES 晶圆物料</b>：{@link #WAFER} {@link #DIE} {@link #CASSETTE}
     *       {@link #LOT} {@link #MATERIAL} {@link #WAREHOUSE}</li>
     * </ul>
```

Type javadoc 计数 66→72、类 javadoc 计数 66→72、类 javadoc 清单行
`* EQUIPMENT, RUN, STOP, IDLE, DOWN, MAINTENANCE。` →
`* EQUIPMENT, RUN, STOP, IDLE, DOWN, MAINTENANCE,\n * WAFER, DIE, CASSETTE, LOT, MATERIAL, WAREHOUSE。`（两处计数做法同 Task 1 Step 1/Step 5）。

- [ ] **Step 2: 运行快速循环，确认 RED**

Run: `javac -cp out -d out src/org/swelement/ui/AstIcon.java && java -ea -cp out org.swelement.ui.AstIcon`
Expected: `AssertionError: icon WAFER should draw visible pixels, nonWhite=0`

- [ ] **Step 3: GREEN——追加 switch 分支与 draw 方法**

switch 追加。old_string：

```java
            case MAINTENANCE: drawMaintenance(g2, s); break;
            default: break;
```

new_string：

```java
            case MAINTENANCE: drawMaintenance(g2, s); break;
            case WAFER: drawWafer(g2, s); break;
            case DIE: drawDie(g2, s); break;
            case CASSETTE: drawCassette(g2, s); break;
            case LOT: drawLot(g2, s); break;
            case MATERIAL: drawMaterial(g2, s); break;
            case WAREHOUSE: drawWarehouse(g2, s); break;
            default: break;
```

draw 方法追加（插在 `// --- Self-check ---` 之前，锚点同 Task 1 Step 3）：

```java
    /** 晶圆：外圆 + 内部 2×2 die 网格 + 底部 notch 缺口。 */
    private static void drawWafer(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new Ellipse2D.Float(s * 0.08f, s * 0.08f, s * 0.84f, s * 0.84f));
        Path2D p = new Path2D.Float();                       // die 网格（内接方区内 2H+2V）
        p.moveTo(s * 0.26f, s * 0.42f);
        p.lineTo(s * 0.74f, s * 0.42f);
        p.moveTo(s * 0.26f, s * 0.58f);
        p.lineTo(s * 0.74f, s * 0.58f);
        p.moveTo(s * 0.42f, s * 0.26f);
        p.lineTo(s * 0.42f, s * 0.74f);
        p.moveTo(s * 0.58f, s * 0.26f);
        p.lineTo(s * 0.58f, s * 0.74f);
        g2.draw(p);
        Path2D n = new Path2D.Float();                       // 底部 notch 缺口
        n.moveTo(s * 0.46f, s * 0.916f);
        n.lineTo(s * 0.50f, s * 0.948f);
        n.lineTo(s * 0.54f, s * 0.916f);
        g2.draw(n);
    }

    /** 芯粒：圆角正方形 + 十字分为 2×2。 */
    private static void drawDie(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new RoundRectangle2D.Float(s * 0.16f, s * 0.16f, s * 0.68f, s * 0.68f, s * 0.06f, s * 0.06f));
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.50f, s * 0.16f);
        p.lineTo(s * 0.50f, s * 0.84f);
        p.moveTo(s * 0.16f, s * 0.50f);
        p.lineTo(s * 0.84f, s * 0.50f);
        g2.draw(p);
    }

    /** 硅片盒：U 形开口容器 + 内部 3 条晶圆侧视横线。 */
    private static void drawCassette(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.24f, s * 0.14f);
        p.lineTo(s * 0.24f, s * 0.86f);
        p.lineTo(s * 0.76f, s * 0.86f);
        p.lineTo(s * 0.76f, s * 0.14f);
        g2.draw(p);
        Path2D w = new Path2D.Float();
        w.moveTo(s * 0.32f, s * 0.32f);
        w.lineTo(s * 0.68f, s * 0.32f);
        w.moveTo(s * 0.32f, s * 0.50f);
        w.lineTo(s * 0.68f, s * 0.50f);
        w.moveTo(s * 0.32f, s * 0.68f);
        w.lineTo(s * 0.68f, s * 0.68f);
        g2.draw(w);
    }

    /** 批次：上下叠放的两层圆角矩形。 */
    private static void drawLot(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new RoundRectangle2D.Float(s * 0.16f, s * 0.18f, s * 0.68f, s * 0.28f, s * 0.06f, s * 0.06f));
        g2.draw(new RoundRectangle2D.Float(s * 0.16f, s * 0.54f, s * 0.68f, s * 0.28f, s * 0.06f, s * 0.06f));
    }

    /** 物料：纸箱 + 顶部开盖折线 + 中缝胶带短竖线。 */
    private static void drawMaterial(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new RoundRectangle2D.Float(s * 0.16f, s * 0.26f, s * 0.68f, s * 0.56f, s * 0.06f, s * 0.06f));
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.16f, s * 0.26f);
        p.lineTo(s * 0.32f, s * 0.12f);
        p.lineTo(s * 0.84f, s * 0.12f);
        p.lineTo(s * 0.84f, s * 0.26f);
        p.moveTo(s * 0.50f, s * 0.44f);
        p.lineTo(s * 0.50f, s * 0.60f);
        g2.draw(p);
    }

    /** 仓库：山墙屋顶 + 墙体 + 门。 */
    private static void drawWarehouse(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D r = new Path2D.Float();
        r.moveTo(s * 0.08f, s * 0.44f);
        r.lineTo(s * 0.50f, s * 0.12f);
        r.lineTo(s * 0.92f, s * 0.44f);
        g2.draw(r);
        Path2D b = new Path2D.Float();
        b.moveTo(s * 0.18f, s * 0.42f);
        b.lineTo(s * 0.18f, s * 0.86f);
        b.lineTo(s * 0.82f, s * 0.86f);
        b.lineTo(s * 0.82f, s * 0.42f);
        b.moveTo(s * 0.40f, s * 0.86f);
        b.lineTo(s * 0.40f, s * 0.62f);
        b.lineTo(s * 0.60f, s * 0.62f);
        b.lineTo(s * 0.60f, s * 0.86f);
        g2.draw(b);
    }

    // --- Self-check ---
    @Override
    protected void selfCheck() {
```

（实现时 old_string 用"锚点 5 行 + 新方法 + 锚点"，即把上块末尾三行作为锚点回填，方法体插入其前。）

- [ ] **Step 4: 运行快速循环，确认 GREEN**

Run: `javac -cp out -d out src/org/swelement/ui/AstIcon.java && java -ea -cp out org.swelement.ui.AstIcon`
Expected: `AstIcon self-check OK (72 icons)`

- [ ] **Step 5: 全量门禁 + 提交**

Run: `cmd //c build.bat`
Expected: 全绿，日志含 `AstIcon self-check OK (72 icons)`

```bash
git add src/org/swelement/ui/AstIcon.java
git commit -m "feat(icon): MES 晶圆物料图标 6 枚（WAFER/DIE/CASSETTE/LOT/MATERIAL/WAREHOUSE）"
```

---

### Task 3: MES 工艺参数图标 6 枚（TEMPERATURE / PRESSURE / FLOW / POWER / RECIPE / THICKNESS）

**Files:**
- Modify: `src/org/swelement/ui/AstIcon.java`

**Interfaces:**
- Consumes: 同 Task 1。
- Produces: `Type.TEMPERATURE`(72) `Type.PRESSURE`(73) `Type.FLOW`(74) `Type.POWER`(75) `Type.RECIPE`(76) `Type.THICKNESS`(77)；draw 方法 `drawTemperature/drawPressure/drawFlow/drawPower/drawRecipe/drawThickness`。

- [ ] **Step 1: RED——追加枚举常量并更新计数断言 72→78**

枚举追加。old_string（Task 2 之后枚举尾部）：

```java
        /** 仓库（山墙房形 + 门）：仓库、库存 */
        WAREHOUSE
    }
```

new_string：

```java
        /** 仓库（山墙房形 + 门）：仓库、库存 */
        WAREHOUSE,
        /** 温度（温度计）：温度工艺参数 */
        TEMPERATURE,
        /** 压力（表盘 + 指针）：压力工艺参数 */
        PRESSURE,
        /** 流量（三条波线）：流量工艺参数 */
        FLOW,
        /** 电力（闪电轮廓）：电压/功率工艺参数 */
        POWER,
        /** 配方（文件 + 参数行）：recipe、程序 */
        RECIPE,
        /** 厚度（上下被测面 + 双向箭头）：厚度/尺寸测量 */
        THICKNESS
    }
```

计数断言 72→78（同前格式：`assert TYPES.length == 78 : "icon count, got " + TYPES.length;`）。
Type javadoc 追加分组 `<li><b>MES 工艺参数</b>：{@link #TEMPERATURE} {@link #PRESSURE} {@link #FLOW} {@link #POWER} {@link #RECIPE} {@link #THICKNESS}</li>`（锚点：Task 2 的晶圆物料 `<li>` + `</ul>`）；两处计数 72→78；类 javadoc 清单行追加 `,\n * TEMPERATURE, PRESSURE, FLOW, POWER, RECIPE, THICKNESS。`（替换原句点）。

- [ ] **Step 2: 运行快速循环，确认 RED**

Run: `javac -cp out -d out src/org/swelement/ui/AstIcon.java && java -ea -cp out org.swelement.ui.AstIcon`
Expected: `AssertionError: icon TEMPERATURE should draw visible pixels, nonWhite=0`

- [ ] **Step 3: GREEN——追加 switch 分支与 draw 方法**

switch 追加（old_string 锚点为 Task 2 末分支 + default）：

```java
            case WAREHOUSE: drawWarehouse(g2, s); break;
            case TEMPERATURE: drawTemperature(g2, s); break;
            case PRESSURE: drawPressure(g2, s); break;
            case FLOW: drawFlow(g2, s); break;
            case POWER: drawPower(g2, s); break;
            case RECIPE: drawRecipe(g2, s); break;
            case THICKNESS: drawThickness(g2, s); break;
            default: break;
```

draw 方法追加（`// --- Self-check ---` 之前，锚点方式同前）：

```java
    /** 温度计：双竖线管 + 底部感温球 + 实心水银柱。 */
    private static void drawTemperature(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.42f, s * 0.14f);
        p.lineTo(s * 0.42f, s * 0.60f);
        p.moveTo(s * 0.58f, s * 0.14f);
        p.lineTo(s * 0.58f, s * 0.60f);
        g2.draw(p);
        g2.draw(new Ellipse2D.Float(s * 0.34f, s * 0.56f, s * 0.32f, s * 0.32f));
        g2.fill(new RoundRectangle2D.Float(s * 0.455f, s * 0.30f, s * 0.09f, s * 0.42f, s * 0.04f, s * 0.04f));
    }

    /** 压力表：上半圆表盘 + 底弦线 + 45° 指针 + 实心轴心。 */
    private static void drawPressure(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new Arc2D.Float(s * 0.12f, s * 0.16f, s * 0.76f, s * 0.76f, 0f, 180f, Arc2D.OPEN));
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.12f, s * 0.54f);
        p.lineTo(s * 0.88f, s * 0.54f);
        p.moveTo(s * 0.50f, s * 0.54f);
        p.lineTo(s * 0.70f, s * 0.30f);
        g2.draw(p);
        g2.fill(new Ellipse2D.Float(s * 0.46f, s * 0.50f, s * 0.08f, s * 0.08f));
    }

    /** 流量：三条水平波线（quadTo 圆滑波峰波谷）。 */
    private static void drawFlow(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.10f, s * 0.28f);
        p.quadTo(s * 0.30f, s * 0.14f, s * 0.50f, s * 0.28f);
        p.quadTo(s * 0.70f, s * 0.42f, s * 0.90f, s * 0.28f);
        p.moveTo(s * 0.10f, s * 0.54f);
        p.quadTo(s * 0.30f, s * 0.40f, s * 0.50f, s * 0.54f);
        p.quadTo(s * 0.70f, s * 0.68f, s * 0.90f, s * 0.54f);
        p.moveTo(s * 0.10f, s * 0.80f);
        p.quadTo(s * 0.30f, s * 0.66f, s * 0.50f, s * 0.80f);
        p.quadTo(s * 0.70f, s * 0.94f, s * 0.90f, s * 0.80f);
        g2.draw(p);
    }

    /** 电力：闪电轮廓（六点折线闭合）。 */
    private static void drawPower(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.56f, s * 0.08f);
        p.lineTo(s * 0.28f, s * 0.54f);
        p.lineTo(s * 0.48f, s * 0.54f);
        p.lineTo(s * 0.42f, s * 0.92f);
        p.lineTo(s * 0.72f, s * 0.42f);
        p.lineTo(s * 0.52f, s * 0.42f);
        p.closePath();
        g2.draw(p);
    }

    /** 配方：右上折角文件轮廓 + 两行参数横线。 */
    private static void drawRecipe(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.24f, s * 0.08f);
        p.lineTo(s * 0.58f, s * 0.08f);
        p.lineTo(s * 0.80f, s * 0.30f);
        p.lineTo(s * 0.80f, s * 0.92f);
        p.lineTo(s * 0.24f, s * 0.92f);
        p.closePath();
        g2.draw(p);
        Path2D d = new Path2D.Float();
        d.moveTo(s * 0.36f, s * 0.46f);
        d.lineTo(s * 0.68f, s * 0.46f);
        d.moveTo(s * 0.36f, s * 0.62f);
        d.lineTo(s * 0.68f, s * 0.62f);
        g2.draw(d);
    }

    /** 厚度：上下被测面横线 + 中间测量线 + 上下实心箭头。 */
    private static void drawThickness(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.16f, s * 0.24f);
        p.lineTo(s * 0.84f, s * 0.24f);
        p.moveTo(s * 0.16f, s * 0.76f);
        p.lineTo(s * 0.84f, s * 0.76f);
        p.moveTo(s * 0.50f, s * 0.38f);
        p.lineTo(s * 0.50f, s * 0.62f);
        g2.draw(p);
        Path2D a = new Path2D.Float();
        a.moveTo(s * 0.50f, s * 0.28f);
        a.lineTo(s * 0.44f, s * 0.38f);
        a.lineTo(s * 0.56f, s * 0.38f);
        a.closePath();
        a.moveTo(s * 0.50f, s * 0.72f);
        a.lineTo(s * 0.44f, s * 0.62f);
        a.lineTo(s * 0.56f, s * 0.62f);
        a.closePath();
        g2.fill(a);
    }

    // --- Self-check ---
    @Override
    protected void selfCheck() {
```

- [ ] **Step 4: 运行快速循环，确认 GREEN**

Run: `javac -cp out -d out src/org/swelement/ui/AstIcon.java && java -ea -cp out org.swelement.ui.AstIcon`
Expected: `AstIcon self-check OK (78 icons)`

- [ ] **Step 5: 全量门禁 + 提交**

Run: `cmd //c build.bat` → 全绿，日志含 `AstIcon self-check OK (78 icons)`

```bash
git add src/org/swelement/ui/AstIcon.java
git commit -m "feat(icon): MES 工艺参数图标 6 枚（TEMPERATURE/PRESSURE/FLOW/POWER/RECIPE/THICKNESS）"
```

---

### Task 4: MES 批次操作图标 4 枚（SPLIT / MERGE / BYPASS / REWORK）

**Files:**
- Modify: `src/org/swelement/ui/AstIcon.java`

**Interfaces:**
- Consumes: 同 Task 1。
- Produces: `Type.SPLIT`(78) `Type.MERGE`(79) `Type.BYPASS`(80) `Type.REWORK`(81)；draw 方法 `drawSplit/drawMerge/drawBypass/drawRework`。

- [ ] **Step 1: RED——追加枚举常量并更新计数断言 78→82**

枚举追加。old_string：

```java
        /** 厚度（上下被测面 + 双向箭头）：厚度/尺寸测量 */
        THICKNESS
    }
```

new_string：

```java
        /** 厚度（上下被测面 + 双向箭头）：厚度/尺寸测量 */
        THICKNESS,
        /** 拆批（一入两出，实心节点）：批次拆分 */
        SPLIT,
        /** 合批（两入一出，实心节点）：批次合并 */
        MERGE,
        /** 跳站（拱形绕过站点）：bypass、越站 */
        BYPASS,
        /** 返工（U 形回转箭头）：rework、重入 */
        REWORK
    }
```

计数断言 78→82；Type javadoc 追加分组 `<li><b>MES 批次操作</b>：{@link #SPLIT} {@link #MERGE} {@link #BYPASS} {@link #REWORK}</li>`；两处计数 78→82；类 javadoc 清单行追加 `,\n * SPLIT, MERGE, BYPASS, REWORK。`。

- [ ] **Step 2: 运行快速循环，确认 RED**

Run: `javac -cp out -d out src/org/swelement/ui/AstIcon.java && java -ea -cp out org.swelement.ui.AstIcon`
Expected: `AssertionError: icon SPLIT should draw visible pixels, nonWhite=0`

- [ ] **Step 3: GREEN——追加 switch 分支与 draw 方法**

switch 追加：

```java
            case THICKNESS: drawThickness(g2, s); break;
            case SPLIT: drawSplit(g2, s); break;
            case MERGE: drawMerge(g2, s); break;
            case BYPASS: drawBypass(g2, s); break;
            case REWORK: drawRework(g2, s); break;
            default: break;
```

draw 方法追加（锚点方式同前）：

```java
    /** 拆批：源节点 → 主干 → 上下两分支，各带实心批次节点。 */
    private static void drawSplit(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.14f, s * 0.50f);
        p.lineTo(s * 0.44f, s * 0.50f);
        p.lineTo(s * 0.82f, s * 0.20f);
        p.moveTo(s * 0.44f, s * 0.50f);
        p.lineTo(s * 0.82f, s * 0.80f);
        g2.draw(p);
        g2.fill(new Ellipse2D.Float(s * 0.06f, s * 0.44f, s * 0.12f, s * 0.12f));
        g2.fill(new Ellipse2D.Float(s * 0.80f, s * 0.14f, s * 0.12f, s * 0.12f));
        g2.fill(new Ellipse2D.Float(s * 0.80f, s * 0.74f, s * 0.12f, s * 0.12f));
    }

    /** 合批：左右两源节点汇入主干 → 目标节点。 */
    private static void drawMerge(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.18f, s * 0.20f);
        p.lineTo(s * 0.56f, s * 0.50f);
        p.lineTo(s * 0.84f, s * 0.50f);
        p.moveTo(s * 0.18f, s * 0.80f);
        p.lineTo(s * 0.56f, s * 0.50f);
        g2.draw(p);
        g2.fill(new Ellipse2D.Float(s * 0.06f, s * 0.14f, s * 0.12f, s * 0.12f));
        g2.fill(new Ellipse2D.Float(s * 0.06f, s * 0.74f, s * 0.12f, s * 0.12f));
        g2.fill(new Ellipse2D.Float(s * 0.80f, s * 0.44f, s * 0.12f, s * 0.12f));
    }

    /** 跳站：入口线 → 拱形越过站点框 → 出口线。 */
    private static void drawBypass(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new RoundRectangle2D.Float(s * 0.34f, s * 0.44f, s * 0.32f, s * 0.32f, s * 0.06f, s * 0.06f));
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.08f, s * 0.60f);
        p.lineTo(s * 0.20f, s * 0.60f);
        p.quadTo(s * 0.50f, s * 0.00f, s * 0.80f, s * 0.60f);
        p.lineTo(s * 0.92f, s * 0.60f);
        g2.draw(p);
    }

    /** 返工：右侧下行 → 圆角 U 形回转 → 左侧上行 + 实心上箭头。 */
    private static void drawRework(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.70f, s * 0.12f);
        p.lineTo(s * 0.70f, s * 0.58f);
        p.quadTo(s * 0.70f, s * 0.84f, s * 0.44f, s * 0.84f);
        p.quadTo(s * 0.24f, s * 0.84f, s * 0.24f, s * 0.58f);
        p.lineTo(s * 0.24f, s * 0.30f);
        g2.draw(p);
        Path2D a = new Path2D.Float();
        a.moveTo(s * 0.24f, s * 0.12f);
        a.lineTo(s * 0.15f, s * 0.28f);
        a.lineTo(s * 0.33f, s * 0.28f);
        a.closePath();
        g2.fill(a);
    }

    // --- Self-check ---
    @Override
    protected void selfCheck() {
```

- [ ] **Step 4: 运行快速循环，确认 GREEN**

Run: `javac -cp out -d out src/org/swelement/ui/AstIcon.java && java -ea -cp out org.swelement.ui.AstIcon`
Expected: `AstIcon self-check OK (82 icons)`

- [ ] **Step 5: 全量门禁 + 提交**

Run: `cmd //c build.bat` → 全绿，日志含 `AstIcon self-check OK (82 icons)`

```bash
git add src/org/swelement/ui/AstIcon.java
git commit -m "feat(icon): MES 批次操作图标 4 枚（SPLIT/MERGE/BYPASS/REWORK）"
```

---

### Task 5: MES 扫码流转图标 5 枚（BARCODE / QRCODE / SCAN / ROUTE / TRAVEL_CARD）

**Files:**
- Modify: `src/org/swelement/ui/AstIcon.java`

**Interfaces:**
- Consumes: 同 Task 1。
- Produces: `Type.BARCODE`(82) `Type.QRCODE`(83) `Type.SCAN`(84) `Type.ROUTE`(85) `Type.TRAVEL_CARD`(86)；draw 方法 `drawBarcode/drawQrcode/drawScan/drawRoute/drawTravelCard`。`SCAN/BARCODE` 为 P2-E 扫码输入封装（AstScanField）的图标素材。

- [ ] **Step 1: RED——追加枚举常量并更新计数断言 82→87**

枚举追加。old_string：

```java
        /** 返工（U 形回转箭头）：rework、重入 */
        REWORK
    }
```

new_string：

```java
        /** 返工（U 形回转箭头）：rework、重入 */
        REWORK,
        /** 条码（粗细相间竖条 + 基线）：一维码 */
        BARCODE,
        /** 二维码（三角定位框 + 数据点）：QR 码 */
        QRCODE,
        /** 扫码（四角取景框 + 扫描中线）：扫码枪输入 */
        SCAN,
        /** 工序流转（S 形路径 + 三节点）：route、工艺路线 */
        ROUTE,
        /** 随工单（文件 + 行内容 + 签名条）：travel card、批次单据 */
        TRAVEL_CARD
    }
```

计数断言 82→87；Type javadoc 追加分组 `<li><b>MES 扫码流转</b>：{@link #BARCODE} {@link #QRCODE} {@link #SCAN} {@link #ROUTE} {@link #TRAVEL_CARD}</li>`；两处计数 82→**87**；类 javadoc 清单行追加 `,\n * BARCODE, QRCODE, SCAN, ROUTE, TRAVEL_CARD。`。

- [ ] **Step 2: 运行快速循环，确认 RED**

Run: `javac -cp out -d out src/org/swelement/ui/AstIcon.java && java -ea -cp out org.swelement.ui.AstIcon`
Expected: `AssertionError: icon BARCODE should draw visible pixels, nonWhite=0`

- [ ] **Step 3: GREEN——追加 switch 分支与 draw 方法**

switch 追加：

```java
            case REWORK: drawRework(g2, s); break;
            case BARCODE: drawBarcode(g2, s); break;
            case QRCODE: drawQrcode(g2, s); break;
            case SCAN: drawScan(g2, s); break;
            case ROUTE: drawRoute(g2, s); break;
            case TRAVEL_CARD: drawTravelCard(g2, s); break;
            default: break;
```

draw 方法追加（锚点方式同前）：

```java
    /** 条码：4 条描边细条 + 2 条实心粗条 + 底部基线。 */
    private static void drawBarcode(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D thin = new Path2D.Float();
        thin.moveTo(s * 0.14f, s * 0.20f);
        thin.lineTo(s * 0.14f, s * 0.80f);
        thin.moveTo(s * 0.40f, s * 0.20f);
        thin.lineTo(s * 0.40f, s * 0.80f);
        thin.moveTo(s * 0.56f, s * 0.20f);
        thin.lineTo(s * 0.56f, s * 0.80f);
        thin.moveTo(s * 0.82f, s * 0.20f);
        thin.lineTo(s * 0.82f, s * 0.80f);
        g2.draw(thin);
        g2.fill(new Rectangle2D.Float(s * 0.24f, s * 0.20f, s * 0.10f, s * 0.60f));
        g2.fill(new Rectangle2D.Float(s * 0.66f, s * 0.20f, s * 0.10f, s * 0.60f));
        Path2D base = new Path2D.Float();
        base.moveTo(s * 0.16f, s * 0.90f);
        base.lineTo(s * 0.84f, s * 0.90f);
        g2.draw(base);
    }

    /** 二维码：三个定位角框 + 十字数据线 + 两枚实心数据点。 */
    private static void drawQrcode(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new Rectangle2D.Float(s * 0.10f, s * 0.10f, s * 0.28f, s * 0.28f));
        g2.draw(new Rectangle2D.Float(s * 0.62f, s * 0.10f, s * 0.28f, s * 0.28f));
        g2.draw(new Rectangle2D.Float(s * 0.10f, s * 0.62f, s * 0.28f, s * 0.28f));
        Path2D d = new Path2D.Float();
        d.moveTo(s * 0.68f, s * 0.68f);
        d.lineTo(s * 0.84f, s * 0.68f);
        d.moveTo(s * 0.76f, s * 0.60f);
        d.lineTo(s * 0.76f, s * 0.76f);
        g2.draw(d);
        g2.fill(new Rectangle2D.Float(s * 0.62f, s * 0.80f, s * 0.08f, s * 0.08f));
        g2.fill(new Rectangle2D.Float(s * 0.82f, s * 0.62f, s * 0.08f, s * 0.08f));
    }

    /** 扫码：四角取景括号 + 中部扫描横线。 */
    private static void drawScan(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D c = new Path2D.Float();
        c.moveTo(s * 0.10f, s * 0.30f);
        c.lineTo(s * 0.10f, s * 0.10f);
        c.lineTo(s * 0.30f, s * 0.10f);
        c.moveTo(s * 0.70f, s * 0.10f);
        c.lineTo(s * 0.90f, s * 0.10f);
        c.lineTo(s * 0.90f, s * 0.30f);
        c.moveTo(s * 0.90f, s * 0.70f);
        c.lineTo(s * 0.90f, s * 0.90f);
        c.lineTo(s * 0.70f, s * 0.90f);
        c.moveTo(s * 0.30f, s * 0.90f);
        c.lineTo(s * 0.10f, s * 0.90f);
        c.lineTo(s * 0.10f, s * 0.70f);
        g2.draw(c);
        Path2D l = new Path2D.Float();
        l.moveTo(s * 0.22f, s * 0.50f);
        l.lineTo(s * 0.78f, s * 0.50f);
        g2.draw(l);
    }

    /** 工序流转：S 形路径（右向折弯）连接起/中/终三个实心节点。 */
    private static void drawRoute(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.24f, s * 0.20f);
        p.lineTo(s * 0.62f, s * 0.20f);
        p.quadTo(s * 0.84f, s * 0.20f, s * 0.84f, s * 0.44f);
        p.lineTo(s * 0.84f, s * 0.56f);
        p.quadTo(s * 0.84f, s * 0.80f, s * 0.62f, s * 0.80f);
        p.lineTo(s * 0.30f, s * 0.80f);
        g2.draw(p);
        g2.fill(new Ellipse2D.Float(s * 0.08f, s * 0.14f, s * 0.12f, s * 0.12f));
        g2.fill(new Ellipse2D.Float(s * 0.78f, s * 0.44f, s * 0.12f, s * 0.12f));
        g2.fill(new Ellipse2D.Float(s * 0.18f, s * 0.74f, s * 0.12f, s * 0.12f));
    }

    /** 随工单：右上折角文件 + 标题行/两行内容 + 底部实心签名条。 */
    private static void drawTravelCard(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.22f, s * 0.08f);
        p.lineTo(s * 0.56f, s * 0.08f);
        p.lineTo(s * 0.80f, s * 0.32f);
        p.lineTo(s * 0.80f, s * 0.92f);
        p.lineTo(s * 0.22f, s * 0.92f);
        p.closePath();
        g2.draw(p);
        Path2D d = new Path2D.Float();
        d.moveTo(s * 0.32f, s * 0.24f);
        d.lineTo(s * 0.50f, s * 0.24f);
        d.moveTo(s * 0.32f, s * 0.50f);
        d.lineTo(s * 0.68f, s * 0.50f);
        d.moveTo(s * 0.32f, s * 0.64f);
        d.lineTo(s * 0.68f, s * 0.64f);
        g2.draw(d);
        g2.fill(new Rectangle2D.Float(s * 0.32f, s * 0.78f, s * 0.24f, s * 0.05f));
    }

    // --- Self-check ---
    @Override
    protected void selfCheck() {
```

- [ ] **Step 4: 运行快速循环，确认 GREEN**

Run: `javac -cp out -d out src/org/swelement/ui/AstIcon.java && java -ea -cp out org.swelement.ui.AstIcon`
Expected: `AstIcon self-check OK (87 icons)`

- [ ] **Step 5: 全量门禁 + 提交**

Run: `cmd //c build.bat` → 全绿，日志含 `AstIcon self-check OK (87 icons)`

```bash
git add src/org/swelement/ui/AstIcon.java
git commit -m "feat(icon): MES 扫码流转图标 5 枚（BARCODE/QRCODE/SCAN/ROUTE/TRAVEL_CARD）"
```

---

### Task 6: 收尾——CHANGELOG、清单校对与最终门禁

**Files:**
- Modify: `CHANGELOG.md`（[未发布] 小节）
- Modify: `src/org/swelement/ui/AstIcon.java`（仅当校对发现计数遗漏时修正）

**Interfaces:**
- Consumes: Task 1-5 的全部产物（87 枚枚举）。
- Produces: CHANGELOG [未发布] Added 条目（发布说明素材）。

- [ ] **Step 1: 计数一致性校对**

Run: `grep -c "^ */\*\*" src/org/swelement/ui/AstIcon.java` 与人工核对：类 javadoc 计数 = Type javadoc 计数 = `TYPES.length` 断言 = 87；类 javadoc 清单行含全部 27 个新常量名。
Expected: 四处一致。

- [ ] **Step 2: CHANGELOG 追加条目**

先读 `CHANGELOG.md` 确认 `[未发布]` 小节位置与其 Added 列表格式，然后在 `[未发布]` 的 Added 列表末尾追加一行（若该小节无 Added 列表则按既有小节风格新建）：

```markdown
- AstIcon 新增 27 枚 MES 行业图标：EQUIPMENT/RUN/STOP/IDLE/DOWN/MAINTENANCE（设备状态）、WAFER/DIE/CASSETTE/LOT/MATERIAL/WAREHOUSE（晶圆物料）、TEMPERATURE/PRESSURE/FLOW/POWER/RECIPE/THICKNESS（工艺参数）、SPLIT/MERGE/BYPASS/REWORK（批次操作）、BARCODE/QRCODE/SCAN/ROUTE/TRAVEL_CARD（扫码流转）。
```

- [ ] **Step 3: 最终门禁**

Run: `cmd //c run-checks.bat`
Expected: `FAILED=0`（121 项检查与 DocSnippetCheck 全绿）

- [ ] **Step 4: 提交**

```bash
git add CHANGELOG.md
git commit -m "docs(changelog): MES 图标扩展 27 枚条目"
```

## 验收标准（整计划）

1. `Type` 枚举 87 个常量，旧 20 个 int 常量序号断言不动、继续通过（追加式扩展零破坏）。
2. `build.bat` 与 `run-checks.bat` 全绿；AstIcon self-check 输出 `(87 icons)`。
3. 每枚新图标经 selfCheck 全枚举像素断言（24px）非空墨迹；16/24/32px 多尺寸抽样与 demo 网格（30px）渲染覆盖 legacy 与新图标家族，坐标 ≤0.96 约束保证无越界裁边。
4. javadoc（类注释清单、Type 分组、逐常量说明）与实现一致，DocSnippetCheck 不受影响。
