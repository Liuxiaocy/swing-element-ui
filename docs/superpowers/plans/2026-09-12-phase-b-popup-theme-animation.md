# 框架优化 Phase B（弹层快照动画 O2 + 主题交叉淡化 O3）实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 弹层开合动画改为"内容快照 + 每帧纯合成"（Core Animation 层快照模型的直接类比，消除逐帧重排版），弹层增加预烘焙投影，主题运行时切换用"整窗快照 + 160ms 交叉淡化"掩护，消除闪变。

**Architecture:** `AnimatedPopup` 重写开合动画——显示时把 content 离屏渲染成 `BufferedImage` 快照，动画期间 content 不可见、每帧只做 `drawImage + AlphaComposite + 朝宿主方向的微缩放`，动画结束回落正常绘制路径；新增 `PopupShadow`（按尺寸缓存的预烘焙同心环投影）与弹层 bounds 补偿（内容对位不变）；新增 `ThemeTransition`（FlatLaf FlatAnimatedLafChange 平移）并接入 `ThemeManager.setCurrent`；`removeNotify` 补瞬态状态（hover/active/press/focus）进度复位。

**Tech Stack:** Java 8（`--release 8`）、零外部依赖、Swing；自检 = 各类 `main()` 的 `selfCheck()` 用 `java -ea` 断言；全量回归 `python tools/run-checks.py`（本沙箱禁 cmd.exe，**禁用 build.bat/run-checks.bat 直接执行**，但 bat 文件本身要维护）。

**Spec:** `docs/superpowers/specs/2026-09-12-smoothness-optimization-design.md`（§4 O2/O3、§5 动效规范、§7 组件盘点；O8 中"半程 hover 复位"一条也纳入本计划）

## Global Constraints

- Java 8 语法（无 var/List.of；lambda 可用）；零外部依赖。
- 所有动画回调在 EDT（AnimationClock 保证，不得引入新线程）。
- **弹层对位不变量**：动画/阴影改造后，弹层内容区在 `show()` 指定的位置必须与改造前逐像素一致（阴影通过外扩 bounds + 位置补偿实现，不得移动内容）。
- `AnimatedPopup` 公开 API 签名不变（show/hideWithAnimation/setDismissListener/setDismissOnOutsideClick/registerGlobal/getContent 等）；`ThemeManager` 公开 API 签名不变。
- 快照生命周期纪律：快照在动画结束/弹层移除时 `flush()` 并置 null，禁止跨开合复用旧快照。
- 自检运行：`"/c/Program Files/Java/jdk1.8.0_311/bin/javac.exe" -encoding UTF-8 -d out @out/sources.txt` 编译（源列表 `out/sources.txt` 已存在；新增文件后须重新生成，命令见 Task 5）；单项自检 `"/c/Program Files/Java/jdk1.8.0_311/bin/java.exe" -ea -cp out <全限定类名>`；全量回归 `python tools/run-checks.py`。
- 提交信息中文 Conventional Commits，每 Task 单独提交，`git add` 只加本任务文件。
- 时序敏感断言偶发失败重跑一次确认；持续失败如实报告 BLOCKED。

---

### Task 1: AnimatedPopup 快照化动画（消除逐帧重排版）

**Files:**
- Modify: `src/org/swelement/core/AnimatedPopup.java`（动画相关部分重写；上下文监听/dismiss/selfCheck 主体保留）

**Interfaces:**
- Consumes: `Animator.go(from,to,Runnable)`（Phase A，onComplete 在自然结束/禁用跳终值时触发）、`AnimationClock.tickAll()`（自检手动推帧）。
- Produces: 包私有字段 `BufferedImage snapshot`、`float originX/originY`（Task 2 的 paint 集成与自检使用）；`hideWithAnimation` 不再使用独立 Timer（由 closeAnim onComplete 驱动移除）。

- [ ] **Step 1: 写失败自检（RED）**

在 `AnimatedPopup.selfCheck()` 的 Phase 1（首次 show）末尾追加：

```java
            assert popup.snapshot != null : "show 后应已生成内容快照";
            assert !popup.getContent().isVisible() : "快照动画期间内容应不可见";
```

并在文件末尾 `System.out.println` 之前新增 Phase 8（快照生命周期）：

