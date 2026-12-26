import org.swelement.core.theme.ThemeManager;
import org.swelement.demo.ShowcaseRegistry;
import org.swelement.demo.showcase.A11yPages;
import org.swelement.demo.showcase.BasicPages;
import org.swelement.demo.showcase.ChartPages;
import org.swelement.demo.showcase.CompositePages;
import org.swelement.demo.showcase.DataPages;
import org.swelement.demo.showcase.FeedbackPages;
import org.swelement.demo.showcase.InputPages;
import org.swelement.demo.showcase.LayoutPages;
import org.swelement.demo.showcase.NavPages;
import org.swelement.demo.showcase.OtherPages;
import org.swelement.framework.util.AstMessages;
import org.swelement.ui.*;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 离屏渲染组件截图，写入 docs/screenshots/，供组件文档引用。
 * 可重复执行；主题或组件更新后重跑即可刷新全部截图。
 * 用法：java -cp out DocScreenshotGen
 * <p>
 * 可选参数（不传时行为与旧版完全一致）：
 * <ul>
 *   <li>{@code --theme <name>} — 切换到已注册主题（如 element-mac / element-mac-dark）再渲染</li>
 *   <li>{@code --dir <path>}   — 截图输出目录（默认 docs/screenshots）</li>
 *   <li>{@code --bg <rrggbb>}  — 截图底色十六进制（默认 ffffff）</li>
 *   <li>{@code --set mac}      — 只渲染 mac 验收截图集（Button/Input/Dialog/Notification + demo 主要组件）；
 *       不传则渲染默认全量组件集</li>
 *   <li>{@code --set table}    — 只渲染 AstTable 截图集（排序选中/表尾合计/空状态基础三图
 *       + 冻结列 + 多级表头），配合 {@code --theme}/{@code --dir} 可出 light / element-mac /
 *       element-mac-dark 三主题</li>
 * </ul>
 * 示例：java -cp out DocScreenshotGen --set mac --theme element-mac --dir docs/screenshots/mac/element-mac
 * <br>示例：java -cp out DocScreenshotGen --set table --theme element-mac-dark --dir docs/screenshots/mac/element-mac-dark
 */
public class DocScreenshotGen {

    static String DIR = "docs/screenshots";
    /** 截图底色（--bg 可覆盖，默认白，行为不变）。 */
    static Color BG = Color.WHITE;

    /** 读取 {@code --key value} 形式的参数值，缺省返回 null。 */
    static String argValue(String[] args, String key) {
        for (int i = 0; i < args.length - 1; i++) {
            if (key.equals(args[i])) return args[i + 1];
        }
        return null;
    }

    public static void main(String[] args) throws Exception {
        String dir = argValue(args, "--dir");
        String bg = argValue(args, "--bg");
        String theme = argValue(args, "--theme");
        String set = argValue(args, "--set");
        if (dir != null) DIR = dir;
        if (bg != null) BG = new Color(Integer.parseInt(bg, 16));
        ThemeManager.ensureDefaultTheme();
        if (theme != null) ThemeManager.setCurrent(theme);
        new File(DIR).mkdirs();

        if ("mac".equals(set)) {
            macSet();
        } else if ("table".equals(set)) {
            tableSet();
        } else if ("registry".equals(set)) {
            registrySet(set != null && hasArg(args, "--force"));
        } else {
            defaultSet();
        }
        System.out.println("DocScreenshotGen OK");
        // 演示面板会留下非守护 AWT 线程（动画 Timer / 弹层宿主），显式收尾防 JVM 挂住
        for (java.awt.Window w : java.awt.Window.getWindows()) w.dispose();
        System.exit(0);
    }

    /**
     * 字号统一修复批（font-scale 审查）：受影响组件的目检截图集。
     * <p>light 集与 mac 集共用，三主题下各出一份：Input 三档（mac 下三档高度统一 28，
     * 16pt 正文不得被内边距裁切）、Menu 主项/子项层次、Pagination 文字块字体、
     * Message 徽章字形、InputNumber 步进符号、Carousel 幻灯片大标题。</p>
     */
    static void fontFixSet() {
        // AstInput 三档：mac 密度分支下三档高度统一 28，文字须完整（可见区不得小于墨迹）
        AstInput iL = wideInput(new AstInput("大号输入框"), 200); iL.setSize(AstInput.SIZE_LARGE);
        AstInput iD = wideInput(new AstInput("默认输入框"), 200);
        AstInput iS = wideInput(new AstInput("小号输入框"), 200); iS.setSize(AstInput.SIZE_SMALL);
        render("input-tiers.png", iL, iD, iS);

        // AstMenu 竖向 + 内联手风琴展开：主项 base 16pt、内联子项 small 14pt（层次目检；
        // 改前主项走 LAF Label.font 12pt，比 14pt 子项还小）
        AstMenu vmenu = new AstMenu();
        vmenu.setMode(AstMenu.MODE_VERTICAL);
        vmenu.addMenuItem("首页", () -> {});
        vmenu.addSubMenu("文档中心", new String[]{"快速入门", "开发者指南", "API 手册"},
                new Runnable[]{null, null, null});
        vmenu.setActive(1, 0);
        vmenu.toggleExpanded(1);
        setAnim(vmenu, "expand_1", 1f);   // 展开通道初值 0，不置 1 会渲染成收起态（定时器随即收尾）
        renderPanel("menu-sub.png", vmenu);

        // AstInputNumber：步进按钮 +/− 为规则 C 符号字形（固定 16pt，不随档位走 large 18pt）
        AstInputNumber num = new AstInputNumber(0, 10, 1, 3);
        num.setPreferredSize(new Dimension(160, 32));
        render("inputnumber-default.png", num);

        // AstMessage Toast 卡片：徽章 √/!/× 为规则 C 符号字形（固定 14pt，24px 圆内）
        render("message-success.png", toastCard(AstMessage.MessageType.SUCCESS, "保存成功！"));
        render("message-error.png", toastCard(AstMessage.MessageType.ERROR, "网络连接失败，请重试"));

        // AstCarousel：幻灯片大标题为显示级（large 档 × 1.4，见 AstCarousel.slideTitleFont）
        renderPanel("carousel-default.png", carousel());
    }

