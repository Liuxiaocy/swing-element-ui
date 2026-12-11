package org.swelement.agent;

import org.junit.After;
import org.junit.Test;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.ui.AstAlarmPanel;
import org.swelement.ui.AstBreadcrumb;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstCheckbox;
import org.swelement.ui.AstColorPicker;
import org.swelement.ui.AstCommandPalette;
import org.swelement.ui.AstDescriptions;
import org.swelement.ui.AstFloatField;
import org.swelement.ui.AstMentions;
import org.swelement.ui.AstPagination;
import org.swelement.ui.AstParetoChart;
import org.swelement.ui.AstProgress;
import org.swelement.ui.AstSearchInput;
import org.swelement.ui.AstSplitButton;
import org.swelement.ui.AstStatistic;
import org.swelement.ui.AstTabs;
import org.swelement.ui.AstTag;
import org.swelement.ui.AstUpload;

import javax.accessibility.AccessibleAction;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.accessibility.AccessibleState;
import javax.swing.JComponent;
import javax.swing.JPanel;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * 语义无障碍契约（规范 §3.8，批次三 · 3a 交互件 + 3b 展示件）：
 * <ul>
 *   <li>顶层类角色精确等于映射表（设计 §4：3a 交互件 + 3b 展示件族），目录全部条目角色非 null，
 *       且非 PANEL 白名单（3b 设计 §5）之外的条目不得回落 PANEL；</li>
 *   <li>交互组件暴露 >= 1 个无障碍动作，执行等价于点击一次；</li>
 *   <li>状态集随 enabled / selected 正确增减（ENABLED / CHECKED）。</li>
 * </ul>
 * 放在 org.swelement.agent 包：UiRenderTool 富默认值工厂与 CatalogRef 目录枚举均包内可见。
 * 零窗口：只触碰 Accessible API，不渲染。
 */
public class AccessibilityContractTest {

    /** 工厂产出的组件，测试后统一 dispose（注销主题、语言监听——UiRenderToolTest 先例）。 */
    private final List<JComponent> made = new ArrayList<JComponent>();

    @After
    public void disposeMade() {
        for (JComponent c : made) {
            if (c instanceof AstAbstractComponent) ((AstAbstractComponent) c).dispose();
        }
        made.clear();
    }

