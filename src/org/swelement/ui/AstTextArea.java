package org.swelement.ui;

import org.swelement.core.Easing;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.HoverRelay;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.KeyEvent;
import java.awt.geom.RoundRectangle2D;

/**
 * 多行文本输入框 — Element UI textarea 移植。
 * 透明 JScrollPane 包 JTextArea（自动换行），复用 AstInput 的边框/聚焦描边/占位符配方。
 *
 * 用法示例：
 * <pre>{@code
 * AstTextArea ta = new AstTextArea("请输入内容", 3, 20);
 * ta.setText("初始文本");
 * frame.add(ta);
 * }</pre>
 *
 * 设计要点：
 * - JTextArea 置于透明 JScrollPane 内，滚动条由外层容器控制。
 * - 无文本且未聚焦时显示占位符文本。
 * - 聚焦时边框变 PRIMARY 色（描边宽度不变，恒 1px——仅变色，2026-11-27 起不再叠外发光）。
 * - Hover 时背景在 FILL_BLANK 与 FILL_BASE 间过渡。
 * - 禁用态：边框取 {@code theme().getBorderLight()}（light = #E4E7ED，逐像素不变；暗色随主题），
 *   背景为 FILL_BASE。
 * - 三档尺寸 {@code setSize(int)} / {@code setSize(SizeTier)}（布局 T12 档位补齐）：
 *   首选高 = 行高 × rows + 档位上下内边距（{10,8,6}，本类自有定值——多行文本每行都有完整行高，
 *   不存在单行输入框那种裁字问题；AstInput 的单行文字带自 2026-11-27 起按字体行高派生，两者不再同表；
 *   默认档 8 与旧实现逐像素一致，占位符顶对齐 y 同步随档位内边距）。
 */
public class AstTextArea extends AstAbstractComponent implements FormInvalidMarker, FormValueProvider {
    /** 尺寸档位：大号（档位内边距 10）。 */
    public static final int SIZE_LARGE = 0,
        /** 尺寸档位：默认（档位内边距 8）。 */ SIZE_DEFAULT = 1,
        /** 尺寸档位：小号（档位内边距 6）。 */ SIZE_SMALL = 2;

    /** 各档上下内边距（布局 T12 档位化：本类自有定值；默认档 8 逐像素不变）。 */
    private static final int[] TIER_VPAD = {10, 8, 6};
    /** 占位符/文字左内边距（结构尺寸，不随档位；间距 S1：12→16 = getSpaceMd() 尺码档，静态常量直取）。 */
    private static final int PAD_LEFT = 16;
    /** 占位符/文字右内边距（结构尺寸，不随档位）。 */
    private static final int PAD_RIGHT = 8;

    /** 底层 JTextArea 实例 */
    private final JTextArea area;
    /** 包裹 JTextArea 的透明 JScrollPane */
    private final JScrollPane scroll;
    /** 文本区域是否有输入内容（用于占位符显示判断） */
    private boolean hasText;
    /** 占位符文本 */
    private final String placeholder;
    /** 表单校验错误态（FormInvalidMarker）：true 时边框替换为 danger 派生描边 */
    private boolean invalid = false;
    /** 当前尺寸档位（布局 T12 档位化） */
    private int sizeTier = SIZE_DEFAULT;

    // ---- W12-T1（2026-11-15）：最大长度限制 + 字数统计（抄 AstInput :831/:866/:884 先例；
    //      计数标签置 SOUTH 右对齐——本组件无 AstInput 的 east 后缀区，Element UI textarea
    //      计数同样落在框体下方右缘；maxLength==0 时标签不可见，布局零变化） ----
    /** 最大输入长度（0 = 不限制）。 */
    private int maxLength = 0;
    /** 计数标签是否展示（maxLength &gt; 0）。 */
    private boolean counterVisible = false;
    /** 尾部字数统计标签（「当前/最大」，懒建一次复用）。 */
    private JLabel counterLabel;