```java
        // Phase 8: 快照生命周期——动画结束后快照置 null、内容恢复可见、border 无逐帧突变
        onEDT(new Runnable() { public void run() {
            AnimatedPopup p = popupHolder[0];
            p.show(invokerHolder[0], 0, invokerHolder[0].getHeight());
            Object before = p.getContent().getBorder();
            try { Thread.sleep(60); } catch (InterruptedException ignored) { }
            org.swelement.core.AnimationClock.getInstance().tickAll();
            assert p.getContent().getBorder() == before : "动画期间不得逐帧改 border";
            try { Thread.sleep(300); } catch (InterruptedException ignored) { }
            org.swelement.core.AnimationClock.getInstance().tickAll();
            assert p.snapshot == null : "开动画结束后快照应置 null";
            assert p.getContent().isVisible() : "动画结束后内容应恢复可见";
            p.hideWithAnimation(new Runnable() { public void run() { } });
            try { Thread.sleep(60); } catch (InterruptedException ignored) { }
            org.swelement.core.AnimationClock.getInstance().tickAll();
            assert p.getContent().getBorder() == before : "关动画期间同样不得改 border";
            try { Thread.sleep(300); } catch (InterruptedException ignored) { }
            org.swelement.core.AnimationClock.getInstance().tickAll();
            assert p.snapshot == null : "关动画结束后快照应置 null";
            assert p.getParent() == null : "关动画结束后应从父容器移除";
        }});
        popupHolder[0] = null; // Phase 8 已自行清理
```

同时把 Phase 7 的收尾 `p.openAnim.stop(); p.closeAnim.stop(); frameHolder[0].dispose();` 保持不变（Phase 8 在其后追加，并把原 Phase 7 中对 popupHolder[0] 的 `globalStack.remove(popupHolder[0]);`（方法体末尾那行）移到 Phase 8 内部或删除——Phase 8 弹层经 hideWithAnimation 已出栈）。实现者按编译器提示微调即可，**断言本身不得弱化**。

- [ ] **Step 2: 运行确认 RED**

Run: 编译 → `java -ea -cp out org.swelement.core.AnimatedPopup`
Expected: 编译错误（`snapshot` 字段不存在）——即 RED。

- [ ] **Step 3: 实现快照动画（GREEN）**

对 `AnimatedPopup.java` 做以下修改（其余部分——dismiss 监听、上下文监听、selfCheck Phase 1-7——原样保留）：

1. 新增字段（`assignedLayer` 附近）：

```java
    /** 内容快照：开/关动画期间的离屏渲染，动画结束置 null（包私有供自检与 PopupShadow 集成）。 */
    BufferedImage snapshot;
    /** 快照缩放原点（朝宿主方向），取值 [0,1]，由实际弹出方向决定。 */
    float originX = 0.5f, originY = 0f;
```

2. `closeAnim` 定义不变；`openAnim` 监听改为纯 alpha（**删除 setBorder 行**）：

```java
    private final Animator openAnim = new Animator(200, Easing::easeOut, new Animator.Listener() {
        public void update(float v) { alpha = v; repaint(); }
    });
```

（原匿名内部类写法可保留，关键是去掉 `content.setBorder(new EmptyBorder(8 * (1 - v), 0, 0, 0))`。）

3. 新增快照辅助方法与 paintComponent（放在 `getContent()` 之后）：

```java
    /** 方向 → 快照缩放原点（内容坐标系 [0,1]，指向宿主一侧）。 */
    private static float[] originFor(Direction d) {
        switch (d) {
            case ABOVE:  return new float[]{0.5f, 1f};
            case BELOW:  return new float[]{0.5f, 0f};
            case LEFT:   return new float[]{1f, 0.5f};
            case RIGHT:  return new float[]{0f, 0.5f};
            case TOP_CENTER: return new float[]{0.5f, 0f};
            case BOTTOM_RIGHT_CORNER: return new float[]{1f, 1f};
            default: return new float[]{0.5f, 0f};
        }
    }

    /** 把 content 离屏渲染成快照（要求已完成布局）。 */
    private void captureSnapshot() {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        content.paint(g);
        g.dispose();
        snapshot = img;
    }

    /** 退出快照模式：丢弃快照、恢复内容可见。 */
    private void endSnapshotMode() {
        if (snapshot != null) { snapshot.flush(); snapshot = null; }
        content.setVisible(true);
        repaint();
    }

    /** 开动画启动：布局 → 截快照 → 内容不可见 → 纯合成淡入（原点朝宿主）。 */
    private void beginOpen(Direction d) {
        float[] o = originFor(d);
        originX = o[0]; originY = o[1];
        validate();
        captureSnapshot();
        if (snapshot == null) { content.setVisible(true); alpha = 1f; repaint(); return; }
        content.setVisible(false);
        alpha = 0f;
        repaint();
        openAnim.go(0f, 1f, new Runnable() { public void run() { endSnapshotMode(); } });
    }

    @Override
    protected void paintComponent(Graphics g) {
        if (snapshot == null) return;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.setComposite(AlphaComposite.SrcOver.derive(Math.max(0f, Math.min(1f, alpha))));
        float s = 0.96f + 0.04f * alpha;
        int w = getWidth(), h = getHeight();
        int dw = Math.max(1, Math.round(w * s)), dh = Math.max(1, Math.round(h * s));
        int tx = Math.round((w - dw) * originX);
        int ty = Math.round((h - dh) * originY);
        g2.drawImage(snapshot, tx, ty, dw, dh, null);
        g2.dispose();
    }
```