    /** 顶层类 -> 期望角色（设计 §4 映射表，钉死漂移；内部行类见 AccessibilityInnerRowTest）。 */
    private static Map<String, AccessibleRole> expectedRoles() {
        Map<String, AccessibleRole> m = new LinkedHashMap<String, AccessibleRole>();
        m.put("org.swelement.ui.AstButton", AccessibleRole.PUSH_BUTTON);
        m.put("org.swelement.ui.AstCloseButton", AccessibleRole.PUSH_BUTTON);
        m.put("org.swelement.ui.AstFloatButton", AccessibleRole.PUSH_BUTTON);
        m.put("org.swelement.ui.AstSplitButton", AccessibleRole.PUSH_BUTTON);
        m.put("org.swelement.ui.AstCheckbox", AccessibleRole.CHECK_BOX);
        m.put("org.swelement.ui.AstTriStateCheckBox", AccessibleRole.CHECK_BOX);
        m.put("org.swelement.ui.AstRadio", AccessibleRole.RADIO_BUTTON);
        m.put("org.swelement.ui.AstSwitch", AccessibleRole.TOGGLE_BUTTON);   // JDK8 无 SWITCH 角色
        m.put("org.swelement.ui.AstRate", AccessibleRole.SLIDER);
        m.put("org.swelement.ui.AstSlider", AccessibleRole.SLIDER);
        m.put("org.swelement.ui.AstSegmented", AccessibleRole.PAGE_TAB_LIST);
        m.put("org.swelement.ui.AstTree", AccessibleRole.TREE);
        m.put("org.swelement.ui.AstCalendar", AccessibleRole.PANEL);
        m.put("org.swelement.ui.AstCarousel", AccessibleRole.PANEL);
        m.put("org.swelement.ui.AstCommandPalette", AccessibleRole.COMBO_BOX);
        m.put("org.swelement.ui.AstDropdown", AccessibleRole.COMBO_BOX);
        m.put("org.swelement.ui.AstCascader", AccessibleRole.PANEL);          // 容器；TriggerField=COMBO_BOX 见 InnerRowTest
        m.put("org.swelement.ui.AstSelect", AccessibleRole.PANEL);
        m.put("org.swelement.ui.AstPagination", AccessibleRole.PANEL);
        m.put("org.swelement.ui.AstInputNumber", AccessibleRole.SPIN_BOX);
        m.put("org.swelement.ui.AstMenu", AccessibleRole.MENU);
        m.put("org.swelement.ui.AstTimePicker", AccessibleRole.COMBO_BOX);
        m.put("org.swelement.ui.AstTreeSelect", AccessibleRole.COMBO_BOX);
        // —— 批次三 · 3b 展示件族（3b 设计 §4 映射表）——
        // 文本/标签 → LABEL
        m.put("org.swelement.ui.AstStyledLabel", AccessibleRole.LABEL);
        m.put("org.swelement.ui.AstMarkdown", AccessibleRole.LABEL);
        m.put("org.swelement.ui.AstTypewriter", AccessibleRole.LABEL);
        m.put("org.swelement.ui.AstEllipsis", AccessibleRole.LABEL);
        m.put("org.swelement.ui.AstTag", AccessibleRole.LABEL);
        m.put("org.swelement.ui.AstBadge", AccessibleRole.LABEL);
        m.put("org.swelement.ui.AstStatistic", AccessibleRole.LABEL);
        // 分隔 → SEPARATOR
        m.put("org.swelement.ui.AstDivider", AccessibleRole.SEPARATOR);
        // 图形 → ICON
        m.put("org.swelement.ui.AstIcon", AccessibleRole.ICON);
        m.put("org.swelement.ui.AstImage", AccessibleRole.ICON);
        m.put("org.swelement.ui.AstAvatar", AccessibleRole.ICON);
        // 进度 → PROGRESS_BAR
        m.put("org.swelement.ui.AstProgress", AccessibleRole.PROGRESS_BAR);
        m.put("org.swelement.ui.AstCircularProgress", AccessibleRole.PROGRESS_BAR);
        m.put("org.swelement.ui.AstLoading", AccessibleRole.PROGRESS_BAR);
        m.put("org.swelement.ui.AstGauge", AccessibleRole.PROGRESS_BAR);
        // 表格 / 页签
        m.put("org.swelement.ui.AstTable", AccessibleRole.TABLE);
        m.put("org.swelement.ui.AstTabs", AccessibleRole.PAGE_TAB_LIST);
        // 列表语义（ui 四件 + composite 例外三件）
        m.put("org.swelement.ui.AstChatList", AccessibleRole.LIST);
        m.put("org.swelement.ui.AstTimeline", AccessibleRole.LIST);
        m.put("org.swelement.ui.AstDescriptions", AccessibleRole.LIST);
        m.put("org.swelement.ui.AstListPage", AccessibleRole.LIST);
        m.put("org.swelement.composite.AstListPage", AccessibleRole.LIST);
        m.put("org.swelement.composite.AstRecordList", AccessibleRole.LIST);
        m.put("org.swelement.composite.AstFormList", AccessibleRole.LIST);
        // 反馈 → ALERT / TOOL_TIP（AstMessageBox/AstTooltip/AstRichTooltip 是静态窗口 API——
        // 非 JComponent、无基类钩子，2026-12-09 控制器裁定 2 口径，角色落点在内层面板，不进本表）
        m.put("org.swelement.ui.AstAlert", AccessibleRole.ALERT);
        m.put("org.swelement.ui.AstPopconfirm", AccessibleRole.TOOL_TIP);
        m.put("org.swelement.ui.AstContextMenu", AccessibleRole.MENU);
        // 图表/图形 → CANVAS（AstChart 基类一处声明 10 子类白得 + 图形近似族 11 件）
        m.put("org.swelement.ui.AstBarChart", AccessibleRole.CANVAS);
        m.put("org.swelement.ui.AstLineChart", AccessibleRole.CANVAS);
        m.put("org.swelement.ui.AstPieChart", AccessibleRole.CANVAS);
        m.put("org.swelement.ui.AstRadarChart", AccessibleRole.CANVAS);
        m.put("org.swelement.ui.AstScatterChart", AccessibleRole.CANVAS);
        m.put("org.swelement.ui.AstBoxPlotChart", AccessibleRole.CANVAS);
        m.put("org.swelement.ui.AstCandlestickChart", AccessibleRole.CANVAS);
        m.put("org.swelement.ui.AstControlChart", AccessibleRole.CANVAS);
        m.put("org.swelement.ui.AstWaterfallChart", AccessibleRole.CANVAS);
        m.put("org.swelement.ui.AstParetoChart", AccessibleRole.CANVAS);
        m.put("org.swelement.ui.AstBulletChart", AccessibleRole.CANVAS);
        m.put("org.swelement.ui.AstFunnel", AccessibleRole.CANVAS);
        m.put("org.swelement.ui.AstGantt", AccessibleRole.CANVAS);
        m.put("org.swelement.ui.AstHeatmap", AccessibleRole.CANVAS);
        m.put("org.swelement.ui.AstSankey", AccessibleRole.CANVAS);
        m.put("org.swelement.ui.AstSparkline", AccessibleRole.CANVAS);
        m.put("org.swelement.ui.AstTreemap", AccessibleRole.CANVAS);
        m.put("org.swelement.ui.AstWaferMap", AccessibleRole.CANVAS);
        m.put("org.swelement.ui.AstCalendarHeatmap", AccessibleRole.CANVAS);
        m.put("org.swelement.ui.AstBarcode", AccessibleRole.CANVAS);
        m.put("org.swelement.ui.AstQrCode", AccessibleRole.CANVAS);
        // 状态 → STATUS_BAR
        m.put("org.swelement.ui.AstModelStatus", AccessibleRole.STATUS_BAR);
        // 输入例外族（宿主对齐内层 JTextComponent 的 TEXT）
        m.put("org.swelement.ui.AstInput", AccessibleRole.TEXT);
        m.put("org.swelement.ui.AstTextArea", AccessibleRole.TEXT);
        m.put("org.swelement.ui.AstSearchInput", AccessibleRole.TEXT);
        m.put("org.swelement.ui.AstScanField", AccessibleRole.TEXT);
        m.put("org.swelement.ui.AstFloatField", AccessibleRole.TEXT);
        m.put("org.swelement.ui.AstMentions", AccessibleRole.TEXT);
        m.put("org.swelement.ui.AstAutoComplete", AccessibleRole.TEXT);
        // 取色
        m.put("org.swelement.ui.AstColorPicker", AccessibleRole.COLOR_CHOOSER);
        return m;
    }