    /**
     * AstMessage 的 Toast 卡片：包内可见内部类，反射构造 + 淡入通道置 1（通道初值 0，
     * 不驱动直接渲染会得到全透明图）。与 {@link #setAnim} 同属截图夹具的反射入口。
     */
    static JComponent toastCard(AstMessage.MessageType type, String text) {
        try {
            Class<?> k = Class.forName("org.swelement.ui.AstMessage$ToastCard");
            java.lang.reflect.Constructor<?> ctor =
                    k.getDeclaredConstructor(AstMessage.MessageType.class, String.class);
            ctor.setAccessible(true);
            JComponent card = (JComponent) ctor.newInstance(type, text);
            java.lang.reflect.Method setIn = k.getDeclaredMethod("setInProgress", float.class);
            setIn.setAccessible(true);
            setIn.invoke(card, 1f);
            return card;
        } catch (Exception e) {
            throw new RuntimeException("构造 AstMessage ToastCard 失败", e);
        }
    }

    /** AstCarousel 截图夹具：三张幻灯片，标题用 {@link AstCarousel#slideTitleFont()}（显示级）。 */
    static AstCarousel carousel() {
        final Color[] cs = {new Color(0x409EFF), new Color(0x67C23A), new Color(0xE6A23C)};
        final String[] names = {"第一张：蓝色幻灯片", "第二张：绿色幻灯片", "第三张：橙色幻灯片"};
        java.util.List<AstCarousel.SlidePainter> slides = new java.util.ArrayList<AstCarousel.SlidePainter>();
        for (int i = 0; i < 3; i++) {
            final Color c = cs[i];
            final String name = names[i];
            slides.add((g, w, h) -> {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setColor(c);
                g.fillRect(0, 0, w, h);
                g.setColor(Color.WHITE);
                g.setFont(AstCarousel.slideTitleFont());
                FontMetrics fm = g.getFontMetrics();
                g.drawString(name, (w - fm.stringWidth(name)) / 2, (h - fm.getHeight()) / 2 + fm.getAscent());
            });
        }
        AstCarousel car = new AstCarousel(slides);
        car.setPreferredSize(new Dimension(520, 220));
        return car;
    }

    /**
     * AstTable 2.0 特性补齐截图集（T4）：冻结列 + 多级表头。
     * 配合 {@code --theme <name> --dir <path>} 分别出 light / element-mac / element-mac-dark。
     */
    static void tableSet() {
        // 冻结列：「姓名」Fixed.LEFT 固定左缘、「操作」Fixed.RIGHT 固定右缘；总宽 740px
        // 而视口仅 430px，横向滚动中间列后（滚动条置中段）两带仍完整可见、带间画 1px 分隔
        AstTable fr = new AstTable(new AstTableColumn[]{
            new AstTableColumn("姓名", 100, AstTable.Align.LEFT, false, AstTableColumn.Fixed.LEFT, null),
            new AstTableColumn("部门", 160),
            new AstTableColumn("办公地址", 220),
            new AstTableColumn("手机号", 150, AstTable.Align.CENTER),
            new AstTableColumn("操作", 110, AstTable.Align.CENTER, false, AstTableColumn.Fixed.RIGHT, null)});
        String[] depts = {"平台研发部", "产品设计部", "运营部"};
        for (int i = 1; i <= 5; i++)
            fr.addRow("员工" + i, depts[i % depts.length],
                "上海市浦东新区张江高科技园区博云路 " + i + " 号", "138001380" + (i % 10), "编辑 删除");
        fr.setPreferredSize(new Dimension(430, fr.getHeaderHeight() + 5 * fr.getRowHeight()));
        JScrollPane frSp = findScrollPane(fr);
        fr.setSize(fr.getPreferredSize());
        layoutDeep(fr);
        JScrollBar frHsb = frSp.getHorizontalScrollBar();
        frHsb.setValue((frHsb.getMaximum() - frHsb.getVisibleAmount()) / 2);   // 滚到中段：中列被两侧裁切
        renderPanel("table-frozen.png", fr);

        // 多级表头：两段式表头 —— 父列「地址」跨「城市/街道」两列居中，叶子行画子列标题
        AstTableColumn city = new AstTableColumn("城市", 120);
        AstTableColumn street = new AstTableColumn("街道", 180);
        AstTableColumn addr = new AstTableColumn("地址", java.util.Arrays.asList(city, street));
        AstTable mh = new AstTable(new AstTableColumn[]{
            new AstTableColumn("姓名", 110), addr, new AstTableColumn("年龄", 90, AstTable.Align.CENTER)});
        mh.addRow("张三", "上海市", "浦东新区张江路 100 号", 28);
        mh.addRow("李四", "北京市", "海淀区中关村大街 1 号", 34);
        mh.addRow("王五", "广州市", "天河区珠江新城 8 号", 22);
        mh.addRow("赵六", "上海市", "徐汇区漕溪北路 25 号", 45);
        mh.setSelectedRow(1);
        mh.setPreferredSize(new Dimension(mh.getTotalWidth(), mh.getHeaderHeight() + 4 * mh.getRowHeight()));
        renderPanel("table-multi-header.png", mh);
    }

