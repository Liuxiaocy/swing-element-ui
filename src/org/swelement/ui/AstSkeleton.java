package org.swelement.ui;

import org.swelement.core.Animator;
import org.swelement.core.Easing;
import org.swelement.core.theme.SizeTier;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;
import org.swelement.framework.AstDisplayComponent;
import org.swelement.framework.util.AstMessages;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 骨架屏 Skeleton — 内容加载前的灰色占位块动画（AntD Skeleton 对齐）。
 *
 * <p><b>批八统一（2026-10-06）</b>：原基础件四形态（Shape，远端 3c3c4aa）与组合层六型
 * （Kind，批七）并行会话各自落地，本批合并为单组件——八型（{@link Kind}）+
 * 双动画风格（{@link AnimationStyle}）+ 骨架↔内容交叉过渡（setActive/setContent），
 * 几何间距全 token 化（组合层批七口径）。
 *
 * <p>八型（{@link Kind}）：
 * <ul>
 *   <li>{@code TEXT}——N 根文本灰条（行高 = controlHeight SMALL 档），行宽走 AntD
 *       段落收尾模式（100/100/60/60/30%，见 {@link #rowRatio(int, int)}）；</li>
 *   <li>{@code TITLE}——标题灰条（DEFAULT 档行高，宽 50%——标题语义短行）；</li>
 *   <li>{@code AVATAR}——单圆（直径 = controlHeight DEFAULT 档；<b>rows 不参与几何</b>）；</li>
 *   <li>{@code CARD}——壳（fillBlank 底 + borderBase 浅描边）+ 内 TITLE 条 + N 根 TEXT 条；</li>
 *   <li>{@code IMAGE}——单个大圆角矩形占位（PREF_W_IMAGE × PREF_H_IMAGE 常量）；</li>
 *   <li>{@code BUTTON}——小圆角矩形（PREF_W_BUTTON × controlHeight DEFAULT 档）；</li>
 *   <li>{@code TABLE}——表头带（fillLight）+ N 根斑马行（偶 fillBase / 奇 fillLight）；</li>
 *   <li>{@code LIST}——每行 = 头像圆 + 两根 TEXT 灰条（主条全宽、次条 60%，
 *       行高 = max(头像径, 2×行高+条距)）。</li>
 * </ul>
 *
 * <p>动画双风格（{@link AnimationStyle}，默认 SHIMMER——AntD 对齐）：
 * <ul>
 *   <li>{@code SHIMMER} 扫光：透明→高亮→透明的水平渐变带自左向右扫过全部骨架块
 *       （周期 {@value #SHIMMER_CYCLE_MS}ms，AntD 1.4s 量级；高亮色 light 下略深 /
 *       dark 下略浅，均在 fillBase 邻域）；</li>
 *   <li>{@code PULSE} 呼吸：全部灰块 alpha {@value #PULSE_ALPHA_MIN}↔1.0 经
 *       {@code 0.55 + 0.45×|sin(π·phase)|} 往返（周期 = 2×animBase 档，周期边界
 *       连续无跳变）；全局动画禁用时静态 alpha {@value #PULSE_ALPHA_STATIC}。</li>
 * </ul>
 * 两风格共用 pulse 循环通道（{@link Animator#goLoop(int)}，经 AnimationManager 自动装配
 * showingGate：宿主不在显示中时零帧驱动）；{@link #setAnimated(boolean)} 为总开关
 * （关闭后静态灰块，active 语义不变）。
 *
 * <p>加载↔内容切换：{@code setContent(realContent)} + {@code setActive(false)}——骨架
 * 200ms 淡出、content 淡入（reveal 通道交叉过渡，AstLoading fade 先例）；重新
 * {@code setActive(true)} 骨架淡入盖回。过渡续接自当前进度（中途反向时回调随 go 清除、
 * {@link #setActive(boolean)}）。
 *
 * <p>用法：
 * <pre>
 *   AstSkeleton sk = new AstSkeleton();            // TEXT 3 行，active=true（扫光运行）
 *   sk.setRows(5);
 *   sk.setKind(AstSkeleton.Kind.TABLE);
 *   sk.setContent(realContent);                   // 加载完成后要显示的组件
 *   sk.setAnimationStyle(AstSkeleton.AnimationStyle.PULSE);
 *   // ... 数据到达后：
 *   sk.setActive(false);                          // 骨架淡出、content 200ms 淡入；循环停止
 *   sk.setActive(true);                           // 重新进入加载态
 * </pre>
 *
 * <p>设计：
 * <ul>
 *   <li>纯展示组件（{@link AstDisplayComponent}，参照 AstEmpty/AstDivider 先例），
 *       默认箭头光标、不装交互监听。</li>
 *   <li>间距全 token：四边距 spaceMd、行距 spaceSm、LIST 双条距 spaceXs、圆角
 *       radiusBase；灰块色 fillBase / fillLight（表头带与斑马奇行）。无文字，
 *       WCAG 文字对比度不适用（装饰性占位）。</li>
 *   <li>骨架↔内容交叉过渡的绘制与几何单一来源（{@link #blocks()}）——绘制与自检
 *       共用同一几何算法，避免两套口径漂移。</li>
 * </ul>
 *
 * <p>V1 边界申报：AVATAR 恒单圆（rows 不参与几何）；IMAGE/BUTTON 尺寸为文档化常量
 * （无 rows 语义）；CARD 内 TEXT 条恒全宽（收尾比仅裸 TEXT 型）。
 *
 * <p>线程口径（库内一致）：所有公开方法须在 EDT 上调用。
 */
public class AstSkeleton extends AstDisplayComponent {

    // ==================== 公共类型 ====================

    /** 骨架型：TEXT 文本条 / TITLE 标题条 / AVATAR 头像圆 / CARD 卡片壳 / IMAGE 图片 / BUTTON 按钮 / TABLE 表格 / LIST 列表行。 */
    public enum Kind { TEXT, TITLE, AVATAR, CARD, IMAGE, BUTTON, TABLE, LIST }

    /** 动画风格：SHIMMER 扫光带（默认，AntD 对齐）/ PULSE 整体呼吸。 */
    public enum AnimationStyle { SHIMMER, PULSE }

    // ==================== 常量 ====================

    /** 循环通道名（SHIMMER 相位=扫光位置；PULSE 相位=呼吸相位）。 */
    private static final String PULSE = "pulse";
    /** 骨架↔内容交叉过渡通道名（0=骨架 / 1=内容）。 */
    private static final String REVEAL = "reveal";
    /** 扫光单周期（ms）：AntD 1.4s 量级取 1500。 */
    static final int SHIMMER_CYCLE_MS = 1500;
    /** 骨架↔内容交叉过渡时长（ms）。 */
    static final int REVEAL_MS = 200;
    /** 呼吸 alpha 下限（spec：0.55↔1.0 往返）。 */
    static final float PULSE_ALPHA_MIN = 0.55f;
    /** 全局动画禁用时的静态 alpha（PULSE 风格；spec：禁动画静态 0.85）。 */
    static final float PULSE_ALPHA_STATIC = 0.85f;
    /** TITLE 灰条宽度比例（标题语义短行）。 */
    static final float TITLE_W_RATIO = 0.5f;
    /** LIST 次条宽度比例（双行文本：主行长、次行短）。 */
    static final float LIST_SUB_RATIO = 0.6f;
    /** 末行宽度比（AntD 段落收尾 30%）。 */
    static final float RATIO_TAIL = 0.30f;
    /** 次末行宽度比（AntD 段落收尾 60%）。 */
    static final float RATIO_MID = 0.60f;
    /** 单行兜底条宽（px）：极窄容器下短行不缩成一条竖线。 */
    static final int MIN_BAR_W = 12;
    /** TEXT 型首选宽（px；间距全 token，宽为文档化常量）。 */
    static final int PREF_W_TEXT = 240;
    /** TITLE 型首选宽（px）。 */
    static final int PREF_W_TITLE = 240;
    /** CARD 型首选宽（px）。 */
    static final int PREF_W_CARD = 280;
    /** TABLE 型首选宽（px）。 */
    static final int PREF_W_TABLE = 320;
    /** LIST 型首选宽（px）。 */
    static final int PREF_W_LIST = 280;
    /** IMAGE 型首选宽（px）。 */
    static final int PREF_W_IMAGE = 240;
    /** IMAGE 型首选高（px）。 */
    static final int PREF_H_IMAGE = 160;
    /** BUTTON 型首选宽（px）。 */
    static final int PREF_W_BUTTON = 80;

    // ==================== 状态 ====================

    /** 当前骨架型。 */
    private Kind kind;
    /** 行数（TEXT/TITLE/CARD 内文本行/TABLE 行/LIST 行；AVATAR/IMAGE/BUTTON 不参与几何）。 */
    private int rows = 3;
    /** true=加载中（显示骨架 + 动画）；false=显示 content。 */
    private boolean active = true;
    /** 动画总开关。 */
    private boolean animated = true;
    /** 动画风格（默认 SHIMMER）。 */
    private AnimationStyle style = AnimationStyle.SHIMMER;
    /** active=false 时显示的真实内容组件。 */
    private JComponent content;

    /** reveal 到 0（骨架全显）后隐藏 content 的收尾回调（setActive(true) / addNotify 装配）。 */
    private final Runnable hideContent = new Runnable() {
        public void run() {
            if (content != null && content.isVisible()) content.setVisible(false);
        }
    };

    // ==================== 构造与通道 ====================

    /**
     * 初始化：注册循环与交叉过渡两条通道。
     * 注意：循环启动（{@link #updatePulse()}）在构造器体调用而非此处——initComponent
     * 在基类构造器内执行，此刻本类字段初始化器尚未运行（active/animated 仍为 false 默认值）。
     * 默认 SHIMMER 的周期常量可安全使用；风格切换经
     * {@link #setAnimationStyle(AnimationStyle)} 覆盖式重注册换周期。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register(PULSE, SHIMMER_CYCLE_MS, Easing::easeInOut);
        anim.register(REVEAL, REVEAL_MS, Easing::easeInOut);
        setLayout(null);   // content 由 doLayout 铺满全域
    }

    /**
     * 创建默认骨架（TEXT 3 行，active=true，SHIMMER 扫光）。
     */
    public AstSkeleton() { this(Kind.TEXT); }

    /**
     * 创建指定型的骨架：按型取默认行数
     * （TEXT 3 / TITLE 1 / AVATAR 1 / CARD 3 / IMAGE 1 / BUTTON 1 / TABLE 4 / LIST 3）。
     *
     * @param kind 骨架型，不可为 null
     * @throws IllegalArgumentException kind 为 null 时抛出
     */
    public AstSkeleton(Kind kind) {
        if (kind == null) throw new IllegalArgumentException("kind must not be null");
        this.kind = kind;
        this.rows = defaultRows(kind);
        updatePulse();   // 构造器体：字段初始化器已完成（active/animated/style 已就位）
        updateAccessibleName();
    }

    /** 各型默认行数。 */
    private static int defaultRows(Kind k) {
        switch (k) {
            case TEXT: return 3;
            case TITLE: return 1;
            case AVATAR: return 1;
            case CARD: return 3;
            case IMAGE: return 1;
            case BUTTON: return 1;
            case TABLE: return 4;
            case LIST: return 3;
            default: return 3;
        }
    }

    /**
     * 快捷工厂：指定型与行数。
     *
     * @param kind 骨架型
     * @param rows 行数（≥1；AVATAR/IMAGE/BUTTON 不参与几何）
     * @return 新骨架实例
     */
    public static AstSkeleton of(Kind kind, int rows) {
        return new AstSkeleton(kind).setRows(rows);
    }

    // ==================== 属性 API ====================

    /**
     * 设置骨架型（运行时可切；刷新首选尺寸并重绘）。
     *
     * @param k 骨架型，null 抛 IllegalArgumentException
     */
    public void setKind(Kind k) {
        if (k == null) throw new IllegalArgumentException("kind must not be null");
        if (this.kind == k) return;
        this.kind = k;
        this.rows = defaultRows(k);
        revalidate(); repaint();
    }

    /**
     * 获取当前骨架型。
     *
     * @return 当前型
     */
    public Kind getKind() { return kind; }

    /**
     * 设置行数（链式）：刷新首选尺寸（revalidate）并重绘。
     * 行数语义：TEXT/TITLE/CARD 内文本行/TABLE 斑马行/LIST 行；AVATAR/IMAGE/BUTTON
     * 恒单块（rows 储而不参与几何，V1 申报）。
     *
     * @param n 行数，&lt; 1 抛 IllegalArgumentException
     * @return this（链式）
     */
    public AstSkeleton setRows(int n) {
        if (n < 1) throw new IllegalArgumentException("rows must be >= 1, got " + n);
        if (this.rows == n) return this;
        this.rows = n;
        revalidate(); repaint();
        return this;
    }

    /** @return 当前行数 */
    public int getRows() { return rows; }

    /**
     * 切换加载态：true=骨架 + 动画；false=骨架淡出、content 200ms 淡入并接管交互。
     *
     * @param a true 表示加载中
     */
    public void setActive(boolean a) {
        if (this.active == a) return;
        this.active = a;
        updatePulse();
        // 交叉过渡（go 从当前进度续接，AstLoading fade 先例）：
        //   false → reveal→1，content 立即可见（过渡期以 reveal alpha 绘制）；
        //   true  → reveal→0，落 0 后隐藏 content（回调被中途反向时随 go 清除，不会误藏）。
        Animator rev = anim.get(REVEAL);
        if (rev != null) {
            if (!a && content != null) content.setVisible(true);
            rev.go(anim.getProgress(REVEAL), a ? 0f : 1f, a ? hideContent : null);
        }
        revalidate(); repaint();
    }

    /** @return true 表示加载中（骨架态） */
    public boolean isActive() { return active; }

    /**
     * 设置真实内容组件（active=false 时显示，铺满本组件全域）。传 null 移除。
     *
     * @param c 内容组件，null 移除
     */
    public void setContent(JComponent c) {
        if (this.content != null) remove(this.content);
        this.content = c;
        if (c != null) {
            c.setVisible(!active);   // 加载态下入层但不可见：不绘制、不接事件
            add(c);
        }
        revalidate(); repaint();
    }

    /** @return 内容组件，未设置返回 null */
    public JComponent getContent() { return content; }

    /**
     * 动画总开关。关闭后骨架为静态灰块（active 语义不变）。
     *
     * @param b true 开启动画
     */
    public void setAnimated(boolean b) {
        if (this.animated == b) return;
        this.animated = b;
        updatePulse();
        repaint();
    }

    /** @return true 表示动画开启 */
    public boolean isAnimated() { return animated; }

    /**
     * 设置动画风格：SHIMMER 扫光（周期 {@value #SHIMMER_CYCLE_MS}ms）/
     * PULSE 呼吸（周期 = 2×animBase 档）。切换经覆盖式重注册换周期并重启循环。
     *
     * @param s 动画风格，null 抛 IllegalArgumentException
     */
    public void setAnimationStyle(AnimationStyle s) {
        if (s == null) throw new IllegalArgumentException("style must not be null");
        if (this.style == s) return;
        this.style = s;
        anim.get(PULSE).stop();
        anim.register(PULSE, styleCycleMs(), Easing::easeInOut);
        updatePulse();
        repaint();
    }

    /** @return 当前动画风格 */
    public AnimationStyle getAnimationStyle() { return style; }

    /** 当前风格的循环周期（ms）。 */
    private int styleCycleMs() {
        return style == AnimationStyle.PULSE ? theme().getAnimBase() * 2 : SHIMMER_CYCLE_MS;
    }

    // ==================== 动画生命周期 ====================

    /**
     * 循环启停收敛（构造 / setActive / setAnimated / setAnimationStyle / addNotify 后调用）：
     * active 且 animated → goLoop（已在跑则不重开，防止周期相位被无谓重置）；
     * 否则 stop。经 AnimationManager 注册的循环自动装配 isShowing 门控——
     * 未入显示层级时不逐帧驱动（零空闲 CPU），入层后按墙钟相位续播。
     */
    private void updatePulse() {
        Animator p = anim.get(PULSE);
        if (p == null) return;
        if (active && animated) {
            // isShowing 门控（审查 K1）：未入显示层级的实例不进时钟——showingGate 只跳帧不注销，
            // 构造即 goLoop 会让 throwaway 实例把共享时钟钉成常驻且不可 GC；入层经 addNotify 启动
            if (isShowing() && !p.isRunning()) p.goLoop(styleCycleMs());
        } else if (p.isRunning()) {
            p.stop();
        }
    }

    /**
     * 入层：重挂主题监听（基类）+ 重启循环（removeNotify 的 stopAll 停过的）
     * + 自愈 reveal（出层停摆在中途时向当前 active 目标续接并重新装配收尾回调）。
     */
    @Override
    public void addNotify() {
        super.addNotify();
        updatePulse();
        Animator rev = anim.get(REVEAL);
        if (rev != null) {
            float target = active ? 0f : 1f;
            if (anim.getProgress(REVEAL) != target) {
                if (!active && content != null) content.setVisible(true);
                rev.go(anim.getProgress(REVEAL), target, active ? hideContent : null);
            } else if (active && content != null && anim.getProgress(REVEAL) == 0f) {
                content.setVisible(false);
            }
        }
    }

    // ==================== 尺寸与布局 ====================

    /**
     * 首选尺寸（派生公式，间隔全 token；pad=spaceMd、gap=spaceSm、
     * Lt=controlHeight(SMALL)、Ld=controlHeight(DEFAULT)、n=rows、xs=spaceXs）：
     * <ul>
     *   <li>TEXT：{@code (PREF_W_TEXT, 2pad + n·Lt + (n-1)·gap)}</li>
     *   <li>TITLE：{@code (PREF_W_TITLE, 2pad + n·Ld + (n-1)·gap)}</li>
     *   <li>AVATAR：{@code (2pad+Ld, 2pad+Ld)}（rows 不参与）</li>
     *   <li>CARD：{@code (PREF_W_CARD, 2pad + Ld + gap + n·Lt + (n-1)·gap)}</li>
     *   <li>IMAGE：{@code (PREF_W_IMAGE, PREF_H_IMAGE)}（常量，rows 不参与）</li>
     *   <li>BUTTON：{@code (PREF_W_BUTTON, 2pad + Ld)}（高度含上下边距口径，单块高 Ld）</li>
     *   <li>TABLE：{@code (PREF_W_TABLE, 2pad + Lt + gap + n·Lt + (n-1)·gap)}</li>
     *   <li>LIST：{@code (PREF_W_LIST, 2pad + n·R + (n-1)·gap)}，
     *       R = {@code max(Ld, 2·Lt + xs)}</li>
     * </ul>
     */
    @Override
    public Dimension getPreferredSize() {
        Theme t = theme();
        int pad = t.getSpaceMd(), gap = t.getSpaceSm();
        int lt = t.getControlHeight(SizeTier.SMALL), ld = t.getControlHeight(SizeTier.DEFAULT);
        int n = rows;
        switch (kind) {
            case TEXT:
                return new Dimension(PREF_W_TEXT, 2 * pad + n * lt + (n - 1) * gap);
            case TITLE:
                return new Dimension(PREF_W_TITLE, 2 * pad + n * ld + (n - 1) * gap);
            case AVATAR:
                return new Dimension(2 * pad + ld, 2 * pad + ld);   // 单圆：rows 不参与（V1 申报）
            case CARD:
                return new Dimension(PREF_W_CARD, 2 * pad + ld + gap + n * lt + (n - 1) * gap);
            case IMAGE:
                return new Dimension(PREF_W_IMAGE, PREF_H_IMAGE);   // 常量块
            case BUTTON:
                return new Dimension(PREF_W_BUTTON, 2 * pad + ld);
            case TABLE:
                return new Dimension(PREF_W_TABLE, 2 * pad + lt + gap + n * lt + (n - 1) * gap);
            case LIST:
            default: {
                int rowH = Math.max(ld, 2 * lt + t.getSpaceXs());
                return new Dimension(PREF_W_LIST, 2 * pad + n * rowH + (n - 1) * gap);
            }
        }
    }

    /**
     * 横向可拉伸（父容器变宽时条宽按比例重排），纵向不被拉伸（BoxLayout 读 max 分高）。
     * BUTTON 形态为固定小件：两个方向都钉在首选尺寸。
     */
    @Override
    public Dimension getMaximumSize() {
        Dimension p = getPreferredSize();
        if (kind == Kind.BUTTON) return new Dimension(p.width, p.height);
        return new Dimension(Integer.MAX_VALUE, p.height);
    }

    /** content 铺满全域。 */
    @Override
    public void doLayout() {
        super.doLayout();
        if (content != null) content.setBounds(0, 0, Math.max(0, getWidth()), Math.max(0, getHeight()));
    }

    // ==================== 骨架块几何（绘制与自检单一来源） ====================

    /**
     * 段落第 {@code row} 行（0 起）的宽度比：末行 30%，次末行 60%；
     * ≥5 行时再前一档也收 60%（AntD 100%/100%/60%/60%/30% 收尾），其余 100%。
     * 单行（rows=1）为整行。
     *
     * @param row 行下标（0 起）
     * @param rows 总行数
     * @return 宽度比 (0,1]
     */
    static float rowRatio(int row, int rows) {
        if (rows <= 1) return 1f;
        int d = rows - 1 - row;
        if (d == 0) return RATIO_TAIL;
        if (d == 1) return RATIO_MID;
        if (d == 2 && rows >= 5) return RATIO_MID;
        return 1f;
    }

    /** 骨架块色档：BASE=fillBase / LIGHT=fillLight（TABLE 表头带与斑马奇行）。 */
    enum Tint { BASE, LIGHT }

    /** 一枚骨架块：圆角矩形或圆（含色档）。 */
    static final class Block {
        /** 左上角 x。 */
        final int x;
        /** 左上角 y。 */
        final int y;
        /** 宽。 */
        final int w;
        /** 高。 */
        final int h;
        /** true=圆形（头像），false=圆角矩形。 */
        final boolean circle;
        /** 色档（BASE/LIGHT）。 */
        final Tint tint;

        Block(int x, int y, int w, int h, boolean circle, Tint tint) {
            this.x = x; this.y = y; this.w = w; this.h = h;
            this.circle = circle; this.tint = tint;
        }

        /** 以当前 paint 填充本块（圆形走 fillOval，矩形走组件的圆角助手）。 */
        void fill(AstSkeleton host, Graphics2D g2) {
            if (w <= 0 || h <= 0) return;
            if (circle) g2.fillOval(x, y, w, h);
            else host.fillRoundRect(g2, x, y, w, h, host.radius());
        }
    }

    /**
     * 当前型的全部骨架块（组件坐标系；未布局时按首选尺寸推算；CARD 的壳由绘制层
     * 单独处理，此处只含壳内块）。绘制与自检共用同一几何源，避免两套算法漂移。
     *
     * @return 骨架块列表
     */
    List<Block> blocks() {
        Theme t = theme();
        int pad = t.getSpaceMd(), gap = t.getSpaceSm();
        int lt = t.getControlHeight(SizeTier.SMALL), ld = t.getControlHeight(SizeTier.DEFAULT);
        int xs = t.getSpaceXs();
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) {
            Dimension p = getPreferredSize();
            w = p.width; h = p.height;
        }
        int inner = Math.max(0, w - 2 * pad);
        List<Block> bs = new ArrayList<Block>();
        switch (kind) {
            case TEXT:
                for (int i = 0; i < rows; i++) {
                    int bw = Math.min(inner, Math.max(MIN_BAR_W, Math.round(inner * rowRatio(i, rows))));
                    bs.add(new Block(pad, pad + i * (lt + gap), bw, lt, false, Tint.BASE));
                }
                break;
            case TITLE: {
                int bw = Math.min(inner, Math.max(MIN_BAR_W, Math.round(inner * TITLE_W_RATIO)));
                for (int i = 0; i < rows; i++) {
                    bs.add(new Block(pad, pad + i * (ld + gap), bw, ld, false, Tint.BASE));
                }
                break;
            }
            case AVATAR:
                bs.add(new Block(pad, pad, ld, ld, true, Tint.BASE));
                break;
            case CARD:
                bs.add(new Block(pad, pad, Math.min(inner, Math.max(MIN_BAR_W,
                        Math.round(inner * TITLE_W_RATIO))), ld, false, Tint.BASE));
                for (int i = 0; i < rows; i++) {
                    bs.add(new Block(pad, pad + ld + gap + i * (lt + gap), inner, lt, false, Tint.BASE));
                }
                break;
            case IMAGE:
                bs.add(new Block(0, 0, w, h, false, Tint.BASE));
                break;
            case BUTTON:
                bs.add(new Block(pad, pad, Math.max(0, w - 2 * pad), Math.max(0, h - 2 * pad),
                        false, Tint.BASE));
                break;
            case TABLE:
                bs.add(new Block(pad, pad, inner, lt, false, Tint.LIGHT));
                for (int i = 0; i < rows; i++) {
                    bs.add(new Block(pad, pad + lt + gap + i * (lt + gap), inner, lt, false,
                            i % 2 == 0 ? Tint.BASE : Tint.LIGHT));
                }
                break;
            case LIST: {
                int rowH = Math.max(ld, 2 * lt + xs);
                int textX = pad + ld + gap;
                int tw = Math.max(0, w - textX - pad);
                for (int i = 0; i < rows; i++) {
                    int yTop = pad + i * (rowH + gap);
                    int cy = yTop + rowH / 2;
                    bs.add(new Block(pad, cy - ld / 2, ld, ld, true, Tint.BASE));
                    bs.add(new Block(textX, yTop, tw, lt, false, Tint.BASE));
                    bs.add(new Block(textX, yTop + lt + xs,
                            Math.min(tw, Math.max(MIN_BAR_W, Math.round(tw * LIST_SUB_RATIO))),
                            lt, false, Tint.BASE));
                }
                break;
            }
            default:
                throw new IllegalStateException("unknown kind: " + kind);
        }
        return bs;
    }

    // ==================== 绘制 ====================

    /**
     * 扫光带高亮色：light 下比 fillBase 略深、dark 下略浅（均在 fillBase 邻域，
     * 与 AntD 明暗两套扫光方向一致）。
     */
    private Color sweepColor() {
        return theme().isDark()
                ? lerp(theme().getFillBase(), Color.WHITE, 0.18f)
                : lerp(theme().getFillBase(), Color.BLACK, 0.10f);
    }

    /**
     * 绘制：CARD 壳（fillBlank 底 + borderBase 描边）→ 骨架块（色按 Tint；PULSE 风格
     * 乘呼吸 alpha）→ SHIMMER 扫光带（组件坐标系单一渐变，跨所有块统一扫过）。
     * 整体透明度 = 1-reveal（active=false 淡出）。无文字墨，不做对比度断言
     * （装饰性占位，WCAG 1.4.11 不适用于此）。
     */
    @Override
    protected void paintComponent(Graphics g) {
        // 首绘自愈启动：addNotify 时刻 isShowing 尚为 false，此处确定可见后补启循环（审查 K1）
        Animator p = anim.get(PULSE);
        if (p != null && active && animated && isShowing()
                && !p.isRunning() && Animator.isAnimationsEnabled()) {
            p.goLoop(styleCycleMs());
        }
        float reveal = anim.getProgress(REVEAL);
        float alpha = 1f - reveal;
        if (alpha <= 0.005f || getWidth() <= 0 || getHeight() <= 0) return;
        Graphics2D g2 = createGraphics(g);
        try {
            if (alpha < 0.995f) g2.setComposite(AlphaComposite.SrcOver.derive(alpha));
            Theme t = theme();
            int pad = t.getSpaceMd();
            int radius = radius();
            int w = getWidth(), h = getHeight();
            float blockAlpha = (style == AnimationStyle.PULSE && animated) ? pulseAlpha() : 1f;
            Color base = withAlpha(t.getFillBase(), blockAlpha);
            Color light = withAlpha(t.getFillLight(), blockAlpha);
            // CARD 壳：fillBlank 底（表面语义，不参与动画）+ borderBase 浅描边（随风格乘 alpha）
            if (kind == Kind.CARD) {
                g2.setColor(t.getFillBlank());
                fillRoundRect(g2, 0, 0, w - 1, h - 1, radius);
                g2.setColor(withAlpha(t.getBorderBase(), blockAlpha));
                g2.setStroke(new BasicStroke(1f));
                drawRoundRect(g2, 0, 0, w - 1, h - 1, radius);
            }
            List<Block> bs = blocks();
            for (Block b : bs) {
                g2.setColor(b.tint == Tint.LIGHT ? light : base);
                b.fill(this, g2);
            }
            // 扫光带：PULSE 风格或总开关关闭时不画
            if (style == AnimationStyle.SHIMMER && animated) {
                float phase = anim.getProgress(PULSE);
                float band = Math.max(60f, w * 0.6f);
                float cx = -band + phase * (w + 2f * band);
                Color hi = sweepColor();
                Color hi0 = new Color(hi.getRed(), hi.getGreen(), hi.getBlue(), 0);
                g2.setPaint(new java.awt.LinearGradientPaint(cx - band, 0f, cx + band, 0f,
                        new float[]{0f, 0.5f, 1f}, new Color[]{hi0, hi, hi0}));
                for (Block b : bs) b.fill(this, g2);
            }
        } finally {
            g2.dispose();
        }
    }

    /**
     * 当前呼吸 alpha（仅 PULSE 风格使用）：全局禁动画 → 静态 {@value #PULSE_ALPHA_STATIC}；
     * 否则 {@code PULSE_ALPHA_MIN + (1-MIN)×|sin(π·pulse 相位)|}（0.55↔1.0 往返，
     * 周期边界 |sin| 连续无跳变）。
     */
    private float pulseAlpha() {
        if (!Animator.isAnimationsEnabled()) {
            return PULSE_ALPHA_STATIC;
        }
        float phase = anim.getProgress(PULSE);
        return PULSE_ALPHA_MIN + (1f - PULSE_ALPHA_MIN)
                * Math.abs((float) Math.sin(Math.PI * phase));
    }

    /**
     * content 按 reveal 透明度绘制（骨架↔内容交叉过渡的真实淡入）；
     * reveal≈0 时完全跳过。active 期间 content 已 setVisible(false)，本方法不会被走到。
     */
    @Override
    protected void paintChildren(Graphics g) {
        if (content == null || !content.isVisible()) return;
        float r = anim.getProgress(REVEAL);
        if (r >= 0.999f) { super.paintChildren(g); return; }
        if (r <= 0.001f) return;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setComposite(AlphaComposite.SrcOver.derive(r));
        super.paintChildren(g2);
        g2.dispose();
    }

    // ==================== 颜色助手 ====================

    /** lerp 沿用基类 AstAbstractComponent#lerp（扫光高亮色派生）。 */

    /** 灰块色 × alpha（fill 系 token 为不透明色，直接重装 alpha 通道）。 */
    private static Color withAlpha(Color c, float alpha) {
        float clamped = Math.max(0f, Math.min(1f, alpha));
        return new Color(c.getRed(), c.getGreen(), c.getBlue(),
                Math.round(255f * clamped));
    }

    // ==================== 无障碍（M3-14 口径） ====================

    /**
     * M3-14 无障碍基础：JComponent 默认返回 null，照 AstSwitch/AstWizard 口径惰性创建
     * {@link JComponent.AccessibleJComponent}，本组件语义经 AccessibleName 暴露。
     */
    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new JComponent.AccessibleJComponent() { };
        }
        return accessibleContext;
    }

    /** AccessibleName = 加载中（键 skeleton.accessible.name，纯装饰件一句语义）。 */
    private void updateAccessibleName() {
        getAccessibleContext().setAccessibleName(AstMessages.get("skeleton.accessible.name"));
    }

    // ==================== self-check ====================

    /** 离屏渲染：首选尺寸 + 直接 paint（content 不可见时等价 paintComponent）。 */
    private static BufferedImage render(AstSkeleton sk) {
        sk.setSize(sk.getPreferredSize());
        sk.doLayout();
        BufferedImage bi = new BufferedImage(Math.max(1, sk.getWidth()), Math.max(1, sk.getHeight()),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try {
            sk.paint(g);
        } finally {
            g.dispose();
        }
        return bi;
    }

    /** 像素断言：rgb 通道 ±6 近似色 + alpha 通道 ±6。 */
    private static void assertPixel(BufferedImage img, int x, int y, Color rgb, int alpha,
                                    String where) {
        int px = img.getRGB(x, y);
        int a = (px >>> 24) & 0xFF;
        int r = (px >> 16) & 0xFF, g = (px >> 8) & 0xFF, b = px & 0xFF;
        assert Math.abs(a - alpha) <= 6
                && Math.abs(r - rgb.getRed()) <= 6
                && Math.abs(g - rgb.getGreen()) <= 6
                && Math.abs(b - rgb.getBlue()) <= 6
                : where + " 像素不符: got argb(" + a + "," + r + "," + g + "," + b
                  + ") expect ~(" + alpha + "," + rgb.getRed() + "," + rgb.getGreen() + ","
                  + rgb.getBlue() + ") at (" + x + "," + y + ")";
    }

    /** 空白断言：该点不得绘制（alpha == 0——行距/边距/圆外区）。 */
    private static void assertBlank(BufferedImage img, int x, int y, String where) {
        int a = (img.getRGB(x, y) >>> 24) & 0xFF;
        assert a == 0 : where + " 不得绘制, got alpha " + a + " at (" + x + "," + y + ")";
    }

    /** src@alpha 合成到不透明 dst 上的颜色（Java2D src-over 数学，自检期望值计算）。 */
    private static Color blendOver(Color src, Color dst, float alpha) {
        return new Color(
                Math.round(src.getRed() * alpha + dst.getRed() * (1f - alpha)),
                Math.round(src.getGreen() * alpha + dst.getGreen() * (1f - alpha)),
                Math.round(src.getBlue() * alpha + dst.getBlue() * (1f - alpha)));
    }

    /** 采样像素与期望色的 RGB 距离。 */
    private static int colorDist(int argb, Color c) {
        return Math.abs(((argb >> 16) & 0xFF) - c.getRed())
                + Math.abs(((argb >> 8) & 0xFF) - c.getGreen())
                + Math.abs((argb & 0xFF) - c.getBlue());
    }

    /** 非透明像素计数（烟雾：整件确有绘制）。 */
    private static int countColored(BufferedImage img) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                if (((img.getRGB(x, y) >>> 24) & 0xFF) > 0) n++;
            }
        }
        return n;
    }

    /**
     * 轮询等待条件成立（EDT 动画完成的确定性等待）。
     * 条件在 EDT 上求值（invokeAndWait）：与共享时钟的 Swing Timer 帧回调同队列串行，
     * 无跨线程读动画进度的可见性悬空（AstLoading setDelay 自检同款口径）。
     */
    private static boolean waitUntil(final Cond cond, long timeoutMs) throws InterruptedException {
        final boolean[] ok = {false};
        long deadline = System.currentTimeMillis() + timeoutMs;
        do {
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() { ok[0] = cond.test(); }});
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            if (ok[0]) return true;
            Thread.sleep(40);
        } while (System.currentTimeMillis() < deadline);
        return ok[0];
    }

    /** waitUntil 的条件接口（EDT 上求值）。 */
    interface Cond { boolean test(); }

    /** 自检用轻量内容组件（不依赖 JLabel 文字度量，可见性/布局断言友好）。 */
    private static final class AstLabelLike extends JComponent {
        AstLabelLike() { setOpaque(false); }
    }

    /** 录制版 RepaintManager：记录组件收到的 addDirtyRegion 并集（setRows 重绘断言）。 */
    private static final class RecordingRepaintManager extends RepaintManager {
        private final Map<JComponent, Rectangle> regions = new HashMap<JComponent, Rectangle>();

        @Override
        public void addDirtyRegion(JComponent c, int x, int y, int w, int h) {
            synchronized (regions) {
                Rectangle cur = regions.get(c);
                Rectangle add = new Rectangle(x, y, Math.max(0, w), Math.max(0, h));
                regions.put(c, cur != null && !cur.isEmpty() ? cur.union(add) : add);
            }
            super.addDirtyRegion(c, x, y, w, h);
        }

        Rectangle dirty(JComponent c) {
            synchronized (regions) {
                Rectangle r = regions.get(c);
                return r != null ? new Rectangle(r) : null;
            }
        }

        void reset() { synchronized (regions) { regions.clear(); } }
    }

    /**
     * 断言自检（批八并集：基础件收尾比/扫光相位/reveal 过渡/启停矩阵 +
     * 组合层八型装配/尺寸公式/token 像素几何/呼吸映射/生命周期/无障碍）。
     */
    @Override
    protected void selfCheck() {
        ThemeManager.ensureDefaultTheme();
        updateAccessibleName();
        final List<AstSkeleton> instances = new ArrayList<AstSkeleton>();
        try {
            runSelfCheck(instances);
        } finally {
            // 收尾：全部实例停止循环（goLoop 不停 JVM 挂住的 AstAlarmPanel 教训）——
            // 断言失败路径同样执行，避免真实错误被「进程不退出」掩盖。
            for (AstSkeleton s : instances) {
                s.setAnimated(false);
                s.anim.stopAll();
                Animator p = s.anim.get(PULSE);
                assert p == null || !p.isRunning() : "收尾后 " + s.getKind() + " 循环不得残留";
            }
        }
    }

    /** selfCheck 主体（实例登记进 instances，由外层 finally 统一收口）。 */
    private void runSelfCheck(List<AstSkeleton> instances) {
        Theme t = ThemeManager.getCurrent();
        boolean threw = false;
        // token 局部量（①—⑧ 各段共用；提前声明避免窗口块作用域截断）
        final int pad = t.getSpaceMd(), gap = t.getSpaceSm(), xs = t.getSpaceXs();
        final int lt = t.getControlHeight(SizeTier.SMALL), ld = t.getControlHeight(SizeTier.DEFAULT);
        final int listRowH = Math.max(ld, 2 * lt + xs);

        // ---- ①②③ 构造/尺寸/行数段：全局禁动画窗口下进行（行内 throwaway 实例无法逐一
        //      持有收口，构造即 goLoop——禁动画下 goLoop 不进时钟，原基础件自检同款口径）----
        boolean savedEnabled0 = Animator.isAnimationsEnabled();
        try {
            Animator.setAnimationsEnabled(false);

        // ---- ① 八型装配：默认行数 + 型别 + null 守卫 + setKind 重置默认行数 ----
        assert new AstSkeleton(Kind.TEXT).getRows() == 3 : "TEXT 默认 3 行";
        assert new AstSkeleton(Kind.TITLE).getRows() == 1 : "TITLE 默认 1 行";
        assert new AstSkeleton(Kind.AVATAR).getRows() == 1 : "AVATAR 默认 1 行";
        assert new AstSkeleton(Kind.CARD).getRows() == 3 : "CARD 默认 3 行";
        assert new AstSkeleton(Kind.IMAGE).getRows() == 1 : "IMAGE 默认 1 行";
        assert new AstSkeleton(Kind.BUTTON).getRows() == 1 : "BUTTON 默认 1 行";
        assert new AstSkeleton(Kind.TABLE).getRows() == 4 : "TABLE 默认 4 行";
        assert new AstSkeleton(Kind.LIST).getRows() == 3 : "LIST 默认 3 行";
        assert of(Kind.LIST, 7).getKind() == Kind.LIST && of(Kind.LIST, 7).getRows() == 7
                : "of 快捷应装配型别与行数";
        assert new AstSkeleton().getKind() == Kind.TEXT : "无参构造默认 TEXT";
        try { new AstSkeleton(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "AstSkeleton(null) 应 IAE";
        threw = false;
        try { new AstSkeleton().setKind(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setKind(null) 应 IAE";
        AstSkeleton switcher = new AstSkeleton(Kind.TEXT);
        instances.add(switcher);
        switcher.setKind(Kind.TABLE);
        assert switcher.getKind() == Kind.TABLE && switcher.getRows() == 4
                : "setKind 应切型并重置默认行数";

        // ---- ② 首选尺寸 = 派生公式（token 直算，间隔全 token）----
        assert of(Kind.TEXT, 5).getPreferredSize()
                .equals(new Dimension(PREF_W_TEXT, 2 * pad + 5 * lt + 4 * gap))
                : "TEXT(5) 首选尺寸应=行×行高+行距+spaceMd 边距, got " + of(Kind.TEXT, 5).getPreferredSize();
        assert of(Kind.TITLE, 5).getPreferredSize()
                .equals(new Dimension(PREF_W_TITLE, 2 * pad + 5 * ld + 4 * gap))
                : "TITLE(5) 首选尺寸（DEFAULT 档行高）, got " + of(Kind.TITLE, 5).getPreferredSize();
        assert of(Kind.AVATAR, 1).getPreferredSize()
                .equals(new Dimension(2 * pad + ld, 2 * pad + ld))
                : "AVATAR 首选 = 直径+2×spaceMd, got " + of(Kind.AVATAR, 1).getPreferredSize();
        assert of(Kind.AVATAR, 5).getPreferredSize().equals(of(Kind.AVATAR, 1).getPreferredSize())
                : "AVATAR rows 不参与几何（V1 申报）";
        assert of(Kind.IMAGE, 1).getPreferredSize()
                .equals(new Dimension(PREF_W_IMAGE, PREF_H_IMAGE))
                : "IMAGE 首选 = 常量块, got " + of(Kind.IMAGE, 1).getPreferredSize();
        assert of(Kind.IMAGE, 5).getPreferredSize().equals(of(Kind.IMAGE, 1).getPreferredSize())
                : "IMAGE rows 不参与几何（V1 申报）";
        assert of(Kind.BUTTON, 1).getPreferredSize()
                .equals(new Dimension(PREF_W_BUTTON, 2 * pad + ld))
                : "BUTTON 首选 = 宽常量+Ld+2pad, got " + of(Kind.BUTTON, 1).getPreferredSize();
        assert of(Kind.BUTTON, 5).getPreferredSize().equals(of(Kind.BUTTON, 1).getPreferredSize())
                : "BUTTON rows 不参与几何（V1 申报）";
        assert of(Kind.CARD, 5).getPreferredSize()
                .equals(new Dimension(PREF_W_CARD, 2 * pad + ld + gap + 5 * lt + 4 * gap))
                : "CARD(5) = 壳内边距+TITLE+gap+行, got " + of(Kind.CARD, 5).getPreferredSize();
        assert of(Kind.TABLE, 5).getPreferredSize()
                .equals(new Dimension(PREF_W_TABLE, 2 * pad + lt + gap + 5 * lt + 4 * gap))
                : "TABLE(5) = 表头+gap+斑马行, got " + of(Kind.TABLE, 5).getPreferredSize();
        assert of(Kind.LIST, 5).getPreferredSize()
                .equals(new Dimension(PREF_W_LIST, 2 * pad + 5 * listRowH + 4 * gap))
                : "LIST(5) = 行×max(头像径,双条高)+行距, got " + of(Kind.LIST, 5).getPreferredSize();
        // 最大尺寸口径：横向可拉伸、纵向钉首选；BUTTON 双向钉
        assert of(Kind.TEXT, 3).getMaximumSize().width == Integer.MAX_VALUE
                && of(Kind.TEXT, 3).getMaximumSize().height == of(Kind.TEXT, 3).getPreferredSize().height
                : "TEXT max 应横向可拉伸纵向钉首选";
        assert of(Kind.BUTTON, 1).getMaximumSize().equals(of(Kind.BUTTON, 1).getPreferredSize())
                : "BUTTON max 应双向钉首选";

        // ---- ③ 行宽收窄模式（AntD 100/100/60/60/30 收尾，TEXT 型）----
        assert rowRatio(0, 1) == 1f : "单行应为整行";
        assert rowRatio(0, 3) == 1f && rowRatio(1, 3) == RATIO_MID && rowRatio(2, 3) == RATIO_TAIL
                : "3 行应为 100/60/30";
        assert rowRatio(0, 5) == 1f && rowRatio(1, 5) == 1f
                && rowRatio(2, 5) == RATIO_MID && rowRatio(3, 5) == RATIO_MID && rowRatio(4, 5) == RATIO_TAIL
                : "5 行应为 100/100/60/60/30";

        // ---- ④ setRows：链式 + 尺寸刷新 + 重绘 + IAE 守卫 ----
        RepaintManager savedRm = RepaintManager.currentManager(null);
        RecordingRepaintManager rec = new RecordingRepaintManager();
        RepaintManager.setCurrentManager(rec);
        try {
            AstSkeleton sk = of(Kind.TEXT, 2);
            instances.add(sk);
            sk.setSize(sk.getPreferredSize());
            rec.reset();
            AstSkeleton ret = sk.setRows(6);
            assert ret == sk : "setRows 应链式返回 this";
            assert sk.getRows() == 6 : "setRows(6) 应生效";
            assert sk.getPreferredSize().height == 2 * pad + 6 * lt + 5 * gap
                    : "setRows 后首选尺寸应刷新, got " + sk.getPreferredSize();
            assert rec.dirty(sk) != null : "setRows 应触发重绘";
            threw = false;
            try { sk.setRows(0); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "setRows(0) 应 IAE";
            threw = false;
            try { sk.setRows(-1); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "setRows(-1) 应 IAE";
        } finally {
            RepaintManager.setCurrentManager(savedRm);
        }
        } finally {
            Animator.setAnimationsEnabled(savedEnabled0);
        }

        // ---- ⑤ 通道注册与风格切换：SHIMMER 1500 / PULSE 2×animBase，覆盖式重注册 ----
        assert anim.has(PULSE) && anim.has(REVEAL) : "pulse/reveal 通道应已注册";
        assert getAnimationStyle() == AnimationStyle.SHIMMER : "默认风格应为 SHIMMER";
        assert anim.get(PULSE).getBaseDurationMs() == SHIMMER_CYCLE_MS
                : "SHIMMER 周期应为 1500, got " + anim.get(PULSE).getBaseDurationMs();
        setAnimationStyle(AnimationStyle.PULSE);
        assert anim.get(PULSE).getBaseDurationMs() == theme().getAnimBase() * 2
                : "PULSE 周期应为 2×animBase, got " + anim.get(PULSE).getBaseDurationMs();
        setAnimationStyle(AnimationStyle.SHIMMER);
        assert anim.get(PULSE).getBaseDurationMs() == SHIMMER_CYCLE_MS : "切回 SHIMMER 周期应复位";
        threw = false;
        try { setAnimationStyle(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setAnimationStyle(null) 应 IAE";

        // ---- ⑥ PULSE alpha 映射：|sin(π·phase)| 往返 0.55↔1.0 + 禁动画静态 0.85 优先 ----
        boolean prevAnim = Animator.isAnimationsEnabled();
        Animator.setAnimationsEnabled(true);
        try {
            AstSkeleton sk5 = of(Kind.TEXT, 3);
            instances.add(sk5);
            sk5.setAnimationStyle(AnimationStyle.PULSE);
            sk5.anim.setProgress(PULSE, 0f);
            assertPixel(render(sk5), pad + 5, pad + lt / 2, t.getFillBase(),
                    Math.round(255f * PULSE_ALPHA_MIN), "pulse 相位 0 → 呼吸谷值 0.55");
            sk5.anim.setProgress(PULSE, 0.5f);
            assertPixel(render(sk5), pad + 5, pad + lt / 2, t.getFillBase(), 255,
                    "pulse 相位 0.5 → 呼吸峰值 1.0");
            float quarter = PULSE_ALPHA_MIN + (1f - PULSE_ALPHA_MIN)
                    * Math.abs((float) Math.sin((float) Math.PI * 0.25f));
            sk5.anim.setProgress(PULSE, 0.25f);
            assertPixel(render(sk5), pad + 5, pad + lt / 2, t.getFillBase(),
                    Math.round(255f * quarter), "pulse 相位 0.25 → |sin| 中间值");
            // 总开关关闭（PULSE 风格）→ 静态不透明块
            sk5.setAnimated(false);
            assertPixel(render(sk5), pad + 5, pad + lt / 2, t.getFillBase(), 255,
                    "animated=false → PULSE 静态不透明");
            sk5.setAnimated(true);
            // 禁动画静态优先（进度仍 0.25，但绘制取静态 0.85）
            Animator.setAnimationsEnabled(false);
            assertPixel(render(sk5), pad + 5, pad + lt / 2, t.getFillBase(),
                    Math.round(255f * PULSE_ALPHA_STATIC), "禁动画 → 静态 alpha 0.85");
            Animator.setAnimationsEnabled(true);
        } finally {
            Animator.setAnimationsEnabled(prevAnim);
        }

        // ---- ⑦ 静态几何像素：八型逐型（禁动画 + SHIMMER 关闭取不透明确定值）----
        prevAnim = Animator.isAnimationsEnabled();
        Animator.setAnimationsEnabled(false);
        try {
            Theme t6 = ThemeManager.getCurrent();

            // TEXT 4 行：行几何 = pad + i·(行高+行距)，行间/上下边距不绘制；末行收窄右侧空白
            AstSkeleton text = of(Kind.TEXT, 4);
            instances.add(text);
            text.setAnimated(false);
            BufferedImage img = render(text);
            for (int i = 0; i < 4; i++) {
                assertPixel(img, pad + 5, pad + i * (lt + gap) + lt / 2, t6.getFillBase(), 255,
                        "TEXT 行 " + i + " 中心");
            }
            assertBlank(img, pad + 5, pad + lt + gap / 2, "TEXT 行距空白");
            assertBlank(img, text.getWidth() / 2, pad / 2, "TEXT 上边距空白");
            int tailW = Math.round((text.getWidth() - 2 * pad) * RATIO_TAIL);
            assertBlank(img, Math.min(text.getWidth() - 1, pad + tailW + 5),
                    pad + 3 * (lt + gap) + lt / 2, "TEXT 末行收窄右侧空白（AntD 30% 收尾）");

            // TITLE：DEFAULT 档行高 + 50% 宽（右半空白）
            AstSkeleton title = of(Kind.TITLE, 2);
            instances.add(title);
            title.setAnimated(false);
            img = render(title);
            assertPixel(img, pad + 5, pad + ld / 2, t6.getFillBase(), 255, "TITLE 行 0 中心");
            int titleW = Math.round((title.getWidth() - 2 * pad) * TITLE_W_RATIO);
            assertBlank(img, pad + titleW + 5, pad + ld / 2, "TITLE 50% 宽右侧空白");

            // AVATAR：圆心 fillBase、圆外角空白
            AstSkeleton avatar = of(Kind.AVATAR, 1);
            instances.add(avatar);
            avatar.setAnimated(false);
            img = render(avatar);
            assertPixel(img, pad + ld / 2, pad + ld / 2, t6.getFillBase(), 255, "AVATAR 圆心");
            assertBlank(img, pad + 2, pad + 2, "AVATAR 圆外角落空白");

            // CARD：壳内 TITLE 条 + 首根 TEXT 条；壳底 fillBlank 满铺（间隙=壳底色非透明）；
            // 灰块叠在不透明壳底上 → 期望像素 = fillBase 对 fillBlank 的全值合成
            AstSkeleton card = of(Kind.CARD, 3);
            instances.add(card);
            card.setAnimated(false);
            img = render(card);
            assertPixel(img, pad + 5, pad + ld / 2, t6.getFillBase(), 255, "CARD 内 TITLE 条");
            assertPixel(img, pad + 5, pad + ld + gap + lt / 2, t6.getFillBase(), 255,
                    "CARD 内首根 TEXT 条");
            assertPixel(img, card.getWidth() / 2, pad / 2, t6.getFillBlank(), 255,
                    "CARD 上边距 = fillBlank 壳底");

            // IMAGE / BUTTON：中心 fillBase
            for (AstSkeleton s2 : new AstSkeleton[]{of(Kind.IMAGE, 1), of(Kind.BUTTON, 1)}) {
                instances.add(s2);
                s2.setAnimated(false);
                BufferedImage img2 = render(s2);
                assertPixel(img2, img2.getWidth() / 2, img2.getHeight() / 2, t6.getFillBase(), 255,
                        s2.getKind() + " 中心");
            }

            // TABLE：表头 fillLight（token 阶梯提亮一档）+ 斑马行 偶 fillBase/奇 fillLight
            AstSkeleton table = of(Kind.TABLE, 3);
            instances.add(table);
            table.setAnimated(false);
            img = render(table);
            assertPixel(img, pad + 5, pad + lt / 2, t6.getFillLight(), 255,
                    "TABLE 表头带 fillLight");
            assertPixel(img, pad + 5, pad + lt + gap + lt / 2, t6.getFillBase(), 255,
                    "TABLE 斑马行 0 fillBase");
            assertPixel(img, pad + 5, pad + lt + gap + (lt + gap) + lt / 2, t6.getFillLight(), 255,
                    "TABLE 斑马行 1 fillLight");
            assertBlank(img, pad + 5, pad + lt + gap / 2, "TABLE 表头-首行行距空白");

            // LIST：行 = 头像圆 + 双 TEXT 条；条距/头像-文本距空白
            AstSkeleton list = of(Kind.LIST, 2);
            instances.add(list);
            list.setAnimated(false);
            img = render(list);
            int textX = pad + ld + gap;
            assertPixel(img, pad + ld / 2, pad + listRowH / 2, t6.getFillBase(), 255,
                    "LIST 行 0 头像圆心");
            assertPixel(img, textX + 5, pad + lt / 2, t6.getFillBase(), 255,
                    "LIST 行 0 主条（全宽）");
            assertPixel(img, textX + 5, pad + lt + xs + lt / 2, t6.getFillBase(), 255,
                    "LIST 行 0 次条（60% 宽）");
            assertBlank(img, textX + 5, pad + lt + xs / 2, "LIST 双条距空白");
            assertBlank(img, pad + ld + gap / 2, pad + lt / 2, "LIST 头像-文本距空白");
        } finally {
            Animator.setAnimationsEnabled(prevAnim);
        }

        // ---- ⑧ SHIMMER：相位推进产生可见墨色变化（运动证明）+ 扫光色显著不同 ----
        String savedTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                ThemeManager.setCurrent(tn);
                Color base = theme().getFillBase();
                // 骨架块对页面底（fillBlank）须可感知（ΔRGB ≥ 8；装饰性不断言 WCAG 对比度）
                assert Math.abs(base.getRed() - theme().getFillBlank().getRed())
                        + Math.abs(base.getGreen() - theme().getFillBlank().getGreen())
                        + Math.abs(base.getBlue() - theme().getFillBlank().getBlue()) >= 8
                        : tn + " fillBase 对 fillBlank 应可感知";
                // 扫光高亮色与底色显著不同（明暗两方向）
                assert Math.abs(sweepColor().getRed() - base.getRed())
                        + Math.abs(sweepColor().getGreen() - base.getGreen())
                        + Math.abs(sweepColor().getBlue() - base.getBlue()) >= 15
                        : tn + " 扫光色应与 fillBase 显著不同";
            }
        } finally {
            ThemeManager.setCurrent(savedTheme);
        }
        AstSkeleton sw = of(Kind.TEXT, 3);
        instances.add(sw);
        sw.setSize(sw.getPreferredSize());
        sw.anim.get(PULSE).stop();
        sw.anim.setProgress(PULSE, 0.15f);            // 扫光带在画布左侧外/边缘
        BufferedImage sweepA = render(sw);
        sw.anim.setProgress(PULSE, 0.50f);            // 扫光带中心扫过画布中央
        BufferedImage sweepB = render(sw);
        int cxA = sweepA.getRGB(sweepA.getWidth() / 2, pad + lt / 2);
        int cxB = sweepB.getRGB(sweepB.getWidth() / 2, pad + lt / 2);
        assert Math.abs(((cxB >> 16) & 0xFF) - ((cxA >> 16) & 0xFF))
                + Math.abs(((cxB >> 8) & 0xFF) - ((cxA >> 8) & 0xFF))
                + Math.abs((cxB & 0xFF) - (cxA & 0xFF)) >= 10
                : "扫光不同相位首行中点墨色应有显著差异";

        // ---- ⑨ 循环启停矩阵（真窗口：未入显示层级不进时钟——isShowing 门控〔审查 K1〕）----
        AstSkeleton an = new AstSkeleton();
        instances.add(an);
        assert an.isActive() && an.isAnimated() : "默认应 active+animated";
        assert !an.anim.get(PULSE).isRunning() : "未入显示层级不应进时钟（构造即建的 throwaway 零时钟）";
        JFrame matrixFrame = new JFrame("AstSkeleton matrix self-check");
        matrixFrame.setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        matrixFrame.getContentPane().add(an);
        matrixFrame.setSize(300, 200);
        matrixFrame.setVisible(true);
        try {
            assert waitUntil(new Cond() { public boolean test() { return an.anim.get(PULSE).isRunning(); } }, 2000)
                    : "入显示层级（首绘）后循环应运行";
        } catch (InterruptedException e) { throw new RuntimeException(e); }
        an.setActive(false);
        assert !an.anim.get(PULSE).isRunning() : "setActive(false) 后循环应停止";
        an.setActive(true);
        assert an.anim.get(PULSE).isRunning() : "setActive(true) 后循环应恢复";
        an.setAnimated(false);
        assert !an.anim.get(PULSE).isRunning() : "setAnimated(false) 后循环应停止";
        an.setAnimated(true);
        assert an.anim.get(PULSE).isRunning() : "setAnimated(true) 后循环应恢复";
        matrixFrame.getContentPane().remove(an);   // 摘层 stopAll；an 留给 ⑩ reveal 复用
        matrixFrame.dispose();

        // ---- ⑩ active 切换与 content 可见性（真实动画路径：EDT 时钟驱动，轮询等完成）----
        final AstLabelLike content = new AstLabelLike();
        an.setContent(content);
        assert !content.isVisible() : "active 期间 content 应不可见";
        assert an.getContent() == content : "getContent 应返回设置组件";
        an.setActive(false);
        assert content.isVisible() : "setActive(false) 后 content 应立即可见（过渡期按 reveal alpha 绘制）";
        try {
            assert waitUntil(new Cond() { public boolean test() { return an.anim.getProgress(REVEAL) >= 1f; } }, 2000)
                    : "reveal 应在 200ms 过渡后到达 1";
        } catch (InterruptedException e) { throw new RuntimeException(e); }
        // 骨架淡出后：块位不再有骨架墨迹（reveal=1 时 paintComponent 全跳过）
        an.setAnimated(false);
        BufferedImage goneImg = render(an);
        assert ((goneImg.getRGB(goneImg.getWidth() / 2, pad + lt / 2) >>> 24) & 0xFF) < 30
                : "reveal=1 后骨架块位置应无墨迹";
        assert content.getBounds().equals(new Rectangle(0, 0, an.getWidth(), an.getHeight()))
                : "content 应铺满全域, bounds=" + content.getBounds();

        an.setActive(true);
        try {
            final AstSkeleton anRef = an;
            final AstLabelLike cRef = content;
            assert waitUntil(new Cond() { public boolean test() { return !cRef.isVisible(); } }, 2000)
                    : "reveal 落 0 后 content 应被隐藏";
            assert anRef.anim.getProgress(REVEAL) == 0f : "reveal 应回到 0";
        } catch (InterruptedException e) { throw new RuntimeException(e); }
        an.setAnimated(true);

        // ---- ⑪ 全局禁用动画路径：切换同步生效（go 跳终值 + 回调即触发）----
        boolean savedEnabled = Animator.isAnimationsEnabled();
        try {
            Animator.setAnimationsEnabled(false);
            AstSkeleton dis = new AstSkeleton();
            instances.add(dis);
            assert !dis.anim.get(PULSE).isRunning() : "禁用模式下 goLoop 不进入播放态";
            AstLabelLike c2 = new AstLabelLike();
            dis.setContent(c2);
            assert !c2.isVisible() : "禁用模式 active 下 content 仍应不可见";
            dis.setActive(false);
            assert c2.isVisible() && dis.anim.getProgress(REVEAL) == 1f
                    : "禁用模式 setActive(false) 应同步完成淡入";
            dis.setActive(true);
            assert !c2.isVisible() && dis.anim.getProgress(REVEAL) == 0f
                    : "禁用模式 setActive(true) 应同步隐藏 content 并复位骨架";
        } finally {
            Animator.setAnimationsEnabled(savedEnabled);
        }

        // ---- ⑫ setContent(null) 移除 ----
        an.setContent(null);
        assert an.getContent() == null : "setContent(null) 应清除 content";
        boolean stillChild = false;
        for (Component c : an.getComponents()) if (c == content) stillChild = true;
        assert !stillChild : "setContent(null) 后旧 content 不应再是子组件";

        // ---- ⑬ 循环生命周期：addNotify 启动 / removeNotify 停 / 重挂恢复（真窗口）----
        prevAnim = Animator.isAnimationsEnabled();
        Animator.setAnimationsEnabled(true);
        JFrame lifeFrame = null;
        try {
            AstSkeleton life = of(Kind.TABLE, 4);
            lifeFrame = new JFrame("AstSkeleton lifecycle self-check");
            lifeFrame.setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
            lifeFrame.getContentPane().add(life);
            lifeFrame.setSize(360, 260);
            lifeFrame.setVisible(true);
            try {
                assert waitUntil(new Cond() { public boolean test() { return life.anim.get(PULSE).isRunning(); } }, 2000)
                        : "addNotify（首绘）后循环应运行";
            } catch (InterruptedException e) { throw new RuntimeException(e); }
            lifeFrame.getContentPane().remove(life);
            assert !life.anim.get(PULSE).isRunning()
                    : "removeNotify（基类 stopAll）后循环应停（注册保留）";
            assert life.anim.has(PULSE) : "removeNotify 后 pulse 注册应保留";
            lifeFrame.getContentPane().add(life);
            lifeFrame.revalidate();
            try {
                assert waitUntil(new Cond() { public boolean test() { return life.anim.get(PULSE).isRunning(); } }, 2000)
                        : "重挂后循环应恢复";
            } catch (InterruptedException e) { throw new RuntimeException(e); }
            // 收尾：摘层停循环（goLoop 不停 → JVM 挂住）
            lifeFrame.getContentPane().remove(life);
            life.anim.stopAll();

            // 禁动画时 addNotify 不得进时钟
            Animator.setAnimationsEnabled(false);
            AstSkeleton frozen = of(Kind.TEXT, 2);
            JFrame frozenFrame = new JFrame("AstSkeleton frozen self-check");
            frozenFrame.setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
            frozenFrame.getContentPane().add(frozen);
            frozenFrame.setSize(200, 120);
            frozenFrame.setVisible(true);
            try { Thread.sleep(150); } catch (InterruptedException ignored) { }
            assert !frozen.anim.get(PULSE).isRunning()
                    : "禁动画时循环不得进时钟（goLoop 既有降级口径）";
            frozenFrame.getContentPane().remove(frozen);
            frozenFrame.dispose();
            Animator.setAnimationsEnabled(true);
        } finally {
            if (lifeFrame != null) lifeFrame.dispose();
            Animator.setAnimationsEnabled(prevAnim);
        }

        // ---- ⑭ 无障碍名：AccessibleName = skeleton.accessible.name ----
        assert AstMessages.get("skeleton.accessible.name")
                .equals(of(Kind.TEXT, 1).getAccessibleContext().getAccessibleName())
                : "AccessibleName 应为 skeleton.accessible.name 取值, got "
                  + of(Kind.TEXT, 1).getAccessibleContext().getAccessibleName();

        // ---- ⑮ 整件渲染烟雾：八型 × 双主题 × 双风格，无异常且灰块像素存在 ----
        savedTheme = ThemeManager.getCurrent().getName();
        prevAnim = Animator.isAnimationsEnabled();
        Animator.setAnimationsEnabled(false);
        try {
            for (String themeName : new String[]{savedTheme,
                    "element-light".equals(savedTheme) ? "element-dark" : "element-light"}) {
                ThemeManager.setCurrent(themeName);
                Theme th = ThemeManager.getCurrent();
                for (Kind k : Kind.values()) {
                    for (AnimationStyle st : AnimationStyle.values()) {
                        AstSkeleton sk = of(k, 3);
                        instances.add(sk);
                        sk.setAnimationStyle(st);
                        BufferedImage bi = render(sk);
                        assert countColored(bi) > 100
                                : k + "/" + st + " @ " + themeName + " 渲染应有足量灰块像素";
                    }
                }
                // 不透明静态块色（PULSE 风格 + animated=false）双主题校验 fillBase 像素存在
                for (Kind k : new Kind[]{Kind.TEXT, Kind.TABLE}) {
                    AstSkeleton sk = of(k, 3);
                    instances.add(sk);
                    sk.setAnimationStyle(AnimationStyle.PULSE);
                    sk.setAnimated(false);
                    BufferedImage bi = render(sk);
                    Color expect = th.getFillBase();
                    boolean found = false;
                    outer:
                    for (int y = 0; y < bi.getHeight(); y++) {
                        for (int x = 0; x < bi.getWidth(); x++) {
                            int px = bi.getRGB(x, y);
                            if (((px >>> 24) & 0xFF) == 255 && colorDist(px, expect) <= 8) {
                                found = true; break outer;
                            }
                        }
                    }
                    assert found : k + " @ " + themeName + " 应有 fillBase 不透明灰块像素";
                }
            }
        } finally {
            ThemeManager.setCurrent(savedTheme);
            Animator.setAnimationsEnabled(prevAnim);
        }
        assert savedTheme.equals(theme().getName()) : "AstSkeleton 自检应恢复原主题现场";

        System.out.println("AstSkeleton self-check OK");
    }

    /**
     * 自检入口：对默认骨架执行 {@code selfCheck}。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        AstSkeleton host = new AstSkeleton();
        try {
            host.selfCheck();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(1);
        } finally {
            host.anim.stopAll();   // 宿主实例的循环同样收口（goLoop 不停 JVM 挂住）
        }
        System.exit(0);   // 重量级自检（真窗口 + 共享时钟 + EDT）收尾显式退出：
                          // AWTAutoShutdown 对空闲 EDT 的回收不保证，ComponentShowcase
                          // --selfcheck 同款口径（失败路径 System.exit(1) 同理）
    }}
