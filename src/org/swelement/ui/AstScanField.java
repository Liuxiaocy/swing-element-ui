package org.swelement.ui;

import org.swelement.core.Animator;
import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.framework.util.AstMessages;

import javax.swing.*;
import javax.swing.text.JTextComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.function.Consumer;

/**
 * 扫码输入框（P2-E，设计文档 2026-09-24-scanfield-design）——扫码枪（键盘仿真：
 * 快速字符流 + Enter 结尾）的车间级输入框，批次绑定、工位报工的核心交互。
 * <p>
 * 继承 {@link AstInput}（包装容器 + 内嵌 {@link JTextField}），在其上叠加扫码语义：
 * <ul>
 *   <li><b>ENTER 提交</b>：按键绑定挂包装层 {@code WHEN_ANCESTOR_OF_FOCUSED_COMPONENT}
 *       ——焦点宿主是内层 field，JComponent 按键绑定沿祖先链解析到本绑定
 *       （AstTableCore 表头筛选提交同式先例）；提交 = trim 后非空 → 触发
 *       {@link #addScanListener(Consumer) 监听器}（EDT；收 trim 后码）→ 清空 →
 *       （{@link #setAutoRefocus(boolean) autoRefocus}）重聚焦内层 field；</li>
 *   <li><b>空码反馈</b>：trim 后为空 → 不触发监听器、不清空，danger 派生墨边框
 *       三峰脉冲（{@link Animator} 150ms×3 ≈ 450ms 后复位——动画走 Animator，禁私建
 *       Timer）；派生墨 {@code ensureContrast(danger, fillBase, 3.0)}（AstInput
 *       invalidInk 同式，主题跟随现取）；</li>
 *   <li><b>连扫去重（Ruling-1 裁定：末码 + 时间窗即时判定）</b>：提交时与
 *       {@code lastCode + lastMs} 比对——同码且距上次提交 &lt;
 *       {@link #setDuplicateWindowMs(long) 窗口}（默认 500ms，0 = 关闭）→ 抑制业务回调
 *       但仍清空 + 重聚焦（操作员视角扫码已"接受"）。<b>非 Debouncer</b>：延迟至安静期
 *       的语义不适合即时提交（spec §2 修正：只复用其时间窗思想）；</li>
 *   <li><b>自动重聚焦</b>：addNotify 时（autoRefocus）即请求内层 field 焦点——页面装配
 *       即待扫，连续作业零额外点击；弹窗/按钮操作后可编程 {@link #refocus()} 拉回。</li>
 * </ul>
 *
 * <p>用法示例：
 * <pre>
 *   AstScanField scan = new AstScanField("扫描批次条码");
 *   scan.addScanListener(code -&gt; bindLot(code));   // 非空提交回调（EDT；trim 后）；弱引用持有：匿名 lambda 需保持外部引用
 *   scan.setDuplicateWindowMs(500);                // 同码去重窗口（0 = 关闭）
 * </pre>
 *
 * <p>V1 范围裁定（spec §4）：位移式 shake（需容器协作）、蜂鸣/声光反馈、前置条件联动、
 * 多码缓冲队列、扫码枪前缀/后缀配置解析均不做。
 */
public class AstScanField extends AstInput {

    /** 单峰时长（ms）：三峰合计 ~450ms（150×3，spec §2）。 */
    static final int PULSE_PEAK_MS = 150;
    /** 脉冲边框描边宽（px）：与 AstInput 焦点/invalid 2px 描边同口径。 */
    private static final float PULSE_STROKE_PX = 2f;
    /** 默认同码去重窗口（ms）。 */
    static final long DEFAULT_DUPLICATE_WINDOW_MS = 500;

