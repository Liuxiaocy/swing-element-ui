package org.swelement.ui;

import org.swelement.core.Animator;
import org.swelement.core.AnimatedPopup;
import org.swelement.core.AstLog;
import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.AstInteractiveComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * 下拉选择组件 — Element UI Select 的 Java Swing 实现。
 * <p>
 * 支持单选/多选模式、可筛选（filterable）、下拉弹层动画、尺寸档位联动。
 * 多选时已选项以 AstTag 标签全量展示，宽度不足自动换行多行、高度随行数自适应。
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
 *   <li>多选标签换行流式布局（{@link TagsLayout}）：宽度不足自动换行、高度随行数增长；单行时垂直居中保持档位高度</li>
 *   <li>高度随行数自适应（单行内保持档位高度）；选择引起的宿主 resize 经一次性豁免
 *       （suppressNextInvokerResizeRelocate）避免弹层自关</li>
 *   <li>尺寸档位：SIZE_LARGE(40) / SIZE_DEFAULT(32) / SIZE_SMALL(28)</li>
 *   <li>焦点管理：失焦/点外部/Esc 收起弹层</li>
 *   <li>弹层窗口化（P3-③）：仅视口 ±ROW_H 缓冲内的条目实例化为组件——万级选项打开/筛选/滚动
 *       成本 O(可见) 而非 O(选项数)；filterable 输入框带 document listener，键入实时过滤
 *       （V1 同步不去抖，窗口化后重建便宜）。键盘导航（V2 增量，spec 2026-09-26-select-kbd）：
 *       弹层开着 ↑↓ 循环移动激活行（自动滚动入窗）+ Enter 选择/勾选，激活行 hover 同款高亮；
 *       弹层未开时方向键绑定不存在（不劫持），type-ahead/Tab 属 V2+ 范围外</li>
 * </ul>
 */