    /** 初始化动画寄存器：聚焦描边变色与 hover 过渡动画。 */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register("focus", theme().getAnimBase(), Easing::easeInOut);
        anim.register("hover", theme().getAnimFast(), Easing::easeInOut);
    }

    /**
     * 设置尺寸档位（布局 T12 档位补齐）：首选高随之变为「行高 × rows + 档位内边距」。
     *
     * @param t 尺寸档位：{@link #SIZE_LARGE} / {@link #SIZE_DEFAULT} / {@link #SIZE_SMALL}
     * @throws IllegalArgumentException 当 t 不在有效范围内时抛出
     */
    public void setSize(int t) {
        if (t < SIZE_LARGE || t > SIZE_SMALL) throw new IllegalArgumentException("invalid size tier: " + t);
        sizeTier = t;
        applyTier();
    }

    /**
     * 设置尺寸档位（推荐入口：类型安全的 {@link SizeTier} 枚举，布局 T11/T12 统一入口）。
     * 序数与旧 int 档位一致，内部转发 {@link #setSize(int)}。
     *
     * @param tier 尺寸档位，不能为 null（null 抛 NullPointerException）
     */
    public void setSize(SizeTier tier) {
        setSize(tier.ordinal());
    }

    /**
     * 查询当前尺寸档位。
     *
     * @return 尺寸档位常量：SIZE_LARGE / SIZE_DEFAULT / SIZE_SMALL
     */
    public int getSizeTier() { return sizeTier; }

    /** 当前档位上下内边距（px）。包私有：自检共用。 */
    int tierVPad() { return TIER_VPAD[sizeTier]; }

    /** 档位应用：上下内边距随档位（首选高 = 行高×rows + 2×档位内边距，由 Swing 首选尺寸管线推出）。 */
    private void applyTier() {
        int v = tierVPad();
        area.setBorder(new EmptyBorder(v, PAD_LEFT, v, PAD_RIGHT));
        revalidate();
        repaint();
    }

    /**
     * 构造多行文本输入框。
     *
     * @param placeholder 占位符文本
     * @param rows        显示行数
     * @param columns     显示列数（字符数）
     * @throws IllegalArgumentException 当 {@code rows} 或 {@code columns} 为负时抛出
     */
    public AstTextArea(String placeholder, int rows, int columns) {
        // null 占位符绘制 NPE 修复（二审）：字段归一（参数被内类引用不可重赋）
        this.placeholder = placeholder == null ? "" : placeholder;
        // 先于 Swing 自己的校验：JTextArea 对负数同样抛 IllegalArgumentException，但那时组件已经登记了监听
        if (rows < 0) throw failConstruction("rows: " + rows);
        if (columns < 0) throw failConstruction("columns: " + columns);
        setLayout(new BorderLayout());
        area = new JTextArea(rows, columns) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (!hasText && !isFocusOwner()) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setColor(theme().getTextPlaceholder());
                    FontMetrics fm = g2.getFontMetrics();
                    // 评审批 D：多行占位符顶对齐（y = 档位顶内边距 + ascent，x 对齐文字左缘 12）——
                    // 原垂直居中画法在 3 行以上高度时占位符悬在中间像正文；
                    // 布局 T12：顶内边距随档位（默认档 8 与旧实现逐像素一致）
                    g2.drawString(placeholder, PAD_LEFT, tierVPad() + fm.getAscent());
                    g2.dispose();
                }
            }
        };
        // A1（2026-11-08）：外层退出 Tab 停靠——焦点直达内层 area（描边动画本由内层焦点事件驱动）。
        // 须在 area 赋值后调用：AWT 内部可能查询覆写后的 isFocusOwner()，内层 null 即 NPE。
        setFocusable(false);
        area.setOpaque(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(theme().getFontSmall()); // S-9：多行输入正文 → small 档 14（与 AstInput default 一致）
        area.setForeground(theme().getTextPrimary());
        area.setDisabledTextColor(theme().getTextDisabled());
        area.setCaretColor(theme().getTextPrimary());   // 暗色主题光标不可见修复（AstInput 同口径）
        // M3-14 无障碍基础：焦点目标（内层 JTextArea）AccessibleName = placeholder
        //（无 placeholder 不设；placeholder 为 final 无变化联动点，AstInput 同口径）
        if (placeholder != null && !placeholder.isEmpty()) {
            area.getAccessibleContext().setAccessibleName(placeholder);
        }
        applyTier(); // 档位边框（默认档 {8,12,8,8} 与旧实现逐像素一致）
        area.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            /**
             * 插入文本：按当前是否有内容更新 hasText 标记（浮动标签显隐依据）、
             * 同步字数统计并重绘。
             *
             * @param e 文档事件（未使用）
             */
            public void insertUpdate(javax.swing.event.DocumentEvent e) { hasText = !area.getText().isEmpty(); updateCounter(); repaint(); textSupport.fireChange(area.getText(), AstTextArea.this::setInvalid); }
            /**
             * 删除文本：按当前是否有内容更新 hasText 标记、同步字数统计并重绘。
             *
             * @param e 文档事件（未使用）
             */
            public void removeUpdate(javax.swing.event.DocumentEvent e) { hasText = !area.getText().isEmpty(); updateCounter(); repaint(); textSupport.fireChange(area.getText(), AstTextArea.this::setInvalid); }
            /**
             * 属性变化（纯文本无此路）：空实现。
             *
             * @param e 文档事件（未使用）
             */
            public void changedUpdate(javax.swing.event.DocumentEvent e) {}
        });
        // 批二：失焦校验（非 temporary 丢失）
        area.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override public void focusLost(java.awt.event.FocusEvent e) {
                if (!e.isTemporary()) textSupport.validateOnBlur(area.getText(), AstTextArea.this::setInvalid);
            }
        });
        scroll = new JScrollPane(area);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(null);
        scroll.setViewportBorder(null);
        add(scroll, BorderLayout.CENTER);
        // W12-T1：最大长度 DocumentFilter（始终安装，运行时读 maxLength；0 = 不限制）
        installMaxLengthFilter();

        area.addFocusListener(new FocusAdapter() {
            /**
             * 聚焦：focus 描边动画淡入。
             *
             * @param e 焦点事件（未使用）
             */
            public void focusGained(FocusEvent e) { anim.goTo("focus", 1f); }
            /**
             * 失焦：focus 描边动画淡出。
             *
             * @param e 焦点事件（未使用）
             */
            public void focusLost(FocusEvent e)   { anim.goTo("focus", 0f); }
        });
        MouseAdapter m = new MouseAdapter() {
            /**
             * A1（2026-11-08）：点击装饰区（外层与 scroll 双挂，scroll 上的点击转 area 聚焦属预期）
             * → 焦点直达内层 area。
             *
             * @param e 鼠标事件
             */
            public void mousePressed(MouseEvent e) { area.requestFocusInWindow(); }
            /**
             * hover 进入：hover 边框动画淡入。
             *
             * @param e 鼠标事件（未使用）
             */
            public void mouseEntered(MouseEvent e) { setHovering(true); }
            /**
             * hover 退出：hover 边框动画淡出。
             *
             * @param e 鼠标事件（未使用）
             */
            public void mouseExited(MouseEvent e)  { setHovering(false); }
        };
        addMouseListener(m);
        scroll.addMouseListener(m);
        // 叶子悬停接力（HoverRelay）：JDK 只把 enter/exit 发给光标下最深的叶子、不发给祖先——
        // 光标落在文本区上时叶子是内层 area（带鼠标监听），外层与 scroll 只收到它前一个叶子的
        // EXITED、收不到后续 ENTERED，hover 描边在文本区上从不出现（2026-11-28 排查发现）。
        HoverRelay.track(this, new HoverRelay.Host() {
            @Override public void descendantEntered() { setHovering(true); }
            @Override public void descendantExited()  { setHovering(false); }
        });
    }

    /** 悬停进出单一出口（自有监听与叶子接力共用）：驱动 hover 描边动画。 */
    private void setHovering(boolean h) {
        anim.goTo("hover", h ? 1f : 0f);
    }

    /**
     * 焦点描边 ink：primary 派生到对底面 ≥3.0:1（WCAG 1.4.11 非文字对比度）。
     * <p>1px 描边（宽度不变、仅变色）是焦点状态的图形载体；
     * 底色 hover 时 lerp(fillBlank→fillBase)，对照面取最不利 fillBase。
     * 禁用描边取 {@code theme().getBorderLight()}（light = #E4E7ED）豁免（WCAG 不要求禁用控件）。</p>
     *
     * @return 派生后的焦点描边 ink
     */
    private Color focusInk() {
        return org.swelement.core.ElementTheme.ensureContrast(
                theme().getPrimary(), theme().getFillBase(), 3.0f);
    }

    /**
     * 最小尺寸：宽度可压缩，高度不低于首选高度（行数驱动，3 行 ≥ 60px，不压缩）。
     * <p>默认最小高由内部 JScrollPane/JTextArea 布局推导（实测 22，远低于 3 行首选 73），
     * 父容器高度不足时多行输入区被压成单行残条。这里钉住高度 = 首选高度：
     * 行数变化时首选/最小同步变化，挤压路径不再生效。</p>
     */
    @Override
    public Dimension getMinimumSize() {
        return new Dimension(super.getMinimumSize().width, getPreferredSize().height);
    }

    /**
     * invalid 描边 ink：danger 派生到对 fillBase ≥3.0:1（同 AstInput 配方，
     * 评审批 D：补 FormInvalidMarker，表单校验错误态红描边）。
     */
    private Color invalidInk() {
        return org.swelement.core.ElementTheme.ensureContrast(
                theme().getDanger(), theme().getFillBase(), 3.0f);
    }

    /** 表单校验错误态：true 时边框替换为 danger 派生描边（优先级高于 focus/hover）。 */
    @Override
    public void setInvalid(boolean inv) { this.invalid = inv; repaint(); }

    // ===================== 功能 API（2026-11-05 批二）：变更监听 + 校验器 =====================

    /** 批二：文本功能支撑（与 AstInput/AstInputNumber 单份共享实现）。 */
    private final org.swelement.framework.util.TextFieldSupport textSupport =
            new org.swelement.framework.util.TextFieldSupport();

    /**
     * 注册变更监听（2026-11-05 批二）：任何文本变化（键入或程序 setText）回调新文本；
     * 监听器由组件强引用持有（开发规范 §8.1），匿名 lambda 可以直接传入。
     *
     * @param l 监听器 Consumer&lt;新文本&gt;（null 抛 IllegalArgumentException）
     */
    public void addChangeListener(java.util.function.Consumer<String> l) { textSupport.addChangeListener(l); }

    /**
     * 注销变更监听（批二）。
     *
     * @param l 此前注册的监听器
     */
    public void removeChangeListener(java.util.function.Consumer<String> l) { textSupport.removeChangeListener(l); }

    /**
     * 设置校验器（批二）：失焦与 {@link #validateNow()} 时执行——非 null 返回视为错误
     * 消息（红框置位），null 通过；校验器置位的红在继续输入时即时复验消红。
     *
     * @param v 校验器 Function&lt;文本, 错误消息或 null&gt;；null 清除校验器
     */
    public void setValidator(java.util.function.Function<String, String> v) { textSupport.setValidator(v); }

    /**
     * 程序即时校验（批二）。
     *
     * @return true 通过（或未设校验器）；false 校验失败
     */
    public boolean validateNow() { return textSupport.validateNow(area.getText(), this::setInvalid); }

    /**
     * 最近一次校验错误（批二；null = 通过或尚未校验）。
     *
     * @return 错误消息或 null
     */
    public String getValidationError() { return textSupport.getValidationError(); }

    // ===================== A1（2026-11-08）：焦点转发 ====================

    /** A1：焦点直达内层文本域（外层容器非停靠点）。 */
    @Override public boolean requestFocusInWindow() { return area.requestFocusInWindow(); }
    @Override public void requestFocus() { area.requestFocus(); }
    @Override public boolean requestFocus(boolean temporary) { return area.requestFocus(temporary); }
    @Override public boolean isFocusOwner() { return area.isFocusOwner(); }
    @Override public boolean hasFocus() { return area.hasFocus(); }

    /** 自绘边框：圆角矩形，支持聚焦描边变色、hover 背景过渡、禁用态。 */
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        float focus = anim.getProgress("focus");
        float hover = anim.getProgress("hover");
        Color border = lerp(theme().getControlBorder(), focusInk(), Math.max(focus, hover));
        if (!isEnabled()) border = theme().getBorderLight();
        if (invalid) border = invalidInk();
        Color bg = isEnabled() ? lerp(theme().getFillBlank(), theme().getFillBase(), hover) : theme().getFillBase();
        int radius = borderRadius();
        Shape shape = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, radius, radius);
        g2.setColor(bg);
        g2.fill(shape);
        g2.setColor(border);
        // 聚焦只变色不变宽（2026-11-27 用户实测缺陷修复）：描边恒 1px——原实现 focus 进度 > 0 即切
        // 2px 并叠 4px α50 光环，点击/聚焦瞬间边框变粗。焦点态仅靠描边色（→ focusInk）表达。
        g2.setStroke(new BasicStroke(1f));
        g2.draw(shape);
        g2.dispose();
    }

    /**
     * 边框圆角：沿用主题基础圆角×2。
     *
     * @return 圆角半径（像素）
     */
    private int borderRadius() {
        return theme().getRadiusBase() * 2;
    }

    /**
     * 获取输入框文本内容。
     *
     * @return 输入框当前文本内容
     */
    public String getText() { return area.getText(); }
    /**
     * 设置输入框文本内容。
     *
     * @param t 要设置的文本内容
     */
    public void setText(String t) { area.setText(t); }

    // ===================== W12-T1（2026-11-15）：最大长度 + 字数统计 + 可编辑 =====================

    /**
     * 设置最大输入长度（W12-T1，0 表示不限）：超限输入按剩余额度截断（删除恒放行）——
     * DocumentFilter 配方与 {@link AstInput#setMaxLength(int)} 逐行同源；设置后框体下方
     * 右缘展示「当前/最大」字数统计（随文本变化联动，maxLength==0 时隐藏且布局零变化）。
     *
     * @param max 最大输入长度，0 表示不限
     */
    public void setMaxLength(int max) {
        this.maxLength = max;
        counterVisible = max > 0;
        if (counterVisible && counterLabel == null) {
            counterLabel = new JLabel();
            counterLabel.setFont(theme().getFontSmall());
            counterLabel.setForeground(theme().getTextRegular());
            counterLabel.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
            add(counterLabel, BorderLayout.SOUTH);
        }
        if (counterLabel != null) counterLabel.setVisible(counterVisible);
        updateCounter();
        revalidate();
        repaint();
    }

    /** 同步字数统计文本（「当前/最大」；未启用计数时无操作）。 */
    private void updateCounter() {
        if (!counterVisible || counterLabel == null) return;
        counterLabel.setText(area.getDocument().getLength() + "/" + maxLength);
    }

    /** 安装最大长度 DocumentFilter（运行时读取 maxLength；&lt;=0 不限制）。 */
    private void installMaxLengthFilter() {
        if (area.getDocument() instanceof javax.swing.text.PlainDocument) {
            ((javax.swing.text.PlainDocument) area.getDocument())
                    .setDocumentFilter(new MaxLengthFilter());
        }
    }

    /** 最大长度过滤器（AstInput MaxLengthFilter 同源：插入按剩余额度截断、删除恒放行）。 */
    private class MaxLengthFilter extends javax.swing.text.DocumentFilter {
        /**
         * 文档插入过滤：截断超出 maxLength 剩余额度的插入文本（不限长时直通）。
         *
         * @param fb  过滤通道
         * @param off 插入偏移
         * @param str 插入文本（null 按空串）
         * @param a   属性集
         * @throws javax.swing.text.BadLocationException off 越界（透传超类）
         */
        public void insertString(javax.swing.text.DocumentFilter.FilterBypass fb, int off, String str,
                                 javax.swing.text.AttributeSet a) throws javax.swing.text.BadLocationException {
            if (maxLength <= 0) { super.insertString(fb, off, str, a); return; }
            int remain = maxLength - fb.getDocument().getLength();
            if (remain <= 0) return;
            String s = (str == null) ? "" : str;
            if (s.length() > remain) s = s.substring(0, remain);
            super.insertString(fb, off, s, a);
        }
        /**
         * 文档替换过滤：删除恒放行；替换文本按「现有长 − 被换长」后的剩余额度截断。
         *
         * @param fb  过滤通道
         * @param off 替换偏移
         * @param len 被替换长度
         * @param str 替换文本
         * @param a   属性集
         * @throws javax.swing.text.BadLocationException off/len 越界（透传超类）
         */
        public void replace(javax.swing.text.DocumentFilter.FilterBypass fb, int off, int len, String str,
                            javax.swing.text.AttributeSet a) throws javax.swing.text.BadLocationException {
            if (maxLength <= 0) { super.replace(fb, off, len, str, a); return; }
            if (str == null || str.isEmpty()) { super.replace(fb, off, len, str, a); return; } // 删除始终放行
            int curLen = fb.getDocument().getLength();
            int remain = maxLength - (curLen - len);
            if (remain <= 0) return;
            String s = str;
            if (s.length() > remain) s = s.substring(0, remain);
            super.replace(fb, off, len, s, a);
        }
    }

    /**
     * 设置可编辑状态（W12-T1）：转发内层 JTextArea——包装容器自身非输入宿主
     * （A1 焦点直达内层口径）。与 {@link #setEnabled(boolean)} 正交：
     * 禁编（只读）仍可选中复制、外观不变灰；禁用则整体灰化且不可交互。
     *
     * @param editable true 可编辑（默认），false 只读
     */
    public void setEditable(boolean editable) {
        area.setEditable(editable);
    }

    /**
     * 查询可编辑状态（W12-T1）：镜像内层 JTextArea 的 editable 标志。
     *
     * @return true 可编辑
     */
    public boolean isEditable() {
        return area.isEditable();
    }

    /**
     * 表单值：等同 {@link #getText()}（全文，含换行；AstForm.validateForm 提取口径）。
     */
    @Override
    public String getFormValue() { return getText(); }

    /**
     * 表单值写回（等同 {@link #setText(String)}，null 视为空串——与
     * {@link AstInput#setFormValue(String)} 同口径）。
     *
     * @param v 要设置的值
     */
    @Override
    public void setFormValue(String v) { setText(v == null ? "" : v); }

    /**
     * 设置启用状态，联动底层 JTextArea。
     *
     * @param enabled 是否启用
     */
    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        area.setEnabled(enabled);
    }

    /** 主题热切：前景/光标随主题刷新（2026-11-30 暗色光标缺陷修复顺带补齐主题跟随）。 */
    @Override
    protected void onThemeUpdated(org.swelement.core.theme.Theme oldTheme, org.swelement.core.theme.Theme newTheme) {
        super.onThemeUpdated(oldTheme, newTheme);
        if (area == null) return;
        area.setForeground(newTheme.getTextPrimary());
        area.setDisabledTextColor(newTheme.getTextDisabled());
        area.setCaretColor(newTheme.getTextPrimary());
        repaint();
    }

    /** 自检：验证文本设置/获取、行数高度关系、禁用联动、对比度、离屏绘制。 */
    @Override
    protected void selfCheck() {
        // ---- 聚焦只变色不变宽（2026-11-27 用户实测缺陷修复）----
        // 修复前 focus 进度 > 0 即把描边切到 2px 并叠 4px α50 光环（AstInput 同族缺陷）——
        // 点击/聚焦瞬间边框变粗。契约：任意 focus 进度下左缘中点处恰 1 列边框墨、第 2 列即底色。
        {
            AstTextArea fa = new AstTextArea("聚焦", 3, 20);
            fa.setSize(fa.getPreferredSize());
            Color fbg = theme().getFillBlank();
            for (float fp : new float[]{0.05f, 1f}) {
                fa.anim.setProgress("focus", fp);
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                        fa.getWidth(), fa.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D g2 = img.createGraphics();
                try { fa.paint(g2); } finally { g2.dispose(); }
                int edge = img.getRGB(0, fa.getHeight() / 2), inner = img.getRGB(1, fa.getHeight() / 2);
                assert (edge & 0xFFFFFF) != fbg.getRGB()
                        : "focus=" + fp + " 左缘第 1 列应为边框墨, got " + Integer.toHexString(edge);
                assert inner == fbg.getRGB()
                        : "focus=" + fp + " 聚焦描边应保持 1px（第 2 列应为底色）, got "
                          + Integer.toHexString(inner) + " bg=" + Integer.toHexString(fbg.getRGB());
            }
            fa.anim.setProgress("focus", 0f);
        }
        AstTextArea ta = new AstTextArea("请输入内容", 3, 20);
        // M3-14 无障碍基础：焦点目标（内层 JTextArea）AccessibleName = placeholder
        assert "请输入内容".equals(ta.area.getAccessibleContext().getAccessibleName())
                : "AstTextArea accessibleName 应为 placeholder, got " + ta.area.getAccessibleContext().getAccessibleName();
        assert ta.getText().isEmpty() : "initial empty";
        ta.setText("hello");
        assert "hello".equals(ta.getText()) : "setText works";
        // ---- FormValueProvider 契约（表单取值）：全文往返（含换行），null 视为空串 ----
        assert ta instanceof FormValueProvider : "AstTextArea 应实现 FormValueProvider（表单取值提取）";
        FormValueProvider tafvp = (FormValueProvider) ta;
        assert "hello".equals(tafvp.getFormValue()) : "getFormValue = getText";
        tafvp.setFormValue("第一行\n第二行\n");
        assert "第一行\n第二行\n".equals(tafvp.getFormValue()) && "第一行\n第二行\n".equals(ta.getText())
                : "多行含换行往返, got '" + tafvp.getFormValue() + "'";
        tafvp.setFormValue(null);
        assert "".equals(tafvp.getFormValue()) : "null 应视为空串";
        AstTextArea tall = new AstTextArea("p", 8, 20);
        assert tall.getPreferredSize().height > ta.getPreferredSize().height
                : "rows drive height: " + tall.getPreferredSize().height + " vs " + ta.getPreferredSize().height;
        assert ta.getPreferredSize().height >= 60
                : "3-row taller than 60px, got " + ta.getPreferredSize().height;
        // 最小高度不压缩（缺陷修复回归）：min.height == pref.height（行数驱动，两侧同步）
        assert ta.getMinimumSize().height == ta.getPreferredSize().height
                : "AstTextArea 最小高应等于首选高(不压缩), got " + ta.getMinimumSize()
                  + " vs " + ta.getPreferredSize();
        assert tall.getMinimumSize().height == tall.getPreferredSize().height
                : "8 行 AstTextArea 最小高应等于首选高, got " + tall.getMinimumSize()
                  + " vs " + tall.getPreferredSize();

        // ---- 布局 T12：档位化（首选高 = 行高×rows + 档位内边距 {10,8,6}；默认档逐像素不变）----
        assert ta.getSizeTier() == SIZE_DEFAULT : "默认档应为 SIZE_DEFAULT";
        int taHDef = ta.getPreferredSize().height;
        ta.setSize(SIZE_LARGE);
        int taHLg = ta.getPreferredSize().height;
        ta.setSize(SIZE_SMALL);
        int taHSm = ta.getPreferredSize().height;
        assert taHLg == taHDef + 4
                : "LARGE 档应比默认高 4px（2×(10−8)）, " + taHLg + " vs " + taHDef;
        assert taHSm == taHDef - 4
                : "SMALL 档应比默认矮 4px（2×(8−6)）, " + taHSm + " vs " + taHDef;
        ta.setSize(SIZE_DEFAULT);
        assert ta.getPreferredSize().height == taHDef : "默认档往返应逐像素不变, got " + ta.getPreferredSize().height;
        // SizeTier 枚举入口与 int API 等价
        ta.setSize(SizeTier.SMALL);
        assert ta.getSizeTier() == SIZE_SMALL && ta.getPreferredSize().height == taHDef - 4
                : "setSize(SizeTier) 应与 int API 等价";
        ta.setSize(SizeTier.DEFAULT);
        boolean taTierThrew = false;
        try { ta.setSize(9); } catch (IllegalArgumentException e) { taTierThrew = true; }
        assert taTierThrew : "非法档位必须抛 IllegalArgumentException";

        ta.setEnabled(false);
        assert !ta.isEnabled() : "panel disabled";
        assert !ta.area.isEnabled() : "area disabled";
        ta.setEnabled(true);
        assert ta.isEnabled() && ta.area.isEnabled() : "re-enabled";
        // 对比度：文字 vs 背景
        assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "textarea text on bg");

        // ---- 评审批 D：占位符顶对齐 + invalid 描边 ----
        // 占位符顶对齐：3 行（≥60px 高）占位符墨迹顶部应落在 y∈[6,14]（8+ascent 附近），
        // 垂直居中画法会落在 ~20+（被本断言拦截）
        final Throwable[] taD = {null};
        try { SwingUtilities.invokeAndWait(() -> {
            JFrame jf = new JFrame("AstTextArea SC");
            AstTextArea p = new AstTextArea("请输入", 3, 20);
            try {
                jf.getContentPane().setLayout(new FlowLayout());
                jf.getContentPane().add(p);
                jf.setSize(300, 140);
                jf.setLocation(-3000, -3000);
                jf.setVisible(true); // 无 peer 时 validate() 不布局，须挂真实窗口
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(240, 80, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D gg = img.createGraphics();
                gg.setColor(theme().getFillBlank()); gg.fillRect(0, 0, 240, 80);
                try { p.paint(gg); } finally { gg.dispose(); }
            Color phc = theme().getTextPlaceholder();
            int topInk = -1;
            // y 从 3 起：跳过 1px 外框及圆角 AA（Wave3 ⑥ 加深后 controlBorder 的
            // 混色像素落进 placeholder ±24 匹配窗，y∈[0,2] 圆角处会被误判为墨迹顶）
            for (int y = 3; y < 80 && topInk < 0; y++)
                for (int x = 0; x < 240; x++) {
                    int px = img.getRGB(x, y);
                    if (((px >>> 24) & 0xFF) > 200
                            && Math.abs(((px >> 16) & 0xFF) - phc.getRed()) <= 24
                            && Math.abs(((px >> 8) & 0xFF) - phc.getGreen()) <= 24
                            && Math.abs((px & 0xFF) - phc.getBlue()) <= 24) { topInk = y; break; }
                }
            assert topInk >= 6 && topInk <= 14
                    : "占位符应顶对齐（墨迹顶 y∈[6,14]）, got y=" + topInk;
            // invalid 描边：setInvalid(true) 后边框应为 danger 派生墨
            p.setInvalid(true);
            java.awt.image.BufferedImage img2 = new java.awt.image.BufferedImage(240, 80, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gg2 = img2.createGraphics();
            try { p.paint(gg2); } finally { gg2.dispose(); }
            Color inkExp = p.invalidInk();
            // 1px 描边在 x=0 处仅半覆盖（AA 与底色混色），断言走色相判定：
            // 红通道须显著高于绿/蓝（danger 系），且与非 invalid 渲染逐像素不同
            int pxL = img2.getRGB(0, 40); // 左缘中点 = 描边像素
            Color gotB = new Color((pxL >> 16) & 0xFF, (pxL >> 8) & 0xFF, pxL & 0xFF);
            assert gotB.getRed() > gotB.getGreen() + 40 && gotB.getRed() > gotB.getBlue() + 40
                    : "invalid 边框应为 danger 系（" + inkExp + " 半覆盖混色）, got " + gotB;
            assert pxL != img.getRGB(0, 40) : "setInvalid(true) 前后边框像素必须变化";
            p.setInvalid(false);
            } finally { jf.dispose(); }
        }); } catch (Throwable t) { taD[0] = t; }
        if (taD[0] != null) throw new RuntimeException(taD[0]);
        // invalid 描边对比度（同 AstInput 配方：对 fillBase ≥3.0）
        assertContrast(invalidInk(), theme().getFillBase(), "AstTextArea invalid 描边 on fillBase", 3.0f);

        // 离屏绘制不抛异常（含占位符路径）
        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(() -> {
            AstTextArea p = new AstTextArea("占位", 3, 20);
            p.setBounds(0, 0, 240, 80);
            p.doLayout();
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(240, 80, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gg = img.createGraphics();
            try { p.paint(gg); } finally { gg.dispose(); }
        }); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ---- 四主题非文字对比度矩阵（WCAG 1.4.11 ≥3.0）：焦点描边（对绘制实际使用的色断言）----
        // 1px 描边（宽度不变、仅变色）是焦点状态的图形载体；
        // 底色 hover 时 lerp(fillBlank→fillBase)，最不利相邻面取 fillBase。
        // 禁用描边 theme().getBorderLight()：WCAG 1.4.11 豁免禁用控件的对比度（见下方回归断言）。
        String savedTaBorderTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(focusInk(), theme().getFillBase(), tn + " AstTextArea 焦点描边 on fillBase 底", 3.0f);
                assertContrast(focusInk(), theme().getFillBlank(), tn + " AstTextArea 焦点描边 on 白底", 3.0f);
                // Wave3 ⑥ N1：默认描边（controlBorder token，1.4.11 ≥3:1）
                assertContrast(theme().getControlBorder(), theme().getFillBlank(),
                        tn + " AstTextArea 默认描边 on 白底 (1.4.11)", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTaBorderTheme);
        }
        assert savedTaBorderTheme.equals(theme().getName()) : "AstTextArea 非文字矩阵后主题现场应恢复";

        // ---- 禁用描边 token 化回归（缺陷 2026-12-26 B2：禁用边框硬编码 light 字面值 #E4E7ED，
        //      dark 下成为刺眼浅边框）。WCAG 1.4.11 豁免禁用控件的对比度，但豁免 ≠ 允许色值错误：
        //      暗色禁用描边必须等于 borderLight token（#414243），浅色仍为 #E4E7ED。
        final Throwable[] taDisErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                for (String tn : new String[]{"element-light", "element-dark"}) {
                    String saved = theme().getName();
                    try {
                        org.swelement.core.theme.ThemeManager.setCurrent(tn);
                        AstTextArea dta = new AstTextArea("禁用", 3, 20);
                        dta.setSize(dta.getPreferredSize());
                        dta.setEnabled(false);
                        java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                                dta.getWidth(), dta.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        Graphics2D dg = dimg.createGraphics();
                        try { dta.paint(dg); } finally { dg.dispose(); }
                        Color expBorder = theme().getBorderLight();
                        // 左缘探针：直边段描边落在 x=0..2（含半像素覆盖），取最接近 borderLight 的墨
                        Color best = null;
                        int bestD = Integer.MAX_VALUE;
                        for (int x = 0; x <= 2; x++) {
                            for (int y = dta.getHeight() / 3; y < dta.getHeight() * 2 / 3; y++) {
                                Color px = new Color(dimg.getRGB(x, y), true);
                                if (px.getAlpha() < 60) continue;
                                int d = Math.abs(px.getRed() - expBorder.getRed())
                                        + Math.abs(px.getGreen() - expBorder.getGreen())
                                        + Math.abs(px.getBlue() - expBorder.getBlue());
                                if (d < bestD) { bestD = d; best = px; }
                            }
                        }
                        assert best != null && bestD <= 30
                                : tn + " 禁用描边应为 borderLight(" + expBorder + "), got "
                                  + (best == null ? "无边框墨" : best.toString());
                    } finally {
                        org.swelement.core.theme.ThemeManager.setCurrent(saved);
                    }
                }
            } catch (Throwable t) { taDisErr[0] = t; }
        }}); } catch (Throwable t) { taDisErr[0] = t; }
        if (taDisErr[0] != null) throw new RuntimeException(taDisErr[0]);

        // 批二（2026-11-05）：addChangeListener + setValidator（TextFieldSupport 共享实现）
        final Throwable[] ta2Err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                AstTextArea ta = new AstTextArea("", 3, 20);
                final java.util.List<String> got = new java.util.ArrayList<String>();
                final java.util.function.Consumer<String> cl = new java.util.function.Consumer<String>() {
                    public void accept(String s) { got.add(s); }
                };
                ta.addChangeListener(cl);
                ta.setText("hello");
                ta.area.append("!");   // Document 事件同路（append 无门面）
                assert got.size() >= 2 && "hello!".equals(got.get(got.size() - 1))
                        : "变更监听应触发且末值为 hello!, got " + got;
                ta.setValidator(new java.util.function.Function<String, String>() {
                    public String apply(String s) { return s.length() > 5 ? "过长" : null; }
                });
                assert !ta.validateNow() && "过长".equals(ta.getValidationError())
                        : "validateNow 失败应带回消息";
                ta.setText("ok");
                assert ta.validateNow() && ta.getValidationError() == null : "合法应通过";
                ta.removeChangeListener(cl);
                int before = got.size();
                ta.setText("more");
                assert got.size() == before : "remove 后不再触发";
                boolean taT = false;
                try { ta.addChangeListener(null); } catch (IllegalArgumentException e) { taT = true; }
                assert taT : "null 监听应 IAE";
            } catch (Throwable t) { ta2Err[0] = t; }
        }}); } catch (Throwable t) { ta2Err[0] = t; }
        if (ta2Err[0] != null) throw new RuntimeException(ta2Err[0]);

        // ---- 叶子悬停接力（2026-11-28）：光标落在文本区上 hover 描边不得消失 ----
        // JDK 只把 mouse enter/exit 发给最深叶子、不发给祖先：监听挂在外层与 scroll 上时，光标进入
        // 内层 area 即 EXITED（hover→0），hover 描边在文本区上从不出现。按真实派发语义（外层 EXITED
        // + area ENTERED）验证 hover 进度保持 1；area EXITED 且无后继进入回落为 0。
        {
            AstTextArea rt = new AstTextArea("接力", 3, 12);
            org.swelement.core.Animator.setAnimationsEnabled(false);   // 直接落终值：断言确定性
            try {
                long ht = System.currentTimeMillis();
                rt.dispatchEvent(new java.awt.event.MouseEvent(rt, java.awt.event.MouseEvent.MOUSE_ENTERED, ht, 0, 2, 2, 0, false));
                assert rt.anim.getProgress("hover") == 1f : "悬停外框应淡入 hover";
                rt.dispatchEvent(new java.awt.event.MouseEvent(rt, java.awt.event.MouseEvent.MOUSE_EXITED, ht, 0, 2, 2, 0, false));
                rt.area.dispatchEvent(new java.awt.event.MouseEvent(rt.area, java.awt.event.MouseEvent.MOUSE_ENTERED, ht, 0, 5, 5, 0, false));
                assert rt.anim.getProgress("hover") == 1f
                        : "光标落在文本区上应保持 hover, progress=" + rt.anim.getProgress("hover");
                rt.area.dispatchEvent(new java.awt.event.MouseEvent(rt.area, java.awt.event.MouseEvent.MOUSE_EXITED, ht, 0, 5, 5, 0, false));
                assert rt.anim.getProgress("hover") == 0f
                        : "离开文本域后 hover 应回落, progress=" + rt.anim.getProgress("hover");
            } finally { org.swelement.core.Animator.setAnimationsEnabled(true); }
        }

        // ---- A1（2026-11-08）：焦点直达内层 + hasFocus 镜像 + Tab 停靠（T1 同配方直连）----
        final Throwable[] taA1Err = {null};
        final javax.swing.JFrame[] taA1f = {null};
        try {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                javax.swing.JFrame f = new javax.swing.JFrame("A1 ta");
                f.setSize(400, 160); f.setLayout(new java.awt.FlowLayout());
                f.add(new AstTextArea("A1", 3, 12)); f.setVisible(true);
                taA1f[0] = f;
                // ① 外层 requestFocusInWindow → 焦点应直达内层 area（外层自聚焦即失败）
                ((java.awt.Container) f.getContentPane()).getComponent(0).requestFocusInWindow();
            }}); } catch (Throwable t) { taA1Err[0] = t; }
            if (taA1Err[0] != null) throw new RuntimeException(taA1Err[0]);
            // 焦点授予是异步的（原生窗口获焦事件排队），非 EDT 条件等待至内层获焦（EDT 空闲可派发）
            AwaitUtil.edtAwait(() -> {
                javax.swing.text.JTextComponent inner = innerText((java.awt.Container)
                        ((java.awt.Container) taA1f[0].getContentPane()).getComponent(0));
                return inner != null && inner.isFocusOwner();
            }, 3000, "AstTextArea 焦点直达内层 area");
            // ② hasFocus 镜像；真实焦点宿主经 KFM 查询（isFocusOwner 已覆写为镜像内层，T1 配方）
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                java.awt.Container outer = (java.awt.Container) ((java.awt.Container) taA1f[0].getContentPane()).getComponent(0);
                javax.swing.text.JTextComponent inner = innerText(outer);
                assert inner.isFocusOwner() : "requestFocusInWindow 应直达内层 area";
                assert java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() != outer
                        : "外层不应成为焦点宿主";
                assert outer.hasFocus() : "hasFocus() 应镜像内层";
            }}); } catch (Throwable t) { taA1Err[0] = t; }
            if (taA1Err[0] != null) throw new RuntimeException(taA1Err[0]);
            // ③ Tab 停靠点：外层不在循环、内层在（FocusTraversalPolicy 离屏推导；
            //    焦点循环根是窗体本身——contentPane 非循环根，其 getFocusTraversalPolicy() 为 null）
            {
                java.awt.Container cycleRoot = taA1f[0];
                java.awt.FocusTraversalPolicy p = cycleRoot.getFocusTraversalPolicy();
                java.util.Set<java.awt.Component> fwd = new java.util.HashSet<java.awt.Component>();
                java.awt.Component c = p.getDefaultComponent(cycleRoot);
                for (int i = 0; i < 24 && c != null; i++) {
                    fwd.add(c);
                    c = p.getComponentAfter(cycleRoot, c);
                }
                java.awt.Container outer = (java.awt.Container) ((java.awt.Container) taA1f[0].getContentPane()).getComponent(0);
                assert !fwd.contains(outer) : "AstTextArea 外层容器不应是 Tab 停靠点";
                assert fwd.contains(innerText(outer)) : "AstTextArea 内层 area 应是 Tab 停靠点";
            }
            // ④ 点击装饰区聚焦（批次A清理③ 3.2，AstInput A1 ④ 同款锚点模板）：同一适配器 m 双挂——
            //    外层（构造器 addMouseListener(m)）与 scroll（scroll.addMouseListener(m)）各一投，
            //    删任一挂接即红。判别力前提：每投前锚点按钮先夺焦、edtAwait 确认失焦，再投
            //    MOUSE_PRESSED；转发不存在时焦点仍停在锚点（edtAwait 超时即红）
            final javax.swing.JButton[] taAnchor = {null};
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                taAnchor[0] = new javax.swing.JButton("锚");
                ((java.awt.Container) taA1f[0].getContentPane()).add(taAnchor[0]);
                ((java.awt.Container) taA1f[0].getContentPane()).revalidate();
            }}); } catch (Throwable t) { taA1Err[0] = t; }
            if (taA1Err[0] != null) throw new RuntimeException(taA1Err[0]);
            {
                final AstTextArea outer = (AstTextArea) ((java.awt.Container) taA1f[0].getContentPane()).getComponent(0);
                final javax.swing.text.JTextComponent inner = innerText(outer);
                assert inner != null : "④ 前置：内层 area 应在";
                final java.awt.Component[] targets = {outer, outer.scroll};
                final String[] names = {"外层", "scroll"};
                for (int k = 0; k < targets.length; k++) {
                    final java.awt.Component tgt = targets[k];
                    final String nm = names[k];
                    try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        taAnchor[0].requestFocusInWindow();
                    }}); } catch (Throwable t) { taA1Err[0] = t; }
                    if (taA1Err[0] != null) throw new RuntimeException(taA1Err[0]);
                    AwaitUtil.edtAwait(() -> !inner.isFocusOwner(), 3000,
                            "④ 前置失败（" + nm + "）：锚点按钮未能取走焦点（area 仍持有）");
                    try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        tgt.dispatchEvent(new MouseEvent(tgt, MouseEvent.MOUSE_PRESSED,
                                System.currentTimeMillis(), 0, 2, 2, 1, false, MouseEvent.BUTTON1));
                    }}); } catch (Throwable t) { taA1Err[0] = t; }
                    if (taA1Err[0] != null) throw new RuntimeException(taA1Err[0]);
                    AwaitUtil.edtAwait(() -> inner.isFocusOwner(), 3000,
                            "④ 点击" + nm + "装饰区应聚焦内层 area");
                }
            }
        } finally {
            // 任一断言失败也要 dispose 窗体（可见窗体会挂住 EDT 非守护线程）
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { taA1f[0].dispose(); }}); }
            catch (Throwable ignore) {}
        }

        // ---- W12-T1（2026-11-15）：setMaxLength（DocumentFilter+字数统计）+ setEditable ----
        // 最大长度：setText 8 字符 → 截为 5 + 计数标签出现（SOUTH 右对齐 "5/5"）
        AstTextArea ta5 = new AstTextArea("限长", 3, 20);
        ta5.setMaxLength(5);
        ta5.setText("12345678");
        assert ta5.getText().length() == 5
                : "W12-T1 超限输入应截为 maxLength=5, got len=" + ta5.getText().length();
        assert "12345".equals(ta5.getText()) : "W12-T1 截断应保留前缀, got '" + ta5.getText() + "'";
        assert ta5.counterVisible && ta5.counterLabel != null && ta5.counterLabel.isVisible()
                : "W12-T1 setMaxLength 后计数标签应出现";
        assert "5/5".equals(ta5.counterLabel.getText())
                : "W12-T1 计数标签应同步为 5/5, got '" + ta5.counterLabel.getText() + "'";
        ta5.setText("ab");
        assert "2/5".equals(ta5.counterLabel.getText())
                : "W12-T1 计数标签应随文本变化, got '" + ta5.counterLabel.getText() + "'";
        assertContrast(theme().getTextRegular(), theme().getFillBlank(), "textarea counter");
        // 可编辑：禁编 isEditable==false + 真实键入不落字（dispatchEvent 直派 KEY_TYPED，真窗焦点授予前置）
        final Throwable[] w12TaEditErr = {null};
        final javax.swing.JFrame[] w12TaEditF = {null};
        final AstTextArea[] w12TaIn = {null};
        try {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                javax.swing.JFrame f = new javax.swing.JFrame("T1 ta editable");
                f.setSize(400, 160); f.setLayout(new java.awt.FlowLayout());
                AstTextArea et = new AstTextArea("T1 编辑", 3, 20);
                f.add(et); f.setVisible(true);
                w12TaEditF[0] = f; w12TaIn[0] = et;
                et.requestFocusInWindow();
            }}); } catch (Throwable t) { w12TaEditErr[0] = t; }
            if (w12TaEditErr[0] != null) throw new RuntimeException(w12TaEditErr[0]);
            final javax.swing.text.JTextComponent w12TaField = w12TaIn[0].area;
            AwaitUtil.edtAwait(() -> w12TaField.isFocusOwner(), 3000,
                    "W12-T1 前置：内层 area 获焦");
            // ① 可编态：KEY_TYPED 直派 → 落字（判别力前提：直派输入通道本征有效）
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                w12TaField.dispatchEvent(new KeyEvent(w12TaField, KeyEvent.KEY_TYPED,
                        System.currentTimeMillis(), 0, KeyEvent.VK_UNDEFINED, 'a'));
            }}); } catch (Throwable t) { w12TaEditErr[0] = t; }
            if (w12TaEditErr[0] != null) throw new RuntimeException(w12TaEditErr[0]);
            assert "a".equals(w12TaIn[0].getText())
                    : "W12-T1 可编态 KEY_TYPED 应落字, got '" + w12TaIn[0].getText() + "'";
            // ② 禁编：isEditable==false 且 KEY_TYPED 不落字
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                w12TaIn[0].setEditable(false);
                w12TaField.dispatchEvent(new KeyEvent(w12TaField, KeyEvent.KEY_TYPED,
                        System.currentTimeMillis(), 0, KeyEvent.VK_UNDEFINED, 'b'));
            }}); } catch (Throwable t) { w12TaEditErr[0] = t; }
            if (w12TaEditErr[0] != null) throw new RuntimeException(w12TaEditErr[0]);
            assert !w12TaIn[0].isEditable()
                    : "W12-T1 setEditable(false) 后 isEditable 应为 false";
            assert "a".equals(w12TaIn[0].getText())
                    : "W12-T1 禁编态 KEY_TYPED 不得落字, got '" + w12TaIn[0].getText() + "'";
            // ③ 恢复可编
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                w12TaIn[0].setEditable(true);
            }}); } catch (Throwable t) { w12TaEditErr[0] = t; }
            if (w12TaEditErr[0] != null) throw new RuntimeException(w12TaEditErr[0]);
            assert w12TaIn[0].isEditable() : "W12-T1 setEditable(true) 应恢复可编";
        } finally {
            // 任一断言失败也要 dispose 窗体（可见窗体会挂住 EDT 非守护线程）
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (w12TaEditF[0] != null) w12TaEditF[0].dispose();
            }}); } catch (Throwable ignore) {}
        }

        System.out.println("AstTextArea self-check OK");
    }

    /**
     * 自检入口：对 3 行 × 20 列样例执行 {@code selfCheck}。
     */
    public static void main(String[] args) {
        new AstTextArea("test", 3, 20).selfCheck();
    }

    /** A1 自检辅助：容器内首个文本组件（两级寻径——直接子级是 JScrollPane 时取其 viewport view）。 */
    private static javax.swing.text.JTextComponent innerText(java.awt.Container c) {
        for (java.awt.Component ch : c.getComponents()) {
            if (ch instanceof javax.swing.text.JTextComponent) return (javax.swing.text.JTextComponent) ch;
            if (ch instanceof JScrollPane) {
                java.awt.Component view = ((JScrollPane) ch).getViewport().getView();
                if (view instanceof javax.swing.text.JTextComponent) return (javax.swing.text.JTextComponent) view;
            }
        }
        return null;
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：文本。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.TEXT;
    }
}