    /** 非 PANEL 白名单（3b 设计 §5.2）：允许保持 PANEL 的 ui 目录条目——布局容器族 +
     *  容器/进度语义族 + 3a 既定 PANEL 宿主。composite 条目走 panelAllowed 前缀分支。 */
    private static final Set<String> PANEL_ALLOWED = new LinkedHashSet<String>(Arrays.asList(
            "org.swelement.ui.AstContainer",
            "org.swelement.ui.AstPanel",
            "org.swelement.ui.AstRow",
            "org.swelement.ui.AstColumn",
            "org.swelement.ui.AstGrid",
            "org.swelement.ui.AstSection",
            "org.swelement.ui.AstSplit",
            "org.swelement.ui.AstSpace",
            "org.swelement.ui.AstAffix",
            "org.swelement.ui.AstAnchor",
            "org.swelement.ui.AstCard",
            "org.swelement.ui.AstSkeleton",
            "org.swelement.ui.AstCollapse",
            "org.swelement.ui.AstTransfer",
            "org.swelement.ui.AstSteps",
            "org.swelement.ui.AstWizard",
            "org.swelement.ui.AstBreadcrumb",
            "org.swelement.ui.AstPageHeader",
            "org.swelement.ui.AstResult",
            "org.swelement.ui.AstEmpty",
            "org.swelement.ui.AstPopover",
            "org.swelement.ui.AstAvatarGroup",
            "org.swelement.ui.AstWatermark",
            "org.swelement.ui.AstCalendar",
            "org.swelement.ui.AstCarousel",
            "org.swelement.ui.AstCascader",
            "org.swelement.ui.AstSelect",
            "org.swelement.ui.AstPagination",
            "org.swelement.ui.AstDatePicker",
            "org.swelement.ui.AstForm",
            "org.swelement.ui.AstDynamicForm",
            "org.swelement.ui.AstAlarmPanel",
            "org.swelement.ui.AstTour",
            "org.swelement.ui.AstUpload"));