（需要 import：`java.awt.image.BufferedImage`、`java.awt.AlphaComposite`。）

4. `show(Component invoker, int x, int y)` 改造——**删除** `alpha = 0f; content.setBorder(new EmptyBorder(8, 0, 0, 0));` 与 `openAnim.go(0f, 1f);`，末尾改为：

```java
        lp.add(this, JLayeredPane.POPUP_LAYER, 0);
        lp.repaint(p.x, p.y, size.width, size.height);
        beginOpen(null);
```

5. `show(Component invoker, Direction dir)` 改造——同上删除 alpha/border/go 三行，末尾改为：

```java
        lp.add(this, JLayeredPane.POPUP_LAYER, layerZ.get(assignedLayer));
        lp.repaint(p.x, p.y, getWidth(), getHeight());
        beginOpen(r.actualDirection);
```

（`setBounds` 仍用 `getPreferredSize()`；快照捕获发生在 beginOpen 的 validate 之后，尺寸正确。）

6. `hidePopup()` 开头（在 hideTimer 处理之后）补充快照清理：

```java
        if (snapshot != null) { snapshot.flush(); snapshot = null; }
        if (!content.isVisible()) content.setVisible(true);
```

并删除其中的 `openAnim.stop(); closeAnim.stop();` 之前的 `hideTimer` 相关三行与字段 `private Timer hideTimer;`（Task 1 不再使用独立隐藏 Timer）。若删除字段导致 `hideWithAnimation` 编译错误，按下一条一并改。

7. `hideWithAnimation` 重写（去掉 185ms Timer，由 closeAnim onComplete 驱动移除）：

```java
    public void hideWithAnimation(final Runnable afterHidden) {
        if (getParent() == null) { if (afterHidden != null) afterHidden.run(); return; }
        globalStack.remove(this);
        openAnim.stop();
        closeAnim.stop();
        alpha = 1f;
        final Container parent = getParent();
        final Rectangle r = getBounds();
        validate();
        captureSnapshot();
        content.setVisible(false);
        repaint();
        closeAnim.go(0f, 1f, new Runnable() { public void run() {
            if (snapshot != null) { snapshot.flush(); snapshot = null; }
            parent.remove(AnimatedPopup.this);
            parent.repaint(r.x, r.y, r.width, r.height);
            Toolkit.getDefaultToolkit().removeAWTEventListener(awtDismissListener);
            uninstallContextWatchers();
            if (afterHidden != null) afterHidden.run();
        }});
    }
```

- [ ] **Step 4: 编译并运行自检（GREEN）**

Run: 编译 → `java -ea -cp out org.swelement.core.AnimatedPopup`
Expected: `AnimatedPopup self-check OK`（Phase 1-8 全过；偶发时序失败重跑一次）。

- [ ] **Step 5: 回归全部弹层使用方**

Run: 依次 `java -ea` 跑 `org.swelement.ui.AstDropdown`、`org.swelement.ui.AstSelect`、`org.swelement.ui.AstMenu`、`org.swelement.ui.AstTooltip`、`org.swelement.ui.AstMessage`、`org.swelement.ui.AstNotification`、`org.swelement.ui.AstDatePicker`
Expected: 全部 OK。

- [ ] **Step 6: 提交**

```bash
git add src/org/swelement/core/AnimatedPopup.java
git commit -m "feat(core): 弹层开合动画快照化——每帧纯合成，消除逐帧重排版（Task 1/5）"
```

---

### Task 2: PopupShadow 预烘焙投影 + 弹层 bounds 补偿

**Files:**
- Create: `src/org/swelement/core/PopupShadow.java`
- Modify: `src/org/swelement/core/AnimatedPopup.java`

**Interfaces:**
- Consumes: Task 1 的 `snapshot/originX/originY` 包私有字段、`captureSnapshot/beginOpen/paintComponent`。
- Produces: `PopupShadow.pad(): int`（静态，=8）、`PopupShadow.get(contentW, contentH, radius): BufferedImage`（尺寸 = 内容 + 2×pad，LRU 缓存 32）；`AnimatedPopup` 内容对位不变量：内容区仍出现在 `show()` 指定位置。

- [ ] **Step 1: 写 PopupShadow（含自检）**

创建 `src/org/swelement/core/PopupShadow.java`：