    /** mac 验收截图集：Button/Input/Dialog/Notification + demo 主要组件 + 批 3 新组件。 */
    static void macSet() {
        // AstButton
        render("button-default.png", new AstButton("默认按钮"));
        render("button-plain.png", new AstButton("朴素 主要", AstButton.PRIMARY, true));
        AstButton dis = new AstButton("禁用-默认", AstButton.DEFAULT, false); dis.setEnabled(false);
        render("button-disabled.png", dis);

        // AstInput
        render("input-default.png", wideInput(new AstInput("请输入内容")));
        AstInput clr = new AstInput("请输入内容"); clr.setText("已输入文本");
        render("input-clearable.png", wideInput(clr));
        AstInput din = new AstInput("请输入内容"); din.setEnabled(false);
        render("input-disabled.png", wideInput(din));

        // AstFloatField（浮动 label：待机 base 档 / 输入与浮起 small 档，用于目检两档层次）
        AstFloatField ffIdle = new AstFloatField("请输入内容");
        ffIdle.setPreferredSize(new Dimension(260, 44));
        render("floatfield-default.png", ffIdle);
        AstFloatField ffFilled = new AstFloatField("请输入内容");
        ffFilled.setText("已输入文本");
        ffFilled.setPreferredSize(new Dimension(260, 44));
        setAnim(ffFilled, "float", 1f); // 浮动通道初值 0，截图前置 1（有内容时 label 应已上浮）
        render("floatfield-filled.png", ffFilled);
        AstFloatField ffError = new AstFloatField("请输入内容");
        ffError.setError("格式不正确");
        ffError.setPreferredSize(new Dimension(260, 60));
        render("floatfield-error.png", ffError);

        // AstDialog 卡片（mac 主题下标题栏为交通灯）
        JPanel dlgBody = new JPanel(new BorderLayout(0, 16));
        JLabel dlgMsg = new JLabel("此操作将永久删除该文件，是否继续？");
        dlgMsg.setBorder(new javax.swing.border.EmptyBorder(8, 4, 0, 4));
        dlgBody.add(dlgMsg, BorderLayout.NORTH);
        JPanel dlgForm = new JPanel(new BorderLayout(0, 8));
        dlgForm.setOpaque(false);
        dlgForm.add(new JLabel("备注"), BorderLayout.WEST);
        dlgForm.add(new AstInput("请输入备注"), BorderLayout.CENTER);
        dlgBody.add(dlgForm, BorderLayout.SOUTH);
        try {
            JComponent card = AstDialog.makeCard("删除文件", "确 定", "取 消", dlgBody, null, null);
            java.lang.reflect.Method setAlpha = card.getClass().getDeclaredMethod("setCardAlpha", float.class);
            setAlpha.setAccessible(true);
            setAlpha.invoke(card, 1.0f); // 卡片 fade 通道初值为 0（不可见），截图前置为不透明
            renderPanel("dialog-card.png", card);
        } catch (Exception e) {
            throw new RuntimeException("渲染 dialog-card 失败", e);
        }

        // AstNotification
        renderPanel("notification-success.png",
                AstNotification.preview(AstNotification.NotificationType.SUCCESS, "成功", "数据已保存"));
        renderPanel("notification-warning.png",
                AstNotification.preview(AstNotification.NotificationType.WARNING, "警告", "表单存在未填写项"));
        renderPanel("notification-error.png",
                AstNotification.preview(AstNotification.NotificationType.ERROR, "错误", "网络连接失败"));

        // demo 主要组件
        AstTabs tabs = new AstTabs(new String[]{"用户管理", "配置管理", "角色管理"}, 0);
        render("tabs-default.png", tabs);
        AstMenu menu = new AstMenu();
        menu.addMenuItem("首页", () -> {});
        menu.addMenuItem("新闻", () -> {});
        menu.addMenuItem("关于", () -> {});
        menu.setActive(0);
        menu.setSize(menu.getPreferredSize());
        render("menu-default.png", menu);
        render("switch-default.png", new AstSwitch());
        render("select-default.png", new AstSelect(new String[]{"黄金糕", "双皮奶", "蚵仔煎"}));
        render("slider-default.png", new AstSlider(0, 100, 50));
        AstProgress pt = new AstProgress(60); pt.setShowText(true);
        render("progress-text.png", pt);
        AstAlert macAlert = new AstAlert(AstAlert.SUCCESS, "成功提示", "这是一段描述信息", false);
        setAnim(macAlert, "in", 1f); // 淡入通道初值 0，直接渲染会空白
        renderPanel("alert-default.png", macAlert);
        render("tag-default.png",
                new AstTag("标签一", AstTag.PRIMARY, false),
                new AstTag("标签二", AstTag.SUCCESS, false),
                new AstTag("标签三", AstTag.WARNING, false));
        render("checkbox-default.png",
                new AstCheckbox("选项A"), new AstCheckbox("选项B"));
        render("radio-default.png", new AstRadio("选项A"), new AstRadio("选项B"));
        render("pagination-default.png", new AstPagination(100, 10, 1));
        AstBadge badge = new AstBadge();
        badge.setContent(new JButton("消息")); badge.setCount(12);
        render("badge-default.png", badge);
        java.util.List<String> stepNames = new java.util.ArrayList<String>();
        stepNames.add("步骤一"); stepNames.add("步骤二"); stepNames.add("步骤三");
        AstSteps steps = new AstSteps(stepNames); steps.setCurrent(1);
        settle(400); // 等待步骤切换动画（260ms）播完
        setAnim(steps, "switch", 1f);
        renderPanel("steps-default.png", steps);

        // mac 批 3 保留组件（MacTrafficLights 已随 Mac 主题退场移除）
        AstTriStateCheckBox ts1 = new AstTriStateCheckBox(); ts1.setState(AstTriStateCheckBox.State.UNSELECTED);
        AstTriStateCheckBox ts2 = new AstTriStateCheckBox(); ts2.setState(AstTriStateCheckBox.State.INDETERMINATE);
        AstTriStateCheckBox ts3 = new AstTriStateCheckBox(); ts3.setState(AstTriStateCheckBox.State.SELECTED);
        settle(400); // 等待 check/dash 标记动画（180ms）播完
        setAnim(ts2, "dash", 1f); setAnim(ts3, "check", 1f);
        render("tri-state-checkbox.png", ts1, ts2, ts3);
        AstCircularProgress cp = new AstCircularProgress(); cp.setValue(70);
        settle(500); // 等待 fill 角度插值动画（300ms）播完
        setAnim(cp, "fill", 0.7f);
        render("circular-progress.png", cp);

        // mac 批 4：AstTree 复选模式（token 化卡片底，深色主题下可见）
        AstTree.TreeNode treeRoot = new AstTree.TreeNode("权限管理");
        AstTree.TreeNode treeUsers = new AstTree.TreeNode("用户");
        treeUsers.addChild(new AstTree.TreeNode("管理员"));
        treeUsers.addChild(new AstTree.TreeNode("普通用户"));
        AstTree.TreeNode treeRoles = new AstTree.TreeNode("角色");
        treeRoles.addChild(new AstTree.TreeNode("运营"));
        treeRoles.addChild(new AstTree.TreeNode("客服"));
        treeRoot.addChild(treeUsers);
        treeRoot.addChild(treeRoles);
        AstTree tree = new AstTree(treeRoot);
        tree.expandAll();
        tree.setCheckable(true);
        tree.setNodeChecked(treeUsers, true); // 用户子树勾选、根半选
        render("checkbox-tree.png", tree);

        // AstTable 2.0（JTable 内核）：排序 chevron + 选中行 / 表尾合计行 / 空状态
        tableBasicsSet();

        fontFixSet();
    }