    /** 白名单判定：composite 目录条目按 FQCN 前缀统一允许 PANEL（裁定 1：22 页面零声明），
     *  但例外三件 AstListPage/AstRecordList/AstFormList 转 LIST、不在白名单。 */
    private static boolean panelAllowed(String fqcn) {
        if (fqcn.startsWith("org.swelement.composite.")) {
            return !fqcn.endsWith(".AstListPage")
                    && !fqcn.endsWith(".AstRecordList")
                    && !fqcn.endsWith(".AstFormList");
        }
        return PANEL_ALLOWED.contains(fqcn);
    }

    @Test
    public void interactiveRolesMatchMappingTable() throws Exception {
        // 逐条收集（非 fail-fast）：一次跑出全部漂移条目，RED/GREEN 证据都完整。
        List<String> wrong = new ArrayList<String>();
        for (Map.Entry<String, AccessibleRole> e : expectedRoles().entrySet()) {
            Component c = make(e.getKey());
            AccessibleContext ac = c.getAccessibleContext();
            if (ac == null) {
                wrong.add(e.getKey() + " 应有无障碍上下文");
                continue;
            }
            if (e.getValue() != ac.getAccessibleRole()) {
                wrong.add(e.getKey() + " 角色应等于映射表 expected:<" + e.getValue()
                        + "> but was:<" + ac.getAccessibleRole() + ">");
            }
        }
        assertTrue("角色映射表应逐条全中, 漂移 " + wrong.size() + " 条:\n  "
                        + String.join("\n  ", wrong),
                wrong.isEmpty());
    }

    @Test
    public void catalogComponentsAllReportNonNullRole() throws Exception {
        Map<String, Object> catalog = CatalogRef.catalog();
        assertNotNull("components.json 应可解析", catalog);
        int checked = 0;
        List<String> panelOffenders = new ArrayList<String>();
        try {
            for (String fqcn : catalog.keySet()) {
                Component c;
                try {
                    c = make(fqcn);
                } catch (RuntimeException skip) {
                    continue;   // 工厂合不出构造参数的条目由 SKIP 清单登记（SmokeCheck 同口径）
                }
                assertNotNull(fqcn + " 应有无障碍上下文（Component 默认字段直返 null，未覆写=读屏不可见）", c.getAccessibleContext());
                assertNotNull(fqcn + " 角色应非 null", c.getAccessibleContext().getAccessibleRole());
                if (!panelAllowed(fqcn)
                        && c.getAccessibleContext().getAccessibleRole() == AccessibleRole.PANEL) {
                    panelOffenders.add(fqcn);
                }
                checked++;
            }
        } finally {
            disposeMade();
        }
        assertTrue("非 PANEL 白名单之外不得回落 PANEL（3b 设计 §5.2）, offenders "
                        + panelOffenders.size() + " 条:\n  "
                        + String.join("\n  ", panelOffenders),
                panelOffenders.isEmpty());
        assertTrue("至少应覆盖 100 个目录条目, got " + checked, checked >= 100);
    }

