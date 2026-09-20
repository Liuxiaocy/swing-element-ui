package org.swelement.ui;

import org.swelement.core.Animator;
import org.swelement.core.AnimatedPopup;
import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.AstInteractiveComponent;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * 下拉选择组件 — Element UI Select 的 Java Swing 实现。
 * <p>
 * 支持单选/多选模式、可筛选（filterable）、下拉弹层动画、尺寸档位联动。
 * 多选时已选项以 AstTag 标签展示，支持关闭单个标签和溢出折叠（+N）。
 * 可清空：hover 时淡入手绘 ×，点击清空选择。
 * </p>
 *
 * <p>用法示例：</p>
 * <pre>{@code
 * // 单选
 * AstSelect select = new AstSelect(new String[]{"北京", "上海", "广州"});
 * select.setSelectedValue("上海");
 *
 * // 多选 + 可筛选
 * AstSelect multi = new AstSelect(true, true);
 * multi.addOption(new AstSelect.Option("选项A", "a"));
 * multi.addOption(new AstSelect.Option("选项B", "b"));
 * }</pre>
 *
 * <p>设计要点：</p>
 * <ul>
 *   <li>继承 AstAbstractComponent，实现 FormValueProvider/FormInvalidMarker 表单接口</li>
 *   <li>多选标签单行垂直居中布局（{@link TagsLayout}），宽度不足时折叠为 "+N"</li>
 *   <li>高度恒定（不随选择变化），避免弹层因宿主 resize 自行关闭</li>
 *   <li>尺寸档位：SIZE_LARGE(40) / SIZE_DEFAULT(32) / SIZE_SMALL(28)</li>
 *   <li>焦点管理：失焦/点外部/Esc 收起弹层</li>
 * </ul>
 */
public class AstSelect extends AstAbstractComponent implements FormValueProvider, FormInvalidMarker {
    /**
     * 下拉选项数据模型。
     */
    public static class Option {
        public final String label;
        public final Object value;
        public final String group;
        public final boolean disabled;

        /**
         * 创建简单选项（无分组，默认启用）。
         *
         * @param label 显示文本
         * @param value 选项值
         */
        public Option(String label, Object value) { this(label, value, null, false); }

        /**
         * 创建完整选项。
         *
         * @param label    显示文本
         * @param value    选项值
         * @param group    分组名称，null 表示不分组
         * @param disabled 是否禁用
         */
        public Option(String label, Object value, String group, boolean disabled) {
            this.label = label;
            this.value = value;
            this.group = group;
            this.disabled = disabled;
        }
    }

    private final List<Option> options = new ArrayList<>();
    private final List<Option> selected = new ArrayList<>();
    private final JTextField field;
    /**
     * 单选显示区：文字超出可用宽时省略号截断（不在组件边缘硬裁剪），完整内容经 tooltip 可见。
     * <p>右侧预留 {@link #TEXT_RESERVE_R} 间距——文字绘制右界收在 width-32，清除 × 左缘
     * width-25、箭头左缘 width-22，任何状态下文字都不得顶进 × / 箭头绘制区。</p>
     */
    private final JLabel display = new JLabel() {
        @Override
        protected void paintComponent(Graphics g) {
            String text = getText();
            if (text.isEmpty() || getWidth() <= 0) return;
            Graphics2D g2 = createGraphics(g);
            Insets in = getInsets();
            g2.setFont(getFont());
            g2.setColor(theme().getTextRegular());
            FontMetrics fm = g2.getFontMetrics();
            int maxW = Math.max(0, getWidth() - in.left - TEXT_RESERVE_R);
            String s = ellipsize(fm, text, maxW);
            g2.drawString(s, in.left, (getHeight() - fm.getHeight()) / 2f + fm.getAscent());
            g2.dispose();
        }
    };
    /** 多选标签区：单行左对齐 + 垂直居中（见 {@link TagsLayout}）。 */
    private final JPanel tagsPanel = new JPanel(new TagsLayout());
    private final JPanel center = new JPanel(new BorderLayout());
    private final AnimatedPopup popup = new AnimatedPopup();
    private final JPanel optionList = new JPanel();
    private final JScrollPane optionScroll;
    private final boolean multiple, filterable;
    private boolean popupShown, fieldFocus;
    // 可清空：hover 淡入手绘 ×（点击清空），隐藏时替换箭头 —— 不用 AstCloseButton（会与上下箭头重叠）
    private boolean hovering;
    private boolean invalid = false;

    /** 标签间距 / 标签区左、右留白 / 右侧（箭头 + 清空 ×）预留宽度。 */
    private static final int TAG_GAP = 4, TAGS_PAD_L = 12, TAGS_PAD_R = 4, TAGS_RESERVED_R = 28;
    /** 单选显示文字与右侧（箭头 / 清空 ×）的间距：文字右界收在 width-32，× 左缘 width-24（半臂 5+圆帽，评审轻微-3），净距 8px。 */
    private static final int TEXT_RESERVE_R = 20;
    /** 多选 + 可筛选时给输入框预留的最小宽度。 */
    private static final int FIELD_MIN_W = 80;
    /**
     * 默认宽度（px）。三档字号统一到 14/16/18 后，默认档标签宽 62px，
     * 显示区需容纳 3 个标签（3×66=198）再叠加左/右留白与右侧预留区 → 248。
     */
    private static final int DEFAULT_W = 248;
    /** 多选 + 可筛选时，承载「标签 + 输入框」的那一行（否则为 null）。 */
    private JPanel tagRow;
    /** 因宽度不足被折叠的标签数；&gt; 0 时末尾显示 “+N” 指示标签。 */
    private int hiddenTags = 0;
    /** 上次据以计算可见标签数的宽度（宽度变化时重算）。 */
    private int laidOutW = -1;
    /** 下拉最多显示多少行，超出则滚动（避免选项很多时弹层高于屏幕）。 */
    private static final int MAX_VISIBLE_ROWS = 6;
    /** OptionRow 固定行高（与 {@link OptionRow} 的首选高一致，供弹层限高用）。 */
    private static final int ROW_H = 32;

    // --- 尺寸档位（对齐 Element UI，与 AstInput 一致）---
    public static final int SIZE_LARGE = 0, SIZE_DEFAULT = 1, SIZE_SMALL = 2;
    private static final int[] TIER_HEIGHT = {40, 32, 28};
    private Font tierFont(int t) {
        return t == SIZE_LARGE ? theme().getFontBase() : theme().getFontSmall();
    }

    // ---- mac 密度分支（isMacStyle=true 时覆盖 tier 高度/圆角；非 mac 逐像素零变化）----
    /** mac 控件高度（覆盖各尺寸档位高度，统一 28）。 */
    private static final int MAC_HEIGHT = 28;
    /** mac 选择框圆角（覆盖非 mac 硬编码 8px）。 */
    private static final int MAC_RADIUS = 6;
    /** 档位 → 多选标签尺寸：档位越高标签越大，小档位统一取 SMALL 以免撑破输入框高度。 */
    private static final int[] TIER_TAG = {AstTag.SIZE_DEFAULT, AstTag.SIZE_SMALL, AstTag.SIZE_SMALL};
    /** 多选已选项标签配色：INFO + light（浅灰底深灰字，与输入框白底协调且对比度达标）。 */
    private static final int TAG_TYPE = AstTag.INFO, TAG_EFFECT = AstTag.EFFECT_LIGHT;
    private int tier = SIZE_DEFAULT;

    /**
     * 初始化组件：注册箭头旋转和清空按钮动画通道。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register("arrow", theme().getAnimBase(), Easing::easeInOut);
        anim.register("clear", theme().getAnimFast(), Easing::easeInOut);
    }

    /**
     * 创建下拉选择组件。
     *
     * @param multiple   是否多选模式
     * @param filterable 是否支持筛选（输入框过滤选项）
     */
    public AstSelect(boolean multiple, boolean filterable) {
        this.multiple = multiple;
        this.filterable = filterable;
        setLayout(new BorderLayout());
        setPreferredSize(new Dimension(DEFAULT_W, 40));

        field = filterable ? new JTextField() : null;
        center.setOpaque(false);
        // tagsPanel 必须设为透明：JPanel 默认 opaque=true，会用 LAF 默认灰底绘制，
        // 于是多选框上方出现一条灰色遮盖，加了标签后整条标签区都是灰的。
        // （center / field / display / east / optionList 早已设过，唯独漏了 tagsPanel。）
        tagsPanel.setOpaque(false);
        tagsPanel.setBorder(new EmptyBorder(0, TAGS_PAD_L, 0, TAGS_PAD_R));
        if (multiple) {
            // 标签占满 center 的整高，由 TagsLayout 把**单行**标签垂直居中
            // （原先放 NORTH，标签贴顶、下方留白，即“标签没在框里居中”）。
            center.add(tagsPanel, BorderLayout.CENTER);
        }
        if (filterable) {
            field.setOpaque(false);
            // 右侧同样预留 × / 箭头间距：输入文本在 inset 内滚动，任何状态下不顶进 × / 箭头绘制区
            field.setBorder(new EmptyBorder(0, multiple ? 6 : 12, 0, TEXT_RESERVE_R));
            field.setFont(theme().getFontBase());
            field.addFocusListener(new FocusAdapter() {
                public void focusGained(FocusEvent e) { fieldFocus = true; repaint(); }
                public void focusLost(FocusEvent e) { fieldFocus = false; repaint(); }
            });
            if (multiple) {
                // 多选 + 可筛选：标签与输入框同排（标签取自身首选宽，输入框吃剩余宽度）
                JPanel row = new JPanel(new BorderLayout());
                row.setOpaque(false);
                center.remove(tagsPanel);
                row.add(tagsPanel, BorderLayout.WEST);
                row.add(field, BorderLayout.CENTER);
                center.add(row, BorderLayout.CENTER);
                tagRow = row;
            } else {
                center.add(field, BorderLayout.CENTER);
            }
        } else {
            display.setOpaque(false);
            display.setBorder(new EmptyBorder(0, multiple ? 6 : 12, 0, 0));
            display.setFont(theme().getFontBase());
            if (!multiple) center.add(display, BorderLayout.CENTER);
        }
        applyTier();
        add(center, BorderLayout.CENTER);

        // 可清空：hover 淡入手绘 ×（点击清空），隐藏时替换箭头 —— 不用 AstCloseButton（避免与箭头重叠）
        JPanel east = new JPanel(new GridBagLayout());
        east.setOpaque(false);
        east.setBorder(new EmptyBorder(0, 4, 0, 8));
        add(east, BorderLayout.EAST);

        MouseAdapter hoverM = new MouseAdapter() {
            public void mouseEntered(MouseEvent e) {
                hovering = true;
                updateClear();
            }
            public void mouseExited(MouseEvent e)  {
                hovering = false;
                updateClear();
            }
        };
        addMouseListener(hoverM); display.addMouseListener(hoverM); tagsPanel.addMouseListener(hoverM); east.addMouseListener(hoverM);
        if (field != null) field.addMouseListener(hoverM);
        // 统一按下处理：命中 × 清空，否则展开下拉。所有区域经坐标转换后走同一 handlePress
        //（避免 AstCloseButton 与箭头重叠：事件不会被重复 toggle，也不会点不到）。
        installPress(this);
        installPress(east);
        installPress(display);
        installPress(tagsPanel);
        if (field != null) installPress(field);
        installFocusDismiss();

        optionList.setOpaque(false);
        optionList.setLayout(new BoxLayout(optionList, BoxLayout.Y_AXIS));
        // 选项多时弹层纵向滚动，而不是一直长高（长到比屏幕还高就没法用了）——
        // 做法与 AstInput 的建议弹层一致。
        optionScroll = new JScrollPane(optionList);
        optionScroll.setBorder(null);
        optionScroll.setOpaque(false);
        optionScroll.getViewport().setOpaque(false);
        optionScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        optionScroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        optionScroll.getVerticalScrollBar().setUnitIncrement(ROW_H);
        // 弹层内容区与边缘留白（对齐 Element Plus el-select-dropdown 的 padding: 6px 0）：
        // 上下 6px 空白，选项文字不贴弹层边缘。左/右为 0 —— 选项行自带 12px 左内距。
        popup.getContent().setBorder(new EmptyBorder(6, 0, 6, 0));
        popup.getContent().add(optionScroll, BorderLayout.CENTER);
        popup.setDismissListener(() -> {
            if (popupShown) {
                popupShown = false;
                anim.goTo("arrow", 0f);
                repaint();
            }
        });
    }