    /**
     * AstTable 基础三图（排序选中/表尾合计/空状态）。
     * mac 集与 table 集共用 —— 评审批 D 后 AstTable 视觉有变，light 基线的
     * table-*.png 旧图也需要可重出（原 tableSet 只出冻结列/多级表头两张）。
     */
    static void tableBasicsSet() {
        AstTable tbl = new AstTable(new AstTableColumn[]{
            new AstTableColumn("姓名", 120),
            new AstTableColumn("部门", 160),
            new AstTableColumn("年龄", 90, AstTable.Align.CENTER)});
        tbl.addRow("张三", "平台研发部", 28);
        tbl.addRow("李四", "产品设计部", 34);
        tbl.addRow("王五", "运营部", 22);
        tbl.addRow("赵六", "市场部", 45);
        tbl.setSort(2, AstTableModel.SortDir.ASC);   // 先排序（setSort 清选择），再置选中
        tbl.setSelectedRow(0);
        tbl.setPreferredSize(new Dimension(
            tbl.getTotalWidth(), tbl.getHeaderHeight() + 4 * tbl.getRowHeight()));
        renderPanel("table-default.png", tbl);

        AstTable tblSum = new AstTable(new AstTableColumn[]{
            new AstTableColumn("姓名", 120),
            new AstTableColumn("部门", 160),
            new AstTableColumn("月薪", 110, AstTable.Align.RIGHT)});
        tblSum.addRow("张三", "平台研发部", 18000);
        tblSum.addRow("李四", "产品设计部", 15000);
        tblSum.addRow("王五", "运营部", 12000);
        tblSum.setSummary(2, null);   // null → 默认求和，表格下方独立表尾
        tblSum.setPreferredSize(new Dimension(tblSum.getTotalWidth(),
            tblSum.getHeaderHeight() + 3 * tblSum.getRowHeight() + tblSum.getRowHeight()));
        renderPanel("table-summary.png", tblSum);

        AstTable tblEmpty = new AstTable(new AstTableColumn[]{
            new AstTableColumn("姓名", 120),
            new AstTableColumn("部门", 160)});
        tblEmpty.setEmptyComponent(new AstEmpty("暂无数据"));   // 视口中央空状态
        tblEmpty.setPreferredSize(new Dimension(tblEmpty.getTotalWidth(),
            tblEmpty.getHeaderHeight() + Math.max(3 * tblEmpty.getRowHeight(),
                tblEmpty.getEmptyComponent().getPreferredSize().height)));
        renderPanel("table-empty.png", tblEmpty);
    }