public class AstSelect extends AstAbstractComponent implements FormValueProvider, FormInvalidMarker {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstSelect.class);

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

    /**
     * 选中变化监听器（批六追加 B2）：选择集<b>实际变化</b>时按值回调（同值重选不触发）。
     * <p>口径（per-value 转移语义，单/多选统一）：</p>
     * <ul>
     *   <li>值 v 由未选 → 已选：{@code onSelectionChanged(String.valueOf(v), true)}</li>
     *   <li>值 v 由已选 → 未选：{@code onSelectionChanged(String.valueOf(v), false)}——
     *       清空类路径（清空 ×、标签 ×、{@code clearSelection()}、{@code setFormValue("")}/差异替换）
     *       对每个被移除的已选值逐个回调其<b>旧值</b>（单选至多一条；空选择再清空不触发）</li>
     *   <li>单选切换选中项 = 旧值 false + 新值 true 两条；单选点击已选项（同值重选）、
     *       {@code setFormValue} 结果集与原集一致 → 均不触发</li>
     *   <li>{@code setFormValue} 整组替换差异：先回调被移除值（false，原选中序），
     *       再回调新增值（true，新值序）；{@code setSelectedValue}/{@code setSelectedIndex}
     *       与选项点击同一套语义（全部"选择实际变化"写点均通知）</li>
     *   <li>回调在触发线程（通常 EDT）同步执行；监听器抛异常不影响后续监听器回调与
     *       组件状态（单行 warn 日志，AstLog；AstFormDialog SubmitListener 同策略）</li>
     * </ul>
     */
    public interface SelectionListener {
        /**
         * 选择实际变化回调。
         *
         * @param value    发生转移的选项值（String.valueOf；清空类路径为被移除的旧值）
         * @param selected true = 该值被选中；false = 该值被取消选中
         */
        void onSelectionChanged(String value, boolean selected);
    }

    private final List<Option> options = new ArrayList<>();
    private final List<Option> selected = new ArrayList<>();

    // ==================== W2-3 远程搜索 + allowCreate（spec 2026-10-26-select-remote） ====================

    /** 远程供给器契约：后台线程执行；返回 null/抛异常按空结果处理（AstLog 留痕）。 */
    public interface RemoteOptionsProvider {
        /**
         * 按关键词取选项（后台线程；勿触碰 Swing）。
         *
         * @param keyword 当前输入框文本（可为空串）
         * @return 选项列表（null = 空结果）
         * @throws Exception 取数失败（按空结果处理，不弹通知）
         */
        List<Option> fetch(String keyword) throws Exception;
    }

    /**
     * 「创建 "xxx"」条目（allowCreate）：label 携带 i18n 装饰文案供渲染；typed 保存干净键入文本，
     * 选中时物化为普通 Option 入 options 后走既有 choose 路径（spec 决策 3）。
     */
    static final class CreateOption extends Option {
        /** 键入的干净文本（创建值）。 */
        final String typed;

        CreateOption(String typed) {
            super(AstMessages.getFmt("select.create", typed), typed);
            this.typed = typed;
        }
    }

    /** 远程供给器（null = 本地模式）。 */
    private RemoteOptionsProvider remoteProvider;
    /** 远程去抖覆盖（-1 = 主题 getDelayDebounce()）。 */
    private int remoteDebounceOverride = -1;
    /** allowCreate 开关。 */
    private boolean allowCreate = false;
    /** 远程世代（防串台，A1 范式）。 */
    private int remoteSeq = 0;
    /** 在途远程句柄（新请求 cancel(false) 旧者；onDispose 收口）。 */
    private javax.swing.SwingWorker<?, ?> remoteWorker;
    /** 远程取数中（弹层空态行显示 loading 文案）。 */
    private boolean remoteFetching = false;
    /** 去抖定时器（单发自熄；功能定时器非动画通道，AstSearchInput 先例）。 */
    private javax.swing.Timer remoteDebounceTimer;
    private final JTextField field;
    /**
     * 单选显示区：文字超出可用宽时省略号截断（不在组件边缘硬裁剪），完整内容经 tooltip 可见。
     * <p>右侧预留 {@link #TEXT_RESERVE_R} 间距——文字绘制右界收在 width-32，清除 × 左缘
     * width-25、箭头左缘 width-22，任何状态下文字都不得顶进 × / 箭头绘制区。</p>
     */
    private final JLabel display = new JLabel() {
        /**
         * 单选显示区绘制：文字超宽时省略号截断（完整内容经 tooltip 可见），右侧预留 × / 箭头绘制区。
         *
         * @param g 画布
         */
        @Override
        protected void paintComponent(Graphics g) {
            String text = getText();
            if (text.isEmpty() || getWidth() <= 0) return;
            Graphics2D g2 = createGraphics(g);
            Insets in = getInsets();
            g2.setFont(getFont());
            // 禁用态统一取 textDisabled 令牌（批次二 · 6）；启用态占位走 textPlaceholder、选中值走 textRegular
            g2.setColor(!AstSelect.this.isEnabled() ? theme().getTextDisabled()
                    : (showingPlaceholder ? theme().getTextPlaceholder() : theme().getTextRegular()));
            FontMetrics fm = g2.getFontMetrics();
            int maxW = Math.max(0, getWidth() - in.left - TEXT_RESERVE_R);
            String s = ellipsize(fm, text, maxW);
            g2.drawString(s, in.left, (getHeight() - fm.getHeight()) / 2f + fm.getAscent());
            g2.dispose();
        }
    };
    /** 多选标签区：换行流式布局（见 {@link TagsLayout}）。 */
    private final JPanel tagsPanel = new JPanel(new TagsLayout());
    /** II1 全选行开关（仅多选生效；单选下设置静默无效，见 javadoc）。 */
    private boolean selectAllEnabled = false;
    /** II1 标签折叠上限（0=不折叠，默认 0=维持全量展示语义）。 */
    private int maxTagCount = 0;
    /** II1 折叠态：true=已点开全部标签（「收起」tag 可回折叠态）。 */
    private boolean tagsExpanded = false;
    /** II1 全选行（弹层 NORTH 固定行，不参与窗口化；仅 multiple && selectAllEnabled 可见）。 */
    private final SelectAllRow selectAllRow = new SelectAllRow();
    private final JPanel center = new JPanel(new BorderLayout());
    private final AnimatedPopup popup = new AnimatedPopup();
    private final JPanel optionList = new JPanel();
    private final JScrollPane optionScroll;
    private final boolean multiple, filterable;
    private boolean popupShown, fieldFocus;
    // 可清空：hover 淡入手绘 ×（点击清空），隐藏时替换箭头 —— 不用 AstCloseButton（会与上下箭头重叠）
    private boolean hovering;
    private boolean invalid = false;

    // ==================== W12-T3：占位（三处接线：字段/显示/a11y 同源） ====================
    /** 占位文本（W12-T3）：null = 回落 i18n 键 {@code cascader.placeholder}（「请选择」——
     *  零破坏默认，与既有 a11y 空态口径同源）；显式设置后经 {@link #effectivePlaceholder()}
     *  覆盖显示区与触发框 a11y 两处（同源单一出口）。 */
    private String placeholder;
    /** 单选空选择占位显示中（显示墨 textPlaceholder，选中值 textRegular——AstCascader TriggerField 同语言）。 */
    private boolean showingPlaceholder = false;

    /**
     * 键盘激活行索引（V2 键盘导航，spec 2026-09-26-select-kbd）——<b>entries 坐标</b>而非组件索引：
     * 窗口化下组件只是 entries 的视口切片，激活行必须落在数据坐标上才能越窗定位。
     * 仅落在 Option 实体条目上（分组标题标记在移动时跳过）；-1 = 无激活（弹层关闭态复位）。
     */
    private int activeIndex = -1;
    /** field 层 WHEN_FOCUSED 的 ENTER 原绑定值（LAF notify-field-accept）——弹层期间覆盖、关闭恢复。 */
    private Object savedFieldEnter;
    /** 是否已保存 field 层 ENTER 原绑定（防重复保存把覆盖值当原值）。 */
    private boolean fieldEnterSaved;

    /** 标签间距 / 右侧（箭头 + 清空 ×）预留宽度。标签区左右留白走主题 token（spec §9.3：12→spaceMd、4→spaceXs）。 */
    private static final int TAG_GAP = 4, TAGS_RESERVED_R = 28;
    /** 单选显示文字与右侧（箭头 / 清空 ×）的间距：文字右界收在 width-32，× 左缘 width-24（半臂 5+圆帽，评审轻微-3），净距 8px。 */
    private static final int TEXT_RESERVE_R = 20;
    /** 多选 + 可筛选时给输入框预留的最小宽度。 */
    private static final int FIELD_MIN_W = 80;
    /**
     * 默认宽度（px）。三档字号统一到 14/16/18 后，默认档标签宽 62px，
     * 历史值 248 曾按 3 标签（3×66）+留白推导；12→16 归档（布局 T13）后单行实际容纳
     * 约 2 个标签，超出部分换行至下一行（高度自适应）。是否加宽属产品决策，暂保持 248。
     */
    private static final int DEFAULT_W = 248;
    /** 上次据以重排标签的宽度（宽度变化时重算折行）。 */
    private int laidOutW = -1;
    /** 下拉最多显示多少行，超出则滚动（避免选项很多时弹层高于屏幕）。 */
    private static final int MAX_VISIBLE_ROWS = 6;
    /** OptionRow 固定行高（与 {@link OptionRow} 的首选高一致，供弹层限高用）。 */
    private static final int ROW_H = 32;

    // --- 尺寸档位（对齐 Element UI，与 AstInput 一致）---
    public static final int SIZE_LARGE = 0, SIZE_DEFAULT = 1, SIZE_SMALL = 2;
    /** 三档控件高度（布局 T11 数组源迁移）：高度唯一来源 = theme().getControlHeight(SizeTier.of(t))，
     *  与 AstInput/AstButton 同档位等高，本类不再私有维护 {40,32,28} 字面量。 */
    /** 多选换行内容高（按当前宽度折行；含上下留白），不低于档位高度——单行时观感
     *  与恒定高度版一致，多行时随行数自适应。高度为覆写 getter 型：选择变化后
     *  updateDisplay 已显式 revalidate。 */
    private int wrapHeight(int t) {
        Insets in = tagsPanel.getInsets();
        int avail = Math.max(24, tagsAvailWidth());
        int rows = tagsPanel.getComponentCount() == 0 ? 1
                : ((TagsLayout) tagsPanel.getLayout()).rowHeights(avail).size();
        int rowH = 0;
        for (Component c : tagsPanel.getComponents()) rowH = Math.max(rowH, c.getPreferredSize().height);
        // 单行不加上下留白（标签垂直居中于档位高度，与恒定高度版观感一致）；
        // 多行才需要与框顶/框底各留 spaceXs
        int content = rows == 1 ? rowH
                : rows * rowH + (rows - 1) * TAG_GAP + 2 * theme().getSpaceXs();
        return Math.max(tierHeight(t), content);
    }

    private int tierHeight(int t) {
        return theme().getControlHeight(SizeTier.of(t));
    }
    private Font tierFont(int t) {
        return t == SIZE_LARGE ? theme().getFontBase() : theme().getFontSmall();
    }

    /** 档位 → 多选标签尺寸：档位越高标签越大，小档位统一取 SMALL 以免撑破输入框高度。 */
    private static final int[] TIER_TAG = {AstTag.SIZE_DEFAULT, AstTag.SIZE_SMALL, AstTag.SIZE_SMALL};
    /** 多选已选项标签配色：INFO + light（浅灰底深灰字，与输入框白底协调且对比度达标）。 */
    private static final AstTag.Type TAG_TYPE = AstTag.Type.INFO;
    private static final AstTag.Effect TAG_EFFECT = AstTag.Effect.LIGHT;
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
        tagsPanel.setBorder(new EmptyBorder(0, theme().getSpaceMd(), 0, theme().getSpaceXs())); // 归档：TAGS_PAD_L 12→spaceMd、TAGS_PAD_R 4→spaceXs（spec §9.3）
        if (multiple) {
            // 标签占满 center 的整高，由 TagsLayout 换行排布（单行场景垂直居中，
            // 多行自顶向下铺满；原先放 NORTH，标签贴顶、下方留白，即“标签没在框里居中”）。
            center.add(tagsPanel, BorderLayout.CENTER);
        }
        if (filterable) {
            field.setOpaque(false);
            // 右侧同样预留 × / 箭头间距：输入文本在 inset 内滚动，任何状态下不顶进 × / 箭头绘制区
            field.setBorder(new EmptyBorder(0, multiple ? theme().getSpaceSm() : theme().getSpaceMd(), 0, TEXT_RESERVE_R)); // 归档：6→spaceSm、12→spaceMd（spec §9.3）
            field.setFont(theme().getFontBase());
            field.setForeground(theme().getTextPrimary());
            field.setCaretColor(theme().getTextPrimary());
            field.setDisabledTextColor(theme().getTextDisabled());
            field.addFocusListener(new FocusAdapter() {
                /**
                 * 筛选输入框聚焦：置 fieldFocus 标记并重绘（焦点态描边）。
                 *
                 * @param e 焦点事件（未使用）
                 */
                public void focusGained(FocusEvent e) { fieldFocus = true; repaint(); }
                /**
                 * 筛选输入框失焦：清 fieldFocus 标记并重绘。
                 *
                 * @param e 焦点事件（未使用）
                 */
                public void focusLost(FocusEvent e) { fieldFocus = false; repaint(); }
            });
            // P3-③ 实时筛选（缺陷修复）：此前筛选文本只在弹层（重）打开时经 showPopup 应用——
            // 键入不实时过滤，与 Element filterable 语义偏差。弹层开着时 document 事件同步
            // rebuild（V1 不去抖：窗口化后 rebuild 便宜，spec §2.3）；弹层未开时跳过——
            // 程序性 setText（选中回填 / × 清空）不做无谓重建，打开时 showPopup 会按当前文本重建。
            field.getDocument().addDocumentListener(new DocumentListener() {
                @Override public void insertUpdate(DocumentEvent e) { filterChanged(); }
                @Override public void removeUpdate(DocumentEvent e) { filterChanged(); }
                @Override public void changedUpdate(DocumentEvent e) { filterChanged(); }
            });
            if (multiple) {
                // 多选 + 可筛选：field 由 updateDisplay() 尾随标签流；宽度由 TagsLayout
                // 动态分配（标签优先满行、field 吃行尾剩余 ≥16px，放不下起新行取
                // FIELD_MIN_W）——固定 80px 会把标签挤下产生「视觉空行」（2026-10-04
                // 用户实测：248px 宽选 2 项，field 独占第二行且透明 = 空行观感）
            } else {
                center.add(field, BorderLayout.CENTER);
            }
        } else {
            display.setOpaque(false);
            display.setBorder(new EmptyBorder(0, multiple ? theme().getSpaceSm() : theme().getSpaceMd(), 0, 0)); // 归档：6→spaceSm、12→spaceMd（spec §9.3）
            display.setFont(theme().getFontBase());
            if (!multiple) center.add(display, BorderLayout.CENTER);
        }
        applyTier();
        add(center, BorderLayout.CENTER);

        // 可清空：hover 淡入手绘 ×（点击清空），隐藏时替换箭头 —— 不用 AstCloseButton（避免与箭头重叠）
        JPanel east = new JPanel(new GridBagLayout());
        east.setOpaque(false);
        east.setBorder(new EmptyBorder(0, theme().getSpaceXs(), 0, theme().getSpaceSm())); // 归档：4→spaceXs、8→spaceSm（spec §9.3）
        add(east, BorderLayout.EAST);

        MouseAdapter hoverM = new MouseAdapter() {
            /**
             * hover 进入：置 hovering 并刷新清空 × 的淡入显隐。
             *
             * @param e 鼠标事件（未使用）
             */
            public void mouseEntered(MouseEvent e) {
                hovering = true;
                updateClear();
            }
            /**
             * hover 退出：撤 hovering 并刷新清空 × 显隐。
             *
             * @param e 鼠标事件（未使用）
             */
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
        installKeyboardNav();   // V2 键盘导航：ActionMap 常驻（InputMap 绑定随弹层开关动态装卸）
        syncKbdBindings();      // W11-T2：初始装载闭合态展开键（DOWN/ENTER/SPACE）——此后随弹层开关切换

        optionList.setOpaque(false);
        // P3-③ 弹层窗口化：null 布局 + {@link #layoutWindow()} 手动 setBounds 定位（Ruling-1）——
        // 仅视口 ±ROW_H 缓冲内的条目实例化为组件，弹层打开/筛选/滚动成本 O(可见) 而非 O(选项数)。
        optionList.setLayout(null);
        // 选项多时弹层纵向滚动，而不是一直长高（长到比屏幕还高就没法用了）——
        // 做法与 AstInput 的建议弹层一致。
        optionScroll = new JScrollPane(optionList);
        optionScroll.setBorder(null);
        optionScroll.setOpaque(false);
        optionScroll.getViewport().setOpaque(false);
        optionScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        optionScroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        optionScroll.getVerticalScrollBar().setUnitIncrement(ROW_H);
        // P3-③ 窗口化触发源：视口滚动 / 尺寸变化 → 重新窗口化（layoutWindow）
        optionScroll.getViewport().addChangeListener(e -> layoutWindow());
        // 弹层内容区与边缘留白（Element Plus el-select-dropdown 为 padding: 6px 0，本库归档
        // 就近 token：6→spaceSm(8)，spec §9.3）：上下空白，选项文字不贴弹层边缘。左/右为 0 —— 选项行自带左内距。
        popup.getContent().setBorder(new EmptyBorder(theme().getSpaceSm(), 0, theme().getSpaceSm(), 0));
        popup.getContent().add(selectAllRow, BorderLayout.NORTH);   // II1：默认不可见（refresh 按开关刷新）
        selectAllRow.setVisible(false);
        popup.getContent().add(optionScroll, BorderLayout.CENTER);
        popup.setDismissListener(() -> {
            if (popupShown) {
                popupClosed();      // V2：统一关闭收口（绑定卸下 + 激活复位）
                anim.goTo("arrow", 0f);
                repaint();
            }
        });
        // M3-14 无障碍基础：构造期即确立触发框 AccessibleName（空选择 → 占位「请选择」）
        updateTriggerAccessibleName();
        // W12-T3 构造期显示接线：空选择单选显示区呈现占位文本（updateDisplay 统一写点——
        // 显示/a11y 同源；anim 通道已在基类构造 initComponent 注册，updateClear 安全）
        updateDisplay();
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
     * 设置尺寸档位（推荐入口：类型安全的 {@link SizeTier} 枚举，布局 T11 统一入口）。
     * <p>序数与旧 int 档位（SIZE_LARGE=0 / SIZE_DEFAULT=1 / SIZE_SMALL=2）一致，
     * 内部转发 {@link #setSize(int)}；旧 int API 保留、不标弃用。
     *
     * @param tier 尺寸档位，不能为 null（null 抛 NullPointerException）
     */
    public void setSize(SizeTier tier) {
        setSize(tier.ordinal());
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
        if (field != null) field.setEnabled(en);   // filterable 内嵌输入框同步级联（否则禁用后仍可键入过滤）
        if (tagsPanel != null) {
            for (Component c : tagsPanel.getComponents()) c.setEnabled(en);
            updateClear();
        }
    }

    /** 主题热切：同步 filterable 内嵌输入域的前景、光标与禁用前景色令牌。 */
    @Override
    protected void onThemeUpdated(org.swelement.core.theme.Theme oldTheme, org.swelement.core.theme.Theme newTheme) {
        super.onThemeUpdated(oldTheme, newTheme);
        if (field != null) {
            field.setForeground(newTheme.getTextPrimary());
            field.setCaretColor(newTheme.getTextPrimary());
            field.setDisabledTextColor(newTheme.getTextDisabled());
        }
    }

    /**
     * 多选高度 = wrapHeight（按当前宽度折行计算，随行数自适应；单行时即档位高度），
     * 单选高度恒为档位高度。
     * <p>
     * 多选高度变化引发的「宿主 resize 弹层自关」由 {@code choose} 里的一次性豁免
     * {@code popup.suppressNextInvokerResizeRelocate} 处理（触发时重锚到新框正下方）。
     */
    @Override
    public Dimension getPreferredSize() {
        Dimension d = super.getPreferredSize();
        d.height = multiple ? wrapHeight(tier) : tierHeight(tier);
        return d;
    }

    /**
     * 最小尺寸：宽度可压缩，高度不低于首选高度（档位 40/32/28 不压缩）。
     * <p>默认最小尺寸由内部布局推导（实测高度 0），父容器高度不足或新增组件时
     * 下拉框会被整体压扁（触发框/标签区/清空钮全部错位）。这里钉住高度 = 首选高度；
     * 弹层「宿主 resize 即关」语义不依赖最小高度，多选标签溢出由换行多行消化
     * （高度随行数增长）。</p>
     *
     * @return 最小尺寸（宽度可压缩，高度恒为首选高度）
     */
    @Override
    public Dimension getMinimumSize() {
        return new Dimension(super.getMinimumSize().width, getPreferredSize().height);
    }

    /** 宽度变化时重排标签折行（变窄换更多行、变宽回收行数）并联动重算自适应高度。 */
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
        tagsPanel.doLayout();
    }

    /**
     * 便捷构造：单选、不可筛选、以标签文本为选项值。
     *
     * @param labels 标签数组，不能为 null
     * @throws IllegalArgumentException 当 {@code labels} 为 {@code null} 时抛出
     */
    public AstSelect(String[] labels) {
        this(false, false);
        if (labels == null) throw failConstruction("labels must not be null");
        for (String s : labels) addOption(new Option(s, s));
    }

    /**
     * 按值选中选项（Object.equals），适用于单选模式。
     *
     * @param value 要选中的值
     */
    public void setSelectedValue(Object value) {
        List<Option> before = selectionSnapshot();
        selected.clear();
        if (value != null) {
            for (Option o : options) {
                if (value.equals(o.value)) { selected.add(o); break; }
            }
        }
        updateDisplay();
        fireSelectionDiff(before);
    }

    // ==================== W12-T3：多选回显（值通道） ====================

    /**
     * 多选回显（W12-T3）：按值集合选中选项——替换语义（先清空再置命中项，与
     * {@link #setFormValue(String)} 同构）；<b>未匹配的 value 忽略不抛</b>（javadoc 写死口径）；
     * null / 空集合 = 清空（setFormValue(null) 同口径）。命中多项全部置入选中集
     * （主要面向多选；单选模式下命中多项时 {@link #getSelectedValue()} 返回首个——
     * 与 setFormValue 同口径）。匹配按 Object.equals（null 值 null 安全匹配，
     * removeOption/setOptionDisabled 同款）。选中序 = options 定义序；经统一写点
     * 广播选中变化（selectionSnapshot 差异口径，同 setSelectedValue）。
     *
     * @param values 选项值集合（null = 清空）
     */
    public void setSelectedValues(java.util.Collection<?> values) {
        List<Option> before = selectionSnapshot();
        selected.clear();
        if (values != null) {
            for (Option o : options) {
                for (Object v : values) {
                    if (v == null ? o.value == null : v.equals(o.value)) {
                        if (!selected.contains(o)) selected.add(o);
                        break;
                    }
                }
            }
        }
        updateDisplay();
        fireSelectionDiff(before);
    }

    /**
     * 当前选中值列表（W12-T3 值通道）：{@link #getSelected()} 各项的 value（选中集顺序）。
     * 多选回显往返口（{@link #setSelectedValues(Collection)} 的逆读向）；无选中返回空表。
     *
     * @return 选中值列表（新集合）
     */
    public List<Object> getSelectedValues() {
        List<Object> out = new ArrayList<Object>();
        for (Option o : selected) out.add(o.value);
        return out;
    }

    // ==================== W12-T3：占位（三处接线：字段/显示/a11y 同源） ====================

    /**
     * 生效占位文本单一来源（显示 + a11y 同源两处）：显式 {@link #setPlaceholder(String)} 值优先，
     * null 回落 i18n 键 {@code cascader.placeholder}（「请选择」——零破坏默认）。
     *
     * @return 当前生效占位文本
     */
    private String effectivePlaceholder() {
        return placeholder != null ? placeholder : AstMessages.get("cascader.placeholder");
    }

    /**
     * 设置占位文本（W12-T3）：单选模式空选择时显示区展示占位文本（textPlaceholder 墨，
     * 提示文字豁免对比度断言——AstInput/AstCascader 同口径），触发框 a11y AccessibleName
     * 与显示区同源刷新（{@link #updateDisplay()} 统一写点）；选中/清空/宽度重排既有链路自动联动。
     * <p>多选模式无文本显示区（空态维持既有「已选 N 项」概要 a11y），占位不生效——语义以单选为准。
     * filterable 单选同样不可见（W12-T6 抛光如实句，T3 评审台账④）：显示区让位给筛选输入框，
     * 占位无处绘制——占位语义以非 filterable 单选为准；getPlaceholder 读回不受模式影响。</p>
     *
     * @param p 占位文本；null = 回落 i18n 键 cascader.placeholder（「请选择」）
     */
    public void setPlaceholder(String p) {
        this.placeholder = p;
        updateDisplay();
    }

    /**
     * 生效占位文本（W12-T3）：显式值或 i18n 回落——与显示区/a11y 同一来源，双口径断言锚点。
     *
     * @return 当前生效占位文本
     */
    public String getPlaceholder() { return effectivePlaceholder(); }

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
        List<Option> before = selectionSnapshot();
        selected.clear();
        if (i >= 0 && i < options.size()) selected.add(options.get(i));
        updateDisplay();
        fireSelectionDiff(before);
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
     * 全量替换选项（W2-3）：防御拷贝替换 options；<b>selected 原样保留</b>（远程模式语义同源——
     * 已选标签不随结果集刷新丢失）。弹层开着时按当前筛选重建。
     *
     * @param list 选项列表
     * @throws IllegalArgumentException list 为 null
     */
    public void setOptions(List<Option> list) {
        if (list == null) throw new IllegalArgumentException("options must not be null");
        options.clear();
        options.addAll(list);
        if (popupShown) rebuildList(filterable ? field.getText() : null);
        else updateDisplay();
    }

    /**
     * 删除选项（2026-11-05 批二）：按 value 首个 equals 匹配删除；<b>若该选项已选中则
     * 同步移除选中态</b>（选中集与选项集不脱钩——与 setOptions「selected 原样保留」的
     * 远程语义不同：显式删除即用户意图，标签一并消失）并广播选中变化。
     *
     * @param value 选项值
     * @return true 删除成功；false 无匹配
     */
    public boolean removeOption(Object value) {
        Option hit = null;
        for (Option o : options) {
            if (o.value == null ? value == null : o.value.equals(value)) { hit = o; break; }
        }
        if (hit == null) return false;
        options.remove(hit);
        boolean wasSelected = selected.remove(hit);   // equals 依赖同一实例（Option 无值相等语义，selected 存实例引用）
        if (wasSelected) fireSelectionChanged(hit, false);
        if (popupShown) rebuildList(filterable ? field.getText() : null);
        else updateDisplay();
        return true;
    }

    /**
     * 清空全部选项（2026-11-05 批二）：同时<b>清空选中集</b>（逐项广播选中变化）。
     */
    public void removeAllOptions() {
        if (options.isEmpty() && selected.isEmpty()) return;
        for (Option o : new ArrayList<>(selected)) fireSelectionChanged(o, false);
        selected.clear();
        options.clear();
        if (popupShown) hidePopup();
        else updateDisplay();
    }

    /**
     * 设置选项禁用态（2026-11-06 批三）：{@code Option.disabled} 为 final——本方法按
     * value 定位后以同 label/group 新实例替换（禁用项灰显不可点，弹层开着即时重建）。
     * 禁用<b>已选中</b>项时选中态保留（仅不可再选入；已选标签不消失）。
     *
     * @param value    选项值
     * @param disabled true = 禁用
     * @return true 命中并替换；false 无匹配
     */
    public boolean setOptionDisabled(Object value, boolean disabled) {
        int idx = -1;
        for (int i = 0; i < options.size(); i++) {
            Option o = options.get(i);
            if (o.value == null ? value == null : o.value.equals(value)) { idx = i; break; }
        }
        if (idx < 0) return false;
        Option old = options.get(idx);
        if (old.disabled == disabled) return true;   // 幂等
        Option repl = new Option(old.label, old.value, old.group, disabled);
        options.set(idx, repl);
        // 选中集同步换实例（选中态保留——禁用=不可再选入，非取消已选）
        for (int s = 0; s < selected.size(); s++) {
            if (selected.get(s) == old) { selected.set(s, repl); break; }
        }
        if (popupShown) rebuildList(filterable ? field.getText() : null);
        else updateDisplay();
        return true;
    }

    /**
     * 按显示文本查找选项（2026-11-06 批三；label 精确 equals）。
     *
     * @param text 选项显示文本
     * @return 首个命中 Option；无匹配 null
     */
    public Option findOption(String text) {
        if (text == null) return null;
        for (Option o : options) {
            if (text.equals(o.label)) return o;
        }
        return null;
    }

    /**
     * 设置远程选项供给器（W2-3）：设置后进入远程模式——filterable 键入不再本地过滤，
     * 去抖到期后台取数整组替换 options（服务端过滤口径，客户端不二次过滤）；
     * 弹层打开时以当前输入发起一次初始取数。null 清除回本地模式。
     *
     * @param p 供给器（null = 本地模式）
     */
    public void setRemoteOptionsProvider(RemoteOptionsProvider p) {
        this.remoteProvider = p;
        stopRemoteDebounce();
        if (remoteWorker != null) { remoteWorker.cancel(false); remoteWorker = null; }
        remoteSeq++;            // 作废在途
        remoteFetching = false;
    }

    /**
     * 获取远程供给器。
     *
     * @return 供给器（未设置为 null）
     */
    public RemoteOptionsProvider getRemoteOptionsProvider() { return remoteProvider; }

    /**
     * 覆盖远程去抖毫秒（默认主题 {@code getDelayDebounce()}，200ms）。
     *
     * @param ms 去抖毫秒（0 = 立即）
     * @throws IllegalArgumentException ms &lt; 0
     */
    public void setRemoteDebounceMs(int ms) {
        if (ms < 0) throw new IllegalArgumentException("debounce ms must be >= 0, got " + ms);
        this.remoteDebounceOverride = ms;
    }

    /**
     * 生效远程去抖毫秒（覆盖值或主题 token）。
     *
     * @return 毫秒
     */
    public int getRemoteDebounceMs() {
        return remoteDebounceOverride >= 0 ? remoteDebounceOverride
                : org.swelement.core.theme.ThemeManager.getCurrent().getDelayDebounce();
    }

    /**
     * allowCreate 开关（W2-3）：filterable 键入文本与 options 无 label 严格 equals 匹配时，
     * 弹层首位显示「创建 "xxx"」行；选中即物化为普通选项并选定（本地/远程模式皆可）。
     *
     * @param b 是否允许创建
     */
    public void setAllowCreate(boolean b) { this.allowCreate = b; }

    /**
     * 是否允许创建条目。
     *
     * @return true 表示允许
     */
    public boolean isAllowCreate() { return allowCreate; }

    /**
     * 远程取数是否进行中（探针/selfCheck 用）。
     *
     * @return true 表示在途
     */
    public boolean isRemoteFetching() { return remoteFetching; }

    /** 停去抖定时器（幂等）。 */
    private void stopRemoteDebounce() {
        if (remoteDebounceTimer != null) { remoteDebounceTimer.stop(); remoteDebounceTimer = null; }
    }

    /** 调度远程取数（去抖窗口内重复键入只保留最后一次关键词）。 */
    private void scheduleRemoteFetch(final String keyword) {
        stopRemoteDebounce();
        remoteDebounceTimer = new javax.swing.Timer(getRemoteDebounceMs(), new java.awt.event.ActionListener() {
            /** 去抖到期：发起后台取数。 */
            public void actionPerformed(java.awt.event.ActionEvent e) {
                remoteDebounceTimer = null;
                startRemoteFetch(keyword);
            }
        });
        remoteDebounceTimer.setRepeats(false);
        remoteDebounceTimer.start();
        remoteFetching = true;               // 立即进入取数视图（含去抖窗口）
        if (popupShown) rebuildList(null);   // 空态行显示 loading 文案；旧结果清场
    }

    /** 发起后台取数（A1 范式：句柄 + 代数 + cancel(false) 旧者）。 */
    private void startRemoteFetch(final String keyword) {
        final RemoteOptionsProvider p = remoteProvider;
        if (p == null) { remoteFetching = false; return; }
        if (remoteWorker != null) remoteWorker.cancel(false);
        final int seq = ++remoteSeq;
        remoteWorker = org.swelement.framework.AsyncTasks.run(
                new org.swelement.framework.AsyncTasks.BackgroundTask<List<Option>>() {
                    public List<Option> run() throws Exception { return p.fetch(keyword); }
                },
                new org.swelement.framework.AsyncTasks.SuccessCallback<List<Option>>() {
                    public void onSuccess(List<Option> result) {
                        if (isDisposed() || seq != remoteSeq) return;   // 终局/串台双守卫
                        remoteFetching = false;
                        List<Option> fetched = result == null ? new ArrayList<Option>() : result;
                        if (remoteProvider != null) {                    // 期间被清回本地模式则不落
                            options.clear();
                            options.addAll(fetched);
                        }
                        if (popupShown) {
                            rebuildList(null);
                            activeIndex = firstSelectableIndex();   // 列表已换 → 激活重置（filterChanged 同口径）
                        }
                    }
                },
                new org.swelement.framework.AsyncTasks.FailureCallback() {
                    public void onFailure(Exception e) {
                        if (isDisposed() || seq != remoteSeq) return;
                        remoteFetching = false;
                        LOG.warn("remote fetch failed for '" + keyword + "': " + e);
                        if (remoteProvider != null) { options.clear(); if (popupShown) rebuildList(null); }
                    }
                });
    }

    /** A1 终局：停去抖、作废在途、清句柄。 */
    @Override
    protected void onDispose() {
        remoteSeq++;
        stopRemoteDebounce();
        if (remoteWorker != null) remoteWorker.cancel(false);
        remoteWorker = null;
        super.onDispose();
    }

    /**
     * @return 当前已选选项列表的副本
     */
    public List<Option> getSelected() { return new ArrayList<>(selected); }

    /**
     * 清除所有选中项（B2 起经统一写点出口触发选中变化通知：对每个被移除的已选值
     * 回调 {@code (旧值, false)}；空选择再清空不触发）。
     */
    public void clearSelection() {
        List<Option> before = selectionSnapshot();
        selected.clear();
        updateDisplay();
        fireSelectionDiff(before);
    }

    // --- 选中变化监听（批六追加 B2） ---
    /** 监听器列表（强引用持有，AstTree.checkListeners / AstSegmented.selectionListeners 同口径）。 */
    private final List<SelectionListener> selectionListeners = new ArrayList<>();

    /**
     * 添加选中变化监听器（批六追加 B2）：选择集实际变化时按值回调（口径见
     * {@link SelectionListener}；同值重选不触发）。
     *
     * @param l 监听器，不能为 null
     * @throws IllegalArgumentException 如果 l 为 null
     */
    public void addSelectionListener(SelectionListener l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        selectionListeners.add(l);
    }

    /**
     * 移除选中变化监听器（移除后不再回调；未注册的监听器移除为无害操作）。
     *
     * @param l 要移除的监听器
     */
    public void removeSelectionListener(SelectionListener l) {
        selectionListeners.remove(l);
    }

    /** 选中集快照（B2 写点统一出口：变更前捕获）。 */
    private List<Option> selectionSnapshot() { return new ArrayList<>(selected); }

    /**
     * 选中集差异通知（B2 写点统一出口）：before/after 按 Option 引用 diff——
     * 被移除值逐个 {@code (value,false)}（before 序）、新增值逐个 {@code (value,true)}（after 序）；
     * 无差异（同值重选/同结果集 setFormValue）零回调。监听器为空时 O(n) contains 免过（早退）。
     */
    private void fireSelectionDiff(List<Option> before) {
        if (selectionListeners.isEmpty()) return;
        for (Option o : before) if (!selected.contains(o)) fireSelectionChanged(o, false);
        for (Option o : selected) if (!before.contains(o)) fireSelectionChanged(o, true);
    }

    /**
     * 单值转移回调（B2）：快照迭代（监听器内允许再操作组件）；逐监听器异常隔离——
     * 记一条 warn 日志（AstLog）后继续后续监听器与组件流程（AstFormDialog SubmitListener 同策略）。
     */
    private void fireSelectionChanged(Option o, boolean sel) {
        String value = String.valueOf(o.value);
        for (SelectionListener l : selectionListeners.toArray(new SelectionListener[0])) {
            try {
                l.onSelectionChanged(value, sel);
            } catch (Throwable t) {
                // A5：只打单行标记（附消息）——printStackTrace 的异常首行会被 UiVerifyTool
                // 的疑似失败行扫描误收进 failures[]（负向自检的预期异常污染判定列表）；
                // 消息为空时退 SimpleTypeName 兜底可见性
                LOG.warn("SelectionListener threw (ignored): "
                        + (t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName()));
            }
        }
    }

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
        List<Option> before = selectionSnapshot();
        selected.clear();
        if (v != null && !v.isEmpty()) {
            for (String tok : v.split(",")) {
                for (Option o : options) if (String.valueOf(o.value).equals(tok.trim())) { if (!selected.contains(o)) selected.add(o); break; }
            }
        }
        updateDisplay();
        fireSelectionDiff(before);
    }
    @Override public void setInvalid(boolean inv) { this.invalid = inv; repaint(); }

    /**
     * 当前多选标签（按已选顺序）。
     * <p>
     * 标签全量展示（不折叠），size 即已选数。filterable 多选时尾随的输入框
     * 非 AstTag、不在其列。测试与自检用。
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
        return label.toLowerCase(java.util.Locale.ROOT).contains(filter.toLowerCase(java.util.Locale.ROOT));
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
        List<Option> before = selectionSnapshot();
        selected.clear();
        if (field != null) field.setText("");
        updateDisplay();
        rebuildList(null);
        if (popupShown) activeIndex = firstSelectableIndex();   // V2：entries 重建后激活对齐首项（防悬空索引）
        repaint();
        fireSelectionDiff(before);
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
            /**
             * 统一按下处理：把子组件坐标转换到 AstSelect 后走 handlePress（命中 × 清空，否则展开下拉）。
             *
             * @param e 鼠标事件
             */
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
     * 收起下拉（公开口，W11-T2 键盘可达性：程序化开合与自动化测试入口）。
     * <p>
     * <b>多选模式不会在选择项时调用它</b> —— 按用户要求，多选只在「失焦 / 点击弹层外部 / Esc」
     * 时才收起（单选仍在选中后立即收起）。
     */
    public void hidePopup() {
        if (!popupShown) return;
        popup.setVisible(false);
        popupClosed();
        anim.goTo("arrow", 0f);
        repaint();
    }

    /**
     * 展开下拉弹层（公开口，W11-T2 键盘可达性）：重建选项列表，播放箭头动画。
     * <p>V2 键盘导航打开序：绑定就位 → 激活恢复（当前选中项若在 entries 中可见，否则首个
     * 可选条目）→ 激活行滚动入窗 → 既有窗口化（scrollActiveIntoView 内已触发换窗，此调用
     * 与 P3-③ 打开即有可见行的兜底口径一致）。</p>
     */
    public void showPopup() {
        rebuildList(filterable ? field.getText() : null);
        if (remoteProvider != null) {                     // W2-3：远程模式打开即以当前输入取数
            scheduleRemoteFetch(filterable ? field.getText() : "");
        }
        popup.getContent().setPreferredSize(new Dimension(Math.max(180, getWidth()),
                popup.getContent().getPreferredSize().height));
        popup.show(this, 0, getHeight());
        popupShown = true;
        syncKbdBindings();                  // V2：弹层开 → UP/DOWN/ENTER 绑定就位
        activeIndex = restoreActiveIndex(); // V2：激活 = 当前选中项（可见）否则首个可选条目
        scrollActiveIntoView();             // V2：激活行滚动入窗（无选中 → 首项在顶，无位移）
        layoutWindow();     // P3-③：弹层打开（viewport 范围就绪）后再窗口化一次，保证打开即有可见行
        anim.goTo("arrow", 1f);
        repaint();
    }

    /**
     * 弹层关闭统一收口（hidePopup / dismissListener / 单选 choose 三处出口共用）：
     * popupShown 复位、键盘绑定卸下（方向键此后不被消费/劫持）、激活行复位（-1，
     * AstContextMenu「关闭后激活行复位」同先例）。重复调用安全（幂等守卫）。
     */
    private void popupClosed() {
        if (!popupShown) return;
        popupShown = false;
        activeIndex = -1;
        stopRemoteDebounce();   // W2-3：关闭弹层取消挂起的去抖取数（在途请求由世代守卫兜底）
        syncKbdBindings();
    }

    /**
     * 弹层是否展开（公开口，W11-T2 键盘可达性：与 {@link #showPopup()}/{@link #hidePopup()}
     * 配套的可见态查询——自动化测试与程序化联动入口）。
     *
     * @return true 表示下拉弹层当前展开
     */
    public boolean isPopupVisible() { return popupShown; }

    /**
     * 键盘导航键位随弹层开关动态装卸（V2，Ruling-1 安装口径，报告记录）：
     * <ul>
     *   <li><b>组件层 {@code WHEN_ANCESTOR_OF_FOCUSED_COMPONENT} 单一安装</b>：JDK8
     *       {@code JComponent.processKeyBindings} 的解析从焦点属主自身的 WHEN_FOCUSED 开始、
     *       随后自焦点属主本身起逐层向上查 WHEN_ANCESTOR——因此自聚焦（非 filterable，AstSelect
     *       自身 focusable）与 field 聚焦（filterable，事件冒泡沿父链）都命中本层，单一安装、
     *       无双重消费（已对 JDK8 源码逐行核实）。UP/DOWN 在 field 自有键位表中无绑定
     *       （实测 JDK8 LAF 仅 ENTER 有 notify-field-accept），祖先层必然可达。</li>
     *   <li><b>field 层仅 ENTER（filterable）</b>：field 自有 ENTER 绑定会先于祖先层命中并截停，
     *       弹层期间必须覆盖为选择动作；LAF 原值保存、弹层关闭逐位恢复（不得永久覆盖 LAF 键位）。</li>
     * </ul>
     * 弹层未开 = 导航键（UP）不装载不被消费；W11-T2 起闭合态常驻装载 DOWN/ENTER/SPACE →
     * astselect-open（展开弹层，与鼠标点开等价——键盘可达性审计缺陷修复）。
     */
    private void syncKbdBindings() {
        InputMap im = getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
        InputMap fim = (field != null) ? field.getInputMap(JComponent.WHEN_FOCUSED) : null;
        KeyStroke up = KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0);
        KeyStroke down = KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0);
        KeyStroke enter = KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0);
        KeyStroke esc = KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0);
        KeyStroke space = KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0);
        if (popupShown) {
            im.put(esc, "astselect-close");   // ESC 随弹层装卸（二审修复回归：构造期净空对遗留）
            im.put(up, "astselect-up");
            im.put(down, "astselect-down");
            im.put(enter, "astselect-enter");
            if (fim != null) {
                if (!fieldEnterSaved) {     // 只在首次覆盖前保存原值（弹层开关循环多次不改写）
                    fieldEnterSaved = true;
                    savedFieldEnter = fim.get(enter);
                }
                fim.put(enter, "astselect-enter");
            }
        } else {
            im.remove(esc);
            im.remove(up);
            // W11-T2 闭合态展开键：DOWN/ENTER/SPACE 常驻装载为 astselect-open（闭合态按下 →
            // 展开弹层——与鼠标点开等价）；UP 不装载（开合语义向上无意义）。弹层开态的
            // 既有键位（up/down/enter/esc → 导航/选择/关闭）零变化，装载切换仍由本方法统一收口。
            im.put(down, "astselect-open");
            im.put(enter, "astselect-open");
            im.put(space, "astselect-open");
            if (fim != null && fieldEnterSaved) {
                if (savedFieldEnter != null) fim.put(enter, savedFieldEnter);   // 原绑定逐位放回
                else fim.remove(enter);
                fieldEnterSaved = false;
                savedFieldEnter = null;
            }
        }
    }

    /**
     * 键盘导航 Action（V2）：ActionMap 常驻，InputMap 绑定随 {@link #syncKbdBindings()} 装卸。
     * Action 内再守卫 {@code popupShown}（直驱防御 + 关闭态直驱无效的自检口径）。
     */
    private void installKeyboardNav() {
        getActionMap().put("astselect-up", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { if (popupShown) moveActive(-1); }
        });
        getActionMap().put("astselect-down", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { if (popupShown) moveActive(1); }
        });
        // W11-T2 闭合态展开：闭合态按下 DOWN/ENTER/SPACE → 展开弹层（开态守卫 no-op，
        // 键位由 syncKbdBindings 随弹层开关切换到导航/选择绑定）
        getActionMap().put("astselect-open", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { if (!popupShown) showPopup(); }
        });
        AbstractAction enter = new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { enterActive(); }
        };
        getActionMap().put("astselect-enter", enter);
        if (field != null) field.getActionMap().put("astselect-enter", enter);  // field 层绑定经 field 自身 ActionMap 解析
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
        // Esc 收起（键盘可达性；不做焦点环，按项目约定）。
        // WHEN_ANCESTOR 而非 WHEN_FOCUSED：filterable 时焦点在内嵌 field（本组件子组件），
        // WHEN_FOCUSED 不命中（与下方 UP/DOWN/ENTER 的绑定条件同口径）
        // ESC InputMap 装入在 syncKbdBindings（二审修复：上版 put 后立即 remove 为净空操作
        // 且 syncKbdBindings 未加 ESC——弹层开态 Esc 完全失效的回归在此修正）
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
     * 窗口化条目（P3-③）：弹层数据通路的产物 —— 分组标题（String 标记）或选项（Option 引用）。
     * <p>数据段 O(n) 扫描填充、零组件创建；{@link #layoutWindow()} 仅把与视口相交的条目
     * 实例化为组件。String = 分组标题文本（分组变更标记），Option = 选项行数据。</p>
     */
    private final List<Object> entries = new ArrayList<>();

    /**
     * 重建选项列表（P3-③ 两段式：数据段 + 布局段）：按筛选条件过滤，支持分组标题，
     * 无匹配时显示"无匹配数据"。
     * <ul>
     *   <li><b>数据段</b>：O(n) 过滤扫描产出 {@link #entries}（分组标题标记 / Option 引用），
     *       <b>零组件创建</b>；总高 = Σ 条目高（OPTION = {@link #ROW_H}；GROUP = 现场组标题首选高，
     *       每次重建至多度量一次——一次性原型 label 不入组件树，与 {@link #createGroupLabel(String)}
     *       同一构造避免两套口径漂移）。</li>
     *   <li><b>布局段</b>：optionList 为 null 布局（构造期设定），preferred = 总高；可视高仍限在
     *       MAX_VISIBLE_ROWS*ROW_H——限高必须加在 optionScroll 上而不是 optionList 上
     *       （历史教训沿用：若把 view 首选高压到 cap，viewport extent == view 首选高，
     *       滚动条按「不需要」处理；保持 view 自然总高，滚动条按 AS_NEEDED 出现）。
     *       随后 {@link #layoutWindow()} 仅实例化/定位与视口相交的条目（±ROW_H 缓冲）。</li>
     * </ul>
     * 「无匹配数据」空态为单 label 直接放置（非窗口化，spec §2.4）；高度口径与旧实现一致
     * （空态时弹层高 = 空态 label 首选高）。
     * <p>实时筛选（缺陷修复）：field 的 document listener 在弹层开着时以 field.getText()
     * 调用本方法——V1 同步、不去抖，窗口化后本方法为 O(n) 扫描 + O(可见) 组件创建，键入可承受。</p>
     * <p>滚动位策略见两参重载：本重载默认<b>回顶</b>（筛选真变了 / 弹层重开——从头浏览）。</p>
     *
     * @param filter 筛选关键词，null 或空表示不过滤
     */
    private void rebuildList(String filter) {
        rebuildList(filter, false);
    }

    /**
     * {@link #rebuildList(String)} 的滚动位策略重载（审查 Fix Round 1）。
     *
     * @param filter         筛选关键词，null 或空表示不过滤
     * @param preserveScroll true = 保留浏览滚动位与实时筛选视图（「只变选择」的重建，如多选勾选/
     *                       标签 × 关闭——filterable 时按当前输入框文本过滤，不丢键入筛选）；
     *                       false = 回顶（筛选变更 / 弹层打开——entries 总高可能小于原滚动位，
     *                       与 Element filterable「键入后从头浏览」语义一致，防越界空白弹层）。
     *                       保留时钳制到合法范围（新总高不足以支撑原滚动位时贴底/回顶，不空白）。
     */
    private void rebuildList(String filter, boolean preserveScroll) {
        // --- 数据段：O(n) 过滤扫描，零组件创建 ---
        entries.clear();
        String lastGroup = null;
        // W2-3：远程模式不做客户端过滤（服务端已按关键词过滤，双重口径会截胡服务端模糊结果——spec 决策 1）
        String localFilter = (remoteProvider != null) ? null : filter;
        for (Option o : options) {
            if (localFilter != null && !localFilter.isEmpty() && !matches(o.label, localFilter)) continue;
            if (o.group != null && !o.group.equals(lastGroup)) {
                lastGroup = o.group;
                entries.add(o.group);            // String = 分组标题标记
            }
            entries.add(o);
        }
        // W2-3 allowCreate：判定词 = 显式筛选词（远程模式回落键入文本）；无 label 严格 equals
        // 匹配才在首位插创建行（spec 决策 4）；创建行走既有 OptionRow/键盘/窗口化路径
        if (allowCreate) {
            String createFrom = (filter != null && !filter.isEmpty()) ? filter
                    : ((remoteProvider != null && field != null) ? field.getText() : null);
            if (createFrom != null && !createFrom.isEmpty()) {
                boolean exact = false;
                for (Option o : options) if (createFrom.equals(o.label)) { exact = true; break; }
                if (!exact) entries.add(0, new CreateOption(createFrom));
            }
        }
        int groupH = -1, total = 0;
        for (Object e : entries) {
            if (e instanceof String) {
                if (groupH < 0) groupH = measureGroupHeaderH();
                total += groupH;
            } else {
                total += ROW_H;
            }
        }
        // --- 布局段准备：清组件树 + 总高口径（组件由 layoutWindow 按窗口实例化）---
        optionList.removeAll();
        if (entries.isEmpty()) {
            // W2-3：远程取数中显示 loading 文案（含去抖窗口），否则无匹配
            JLabel empty = new JLabel(remoteFetching
                    ? AstMessages.get("select.remote-loading") : AstMessages.get("select.no-match"));
            empty.setForeground(theme().getTextSecondary()); // S-1：原硬编码 0x909399 系 light 值
            empty.setBorder(new EmptyBorder(theme().getSpaceSm(), theme().getSpaceMd(), theme().getSpaceSm(), 0)); // 归档：10→spaceSm、12→spaceMd（spec §9.3）
            Dimension ep = empty.getPreferredSize();
            empty.setBounds(0, 0, Math.max(180, getWidth()), ep.height);
            optionList.add(empty);
            total = ep.height;                       // 与旧实现一致：空态时弹层高 = 空态 label 高
        }
        optionList.setPreferredSize(new Dimension(Math.max(180, getWidth()), total));
        optionScroll.setPreferredSize(new Dimension(Math.max(180, getWidth()),
                Math.max(ROW_H * 3, Math.min(total, MAX_VISIBLE_ROWS * ROW_H))));
        // 滚动位策略（审查 Fix Round 1）：默认回顶——筛选变更后 entries 总高可能小于原滚动位
        // （视口 y 越界 → 空白弹层），与 Element filterable 语义一致；preserveScroll 时保留
        // 浏览位置并钳制到合法范围。setViewPosition 触发视口 ChangeListener → layoutWindow。
        JViewport vp = optionScroll.getViewport();
        int curY = vp.getViewPosition().y;
        if (preserveScroll && curY > 0) {
            int extent = vp.getHeight() > 0 ? vp.getHeight() : optionScroll.getPreferredSize().height;
            vp.setViewPosition(new Point(0, Math.max(0, Math.min(curY, total - extent))));
        } else {
            vp.setViewPosition(new Point(0, 0));
        }
        optionList.revalidate();
        optionList.repaint();
        layoutWindow();
        // 批次三 · 3a 审查修复：筛选/选项变化路径（filterChanged、setOptions 族）不经
        // updateDisplay → refreshSelectAllBar，全选行勾选态在此收口同步（绘制文案读
        // live allFilteredSelected，CHECKED 不能落后于可见文案）
        selectAllRow.setSelected(allFilteredSelected());
    }

    /**
     * 窗口化布局（P3-③，Ruling-1）：仅实例化/定位与 optionScroll 视口相交的条目
     * （±{@link #ROW_H} 缓冲），越窗组件移除。
     * <p><b>结构性不变量</b>：弹层打开后 optionList 子组件数 ≤ 可见行数 + 缓冲——
     * 窗口跨度 = 视口 192px + 上下各 32px 缓冲 = 256px，相交条目数 ≤ ⌈256 / h<sub>min</sub>⌉ + 1：
     * 全选项行（h = ROW_H = 32）→ ≤ 9；组标题更矮的现场主题（h = 字高 + spaceSm + spaceXs
     * ≥ 24px）→ ≤ 12。两种极端均落在 selfCheck 的 ≤ 12 结构断言内（万级/百万级选项下组件数恒小）。</p>
     * <p><b>触发时机</b>：optionScroll viewport ChangeListener（滚动/视口尺寸变化）、
     * 弹层打开（showPopup）、rebuildList 之后。</p>
     * <p><b>复杂度</b>：线性扫描 entries 定位相交区间，末端提前退出——每次滚动/重建一次
     * O(n)，10k 条目 ~0.1ms 量级，V1 可接受（裁定 Ruling-1；二分优化属 V2）。
     * 每窗重建组件（不池化复用）同属 V1 裁定（spec §4）。</p>
     * <p>弹层未开（popupShown = false）时直接跳过：视口尚无真实范围，组件创建推迟到
     * showPopup 打开弹层后进行，程序性 rebuild（选中/清空回填）保持零窗口成本。</p>
     */
    private void layoutWindow() {
        if (entries.isEmpty() || !popupShown) return;
        Rectangle vis = optionScroll.getViewport().getViewRect();
        int vh = vis.height > 0 ? vis.height : optionScroll.getPreferredSize().height; // 弹层刚开尚未布局时退回限高
        int top = vis.y - ROW_H, bottom = vis.y + vh + ROW_H;
        int w = optionList.getWidth() > 0 ? optionList.getWidth() : Math.max(180, getWidth());
        int groupH = -1;
        optionList.removeAll();
        int y = 0;
        for (Object e : entries) {
            int h;
            if (e instanceof String) {
                if (groupH < 0) groupH = measureGroupHeaderH();
                h = groupH;
            } else {
                h = ROW_H;
            }
            if (y >= bottom) break;                  // 窗口之后条目不必再扫（y 单调递增）
            if (y + h > top && y < bottom) {         // 与 [top, bottom) 相交才实例化
                Component c = (e instanceof String) ? createGroupLabel((String) e) : new OptionRow((Option) e);
                c.setBounds(0, y, w, h);
                optionList.add(c);
            }
            y += h;
        }
        optionList.repaint();    // null 布局 + preferredSize 已定：无需 revalidate，重绘窗口组件即可
    }

    /**
     * 筛选输入变化（document 事件，P3-③ 实时筛选缺陷修复）：弹层开着则同步重建（V1 不去抖），
     * 且回顶（筛选真变了——preserveScroll = false）。
     * <p>已知无害旁路（审查 M5，defer 记录）：单选 filterable 选中时 {@link #choose(Option)}
     * 的 {@code field.setText(label)} 会先经此处触发一次按 label 过滤的中间重建——随后弹层
     * 即收起、choose 再做全量重建，中间帧不可见，无行为影响。</p>
     */
    private void filterChanged() {
        if (popupShown) {
            if (remoteProvider != null) {
                scheduleRemoteFetch(field.getText());   // W2-3：远程模式键入去抖取数，不本地过滤
                return;
            }
            rebuildList(field.getText());
            activeIndex = firstSelectableIndex();   // V2：筛选变更 → 激活重置首个可选条目（裁定「0」语义）
        }
    }

    // ==================== V2 键盘导航（spec 2026-09-26-select-kbd：弹层开时的 ↑↓/Enter）====================

    /**
     * @return 键盘激活行索引（<b>entries 坐标</b>，非组件索引——窗口化下组件是视口切片）；
     *         -1 = 无激活（弹层关闭态复位）。selfCheck/业务探针用。
     */
    public int getActiveIndex() { return activeIndex; }

    /**
     * 首个可选条目（Option 实体，跳过分组标题标记）索引；无（空/全无匹配）→ -1。
     * <p>筛选变更的「重置 0」按此口径落地：entries 坐标 0 可能是分组标题，激活必须落在可选行上。</p>
     */
    private int firstSelectableIndex() {
        for (int i = 0; i < entries.size(); i++) if (entries.get(i) instanceof Option) return i;
        return -1;
    }

    /**
     * 弹层打开的激活恢复（spec §2 裁定：打开 → 当前选中项若可见）：当前选中项（首个命中）
     * 在 entries 中的位置；未选中或被筛选掉 → 首个可选条目。
     */
    private int restoreActiveIndex() {
        for (int i = 0; i < entries.size(); i++) {
            Object e = entries.get(i);
            if (e instanceof Option && selected.contains(e)) return i;
        }
        return firstSelectableIndex();
    }

    /**
     * 第 index 个条目的条目位 y（entries 坐标累计高；与 layoutWindow 同一口径：
     * 分组标题 = 现场度量 {@link #measureGroupHeaderH()}，选项 = {@link #ROW_H}）。
     * 激活行滚动入窗定位用。
     */
    private int entryY(int index) {
        int y = 0, groupH = -1;
        for (int i = 0; i < index && i < entries.size(); i++) {
            if (entries.get(i) instanceof String) {
                if (groupH < 0) groupH = measureGroupHeaderH();
                y += groupH;
            } else {
                y += ROW_H;
            }
        }
        return y;
    }

    /**
     * ↑↓ 循环移动激活行（V2）：activeIndex = (active + delta) mod n（循环，↑ 从首项绕到末项——
     * AstContextMenu 先例），跳过分组标题标记；激活行越出视口自动滚动入窗（{@link
     * #scrollActiveIntoView()} → setViewPosition → 既有视口 ChangeListener 换窗）。
     * 仅弹层开着可移动（Action 内守卫 + 本方法再守卫，直驱双保险）。
     */
    private void moveActive(int delta) {
        int n = entries.size();
        if (!popupShown || n == 0) return;
        int i = activeIndex;
        for (int step = 0; step < n; step++) {          // 至多绕一圈
            i = ((i + delta) % n + n) % n;              // 循环（负数取模回绕）
            if (entries.get(i) instanceof Option) { activeIndex = i; break; }
        }
        scrollActiveIntoView();
        optionList.repaint();   // 未发生滚动时旧/新激活行也要刷新（滚动路径由 layoutWindow 重绘）
    }

    /**
     * Enter 触发激活行（V2）：单选 = 选择激活项并收起（同点击，{@link #choose(Option)}）；
     * 多选 = 翻转勾选、弹层保持、滚动位保留（round-1 语义）；禁用项无效果（与点击守卫一致）。
     */
    private void enterActive() {
        if (!popupShown || activeIndex < 0 || activeIndex >= entries.size()) return;
        Object e = entries.get(activeIndex);
        if (e instanceof Option && !((Option) e).disabled) choose((Option) e);
    }

    /**
     * 激活行滚动入窗（V2，spec §2）：行顶越出视口上缘 → 行顶对齐；行底越出下缘 → 行底对齐
     * viewport 下缘。setViewPosition 触发既有视口 ChangeListener 换窗（P3-③ 机制）；末尾显式
     * {@link #layoutWindow()} 兜底（弹层刚开 vh 回退路径，与 showPopup 打开序同口径）。
     */
    private void scrollActiveIntoView() {
        if (activeIndex < 0 || activeIndex >= entries.size()) return;
        if (!(entries.get(activeIndex) instanceof Option)) return;   // 激活只落可选行（防御）
        JViewport vp = optionScroll.getViewport();
        Rectangle vis = vp.getViewRect();
        int vh = vis.height > 0 ? vis.height : optionScroll.getPreferredSize().height; // 弹层刚开尚未布局时退回限高
        int y = entryY(activeIndex);
        if (y < vis.y) {
            vp.setViewPosition(new Point(0, y));                    // 顶部越出 → 行顶对齐
        } else if (y + ROW_H > vis.y + vh) {
            vp.setViewPosition(new Point(0, y + ROW_H - vh));       // 底部越出 → 行底对齐下缘
        }
        layoutWindow();
    }

    /**
     * 构造分组标题 label（数据度量与窗口布局共用同一构造，避免两套口径漂移）。
     *
     * @param group 分组名称
     * @return 分组标题 label
     */
    private JLabel createGroupLabel(String group) {
        JLabel g = new JLabel(group);
        g.setForeground(theme().getTextSecondary()); // S-1：原硬编码 0x909399 系 light 值
        g.setFont(theme().getFontSmall());
        g.setBorder(new EmptyBorder(theme().getSpaceSm(), theme().getSpaceMd(), theme().getSpaceXs(), 0)); // 归档：6→spaceSm、12→spaceMd、4→spaceXs（spec §9.3）
        return g;
    }

    /**
     * 分组标题首选高（现场度量：一次性原型 label，不入组件树）。
     *
     * @return 组标题条目高度（px）
     */
    private int measureGroupHeaderH() {
        return createGroupLabel("测").getPreferredSize().height;
    }

    /**
     * 选择一个选项：多选切换选中/取消，单选直接选中并收起弹层。
     *
     * @param o 要选择的选项
     */
    private void choose(Option o) {
        if (o instanceof CreateOption) {   // W2-3 allowCreate：物化为普通选项（干净 label/value）再走既有路径
            String t = ((CreateOption) o).typed;
            Option plain = null;
            for (Option exist : options) if (t.equals(exist.label)) { plain = exist; break; }
            if (plain == null) { plain = new Option(t, t); options.add(plain); }
            o = plain;
        }
        List<Option> before = selectionSnapshot();
        if (multiple) {
            // 换行自适应高度：选中/取消可能引起本组件 resize（高度增长）——先豁免
            // 弹层的「宿主 resize 即关闭」（一次性良性豁免，触发时重锚到新框正下方）
            if (popupShown) popup.suppressNextInvokerResizeRelocate(600);
            if (selected.contains(o)) selected.remove(o);
            else selected.add(o);
        } else {
            selected.clear();
            selected.add(o);
            if (filterable) field.setText(o.label);
            popup.setVisible(false);
            popupClosed();          // V2：统一关闭收口（绑定卸下 + 激活复位）
            anim.goTo("arrow", 0f);
        }
        updateDisplay();
        if (multiple && popupShown) {
            // 多选弹层保持打开：仅重放选中态（√ 标记）——保留浏览滚动位，且**保留实时筛选视图**：
            // 筛选词取当前输入框文本（终审 Fix Round 2——fix round 1 的 null 会把键入筛选丢回
            // 全量列表）；非 filterable 时 field 为 null → 不过滤。无激活筛选时筛选与总高均未
            // 变化，回顶会让用户在长多选列表中每勾/取消一项就丢失位置（旧实现即保留滚动位）。
            rebuildList(filterable ? field.getText() : null, true);
        } else {
            rebuildList(null);      // 单选：弹层随选中收起，重建只影响下次打开（回顶无可见影响）
        }
        repaint();
        fireSelectionDiff(before);  // B2：点击/Enter 选中变化通知（同值重选 diff 为空 → 不触发）
    }

    // ==================== II1 全选行 / 标签折叠 ====================

    /**
     * 设置多选全选行开关（II1）：开启后弹层顶部固定一行「全选 / 取消全选」——
     * 未全选点击 = 选中当前筛选视图内全部选项；已全选点击 = 清空这些选项
     * （SelectionListener 逐值通知，与单选/勾选同语义）。
     * <p>仅多选生效：单选组件设置本开关静默无效（无批量语义）。</p>
     *
     * @param enabled true 开启全选行
     */
    public void setSelectAllEnabled(boolean enabled) {
        this.selectAllEnabled = enabled;
        refreshSelectAllBar();
    }

    /** 全选行开关当前状态。 */
    public boolean isSelectAllEnabled() { return selectAllEnabled; }

    /**
     * 设置多选标签折叠上限（II1）：超出 {@code n} 个已选标签时折叠为 {@code +N}
     * 标签（点击展开全部，「收起」标签回折叠态）。{@code 0}=不折叠（默认，
     * 维持既有全量展示语义）。
     *
     * @param n 折叠上限（≥0）
     * @throws IllegalArgumentException n &lt; 0
     */
    public void setMaxTagCount(int n) {
        if (n < 0) throw new IllegalArgumentException("maxTagCount must be >= 0, got " + n);
        this.maxTagCount = n;
        this.tagsExpanded = false;
        updateDisplay();
    }

    /** 标签折叠上限当前值。 */
    public int getMaxTagCount() { return maxTagCount; }

    /** 标签是否处于展开态（折叠场景下点过 +N）。 */
    public boolean isTagsExpanded() { return tagsExpanded; }

    /** 设置标签展开/折叠态（仅 maxTagCount&gt;0 且超出上限时有视觉差异）。 */
    public void setTagsExpanded(boolean expanded) {
        this.tagsExpanded = expanded;
        updateDisplay();
    }

    /** 当前筛选视图内（entries 中的 Option）选项是否已全部选中（空集视为未全选）。 */
    boolean allFilteredSelected() {
        List<Option> view = filteredOptions();
        if (view.isEmpty()) return false;
        for (Option o : view) if (!selected.contains(o)) return false;
        return true;
    }

    /**
     * 当前筛选视图内的选项集合：直接从 options 现算（不依赖 entries——弹层未开时
     * entries 可能是陈旧快照；matches 与 rebuildList 同一过滤口径，null/空=不过滤）。
     */
    private List<Option> filteredOptions() {
        String f = (filterable && field != null) ? field.getText() : null;
        List<Option> view = new ArrayList<Option>();
        for (Option o : options) {
            if (f != null && !f.isEmpty() && !matches(o.label, f)) continue;
            view.add(o);
        }
        return view;
    }

    /**
     * 全选/反选当前筛选视图：未全选 → 全选；已全选 → 清空该集。
     * 批量写点（一次 rebuild/updateDisplay，选择通知逐值触发，与既有语义一致）。
     * 包内可见（自检直驱，AstTree.toggleCheck 同先例口径）。
     */
    void toggleSelectAll() {
        if (!multiple) return;
        List<Option> before = selectionSnapshot();
        List<Option> view = filteredOptions();
        if (allFilteredSelected()) {
            selected.removeAll(view);
        } else {
            for (Option o : view) if (!selected.contains(o)) selected.add(o);
        }
        if (popupShown) popup.suppressNextInvokerResizeRelocate(600);   // 高度可能变化（同 choose）
        updateDisplay();
        if (popupShown) rebuildList(filterable ? field.getText() : null, true);
        repaint();
        fireSelectionDiff(before);
    }

    /** 刷新全选行可见性/勾选态（updateDisplay 与 setSelectAllEnabled 的写点；
     * 勾选态同步到 selected → AccessibleState.CHECKED，批次三 · 3a）。 */
    private void refreshSelectAllBar() {
        selectAllRow.setVisible(multiple && selectAllEnabled);
        selectAllRow.setSelected(allFilteredSelected());
        selectAllRow.repaint();
    }

    /** +N 折叠标签（点击展开全部；不带 ×）。 */
    private AstTag createMoreTag(int hidden) {
        AstTag tag = new AstTag(AstMessages.getFmt("select.moreTags", hidden), AstTag.Type.INFO, false);
        tag.setEffect(AstTag.Effect.LIGHT);
        tag.setSize(TIER_TAG[tier]);
        tag.setEnabled(isEnabled());
        tag.addMouseListener(new MouseAdapter() {
            /** 点击折叠标签：展开全部已选标签（事件止于本组件，不上溯开弹层）。 */
            @Override public void mousePressed(MouseEvent e) {
                if (isEnabled()) setTagsExpanded(true);
            }
        });
        return tag;
    }

    /** 「收起」标签（展开态点击回到折叠态；不带 ×）。 */
    private AstTag createCollapseTag() {
        AstTag tag = new AstTag(AstMessages.get("select.collapseTags"), AstTag.Type.INFO, false);
        tag.setEffect(AstTag.Effect.LIGHT);
        tag.setSize(TIER_TAG[tier]);
        tag.setEnabled(isEnabled());
        tag.addMouseListener(new MouseAdapter() {
            /** 点击收起：回到折叠态。 */
            @Override public void mousePressed(MouseEvent e) {
                if (isEnabled()) setTagsExpanded(false);
            }
        });
        return tag;
    }

    /**
     * 重建显示区。
     * <p>
     * 多选时标签**全量展示**：宽度不足由 {@link TagsLayout} 自动换行成多行，
     * 组件高度随行数自适应（单行内保持档位高度、垂直居中，见 {@link #getPreferredSize()}）；
     * filterable 时输入框尾随标签流参与换行。单选显示选中项 label。
     */
    private void updateDisplay() {
        tagsPanel.removeAll();
        // W12-T3 占位墨切换（单选）：空选择显示占位（textPlaceholder），选中值走 textRegular
        showingPlaceholder = !multiple && selected.isEmpty();
        if (multiple) {
            // 2026-10-04 需求：多选标签全量展示不折叠，宽度不足由 TagsLayout 换行
            // 成多行、组件高度随行数自适应（单行内保持档位高度垂直居中）
            int limit = (maxTagCount > 0 && !tagsExpanded) ? maxTagCount : Integer.MAX_VALUE;
            int shown = 0;
            for (Option o : selected) {
                if (shown >= limit) break;          // II1 折叠：超出上限不渲染（+N 折叠 tag 承接）
                tagsPanel.add(createTag(o));
                shown++;
            }
            if (maxTagCount > 0 && selected.size() > maxTagCount) {
                tagsPanel.add(tagsExpanded ? createCollapseTag() : createMoreTag(selected.size() - shown));
            }
            if (filterable) tagsPanel.add(field);   // 输入框尾随标签流（换行参与）
            // a11y 最小语义（B4）：多选标签区 AccessibleName = 已选概要
            tagsPanel.getAccessibleContext().setAccessibleName(AstMessages.getFmt("select.selected.count", selected.size()));
            // 高度为覆写 getter 型（随行数变化），须显式 revalidate 容器才重排
            revalidate();
        } else {
            // W12-T3：空选择显示生效占位文本（effectivePlaceholder 单一来源——显示/a11y 同源两处）
            display.setText(selected.isEmpty() ? effectivePlaceholder() : selected.get(0).label);
            // 显示区在空间不足时会省略号截断：完整内容必须经 tooltip 可见
            display.setToolTipText(selected.isEmpty() ? null : selected.get(0).label);
            // a11y 最小语义（B4）：单选显示区 AccessibleName 与 tooltip 同源
            display.getAccessibleContext().setAccessibleName(
                    selected.isEmpty() ? null : selected.get(0).label);
        }
        // M3-14 无障碍基础：触发框（本组件）级 AccessibleName —— 屏幕阅读器感知当前选择
        updateTriggerAccessibleName();
        tagsPanel.revalidate();
        tagsPanel.repaint();
        refreshSelectAllBar();   // II1：选择变化刷新全选行勾选态/文案
        updateClear();
    }

    /**
     * M3-14 无障碍基础：触发框 AccessibleName 单一来源。
     * <p>单选 = 选中项 label；未选 = 生效占位（W12-T3：显式 {@link #setPlaceholder(String)} 值优先，
     * null 回落既有占位键 {@code cascader.placeholder}「请选择」——与 Element UI el-select
     * 默认占位同文案，不另造键）。多选 = {@code select.selected.count} 已选概要（标签区 B4
     * 语义同款）。构造期（空选择占位态）与每次 {@link #updateDisplay()}
     * （选值/清空/宽度变化重排）均经此刷新。</p>
     */
    private void updateTriggerAccessibleName() {
        String name;
        if (multiple) {
            name = AstMessages.getFmt("select.selected.count", selected.size());
        } else {
            // W12-T3：空选择占位同源（显式 setPlaceholder 值优先，null 回落 i18n 键 cascader.placeholder）
            name = selected.isEmpty() ? effectivePlaceholder() : selected.get(0).label;
        }
        getAccessibleContext().setAccessibleName(name);
    }

    /** 标签区可用宽度（未布局时退回默认宽度）。 */
    /**
     * 计算标签区可用宽度（扣除内边距、箭头区域和筛选输入框宽度）。
     *
     * @return 可用宽度（像素）
     */
    private int tagsAvailWidth() {
        int w = getWidth() > 0 ? getWidth() : DEFAULT_W;
        // filterable 多选的输入框已是标签流内项（随标签换行），不再额外扣宽
        return Math.max(24, w - theme().getSpaceMd() - theme().getSpaceXs() - TAGS_RESERVED_R);
    }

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
        tag.setOnClosed(() -> deselectOption(o));
        return tag;
    }

    /**
     * 移除单个已选项（批六追加 B2 起为标签 × 关闭的统一写点出口）：
     * 只变选择——弹层若开着保留滚动位与实时筛选视图（与多选勾选同口径，
     * filterable 时按当前输入框文本过滤，不丢键入筛选）。
     * 包内可见（自检模拟标签 × 路径，AstTree.toggleCheck 同先例口径）。
     *
     * @param o 要移除的已选选项
     */
    void deselectOption(Option o) {
        List<Option> before = selectionSnapshot();
        selected.remove(o);
        updateDisplay();
        rebuildList(filterable ? field.getText() : null, true);
        repaint();
        fireSelectionDiff(before);  // B2：标签 × 选中变化通知
    }

    /**
     * 多行换行流式布局（2026-10-04 需求改造，原单行 + 垂直居中版退役）：
     * 按当前可用宽（组件宽 − 内边距 − 箭头预留）逐项排布，放不下换行，
     * 行距 {@link #TAG_GAP}；内容总高小于容器高时整体垂直居中（单行场景
     * 保持档位高度观感），超出时自顶向下铺满。preferred 高按同一算法随行数返回。
     */
    private class TagsLayout implements LayoutManager {
        @Override public void addLayoutComponent(String name, Component comp) { }
        @Override public void removeLayoutComponent(Component comp) { }

        /** 流内项的折行计量宽：field 按 16px 计（尾随窄条口径——标签优先满行），
         *  其余按自身首选宽。 */
        private int metricWidth(Component c) {
            return c == field ? Math.max(16, TAG_GAP) : c.getPreferredSize().width;
        }

        /** 按可用宽模拟换行：返回每行行高（供 preferred 高与 layout 共用同一算法）。 */
        private java.util.List<Integer> rowHeights(int avail) {
            java.util.List<Integer> rows = new java.util.ArrayList<Integer>();
            int x = 0, rowH = 0;
            for (Component c : parent()) {
                int w = metricWidth(c);
                if (x > 0 && x + w > avail) { rows.add(rowH); x = 0; rowH = 0; }
                x += w + TAG_GAP;
                rowH = Math.max(rowH, c.getPreferredSize().height);
            }
            rows.add(rowH);
            return rows;
        }

        private java.util.List<Component> parent() {
            return java.util.Arrays.asList((Component[]) tagsPanel.getComponents());
        }

        private int contentHeight(int avail) {
            int h = 0;
            for (int rh : rowHeights(avail)) h += rh;
            return h + Math.max(0, rowHeights(avail).size() - 1) * TAG_GAP;
        }

        @Override public Dimension preferredLayoutSize(Container parent0) {
            Insets in = parent0.getInsets();
            int singleW = 0, n = 0;
            for (Component c : parent0.getComponents()) {
                singleW += c.getPreferredSize().width;
                n++;
            }
            if (n > 1) singleW += (n - 1) * TAG_GAP;
            // avail 与 wrapHeight/layoutContainer 同源同值（tagsAvailWidth 已扣面板 inset
            // 与箭头预留，从 in.left 起排）——两套口径会在临界宽度产生「高度按窄口径
            // 换行、排版按宽口径不换」的空行（2026-10-04 用户实测：两标签后新行空白）
            int h = contentHeight(Math.max(24, tagsAvailWidth()));
            return new Dimension(in.left + singleW + in.right, in.top + h + in.bottom);
        }

        @Override public Dimension minimumLayoutSize(Container parent0) {
            Insets in = parent0.getInsets();
            return new Dimension(in.left + in.right, in.top + in.bottom);
        }

        @Override public void layoutContainer(Container parent0) {
            Insets in = parent0.getInsets();
            // 与 preferredLayoutSize/wrapHeight 同源（组件宽口径，而非 tagsPanel 实宽——
            // 后者不含箭头预留已由 east 排除，等效宽 ~20px，临界宽度不换行产生空行）
            int avail = Math.max(24, tagsAvailWidth());
            int contentH = contentHeight(avail);
            int inner = parent0.getHeight() - in.top - in.bottom;
            int y = in.top + Math.max(0, (inner - contentH) / 2);   // 内容矮时整体垂直居中
            int x = in.left, rowH = 0;
            for (Component c : parent0.getComponents()) {
                Dimension d = c.getPreferredSize();
                int mw = metricWidth(c);
                if (x > in.left && x - in.left + mw > avail) { // 换行
                    y += rowH + TAG_GAP;
                    x = in.left;
                    rowH = 0;
                }
                int cw = mw;
                if (c == field) {
                    // 尾随填充：吃本行剩余（计量宽 16 保底），整行空时取 FIELD_MIN_W——
                    // 标签优先满行，输入区自适应余量，不反向挤压标签
                    int remain = avail - (x - in.left);
                    cw = x == in.left ? Math.min(FIELD_MIN_W, avail)
                                      : Math.max(16, Math.min(remain, FIELD_MIN_W));
                }
                c.setBounds(x, y, cw, d.height);
                x += cw + TAG_GAP;
                rowH = Math.max(rowH, d.height);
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
        // S-1：默认边框 controlBorder（Wave3 ⑥ N1 起派生墨，对 fillBlank ≥3:1）、禁用边框 borderLight（light=#E4E7ED 一致）
        Color border = isEnabled() ? (highlighted ? borderInk() : theme().getControlBorder()) : theme().getBorderLight();
        if (invalid) border = invalidInk();
        // S-6：圆角走主题圆角 token（arc=直径语义，radiusBase*2 → 半径 4px，与输入家族一致，
        // light/dark 下与旧硬编码 8 逐像素零变化）
        int radius = borderRadius();
        Shape shape = new RoundRectangle2D.Float(0.5f, 0.5f, getWidth() - 1, getHeight() - 1, radius, radius);
        // 字段底 = 主题 fillBlank（light #FFFFFF 零变化；dark 下不再白底浅字）
        g2.setColor(isEnabled() ? theme().getFillBlank() : theme().getFillBase());
        g2.fill(shape);
        g2.setColor(border);
        // 高亮只变色不变宽（2026-11-27 用户实测缺陷修复）：描边恒 1px——原实现高亮时切 2px，
        // 展开/聚焦瞬间边框变粗。高亮态仅靠描边色（controlBorder→borderInk）表达。
        g2.setStroke(new BasicStroke(1f));
        g2.draw(shape);

        float clearP = anim.getProgress("clear");
        float ax = getWidth() - 18f, ay = getHeight() / 2f;
        if (clearP < 0.5f) {
            Graphics2D a2 = (Graphics2D) g2.create();
            a2.rotate(Math.PI * arrowAngle, ax, ay);
            a2.setColor(isEnabled() ? theme().getTextPlaceholder() : theme().getTextDisabled());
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
     * 边框圆角（S-6 圆角语义统一）：走主题圆角 token {@code radiusBase*2}
     * （arc=直径 → 半径 4px，与 AstInput/AstButton 家族一致；light/dark 下与旧硬编码 8 逐像素零变化）。
     *
     * @return 圆角直径（像素，arc 语义）
     */
    private int borderRadius() {
        return theme().getRadiusBase() * 2;
    }

    /**
     * 下拉选项行组件：支持 hover 高亮、选中态、禁用态。
     */
    /**
     * II1 全选行：弹层 NORTH 固定行（不参与窗口化渲染）。左勾选框（已全选画 √）+
     * 「全选 / 取消全选」文案；hover 淡染与选项行同款视觉；点击（鼠标/键盘）切换批量选择。
     */
    private class SelectAllRow extends AstInteractiveComponent {
        /**
         * 无障碍角色（批次三 · 3a 设计 §4 映射表）：复选框（勾选语义）。
         * 语义名 = 全选文案（select.selectAll，绘制文案同键族）；勾选态经 CHECKED 暴露
         * （refreshSelectAllBar 写点同步 selected）。
         */
        @Override
        protected javax.accessibility.AccessibleRole accessibleRole() {
            return javax.accessibility.AccessibleRole.CHECK_BOX;
        }

        @Override
        protected javax.accessibility.AccessibleState selectedAccessibleState() {
            return javax.accessibility.AccessibleState.CHECKED;
        }

        @Override
        protected String accessibleName() {
            return AstMessages.get("select.selectAll");
        }

        /** 构造全选行：手型光标（行高与选项行同档）。 */
        SelectAllRow() {
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        /** 点击（含键盘 Space/Enter 的 doClick 路径）= 批量切换。 */
        @Override protected void onActionPerformed() { toggleSelectAll(); }

        /** 自检（基类抽象要求）：全选行墨色对 fillBlank 对比度 AA 断言。 */
        @Override protected void selfCheck() {
            assertContrast(theme().getPrimaryTextDeep(), theme().getFillBlank(), "AstSelect selectAll check");
            assertContrast(theme().getTextRegular(), theme().getFillBlank(), "AstSelect selectAll label");
        }

        /** 首选尺寸：宽随触发框（下限 180），高与选项行同档。 */
        @Override public Dimension getPreferredSize() {
            return new Dimension(Math.max(180, AstSelect.this.getWidth()), ROW_H);
        }

        /** 绘制：hover 淡染底 + 勾选框（已全选 √，primaryTextDeep 对 fillBlank AA）+ 文案。 */
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            float h = hoverProgress();
            if (h > 0) {
                g2.setColor(lerp(theme().getFillBlank(), theme().getFillBase(), h));
                g2.fillRect(0, 0, getWidth(), getHeight());
            }
            Color ink = theme().getPrimaryTextDeep();
            assertContrast(ink, theme().getFillBlank(), "AstSelect selectAll check");
            g2.setColor(ink);
            g2.setStroke(new BasicStroke(1.6f));
            int bx = theme().getSpaceMd();
            int by = (getHeight() - 14) / 2;
            g2.draw(new java.awt.geom.RoundRectangle2D.Float(bx + 0.5f, by + 0.5f, 13, 13, 3, 3));
            if (allFilteredSelected()) {
                g2.drawLine(bx + 3, by + 7, bx + 6, by + 10);
                g2.drawLine(bx + 6, by + 10, bx + 11, by + 3);
            }
            g2.setFont(theme().getFontBase());
            g2.setColor(theme().getTextRegular());
            assertContrast(theme().getTextRegular(), theme().getFillBlank(), "AstSelect selectAll label");
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(allFilteredSelected() ? AstMessages.get("select.deselectAll")
                    : AstMessages.get("select.selectAll"), bx + 22, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }

    private class OptionRow extends AstInteractiveComponent {
        private final Option option;

        /**
         * 无障碍角色（批次三 · 3a 设计 §4 映射表）：列表项（禁用项由 ENABLED 缺席表达）。
         * 语义名 = 选项文字。
         */
        @Override
        protected javax.accessibility.AccessibleRole accessibleRole() {
            return javax.accessibility.AccessibleRole.LIST_ITEM;
        }

        @Override
        protected String accessibleName() {
            return option != null ? option.label : null;
        }

        OptionRow(Option o) {
            this.option = o;
            setPreferredSize(new Dimension(Math.max(180, AstSelect.this.getWidth()), 32));
            if (option.disabled) setEnabled(false);
            addMouseListener(new MouseAdapter() {
                /**
                 * 选项行点击：非禁用即选中该项（choose）。
                 *
                 * @param e 鼠标事件（未使用）
                 */
                public void mousePressed(MouseEvent e) { if (!option.disabled) choose(option); }
            });
        }

        /**
         * 选项行不是切换模式，恒返回 {@code false}。
         *
         * @return {@code false}
         */
        @Override
        protected boolean isToggleMode() {
            return false;
        }

        /**
         * 空自检（内部类，自检由外部类负责）。
         */
        @Override
        protected void selfCheck() {
            // 内部类，自检由外部类负责
        }

        /**
         * 选项行绘制：hover / 键盘激活行底淡染（同源派生底色）+ 文字（禁用走淡化墨）。
         *
         * @param g 画布
         */
        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            if (!option.disabled) {
                // 行底渐变：fillBlank → fillBase（light 与旧 #FFFFFF→#F5F7FA 逐像素一致；dark 下随主题）。
                // V2 键盘激活行（activeIndex 命中本行）画 hover 同款满进度淡染——与鼠标 hover 同一派生
                // 底色，二者同底重叠无视觉差（Ruling-2 简化记录：不做互斥状态机，激活行恒有高亮）。
                float tint = Math.max(hoverProgress(), isKeyboardActive() ? 1f : 0f);
                g2.setColor(lerp(theme().getFillBlank(), theme().getFillBase(), tint));
                g2.fillRect(0, 0, getWidth(), getHeight());
            }
            boolean isSel = selected.contains(option);
            g2.setFont(theme().getFontBase());
            g2.setColor(option.disabled ? disabledInk()
                    : (isSel ? selectedInk() : theme().getTextRegular()));
            FontMetrics fm = g2.getFontMetrics();
            String text = option.label + (multiple && isSel ? "  \u221a" : "");
            // 2026-11-30 审计修复（高：长选项硬裁无省略无 tooltip）——按行宽 ellipsize + 行级 tooltip
            int availW = getWidth() - theme().getSpaceMd() * 2;
            if (fm.stringWidth(text) > availW) text = AstSelect.ellipsize(fm, text, availW);
            setToolTipText(option.label);
            g2.drawString(text, theme().getSpaceMd(), (getHeight() - fm.getHeight()) / 2f + fm.getAscent()); // S1：选项行左缘 12→16（md token）
            g2.dispose();
        }

        /**
         * 本行是否为键盘激活行（V2）：{@code activeIndex}（entries 坐标）命中本行 Option。
         * Option 未重写 equals → 引用相等即同一实体，与 {@code selected.contains} 同口径。
         */
        boolean isKeyboardActive() {
            return activeIndex >= 0 && activeIndex < entries.size() && entries.get(activeIndex) == option;
        }
    }

    /**
     * 自检：验证筛选匹配、对比度、可清空、表单值、多选标签、尺寸档位、溢出换行等。
     */

    // ==================== 颜色派生（包私有：自检用同一公式断言，避免绘制与断言两套算法漂移）====================

    /**
     * 选中项文字墨：主色沿"远离 hover 面"方向加深到 ≥ 4.5:1（AstMenu.activeInk 同族公式，
     * 对照面取 hover 渐变较暗端 fillBase——light #F5F7FA 与旧硬编码一致，达标即覆盖面板底）。
     * <p>原实现选中项文字直接用生主色：对 #F5F7FA 仅 2.59:1（light/dark），全不达 AA。</p>
     */
    Color selectedInk() { return ElementTheme.ensureContrast(theme().getPrimary(), theme().getFillBase(), 4.5f); }

    /**
     * 焦点/展开描边 ink：primary 派生到对 fillBlank 面板底 ≥3.0:1（WCAG 1.4.11 非文字对比度）。
     * <p>highlighted = popupShown || fieldFocus：描边同时是焦点状态指示（恒 1px，仅变色）。
     * 禁用描边 #E4E7ED 豁免（WCAG 不要求禁用控件）。</p>
     */
    Color borderInk() { return ElementTheme.ensureContrast(theme().getPrimary(), theme().getFillBlank(), 3.0f); }

    /** invalid 描边 ink：danger 派生到对 fillBlank 面板底 ≥3.0:1（light danger 对白仅 2.90）。 */
    Color invalidInk() { return ElementTheme.ensureContrast(theme().getDanger(), theme().getFillBlank(), 3.0f); }

    /**
     * 禁用项文字墨（批次二 · 6 收口）：直接取主题禁用令牌 {@code theme().getTextDisabled()}
     * （明暗两主题均 >= 3:1，见规范 §3.2）。
     */
    Color disabledInk() {
        return theme().getTextDisabled();
    }

    /**
     * 自检：matches 大小写不敏感匹配、双主题对比度与渲染断言。
     */
    @Override
    protected void selfCheck() {
        // ---- 高亮只变色不变宽（2026-11-27 用户实测缺陷修复）----
        // 修复前 highlighted（弹层开 / 内层聚焦）时描边切到 2px（输入家族同族缺陷）。契约：高亮态
        // 左缘中点处恰 1 列边框墨、第 2 列即底色（宽度与未高亮态相同，仅颜色 controlBorder→borderInk）。
        {
            AstSelect hs = new AstSelect(new String[]{"甲", "乙"});
            hs.setSize(hs.getPreferredSize());
            hs.popupShown = true;
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                    hs.getWidth(), hs.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = img.createGraphics();
            try { hs.paint(g2); } finally { g2.dispose(); }
            hs.popupShown = false;
            int y = hs.getHeight() / 2;
            int edge = img.getRGB(0, y), inner = img.getRGB(1, y), inner2 = img.getRGB(2, y);
            assert (edge & 0xFFFFFF) != theme().getFillBlank().getRGB()
                    : "高亮态左缘第 1 列应为边框墨, got " + Integer.toHexString(edge);
            assert inner == theme().getFillBlank().getRGB() && inner2 == inner
                    : "高亮描边应保持 1px（第 2 列起应为底色）, got " + Integer.toHexString(inner)
                      + " / " + Integer.toHexString(inner2);
        }
        assert matches("Apple", "app");
        assert matches("Apple", "APPLE");
        assert matches("苹果", "苹");
        assert !matches("Apple", "pear");
        assert !matches("", "a");

        // 对比度（面 = fillBlank：light 与旧白底一致，dark 下随主题）
        assertContrast(theme().getTextRegular(), theme().getFillBlank(), "select text on fillBlank");

        // S-6 圆角语义：边框圆角走主题 token（arc=直径 → radiusBase*2，light/dark=8），不再硬编码
        assert new AstSelect(new String[]{"圆角"}).borderRadius() == theme().getRadiusBase() * 2
                : "选择框圆角应为 radiusBase*2, got " + new AstSelect(new String[]{"圆角"}).borderRadius();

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
                p.setBorder(new EmptyBorder(theme().getSpaceSm(), theme().getSpaceSm(), theme().getSpaceSm(), theme().getSpaceSm())); // 归档：10→spaceSm（spec §9.3）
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
            AwaitUtil.edtAwait(() -> sel.anim.getProgress("clear") > 0.99f, 3000, "select clear button revealed (hover)");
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
            AwaitUtil.edtAwait(() -> fs.anim.getProgress("clear") > 0.99f, 3000, "filterable select clear button revealed (hover)");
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
                p.setBorder(new EmptyBorder(theme().getSpaceSm(), theme().getSpaceSm(), theme().getSpaceSm(), theme().getSpaceSm())); // 归档：10→spaceSm（spec §9.3）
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

        // --- II1 全选行 / 标签折叠 ---
        {
            AstSelect sa = new AstSelect(true, false);
            for (String v : new String[]{"a", "b", "c", "d"}) sa.addOption(new Option(v, v));
            assert !sa.isSelectAllEnabled() : "全选行默认关";
            sa.setSelectAllEnabled(true);
            assert sa.selectAllRow.isVisible() : "多选+开关开 → 全选行可见";
            sa.setFormValue("a,b");
            assert !sa.allFilteredSelected() : "部分选中应判未全选";
            sa.toggleSelectAll();
            assert "a,b,c,d".equals(sa.getFormValue()) : "未全选→全选, got " + sa.getFormValue();
            assert sa.allFilteredSelected() : "全选后应判已全选";
            sa.toggleSelectAll();
            assert sa.getFormValue().isEmpty() : "已全选→清空, got " + sa.getFormValue();
            // 单选静默无效
            AstSelect ss1 = new AstSelect(new String[]{"x", "y"});
            ss1.setSelectAllEnabled(true);
            assert !ss1.selectAllRow.isVisible() : "单选下全选行不得可见（静默无效）";
            ss1.toggleSelectAll();
            assert ss1.getFormValue() == null || ss1.getFormValue().isEmpty() : "单选 toggleSelectAll 应空操作";
        }
        {
            AstSelect mt2 = new AstSelect(true, false);
            for (String v : new String[]{"a", "b", "c", "d", "e"}) mt2.addOption(new Option(v, v));
            assert mt2.getMaxTagCount() == 0 : "maxTagCount 默认 0（不折叠）";
            mt2.setFormValue("a,b,c,d,e");
            assert mt2.tagsPanel.getComponentCount() == 5 : "默认不折叠应 5 标签, got " + mt2.tagsPanel.getComponentCount();
            boolean neg = false;
            try { mt2.setMaxTagCount(-1); } catch (IllegalArgumentException e) { neg = true; }
            assert neg : "maxTagCount<0 应抛 IAE";
            mt2.setMaxTagCount(2);
            assert mt2.tagsPanel.getComponentCount() == 3 : "折叠后应 2 标签 + 1 折叠tag, got " + mt2.tagsPanel.getComponentCount();
            Component moreTag = mt2.tagsPanel.getComponent(2);
            assert moreTag instanceof AstTag && ((AstTag) moreTag).getText().equals(AstMessages.getFmt("select.moreTags", 3))
                    : "折叠 tag 文案应为 +3, got " + ((moreTag instanceof AstTag) ? ((AstTag) moreTag).getText() : moreTag);
            assert "a,b,c,d,e".equals(mt2.getFormValue()) : "折叠不得改选择";
            // 点击 +N 展开：直接驱展开写点（mousePressed 依赖真实命中）
            mt2.setTagsExpanded(true);
            assert mt2.tagsPanel.getComponentCount() == 6 : "展开后应 5 标签 + 1 收起tag, got " + mt2.tagsPanel.getComponentCount();
            Component collapseTag = mt2.tagsPanel.getComponent(5);
            assert collapseTag instanceof AstTag && ((AstTag) collapseTag).getText().equals(AstMessages.get("select.collapseTags"))
                    : "收起 tag 文案应为「收起」";
            mt2.setTagsExpanded(false);
            assert mt2.tagsPanel.getComponentCount() == 3 : "收起后回到折叠态";
            mt2.setMaxTagCount(0);
            assert mt2.tagsPanel.getComponentCount() == 5 : "上限归零恢复全量展示";
        }

        // --- M3-14 无障碍基础：触发框 AccessibleName 非空 + 选值联动更新 ---
        // W12-T3 占位双口径钉：①默认（placeholder 字段 null）= i18n 键文本（零破坏回落）
        // ②显式 setPlaceholder 后 = 自定义文本（显示区 + a11y 同源两处）③setPlaceholder(null) 回落 i18n
        AstSelect a11yS = new AstSelect(new String[]{"甲", "乙"});
        assert AstMessages.get("cascader.placeholder").equals(a11yS.getAccessibleContext().getAccessibleName())
                : "双口径① 默认触发框 name 应为 i18n 占位「请选择」, got " + a11yS.getAccessibleContext().getAccessibleName();
        assert AstMessages.get("cascader.placeholder").equals(a11yS.display.getText())
                : "双口径① 默认显示区应显示 i18n 占位文本, got '" + a11yS.display.getText() + "'";
        a11yS.setPlaceholder("请挑选一个城市");
        assert "请挑选一个城市".equals(a11yS.getAccessibleContext().getAccessibleName())
                : "双口径② 显式 setter 后触发框 name 应为自定义占位, got " + a11yS.getAccessibleContext().getAccessibleName();
        assert "请挑选一个城市".equals(a11yS.display.getText())
                : "双口径② 显式 setter 后显示区应为自定义占位（a11y 同源）, got '" + a11yS.display.getText() + "'";
        a11yS.setPlaceholder(null);
        assert AstMessages.get("cascader.placeholder").equals(a11yS.getAccessibleContext().getAccessibleName())
                : "双口径③ setPlaceholder(null) 应回落 i18n 占位, got " + a11yS.getAccessibleContext().getAccessibleName();
        assert AstMessages.get("cascader.placeholder").equals(a11yS.display.getText())
                : "双口径③ setPlaceholder(null) 显示区应回落 i18n 占位, got '" + a11yS.display.getText() + "'";
        a11yS.setSelectedIndex(1);
        assert "乙".equals(a11yS.getAccessibleContext().getAccessibleName())
                : "单选选中后触发框 name 应为选中项 label, got " + a11yS.getAccessibleContext().getAccessibleName();
        assert "乙".equals(a11yS.display.getText())
                : "选中后显示区应为选中项 label（占位退场）, got '" + a11yS.display.getText() + "'";
        a11yS.clearSelection();
        assert AstMessages.get("cascader.placeholder").equals(a11yS.display.getText())
                : "清空后显示区应回落占位, got '" + a11yS.display.getText() + "'";
        AstSelect a11yM = new AstSelect(true, false);
        a11yM.addOption(new Option("A", "a"));
        a11yM.addOption(new Option("B", "b"));
        assert AstMessages.getFmt("select.selected.count", 0).equals(a11yM.getAccessibleContext().getAccessibleName())
                : "多选空选择触发框 name 应为「已选 0 项」, got " + a11yM.getAccessibleContext().getAccessibleName();
        a11yM.setFormValue("a,b");
        assert AstMessages.getFmt("select.selected.count", 2).equals(a11yM.getAccessibleContext().getAccessibleName())
                : "多选选值后触发框 name 应联动为「已选 2 项」, got " + a11yM.getAccessibleContext().getAccessibleName();

        // --- 多选：已选项用 AstTag 展示（P2.2）---
        final AstSelect mt = new AstSelect(true, false);
        // 归档后标签区左内距 12→spaceMd(16)（spec §9.3），默认宽 248 下第 3 个双字标签
        // 放不下、会换行到第二行；本节需断言 3 个标签单行的顺序/文案/可关闭，显式加宽至 272。
        mt.setPreferredSize(new Dimension(272, 40));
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

        // --- 多选：高度随行数自适应 + 单行时垂直居中 + 选中不收起下拉 ---
        final Throwable[] err4 = {null};
        final int[] boxH = {-1, -1};            // 空选择 / 选中 3 项 的首选高度
        final int[] geo = {0, 0, 0};            // tagY / tagH / 框高
        final int[] hidden = {-1, -1};          // 全量 AstTag 数 / 折行行数
        final boolean[] stayedOpen = {false};
        final boolean[] didGeometry = {false};
        final AstSelect[] scRef = {null};   // (4c) 滚动视口场景实例（主线程区断言用）
        final JFrame[] holder2 = {null};
        try {
            SwingUtilities.invokeAndWait(() -> {
                // 无显示环境（无头）下拿不到真实布局与弹层，跳过几何/交互断言
                if (GraphicsEnvironment.isHeadless()) return;

                AstSelect mp = new AstSelect(true, false);
                for (int i = 0; i < 8; i++) mp.addOption(new AstSelect.Option("选项" + i, "v" + i));
                JFrame f = new JFrame();
                JPanel p = new JPanel(new BorderLayout());
                p.setBorder(new EmptyBorder(theme().getSpaceSm(), theme().getSpaceSm(), theme().getSpaceSm(), theme().getSpaceSm())); // 归档：10→spaceSm（spec §9.3）
                p.add(mp, BorderLayout.NORTH);
                f.setContentPane(p);
                 f.setSize(340, 220);        // 需宽到放得下 3 个标签单行，否则换行多行会干扰居中判定
                 // 必须可见/可显示才会建立 peer 并真正走布局；
                // setSize()+validate() 在未显示的窗口上是空操作（peer 为 null）。
                f.setLocation(-3000, -3000);        // 挪到屏幕外，避免自检时闪窗抢焦点
                f.setVisible(true);
                f.validate();
                holder2[0] = f;

                // (1) 单行容量内高度不随选择变化（多行增长由 (4) 断言）——
                //     多行高度变化场景的「宿主 resize 弹层自关」由一次性豁免处理（见 (4b)/(4c)）
                boxH[0] = mp.getPreferredSize().height;
                mp.setFormValue("v0,v1,v2");
                boxH[1] = mp.getPreferredSize().height;
                f.validate();

                // (2) 标签单行且垂直居中（原先放 NORTH → 贴顶）
                 List<AstTag> ts = mp.getTags();
                 // 2026-10-04 换行改造：标签全量展示（不再折叠 +N），size 即已选数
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
                        : "单行容量内选中后高度应稳定：" + hBefore + " -> " + mp.getHeight();
                stayedOpen[0] = mp.popupShown;
                mp.hidePopup();

                // (4) 宽度不足 → 换行多行（2026-10-04 需求：全量展示不折叠，高度随行数自适应）
                AstSelect nar = new AstSelect(true, false);
                for (int i2 = 0; i2 < 12; i2++) {
                    nar.addOption(new AstSelect.Option("很长的选项名称" + i2, "n" + i2));
                }
                nar.setFormValue("n0,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,n11");
                JPanel p2 = new JPanel(new BorderLayout());
                p2.add(nar, BorderLayout.NORTH);
                f.setContentPane(p2);
                f.setSize(200, 170);
                f.validate();
                List<AstTag> nts = nar.getTags();
                hidden[0] = nts.size();
                assert nts.size() == 12 : "极窄宽度下 12 个标签应全量显示（不折叠），实际 " + nts.size();
                java.util.Set<Integer> rowYs = new java.util.LinkedHashSet<Integer>();
                for (AstTag nt : nts) rowYs.add(nt.getY());
                hidden[1] = rowYs.size();
                assert rowYs.size() >= 2 : "宽度不足应换行多行显示，实际行数=" + rowYs.size();
                // 无空行（2026-10-04 用户实测回归：折行宽度的测量/排版两套口径不一致会产生
                // 「高度按窄口径换行、排版按宽口径不换」的空行）：每个出现过的行 y 上
                // 必须有可见标签（宽 > 0 且起排 x 位于左内距）
                for (Integer rowY : rowYs) {
                    boolean rowHasTag = false;
                    for (AstTag nt : nts) {
                        if (nt.getY() == rowY && nt.getWidth() > 0 && nt.getX() >= 16) rowHasTag = true;
                    }
                    assert rowHasTag : "折行后不得出现空行（行 y=" + rowY + " 无可见标签）——"
                            + "测量/排版宽度口径必须同源";
                }
                assert nar.getPreferredSize().height == nar.getHeight()
                        : "高度应与首选一致（自适应）：" + nar.getPreferredSize().height
                          + " vs " + nar.getHeight();
                int singleTierH = nar.getMinimumSize().height;   // 未选空态 = 档位高（min 随 preferred）
                assert nar.getHeight() > singleTierH || rowYs.size() >= 2
                        : "多行时高度应增长（多行即达意）";
                // (4b) 良性 resize 弹层保持：窄框弹层开着 + 取消/重选一项（标签行数回落再恢复）
                nar.togglePopup();
                assert nar.popupShown : "(4b) 前置：窄框弹层应展开";
                int narH0 = nar.getHeight();
                nar.choose(nar.getOptions().get(0));   // 取消 n0（已选）
                boolean openAfterUnselect = nar.popupShown;
                nar.choose(nar.getOptions().get(0));   // 重选 n0
                boolean openAfterReselect = nar.popupShown;
                nar.hidePopup();
                assert openAfterUnselect && openAfterReselect
                        : "(4b) 良性 resize（换行行数变化）弹层必须保持打开";
                assert nar.getHeight() == narH0 : "n0 取消+重选应回到原高度";
                // (4c) 滚动视口场景回归（2026-10-04 用户反馈「换行后选择面板被关闭」实机路径）：
                //      增高重排会派生 viewport extent 变化 → 旧豁免只拦 componentResized 仍关闭。
                //      固定窗口无 scroll 场景走不到该路径，须显式用 JScrollPane 复现。
                AstSelect sc = new AstSelect(true, false);
                for (int i3 = 0; i3 < 12; i3++) {
                    sc.addOption(new AstSelect.Option("很长的选项名称" + i3, "s" + i3));
                }
                sc.setFormValue("s0");   // 单行：初始无滚动条
                JPanel scInner = new JPanel(new BorderLayout());
                scInner.add(sc, BorderLayout.NORTH);
                scInner.add(Box.createVerticalStrut(40), BorderLayout.CENTER); // 底部陪衬：选中前总高 ~72 不出滚动条
                JScrollPane scPane = new JScrollPane(scInner);
                scPane.setPreferredSize(new java.awt.Dimension(240, 90));      // 临界：多行后内容超高出现滚动条
                JPanel p3 = new JPanel(new BorderLayout());
                p3.add(scPane, BorderLayout.NORTH);
                f.setContentPane(p3);
                f.validate();
                sc.togglePopup();
                assert sc.popupShown : "(4c) 前置：滚动视口内弹层应展开";
                scRef[0] = sc;
                for (int i3 = 1; i3 <= 5; i3++) sc.choose(sc.getOptions().get(i3));   // 逐项加到 6 选 → 多行增高
                for (int i3 = 5; i3 >= 1; i3--) sc.choose(sc.getOptions().get(i3));   // 逐项取消 → 回落
                // 注意：dismiss 经 component/viewport 事件异步派发——断言移到 EDT 块后的
                // 主线程区（等事件泵跑完再判定，防止「事件未派发即断言」假绿）
                didGeometry[0] = true;
            });
        } catch (Throwable t) { err4[0] = t; }
        finally {
            try { SwingUtilities.invokeAndWait(() -> { if (holder2[0] != null) { holder2[0].dispose(); holder2[0] = null; } }); }
            catch (Throwable ignored) { /* 不掩盖原始断言错误 */ }
        }
        if (err4[0] != null) throw new RuntimeException(err4[0]);
        // 单行容量内高度稳定（换行改造后语义：行数不变高度不变；多行增长见 (4)）
        assert boxH[0] == boxH[1]
                : "单行容量内多选高度不得随选择变化：" + boxH[0] + " -> " + boxH[1];
        if (didGeometry[0]) {
            assert stayedOpen[0] : "多选模式选中后下拉不得收起（只有失焦/点击外部/Esc 才收起）";
            assert geo[1] > 0 && geo[0] > 0
                    : "标签应被布局到框内（tagY=" + geo[0] + ", tagH=" + geo[1] + "）";
            assert hidden[0] == 12 : "窄框 12 标签应全量显示，实际 " + hidden[0];
            assert hidden[1] >= 2 : "窄框标签应换行多行，实际行数 " + hidden[1];
        }
        // (4c) 主线程判定：等 EDT 把重排派生的 component/viewport 事件泵完（真实链路：
        //      view resize → JViewport.ViewListener → fireStateChanged → dismiss 出口），
        //      良性豁免时间窗内弹层须保持打开（demo 实测曾因单次消费被链首吃掉而关闭）
        if (scRef[0] != null) {
            try { Thread.sleep(400); } catch (InterruptedException ignore) { }
            final boolean[] scOpen = {false};
            try { SwingUtilities.invokeAndWait(() -> { scOpen[0] = scRef[0].popupShown; }); }
            catch (Throwable ignored) { }
            assert scOpen[0] : "(4c) 滚动视口场景：良性 resize 重排事件派发完毕后弹层必须保持打开";
            try { SwingUtilities.invokeAndWait(() -> { if (scRef[0].popupShown) scRef[0].hidePopup(); }); }
            catch (Throwable ignored) { }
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
                // (3) 行不被压扁（P3-③ 窗口化口径适配，Ruling-2）：子组件只含视口 ±ROW_H 缓冲内的
                //     条目——语义从「全部 12 行依次排列到 384px」适配为「窗口内行按条目位 32px
                //     依次排列、不压扁不重叠」，且子组件数 < 12（192px 视口 + 64px 缓冲装不下
                //     12 行——子集本身即窗口化生效的结构证明；「列表总高 384」语义由下方
                //     bigGeom[1]/bigGeom[2] 断言继续承载）。
                int rowCount = list.getComponentCount(), expectY = 0;
                boolean ok = rowCount > 0 && rowCount <= 12;
                for (Component c : list.getComponents()) {
                    if (c.getY() != expectY || c.getHeight() != ROW_H) { ok = false; break; }
                    expectY += ROW_H;
                }
                rowsClean[0] = ok && rowCount < 12;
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
            assert padTB[0] == theme().getSpaceSm() && padTB[1] == theme().getSpaceSm()
                    : "下拉弹层内容区上下留白应为 spaceSm（原 6 归档 +2，spec §9.3），实际 top=" + padTB[0] + " bottom=" + padTB[1];
        }

        // ==================== P3-③ 弹层窗口化 + 实时筛选（结构性 + 行为）====================
        // ⑴ 结构不变量：2000 选项弹层打开后 optionList 子组件数 ≤ 12（可见 6 行 ± ROW_H 缓冲）——
        //    万级选项下组件数恒小（结构性保证，百万选项同样成立）；
        // ⑵ 实时筛选（缺陷修复）：弹层开着 setText（不重开）→ 立即过滤（document listener）；
        // ⑶ 滚动换窗：viewport 滚至中段 → 窗口实例化中段条目（条目位 y 对应）；
        // ⑷ 交互回归：分组标题随窗口实例化 + 点击可见行选中（单选选中后收起）；
        // ⑸ 10k 冒烟：弹层打开 < 1s（结构性保证下应数十 ms）。
        final Throwable[] errWA = {null}, errWB = {null};
        final int[] winCount = {-1, -1, -1};     // ⑴ 2000 项 / ⑷ 分组项 / ⑸ 10k 项 打开态子组件数
        final String[] liveFirst = {null};       // ⑵ 实时筛选后首个可见行 label
        final String[] midLabel = {null};        // ⑶ 滚动换窗后中段行 label
        final int[] midY = {-1};                 // ⑶ 中段行条目位 y
        final long[] open10kMs = {-1};           // ⑸ 10k 打开耗时（ms）
        final AstSelect[] wsRef = {null};
        final JFrame[] holderW = {null};
        try {
            SwingUtilities.invokeAndWait(() -> {
                if (GraphicsEnvironment.isHeadless()) return;
                AstSelect ws = new AstSelect(false, true);
                for (int i = 0; i < 2000; i++) ws.addOption(new AstSelect.Option("选项" + i, "v" + i));
                wsRef[0] = ws;
                JFrame f = new JFrame();
                JPanel p = new JPanel(new BorderLayout());
                p.add(ws, BorderLayout.NORTH);
                f.setContentPane(p);
                f.setSize(340, 400);
                f.setLocation(-3000, -3000);
                f.setVisible(true);
                f.validate();
                holderW[0] = f;
                // 展开弹层（按下非清空区 → togglePopup → showPopup，同上方块配方）
                ws.dispatchEvent(new java.awt.event.MouseEvent(ws, java.awt.event.MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 10, 10, 0, false));
                // ⑴ 结构不变量：窗口化后子组件数 ≤ 12
                winCount[0] = ws.optionList.getComponentCount();
                assert winCount[0] >= 1 && winCount[0] <= 12
                        : "窗口化不变量：2000 选项弹层子组件数应 ≤ 12, got " + winCount[0];
                // ⑶ 滚动换窗：清筛选恢复全量 → 滚至 y=1000*ROW_H，窗口应实例化 选项1000@32000
                ws.field.setText("");
                ws.optionScroll.getViewport().setViewPosition(new Point(0, 1000 * ROW_H));
                for (Component c : ws.optionList.getComponents()) {
                    if (c instanceof OptionRow && ((OptionRow) c).option.label.equals("选项1000")) {
                        midLabel[0] = ((OptionRow) c).option.label;
                        midY[0] = c.getY();
                        break;
                    }
                }
                assert "选项1000".equals(midLabel[0]) && midY[0] == 1000 * ROW_H
                        : "滚动换窗：视口 y=32000 应实例化 选项1000@32000, got " + midLabel[0] + "@" + midY[0];
                ws.hidePopup();
                // ⑷ 分组标题窗口化 + 点击可见行选中（单选选中后收起）
                AstSelect gs = new AstSelect(false, false);
                for (int i = 0; i < 20; i++) {
                    gs.addOption(new AstSelect.Option("城市" + i, "c" + i, i < 10 ? "组甲" : "组乙", false));
                }
                p.removeAll();
                p.add(gs, BorderLayout.NORTH);
                f.validate();
                gs.dispatchEvent(new java.awt.event.MouseEvent(gs, java.awt.event.MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 10, 10, 0, false));
                winCount[1] = gs.optionList.getComponentCount();
                assert winCount[1] >= 1 && winCount[1] <= 12
                        : "分组弹层子组件数应 ≤ 12, got " + winCount[1];
                boolean hasGroup = false;
                for (Component c : gs.optionList.getComponents()) {
                    if (c instanceof JLabel && "组甲".equals(((JLabel) c).getText())) hasGroup = true;
                }
                assert hasGroup : "分组标题应随窗口实例化（顶部窗口含 组甲）";
                OptionRow target = null;
                for (Component c : gs.optionList.getComponents()) {
                    if (c instanceof OptionRow) { target = (OptionRow) c; break; }
                }
                assert target != null : "窗口内应有选项行";
                Option clicked = target.option;
                target.dispatchEvent(new MouseEvent(target, MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 10, 10, 1, false));
                assert clicked.value.equals(gs.getSelectedValue())
                        : "点击可见行应选中该行, got " + gs.getSelectedValue();
                assert !gs.popupShown : "单选选中后弹层应收起";
                // ⑹ 滚动保持（审查 Fix Round 1 回归）：多选勾选/取消勾选不得把滚动位打回顶部——
                //    滚至中段 y=320 → 勾选 选项10 → 视口保持且勾选态可见；再取消同样保持
                AstSelect ms2 = new AstSelect(true, false);
                for (int i = 0; i < 50; i++) ms2.addOption(new AstSelect.Option("选项" + i, "v" + i));
                p.removeAll();
                p.add(ms2, BorderLayout.NORTH);
                f.validate();
                ms2.dispatchEvent(new java.awt.event.MouseEvent(ms2, java.awt.event.MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 10, 10, 0, false));
                assert ms2.popupShown : "前置：多选弹层应已展开";
                ms2.optionScroll.getViewport().setViewPosition(new Point(0, 10 * ROW_H));
                int visY = ms2.optionScroll.getViewport().getViewPosition().y;
                assert visY == 10 * ROW_H : "前置：应滚至中段 y=320, got " + visY;
                OptionRow mid = null;
                for (Component c : ms2.optionList.getComponents()) {
                    if (c instanceof OptionRow && ((OptionRow) c).option.label.equals("选项10")) { mid = (OptionRow) c; break; }
                }
                assert mid != null : "前置：滚动窗口内应有 选项10";
                mid.dispatchEvent(new MouseEvent(mid, MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 10, 10, 1, false));
                assert ms2.optionScroll.getViewport().getViewPosition().y == 10 * ROW_H
                        : "多选勾选应保留滚动位（不得回顶）, y=" + ms2.optionScroll.getViewport().getViewPosition().y;
                boolean v10sel = false;
                for (Option so : ms2.getSelected()) if ("v10".equals(so.value)) v10sel = true;
                assert v10sel : "前置勾选应生效";
                boolean v10visible = false;
                for (Component c : ms2.optionList.getComponents()) {
                    if (c instanceof OptionRow && ((OptionRow) c).option.label.equals("选项10")) v10visible = true;
                }
                assert v10visible : "勾选后 选项10 应仍在可视窗口内（选中态可见）";
                OptionRow mid2 = null;
                for (Component c : ms2.optionList.getComponents()) {
                    if (c instanceof OptionRow && ((OptionRow) c).option.label.equals("选项10")) { mid2 = (OptionRow) c; break; }
                }
                mid2.dispatchEvent(new MouseEvent(mid2, MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 10, 10, 1, false));
                assert ms2.optionScroll.getViewport().getViewPosition().y == 10 * ROW_H
                        : "取消勾选也应保留滚动位, y=" + ms2.optionScroll.getViewport().getViewPosition().y;
                assert ms2.getSelected().isEmpty() : "取消勾选应生效";
                ms2.dispatchEvent(new java.awt.event.MouseEvent(ms2, java.awt.event.MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 10, 10, 0, false));   // 收尾收起弹层
                // ⑻ 可筛选多选（终审 Fix Round 2）：弹层开着键入筛选后勾选，不得丢弃实时筛选视图——
                //    (a) 列表仍为筛选后的条目集（总高不变，不跳回全量 2000）、首可见行含筛选词；
                //    (b) 视口位置保持；(c) 勾选生效
                AstSelect msw = new AstSelect(true, true);
                for (int i = 0; i < 2000; i++) msw.addOption(new AstSelect.Option("选项" + i, "w" + i));
                p.removeAll();
                p.add(msw, BorderLayout.NORTH);
                f.validate();
                msw.dispatchEvent(new java.awt.event.MouseEvent(msw, java.awt.event.MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 10, 10, 0, false));
                assert msw.popupShown : "前置：可筛选多选弹层应已展开";
                msw.field.setText("199");     // 命中 12 条：选项199、选项1199、选项1990..选项1999
                int hFiltered = msw.optionList.getPreferredSize().height;
                assert hFiltered == 12 * ROW_H
                        : "前置：'199' 应命中 12 条目, 总高=" + hFiltered;
                msw.optionScroll.getViewport().setViewPosition(new Point(0, 4 * ROW_H));
                assert msw.optionScroll.getViewport().getViewPosition().y == 4 * ROW_H
                        : "前置：应滚至 y=128, got " + msw.optionScroll.getViewport().getViewPosition().y;
                OptionRow wTarget = null;
                for (Component c : msw.optionList.getComponents()) {
                    if (c instanceof OptionRow && ((OptionRow) c).option.label.equals("选项1992")) { wTarget = (OptionRow) c; break; }
                }
                assert wTarget != null : "前置：筛选窗口内应有 选项1992";
                wTarget.dispatchEvent(new MouseEvent(wTarget, MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 10, 10, 1, false));
                assert msw.optionList.getPreferredSize().height == hFiltered
                        : "可筛选多选勾选不得丢弃筛选视图（总高应保持 12×32）, got "
                          + msw.optionList.getPreferredSize().height;
                assert msw.optionScroll.getViewport().getViewPosition().y == 4 * ROW_H
                        : "可筛选多选勾选应保留视口位置, y=" + msw.optionScroll.getViewport().getViewPosition().y;
                boolean wSel = msw.getSelected().size() == 1 && "w1992".equals(msw.getSelected().get(0).value);
                assert wSel : "可筛选多选勾选应生效";
                String wFirst = null;
                for (Component c : msw.optionList.getComponents()) {
                    if (c instanceof OptionRow) { wFirst = ((OptionRow) c).option.label; break; }
                }
                assert wFirst != null && wFirst.contains("199")
                        : "勾选后首可见行应仍为筛选匹配项, got " + wFirst;
                msw.dispatchEvent(new java.awt.event.MouseEvent(msw, java.awt.event.MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 10, 10, 0, false));   // 收尾收起弹层
                // ⑸ 10k 冒烟：打开 < 1s（结构性保证下应数十 ms）
                AstSelect big10k = new AstSelect(true, false);
                for (int i = 0; i < 10000; i++) big10k.addOption(new AstSelect.Option("项" + i, "k" + i));
                p.removeAll();
                p.add(big10k, BorderLayout.NORTH);
                f.validate();
                long t0 = System.nanoTime();
                big10k.dispatchEvent(new java.awt.event.MouseEvent(big10k, java.awt.event.MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 10, 10, 0, false));
                open10kMs[0] = (System.nanoTime() - t0) / 1_000_000L;
                winCount[2] = big10k.optionList.getComponentCount();
                assert open10kMs[0] < 1000
                        : "10k 选项弹层打开应 < 1s（窗口化）, got " + open10kMs[0] + "ms";
                assert winCount[2] >= 1 && winCount[2] <= 12
                        : "10k 弹层子组件数应 ≤ 12, got " + winCount[2];
                big10k.dispatchEvent(new java.awt.event.MouseEvent(big10k, java.awt.event.MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 10, 10, 0, false));   // 收尾收起弹层
            });
        } catch (Throwable t) { errWA[0] = t; }
        try {
            SwingUtilities.invokeAndWait(() -> {
                if (GraphicsEnvironment.isHeadless()) return;
                AstSelect ws = wsRef[0];
                if (ws == null) return;
                // ⑵ 实时筛选（缺陷修复）：弹层开着 setText（不重开）→ 立即过滤
                ws.dispatchEvent(new java.awt.event.MouseEvent(ws, java.awt.event.MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 10, 10, 0, false));   // 展开弹层（toggle）
                if (!ws.popupShown) {
                    // 前块 A 若断言中止，弹层可能仍开着（首按成了收起）——再按一拍确保展开
                    ws.dispatchEvent(new java.awt.event.MouseEvent(ws, java.awt.event.MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, 10, 10, 0, false));
                }
                assert ws.popupShown : "前置：弹层应已展开";
                try {
                    ws.field.setText("1993");
                    String first = null;
                    for (Component c : ws.optionList.getComponents()) {
                        if (c instanceof OptionRow) { first = ((OptionRow) c).option.label; break; }
                    }
                    liveFirst[0] = first;
                    assert "选项1993".equals(first)
                            : "实时筛选：弹层开着键入应立即过滤出 选项1993, got " + first;
                    // ⑺ 陈旧滚动守卫（审查 Fix Round 1）：滚至底部后收紧筛选（新总高 < 原视口下沿）
                    //    → 必须回顶/钳制，视口不得停在越界位置（空白弹层）
                    ws.field.setText("");                     // 恢复全量 2000 条
                    JViewport wvp = ws.optionScroll.getViewport();
                    wvp.setViewPosition(new Point(0, 2000 * ROW_H - MAX_VISIBLE_ROWS * ROW_H));   // 底部 y=63808
                    int bottomY = wvp.getViewPosition().y;
                    assert bottomY == 2000 * ROW_H - MAX_VISIBLE_ROWS * ROW_H
                            : "前置：应滚至底部 y=63808, got " + bottomY;
                    ws.field.setText("1993");                 // 收紧：新总高 32px << 原视口下沿 64000px
                    assert wvp.getViewPosition().y == 0
                            : "筛选收紧应回顶防空白（陈旧滚动钳制）, y=" + wvp.getViewPosition().y;
                    String staleFirst = null;
                    for (Component c : ws.optionList.getComponents()) {
                        if (c instanceof OptionRow) { staleFirst = ((OptionRow) c).option.label; break; }
                    }
                    assert "选项1993".equals(staleFirst)
                            : "回顶后首行应为匹配项（不空白）, got " + staleFirst;
                } finally {
                    if (ws.popupShown) ws.hidePopup();
                }
            });
        } catch (Throwable t) { errWB[0] = t; }
        finally {
            try { SwingUtilities.invokeAndWait(() -> { if (holderW[0] != null) { holderW[0].dispose(); holderW[0] = null; } }); }
            catch (Throwable ignored) { /* 不掩盖原始断言错误 */ }
        }
        if (errWA[0] != null || errWB[0] != null) {
            // 两个 invokeAndWait 块的错误合并抛出——单次运行即可暴露全部结构性失败（RED 证据）
            throw new RuntimeException("P3-③ 窗口化自检失败：A=" + rootCause(errWA[0]) + "；B=" + rootCause(errWB[0]),
                    errWA[0] != null ? errWA[0] : errWB[0]);
        }

        // ==================== V2 键盘导航（弹层开）：UP/DOWN 循环 + Enter + 滚动入窗 ====================
        // ⑴ 弹层开 → UP/DOWN/ENTER 绑定就位、关闭卸下 + UP/DOWN 移动（跳过分组标题）+ 循环（↑ 首项→末项）；
        // ⑵ 激活行高亮墨迹（hover 同款 fillBase 满进度淡染，非激活行 fillBlank）；
        // ⑶ Enter 单选：选中激活项并收起；打开恢复：重开激活 = 当前选中项且滚动入窗；
        // ⑷ Enter 多选：翻转勾选、弹层保持、滚动位保留；⑸ 筛选联动：activeIndex 重置首项、Enter 选首项；
        // ⑹ 10k：DOWN ×25 激活行始终入窗 + 子组件数 ≤12 不变量复验；
        // ⑺ 弹层未开不劫持方向键（绑定不存在 + Action 守卫直驱无效——AstContextMenu/AstScanField 同口径）。
        final Throwable[] errK = {null};
        final JFrame[] holderK = {null};
        try {
            SwingUtilities.invokeAndWait(() -> {
                if (GraphicsEnvironment.isHeadless()) return;
                JFrame f = new JFrame();
                JPanel p = new JPanel(new BorderLayout());
                f.setContentPane(p);
                f.setSize(340, 400);
                f.setLocation(-3000, -3000);
                f.setVisible(true);
                f.validate();
                holderK[0] = f;

                // ---- ⑴⑵⑶ 单选 + 分组：移动/跳标题/循环/高亮/Enter/打开恢复 ----
                AstSelect knav = new AstSelect(false, false);
                for (int i = 0; i < 4; i++) knav.addOption(new AstSelect.Option("北方" + i, "n" + i, "组甲", false));
                for (int i = 0; i < 4; i++) knav.addOption(new AstSelect.Option("南方" + i, "s" + i, "组乙", false));
                p.add(knav, BorderLayout.NORTH);
                f.validate();
                // ⑺ W11-T2 闭合态展开键：UP 仍不装载（开合语义向上无意义）；DOWN/ENTER/SPACE
                //    装载为闭合态展开绑定（astselect-open）；导航 Action 守卫不变（直驱无效）。
                //    行为钉为 Ruling-4 dispatchEvent 直派形态（真窗 + 焦点 + KEY_PRESSED 直派）。
                InputMap kim = knav.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
                assert kim.get(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0)) == null : "弹层未开 UP 绑定不应存在";
                assert "astselect-open".equals(kim.get(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0)))
                        : "弹层未开 DOWN 应装载闭合态展开绑定, got " + kim.get(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0));
                assert "astselect-open".equals(kim.get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0)))
                        : "弹层未开 ENTER 应装载闭合态展开绑定, got " + kim.get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
                assert "astselect-open".equals(kim.get(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0)))
                        : "弹层未开 SPACE 应装载闭合态展开绑定, got " + kim.get(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0));
                runSelectAction(knav, "astselect-down");
                assert knav.getActiveIndex() == -1
                        : "弹层未开直驱 DOWN 不得移动激活行, got " + knav.getActiveIndex();
                // 公开三口钉：isPopupVisible 与 popupShown 同源；showPopup/hidePopup 幂等开合
                assert !knav.isPopupVisible() : "闭合态 isPopupVisible 应为 false";
                // 行为钉：SPACE → 展开（闭合态展开钉——变异：删 syncKbdBindings 闭合态键装载 → 此处红）
                knav.requestFocusInWindow();
                AwaitUtil.edtAwait(() -> knav.isFocusOwner(), 3000, "Select 闭合态键钉前置：应获焦点");
                knav.dispatchEvent(new KeyEvent(knav, KeyEvent.KEY_PRESSED,
                        System.currentTimeMillis(), 0, KeyEvent.VK_SPACE, ' '));
                assert knav.isPopupVisible() : "[KEYBOARD FAIL AstSelect] 闭合态 SPACE 应展开弹层";
                knav.hidePopup();
                knav.dispatchEvent(new KeyEvent(knav, KeyEvent.KEY_PRESSED,
                        System.currentTimeMillis(), 0, KeyEvent.VK_DOWN, KeyEvent.CHAR_UNDEFINED));
                assert knav.isPopupVisible() : "[KEYBOARD FAIL AstSelect] 闭合态 DOWN 应展开弹层";
                knav.hidePopup();
                knav.dispatchEvent(new KeyEvent(knav, KeyEvent.KEY_PRESSED,
                        System.currentTimeMillis(), 0, KeyEvent.VK_ENTER, '\n'));
                assert knav.isPopupVisible() : "[KEYBOARD FAIL AstSelect] 闭合态 ENTER 应展开弹层";
                knav.hidePopup();
                assert !knav.isPopupVisible() : "hidePopup 公开口应收起";
                // 打开：绑定就位 + 激活首个可选条目（组甲标题之后 n0，entries 坐标 1）
                knav.dispatchEvent(new java.awt.event.MouseEvent(knav, java.awt.event.MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 10, 10, 0, false));
                assert knav.popupShown : "前置：弹层应已展开";
                kim = knav.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
                assert kim.get(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0)) != null : "弹层开 UP 绑定应存在";
                assert kim.get(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0)) != null : "弹层开 DOWN 绑定应存在";
                assert kim.get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0)) != null : "弹层开 ENTER 绑定应存在";
                assert knav.getActiveIndex() == 1
                        : "打开激活应为首个可选条目（组甲标题后 n0）, got " + knav.getActiveIndex();
                // ↓ 移动 + 跳过分组标题（entries：0 组甲 / 1-4 北方 / 5 组乙 / 6-9 南方）
                runSelectAction(knav, "astselect-down");
                assert knav.getActiveIndex() == 2 : "↓ 应到 n1, got " + knav.getActiveIndex();
                runSelectAction(knav, "astselect-down");
                runSelectAction(knav, "astselect-down");
                assert knav.getActiveIndex() == 4 : "↓ 应到 n3, got " + knav.getActiveIndex();
                runSelectAction(knav, "astselect-down");
                assert knav.getActiveIndex() == 6
                        : "↓ 应跳过分组标题组乙(5) 到 s0(6), got " + knav.getActiveIndex();
                knav.hidePopup();
                assert !knav.popupShown && knav.getActiveIndex() == -1 : "关闭后激活行复位";
                assert "astselect-open".equals(knav.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                        .get(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0)))
                        : "关闭后 DOWN 应回挂闭合态展开绑定（W11-T2 起闭合态常驻装载）";
                // 重开（无选中 → 复位首项）→ ↑ 首项循环到末项 s3（entries 9）
                knav.dispatchEvent(new java.awt.event.MouseEvent(knav, java.awt.event.MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 10, 10, 0, false));
                assert knav.getActiveIndex() == 1 : "重开激活复位首项, got " + knav.getActiveIndex();
                runSelectAction(knav, "astselect-up");
                assert knav.getActiveIndex() == 9 : "↑ 首项应循环到末项 s3, got " + knav.getActiveIndex();
                // ⑵ 激活行高亮墨迹：激活行（s3）= hover 同款 fillBase 满进度；窗口内非激活行 = fillBlank
                AstSelect.OptionRow actRow = optionRowFor(knav, knav.entries.get(knav.getActiveIndex()));
                assert actRow != null : "激活行应已滚动入窗（实例化为组件）";
                int actBg = sampleRowBg(actRow);
                AstSelect.OptionRow idleRow = null;
                for (Component c : knav.optionList.getComponents()) {
                    if (c instanceof AstSelect.OptionRow && c != actRow) { idleRow = (AstSelect.OptionRow) c; break; }
                }
                assert idleRow != null : "窗口内应有非激活行";
                int idleBg = sampleRowBg(idleRow);
                assert actBg == (theme().getFillBase().getRGB() & 0xFFFFFF)
                        : "激活行底应为 hover 同款 fillBase 淡染, px=" + Integer.toHexString(actBg);
                assert idleBg == (theme().getFillBlank().getRGB() & 0xFFFFFF)
                        : "非激活行底应为 fillBlank, px=" + Integer.toHexString(idleBg);
                // ⑶ Enter 单选：选中激活项并收起；重开激活恢复到当前选中项且滚动入窗
                runSelectAction(knav, "astselect-enter");
                assert "s3".equals(knav.getSelectedValue())
                        : "Enter 应选中激活项 s3, got " + knav.getSelectedValue();
                assert !knav.popupShown : "单选 Enter 后弹层应收起";
                knav.dispatchEvent(new java.awt.event.MouseEvent(knav, java.awt.event.MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 10, 10, 0, false));
                assert knav.popupShown : "前置：弹层应已重开";
                assert knav.getActiveIndex() == 9
                        : "重开激活应恢复到当前选中项 s3, got " + knav.getActiveIndex();
                assert optionRowFor(knav, knav.entries.get(9)) != null : "打开恢复应把选中项滚动入窗";
                knav.hidePopup();

                // ---- ⑸ 筛选联动（filterable 单选）：键入筛选 → 激活重置首项 → Enter 选首项；
                //      field 层 ENTER 绑定：弹层期间覆盖为选择动作（LAF 原值保存），关闭逐位恢复 ----
                AstSelect kfil = new AstSelect(false, true);
                for (int i = 0; i < 2000; i++) kfil.addOption(new AstSelect.Option("选项" + i, "v" + i));
                p.removeAll();
                p.add(kfil, BorderLayout.NORTH);
                f.validate();
                InputMap fEnter = kfil.field.getInputMap(JComponent.WHEN_FOCUSED);
                Object fieldEnterOrig = fEnter.get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
                kfil.dispatchEvent(new java.awt.event.MouseEvent(kfil, java.awt.event.MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 10, 10, 0, false));
                assert kfil.popupShown && kfil.getActiveIndex() == 0 : "前置：打开激活首项";
                assert "astselect-enter".equals(fEnter.get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0)))
                        : "filterable 弹层开：field 层 ENTER 应覆盖为选择动作, got "
                          + fEnter.get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
                runSelectAction(kfil, "astselect-down");
                runSelectAction(kfil, "astselect-down");
                runSelectAction(kfil, "astselect-down");
                assert kfil.getActiveIndex() == 3 : "前置：↓×3 应到第 4 项, got " + kfil.getActiveIndex();
                kfil.field.setText("1993");
                assert kfil.getActiveIndex() == 0 : "筛选变更激活应重置首项, got " + kfil.getActiveIndex();
                runSelectAction(kfil, "astselect-enter");
                assert "v1993".equals(kfil.getSelectedValue())
                        : "筛选后 Enter 应选中首个匹配项, got " + kfil.getSelectedValue();
                assert !kfil.popupShown : "单选 Enter 收起";
                assert fEnter.get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0)) == fieldEnterOrig
                        : "弹层关闭后 field 层 ENTER 原绑定应逐位恢复, got "
                          + fEnter.get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));

                // ---- ⑷ Enter 多选：翻转勾选 + 弹层保持 + 滚动位保留 ----
                AstSelect kmul = new AstSelect(true, false);
                for (int i = 0; i < 50; i++) kmul.addOption(new AstSelect.Option("选项" + i, "v" + i));
                p.removeAll();
                p.add(kmul, BorderLayout.NORTH);
                f.validate();
                kmul.dispatchEvent(new java.awt.event.MouseEvent(kmul, java.awt.event.MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 10, 10, 0, false));
                assert kmul.popupShown && kmul.getActiveIndex() == 0 : "前置：多选打开激活首项";
                for (int i = 0; i < 10; i++) runSelectAction(kmul, "astselect-down");
                assert kmul.getActiveIndex() == 10 : "↓×10 应到选项10, got " + kmul.getActiveIndex();
                AstSelect.OptionRow mid = optionRowFor(kmul, kmul.entries.get(10));
                assert mid != null && mid.getY() == 10 * ROW_H
                        : "激活行应滚动入窗且条目位对齐, row=" + mid;
                int yBefore = kmul.optionScroll.getViewport().getViewPosition().y;
                assert yBefore > 0 : "前置：↓ 追行应已滚动视口, y=" + yBefore;
                runSelectAction(kmul, "astselect-enter");
                assert kmul.getSelected().size() == 1 && "v10".equals(kmul.getSelected().get(0).value)
                        : "Enter 应勾选选项10";
                assert kmul.popupShown : "多选 Enter 后弹层应保持";
                assert kmul.getActiveIndex() == 10 : "勾选后激活行应保持";
                assert kmul.optionScroll.getViewport().getViewPosition().y == yBefore
                        : "多选 Enter 勾选应保留滚动位";
                runSelectAction(kmul, "astselect-enter");
                assert kmul.getSelected().isEmpty() : "再次 Enter 应取消勾选";
                assert kmul.optionScroll.getViewport().getViewPosition().y == yBefore
                        : "取消勾选也应保留滚动位";
                kmul.hidePopup();

                // ---- ⑹ 10k：DOWN ×25 激活行始终入窗 + 子组件数 ≤12 不变量复验 ----
                AstSelect kbig = new AstSelect(true, false);
                for (int i = 0; i < 10000; i++) kbig.addOption(new AstSelect.Option("项" + i, "k" + i));
                p.removeAll();
                p.add(kbig, BorderLayout.NORTH);
                f.validate();
                kbig.dispatchEvent(new java.awt.event.MouseEvent(kbig, java.awt.event.MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, 10, 10, 0, false));
                assert kbig.popupShown && kbig.getActiveIndex() == 0 : "前置：10k 打开激活首项";
                for (int i = 0; i < 25; i++) {
                    runSelectAction(kbig, "astselect-down");
                    AstSelect.OptionRow ar = optionRowFor(kbig, kbig.entries.get(kbig.getActiveIndex()));
                    assert ar != null : "步 " + i + "：激活行应始终入窗（滚动换窗实例化）";
                    int cc = kbig.optionList.getComponentCount();
                    assert cc >= 1 && cc <= 12 : "步 " + i + "：子组件数应 ≤12, got " + cc;
                }
                assert kbig.getActiveIndex() == 25 : "↓×25 激活应在 25, got " + kbig.getActiveIndex();
                assert kbig.optionScroll.getViewport().getViewPosition().y > 0 : "跟随滚动应发生";
                kbig.hidePopup();
                assert kbig.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                        .get(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0)) == null : "10k 关闭后 UP 绑定应卸下";
            });
        } catch (Throwable t) { errK[0] = t; }
        finally {
            try { SwingUtilities.invokeAndWait(() -> { if (holderK[0] != null) { holderK[0].dispose(); holderK[0] = null; } }); }
            catch (Throwable ignored) { /* 不掩盖原始断言错误 */ }
        }
        if (errK[0] != null) throw new RuntimeException(errK[0]);
        // 键盘激活行文字对比度（激活底 = hover 满进度 fillBase；AGENTS 最高优先级：所有状态 ≥4.5:1）
        String savedKbdTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(theme().getTextRegular(), theme().getFillBase(),
                        tn + " AstSelect 键盘激活行文字 on 激活底(fillBase)");
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedKbdTheme);
        }
        assert savedKbdTheme.equals(theme().getName()) : "Select 键盘矩阵后主题现场应恢复";

        // ---- 双主题对比度矩阵：选中项 primary 文字 on 白/hover 底（对绘制实际使用的色断言）----
        String savedSelTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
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
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(borderInk(), theme().getFillBlank(), tn + " AstSelect 焦点/展开描边 on fillBlank", 3.0f);
                assertContrast(invalidInk(), theme().getFillBlank(), tn + " AstSelect invalid 描边 on fillBlank", 3.0f);
                // Wave3 ⑥ N1：默认描边（controlBorder token，1.4.11 ≥3:1）
                assertContrast(theme().getControlBorder(), theme().getFillBlank(),
                        tn + " AstSelect 默认描边 on fillBlank (1.4.11)", 3.0f);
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
                for (final String dark : new String[]{"element-dark"}) {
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
            assert disabledInk().equals(theme().getTextDisabled())
                    : "light 禁用项墨应直接取 textDisabled 令牌, got " + disabledInk();
            assertContrast(disabledInk(), theme().getFillBlank(), "light AstSelect 禁用项墨", 3.0f);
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
                for (final String dark : new String[]{"element-dark"}) {
                    org.swelement.core.theme.ThemeManager.setCurrent(dark);
                    // 禁用项墨：直接取 textDisabled 令牌，对 fillBlank >= 3.0:1 且不残留旧浅灰
                    Color din = disabledInk();
                    assert din.equals(theme().getTextDisabled())
                            : dark + " 禁用项墨应等于 textDisabled 令牌, got " + din;
                    assertContrast(din, theme().getFillBlank(), dark + " AstSelect 禁用项墨", 3.0f);
                    assert (din.getRGB() & 0xFFFFFF) != 0xC0C4CC : dark + " 禁用项墨不得残留 #C0C4CC";
                    // 分组标题/空态文字：重建列表后 JLabel 前景 == textSecondary
                    AstSelect gsel = new AstSelect(new String[]{"北京", "上海"});
                    gsel.rebuildList("无匹配关键词xyz");
                    boolean emptyFgOk = false;
                    for (Component c : gsel.optionList.getComponents()) {
                        if (c instanceof JLabel && AstMessages.get("select.no-match").equals(((JLabel) c).getText())) {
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
                            theme().getTextPlaceholder(), theme().getFillBlank()); // token 带 alpha 时先合成实际可见色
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

        // ---- B2 选中变化监听（批六追加）：触发矩阵 + 同值守卫 + 异常隔离 ----
        final Throwable[] errB2 = {null};
        try {
            SwingUtilities.invokeAndWait(() -> {
                // 参数守卫
                boolean b2Thrown = false;
                try { new AstSelect(new String[]{"x"}).addSelectionListener(null); }
                catch (IllegalArgumentException e) { b2Thrown = true; }
                assert b2Thrown : "B2 addSelectionListener(null) 应 IAE";

                // ---- 单选：点击/切换/清空 ×/clearSelection/setFormValue/setSelectedValue/Index ----
                final List<String> log = new ArrayList<>();
                AstSelect.SelectionListener l = (v, s) -> log.add((s ? "+" : "-") + v);
                AstSelect b2 = new AstSelect(new String[]{"甲", "乙", "丙"});
                b2.addSelectionListener(l);
                // ① 选项点击选中（choose = 点击与 Enter 共同路径）→ (甲,true)
                b2.choose(b2.getOptions().get(0));
                assert log.equals(java.util.Collections.singletonList("+甲"))
                        : "B2 ① 点击选中应触发 (+甲,true), got " + log;
                // ② 同值重选不触发
                b2.choose(b2.getOptions().get(0));
                assert log.size() == 1 : "B2 ② 同值重选不应触发, got " + log;
                // ③ 切换选中项 = 旧值 false + 新值 true
                b2.choose(b2.getOptions().get(1));
                assert log.equals(java.util.Arrays.asList("+甲", "-甲", "+乙"))
                        : "B2 ③ 切换应为 (-甲,+乙), got " + log;
                // ④ clearSelection → (-乙,false)；空选择再清不触发
                b2.clearSelection();
                assert log.size() == 4 && "-乙".equals(log.get(3))
                        : "B2 ④ clearSelection 应触发 (-乙,false), got " + log;
                b2.clearSelection();
                assert log.size() == 4 : "B2 ④ 空选择再清空不应触发, got " + log;
                // ⑤ setFormValue 同结果集不触发 / 差异按值触发（先移除后新增）
                b2.setFormValue("甲");
                assert log.size() == 5 && "+甲".equals(log.get(4))
                        : "B2 ⑤a setFormValue 生效应触发 (+甲), got " + log;
                b2.setFormValue("甲");
                assert log.size() == 5 : "B2 ⑤b setFormValue 同值不触发, got " + log;
                b2.setFormValue("乙");
                assert log.size() == 7 && "-甲".equals(log.get(5)) && "+乙".equals(log.get(6))
                        : "B2 ⑤c setFormValue 差异应为 (-甲,+乙), got " + log;
                b2.setFormValue("");
                assert log.size() == 8 && "-乙".equals(log.get(7))
                        : "B2 ⑤d setFormValue('') 应触发 (-乙,false), got " + log;
                // ⑥ setSelectedValue / setSelectedIndex 同语义（写点全覆盖）
                b2.setSelectedValue("丙");
                assert log.size() == 9 && "+丙".equals(log.get(8))
                        : "B2 ⑥a setSelectedValue 应触发 (+丙), got " + log;
                b2.setSelectedValue("丙");
                assert log.size() == 9 : "B2 ⑥b setSelectedValue 同值不触发, got " + log;
                b2.setSelectedIndex(1);
                assert log.size() == 11 && "-丙".equals(log.get(9)) && "+乙".equals(log.get(10))
                        : "B2 ⑥c setSelectedIndex 差异应为 (-丙,+乙), got " + log;
                // ⑦ 清空 × 按钮（clearOnClick）：clear 动画满进度 + 命中 × 坐标（clearBtnClickForTest）
                b2.anim.setProgress("clear", 1f);
                b2.setSize(200, 32);
                clearBtnClickForTest(b2);
                assert log.size() == 12 && "-乙".equals(log.get(11))
                        : "B2 ⑦ 清空 × 应触发 (-乙,false), got " + log;
                b2.anim.setProgress("clear", 0f);
                // ⑧ remove 后不再触发
                b2.removeSelectionListener(l);
                b2.choose(b2.getOptions().get(0));
                assert log.size() == 12 : "B2 ⑧ removeSelectionListener 后不应触发, got " + log;

                // ---- 多选：勾选/取消 + setFormValue 整组差异 + 标签 ×（deselectOption）+ clearSelection ----
                final List<String> mlog = new ArrayList<>();
                AstSelect b2m = new AstSelect(true, false);
                b2m.addOption(new AstSelect.Option("A", "a"));
                b2m.addOption(new AstSelect.Option("B", "b"));
                b2m.addOption(new AstSelect.Option("C", "c"));
                b2m.addSelectionListener((v, s) -> mlog.add((s ? "+" : "-") + v));
                b2m.choose(b2m.getOptions().get(0));   // 勾选 a
                b2m.choose(b2m.getOptions().get(1));   // 勾选 b
                b2m.choose(b2m.getOptions().get(0));   // 取消 a（同项再点 = 取消，触发 -a）
                assert mlog.equals(java.util.Arrays.asList("+a", "+b", "-a"))
                        : "B2 ⑨a 多选勾选/取消应为 (+a,+b,-a), got " + mlog;
                b2m.setFormValue("a,c");               // {b} → {a,c}：-b +a +c
                assert mlog.equals(java.util.Arrays.asList("+a", "+b", "-a", "-b", "+a", "+c"))
                        : "B2 ⑨b setFormValue 整组差异应先移除后新增, got " + mlog;
                b2m.deselectOption(b2m.getOptions().get(2));   // 标签 × 写点 → -c
                assert mlog.size() == 7 && "-c".equals(mlog.get(6))
                        : "B2 ⑨c 标签 ×（deselectOption）应触发 (-c,false), got " + mlog;
                b2m.clearSelection();                  // → -a
                assert mlog.size() == 8 && "-a".equals(mlog.get(7))
                        : "B2 ⑨d 多选 clearSelection 应逐值触发, got " + mlog;
                b2m.clearSelection();
                assert mlog.size() == 8 : "B2 ⑨e 多选空选择再清空不触发, got " + mlog;

                // ⑩ 监听器异常隔离：第一个监听器抛 RuntimeException，后续监听器仍回调、组件状态不受影响
                AstSelect b2x = new AstSelect(new String[]{"x", "y"});
                final List<String> xlog = new ArrayList<>();
                b2x.addSelectionListener((v, s) -> { throw new RuntimeException("boom-" + v); });
                b2x.addSelectionListener((v, s) -> xlog.add((s ? "+" : "-") + v));
                b2x.choose(b2x.getOptions().get(0));   // 不得抛出
                assert xlog.equals(java.util.Collections.singletonList("+x"))
                        : "B2 ⑩ 异常监听器后仍应回调后续监听器, got " + xlog;
                assert "x".equals(b2x.getSelectedValue())
                        : "B2 ⑩ 组件状态不受监听器异常影响";
            });
        } catch (Throwable t) { errB2[0] = t; }
        if (errB2[0] != null) throw new RuntimeException(errB2[0]);

        // ===== W2-3：远程搜索 + allowCreate（spec 2026-10-26-select-remote）=====
        boolean remThrew = false;
        AstSelect rdp0 = new AstSelect(false, true);
        try { rdp0.setRemoteDebounceMs(-1); } catch (IllegalArgumentException iae) { remThrew = true; }
        assert remThrew : "负去抖必须 IAE";
        rdp0.setAllowCreate(true);
        assert rdp0.isAllowCreate() && rdp0.getRemoteOptionsProvider() == null : "默认本地模式 + 开关可读";
        try { rdp0.setOptions(null); } catch (IllegalArgumentException iae) { remThrew = true; }
        assert remThrew : "setOptions(null) 必须 IAE";
        rdp0.setOptions(java.util.Arrays.asList(new Option("x", "x")));
        assert rdp0.getOptions().size() == 1 : "setOptions 全量替换";

        final java.util.List<String> fetchedKw = java.util.Collections.synchronizedList(new ArrayList<String>());
        final AstSelect rs = new AstSelect(false, true);
        rs.setRemoteDebounceMs(60);      // 测试加速（默认主题 token 200）
        rs.setAllowCreate(true);
        rs.setRemoteOptionsProvider(new RemoteOptionsProvider() {
            /** 模拟服务端：120ms 延迟；ab → [AB-01]，其余 → [A-01, A-02]。 */
            public List<Option> fetch(String keyword) throws Exception {
                Thread.sleep(120);
                fetchedKw.add(keyword);
                List<Option> out = new ArrayList<Option>();
                if ("ab".equals(keyword)) out.add(new Option("AB-01", "AB-01"));
                else { out.add(new Option("A-01", "A-01")); out.add(new Option("A-02", "A-02")); }
                return out;
            }
        });
        final boolean[] remoteDisposeArmed = {false};
        final AstSelect slowRs = new AstSelect(false, true);   // 终局守卫用（慢供给 400ms）
        slowRs.setRemoteDebounceMs(0);
        slowRs.setRemoteOptionsProvider(new RemoteOptionsProvider() {
            /** 慢供给：400ms（供 dispose 竞态测试）。 */
            public List<Option> fetch(String keyword) throws Exception {
                Thread.sleep(400);
                List<Option> out = new ArrayList<Option>();
                out.add(new Option("SLOW", "SLOW"));
                return out;
            }
        });
        final Throwable[] remErr = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("AstSelect remote SC"); jf.setSize(600, 400); jf.setVisible(true);
                    try {
                        JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout());
                        cp.add(rs); cp.add(slowRs); jf.validate();
                        // 去抖窗口内连打 a → ab：初始("") + 最终(ab) 两发，被覆盖的 a 不发
                        rs.showPopup();
                        assert rs.isRemoteFetching() : "打开即进入取数视图（初始取数 + 去抖）";
                        rs.field.setText("a");
                        rs.field.setText("ab");
                        AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                            public boolean getAsBoolean() { return !rs.isRemoteFetching() && !rs.getOptions().isEmpty(); }
                        }, 5000, "远程取数 settle");
                        assert !rs.isRemoteFetching() : "取数完成后 fetching=false";
                        assert rs.getOptions().size() == 1 && "AB-01".equals(rs.getOptions().get(0).label)
                                : "防串台：最终关键词 ab 的结果应胜出（初发空串结果被世代作废）, size=" + rs.getOptions().size();
                        assert fetchedKw.contains("ab") && !fetchedKw.contains("a")
                                : "去抖覆盖：a 不应发出, fetched=" + fetchedKw;
                        // 远程结果选择回读
                        rs.setSelectedValue("AB-01");
                        assert rs.getSelected().size() == 1 && "AB-01".equals(rs.getSelected().get(0).label)
                                : "远程结果可选中";
                        // allowCreate（远程）：键入无精确匹配 → entries[0]=创建行；Enter 物化干净文本
                        rs.showPopup();
                        rs.field.setText("ZZ-NEW");
                        AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                            public boolean getAsBoolean() { return !rs.isRemoteFetching() && rs.entries.get(0) instanceof CreateOption; }
                        }, 5000, "ZZ-NEW 无精确匹配 → 首条创建行");
                        runSelectAction(rs, "astselect-enter");
                        assert rs.getSelected().size() == 1 && "ZZ-NEW".equals(rs.getSelected().get(0).label)
                                : "创建行选中物化为干净文本, got=" + rs.getSelected().get(0).label;
                        boolean materialized = false;
                        for (Option o : rs.getOptions()) if ("ZZ-NEW".equals(o.label)) materialized = true;
                        assert materialized : "创建的选项应已物化入 options";
                        // 精确匹配存在 → 不出现创建行
                        rs.showPopup();
                        rs.field.setText("A-01");
                        AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                            public boolean getAsBoolean() { return !rs.isRemoteFetching() && !rs.entries.isEmpty() && rs.entries.get(0) instanceof Option; }
                        }, 5000, "A-01 精确匹配场景 settle");
                        assert !(rs.entries.get(0) instanceof CreateOption)
                                : "有精确匹配时不得出现创建行";
                        // dispose 终局（确定性口径）：世代作废/停表/清句柄为 onDispose 职责；
                        // 「回填不落死页」的端到端守卫与 REV 已在 AstCrudPage 慢 loader 场景
                        // 验证（同一 A1 句柄/世代/isDisposed 范式），此处断言可观测字段面
                        slowRs.showPopup();
                        AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                            public boolean getAsBoolean() { return slowRs.remoteWorker != null; }
                        }, 2000, "remote worker started before dispose");
                        slowRs.dispose();
                        assert slowRs.isDisposed() : "dispose 终态";
                        assert slowRs.remoteDebounceTimer == null : "终局应停去抖定时器";
                        assert slowRs.remoteWorker == null : "终局应清在途句柄";
                        // D13 回归场景：弹层开着直接关窗（曾触发 dispose 级联 IOOBE——
                        // AnimatedPopup.insideAwtTeardown 静默收尾后必须无异常通过）
                        rs.setRemoteOptionsProvider(null);
                        rs.dispose();
                    } finally { jf.dispose(); }
                } catch (Throwable t) { remErr[0] = t; }
            }});
        } catch (Throwable t) { remErr[0] = t; }
        if (remErr[0] != null) throw new RuntimeException(remErr[0]);

        // allowCreate（本地模式）：键入无匹配 → 创建行 → Enter 物化
        final AstSelect lc = new AstSelect(false, true);
        lc.addOption(new Option("foo", "foo"));
        lc.setAllowCreate(true);
        final Throwable[] lcErr = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("AstSelect create SC"); jf.setSize(500, 300); jf.setVisible(true);
                    try {
                        JPanel cp = (JPanel) jf.getContentPane(); cp.setLayout(new FlowLayout()); cp.add(lc); jf.validate();
                        lc.showPopup();
                        lc.field.setText("bar");
                        assert lc.entries.get(0) instanceof CreateOption : "本地模式无匹配 → 首条创建行";
                        runSelectAction(lc, "astselect-enter");
                        assert lc.getSelected().size() == 1 && "bar".equals(lc.getSelected().get(0).label)
                                : "本地创建物化, got=" + lc.getSelected().get(0).label;
                        assert lc.getOptions().size() == 2 : "bar 应入 options";
                        lc.dispose();   // 确定性清理（弹层已随 Enter 选中收起）
                    } finally { jf.dispose(); }
                } catch (Throwable t) { lcErr[0] = t; }
            }});
        } catch (Throwable t) { lcErr[0] = t; }
        if (lcErr[0] != null) throw new RuntimeException(lcErr[0]);

        // 批二（2026-11-05）：removeOption / removeAllOptions——选中集联动 + 广播
        final Throwable[] roErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                JFrame rf = new JFrame("remove-opt"); rf.setSize(320, 200);
                AstSelect rs = new AstSelect(true, false);   // 多选：选中集可观察
                final List<String> fired = new ArrayList<String>();
                rs.addSelectionListener(new SelectionListener() {
                    public void onSelectionChanged(String value, boolean selected) {
                        fired.add(value + ":" + selected);
                    }
                });
                rs.addOption(new Option("A", "a"));
                rs.addOption(new Option("B", "b"));
                rs.addOption(new Option("C", "c"));
                rf.add(rs); rf.setVisible(true);
                try {
                    rs.setSelectedValue("b");
                    assert rs.getSelected().size() == 1 : "前置：一项选中";
                    fired.clear();
                    // 删除已选项：选项与选中态同失 + 广播
                    assert rs.removeOption("b") : "removeOption 命中";
                    assert !rs.removeOption("nope") : "removeOption 未命中应 false";
                    assert rs.getOptions().size() == 2 : "选项应剩 2";
                    assert rs.getSelected().isEmpty()
                            : "选中应清空, got " + rs.getSelected();
                    assert fired.size() == 1 && fired.get(0).equals("b:false")
                            : "删已选项应广播 b:false, got " + fired;
                    // 删除未选项：无选中广播
                    fired.clear();
                    rs.addOption(new Option("D", "d"));
                    rs.removeOption("d");
                    assert fired.isEmpty() : "删未选项不应广播, got " + fired;
                    // 清空（含残留选中 a）：逐项广播 + 全失
                    rs.setSelectedValue("a");
                    fired.clear();
                    rs.removeAllOptions();
                    assert rs.getOptions().isEmpty() && rs.getSelected().isEmpty()
                            : "清空后选项与选中集应全空";
                    assert fired.size() == 1 && fired.get(0).equals("a:false")
                            : "清空应对残留选中广播 a:false, got " + fired;
                    rs.removeAllOptions();   // 幂等：空清不炸不广播
                } finally { rf.dispose(); }
            } catch (Throwable t) { roErr[0] = t; }
        }}); } catch (Throwable t) { roErr[0] = t; }
        if (roErr[0] != null) throw new RuntimeException(roErr[0]);

                // 批三：setOptionDisabled（实例替换 + 选中态保留）+ findOption
        final Throwable[] odErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                AstSelect os = new AstSelect(false, false);
                os.addOption(new Option("甲", "a"));
                os.addOption(new Option("乙", "b"));
                assert os.setOptionDisabled("a", true) : "命中替换";
                assert os.findOption("乙") != null && "b".equals(os.findOption("乙").value)
                        : "findOption 按文本命中";
                assert os.findOption("nope") == null : "未命中 null";
                Option replaced = null;
                for (Option o : os.getOptions()) { if ("a".equals(o.value)) replaced = o; }
                assert replaced != null && replaced.disabled : "替换实例带禁用位";
                assert os.setOptionDisabled("a", true) : "幂等再调 true";
                assert !os.setOptionDisabled("zzz", true) : "未命中 false";
                // 禁用已选项：选中态保留（实例同步换）
                os.setSelectedValue("b");
                assert os.setOptionDisabled("b", true);
                assert "b".equals(os.getSelectedValue()) : "禁用已选项保留选中";
                assert os.getSelected().get(0).disabled : "选中集指向新实例（禁用位可见）";
            } catch (Throwable t) { odErr[0] = t; }
        }}); } catch (Throwable t) { odErr[0] = t; }
        if (odErr[0] != null) throw new RuntimeException(odErr[0]);

        // ===== W12-T3：多选回显 setSelectedValues/getSelectedValues（按 value 匹配，未匹配 value 忽略）=====
        final Throwable[] evErr = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                AstSelect ev = new AstSelect(true, false);
                ev.addOption(new Option("甲", "v1"));
                ev.addOption(new Option("乙", "v2"));
                ev.addOption(new Option("丙", "v3"));
                // 多选回显钉：setSelectedValues(两个 value) → getSelectedValues() 等值集合
                ev.setSelectedValues(java.util.Arrays.asList("v1", "v3"));
                assert ev.getSelectedValues().equals(java.util.Arrays.asList("v1", "v3"))
                        : "回显两 value 应等值往返, got " + ev.getSelectedValues();
                assert "v1,v3".equals(ev.getFormValue())
                        : "回显应与 getFormValue 同源, got " + ev.getFormValue();
                assert ev.getTags().size() == 2 : "回显应渲染 2 标签, got " + ev.getTags().size();
                // 未匹配 value 忽略（javadoc 写死口径）——替换语义只留命中项
                ev.setSelectedValues(java.util.Arrays.asList("v2", "ghost"));
                assert ev.getSelectedValues().equals(java.util.Arrays.asList("v2"))
                        : "未匹配 value 应忽略, got " + ev.getSelectedValues();
                assert "v2".equals(ev.getFormValue())
                        : "替换语义未命中集合应只剩 v2, got " + ev.getFormValue();
                // null / 空集合 = 清空（setFormValue(null) 同口径）
                ev.setSelectedValues(null);
                assert ev.getSelectedValues().isEmpty() && ev.getFormValue().isEmpty()
                        : "null 集合应清空, got " + ev.getSelectedValues() + "/" + ev.getFormValue();
                ev.setSelectedValues(java.util.Arrays.asList("v1", "v2", "v3"));
                assert ev.getTags().size() == 3 : "全量回显应 3 标签, got " + ev.getTags().size();
                ev.setSelectedValues(new java.util.ArrayList<String>());
                assert ev.getSelectedValues().isEmpty() : "空集合应清空";
                // 单选模式值通道（getSelectedValues 非多选专属）
                AstSelect es = new AstSelect(new String[]{"p", "q"});
                es.setSelectedValue("q");
                assert es.getSelectedValues().equals(java.util.Arrays.asList("q"))
                        : "单选 getSelectedValues 值通道, got " + es.getSelectedValues();
            } catch (Throwable t) { evErr[0] = t; }
        }}); } catch (Throwable t) { evErr[0] = t; }
        if (evErr[0] != null) throw new RuntimeException(evErr[0]);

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
     * 测试辅助：直驱组件 ActionMap 中的命名动作。离屏自检无焦点体系，合成键盘事件会被焦点
     * 管理器吞掉（项目口径）：真实按键路径以 InputMap 绑定存在为锚，行为断言走 Action 直驱
     * （AstContextMenu.runAction / AstScanField 同口径）。
     *
     * @param sel  目标选择器
     * @param name ActionMap 键名
     */
    private static void runSelectAction(AstSelect sel, String name) {
        javax.swing.Action a = sel.getActionMap().get(name);
        if (a != null) a.actionPerformed(new ActionEvent(sel, ActionEvent.ACTION_PERFORMED, name));
    }

    /**
     * 测试辅助：取 entries 条目对应的窗口内 OptionRow（未实例化/越窗返回 null）。
     *
     * @param sel   目标选择器
     * @param entry entries 条目（Option 引用）
     * @return 窗口内对应行，无则 null
     */
    private static AstSelect.OptionRow optionRowFor(AstSelect sel, Object entry) {
        for (Component c : sel.optionList.getComponents()) {
            if (c instanceof AstSelect.OptionRow && ((AstSelect.OptionRow) c).option == entry) {
                return (AstSelect.OptionRow) c;
            }
        }
        return null;
    }

    /**
     * 测试辅助：选项行底色采样（离屏整行 paint 后取顶部条带——fillRect 满行、文字在中带，互不干扰）。
     *
     * @param row 目标行（已布局、宽度 &gt; 0）
     * @return 行底像素（RGB，去 alpha）
     */
    private static int sampleRowBg(AstSelect.OptionRow row) {
        int w = Math.max(1, row.getWidth()), h = Math.max(1, row.getHeight());
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { row.paint(g); } finally { g.dispose(); }
        return img.getRGB(w / 2, 2) & 0xFFFFFF;
    }

    /**
     * 测试辅助：沿 cause 链取最内层异常（invokeAndWait 包裹的 AssertionError 的实际消息，自检报告用）。
     *
     * @param t 原始异常，可为 null
     * @return 最内层异常的 toString，null 入参返回 "null"
     */
    private static String rootCause(Throwable t) {
        while (t != null && t.getCause() != null) t = t.getCause();
        return t == null ? "null" : t.toString();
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