    /**
     * 设置尺寸档位（对齐 Element UI）：高度 40/32/28，档位联动字体与清空按钮尺寸。
     *
     * @param t 尺寸档位（large / default / small）
     */
    public void setSize(int t) {
        if (t < SIZE_LARGE || t > SIZE_SMALL) throw new IllegalArgumentException("invalid size tier: " + t);
        this.tier = t;
        applyTier();
        revalidate();
        repaint();
    }

    /**
     * 应用当前尺寸档位：设置字体大小和标签尺寸。
     */
    private void applyTier() {
        if (display != null) display.setFont(tierFont(tier));
        if (field != null) field.setFont(tierFont(tier));
        // AstTag 按自身 size 档位取字号，改档位而非 setFont（setFont 对自绘标签无效）
        for (Component c : tagsPanel.getComponents()) {
            if (c instanceof AstTag) ((AstTag) c).setSize(TIER_TAG[tier]);
        }
    }

    /** 启用/禁用联动到多选标签：禁用态标签灰化且 × 不可点（由 AstTag.setEnabled 处理）。 */
    @Override
    public void setEnabled(boolean en) {
        super.setEnabled(en);
        if (tagsPanel != null) {
            for (Component c : tagsPanel.getComponents()) c.setEnabled(en);
            updateClear();
        }
    }

    /**
     * 高度恒为当前档位高度。
     * <p>
     * <b>关键</b>：多选时标签区恒为**单行**（放不下的折叠成 “+N”，见 {@link #updateDisplay()}），
     * 所以高度不会随选择变化。这一点必须成立 —— 弹层挂了「宿主 resize 即关闭」监听
     * （{@code AnimatedPopup.installContextWatchers()} 的 {@code componentResized → dismiss}），
     * 一旦首次选中导致高度变化，刚打开的下拉就会被自己关掉：这正是
     * 「空选择时第一次选择弹层自动收起、第二次以后不再收起」的成因。
     */
    @Override
    public Dimension getPreferredSize() {
        Dimension d = super.getPreferredSize();
        d.height = theme().isMacStyle() ? MAC_HEIGHT : TIER_HEIGHT[tier];
        return d;
    }

    /**
     * 最小尺寸：宽度可压缩，高度不低于首选高度（档位 40/32/28、mac 28 不压缩）。
     * <p>默认最小尺寸由内部布局推导（实测高度 0），父容器高度不足或新增组件时
     * 下拉框会被整体压扁（触发框/标签区/清空钮全部错位）。这里钉住高度 = 首选高度；
     * 弹层「宿主 resize 即关」语义不依赖最小高度，多选标签溢出仍由 “+N” 折叠消化。</p>
     *
     * @return 最小尺寸（宽度可压缩，高度恒为首选高度）
     */
    @Override
    public Dimension getMinimumSize() {
        return new Dimension(super.getMinimumSize().width, getPreferredSize().height);
    }

    /** 宽度变化时重算可见标签数与 “+N”（变窄要折叠，变宽要把折叠的放回来）。 */
    @Override
    public void doLayout() {
        if (multiple && getWidth() > 0 && getWidth() != laidOutW) {
            laidOutW = getWidth();
            updateDisplay();
        }
        super.doLayout();
        layoutTagsNow();
    }

    /**
     * 同步把标签区排好。
     * <p>
     * {@link #updateDisplay()} 会重建标签组件，但它触发的 {@code revalidate()} 是**异步**的
     * （要等下一轮事件循环才会验证），而当前这一帧的 {@code doLayout()} 已经过了那段；
     * 不等它的话本帧标签的尺寸/位置仍是 0×0（自检里立刻读就是 0）。
     * 手动把 {@code center → (row) → tagsPanel} 这一小段链走完即可，代价极低。
     */
    private void layoutTagsNow() {
        if (!multiple) return;
        center.doLayout();
        if (tagRow != null) tagRow.doLayout();
        tagsPanel.doLayout();
    }

    /**
     * 便捷构造：单选、不可筛选、以标签文本为选项值。
     *
     * @param labels 标签数组
     */
    public AstSelect(String[] labels) {
        this(false, false);
        for (String s : labels) addOption(new Option(s, s));
    }

    /**
     * 按值选中选项（Object.equals），适用于单选模式。
     *
     * @param value 要选中的值
     */
    public void setSelectedValue(Object value) {
        selected.clear();
        if (value != null) {
            for (Option o : options) {
                if (value.equals(o.value)) { selected.add(o); break; }
            }
        }
        updateDisplay();
    }

    /**
     * 获取当前选中项的值（单选模式返回第一个选中项的值）。
     *
     * @return 选中值，无选中时返回 null
     */
    public Object getSelectedValue() {
        return selected.isEmpty() ? null : selected.get(0).value;
    }

    /**
     * 按索引选中选项。
     *
     * @param i 选项索引
     */
    public void setSelectedIndex(int i) {
        selected.clear();
        if (i >= 0 && i < options.size()) selected.add(options.get(i));
        updateDisplay();
    }

    /**
     * @return 当前选中项的索引，无选中时返回 -1
     */
    public int getSelectedIndex() {
        if (selected.isEmpty()) return -1;
        return options.indexOf(selected.get(0));
    }

    /**
     * 添加一个选项。
     *
     * @param o 选项
     */
    public void addOption(Option o) { options.add(o); }

    /**
     * @return 当前已选选项列表的副本
     */
    public List<Option> getSelected() { return new ArrayList<>(selected); }

    /**
     * 清除所有选中项。
     */
    public void clearSelection() { selected.clear(); updateDisplay(); }

    /**
     * @return 所有选项列表的副本
     */
    public List<Option> getOptions() { return new ArrayList<>(options); }

    @Override public String getFormValue() {
        if (multiple) {
            StringBuilder sb = new StringBuilder();
            for (Option o : selected) { if (sb.length() > 0) sb.append(","); sb.append(o.value); }
            return sb.toString();
        }
        Object v = getSelectedValue();
        return v == null ? "" : String.valueOf(v);
    }
    @Override public void setFormValue(String v) {
        selected.clear();
        if (v != null && !v.isEmpty()) {
            for (String tok : v.split(",")) {
                for (Option o : options) if (String.valueOf(o.value).equals(tok.trim())) { selected.add(o); break; }
            }
        }
        updateDisplay();
    }
    @Override public void setInvalid(boolean inv) { this.invalid = inv; repaint(); }

    /**
     * 当前多选标签（按已选顺序）。
     * <p>
     * <b>注意</b>：包含末尾的 “+N” 指示标签（若有），因为它同样是 {@link AstTag}。
     * 判定「真实已选标签数」请用 {@link #getSelectedValue()} 或
     * {@code getTags().size() - (getHiddenTagCount() > 0 ? 1 : 0) + getHiddenTagCount()}。
     * 测试与自检用。
     */
    List<AstTag> getTags() {
        List<AstTag> out = new ArrayList<>();
        for (Component c : tagsPanel.getComponents()) {
            if (c instanceof AstTag) out.add((AstTag) c);
        }
        return out;
    }

    /**
     * 判断标签是否匹配筛选条件（忽略大小写）。
     *
     * @param label  选项标签
     * @param filter 筛选关键词
     * @return 是否匹配
     */
    static boolean matches(String label, String filter) {
        return label.toLowerCase().contains(filter.toLowerCase());
    }

    /**
     * 省略号截断（项目统一公式，同 AstBreadcrumb.clip）：文本超出 maxW 时以 …（U+2026）结尾。
     * <p>绘制与自检共用本方法，避免「绘制一套算法、断言一套算法」漂移。</p>
     *
     * @param fm   字体度量
     * @param text 原始文本
     * @param maxW 最大可用宽度（像素）
     * @return 截断后的文本
     */
    static String ellipsize(FontMetrics fm, String text, int maxW) {
        if (fm.stringWidth(text) <= maxW) return text;
        String ell = "\u2026";
        int ellW = fm.stringWidth(ell);
        if (maxW <= ellW) return ell;
        String t = text;
        while (t.length() > 0 && fm.stringWidth(t) + ellW > maxW) t = t.substring(0, t.length() - 1);
        return t + ell;
    }