    @Test
    public void interactiveComponentsExposeActivateActionEquivalentToClick() throws Exception {
        AstButton button = (AstButton) make("org.swelement.ui.AstButton");
        final int[] fired = {0};
        button.addActionListener(new ActionListener() {
            public void actionPerformed(ActionEvent e) { fired[0]++; }
        });
        AccessibleContext ac = button.getAccessibleContext();
        AccessibleAction action = ac.getAccessibleAction();
        assertNotNull("AstButton 应暴露 AccessibleAction", action);
        assertTrue("动作数应 >= 1", action.getAccessibleActionCount() >= 1);
        assertNotNull("动作描述应非空", action.getAccessibleActionDescription(0));
        action.doAccessibleAction(0);
        assertEquals("doAccessibleAction 应等价点击（回调恰触发一次）", 1, fired[0]);
    }

    @Test
    public void stateSetTracksEnabledAndChecked() throws Exception {
        AstCheckbox cb = new AstCheckbox("选项");
        made.add(cb);
        AccessibleContext ac = cb.getAccessibleContext();
        assertNotNull("启用态应有 ENABLED", ac.getAccessibleStateSet().contains(AccessibleState.ENABLED));
        cb.setEnabled(false);
        assertTrue("禁用后应无 ENABLED", !ac.getAccessibleStateSet().contains(AccessibleState.ENABLED));
        cb.setEnabled(true);
        cb.setSelected(true);
        assertTrue("选中复选框应有 CHECKED", ac.getAccessibleStateSet().contains(AccessibleState.CHECKED));
        cb.setSelected(false);
        assertTrue("取消后应无 CHECKED", !ac.getAccessibleStateSet().contains(AccessibleState.CHECKED));
        // PRESSED（设计 §7.3：按下态经 PRESSED 暴露）——按住通道字段反射置位（无窗口）
        java.lang.reflect.Field pressing =
                org.swelement.framework.AstInteractiveComponent.class.getDeclaredField("pressing");
        pressing.setAccessible(true);
        pressing.set(cb, Boolean.TRUE);
        assertTrue("按住应有 PRESSED", ac.getAccessibleStateSet().contains(AccessibleState.PRESSED));
        pressing.set(cb, Boolean.FALSE);
        assertTrue("松开后应无 PRESSED", !ac.getAccessibleStateSet().contains(AccessibleState.PRESSED));
    }

    @Test
    public void blankInteractiveComponentsGetAccessibleNames() throws Exception {
        // 普查确认的零语义顶层交互件：角色之外还必须有名称（读屏可念）。
        // AstSplitButton 唯一构造器吃 String，工厂稀疏默认给 ""（空 text）——名称 = 主区文字
        // 在空 text 下合法为 null，故用真实文字直接构造（与其余两件经工厂构造对照）。
        AstSplitButton split = new AstSplitButton("保存");
        made.add(split);
        assertNotNull("AstSplitButton 应有无障碍名称",
                split.getAccessibleContext().getAccessibleName());
        String[] blanks = {
                "org.swelement.ui.AstCalendar",
                "org.swelement.ui.AstDropdown",
        };
        for (String fqcn : blanks) {
            Component c = make(fqcn);
            assertNotNull(fqcn + " 应有无障碍上下文", c.getAccessibleContext());
            assertNotNull(fqcn + " 应有无障碍名称", c.getAccessibleContext().getAccessibleName());
        }
    }

    // 批次三 · 3b Task 3：displayNamesFollowDerivationHooks 按组件拆成独立用例
    // （Task 1 Minor 3）——断言内容逐字保留，只拆结构。

    @Test
    public void breadcrumbNameFollowsDerivationHook() {
        // 批次三 · 3b Step 3：迁移件名称派生行为钉（A 类读时派生，写回覆盖缺陷随迁移消除）。
        // AstBreadcrumb：两级路径 → 名称 = " / " 连接。
        AstBreadcrumb breadcrumb = new AstBreadcrumb();
        made.add(breadcrumb);
        breadcrumb.setItems(Arrays.asList("首页", "详情"));
        assertEquals("AstBreadcrumb 名称应为路径 \" / \" 连接",
                "首页 / 详情", breadcrumb.getAccessibleContext().getAccessibleName());
    }

