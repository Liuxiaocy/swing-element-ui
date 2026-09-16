package org.swelement.demo;

import org.swelement.ui.AstButton;
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableColumn;
import org.swelement.ui.AstTableModel;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import org.swelement.core.theme.ThemeManager;

/**
 * AstTable 综合 Demo — 演示 P4-C 的 9 类表格能力 + 综合示例。
 *
 * 标签页：
 *   C1 固定表头 + 纵向滚动     C2 冻结列（Fixed.LEFT/RIGHT）
 *   C3 多级表头               C4 单选 / 多选（含批量 API）
 *   C5 排序（升/降/无）        C6 筛选（列文本过滤）
 *   C7 展开行                 C8 表尾合计行
 *   C9 合并数据 + 状态行       综合示例
 *
 * 2.0 能力边界（demo 文案与之一致，避免误读）：
 *   - 冻结列（{@link AstTableColumn.Fixed}）自 2.0 特性补齐 T3 起由内核<b>真实渲染</b>：
 *     LEFT 列固定视口左缘、RIGHT 列固定右缘，横向滚动时保持可见（带间 1px 分隔线，
 *     选择/排序/编辑/展开全语义参与）。
 *   - 合并单元格（{@code setSpan}）仍为<b>数据 API 保留、内核暂不渲染合并视觉</b>。
 *   - 表头筛选漏斗 UI 未随 2.0 重实现，筛选入口为 {@code setFilter} API（见 C6 按钮）。
 *
 * 交互提示（AstTable 2.0：选择/展开等 UI 状态在表格内核侧，双击为单元格编辑）：
 *   - 滚轮纵向滚动；Shift+滚轮横向滚动。
 *   - 可排序列点表头循环「无 → 升 → 降 → 无」；方向键移动行选中（自动跳过展开详情行）。
 *   - 设置了展开内容的表格，点击第一列行首 ▶/▼ 展开/收起；双击单元格进入编辑
 *     （Enter 提交 / Esc 取消，2.0 新增）。
 *   - 多选模式：单击置选中（替换），Ctrl+单击 加选/取消，Shift+单击 扩展区间，Ctrl+A 全选。
 *
 * 自检：{@code java -ea -cp out org.swelement.demo.AstTableDemo --selfcheck}
 * 会离屏构建并绘制全部标签页（验证不抛异常），并对 C2/C3/C4/C7 demo 真实表格断言
 * 2.0 门面 API：C2 冻结带存在与滚动不变性（横向滚动前后左/右冻结带逐像素不变、
 * 中间滚动列变化）；C3 组表两段式表头（高度 2× 单行）与叶子顺序；C4 批量选择 API
 * （setSelectedRows/getSelectedRows 往返 + 模型镜像 + clearRowSelection）与
 * getSelectedRow/setSelectedRow 读写；C7 行数口径。
 */
public class AstTableDemo {