```java
package org.swelement.core;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 预烘焙弹层投影（Core Animation 层阴影的软件渲染近似）。
 * <p>
 * 按 (内容宽, 内容高, 圆角) 缓存整幅阴影图（同心圆角矩形多层叠加近似高斯衰减，
 * 烘焙一次后逐帧仅 drawImage），LRU 上限 32 幅。禁止运行时 ConvolveOp/逐帧模糊——
 * 那是 Material-UI-Swing DropShadowBorder 的性能热点教训（spec §3.4）。
 */
final class PopupShadow {

    /** 阴影四边外扩像素。 */
    private static final int PAD = 8;
    private static final int MAX_CACHE = 32;

    private static final Map<String, BufferedImage> CACHE =
            new LinkedHashMap<String, BufferedImage>(32, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, BufferedImage> eldest) {
                    return size() > MAX_CACHE;
                }
            };

    private PopupShadow() { }

    /** 阴影外扩量（四边），弹层 bounds 补偿用。 */
    static int pad() { return PAD; }

    /**
     * 取或烘焙阴影图：内容 (w,h)、圆角 radius，返回尺寸 (w+2*PAD, h+2*PAD) 的 ARGB 图，
     * 内容区域位于 (PAD, PAD)。同参数命中缓存返回同一实例。
     */
    static synchronized BufferedImage get(int w, int h, int radius) {
        String key = w + "|" + h + "|" + radius;
        BufferedImage img = CACHE.get(key);
        if (img != null) return img;
        img = new BufferedImage(w + 2 * PAD, h + 2 * PAD, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int layers = 6;
        for (int i = layers; i >= 1; i--) {
            int grow = PAD * i / layers;
            int alpha = 18 / i; // 内层最浓 18，外层 3，中心累计 ≈ 23% 黑
            g.setColor(new java.awt.Color(0, 0, 0, alpha));
            g.fill(new RoundRectangle2D.Float(
                    PAD - grow, PAD - grow, w + 2f * grow, h + 2f * grow,
                    (radius + grow) * 2f, (radius + grow) * 2f));
        }
        g.dispose();
        CACHE.put(key, img);
        return img;
    }

    /** 自检：缓存命中同实例、尺寸正确、内容区有阴影、外围角透明。 */
    static void selfCheck() {
        BufferedImage a = get(120, 80, 8);
        BufferedImage b = get(120, 80, 8);
        assert a == b : "同参数应命中缓存返回同一实例";
        assert a.getWidth() == 120 + 2 * PAD && a.getHeight() == 80 + 2 * PAD : "尺寸 = 内容 + 2*PAD";
        assert (a.getRGB(PAD + 60, PAD + 40) >>> 24) > 0 : "内容区中心应有阴影累积";
        assert (a.getRGB(0, 0) >>> 24) == 0 : "最外围角应完全透明";
        BufferedImage c = get(200, 60, 8);
        assert c != a : "不同尺寸应各自烘焙";
        System.out.println("PopupShadow self-check OK");
    }

    public static void main(String[] args) { selfCheck(); }
}
```

- [ ] **Step 2: 运行 PopupShadow 自检**

Run: 重新生成 sources 列表（见 Task 5 Step 1 的 PowerShell 命令）→ 编译 → `java -ea -cp out org.swelement.core.PopupShadow`
Expected: `PopupShadow self-check OK`。

- [ ] **Step 3: AnimatedPopup 集成阴影（内容对位不变量）**

对 `AnimatedPopup.java`：

1. 构造器末尾加（BorderLayout 之上亦可）：

```java
        // 阴影外扩：内容经由边框内缩 PAD，bounds 随之放大，位置补偿保证内容对位不变
        setBorder(new EmptyBorder(SHADOW_PAD, SHADOW_PAD, SHADOW_PAD, SHADOW_PAD));
```

并加常量与 import：

```java
    /** 阴影外扩量（四边）。 */
    private static final int SHADOW_PAD = PopupShadow.pad();
```

2. `captureSnapshot()` 改为捕获**内容区**尺寸（快照 = 内容，不含阴影）：

```java
    private void captureSnapshot() {
        int w = content.getWidth(), h = content.getHeight();
        if (w <= 0 || h <= 0) return;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        content.paint(g);
        g.dispose();
        snapshot = img;
    }
```

3. `paintComponent` 改为先画阴影再画快照（坐标以内容区为基准）：

```java
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth() - 2 * SHADOW_PAD, h = getHeight() - 2 * SHADOW_PAD;
        if (w <= 0 || h <= 0) { g2.dispose(); return; }
        g2.drawImage(PopupShadow.get(w, h, 8), 0, 0, null);
        if (snapshot != null) {
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2.setComposite(AlphaComposite.SrcOver.derive(Math.max(0f, Math.min(1f, alpha))));
            float s = 0.96f + 0.04f * alpha;
            int dw = Math.max(1, Math.round(w * s)), dh = Math.max(1, Math.round(h * s));
            int tx = SHADOW_PAD + Math.round((w - dw) * originX);
            int ty = SHADOW_PAD + Math.round((h - dh) * originY);
            g2.drawImage(snapshot, tx, ty, dw, dh, null);
        }
        g2.dispose();
    }
```