    /** 默认全量组件集（与旧版行为一致）。 */
    static void defaultSet() {

        // AstBadge
        AstBadge badge = new AstBadge();
        badge.setContent(new JButton("消息")); badge.setCount(12);
        render("badge-default.png", badge);
        AstBadge dot = new AstBadge();
        dot.setContent(new JButton("消息")); dot.setDot(true);
        render("badge-dot.png", dot);

        // AstButton
        render("button-default.png", new AstButton("默认按钮"));
        render("button-plain.png", new AstButton("朴素 主要", AstButton.PRIMARY, true));
        AstButton dis = new AstButton("禁用-默认", AstButton.DEFAULT, false); dis.setEnabled(false);
        render("button-disabled.png", dis);

        // AstCheckbox
        render("checkbox-default.png",
                new AstCheckbox("选项A"), new AstCheckbox("选项B"), new AstCheckbox("选项C"));
        AstCheckbox cd = new AstCheckbox("禁用选项"); cd.setEnabled(false);
        render("checkbox-disabled.png", cd);

        // AstInput
        render("input-default.png", wideInput(new AstInput("请输入内容")));
        AstInput clr = new AstInput("请输入内容"); clr.setText("已输入文本");
        render("input-clearable.png", wideInput(clr));
        AstInput din = new AstInput("请输入内容"); din.setEnabled(false);
        render("input-disabled.png", wideInput(din));

        // AstFloatField（浮动 label：待机 base 档 / 输入与浮起 small 档，用于目检两档层次）
        AstFloatField ffIdle = new AstFloatField("请输入内容");
        ffIdle.setPreferredSize(new Dimension(260, 44));
        render("floatfield-default.png", ffIdle);
        AstFloatField ffFilled = new AstFloatField("请输入内容");
        ffFilled.setText("已输入文本");
        ffFilled.setPreferredSize(new Dimension(260, 44));
        setAnim(ffFilled, "float", 1f); // 浮动通道初值 0，截图前置 1（有内容时 label 应已上浮）
        render("floatfield-filled.png", ffFilled);

        // AstMenu
        AstMenu menu = new AstMenu();
        menu.addMenuItem("首页", () -> {});
        menu.addMenuItem("新闻", () -> {});
        menu.addMenuItem("关于", () -> {});
        menu.setActive(0);
        render("menu-default.png", menu);
        menu.setSize(menu.getPreferredSize());
        render("menu-default.png", menu);
        // menu-sub.png（竖向内联手风琴：主项 base / 子项 small）由 fontFixSet() 统一出图

        // AstPagination
        render("pagination-default.png", new AstPagination(100, 10, 1));
        render("pagination-pagesize.png", new AstPagination(200, 20, 1));

        // AstProgress
        render("progress-default.png", new AstProgress(50));
        AstProgress pt = new AstProgress(60); pt.setShowText(true);
        render("progress-text.png", pt);

        // AstRadio
        render("radio-default.png", new AstRadio("选项A"), new AstRadio("选项B"));
        AstRadio rd = new AstRadio("禁用选项"); rd.setEnabled(false);
        render("radio-disabled.png", rd);

        // AstSelect
        render("select-default.png", new AstSelect(new String[]{"黄金糕", "双皮奶", "蚵仔煎"}));
        render("select-filterable.png", new AstSelect(false, true));
        render("select-multiple.png", new AstSelect(true, false));
        AstSelect grp = new AstSelect(false, false);
        grp.addOption(new AstSelect.Option("黄金糕", "gold", "热门城市", false));
        grp.addOption(new AstSelect.Option("北京", "beijing", "城市名", false));
        render("select-group.png", grp);

        // AstSlider
        render("slider-default.png", new AstSlider(0, 100, 50));
        AstSlider sd = new AstSlider(0, 100, 50); sd.setEnabled(false);
        render("slider-disabled.png", sd);

        // AstSwitch
        render("switch-default.png", new AstSwitch());
        AstSwitch sw = new AstSwitch(); sw.setEnabled(false);
        render("switch-disabled.png", sw);

        // AstTabs
        render("tabs-default.png",
                new AstTabs(new String[]{"用户管理", "配置管理", "角色管理"}, 0));

        // AstTag
        render("tag-default.png",
                new AstTag("标签一", AstTag.PRIMARY, false),
                new AstTag("标签二", AstTag.SUCCESS, false),
                new AstTag("标签三", AstTag.WARNING, false));
        AstTag tagc = new AstTag("可关闭标签", AstTag.PRIMARY, true); tagc.close(() -> {});
        render("tag-closable.png", tagc);

        // AstAlert（淡入通道初值 0，需置 1 后再渲染，否则截图全黑/空白）
        JPanel alerts = new JPanel();
        alerts.setLayout(new BoxLayout(alerts, BoxLayout.Y_AXIS));
        AstAlert aSucc = new AstAlert(AstAlert.SUCCESS, "成功提示", null, false);
        AstAlert aWarn = new AstAlert(AstAlert.WARNING, "警告提示", null, false);
        AstAlert aInfo = new AstAlert(AstAlert.INFO, "信息提示", null, false);
        AstAlert aErr = new AstAlert(AstAlert.ERROR, "错误提示", null, false);
        AstAlert[] all = { aSucc, aWarn, aInfo, aErr };
        for (AstAlert a : all) setAnim(a, "in", 1f);
        alerts.add(aSucc); alerts.add(aWarn); alerts.add(aInfo); alerts.add(aErr);
        renderPanel("alert-default.png", alerts);
        AstAlert aDesc = new AstAlert(AstAlert.SUCCESS, "成功提示", "这是一段描述信息", false);
        setAnim(aDesc, "in", 1f);
        renderPanel("alert-desc.png", aDesc);
        AstAlert aClose = new AstAlert(AstAlert.SUCCESS, "成功提示", "这是一段描述信息", true);
        setAnim(aClose, "in", 1f);
        renderPanel("alert-closable.png", aClose);

        // AstEmpty
        renderPanel("empty-default.png", new AstEmpty("暂无数据"));
        AstEmpty eIcon = new AstEmpty("没有找到相关内容"); eIcon.setIconType(AstIcon.SEARCH); eIcon.setIconSize(72);
        renderPanel("empty-icon.png", eIcon);
        AstEmpty eAct = new AstEmpty("网络异常，加载失败"); eAct.setIconType(AstIcon.WARNING);
        eAct.setAction(new AstButton("重试", AstButton.PRIMARY, false));
        renderPanel("empty-action.png", eAct);

        // AstNotification
        renderPanel("notification-default.png",
                AstNotification.preview(AstNotification.NotificationType.SUCCESS, "成功", "数据已保存"));
        renderPanel("notification-position.png",
                AstNotification.preview(AstNotification.NotificationType.WARNING, "警告", "表单存在未填写项"));

        fontFixSet();
    }