    /**
     * 清空单选选择（对应手绘 × 的点击行为）。
     * <p>
     * <b>只清数据，组件必须留在原地</b>：本回调不得做任何组件树操作（remove/dispose/reparent）。
     * 清的数据包括可筛选输入框的展示文本——它同属已选值的展示，漏掉会造成
     * 「点了 × 值已空、框里仍显示旧选中项」的清空不完整。
     */
    private void clearOnClick() {
        if (multiple) return;
        selected.clear();
        if (field != null) field.setText("");
        updateDisplay();
        rebuildList(null);
        repaint();
    }

    /** 命中测试：给定组件坐标，是否落在可清空 ×（区分于展开箭头）区域内。 */
    /**
     * 命中测试：给定组件坐标，是否落在可清空 × 区域内。
     *
     * @param x 组件 x 坐标
     * @param y 组件 y 坐标
     * @return 是否命中清空按钮
     */
    boolean isClearHit(int x, int y) {
        if (multiple || selected.isEmpty() || !isEnabled()) return false;
        if (anim.getProgress("clear") < 0.5f) return false;
        float cx = getWidth() - 18f, cy = getHeight() / 2f;
        // 评审批 D S-14 热区：命中半径 7→10（命中区直径 14→20，≥ 视觉 × 尺寸）
        return Math.hypot(x - cx, y - cy) <= 10;
    }

    /** 统一的按下处理：命中 × 则清空，否则展开下拉。 */
    /**
     * 统一的按下处理：命中 × 则清空，否则展开下拉。
     *
     * @param x 组件 x 坐标
     * @param y 组件 y 坐标
     */
    private void handlePress(int x, int y) {
        if (!isEnabled()) return;
        if (isClearHit(x, y)) clearOnClick();
        else togglePopup();
    }

    /** 给指定子区域安装统一按下监听：坐标转换到 AstSelect 后再走 handlePress。 */
    /**
     * 给指定子区域安装统一按下监听：坐标转换到 AstSelect 后再走 handlePress。
     *
     * @param c 要安装监听的组件
     */
    private void installPress(Component c) {
        c.addMouseListener(new MouseAdapter() {
            public void mousePressed(MouseEvent e) {
                Point p = (c == AstSelect.this) ? e.getPoint()
                        : SwingUtilities.convertPoint(c, e.getPoint(), AstSelect.this);
                handlePress(p.x, p.y);
            }
        });
    }

    /**
     * 更新清空按钮（手绘 ×）的淡入动画进度。
     */
    private void updateClear() {
        float target = (!multiple && !selected.isEmpty() && hovering && isEnabled()) ? 1f : 0f;
        anim.get("clear").go(anim.getProgress("clear"), target, this::repaint);
    }

    /**
     * 切换下拉弹层显示/隐藏状态。
     */
    private void togglePopup() {
        if (popupShown) hidePopup();
        else showPopup();
    }

    /**
     * 收起下拉。
     * <p>
     * <b>多选模式不会在选择项时调用它</b> —— 按用户要求，多选只在「失焦 / 点击弹层外部 / Esc」
     * 时才收起（单选仍在选中后立即收起）。
     */
    private void hidePopup() {
        if (!popupShown) return;
        popup.setVisible(false);
        popupShown = false;
        anim.goTo("arrow", 0f);
        repaint();
    }

    /**
     * 展开下拉弹层：重建选项列表，播放箭头动画。
     */
    private void showPopup() {
        rebuildList(filterable ? field.getText() : null);
        popup.getContent().setPreferredSize(new Dimension(Math.max(180, getWidth()),
                popup.getContent().getPreferredSize().height));
        popup.show(this, 0, getHeight());
        popupShown = true;
        anim.goTo("arrow", 1f);
        repaint();
    }