    /** 非空提交回调（EDT；收 trim 后码；A5 前弃用单槽——注册走 {@link #addScanListener}）；null = 未设置（组件仍可用）。 */
    private Consumer<String> scanListener;
    /** A5：扫码提交多播监听（弱引用——匿名 lambda 无外部引用会被 GC 后静默失效，请保持引用）。 */
    private final org.swelement.core.WeakListenerList<java.util.function.Consumer<String>> scanListeners =
            new org.swelement.core.WeakListenerList<java.util.function.Consumer<String>>();
    /** 同码去重窗口（ms）；0 = 关闭；&lt;0 抛 IAE（构造默认 {@value #DEFAULT_DUPLICATE_WINDOW_MS}）。 */
    private long duplicateMs = DEFAULT_DUPLICATE_WINDOW_MS;
    /** 提交/接受后清空并重聚焦（默认 true）。 */
    private boolean autoRefocus = true;
    /** 最近一次提交的码（连扫去重账本；null = 从未提交）。 */
    private String lastCode;
    /** 最近一次提交的时间戳（System.currentTimeMillis()）。 */
    private long lastMs;
    /** 空码脉冲动画（懒建一次复用；EDT 专用）。 */
    private Animator pulseAnim;
    /** 脉冲当前相位 ∈ [0,1]（边框 alpha 按 |sin| 三峰取值）。 */
    private float pulsePhase;
    /** 脉冲进行中（startPulse 同步置位、onComplete 复位——isPulseActive 断言口径）。 */
    private boolean pulseActive;

