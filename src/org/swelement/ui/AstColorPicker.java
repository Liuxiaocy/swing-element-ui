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
    /** A5：颜色变更多播监听（强引用，开发规范 §8.1）。 */
    private final org.swelement.core.ListenerList<java.util.function.Consumer<Color>> colorListeners =
            new org.swelement.core.ListenerList<java.util.function.Consumer<Color>>();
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
        // 批次三 · 3a：内嵌原生输入件构造期设名（名称 = 占位提示，AstInput 同口径）
        hexField.getAccessibleContext().setAccessibleName(AstMessages.get("colorpicker.placeholder"));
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
        if (fromUser) {
            if (colorListener != null) colorListener.accept(c);                                          // legacy 槽先（原体）
            for (java.util.function.Consumer<Color> l : colorListeners.snapshot()) l.accept(c);   // A5 多播
        }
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
     * @deprecated A5 单槽遗留口——二次注册覆盖、无法多播。改用 {@link #addColorListener} /
     *     {@link #removeColorListener}（null 清除语义由 remove 承接）。
     */
    @Deprecated
    public void setColorListener(java.util.function.Consumer<Color> l) { this.colorListener = l; }

    /** A5：注册颜色变更监听（多播，注册序触发）。null 抛 IAE。 */
    public void addColorListener(java.util.function.Consumer<Color> l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        colorListeners.add(l);
    }

    /** A5：注销颜色变更监听。null/未注册无操作。 */
    public void removeColorListener(java.util.function.Consumer<Color> l) { colorListeners.remove(l); }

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

    /** A2：禁用级联触发框；禁用瞬间开着的弹层立即收起。值设置不受禁用影响（表单只读回填场景）。
     *  禁用视觉：触发框 fillBase 底 / borderLight 边框 / textRegular 文字（色块保留内容色），光标去手型。 */
    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        triggerBox.setEnabled(enabled);
        // 禁用态去手型（无交互可期，手型误导）；启用恢复手型
        triggerBox.setCursor(Cursor.getPredefinedCursor(enabled ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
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
            sw.setBorder(BorderFactory.createLineBorder(theme().getControlBorder()));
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
        if (colorListener != null) colorListener.accept(c);                                   // legacy 槽先（原体）
        for (java.util.function.Consumer<Color> l : colorListeners.snapshot()) l.accept(c);   // A5 多播
        svPanel.repaint();
    }

    /** hue 条拖动 → 更新 hue。 */
    private void onHueDrag(int x) {
        int w = hueStrip.getWidth();
        hue = clamp01(x / (float) w);
        Color c = Color.getHSBColor(hue, sat, bri);
        this.color = c;
        hexField.setText(hex(c));
        if (colorListener != null) colorListener.accept(c);                                   // legacy 槽先（原体）
        for (java.util.function.Consumer<Color> l : colorListeners.snapshot()) l.accept(c);   // A5 多播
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

    /** 触发框：色块 + hex 文字。 */
    private final class TriggerBox extends JComponent {
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int h = getHeight(), w = getWidth();
            // A2 禁用视觉（spec §12「触发框灰」；Cascader TriggerField 同口径、零新增配色）：fillBase 底 +
            // borderLight 边框 + textDisabled 文字；色块保留内容色（色块是内容不是控件 chrome——controller 裁定）。
            // 键外层 isEnabled：与点击门同一真源（setEnabled 级联保证内外一致）。启用态逐位不变。
            boolean en = AstColorPicker.this.isEnabled();
            // 框底 + 边框（AstInput 同语言）
            g2.setColor(en ? theme().getFillBlank() : theme().getFillBase());
            g2.fill(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1, h - 1, theme().getRadiusBase(), theme().getRadiusBase()));
            g2.setColor(en ? theme().getControlBorder() : theme().getBorderLight());
            g2.setStroke(new BasicStroke(1f));
            g2.draw(new RoundRectangle2D.Float(0.5f, 0.5f, w - 1, h - 1, theme().getRadiusBase(), theme().getRadiusBase()));
            // 色块（未选画斜杠占位）——内容，启用/禁用一致
            int sw = 16, sh = Math.min(h - 12, 16);
            int sx = 8, sy = (h - sh) / 2;
            if (color != null) {
                g2.setColor(color);
                g2.fillRect(sx, sy, sw, sh);
            } else {
                g2.setColor(theme().getFillBase());
                g2.fillRect(sx, sy, sw, sh);
            }
            g2.setColor(theme().getControlBorder());
            g2.drawRect(sx, sy, sw, sh);
            // 文字
            if (en) {
                g2.setColor(theme().getTextPrimary());
                assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "AstColorPicker 触发框文字");
            } else {
                g2.setColor(theme().getTextDisabled());
                assertContrast(theme().getTextDisabled(), theme().getFillBase(), "AstColorPicker 禁用态文字", 3.0f);
            }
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

        // ===== A2 修复轮：触发框禁用视觉（spec §12「触发框灰」；Cascader TriggerField 同口径）=====
        // ⑤ 离屏差分采样（DatePicker A2 ⑥ 范式）：禁用后底 fillBase、hex 文字 textRegular、去手型；
        //    色块保留内容色（controller 裁定：色块是内容不是控件 chrome）；重新启用逐像素复原
        final Throwable[] visErr = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    Color content = new Color(0x1E, 0x6F, 0xFF);
                    AstColorPicker cv = new AstColorPicker(content);
                    JComponent tb = cv.triggerBox;
                    tb.setSize(tb.getPreferredSize());
                    int w = tb.getWidth(), h = tb.getHeight();
                    int curEn0 = tb.getCursor().getType();
                    java.awt.image.BufferedImage en0 = paintTo(tb);
                    cv.setEnabled(false);
                    int curDis = tb.getCursor().getType();
                    java.awt.image.BufferedImage dis = paintTo(tb);
                    cv.setEnabled(true);
                    int curEn1 = tb.getCursor().getType();
                    java.awt.image.BufferedImage en1 = paintTo(tb);
                    // 文字区 x∈[32, w-4)（色块右缘 24 + 8 起笔），纵向内缩 4px 避开边框
                    int tx0 = 32, tx1 = w - 4, ty0 = 4, ty1 = h - 4;
                    Color inkP = theme().getTextPrimary(), inkD = theme().getTextDisabled();
                    assert inkNear(en0, tx0, ty0, tx1, ty1, inkP, 30) : "启用态 hex 文字应为 textPrimary(" + inkP + ")";
                    int textDiff = countDiff(en0, dis, tx0, ty0, tx1, ty1);
                    assert textDiff > 20 : "禁用前后触发框文字区应有变化（禁用视觉）, diff=" + textDiff;
                    assert inkNear(dis, tx0, ty0, tx1, ty1, inkD, 30) : "禁用态 hex 文字应为 textDisabled(" + inkD + ")";
                    assert !inkNear(dis, tx0, ty0, tx1, ty1, inkP, 30) : "禁用态 hex 文字不应仍为 textPrimary(" + inkP + ")";
                    // 底色：(w/2, 3) 位于边框内侧、文字上方（纯底像素）
                    assert en0.getRGB(w / 2, 3) == theme().getFillBlank().getRGB()
                            : "启用态底应为 fillBlank, got #" + Integer.toHexString(en0.getRGB(w / 2, 3));
                    assert dis.getRGB(w / 2, 3) == theme().getFillBase().getRGB()
                            : "禁用态底应为 fillBase, got #" + Integer.toHexString(dis.getRGB(w / 2, 3));
                    // 色块内部（与 paintComponent 同式定位；内缩 2px 避开描边 AA 与框底的混合带）：
                    // 禁用前后逐像素不变 + 中心即内容色——锁「内容不禁用变色」裁定
                    int sw = 16, sh = Math.min(h - 12, 16), sx = 8, sy = (h - sh) / 2;
                    int swDiff = countDiff(en0, dis, sx + 2, sy + 2, sx + sw - 2, sy + sh - 2);
                    assert swDiff == 0 : "色块像素禁用前后应不变（内容不禁用变色）, diff=" + swDiff;
                    assert dis.getRGB(sx + sw / 2, sy + sh / 2) == content.getRGB()
                            : "禁用态色块应保留内容色, got #" + Integer.toHexString(dis.getRGB(sx + sw / 2, sy + sh / 2));
                    // 光标：禁用态无手型误导；重新启用恢复手型
                    assert curEn0 == Cursor.HAND_CURSOR : "启用态触发框应为手型光标";
                    assert curDis != Cursor.HAND_CURSOR : "禁用态触发框不应为手型光标（无交互可期）";
                    assert curEn1 == Cursor.HAND_CURSOR : "重新启用应恢复手型光标";
                    // 复原：重新启用后逐像素回到启用态（无状态残留）
                    assert countDiff(en0, en1, 0, 0, w, h) == 0 : "重新启用后应逐像素复原启用态";
                } catch (Throwable vt) { visErr[0] = vt; }
            }});
        } catch (Throwable vt2) { visErr[0] = vt2; }
        if (visErr[0] != null) throw new RuntimeException(visErr[0]);

        // ⑥ AA：触发框文字双主题达标——禁用态 textRegular/fillBase（本轮新增）+ 启用态 textPrimary/fillBlank
        //    （补既有态断言缺口）（DatePicker A2 ⑦⑧ 范式；绘制点另有同名断言兜底）
        final String savedVisTheme = theme().getName();
        final Throwable[] aaErr = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    for (String tn : new String[]{"element-light", "element-dark"}) {
                        org.swelement.core.theme.ThemeManager.setCurrent(tn);
                        assertContrast(theme().getTextDisabled(), theme().getFillBase(), tn + " AstColorPicker 禁用态文字", 3.0f);
                        assertContrast(theme().getTextPrimary(), theme().getFillBlank(), tn + " AstColorPicker 触发框文字");
                        // Wave3 ⑥ N1+N10：触发框/色块/预设块描边（controlBorder 派生墨，1.4.11 ≥3:1；
                        // 白色块在浅色底的唯一边界）
                        assertContrast(theme().getControlBorder(), theme().getFillBlank(),
                                tn + " AstColorPicker 描边 on 白底 (1.4.11)", 3.0f);
                    }
                } catch (Throwable at) { aaErr[0] = at; }
                finally { org.swelement.core.theme.ThemeManager.setCurrent(savedVisTheme); }
            }});
        } catch (Throwable at2) { aaErr[0] = at2; }
        if (aaErr[0] != null) throw new RuntimeException(aaErr[0]);
        assert savedVisTheme.equals(theme().getName()) : "禁用视觉 AA 矩阵后主题现场应恢复";

        // ---- A5：监听器多播（colorListener；样板同 AstInputNumber）----
        // 触发走用户路径：hex 输入回车提交（applyHex → setColorInternal(fromUser=true) → fire，既有用例同范式）
        {
            final AstColorPicker a5cp = new AstColorPicker(new Color(0x1E, 0x6F, 0xFF));
            final java.util.List<String> a5order = new java.util.ArrayList<String>();
            java.util.function.Consumer<Color> a5l1 = c -> a5order.add("一:" + hex(c));
            java.util.function.Consumer<Color> a5l2 = c -> a5order.add("二:" + hex(c));
            final Throwable[] a5Err = {null};
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    a5cp.addColorListener(a5l1);
                    a5cp.addColorListener(a5l2);
                    // ① 双监听按注册序都触发
                    a5cp.hexField.setText("#123456");
                    a5cp.applyHex();
                    assert a5order.equals(java.util.Arrays.asList("一:#123456", "二:#123456"))
                            : "① 双监听注册序: " + a5order;
                    // ③ remove 幂等：二次 remove/remove(null)/remove(未注册) 无异常无效果
                    a5order.clear();
                    a5cp.removeColorListener(a5l1);
                    a5cp.removeColorListener(a5l1);
                    a5cp.removeColorListener(null);
                    a5cp.removeColorListener(c -> {});
                    a5cp.hexField.setText("#654321");
                    a5cp.applyHex();
                    assert a5order.equals(java.util.Arrays.asList("二:#654321"))
                            : "③ remove 幂等后仅 l2: " + a5order;
                    // ④ add(null) IAE
                    boolean a5Threw = false;
                    try { a5cp.addColorListener(null); } catch (IllegalArgumentException e) { a5Threw = true; }
                    assert a5Threw : "④ addColorListener(null) 应抛 IAE";
                    // ⑤ 旧 setter 回归：legacy 槽先/多播后；setColorListener(null)=清除（原体：null 不抛 IAE）
                    a5order.clear();
                    a5cp.setColorListener(c -> a5order.add("旧:" + hex(c)));
                    a5cp.hexField.setText("#ABCDEF");
                    a5cp.applyHex();
                    assert a5order.equals(java.util.Arrays.asList("旧:#ABCDEF", "二:#ABCDEF"))
                            : "⑤ legacy 先/多播后: " + a5order;
                    a5cp.setColorListener(null);   // 原体：null 清除
                    a5order.clear();
                    a5cp.hexField.setText("#010203");
                    a5cp.applyHex();
                    assert a5order.equals(java.util.Arrays.asList("二:#010203"))
                            : "⑤ null 清除后仅多播: " + a5order;
                } catch (Throwable t) { a5Err[0] = t; }
            }}); } catch (Throwable t) { a5Err[0] = t; }
            if (a5Err[0] != null) throw new RuntimeException(a5Err[0]);
        }

        System.out.println("AstColorPicker self-check OK");
    }

    /**
     * 离屏绘制组件（含子组件），返回图像供像素断言使用（自检用）。
     *
     * @param c 要绘制的组件
     * @return 渲染结果图像
     */
    private static java.awt.image.BufferedImage paintTo(JComponent c) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                Math.max(1, c.getWidth()), Math.max(1, c.getHeight()),
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return img;
    }

    /**
     * 统计矩形区域（左上含、右下不含）内两张图像的差异像素数（自检用）。
     *
     * @param a  第一张图像
     * @param b  第二张图像
     * @param x0 左上 x
     * @param y0 左上 y
     * @param x1 右下 x（不含）
     * @param y1 右下 y（不含）
     * @return 差异像素数
     */
    private static int countDiff(java.awt.image.BufferedImage a, java.awt.image.BufferedImage b,
                                 int x0, int y0, int x1, int y1) {
        int n = 0;
        for (int y = Math.max(0, y0); y < Math.min(a.getHeight(), y1); y++)
            for (int x = Math.max(0, x0); x < Math.min(a.getWidth(), x1); x++)
                if (a.getRGB(x, y) != b.getRGB(x, y)) n++;
        return n;
    }

    /**
     * 矩形区域（左上含、右下不含）内是否存在与目标色足够接近的像素（自检采样文字墨色用；
     * 笔画核心像素与字色一致，容差 30 足以区分 textPrimary/textRegular）。
     *
     * @param img    图像
     * @param x0     左上 x
     * @param y0     左上 y
     * @param x1     右下 x（不含）
     * @param y1     右下 y（不含）
     * @param target 目标色
     * @param tol    三通道绝对差之和容差
     * @return 存在接近像素返回 true
     */
    private static boolean inkNear(java.awt.image.BufferedImage img, int x0, int y0, int x1, int y1,
                                   Color target, int tol) {
        for (int y = Math.max(0, y0); y < Math.min(img.getHeight(), y1); y++)
            for (int x = Math.max(0, x0); x < Math.min(img.getWidth(), x1); x++) {
                Color p = new Color(img.getRGB(x, y));
                if (Math.abs(p.getRed() - target.getRed()) + Math.abs(p.getGreen() - target.getGreen())
                        + Math.abs(p.getBlue() - target.getBlue()) <= tol) return true;
            }
        return false;
    }

    /**
     * 自检入口。
     */
    public static void main(String[] args) {
        new AstColorPicker().selfCheck();
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：颜色选择器。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.COLOR_CHOOSER;
    }
}
