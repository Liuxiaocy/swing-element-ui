package org.swelement.ui;

import org.swelement.core.Animator;
import org.swelement.core.AnimatedPopup;
import org.swelement.core.Easing;
import org.swelement.core.PopupPositioner;
import org.swelement.core.ListenerList;
import org.swelement.core.theme.SizeTier;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.HoverRelay;
import org.swelement.framework.util.AwaitUtil;

import javax.swing.*;
import javax.swing.ScrollPaneConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import javax.swing.text.DocumentFilter.FilterBypass;
import javax.swing.text.JTextComponent;
import javax.swing.text.PlainDocument;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 单行文本输入框 — Element UI Input 风格的 Swing 实现。
 * <p>
 * 功能特性：
 * <ul>
 *   <li>支持文本/密码两种模式（{@link #TEXT} / {@link #PASSWORD}）</li>
 *   <li>三种尺寸档位（{@link #SIZE_LARGE} / {@link #SIZE_DEFAULT} / {@link #SIZE_SMALL}），
 *       对应 Element UI 的 large / default / small</li>
 *   <li>前缀/后缀图标与自定义组件（复合型输入框）</li>
 *   <li>前置/后置内容 addon（{@link #setPrepend} / {@link #setAppend}，如 "https://" + ".com"）</li>
 *   <li>密码模式下自动提供显示/隐藏密码的眼睛按钮</li>
 *   <li>可清空按钮（hover/focus 时淡入）</li>
 *   <li>最大长度限制 + 尾部字数统计</li>
 *   <li>输入建议下拉浮层（基于 {@link AnimatedPopup}）</li>
 *   <li>实现 {@link FormValueProvider} / {@link FormInvalidMarker} 接口，支持表单集成</li>
 * </ul>
 *
 * <p>用法示例：
 * <pre>
 *   // 基本文本输入
 *   AstInput input = new AstInput("请输入用户名");
 *   input.setPrefixIcon(AstIcon.USER);
 *   input.setColumns(20);
 *
 *   // 密码输入
 *   AstInput pw = new AstInput("请输入密码", AstInput.PASSWORD);
 *
 *   // 带最大长度限制
 *   AstInput limited = new AstInput("最多10个字符");
 *   limited.setMaxLength(10);
 *
 *   // 带输入建议
 *   AstInput suggest = new AstInput("输入关键字");
 *   suggest.setSuggestions("apple", "apricot", "banana");
 * </pre>
 *
 * <p>设计要点：
 * <ul>
 *   <li>自绘圆角边框，focus/hover 状态通过 {@link Animator} 过渡</li>
 *   <li>清空按钮 alpha 动画随文本有无和鼠标状态联动</li>
 *   <li>输入建议浮层使用 {@link AnimatedPopup}，支持方向键导航和回车选择</li>
 * </ul>
 */
public class AstInput extends AstAbstractComponent implements FormValueProvider, FormInvalidMarker {
    /** 大号尺寸档位常量。 */
    public static final int SIZE_LARGE = 0, /** 默认尺寸档位常量。 */ SIZE_DEFAULT = 1, /** 小号尺寸档位常量。 */ SIZE_SMALL = 2;
    /** 三档控件高度（S-5 档位统一）：40/32/28，与 AstSelect/AstInputNumber/AstButton 同档位等高。
     *  布局 T11 数组源迁移：高度唯一来源 = theme().getControlHeight(SizeTier.of(t))，
     *  本类不再私有维护 {40,32,28} 字面量。 */
    private int tierHeight(int t) {
        return theme().getControlHeight(SizeTier.of(t));
    }
    private Font tierFont(int t) {
        return t == SIZE_LARGE ? theme().getFontBase() : theme().getFontSmall();
    }
    // 间距 S1：左右内边距三档统一 md=16（getSpaceMd()，语义 element——原 {16,12,10} 收编 12 系）；
    // 纵向内边距不再用定值：由档位高度与字体行高派生（见 textBandInsets，档位高 40/32/28 不变）。
    /** 各档清空按钮尺寸（评审批 D S-14 热区：清空钮统一 20×20 命中区，
     *  原 {18,16,14} small 档仅 14px 低于热区下限；三档统一与 AstSelect 清空 × 同口径）。 */
    private static final int[] TIER_CLEAR = {20, 20, 20};
    /** 输入建议候选行高（px）：S-12 选项行高统一 32（原 36，与 Select/Cascader/AutoComplete 同档）。 */
    private static final int ITEM_HEIGHT = 32;

    private int tier = SIZE_DEFAULT;

    /**
     * 输入模式（M3-12 常量体系统一）：枚举序数与旧 int 常量严格一致
     * （{@code Mode.PASSWORD.ordinal() == PASSWORD == 1}），旧 int 调用经
     * {@link #AstInput(String, int)} deprecated 通道继续可用；一致性由 selfCheck
     * 逐值断言守护（int 常量须保持字面值：等值比较依赖编译期常量，不能取 ordinal()）。
     */
    public enum Mode { TEXT, PASSWORD }

    /** 文本模式常量。@deprecated 用 {@link Mode#TEXT}。 */
    @Deprecated
    public static final int TEXT = 0, /** 密码模式常量。@deprecated 用 {@link Mode#PASSWORD}。 */ PASSWORD = 1;
    /**
     * 前/后缀/眼睛图标墨（S-1 token 化）：textRegular。
     * <p>light=#606266 与旧硬编码 ICON_COLOR 逐位一致（零变化）；dark=#CFD3DC 浅灰图标。</p>
     */
    private Color iconInk() { return theme().getTextRegular(); }

    /**
     * 图标 hover 墨（S-1 token 化）：textPrimary。
     * <p>light=#303133 与旧硬编码 ICON_HOVER 逐位一致（零变化）；hover 加深语义保留
     * （dark 下 textPrimary #E5EAF3 比 textRegular 更亮，对比单调上升方向不变）。</p>
     */
    private Color iconHoverInk() { return theme().getTextPrimary(); }

    private final boolean password;
    private JPanel eyeBtn;
    private AstIcon eyeIcon;
    private boolean pwVisible = false;
    private final JPanel east;
    private final MouseAdapter hoverKeeper;
    private JPanel west;
    private AstIcon prefixIcon, suffixIcon;
    private JComponent prefixComp, suffixComp;

    private final JTextField field;
    private final AstCloseButton clearBtn = new AstCloseButton(16);
    private boolean hasText, hovering, focused;
    private boolean invalid = false;
    private final String placeholder;

    // ---- 输入建议（基于 AnimatedPopup） ----
    private final List<String> suggestions = new ArrayList<>();
    private boolean showSuggestionsOnFocus = false;
    private boolean suggestionsEnabled = false;
    private AnimatedPopup suggestionPopup;
    private JPanel suggestionItemsPanel;
    private List<String> currentFiltered = new ArrayList<>();
    private String suggestionSelectedValue = null;

    // ---- 最大长度限制 + 尾部字数统计 ----
    private int maxLength = 0;            // 0 = 不限制
    private boolean counterVisible = false;
    private JLabel counterLabel;

    // ---- 前后置内容（prepend/append addon，AntD compound input） ----
    /** 前置内容（null = 无）：输入框左侧灰色拼接块（如 "https://"）。 */
    private String prependText;
    /** 后置内容（null = 无）：输入框右侧灰色拼接块（如 ".com"）。 */
    private String appendText;

    /**
     * 初始化组件：注册 focus / hover / clear 三个动画通道。
     */
    @Override
    protected void initComponent() {
        super.initComponent();
        anim.register("focus", theme().getAnimBase(), Easing::easeInOut);
        anim.register("hover", theme().getAnimFast(), Easing::easeInOut);
        anim.register("clear", theme().getAnimFast(), Easing::easeInOut);
    }

    /**
     * 以文本模式构造输入框。
     *
     * @param placeholder 占位提示文字
     */
    public AstInput(String placeholder) { this(placeholder, Mode.TEXT); }

    /**
     * 构造输入框，指定模式（推荐入口：类型安全的 {@link Mode} 枚举）。
     *
     * @param placeholder 占位提示文字
     * @param mode        输入模式枚举（null 按 {@link Mode#TEXT} 处理）
     */
    public AstInput(String placeholder, Mode mode) {
        this(placeholder, (mode == null ? Mode.TEXT : mode).ordinal());
    }

    /**
     * 构造输入框，指定模式。
     *
     * @param placeholder 占位提示文字
     * @param type        输入模式：{@link #TEXT} 或 {@link #PASSWORD}
     * @deprecated 用 {@link #AstInput(String, Mode)}（M3-12 常量枚举统一；
     *             int 值 = Mode 序数，两通道行为逐位一致）
     */
    @Deprecated
    public AstInput(String placeholder, int type) {
        this.placeholder = placeholder;
        this.password = (type == PASSWORD);
        setLayout(new BorderLayout());
        field = password ? createPasswordField() : createTextField();
        // A1：外层退出 Tab 停靠——焦点直达内层 field（聚焦描边变色本由内层焦点事件驱动）。
        // 须在 field 赋值后调用（时序约束）：JDK8 Component.setFocusable 由 true 转 false 时会查询
        // isFocusOwner()，本类已覆写为转发内层，field 未赋值即 NPE。
        setFocusable(false);
        field.setOpaque(false);
        field.setFont(theme().getFontBase());
        field.setForeground(theme().getTextPrimary());
        field.setDisabledTextColor(theme().getTextDisabled());
        // 2026-11-30 暗色主题缺陷（用户实测）：光标色继承 LAF 默认（黑）——暗色底上不可见。
        // 光标 = textPrimary（与文字同墨，双主题对各自底面可达标）
        field.setCaretColor(theme().getTextPrimary());
        // M3-14 无障碍基础：焦点目标（内层文本域）AccessibleName = placeholder
        //（无 placeholder 不设；placeholder 为 final 无变化联动点，AstScanField 同口径）
        if (placeholder != null && !placeholder.isEmpty()) {
            field.getAccessibleContext().setAccessibleName(placeholder);
        }
        field.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { onTextChanged(); }
            public void removeUpdate(DocumentEvent e) { onTextChanged(); }
            public void changedUpdate(DocumentEvent e) {}
        });
        // 输入建议：方向键导航 + 回车选择 + Esc 关闭
        field.addKeyListener(new KeyAdapter() {
            public void keyPressed(KeyEvent e) {
                if (suggestionPopup == null || suggestionPopup.getParent() == null) return;
                int k = e.getKeyCode();
                if (k == KeyEvent.VK_DOWN) { moveSuggestion(1); e.consume(); }
                else if (k == KeyEvent.VK_UP) { moveSuggestion(-1); e.consume(); }
                else if (k == KeyEvent.VK_ENTER) {
                    if (suggestionSelectedValue != null) { chooseSuggestion(suggestionSelectedValue); e.consume(); }
                }
                else if (k == KeyEvent.VK_ESCAPE) { hideSuggestions(); e.consume(); }
            }
            /** 批三输入过滤：keyTyped 拦截非法字符（控制键/退格/粘贴不经此路——
             *  粘贴整段校验属 validator 职责，两 API 互补）。 */
            public void keyTyped(KeyEvent e) {
                if (inputFilter == null) return;
                char ch = e.getKeyChar();
                if (ch == KeyEvent.CHAR_UNDEFINED || Character.isISOControl(ch)) return;
                if (!inputFilter.test(ch)) e.consume();
            }
        });
        add(field, BorderLayout.CENTER);
        // A1 回车提交（修复轮 v2）：两件分工——
        // ① 出口：enterBridge 挂为内层字段监听，把 JTextField 原生 ActionEvent（postActionEvent 出口）
        //    转发外层多播（事件源重定向为 AstInput，actionCommand 沿用字段口径 = 当前文本）。Swing 契约
        //    「Enter 与 postActionEvent 同一出口」由此保持（AstFilterBar 自检、下游代码以 postActionEvent 等价 Enter）。
        // ② 门：内层 ActionMap 覆盖 notify-field-accept（本地条目遮蔽 LAF 的 JTextField.NotifyAction；
        //    updateUI/换肤只替换 parent，本条目不丢）。原生 NotifyAction.isEnabled == hasActionListener()，
        //    常驻 enterBridge 会令其恒真 → 内层恒吞 Enter（AstScanField/AstSearchInput 提交绑定、对话框
        //    Enter=确认、默认按钮全失效）。故 isEnabled 改为「真有人听」：外层存活监听，或非 enterBridge 的
        //    直挂字段监听（下游 A1 前 workaround / setAction——原生语义保留）。无人听 → notifyAction 返回
        //    false → 绑定不消费 → Enter 落回祖先/窗口级绑定（selfCheck ⑥ a-e 钉）。
        final ActionListener enterBridge = new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                ActionEvent out = new ActionEvent(AstInput.this, ActionEvent.ACTION_PERFORMED, e.getActionCommand());
                for (ActionListener l : actionListeners.snapshot()) l.actionPerformed(out);
            }
        };
        field.addActionListener(enterBridge);
        field.getActionMap().put(JTextField.notifyAction, new AbstractAction() {
            @Override public boolean isEnabled() {
                if (actionListeners.liveCount() > 0) return true;
                for (ActionListener l : field.getActionListeners()) if (l != enterBridge) return true;
                return false;
            }
            @Override public void actionPerformed(ActionEvent e) { field.postActionEvent(); }   // 原生出口（NotifyAction 同款）
        });
        clearBtn.addActionListener(e -> { setText(""); field.requestFocus(); });
        clearBtn.setAlpha(0f);
        clearBtn.setInteractive(false);
        JPanel eastLocal = new JPanel(new GridBagLayout()); // 居中放置，避免 BorderLayout.EAST 拉伸高度
        east = eastLocal;
        east.setOpaque(false);
        // 右留 8px、左留 4px，使清空按钮与输入框右边缘及文字均保持间距，不顶边
        east.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 8));
        if (password) {
            eyeIcon = new AstIcon(AstIcon.EYE, iconInk(), 16);
            eyeBtn = new JPanel(new GridBagLayout());
            eyeBtn.setOpaque(false);
            eyeBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            eyeBtn.add(eyeIcon);
            eyeBtn.addMouseListener(new MouseAdapter() {
                public void mousePressed(MouseEvent e) {
                    if (!isEnabled()) return;   // 禁用输入的眼睛不可切换明文（disabled 级联缺口）
                    pwVisible = !pwVisible;
                    ((JPasswordField) field).setEchoChar(pwVisible ? (char) 0 : '\u25cf');
                    eyeIcon.setType(pwVisible ? AstIcon.EYE_OFF : AstIcon.EYE);
                }
                public void mouseEntered(MouseEvent e) { eyeIcon.setColor(iconHoverInk()); }
                public void mouseExited(MouseEvent e)  { eyeIcon.setColor(iconInk()); }
            });
        }
        east.add(clearBtn);
        add(east, BorderLayout.EAST);

        field.addFocusListener(new FocusAdapter() {
            public void focusGained(FocusEvent e) {
                focused = true;
                anim.goTo("focus", 1f);
                updateClear();
                // 仅在组件仍附着于可见窗口时调度刷新建议，避免 dispose 后 invokeLater 触发空引用
                if (suggestionsEnabled && isShowing()) {
                    SwingUtilities.invokeLater(new Runnable() {
                        public void run() {
                            // 双层兜底：dispose 后 EDT 上的 stale refresh 不应让 EDT 线程崩溃
                            try { refreshSuggestions(); } catch (Throwable ignored) {}
                        }
                    });
                }
            }
            public void focusLost(FocusEvent e) {
                focused = false;
                anim.goTo("focus", 0f);
                updateClear();
                hideSuggestions();
                if (!e.isTemporary()) textSupport.validateOnBlur(field.getText(), AstInput.this::setInvalid);   // 批二
            }
        });
        MouseAdapter m = new MouseAdapter() {
            public void mouseEntered(MouseEvent e) { setHovering(true); }
            public void mouseExited(MouseEvent e)  { setHovering(false); }
            public void mousePressed(MouseEvent e) { field.requestFocusInWindow(); }   // A1：点击装饰区即进入输入
        };
        hoverKeeper = m;
        field.addMouseListener(m);   // field 铺满面板，鼠标事件落在 field 上
        addMouseListener(m);
        east.addMouseListener(m);
        // 叶子悬停接力（HoverRelay）：JDK 只把 enter/exit 发给光标下最深的叶子、不发给祖先——
        // 清空钮 / 眼睛钮 / 前后缀图标 / 插槽组件各自是独立叶子，光标移到它们上时上面的三处监听
        // 一片 EXITED 都收不到后续 ENTERED，hovering 被 field 的 EXITED 清掉：未聚焦时清空钮在
        // 光标底下淡出失效（2026-11-28 用户实测）。接力把任意子孙叶子的悬停进出交回本组件。
        HoverRelay.track(this, new HoverRelay.Host() {
            @Override public void descendantEntered() { setHovering(true); }
            @Override public void descendantExited()  { setHovering(false); }
        });

        // 最大长度过滤器（始终安装，运行时读取 maxLength 字段；0 表示不限制）
        installMaxLengthFilter();
        applyTier();
        relayoutEast();
    }

    /** 尺寸档位（对齐 Element UI）：高度 40/32/28，档位联动字体、内边距与清空按钮尺寸。
     * @param tier 尺寸档位；不在 {@code SIZE_SMALL}~{@code SIZE_LARGE} 范围时抛出异常
     */
    public void setSize(int tier) {
        if (tier < SIZE_LARGE || tier > SIZE_SMALL)
            throw new IllegalArgumentException("invalid size tier: " + tier);
        this.tier = tier;
        applyTier();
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
     * 文字带上下内边距（px）：由档位高度与档位字体行高派生（2026-11-27 缺陷修复——原为定值
     * {10,8,6}，DEFAULT/SMALL 档留给文字的带仅 16px，小于微软雅黑 14px 的行高 19px，
     * g/j/p/q/y 的下伸部被带底裁掉）。内层 JTextField 自带上沿起排、且只在内边距盒内绘制：
     * 文字带 = 档位高 − 上下内边距，取「带 = 字体行高」则不可能裁字；余量在档位高度内上下
     * 均分（奇数余量归下）即垂直居中。
     *
     * @param t 尺寸档位
     * @return {@code {上内边距, 下内边距}}（单位 px）
     */
    private int[] textBandInsets(int t) {
        int spare = Math.max(0, tierHeight(t) - getFontMetrics(tierFont(t)).getHeight());
        return new int[] {spare / 2, spare - spare / 2};
    }

    /** 内层文本框空边距：上下取 {@link #textBandInsets}，左 = spaceMd、右 = 8（清空钮左留白）。 */
    private void applyFieldInsets() {
        int[] v = textBandInsets(tier);
        field.setBorder(BorderFactory.createEmptyBorder(v[0], theme().getSpaceMd(), v[1], 8));
    }

    private void applyTier() {
        field.setFont(tierFont(tier));
        applyFieldInsets();
        clearBtn.setButtonSize(TIER_CLEAR[tier]);
        if (counterLabel != null) counterLabel.setFont(tierFont(tier));
        if (west != null) relayoutWest();
        applyAddonInsets();   // 档位字体变化 → addon 宽度随字体度量重算
        revalidate();
    }

    /**
     * 首选尺寸：宽度沿用内部布局推导（BorderLayout 计入前后置 addon 的空边框 insets，
     * 即每块 {@code stringWidth(text) + 2*spaceSm}），高度钉住档位（tier 对应 40/32/28）。
     */
    @Override
    public Dimension getPreferredSize() {
        Dimension d = super.getPreferredSize();
        d.height = tierHeight(tier);
        return d;
    }

    /**
     * 最小尺寸：宽度可压缩，高度不低于首选高度（档位 40/32/28 不压缩）。
     * <p>输入家族高度是固定档位（自绘边框与文字按档位垂直居中），父容器高度不足或
     * 新增组件时布局管理器按最小尺寸挤压 —— 修复前默认最小高由内部布局推导（当时实测 35，
     * 与 32 档不一致且仍可被压得更小），会把组件压出档位。这里钉住高度 = 首选高度。</p>
     *
     * @return 最小尺寸（宽度随内部布局可压缩，高度恒为首选高度）
     */
    @Override
    public Dimension getMinimumSize() {
        return new Dimension(super.getMinimumSize().width, getPreferredSize().height);
    }

    /** 前缀图标（AstIcon 常量）。静态装饰，不可点。
     * @param iconType AstIcon 类型常量
     */
    public void setPrefixIcon(int iconType) {
        ensureWest();
        if (prefixIcon != null) west.remove(prefixIcon);
        prefixIcon = new AstIcon(iconType, iconInk(), 16);
        west.add(prefixIcon);
        relayoutWest();
    }

    /** 后缀图标（AstIcon 常量），显示在复合元素/清空按钮左侧。
     * @param iconType AstIcon 类型常量
     */
    public void setSuffixIcon(int iconType) {
        if (suffixIcon != null) east.remove(suffixIcon);
        suffixIcon = new AstIcon(iconType, iconInk(), 16);
        east.add(suffixIcon, 0);
        relayoutEast();
    }

    /**
     * 主题运行时切换：重刷前后缀/眼睛图标墨（AstIcon 颜色是构建期快照属性，
     * 参照 AstTag 对 AstCloseButton 的处理；S-1 token 化后 dark 下不再是浅色时代硬编码）。
     */
    @Override
    protected void onThemeUpdated(org.swelement.core.theme.Theme oldTheme, org.swelement.core.theme.Theme newTheme) {
        super.onThemeUpdated(oldTheme, newTheme);
        if (eyeIcon != null) eyeIcon.setColor(iconInk());
        if (prefixIcon != null) prefixIcon.setColor(iconInk());
        if (suffixIcon != null) suffixIcon.setColor(iconInk());
        applyAddonInsets();   // 主题字体/尺码 token 变化 → addon 宽度重算
        // 主题字体变化 → 行高变化 → 文字带内边距随行高重算（内边距自 tierFont 度量派生，
        // 须与内层文本框实际字体一致——字体一并跟随主题刷新）
        if (field == null) return;
        field.setFont(tierFont(tier));
        applyFieldInsets();
        field.setForeground(newTheme.getTextPrimary());
        field.setDisabledTextColor(newTheme.getTextDisabled());
        field.setCaretColor(newTheme.getTextPrimary());   // 暗色光标不可见修复：随主题刷新
    }

    /** 复合型输入框：前缀元素（标签或按钮），置于边框内左侧。与 `setPrefixIcon` 可并存。
     * @param c 前缀元素（标签或按钮），置于边框内左侧
     */
    public void setPrefixComponent(JComponent c) {
        ensureWest();
        this.prefixComp = c;
        relayoutWest();
        revalidate(); repaint();
    }

    /** 复合型输入框：后缀元素（标签或按钮），置于边框内右侧、清空按钮之前。
     * @param c 后缀元素（标签或按钮），置于边框内右侧、清空按钮之前
     */
    public void setSuffixComponent(JComponent c) {
        this.suffixComp = c;
        relayoutEast();
        revalidate(); repaint();
    }

    // ===================== 前后置内容（prepend/append addon） =====================

    /**
     * 设置前置内容（AntD addon-before）：输入框左侧拼接的灰色文字块（如 "https://"）。
     * <p>非独立组件——{@link #paintComponent} 自绘（fillBase 底 + textRegular 字 +
     * borderBase 右分隔线）；内嵌 field / west / east 布局区经组件空边框 insets 右移让位
     * （等价 x 偏移跳过前置区），首选宽度随之增加 {@code stringWidth + 2*spaceSm}。</p>
     *
     * @param text 前置文字；null 或空串清除
     */
    public void setPrepend(String text) {
        this.prependText = normalizeAddon(text);
        applyAddonInsets();
    }

    /**
     * 设置后置内容（AntD addon-after）：输入框右侧拼接的灰色文字块（如 ".com"）。
     *
     * @param text 后置文字；null 或空串清除
     */
    public void setAppend(String text) {
        this.appendText = normalizeAddon(text);
        applyAddonInsets();
    }

    /** 获取前置内容（null = 无）。
     * @return 前置文字，null 表示未设置
     */
    public String getPrepend() { return prependText; }

    /** 获取后置内容（null = 无）。
     * @return 后置文字，null 表示未设置
     */
    public String getAppend() { return appendText; }

    /** addon 归一化：null / 空串 → null（清除语义，宽度归零）。 */
    private static String normalizeAddon(String text) {
        return (text == null || text.isEmpty()) ? null : text;
    }

    /** addon 块宽：文字宽（档位字体度量）+ 两侧各 spaceSm 内距。 */
    private int addonWidth(String text) {
        if (text == null) return 0;
        return getFontMetrics(tierFont(tier)).stringWidth(text) + 2 * theme().getSpaceSm();
    }

    private int prependWidth() { return addonWidth(prependText); }

    private int appendWidth() { return addonWidth(appendText); }

    /**
     * 前后置占位落地：组件空边框 insets（左 = 前置宽、右 = 后置宽）——BorderLayout
     * 按 insets 排布内嵌 field/west/east（x 偏移跳过前后置区），首选尺寸自动计入；
     * {@link JComponent#setBorder} 自带 invalidate + repaint。
     */
    private void applyAddonInsets() {
        setBorder(BorderFactory.createEmptyBorder(0, prependWidth(), 0, appendWidth()));
    }

    /** 懒创建 west 面板（前缀容器），仅在设置前缀图标/元素时建立。 */
    private void ensureWest() {
        if (west == null) {
            west = new JPanel(new GridBagLayout());
            west.setOpaque(false);
            west.setBorder(BorderFactory.createEmptyBorder(0, theme().getSpaceMd(), 0, 4));
            west.addMouseListener(hoverKeeper);
            add(west, BorderLayout.WEST);
        }
    }

    /** 重排 west（前缀）顺序：图标 → 自定义元素。 */
    private void relayoutWest() {
        if (west == null) return;
        west.setBorder(BorderFactory.createEmptyBorder(0, theme().getSpaceMd(), 0, 4));
        west.removeAll();
        if (prefixIcon != null) west.add(prefixIcon);
        if (prefixComp != null) west.add(prefixComp);
        west.revalidate(); west.repaint();
    }

    /** 重排 east（后缀）顺序：后缀图标 → 字数统计 → 后缀元素 → 眼睛 → 清空按钮。 */
    private void relayoutEast() {
        east.removeAll();
        if (suffixIcon != null) east.add(suffixIcon);
        if (counterVisible && counterLabel != null) east.add(counterLabel);
        if (suffixComp != null) east.add(suffixComp);
        if (password && eyeBtn != null) east.add(eyeBtn);
        east.add(clearBtn);
        east.revalidate(); east.repaint();
    }

    // ===================== 输入建议 =====================

    /** 设置输入建议候选项（自动去重，null 单项忽略）。
     * @param items 输入建议候选项，可为 null 或空
     */
    public void setSuggestions(String... items) {
        suggestions.clear();
        if (items != null) for (String s : items) if (s != null && !suggestions.contains(s)) suggestions.add(s);
        suggestionsEnabled = !suggestions.isEmpty();
        if (!suggestionsEnabled) hideSuggestions();
        else refreshSuggestions();
    }

    /** 设置输入建议候选项（List 形式）。
     * @param items 输入建议候选项列表，可为 null
     */
    public void setSuggestions(List<String> items) {
        setSuggestions(items == null ? new String[0] : items.toArray(new String[0]));
    }

    /** 激活（聚焦）即列出全部建议；否则仅在输入后按内容匹配。默认 false（输入后匹配）。
     * @param b 是否激活（聚焦）即列出全部建议
     */
    public void setShowSuggestionsOnFocus(boolean b) {
        this.showSuggestionsOnFocus = b;
        if (b) refreshSuggestions();
    }

    /** 计算当前应展示的建议项（空文本返回全部；否则按包含匹配，大小写不敏感）。 */
    List<String> computeFiltered() {
        if (!suggestionsEnabled) return Collections.emptyList();
        String t = getText().trim().toLowerCase(java.util.Locale.ROOT);
        if (t.isEmpty()) return new ArrayList<>(suggestions);
        List<String> out = new ArrayList<>();
        for (String s : suggestions) if (s.toLowerCase(java.util.Locale.ROOT).contains(t)) out.add(s);
        return out;
    }

    /** 文本变化统一入口：更新清空/字数/建议浮层。 */
    private void onTextChanged() {
        hasText = !field.getText().isEmpty();
        updateClear();
        updateCounter();
        refreshSuggestions();
        textSupport.fireChange(field.getText(), this::setInvalid);   // 批二：变更监听 + 即时复验
    }

    // ===================== 功能 API（2026-11-05 批二）：变更监听 + 校验器 =====================

    /** 批二：文本功能支撑（变更多播 + 校验器；实现与 AstInputNumber/AstTextArea 单份共享）。 */
    private final org.swelement.framework.util.TextFieldSupport textSupport =
            new org.swelement.framework.util.TextFieldSupport();

    /** 批三：输入过滤（逐字符拦截；null = 不过滤）。 */
    private java.util.function.Predicate<Character> inputFilter;

    /**
     * 设置输入过滤器（2026-11-06 批三）：键入字符经谓词测试，false 即拦截（consume，
     * 不入文档）。控制字符/退格恒放行；<b>粘贴不经此路</b>——整段校验属
     * {@link #setValidator} 职责（两 API 互补：filter 管键入粒度，validator 管值粒度）。
     *
     * @param p 谓词（null 清除）
     */
    public void setInputFilter(java.util.function.Predicate<Character> p) { this.inputFilter = p; }

    /**
     * 注册变更监听（2026-11-05 批二）：任何文本变化（键入或程序 setText）回调新文本。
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
     * 设置校验器（2026-11-05 批二）：失焦与 {@link #validateNow()} 时执行——返回非 null
     * 视为错误消息（红框置位，可经 {@link #getValidationError()} 读回），null 通过。
     * 校验器置位的红在继续输入时<b>即时复验消红</b>；外部手动 {@code setInvalid(true)} 的红不受影响。
     *
     * @param v 校验器 Function&lt;文本, 错误消息或 null&gt;；null 清除校验器
     */
    public void setValidator(java.util.function.Function<String, String> v) { textSupport.setValidator(v); }

    /**
     * 程序即时校验（批二）：执行校验器并置/清红框。
     *
     * @return true 通过（或未设校验器）；false 校验失败
     */
    public boolean validateNow() { return textSupport.validateNow(field.getText(), this::setInvalid); }

    /**
     * 最近一次校验错误（批二；null = 通过或尚未校验）。
     *
     * @return 错误消息或 null
     */
    public String getValidationError() { return textSupport.getValidationError(); }

    // ===================== A1（2026-11-08）：焦点转发 + 回车提交 =====================

    /** A1：焦点直达内层文本框（外层容器非停靠点）。 */
    @Override public boolean requestFocusInWindow() { return field.requestFocusInWindow(); }
    @Override public void requestFocus() { field.requestFocus(); }
    @Override public boolean requestFocus(boolean temporary) { return field.requestFocus(temporary); }
    @Override public boolean isFocusOwner() { return field.isFocusOwner(); }
    @Override public boolean hasFocus() { return field.hasFocus(); }

    /** A1：回车提交监听（字段激活语义；建议弹层高亮期 Enter 选建议不触发此路）。强引用持有。 */
    private final ListenerList<ActionListener> actionListeners = new ListenerList<ActionListener>();

    /**
     * 注册回车提交监听（A1）：Enter 触发（字段激活语义；内层 field 的 notify-field-accept 绑定
     * 在有存活监听时启用并多播，事件源重定向为 AstInput，actionCommand = 当前文本）。
     * <b>有人听才吞</b>：无存活监听时 Enter 不被内层消费，照常落到祖先/窗口级 Enter 绑定与
     * JRootPane 默认按钮；注册后 Enter 由本通道消费（Swing JTextField 原语义）。
     * 监听器由组件强引用持有（开发规范 §8.1），匿名 lambda 可以直接传入。
     *
     * @param l 监听器（null 抛 IllegalArgumentException）
     */
    public void addActionListener(ActionListener l) {
        if (l == null) throw new IllegalArgumentException("listener must not be null");
        actionListeners.add(l);
    }

    /**
     * 注销回车提交监听（A1）。
     *
     * @param l 此前注册的监听器
     */
    public void removeActionListener(ActionListener l) { actionListeners.remove(l); }

    /** 刷新建议浮层：根据焦点 / 模式 / 输入内容决定显示、重建内容或隐藏。 */
    private void refreshSuggestions() {
        // 组件已被解除（dispose 后的 stale invokeLater 或调用前未挂载）→ 直接放弃
        if (!isDisplayable()) return;
        if (!suggestionsEnabled || !focused) { hideSuggestions(); return; }
        if (!showSuggestionsOnFocus && getText().isEmpty()) { hideSuggestions(); return; }
        // 整体包裹：dispose 后 EDT 上偶发的 stale refresh 不应让 EDT 线程崩溃
        // （生产环境下用户不会在聚焦瞬间销毁输入框，此处仅是自检拆解期的健壮性兜底）
        try {
            List<String> f = computeFiltered();
            if (f.isEmpty()) { hideSuggestions(); return; }
            currentFiltered = f;
            rebuildSuggestionContent(f);
            if (suggestionPopup.getParent() == null) {
                suggestionPopup.show(this, AnimatedPopup.Direction.BELOW);
            } else {
                repositionSuggestionPopup();
            }
        } catch (Throwable t) {
            // detach-safe: 自检拆解期异常吞掉，避免 AWT-EventQueue 线程死亡
        }
    }

    /** 测试辅助：无视焦点强制展示建议浮层（用于离线交互验证）。 */
    void showSuggestionsNow() {
        focused = true;
        refreshSuggestions();
    }

    private AnimatedPopup getSuggestionPopup() {
        if (suggestionPopup == null) {
            suggestionPopup = new AnimatedPopup();
            suggestionPopup.setDismissOnOutsideClick(true);
            suggestionItemsPanel = new JPanel();
            suggestionItemsPanel.setLayout(new BoxLayout(suggestionItemsPanel, BoxLayout.Y_AXIS));
            suggestionItemsPanel.setOpaque(false);
            JScrollPane sp = new JScrollPane(suggestionItemsPanel);
            sp.setBorder(null);
            sp.setOpaque(false);
            sp.getViewport().setOpaque(false);
            sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
            suggestionPopup.getContent().add(sp, BorderLayout.CENTER);
        }
        return suggestionPopup;
    }

    private void rebuildSuggestionContent(List<String> items) {
        getSuggestionPopup(); // 确保 popup + items 面板 + 滚动面板已创建（幂等）
        suggestionItemsPanel.removeAll();
        suggestionSelectedValue = null;
        for (String s : items) suggestionItemsPanel.add(new SuggestionItem(s));
        int h = Math.min(items.size() * ITEM_HEIGHT, 8 * ITEM_HEIGHT);
        JScrollPane sp = (JScrollPane) suggestionPopup.getContent().getComponent(0);
        int w = Math.max(getWidth(), 160);
        sp.setPreferredSize(new Dimension(w, Math.max(ITEM_HEIGHT, h)));
        sp.revalidate();
        suggestionPopup.getContent().revalidate();
    }

    private void repositionSuggestionPopup() {
        if (suggestionPopup == null || suggestionPopup.getParent() == null) return;
        Dimension ps = suggestionPopup.getPreferredSize();
        Window w = SwingUtilities.getWindowAncestor(this);
        if (!(w instanceof RootPaneContainer)) return;
        JLayeredPane lp = ((RootPaneContainer) w).getLayeredPane();
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice().getDefaultConfiguration().getBounds();
        PopupPositioner pp = new PopupPositioner(ps, screen);
        Rectangle inv = new Rectangle(getLocationOnScreen(), getSize());
        PopupPositioner.Result r = pp.calc(inv, AnimatedPopup.Direction.BELOW);
        Point p = r.location;
        SwingUtilities.convertPointFromScreen(p, lp);
        suggestionPopup.setBounds(p.x, p.y, ps.width, ps.height);
        lp.repaint(p.x, p.y, ps.width, ps.height);
    }

    /** 选择某条建议：回填文本、关闭浮层、焦点归还输入框。 */
    void chooseSuggestion(String value) {
        setText(value);
        hideSuggestions();
        field.requestFocusInWindow();
        try { field.setCaretPosition(field.getDocument().getLength()); } catch (Exception ignored) {}
    }

    private void hideSuggestions() {
        currentFiltered = Collections.emptyList();
        suggestionSelectedValue = null;
        if (suggestionPopup != null && suggestionPopup.getParent() != null) {
            suggestionPopup.hideWithAnimation(null);
        }
    }

    /** 键盘上下移动高亮项（循环在列表范围内）。 */
    private void moveSuggestion(int dir) {
        if (currentFiltered.isEmpty()) return;
        int idx = currentFiltered.indexOf(suggestionSelectedValue);
        if (idx < 0) idx = (dir > 0) ? -1 : 0;
        int n = Math.max(0, Math.min(currentFiltered.size() - 1, idx + dir));
        suggestionSelectedValue = currentFiltered.get(n);
        suggestionItemsPanel.repaint();
        Component c = suggestionItemsPanel.getComponent(n);
        if (c != null) suggestionItemsPanel.scrollRectToVisible(c.getBounds());
    }

    /** 单条建议：自绘高亮背景 + 文本，鼠标点击回填。 */
    private class SuggestionItem extends JPanel {
        final String value;
        boolean hover;
        SuggestionItem(String v) {
            this.value = v;
            setLayout(null);
            setOpaque(false);
            setFocusable(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                public void mousePressed(MouseEvent e) { chooseSuggestion(value); }
                public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                public void mouseExited(MouseEvent e)  { hover = false; repaint(); }
            });
        }
        /**
         * 建议项首选尺寸：固定宽 120 × 行高 32。
         */
        public Dimension getPreferredSize() { return new Dimension(120, ITEM_HEIGHT); }
        /**
         * 自绘建议项：hover/选中态 fillLight 底 + textRegular 文字（fontSmall）垂直居中。
         */
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = createGraphics(g);
            boolean hl = hover || value.equals(suggestionSelectedValue);
            if (hl) {
                g2.setColor(theme().getFillLight());
                g2.fillRect(0, 0, getWidth(), getHeight());
            }
            g2.setColor(theme().getTextRegular());
            g2.setFont(theme().getFontSmall());
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(value, theme().getSpaceMd(), (getHeight() - fm.getHeight()) / 2f + fm.getAscent()); // S1：建议项行左缘 12→16（md token）
            g2.dispose();
        }
    }

    // ===================== 最大长度限制 + 字数统计 =====================

    /** 设置最大输入长度（0 表示不限）。设置后尾部展示「当前/最大」字数统计。
     * @param max 最大输入长度，0 表示不限
     */
    public void setMaxLength(int max) {
        this.maxLength = max;
        counterVisible = max > 0;
        if (counterVisible && counterLabel == null) {
            counterLabel = new JLabel();
            counterLabel.setFont(tierFont(tier));
            counterLabel.setForeground(theme().getTextRegular());
        }
        if (counterLabel != null) counterLabel.setVisible(counterVisible);
        relayoutEast();
        updateCounter();
    }

    private void updateCounter() {
        if (!counterVisible || counterLabel == null) return;
        counterLabel.setText(field.getDocument().getLength() + "/" + maxLength);
    }

    /** 安装最大长度 DocumentFilter（运行时读取 maxLength；<=0 不限制）。 */
    private void installMaxLengthFilter() {
        if (field.getDocument() instanceof PlainDocument) {
            ((PlainDocument) field.getDocument()).setDocumentFilter(new MaxLengthFilter());
        }
    }

    private class MaxLengthFilter extends DocumentFilter {
        /**
         * 文档插入过滤：截断超出 maxLength 剩余额度的插入文本（不限长时直通）。
         *
         * @param fb  过滤通道
         * @param off 插入偏移
         * @param str 插入文本（null 按空串）
         * @param a   属性集
         * @throws BadLocationException off 越界（透传超类）
         */
        public void insertString(FilterBypass fb, int off, String str, AttributeSet a) throws BadLocationException {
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
         * @throws BadLocationException off/len 越界（透传超类）
         */
        public void replace(FilterBypass fb, int off, int len, String str, AttributeSet a) throws BadLocationException {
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

    private JTextField createTextField() {
        return new JTextField() {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                paintPlaceholder(g, this);
            }
        };
    }

    private JPasswordField createPasswordField() {
        JPasswordField pf = new JPasswordField() {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                paintPlaceholder(g, this);
            }
        };
        pf.setEchoChar('\u25cf'); // ●
        return pf;
    }

    /** 占位符绘制：x 取边框左内边距，随尺寸档位联动。 */
    private void paintPlaceholder(Graphics g, JTextComponent c) {
        if (placeholder == null || placeholder.isEmpty()) return;   // null 占位符 NPE（2026-10-05 审查修复）
        if (!hasText && !c.isFocusOwner()) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setColor(theme().getTextPlaceholder());
            g2.setFont(c.getFont());
            FontMetrics fm = g2.getFontMetrics();
            Insets ins = c.getBorder() != null ? c.getBorder().getBorderInsets(c) : new Insets(0, 0, 0, 0);
            g2.drawString(placeholder, ins.left, (c.getHeight() - fm.getHeight()) / 2f + fm.getAscent());
            g2.dispose();
        }
    }

    private void updateClear() {
        // 目标值取 hover/focus 的「状态」而非动画中间值：Animator.go() 会同步回调 update(from)，
        // 若读 focus/hover 浮点数，事件发生瞬间它们仍是动画起始值（0），清空按钮永远淡不进来。
        float target = hasText && (hovering || focused) ? 1f : 0f;
        float current = anim.getProgress("clear");
        // 直接使用底层 Animator，附加 onComplete 确保动画结束时 syncClear 被调用
        // （paintComponent 中每帧也会调用 syncClear，onComplete 额外覆盖 headless/未显示场景）
        Animator clearAnim = anim.get("clear");
        clearAnim.go(current, target, this::syncClear);
    }

    /** 清空按钮淡入淡出动画驱动 alpha 与可交互性（无文本或 alpha 低时不拦截点击）。 */
    private void syncClear() {
        clearBtn.setAlpha(anim.getProgress("clear"));
        clearBtn.setInteractive(isEnabled() && anim.getProgress("clear") > 0.5f);
    }

    /** 悬停进出单一出口（自有监听与叶子接力 HoverRelay 共用）：驱动 hover 描边动画并刷新清空钮显隐。 */
    private void setHovering(boolean h) {
        hovering = h;
        anim.goTo("hover", h ? 1f : 0f);
        updateClear();
    }

    /**
     * 焦点描边 ink：primary 派生到对底面 ≥3.0:1（WCAG 1.4.11 非文字对比度）。
     * <p>1px 描边（宽度与未聚焦态相同）即焦点状态的图形载体；
     * 底色 hover 时 lerp(fillBlank→fillBase)，对照面取最不利 fillBase。
     * 禁用描边 #E4E7ED 豁免（WCAG 不要求禁用控件）。</p>
     *
     * @return 派生后的焦点描边 ink
     */
    private Color focusInk() {
        return org.swelement.core.ElementTheme.ensureContrastMemo(
                theme().getPrimary(), theme().getFillBase(), 3.0f);
    }

    /** invalid 描边 ink：danger 派生到对 fillBase ≥3.0:1（light danger 对白仅 2.90）。 */
    private Color invalidInk() {
        return org.swelement.core.ElementTheme.ensureContrastMemo(
                theme().getDanger(), theme().getFillBase(), 3.0f);
    }

    /**
     * addon 分隔线墨（Wave3 ⑥ B2，1.4.11 ≥3:1）：分隔线落在 addon 块（fillBase 底）
     * 与输入区（fillBlank 底）交界，最不利相邻面取 fillBase——borderBase 原值对
     * fillBase 仅 1.24:1，向深派生达标（对 fillBlank 自动 ≥3，fillBlank 恒更亮/更暗于
     * fillBase 的一侧）。用户裁定 B2 适用（addon 块底色 vs 白 1.07 几乎不可辨，分隔线
     * 实际承担 addon/输入区区分）。
     */
    private Color addonSeparatorInk() {
        return org.swelement.core.ElementTheme.ensureContrastMemo(
                theme().getBorderBase(), theme().getFillBase(), 3.0f);
    }

    /**
     * 自绘输入框底板：圆角填充 + 边框（borderBase→focusInk 随 focus/hover 插值，
     * disabled/invalid 各有专属色），描边宽度恒 1px（聚焦仅变色）。
     * 前后置 addon 块在底板填充之后、边框描边之前绘制（边框压住色块边缘）。
     */
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        syncClear();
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
        paintAddon(g2, true);
        paintAddon(g2, false);
        g2.setColor(border);
        // 聚焦只变色不变宽（2026-11-27 用户实测缺陷修复）：描边恒 1px——原实现在 focus 进度 > 0 时
        // 切到 2px 并叠 4px α50 光环，点击/聚焦瞬间边框变粗。焦点态仅靠描边色（→ focusInk）表达。
        g2.setStroke(new BasicStroke(1f));
        g2.draw(shape);
        g2.dispose();
    }

    /**
     * 前后置 addon 块绘制：fillBase 底 + textRegular 字（档位字体，垂直居中）+
     * addon 分隔线（{@link #addonSeparatorInk()} 派生墨，前置画右缘、后置画左缘），
     * 裁剪到边框内缩 1px 的圆角形
     * （不越边框、不啃圆角外的底色）。
     *
     * @param g2      绘制上下文（组件坐标系）
     * @param prepend true 画前置块（输入区左侧），false 画后置块（输入区右侧）
     */
    private void paintAddon(Graphics2D g2, boolean prepend) {
        String text = prepend ? prependText : appendText;
        if (text == null) return;
        int w = prepend ? prependWidth() : appendWidth();
        int x = prepend ? 1 : getWidth() - 1 - w;
        Graphics2D a = (Graphics2D) g2.create();
        int radius = borderRadius();
        a.clip(new RoundRectangle2D.Float(1f, 1f, getWidth() - 2f, getHeight() - 2f, radius, radius));
        a.setColor(theme().getFillBase());
        a.fillRect(x, 1, w, getHeight() - 2);
        a.setColor(addonSeparatorInk());
        a.setStroke(new BasicStroke(1f));
        float sep = prepend ? x + w + 0.5f : x - 0.5f;   // 分隔线落在与输入区交界的 field 一侧
        a.draw(new Line2D.Float(sep, 1f, sep, getHeight() - 2f));
        a.setColor(theme().getTextRegular());
        a.setFont(tierFont(tier));
        FontMetrics fm = a.getFontMetrics();
        float ty = (getHeight() - fm.getHeight()) / 2f + fm.getAscent();
        a.drawString(text, x + theme().getSpaceSm(), ty);
        a.dispose();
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
     * 获取当前输入文本。密码模式下返回明文。
     *
     * @return 输入框中的文本
     */
    public String getText() {
        return password ? new String(((JPasswordField) field).getPassword()) : field.getText();
    }

    /**
     * 暴露内嵌文本域 document（挂 DocumentListener 做输入联动；2026-10-23 高级交互 I4
     * 为 AstSearchInput 实时去抖搜索而开）。
     *
     * @return 内嵌文本域的 Document
     */
    public javax.swing.text.Document getDocument() {
        return field.getDocument();
    }

    /**
     * 设置列数（透传给内嵌文本框，决定首选宽度；高度由尺寸档位决定）。
     *
     * @param columns 列数
     */
    public void setColumns(int columns) { field.setColumns(columns); revalidate(); }

    /**
     * 设置输入框文本。
     *
     * @param t 要设置的文本
     */
    public void setText(String t) { field.setText(t); }

    /**
     * 获取表单值（等同于 {@link #getText()}）。
     *
     * @return 当前输入文本
     */
    @Override public String getFormValue() { return getText(); }

    /**
     * 设置表单值（等同于 {@link #setText(String)}，null 视为空串）。
     *
     * @param v 要设置的值
     */
    @Override public void setFormValue(String v) { setText(v == null ? "" : v); }

    /**
     * 设置校验无效状态，无效时边框变为危险色。
     *
     * @param inv true 表示校验不通过
     */
    @Override public void setInvalid(boolean inv) { this.invalid = inv; repaint(); }

    /**
     * 设置启用/禁用状态。禁用时文本框和清空按钮均不可交互。
     *
     * @param enabled true 启用，false 禁用
     */
    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        field.setEnabled(enabled);
        clearBtn.setEnabled(enabled); // 禁用态：清空按钮灰化且不可点
        clearBtn.setInteractive(enabled && anim.getProgress("clear") > 0.5f);
    }

    /**
     * 设置可编辑状态（W12-T1，2026-11-15）：转发内层文本域——包装容器自身非输入宿主
     * （A1 焦点直达内层口径），editable 真源在内层 field。
     * <p>与 {@link #setEnabled(boolean)} 正交：禁编（只读）仍可选中复制、外观不变灰；
     * 禁用则整体灰化且不可交互。</p>
     *
     * @param editable true 可编辑（默认），false 只读
     */
    public void setEditable(boolean editable) {
        field.setEditable(editable);
    }

    /**
     * 查询可编辑状态（W12-T1）：镜像内层文本域的 editable 标志。
     *
     * @return true 可编辑
     */
    public boolean isEditable() {
        return field.isEditable();
    }

    /**
     * 断言自检：建议行高 32、focus/hover/clear 过渡时长 token 档位、占位符/清空钮/
     * 字数统计与前缀图标的渲染契约。
     */
    @Override
    protected void selfCheck() {
        // M3-12 枚举⇄int 常量逐值一致（int 保持字面量供等值比较，漂移在此拦截）
        assert Mode.values().length == 2 && Mode.TEXT.ordinal() == TEXT
                && Mode.PASSWORD.ordinal() == PASSWORD : "Mode 枚举序数须与旧 int 常量一致";
        // S-12 行高统一：输入建议候选行 = 32（原 36）
        assert ITEM_HEIGHT == 32 : "输入建议候选行高应为 32, got " + ITEM_HEIGHT;
        // S-10 时长 token：focus 状态过渡 = base 档（原 200）、hover/clear = fast 档
        assert anim.get("focus").getBaseDurationMs() == theme().getAnimBase()
                : "Input focus 时长应为 base 档, got " + anim.get("focus").getBaseDurationMs();
        assert anim.get("hover").getBaseDurationMs() == theme().getAnimFast()
                : "Input hover 时长应为 fast 档, got " + anim.get("hover").getBaseDurationMs();
        AstInput df = new AstInput("默认");
        // M3-14 无障碍基础：焦点目标（内层文本域）AccessibleName = placeholder；无 placeholder 不设
        assert "默认".equals(df.field.getAccessibleContext().getAccessibleName())
                : "AstInput accessibleName 应为 placeholder, got " + df.field.getAccessibleContext().getAccessibleName();
        AstInput noPh = new AstInput("");
        assert noPh.field.getAccessibleContext().getAccessibleName() == null
                : "空 placeholder 不应设置 accessibleName, got " + noPh.field.getAccessibleContext().getAccessibleName();
        assert df.getPreferredSize().height == 32 : "DEFAULT height 32, got " + df.getPreferredSize().height;
        AstInput lg = new AstInput("大");
        lg.setSize(AstInput.SIZE_LARGE);
        assert lg.getPreferredSize().height == 40 : "LARGE height 40, got " + lg.getPreferredSize().height;
        AstInput sm = new AstInput("小");
        sm.setSize(AstInput.SIZE_SMALL);
        assert sm.getPreferredSize().height == 28 : "SMALL height 28, got " + sm.getPreferredSize().height;
        // 最小高度不压缩（缺陷修复回归）：min.height == pref.height（父容器挤压路径失效）
        assert df.getMinimumSize().height == 32 : "DEFAULT min height 32, got " + df.getMinimumSize().height;
        assert lg.getMinimumSize().height == 40 : "LARGE min height 40, got " + lg.getMinimumSize().height;
        assert sm.getMinimumSize().height == 28 : "SMALL min height 28, got " + sm.getMinimumSize().height;
        boolean threw = false;
        try { sm.setSize(9); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "invalid tier must throw";

        // ---- 布局 T11：setSize(SizeTier) 统一入口（序数转发，与 int API 等价）----
        AstInput enumLg = new AstInput("枚举");
        enumLg.setSize(SizeTier.LARGE);
        assert enumLg.getPreferredSize().height == 40 : "枚举 LARGE 档高应 40, got " + enumLg.getPreferredSize().height;
        enumLg.setSize(SizeTier.DEFAULT);
        assert enumLg.getPreferredSize().height == 32 : "枚举 DEFAULT 档高应 32, got " + enumLg.getPreferredSize().height;

        // ---- S-5 高度档位统一 40/32/28：AstInput / AstButton / AstSelect 同档位等高，
        //      并排（GridLayout 同一行）时上下边缘对齐（基线对齐的布局前提）。 ----
        for (int t = 0; t < 3; t++) {
            AstInput in = new AstInput("对齐");
            in.setSize(t);
            AstButton bt = new AstButton("对齐");
            bt.setSize(t);
            AstSelect se = new AstSelect(new String[0]);
            se.setSize(t);
            int hIn = in.getPreferredSize().height;
            int hBt = bt.getPreferredSize().height;
            int hSe = se.getPreferredSize().height;
            assert hIn == hBt && hIn == hSe
                    : "S-5 同档位(" + t + ")应等高: Input=" + hIn + " Button=" + hBt + " Select=" + hSe;
            // 并排（FlowLayout 按各自首选高在行内垂直居中）时 y 相等 ⇔ 首选高等 ⇒ 上下边缘对齐
            JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            row.add(in); row.add(bt); row.add(se);
            int rowH = Math.max(hIn, Math.max(hBt, hSe));
            row.setSize(row.getPreferredSize().width, rowH);
            row.doLayout();
            assert in.getY() == bt.getY() && bt.getY() == se.getY()
                    : "S-5 并排（FlowLayout 垂直居中）应顶/底边缘对齐: y(in)=" + in.getY()
                      + " y(btn)=" + bt.getY() + " y(sel)=" + se.getY();
        }

        // ---- 文字带不裁下伸部（2026-11-27 用户实测缺陷修复）----
        // 内层 JTextField 的文字带 = field 高 − 上下空边距，且自带上沿起排（基线 = 带顶 + ascent）。
        // 修复前 TIER_VPAD 为定值 {10,8,6}：DEFAULT/SMALL 档留给文字的带仅 16px，小于微软雅黑 14px
        // 的行高 19px —— g/j/p/q/y 的下伸部被带底裁掉 1 行（LARGE 档 20px 带装 22px 行高同样不足）。
        // 契约（与字体无关的确定性口径）：文字带 = min(字体行高, 档位高)（带 = 行高即不可能裁字），
        // 余量全部落在上下内边距并均分（带在档位高度内垂直居中）。
        for (int t = 0; t < 3; t++) {
            AstInput ti = new AstInput("带高");
            ti.setSize(t);
            ti.setText("中文 gjpqy 测试 Tg");
            Dimension ps = ti.getPreferredSize();
            ti.setSize(Math.max(ps.width, 200), ps.height);
            ti.doLayout();
            Insets bi = ti.field.getInsets();
            int band = ti.field.getHeight() - bi.top - bi.bottom;
            int lineH = ti.field.getFontMetrics(ti.field.getFont()).getHeight();
            int expectBand = Math.min(lineH, tierHeight(t));
            assert band == expectBand
                    : "档位(" + t + ") 文字带 " + band + "px 应 = min(字体行高, 档位高) " + expectBand + "px（带 < 行高则下伸部被裁）";
            assert bi.top + bi.bottom == tierHeight(t) - expectBand
                    : "档位(" + t + ") 上下内边距之和应 = 档位高 − 文字带, top=" + bi.top + " bottom=" + bi.bottom;
            assert Math.abs(bi.top - bi.bottom) <= 1
                    : "档位(" + t + ") 文字带应垂直居中: insets top=" + bi.top + " bottom=" + bi.bottom;
        }

        // ---- 聚焦只变色不变宽（2026-11-27 用户实测缺陷修复）----
        // 修复前 focus 进度 > 0 即把描边切到 2px 并叠 4px α50 光环（内缘再占 2px）——点击/聚焦瞬间
        // 边框变粗。契约：任意 focus 进度下，左缘中点处恰 1 列边框墨、第 2 列即底色（宽度与
        // 未聚焦态相同，仅颜色自 controlBorder 插值到 focusInk）。
        {
            AstInput fi = new AstInput("聚焦");
            fi.setSize(260, 32);
            Color bg = theme().getFillBlank();
            for (float fp : new float[]{0.05f, 0.5f, 1f}) {
                fi.anim.setProgress("focus", fp);
                java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                        fi.getWidth(), fi.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics2D g2 = img.createGraphics();
                try { fi.paint(g2); } finally { g2.dispose(); }
                int edge = img.getRGB(0, 16), inner = img.getRGB(1, 16);
                assert (edge & 0xFFFFFF) != bg.getRGB()
                        : "focus=" + fp + " 左缘第 1 列应为边框墨, got " + Integer.toHexString(edge);
                assert inner == bg.getRGB()
                        : "focus=" + fp + " 聚焦描边应保持 1px（第 2 列应为底色）, got " + Integer.toHexString(inner)
                          + " bg=" + Integer.toHexString(bg.getRGB());
            }
            fi.anim.setProgress("focus", 0f);
        }

        // ---- 叶子悬停接力：清空钮移入即消失（2026-11-28 用户实测缺陷修复）----
        // JDK 8 轻量派发器把 MOUSE_EXITED 只发给上一个叶子、MOUSE_ENTERED 只发给新叶子，祖先不收
        // （Container.retargetMouseEnterExit）：光标自 field 移到 clearBtn 时 field 收 EXITED
        //（hovering=false → 清空钮淡出并失效），clearBtn 收 ENTERED 但无人向输入框转交——未聚焦时
        // 按钮在光标底下消失。契约：按真实派发语义（仅旧叶子 EXITED + 新叶子 ENTERED，祖先零事件）
        // 光标移到清空钮/眼睛钮/后缀图标/插槽组件上，hovering 保持、清空钮保持可见可交互；
        // 真正离开整只输入框（清空钮 EXITED 且无后继 ENTERED）才淡出。
        {
            final AstInput hr = new AstInput("接力");
            hr.setText("abc");
            final AstInput hpw = new AstInput("密码", AstInput.PASSWORD);
            hpw.setText("x");
            final AstInput hsf = new AstInput("图标");
            hsf.setText("x");
            hsf.setSuffixIcon(AstIcon.SETTING);
            final JButton slot = new JButton("插槽");
            final AstInput hsc = new AstInput("插槽");
            hsc.setText("x");
            hsc.setSuffixComponent(slot);
            final Throwable[] relayErr = {null};
            Animator.setAnimationsEnabled(false);   // 直接落终值：断言确定性（HoverFadeBehavior 自检同法）
            try {
                SwingUtilities.invokeAndWait(() -> {
                    for (AstInput t : new AstInput[]{hr, hpw, hsf, hsc}) { t.setSize(260, 32); t.doLayout(); t.east.doLayout(); }
                    long now = System.currentTimeMillis();
                    hr.field.dispatchEvent(new java.awt.event.MouseEvent(hr.field, java.awt.event.MouseEvent.MOUSE_ENTERED, now, 0, 10, 10, 0, false));
                    assert hr.hovering && hr.clearBtn.isInteractive() : "悬停 field 后清空钮应可见可交互";
                    // 真实派发：旧叶子（field）收 EXITED、新叶子（清空钮）收 ENTERED，输入框自身零事件
                    hr.field.dispatchEvent(new java.awt.event.MouseEvent(hr.field, java.awt.event.MouseEvent.MOUSE_EXITED, now, 0, 10, 10, 0, false));
                    hr.clearBtn.dispatchEvent(new java.awt.event.MouseEvent(hr.clearBtn, java.awt.event.MouseEvent.MOUSE_ENTERED, now, 0, 1, 1, 0, false));
                    assert hr.hovering : "光标移到清空钮上应保持悬停";
                    assert hr.clearBtn.isInteractive() && hr.clearBtn.contains(1, 1)
                            && hr.anim.getProgress("clear") > 0.99f
                            : "光标移到清空钮上按钮应保持可见可交互, alpha=" + hr.anim.getProgress("clear");
                    // 真正离开：清空钮收 EXITED 且无后继 ENTERED
                    hr.clearBtn.dispatchEvent(new java.awt.event.MouseEvent(hr.clearBtn, java.awt.event.MouseEvent.MOUSE_EXITED, now, 0, 1, 1, 0, false));
                    assert !hr.hovering && !hr.clearBtn.isInteractive() : "离开整只输入框后清空钮应淡出";
                    // 同族叶子：眼睛钮 / 后缀图标 / 用户插槽组件
                    hpw.eyeBtn.dispatchEvent(new java.awt.event.MouseEvent(hpw.eyeBtn, java.awt.event.MouseEvent.MOUSE_ENTERED, now, 0, 1, 1, 0, false));
                    assert hpw.hovering : "光标在眼睛钮上应保持悬停";
                    java.awt.Component icon = hsf.east.getComponentCount() > 1 ? hsf.east.getComponent(0) : null;
                    for (java.awt.Component c : hsf.east.getComponents()) if (c instanceof AstIcon) icon = c;
                    assert icon != null : "后缀图标应是 east 的子组件";
                    hsf.dispatchEvent(new java.awt.event.MouseEvent(hsf, java.awt.event.MouseEvent.MOUSE_ENTERED, now, 0, 1, 1, 0, false));
                    hsf.dispatchEvent(new java.awt.event.MouseEvent(hsf, java.awt.event.MouseEvent.MOUSE_EXITED, now, 0, 1, 1, 0, false));
                    icon.dispatchEvent(new java.awt.event.MouseEvent(icon, java.awt.event.MouseEvent.MOUSE_ENTERED, now, 0, 1, 1, 0, false));
                    assert hsf.hovering : "光标在后缀图标上应保持悬停";
                    slot.dispatchEvent(new java.awt.event.MouseEvent(slot, java.awt.event.MouseEvent.MOUSE_ENTERED, now, 0, 1, 1, 0, false));
                    assert hsc.hovering : "光标在插槽组件上应保持悬停";
                });
            } catch (Throwable t) { relayErr[0] = t; }
            finally { Animator.setAnimationsEnabled(true); }
            if (relayErr[0] != null) throw new RuntimeException(relayErr[0]);
        }

        // 密码模式：默认掩码，眼睛切换明文/掩码
        AstInput pw = new AstInput("请输入密码", AstInput.PASSWORD);
        pw.setText("secret123");
        assert "secret123".equals(pw.getText()) : "password getText";
        final JPasswordField pf = (JPasswordField) findTextComponent(pw);
        assert pf.getEchoChar() != 0 : "masked by default, echo=" + pf.getEchoChar();
        final Throwable[] pwErr = {null};
        try {
            SwingUtilities.invokeAndWait(() -> eyeClickForTest(pw));
            assert pf.getEchoChar() == 0 : "eye toggle should show plaintext";
            SwingUtilities.invokeAndWait(() -> eyeClickForTest(pw));
            assert pf.getEchoChar() != 0 : "eye toggle should mask again";
        } catch (Throwable t) { pwErr[0] = t; }
        if (pwErr[0] != null) throw new RuntimeException(pwErr[0]);

        AstInput in = new AstInput("占位符");
        assert in.getText().isEmpty() : "initial text empty";
        in.setText("hello");
        assert "hello".equals(in.getText()) : "setText works";
        // hover 触发清空按钮淡入 → 可交互 → 点击清空（Animator 走 EDT）
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(() -> {
                in.setSize(260, 40);
                in.doLayout();
                in.dispatchEvent(new java.awt.event.MouseEvent(in, java.awt.event.MouseEvent.MOUSE_ENTERED,
                        System.currentTimeMillis(), 0, 10, 10, 0, false));
            });
            AwaitUtil.edtAwait(() -> !in.anim.get("clear").isRunning() && in.anim.getProgress("clear") > 0.99f, 3000, "input clear button revealed (hover settled, syncClear done)");
            SwingUtilities.invokeAndWait(() -> clearBtnClickForTest(in));
            Thread.sleep(50);
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        assert in.getText().isEmpty() : "clear button click should clear text, got: " + in.getText();

        // 前后缀图标
        AstInput pi = new AstInput("搜索");
        pi.setPrefixIcon(AstIcon.SEARCH);
        assert countAstIcons(pi) == 1 : "prefix icon added, count=" + countAstIcons(pi);
        AstInput si = new AstInput("");
        si.setText("x");
        si.setSuffixIcon(AstIcon.SETTING);
        assert countAstIcons(si) == 1 : "suffix icon added, count=" + countAstIcons(si);
        // 重复设置不叠加
        pi.setPrefixIcon(AstIcon.USER);
        assert countAstIcons(pi) == 1 : "prefix icon replaced, count=" + countAstIcons(pi);

        // 复合型：前缀/后缀元素
        AstInput cp = new AstInput("复合型");
        JLabel pre = new JLabel("Http://");
        JLabel suf = new JLabel(".com");
        cp.setPrefixComponent(pre);
        cp.setSuffixComponent(suf);
        java.util.List<Component> westKids = java.util.Arrays.asList(cp.west.getComponents());
        assert westKids.contains(pre) : "prefix component placed in west";
        java.util.List<Component> eastKids = java.util.Arrays.asList(cp.east.getComponents());
        assert eastKids.contains(suf) : "suffix component placed in east";

        // 最大长度限制 + 字数统计
        AstInput ml = new AstInput("限制");
        ml.setMaxLength(5);
        ml.setText("123456789");
        assert ml.getText().length() == 5 : "max length enforced, got len=" + ml.getText().length();
        assert ml.getText().equals("12345") : "truncated to exactly max, got=" + ml.getText();
        ml.setText("");
        ml.setText("abcde");
        assert ml.getText().equals("abcde") : "exact max length allowed, got=" + ml.getText();
        assert ml.counterVisible : "counter visible when maxLength>0";
        // 超过上限的选择性删除仍放行
        ml.setText("abcde");
        ml.field.setSelectionStart(0); ml.field.setSelectionEnd(2); // 选中 "ab"
        ml.setText(""); // 触发 replace(0,2,"") —— 删除不被拦截
        assert ml.getText().isEmpty() : "deletion not blocked by max-length filter";

        // 输入建议：过滤 + 选择回填（不依赖浮层渲染）
        AstInput sg = new AstInput("建议");
        sg.setSuggestions("apple", "apricot", "banana", "cherry");
        assert sg.suggestionsEnabled : "suggestions enabled after setSuggestions";
        sg.setText("ap");
        List<String> filtered = sg.computeFiltered();
        assert filtered.size() == 2 : "filter 'ap' -> 2, got " + filtered.size();
        assert filtered.contains("apple") && filtered.contains("apricot") : "filter content wrong: " + filtered;
        sg.setText("");
        List<String> all = sg.computeFiltered();
        assert all.size() == 4 : "empty input -> all suggestions, got " + all.size();
        sg.chooseSuggestion("banana");
        assert sg.getText().equals("banana") : "chooseSuggestion sets text, got=" + sg.getText();

        // 输入建议：浮层展示 + 点击回填（真实窗口 + AnimatedPopup）
        final Throwable[] sgErr = {null};
        try {
            SwingUtilities.invokeAndWait(() -> {
                JFrame f = new JFrame();
                f.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
                AstInput si2 = new AstInput("建议");
                si2.setSuggestions("one", "two", "three");
                si2.setShowSuggestionsOnFocus(true);
                f.add(si2);
                f.setSize(300, 80);
                f.setVisible(true);
                si2.showSuggestionsNow();
                assert si2.suggestionPopup.getParent() != null : "suggestion popup should be shown";
                assert si2.suggestionItemsPanel.getComponentCount() == 3
                        : "popup should list 3 items, got " + si2.suggestionItemsPanel.getComponentCount();
                Component item = si2.suggestionItemsPanel.getComponent(0);
                item.dispatchEvent(new MouseEvent(item, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0,
                        item.getWidth() / 2, item.getHeight() / 2, 1, false));
                assert si2.getText().equals("one") : "click suggestion should set text, got=" + si2.getText();
                // 同步隐藏：setVisible→hidePopup 立即卸载 AWT 监听、停止 openAnim，避免 185ms Timer 让 JVM 不退出
                si2.suggestionPopup.setVisible(false);
                f.dispose();
            });
        } catch (Throwable t) { sgErr[0] = t; }
        if (sgErr[0] != null) throw new RuntimeException(sgErr[0]);

        // FormValueProvider 取值契约
        AstInput fb = new AstInput("占位");
        fb.setText("hello");
        assert fb.getFormValue().equals("hello") : "AstInput.getFormValue";
        fb.setFormValue("world");
        assert fb.getFormValue().equals("world") : "AstInput.setFormValue";

        // 对比度：文字 vs 背景
        assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "input text on bg");
        assertContrast(theme().getTextRegular(), theme().getFillBlank(), "input counter");

        // ---- 双主题非文字对比度矩阵（WCAG 1.4.11 ≥3.0）：焦点描边 + invalid 描边（对绘制实际使用的色断言）----
        // 1px 描边（宽度与未聚焦态相同）即焦点状态的图形载体；
        // 底色 hover 时 lerp(fillBlank→fillBase)，最不利相邻面取 fillBase。
        // 禁用描边 #E4E7ED：WCAG 1.4.11 豁免禁用控件，不断言。
        String savedInputBorderTheme = theme().getName();
        try {
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(focusInk(), theme().getFillBase(), tn + " AstInput 焦点描边 on fillBase 底", 3.0f);
                assertContrast(focusInk(), theme().getFillBlank(), tn + " AstInput 焦点描边 on 白底", 3.0f);
                assertContrast(invalidInk(), theme().getFillBase(), tn + " AstInput invalid 描边 on fillBase 底", 3.0f);
                // Wave3 ⑥ N1：默认描边（controlBorder token）+ B2 addon 分隔线（对 fillBase 派生）
                assertContrast(theme().getControlBorder(), theme().getFillBlank(),
                        tn + " AstInput 默认描边 on 白底 (1.4.11)", 3.0f);
                assertContrast(addonSeparatorInk(), theme().getFillBase(),
                        tn + " AstInput addon 分隔线 on fillBase 底 (1.4.11)", 3.0f);
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedInputBorderTheme);
        }
        assert savedInputBorderTheme.equals(theme().getName()) : "AstInput 非文字矩阵后主题现场应恢复";

        // ---- S-1 回归：前/后缀/眼睛图标墨 token 化 ----
        // 1) light 零变化证据：element-light 下 iconInk/iconHoverInk 与旧硬编码逐位一致
        String savedInputIconTheme = theme().getName();
        try {
            org.swelement.core.theme.ThemeManager.setCurrent("element-light");
            assert iconInk().getRGB() == new Color(0x606266).getRGB()
                    : "light 图标墨必须与旧硬编码 #606266 逐位一致, got " + iconInk();
            assert iconHoverInk().getRGB() == new Color(0x303133).getRGB()
                    : "light 图标 hover 墨必须与旧硬编码 #303133 逐位一致, got " + iconHoverInk();
            // 2) 全主题对比度：图标墨对字段底 fillBlank ≥ 4.5:1
            for (String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                assertContrast(iconInk(), theme().getFillBlank(), tn + " AstInput 图标墨");
                assertContrast(iconHoverInk(), theme().getFillBlank(), tn + " AstInput 图标 hover 墨");
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedInputIconTheme);
        }
        assert savedInputIconTheme.equals(theme().getName()) : "AstInput 图标矩阵后主题现场应恢复";
        // 3) dark 离屏渲染：密码框眼睛图标实际以派生墨绘制（扫描出 iconInk 系像素）
        final Throwable[] iconErr = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    String savedDark = AstInput.this.theme().getName();
                    try {
                        org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
                        AstInput pin = new AstInput("密码", AstInput.PASSWORD);
                        pin.setSize(pin.getPreferredSize());
                        pin.doLayout(); // 离屏不走布局：须显式递归排布子组件（east→eyeBtn→eyeIcon 才有 bounds）
                        java.util.Queue<Component> lq = new java.util.LinkedList<Component>();
                        lq.add(pin);
                        while (!lq.isEmpty()) {
                            Component lc = lq.poll();
                            if (lc instanceof Container) {
                                ((Container) lc).doLayout();
                                for (Component lcc : ((Container) lc).getComponents()) lq.add(lcc);
                            } else if (lc instanceof JComponent) {
                                lc.setSize(lc.getPreferredSize());
                            }
                        }
                        java.awt.image.BufferedImage pimg = new java.awt.image.BufferedImage(
                                pin.getWidth(), pin.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        Graphics2D pg = pimg.createGraphics();
                        try { pin.paint(pg); } finally { pg.dispose(); }
                        Color ink = pin.iconInk();
                        assert pin.eyeIcon.getColor().equals(ink)
                                : "dark 眼睛图标墨应为 iconInk() 派生值, got " + pin.eyeIcon.getColor();
                        int hits = 0;
                        for (int y = 0; y < pimg.getHeight(); y++)
                            for (int x = 0; x < pimg.getWidth(); x++) {
                                Color p = new Color(pimg.getRGB(x, y));
                                int d = Math.abs(p.getRed() - ink.getRed())
                                        + Math.abs(p.getGreen() - ink.getGreen())
                                        + Math.abs(p.getBlue() - ink.getBlue());
                                if (d <= 60) hits++; // 16px 抗锯齿图标：核心笔画邻近带即可判别
                            }
                        assert hits > 2 : "dark 眼睛图标应以派生墨绘制, hits=" + hits + " ink=" + ink;
                        // dark 图标墨为浅色（不再残留深色时代硬编码 #606266）
                        assert org.swelement.core.ElementTheme.luminance(ink) > 0.5f
                                : "dark 图标墨应为浅色, luminance=" + org.swelement.core.ElementTheme.luminance(ink);
                    } finally {
                        org.swelement.core.theme.ThemeManager.setCurrent(savedDark);
                    }
                } catch (Throwable t) { iconErr[0] = t; }
            }});
        } catch (Throwable t) { iconErr[0] = t; }
        if (iconErr[0] != null) throw new RuntimeException(iconErr[0]);

        // ---- 禁用描边 token 化回归（缺陷：禁用边框硬编码 light 字面值 #E4E7ED，
        //      dark 下成为刺眼浅边框。WCAG 1.4.11 豁免禁用控件的对比度，
        //      但豁免 ≠ 允许色值错误：dark 下描边必须走 borderLight token）----
        final Throwable[] disErr = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    String savedDark = AstInput.this.theme().getName();
                    try {
                        org.swelement.core.theme.ThemeManager.setCurrent("element-dark");
                        AstInput din = new AstInput("禁用");
                        din.setSize(din.getPreferredSize());
                        din.setEnabled(false);   // 探针对象：禁用态描边
                        java.awt.image.BufferedImage dimg = new java.awt.image.BufferedImage(
                                din.getWidth(), din.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        Graphics2D dg = dimg.createGraphics();
                        try { din.paint(dg); } finally { dg.dispose(); }
                        Color expBorder = AstInput.this.theme().getBorderLight();
                        // 左缘中点探针：圆角矩形直线段描边落在 x=0..2（含半像素覆盖）
                        Color best = null;
                        int bestD = Integer.MAX_VALUE;
                        for (int x = 0; x <= 2; x++) {
                            Color p = new Color(dimg.getRGB(x, din.getHeight() / 2), true);
                            if (p.getAlpha() < 60) continue;
                            int d = Math.abs(p.getRed() - expBorder.getRed())
                                    + Math.abs(p.getGreen() - expBorder.getGreen())
                                    + Math.abs(p.getBlue() - expBorder.getBlue());
                            if (d < bestD) { bestD = d; best = p; }
                        }
                        assert best != null && bestD <= 30
                                : "dark 禁用描边应为 borderLight(" + expBorder + "), got "
                                  + (best == null ? "无边框墨" : best.toString());
                    } finally {
                        org.swelement.core.theme.ThemeManager.setCurrent(savedDark);
                    }
                } catch (Throwable t) { disErr[0] = t; }
            }});
        } catch (Throwable t) { disErr[0] = t; }
        if (disErr[0] != null) throw new RuntimeException(disErr[0]);

        // ---- 边框四边等厚（用户实测：下/右边比上/左边厚——半像素几何缺陷）----
        // 整数原点 Shape + 1px 居中笔画：左/上路径在 0 上被裁一半（墨量 ~50%），
        // 右/下在 w-1 上 AA 分摊到两列（两列合计 ~100%）。0.5f 几何修复后笔画整落
        // 单像素行/列，四边墨量对称。探针：白底预填画布 + 组件直边中段外缘 2px 条带
        // 墨量和（对白底色距），断言左右/上下对称（±25%）。
        {
            final Throwable[] bsErr = {null};
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        AstInput bi = new AstInput("对称");
                        bi.setSize(160, 32);
                        java.awt.image.BufferedImage bimg = new java.awt.image.BufferedImage(
                                160, 32, java.awt.image.BufferedImage.TYPE_INT_RGB);
                        Graphics2D bg2 = bimg.createGraphics();
                        bg2.setColor(java.awt.Color.WHITE);
                        bg2.fillRect(0, 0, 160, 32);
                        try { bi.paint(bg2); } finally { bg2.dispose(); }
                        double left = inkWeight(bimg, 0, 2, 8, 24, java.awt.Color.WHITE);      // 左直边中段外缘 2 列
                        double right = inkWeight(bimg, 158, 160, 8, 24, java.awt.Color.WHITE);
                        double top = inkWeight(bimg, 60, 100, 0, 2, java.awt.Color.WHITE);    // 上直边中段外缘 2 行
                        double bottom = inkWeight(bimg, 60, 100, 30, 32, java.awt.Color.WHITE);
                        assert Math.abs(left - right) <= Math.max(left, right) * 0.25
                                : "左右描边应等厚, left=" + left + " right=" + right;
                        assert Math.abs(top - bottom) <= Math.max(top, bottom) * 0.25
                                : "上下描边应等厚, top=" + top + " bottom=" + bottom;
                    } catch (Throwable t) { bsErr[0] = t; }
                }});
            } catch (Throwable t) { bsErr[0] = t; }
            if (bsErr[0] != null) throw new RuntimeException(bsErr[0]);
        }

        // ---- 前后置内容（prepend/append addon）：首选宽增加 / field x 偏移 / 像素可见 / 对比度 ----
        {
            final Throwable[] addonErr = {null};
            try {
                SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    try {
                        AstInput base = new AstInput("站点");
                        base.setColumns(12);
                        int w0 = base.getPreferredSize().width;
                        int sm = base.theme().getSpaceSm();
                        AstInput ad = new AstInput("站点");
                        ad.setColumns(12);
                        ad.setPrepend("https://");
                        int expPre = ad.getFontMetrics(ad.tierFont(ad.tier)).stringWidth("https://") + 2 * sm;
                        assert ad.getPreferredSize().width == w0 + expPre
                                : "前置块应加宽首选尺寸: " + ad.getPreferredSize().width + " vs " + (w0 + expPre);
                        ad.setAppend(".com");
                        int expApp = ad.getFontMetrics(ad.tierFont(ad.tier)).stringWidth(".com") + 2 * sm;
                        assert ad.getPreferredSize().width == w0 + expPre + expApp
                                : "后置块应继续加宽首选尺寸, got " + ad.getPreferredSize().width;
                        ad.setPrepend(null);
                        assert ad.getPreferredSize().width == w0 + expApp
                                : "null 前置应清除占位, got " + ad.getPreferredSize().width;
                        ad.setAppend(null);
                        assert ad.getPreferredSize().width == w0
                                : "null 后置应清除占位, got " + ad.getPreferredSize().width;
                        // 内嵌 field 的 x 偏移须跳过前置区（空边框 insets → BorderLayout 平移）
                        ad.setPrepend("https://");
                        Dimension ps = ad.getPreferredSize();
                        ad.setSize(ps.width, ps.height);
                        ad.doLayout();
                        JTextComponent tc = findTextComponent(ad);
                        assert tc.getX() == expPre
                                : "内嵌 field x 应跳过前置区 " + expPre + ", got " + tc.getX();
                        // 离屏绘制：不抛异常 + 前置色块像素可见（fillBase 底 + textRegular 字）
                        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                                ps.width, ps.height, java.awt.image.BufferedImage.TYPE_INT_RGB);
                        Graphics2D ag = img.createGraphics();
                        ag.setColor(java.awt.Color.WHITE);
                        ag.fillRect(0, 0, ps.width, ps.height);
                        try { ad.paint(ag); } finally { ag.dispose(); }
                        Color blockBg = new Color(img.getRGB(sm, 3));   // 前置块内、文字带上方：纯块底
                        Color expFill = ad.theme().getFillBase();
                        int dBg = Math.abs(blockBg.getRed() - expFill.getRed())
                                + Math.abs(blockBg.getGreen() - expFill.getGreen())
                                + Math.abs(blockBg.getBlue() - expFill.getBlue());
                        assert dBg <= 30 : "前置块底色应为 fillBase(" + expFill + "), got " + blockBg;
                        Color ink = ad.theme().getTextRegular();
                        int hits = 0;
                        for (int y = 4; y < ps.height - 4; y++)
                            for (int x = 1; x < 1 + expPre; x++) {
                                Color p = new Color(img.getRGB(x, y));
                                int d = Math.abs(p.getRed() - ink.getRed())
                                        + Math.abs(p.getGreen() - ink.getGreen())
                                        + Math.abs(p.getBlue() - ink.getBlue());
                                if (d <= 60) hits++;   // 抗锯齿文字：核心笔画邻近带即可判别
                            }
                        assert hits > 2 : "前置块文字应以 textRegular 绘制, hits=" + hits + " ink=" + ink;
                        // 对比度（双主题）：addon 文字 on fillBase ≥ 4.5:1（WCAG AA）
                        String savedAddonTheme = AstInput.this.theme().getName();
                        try {
                            for (String tn : new String[]{"element-light", "element-dark"}) {
                                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                                AstInput.this.assertContrast(AstInput.this.theme().getTextRegular(),
                                        AstInput.this.theme().getFillBase(),
                                        tn + " AstInput 前后置块文字 on fillBase");
                            }
                        } finally {
                            org.swelement.core.theme.ThemeManager.setCurrent(savedAddonTheme);
                        }
                        assert savedAddonTheme.equals(AstInput.this.theme().getName())
                                : "前后置对比度矩阵后主题现场应恢复";
                    } catch (Throwable t) { addonErr[0] = t; }
                }});
            } catch (Throwable t) { addonErr[0] = t; }
            if (addonErr[0] != null) throw new RuntimeException(addonErr[0]);
        }

        // 批二（2026-11-05）：addChangeListener + setValidator
        final Throwable[] b2Err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                JFrame bf = new JFrame("b2-input"); bf.setSize(300, 150);
                AstInput bi = new AstInput("");
                final java.util.List<String> got = new java.util.ArrayList<String>();
                final java.util.function.Consumer<String> cl = new java.util.function.Consumer<String>() {
                    public void accept(String s) { got.add(s); }
                };
                bi.addChangeListener(cl);
                bf.add(bi); bf.setVisible(true);
                try {
                    bi.setText("ab");            // 程序 set → 触发（Document 整文替换语义，同值也发事件）
                    assert got.size() == 1 && got.get(0).equals("ab")
                            : "变更监听应 [ab], got " + got;
                    got.clear();
                    // 校验器：程序 validateNow + 红时改字即时复验
                    bi.setValidator(new java.util.function.Function<String, String>() {
                        public String apply(String s) { return s.isEmpty() ? "不能为空" : null; }
                    });
                    bi.setText("");              // 空 → validateNow 失败
                    assert !bi.validateNow() && "不能为空".equals(bi.getValidationError())
                            : "validateNow 失败应带回错误消息";
                    bi.setText("ok");            // 红时改字 → 即时复验消红
                    assert bi.getValidationError() == null
                            : "改字应即时复验消红, got " + bi.getValidationError();
                    assert bi.validateNow() : "合法值应通过";
                    assert got.size() == 2 && got.get(1).equals("ok")
                            : "后续两次 set 应触发, got " + got;
                    bi.removeChangeListener(cl);
                    bi.setText("x");
                    assert got.size() == 2 : "remove 后不再触发, got " + got;
                    boolean b2T = false;
                    try { bi.addChangeListener(null); } catch (IllegalArgumentException e) { b2T = true; }
                    assert b2T : "null 监听应 IAE";
                } finally { bf.dispose(); }
            } catch (Throwable t) { b2Err[0] = t; }
        }}); } catch (Throwable t) { b2Err[0] = t; }
        if (b2Err[0] != null) throw new RuntimeException(b2Err[0]);

        // ---- A1：焦点直达 + 回车提交 ----
        final Throwable[] a1err = {null};
        final javax.swing.JFrame[] a1f = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            javax.swing.JFrame f = new javax.swing.JFrame("A1 focus");
            f.setSize(400, 120); f.setLayout(new java.awt.FlowLayout());
            AstInput a1in = new AstInput("A1");
            f.add(a1in); f.setVisible(true);
            a1f[0] = f;
            // ① requestFocusInWindow → 内层 field 获焦、外层非焦点宿主
            a1in.requestFocusInWindow();
        }}); } catch (Throwable t) { a1err[0] = t; }
        if (a1err[0] != null) throw new RuntimeException(a1err[0]);
        // 焦点授予是异步的（原生窗口获焦事件排队），非 EDT 条件等待至内层获焦（EDT 空闲可派发）
        AwaitUtil.edtAwait(() -> a1Inner((AstInput) ((java.awt.Container) a1f[0].getContentPane())
                .getComponent(0)).isFocusOwner(), 3000, "requestFocusInWindow 应直达内层 field（等待授予）");
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            AstInput a1in = (AstInput) ((java.awt.Container) a1f[0].getContentPane()).getComponent(0);
            javax.swing.text.JTextComponent tc = a1Inner(a1in);
            assert tc.isFocusOwner() : "requestFocusInWindow 应直达内层 field";
            // 外层已覆写 isFocusOwner 镜像内层（§4.1 配方），真实焦点宿主经 KFM 查询
            assert java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() != a1in
                    : "外层不应成为焦点宿主";
            assert a1in.hasFocus() : "hasFocus() 应镜像内层";
        }}); } catch (Throwable t) { a1err[0] = t; }
        if (a1err[0] != null) throw new RuntimeException(a1err[0]);
        // ②③④ 用 try/finally 包裹：任一断言失败也要 dispose 窗体（可见窗体会挂住 EDT 非守护线程）
        try {
            // ② Tab 停靠点：外层不在循环、内层在（FocusTraversalPolicy 离屏推导；
            //    焦点循环根是窗体本身——contentPane 非循环根，其 getFocusTraversalPolicy() 为 null）
            {
                java.awt.Container cycleRoot = a1f[0];
                java.awt.FocusTraversalPolicy p = cycleRoot.getFocusTraversalPolicy();
                java.util.Set<java.awt.Component> fwd = new java.util.HashSet<java.awt.Component>();
                java.awt.Component c = p.getDefaultComponent(cycleRoot);
                for (int i = 0; i < 24 && c != null; i++) {
                    fwd.add(c);
                    c = p.getComponentAfter(cycleRoot, c);
                }
                AstInput a1in = (AstInput) ((java.awt.Container) a1f[0].getContentPane()).getComponent(0);
                assert !fwd.contains(a1in) : "外层容器不应是 Tab 停靠点";
                assert fwd.contains(a1Inner(a1in)) : "内层 field 应是 Tab 停靠点";
            }
            // ③ 回车提交
            {
                AstInput a1in = (AstInput) ((java.awt.Container) a1f[0].getContentPane()).getComponent(0);
                final int[] fired = {0};
                ActionListener l = new ActionListener() { public void actionPerformed(ActionEvent e) { fired[0]++;
                    assert e.getSource() == a1in : "ActionEvent 源应为 AstInput"; }};
                a1in.addActionListener(l);
                boolean threwNull = false;
                try { a1in.addActionListener(null); } catch (IllegalArgumentException e) { threwNull = true; }
                assert threwNull : "addActionListener(null) 应 IAE";
                // Enter→ActionEvent 是内层 field 的 WHEN_FOCUSED 绑定：事件须投递到焦点宿主（field），非窗体
                a1PressEnter(a1Inner(a1in));
                AwaitUtil.edtAwait(() -> fired[0] == 1, 3000, "A1 ENTER 触发一次 action");
                a1in.removeActionListener(l);
                final int before = fired[0];
                a1PressEnter(a1Inner(a1in));
                try { Thread.sleep(250); } catch (InterruptedException ignore) {}
                assert fired[0] == before : "remove 后不应再回调";
            }
            // ④ 点击外层装饰区（非 field 区域）→ 聚焦 field。判别力前提：先让焦点不在 field 上
            //    （否则断言恒真）——加锚点按钮夺走焦点，确认失焦后再投点外层左上角 padding，
            //    mousePressed 转发不存在时焦点应仍停在锚点（edtAwait 超时即失败）
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                javax.swing.JButton btn = new javax.swing.JButton("锚");
                ((java.awt.Container) a1f[0].getContentPane()).add(btn);
                ((java.awt.Container) a1f[0].getContentPane()).revalidate();
                btn.requestFocusInWindow();
            }}); } catch (Throwable t) { a1err[0] = t; }
            if (a1err[0] != null) throw new RuntimeException(a1err[0]);
            {
                AstInput a1in = (AstInput) ((java.awt.Container) a1f[0].getContentPane()).getComponent(0);
                AwaitUtil.edtAwait(() -> !a1Inner(a1in).isFocusOwner(), 3000,
                        "④ 前置失败：锚点按钮未能取走焦点（field 仍持有）");
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    a1in.dispatchEvent(new MouseEvent(a1in, MouseEvent.MOUSE_PRESSED,
                            System.currentTimeMillis(), 0, 2, 2, 1, false, MouseEvent.BUTTON1));
                }}); } catch (Throwable t) { a1err[0] = t; }
                AwaitUtil.edtAwait(() -> a1Inner(a1in).isFocusOwner(), 3000, "点击外层装饰区应聚焦内层 field");
                assert a1Inner(a1in).isFocusOwner() : "点击外层装饰区应聚焦内层 field";
            }
            // ⑤ 建议弹层高亮期 ENTER=选建议，action 通道不触发（A1 负断言：既有 keyListener 已 consume）
            {
                final AstInput sg2 = new AstInput("建议");
                sg2.setSuggestions("one", "two", "three");
                sg2.setShowSuggestionsOnFocus(true);
                final int[] fired5 = {0};
                final ActionListener l5 = e -> fired5[0]++;
                sg2.addActionListener(l5);
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    ((java.awt.Container) a1f[0].getContentPane()).add(sg2);
                    ((java.awt.Container) a1f[0].getContentPane()).revalidate();
                    sg2.requestFocusInWindow();   // 五件套直达内层 → focusGained → invokeLater(refreshSuggestions)
                }}); } catch (Throwable t) { a1err[0] = t; }
                if (a1err[0] != null) throw new RuntimeException(a1err[0]);
                final javax.swing.text.JTextComponent tc5 = a1Inner(sg2);
                AwaitUtil.edtAwait(() -> tc5.isFocusOwner()
                        && sg2.suggestionPopup != null && sg2.suggestionPopup.getParent() != null,
                        3000, "⑤ 聚焦后建议浮层应展开");
                // DOWN 高亮首项 → ENTER 应选建议（文本回填），且 action 不触发（fired5==0）
                java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(
                        new KeyEvent(tc5, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0,
                                KeyEvent.VK_DOWN, KeyEvent.CHAR_UNDEFINED));
                a1PressEnter(tc5);
                assert "one".equals(sg2.getText())
                        : "⑤ ENTER 应选中高亮建议 one, got=" + sg2.getText();
                assert fired5[0] == 0
                        : "弹层高亮期选建议不应触发 actionListeners, fired=" + fired5[0];
                // 同步隐藏浮层（停 openAnim Timer，避免 185ms Timer 挂住 JVM——同上方浮层用例既有处理）
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    if (sg2.suggestionPopup != null) sg2.suggestionPopup.setVisible(false);
                }}); } catch (Throwable ignore) {}
            }
            // ⑥ 真实按键回归钉（A1 修复轮）：内层 notify-field-accept 仅在有存活提交监听时启用——
            //    无监听：Enter 不被内层吞，落回 JRootPane 默认按钮（Swing 原语义「有人听才吞」）；
            //    有监听：同一 Enter 仅回调监听器、默认按钮不再触发。双向都钉（③ 只覆盖有监听半边）。
            {
                final int[] defPress = {0};
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    javax.swing.JButton ok = new javax.swing.JButton("默认");
                    ok.addActionListener(new ActionListener() { public void actionPerformed(ActionEvent e) { defPress[0]++; }});
                    ((java.awt.Container) a1f[0].getContentPane()).add(ok);
                    ((java.awt.Container) a1f[0].getContentPane()).revalidate();
                    a1f[0].getRootPane().setDefaultButton(ok);
                    ((AstInput) ((java.awt.Container) a1f[0].getContentPane()).getComponent(0)).requestFocusInWindow();
                }}); } catch (Throwable t) { a1err[0] = t; }
                if (a1err[0] != null) throw new RuntimeException(a1err[0]);
                final AstInput a6 = (AstInput) ((java.awt.Container) a1f[0].getContentPane()).getComponent(0);
                AwaitUtil.edtAwait(() -> a1Inner(a6).isFocusOwner(), 3000, "⑥ 前置：内层 field 获焦");
                // (a) 无存活监听 → Enter 落回默认按钮恰一次
                a1PressEnter(a1Inner(a6));
                AwaitUtil.edtAwait(() -> defPress[0] == 1, 3000,
                        "⑥a 无提交监听时 ENTER 应落回 JRootPane 默认按钮（内层不得吞 Enter）");
                // (b) 注册监听 → 同一 Enter 仅回调监听器，默认按钮计数不变
                final int[] fired6 = {0};
                final ActionListener l6 = e -> fired6[0]++;
                a6.addActionListener(l6);
                a1PressEnter(a1Inner(a6));
                AwaitUtil.edtAwait(() -> fired6[0] == 1, 3000, "⑥b 有提交监听时 ENTER 应回调监听器");
                try { Thread.sleep(250); } catch (InterruptedException ignore) {}
                assert fired6[0] == 1 : "⑥b ENTER 应恰回调一次, got " + fired6[0];
                assert defPress[0] == 1 : "⑥b 有监听期 ENTER 由监听器消费，默认按钮不应再触发, got " + defPress[0];
                a6.removeActionListener(l6);
                // (c) 注销后恢复不吞：Enter 再次落回默认按钮
                a1PressEnter(a1Inner(a6));
                AwaitUtil.edtAwait(() -> defPress[0] == 2, 3000, "⑥c 注销监听后 ENTER 应重新落回默认按钮");
                assert fired6[0] == 1 : "⑥c 注销后监听器不应再回调, got " + fired6[0];
                // (d) Swing 契约「Enter 与 postActionEvent 同一出口」：程序 postActionEvent 应达外层监听
                //     （库内 AstFilterBar 自检与下游代码以 postActionEvent 等价 Enter——出口不得与绑定解耦）
                final int[] fired6d = {0};
                final ActionListener l6d = e -> fired6d[0]++;
                a6.addActionListener(l6d);
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    ((javax.swing.JTextField) a1Inner(a6)).postActionEvent();
                }}); } catch (Throwable t) { a1err[0] = t; }
                if (a1err[0] != null) throw new RuntimeException(a1err[0]);
                assert fired6d[0] == 1 : "⑥d 内层 postActionEvent 应恰达外层提交监听一次, got " + fired6d[0];
                a6.removeActionListener(l6d);
                // (e) 下游 A1 前 workaround 形态（ActionListener 直挂内层 field）：真实 Enter 照常回调并消费
                //     （原生「有人听才吞」——直挂监听同样算「有人听」），默认按钮计数不变
                final int[] direct6 = {0};
                final ActionListener l6e = new ActionListener() { public void actionPerformed(ActionEvent e) { direct6[0]++; }};
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    ((javax.swing.JTextField) a1Inner(a6)).addActionListener(l6e);
                }}); } catch (Throwable t) { a1err[0] = t; }
                if (a1err[0] != null) throw new RuntimeException(a1err[0]);
                a1PressEnter(a1Inner(a6));
                AwaitUtil.edtAwait(() -> direct6[0] == 1, 3000, "⑥e 直挂内层 field 的监听应收到真实 ENTER（下游兼容）");
                try { Thread.sleep(250); } catch (InterruptedException ignore) {}
                assert defPress[0] == 2 : "⑥e 直挂监听存在时 ENTER 应被内层消费，默认按钮不应触发, got " + defPress[0];
                try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                    ((javax.swing.JTextField) a1Inner(a6)).removeActionListener(l6e);
                }}); } catch (Throwable t) { a1err[0] = t; }
                if (a1err[0] != null) throw new RuntimeException(a1err[0]);
            }
        } finally {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() { a1f[0].dispose(); }}); }
            catch (Throwable ignore) {}
        }

        // ---- W12-T1（2026-11-15）：setEditable/isEditable——转发内层 field；
        //      禁编态真实键入不落字（dispatchEvent 直派 KEY_TYPED，真窗焦点授予前置）----
        final Throwable[] w12EditErr = {null};
        final javax.swing.JFrame[] w12EditF = {null};
        final AstInput[] w12EditIn = {null};
        try {
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                javax.swing.JFrame f = new javax.swing.JFrame("T1 editable");
                f.setSize(400, 120); f.setLayout(new java.awt.FlowLayout());
                AstInput ein = new AstInput("T1 编辑");
                f.add(ein); f.setVisible(true);
                w12EditF[0] = f; w12EditIn[0] = ein;
                ein.requestFocusInWindow();
            }}); } catch (Throwable t) { w12EditErr[0] = t; }
            if (w12EditErr[0] != null) throw new RuntimeException(w12EditErr[0]);
            final javax.swing.text.JTextComponent w12EditField = a1Inner(w12EditIn[0]);
            AwaitUtil.edtAwait(() -> w12EditField.isFocusOwner(), 3000,
                    "W12-T1 前置：内层 field 获焦");
            // ① 可编态：KEY_TYPED 直派 → 落字（判别力前提：直派输入通道本征有效）
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                w12EditField.dispatchEvent(new KeyEvent(w12EditField, KeyEvent.KEY_TYPED,
                        System.currentTimeMillis(), 0, KeyEvent.VK_UNDEFINED, 'x'));
            }}); } catch (Throwable t) { w12EditErr[0] = t; }
            if (w12EditErr[0] != null) throw new RuntimeException(w12EditErr[0]);
            assert "x".equals(w12EditIn[0].getText())
                    : "W12-T1 可编态 KEY_TYPED 应落字, got '" + w12EditIn[0].getText() + "'";
            // ② 禁编：isEditable==false 且 KEY_TYPED 不落字
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                w12EditIn[0].setEditable(false);
                w12EditField.dispatchEvent(new KeyEvent(w12EditField, KeyEvent.KEY_TYPED,
                        System.currentTimeMillis(), 0, KeyEvent.VK_UNDEFINED, 'y'));
            }}); } catch (Throwable t) { w12EditErr[0] = t; }
            if (w12EditErr[0] != null) throw new RuntimeException(w12EditErr[0]);
            assert !w12EditIn[0].isEditable()
                    : "W12-T1 setEditable(false) 后 isEditable 应为 false";
            assert "x".equals(w12EditIn[0].getText())
                    : "W12-T1 禁编态 KEY_TYPED 不得落字, got '" + w12EditIn[0].getText() + "'";
            // ③ 恢复可编
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                w12EditIn[0].setEditable(true);
            }}); } catch (Throwable t) { w12EditErr[0] = t; }
            if (w12EditErr[0] != null) throw new RuntimeException(w12EditErr[0]);
            assert w12EditIn[0].isEditable() : "W12-T1 setEditable(true) 应恢复可编";
        } finally {
            // 任一断言失败也要 dispose 窗体（可见窗体会挂住 EDT 非守护线程）
            try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                if (w12EditF[0] != null) w12EditF[0].dispose();
            }}); } catch (Throwable ignore) {}
        }

        System.out.println("AstInput self-check OK");
    }

    /** 像素带内墨迹量（对基准色距离和，RGB 三通道和/765 归一）——边框等厚探针用。 */
    private static double inkWeight(java.awt.image.BufferedImage img, int x0, int x1, int y0, int y1, Color base) {
        double sum = 0;
        for (int y = y0; y < y1; y++)
            for (int x = x0; x < x1; x++) {
                Color p = new Color(img.getRGB(x, y));
                sum += (Math.abs(p.getRed() - base.getRed())
                        + Math.abs(p.getGreen() - base.getGreen())
                        + Math.abs(p.getBlue() - base.getBlue())) / 765.0;
            }
        return sum;
    }

    /** 测试辅助：向 AstInput 内的 AstCloseButton 派发点击事件（同包访问私有字段）。 */
    private static void clearBtnClickForTest(AstInput in) {
        for (Component c : in.getComponents()) {
            if (c instanceof JPanel) {
                for (Component cc : ((JPanel) c).getComponents()) {
                    if (cc instanceof AstCloseButton) {
                        cc.dispatchEvent(new java.awt.event.MouseEvent(cc, java.awt.event.MouseEvent.MOUSE_PRESSED,
                                System.currentTimeMillis(), 0, 10, 10, 1, false));
                        return;
                    }
                }
            }
        }
        throw new AssertionError("AstCloseButton not found in AstInput");
    }

    /** 测试辅助：找到 AstInput 内的文本组件（JTextField 或 JPasswordField）。 */
    private static JTextComponent findTextComponent(AstInput in) {
        for (Component c : in.getComponents())
            if (c instanceof JTextComponent) return (JTextComponent) c;
        throw new AssertionError("text component not found in AstInput");
    }

    /** A1 自检辅助：取 AstInput 内层文本组件。 */
    private static javax.swing.text.JTextComponent a1Inner(AstInput in) {
        java.awt.Component[] chs = in.getComponents();
        for (java.awt.Component c : chs) if (c instanceof javax.swing.text.JTextComponent) return (javax.swing.text.JTextComponent) c;
        throw new AssertionError("AstInput 内层 field 未找到");
    }

    /** A1 自检辅助：向事件队列投递 ENTER（AstDialog.pressKey 同范式）。 */
    private static void a1PressEnter(java.awt.Component target) {
        try {
            java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue().postEvent(
                    new KeyEvent(target, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, KeyEvent.VK_ENTER, '\n'));
            Thread.sleep(150);
        } catch (InterruptedException ignore) { }
    }

    /** 测试辅助：向密码框的眼睛按钮派发按下事件。 */
    private static void eyeClickForTest(AstInput in) {
        for (Component c : in.getComponents()) {
            if (c instanceof JPanel) {
                for (Component cc : ((JPanel) c).getComponents()) {
                    if (cc instanceof JPanel) {
                        boolean hasIcon = false;
                        for (Component ccc : ((JPanel) cc).getComponents()) if (ccc instanceof AstIcon) hasIcon = true;
                        if (hasIcon) {
                            cc.dispatchEvent(new java.awt.event.MouseEvent(cc, java.awt.event.MouseEvent.MOUSE_PRESSED,
                                    System.currentTimeMillis(), 0, 8, 8, 1, false));
                            return;
                        }
                    }
                }
            }
        }
        throw new AssertionError("eye button not found in AstInput");
    }

    /** 测试辅助：统计 AstInput 子树中的 AstIcon 数量。 */
    private static int countAstIcons(Container c) {
        int n = 0;
        for (Component cc : c.getComponents()) {
            if (cc instanceof AstIcon) n++;
            if (cc instanceof Container) n += countAstIcons((Container) cc);
        }
        return n;
    }

    /**
     * 自检入口：验证尺寸档位、密码模式、清空按钮、前后缀图标/元素、
     * 前后置内容 addon、最大长度限制、输入建议、表单值契约及对比度。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstInput("test").selfCheck();
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：文本。
     * 宿主角色对齐内层原生文本件；AstScanField extends 本类白得。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.TEXT;
    }
}