    @Test
    public void tagNameRefreshesOnSetText() {
        // 批次三 · 3b Step 3：迁移件名称派生行为钉（C 类 setText 不刷新缺陷钉）。
        // AstTag：setText 后名称即时跟上。
        AstTag tag = new AstTag("标签", AstTag.Type.PRIMARY, false);
        made.add(tag);
        // 先读一次物化惰性上下文——旧缺陷是写点只在构造期执行一次，不先物化则钉不住。
        assertEquals("AstTag 构造期名称", "标签",
                tag.getAccessibleContext().getAccessibleName());
        tag.setText("新");
        assertEquals("AstTag setText 后名称应即时为新文本",
                "新", tag.getAccessibleContext().getAccessibleName());
    }

    @Test
    public void statisticNameRefreshesOnSetLabel() {
        // 批次三 · 3b Step 3：迁移件名称派生行为钉（C 类 setLabel 不刷新缺陷钉）。
        // AstStatistic：setLabel 后名称即时更新。
        // 名称断言用「含新标签、不含旧标签」口径——格式化值走系统 NumberFormat，不依赖 locale。
        AstStatistic statistic = new AstStatistic("销售额", 1234.5);
        made.add(statistic);
        String statBefore = statistic.getAccessibleContext().getAccessibleName();
        assertNotNull("AstStatistic 应有无障碍名称", statBefore);
        assertTrue("AstStatistic 构造期名称应含初始标签: " + statBefore,
                statBefore.contains("销售额"));
        statistic.setLabel("利润");
        String statName = statistic.getAccessibleContext().getAccessibleName();
        assertNotNull("AstStatistic setLabel 后名称应仍非空", statName);
        assertTrue("AstStatistic setLabel 后名称应含新标签: " + statName,
                statName.contains("利润"));
        assertTrue("AstStatistic setLabel 后名称不应含旧标签: " + statName,
                !statName.contains("销售额"));
    }

    @Test
    public void progressNameExposesCurrentValue() {
        // 递延小批（3b 终审递延，2026-12-11）：AstProgress 当前值进无障碍面
        // （AstSlider 值进名称先例——读时派生，setValue 后即时刷新，NVDA E2 口径）。
        AstProgress progress = new AstProgress();
        made.add(progress);
        progress.setValue(40);
        String name = progress.getAccessibleContext().getAccessibleName();
        assertNotNull("AstProgress 应有无障碍名称（当前值）", name);
        assertTrue("AstProgress 名称应含当前值 40: " + name, name.contains("40"));
        progress.setValue(80);
        String refreshed = progress.getAccessibleContext().getAccessibleName();
        assertTrue("AstProgress setValue 后名称应即时刷新含 80: " + refreshed,
                refreshed.contains("80"));
    }

    @Test
    public void tabsNameFollowsSelectionDerivation() {
        // 批次三 · 3b Step 3：迁移件名称派生行为钉（A 类选择动态派生，清名语义保留）。
        // AstTabs：无页签时名称 null，加页签后名称 = 选中页签名。
        AstTabs tabs = new AstTabs();
        made.add(tabs);
        assertNull("AstTabs 无页签时名称应为 null", tabs.getAccessibleContext().getAccessibleName());
        tabs.addTab("详情", new JPanel());
        assertEquals("AstTabs 加页签后名称应为选中页签名",
                "详情", tabs.getAccessibleContext().getAccessibleName());
    }