    public static void main(String[] args) {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Throwable ignore) {}
        SwingUtilities.invokeLater(new Runnable() { public void run() { start(); } });
    }

    private static void start() {
        JFrame f = new JFrame("AstTable Demo — 9 类表格能力 + 综合示例");
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("C1 固定表头/滚动", new JScrollPane(section1()));
        tabs.addTab("C2 冻结列", new JScrollPane(section2()));
        tabs.addTab("C3 多级表头", new JScrollPane(section3()));
        tabs.addTab("C4 单选/多选", new JScrollPane(section4()));
        tabs.addTab("C5 排序", new JScrollPane(section5()));
        tabs.addTab("C6 筛选", new JScrollPane(section6()));
        tabs.addTab("C7 展开行", new JScrollPane(section7()));
        tabs.addTab("C8 合计行", new JScrollPane(section8()));
        tabs.addTab("C9 合并数据/状态", new JScrollPane(section9()));
        tabs.addTab("综合示例", new JScrollPane(sectionAll()));

        JPanel root = new JPanel(new BorderLayout());
        root.setBorder(new EmptyBorder(10, 12, 10, 12));
        root.add(tabs, BorderLayout.CENTER);
        f.setContentPane(root);
        f.setSize(960, 680);
        f.setLocationRelativeTo(null);
        f.setVisible(true);
    }

    // ============ C1 固定表头 + 纵向滚动 ============
    private static JPanel section1() {
        AstTable t = new AstTable(new AstTableColumn[]{
            new AstTableColumn("姓名", 110),
            new AstTableColumn("工号", 90, AstTable.Align.CENTER),
            new AstTableColumn("部门", 150),
            new AstTableColumn("入职日期", 130, AstTable.Align.CENTER),
        });
        String[] depts = {"平台研发部", "产品设计部", "运营部", "市场部"};
        for (int i = 1; i <= 20; i++)
            t.addRow("员工" + i, 1000 + i, depts[i % depts.length], "2023-0" + (i % 9 + 1) + "-15");
        // 固定高度：表头吸顶，body 内部滚动（不套 JScrollPane）——视口约束经显式
        // setPreferredSize 生效（2.0 门面尊重显式首选尺寸，无显式值时按列宽/行数自然派生）
        final JLabel info = tipLabel("滚轮在表格内滚动，表头保持不动。");
        t.setRowClickListener(row -> info.setText("点击第 " + (row + 1) + " 行："
            + t.getValueAt(row, 0) + " · 工号 " + t.getValueAt(row, 1) + " · " + t.getValueAt(row, 2)));
        t.setPreferredSize(new Dimension(482, 200));
        return section("C1 固定表头 + 纵向滚动 — 20 行数据、视口仅约 165px；"
            + "表头始终吸顶，滚轮在表格内纵向滚动。", t, info);
    }

    // ============ C2 冻结列元数据 + 横向滚动 ============
    private static JPanel section2() {
        AstTableColumn name = new AstTableColumn("姓名", 100, AstTable.Align.LEFT, false, AstTableColumn.Fixed.LEFT, null);
        AstTableColumn dept = new AstTableColumn("部门", 160);
        AstTableColumn addr = new AstTableColumn("办公地址", 220);
        AstTableColumn tel = new AstTableColumn("手机号", 150, AstTable.Align.CENTER);
        AstTableColumn op = new AstTableColumn("操作", 110, AstTable.Align.CENTER, false, AstTableColumn.Fixed.RIGHT, null);
        AstTable t = new AstTable(new AstTableColumn[]{name, dept, addr, tel, op});
        String[] depts = {"平台研发部", "产品设计部", "运营部"};
        for (int i = 1; i <= 10; i++)
            t.addRow("员工" + i, depts[i % depts.length],
                "上海市浦东新区张江高科技园区博云路 " + i + " 号", "138001380" + (i % 10), "编辑 删除");
        // 宿主宽 430 窄于总宽(740) → 可横向滚动（视口约束经显式 setPreferredSize 生效）
        t.setPreferredSize(new Dimension(430, 210));
        return section("C2 冻结列（Fixed.LEFT/RIGHT）— 总宽 740px 而视口仅 430px：「姓名」列<b>固定左缘</b>、"
            + "「操作」列<b>固定右缘</b>，拖底部横向滚动条（或 <b>Shift+滚轮</b>）滚动中间列时，两带保持可见，"
            + "带间画 1px 分隔线；冻结列照常参与点选/排序/编辑。", t);
    }

    // ============ C3 多级表头 ============
    private static JPanel section3() {
        AstTableColumn city = new AstTableColumn("城市", 110);
        AstTableColumn street = new AstTableColumn("街道", 190);
        AstTableColumn addr = new AstTableColumn("地址", Arrays.asList(city, street));
        AstTable t = new AstTable(new AstTableColumn[]{
            new AstTableColumn("姓名", 100), addr, new AstTableColumn("年龄", 80, AstTable.Align.CENTER)});
        t.addRow("张三", "上海市", "浦东新区张江路 100 号", 28);
        t.addRow("李四", "北京市", "海淀区中关村大街 1 号", 34);
        t.addRow("王五", "广州市", "天河区珠江新城 8 号", 22);
        return section("C3 多级表头 — 父列「地址」跨「城市 / 街道」两列居中显示（两段式表头：组行 + 叶子行，"
            + "表头占两行高度，叶子行画子列自身标题），叶子顺序仍为 姓名 → 城市 → 街道 → 年龄；"
            + "组行点击不触发排序，子列表头点击照常排序。", t);
    }

    // ============ C4 单选 / 多选 ============
    private static JPanel section4() {
        AstTable t = new AstTable(new AstTableColumn[]{
            new AstTableColumn("姓名", 110),
            new AstTableColumn("部门", 160),
            new AstTableColumn("年龄", 90, AstTable.Align.CENTER),
        });
        addEmployees(t, 6);
        final JLabel info = tipLabel("当前：单选 — 点击行选中（选择状态由表格内核维护）");
        t.setRowClickListener(row -> info.setText(
            (t.getModel().getSelectionMode() == AstTableModel.SelectionMode.MULTIPLE ? "多选" : "单选")
            + "：点击第 " + (row + 1) + " 行「" + t.getValueAt(row, 0) + "」，getSelectedRow() = "
            + t.getSelectedRow()));

        final AstButton modeBtn = new AstButton("切换为多选", AstButton.PRIMARY, false);
        modeBtn.addActionListener(e -> {
            boolean multi = t.getModel().getSelectionMode() == AstTableModel.SelectionMode.MULTIPLE;
            t.setSelectionMode(multi ? AstTable.SELECTION_SINGLE : AstTable.SELECTION_MULTIPLE);
            modeBtn.setText(multi ? "切换为多选" : "切换为单选");
            info.setText("已切换为" + (multi ? "单选" : "多选")
                + " — 多选时单击置选中（替换），Ctrl+单击 加选/取消，Shift+单击 扩展区间");
        });
        AstButton selBtn = new AstButton("选中首行 / 清空", AstButton.DEFAULT, false);
        selBtn.addActionListener(e -> {
            boolean had = t.getSelectedRow() != -1;
            t.setSelectedRow(had ? -1 : 0);
            info.setText(had ? "已 setSelectedRow(-1) 清空选择"
                : "已 setSelectedRow(0) 选中首行，getSelectedRow() = " + t.getSelectedRow());
        });
        AstButton readBtn = new AstButton("读取选中集合", AstButton.INFO, false);
        readBtn.addActionListener(e -> info.setText("getSelectedRows() = " + Arrays.toString(t.getSelectedRows())
            + " · getSelectedRow() = " + t.getSelectedRow()
            + (t.getSelectedRows().length == 0 ? "（无选中）" : "（数据视图行号，0 起，升序）")));
        AstButton batchBtn = new AstButton("批量选中 1/3/5 行", AstButton.PRIMARY, false);
        batchBtn.addActionListener(e -> {
            t.setSelectedRows(new int[]{0, 2, 4});
            info.setText("已 setSelectedRows({0,2,4})，getSelectedRows() = "
                + Arrays.toString(t.getSelectedRows()));
        });
        AstButton clearBtn = new AstButton("清空多选", AstButton.DEFAULT, false);
        clearBtn.addActionListener(e -> {
            t.clearRowSelection();
            info.setText("已 clearRowSelection() 清空，getSelectedRows().length = " + t.getSelectedRows().length);
        });
        return section("C4 单选 / 多选 — 单选：点击行选中；多选：<b>Ctrl+单击</b> 加选/取消、"
            + "<b>Shift+单击</b> 扩展区间、<b>Ctrl+A</b> 全选。2.0 选择状态由内核维护："
            + "单行经 getSelectedRow / setSelectedRow 读写，批量经 "
            + "<b>getSelectedRows / setSelectedRows / clearRowSelection</b> 读写（数据视图行口径、升序）。"
            , t, info, buttonRow(modeBtn, selBtn, readBtn, batchBtn, clearBtn));
    }

    // ============ C5 排序 ============
    private static JPanel section5() {
        AstTableColumn age = new AstTableColumn("年龄", 90, AstTable.Align.CENTER, true, AstTableColumn.Fixed.NONE, false, null);
        AstTableColumn name = new AstTableColumn("姓名", 110, AstTable.Align.LEFT, true, AstTableColumn.Fixed.NONE, false, null);
        AstTable t = new AstTable(new AstTableColumn[]{name, age, new AstTableColumn("部门", 160)});
        t.addRow("王五", 22, "运营部");
        t.addRow("张三", 34, "平台研发部");
        t.addRow("李四", 28, "产品设计部");
        t.addRow("赵六", 45, "市场部");
        final JLabel info = tipLabel("点击「姓名 / 年龄」表头循环切换：无 → 升序 ▲ → 降序 ▼ → 无");
        AstButton ascBtn = new AstButton("年龄升序", AstButton.PRIMARY, false);
        AstButton descBtn = new AstButton("年龄降序", AstButton.DEFAULT, false);
        AstButton noneBtn = new AstButton("取消排序", AstButton.DEFAULT, false);
        ascBtn.addActionListener(e -> { t.setSort(1, AstTableModel.SortDir.ASC); info.setText("年龄升序：22, 28, 34, 45"); });
        descBtn.addActionListener(e -> { t.setSort(1, AstTableModel.SortDir.DESC); info.setText("年龄降序：45, 34, 28, 22"); });
        noneBtn.addActionListener(e -> { t.setSort(1, AstTableModel.SortDir.NONE); info.setText("已取消排序，恢复原始行序"); });
        return section("C5 排序 — 可排序列（姓名/年龄）表头右侧画方向箭头，点击循环切换；"
            + "数值按大小、文本按字典序比较。", t, info, buttonRow(ascBtn, descBtn, noneBtn));
    }

    // ============ C6 筛选 ============
    private static JPanel section6() {
        AstTableColumn city = new AstTableColumn("城市", 130, AstTable.Align.LEFT, false, AstTableColumn.Fixed.NONE, true, null);
        AstTable t = new AstTable(new AstTableColumn[]{
            new AstTableColumn("姓名", 110), city, new AstTableColumn("人数", 90, AstTable.Align.CENTER)});
        t.addRow("张三", "上海市", 120);
        t.addRow("李四", "北京市", 200);
        t.addRow("王五", "广州市", 150);
        t.addRow("赵六", "上海市", 90);
        final JTextField qf = new JTextField(10);
        final JLabel info = tipLabel("输入关键词后点「按城市筛选」即过滤；2.0 表头漏斗入口由 setFilter API 取代。");
        AstButton applyBtn = new AstButton("按城市筛选", AstButton.PRIMARY, false);
        applyBtn.addActionListener(e -> {
            String q = qf.getText().trim();
            t.setFilter(1, q);
            info.setText(q.isEmpty() ? "筛选条件为空，已显示全部 " + t.getRowCount() + " 行"
                : "筛选城市含「" + q + "」，剩余 " + t.getRowCount() + " 行");
        });
        AstButton clearBtn = new AstButton("清空筛选", AstButton.DEFAULT, false);
        clearBtn.addActionListener(e -> { qf.setText(""); t.clearFilter(); info.setText("已清空筛选，恢复 " + t.getRowCount() +  " 行"); });
        return section("C6 筛选 — 按叶子列文本子串过滤（多列 AND），筛选后视图行重建，合计/排序均基于筛选结果；"
            + "筛选到 0 行时显示空状态。", t, info, buttonRow(labeled("关键词：", qf), applyBtn, clearBtn));
    }

    // ============ C7 展开行 ============
    private static JPanel section7() {
        AstTable t = new AstTable(new AstTableColumn[]{
            new AstTableColumn("姓名", 110),
            new AstTableColumn("部门", 170),
            new AstTableColumn("年龄", 90, AstTable.Align.CENTER),
        });
        final String[] names = {"张三", "李四", "王五", "赵六", "孙七"};
        final String[] depts = {"平台研发部", "产品设计部", "运营部", "市场部", "平台研发部"};
        final int[] ages = {28, 34, 22, 45, 31};
        for (int i = 0; i < names.length; i++) t.addRow(names[i], depts[i], ages[i]);
        t.setRowExpandText(raw -> "第 " + (raw + 1) + " 行详情 — " + names[raw] + " · " + depts[raw]
            + " · 年龄 " + ages[raw] + " · 工位 A-" + (100 + raw) + " · 直属上级：部门负责人");
        final JLabel info = tipLabel("点击第一列行首的 ▶ 按钮展开/收起详情（展开状态由表格内核维护）；"
            + "2.0 双击单元格已改为进入编辑，展开只经行首按钮。");
        AstButton countBtn = new AstButton("读取行数", AstButton.INFO, false);
        countBtn.addActionListener(e -> info.setText("getRowCount() = " + t.getRowCount()
            + "（数据 " + names.length + " 行 + 已展开详情 " + Math.max(0, t.getRowCount() - names.length) + " 行，1.x 同口径含展开行）"));
        return section("C7 展开行 — 每行第一列行首有 ▶/▼ 展开按钮，点击即切换；"
            + "展开时该行下方插入 80px 详情区块（视口按未展开高度约束，展开后表格内滚动）。", t, info, buttonRow(countBtn));
    }

    // ============ C8 表尾合计行 ============
    private static JPanel section8() {
        AstTable t = new AstTable(new AstTableColumn[]{
            new AstTableColumn("姓名", 110),
            new AstTableColumn("部门", 170),
            new AstTableColumn("月薪", 110, AstTable.Align.RIGHT),
        });
        t.addRow("张三", "平台研发部", 18000);
        t.addRow("李四", "产品设计部", 15000);
        t.addRow("王五", "运营部", 12000);
        final JLabel info = tipLabel("表尾合计行：未注册列留空，首列显示「合计」标签。");
        AstButton sumBtn = new AstButton("月薪求和", AstButton.PRIMARY, false);
        sumBtn.addActionListener(e -> {
            t.setSummary(2, null); // null → 默认求和
            info.setText("月薪合计 = " + t.getModel().getSummary(2) + " 元");
        });
        AstButton avgBtn = new AstButton("月薪平均", AstButton.SUCCESS, false);
        avgBtn.addActionListener(e -> { t.setSummary(2, AstTableModel.AVG); info.setText("月薪平均 = " + t.getModel().getSummary(2)); });
        AstButton hideBtn = new AstButton("隐藏合计行", AstButton.DEFAULT, false);
        hideBtn.addActionListener(e -> { t.clearSummary(); info.setText("已隐藏表尾合计行"); });
        return section("C8 表尾合计行 — 注册聚合器后表尾合计行自动显示；"
            + "合计基于<b>当前筛选后的行</b>，筛选变化会实时重算。", t, info, buttonRow(sumBtn, avgBtn, hideBtn));
    }

    // ============ C9 合并数据 + 状态行 ============
    private static JPanel section9() {
        AstTable t = new AstTable(new AstTableColumn[]{
            new AstTableColumn("区域", 100, AstTable.Align.CENTER),
            new AstTableColumn("城市", 130),
            new AstTableColumn("销售额(万)", 120, AstTable.Align.RIGHT),
        });
        t.addRow("华东", "上海市", 120);
        t.addRow("华东", "杭州市", 90);
        t.addRow("华南", "广州市", 80);
        t.addRow("华南", "深圳市", 110);
        // 「区域」列纵向合并数据：华东跨 2 行、华南跨 2 行（2.0 内核暂不渲染合并视觉，API 保留）
        t.setSpan(0, 0, 2, 1);
        t.setSpan(2, 0, 2, 1);
        // 状态行：整行着色
        t.setRowStatus(1, AstTableModel.Status.SUCCESS);
        t.setRowStatus(3, AstTableModel.Status.WARNING);
        final JLabel info = tipLabel("「区域」列已注册纵向合并数据（2.0 未实现合并视觉，API 保留）；"
            + "第 2 行成功绿、第 4 行警告橙。");
        AstButton addDangerBtn = new AstButton("标记第 3 行为危险", AstButton.DANGER, false);
        addDangerBtn.addActionListener(e -> { t.setRowStatus(2, AstTableModel.Status.DANGER); info.setText("第 3 行已标记为「危险」红色底"); });
        AstButton mergeCityBtn = new AstButton("注册城市列横向合并", AstButton.DEFAULT, false);
        mergeCityBtn.addActionListener(e -> { t.setSpan(0, 1, 1, 2);
            info.setText("城市列第 1 行已注册横向合并 2 列（2.0 未实现合并视觉，API 保留，画面不变）"); });
        return section("C9 合并数据 + 带状态表格 — 合并经 setSpan 注册（锚点/跨行跨列数据与校验行为保留，"
            + "2.0 内核暂不渲染合并视觉）；状态行用主题色的浅色底 + 主文本色（满足 WCAG 对比度）。",
            t, info, buttonRow(addDangerBtn, mergeCityBtn));
    }

    // ============ 综合示例 ============
    private static JPanel sectionAll() {
        AstTableColumn name = new AstTableColumn("姓名", 100, AstTable.Align.LEFT, false, AstTableColumn.Fixed.LEFT, null);
        AstTableColumn city = new AstTableColumn("城市", 110, AstTable.Align.LEFT, false, AstTableColumn.Fixed.NONE, true, null);
        AstTableColumn street = new AstTableColumn("街道", 180);
        AstTableColumn addr = new AstTableColumn("地址", Arrays.asList(city, street));
        AstTableColumn age = new AstTableColumn("年龄", 90, AstTable.Align.CENTER, true, AstTableColumn.Fixed.NONE, false, null);
        AstTableColumn salary = new AstTableColumn("月薪", 110, AstTable.Align.RIGHT, false, AstTableColumn.Fixed.NONE, false, null);
        AstTable t = new AstTable(new AstTableColumn[]{name, addr, age, salary});
        t.addRow("张三", "上海市", "浦东新区张江路 100 号", 28, 18000);
        t.addRow("李四", "北京市", "海淀区中关村大街 1 号", 34, 22000);
        t.addRow("王五", "广州市", "天河区珠江新城 8 号", 22, 12000);
        t.addRow("赵六", "上海市", "徐汇区漕溪北路 25 号", 45, 26000);
        t.setSelectionMode(AstTable.SELECTION_MULTIPLE);   // C4
        t.setSummary(3, null);                             // C8：叶子列 3 = 月薪
        t.setRowExpandText(raw -> "综合示例 · 第 " + (raw + 1) + " 行：多级表头 / 多选 / 排序 / 筛选 / 展开 / 合计 / 状态行均可用");
        t.setRowStatus(2, AstTableModel.Status.INFO);      // C9

        final JLabel info = tipLabel("已启用：多级表头 + 多选 + 年龄排序 + 城市筛选 + 行首 ▶ 展开 + 月薪合计 + 状态行"
            + "（姓名列 Fixed.LEFT 冻结左缘，横向滚动时保持可见）。");
        t.setRowClickListener(row -> info.setText("点击第 " + (row + 1) + " 行「" + t.getValueAt(row, 0)
            + "」，getSelectedRow() = " + t.getSelectedRow() + "，月薪合计 " + t.getModel().getSummary(3)));
        AstButton ascBtn = new AstButton("年龄升序", AstButton.PRIMARY, false);
        ascBtn.addActionListener(e -> { t.setSort(2, AstTableModel.SortDir.ASC); info.setText("按年龄升序（叶子列 2）；合计仍为 " + t.getModel().getSummary(3)); });
        AstButton filterBtn = new AstButton("只看上海", AstButton.SUCCESS, false);
        filterBtn.addActionListener(e -> { t.setFilter(1, "上海"); info.setText("筛选城市含「上海」，剩余 " + t.getRowCount() + " 行，合计 " + t.getModel().getSummary(3)); });
        AstButton clearBtn = new AstButton("重置", AstButton.DEFAULT, false);
        clearBtn.addActionListener(e -> {
            t.clearFilter(); t.setSort(2, AstTableModel.SortDir.NONE);
            info.setText("已重置筛选与排序，共 " + t.getRowCount() + " 行，合计 " + t.getModel().getSummary(3));
        });
        return section("综合示例 — 一张表同时叠加 C2~C9 能力：冻结列、多级表头、多选、排序、筛选、展开行、合计行、状态行"
            + "（C9 合并视觉 2.0 未实现，仅数据 API 保留）。",
            t, info, buttonRow(ascBtn, filterBtn, clearBtn));
    }

    // ===================== 工具方法 =====================

    private static void addEmployees(AstTable t, int n) {
        String[] names = {"张三", "李四", "王五", "赵六", "孙七", "周八", "吴九", "郑十"};
        String[] depts = {"平台研发部", "产品设计部", "运营部", "市场部"};
        for (int i = 0; i < n; i++)
            t.addRow(names[i % names.length] + (i >= names.length ? (i / names.length + 1) : ""),
                depts[i % depts.length], 22 + (i * 3) % 20);
    }

    private static JLabel tipLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(ThemeManager.getCurrent().getFontSmall());
        l.setForeground(new Color(0x606266));
        return l;
    }

    private static JPanel buttonRow(JComponent... items) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        for (JComponent c : items) p.add(c);
        return p;
    }

    private static JPanel labeled(String text, JComponent c) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        p.add(new JLabel(text));
        p.add(c);
        return p;
    }

    /**
     * 构造一个标签页主体：说明文字 + 表格（保持自然首选尺寸） + 可选控件行。
     *
     * @param tip     说明文字（支持简单 HTML）
     * @param table   表格/表格宿主组件
     * @param extras  可选的控件行（纵向叠放）
     * @return 标签页主体面板
     */
    private static JPanel section(String tip, JComponent table, JComponent... extras) {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBorder(new EmptyBorder(14, 16, 14, 16));
        JLabel l = new JLabel("<html><body style='width:640px'>" + tip + "</body></html>");
        l.setFont(ThemeManager.getCurrent().getFontSmall());
        l.setBorder(new EmptyBorder(0, 0, 4, 0));
        p.add(l, BorderLayout.NORTH);

        // FlowLayout 保持组件自身 preferred 尺寸（BorderLayout/GridLayout 会拉伸宽度，
        // 使 C1/C2 的视口宽于内容，反而看不到内部纵向滚动条与横向滚动条）。
        JPanel holder = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        holder.add(table);
        p.add(holder, BorderLayout.CENTER);

        if (extras.length > 0) {
            JPanel south = new JPanel();
            south.setLayout(new BoxLayout(south, BoxLayout.Y_AXIS));
            for (JComponent c : extras) { c.setAlignmentX(Component.LEFT_ALIGNMENT); south.add(c); south.add(Box.createVerticalStrut(6)); }
            p.add(south, BorderLayout.SOUTH);
        }
        return p;
    }

    // ===================== 自检 =====================

    private static JPanel[] allSections() {
        return new JPanel[]{section1(), section2(), section3(), section4(), section5(),
            section6(), section7(), section8(), section9(), sectionAll()};
    }

    /** 在容器树中定位第一个 AstTable（自检断言 demo 真实组件用）。 */
    private static AstTable findTable(Container c) {
        for (Component comp : c.getComponents()) {
            if (comp instanceof AstTable) return (AstTable) comp;
            if (comp instanceof Container) {
                AstTable t = findTable((Container) comp);
                if (t != null) return t;
            }
        }
        return null;
    }

    /** 在容器树中定位第一个 JScrollPane（demo 层公开 Swing 遍历，取内核视口/横向滚动条用）。 */
    private static JScrollPane findScrollPane(Container c) {
        for (Component comp : c.getComponents()) {
            if (comp instanceof JScrollPane) return (JScrollPane) comp;
            if (comp instanceof Container) {
                JScrollPane sp = findScrollPane((Container) comp);
                if (sp != null) return sp;
            }
        }
        return null;
    }

    /** 递归布局子树（无窗口离屏几何断言用，组件 selfCheck 同式）。 */
    private static void layoutDeep(Container c) {
        c.doLayout();
        for (int i = 0; i < c.getComponentCount(); i++) {
            Component ch = c.getComponent(i);
            if (ch instanceof Container) layoutDeep((Container) ch);
        }
    }

    /** 离屏绘制组件并返回图像（含内核冻结覆盖层在内整棵子树的当前状态）。 */
    private static BufferedImage paintImage(JComponent c) {
        BufferedImage img = new BufferedImage(Math.max(1, c.getWidth()), Math.max(1, c.getHeight()),
            BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { c.paint(g); } finally { g.dispose(); }
        return img;
    }

    /** 两图指定区域（含端点）逐像素一致（冻结带滚动不变性断言用，组件 selfCheck 同口径）。 */
    private static boolean regionsEqual(BufferedImage a, BufferedImage b, int x0, int y0, int x1, int y1) {
        for (int y = y0; y <= y1; y++)
            for (int x = x0; x <= x1; x++)
                if (a.getRGB(x, y) != b.getRGB(x, y)) return false;
        return true;
    }

    /**
     * 离屏构建并绘制全部标签页，验证各能力组合不抛异常；
     * 并对 demo 真实组件断言 2.0 门面 API 的行为（T4 同步）：
     * C2 冻结带存在与滚动不变性（横向滚动前后左/右冻结带逐像素不变、中间滚动列变化）、
     * C3 组表两段式表头（高度 2× 单行）与叶子顺序、C4 批量选择 API（setSelectedRows/
     * getSelectedRows 往返 + 模型镜像 + clearRowSelection）与单行读写、C7 行数口径。
     */
    static void selfCheck() {
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    JFrame jf = new JFrame("AstTableDemo SC");
                    jf.setSize(960, 700);
                    jf.setVisible(true);
                    try {
                        JPanel[] sections = allSections();
                        for (int i = 0; i < sections.length; i++) {
                            JPanel p = sections[i];
                            jf.setContentPane(new JScrollPane(p));
                            jf.validate();
                            Dimension d = p.getPreferredSize();
                            int w = Math.max(1, d.width), h = Math.max(1, d.height);
                            p.setSize(w, h);
                            p.doLayout();
                            BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                            Graphics2D g = img.createGraphics();
                            try { p.paint(g); } finally { g.dispose(); }
                        }
                        assert sections.length == 10 : "AstTableDemo 应有 10 个标签页";

                        // C2 断言（对 demo 真实表格，T4）：T3 起内核真实渲染冻结带 ——
                        // 冻结带存在 + 滚动不变性：横向滚动前后左/右冻结带逐像素不变、
                        // 中间滚动列变化（证明滚动真实发生）。经公开 Swing 遍历取内核
                        // JScrollPane（视口 + 横向滚动条），冻结带宽 = 首列「姓名」100px /
                        // 末列「操作」110px 声明宽（内核冻结集合 = 连续前缀/后缀，demo 列声明即口径）
                        AstTable t2f = findTable(sections[1]);
                        assert t2f != null && t2f.getColumnCount() == 5 : "C2 冻结 demo 表应定位且 5 列";
                        t2f.setSize(t2f.getPreferredSize());
                        layoutDeep(t2f);
                        JScrollPane sp2 = findScrollPane(t2f);
                        assert sp2 != null : "C2 内核滚动容器应定位";
                        JScrollBar hsb2 = sp2.getHorizontalScrollBar();
                        int vw2 = sp2.getViewport().getWidth();
                        final int FLW = 100, FRW = 110;     // 左/右冻结带宽度（首/末叶子列声明宽）
                        assert hsb2.getMaximum() > hsb2.getVisibleAmount()
                            : "C2 前置：内容 740px 超视口，横向滚动条应就位";
                        assert vw2 > FLW + FRW && vw2 < t2f.getTotalWidth()
                            : "C2 前置：视口窄于总宽且容纳两带, vw=" + vw2;
                        BufferedImage pa2 = paintImage(t2f);
                        hsb2.setValue(hsb2.getMaximum());   // 横向滚动到最右（组件 scrollHorizontalTo 同路径）
                        BufferedImage pb2 = paintImage(t2f);
                        // 比较区 = 表头 + 数据区（视口底缘以上）：横向滚动条本身画在 facade
                        // 底部条带内，其滑块位置随滚动改变，不属冻结语义，须排除
                        Rectangle vpB2 = SwingUtilities.convertRectangle(
                            sp2, sp2.getViewport().getBounds(), t2f);
                        int y2 = vpB2.y + vpB2.height - 1;
                        assert !regionsEqual(pa2, pb2, FLW + 1, 0, vw2 - FRW - 2, y2)
                            : "C2 中间滚动列随横向滚动变化（滚动真实发生）";
                        assert regionsEqual(pa2, pb2, 0, 0, FLW - 1, y2)
                            : "C2 左冻结带（含表头）滚动逐像素不变";
                        assert regionsEqual(pa2, pb2, vw2 - FRW, 0, vw2 - 1, y2)
                            : "C2 右冻结带（含表头）滚动逐像素不变";
                        hsb2.setValue(0);

                        // C3 断言（对 demo 真实表格，T4）：组表两段式表头 —— 高度 = 2× 单行表头
                        // （与 C1 无组表对照），叶子顺序 姓名→城市→街道→年龄；两段式渲染
                        // 已由上方逐页离屏绘制冒烟覆盖
                        AstTable t3d = findTable(sections[2]);
                        AstTable t1d = findTable(sections[0]);
                        assert t3d != null && t1d != null : "C3/C1 demo 表应定位";
                        assert t3d.getColumnCount() == 4 : "C3 叶子列数 4, got " + t3d.getColumnCount();
                        assert t3d.getHeaderHeight() == 2 * t1d.getHeaderHeight()
                            : "C3 组表表头 = 2×单行表头, got " + t3d.getHeaderHeight()
                              + " vs 单行 " + t1d.getHeaderHeight();
                        List<AstTableColumn> leaves3 = t3d.getModel().getLeafColumns();
                        assert leaves3.size() == 4 && "城市".equals(leaves3.get(1).title)
                            && "街道".equals(leaves3.get(2).title) : "C3 叶子顺序 姓名→城市→街道→年龄";

                        // C4 断言（对 demo 真实表格）：选择状态由内核维护，经门面 getSelectedRow/
                        // setSelectedRow 读写一致；模式镜像（demo 点击读数与按钮切互的口径）
                        AstTable t4 = findTable(sections[3]);
                        assert t4 != null && t4.getRowCount() == 6 : "C4 demo 表应定位且有 6 行";
                        assert t4.getSelectedRow() == -1 : "C4 初始无选中";
                        t4.setSelectedRow(2);
                        assert t4.getSelectedRow() == 2 : "C4 setSelectedRow(2) 读回应为 2, got " + t4.getSelectedRow();
                        t4.setSelectedRow(-1);
                        assert t4.getSelectedRow() == -1 : "C4 setSelectedRow(-1) 清空选择";
                        t4.setSelectionMode(AstTable.SELECTION_MULTIPLE);
                        assert t4.getModel().getSelectionMode() == AstTableModel.SelectionMode.MULTIPLE
                            : "C4 模式应镜像到模型（demo 点击读数口径）";
                        t4.setSelectionMode(AstTable.SELECTION_SINGLE);
                        assert t4.getSelectedRow() == -1 : "C4 切回单选清空选择";

                        // C4 批量 API 断言（T4，demo「批量选中/读取集合/清空多选」按钮同口径）：
                        // setSelectedRows 往返 + 模型镜像 + clearRowSelection 双侧清空
                        t4.setSelectionMode(AstTable.SELECTION_MULTIPLE);
                        t4.setSelectedRows(new int[]{0, 2, 4});
                        assert Arrays.equals(t4.getSelectedRows(), new int[]{0, 2, 4})
                            : "C4 批量选中往返 {0,2,4}, got " + Arrays.toString(t4.getSelectedRows());
                        assert t4.getModel().getSelectedViewRows().equals(
                            new HashSet<Integer>(Arrays.asList(0, 2, 4)))
                            : "C4 批量选中镜像到模型 {0,2,4}, got " + t4.getModel().getSelectedViewRows();
                        t4.clearRowSelection();
                        assert t4.getSelectedRows().length == 0 && t4.getSelectedRow() == -1
                            && t4.getModel().getSelectedViewRows().isEmpty()
                            : "C4 clearRowSelection 双侧清空";
                        t4.setSelectionMode(AstTable.SELECTION_SINGLE);   // 复位为 demo 初始口径

                        // C7 断言（对 demo 真实表格）：展开文本已配置、getRowCount = 数据行数
                        // （1.x 口径：未展开时不含详情行；展开交互由内核自检覆盖，demo 层无公开切换 API）
                        AstTable t7 = findTable(sections[6]);
                        assert t7 != null && t7.getRowCount() == 5
                            : "C7 demo 表应定位且 getRowCount=5, got " + (t7 == null ? -1 : t7.getRowCount());
                        assert t7.getModel().rawRowCount() == 5 : "C7 模型原始行数 5";
                    } finally {
                        jf.dispose();
                    }
                }
            });
        } catch (Throwable t) {
            err[0] = t;
        }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstTableDemo self-check OK");
    }
}