4. **位置补偿**（内容对位不变量的核心）：两个 show() 里，把 `setBounds(...)` 的位置各减 SHADOW_PAD、尺寸保持 `getPreferredSize()`（已含边框填充）：

   - `show(invoker, x, y)`：`setBounds(p.x, p.y, size.width, size.height);` →
     `setBounds(p.x - SHADOW_PAD, p.y - SHADOW_PAD, size.width, size.height);`（`size` 为 `getPreferredSize()`，已含 2×PAD）
   - `show(invoker, dir)`：`setBounds(p.x, p.y, getPreferredSize().width, getPreferredSize().height);` →
     `setBounds(p.x - SHADOW_PAD, p.y - SHADOW_PAD, getPreferredSize().width, getPreferredSize().height);`
   - 两处 `lp.repaint(...)` 的脏区同步用 `getBounds()` 全量（避免 pad 区域漏刷）：
     `lp.repaint(getBounds());`（用组件的 `repaint()` 亦可，取其一并在实现时保证覆盖 pad 区域）。

- [ ] **Step 4: 运行自检 + 回归弹层使用方**

Run: 编译 → `java -ea -cp out org.swelement.core.AnimatedPopup`、`java -ea -cp out org.swelement.core.PopupShadow`，再回归 Task 1 Step 5 的 7 个组件
Expected: 全部 OK（AnimatedPopup 自检同时验证了内容对位：位置补偿前后 `popup.show(invoker, 0, invoker.getHeight())` 的断言坐标不变）。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/core/PopupShadow.java src/org/swelement/core/AnimatedPopup.java
git commit -m "feat(core): 弹层预烘焙投影 PopupShadow + bounds 补偿，内容对位不变（Task 2/5）"
```

---

### Task 3: ThemeTransition 主题切换交叉淡化

**Files:**
- Create: `src/org/swelement/core/theme/ThemeTransition.java`
- Modify: `src/org/swelement/core/theme/ThemeManager.java:110-112`（setCurrent 的切换体包进 crossFade）

**Interfaces:**
- Consumes: `Animator.go(from,to,Runnable)`、`Animator.isAnimationsEnabled()`（Phase A）。
- Produces: 包私有 `ThemeTransition.crossFade(Runnable switcher)`（无可见窗口/动画禁用/淡化进行中 → 直接执行 switcher；否则截图快照 → 执行 → 160ms 淡出）；`ThemeManager.setCurrent` 行为不变（同步语义在无窗口环境保持，selfCheck 兼容）。

- [ ] **Step 1: 写失败自检（RED）**

创建 `src/org/swelement/core/theme/ThemeTransition.java` 骨架（自检先行，实现留空抛错）：

```java
package org.swelement.core.theme;

/**
 * 主题切换交叉淡化：切换前对每个可见窗口的 JLayeredPane 截 VolatileImage 快照并覆盖顶层，
 * 切换后 160ms 淡出旧快照露出新 UI（FlatLaf FlatAnimatedLafChange 平移，spec §3.1）。
 * <p>
 * 淡化进行中再有切换请求时直接执行（新 UI 在旧快照淡出覆盖之下重绘即可，无需叠第二层快照）；
 * 无可见窗口或动画被禁用时退化为直接执行。
 */
final class ThemeTransition {

    private static boolean active;

    private ThemeTransition() { }

    /** 在交叉淡化掩护下执行 switcher。 */
    static void crossFade(Runnable switcher) {
        switcher.run(); // RED 占位：Task Step 3 替换为实现
    }