    @Test
    public void dataDrivenHostNamesTakeEffect() {
        // 四处 B4 守卫写入（AstDescriptions/AstAlarmPanel/AstParetoChart/AstUpload）：
        // 批次三 · 3a 基类上下文恒非 null 后写入真正生效（守卫按 plan 保留），数据写点驱动后名称非空
        AstDescriptions descriptions = new AstDescriptions(2);
        made.add(descriptions);
        descriptions.addItem("标签", "值", 1);
        assertNotNull("AstDescriptions 条目写入后应有名称",
                descriptions.getAccessibleContext().getAccessibleName());

        AstAlarmPanel alarm = new AstAlarmPanel();
        made.add(alarm);
        alarm.addAlarm(AstAlarmPanel.AlarmLevel.WARNING, "温度过高", System.currentTimeMillis());
        assertNotNull("AstAlarmPanel 报警写入后应有名称",
                alarm.getAccessibleContext().getAccessibleName());

        AstParetoChart pareto = new AstParetoChart();
        made.add(pareto);
        pareto.setParetoData(new String[]{"夹渣", "气孔"}, new double[]{12d, 5d});
        assertNotNull("AstParetoChart 数据写入后应有名称",
                pareto.getAccessibleContext().getAccessibleName());

        AstUpload upload = new AstUpload();
        made.add(upload);
        assertNotNull("AstUpload 构造期 syncHeader 应已设名",
                upload.getAccessibleContext().getAccessibleName());
    }

    @Test
    public void embeddedNativeInputsGetAccessibleNames() throws Exception {
        // 六处内嵌原生输入件（批次三 · 3a Task 4）：递归找 JTextComponent，名称必须非空。
        // AstSearchInput 经内嵌 AstInput 的「名称 = placeholder」机制覆盖（带 placeholder 构造）。
        AstPagination paginationHost = new AstPagination(50, 10, 1);
        made.add(paginationHost);
        assertEmbeddedTextNamed(paginationHost, "AstPagination");
        // 命令面板的 searchField 构造期设名但不挂树（buildPanel 懒执行）——反射直读断言
        AstCommandPalette palette = (AstCommandPalette) make("org.swelement.ui.AstCommandPalette");
        java.lang.reflect.Field searchField = AstCommandPalette.class.getDeclaredField("searchField");
        searchField.setAccessible(true);
        javax.swing.text.JTextComponent sf = (javax.swing.text.JTextComponent) searchField.get(palette);
        assertNotNull("AstCommandPalette 搜索框应有名称", sf.getAccessibleContext().getAccessibleName());
        // 颜色选择器的 hexField 同在懒构建的弹层里——反射直读断言
        AstColorPicker colorPicker = (AstColorPicker) make("org.swelement.ui.AstColorPicker");
        java.lang.reflect.Field hexField = AstColorPicker.class.getDeclaredField("hexField");
        hexField.setAccessible(true);
        javax.swing.text.JTextComponent hf = (javax.swing.text.JTextComponent) hexField.get(colorPicker);
        assertNotNull("AstColorPicker 色值输入框应有名称", hf.getAccessibleContext().getAccessibleName());
        AstFloatField floatField = new AstFloatField("邮箱");
        made.add(floatField);
        assertEmbeddedTextNamed(floatField, "AstFloatField");
        assertEmbeddedTextNamed((JComponent) make("org.swelement.ui.AstMentions"), "AstMentions");
        AstSearchInput searchInput = new AstSearchInput("搜索关键词");
        made.add(searchInput);
        assertEmbeddedTextNamed(searchInput, "AstSearchInput");
    }

    private static void assertEmbeddedTextNamed(JComponent host, String what) {
        java.util.List<Component> texts = new ArrayList<Component>();
        collectTextComponents(host, texts);
        assertTrue(what + " 应含内嵌文本件", !texts.isEmpty());
        for (Component c : texts) {
            assertNotNull(what + " 内嵌文本件应有名称（焦点目标是读屏的第一落点）",
                    c.getAccessibleContext().getAccessibleName());
        }
    }

    private static void collectTextComponents(Component c, java.util.List<Component> out) {
        if (c instanceof javax.swing.text.JTextComponent) out.add(c);
        if (c instanceof Container) {
            for (Component child : ((Container) c).getComponents()) collectTextComponents(child, out);
        }
    }

    private Component make(String fqcn) throws Exception {
        JComponent c = UiRenderTool.instantiate(Class.forName(fqcn));
        made.add(c);
        return c;
    }
}
