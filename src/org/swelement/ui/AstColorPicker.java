package org.swelement.ui;

import org.swelement.core.AnimatedPopup;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.util.AstMessages;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * ColorPicker 颜色选择器（W4-3/F5 · 2026-10-26）——Element 表单族最后一块拼图。
 * 点击触发框弹出「SV 色域 + hue 色相条 + hex 输入 + 预设色板」面板；拖动实时联动，
 * 表单契约返回 {@code #RRGGBB}。
 *
 * <pre>
 * AstColorPicker cp = new AstColorPicker();
 * cp.setColor(new Color(0x40, 0x9E, 0xFF));
 * cp.addColorListener(c -> preview.setBackground(c));
 * form.add(cp);
 * </pre>
 *
 * <p>设计：</p>
 * <ul>
 *   <li>弹层机制复刻 {@link AstPopconfirm} 范式（AnimatedPopup 阴影/动画/外部点击关闭白得）。</li>
 *   <li>SV 面板：两段渐变（横向 hue→white 混白、纵向 transparent→black）+ 拖柄圆环；
 *       hue 条：七色渐变 + 拖柄竖线。HSB↔RGB 经 JDK {@code Color.RGBtoHSB/HSBtoRGB}。</li>
 *   <li>预设色板：Element 默认 10 色 + 业务可 {@link #setPresets(Color...)} 覆写。</li>
 *   <li>表单契约：{@code getFormValue} 返回 {@code #RRGGBB}（null 色返回空串）；
 *       {@code setFormValue} 兼容 {@code #RRGGBB} 与 {@code RRGGBB}。</li>
 * </ul>
 */
public class AstColorPicker extends AstAbstractComponent implements FormValueProvider, FormInvalidMarker {
    /** 触发框尺寸档位常量。 */
    public static final int SIZE_LARGE = 0, SIZE_DEFAULT = 1, SIZE_SMALL = 2;

    /** 当前色（null = 未选）。 */
    private Color color;
    /** hue（0..1）。 */
    private float hue;
    /** 饱和度（0..1）。 */
    private float sat;
    /** 亮度（0..1）。 */
    private float bri;
    /** 档位。 */
    private int tier = SIZE_DEFAULT;
    /** 预设色板。 */
    private Color[] presets = defaultPresets();
    /** SV 面板缓存（S1 性能：仅 hue 变化时重建）。 */
    private transient java.awt.image.BufferedImage svCache;
    /** 缓存对应的 hue（变化时重建缓存）。 */
    private float svCacheHue = -1;
    /** 颜色变更回调。 */
    private java.util.function.Consumer<Color> colorListener;
    /** 弹层。 */
    private final AnimatedPopup popup = new AnimatedPopup();
    /** 弹层是否已懒注册。 */
    private boolean popupRegistered;
    /** 打开态。 */
    private boolean open;

    /** SV 面板。 */
    private final SVPanel svPanel = new SVPanel();
    /** hue 条。 */
    private final HueStrip hueStrip = new HueStrip();
    /** hex 输入。 */
    private final JTextField hexField = new JTextField();
    /** 触发框（A2：由构造器匿名实例提升为字段——setEnabled 级联与探针需要稳定引用）。 */
    private final TriggerBox triggerBox;

    /**
     * 创建颜色选择器（初始未选色）。
     */
    public AstColorPicker() {
        this(null);
    }

    /**
     * 创建颜色选择器（初始色）。
     *
     * @param initial 初始色（null = 未选）
     */
    public AstColorPicker(Color initial) {
        setColorInternal(initial, false);
        popup.setDismissListener(new Runnable() {
            /** 外部/Esc 关闭。 */
            public void run() { open = false; }
        });
        setLayout(new BorderLayout());
        this.triggerBox = new TriggerBox();
        add(triggerBox, BorderLayout.CENTER);
    }

    // ==================== 属性 API ====================

    /**
     * 设置当前色（联动 HSB、回调、回显）。
     *
     * @param c 颜色（null = 清为未选）
     */
    public void setColor(Color c) { setColorInternal(c, true); }

    /** 内部 setColor（fromUser = 区分程序/用户路径——回调均触发）。 */
    private void setColorInternal(Color c, boolean fromUser) {
        this.color = c;
        if (c != null) {
            float[] hsb = Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null);
            this.hue = hsb[0]; this.sat = hsb[1]; this.bri = hsb[2];
        }
        if (fromUser && colorListener != null) colorListener.accept(c);
        repaint();
    }

    /**
     * 获取当前色。
     *
     * @return 颜色（未选返回 null）
     */
    public Color getColor() { return color; }

    /**
     * 注册颜色变更回调（null 清除）。
     *
     * @param l 回调
     */
    public void setColorListener(java.util.function.Consumer<Color> l) { this.colorListener = l; }

    /**
     * 覆写预设色板。
     *
     * @param colors 色板（null 恢复默认；元素 null IAE）
     */
    public void setPresets(Color... colors) {
        if (colors == null) { presets = defaultPresets(); return; }
        for (Color c : colors) if (c == null) throw new IllegalArgumentException("preset color must not be null");
        presets = colors.clone();
    }

    /**
     * 设置触发框尺寸档位。
     *
     * @param t 档位
     * @throws IllegalArgumentException 越界
     */
    public void setSize(int t) {
        if (t < SIZE_LARGE || t > SIZE_SMALL) throw new IllegalArgumentException("invalid size tier: " + t);
        tier = t;
        revalidate();
        repaint();
    }

    /**
     * 设置尺寸档位（枚举）。
     *
     * @param t 档位
     * @throws NullPointerException t 为 null
     */
    public void setSize(SizeTier t) {
        java.util.Objects.requireNonNull(t, "tier must not be null");
        setSize(t.ordinal());
    }

    /** 触发框高。 */
    private int tierHeight() { return theme().getControlHeight(SizeTier.of(tier)); }

    /** 默认预设（Element 十色）。 */
    private static Color[] defaultPresets() {
        return new Color[]{
                new Color(0x40, 0x9E, 0xFF), new Color(0x67, 0xC2, 0x3A), new Color(0xE6, 0xA2, 0x3C),
                new Color(0xF5, 0x6C, 0x6C), new Color(0x90, 0x93, 0x99), new Color(0xB3, 0x7E, 0xEB),
                new Color(0x20, 0x20, 0x20), new Color(0x7F, 0x7F, 0x7F), new Color(0xC0, 0xC4, 0xCC),
                new Color(0xFF, 0xFF, 0xFF)};
    }

    // ==================== 开合 ====================

    /**
     * 显示颜色面板（EDT）。
     */
    public void showColorPicker() {
        if (!isEnabled()) return;   // A2：禁用门——禁用下弹层不可开
        if (open) return;
        if (!popupRegistered) {
            AnimatedPopup.registerGlobal(popup, AnimatedPopup.PopupLayer.POPUP);
            popupRegistered = true;
        }
        open = true;
        Container cc = popup.getContent();
        cc.removeAll();
        cc.setLayout(new BorderLayout());
        cc.add(buildPickerPanel(), BorderLayout.CENTER);
        popup.show(this, AnimatedPopup.Direction.BELOW);
    }

    /** 隐藏（EDT）。 */
    public void hideColorPicker() {
        if (!open) return;
        open = false;
        popup.hideWithAnimation(null);
    }

    /**
     * 面板是否打开。
     *
     * @return true 表示打开
     */
    public boolean isOpen() { return open; }

    // ==================== A2：禁用生效 ====================

    /** A2：禁用级联触发框；禁用瞬间开着的弹层立即收起。值设置不受禁用影响（表单只读回填场景）。 */
    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        triggerBox.setEnabled(enabled);
        if (!enabled && open) hideColorPicker();
    }

    /** 组装面板（SV + hue + hex + 预设）。 */
    private JComponent buildPickerPanel() {
        JPanel panel = new JPanel(null);
        panel.setOpaque(false);
        int w = 220, sm = theme().getSpaceSm(), md = theme().getSpaceMd();
        int svH = 150, hueH = 14, hexH = tierHeight(), presetH = 28;
        int totalH = sm + svH + sm + hueH + sm + hexH + sm + presetH + sm;
        svPanel.setBounds(sm, sm, w - 2 * sm, svH);
        hueStrip.setBounds(sm, sm + svH + sm, w - 2 * sm, hueH);
        hexField.setBounds(sm, sm + svH + sm + hueH + sm, w - 2 * sm, hexH);
        hexField.setFont(theme().getFontBase());
        hexField.setText(color == null ? "" : hex(color));
        hexField.addActionListener(new AbstractAction() {
            /** 回车提交 hex。 */
            public void actionPerformed(java.awt.event.ActionEvent e) { applyHex(); }
        });
        // 预设行
        JPanel presetRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        presetRow.setOpaque(false);
        presetRow.setBounds(sm, sm + svH + sm + hueH + sm + hexH + sm, w - 2 * sm, presetH);
        for (final Color pc : presets) {
            JPanel sw = new JPanel();
            sw.setPreferredSize(new Dimension(14, 14));
            sw.setBackground(pc);
            sw.setBorder(BorderFactory.createLineBorder(theme().getBorderBase()));
            sw.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            sw.addMouseListener(new MouseAdapter() {
                /** 点选预设。 */
                @Override public void mousePressed(MouseEvent e) {
                    setColorInternal(pc, true);
                    hexField.setText(hex(pc));
                }
            });
            presetRow.add(sw);
        }
        panel.setPreferredSize(new Dimension(w, totalH));
        panel.add(svPanel); panel.add(hueStrip); panel.add(hexField); panel.add(presetRow);
        return panel;
    }

    /** hex 提交（非法输入静默恢复）。 */
    private void applyHex() {
        String t = hexField.getText().trim();
        Color parsed = parseHex(t);
        if (parsed != null) setColorInternal(parsed, true);
        hexField.setText(color == null ? "" : hex(color));
    }

    /** SV 面板拖动 → 更新 sat/bri。 */
    private void onSVDrag(int x, int y) {
        int w = svPanel.getWidth(), h = svPanel.getHeight();
        sat = clamp01(1f - x / (float) w);
        bri = clamp01(1f - y / (float) h);
        Color c = Color.getHSBColor(hue, sat, bri);
        this.color = c;
        hexField.setText(hex(c));
        if (colorListener != null) colorListener.accept(c);
        svPanel.repaint();
    }

    /** hue 条拖动 → 更新 hue。 */
    private void onHueDrag(int x) {
        int w = hueStrip.getWidth();
        hue = clamp01(x / (float) w);
        Color c = Color.getHSBColor(hue, sat, bri);
        this.color = c;
        hexField.setText(hex(c));
        if (colorListener != null) colorListener.accept(c);
        hueStrip.repaint(); svPanel.repaint();
    }

    private static float clamp01(float f) { return Math.max(0f, Math.min(1f, f)); }

    /** Color → #RRGGBB。 */
    /** Color → #RRGGBB（公共工具方法）。 */
    public static String hex(Color c) { return String.format("#%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue()); }

    /** #RRGGBB / RRGGBB → Color（非法 null）。 */
    /** #RRGGBB / RRGGBB → Color（公共工具方法；非法 null）。 */
    public static Color parseHex(String s) {
        if (s == null) return null;
        String t = s.startsWith("#") ? s.substring(1) : s;
        if (t.length() != 6) return null;
        try {
            return new Color(Integer.parseInt(t, 16));
        } catch (NumberFormatException e) { return null; }
    }

    // ==================== 表单契约 ====================

    /** @return #RRGGBB 或空串 */
    @Override
    public String getFormValue() { return color == null ? "" : hex(color); }

    /** @param v #RRGGBB / RRGGBB / 空（清未选） */
    @Override
    public void setFormValue(String v) {
        if (v == null || v.trim().isEmpty()) { setColorInternal(null, false); return; }
        Color c = parseHex(v.trim());
        if (c != null) setColorInternal(c, false);
    }

    /** 表单无效标记（FormInvalidMarker）。 */
    private boolean invalid;
    @Override public void setInvalid(boolean b) { this.invalid = b; repaint(); }

    // ==================== 内部件 ====================

    /** 触发框：色块 + hex 文字 + 箭头。 */
    private final class TriggerBox extends JComponent {
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int h = getHeight(), w = getWidth();
            // 框底 + 边框（AstInput 同语言）
            g2.setColor(theme().getFillBlank());
            g2.fill(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1, h - 1, theme().getRadiusBase(), theme().getRadiusBase()));
            g2.setColor(theme().getBorderBase());
            g2.setStroke(new BasicStroke(1f));
            g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1, h - 1, theme().getRadiusBase(), theme().getRadiusBase()));
            // 色块（未选画斜杠占位）
            int sw = 16, sh = Math.min(h - 12, 16);
            int sx = 8, sy = (h - sh) / 2;
            if (color != null) {
                g2.setColor(color);
                g2.fillRect(sx, sy, sw, sh);
            } else {
                g2.setColor(theme().getFillBase());
                g2.fillRect(sx, sy, sw, sh);
            }
            g2.setColor(theme().getBorderBase());
            g2.drawRect(sx, sy, sw, sh);
            // 文字
            g2.setColor(theme().getTextPrimary());
            g2.setFont(theme().getFontBase());
            FontMetrics fm = g2.getFontMetrics();
            String text = color == null ? AstMessages.get("colorpicker.placeholder") : hex(color);
            g2.drawString(text, sx + sw + 8, (h - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }

        @Override public Dimension getPreferredSize() { return new Dimension(120, tierHeight()); }

        /** 点击开面板。 */
        {
            addMouseListener(new MouseAdapter() {
                /** 点开。 */
                // A2：门查外层（原查内层自身 enabled——外层禁用未级联时此门放行，弹层照样可开）
                @Override public void mousePressed(MouseEvent e) { if (AstColorPicker.this.isEnabled()) showColorPicker(); }
            });
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }
    }

    /** SV 色域面板（两段渐变 + 拖柄环）。 */
    private final class SVPanel extends JComponent {
        {
            MouseAdapter ma = new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) { onSVDrag(e.getX(), e.getY()); }
                @Override public void mouseDragged(MouseEvent e) { onSVDrag(e.getX(), e.getY()); }
            };
            addMouseListener(ma);
            addMouseMotionListener(ma);
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            int w = getWidth(), h = getHeight();
            // 底 = 纯 hue
            Color hueColor = Color.getHSBColor(hue, 1f, 1f);
            // 横向：hue → white
            // 纵向：transparent → black
            // S1 性能修复：缓存为 BufferedImage（仅 hue 变化时重建），paintComponent 只 drawImage
            if (svCache == null || svCacheHue != hue) {
                svCache = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB);
                Graphics2D cg = svCache.createGraphics();
                for (int x = 0; x < w; x++) {
                    float t = x / (float) w;
                    Color c1 = lerpColor(hueColor, Color.WHITE, t);
                    for (int y = 0; y < h; y++) {
                        float ty = y / (float) h;
                        cg.setColor(lerpColor(c1, Color.BLACK, ty));
                        cg.fillRect(x, y, 1, 1);
                    }
                }
                cg.dispose();
                svCacheHue = hue;
            }
            g2.drawImage(svCache, 0, 0, null);
            // 拖柄环（sat 反转映射：面板左侧=sat 1，所以 cx = (1-sat)*w 使环跟随鼠标位置）
            int cx = (int) ((1f - sat) * w), cy = (int) ((1 - bri) * h);
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(2f));
            g2.drawOval(cx - 6, cy - 6, 12, 12);
            g2.setColor(Color.BLACK);
            g2.setStroke(new BasicStroke(1f));
            g2.drawOval(cx - 6, cy - 6, 12, 12);
            g2.dispose();
        }
    }

    /** hue 色相条（彩虹渐变 + 拖柄线）。 */
    private final class HueStrip extends JComponent {
        {
            MouseAdapter ma = new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) { onHueDrag(e.getX()); }
                @Override public void mouseDragged(MouseEvent e) { onHueDrag(e.getX()); }
            };
            addMouseListener(ma);
            addMouseMotionListener(ma);
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            int w = getWidth(), h = getHeight();
            for (int x = 0; x < w; x++) {
                g2.setColor(Color.getHSBColor(x / (float) w, 1f, 1f));
                g2.fillRect(x, 0, 1, h);
            }
            // 拖柄
            int cx = (int) (hue * w);
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(2f));
            g2.drawLine(cx, 0, cx, h);
            g2.setColor(Color.BLACK);
            g2.setStroke(new BasicStroke(1f));
            g2.drawLine(cx, 0, cx, h);
            g2.dispose();
        }
    }

    /** lerp 辅助。 */
    static Color lerpColor(Color a, Color b, float t) {
        return new Color(
                (int) (a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    // ==================== 自检 ====================

    /**
     * 断言自检：hex 往返 / setColor-getColor / HSB 联动（SV 拖动等效值）/
     * parseHex 兼容（#/无#）/ formValue 契约 / setPresets IAE / setSize IAE / EDT 弹层开合。
     */
    @Override
    protected void selfCheck() {
        boolean threw = false;
        AstColorPicker cp0 = new AstColorPicker();
        try { cp0.setSize(9); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setSize 越界 IAE"; threw = false;
        try { cp0.setPresets(new Color(0xFF0000), null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "setPresets null 元素 IAE";
        // hex 往返
        Color target = new Color(0x40, 0x9E, 0xFF);
        cp0.setColor(target);
        assert target.equals(cp0.getColor()) : "setColor-getColor 往返";
        assert "#409EFF".equals(hex(target)) : "hex 格式";
        assert target.equals(parseHex("#409EFF")) && target.equals(parseHex("409EFF")) : "parseHex 兼容";
        assert "#409EFF".equals(cp0.getFormValue()) : "formValue 契约";
        cp0.setFormValue("#67C23A");
        assert new Color(0x67, 0xC2, 0x3A).equals(cp0.getColor()) : "setFormValue 无# 兼容";
        cp0.setFormValue("");
        assert cp0.getColor() == null && cp0.getFormValue().isEmpty() : "空 formValue 清为未选";
        // HSB 联动（等效 SV 拖到纯 hue 角）
        cp0.setColor(Color.RED);
        assert cp0.hue < 0.01f && cp0.sat > 0.99f && cp0.bri > 0.99f : "RED ≈ hue=0 sat=1 bri=1";

        final AstColorPicker cp = new AstColorPicker(new Color(0x1E, 0x6F, 0xFF));
        final Color[] picked = new Color[1];
        cp.setColorListener(c -> picked[0] = c);
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("ColorPicker SC"); jf.setSize(600, 500); jf.setVisible(true);
                    try {
                        JPanel p = (JPanel) jf.getContentPane(); p.setLayout(new FlowLayout()); p.add(cp); jf.validate();
                        cp.showColorPicker();
                        assert cp.isOpen() : "showColorPicker 应打开";
                        // SV 拖到右下角 = sat=1 bri≈0 → 近黑
                        cp.onSVDrag(cp.svPanel.getWidth() - 1, cp.svPanel.getHeight() - 1);
                        assert picked[0] != null && picked[0].getRed() < 10 && picked[0].getBlue() < 10
                                : "SV 右下角应近黑, got " + hex(picked[0]);
                        // SV 拖到右上角 = sat=1 bri=1 → 纯 hue 色；hue 到最右 ≈ 红
                        cp.onSVDrag(cp.svPanel.getWidth() - 1, 0);
                        cp.onHueDrag(cp.hueStrip.getWidth() - 1);
                        assert picked[0].getRed() > 200 : "hue 最右应近红, got " + hex(picked[0]);
                        // hex 提交
                        cp.hexField.setText("#00FF00");
                        cp.applyHex();
                        assert new Color(0x00, 0xFF, 0x00).equals(cp.getColor()) : "hex 提交";
                        cp.hideColorPicker();
                        assert !cp.isOpen() : "hide 后关";
                        // 模态宿主（2026-11-04 反馈钉：dialog 内颜色面板被遮挡根因）：
                        // AstDialog 卡（GlassPane 模态）内展开面板 → 弹层须挂 glass pane
                        //（挂 layered pane 会被 glass pane 整体压制）
                        AstDialog.show(jf, "picker-in-dialog", cp, new AstDialog.ResultCallback() {
                            public void onResult(int result) { }
                        });
                        cp.showColorPicker();
                        assert cp.isOpen() : "dialog 内应可展开面板";
                        assert cp.popup.getParent() instanceof org.swelement.core.GlassPane
                                : "dialog 内面板应挂模态 glass pane（否则被遮挡）, got " + cp.popup.getParent();
                        cp.hideColorPicker();
                    } finally { jf.dispose(); }
                } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ===== A2：禁用四路（setEnabled 真正生效）=====
        // ①程序开合被拦（ColorPicker 无 toggle，show 单入口）②值设置照常（表单只读回填场景）
        AstColorPicker cpA2 = new AstColorPicker();
        cpA2.setEnabled(false);
        cpA2.showColorPicker();
        assert !cpA2.isOpen() : "禁用下 showColorPicker 不应打开";
        cpA2.setColor(null);
        assert cpA2.getColor() == null : "禁用下 setColor 应照常";
        cpA2.setEnabled(true);

        // ③开着弹层时禁用→自动收起 ④触发框点击被拦（EDT 可见窗，复用本文件弹层用例范式；
        // 触发框 = 内层 TriggerBox，mousePressed→门→showColorPicker 路径）
        final AstColorPicker cpA2e = new AstColorPicker(new Color(0x1E, 0x6F, 0xFF));
        final Throwable[] a2Err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("ColorPicker A2 SC"); jf.setSize(600, 500); jf.setVisible(true);
                    try {
                        JPanel p = (JPanel) jf.getContentPane(); p.setLayout(new FlowLayout()); p.add(cpA2e); jf.validate();
                        cpA2e.showColorPicker();
                        assert cpA2e.isOpen() : "前提：弹层开着";
                        cpA2e.setEnabled(false);
                        assert !cpA2e.isOpen() : "禁用应立即收起开着的弹层";
                        assert !cpA2e.triggerBox.isEnabled() : "禁用应级联触发框（Swing setEnabled 不传染子组件）";
                        cpA2e.triggerBox.dispatchEvent(new MouseEvent(cpA2e.triggerBox, MouseEvent.MOUSE_PRESSED,
                                System.currentTimeMillis(), 0, 10, 10, 1, false, MouseEvent.BUTTON1));
                        assert !cpA2e.isOpen() : "禁用下触发框 MOUSE_PRESSED 不应打开弹层";
                        // 对照：恢复启用后同路径点击应可正常打开（防过度拦截）
                        cpA2e.setEnabled(true);
                        cpA2e.triggerBox.dispatchEvent(new MouseEvent(cpA2e.triggerBox, MouseEvent.MOUSE_PRESSED,
                                System.currentTimeMillis(), 0, 10, 10, 1, false, MouseEvent.BUTTON1));
                        assert cpA2e.isOpen() : "恢复启用后 MOUSE_PRESSED 应可正常打开";
                        cpA2e.hideColorPicker();
                        assert !cpA2e.isOpen();
                    } finally { jf.dispose(); }
                } catch (Throwable t) { a2Err[0] = t; }
            }});
        } catch (Throwable t) { a2Err[0] = t; }
        if (a2Err[0] != null) throw new RuntimeException(a2Err[0]);

        System.out.println("AstColorPicker self-check OK");
    }

    /**
     * 自检入口。
     */
    public static void main(String[] args) {
        new AstColorPicker().selfCheck();
    }
}