    /** 自检：覆盖层添加/移除、active 标志、无窗口直执。 */
    static void selfCheck() throws Exception {
        // 场景 1：无可见窗口 → switcher 同步执行
        final int[] ran = {0};
        crossFade(new Runnable() { public void run() { ran[0]++; } });
        assert ran[0] == 1 : "无可见窗口应同步执行";
        assert !active : "执行完应 inactive";

        // 场景 2：有可见窗口 → 快照覆盖层出现，淡出后移除
        final javax.swing.JFrame[] f = new javax.swing.JFrame[1];
        final javax.swing.JLayeredPane[] lp = new javax.swing.JLayeredPane[1];
        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            javax.swing.JFrame frame = new javax.swing.JFrame("ThemeTransition self-check");
            frame.setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
            frame.getContentPane().add(new javax.swing.JPanel());
            frame.setSize(220, 120);
            frame.setVisible(true);
            f[0] = frame;
            lp[0] = frame.getLayeredPane();
        }});
        final int overlaysBefore = countOverlays(lp[0]);
        final int ran2 = 0;
        final int[] ran2Box = {0};
        crossFade(new Runnable() { public void run() { ran2Box[0]++; } });
        assert ran2Box[0] == 1 : "switcher 必须执行";
        assert countOverlays(lp[0]) == overlaysBefore + 1 : "切换期间应有快照覆盖层";
        assert active : "淡化进行中 active 应为 true";
        try { Thread.sleep(60); } catch (InterruptedException ignored) { }
        org.swelement.core.AnimationClock.getInstance().tickAll();
        assert countOverlays(lp[0]) == overlaysBefore + 1 : "淡出中途覆盖层仍在";
        try { Thread.sleep(250); } catch (InterruptedException ignored) { }
        org.swelement.core.AnimationClock.getInstance().tickAll();
        assert countOverlays(lp[0]) == overlaysBefore : "淡出结束后覆盖层应移除";
        assert !active : "结束后 active 应复位";

        // 场景 3：连续两次切换不叠第二层
        crossFade(new Runnable() { public void run() { } });
        try { Thread.sleep(40); } catch (InterruptedException ignored) { }
        crossFade(new Runnable() { public void run() { } });
        assert countOverlays(lp[0]) == overlaysBefore + 1 : "进行中的第二次切换不得叠加覆盖层";
        try { Thread.sleep(300); } catch (InterruptedException ignored) { }
        org.swelement.core.AnimationClock.getInstance().tickAll();
        assert countOverlays(lp[0]) == overlaysBefore && !active : "最终清理完毕";

        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() { f[0].dispose(); } });
        System.out.println("ThemeTransition self-check OK");
    }

    private static int countOverlays(javax.swing.JLayeredPane lp) {
        int n = 0;
        for (java.awt.Component c : lp.getComponents()) {
            if (c instanceof SnapshotOverlay) n++;
        }
        return n;
    }

    public static void main(String[] args) throws Exception { selfCheck(); }
}
```

（`SnapshotOverlay` 是 Step 3 要实现的内部类——RED 阶段它会编译失败，即 RED。）

- [ ] **Step 2: 运行确认 RED**

Run: 生成源列表 → 编译
Expected: 编译错误（`SnapshotOverlay` 不存在）。

- [ ] **Step 3: 实现（GREEN）**

在 `ThemeTransition.java` 中替换 crossFade 占位并补齐实现：

```java
    /** 在交叉淡化掩护下执行 switcher。 */
    static void crossFade(Runnable switcher) {
        if (switcher == null) throw new IllegalArgumentException("switcher must not be null");
        if (active || !org.swelement.core.Animator.isAnimationsEnabled()) {
            switcher.run();
            return;
        }
        java.util.List<SnapshotOverlay> overlays = captureWindows();
        if (overlays.isEmpty()) {
            switcher.run();
            return;
        }
        active = true;
        boolean ok = false;
        try {
            switcher.run();
            ok = true;
        } finally {
            if (!ok) {
                for (SnapshotOverlay o : overlays) o.disposeOverlay();
                active = false;
            }
        }
        // 新 UI 先完成一轮重绘再开始淡出（覆盖层之下重绘）
        java.awt.Toolkit.getDefaultToolkit().sync();
        fadeOut(overlays);
    }

    /** 对每个 showing 的 RootPaneContainer 截旧 UI 快照并挂覆盖层。 */
    private static java.util.List<SnapshotOverlay> captureWindows() {
        java.util.List<SnapshotOverlay> overlays = new java.util.ArrayList<SnapshotOverlay>();
        for (java.awt.Window w : java.awt.Window.getWindows()) {
            if (!(w instanceof javax.swing.RootPaneContainer) || !w.isShowing()) continue;
            javax.swing.JLayeredPane lp = ((javax.swing.RootPaneContainer) w).getLayeredPane();
            if (lp.getWidth() <= 0 || lp.getHeight() <= 0) continue;
            java.awt.image.VolatileImage vi = lp.createVolatileImage(lp.getWidth(), lp.getHeight());
            if (vi == null) continue;
            Graphics2D g = vi.createGraphics();
            lp.paint(g);
            g.dispose();
            SnapshotOverlay o = new SnapshotOverlay(vi);
            o.setBounds(0, 0, lp.getWidth(), lp.getHeight());
            lp.add(o, javax.swing.JLayeredPane.DRAG_LAYER + 1);
            lp.repaint(o.getBounds());
            overlays.add(o);
        }
        return overlays;
    }

    /** 160ms 淡出全部快照覆盖层，结束后移除并 flush。 */
    private static void fadeOut(final java.util.List<SnapshotOverlay> overlays) {
        org.swelement.core.Animator anim = new org.swelement.core.Animator(160, org.swelement.core.Easing::easeOut,
                new org.swelement.core.Animator.Listener() {
                    public void update(float v) {
                        float alpha = 1f - v;
                        for (SnapshotOverlay o : overlays) o.setAlpha(alpha);
                    }
                });
        anim.go(0f, 1f, new Runnable() { public void run() {
            for (SnapshotOverlay o : overlays) o.disposeOverlay();
            active = false;
        }});
    }

    /** 全窗快照覆盖层：绘制 VolatileImage 于指定透明度，位于 DRAG_LAYER 之上。 */
    private static final class SnapshotOverlay extends javax.swing.JComponent {
        private final java.awt.image.VolatileImage image;
        private float alpha = 1f;

        SnapshotOverlay(java.awt.image.VolatileImage image) {
            this.image = image;
            setOpaque(false);
        }

        void setAlpha(float a) {
            this.alpha = a;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(java.awt.AlphaComposite.SrcOver.derive(
                    Math.max(0f, Math.min(1f, alpha))));
            g2.drawImage(image, 0, 0, null);
            g2.dispose();
        }

        void disposeOverlay() {
            java.awt.Container p = getParent();
            java.awt.Rectangle r = getBounds();
            if (p != null) {
                p.remove(this);
                p.repaint(r.x, r.y, r.width, r.height);
            }
            image.flush();
        }
    }