    /**
     * 焦点离开「选择框 + 弹层」整体时才收起下拉。
     * <p>
     * 必须把「弹层内的焦点」也算作仍在组件内：选项行在另一个窗口里，
     * 若只判断选择框自身，点一下选项就会把下拉关掉。
     */
    private void installFocusDismiss() {
        setFocusable(true);
        addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent e) {
                if (e.isTemporary()) return;
                // 焦点可能落到弹层里的选项行，延后一拍再判断最终焦点归属
                SwingUtilities.invokeLater(() -> {
                    if (!popupShown) return;
                    Component fo = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
                    if (isWithin(fo, AstSelect.this) || isWithin(fo, popup.getContent())) return;
                    hidePopup();
                });
            }
        });
        // Esc 收起（键盘可达性；不做焦点环，按项目约定）
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke("ESCAPE"), "astselect-close");
        getActionMap().put("astselect-close", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { hidePopup(); }
        });
    }

    /** 沿父链判断 c 是否在 root 之内（含 c == root）。 */
    /**
     * 沿父链判断组件 c 是否在 root 之内（含 c == root）。
     *
     * @param c    要判断的组件
     * @param root 根组件
     * @return 是否在 root 之内
     */
    private static boolean isWithin(Component c, Component root) {
        for (Component p = c; p != null; p = p.getParent()) if (p == root) return true;
        return false;
    }

    /**
     * 重建选项列表：按筛选条件过滤，支持分组标题，无匹配时显示"无匹配数据"。
     *
     * @param filter 筛选关键词，null 或空表示不过滤
     */
    private void rebuildList(String filter) {
        optionList.removeAll();
        String lastGroup = null;
        for (Option o : options) {
            if (filter != null && !filter.isEmpty() && !matches(o.label, filter)) continue;
            if (o.group != null && !o.group.equals(lastGroup)) {
                lastGroup = o.group;
                JLabel g = new JLabel(o.group);
                g.setForeground(theme().getTextSecondary()); // S-1：原硬编码 0x909399 系 light 值
                g.setFont(theme().getFontSmall());
                g.setBorder(new EmptyBorder(6, 12, 4, 0));
                optionList.add(g);
            }
            optionList.add(new OptionRow(o));
        }
        if (optionList.getComponentCount() == 0) {
            JLabel empty = new JLabel("无匹配数据");
            empty.setForeground(theme().getTextSecondary()); // S-1：原硬编码 0x909399 系 light 值
            empty.setBorder(new EmptyBorder(10, 12, 10, 0));
            optionList.add(empty);
        }
        capOptionListHeight();
        optionList.revalidate();
        optionList.repaint();
    }

    /**
     * 给选项列表限高：超过 MAX_VISIBLE_ROWS 行就交给滚动条，弹层不再无限长高。
     * <p>
     * <b>限高必须加在 JScrollPane 上，而不是 optionList 上</b>：
     * 若把 optionList 的首选高强行压到 cap，viewport extent == view 首选高，
     * JScrollPane 认为「不需要滚动条」，同时 BoxLayout 会把子行压扁塞进 192px
     * （12 行 × 32px 被压成每行 16px）——即用户看到的「没有滚动条、所有项目互相堆叠」。
     * 正确做法：optionList 保持自然高度（子行首选高之和），只把「弹层里可见部分」
     * （optionScroll 的首选高）限制在 cap；这样 view 首选高 &gt; viewport extent，
     * 滚动条按 AS_NEEDED 出现，行高不再被压缩。
     */
    private void capOptionListHeight() {
        int total = 0;
        for (Component c : optionList.getComponents()) total += c.getPreferredSize().height;
        int cap = MAX_VISIBLE_ROWS * ROW_H;
        optionList.setPreferredSize(null);   // 恢复自然高度（BoxLayout 按子项累加），滚动才成立
        optionScroll.setPreferredSize(new Dimension(Math.max(180, getWidth()), Math.min(total, cap)));
    }

    /**
     * 选择一个选项：多选切换选中/取消，单选直接选中并收起弹层。
     *
     * @param o 要选择的选项
     */
    private void choose(Option o) {
        if (multiple) {
            if (selected.contains(o)) selected.remove(o);
            else selected.add(o);
        } else {
            selected.clear();
            selected.add(o);
            if (filterable) field.setText(o.label);
            popup.setVisible(false);
            popupShown = false;
            anim.goTo("arrow", 0f);
        }
        updateDisplay();
        rebuildList(null);
        repaint();
    }

    /**
     * 重建显示区。
     * <p>
     * 多选时标签**单行**排布：按当前可用宽度放入尽可能多的标签，放不下的折叠成末尾的
     * “+N” 指示标签（让用户知道还有多少项没显示），从而保证高度恒定、不会被裁掉。
     */
    private void updateDisplay() {
        tagsPanel.removeAll();
        hiddenTags = 0;
        if (multiple) {
            int avail = tagsAvailWidth();
            int used = 0, count = 0;
            for (Option o : selected) {
                AstTag t = createTag(o);
                int w = t.getPreferredSize().width;
                int remain = selected.size() - count - 1;               // 放下这个之后还剩几个
                int reserve = remain > 0 ? overflowTagWidth(remain) : 0;
                // 至少显示一个标签，避免宽度极小时整条只剩 “+N”
                if (count > 0 && used + w + TAG_GAP + reserve > avail) break;
                tagsPanel.add(t);
                used += w + TAG_GAP;
                count++;
            }
            hiddenTags = selected.size() - count;
            if (hiddenTags > 0) tagsPanel.add(createOverflowTag());
        } else {
            display.setText(selected.isEmpty() ? "" : selected.get(0).label);
            // 显示区在空间不足时会省略号截断：完整内容必须经 tooltip 可见
            display.setToolTipText(selected.isEmpty() ? null : selected.get(0).label);
        }
        tagsPanel.revalidate();
        tagsPanel.repaint();
        updateClear();
    }

    /** 标签区可用宽度（未布局时退回默认宽度）。 */
    /**
     * 计算标签区可用宽度（扣除内边距、箭头区域和筛选输入框宽度）。
     *
     * @return 可用宽度（像素）
     */
    private int tagsAvailWidth() {
        int w = getWidth() > 0 ? getWidth() : DEFAULT_W;
        int avail = w - TAGS_PAD_L - TAGS_PAD_R - TAGS_RESERVED_R;
        if (filterable && multiple) avail -= FIELD_MIN_W;      // 与筛选输入框同排，需给它留位
        return Math.max(24, avail);
    }

    /** “+N” 指示标签的首选宽度（含尾随间距，用于预留位置）。 */
    private int overflowTagWidth(int n) { return overflowTag(n).getPreferredSize().width + TAG_GAP; }

    /** 纯展示的 “+N” 指示标签（不可关闭；点击会冒泡到标签区 → 展开下拉）。 */
    private AstTag overflowTag(int n) {
        AstTag t = new AstTag("+" + n, TAG_TYPE, false);
        t.setEffect(TAG_EFFECT);
        t.setSize(TIER_TAG[tier]);
        return t;
    }

    private AstTag createOverflowTag() { return overflowTag(hiddenTags); }

    /** 当前被折叠（未显示）的标签数；> 0 时末尾有 “+N”。自检用。 */
    int getHiddenTagCount() { return hiddenTags; }

    /**
     * 构造多选已选项的标签（AstTag 可关闭）。
     *
     * <p>点击交互靠 AWT 事件重定向天然分层，无需额外命中测试：
     * <ul>
     *   <li>点 × → 事件落在 {@code AstCloseButton}（自带监听器）→ 只移除该项，不展开下拉；</li>
     *   <li>点标签主体 → AstTag 自身无鼠标监听器，事件上溯到 {@code tagsPanel} →
     *       {@link #handlePress} → 展开下拉。</li>
     * </ul>
     */
    /**
     * 构造多选已选项的标签（AstTag 可关闭）。
     * <p>
     * 点击 × → 移除该项；点击标签主体 → 事件上溯到 tagsPanel → 展开下拉。
     * </p>
     *
     * @param o 要展示的选项
     * @return 可关闭的标签组件
     */
    private AstTag createTag(Option o) {
        AstTag tag = new AstTag(o.label, TAG_TYPE, true);
        tag.setEffect(TAG_EFFECT);
        tag.setSize(TIER_TAG[tier]);
        tag.setEnabled(isEnabled());
        tag.setOnClosed(() -> {
            selected.remove(o);
            updateDisplay();
            rebuildList(null);
            repaint();
        });
        return tag;
    }

    /**
     * 多选标签区的布局：从左往右**单行**排布、**垂直居中**。
     * <p>
     * 为什么不用 {@code FlowLayout}：
     * <ol>
     *   <li>它会在宽度不足时换行，而「需要几行」在 preferred-size 阶段算不准
     *       （那一刻容器宽度还是 0 或旧值，算出来是一行）→ 容器按一行分配高度，
     *       真正布局时换出的第二行被裁掉，表现为「标签一多就看不见」；</li>
     *   <li>它的行是贴顶的，标签区被拉满高度后标签会挤在上沿
     *       （即用户反馈的「标签没居中放在多选框里」）。</li>
     * </ol>
     * 这里改为不换行 + 垂直居中；放不下的由 {@link AstSelect#updateDisplay()} 折叠成 “+N”。
     */
    /**
     * 多选标签区布局管理器：从左往右单行排布、垂直居中。
     * <p>
     * 不换行，宽度不足时由 {@link AstSelect#updateDisplay()} 折叠为 "+N"。
     * </p>
     */
    private static class TagsLayout implements LayoutManager {
        @Override public void addLayoutComponent(String name, Component comp) { }
        @Override public void removeLayoutComponent(Component comp) { }

        @Override public Dimension preferredLayoutSize(Container parent) {
            Insets in = parent.getInsets();
            int w = 0, h = 0, n = 0;
            for (Component c : parent.getComponents()) {
                Dimension d = c.getPreferredSize();
                w += d.width;
                n++;
                h = Math.max(h, d.height);
            }
            if (n > 1) w += (n - 1) * TAG_GAP;
            return new Dimension(in.left + w + in.right, in.top + h + in.bottom);
        }

        @Override public Dimension minimumLayoutSize(Container parent) {
            Insets in = parent.getInsets();
            return new Dimension(in.left + in.right, in.top + in.bottom);
        }

        @Override public void layoutContainer(Container parent) {
            Insets in = parent.getInsets();
            int inner = parent.getHeight() - in.top - in.bottom;
            int x = in.left;
            for (Component c : parent.getComponents()) {
                Dimension d = c.getPreferredSize();
                int y = in.top + Math.max(0, (inner - d.height) / 2);   // 垂直居中
                c.setBounds(x, y, d.width, d.height);
                x += d.width + TAG_GAP;
            }
        }
    }

    /**
     * 绘制选择框：圆角边框 + 箭头/清空 ×（根据动画进度切换）。
     *
     * @param g 图形上下文
     */
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        float arrowAngle = anim.getProgress("arrow");
        boolean highlighted = popupShown || fieldFocus;
        // S-1：默认边框 borderBase（light=#DCDFE6 与旧硬编码逐位一致）、禁用边框 borderLight（light=#E4E7ED 一致）
        Color border = isEnabled() ? (highlighted ? borderInk() : theme().getBorderBase()) : theme().getBorderLight();
        if (invalid) border = invalidInk();
        // S-6：非 mac 走主题圆角 token（arc=直径语义，radiusBase*2 → 半径 4px，与输入家族一致，
        // light/dark 下与旧硬编码 8 逐像素零变化）；mac 密度固定 arc 6（半径 3px）
        int radius = borderRadius();
        Shape shape = new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, radius, radius);
        // 字段底 = 主题 fillBlank（light #FFFFFF 零变化；dark 下不再白底浅字）
        g2.setColor(isEnabled() ? theme().getFillBlank() : theme().getFillBase());
        g2.fill(shape);
        g2.setColor(border);
        g2.setStroke(new BasicStroke(highlighted ? 2f : 1f));
        g2.draw(shape);

        float clearP = anim.getProgress("clear");
        float ax = getWidth() - 18f, ay = getHeight() / 2f;
        if (clearP < 0.5f) {
            Graphics2D a2 = (Graphics2D) g2.create();
            a2.rotate(Math.PI * arrowAngle, ax, ay);
            a2.setColor(theme().getTextPlaceholder()); // S-1：原硬编码 0xC0C4CC 系 light 值
            a2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            a2.drawLine(Math.round(ax - 4), Math.round(ay - 1), Math.round(ax), Math.round(ay + 2));
            a2.drawLine(Math.round(ax + 4), Math.round(ay - 1), Math.round(ax), Math.round(ay + 2));
            a2.dispose();
        } else {
            // 手绘 ×：替代 AstCloseButton（避免与上下箭头重叠、遮挡点击），随 clear 进度淡入。
            // 半臂 5（评审轻微-3）：视觉外沿 ≈ ±6px（含 2px 圆帽）与 r=10 命中区比例收敛
            //（旧半臂 3 视觉 ≈ ±4，命中是视觉的 2.4 倍，small 档上下 6px 空白也误触清空）
            int alphaInt = Math.min(255, Math.round((clearP - 0.5f) * 2f * 255f));
            Graphics2D c2 = (Graphics2D) g2.create();
            Color xInk = theme().getTextSecondary(); // S-1：原硬编码 0x909399 系 light 值
            c2.setColor(new Color(xInk.getRed(), xInk.getGreen(), xInk.getBlue(), alphaInt));
            c2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            c2.drawLine(Math.round(ax - 5), Math.round(ay - 5), Math.round(ax + 5), Math.round(ay + 5));
            c2.drawLine(Math.round(ax + 5), Math.round(ay - 5), Math.round(ax - 5), Math.round(ay + 5));
            c2.dispose();
        }

        g2.dispose();
    }

    /**
     * 边框圆角（S-6 圆角语义统一）：mac 密度风格固定 {@value #MAC_RADIUS}px（arc=直径 → 半径 3px）；
     * 非 mac 走主题圆角 token {@code radiusBase*2}（arc=直径 → 半径 4px，与 AstInput/AstButton 家族一致；
     * light/dark 下与旧硬编码 8 逐像素零变化）。
     *
     * @return 圆角直径（像素，arc 语义）
     */
    private int borderRadius() {
        return theme().isMacStyle() ? MAC_RADIUS : theme().getRadiusBase() * 2;
    }

    /**
     * 下拉选项行组件：支持 hover 高亮、选中态、禁用态。
     */
    private class OptionRow extends AstInteractiveComponent {
        private final Option option;

        OptionRow(Option o) {
            this.option = o;
            setPreferredSize(new Dimension(Math.max(180, AstSelect.this.getWidth()), 32));
            if (option.disabled) setEnabled(false);
            addMouseListener(new MouseAdapter() {
                public void mousePressed(MouseEvent e) { if (!option.disabled) choose(option); }
            });
        }

        @Override
        protected boolean isToggleMode() {
            return false;
        }

        @Override
        protected void selfCheck() {
            // 内部类，自检由外部类负责
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            if (!option.disabled) {
                // 行底渐变：fillBlank → fillBase（light 与旧 #FFFFFF→#F5F7FA 逐像素一致；dark 下随主题）
                g2.setColor(lerp(theme().getFillBlank(), theme().getFillBase(), hoverProgress()));
                g2.fillRect(0, 0, getWidth(), getHeight());
            }
            boolean isSel = selected.contains(option);
            g2.setFont(theme().getFontBase());
            g2.setColor(option.disabled ? disabledInk()
                    : (isSel ? selectedInk() : theme().getTextRegular()));
            FontMetrics fm = g2.getFontMetrics();
            String text = option.label + (multiple && isSel ? "  \u221a" : "");
            g2.drawString(text, 12, (getHeight() - fm.getHeight()) / 2f + fm.getAscent());
            g2.dispose();
        }
    }

    /**
     * 自检：验证筛选匹配、对比度、可清空、表单值、多选标签、尺寸档位、溢出折叠等。
     */

    // ==================== 颜色派生（包私有：自检用同一公式断言，避免绘制与断言两套算法漂移）====================

    /**
     * 选中项文字墨：主色沿"远离 hover 面"方向加深到 ≥ 4.5:1（AstMenu.activeInk 同族公式，
     * 对照面取 hover 渐变较暗端 fillBase——light #F5F7FA 与旧硬编码一致，达标即覆盖面板底）。
     * <p>原实现选中项文字直接用生主色：对 #F5F7FA 仅 2.59:1（light/dark）、3.74:1（mac）、
     * 3.39:1（mac-dark），全不达 AA。</p>
     */
    Color selectedInk() { return ElementTheme.ensureContrast(theme().getPrimary(), theme().getFillBase(), 4.5f); }

    /**
     * 焦点/展开描边 ink：primary 派生到对 fillBlank 面板底 ≥3.0:1（WCAG 1.4.11 非文字对比度）。
     * <p>highlighted = popupShown || fieldFocus：描边同时是焦点状态指示（2px）。
     * 禁用描边 #E4E7ED 豁免（WCAG 不要求禁用控件）。</p>
     */
    Color borderInk() { return ElementTheme.ensureContrast(theme().getPrimary(), theme().getFillBlank(), 3.0f); }

    /** invalid 描边 ink：danger 派生到对 fillBlank 面板底 ≥3.0:1（light danger 对白仅 2.90）。 */
    Color invalidInk() { return ElementTheme.ensureContrast(theme().getDanger(), theme().getFillBlank(), 3.0f); }

    /**
     * 禁用项文字墨（S-1 token 化）：light 主题保留历史值 #C0C4CC（零变化硬约束——无
     * 与之逐位相等的达标 token，fadeUntilContrast 直替会使 light 变深，故 light 不动）；
     * dark 派生 {@code fadeUntilContrast(textRegular, fillBlank, 4.5)} —— 原硬编码浅灰
     * 在深底上不可读，派生后保留"比常规文字淡"的禁用语义且 ≥4.5:1。
     */
    Color disabledInk() {
        if (!theme().isDark()) return new Color(0xC0C4CC);
        return ElementTheme.fadeUntilContrast(theme().getTextRegular(), theme().getFillBlank(), 4.5f);
    }

    @Override
    protected void selfCheck() {
        assert matches("Apple", "app");
        assert matches("Apple", "APPLE");
        assert matches("苹果", "苹");
        assert !matches("Apple", "pear");
        assert !matches("", "a");

        // 对比度（面 = fillBlank：light 与旧白底一致，dark 下随主题）
        assertContrast(theme().getTextRegular(), theme().getFillBlank(), "select text on fillBlank");

        // S-6 圆角语义：非 mac 边框圆角走主题 token（arc=直径 → radiusBase*2，light/dark=8），
        // 不再硬编码；mac 分支断言见下方 element-mac 段
        assert new AstSelect(new String[]{"圆角"}).borderRadius() == theme().getRadiusBase() * 2
                : "非 mac 选择框圆角应为 radiusBase*2, got " + new AstSelect(new String[]{"圆角"}).borderRadius();

        // S-12 行高统一：Select 选项行 32 为全库选项行基准档（Cascader/AutoComplete/Input 建议/Transfer 对齐）
        assert ROW_H == 32 : "Select 选项行高基准应为 32, got " + ROW_H;

        // 可清空：hover 淡入 ×，点击清空选择（复用 AstInput 的测试配方）。
        // 选择框必须挂在真实父容器里测：清空的契约是「只清数据，组件留在原地」——
        // 组件游离在组件树外时，本断言无法暴露「清除回调误删组件」这类回归。
        final AstSelect sel = new AstSelect(new String[]{"北京", "上海", "广州"});
        sel.setSelectedIndex(1);
        assert "上海".equals(sel.getSelectedValue());
        // 命中半径几何断言（评审批 D S-14）：清空 × 命中区直径 20（r=10），
        // 距 × 心 (w-18, h/2) 9px 内命中、11px 外不命中
        sel.anim.setProgress("clear", 1f);
        sel.setSize(200, 32);
        assert sel.isClearHit(200 - 18, 16) : "× 心必命中";
        assert sel.isClearHit(200 - 18 - 9, 16) : "距 × 心 9px 应命中（S-14 r=10）";
        assert !sel.isClearHit(200 - 18 - 11, 16) : "距 × 心 11px 不应命中（S-14 r=10）";
        sel.anim.setProgress("clear", 0f);
        final Throwable[] err = {null};
        final boolean[] frameCreated = {false};
        final Container[] afterParent = {null};
        final boolean[] afterShowing = {false};
        final JFrame[] clearHolder = {null};
        try {
            SwingUtilities.invokeAndWait(() -> {
                if (GraphicsEnvironment.isHeadless()) return;
                JPanel p = new JPanel(new BorderLayout());
                p.setBorder(new EmptyBorder(10, 10, 10, 10));
                p.add(sel, BorderLayout.NORTH);
                JFrame f = new JFrame();
                f.setContentPane(p);
                f.setSize(320, 160);
                f.setLocation(-3000, -3000);        // 屏幕外，避免自检闪窗抢焦点
                f.setVisible(true);
                f.validate();
                clearHolder[0] = f;
                frameCreated[0] = true;
                sel.dispatchEvent(new java.awt.event.MouseEvent(sel, java.awt.event.MouseEvent.MOUSE_ENTERED,
                        System.currentTimeMillis(), 0, 10, 10, 0, false));
            });
            Thread.sleep(300);
            SwingUtilities.invokeAndWait(() -> clearBtnClickForTest(sel));
            Thread.sleep(50);
            // 组件树状态必须在 dispose 前捕获——dispose 后 isShowing 恒为 false，断言会失真
            SwingUtilities.invokeAndWait(() -> { afterParent[0] = sel.getParent(); afterShowing[0] = sel.isShowing(); });
        } catch (Throwable t) { err[0] = t; }
        finally {
            try { SwingUtilities.invokeAndWait(() -> { if (clearHolder[0] != null) { clearHolder[0].dispose(); clearHolder[0] = null; } }); }
            catch (Throwable ignored) { /* 不掩盖原始断言错误 */ }
        }
        if (err[0] != null) throw new RuntimeException(err[0]);
        assert sel.getSelectedValue() == null : "clear should empty selection, got " + sel.getSelectedValue();
        if (frameCreated[0]) {
            assert afterParent[0] != null && afterShowing[0]
                    : "点击清除后选择框必须仍挂在父容器且可见（清空只清数据，组件留在原地），parent="
                      + afterParent[0] + " showing=" + afterShowing[0];
        } else {
            assert GraphicsEnvironment.isHeadless() : "clear 自检窗口应已创建";
        }

        // 可清空 ①b：filterable 单选清空必须一并清掉筛选输入框文本——
        // 展示文本同属「数据」，× 清空后框里仍留着旧值 = 清空不完整。
        final AstSelect fs = new AstSelect(false, true);
        fs.addOption(new AstSelect.Option("北京", "bj"));
        fs.addOption(new AstSelect.Option("上海", "sh"));
        final Throwable[] errF = {null};
        final String[] fieldText = {null};
        final Object[] selValF = {new Object()};
        try {
            SwingUtilities.invokeAndWait(() -> {
                fs.setSize(280, 40);
                fs.doLayout();
                fs.choose(fs.getOptions().get(0));   // 模拟下拉选中：单选可筛选时选中项文本同步进输入框
                assert "北京".equals(fs.field.getText())
                        : "前置：filterable 选中后输入框应显示北京, got '" + fs.field.getText() + "'";
                fs.dispatchEvent(new java.awt.event.MouseEvent(fs, java.awt.event.MouseEvent.MOUSE_ENTERED,
                        System.currentTimeMillis(), 0, 10, 10, 0, false));
            });
            Thread.sleep(300);
            SwingUtilities.invokeAndWait(() -> clearBtnClickForTest(fs));
            Thread.sleep(50);
            SwingUtilities.invokeAndWait(() -> { fieldText[0] = fs.field.getText(); selValF[0] = fs.getSelectedValue(); });
        } catch (Throwable t) { errF[0] = t; }
        if (errF[0] != null) throw new RuntimeException(errF[0]);
        assert selValF[0] == null : "filterable clear should empty selection, got " + selValF[0];
        assert fieldText[0].isEmpty()
                : "filterable × 清空后输入框文本必须一并清空，got '" + fieldText[0] + "'";

        // --- 窄父容器（②）：宽度收缩时文字与清除 × 的几何契约 ---
        // 项目硬规则：内容不得被截断遮挡——空间不足时省略号 + 完整内容经 tooltip 可见；
        // × 与文字必须有间距。父容器收窄后（BorderLayout NORTH 跟随收缩）长文本不得
        // 顶进 × / 箭头绘制区。
        final Throwable[] errN = {null};
        final boolean[] narrowOk = {false};
        final Rectangle[] textB = {null};
        final String[] painted = {null};
        final String[] tip = {null};
        final int[] clearLeft = {0};
        try {
            SwingUtilities.invokeAndWait(() -> {
                if (GraphicsEnvironment.isHeadless()) return;
                AstSelect nar = new AstSelect(new String[]{"一个非常非常长的城市名称字符串用来测试省略号"});
                nar.setSelectedIndex(0);
                JPanel p = new JPanel(new BorderLayout());
                p.setBorder(new EmptyBorder(10, 10, 10, 10));
                p.add(nar, BorderLayout.NORTH);
                JFrame f = new JFrame();
                f.setContentPane(p);
                f.setSize(160, 160);
                f.setLocation(-3000, -3000);
                f.setVisible(true);
                f.validate();
                try {
                    // 前置：父容器确实窄于内容首选宽（组件被收缩）
                    assert nar.getWidth() > 0 && nar.getWidth() < nar.getPreferredSize().width
                            : "前置：选择框应被窄父容器收缩, w=" + nar.getWidth()
                              + " prefW=" + nar.getPreferredSize().width;
                    textB[0] = nar.displayTextBounds();
                    painted[0] = nar.displayPaintedText();
                    tip[0] = nar.display.getToolTipText();
                    clearLeft[0] = nar.getWidth() - 25;     // × 绘制中心 width-18、臂长 7 → 左缘 width-25
                    narrowOk[0] = true;
                } finally {
                    f.dispose();
                }
            });
        } catch (Throwable t) { errN[0] = t; }
        if (errN[0] != null) throw new RuntimeException(errN[0]);
        if (narrowOk[0]) {
            assert textB[0].getMaxX() < clearLeft[0]
                    : "窄父容器下文字绘制区不得与清除 × 交叠（需有间距）：textMaxX=" + textB[0].getMaxX()
                      + " ×左缘=" + clearLeft[0];
            assert painted[0].endsWith("\u2026")
                    : "文字过长应省略号截断（不得硬裁剪遮挡），实际绘制文本='" + painted[0] + "'";
            assert tip[0] != null && tip[0].contains("省略号")
                    : "完整内容必须经 tooltip 可见，tooltip=" + tip[0];
        }

        // FormValueProvider 取值契约（单选 + 多选）
        AstSelect ss = new AstSelect(new String[]{"a", "b", "c"});
        ss.setSelectedValue("a");
        assert "a".equals(ss.getFormValue()) : "AstSelect single getFormValue, got " + ss.getFormValue();
        AstSelect ms = new AstSelect(true, false);
        ms.addOption(new AstSelect.Option("A", "a"));
        ms.addOption(new AstSelect.Option("B", "b"));
        ms.addOption(new AstSelect.Option("C", "c"));
        ms.setFormValue("a,c");
        assert "a,c".equals(ms.getFormValue()) : "AstSelect multi getFormValue, got " + ms.getFormValue();
        ms.setFormValue("");
        assert ms.getFormValue().isEmpty() : "AstSelect multi empty after setFormValue('')";

        // --- 多选：已选项用 AstTag 展示（P2.2）---
        final AstSelect mt = new AstSelect(true, false);
        mt.addOption(new AstSelect.Option("北京", "bj"));
        mt.addOption(new AstSelect.Option("上海", "sh"));
        mt.addOption(new AstSelect.Option("广州", "gz"));
        mt.setFormValue("bj,sh,gz");
        final Throwable[] err3 = {null};
        final int[] tagH = {-1, -1};
        final JFrame[] holder = {null};
        final boolean[] tagsDisabled = {false};
        try {
            SwingUtilities.invokeAndWait(() -> {
                JFrame f = new JFrame();
                JPanel p = new JPanel(new BorderLayout());
                p.add(mt);
                f.add(p);
                f.pack();
                holder[0] = f;

                // 三个已选项 → 三个 AstTag，文案与顺序一致
                List<AstTag> tags = mt.getTags();
                assert tags.size() == 3 : "3 selected -> 3 AstTag, got " + tags.size();
                assert "北京".equals(tags.get(0).getText()) && "广州".equals(tags.get(2).getText())
                        : "tag order/label mismatch, got " + tags.get(0).getText() + "..." + tags.get(2).getText();
                // 可关闭：挂载后带 AstCloseButton 子组件
                assert tags.get(0).getComponentCount() == 1 && tags.get(0).getComponent(0) instanceof AstCloseButton
                        : "closable AstTag should own an AstCloseButton, count=" + tags.get(0).getComponentCount();

                // 档位联动：LARGE 档标签 > SMALL 档标签高度
                mt.setSize(AstSelect.SIZE_LARGE);
                tagH[0] = mt.getTags().get(0).getPreferredSize().height;
                mt.setSize(AstSelect.SIZE_SMALL);
                tagH[1] = mt.getTags().get(0).getPreferredSize().height;
                mt.setSize(AstSelect.SIZE_DEFAULT);

                // 禁用联动：Select 禁用 → 标签禁用（× 灰化不可点）
                mt.setEnabled(false);
                tagsDisabled[0] = !mt.getTags().get(0).isEnabled();
                mt.setEnabled(true);

                // 点第一个标签的 × → 关闭动画结束后只移除该项（不展开下拉、不影响其余项）
                Component cb = mt.getTags().get(0).getComponent(0);
                cb.dispatchEvent(new MouseEvent(cb, MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, cb.getWidth() / 2, cb.getHeight() / 2, 1, false));
            });
            Thread.sleep(400); // 等 ~200ms 关闭动画完成
        } catch (Throwable t) { err3[0] = t; }
        finally {
            // 断言失败也必须 dispose，否则 JVM 因残留非 daemon 的 AWT 线程挂死（掩盖真实错误）
            try { SwingUtilities.invokeAndWait(() -> { if (holder[0] != null) { holder[0].dispose(); holder[0] = null; } }); }
            catch (Throwable ignored) { /* 不掩盖原始断言错误 */ }
        }
        if (err3[0] != null) throw new RuntimeException(err3[0]);
        assert tagH[0] > tagH[1] : "LARGE tier tag taller than SMALL, got " + tagH[0] + " vs " + tagH[1];
        assert tagsDisabled[0] : "disabled select should disable its tags";
        assert "sh,gz".equals(mt.getFormValue())
                : "removing first tag leaves sh,gz, got " + mt.getFormValue();
        assert mt.getTags().size() == 2 : "2 tags remain after removing one, got " + mt.getTags().size();

        // 尺寸档位（手绘 × 清空方案：Select 自身清空用首绘 ×，不含 AstCloseButton 子组件）
        AstSelect sz = new AstSelect(false, false);
        assert !hasCloseButton(sz) : "Select uses hand-drawn ×, not an AstCloseButton";
        sz.setSize(AstSelect.SIZE_SMALL);
        assert sz.getPreferredSize().height == 28 : "Select SMALL height 28, got " + sz.getPreferredSize().height;
        assert sz.getMinimumSize().height == 28 : "Select SMALL min height 28, got " + sz.getMinimumSize().height;
        sz.setSize(AstSelect.SIZE_LARGE);
        assert sz.getPreferredSize().height == 40 : "Select LARGE height 40, got " + sz.getPreferredSize().height;
        assert sz.getMinimumSize().height == 40 : "Select LARGE min height 40, got " + sz.getMinimumSize().height;
        sz.setSize(AstSelect.SIZE_DEFAULT);
        assert sz.getPreferredSize().height == 32 : "Select DEFAULT height 32, got " + sz.getPreferredSize().height;
        assert sz.getMinimumSize().height == 32 : "Select DEFAULT min height 32, got " + sz.getMinimumSize().height;
        boolean t2 = false;
        try { sz.setSize(9); } catch (IllegalArgumentException e) { t2 = true; }
        assert t2 : "Select invalid tier throws";

        // --- 多选：高度恒定 + 标签单行垂直居中 + 溢出折叠 “+N” + 选中不收起下拉 ---
        final Throwable[] err4 = {null};
        final int[] boxH = {-1, -1};            // 空选择 / 选中 3 项 的首选高度
        final int[] geo = {0, 0, 0};            // tagY / tagH / 框高
        final int[] hidden = {-1, -1};          // 显示的 AstTag 数 / 折叠数
        final boolean[] stayedOpen = {false};
        final boolean[] didGeometry = {false};
        final JFrame[] holder2 = {null};
        try {
            SwingUtilities.invokeAndWait(() -> {
                // 无显示环境（无头）下拿不到真实布局与弹层，跳过几何/交互断言
                if (GraphicsEnvironment.isHeadless()) return;

                AstSelect mp = new AstSelect(true, false);
                for (int i = 0; i < 8; i++) mp.addOption(new AstSelect.Option("选项" + i, "v" + i));
                JFrame f = new JFrame();
                JPanel p = new JPanel(new BorderLayout());
                p.setBorder(new EmptyBorder(10, 10, 10, 10));
                p.add(mp, BorderLayout.NORTH);
                f.setContentPane(p);
                 f.setSize(340, 220);        // 需宽到放得下 3 个标签，否则会折叠出 “+N” 干扰居中判定
                 // 必须可见/可显示才会建立 peer 并真正走布局；
                // setSize()+validate() 在未显示的窗口上是空操作（peer 为 null）。
                f.setLocation(-3000, -3000);        // 挪到屏幕外，避免自检时闪窗抢焦点
                f.setVisible(true);
                f.validate();
                holder2[0] = f;

                // (1) 高度不得随选择变化 —— 否则弹层会因「宿主 resize 即关闭」而自己收起来
                boxH[0] = mp.getPreferredSize().height;
                mp.setFormValue("v0,v1,v2");
                boxH[1] = mp.getPreferredSize().height;
                f.validate();

                // (2) 标签单行且垂直居中（原先放 NORTH → 贴顶）
                 List<AstTag> ts = mp.getTags();
                 // 先确认 3 个标签都没被折叠：getTags() 也包含末尾的 “+N” 指示标签，
                 // 若宽度不够会变成「2 个真标签 + “+1”」，ts.size() 仍是 3 —— 断言会因错误理由通过。
                 assert mp.getHiddenTagCount() == 0
                         : "该宽度下 3 个标签应全部显示（未折叠），实际折叠数=" + mp.getHiddenTagCount();
                 assert ts.size() == 3 : "3 个标签，实际 " + ts.size();
                AstTag t0 = ts.get(0);
                geo[0] = t0.getY();
                geo[1] = t0.getHeight();
                geo[2] = mp.getHeight();
                assert mp.getHeight() > 0 : "选择框应已被布局，实际高=" + mp.getHeight();
                assert t0.getY() == (mp.getHeight() - t0.getHeight()) / 2
                        : "标签应垂直居中：tagY=" + t0.getY() + "，tagH=" + t0.getHeight()
                          + "，框高=" + mp.getHeight();
                assert t0.getY() + t0.getHeight() <= mp.getHeight()
                        : "标签不得超出选择框底部：tag底=" + (t0.getY() + t0.getHeight())
                          + "，框高=" + mp.getHeight();

                // (2b) 灰条回归：tagsPanel 若 opaque=true，会用 LAF 灰底铺满整条标签区，
                //      在选择框白底上形成一条灰色遮盖。取「标签右侧、箭头左侧」的空白处采样：
                //      那里没有标签、也没有箭头，只可能是选择框 fillBlank 底或 LAF 灰底。
                java.awt.image.BufferedImage mImg = new java.awt.image.BufferedImage(
                        mp.getWidth(), mp.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D mg = mImg.createGraphics();
                Color fieldBg = theme().getFillBlank();
                try { mg.setColor(fieldBg); mg.fillRect(0, 0, mp.getWidth(), mp.getHeight()); mp.paint(mg); }
                finally { mg.dispose(); }
                int sx = mp.getWidth() - 34, sy = mp.getHeight() / 2;
                int sample = mImg.getRGB(sx, sy) & 0xFFFFFF;
                assert sample == (fieldBg.getRGB() & 0xFFFFFF)
                        : "标签区空白处必须是选择框 fillBlank 底（出现灰条 = 某个子容器 opaque），采样(0x"
                          + Integer.toHexString(sample) + ") @ (" + sx + "," + sy + ")";

                // (3) 多选：选中项后下拉必须仍开着（只有失焦/点外部/Esc 才收起）
                mp.togglePopup();
                assert mp.popupShown : "togglePopup 后应已展开";
                int hBefore = mp.getHeight();
                mp.choose(mp.getOptions().get(3));
                assert mp.getHeight() == hBefore
                        : "选中后选择框高度不得变化：" + hBefore + " -> " + mp.getHeight();
                stayedOpen[0] = mp.popupShown;
                mp.hidePopup();

                // (4) 宽度不足 → 折叠为末尾的 “+N”
                AstSelect nar = new AstSelect(true, false);
                for (int i = 0; i < 12; i++) {
                    nar.addOption(new AstSelect.Option("很长的选项名称" + i, "n" + i));
                }
                nar.setFormValue("n0,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,n11");
                JPanel p2 = new JPanel(new BorderLayout());
                p2.add(nar, BorderLayout.NORTH);
                f.setContentPane(p2);
                f.setSize(200, 170);
                f.validate();
                hidden[1] = nar.getHiddenTagCount();
                hidden[0] = nar.getTags().size();
                List<AstTag> nts = nar.getTags();
                assert !nts.isEmpty() : "极窄宽度下也应至少显示一个标签";
                assert nts.get(nts.size() - 1).getText().startsWith("+")
                        : "溢出时末尾应为 +N 指示标签，实际=" + nts.get(nts.size() - 1).getText();
                assert nar.getPreferredSize().height == nar.getHeight()
                        : "溢出时高度仍应为档位高度：" + nar.getPreferredSize().height
                          + " vs " + nar.getHeight();
                didGeometry[0] = true;
            });
        } catch (Throwable t) { err4[0] = t; }
        finally {
            try { SwingUtilities.invokeAndWait(() -> { if (holder2[0] != null) { holder2[0].dispose(); holder2[0] = null; } }); }
            catch (Throwable ignored) { /* 不掩盖原始断言错误 */ }
        }
        if (err4[0] != null) throw new RuntimeException(err4[0]);
        assert boxH[0] == boxH[1]
                : "多选高度不得随选择变化（否则弹层会因宿主 resize 自行关闭）："
                  + boxH[0] + " -> " + boxH[1];
        if (didGeometry[0]) {
            assert stayedOpen[0] : "多选模式选中后下拉不得收起（只有失焦/点击外部/Esc 才收起）";
            assert geo[1] > 0 && geo[0] > 0
                    : "标签应被布局到框内（tagY=" + geo[0] + ", tagH=" + geo[1] + "）";
            assert hidden[1] > 0 : "宽度不足时应折叠出 “+N”，hiddenTags=" + hidden[1];
            assert hidden[0] - 1 + hidden[1] == 12
                    : "显示的标签数（不含 +N 指示标签）+ 折叠数 应等于已选总数 12，实际 "
                      + (hidden[0] - 1) + " + " + hidden[1];
        }

        // --- 回归：选项多时弹层限高、滚动条出现、行不被压扁堆叠、下拉有 6px 上下留白 ---
        final Throwable[] err5 = {null};
        final int[] bigGeom = {-1, -1, -1};     // scrollPrefH / optionListPrefH / optionList 实际高
        final boolean[] vsbShown = {false};
        final boolean[] rowsClean = {false};
        final int[] padTB = {-1, -1};           // 弹层内容区上/下留白
        final JFrame[] holder3 = {null};
        try {
            SwingUtilities.invokeAndWait(() -> {
                if (GraphicsEnvironment.isHeadless()) return;
                AstSelect big = new AstSelect(new String[0]);
                for (int i = 0; i < 12; i++) big.addOption(new AstSelect.Option("选项" + i, "v" + i));
                JFrame f = new JFrame();
                JPanel p = new JPanel(new BorderLayout());
                p.add(big, BorderLayout.NORTH);
                f.setContentPane(p);
                f.setSize(340, 220);
                f.setLocation(-3000, -3000);
                f.setVisible(true);
                f.validate();
                holder3[0] = f;
                // 展开下拉（按下非清空区 → togglePopup → showPopup）
                big.dispatchEvent(new java.awt.event.MouseEvent(big, java.awt.event.MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 10, 10, 0, false));
                // 找到弹层里的 optionScroll
                JLayeredPane lp = f.getLayeredPane();
                JComponent pop = null;
                for (int i = 0; i < lp.getComponentCount(); i++) {
                    Component c = lp.getComponent(i);
                    if (c.getClass().getName().contains("AnimatedPopup")) { pop = (JComponent) c; break; }
                }
                if (pop == null) return;
                Container content = (Container) pop.getComponent(0);
                JScrollPane sp = null;
                for (Component c : content.getComponents()) if (c instanceof JScrollPane) sp = (JScrollPane) c;
                if (sp == null) return;
                Container list = (Container) sp.getViewport().getView();

                // (1) 限高加在 JScrollPane 上：可视高 = 6 行；列表自然高 = 12 行（滚动条件成立）
                bigGeom[0] = sp.getPreferredSize().height;
                bigGeom[1] = list.getPreferredSize().height;
                bigGeom[2] = list.getHeight();
                // (2) 滚动条出现
                vsbShown[0] = sp.getVerticalScrollBar().isVisible();
                // (3) 行不被压扁：每行 32px、自上而下依次排列、互不重叠
                int expectY = 0, ok = list.getComponentCount() > 0 ? 1 : 0;
                for (Component c : list.getComponents()) {
                    if (c.getY() != expectY || c.getHeight() != ROW_H) { ok = 0; break; }
                    expectY += ROW_H;
                }
                rowsClean[0] = ok == 1 && expectY == 12 * ROW_H;
                // (4) 弹层内容区上下留白 6px（对齐 Element Plus el-select-dropdown）
                Insets cin = content.getInsets();
                padTB[0] = cin.top;
                padTB[1] = cin.bottom;
            });
        } catch (Throwable t) { err5[0] = t; }
        finally {
            try { SwingUtilities.invokeAndWait(() -> { if (holder3[0] != null) { holder3[0].dispose(); holder3[0] = null; } }); }
            catch (Throwable ignored) { /* 不掩盖原始断言错误 */ }
        }
        if (err5[0] != null) throw new RuntimeException(err5[0]);
        if (bigGeom[0] >= 0) {
            assert bigGeom[0] == MAX_VISIBLE_ROWS * ROW_H
                    : "弹层可视高应限在 6 行，实际 scrollPrefH=" + bigGeom[0];
            assert bigGeom[1] == 12 * ROW_H
                    : "选项列表首选高应为自然高度 12 行（限高加在滚动面板上），实际=" + bigGeom[1];
            assert bigGeom[2] == 12 * ROW_H
                    : "选项列表实际高不得被压扁（堆叠回归），实际=" + bigGeom[2];
            assert vsbShown[0] : "12 个选项超出 6 行可视高，垂直滚动条应出现";
            assert rowsClean[0] : "选项行应按 32px 行高依次排列、互不重叠（堆叠回归）";
            assert padTB[0] == 6 && padTB[1] == 6
                    : "下拉弹层内容区上下留白应为 6px，实际 top=" + padTB[0] + " bottom=" + padTB[1];
        }

        // ---- mac 密度分支（element-mac）：各档位高度统一 28、圆角 6；切回原主题恢复现场 ----
        String savedMacTheme = theme().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-mac");
            assert theme().isMacStyle() : "should switch to element-mac";
            AstSelect md = new AstSelect(new String[]{"甲", "乙"});
            assert md.getPreferredSize().height == MAC_HEIGHT
                    : "mac DEFAULT height 28, got " + md.getPreferredSize().height;
            md.setSize(SIZE_LARGE);
            assert md.getPreferredSize().height == MAC_HEIGHT
                    : "mac LARGE height 28, got " + md.getPreferredSize().height;
            md.setSize(SIZE_SMALL);
            assert md.getPreferredSize().height == MAC_HEIGHT
                    : "mac SMALL height 28, got " + md.getPreferredSize().height;
            assert md.borderRadius() == MAC_RADIUS
                    : "mac 选择框圆角应为 6, got " + md.borderRadius();
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedMacTheme);
        }
        assert savedMacTheme.equals(theme().getName()) : "mac 自检应恢复原主题现场";

        // ---- 四主题对比度矩阵：选中项 primary 文字 on 白/hover 底（对绘制实际使用的色断言）----
        String savedSelTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark", "element-mac", "element-mac-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(selectedInk(), theme().getFillBase(), tn + " AstSelect 选中项文字 on hover 底");
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedSelTheme);
        }
        assert savedSelTheme.equals(theme().getName()) : "Select 对比度矩阵后主题现场应恢复";

        // ---- 四主题非文字对比度矩阵（WCAG 1.4.11 ≥3.0）：焦点/展开描边 + invalid 描边（对绘制实际使用的色断言）----
        // highlighted = popupShown || fieldFocus：描边同时是焦点状态指示 → 须 ≥3.0。
        // 禁用描边 #E4E7ED：WCAG 1.4.11 豁免禁用控件，不断言。
        String savedSelBorderTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark", "element-mac", "element-mac-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(borderInk(), theme().getFillBlank(), tn + " AstSelect 焦点/展开描边 on fillBlank", 3.0f);
                assertContrast(invalidInk(), theme().getFillBlank(), tn + " AstSelect invalid 描边 on fillBlank", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedSelBorderTheme);
        }
        assert savedSelBorderTheme.equals(theme().getName()) : "Select 非文字矩阵后主题现场应恢复";

        // ---- dark 白底回归：字段底 token 化后，深色主题下字段底像素应为 fillBlank ----
        String savedSelDarkTheme = theme().getName();
        final Throwable[] selDarkErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                for (final String dark : new String[]{"element-dark", "element-mac-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(dark);
                    assertContrast(theme().getTextRegular(), theme().getFillBlank(),
                            "AstSelect field text (" + dark + ")");
                    AstSelect dsel = new AstSelect(new String[]{"北京", "上海"});
                    dsel.setSize(dsel.getPreferredSize());
                    java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                            dsel.getWidth(), dsel.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D dgg = dimg.createGraphics();
                    try { dsel.paint(dgg); } finally { dgg.dispose(); }
                    Color dfb = theme().getFillBlank();
                    int px = dimg.getRGB(dsel.getWidth() / 3, dsel.getHeight() / 2);
                    int dSample = Math.abs(((px >> 16) & 0xFF) - dfb.getRed())
                            + Math.abs(((px >> 8) & 0xFF) - dfb.getGreen())
                            + Math.abs((px & 0xFF) - dfb.getBlue());
                    assert dSample <= 6 : dark + " 选择框底应为 fillBlank, px=" + px;
                }
            } catch (Throwable t) { selDarkErr[0] = t; }
        }}); } catch (Throwable t) { selDarkErr[0] = t; }
        org.swelement.core.theme.ThemeManager.setCurrent(savedSelDarkTheme);
        if (selDarkErr[0] != null) throw new RuntimeException(selDarkErr[0]);
        assert savedSelDarkTheme.equals(theme().getName()) : "Select dark 分支后主题现场应恢复";

        // ---- S-1 回归：边框/箭头/×/分组标题/禁用项 token 化 ----
        // 1) light 零变化证据：token 值必须与旧硬编码逐位一致（可直替的前提）
        String savedSelS1 = theme().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-light");
            assert theme().getBorderBase().getRGB() == new Color(0xDCDFE6).getRGB()
                    : "light borderBase 必须等于旧硬编码 #DCDFE6, got " + theme().getBorderBase();
            assert theme().getBorderLight().getRGB() == new Color(0xE4E7ED).getRGB()
                    : "light borderLight 必须等于旧硬编码 #E4E7ED, got " + theme().getBorderLight();
            assert theme().getTextPlaceholder().getRGB() == new Color(0xC0C4CC).getRGB()
                    : "light textPlaceholder 必须等于旧硬编码 #C0C4CC, got " + theme().getTextPlaceholder();
            assert theme().getTextSecondary().getRGB() == new Color(0x909399).getRGB()
                    : "light textSecondary 必须等于旧硬编码 #909399, got " + theme().getTextSecondary();
            assert disabledInk().getRGB() == new Color(0xC0C4CC).getRGB()
                    : "light 禁用项墨必须保留历史值 #C0C4CC（零变化）, got " + disabledInk();
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedSelS1);
        }
        assert savedSelS1.equals(theme().getName()) : "Select S-1 light 断言后主题现场应恢复";
        // 2) dark：分组标题/无匹配文字走 textSecondary；禁用项墨 fadeUntilContrast 派生 ≥4.5:1；
        //    箭头以 textPlaceholder 实际绘制（离屏采样）
        String savedSelS1Dark = theme().getName();
        final Throwable[] selS1Err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                for (final String dark : new String[]{"element-dark", "element-mac-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(dark);
                    // 禁用项墨：派生后对 fillBlank ≥4.5:1 且非浅灰
                    Color din = disabledInk();
                    assertContrast(din, theme().getFillBlank(), dark + " AstSelect 禁用项墨");
                    assert (din.getRGB() & 0xFFFFFF) != 0xC0C4CC : dark + " 禁用项墨不得残留 #C0C4CC";
                    // 分组标题/空态文字：重建列表后 JLabel 前景 == textSecondary
                    AstSelect gsel = new AstSelect(new String[]{"北京", "上海"});
                    gsel.rebuildList("无匹配关键词xyz");
                    boolean emptyFgOk = false;
                    for (Component c : gsel.optionList.getComponents()) {
                        if (c instanceof JLabel && "无匹配数据".equals(((JLabel) c).getText())) {
                            emptyFgOk = ((JLabel) c).getForeground().equals(theme().getTextSecondary());
                        }
                    }
                    assert emptyFgOk : dark + " 空态文字前景应为 textSecondary";
                    // 箭头离屏采样：字段右侧箭头区出现 textPlaceholder 系像素
                    AstSelect asel = new AstSelect(new String[]{"北京", "上海"});
                    asel.setSize(asel.getPreferredSize());
                    java.awt.image.BufferedImage aimg = new java.awt.image.BufferedImage(
                            asel.getWidth(), asel.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D ag = aimg.createGraphics();
                    try { asel.paint(ag); } finally { ag.dispose(); }
                    Color ph = org.swelement.core.ElementTheme.composite(
                            theme().getTextPlaceholder(), theme().getFillBlank()); // mac 系 token 带 alpha，先合成实际可见色
                    int arrowHits = 0;
                    for (int y = asel.getHeight() / 2 - 4; y <= asel.getHeight() / 2 + 4; y++)
                        for (int x = asel.getWidth() - 24; x <= asel.getWidth() - 12; x++) {
                            Color p = new Color(aimg.getRGB(x, y));
                            int d = Math.abs(p.getRed() - ph.getRed())
                                    + Math.abs(p.getGreen() - ph.getGreen())
                                    + Math.abs(p.getBlue() - ph.getBlue());
                            if (d <= 60) arrowHits++;
                        }
                    assert arrowHits >= 2 : dark + " 箭头应以 textPlaceholder 绘制, hits=" + arrowHits;
                }
            } catch (Throwable t) { selS1Err[0] = t; }
        }}); } catch (Throwable t) { selS1Err[0] = t; }
        org.swelement.core.theme.ThemeManager.setCurrent(savedSelS1Dark);
        if (selS1Err[0] != null) throw new RuntimeException(selS1Err[0]);
        assert savedSelS1Dark.equals(theme().getName()) : "Select S-1 dark 断言后主题现场应恢复";

        // 2b) M（终审披露补齐）：mac-light 采样——token 直替类在 element-mac 下渲染值改变
        // （mac 主题 token 为半透明 alpha 值，如 textPlaceholder=rgba(0,0,0,90)），方向符合评审
        // "改走 theme() 派生"；light 零变化仅对 element-light 成立（见上方逐位断言口径）。
        // 以箭头为代表断言：element-mac 下箭头像素 == composite(textPlaceholder, fillBlank)。
        String savedSelMac = theme().getName();
        final Throwable[] selMacErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                org.swelement.core.theme.ThemeManager.setCurrent("element-mac");
                AstSelect msel = new AstSelect(new String[]{"北京", "上海"});
                msel.setSize(msel.getPreferredSize());
                java.awt.image.BufferedImage mimg = new java.awt.image.BufferedImage(
                        msel.getWidth(), msel.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D mg = mimg.createGraphics();
                try { msel.paint(mg); } finally { mg.dispose(); }
                Color mph = org.swelement.core.ElementTheme.composite(
                        theme().getTextPlaceholder(), theme().getFillBlank());
                int mHits = 0;
                for (int y = msel.getHeight() / 2 - 4; y <= msel.getHeight() / 2 + 4; y++)
                    for (int x = msel.getWidth() - 24; x <= msel.getWidth() - 12; x++) {
                        Color p = new Color(mimg.getRGB(x, y));
                        int d = Math.abs(p.getRed() - mph.getRed()) + Math.abs(p.getGreen() - mph.getGreen())
                                + Math.abs(p.getBlue() - mph.getBlue());
                        if (d <= 60) mHits++;
                    }
                assert mHits >= 2 : "element-mac 箭头应以 composite(textPlaceholder, fillBlank) 绘制, hits=" + mHits;
            } catch (Throwable t) { selMacErr[0] = t; }
        }}); } catch (Throwable t) { selMacErr[0] = t; }
        org.swelement.core.theme.ThemeManager.setCurrent(savedSelMac);
        if (selMacErr[0] != null) throw new RuntimeException(selMacErr[0]);
        assert savedSelMac.equals(theme().getName()) : "Select mac-light 采样后主题现场应恢复";

        System.out.println("AstSelect self-check OK");
    }

    /**
     * 测试辅助：在手绘 × 命中区域派发按下事件（等价于点击清空）。
     *
     * @param sel 要测试的选择器
     */
    private static void clearBtnClickForTest(AstSelect sel) {
        sel.handlePress(sel.getWidth() - 18, sel.getHeight() / 2);
    }

    /**
     * 结构性校验：Select 自身的清空用首绘 ×（避免与上下箭头重叠），
     * 故组件树里不应出现 AstCloseButton —— 但**多选已选项的 AstTag 内部各有一个**，
     * 所以本断言只对单选实例成立（调用方必须传单选 Select）。
     */
    /**
     * 结构性校验：递归检查组件树中是否存在 AstCloseButton 子组件。
     * 单选 Select 不应包含（清空用手绘 ×），多选的 AstTag 内部各有一个。
     *
     * @param root 要检查的根容器
     * @return 是否包含 AstCloseButton
     */
    private static boolean hasCloseButton(java.awt.Container root) {
        for (Component c : root.getComponents()) {
            if (c instanceof AstCloseButton) return true;
            if (c instanceof java.awt.Container && hasCloseButton((java.awt.Container) c)) return true;
        }
        return false;
    }

    /**
     * 单选显示区实际绘制的文本（与 {@code display.paintComponent} 同一公式，自检断言省略号用）。
     * 测试与自检用。
     */
    String displayPaintedText() {
        if (multiple || display.getWidth() <= 0) return "";
        Insets in = display.getInsets();
        FontMetrics fm = display.getFontMetrics(display.getFont());
        return ellipsize(fm, display.getText(),
                Math.max(0, display.getWidth() - in.left - TEXT_RESERVE_R));
    }

    /**
     * 单选显示文字的实际绘制区（选择框坐标，与绘制同一公式；自检断言与清除 × 无交叠用）。
     * 测试与自检用。
     */
    Rectangle displayTextBounds() {
        if (multiple || display.getWidth() <= 0) return new Rectangle();
        Insets in = display.getInsets();
        FontMetrics fm = display.getFontMetrics(display.getFont());
        int maxW = Math.max(0, display.getWidth() - in.left - TEXT_RESERVE_R);
        String s = ellipsize(fm, display.getText(), maxW);
        int w = Math.min(fm.stringWidth(s), maxW);
        int h = fm.getHeight();
        return new Rectangle(display.getX() + in.left,
                display.getY() + Math.max(0, (display.getHeight() - h) / 2), w, h);
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstSelect(new String[]{"test"}).selfCheck();
    }
}