    /** 多个组件横向排列渲染。 */
    static void render(String file, JComponent... comps) {
        JPanel p = new JPanel();
        p.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 8));
        for (JComponent c : comps) p.add(c);
        renderPanel(file, p);
    }

    /** 注册表模式的统一画布尺寸（组间可比）。 */
    static final int PANEL_W = 720;
    static final int PANEL_H = 480;

    /** 参数表里是否有某开关（无值 flag）。 */
    static boolean hasArg(String[] args, String key) {
        for (String a : args) if (key.equals(a)) return true;
        return false;
    }

    /** 组件目录（docs/generated/components.json，单行 JSON）的 name → {layer, doc, 已有截图数}；工具只读。 */
    static Map<String, String[]> catalogIndex() throws IOException {
        String json = new String(Files.readAllBytes(Paths.get("docs", "generated", "components.json")),
                StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("\"name\":\"([A-Za-z0-9_]+)\",\"fqcn\":\"[^\"]+\",\"layer\":\"([a-z]+)\","
                + "\"doc\":\"([^\"]*)\",\"selfCheck\":\"[^\"]*\",\"screenshots\":\\[([^\\]]*)\\]").matcher(json);
        Map<String, String[]> out = new LinkedHashMap<String, String[]>();
        while (m.find()) {
            String shots = m.group(4).trim();
            out.put(m.group(1), new String[]{m.group(2), m.group(3), shots.isEmpty() ? "0" : "1"});
        }
        return out;
    }

    /**
     * 注册表驱动截图集：把演示中心每个 <b>ui 层</b>组件的示例面板离屏渲染成 {@code <docName>.png}
     * ——正是 components.json 的 {@code screenshots} 字段引用的那批图（CatalogGen 按
     * {@code <docName>-*.png | <docName>.png} 前缀收集）。
     * <p>只补「目录里 screenshots 为空」的组件；{@code --force} 全量重出。
     * <p>7 个布局件与 2 个非 widget 件没有独立 Entry（由布局体系页/宿主装配演示），
     * 这里用最小夹具单独出图，保证 116 条 ui 组件每人至少一张。
     *
     * @param force 是否忽略已有文件全量重出
     * @throws Exception 目录读取失败
     */
    static void registrySet(boolean force) throws Exception {
        AstMessages.setLocale(Locale.SIMPLIFIED_CHINESE);   // 与演示中心一致：截图内文案锁定中文
        BasicPages.register();     InputPages.register();    DataPages.register();
        ChartPages.register();     FeedbackPages.register(); NavPages.register();
        OtherPages.register();     CompositePages.register(); LayoutPages.register();
        A11yPages.register();
        Map<String, String[]> index = catalogIndex();
        int made = 0, skipped = 0, failed = 0;
        java.util.Set<String> done = new java.util.HashSet<String>();
        for (ShowcaseRegistry.ExampleEntry e : ShowcaseRegistry.all()) {
            String[] meta = index.get(e.name);
            if (meta == null || !"ui".equals(meta[0])) continue;              // 只出 ui 层组件
            String doc = meta[1];
            if (doc == null || !doc.startsWith("docs/components/")) continue; // 框架域文档页不在此列
            // 出图名用「类名去 Ast 前缀小写」——CatalogGen.screenshotsFor 正是按这个 docName
            // 前缀收集（别名文档页如 astcontextmenu.md / sankeychart.md 也按类名口径找图）
            String docName = e.name.substring(3).toLowerCase();
            if (!force && ("1".equals(meta[2]) || new File(DIR, docName + ".png").isFile())) {
                skipped++;
                done.add(docName);
                continue;
            }
            try {
                JComponent panel = e.factory.get();
                panel.setPreferredSize(new Dimension(PANEL_W, PANEL_H));
                renderPanel(docName + ".png", panel);
                done.add(docName);
                made++;
            } catch (RuntimeException ex) {
                failed++;
                System.err.println("SKIP " + e.name + ": " + ex);
                StackTraceElement[] st = ex.getStackTrace();
                for (int i = 0; i < Math.min(4, st.length); i++) System.err.println("    at " + st[i]);
            }
        }
        // 无独立 Entry 的 ui 件（布局族 + 滚动条 UI + 富文本提示管理器）：最小夹具单独出图
        Object[][] direct = {
                {"row", (java.util.function.Supplier<JComponent>) () -> {
                    AstRow r = new AstRow();
                    r.add(new AstButton("左", AstButton.Type.PRIMARY, false));
                    r.add(new AstButton("中"));
                    r.add(new AstButton("右", AstButton.Type.SUCCESS, false));
                    return wrap(r);
                }},
                {"column", (java.util.function.Supplier<JComponent>) () -> {
                    AstColumn c = new AstColumn();
                    c.add(new AstButton("第一行", AstButton.Type.PRIMARY, false));
                    c.add(new AstButton("第二行"));
                    c.add(new AstButton("第三行", AstButton.Type.INFO, true));
                    return wrap(c);
                }},
                {"grid", (java.util.function.Supplier<JComponent>) () -> {
                    AstGrid g = new AstGrid(3);
                    for (int i = 1; i <= 6; i++) g.add(new AstButton("格 " + i));
                    return wrap(g);
                }},
                {"panel", (java.util.function.Supplier<JComponent>) () -> {
                    AstPanel p = new AstPanel(true);
                    p.add(new AstButton("面板内的裸 Swing 内容", AstButton.Type.PRIMARY, false));
                    return wrap(p);
                }},
                {"section", (java.util.function.Supplier<JComponent>) () -> {
                    AstSection s = new AstSection("区块标题", "区块说明：标题 + 说明 + 内容三段式");
                    s.add(new AstButton("内容块"));
                    return wrap(s);
                }},
                {"split", (java.util.function.Supplier<JComponent>) () -> {
                    AstSplit sp = new AstSplit(new AstButton("左侧主视图"), new AstButton("右侧详情"));
                    sp.setPreferredSize(new Dimension(PANEL_W, 220));
                    return wrap(sp);
                }},
                {"space", (java.util.function.Supplier<JComponent>) () -> {
                    AstRow r = new AstRow();
                    r.add(new AstButton("前"));
                    r.add(AstSpace.h(org.swelement.core.theme.Space.XL));   // token 占位：两钮之间的间隙
                    r.add(new AstButton("后"));
                    return wrap(r);
                }},
                {"scrollbarui", (java.util.function.Supplier<JComponent>) () -> {
                    JPanel box = new JPanel(new java.awt.GridLayout(0, 1));
                    for (int i = 1; i <= 24; i++) box.add(new JLabel("列表项 " + i));
                    JScrollPane sp = new JScrollPane(box);
                    org.swelement.framework.AstScrollBarUI.install(sp);
                    sp.setPreferredSize(new Dimension(320, 200));
                    return wrap(sp);
                }},
                {"richtooltipmanager", (java.util.function.Supplier<JComponent>) () -> {
                    // 管理器本身无外观，出图用它的产物体：AstRichTooltip$TooltipPanel（包内可见，反射构造）
                    try {
                        Class<?> k = Class.forName("org.swelement.ui.AstRichTooltip$TooltipPanel");
                        java.lang.reflect.Constructor<?> ctor = k.getDeclaredConstructor();
                        ctor.setAccessible(true);
                        JComponent tp = (JComponent) ctor.newInstance();
                        java.lang.reflect.Method setContent =
                                k.getDeclaredMethod("setContent", String.class, String[].class);
                        setContent.setAccessible(true);
                        setContent.invoke(tp, "提示标题", new String[]{
                                "管理器：悬停 500ms 后弹出", "离开或按下立即消失"});
                        return wrap(tp);
                    } catch (Exception ex) {
                        throw new RuntimeException("构造 TooltipPanel 失败", ex);
                    }
                }},
                {"chatlist", (java.util.function.Supplier<JComponent>) () -> {
                    AstChatList chat = new AstChatList();
                    chat.addMessage(AstChatList.Role.USER, "介绍一下流式渲染");
                    chat.addMessage(AstChatList.Role.ASSISTANT,
                            "分片到达逐段上屏：首字更快、反馈连续、结束换装 Markdown 终渲。");
                    chat.addMessage(AstChatList.Role.USER, "收到，谢谢！");
                    chat.setPreferredSize(new Dimension(PANEL_W - 32, PANEL_H - 32));
                    return wrap(chat);
                }},
        };
        for (Object[] row : direct) {
            String docName = (String) row[0];
            String[] meta = index.get(docNameToComponentName(docName, index));
            if (!force && (done.contains(docName)
                    || (meta != null && "1".equals(meta[2]))
                    || new File(DIR, docName + ".png").isFile())) {
                continue;
            }
            @SuppressWarnings("unchecked")
            java.util.function.Supplier<JComponent> f = (java.util.function.Supplier<JComponent>) row[1];
            try {
                renderPanel(docName + ".png", f.get());
                made++;
            } catch (RuntimeException ex) {
                failed++;
                System.err.println("SKIP " + docName + ": " + ex);
            }
        }
        System.out.println("registrySet: 新出 " + made + " 张 / 跳过 " + skipped + " 张 / 失败 " + failed + " 张");
        if (!new File(DIR, "progressoverlay.png").isFile() || force) progressOverlayShot();
    }

    /**
     * AstProgressOverlay 出图：遮罩装在目标组件的 JLayeredPane 祖先上（不在组件自身树内），
     * 所以必须建真实窗口 → install → 渲染 layered pane。淡入通道由等一拍 EDT 冲刷。
     */
    static void progressOverlayShot() {
        JFrame f = new JFrame();
        try {
            f.setUndecorated(true);
            JPanel host = new JPanel(new java.awt.BorderLayout());
            host.setBackground(BG);
            JLabel tip = new JLabel("宿主面板：AstProgressOverlay.install(host, \"加载中…\") 的遮罩实景");
            tip.setBorder(new javax.swing.border.EmptyBorder(24, 24, 24, 24));
            host.add(tip, java.awt.BorderLayout.NORTH);
            host.setPreferredSize(new Dimension(PANEL_W, PANEL_H));
            f.setContentPane(host);
            f.pack();
            f.setLocation(0, 0);
            f.setVisible(true);
            AstProgressOverlay.Handle handle = AstProgressOverlay.install(host, "加载中…");
            try {
                Thread.sleep(400);   // 淡入动画（AnimationManager 定时通道）走完
                Container pane = f.getLayeredPane();
                BufferedImage img = new BufferedImage(Math.max(1, pane.getWidth()),
                        Math.max(1, pane.getHeight()), BufferedImage.TYPE_INT_RGB);
                Graphics2D g = img.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                pane.paint(g);
                g.dispose();
                ImageIO.write(img, "png", new File(DIR, "progressoverlay.png"));
            } finally {
                handle.remove();
            }
        } catch (Exception ex) {
            System.err.println("SKIP progressoverlay: " + ex);
        } finally {
            f.dispose();
        }
    }

    /** 反查：docName → 组件名（目录里 name 去 Ast 前缀小写即 docName；别名页走别名表）。 */
    static String docNameToComponentName(String docName, Map<String, String[]> index) {
        for (Map.Entry<String, String[]> e : index.entrySet()) {
            String doc = e.getValue()[1];
            if (doc != null && doc.startsWith("docs/components/")
                    && doc.substring("docs/components/".length(), doc.length() - 3).equals(docName)) {
                return e.getKey();
            }
        }
        return docName;
    }

    /** 最小夹具的居中容器（避免裸组件贴左上角）。 */
    static JComponent wrap(JComponent inner) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 16));
        p.setBackground(BG);
        p.add(inner);
        return p;
    }

    /** 反射向上查找名字为 name 的字段（含父类）。 */
    static java.lang.reflect.Field findField(Class<?> k, String name) {
        for (Class<?> c = k; c != null; c = c.getSuperclass()) {
            try { return c.getDeclaredField(name); } catch (NoSuchFieldException ignored) { }
        }
        throw new IllegalArgumentException("field not found: " + name);
    }

    /**
     * 把组件某动画通道进度硬置为 v（截图用：AstAlert/AstDialog 等淡入通道初值为 0，
     * 不驱动动画直接渲染会得到全黑/空白图）。
     */
    static void setAnim(JComponent c, String channel, float v) {
        try {
            java.lang.reflect.Field f = findField(c.getClass(), "anim");
            f.setAccessible(true);
            org.swelement.core.AnimationManager m = (org.swelement.core.AnimationManager) f.get(c);
            m.setProgress(channel, v);
        } catch (IllegalAccessException e) {
            throw new RuntimeException("setAnim(" + channel + ") 失败", e);
        }
    }

    /** 等待异步标记动画（如三态勾选 180ms、步骤切换 260ms）播完。 */
    static void settle(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) { }
    }

    /** 给输入框一个合理的截图宽度（AstInput 裸构造的首选宽过窄，离屏下显示为碎字）。 */
    static AstInput wideInput(AstInput in, int w) {
        Dimension p = in.getPreferredSize();
        in.setPreferredSize(new Dimension(Math.max(p.width, w), p.height));
        return in;
    }

    static AstInput wideInput(AstInput in) { return wideInput(in, 220); }

    /** 复用的隐藏宿主窗口：pack() 让嵌套容器（对话框卡片等）完成完整布局。 */
    static JFrame host;

    /** 在容器树中定位第一个 JScrollPane（AstTable 冻结列截图取内核横向滚动条用）。 */
    static JScrollPane findScrollPane(Container c) {
        for (Component comp : c.getComponents()) {
            if (comp instanceof JScrollPane) return (JScrollPane) comp;
            if (comp instanceof Container) {
                JScrollPane sp = findScrollPane((Container) comp);
                if (sp != null) return sp;
            }
        }
        return null;
    }

    /** 递归布局子树（视口/滚动条几何就位；AstTable 冻结截图先布局再置滚动偏移）。 */
    static void layoutDeep(Container c) {
        c.doLayout();
        for (int i = 0; i < c.getComponentCount(); i++) {
            Component ch = c.getComponent(i);
            if (ch instanceof Container) layoutDeep((Container) ch);
        }
    }

    /** 直接渲染一个面板（用于纵向布局 / 单个大组件）。 */
    static void renderPanel(String file, JComponent root) {
        root.setBackground(BG);
        // 借隐藏窗口 pack 完成整棵组件树布局（嵌套子容器、绝对定位子件都会就位）
        if (host == null) {
            host = new JFrame();
            host.setUndecorated(true);
            host.setLayout(new BorderLayout());
        }
        host.getContentPane().removeAll();
        host.getContentPane().add(root, BorderLayout.CENTER);
        host.pack();
        BufferedImage img = new BufferedImage(
                Math.max(1, root.getWidth()), Math.max(1, root.getHeight()), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        root.paint(g);
        g.dispose();
        host.getContentPane().removeAll();
        host.dispose(); // 释放窗口资源，避免 AWT 线程挂住 JVM 退出
        host = null;
        try {
            ImageIO.write(img, "png", new File(DIR, file));
        } catch (Exception e) {
            throw new RuntimeException("写入 " + file + " 失败", e);
        }
    }
}