```

（需要 import：`java.awt.Graphics2D`、`java.awt.Graphics`。`JLayeredPane.DRAG_LAYER + 1` 传 int 重载的 `add(Component, Object)` 需要装箱为 `Integer`——`add(o, javax.swing.JLayeredPane.DRAG_LAYER + 1)` 自动装箱即可。）

- [ ] **Step 4: 运行自检（GREEN）**

Run: 编译 → `java -ea -cp out org.swelement.core.theme.ThemeTransition`
Expected: `ThemeTransition self-check OK`。

- [ ] **Step 5: 接入 ThemeManager**

`ThemeManager.setCurrent`（`ThemeManager.java:110-112`）把：

```java
        Theme old = current;
        current = target;
        fireThemeChanged(old, target);
```

改为：

```java
        final Theme oldTheme = current;
        final Theme newTheme = target;
        ThemeTransition.crossFade(new Runnable() { public void run() {
            current = newTheme;
            fireThemeChanged(oldTheme, newTheme);
        }});
```

- [ ] **Step 6: 回归 ThemeManager 与全套**

Run: 编译 → `java -ea -cp out org.swelement.core.theme.ThemeManager`、`java -ea -cp out org.swelement.core.theme.ElementLightTheme`、`java -ea -cp out org.swelement.ui.AstButton`
Expected: 全部 OK（自检无窗口 → crossFade 走直执路径，同步语义保持）。

- [ ] **Step 7: 提交**

```bash
git add src/org/swelement/core/theme/ThemeTransition.java src/org/swelement/core/theme/ThemeManager.java
git commit -m "feat(theme): 主题切换整窗快照交叉淡化，消除闪变（Task 3/5）"
```

---

### Task 4: removeNotify 瞬态状态复位（O8 backlog 落地）

**Files:**
- Modify: `src/org/swelement/framework/AstAbstractComponent.java:294-298`（removeNotify）与 selfCheckRemoveNotify 追加断言

**Interfaces:**
- Consumes: `AnimationManager.setProgress(name, value)`（已存在，stop + 置进度 + repaint）、常量 HOVER/ACTIVE/PRESS/FOCUS。
- Produces: 组件移出显示层级后瞬态指针/焦点状态归零（SELECTED 等持久状态保留），re-add 无半程底色残留。

- [ ] **Step 1: 写失败断言（RED）**

在 `AstAbstractComponent.selfCheckRemoveNotify()` 的 re-add 断言之后追加：

```java
        // removeNotify 复位瞬态状态：hover 进行中移除 → 进度归零（SELECTED 保留）
        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            comp.anim.setProgress(AnimationManager.SELECTED, 1f);
            comp.anim.start(AnimationManager.HOVER);
        }});
        javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            frameHolder[0].getContentPane().remove(compRef.get());
        }});
        assert comp.anim.getProgress(AnimationManager.HOVER) == 0f : "移除后 hover 进度应复位为 0";
        assert comp.anim.getProgress(AnimationManager.SELECTED) == 1f : "持久状态 SELECTED 不得复位";