    /**
     * 构造扫码输入框（构造即装 ENTER 提交绑定，包装层 WHEN_ANCESTOR 常驻）。
     *
     * @param placeholder 占位提示文字（如"扫描批次条码"）
     */
    public AstScanField(String placeholder) {
        super(placeholder);
        // ENTER 提交：绑定挂包装层 WHEN_ANCESTOR_OF_FOCUSED_COMPONENT——内层 field 聚焦时
        // 按键沿祖先链解析到本绑定（真实扫码枪路径）。前提（A1 后口径）：内层 notify-field-accept
        // 仅在真有人听时启用并消费 Enter（AstInput 外层存活回车提交监听，或直挂内层字段的监听）；
        // 本类 addActionListener 恒抛 UOE、库内不直挂 → 默认恒禁用 → 不截停本绑定（经 getFocusTarget
        // 外部直挂字段监听属调用方显式接管，Swing 原语义；AstTableCore ③ 同式；selfCheck ⑨ 钉）
        getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "astscan-commit");
        getActionMap().put("astscan-commit", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { commit(); }
        });
        // a11y 最小语义（B4）：扫码框 key state = 占位语义——内层文本域 AccessibleName
        // = 占位提示（屏幕阅读器聚焦时播报"扫码输入"语义；值本身经 accessible text 读取）
        javax.accessibility.AccessibleContext ac = getFocusTarget().getAccessibleContext();
        if (ac != null) ac.setAccessibleName(AstMessages.getFmt("scanfield.accessible.name", placeholder)); // i18n 批 2 key 化（全角冒号在包值内）
    }

    // ==================== 公开 API ====================

    /**
     * 设置非空提交回调（EDT 上调用；收 trim 后的码）。传 null 仅清除回调，
     * 组件仍可用（提交照常清空 + 重聚焦，只是无业务动作）。
     *
     * @param l 回调（Consumer&lt;String&gt;），null 清除
     * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addScanListener} /
     *     {@link #removeScanListener}（本口 null=清除；新 API null 抛 IAE）。
     */
    @Deprecated
    public void setScanListener(Consumer<String> l) { this.scanListener = l; }

    /** A5：注册扫码提交监听（多播，注册序触发；仅非空且非去重的扫码提交回调——去重窗口/自动重聚焦语义不动）。null 抛 IAE。 */
    public void addScanListener(java.util.function.Consumer<String> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        scanListeners.add(l);
    }

    /** A5：注销扫码提交监听。null/未注册无操作。 */
    public void removeScanListener(java.util.function.Consumer<String> l) { scanListeners.remove(l); }

    /**
     * 设置同码去重窗口（毫秒）。同码且距上次提交 &lt; 窗口 → 抑制业务回调（仍清空 + 重聚焦）。
     *
     * @param ms 窗口毫秒数；0 = 关闭去重；&lt;0 抛 IllegalArgumentException（消息附值）
     */
    public void setDuplicateWindowMs(long ms) {
        if (ms < 0) throw new IllegalArgumentException("duplicateWindowMs must be >= 0: " + ms);
        this.duplicateMs = ms;
    }

    /**
     * 设置提交/接受后是否自动清空并重聚焦内层 field（默认 true）。
     *
     * @param b true = 自动重聚焦
     */
    public void setAutoRefocus(boolean b) { this.autoRefocus = b; }

    /** 空码脉冲是否进行中（selfCheck / 查询用；动画完成回调复位）。 */
    public boolean isPulseActive() { return pulseActive; }

    /**
     * 编程触发错误脉冲（W12-T1，2026-11-15）：公开转发 {@link #startPulse()}——
     * 外部校验器判定提交失败（如码不在白名单/工位拒绝）时的视觉反馈通道，
     * 与空码提交路径同款 danger 派生墨边框三峰脉冲（~450ms 后复位）。
     * 可观测口与空码路径一致：{@link #isPulseActive()} 同步置位、动画完成回调复位。
     */
    public void signalError() { startPulse(); }

    /** 清空输入文本（提交路径与测试共用）。 */
    public void clear() { setText(""); }

    /** A1 裁定：不支持——本通道与扫码提交争用同一个 Enter：注册即启用内层 notify-field-accept 并由其
     * 消费 Enter，包装层 WHEN_ANCESTOR 扫码提交被截停（{@link #addScanListener}、去重窗口、清空与
     * 重聚焦全部失效）；扫码场景一律用 addScanListener（Wave3 ③ 3.1：旧口 setScanListener 已弃用）。 */
    @Override public void addActionListener(java.awt.event.ActionListener l) {
        throw new UnsupportedOperationException("AstScanField: 扫码提交走 addScanListener（注册回车监听会截停扫码提交）");
    }

    @Override public void removeActionListener(java.awt.event.ActionListener l) {
        throw new UnsupportedOperationException("AstScanField: 扫码提交走 addScanListener");
    }

    // ==================== 提交与脉冲 ====================

    /** ENTER 提交（EDT）：trim → 空码脉冲 / 去重判定 → 回调 → 清空 → 重聚焦。 */
    private void commit() {
        String code = getText().trim();
        if (code.isEmpty()) { startPulse(); return; }   // 空码：仅脉冲反馈，不清空不触发
        long now = System.currentTimeMillis();
        boolean duplicate = duplicateMs > 0 && code.equals(lastCode)
                && now - lastMs < duplicateMs;          // 即时判定（Ruling-1；lastCode 为 null 时 equals 恒 false）
        if (!duplicate) {
            lastCode = code;
            lastMs = now;
            if (scanListener != null) scanListener.accept(code);   // commit 只在 EDT 触发 → 回调必在 EDT；legacy 槽先（原体）
            for (java.util.function.Consumer<String> l : scanListeners.snapshot()) l.accept(code);   // A5 多播（去重语义在通道外：一次扫码一次广播到全部监听）
        }
        // 接受语义（被去重的重复码同样成立——操作员视角扫码已"接受"，仅业务回调去重）
        clear();
        if (autoRefocus) getFocusTarget().requestFocusInWindow();
    }

    /** 空码脉冲：Animator 单实例 150ms×3 线性推进，边框 alpha 按 |sin| 三峰取值，完成后复位。 */
    private void startPulse() {
        if (pulseAnim == null) {
            pulseAnim = new Animator(PULSE_PEAK_MS * 3, Easing::linear, new Animator.Listener() {
                @Override public void update(float v) { pulsePhase = v; repaint(); }
            });
        }
        pulsePhase = 0f;
        pulseActive = true;   // 同步置位（Animator 全局禁用时 onComplete 亦同步复位，口径仍真实）
        pulseAnim.go(0f, 1f, new Runnable() {
            @Override public void run() { pulseActive = false; pulsePhase = 0f; repaint(); }
        });
    }

    /** 脉冲 danger 派生墨（非文本图形 ≥3:1）——AstInput.invalidInk 同式；主题跟随现取。 */
    private Color pulseInk() {
        return ElementTheme.ensureContrast(theme().getDanger(), theme().getFillBase(), 3.0f);
    }

    /** A1：焦点目标（内层文本域——AstInput 包装容器的实际输入宿主，扫码枪字符落进它）。 */
    public JComponent getFocusTarget() {
        for (Component c : getComponents()) if (c instanceof JTextComponent) return (JComponent) c;
        return this;
    }

    /** A1：把焦点拉回扫码框（弹窗/按钮操作后编程恢复；离屏无窗口时无操作）。 */
    public void refocus() { getFocusTarget().requestFocusInWindow(); }

    /** 页面装配即待扫：autoRefocus 时 addNotify 即请求内层 field 焦点。 */
    @Override
    public void addNotify() {
        super.addNotify();
        if (autoRefocus) getFocusTarget().requestFocusInWindow();
    }

    /** 空码脉冲绘制：super 先行，脉冲进行中叠加 2px danger 派生墨边框（|sin| 三峰 alpha）。 */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (!pulseActive) return;
        float alpha = Math.abs((float) Math.sin(3 * Math.PI * pulsePhase));   // 三峰（0→1/3→2/3→1 谷点）
        if (alpha <= 0.02f) return;
        Color ink = pulseInk();
        Graphics2D g2 = createGraphics(g);
        g2.setColor(new Color(ink.getRed(), ink.getGreen(), ink.getBlue(), Math.round(255 * alpha)));
        g2.setStroke(new BasicStroke(PULSE_STROKE_PX));
        int r = theme().getRadiusBase() * 2;   // 与 AstInput 边框圆角同口径
        // 内缩 1px：2px 描边整体落在组件界内（描边以路径为中心）
        g2.draw(new RoundRectangle2D.Float(1, 1, getWidth() - 3, getHeight() - 3, r, r));
        g2.dispose();
    }

    // ==================== 自检 ====================

    /**
     * 自检入口：验证 ENTER 绑定存在 + Action 直驱提交、非空提交（trim/清空/回调）、
     * 同码窗口去重、异码提交、窗口过期提交、空码脉冲（同步置位 + 有界轮询复位）、
     * IAE 与双主题脉冲对比度。
     * <p>键盘口径（P1-C③/P2-A Ruling 先例）：合成 ENTER 离屏可能被焦点管理器吞——
     * 以 WHEN_ANCESTOR InputMap 绑定存在锚定真实按键路径，行为断言走 Action 直驱。
     * 焦点口径（Ruling-2）：requestFocusInWindow 离屏不可断言——以重聚焦目标代码在位
     * （{@link #getFocusTarget()} 即内层文本域）+ 提交后清空断言承载。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        AstScanField sf = new AstScanField("扫描批次条码");

        // 默认值：去重窗口 500ms、autoRefocus 开启
        assert sf.duplicateMs == DEFAULT_DUPLICATE_WINDOW_MS
                : "默认去重窗口应为 " + DEFAULT_DUPLICATE_WINDOW_MS + ", got " + sf.duplicateMs;
        assert sf.autoRefocus : "autoRefocus 默认应为 true";

        // ---- ⑴ 绑定存在（WHEN_ANCESTOR InputMap 含 ENTER）+ Action 直驱 commit ----
        //   （合成 ENTER 离屏可能被焦点管理器吞——绑定存在锚定真实按键路径，行为走 Action 直驱）
        Object binding = sf.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                .get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
        assert binding != null : "WHEN_ANCESTOR 层 ENTER 绑定应存在";
        Action commitAction = sf.getActionMap().get(binding);
        assert commitAction != null : "astscan-commit Action 应存在";
        // 重聚焦目标代码在位：内层文本域（Ruling-2 离屏焦点不可断言，以此锚定真实焦点宿主）
        assert sf.getFocusTarget() instanceof JTextComponent
                : "重聚焦目标应为内层文本域, got " + sf.getFocusTarget();

        final java.util.List<String> codes = new java.util.ArrayList<String>();
        sf.setScanListener(new Consumer<String>() {
            @Override public void accept(String c) { codes.add(c); }
        });

        // ---- ⑵ 非空提交：listener 收 trim 值、框清空（计数断言） ----
        commitVia(sf, commitAction, "  L2024-001  ");
        assert codes.size() == 1 : "非空提交应触发一次回调, got " + codes.size();
        assert "L2024-001".equals(codes.get(0)) : "回调应收 trim 后码, got '" + codes.get(0) + "'";
        assert sf.getText().isEmpty() : "提交后应清空, got '" + sf.getText() + "'";

        // ---- ⑶ 同码 500ms 窗内二扫：listener 计数不变（即时判定，同步断言无轮询必要） ----
        commitVia(sf, commitAction, "L2024-001");
        assert codes.size() == 1 : "同码窗内二扫应被去重, got " + codes.size();
        assert sf.getText().isEmpty() : "去重提交仍应清空（操作员视角已接受）, got '" + sf.getText() + "'";

        // ---- ⑷ 异码提交：计数变 ----
        commitVia(sf, commitAction, "L2024-002");
        assert codes.size() == 2 : "异码提交应触发回调, got " + codes.size();
        assert "L2024-002".equals(codes.get(1)) : "异码回调应收新码, got '" + codes.get(1) + "'";

        // ---- ⑸ 窗口过后同码：短窗 60ms + 有界 sleep（&lt;600ms 上限）后同码提交计数变 ----
        sf.setDuplicateWindowMs(60);
        commitVia(sf, commitAction, "SAMECODE");
        assert codes.size() == 3 : "短窗首扫应触发回调, got " + codes.size();
        commitVia(sf, commitAction, "SAMECODE");
        assert codes.size() == 3 : "短窗内同码应被去重, got " + codes.size();
        sleep(120);
        commitVia(sf, commitAction, "SAMECODE");
        assert codes.size() == 4 : "窗口过后同码应触发回调, got " + codes.size();
        sf.setDuplicateWindowMs(DEFAULT_DUPLICATE_WINDOW_MS);   // 还原默认窗

        // ---- ⑹ 空码提交：无 listener 触发 + isPulseActive 同步置位 + 有界轮询后复位 ----
        commitVia(sf, commitAction, "   ");
        assert codes.size() == 4 : "空码提交不应触发回调, got " + codes.size();
        assert sf.isPulseActive() : "空码提交应同步置位脉冲";
        sleep(30);
        assert sf.isPulseActive() : "脉冲应持续 ~450ms（30ms 时仍在进行）";
        long deadline = System.currentTimeMillis() + 600;       // 有界轮询（动画 450ms + 时钟余量）
        while (sf.isPulseActive() && System.currentTimeMillis() < deadline) sleep(40);
        assert !sf.isPulseActive() : "脉冲应在 ~450ms 后复位（600ms 有界轮询超时）";
        assert "   ".equals(sf.getText()) : "空码提交不应清空文本, got '" + sf.getText() + "'";

        // ---- ⑹b W12-T1：signalError()——公开转发 startPulse（isPulseActive 同步置位 + 有界轮询复位）----
        AstScanField sfT1 = new AstScanField("T1 signalError");
        assert !sfT1.isPulseActive() : "W12-T1 前置：初始不应有脉冲";
        sfT1.signalError();
        assert sfT1.isPulseActive() : "W12-T1 signalError 应同步置位脉冲（转发 startPulse）";
        long t1Deadline = System.currentTimeMillis() + 600;
        while (sfT1.isPulseActive() && System.currentTimeMillis() < t1Deadline) sleep(40);
        assert !sfT1.isPulseActive() : "W12-T1 signalError 脉冲应在 ~450ms 后复位";

        // ---- ⑺ IAE：setDuplicateWindowMs(-1) 附值；setScanListener(null) 合法（清除后提交无触发） ----
        boolean threw = false;
        try { sf.setDuplicateWindowMs(-1); } catch (IllegalArgumentException e) {
            threw = String.valueOf(e.getMessage()).contains("-1");
        }
        assert threw : "负窗口应抛 IAE 且消息附值 -1";
        sf.setScanListener(null);
        commitVia(sf, commitAction, "L2024-009");
        assert codes.size() == 4 : "listener 清除后提交不应触发, got " + codes.size();
        assert sf.getText().isEmpty() : "listener 清除后提交仍应清空";

        // ---- ⑻ 对比度：脉冲 danger 派生墨 vs fillBlank / fillBase ≥3:1 双主题 ----
        String saved = sf.theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                sf.assertContrast(sf.pulseInk(), sf.theme().getFillBlank(),
                        tn + " 扫码框脉冲墨 on fillBlank", 3.0f);
                sf.assertContrast(sf.pulseInk(), sf.theme().getFillBase(),
                        tn + " 扫码框脉冲墨 on fillBase", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(saved);
        }
        assert saved.equals(sf.theme().getName()) : "脉冲对比度矩阵后主题现场应恢复";

        // ---- A1：getFocusTarget 公开 + refocus + addActionListener 拒绝 ----
        AstScanField sfA1 = new AstScanField("A1 扫码");
        assert sfA1.getFocusTarget() instanceof JTextComponent : "getFocusTarget 应返回内层文本域";
        sfA1.refocus();   // 离屏无窗口：无操作即可，不抛即过（Ruling-2 口径）
        boolean uoe1 = false, uoe2 = false;
        try { sfA1.addActionListener(new java.awt.event.ActionListener() { public void actionPerformed(java.awt.event.ActionEvent e) { } }); }
        catch (UnsupportedOperationException ex) { uoe1 = true; }
        try { sfA1.removeActionListener(null); }
        catch (UnsupportedOperationException ex) { uoe2 = true; }
        assert uoe1 : "ScanField.addActionListener 应抛 UOE（扫码场景用 addScanListener）";
        assert uoe2 : "ScanField.removeActionListener 应抛 UOE";

        // ---- ⑨ 真实按键回归钉（A1 修复轮）：可见窗 ENTER 投递内层文本域 → 扫码提交恰一次 + 清空 ----
        //   ⑴-⑺ 走 Action 直驱，锚不住「内层 field 吞 Enter」类缺陷（WHEN_ANCESTOR 绑定被截停时
        //   直驱照绿）——本钉走真实按键路径：焦点在内层文本域，KEY_PRESSED ENTER 投递焦点宿主。
        final AstScanField sfKey = new AstScanField("真实按键");
        final java.util.List<String> keyCodes = new java.util.ArrayList<String>();
        sfKey.setScanListener(new Consumer<String>() {
            @Override public void accept(String c) { keyCodes.add(c); }
        });
        final javax.swing.JFrame[] keyF = {null};
        try {
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    javax.swing.JFrame f = new javax.swing.JFrame("A1 scan key");
                    f.setSize(360, 120); f.setLayout(new java.awt.FlowLayout());
                    f.add(sfKey); f.setVisible(true); keyF[0] = f;
                    sfKey.refocus();
                }});
            } catch (Throwable t) { throw new RuntimeException(t); }
            org.swelement.framework.util.AwaitUtil.edtAwait(() -> sfKey.getFocusTarget().isFocusOwner(), 3000,
                    "⑨ 前置：内层文本域获焦");
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() { sfKey.setText("  LOT-KEY-01 "); }});
            } catch (Throwable t) { throw new RuntimeException(t); }
            java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(new KeyEvent(
                    sfKey.getFocusTarget(), KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, KeyEvent.VK_ENTER, '\n'));
            org.swelement.framework.util.AwaitUtil.edtAwait(() -> keyCodes.size() == 1, 3000,
                    "⑨ 真实 ENTER 应经 WHEN_ANCESTOR 绑定提交（内层 field 不得吞 Enter）");
            sleep(250);
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { }}); }   // 可见性屏障
            catch (Throwable t) { throw new RuntimeException(t); }
            assert keyCodes.size() == 1 && "LOT-KEY-01".equals(keyCodes.get(0))
                    : "⑨ 真实 ENTER 应恰提交一次 trim 后码, got " + keyCodes;
            assert sfKey.getText().isEmpty() : "⑨ 真实 ENTER 提交后应清空, got '" + sfKey.getText() + "'";
        } finally {
            // 任一断言失败也要 dispose（可见窗体会挂住 EDT 非守护线程）
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { if (keyF[0] != null) keyF[0].dispose(); }}); }
            catch (Throwable ignore) {}
        }

        // ---- A5：监听器多播（scanListener；样板同 AstInputNumber/AstCascader）----
        // 触发走用户路径：扫码提交（既有 commitVia Action 直驱范式）；
        // 去重窗口/自动重聚焦语义不动——一次扫码一次广播到全部监听（去重语义在通道外，不因多播重放）
        {
            AstScanField a5sf = new AstScanField("A5 扫码");
            final java.util.List<String> a5sfOrder = new java.util.ArrayList<String>();
            Consumer<String> a5sfL1 = c -> a5sfOrder.add("一:" + c);
            Consumer<String> a5sfL2 = c -> a5sfOrder.add("二:" + c);
            a5sf.addScanListener(a5sfL1);
            a5sf.addScanListener(a5sfL2);
            Object a5Binding = a5sf.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                    .get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
            Action a5Commit = a5sf.getActionMap().get(a5Binding);
            assert a5Commit != null : "A5 前提：astscan-commit Action 应存在";
            // ① 双监听按注册序都触发（一次扫码 → 注册序广播到全部）
            commitVia(a5sf, a5Commit, "A5-001");
            assert a5sfOrder.equals(java.util.Arrays.asList("一:A5-001", "二:A5-001"))
                    : "① 双监听注册序触发: " + a5sfOrder;
            assert a5sf.getText().isEmpty() : "① 提交后应清空";
            // 去重专项（T3）：双监听下同码窗内二扫——去重语义在通道外，不因多播重放：
            // 二扫对全部监听静默（一次扫码一次广播），但仍清空（操作员视角已接受）
            commitVia(a5sf, a5Commit, "A5-001");
            assert a5sfOrder.size() == 2 : "去重：窗内同码二扫不得重放广播到任何监听, got " + a5sfOrder;
            assert a5sf.getText().isEmpty() : "去重提交仍应清空";
            // ③ remove 幂等：二次 remove/remove(null)/remove(未注册) 无异常无效果
            a5sfOrder.clear();
            a5sf.removeScanListener(a5sfL1);
            a5sf.removeScanListener(a5sfL1);
            a5sf.removeScanListener(null);
            a5sf.removeScanListener(c -> {});
            commitVia(a5sf, a5Commit, "A5-002");
            assert a5sfOrder.equals(java.util.Arrays.asList("二:A5-002"))
                    : "③ remove 幂等后仅 l2: " + a5sfOrder;
            // ④ add(null) IAE
            boolean a5Threw = false;
            try { a5sf.addScanListener(null); } catch (IllegalArgumentException e) { a5Threw = true; }
            assert a5Threw : "④ addScanListener(null) 应抛 IAE";
            // ⑤ 旧 setter 回归：legacy 槽先/多播后 + null 行为原样（null=清除不抛，本口独有语义）
            a5sf.setScanListener(new Consumer<String>() {
                /** 收听。 */
                public void accept(String c) { a5sfOrder.add("旧:" + c); }
            });
            a5sfOrder.clear();
            commitVia(a5sf, a5Commit, "A5-003");
            assert a5sfOrder.equals(java.util.Arrays.asList("旧:A5-003", "二:A5-003"))
                    : "⑤ legacy 先/多播后: " + a5sfOrder;
            // 去重（legacy+多播同窗）：同码二扫 legacy 与多播一并静默
            a5sfOrder.clear();
            commitVia(a5sf, a5Commit, "A5-003");
            assert a5sfOrder.isEmpty() : "去重：同码二扫 legacy/多播一并静默, got " + a5sfOrder;
            // null 清除原样：清 legacy 后仅多播 l2（组件仍可用，提交照常清空）
            a5sf.setScanListener(null);
            commitVia(a5sf, a5Commit, "A5-004");
            assert a5sfOrder.equals(java.util.Arrays.asList("二:A5-004"))
                    : "⑤ 旧 setter null=清除原样（legacy 静默、多播照常）: " + a5sfOrder;
            assert a5sf.getText().isEmpty() : "listener 清除后提交仍应清空";
        }

        System.out.println("AstScanField self-check OK");
    }

    /** Action 直驱提交（P1-C③ 口径）：等价真实 ENTER 在内层 field 聚焦时的绑定路径（EDT 执行）。 */
    private static void commitVia(final AstScanField f, final Action a, final String text) {
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                f.setText(text);
                a.actionPerformed(new ActionEvent(f, ActionEvent.ACTION_PERFORMED, "astscan-commit"));
            }});
        } catch (Throwable t) { throw new RuntimeException(t); }
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
    }
}