```

并把原 re-add 断言前恢复 `comp.anim.setProgress(AnimationManager.SELECTED, 0f)`（新断言前置 1f，需要复位避免污染后续断言；实现者按实际断言顺序安排，保持所有原断言有效）。

- [ ] **Step 2: 运行确认 RED**

Run: 编译 → `java -ea -cp out org.swelement.framework.AstAbstractComponent`
Expected: FAIL 于"移除后 hover 进度应复位为 0"（当前 removeNotify 不复位）。

- [ ] **Step 3: 实现（GREEN）**

`removeNotify()` 改为：

```java
    @Override
    public void removeNotify() {
        super.removeNotify();
        ThemeManager.removeThemeChangeListener(this);
        anim.stopAll();
        // 瞬态指针/焦点状态复位：re-add 后不得残留半程底色（SELECTED 等持久状态保留）
        anim.setProgress(AnimationManager.HOVER, 0f);
        anim.setProgress(AnimationManager.ACTIVE, 0f);
        anim.setProgress(AnimationManager.PRESS, 0f);
        anim.setProgress(AnimationManager.FOCUS, 0f);
    }
```

（javadoc 补一句"瞬态状态（hover/active/press/focus）进度复位，持久状态（selected 等）保留"。）

- [ ] **Step 4: 运行确认 GREEN + 回归**

Run: 编译 → `java -ea -cp out org.swelement.framework.AstAbstractComponent`、`java -ea -cp out org.swelement.ui.AstTag`、`java -ea -cp out org.swelement.ui.AstButton`
Expected: 全部 OK。

- [ ] **Step 5: 提交**

```bash
git add src/org/swelement/framework/AstAbstractComponent.java
git commit -m "fix(framework): removeNotify 复位瞬态状态进度，消除 re-add 半程底色（Task 4/5）"
```

---

### Task 5: run-checks.bat 收口 + 全量回归

**Files:**
- Modify: `run-checks.bat`（加 PopupShadow、ThemeTransition 两行）

**Interfaces:**
- Consumes: Task 1-4 全部完成。
- Produces: 全量回归覆盖新自检。

- [ ] **Step 1: run-checks.bat 加两行**

AnimationClock 行之后加：

```bat
"%JRUN%" -ea -cp out org.swelement.core.PopupShadow || set /a FAILED+=1
```

ThemeManager 行之后加：

```bat
"%JRUN%" -ea -cp out org.swelement.core.theme.ThemeTransition || set /a FAILED+=1
```

（echo 展示标签/编号若存在则同步顺延；run-checks.py 只解析 %JRUN%/%JAVAC% 行。）

- [ ] **Step 2: 全量回归**

Run: 重新生成源列表（`mkdir -p out; powershell -NoProfile -Command "Get-ChildItem -Recurse src -Filter *.java | ForEach-Object { $_.FullName.Substring((Get-Location).Path.Length+1) } | Set-Content -Encoding ASCII out\sources.txt"`）→ 编译 → `python tools/run-checks.py`
Expected: 全部 PASS（含两个新增项）。时序敏感项偶发失败重跑一次确认。

- [ ] **Step 3: 提交**

```bash
git add run-checks.bat
git commit -m "test: run-checks 纳入 PopupShadow/ThemeTransition 自检（Task 5/5）"
```

---

## Self-Review 记录

- **Spec 覆盖**：O2 五点——快照合成（Task 1）、朝宿主方向 scale/translate（Task 1 originFor）、快照生命周期（Task 1 flush 纪律 + 自检）、9-patch 预烘焙阴影（Task 2，实现取"整幅缓存同心环叠加"变体，烘焙一次逐帧仅 drawImage，语义与 spec"预烘焙缓存"一致， Reasons: 内容尺寸离散且 LRU 32 足够，免 9-patch 切片拉伸）、hideWithAnimation 快照淡出（Task 1）。O3 两点——快照交叉淡化（Task 3）、批量去重（Task 3 的 `active` 语义：进行中直接执行，等价于合并且更简单）。O8"半程 hover 复位"（Task 4）。
- **有意收窄（记录在案）**：O2 阴影从 9-patch 切片改为整幅缓存烘焙——烘焙成本一次性、缓存命中率高、规避 `getScaledInstance` 反模式；如内容尺寸高度离散导致缓存抖动，Phase C 再切 9-patch。
- **占位符**：无 TBD；代码完整。
- **类型一致性**：`PopupShadow.pad()/get(w,h,radius)` 与 AnimatedPopup 集成一致；`ThemeTransition.crossFade(Runnable)` 包私有仅 ThemeManager 同包消费；`snapshot/originX/originY` 包私有自检可达。
- **风险预案**：Task 2 的内容对位不变量若被审查发现破坏（弹层内容偏移 PAD），以"位置补偿公式修正"为第一修复方向；Task 3 在自检无窗口环境保持同步语义是 ThemeManager 现有 selfCheck 兼容的关键，不得改为异步。
