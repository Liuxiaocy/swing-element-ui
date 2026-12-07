package org.swelement.framework.util;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.PropertyResourceBundle;
import java.util.ResourceBundle;

/**
 * i18n 文案服务（P1-E）：ResourceBundle 承载 + Locale 切换 + 四级取值链
 * （目标语言包 → 基础包 messages.properties（zh-CN 内容）→ 代码内嵌 DEFAULTS 中文
 * 默认表 → key 本身兜底；四级回落终点是键名本身并每键告警一次，键名笔误由门禁
 * I18nKeyCheck 静态发现，自检运行期出现缺键告警时门禁判失败（tools/run-checks.py））。
 * <p>
 * JDK 8 适配：自定义 Control 以 UTF-8 读 properties（默认 ISO-8859-1 会乱码）。
 * V1 语义：{@link #setLocale} 后新取值生效；已渲染组件不自动刷新（V2 全局监听）。
 * 线程：bundle 缓存 volatile，get 线程安全。
 * </p>
 */
public final class AstMessages {
    /** 资源基名。 */
    public static final String BUNDLE_BASE = "org.swelement.resources.messages";

    private static volatile Locale locale = Locale.SIMPLIFIED_CHINESE;
    private static volatile ResourceBundle bundle = null;

    /** 已告警过的缺失文案键（每键每进程告警一次，防刷屏）。 */
    private static final java.util.Set<String> MISSING_WARNED =
            java.util.Collections.synchronizedSet(new java.util.HashSet<String>());

    /** 缺失文案键告警。直写 System.err 是过渡做法，整改批次二迁到 AstLog。 */
    private static void warnMissingKey(String key) {
        if (MISSING_WARNED.add(key)) {
            System.err.println("[AstMessages] 缺少文案键，界面显示键名: " + key);
        }
    }

    private AstMessages() {
    }

    private static final ResourceBundle.Control UTF8_CONTROL = new ResourceBundle.Control() {
        // 记录在案（审查定档 defer）：本 Control 无视请求的 format（java.class/java.properties），
        // 一律按 properties 读取——本库资源只有 .properties 一种形态。

        // 不按 JVM 默认语言回退：JDK 的默认做法是目标语言包找不到时再按系统默认语言找一轮，
        // 英文系统上 ja 因此拿到英文，行为随运行机器的系统语言而变（GitHub windows-latest 的
        // 系统语言是 en-US，CI 上自检③因此失败，2026-12-07）。取值链写明的是「目标语言包 →
        // 基础包」，与机器无关。
        @Override
        public Locale getFallbackLocale(String baseName, Locale locale) {
            return null;
        }
        @Override
        public ResourceBundle newBundle(String baseName, Locale l, String format,
                ClassLoader loader, boolean reload) throws IllegalAccessException, java.lang.InstantiationException, java.io.IOException {
            String rn = toBundleName(baseName, l);
            String rn2 = toResourceName(rn, "properties");
            try (InputStream is = loader.getResourceAsStream(rn2)) {
                if (is == null) return null;
                return new PropertyResourceBundle(new InputStreamReader(is, StandardCharsets.UTF_8));
            }
        }
    };

    // ==================== 代码级中文默认表（裸键防线） ====================

    /**
     * 全量键的中文默认值（与基础包 messages.properties 同源同值）。四级取值链：
     * 当前语言包 → 基础包 → {@link #DEFAULTS} → key 本身。
     * <p>存在意义（用户裁定「任何情况下不出现裸键，中文默认」）：运行环境 classpath
     * 上的 properties 过期/缺失/被清理时（旧 IDE 输出目录、部分拷贝的部署包），
     * 界面仍显示正确中文而非键名。en 值不内嵌——en 由 en 包覆盖，缺项按中文默认
     * （en 包 completeness 自检防漂移，见 selfCheck）。</p>
     * <p>同步纪律：键/值改动必须同步本表与三包（selfCheck 双向断言 DEFAULTS ⇄ 基础包）。
     * 由 build-probe2/DumpDefaults 运行时 dump 机械生成，禁手抄。</p>
     */
    private static final java.util.Map<String, String> DEFAULTS = new java.util.HashMap<String, String>();
    static {
        DEFAULTS.put("alarm.accessible.summary", "报警面板：未确认 {0} 条，共 {1} 条");
        DEFAULTS.put("alarm.confirm", "确认");
        DEFAULTS.put("alarm.empty", "无报警");
        DEFAULTS.put("alarm.title", "报警");
        DEFAULTS.put("alarm.unacknowledged", "未确认 {0}");
        DEFAULTS.put("backtop.tooltip", "回到顶部");
        DEFAULTS.put("boxplot.max", "最大值");
        DEFAULTS.put("boxplot.median", "中位数");
        DEFAULTS.put("boxplot.min", "最小值");
        DEFAULTS.put("boxplot.outliers", "异常点");
        DEFAULTS.put("boxplot.outliers.count", "{0} 个");
        DEFAULTS.put("button.loading", "加载中");
        DEFAULTS.put("calendar.month.short", "{0}月");
        DEFAULTS.put("calendar.month.title", "{0} 年 {1} 月");
        DEFAULTS.put("calendar.weekday.fri", "五");
        DEFAULTS.put("calendar.weekday.mon", "一");
        DEFAULTS.put("calendar.weekday.sat", "六");
        DEFAULTS.put("calendar.weekday.sun", "日");
        DEFAULTS.put("calendar.weekday.thu", "四");
        DEFAULTS.put("calendar.weekday.tue", "二");
        DEFAULTS.put("calendar.weekday.wed", "三");
        DEFAULTS.put("candlestick.change", "涨跌幅");
        DEFAULTS.put("candlestick.close", "收");
        DEFAULTS.put("candlestick.high", "高");
        DEFAULTS.put("candlestick.low", "低");
        DEFAULTS.put("candlestick.open", "开");
        DEFAULTS.put("cascader.placeholder", "请选择");
        DEFAULTS.put("colorpicker.placeholder", "选择颜色");
        DEFAULTS.put("common.title.error", "错误");
        DEFAULTS.put("common.title.info", "信息");
        DEFAULTS.put("common.title.success", "成功");
        DEFAULTS.put("common.title.warning", "警告");
        DEFAULTS.put("controlchart.normal", "正常");
        DEFAULTS.put("controlchart.rule", "判异");
        DEFAULTS.put("controlchart.value", "值");
        DEFAULTS.put("controlchart.violation", "违规：{0}");
        DEFAULTS.put("datepicker.placeholder", "选择日期");
        DEFAULTS.put("datepicker.range.separator", "  至  ");
        DEFAULTS.put("datepicker.shortcut.last-n-days", "近 {0} 天");
        DEFAULTS.put("datepicker.shortcut.this-month", "本月");
        DEFAULTS.put("datepicker.shortcut.this-week", "本周");
        DEFAULTS.put("datepicker.shortcut.this-year", "本年");
        DEFAULTS.put("datepicker.shortcut.today", "今天");
        DEFAULTS.put("datepicker.shortcut.yesterday", "昨天");
        DEFAULTS.put("datepicker.today.hint", "点击今天: {0}");
        DEFAULTS.put("demo.alarm.ack-all", "全部确认");
        DEFAULTS.put("demo.alarm.acked", "已确认报警 #{0}（呼吸停止，条目保留在已确认组）");
        DEFAULTS.put("demo.alarm.acked-all", "已全部确认（未确认 {0} 条）");
        DEFAULTS.put("demo.alarm.add", "模拟新报警");
        DEFAULTS.put("demo.alarm.air", "空压站主管路压力低 0.42MPa");
        DEFAULTS.put("demo.alarm.furnace", "OP40 热处理炉温超上限 812°C");
        DEFAULTS.put("demo.alarm.new-alarm", "刀具寿命预警 {0}");
        DEFAULTS.put("demo.alarm.remove-last", "移除最近报警");
        DEFAULTS.put("demo.alarm.removed", "报警 #{0} 已解除移除");
        DEFAULTS.put("demo.alarm.row-hint", "行内「确认」按钮逐条确认");
        DEFAULTS.put("demo.alarm.section", "报警面板（车间报警墙 · 等级排序 · 未确认 CRITICAL 呼吸）");
        DEFAULTS.put("demo.alarm.stocked", "WO-2609-021 已完工入库");
        DEFAULTS.put("demo.alarm.tool-life", "S2 缸体线刀具寿命剩余 5%");
        DEFAULTS.put("demo.alert.body-error", "网络连接失败，请重试（可关闭）");
        DEFAULTS.put("demo.alert.body-error-short", "网络连接失败，请重试");
        DEFAULTS.put("demo.alert.body-info", "新版本可用，请及时升级");
        DEFAULTS.put("demo.alert.body-success", "操作已成功完成");
        DEFAULTS.put("demo.alert.body-warning", "磁盘空间即将耗尽");
        DEFAULTS.put("demo.alert.section", "四种类型 + 可关闭");
        DEFAULTS.put("demo.alert.title-error", "错误提示");
        DEFAULTS.put("demo.alert.title-info", "信息提示");
        DEFAULTS.put("demo.alert.title-success", "成功提示");
        DEFAULTS.put("demo.alert.title-warning", "警告提示");
        DEFAULTS.put("demo.app.title", "Swing Element UI · 组件展示中心");
        DEFAULTS.put("demo.backtop.hint", "滚动右侧文本区超过 400px 后按钮浮现，点击平滑回顶");
        DEFAULTS.put("demo.backtop.section", "回顶按钮（绑定滚动容器 · 阈值 400px · 平滑回顶）");
        DEFAULTS.put("demo.colorpicker.hint", "拖动色域/色相条实时联动；hex 输入回车提交；预设色板一键选取");
        DEFAULTS.put("demo.colorpicker.section", "颜色选择器（SV 色域 + 色相条 + hex 输入 + 预设色板）");
        DEFAULTS.put("demo.component.backtop", "回顶按钮");
        DEFAULTS.put("demo.component.colorpicker", "颜色选择器");
        DEFAULTS.put("demo.component.ellipsis", "文本省略");
        DEFAULTS.put("demo.component.image", "图片预览");
        DEFAULTS.put("demo.component.llmform", "LLM 表单生成");
        DEFAULTS.put("demo.component.mentions", "提及输入");
        DEFAULTS.put("demo.component.palette", "命令面板");
        DEFAULTS.put("demo.component.themer", "主题编辑器");
        DEFAULTS.put("demo.datepicker.shortcut-hint", "点快捷项即完成区间选择并关闭弹层");
        DEFAULTS.put("demo.datepicker.shortcut-section", "区间选择 + 快捷选项（今天 / 近 7 天 / 近 30 天 / 本月）");
        DEFAULTS.put("demo.ellipsis.hint", "容器变窄时文字自动截断并显示省略号；tooltip 悬停显示全文");
        DEFAULTS.put("demo.ellipsis.section", "文本省略（超宽自动截断 + tooltip 显示全文）");
        DEFAULTS.put("demo.image.hint", "点击缩略图打开全屏预览；滚轮缩放 / 拖拽移动 / 方向键旋转 / Esc 关闭");
        DEFAULTS.put("demo.image.icon-section", "图标模式（Icon 构造 / setIcon(Icon) 运行时换装 · 失败占位见上方 W15 行）");
        DEFAULTS.put("demo.image.multi-hint", "←→ 或屏侧箭头翻页 · 底部计数条 · 右上角关闭钮 / 点击图外背景关闭");
        DEFAULTS.put("demo.image.multi-open", "打开 3 图画廊");
        DEFAULTS.put("demo.image.multi-section", "多图预览（setPreviewImages 程序化通道）");
        DEFAULTS.put("demo.image.section", "图片预览（点击开全屏 · 滚轮缩放 · 拖拽平移 · ←→ 旋转 · Esc 关）");
        DEFAULTS.put("demo.keywords.backtop", "backtop 回顶 顶部 滚动");
        DEFAULTS.put("demo.keywords.colorpicker", "color picker 颜色 色板");
        DEFAULTS.put("demo.keywords.ellipsis", "ellipsis 省略 truncat tooltip");
        DEFAULTS.put("demo.keywords.image", "image 图片 预览 preview zoom");
        DEFAULTS.put("demo.keywords.llmform", "llm schema json 表单 dynamic form");
        DEFAULTS.put("demo.keywords.mentions", "mentions 提及 at @ 人员");
        DEFAULTS.put("demo.keywords.palette", "palette 命令 快捷 ctrl+k");
        DEFAULTS.put("demo.keywords.themer", "theme brand 主题 品牌 overlay");
        DEFAULTS.put("demo.llmform.build", "生成表单");
        DEFAULTS.put("demo.llmform.hint", "左侧粘贴 schema JSON（预置点检样例），点「生成表单」即时渲染或报精确错误");
        DEFAULTS.put("demo.llmform.sample", "点检表单样例已预置——试着改坏一个 type 看错误定位");
        DEFAULTS.put("demo.llmform.section", "LLM 表单生成（贴 JSON → 校验 → 即时渲染；接真模型同回路）");
        DEFAULTS.put("demo.llmform.valid", "校验通过（{0} 字段）");
        DEFAULTS.put("demo.mentions.hint", "键入 @ 触发候选弹层，@ 后继续键入即实时过滤（按「包含」匹配，如 @张 → 张三；不支持拼音）；↑↓ 移动 / Enter 选中 / Esc 收起");
        DEFAULTS.put("demo.mentions.listed", "已提及：{0}");
        DEFAULTS.put("demo.mentions.nobody", "（尚未提及任何人）");
        DEFAULTS.put("demo.mentions.section", "提及输入（@ 弹人选 · 键盘/鼠标选择 · 提及回调上报）");
        DEFAULTS.put("demo.palette.hint", "Ctrl+K 唤起 · 键入过滤 · ↑↓ 选择 · Enter 执行（注册了三条示例命令）");
        DEFAULTS.put("demo.palette.section", "命令面板（Ctrl+K 唤起——第二导航入口）");
        DEFAULTS.put("demo.select.advint-title", "多选增强（全选行 · 标签折叠）");
        DEFAULTS.put("demo.select.advint-hint", "下拉顶部「全选」行三态切换（未全选→全选、已全选→清空）；已选标签超过 2 个折叠为 +N（点击展开、「收起」回折叠）。");
        DEFAULTS.put("demo.select.remote-hint", "键入工单号 / 物料名片段；无精确匹配时首行可「创建」直接录入");
        DEFAULTS.put("demo.select.remote-section", "远程搜索 + 创建条目（模拟服务端 300ms · 去抖 200ms · allowCreate）");
        DEFAULTS.put("demo.table.flash-hint", "每 1.5s 刷新一次状态列，变化行蓝底渐隐 2s（setRowFlashOnUpdate）");
        DEFAULTS.put("demo.table.flash-section", "实时刷新行闪示（变化行渐隐 · 10 轮后自停）");
        DEFAULTS.put("demo.themer.density", "密度档");
        DEFAULTS.put("demo.themer.density-compact", "紧凑");
        DEFAULTS.put("demo.themer.density-default", "默认");
        DEFAULTS.put("demo.themer.density-large", "宽松");
        DEFAULTS.put("demo.themer.hint", "点击色板即全库热切品牌色；「恢复默认」回 Element 蓝");
        DEFAULTS.put("demo.themer.reset", "恢复默认");
        DEFAULTS.put("demo.themer.section", "品牌主题热切（overlay 基座 · 派生族公式重算 · 切换过渡动画）");
        DEFAULTS.put("demo.transfer.advint-title", "面板级三态全选头");
        DEFAULTS.put("demo.transfer.advint-hint", "面板标题复选框：无选→全选当前可见项、全选→清空；半选=部分勾选；搜索过滤时只作用过滤结果。");
        DEFAULTS.put("demo.dialog.advint-title", "点遮罩关闭 · 标题栏拖动");
        DEFAULTS.put("demo.drawer.advint-title", "边缘拖宽");
        DEFAULTS.put("demo.slider.advint-title", "键盘与滚轮");
        DEFAULTS.put("demo.slider.advint-hint", "聚焦后体验：←/→ ±1、↑/↓ 与 PgUp/PgDn ±10（↑=增）、Home/End 到端点；滚轮上增下减（越界钳制不回绕）。");
        DEFAULTS.put("demo.input-number.advint-title", "滚轮步进");
        DEFAULTS.put("demo.input-number.advint-hint", "聚焦后上滚 +step、下滚 −step（未聚焦不响应，防误触）。");
        DEFAULTS.put("demo.rate.advint-title", "键盘");
        DEFAULTS.put("demo.rate.advint-hint", "聚焦后 ←/→ 评分 ∓1 星（钳 0~满星）。");
        DEFAULTS.put("demo.carousel.advint-title", "键盘 · 指示点 · 滚轮");
        DEFAULTS.put("demo.carousel.advint-hint", "聚焦后 ←/→ 循环切换；点击底部指示点直达对应页；聚焦滚轮上下张。");
        DEFAULTS.put("demo.steps.advint-title", "键盘");
        DEFAULTS.put("demo.steps.advint-hint", "聚焦后 ←/→ 移动当前步（首尾不回绕）。");
        DEFAULTS.put("demo.date-picker.advint-title", "滚轮翻月");
                DEFAULTS.put("demo.date-picker.advint-hint", "弹层：滚轮翻月 · ←→↑↓ 移日 · PgUp/PgDn 翻月 · Enter 选定（单值模式）");
        DEFAULTS.put("demo.menu.advint-title", "子菜单 hover 延迟展开");
        DEFAULTS.put("demo.menu.collapse", "收起导航");
        DEFAULTS.put("demo.menu.collapse-section", "收起窄条（悬停父项右弹 flyout / 叶子 tooltip / 选中传导高亮）");
        DEFAULTS.put("demo.menu.expand", "展开导航");
        DEFAULTS.put("demo.menu.advint-hint", "横向模式：悬停带子菜单的父项约 0.3 秒自动展开（扫过不误开、移开取消）；点击父项仍即时展开。");
        DEFAULTS.put("demo.search.advint-title", "实时去抖搜索");
        DEFAULTS.put("demo.search.advint-hint", "键入停顿约 0.2 秒触发一次回调（只触发末次）；回车与按钮仍即时提交。");
        DEFAULTS.put("demo.tree.advint-title", "节点双击 · 右键菜单");
        DEFAULTS.put("demo.tree.advint-hint", "双击节点触发提示；右键节点在点击处弹出上下文菜单。");
        DEFAULTS.put("demo.table.advint-title", "行双击 · 行级右键菜单");
        DEFAULTS.put("demo.table.advint-hint", "双击数据行触发提示（数据视图行号）；右键数据行弹出菜单——行级优先于组件级右键菜单。");
        DEFAULTS.put("demo.component.advint", "高级交互");
        DEFAULTS.put("demo.keywords.advint", "高级交互,键盘,焦点环,滚轮,双击,右键,全选,拖动,实时搜索");
        DEFAULTS.put("demo.advint.btn-a", "按钮 A");
        DEFAULTS.put("demo.advint.btn-b", "按钮 B");
        DEFAULTS.put("demo.advint.focus-title", "键盘焦点环（focus-visible）");
        DEFAULTS.put("demo.advint.focus-hint", "反复按 Tab：键盘到达的组件显示蓝色圆角焦点环（220ms 淡入）；用鼠标点击获得的焦点不画环。Button/Switch 等自带焦点描边的组件保持原有视觉。");
        DEFAULTS.put("demo.advint.popup-title", "弹层元能力（点遮罩关闭 · 标题栏拖动 · 抽屉拖宽）");
        DEFAULTS.put("demo.advint.dialog-btn", "打开对话框（遮罩关闭+可拖动）");
        DEFAULTS.put("demo.advint.dialog-title", "弹层元能力演示");
        DEFAULTS.put("demo.advint.dialog-body", "点击遮罩任意处=取消；按住标题栏可拖动卡片");
        DEFAULTS.put("demo.advint.dialog-tip", "关闭对话框后自动还原全局默认（模态保守）");
        DEFAULTS.put("demo.advint.drawer-btn", "打开抽屉（内缘拖宽）");
        DEFAULTS.put("demo.advint.drawer-body", "拖动抽屉左缘（↔ 光标）调整宽度，宽度钳制在 [240, 宿主 60%]");
        DEFAULTS.put("demo.advint.batch-title", "批量选择（全选行 · 标签折叠 · 三态全选头）");
        DEFAULTS.put("demo.advint.batch-hint", "下拉顶部「全选」行三态切换（未全选→全选、已全选→清空）；已选标签超出 2 个折叠为 +N（点击展开）；穿梭框面板标题三态全选头只作用当前可见项。");
        DEFAULTS.put("demo.advint.kbd-title", "键盘与滚轮");
        DEFAULTS.put("demo.advint.kbd-hint", "聚焦后体验：滑块 ←/→ ±1、↑/↓ 与 PgUp/PgDn ±10、Home/End 到端点；滑块/数字输入聚焦滚轮步进；评分 ←/→ ±1 星；步骤条 ←/→ 移动当前步；走马灯 ←/→ 切换、点指示点直达、聚焦滚轮翻页。");
        DEFAULTS.put("demo.advint.row-title", "行级交互（双击 · 右键菜单）");
        DEFAULTS.put("demo.advint.row-hint", "双击树节点/表格行触发提示；右键节点/数据行弹出上下文菜单。");
        DEFAULTS.put("demo.advint.dbl-prefix", "双击了：");
        DEFAULTS.put("demo.advint.menu-ctx-view", "查看");
        DEFAULTS.put("demo.advint.delay-title", "延迟与去抖节奏");
        DEFAULTS.put("demo.advint.delay-hint", "悬停「编辑」父项约 0.3 秒子菜单自动展开（扫过不误开、移开取消）；搜索框已开实时搜索——键入停顿约 0.2 秒触发一次（回车/按钮仍即时）。");
        DEFAULTS.put("demo.advint.echo-prefix", "实时搜索：");
        DEFAULTS.put("demo.autocomplete.placeholder", "请输入框架名");
        DEFAULTS.put("demo.autocomplete.section", "自动补全（输入触发候选浮层，↑↓ 选择 Enter 回写）");
        DEFAULTS.put("demo.autocomplete.tier", "档位自动补全");
        DEFAULTS.put("demo.avatar.pic-only", "纯图片");
        DEFAULTS.put("demo.avatar.pic-section", "图片头像（BufferedImage→ImageIcon）+ setBadgeCount / setBadgeDot");
        DEFAULTS.put("demo.avatar.section", "形状与尺寸（circle / square）");
        DEFAULTS.put("demo.avatargroup.hint", "成员头像叠加横排（后枚左压 40% 直径、fillBlank 描边环分隔）+「+N」超出尾枚；色环六色档按索引轮换；addMembers 原子（IAE 不留半态）；直径 24..48 统一可调");
        DEFAULTS.put("demo.avatargroup.section", "头像组（成员集合 · 叠加 + 超出计数——AntD AvatarGroup 对齐，班组/审批链/值班表）");
        DEFAULTS.put("demo.badge.comment", "评论");
        DEFAULTS.put("demo.badge.message", "消息");
        DEFAULTS.put("demo.badge.section", "数字徽标 / 圆点徽标 / 超上限");
        DEFAULTS.put("demo.badge.settype", "setType 四色型（默认 DANGER，下方为其余四色）");
        DEFAULTS.put("demo.badge.tier", "档位");
        DEFAULTS.put("demo.badge.todo", "待办");
        DEFAULTS.put("demo.barcode.hint", "纯手写 Code 128-B 编码（零第三方依赖）：条色 textPrimary、空色透明、静区左右各 10 模块；模块宽 1..4 / 条高 ≥16 可调（越界 IllegalArgumentException）");
        DEFAULTS.put("demo.barcode.section", "条码（Code 128-B 一维码 · 设备铭牌 / 批次标签 / 追溯码 · 与扫码输入框一扫一显成对）");
        DEFAULTS.put("demo.bulletchart.hint", "每行一指标：定性区间带（弱色阶背景）+ 实际值粗条（primary，自量程下限起）+ 目标值竖线标记（danger）；actual/target 域外自动钳制 [min,max]；BulletRow 构造期校验（标签非空 / min<max / 分界升序且在开区间内——违者 IllegalArgumentException）");
        DEFAULTS.put("demo.bulletchart.section", "子弹图（KPI 目标 vs 实际 vs 区间带 · 每行一指标——比仪表盘多目标维度、比柱状图省空间）");
        DEFAULTS.put("demo.bom.assembly", "XF-300 变速箱总成");
        DEFAULTS.put("demo.bom.bearing-seat", "轴承座");
        DEFAULTS.put("demo.bom.collapse-all", "全部收起");
        DEFAULTS.put("demo.bom.custom-btn", "自定义详情");
        DEFAULTS.put("demo.bom.drain-plug", "放油塞");
        DEFAULTS.put("demo.bom.echo", "选中：{0} · {1}（用量 {2} {3}）");
        DEFAULTS.put("demo.bom.echo-init", "选中节点物料号经自定义 renderer 回显");
        DEFAULTS.put("demo.bom.expand-all", "全部展开");
        DEFAULTS.put("demo.bom.gasket", "密封垫");
        DEFAULTS.put("demo.bom.gear-shaft", "齿轮轴");
        DEFAULTS.put("demo.bom.hint-qty", "用量为该层 BOM 用量（不递归汇总）；视图只读，无编辑通道");
        DEFAULTS.put("demo.bom.hint-reload", "「重灌 BOM」演示 setBom 重建登记与映射并清空选择（右侧回占位，默认收起仅根可见）");
        DEFAULTS.put("demo.bom.hint-renderer", "「自定义详情」按钮 setDetailRenderer 配置即生效：按当前选中立即渲染富详情并回显物料号；renderer 异常或返回 null 时保持旧详情不炸");
        DEFAULTS.put("demo.bom.hint-select", "点行 / 键盘上下 → 右侧默认详情六项联动（类型按结构推导：叶=原料、根=成品、中间=半成品）；展开/收起/重灌均清选回占位");
        DEFAULTS.put("demo.bom.hint-split", "AstSplit 55/45 可拖分栏（拖动分隔线重排两侧不炸）");
        DEFAULTS.put("demo.bom.hint-tree", "左树表五列（物料号/名称/用量/单位/类型）DFS 先序登记；setBom 后默认收起仅根可见，全部展开后 7 行");
        DEFAULTS.put("demo.bom.lower", "下壳体总成");
        DEFAULTS.put("demo.bom.rd-children", "子件数");
        DEFAULTS.put("demo.bom.reload-btn", "重灌 BOM");
        DEFAULTS.put("demo.bom.render-title", "节点详情（自定义 renderer）");
        DEFAULTS.put("demo.bom.section", "BOM 浏览器（三层树表 · 行选择详情联动 · 自定义 renderer · 可拖分栏）");
        DEFAULTS.put("demo.bom.upper", "上壳体总成");
        DEFAULTS.put("demo.breadcrumb.echo", "点击：index {0}");
        DEFAULTS.put("demo.breadcrumb.echo-init", "点击：—");
        DEFAULTS.put("demo.breadcrumb.home", "首页");
        DEFAULTS.put("demo.breadcrumb.section", "面包屑（分隔符 + 点击回调）");
        DEFAULTS.put("demo.button.click-echo", "点击次数：{0}");
        DEFAULTS.put("demo.button.click-me", "点我");
        DEFAULTS.put("demo.button.download", "下载模板");
        DEFAULTS.put("demo.button.icon-pos", "图标方位 / 加载文案");
        DEFAULTS.put("demo.button.icon-right-hint", "ICON_RIGHT 图标居右");
        DEFAULTS.put("demo.button.interaction-tip", "点击按钮实时回显点击次数");
        DEFAULTS.put("demo.button.plain-text", "朴素 plain 与文本 text");
        DEFAULTS.put("demo.button.secondary", "次要");
        DEFAULTS.put("demo.button.sizes", "尺寸 / 圆角 / 图标 / 状态");
        DEFAULTS.put("demo.button.submit", "提交报工");
        DEFAULTS.put("demo.button.submit-hint", "点击看自定义加载文案");
        DEFAULTS.put("demo.button.submitting", "报工提交中…");
        DEFAULTS.put("demo.button.types", "类型（default / primary / success / warning / danger / info）");
        DEFAULTS.put("demo.calendar.not-picked", "（尚未点选日期）");
        DEFAULTS.put("demo.calendar.picked", "点选日期：{0}");
        DEFAULTS.put("demo.calendar.section", "日历面板（默认选中今天）");
        DEFAULTS.put("demo.calendar.tip", "在上方日历点选任意日期，addDateListener 实时回显");
        DEFAULTS.put("demo.card.action", "操作");
        DEFAULTS.put("demo.card.basic", "基础卡片");
        DEFAULTS.put("demo.card.detail", "详情");
        DEFAULTS.put("demo.card.device", "CNC-07 设备概览");
        DEFAULTS.put("demo.card.export", "导出");
        DEFAULTS.put("demo.card.exported", "设备概览已导出 CSV");
        DEFAULTS.put("demo.card.growth", "较上周增长 12%");
        DEFAULTS.put("demo.card.header-section", "标题栏操作按钮区（addHeaderAction：刷新 / 导出）");
        DEFAULTS.put("demo.card.header-tip", "标题栏右侧操作按钮（addHeaderAction 追加），点击回显动作");
        DEFAULTS.put("demo.card.hover", "Hover 阴影");
        DEFAULTS.put("demo.card.load", "主轴负载 62% / 油温 41℃");
        DEFAULTS.put("demo.card.orders", "近 30 天订单量 1,024 单");
        DEFAULTS.put("demo.card.program", "当前程序：O0042 精铣");
        DEFAULTS.put("demo.card.refreshed", "已刷新：负载 62% / 油温 41℃");
        DEFAULTS.put("demo.card.section", "基础卡片 / hover 阴影卡片");
        DEFAULTS.put("demo.carousel.autoplay-label", "自动轮播");
        DEFAULTS.put("demo.carousel.autoplay-off", "自动轮播：关");
        DEFAULTS.put("demo.carousel.autoplay-on", "自动轮播：开（3 秒一切换，悬停暂停）");
        DEFAULTS.put("demo.carousel.section", "走马灯（圆点指示器 / 左右箭头 / autoplay 关闭）");
        DEFAULTS.put("demo.carousel.tip", "打开开关启动 3 秒自动轮播；鼠标悬停于走马灯上暂停，移出恢复");
        DEFAULTS.put("demo.cascader.disabled-hint", "徐汇已禁用（Option.setDisabled）");
        DEFAULTS.put("demo.cascader.not-checked", "（尚未勾选）");
        DEFAULTS.put("demo.cascader.path", "最近勾选路径：{0}");
        DEFAULTS.put("demo.cascader.pick-hint", "← 逐级点选");
        DEFAULTS.put("demo.cascader.section", "级联选择（三级）");
        DEFAULTS.put("demo.cascader.tip", "setMultiple 多选级联 · 叶级勾选触发 addSelectionListener 回显");
        DEFAULTS.put("demo.category.basic", "基础组件");
        DEFAULTS.put("demo.category.chart", "图表");
        DEFAULTS.put("demo.category.composite", "聚合组件");
        DEFAULTS.put("demo.category.data", "数据展示");
        DEFAULTS.put("demo.category.feedback", "反馈");
        DEFAULTS.put("demo.category.input", "输入组件");
        DEFAULTS.put("demo.category.layout", "布局");
        DEFAULTS.put("demo.category.nav", "导航");
        DEFAULTS.put("demo.category.other", "其他");
        DEFAULTS.put("demo.chart.add-refline", "加参考线");
        DEFAULTS.put("demo.chart.all-channels", "全渠道");
        DEFAULTS.put("demo.chart.area", "面积");
        DEFAULTS.put("demo.chart.balance", "结余");
        DEFAULTS.put("demo.chart.bar.axis-x", "月份");
        DEFAULTS.put("demo.chart.bar.axis-y", "金额（元）");
        DEFAULTS.put("demo.chart.bar.rate", "达成率（%）");
        DEFAULTS.put("demo.chart.bar.secondary-hint", "副轴：达成率（%）走右轴");
        DEFAULTS.put("demo.chart.bar.section", "柱状图（分组 / 堆叠 / 双 Y 轴 / 横排 / 色板 / 参考线）");
        DEFAULTS.put("demo.chart.bar.title", "月度收支");
        DEFAULTS.put("demo.chart.box.section", "箱线图（五数概括 / 异常点空心圆）");
        DEFAULTS.put("demo.chart.box.title", "三组评分分布");
        DEFAULTS.put("demo.chart.brush", "框选");
        DEFAULTS.put("demo.chart.brush-cleared", "框选：选区已清除");
        DEFAULTS.put("demo.chart.brush-off", "框选关");
        DEFAULTS.put("demo.chart.brush-on", "拖拽绘图区选择数据点");
        DEFAULTS.put("demo.chart.brush-selected", "框选：选中 {0} 个点");
        DEFAULTS.put("demo.chart.burr", "毛刺");
        DEFAULTS.put("demo.chart.calendar-heatmap.section", "日历热力图（近 8 周活跃 · 对数色标热切换）");
        DEFAULTS.put("demo.chart.calendar-heatmap.tip-toggle", "自定义悬浮文案");
        DEFAULTS.put("demo.chart.calendar-heatmap.tip", "{0}：{1} 次");
        DEFAULTS.put("demo.chart.candle.section", "K 线图（涨跌配色 / dataZoom 缩放）");
        DEFAULTS.put("demo.chart.candle.title", "近 12 日 K 线（滑块缩放）");
        DEFAULTS.put("demo.chart.cashflow", "收支");
        DEFAULTS.put("demo.chart.cat-a", "甲");
        DEFAULTS.put("demo.chart.cat-b", "乙");
        DEFAULTS.put("demo.chart.cat-c", "丙");
        DEFAULTS.put("demo.chart.category-color-hint", "类目自定义覆盖色：setCategory(码, 标签, 显式色) 不参与主题派生（甘特「待开工」紫 / 晶圆「边缘」橙）");
        DEFAULTS.put("demo.chart.clear-refline", "清除参考线");
        DEFAULTS.put("demo.chart.cold-solder", "焊点虚焊");
        DEFAULTS.put("demo.chart.consult", "咨询");
        DEFAULTS.put("demo.chart.control.axis-y", "孔径（mm）");
        DEFAULTS.put("demo.chart.control.cap", "　{0}");
        DEFAULTS.put("demo.chart.control.custom-btn", "自定义规则：连续 3 点递增");
        DEFAULTS.put("demo.chart.control.custom-id", "连续3点递增");
        DEFAULTS.put("demo.chart.control.info", "判异点 {0} 个{1}（悬停失控点查看规则归因）");
        DEFAULTS.put("demo.chart.control.mr", "MR 副图");
        DEFAULTS.put("demo.chart.control.nelson-all", "Nelson 全四");
        DEFAULTS.put("demo.chart.control.r1-only", "仅 R1");
        DEFAULTS.put("demo.chart.control.rules", "判异规则");
        DEFAULTS.put("demo.chart.control.section", "SPC 单值控制图（CL/UCL/LCL · Nelson 判异 · I-MR 联图 · Cp/Cpk 角标）");
        DEFAULTS.put("demo.chart.control.title", "OP40 孔径 SPC 控制图（mm）");
        DEFAULTS.put("demo.chart.conversion", "转化率（%）");
        DEFAULTS.put("demo.chart.conversion-series", "转化");
        DEFAULTS.put("demo.chart.custom-palette", "自定义配色");
        DEFAULTS.put("demo.chart.daily", "日用");
        DEFAULTS.put("demo.chart.day", "{0}日");
        DEFAULTS.put("demo.chart.deal", "成交");
        DEFAULTS.put("demo.chart.donut", "环形");
        DEFAULTS.put("demo.chart.east-cn", "华东");
        DEFAULTS.put("demo.chart.export", "导出 PNG");
        DEFAULTS.put("demo.chart.export-error-title", "导出错误");
        DEFAULTS.put("demo.chart.export-title", "导出成功");
        DEFAULTS.put("demo.chart.exported", "已导出：{0}");
        DEFAULTS.put("demo.chart.funnel.section", "转化漏斗（访问 → 咨询 → 成交）");
        DEFAULTS.put("demo.chart.gantt.blanking", "下料 120 件");
        DEFAULTS.put("demo.chart.gantt.delayed", "延误");
        DEFAULTS.put("demo.chart.gantt.final", "终检");
        DEFAULTS.put("demo.chart.gantt.grinding", "精磨");
        DEFAULTS.put("demo.chart.gantt.heat", "热处理·外协");
        DEFAULTS.put("demo.chart.gantt.hint", "悬停色块查看工序起止；红 = 延误（OP40 外协）");
        DEFAULTS.put("demo.chart.gantt.in-progress", "进行中");
        DEFAULTS.put("demo.chart.gantt.keyway", "铣键槽");
        DEFAULTS.put("demo.chart.gantt.op10", "OP10 下料");
        DEFAULTS.put("demo.chart.gantt.op20", "OP20 车削");
        DEFAULTS.put("demo.chart.gantt.op30", "OP30 铣键槽");
        DEFAULTS.put("demo.chart.gantt.op40", "OP40 热处理");
        DEFAULTS.put("demo.chart.gantt.op50", "OP50 精磨");
        DEFAULTS.put("demo.chart.gantt.op60", "OP60 终检");
        DEFAULTS.put("demo.chart.gantt.pending", "待开工");
        DEFAULTS.put("demo.chart.gantt.section", "工单工序甘特（并行工序 · 状态类别 · 当前线 · 悬停气泡）");
        DEFAULTS.put("demo.chart.gantt.turning-1", "车削·一班");
        DEFAULTS.put("demo.chart.gantt.turning-2", "车削·二班");
        DEFAULTS.put("demo.chart.gauge.color-hint", "setColor 单色覆盖：弧与指针恒为自定义紫（88 已越危险阈值仍单色）；null 回落阈值三段配色");
        DEFAULTS.put("demo.chart.gauge.hint", "拖动滑块 → setValue 指针动画");
        DEFAULTS.put("demo.chart.gauge.label", "完成率");
        DEFAULTS.put("demo.chart.gauge.load", "设备负载：{0}");
        DEFAULTS.put("demo.chart.gauge.load-init", "设备负载：72");
        DEFAULTS.put("demo.chart.gauge.section", "仪表盘（阈值分段变色：正常 / 警告 / 危险 · 滑块联动 setValue）");
        DEFAULTS.put("demo.chart.grid", "电网");
        DEFAULTS.put("demo.chart.group-a", "甲组");
        DEFAULTS.put("demo.chart.group-b", "乙组");
        DEFAULTS.put("demo.chart.group-c", "丙组");
        DEFAULTS.put("demo.chart.heatmap.section", "访问热力图（NaN 空格 · 对数色标热切换）");
        DEFAULTS.put("demo.chart.horizontal", "横排");
        DEFAULTS.put("demo.chart.hydro", "水电");
        DEFAULTS.put("demo.chart.industry", "工业");
        DEFAULTS.put("demo.chart.intl", "国际配色");
        DEFAULTS.put("demo.chart.line.axis-y", "销量（吨）");
        DEFAULTS.put("demo.chart.line.defect-rate", "不良率（%）");
        DEFAULTS.put("demo.chart.line.section", "折线图（多系列对比 · 平滑 / 面积 / 双 Y 轴 / 实时滑动窗口）");
        DEFAULTS.put("demo.chart.line.title", "2025 年城市月度销量对比（吨）");
        DEFAULTS.put("demo.chart.log-scale", "对数色标");
        DEFAULTS.put("demo.chart.misassembly", "装配错位");
        DEFAULTS.put("demo.chart.north-cn", "华北");
        DEFAULTS.put("demo.chart.oot", "尺寸超差");
        DEFAULTS.put("demo.chart.others", "其他");
        DEFAULTS.put("demo.chart.pareto.hint", "悬停柱顶查看频次 / 占比 / 累积 %");
        DEFAULTS.put("demo.chart.pareto.section", "帕累托图（不良分类降序柱 + 累积 % 折线 + 80% 参考线）");
        DEFAULTS.put("demo.chart.pareto.title", "一周不良品分类帕累托（件）");
        DEFAULTS.put("demo.chart.pie.section", "饼图 / 环形图（引导线标签防重叠）");
        DEFAULTS.put("demo.chart.pie.title", "流量来源");
        DEFAULTS.put("demo.chart.radar.price", "价格");
        DEFAULTS.put("demo.chart.radar.section", "雷达图（多维对比）");
        DEFAULTS.put("demo.chart.radar.service", "服务");
        DEFAULTS.put("demo.chart.radar.speed", "速度");
        DEFAULTS.put("demo.chart.radar.title", "能力雷达");
        DEFAULTS.put("demo.chart.realtime", "实时");
        DEFAULTS.put("demo.chart.realtime-hint", "实时：100ms 追加 + 40 点滑窗");
        DEFAULTS.put("demo.chart.refline-hint", "参考线：目标实线 + 阈值虚线（可增删）");
        DEFAULTS.put("demo.chart.refline-target", "目标 20");
        DEFAULTS.put("demo.chart.refline-threshold", "阈值 28");
        DEFAULTS.put("demo.chart.rent", "房租");
        DEFAULTS.put("demo.chart.residential", "民用");
        DEFAULTS.put("demo.chart.salary", "薪资");
        DEFAULTS.put("demo.chart.sample-one", "一");
        DEFAULTS.put("demo.chart.sample-three", "三");
        DEFAULTS.put("demo.chart.sample-two", "二");
        DEFAULTS.put("demo.chart.sankey.section", "桑基图（能量流：电源 → 电网 → 用途）");
        DEFAULTS.put("demo.chart.scatter.axis-x", "广告投入");
        DEFAULTS.put("demo.chart.scatter.axis-y", "销量");
        DEFAULTS.put("demo.chart.scatter.section", "散点图 / 气泡图（框选刷选 / 双 Y 轴）");
        DEFAULTS.put("demo.chart.scatter.title", "销售分布");
        DEFAULTS.put("demo.chart.scratch", "划伤");
        DEFAULTS.put("demo.chart.secondary-axis", "副轴");
        DEFAULTS.put("demo.chart.side-job", "副业");
        DEFAULTS.put("demo.chart.smooth", "平滑");
        DEFAULTS.put("demo.chart.south-cn", "华南");
        DEFAULTS.put("demo.chart.sparkline.color-hint", "setColor 三色（success / warning / danger 语义 token）");
        DEFAULTS.put("demo.chart.sparkline.hint", "嵌入 AstTable 趋势列 / AstStatistic 的压缩走势图");
        DEFAULTS.put("demo.chart.sparkline.section", "迷你图（Sparkline：走势折线 / 柱状两形态）");
        DEFAULTS.put("demo.chart.stacked", "堆叠");
        DEFAULTS.put("demo.chart.stain", "污渍");
        DEFAULTS.put("demo.chart.suzhou", "苏州");
        DEFAULTS.put("demo.chart.thermal", "火电");
        DEFAULTS.put("demo.chart.tianjin", "天津");
        DEFAULTS.put("demo.chart.treemap.hint", "点击分组矩形下钻，drillUp 返回上一级");
        DEFAULTS.put("demo.chart.treemap.section", "矩形树图（两层树 · 点击下钻）");
        DEFAULTS.put("demo.chart.up", "返回上一级");
        DEFAULTS.put("demo.chart.v-legend", "图例竖排");
        DEFAULTS.put("demo.chart.visit", "访问");
        DEFAULTS.put("demo.chart.wafer.compare", "比对模式");
        DEFAULTS.put("demo.chart.wafer.defect", "不良");
        DEFAULTS.put("demo.chart.wafer.edge", "边缘");
        DEFAULTS.put("demo.chart.wafer.good", "良品");
        DEFAULTS.put("demo.chart.wafer.hint", "红框 = 与基线异码 die；悬停查看 die 坐标与基线值");
        DEFAULTS.put("demo.chart.wafer.section", "晶圆图（die 网格 · 缺陷分布 · 双晶圆比对模式）");
        DEFAULTS.put("demo.chart.waterfall.section", "瀑布图（增量分解 · 末项合计柱）");
        DEFAULTS.put("demo.chart.waterfall.title", "月度收支增量");
        DEFAULTS.put("demo.checkbox.btn-checked", "按钮选中");
        DEFAULTS.put("demo.checkbox.btn-style", "按钮样式");
        DEFAULTS.put("demo.checkbox.checked", "选中项");
        DEFAULTS.put("demo.checkbox.option", "备选项");
        DEFAULTS.put("demo.checkbox.section", "多选框（选中 / 未选 / 禁用 / 按钮样式）");
        DEFAULTS.put("demo.checkbox.tier", "档位多选");
        DEFAULTS.put("demo.checkbox.tier-btn", "按钮档位");
        DEFAULTS.put("demo.checklistcard.hint", "逐项勾检（正常/异常互斥改判）+ 异常备注（danger 色仅异常态渲染，改正常保留供追溯）；全部点检后可提交，提交回调终值（全部正常/存在异常）+ 异常下标并锁定；重灌 setItems 复位（新点检单）");
        DEFAULTS.put("demo.checklistcard.section", "设备点检卡（班前点检 · 逐项正常/异常 + 异常备注 + 提交锁定——与来料检验卡同构，点检看执行、检验看判定）");
        DEFAULTS.put("demo.circular-progress.status-section", "语义状态色（默认 / SUCCESS / EXCEPTION）");
        DEFAULTS.put("demo.circular.hint", "75% / 不确定");
        DEFAULTS.put("demo.circular.section", "环形进度（75% / 不确定态）");
        DEFAULTS.put("demo.circular.status-hint", "70 / 100（SUCCESS）/ 40（EXCEPTION）· setStatus 语义 token 派生弧色");
        DEFAULTS.put("demo.city.beijing", "北京");
        DEFAULTS.put("demo.city.guangzhou", "广州");
        DEFAULTS.put("demo.city.shanghai", "上海");
        DEFAULTS.put("demo.city.shenzhen", "深圳");
        DEFAULTS.put("demo.closebutton.color-hint", "自定义色（setColor 主色 · setHoverColor 悬停红）");
        DEFAULTS.put("demo.closebutton.disabled-hint", "禁用（setEnabled false）");
        DEFAULTS.put("demo.closebutton.echo", "setOnClose 回调：已触发 {0} 次");
        DEFAULTS.put("demo.closebutton.echo-init", "setOnClose 回调：未触发");
        DEFAULTS.put("demo.closebutton.section", "关闭按钮（默认 20 / 大号 32）");
        DEFAULTS.put("demo.closebutton.tip", "点 × 触发 setOnClose 回调回显；右侧禁用态点击无响应");
        DEFAULTS.put("demo.code.copied", "已复制到剪贴板");
        DEFAULTS.put("demo.code.copy", "复制到剪贴板");
        DEFAULTS.put("demo.code.copy-failed", "复制失败：{0}");
        DEFAULTS.put("demo.code.title", "示例代码 · {0}");
        DEFAULTS.put("demo.collapse.accordion-a", "手风琴 A");
        DEFAULTS.put("demo.collapse.accordion-a-body", "同一时刻只展开一项。");
        DEFAULTS.put("demo.collapse.accordion-b", "手风琴 B");
        DEFAULTS.put("demo.collapse.accordion-b-body", "展开新项自动收起旧项。");
        DEFAULTS.put("demo.collapse.change-section", "addChangeListener 展开项回显（消费当前展开索引全集）");
        DEFAULTS.put("demo.collapse.change-tip", "点标题栏展开/收起，addChangeListener 全量回显展开项索引");
        DEFAULTS.put("demo.collapse.consistency", "一致性 Consistency");
        DEFAULTS.put("demo.collapse.consistency-body", "与现实生活一致、与平台一致。");
        DEFAULTS.put("demo.collapse.echo", "当前展开索引：{0}");
        DEFAULTS.put("demo.collapse.echo-init", "当前展开索引：[0]");
        DEFAULTS.put("demo.collapse.efficiency", "效率 Efficiency");
        DEFAULTS.put("demo.collapse.efficiency-body", "简化流程、清晰意图。");
        DEFAULTS.put("demo.collapse.feedback", "反馈 Feedback");
        DEFAULTS.put("demo.collapse.feedback-body", "通过样式与动效给用户明确的反馈。");
        DEFAULTS.put("demo.collapse.handover", "夜班交接");
        DEFAULTS.put("demo.collapse.handover-body", "22:00 交接记录待确认。");
        DEFAULTS.put("demo.collapse.section", "折叠面板（多开 / 手风琴）");
        DEFAULTS.put("demo.collapse.shift-a", "点检班次一");
        DEFAULTS.put("demo.collapse.shift-a-body", "08:00 已完成 32 项点检。");
        DEFAULTS.put("demo.collapse.shift-b", "点检班次二");
        DEFAULTS.put("demo.collapse.shift-b-body", "16:00 进行中，剩余 5 项。");
        DEFAULTS.put("demo.common.category-count", "{0}（{1}）");
        DEFAULTS.put("demo.common.completed", "已完成");
        DEFAULTS.put("demo.common.day", "日");
        DEFAULTS.put("demo.common.disabled", "禁用");
        DEFAULTS.put("demo.common.export-failed", "导出失败：{0}");
        DEFAULTS.put("demo.common.month", "月");
        DEFAULTS.put("demo.common.not-read", "（尚未读取）");
        DEFAULTS.put("demo.common.off", "关");
        DEFAULTS.put("demo.common.on", "开");
        DEFAULTS.put("demo.common.ops", "操作：");
        DEFAULTS.put("demo.common.product", "产品");
        DEFAULTS.put("demo.common.props", "属性：");
        DEFAULTS.put("demo.common.refresh", "刷新");
        DEFAULTS.put("demo.common.week", "周");
        DEFAULTS.put("demo.component.alarm-panel", "报警面板");
        DEFAULTS.put("demo.component.anchor", "锚点导航");
        DEFAULTS.put("demo.component.affix", "吸顶条");
        DEFAULTS.put("demo.component.alert", "警告提示");
        DEFAULTS.put("demo.component.autocomplete", "自动补全");
        DEFAULTS.put("demo.component.avatar", "头像");
        DEFAULTS.put("demo.component.avatar-group", "头像组");
        DEFAULTS.put("demo.component.badge", "徽标");
        DEFAULTS.put("demo.component.bullet-chart", "子弹图");
        DEFAULTS.put("demo.component.barcode", "条码");
        DEFAULTS.put("demo.component.bar", "柱状图");
        DEFAULTS.put("demo.component.bomexplorer", "BOM 浏览器");
        DEFAULTS.put("demo.component.box-plot", "箱线图");
        DEFAULTS.put("demo.component.breadcrumb", "面包屑");
        DEFAULTS.put("demo.component.button", "按钮");
        DEFAULTS.put("demo.component.calendar", "日历");
        DEFAULTS.put("demo.component.calendar-heatmap", "日历热力图");
        DEFAULTS.put("demo.component.candlestick", "K 线图");
        DEFAULTS.put("demo.component.card", "卡片");
        DEFAULTS.put("demo.component.carousel", "走马灯");
        DEFAULTS.put("demo.component.cascader", "级联选择器");
        DEFAULTS.put("demo.component.checkbox", "多选框");
        DEFAULTS.put("demo.component.checklist-card", "设备点检卡");
        DEFAULTS.put("demo.component.circular-progress", "进度环");
        DEFAULTS.put("demo.component.close-button", "关闭按钮");
        DEFAULTS.put("demo.component.collapse", "折叠面板");
        DEFAULTS.put("demo.component.container", "布局容器");
        DEFAULTS.put("demo.component.context-menu", "右键菜单");
        DEFAULTS.put("demo.component.control", "控制图");
        DEFAULTS.put("demo.component.crudpage", "增删改查页");
        DEFAULTS.put("demo.component.date-picker", "日期选择器");
        DEFAULTS.put("demo.component.descriptions", "描述列表");
        DEFAULTS.put("demo.component.devicemonitor", "设备监控墙");
        DEFAULTS.put("demo.component.dialog", "对话框");
        DEFAULTS.put("demo.component.divider", "分割线");
        DEFAULTS.put("demo.component.drawer", "抽屉");
        DEFAULTS.put("demo.component.dropdown", "下拉菜单");
        DEFAULTS.put("demo.component.dynamic-form", "动态表单");
        DEFAULTS.put("demo.component.empty", "空状态");
        DEFAULTS.put("demo.component.float-button", "悬浮按钮");
        DEFAULTS.put("demo.component.float-field", "浮动标签输入框");
        DEFAULTS.put("demo.component.form", "表单");
        DEFAULTS.put("demo.component.formdialog", "弹窗表单");
        DEFAULTS.put("demo.component.formdrawer", "抽屉表单");

        DEFAULTS.put("demo.component.record-list", "记录列表");

        DEFAULTS.put("demo.component.section-card", "区块卡");

        DEFAULTS.put("demo.component.desc-card", "描述卡");

        DEFAULTS.put("demo.component.approval", "审批视图");

        DEFAULTS.put("demo.component.andon", "安灯看板");

        DEFAULTS.put("demo.component.handover", "交接班日志");

        DEFAULTS.put("demo.component.iqc", "来料检验");
        DEFAULTS.put("demo.component.formlist", "动态字段组");
        DEFAULTS.put("demo.component.funnel", "漏斗图");
        DEFAULTS.put("demo.component.gantt", "甘特图");
        DEFAULTS.put("demo.component.gauge", "仪表盘");
        DEFAULTS.put("demo.component.heatmap", "热力图");
        DEFAULTS.put("demo.component.icon", "图标");
        DEFAULTS.put("demo.component.input", "输入框");
        DEFAULTS.put("demo.component.input-number", "数字输入框");
        DEFAULTS.put("demo.component.kpiboard", "指标墙");
        DEFAULTS.put("demo.component.layout-system", "布局体系");
        DEFAULTS.put("demo.component.line", "折线图");
        DEFAULTS.put("demo.component.list-page", "列表页");
        DEFAULTS.put("demo.component.loading", "加载中");
        DEFAULTS.put("demo.component.masterview", "主从视图");
        DEFAULTS.put("demo.component.menu", "菜单");
        DEFAULTS.put("demo.component.message", "消息提示");
        DEFAULTS.put("demo.component.message-box", "弹框");
        DEFAULTS.put("demo.component.notification", "通知");
        DEFAULTS.put("demo.component.page-header", "页头");
        DEFAULTS.put("demo.component.pagination", "分页");
        DEFAULTS.put("demo.component.pareto", "帕累托图");
        DEFAULTS.put("demo.component.pie", "饼图");
        DEFAULTS.put("demo.component.popconfirm", "气泡确认框");
        DEFAULTS.put("demo.component.popover", "弹出卡片");
        DEFAULTS.put("demo.component.progress", "进度条");
        DEFAULTS.put("demo.component.progress-overlay", "进度遮罩");
        DEFAULTS.put("demo.component.radar", "雷达图");
        DEFAULTS.put("demo.component.radio", "单选框");
        DEFAULTS.put("demo.component.qrcode", "二维码");
        DEFAULTS.put("demo.component.rate", "评分");
        DEFAULTS.put("demo.component.result", "结果页");
        DEFAULTS.put("demo.component.rich-tooltip", "富文本提示");
        DEFAULTS.put("demo.component.sankey", "桑基图");
        DEFAULTS.put("demo.component.scan-field", "扫码输入框");
        DEFAULTS.put("demo.component.schedule-board", "排产看板");
        DEFAULTS.put("demo.component.search-input", "搜索框");
        DEFAULTS.put("demo.component.scatter", "散点图");
        DEFAULTS.put("demo.component.segmented", "分段控制器");
        DEFAULTS.put("demo.component.select", "选择器");
        DEFAULTS.put("demo.component.shellpage", "工作台壳");
        DEFAULTS.put("demo.component.skeleton", "骨架屏");
        DEFAULTS.put("demo.component.slider", "滑动输入条");
        DEFAULTS.put("demo.component.sparkline", "迷你图");
        DEFAULTS.put("demo.component.spcpage", "SPC 分析页");
        DEFAULTS.put("demo.component.split-button", "拆分按钮");
        DEFAULTS.put("demo.component.statistic", "统计数值");
        DEFAULTS.put("demo.component.steps", "步骤条");
        DEFAULTS.put("demo.component.styled-label", "富文本标签");
        DEFAULTS.put("demo.component.switch", "开关");
        DEFAULTS.put("demo.component.table", "表格");
        DEFAULTS.put("demo.component.tabs", "标签页");
        DEFAULTS.put("demo.component.tag", "标签");
        DEFAULTS.put("demo.component.tour", "新手引导");
        DEFAULTS.put("demo.component.toollife", "刀具寿命");
        DEFAULTS.put("demo.component.textarea", "多行输入框");
        DEFAULTS.put("demo.component.time-picker", "时间选择器");
        DEFAULTS.put("demo.component.timeline", "时间线");
        DEFAULTS.put("demo.component.tooltip", "文字提示");
        DEFAULTS.put("demo.component.traceability", "批次追溯");
        DEFAULTS.put("demo.component.transfer", "穿梭框");
        DEFAULTS.put("demo.component.tree", "树形控件");
        DEFAULTS.put("demo.component.tree-select", "树形选择");
        DEFAULTS.put("demo.component.treemap", "矩形树图");
        DEFAULTS.put("demo.component.tri-state", "三态复选框");
        DEFAULTS.put("demo.component.upload", "附件上传");
        DEFAULTS.put("demo.component.wafer", "晶圆图");
        DEFAULTS.put("demo.component.waterfall", "瀑布图");
        DEFAULTS.put("demo.component.watermark", "水印");
        DEFAULTS.put("demo.component.wizard", "向导");
        DEFAULTS.put("demo.component.woreport", "工单报工台");
        DEFAULTS.put("demo.container.aside", "Aside 侧栏");
        DEFAULTS.put("demo.container.footer", "Footer 页脚");
        DEFAULTS.put("demo.container.header", "Header 页头");
        DEFAULTS.put("demo.container.main", "Main 主内容区");
        DEFAULTS.put("demo.container.section", "布局容器（header / aside / main / footer）— 本展示页骨架即由它搭建");
        DEFAULTS.put("demo.contextmenu.col-status", "状态");
        DEFAULTS.put("demo.contextmenu.copied", "已复制第 {0} 行到剪贴板：{1}");
        DEFAULTS.put("demo.contextmenu.copy-row", "复制行数据");
        DEFAULTS.put("demo.contextmenu.dispatch", "派工（无权限）");
        DEFAULTS.put("demo.contextmenu.export-csv", "导出工单 CSV");
        DEFAULTS.put("demo.contextmenu.exported", "已导出 {0}.csv（模拟）");
        DEFAULTS.put("demo.contextmenu.hint", "在表格行上点右键呼出菜单（↑↓ 移动 · Enter 触发 · Esc 关闭）");
        DEFAULTS.put("demo.contextmenu.no-row", "未选中行");
        DEFAULTS.put("demo.contextmenu.route-opened", "打开工艺路线详情（模拟）");
        DEFAULTS.put("demo.contextmenu.scrap", "报废工单");
        DEFAULTS.put("demo.contextmenu.scrapped", "工单已报废（危险项，模拟）");
        DEFAULTS.put("demo.contextmenu.section", "右键菜单（表格行右键 · 常规 / 禁用 / 分隔线 / 危险项）");
        DEFAULTS.put("demo.contextmenu.view-route", "查看工艺路线");
        DEFAULTS.put("demo.crudpage.async-hint", "异步模式：内置示例 DataLoader（80ms 模拟延迟 · 工作线程装载 · 序号防在途串页 · 失败 Notification 且数据不动）");
        DEFAULTS.put("demo.crudpage.col-code", "物料编码");
        DEFAULTS.put("demo.crudpage.col-date", "更新日期");
        DEFAULTS.put("demo.crudpage.col-name", "物料名称");
        DEFAULTS.put("demo.crudpage.col-qty", "库存数量");
        DEFAULTS.put("demo.crudpage.col-type", "类型");
        DEFAULTS.put("demo.crudpage.create-title", "新增物料");
        DEFAULTS.put("demo.crudpage.deleted", "已删除 {0} 行（清单与分页已重载）");
        DEFAULTS.put("demo.crudpage.dirty-hint", "双击单元格改值提交 → 表尾出现脏条「N 行已修改」，提交/放弃各经确认后重载");
        DEFAULTS.put("demo.crudpage.colpanel-on", "开启列设置");
        DEFAULTS.put("demo.crudpage.colpanel-off", "关闭列设置");
        DEFAULTS.put("demo.crudpage.colpanel-hint", "列设置面板（V2-1）：开启后工具栏出现「列设置」按钮 → 弹出列显示面板，勾掉列即时隐藏（数据不丢，恢复即回）；「恢复默认」一键回全显");
        DEFAULTS.put("demo.crudpage.echo-created", "新增：{0}");
        DEFAULTS.put("demo.crudpage.echo-deleted", "删除 {0} 行");
        DEFAULTS.put("demo.crudpage.echo-init", "操作回显区");
        DEFAULTS.put("demo.crudpage.echo-updated", "编辑：{0}");
        DEFAULTS.put("demo.crudpage.edit-title", "编辑物料");
        DEFAULTS.put("demo.crudpage.fail-armed", "已装填失败：下次装载（翻页/查询/刷新）将抛异常，演示 load-error 通知");
        DEFAULTS.put("demo.crudpage.fail-next", "模拟一次加载失败");
        DEFAULTS.put("demo.crudpage.mat-1", "铝锭 A356");
        DEFAULTS.put("demo.crudpage.mat-2", "轴承座");
        DEFAULTS.put("demo.crudpage.mat-3", "液压油 L-HM46");
        DEFAULTS.put("demo.crudpage.mat-4", "密封圈");
        DEFAULTS.put("demo.crudpage.mat-5", "接近传感器");
        DEFAULTS.put("demo.crudpage.mat-6", "端铣刀 D20");
        DEFAULTS.put("demo.crudpage.memory-hint", "内存模式：物料清单全量 setData，分页器前端切片；查询/回车/重置经 FilterBar 声明接线");
        DEFAULTS.put("demo.crudpage.mode-async", "当前：异步模式");
        DEFAULTS.put("demo.crudpage.mode-memory", "当前：内存模式");
        DEFAULTS.put("demo.crudpage.section", "三通道工作台（双模式数据 · 声明筛选 · 新增/双击编辑/勾选删除 · 脏行提交）");
        DEFAULTS.put("demo.crudpage.to-async", "切异步模式");
        DEFAULTS.put("demo.crudpage.to-memory", "切回内存模式");
        DEFAULTS.put("demo.crudpage.toolbar-hint", "工具栏：「新增」弹窗录入提交后重载；勾选行「删除」确认后移除；双击行回填编辑");
        DEFAULTS.put("demo.crudpage.type-aux", "辅料");
        DEFAULTS.put("demo.crudpage.type-raw", "原材料");
        DEFAULTS.put("demo.crudpage.type-spare", "备件");
        DEFAULTS.put("demo.crudpage.type-std", "标准件");
        DEFAULTS.put("demo.date-picker.not-selected", "（尚未选择）");
        DEFAULTS.put("demo.date-picker.open-hint", "← 点击展开日历面板");
        DEFAULTS.put("demo.date-picker.range-hint", "开 = 区间模式，先选起日后选止日");
        DEFAULTS.put("demo.date-picker.range-section", "区间选择（setRangeMode 起止两端）");
        DEFAULTS.put("demo.date-picker.section", "日期选择（默认 / 带初值 / 小号）");
        DEFAULTS.put("demo.date-picker.selected", "已选：{0}");
        DEFAULTS.put("demo.date-picker.tip", "点击展开日历选择日期，监听器实时回显");
        DEFAULTS.put("demo.date-picker.weekend-disabled-hint", "周末禁选（setDisabledDate）");
        DEFAULTS.put("demo.descriptions.hint", "超宽文本省略号截断，悬停显示完整内容");
        DEFAULTS.put("demo.descriptions.ingot", "铝锭 A356");
        DEFAULTS.put("demo.descriptions.label-charge", "投料");
        DEFAULTS.put("demo.descriptions.label-done", "完工数");
        DEFAULTS.put("demo.descriptions.label-inspector", "检验员");
        DEFAULTS.put("demo.descriptions.label-line", "产线");
        DEFAULTS.put("demo.descriptions.label-lot", "批次号");
        DEFAULTS.put("demo.descriptions.label-melt", "熔炼炉次");
        DEFAULTS.put("demo.descriptions.label-owner", "负责人");
        DEFAULTS.put("demo.descriptions.label-plan", "计划数");
        DEFAULTS.put("demo.descriptions.label-remark", "备注");
        DEFAULTS.put("demo.descriptions.label-status", "状态");
        DEFAULTS.put("demo.descriptions.plain-title", "批次摘要（无边框 · 标签右对齐）");
        DEFAULTS.put("demo.descriptions.qty", "{0} 件");
        DEFAULTS.put("demo.descriptions.remark", "OP40 外协热处理延误 4 小时，已通知计划员调整后续工序排程并同步追补班次");
        DEFAULTS.put("demo.descriptions.section", "描述列表（工单详情键值对 · 边框 / 无边框 · 跨列）");
        DEFAULTS.put("demo.descriptions.wo", "工单 {0}");
        // 设备监控墙页（AstDeviceMonitorView；单位取国际符号 % / ℃ / MPa / m/s / m/min / s 不翻译）
        DEFAULTS.put("demo.devicemonitor.section", "设备监控墙（8 设备 3 列卡墙 · 四态徽标 · 单指标滚动 / 多指标紧凑行 · trend · 实时更新）");
        DEFAULTS.put("demo.devicemonitor.hint-status", "状态四态 token 系 AA 派生色（圆点 + 状态文字同墨色）：运行中 = success 系 / 待机 = info 系 / 故障 = danger 系 / 离线 = textSecondary 系");
        DEFAULTS.put("demo.devicemonitor.hint-metrics", "单指标卡内嵌 Statistic（400ms 数值滚动 + sparkline）；多指标卡自绘紧凑指标行（label 左 · value/unit 右，直接落值重绘）；trend 随 updateMetric 尾追");
        DEFAULTS.put("demo.devicemonitor.hint-live", "「实时更新」开启后 800ms 随机扰动 updateMetric 单点更新（不重建卡；关闭即停表）；故障卡点击弹 warning toast（setOnDeviceClick 回传 deviceId）");
        DEFAULTS.put("demo.devicemonitor.live", "实时更新");
        DEFAULTS.put("demo.devicemonitor.fault-toast", "{0}（{1}）处于故障状态，请派工检修");
        DEFAULTS.put("demo.devicemonitor.dev-cnc", "CNC 加工中心");
        DEFAULTS.put("demo.devicemonitor.dev-agv", "AGV 运输车");
        DEFAULTS.put("demo.devicemonitor.dev-oven", "热处理炉");
        DEFAULTS.put("demo.devicemonitor.dev-air", "气源机组");
        DEFAULTS.put("demo.devicemonitor.dev-inspect", "在线检测台");
        DEFAULTS.put("demo.devicemonitor.dev-assembly", "装配线");
        DEFAULTS.put("demo.devicemonitor.dev-washer", "清洗机");
        DEFAULTS.put("demo.devicemonitor.dev-conveyor", "输送线");
        DEFAULTS.put("demo.devicemonitor.m-load", "主轴负载");
        DEFAULTS.put("demo.devicemonitor.m-speed", "速度");
        DEFAULTS.put("demo.devicemonitor.m-furnace", "炉温");
        DEFAULTS.put("demo.devicemonitor.m-oxygen", "氧含量");
        DEFAULTS.put("demo.devicemonitor.m-pressure", "供气压力");
        DEFAULTS.put("demo.devicemonitor.m-takt", "节拍");
        DEFAULTS.put("demo.dialog.btn-cancel", "取 消");
        DEFAULTS.put("demo.dialog.btn-ok", "确 定");
        DEFAULTS.put("demo.dialog.open", "打开对话框");
        DEFAULTS.put("demo.dialog.remark", "备注内容…");
        DEFAULTS.put("demo.dialog.remark-label", "请在下方填写备注：");
        DEFAULTS.put("demo.dialog.section", "对话框（点击触发，模态 + OK/Cancel 回调）");
        DEFAULTS.put("demo.dialog.title", "自定义对话框");
        DEFAULTS.put("demo.divider.color-hint", "自定义线色与文字色（setLineColor / setTextColor）");
        DEFAULTS.put("demo.divider.align-center", "居中");
        DEFAULTS.put("demo.divider.align-left", "左对齐");
        DEFAULTS.put("demo.divider.align-right", "右对齐");
        DEFAULTS.put("demo.divider.horizontal", "水平分割线（文字左 / 中 / 右对齐）");
        DEFAULTS.put("demo.divider.next-page", "下一页");
        DEFAULTS.put("demo.divider.prev-page", "上一页");
        DEFAULTS.put("demo.divider.vertical", "垂直分割线");
        DEFAULTS.put("demo.drawer.anim", "启用动画");
        DEFAULTS.put("demo.drawer.bottom", "底部 BOTTOM");
        DEFAULTS.put("demo.drawer.dir-hint", "另支持 LEFT / TOP / BOTTOM 方向");
        DEFAULTS.put("demo.drawer.dir-section", "LEFT / TOP / BOTTOM 方向（show 第二参指定滑出方向）");
        DEFAULTS.put("demo.drawer.follow-theme", "跟随主题");
        DEFAULTS.put("demo.drawer.grinding", "磨削");
        DEFAULTS.put("demo.drawer.left", "左侧 LEFT");
        DEFAULTS.put("demo.drawer.lot-summary", "WO-2609-018：120/120 件完工");
        DEFAULTS.put("demo.drawer.milling", "铣削");
        DEFAULTS.put("demo.drawer.nightly", "系统消息： nightly 备份将在 02:00 执行");
        DEFAULTS.put("demo.drawer.open-right", "打开右侧抽屉");
        DEFAULTS.put("demo.drawer.oqc", "OQC 抽检通过率 100%");
        DEFAULTS.put("demo.drawer.process-nav", "工序导航");
        DEFAULTS.put("demo.drawer.section", "抽屉（点击触发，从右侧滑出）");
        DEFAULTS.put("demo.drawer.shift", "当前班次：白班（08:00 - 16:00）");
        DEFAULTS.put("demo.drawer.title-batch", "批次摘要");
        DEFAULTS.put("demo.drawer.title-notify", "通知栏");
        DEFAULTS.put("demo.drawer.title-settings", "设置");
        DEFAULTS.put("demo.drawer.title-settings-label", "抽屉标题：设置");
        DEFAULTS.put("demo.drawer.top", "顶部 TOP");
        DEFAULTS.put("demo.drawer.turning", "车削");
        DEFAULTS.put("demo.dropdown.archive", "归档");
        DEFAULTS.put("demo.dropdown.export", "导出数据");
        DEFAULTS.put("demo.dropdown.import", "导入数据");
        DEFAULTS.put("demo.dropdown.more", "更多操作");
        DEFAULTS.put("demo.dropdown.pin", "置顶");
        DEFAULTS.put("demo.dropdown.refresh-list", "刷新列表");
        DEFAULTS.put("demo.dropdown.section", "下拉菜单（点击触发器展开）");
        DEFAULTS.put("demo.dropdown.up", "向上展开");
        DEFAULTS.put("demo.dropdown.up-hint", "AnimatedPopup.Direction.ABOVE（默认 BELOW）");
        DEFAULTS.put("demo.dropdown.up-section", "方向构造重载（菜单向上展开）");
        DEFAULTS.put("demo.dynamicform.cabinet", "柜号");
        DEFAULTS.put("demo.dynamicform.cabinet-a1", "PLC 柜 A-01");
        DEFAULTS.put("demo.dynamicform.cabinet-a2", "PLC 柜 A-02");
        DEFAULTS.put("demo.dynamicform.date", "检点日期");
        DEFAULTS.put("demo.dynamicform.echo-init", "勾选铅封完好后点击「提交检点」");
        DEFAULTS.put("demo.dynamicform.inspector", "检点人");
        DEFAULTS.put("demo.dynamicform.power-b1", "动力柜 B-01");
        DEFAULTS.put("demo.dynamicform.related-wo", "关联工单号");
        DEFAULTS.put("demo.dynamicform.seal", "柜门铅封完好");
        DEFAULTS.put("demo.dynamicform.section", "动态表单（FieldSpec schema 驱动 · MES 开柜检点表）");
        DEFAULTS.put("demo.dynamicform.submit", "提交检点");
        DEFAULTS.put("demo.dynamicform.submitted", "检点记录已提交（模拟）：柜号 {0}");
        DEFAULTS.put("demo.dynamicform.voltage", "电压偏差（V）");
        DEFAULTS.put("demo.empty.carrier", "载具内无在制工件");
        DEFAULTS.put("demo.empty.create", "立即创建");
        DEFAULTS.put("demo.empty.custom", "还没有项目，创建一个吧");
        DEFAULTS.put("demo.empty.image-section", "自定义图片空态（setImage：空料盒示意，代码生成图）");
        DEFAULTS.put("demo.empty.section", "空状态（默认 / 自定义图标 + 动作按钮）");
        DEFAULTS.put("demo.empty.size-section", "插图尺寸对比（setIconSize 32 / 120）");
        DEFAULTS.put("demo.filter.all", "全部");
        DEFAULTS.put("demo.filter.keywords", "关键词");
        DEFAULTS.put("demo.filter.reset", "重置");
        DEFAULTS.put("demo.filter.search", "查询");
        DEFAULTS.put("demo.filter.status", "状态");
        DEFAULTS.put("demo.floatbutton.hint", "40px 圆形 primary 底 + 白图标（AstIcon 复用）；hover 放大 1.08 + 影深（animBase 通道，全局禁用直落终值）；本件只画与交互——角位 Absolute 定位由宿主承担（demo 用 JLayeredPane 实例）");
        DEFAULTS.put("demo.floatbutton.lorem", "滚动内容示例。\n批次 LOT-2609-118 已入库。\n工序五 终检合格。\n\n\n\n\n\n\n\n\n\n\n\n\n\n\n底部");
        DEFAULTS.put("demo.floatbutton.new-wo", "新建工单");
        DEFAULTS.put("demo.floatbutton.section", "悬浮按钮（回到顶部 / 快捷动作 · AntD FloatButton 对齐——悬浮层角位锚定）");
        DEFAULTS.put("demo.floatbutton.top", "回到顶部");
        DEFAULTS.put("demo.float-field.clear", "清除错误");
        DEFAULTS.put("demo.float-field.disabled-hint", "禁用后不可编辑");
        DEFAULTS.put("demo.float-field.email", "请输入邮箱");
        DEFAULTS.put("demo.float-field.error", "超出允差 ±0.5V，请复测后录入");
        DEFAULTS.put("demo.float-field.error-section", "错误文案态（setError / clearError）");
        DEFAULTS.put("demo.float-field.error-tip", "setError 标注错误文案，clearError 恢复");
        DEFAULTS.put("demo.float-field.icon-section", "前导图标与禁用态（setLeadingIcon / setEnabled）");
        DEFAULTS.put("demo.float-field.mark", "标记超差");
        DEFAULTS.put("demo.float-field.readonly", "只读字段（禁用）");
        DEFAULTS.put("demo.float-field.scan", "扫码录入 SN 码");
        DEFAULTS.put("demo.float-field.section", "浮动标签输入（聚焦/有值时标签上浮）");
        DEFAULTS.put("demo.float-field.tier", "档位输入");
        DEFAULTS.put("demo.float-field.username", "用户名");
        DEFAULTS.put("demo.float-field.voltage", "电压偏差（V）");
        DEFAULTS.put("demo.form.date-placeholder", "格式：yyyy-MM-dd");
        DEFAULTS.put("demo.form.echo-init", "点击「校验」查看结果");
        DEFAULTS.put("demo.form.fail", "校验失败：{0}");
        DEFAULTS.put("demo.form.field-disabled-hint", "邮箱字段 setFieldEnabled(false) 禁用（仍参与校验）");
        DEFAULTS.put("demo.form.label-date", "报工日期");
        DEFAULTS.put("demo.form.label-email", "邮箱");
        DEFAULTS.put("demo.form.label-param", "工艺参数代码");
        DEFAULTS.put("demo.form.label-qty", "报工数量");
        DEFAULTS.put("demo.form.label-username", "用户名");
        DEFAULTS.put("demo.form.label-wo", "工单号");
        DEFAULTS.put("demo.form.param-placeholder", "如 OP40-CD8");
        DEFAULTS.put("demo.form.pass", "校验通过");
        DEFAULTS.put("demo.form.pos-hint", "切换标签位置 · 还原初始值并清除错误");
        DEFAULTS.put("demo.form.pos-left", "左");
        DEFAULTS.put("demo.form.pos-right", "右");
        DEFAULTS.put("demo.form.pos-section", "标签位置与一键还原（setLabelPosition 左/上/右 · reset）");
        // M2-8 异步校验（2026-10-04）
        // M3-14 无障碍基础（2026-10-05）
        DEFAULTS.put("a11y.state-on", "已开启");
        DEFAULTS.put("a11y.state-off", "已关闭");
        DEFAULTS.put("a11y.selected", "已选中");
        DEFAULTS.put("a11y.unselected", "未选中");
        DEFAULTS.put("a11y.partial", "半选中");
        DEFAULTS.put("a11y.page", "第{0}页，共{1}页");
        DEFAULTS.put("a11y.value", "当前值：{0}");
        DEFAULTS.put("a11y.star", "{0} 星");
        DEFAULTS.put("a11y.close", "关闭");
        // 修复批 B：AstCalendarHeatmap 图例文案键化（zh 少/多 / en Less/More）
        DEFAULTS.put("demo.tree.lazy-hint", "展开「车间A」按需取子（模拟装载 300ms）；千节点组织树不必一次全量构建");
        DEFAULTS.put("demo.tree.lazy-section", "懒装载子节点（车间A 按需取产线 · 状态保留）");
        DEFAULTS.put("heatmap.less", "少");
        DEFAULTS.put("heatmap.more", "多");
        // 审查批 A：AstPopover 默认触发钮文案键化（zh 弹出框 / en Popover）
        DEFAULTS.put("image.accessible", "图片");
        DEFAULTS.put("image.preview.title", "图片预览");
        DEFAULTS.put("mentions.accessible", "提及输入");
        // AI 组件族 B4 AstModelStatus 推理状态指示器（2026-11-02；三包 + DEFAULTS 四源同步）
        DEFAULTS.put("model.status.idle", "空闲");
        DEFAULTS.put("model.status.thinking", "思考中…");
        DEFAULTS.put("model.status.streaming", "生成中");
        DEFAULTS.put("model.status.done", "完成");
        DEFAULTS.put("model.status.error", "出错，请重试");
        DEFAULTS.put("model.status.cancelled", "已取消");
        DEFAULTS.put("model.status.thought", "思考 {0}s");
        DEFAULTS.put("pageheader.back", "返回");
        DEFAULTS.put("model.status.stats", "{0} tok · {1} tok/s · {2}");
        // AI 组件族 B5 Showcase 演示页（2026-11-02；三包 + DEFAULTS 四源同步）
        DEFAULTS.put("demo.component.typewriter", "流式打字机");
        DEFAULTS.put("demo.component.markdown", "Markdown 渲染");
        DEFAULTS.put("demo.component.chatlist", "聊天气泡列表");
        DEFAULTS.put("demo.component.model-status", "模型推理状态");
        DEFAULTS.put("demo.keywords.typewriter", "typewriter 打字机 流式 打字 光标 折行 LLM");
        DEFAULTS.put("demo.keywords.markdown", "markdown 渲染 富文本 标题 列表 代码块 引用 LLM");
        DEFAULTS.put("demo.keywords.chatlist", "chat 聊天 气泡 对话 LLM 流式 user assistant");
        DEFAULTS.put("demo.keywords.model-status", "model status 推理 状态 LLM token 思考 生成 tok/s");
        DEFAULTS.put("demo.typewriter.section", "流式打字机（分片上屏 · 打字光标 · CJK 折行 · 完成回调）");
        DEFAULTS.put("demo.typewriter.hint", "每 200ms 追加一个分片（中英混排展示 CJK 折行）；分片放完自动 complete() 停光标并触发完成回调，「重播」清空重流");
        DEFAULTS.put("demo.typewriter.replay", "重播");
        DEFAULTS.put("demo.typewriter.echo-streaming", "流式进行中（isStreaming=true，末行光标闪烁）…");
        DEFAULTS.put("demo.typewriter.echo-done", "完成回调已触发：complete() 停光标，isStreaming=false");
        DEFAULTS.put("demo.typewriter.typeall-section", "逐字打印（typeAll · 40ms/字 · 等宽节奏）");
        DEFAULTS.put("demo.typewriter.typeall-replay", "逐字重播");
        DEFAULTS.put("demo.typewriter.typeall-text", "typeAll 逐字打印模式：整段文本按 interval 逐字符上屏，等宽步进的打字机节奏；完稿自动 complete() 触发完成回调。");
        DEFAULTS.put("demo.tabs.icon-section", "图标标签页（setTabIcon · 标题前置图标 · 命中宽自动计入）");
        DEFAULTS.put("demo.breadcrumb.icon-section", "项前置图标（setItemIcon · 路径项带图标）");
        DEFAULTS.put("demo.markdown.section", "Markdown 渲染（标题 / 列表 / 粗斜 / 行内码 / 代码块 / 引用 / 链接 / 分隔线）");
        DEFAULTS.put("demo.markdown.hint", "预置两份样例文（避开三星 *** 已知退化语法）；「切换样例」setMarkdown 整体替换重渲，回显 getBlockCount() 顶层块数");
        DEFAULTS.put("demo.markdown.swap", "切换样例");
        DEFAULTS.put("demo.markdown.blocks", "顶层块数 getBlockCount() = {0}");
        DEFAULTS.put("demo.chatlist.section", "聊天气泡列表（USER / ASSISTANT 双角色 · 流式打字 → 终渲 Markdown）");
        DEFAULTS.put("demo.chatlist.hint", "输入问题点「发送」：USER 气泡入列 → beginStreaming 流式打字 → endStreaming 换装 Markdown 终渲（分片与收尾同出 EDT 定时器，同一口径不丢尾片）");
        DEFAULTS.put("demo.chatlist.send", "发送");
        DEFAULTS.put("demo.chatlist.placeholder", "问点什么，如：流式渲染有什么优势？");
        DEFAULTS.put("demo.model-status.section", "推理状态指示器（五状态 · token 计数 · tok/s 实时统计）");
        DEFAULTS.put("demo.model-status.hint", "状态钮直切单态；「模拟推理」SwingWorker 全周期：THINKING 300ms → STREAMING 逐 100ms 喂 token → 2s 后 DONE；「模拟失败」切 ERROR");
        DEFAULTS.put("demo.model-status.simulate", "模拟推理");
        DEFAULTS.put("demo.model-status.fail", "模拟失败");
        DEFAULTS.put("demo.model-status.echo", "当前 getState()={0} · getTokenCount()={1}");
        // W6 批次 B 点击回调族 demo 键（2026-11-12；三包 + DEFAULTS 四源同步）
        DEFAULTS.put("demo.component.chart-click", "图表点击回调");
        DEFAULTS.put("demo.keywords.chart-click", "chart click 图表 点击 回调 图元 类目 系列");
        DEFAULTS.put("demo.chart.click.section", "图表点击回调（AstChart 基类 addChartClickListener · 十系列图通用）");
        DEFAULTS.put("demo.chart.click.tip", "左键无拖拽单击图元命中即回调（类目/系列与 hover 同口径）；brush 框选、图例区、拖拽不派发——10 系列子类零改动共用基类注册");
        DEFAULTS.put("demo.chart.click.echo-init", "点击任一图元查看命中");
        DEFAULTS.put("demo.chart.click.echo", "类目 {0} · 系列 {1}");
        DEFAULTS.put("demo.chart.click.cell-echo-init", "单击格子查看命中（空格/网格区外不派发）");
        DEFAULTS.put("demo.chart.click.cell-echo", "格子 [行 {0}, 列 {1}] = {2}");
        DEFAULTS.put("demo.chart.click.cal-echo-init", "单击日历格查看日期与值（未来格不派发）");
        DEFAULTS.put("demo.chart.click.cal-echo", "{0}：{1}");
        DEFAULTS.put("demo.chart.click.sankey-echo-init", "单击节点或缎带查看（节点命中优先）");
        DEFAULTS.put("demo.chart.click.sankey-node", "节点：{0}");
        DEFAULTS.put("demo.chart.click.sankey-link", "连线：{0} → {1}");
        DEFAULTS.put("demo.chart.click.treemap-echo-init", "单击叶子查看路径链（同时下钻，链相对当前根）");
        DEFAULTS.put("demo.chart.click.treemap-echo", "叶子路径：{0}");
        DEFAULTS.put("demo.chart.click.funnel-echo-init", "单击梯形段查看段序（段间空隙不派发）");
        DEFAULTS.put("demo.chart.click.funnel-echo", "命中段 {0}");
        DEFAULTS.put("demo.chart.click.wafer-echo-init", "单击 die 查看行列（圆外不派发）");
        DEFAULTS.put("demo.chart.click.wafer-echo", "die [行 {0}, 列 {1}]");
        DEFAULTS.put("demo.chart.click.gantt-echo-init", "单击任务条查看（行, 条序）——拖拽平移/单端调整不派发");
        DEFAULTS.put("demo.chart.click.gantt-echo", "任务条 [行 {0}, 条 {1}]");
        DEFAULTS.put("demo.timeline.click-echo-init", "单击条目查看序号（行间空隙不派发）");
        DEFAULTS.put("demo.timeline.click-echo", "条目 {0}");
        DEFAULTS.put("demo.carousel.click-echo-init", "单击幻灯片主体查看张序（箭头边带/指示点区不派发）");
        DEFAULTS.put("demo.carousel.click-echo", "第 {0} 张");
        DEFAULTS.put("demo.steps.click-echo-init", "点击步骤节点或标签查看步序（含当前步）");
        DEFAULTS.put("demo.steps.click-echo", "第 {0} 步");
        DEFAULTS.put("demo.tabs.click-echo-init", "点击表头标签查看页序（含重复点当前页；×/禁用不派发）");
        DEFAULTS.put("demo.tabs.click-echo", "页 {0}");
        DEFAULTS.put("demo.alarm.click-echo-init", "单击行查看行序（行右缘确认区不派发）");
        DEFAULTS.put("demo.alarm.click-echo", "行 {0}");
        DEFAULTS.put("demo.notification.click-pop", "可点击通知（onClick）");
        DEFAULTS.put("demo.notification.click-title", "批次交接完成");
        DEFAULTS.put("demo.notification.click-desc", "点击本卡片正文打开交接详情");
        DEFAULTS.put("demo.notification.click-opened", "已打开通知正文（onClick 触发）");
        DEFAULTS.put("demo.styled-label.click-echo-init", "单击带样式区间的文字查看命中（默认区间不派发）");
        DEFAULTS.put("demo.styled-label.click-echo", "字符 {0} 命中样式区间");
        // W7 批次 B 实时数据流 demo 键（2026-11-13；三包 + DEFAULTS 四源同步）
        DEFAULTS.put("demo.component.live-monitor", "实时监控实景");
        DEFAULTS.put("demo.keywords.live-monitor", "live monitor 实时 监控 Timer 推送 滚动窗口 appendValue appendSample sparkline 控制图 增量");
        DEFAULTS.put("demo.live-monitor.section", "实时监控实景（javax.swing.Timer 500ms · appendValue/appendSample 滚动窗口）");
        DEFAULTS.put("demo.live-monitor.hint", "进页即推：Sparkline appendValue 随机游走（setMaxPoints(60) 滚动）+ ControlChart appendSample 在线采样（setMaxSamples(120)，控制限随窗口重算）；「暂停」开关停表/恢复（换页自动停）");
        DEFAULTS.put("demo.live-monitor.pause", "暂停");
        DEFAULTS.put("demo.live-monitor.takt", "产线节拍 (s)");
        DEFAULTS.put("demo.live-monitor.dim", "关键外径 (mm)");
        DEFAULTS.put("demo.live-monitor.tick", "已推送 {0} 个样本");
        DEFAULTS.put("demo.chart.heatmap.live-btn", "随机改格");
        DEFAULTS.put("demo.chart.heatmap.live-echo", "setValue({0}, {1}, {2})——色阶按新极值重归一");
        DEFAULTS.put("demo.chart.wafer.live-btn", "随机改 die");
        DEFAULTS.put("demo.chart.wafer.live-echo", "setDieCode({0}, {1}, {2})——图例计数随数据重派生");
        DEFAULTS.put("demo.kpiboard.push", "单卡推送");
        DEFAULTS.put("demo.kpiboard.push-echo", "updateKpi「{0}」→ {1}（他卡不重启动画）");
        DEFAULTS.put("demo.toollife.push", "推进加工 15 分钟");
        DEFAULTS.put("demo.toollife.push-echo", "updateUsage {0} → {1} 分钟");
        DEFAULTS.put("demo.devicemonitor.remove-btn", "移除故障炉");
        DEFAULTS.put("demo.devicemonitor.remove-echo", "removeDevice(\"OVEN-02\") → 剩 {0} 台");
        DEFAULTS.put("demo.scheduleboard.add-btn", "追加工单");
        DEFAULTS.put("demo.scheduleboard.add-echo", "addOrder → 工单数 {0}（L2 中班空槽入列）");
        DEFAULTS.put("demo.andon.add-btn", "新增呼叫");
        DEFAULTS.put("demo.andon.add-hint", "addCall 程序灌入：入列+统计刷新，不触发 onCallChanged（无流转 toast）");
        DEFAULTS.put("demo.handover.add-btn", "追加交接");
        DEFAULTS.put("demo.handover.add-echo", "addEntry → {0} 条（交接区滚动到底）");
        DEFAULTS.put("demo.tree.add-btn", "追加节点");
        DEFAULTS.put("demo.tree.remove-btn", "移除节点");
        DEFAULTS.put("demo.transfer.reload-btn", "异步重灌");
        DEFAULTS.put("demo.transfer.reload-echo", "setData 重灌 {0} 项（已选与勾选清空，不触发 change 回调）");
        DEFAULTS.put("demo.crudpage.filterbar-live", "FilterBar 选项热替换（setOptions · W7）");
        DEFAULTS.put("demo.crudpage.filter-swap", "替换类型选项");
        DEFAULTS.put("demo.crudpage.filter-echo-init", "collectParams: — · onParamsChanged×0");
        DEFAULTS.put("demo.crudpage.filter-echo", "collectParams: {0} · onParamsChanged×{1}");
        // W9 批次 C 表单集成 demo 键（2026-11-13；三包 + DEFAULTS 四源同步）
        DEFAULTS.put("demo.form.w9-tip", "W9 表单运行时面：validateField 范围隔离（只校手机号，范围外留空不红）/ removeField·addField 动态增删 / setFieldError 服务端错误（「模拟提交」范围校验通过后驳回）/ focusField+scrollToField 失败定位 / getValues·setValues 批量往返");
        DEFAULTS.put("demo.form.w9-echo-init", "工号留空点「只校手机号」——范围外不亮错；「取值→回填往返」快照 provider 字段并原样回写");
        DEFAULTS.put("demo.form.w9-label-emp", "工号");
        DEFAULTS.put("demo.form.w9-label-phone", "手机号");
        DEFAULTS.put("demo.form.w9-ph-emp", "如 W1024");
        DEFAULTS.put("demo.form.w9-ph-phone", "11 位手机号");
        DEFAULTS.put("demo.form.w9-emp-rule", "工号须为 W+4 位数字");
        DEFAULTS.put("demo.form.w9-validate-phone", "只校手机号");
        DEFAULTS.put("demo.form.w9-phone-ok", "手机号校验通过（工号留空未亮红——范围外错误不写入）");
        DEFAULTS.put("demo.form.w9-phone-fail", "手机号未过：{0}");
        DEFAULTS.put("demo.form.w9-remove-emp", "移除工号");
        DEFAULTS.put("demo.form.w9-add-emp", "添加工号");
        DEFAULTS.put("demo.form.w9-removed", "工号字段已移除（布局行/校验/取值面即时退出）");
        DEFAULTS.put("demo.form.w9-added", "工号字段已添加（同规格重建）");
        DEFAULTS.put("demo.form.w9-server-err", "模拟提交");
        DEFAULTS.put("demo.form.w9-server-msg", "工号已存在");
        DEFAULTS.put("demo.form.w9-server-echo", "服务端驳回：工号错误行已点亮（编辑该字段规则通过即随复检通道消除）");
        DEFAULTS.put("demo.form.w9-server-clear", "清除服务端错误");
        DEFAULTS.put("demo.form.w9-server-cleared", "服务端错误已清除");
        DEFAULTS.put("demo.form.w9-locate", "定位首错");
        DEFAULTS.put("demo.form.w9-locate-none", "当前无错误可定位");
        DEFAULTS.put("demo.form.w9-locate-done", "已聚焦并滚动到「{0}」");
        DEFAULTS.put("demo.form.w9-values-btn", "取值→回填往返");
        DEFAULTS.put("demo.form.w9-values-echo", "getValues: {0}");
        DEFAULTS.put("demo.float-field.form-label", "设备编号");
        DEFAULTS.put("demo.float-field.form-ph", "如 EQ-2609");
        DEFAULTS.put("demo.float-field.form-echo-init", "表单值=输入文本；点「校验」看必填与取值");
        DEFAULTS.put("demo.float-field.form-echo", "getValues: {0}");
        DEFAULTS.put("demo.float-field.form-tip", "W9 表单集成：AstFloatField 实现 FormValueProvider——放进 AstForm 不抛 IAE；取值=输入文本、回填联动 label 浮动，校验失败红框走 setInvalid（1px invalidInk）");
        DEFAULTS.put("demo.autocomplete.form-label", "负责工位");
        DEFAULTS.put("demo.autocomplete.form-ph", "输入 SMT / AOI / ASM");
        DEFAULTS.put("demo.autocomplete.form-echo-init", "确认候选（Enter/点击）后取值即候选文本");
        DEFAULTS.put("demo.autocomplete.form-echo", "getValues: {0}");
        DEFAULTS.put("demo.autocomplete.form-tip", "W9 表单集成：AstAutoComplete 实现 FormValueProvider——取值=内嵌输入框文本（未选中时为当前输入），回填不弹建议层；setEnabled 连动内层输入框");
        DEFAULTS.put("demo.tri-state.form-label", "子项完成度");
        DEFAULTS.put("demo.tri-state.form-echo-init", "三态机器串：true（选中）/ false（未选）/ null（半选）");
        DEFAULTS.put("demo.tri-state.form-echo", "getValues: {0}");
        DEFAULTS.put("demo.tri-state.form-cycle", "推进三态");
        DEFAULTS.put("demo.tri-state.form-fill", "回填 \"null\"");
        DEFAULTS.put("demo.tri-state.form-tip", "W9 表单集成：三态机器串 \"true\"/\"false\"/\"null\"（半选）；未知串回填→半选（与 Checkbox/Switch 忽略口径不同）");
        DEFAULTS.put("demo.time-picker.form-label", "点检时间");
        DEFAULTS.put("demo.time-picker.form-range-label", "白班时段");
        DEFAULTS.put("demo.time-picker.form-echo-init", "含秒构造单值恒 \"HH:mm:ss\"；区间 \"start~end\"（未选侧省略）");
        DEFAULTS.put("demo.time-picker.form-values", "getValues 取值");
        DEFAULTS.put("demo.time-picker.form-fill", "回填 14:05 / 09:00:00~18:00:00");
        DEFAULTS.put("demo.time-picker.form-echo", "{0} · {1}");
        DEFAULTS.put("demo.time-picker.form-tip", "W9 表单集成：表单值机器格式——单值 \"HH:mm[:ss]\"（含秒构造含秒）、区间 \"start~end\"（ASCII 波浪号，显示层 \" ~ \" 不进表单值）；非法/空回填复位构造初值，不抛");
        DEFAULTS.put("demo.dynamicform.w9-tip", "W9 运行时规格增删：removeFieldSpec 摘规格（重名取先登记、未命中 no-op、不自动重建）+ rebuild 显式解锁重建（clearFields → 按剩余规格 build，运行时值不保留）；getValues/setValues 继承自 AstForm");
        DEFAULTS.put("demo.dynamicform.w9-echo-init", "摘除「关联工单号」规格后不自动重建——rebuild 前字段行保持（过渡态）");
        DEFAULTS.put("demo.dynamicform.w9-remove", "摘除工单规格");
        DEFAULTS.put("demo.dynamicform.w9-rebuild", "rebuild 重建");
        DEFAULTS.put("demo.dynamicform.w9-echo", "规格数 {0} · 已构建: {1}（rebuild 后值复位 defaultValue）");
        // W10 批次 D 运行时变更 demo 键（2026-11-14；三包 + DEFAULTS 四源同步）
        DEFAULTS.put("demo.tag.w10-tip", "W10 运行时 setType：芯片底/边/字色 paint 期按当前 type 从 token 派生——setType + repaint 即生效（此前换色系只能销毁重建）；配套 getType 读口回显");
        DEFAULTS.put("demo.tag.w10-toggle", "setType 切换：运行中 → 停机");
        DEFAULTS.put("demo.tag.w10-running", "运行中");
        DEFAULTS.put("demo.tag.w10-stopped", "停机");
        DEFAULTS.put("demo.tag.w10-echo", "当前类型：{0}");
        DEFAULTS.put("demo.card.w10-tip", "W10 运行时 setTitle：标题由 paintComponent 自绘（无标题子标签）——改字段 + revalidate + repaint；空串即无头卡片（标题栏出现/消失改变布局几何）；null 落空串");
        DEFAULTS.put("demo.card.w10-toggle", "setTitle 切换：有头 ↔ 无头");
        DEFAULTS.put("demo.card.w10-title", "工单 WO-2609-018");
        DEFAULTS.put("demo.card.w10-echo", "getTitle(): 「{0}」");
        DEFAULTS.put("demo.gauge.w10-tip", "W10 运行时 setRange：刻度标签缓存按新量程重建、当前值出界钳制（滚动过去）；warn/danger 阈值不随量程联动——绝对值 60/85 保持，量程 0-250 下分段占比缩小；min ≥ max 抛 IAE");
        DEFAULTS.put("demo.gauge.w10-toggle", "setRange 切换：0-100 ↔ 0-250");
        DEFAULTS.put("demo.gauge.w10-echo", "量程 [{0}, {1}] · 值 {2}");
        DEFAULTS.put("demo.segmented.w10-tip", "W10 运行时段变更：removeItem 删选中段 → 钳剩余末位（程序性复位不发 selection 事件，按需读 getSelectedIndex）；setItems 批量替换＝清空 + 逐加，选中复位 -1（null 数组抛 IAE）");
        DEFAULTS.put("demo.segmented.w10-remove", "删除选中段");
        DEFAULTS.put("demo.segmented.w10-reset", "setItems 重设");
        DEFAULTS.put("demo.segmented.w10-q1", "早");
        DEFAULTS.put("demo.segmented.w10-q2", "中");
        DEFAULTS.put("demo.segmented.w10-q3", "晚");
        DEFAULTS.put("demo.segmented.w10-echo", "段数 {0} · 选中 {1}");
        DEFAULTS.put("demo.contextmenu.w10-tip", "W10 运行时条目变更：setItemEnabled 等值替换启停（禁用项可见、静音灰、不可触发）/ removeItem 摘条目（正显示时弹层按原锚点重装配）/ clear 清空（空菜单 show 抛 IAE——右键触发已按条目数守卫）；条目序不含分隔线");
        DEFAULTS.put("demo.contextmenu.w10-host", "右键此面板弹出菜单");
        DEFAULTS.put("demo.contextmenu.w10-disable", "禁用「导出」");
        DEFAULTS.put("demo.contextmenu.w10-enable", "启用「导出」");
        DEFAULTS.put("demo.contextmenu.w10-remove", "移除末项");
        DEFAULTS.put("demo.contextmenu.w10-clear", "clear 清空");
        DEFAULTS.put("demo.contextmenu.w10-rebuild", "重建四项");
        DEFAULTS.put("demo.contextmenu.w10-disabled", "「导出」已禁用（可见、灰、不可触发）");
        DEFAULTS.put("demo.contextmenu.w10-enabled", "「导出」已启用");
        DEFAULTS.put("demo.contextmenu.w10-removed", "末项已移除");
        DEFAULTS.put("demo.contextmenu.w10-cleared", "已清空（右键不再弹出）");
        DEFAULTS.put("demo.contextmenu.w10-rebuilt", "四项已重建");
        DEFAULTS.put("demo.contextmenu.w10-echo", "条目 {0} 项 · {1}");
        DEFAULTS.put("demo.contextmenu.copied-action", "已复制（演示动作）");
        DEFAULTS.put("demo.collapse.w10-tip", "W10 运行时项变更：removeItem 摘组（展开状态随项走、其余组按新序重映射，标题点击 toggle 正确索引）；clearItems 全清；程序性结构变更不发 change 事件——展开集按需读 getOpenIndices");
        DEFAULTS.put("demo.collapse.w10-remove", "removeItem(0) 删首组");
        DEFAULTS.put("demo.collapse.w10-clear", "clearItems 清空");
        DEFAULTS.put("demo.collapse.w10-echo", "剩 {0} 组 · 展开 {1}");
        DEFAULTS.put("demo.carousel.w10-tip", "W10 运行时参数：setInterval 自动播放中重臂（停表再起，节奏重计；autoplay 关闭时只记录）/ setHeight 首选与最小尺寸随之（显式 setPreferredSize 仍优先）/ addSlide·removeSlide 张序钳制；空列表 next/prev 无操作，addSlide 后当前张归 0 恢复");
        DEFAULTS.put("demo.carousel.w10-interval", "setInterval：3s ↔ 1s");
        DEFAULTS.put("demo.carousel.w10-height", "setHeight：200 ↔ 320");
        DEFAULTS.put("demo.carousel.w10-add", "addSlide 追加一张");
        DEFAULTS.put("demo.carousel.w10-remove", "removeSlide 移除末张");
        DEFAULTS.put("demo.carousel.w10-echo", "张数 {0} · 当前 {1} · 间隔 {2}ms");
        DEFAULTS.put("demo.descriptions.w10-tip", "W10 运行时 setColumns：条目数据不动，排布/列槽等分/首选宽按新列数现算（无重建）；既有 span 超列数按列数钳制为满行宽——「备注」span 3 在 2 列下占满整行；<1 抛 IAE");
        DEFAULTS.put("demo.descriptions.w10-toggle", "setColumns 循环：3 → 2 → 4");
        DEFAULTS.put("demo.descriptions.w10-echo", "列数 {0}");
        DEFAULTS.put("demo.grid.w10-tip", "W10 运行时 setColumns（1..8，与构造器同口径）：分箱/首选尺寸/排布按列数现算，不重挂任何子项；新列数小于既有 span 时布局期按列数钳制为满行宽（末格 span 2 在 1 列下占满整行）");
        DEFAULTS.put("demo.grid.w10-toggle", "setColumns 循环：2 → 3 → 1");
        DEFAULTS.put("demo.grid.w10-echo", "列数 {0}");
        DEFAULTS.put("demo.grid.w10-last", "备注（span 2）");
        DEFAULTS.put("demo.image.w10-tip", "W10 运行时换图：setImage 按新图宽高重算等比缩放并 revalidate + repaint（全屏预览下一帧取新图）；缩略框是构造契约——首选尺寸不随图变（120×80 保持）；null 抛 IAE");
        DEFAULTS.put("demo.image.w10-swap", "setImage 换图（蓝 ↔ 橙）");
        DEFAULTS.put("demo.image.w10-echo", "首选尺寸 {0}×{1}（构造契约，不随图变）");
        // W11-T3 交付面：键盘可达性集中页 + 三事件口景（demo.kbd.* / demo.carousel.change-* /
        // demo.dropdown.dyn-* / demo.mentions.submit-*）
        DEFAULTS.put("demo.component.keyboard-tour", "键盘可达性");
        DEFAULTS.put("demo.keywords.keyboard-tour", "键盘,可达性,焦点,Tab,Space,Enter,激活,展开,导航,无鼠标");
        DEFAULTS.put("demo.kbd.intro", "W11 键盘族实景：全程不碰鼠标——Tab 遍历焦点；Space / Enter 激活按钮与图标钮（CloseButton / FloatButton / Backtop）；↓ / Enter / Space 展开闭合态选择器；↑↓ Enter Esc 走下拉弹层（禁用项跳过）。");
        DEFAULTS.put("demo.kbd.act-title", "Space / Enter 激活");
        DEFAULTS.put("demo.kbd.act-hint", "把焦点移到下方控件（Tab 或点击），按 Space 或 Enter——激活计数 +1（图标钮与普通按钮同径）");
        DEFAULTS.put("demo.kbd.fired", "激活计数：{0}");
        DEFAULTS.put("demo.kbd.closed-title", "闭合态展开键");
        DEFAULTS.put("demo.kbd.closed-hint", "聚焦选择器 / 树选择后按 ↓ / Enter / Space 直接展开候选弹层（此前闭合态无键响应——审计缺陷已修复）");
        DEFAULTS.put("demo.kbd.dd-title", "弹层键盘导航");
        DEFAULTS.put("demo.kbd.dd-hint", "展开下拉菜单后：↑↓ 移动高亮（禁用项跳过）、Enter 触发、Esc 收起（AstContextMenu 同款交互）");
        DEFAULTS.put("demo.carousel.change-title", "切换回调（W11）");
        DEFAULTS.put("demo.carousel.change-hint", "←/→ 键、指示点、聚焦滚轮或自动播放任一路切换 → addChangeListener 收到 (旧张, 新张)；结构变更（增删/整体替换）不派发");
        DEFAULTS.put("demo.carousel.change-init", "等待切换…");
        DEFAULTS.put("demo.carousel.change-echo", "切换：{0} → {1}");
        DEFAULTS.put("demo.dropdown.dyn-title", "动态项与禁用（W11）");
        DEFAULTS.put("demo.dropdown.dyn-hint", "运行时增删项 / 启停禁用：禁用项灰显、↑↓ 跳过、点击不触发、Enter 不触发但仍收起");
        DEFAULTS.put("demo.dropdown.dyn-disable", "禁用「导出」");
        DEFAULTS.put("demo.dropdown.dyn-enable", "启用「导出」");
        DEFAULTS.put("demo.dropdown.dyn-add", "addItem 追加");
        DEFAULTS.put("demo.dropdown.dyn-remove", "removeItem 末项");
        DEFAULTS.put("demo.dropdown.dyn-item", "新项 {0}");
        DEFAULTS.put("demo.dropdown.dyn-echo", "项数：{0}");
        DEFAULTS.put("demo.mentions.submit-title", "Enter 提交（W11）");
        DEFAULTS.put("demo.mentions.submit-hint", "弹层关：Enter / Ctrl+Enter 提交全文、Shift+Enter 换行；@ 候选弹层开时 Enter 仍为选中候选（不提交）");
        DEFAULTS.put("demo.mentions.submit-init", "尚未提交");
        DEFAULTS.put("demo.mentions.submit-echo", "已提交：{0}");
        // W12-T6 交付面：输入与选择收尾实景（demo.*.w12-* 键；三包 + DEFAULTS 四源同步）
        DEFAULTS.put("demo.input.w12-ro-tip", "只读编辑开关（W12-T1）：setEditable(false) 停输入不禁用——文本仍可选中复制，isEditable 读回（与 setEnabled 禁用态区分）");
        DEFAULTS.put("demo.input.w12-ro-ph", "只读工单号");
        DEFAULTS.put("demo.input.w12-ro-toggle", "切换只读 / 可编辑");
        DEFAULTS.put("demo.input.w12-ro-edit", "可编辑（isEditable=true）");
        DEFAULTS.put("demo.input.w12-ro-readonly", "只读（isEditable=false）");
        DEFAULTS.put("demo.textarea.w12-section", "字数上限与只读（W12-T1）");
        DEFAULTS.put("demo.textarea.w12-limit-ph", "限 10 字备注");
        DEFAULTS.put("demo.textarea.w12-limit-text", "设备点检正常");
        DEFAULTS.put("demo.textarea.w12-limit-hint", "setMaxLength(10)：超限输入截为前缀，右下角「当前/上限」计数");
        DEFAULTS.put("demo.textarea.w12-ro-ph", "只读文本域");
        DEFAULTS.put("demo.textarea.w12-ro-text", "已归档批次记录，不可编辑");
        DEFAULTS.put("demo.textarea.w12-ro-hint", "setEditable(false)：只读停输入");
        DEFAULTS.put("demo.input-number.w12-tip", "量程/步进运行时调整 + 可空语义（W12-T1/T5）：setRange 即时收窄（越界值滚动钳制）；clear() 显式进空态（占位显示、getFormValue \"\"），写值恒解除空态——判空用 getValueOrNull");
        DEFAULTS.put("demo.input-number.w12-ph", "可留空");
        DEFAULTS.put("demo.input-number.w12-range", "setRange(0,10)·setStep(2)");
        DEFAULTS.put("demo.input-number.w12-clear", "clear() 进空态");
        DEFAULTS.put("demo.input-number.w12-echo", "getValueOrNull(): {0} · getFormValue(): \"{1}\"");
        DEFAULTS.put("demo.scanfield.w12-tip", "异常信号脉冲（W12-T1）：signalError 触发与空码同款 danger 派生墨三峰脉冲（≈450ms 自动复位）——上位系统驳回条码时的视觉反馈");
        DEFAULTS.put("demo.scanfield.w12-signal", "signalError 脉冲");
        DEFAULTS.put("demo.search.w12-tip", "禁用级联（W12-T1）：setEnabled(false) 同步内嵌输入框与搜索按钮双口——内层不再可键入");
        DEFAULTS.put("demo.search.w12-disable", "setEnabled(false)");
        DEFAULTS.put("demo.search.w12-enable", "setEnabled(true)");
        DEFAULTS.put("demo.autocomplete.w12-obj-section", "对象候选与远程供给器（W12-T2）");
        DEFAULTS.put("demo.autocomplete.w12-obj-ph", "输入设备名（对象候选）");
        DEFAULTS.put("demo.autocomplete.w12-obj-init", "确认候选后回对象（key · label）");
        DEFAULTS.put("demo.autocomplete.w12-obj-echo", "选中对象：{0}（{1}）");
        DEFAULTS.put("demo.autocomplete.w12-provider-ph", "输入工单号（防抖取候选）");
        DEFAULTS.put("demo.autocomplete.w12-provider-section", "远程候选供给器（W12-T2）");
        DEFAULTS.put("demo.autocomplete.w12-provider-hint", "setSuggestionProvider：键入停顿防抖后后台取候选（结果仍按 contains 过滤）");
        DEFAULTS.put("demo.mentions.w12-obj-section", "对象提及与远程检索（W12-T2）");
        DEFAULTS.put("demo.mentions.w12-obj-tip", "用法同上：键入 @ 后接姓名（如 @陈）→ 弹层实时过滤 → Enter/点击选中，下方回显工号（对象通道 getMentionedItems）。远程检索：setSearchListener 每次文本变化回调 (全文, sink)，sink 只需回填「候选池」（如远端查询结果），组件自行按 @ 查询词过滤——切勿拿含 @ 的全文去筛名单（会回填空表清空候选）");
        DEFAULTS.put("demo.mentions.w12-obj-init", "@ 提及后回显工号（对象通道）");
        DEFAULTS.put("demo.mentions.w12-obj-echo", "已提及：{0}");
        DEFAULTS.put("demo.select.w12-section", "多选回显与占位（W12-T3）");
        DEFAULTS.put("demo.select.w12-op-grind", "打磨");
        DEFAULTS.put("demo.select.w12-op-assemble", "装配");
        DEFAULTS.put("demo.select.w12-op-inspect", "检测");
        DEFAULTS.put("demo.select.w12-values-hint", "setSelectedValues 按值回填（替换语义，未匹配忽略）");
        DEFAULTS.put("demo.select.w12-ph", "请选择产线");
        DEFAULTS.put("demo.select.w12-ph-hint", "setPlaceholder：单选空选择显示占位文本");
        DEFAULTS.put("demo.cascader.w12-tip", "值通道 + checkStrictly（W12-T3）：Option(label, value) 带值构造——getSelectedValues 回值集（null 值按 label 兜底）、getCheckedOptions 回 Option 对象；开关 true = 任意级可选、父子勾选不联动");
        DEFAULTS.put("demo.cascader.w12-values-init", "勾选后读回值通道");
        DEFAULTS.put("demo.cascader.w12-read", "读回值通道");
        DEFAULTS.put("demo.cascader.w12-values-echo", "getSelectedValues: {0} · getCheckedOptions: {1} 项");
        DEFAULTS.put("demo.cascader.w12-strictly", "父子不联动");
        DEFAULTS.put("demo.cascader.w12-async-tip", "空构造异步模式（W12-T3 契约变化）：空选项构造进「异步模式」（空面板可开）——setOptions 灌入后可用");
        DEFAULTS.put("demo.cascader.w12-load", "setOptions 灌入选项");
        DEFAULTS.put("demo.tree-select.w12-section", "多选与节点可选性（W12-T4）");
        DEFAULTS.put("demo.tree-select.w12-tip", "setMultiple(true) 翻转语义点选、触发框标签流；徐汇已 setDisabled 禁用、根节点经 setNodeSelectable 谓词拒绝；addNodesSelectionListener 回选中集合快照（仅多选触发）");
        DEFAULTS.put("demo.tree-select.w12-init", "点选 / 回填后回显选中集");
        DEFAULTS.put("demo.tree-select.w12-echo", "选中 {0} 项：{1}");
        DEFAULTS.put("demo.tree-select.w12-fill", "回填三节点（禁用剔除）");
        DEFAULTS.put("demo.date-picker.w12-section", "粒度面板与直输（W12-T4）");
        DEFAULTS.put("demo.date-picker.w12-day", "日");
        DEFAULTS.put("demo.date-picker.w12-month", "月");
        DEFAULTS.put("demo.date-picker.w12-year", "年");
        DEFAULTS.put("demo.date-picker.w12-week", "周");
        DEFAULTS.put("demo.date-picker.w12-echo", "getFormValue(): \"{0}\" · 直输 {1}");
        DEFAULTS.put("demo.date-picker.w12-edit-on", "开");
        DEFAULTS.put("demo.date-picker.w12-edit-off", "关");
        DEFAULTS.put("demo.date-picker.w12-edit-btn", "setEditable 直输");
        DEFAULTS.put("demo.date-picker.w12-hint", "setPickerType 月/年/周面板：既有选中保留、值序列化随粒度重新格式化；setEditable(true) 触发框换直输编辑框（ENTER 解析落值）");
        DEFAULTS.put("demo.time-picker.w12-tip", "可空语义（W12-T5）：clear() 显式进空态——占位显示、getFormValue \"\"、isEmpty true；setTime/弹层选值恒解除空态；构造恒有值（零破坏）");
        DEFAULTS.put("demo.time-picker.w12-ph", "请选择时间");
        DEFAULTS.put("demo.time-picker.w12-clear", "clear() 清空");
        DEFAULTS.put("demo.time-picker.w12-empty", "空态：isEmpty=true · getFormValue \"\"（占位显示）");
        DEFAULTS.put("demo.time-picker.w12-value", "已选 {0}：isEmpty=false");
        DEFAULTS.put("demo.time-picker.w12-range-init", "区间未选");
        DEFAULTS.put("demo.time-picker.w12-range-echo", "{0} 面板选值 {1}");
        // ---- W13-T6 交付面：表单/勾选/日历收尾实景（demo.*.w13-*；与三包四源同步）----
        DEFAULTS.put("demo.form.w13-label", "批次号");
        DEFAULTS.put("demo.form.w13-ph", "如 W1024");
        DEFAULTS.put("demo.form.w13-echo-init", "编辑字段后回显 (label, 新值)");
        DEFAULTS.put("demo.form.w13-change", "字段「{0}」变化 → {1}");
        DEFAULTS.put("demo.form.w13-rules-btn", "替换校验规则");
        DEFAULTS.put("demo.form.w13-lot-rule", "工号格式应为 W + 4 位数字");
        DEFAULTS.put("demo.form.w13-rules-echo", "规则已整体替换（旧规则退场、错误态同步清除）");
        DEFAULTS.put("demo.form.w13-tip", "字段规则整体替换与值变化监听（W13-T1）：setFieldRules 整体替换 addField 登记的规则（旧规则退场、错误态同步清除）；addFieldChangeListener 对适配表内字段（AstInput 等）值变化回调 (label, 新值)——裸件与未适配件不触发");
        DEFAULTS.put("demo.dynamicform.w13-echo-init", "编辑已适配字段后回显 (label, 新值)");
        DEFAULTS.put("demo.dynamicform.w13-echo", "字段「{0}」变化 → {1}");
        DEFAULTS.put("demo.dynamicform.w13-tip", "值变化联动监听（W13-T1 继承）：addFieldChangeListener 对 build/rebuild 展开的字段同样挂适配器——AstSelect/AstInputNumber/AstDatePicker 等未适配件不触发");
        DEFAULTS.put("demo.checkbox.w13-op-a", "点检");
        DEFAULTS.put("demo.checkbox.w13-op-b", "测量");
        DEFAULTS.put("demo.checkbox.w13-op-c", "包装");
        DEFAULTS.put("demo.checkbox.w13-init", "勾选后回显组值（分号串）");
        DEFAULTS.put("demo.checkbox.w13-echo", "组值「{0}」");
        DEFAULTS.put("demo.checkbox.w13-fill", "回填分号串（第 1;第 3 件）");
        DEFAULTS.put("demo.checkbox.w13-tip", "Group 多选族（W13-T5）：getSelectedItems/setSelectedItems 分号拼接串约定；setMax(2) 达限后超额勾选被静默阻断（组值不变、回调不触发）；整组回调回当前分号串——Group 不入 FormValueProvider 面（表单取值不收 Group）");
        DEFAULTS.put("demo.radio.w13-opt-a", "白班");
        DEFAULTS.put("demo.radio.w13-opt-b", "中班");
        DEFAULTS.put("demo.radio.w13-opt-c", "夜班");
        DEFAULTS.put("demo.radio.w13-init", "点选或索引选中后回显（选中项 · 索引）");
        DEFAULTS.put("demo.radio.w13-echo", "{0} · 索引 {1}");
        DEFAULTS.put("demo.radio.w13-pick", "选第一项（setSelectedIndex）");
        DEFAULTS.put("demo.radio.w13-tip", "整组回调与索引口（W13-T2）：addChangeListener 回新选中件（互斥落定后触发；clearSelection/取消不回调）；setSelectedIndex 经成员 setSelected(true) 通道；getSelectedIndex 无选中 -1");
        DEFAULTS.put("demo.tri-state.w13-section", "文本形态（W13-T3）");
        DEFAULTS.put("demo.tri-state.w13-text", "子项完成");
        DEFAULTS.put("demo.tri-state.w13-text-swap", "终检确认");
        DEFAULTS.put("demo.tri-state.w13-hint", "text 构造 / setText 换标签：方框靠左+右侧文本，AccessibleName 合成「标签，状态名」");
        DEFAULTS.put("demo.switch.w13-init", "点击翻转：拟「开」被拦（放行「关」）");
        DEFAULTS.put("demo.switch.w13-allow", "已放行翻转");
        DEFAULTS.put("demo.switch.w13-veto", "本次翻转被否决（状态停原侧——veto ≠ 禁用）");
        DEFAULTS.put("demo.switch.w13-prog", "程序置开（不约束）");
        DEFAULTS.put("demo.switch.w13-prog-echo", "程序式 setSelected 照常翻转（不经拦截）");
        DEFAULTS.put("demo.switch.w13-tip", "翻转前拦截（W13-T3）：setBeforeChange 入参=拟翻转目标态，false 否决当次翻转——前三路（点击/拖拽落定/键盘）受拦，程序式不约束");
        DEFAULTS.put("demo.slider.w13-init", "拖动或点按钮观察值域/步进");
        DEFAULTS.put("demo.slider.w13-value", "值 {0}（{1}）");
        DEFAULTS.put("demo.slider.w13-adjusting", "拖拽中");
        DEFAULTS.put("demo.slider.w13-idle", "静置");
        DEFAULTS.put("demo.slider.w13-step", "setStep(5)");
        DEFAULTS.put("demo.slider.w13-step-echo", "步进单元 {0}：键盘 ←/→ ±5、↑ ±50、滚轮每档 ±5");
        DEFAULTS.put("demo.slider.w13-range", "值域改 [20,80]");
        DEFAULTS.put("demo.slider.w13-tip", "步进单元与运行时值域（W13-T2，推翻「构造定格」）：setStep 每键 ±step（↑ ±10·step）、滚轮每档 ±step；setMin/setMax 运行时改界——越界旧值重钳+圆点重定位");
        DEFAULTS.put("demo.rate.w13-init", "只读展示值（真实评分 5）");
        DEFAULTS.put("demo.rate.w13-show", "展示 3.7");
        DEFAULTS.put("demo.rate.w13-echo", "展示 3.7（半星取档绘制；真实评分仍 {0}）");
        DEFAULTS.put("demo.rate.w13-tip", "只读展示值（W13-T3）：setDisplayValue 另立存储——[0,max] 任意小数（半星取档、a11y 精确展示），真实评分与表单值不受影响；非只读态调用 IAE，退出只读自动清除");
        DEFAULTS.put("demo.calendar.w13-init", "翻月后回显 (old, new)");
        DEFAULTS.put("demo.calendar.w13-month", "显示月 {0} → {1}");
        DEFAULTS.put("demo.calendar.w13-next", "下月（setDisplayedMonth）");
        DEFAULTS.put("demo.calendar.w13-monday", "周一起始（setFirstDayOfWeek）");
        DEFAULTS.put("demo.calendar.w13-tip", "显示月口+月份监听+周起始+日期标记（W13-T5）：addMonthChangeListener 回 (old,new)——导航与 setDisplayedMonth 单点派发；圆点标记随周起始换格移位；setFirstDayOfWeek 表头自周一起重排");
        DEFAULTS.put("demo.upload.w13-init", "移除/拒绝/合成回显事件在此显示");
        DEFAULTS.put("demo.upload.w13-removed", "已移除：{0}");
        DEFAULTS.put("demo.upload.w13-reject", "被拒：{0}（{1}）");
        DEFAULTS.put("demo.upload.w13-echo-btn", "合成回显服务端附件");
        DEFAULTS.put("demo.upload.w13-echo-name", "服务端附件-{0}.pdf");
        DEFAULTS.put("demo.upload.w13-echo-done", "已合成 SUCCESS 条目（不触发 onChanged），队列 {0} 项");
        DEFAULTS.put("demo.upload.w13-row-label", "W13-T4：");
        DEFAULTS.put("demo.upload.w13-hint", "onRemoved 移除回调（行内 × 与程序 remove 双路）/ RejectReason 拒绝归因（超限 OVER_LIMIT、滤除 FILTERED_OUT）/ addUploadedItem 合成回显（绕过 dispatch 不触发 onChanged）");
        // ---- W14-T7 交付面：导航与弹窗反馈收尾实景（demo.*.w14-*；与三包四源同步）----
        DEFAULTS.put("demo.avatar.w14-section", "运行时解封（W14-T1）");
        DEFAULTS.put("demo.avatar.w14-tip", "W14-T1 解封实景：setText 运行时改文本（null 归一空串）；setIcon 运行时换图标（非 null 压过文本，null 回文本模式）；setFit 仅作用图标模式——CONTAIN 原尺寸居中 / COVER 等比放大铺满并沿形状路径裁剪（不可变契约破——CHANGELOG 声明）");
        DEFAULTS.put("demo.avatar.w14-text", "换文本（setText）");
        DEFAULTS.put("demo.avatar.w14-icon", "换图标（setIcon）");
        DEFAULTS.put("demo.avatar.w14-fit", "切换 Fit（CONTAIN/COVER）");
        DEFAULTS.put("demo.avatargroup.w14-hint", "操作班组：setNameTooltipEnabled(true)——悬停成员头像弹全名提示（默认关闭）");
        DEFAULTS.put("demo.steps.w14-section", "切步事件与步骤描述（W14-T2）");
        DEFAULTS.put("demo.steps.w14-tip", "W14-T2 实景：addChangeListener 载荷=新 current 索引（setCurrent/←→ 键盘/next/prev 单点派发）；setStepDescription 标签下方一行小字描述（null 清除）——点「跳到第 3 步」观察切步回显");
        DEFAULTS.put("demo.steps.w14-s1", "创建工单");
        DEFAULTS.put("demo.steps.w14-s2", "派工确认");
        DEFAULTS.put("demo.steps.w14-s3", "完工回报");
        DEFAULTS.put("demo.steps.w14-d1", "填写工单基础信息");
        DEFAULTS.put("demo.steps.w14-d2", "班组长确认派工");
        DEFAULTS.put("demo.steps.w14-echo-init", "切步后回显新索引");
        DEFAULTS.put("demo.steps.w14-echo", "切步 → 当前索引 {0}");
        DEFAULTS.put("demo.steps.w14-set", "跳到第 3 步（setCurrent）");
        DEFAULTS.put("demo.wizard.w14-section", "切步通知/跳步/重置（W14-T2）");
        DEFAULTS.put("demo.wizard.w14-tip", "W14-T2 实景：addStepChangeListener 回 (old, new)——next/previous/按钮/setCurrentStep/reset 全走 showStep 单点（校验阻止与同值不触发）；setCurrentStep 跳步不过 validator；reset 回步 0 并收起错误行");
        DEFAULTS.put("demo.wizard.w14-step-a", "基本信息");
        DEFAULTS.put("demo.wizard.w14-step-b", "确认提交");
        DEFAULTS.put("demo.wizard.w14-body-a", "第一步面板（无校验器）");
        DEFAULTS.put("demo.wizard.w14-body-b", "第二步面板");
        DEFAULTS.put("demo.wizard.w14-echo-init", "切步后回显 (old, new)");
        DEFAULTS.put("demo.wizard.w14-echo", "切步 {0} → {1}");
        DEFAULTS.put("demo.wizard.w14-jump", "跳到第 2 步（setCurrentStep）");
        DEFAULTS.put("demo.wizard.w14-reset", "重置（reset）");
        DEFAULTS.put("demo.menu.w14-section", "动态增删与项级禁用（W14-T4）");
        DEFAULTS.put("demo.menu.w14-tip", "W14-T4 实景：removeMenuItem 删项（通道键缓存重建/active 映射前移/已展开子菜单全收）；setItemEnabled(false) 后该项鼠标点击不可触发（isItemEnabled 回读）；clearMenuItems 清空+active 清除");
        DEFAULTS.put("demo.menu.w14-m1", "生产看板");
        DEFAULTS.put("demo.menu.w14-m2", "质量分析");
        DEFAULTS.put("demo.menu.w14-m3", "设备台账");
        DEFAULTS.put("demo.menu.w14-remove", "删首项（removeMenuItem(0)）");
        DEFAULTS.put("demo.menu.w14-toggle", "禁用/启用第 2 项");
        DEFAULTS.put("demo.menu.w14-disabled", "第 2 项已禁用（点击不触发）");
        DEFAULTS.put("demo.menu.w14-enabled", "第 2 项已启用");
        DEFAULTS.put("demo.menu.w14-clear", "清空（clearMenuItems）");
        DEFAULTS.put("demo.menu.w14-cleared", "菜单已清空");
        DEFAULTS.put("demo.menu.w14-echo", "剩余 {0} 项");
        DEFAULTS.put("demo.tabs.w14-section", "标题 setter 与离开前拦截（W14-T4）");
        DEFAULTS.put("demo.tabs.w14-tip", "W14-T4 实景：setTabTitle 运行时改写（指示条宽随新文字重排）；setBeforeLeaveListener 返回 false 否决切页——编程 setSelectedIndex/键盘方向键/点击表头三入口统一拦截；× 关闭是独立通路不受拦（行为声明见 CHANGELOG）——试切第 3 页观察拦截");
        DEFAULTS.put("demo.tabs.w14-t1", "总览");
        DEFAULTS.put("demo.tabs.w14-t2", "明细");
        DEFAULTS.put("demo.tabs.w14-t3", "受限页");
        DEFAULTS.put("demo.tabs.w14-b1", "总览页内容");
        DEFAULTS.put("demo.tabs.w14-b2", "明细页内容");
        DEFAULTS.put("demo.tabs.w14-b3", "受限页内容（进入被拦）");
        DEFAULTS.put("demo.tabs.w14-rename", "改第 3 页标题（setTabTitle）");
        DEFAULTS.put("demo.tabs.w14-new-title", "审计报告");
        DEFAULTS.put("demo.tabs.w14-echo-init", "切页拦截回显");
        DEFAULTS.put("demo.tabs.w14-allow", "已放行切页（目标索引 {0}）");
        DEFAULTS.put("demo.tabs.w14-veto", "切页被否决（目标索引 {0}——仅放行前两页）");
        DEFAULTS.put("demo.anchor.w14-scroll", "滚到底部段（scrollTo(2)）");
        DEFAULTS.put("demo.anchor.w14-back", "回到顶部段（scrollToAnchor）");
        DEFAULTS.put("demo.anchor.w14-tip", "W14-T4 实景：scrollTo(索引) 编程滚动（bind 后直落视口坐标+激活该锚点）；scrollToAnchor(组件) 反向定位目标段（未知目标 no-op 不抛）");
        DEFAULTS.put("demo.pagination.w14-init", "改每页条数后回显（size · 当前页）");
        DEFAULTS.put("demo.pagination.w14-echo", "size={0} · 当前页={1}（重置回 1 后派发）");
        DEFAULTS.put("demo.pagination.w14-size20", "setPageSize(20)");
        DEFAULTS.put("demo.pagination.w14-size50", "setPageSize(50)");
        DEFAULTS.put("demo.pagination.w14-tip", "W14-T3 实景：addPageSizeChangeListener 每页条数变化回调；setPageSize 每次调用（含同值）重置回第 1 页并派发 size-change（页码监听不因重置触发）——行为变化见 CHANGELOG");
        DEFAULTS.put("demo.table.w14-tree-section", "树形展开门面（W14-T3）");
        DEFAULTS.put("demo.table.w14-tree-tip", "W14-T3 实景：setRowExpanded/expandAll/collapseAll 门面三委托模型 treeExpanded 系统（与 C7 详情行两套状态各归各；越界 IAE）");
        DEFAULTS.put("demo.table.w14-col-item", "物料");
        DEFAULTS.put("demo.table.w14-col-qty", "数量");
        DEFAULTS.put("demo.table.w14-root", "成品-整机");
        DEFAULTS.put("demo.table.w14-child-a", "部件-主板");
        DEFAULTS.put("demo.table.w14-child-b", "部件-电源");
        DEFAULTS.put("demo.table.w14-expand", "expandAll");
        DEFAULTS.put("demo.table.w14-collapse", "collapseAll");
        DEFAULTS.put("demo.table.w14-one", "展开根行（setRowExpanded）");
        DEFAULTS.put("demo.table.w14-insert-section", "平表定位插行（W14-T3）");
        DEFAULTS.put("demo.table.w14-insert-tip", "W14-T3 实景：insertRow(位, values...) 定位插行——先校验后收口+raw 键控状态平移（编辑中收口/撤销栈/底色墨全平移；树模式 IAE 拒绝——平表专用）");
        DEFAULTS.put("demo.table.w14-row-1", "工单-A");
        DEFAULTS.put("demo.table.w14-row-2", "工单-C");
        DEFAULTS.put("demo.table.w14-insert", "在位 1 插行（insertRow）");
        DEFAULTS.put("demo.table.w14-new-a", "工单-B1");
        DEFAULTS.put("demo.table.w14-new-b", "工单-B2");
        DEFAULTS.put("demo.tree.w14-section", "搜索过滤（W14-T3）");
        DEFAULTS.put("demo.tree.w14-tip", "W14-T3 实景：filter(关键字) 命中路径自动展开呈现（不改节点 expanded 字段——清除后按既有展开态恢复）；setFilter(谓词) 同管道；filter(\"\")/setFilter(null) 清除全量恢复；无命中 → 零可见行");
        DEFAULTS.put("demo.tree.w14-ph", "输入关键字");
        DEFAULTS.put("demo.tree.w14-filter", "filter 过滤");
        DEFAULTS.put("demo.tree.w14-echo", "过滤「{0}」命中路径已展开");
        DEFAULTS.put("demo.tree.w14-clear", "清除（filter(\"\")）");
        DEFAULTS.put("demo.tree.w14-cleared", "过滤已清除（全量恢复）");
        DEFAULTS.put("demo.transfer.w14-tip", "W14-T3 实景：setCheckedKeys 预置左端勾选（标题栏三态 INDETERMINATE；getSelectedKeys 空、change 不触发——≠ setSelectedKeys）；moveToRight/moveToLeft 与按钮同一实现同一通路（无勾选 no-op 不派发），change 回显已选数");
        DEFAULTS.put("demo.transfer.w14-check", "预置勾选 k0,k2（setCheckedKeys）");
        DEFAULTS.put("demo.transfer.w14-right", "右移（moveToRight）");
        DEFAULTS.put("demo.transfer.w14-left", "左移（moveToLeft）");
        DEFAULTS.put("demo.alert.w14-section", "关闭通知（W14-T5）");
        DEFAULTS.put("demo.alert.w14-tip", "W14-T5 实景：addCloseListener 多播——点右侧警告条 × 触发关闭回显（行为变化：原 × 硬编码 close(()->{}) 会覆盖清程序回调，现独立通知通路不触碰回调；程序 close(Runnable) 不发 × 通知——两通路独立）");
        DEFAULTS.put("demo.alert.w14-title", "后台同步中");
        DEFAULTS.put("demo.alert.w14-body", "同步进行中——点 × 关闭本条（监听器回显）");
        DEFAULTS.put("demo.alert.w14-init", "点 × 后回显关闭通知");
        DEFAULTS.put("demo.alert.w14-closed", "closeListener 已触发（× 通知通路）");
        DEFAULTS.put("demo.message.w14-section", "按 key 单条关闭（W14-T5）");
        DEFAULTS.put("demo.message.w14-pop", "弹带 key 消息");
        DEFAULTS.put("demo.message.w14-text", "导出任务完成（key 关联，10 秒停留）");
        DEFAULTS.put("demo.message.w14-close", "close(owner, key)");
        DEFAULTS.put("demo.message.w14-close-all", "closeAll(owner)");
        DEFAULTS.put("demo.notification.w14-section", "key 关联单条关闭（W14-T5）");
        DEFAULTS.put("demo.notification.w14-pop", "弹带 key 通知");
        DEFAULTS.put("demo.notification.w14-title", "数据同步完成");
        DEFAULTS.put("demo.notification.w14-text", "同 key 多次 show 各自成条（无合并）；dismiss 按 key 单条关闭");
        DEFAULTS.put("demo.notification.w14-dismiss", "dismiss(owner, key)");
        DEFAULTS.put("demo.messagebox.w14-section", "prompt 输入式（W14-T5）");
        DEFAULTS.put("demo.messagebox.w14-prompt", "prompt 输入批次号");
        DEFAULTS.put("demo.messagebox.w14-text", "请输入新批次号");
        DEFAULTS.put("demo.messagebox.w14-init", "W1024");
        DEFAULTS.put("demo.messagebox.w14-confirm", "已确认，输入值「{0}」");
        DEFAULTS.put("demo.messagebox.w14-cancel", "已取消");
        DEFAULTS.put("demo.dialog.w14-section", "关闭前拦截 veto（W14-T5）");
        DEFAULTS.put("demo.dialog.w14-open", "打开带 veto 的对话框");
        DEFAULTS.put("demo.dialog.w14-title", "编辑工单");
        DEFAULTS.put("demo.dialog.w14-body", "表单未保存——前 2 次关闭尝试（×/取消/Esc/遮罩）被拦截，之后放行；程序 close 不征询");
        DEFAULTS.put("demo.dialog.w14-veto", "关闭被拦截（beforeClose=false，剩余 {0} 次）");
        DEFAULTS.put("demo.dialog.w14-tip", "W14-T5 实景：setBeforeCloseHandler(owner, handler) 须在 show 后调用（作用于当前卡片，随卡片生命周期）；仅用户路径征询（×/取消按钮/Esc/遮罩；确定按钮不征询）；false 阻止本次关闭");
        DEFAULTS.put("demo.drawer.w14-section", "关闭前拦截 veto（W14-T5）");
        DEFAULTS.put("demo.drawer.w14-open", "打开带 veto 的抽屉");
        DEFAULTS.put("demo.drawer.w14-title", "工序参数");
        DEFAULTS.put("demo.drawer.w14-body", "参数未保存——第 1 次关闭尝试（×/Esc/遮罩）被拦截，之后放行；与 Dialog.setBeforeCloseHandler 同名同契约");
        DEFAULTS.put("demo.drawer.w14-veto", "关闭被拦截（beforeClose=false，剩余 {0} 次）");
        DEFAULTS.put("demo.drawer.w14-tip", "W14-T5 实景：AstDrawer.setBeforeCloseHandler(owner, handler)——仅用户路径（×/Esc/遮罩）征询；false 阻止；程序 close 不征询不受拦");
        DEFAULTS.put("demo.loading.w14-section", "service 一行式全屏加载（W14-T6）");
        DEFAULTS.put("demo.loading.w14-btn", "service 全屏加载（2.5s 自收）");
        DEFAULTS.put("demo.loading.w14-text", "正在同步产线数据…");
        DEFAULTS.put("demo.loading.w14-hint", "AstLoading.service(owner, text) 内部装配 FULLSCREEN 实例+setGlassPane+showLoading（替换宿主既有 glassPane 且不还原——调用方自行暂存）；返回实例 hideLoading() 收口，生命周期归调用方");
        DEFAULTS.put("demo.progress-overlay.w14-section", "文案槽与 run 一行式（W14-T6）");
        DEFAULTS.put("demo.progress-overlay.w14-install", "install(目标, 文案)");
        DEFAULTS.put("demo.progress-overlay.w14-text", "拼命加载中");
        DEFAULTS.put("demo.progress-overlay.w14-run", "run(目标, 文案, 任务体)");
        DEFAULTS.put("demo.progress-overlay.w14-run-text", "run 执行中");
        DEFAULTS.put("demo.progress-overlay.w14-hint", "install(target, text) 幂等同句柄+文案更新；Handle.setText 热更新；run 同步执行任务体后 finally 自动卸载（任务体在 EDT 执行——异步任务请用 install+remove）");
        DEFAULTS.put("demo.popover.w14-section", "虚拟锚与 open 事件（W14-T6）");
        DEFAULTS.put("demo.popover.w14-tip", "W14-T6 实景：showPopover(锚, 区) 程序化弹到指定锚定区（锚坐标系命中区；锚离层回落内部触发器锚定）；addOpenChangeListener 回 true/false（全部翻转路径集中 fire）；setOnShow/setOnHide 同源钩子");
        DEFAULTS.put("demo.popover.w14-title", "工单详情");
        DEFAULTS.put("demo.popover.w14-body", "虚拟锚弹层（点「弹出到按钮区」或触发器）");
        DEFAULTS.put("demo.popover.w14-trigger", "气泡卡片");
        DEFAULTS.put("demo.popover.w14-init", "open 事件回显");
        DEFAULTS.put("demo.popover.w14-echo", "open={0}");
        DEFAULTS.put("demo.popover.w14-on-show", "onShow 已触发");
        DEFAULTS.put("demo.popover.w14-on-hide", "onHide 已触发");
        DEFAULTS.put("demo.popover.w14-show", "弹出到按钮区（showPopover(锚,区)）");
        DEFAULTS.put("demo.popover.w14-hide", "hidePopover");
        DEFAULTS.put("demo.popconfirm.w14-section", "虚拟锚（W14-T6）");
        DEFAULTS.put("demo.popconfirm.w14-tip", "W14-T6 实景：showPopconfirm(锚, 区) 与 Popover 统一 SPI——组件本体无需入行布局，确认卡片弹到指定锚定区（默认 ABOVE；锚离层回落内部触发件锚定）；确认/取消照常回调");
        DEFAULTS.put("demo.popconfirm.w14-msg", "确认删除该工序？");
        DEFAULTS.put("demo.popconfirm.w14-trigger", "（未入行内置触发件）");
        DEFAULTS.put("demo.popconfirm.w14-host", "删除工序（虚拟锚）");
        DEFAULTS.put("demo.popconfirm.w14-confirmed", "已确认删除（虚拟锚卡片）");
        DEFAULTS.put("demo.popconfirm.w14-cancelled", "已取消");
        DEFAULTS.put("demo.tooltip.w14-section", "manual 编程式提示（W14-T6）");
        DEFAULTS.put("demo.tooltip.w14-tip", "W14-T6 实景：show(target, text) 直挂共享弹层（生命周期完全由调用方控制——manual 显示期悬停不抢弹层、退出路径也让位）；hide() 全局收起并解除 manual 占用（悬停驱动自动恢复）；isShowing()=弹层已挂载（含淡出期间）");
        DEFAULTS.put("demo.tooltip.w14-target", "manual 目标（兼悬停）");
        DEFAULTS.put("demo.tooltip.w14-hover-tip", "悬停提示（manual 显示期被互斥让位）");
        DEFAULTS.put("demo.tooltip.w14-init", "show/hide 后回显 isShowing");
        DEFAULTS.put("demo.tooltip.w14-show", "show(target, text)");
        DEFAULTS.put("demo.tooltip.w14-manual-text", "手动提示：生命周期由调用方控制");
        DEFAULTS.put("demo.tooltip.w14-shown", "isShowing=true（已挂载）");
        DEFAULTS.put("demo.tooltip.w14-hide", "hide()");
        DEFAULTS.put("demo.tooltip.w14-hidden", "isShowing=false（已收起，悬停自动恢复）");
        DEFAULTS.put("demo.tour.w14-tip", "W14-T6 实景：goTo(i) 跳步（越界 no-op）；start(root, startIdx) 指定起始步（越界 IAE）；setOnStepChange 回步下标（start/goTo/next/previous 单点）；setShowClose(true) 步卡 ×（end+onFinished）；setMaskBlocking(true)+setTargetAreaClickable(false) = 遮罩全拦截洞仅高亮");
        DEFAULTS.put("demo.tour.w14-g1", "引导目标一");
        DEFAULTS.put("demo.tour.w14-g2", "引导目标二");
        DEFAULTS.put("demo.tour.w14-s1t", "开始引导");
        DEFAULTS.put("demo.tour.w14-s1d", "第 1 步（可从第 2 步起跳）");
        DEFAULTS.put("demo.tour.w14-s2t", "最后一步");
        DEFAULTS.put("demo.tour.w14-s2d", "第 2 步——步卡带 ×（setShowClose）");
        DEFAULTS.put("demo.tour.w14-init", "步变更回显");
        DEFAULTS.put("demo.tour.w14-echo", "当前步 {0}");
        DEFAULTS.put("demo.tour.w14-start-at", "从第 2 步开始（start(root,1)）");
        DEFAULTS.put("demo.tour.w14-go", "跳回第 1 步（goTo(0)）");
        DEFAULTS.put("palette.accessible", "命令面板");
        DEFAULTS.put("palette.placeholder", "搜索命令…");
        DEFAULTS.put("popconfirm.cancel", "取消");
        DEFAULTS.put("popconfirm.confirm", "确定");
        DEFAULTS.put("popconfirm.default-trigger", "删除");
        DEFAULTS.put("popover.default-trigger", "弹出框");
        DEFAULTS.put("form.validation.async-error", "后台校验执行异常");
        DEFAULTS.put("demo.form.async-section", "异步校验（用户名查重模拟）");
        DEFAULTS.put("demo.form.async-hint", "输入用户名后失焦：同步规则先过，后台 120ms 模拟查重（admin 已占用）");
        DEFAULTS.put("demo.form.async-label", "用户名");
        DEFAULTS.put("demo.form.async-echo-ok", "用户名可用");
        DEFAULTS.put("demo.form.async-echo-taken", "用户名已被占用");
        DEFAULTS.put("demo.form.pos-top", "上");
        DEFAULTS.put("demo.form.qty-placeholder", "如 480");
        DEFAULTS.put("demo.form.report-pass", "报工校验通过");
        DEFAULTS.put("demo.form.reset", "一键还原");
        DEFAULTS.put("demo.form.rule-echo-init", "点击「校验报工」查看三种规则结果");
        DEFAULTS.put("demo.form.rules-section", "校验规则（MaxLengthRule / RegexRule / TypeRule 报工录入）");
        DEFAULTS.put("demo.form.section", "表单 + 校验规则（必填 / 最小长度 / 邮箱）");
        DEFAULTS.put("demo.form.username", "请输入用户名");
        DEFAULTS.put("demo.form.validate", "校验");
        DEFAULTS.put("demo.form.validate-report", "校验报工");
        DEFAULTS.put("demo.form.wo-placeholder", "如 WO-2609-018");
        DEFAULTS.put("demo.form.wo-rule", "工单号须为 WO-XXXX-XXX（4 位年月 + 3 位流水）");
        DEFAULTS.put("demo.formdialog.async-boom", "异步第 {0} 次提交：保存失败（模拟）→ 保窗 + 按钮恢复 + 错误提示，可再次提交");
        DEFAULTS.put("demo.formdialog.async-btn", "异步提交（2 秒延迟 · 首提失败保窗 · 处理中锁定关闭）");
        DEFAULTS.put("demo.formdialog.async-done", "异步第 {0} 次提交成功：延迟 2 秒后关窗（{1} × {2}）");
        DEFAULTS.put("demo.formdialog.async-hint", "提交期按钮 loading「保存中…」且取消/×/Esc/遮罩锁定；首提模拟失败恢复并可再提交，次提成功关窗");
        DEFAULTS.put("demo.formdialog.async-title", "异步提交（2 秒模拟延迟）");
        DEFAULTS.put("demo.formdialog.boom-title", "保存失败（模拟）");
        DEFAULTS.put("demo.formdialog.contract-hint", "契约：listener 返回 true 关窗；false / 抛异常保窗（取消/Esc 不回调）");
        DEFAULTS.put("demo.formdialog.create-title", "新增物料（同步）");
        DEFAULTS.put("demo.formdialog.echo-init", "操作回显区");
        DEFAULTS.put("demo.formdialog.edit-btn", "编辑回填（initialValues）");
        DEFAULTS.put("demo.formdialog.edit-echo", "编辑提交：{0} → {1}");
        DEFAULTS.put("demo.formdialog.edit-hint", "三字段经 setInitialValues 回填；提交回显「旧名 → 新名」");
        DEFAULTS.put("demo.formdialog.edit-title", "编辑物料");
        DEFAULTS.put("demo.formdialog.saved", "已提交：{0} × {1}（返回 true → 关窗）");
        DEFAULTS.put("demo.formdialog.section", "弹窗表单（Spec 驱动 · 校验闸 · 同步/异步提交契约）");
        DEFAULTS.put("demo.formdialog.sync-btn", "同步提交（校验失败 → 补值 → 成功）");
        DEFAULTS.put("demo.formdialog.sync-hint", "名称留空点提交：校验失败不关窗（错误文案 + 首错聚焦）；补值再提交 → 成功 toast");
        DEFAULTS.put("demo.formdialog.steps-btn", "分步表单");
        DEFAULTS.put("demo.formdialog.steps-title", "新增物料（分步）");
        DEFAULTS.put("demo.formdialog.step-basic", "基本信息");
        DEFAULTS.put("demo.formdialog.step-confirm", "确认提交");
        DEFAULTS.put("demo.formdialog.steps-echo", "分步提交：{0} × {1}");
        DEFAULTS.put("demo.formdialog.steps-hint", "分步模式（V2-4）：setSteps 两步（基本信息/确认提交）——FieldSpec.step 标记归组；「下一步」逐步校验、末步提交走既有 onSubmit 契约（首错落非当前步自动跳回）");
        // 抽屉表单演示节（AstFormDrawer；批七收尾 2026-10-05）
        DEFAULTS.put("demo.formdrawer.section", "抽屉表单（FormDialog 同构契约 · 右侧滑出 · 提交/校验/Esc 三路）");
        DEFAULTS.put("demo.formdrawer.hint", "「抽屉编辑」打开两字段表单（名称必填 + 数量默认 18）：提交 → 回显值并关抽屉；名称留空提交 → 校验失败保抽屉（首错聚焦 + 错误行）；Esc / × / 取消 → 关闭不回调（取消路回显）。与 AstFormDialog 完全同构（Spec / 同步/异步提交契约复用），仅承载从居中弹窗换右侧抽屉（宽度 setWidth 钳制 [240, 宿主宽×0.6]）");
        DEFAULTS.put("demo.formdrawer.open-btn", "抽屉编辑");
        DEFAULTS.put("demo.formdrawer.title", "编辑物料（抽屉）");
        DEFAULTS.put("demo.formdrawer.field-name", "名称");
        DEFAULTS.put("demo.formdrawer.field-qty", "数量");
        DEFAULTS.put("demo.formdrawer.echo-init", "提交 / 校验失败 / Esc 三路回显区");
        DEFAULTS.put("demo.formdrawer.echo-submitted", "提交：{0} × {1}（返回 true → 关抽屉）");
        DEFAULTS.put("demo.formdrawer.echo-invalid", "校验失败：名称必填——抽屉保持打开，首错聚焦");
        DEFAULTS.put("demo.formdrawer.echo-cancel", "已取消（Esc / × / 取消路径，不回调 onSubmit）");
        // 动态字段组演示节（AstFormList；批七收尾 2026-10-05）
        DEFAULTS.put("demo.formlist.section", "动态字段组（GroupSpec 模板 · 组增删 · 序号重排 · 收集/回填）");
        DEFAULTS.put("demo.formlist.hint", "「联系方式」组 = 类型 SELECT + 号码 TEXT（必填）；组头部「删除」直接删（V1 无确认——业务可继承 removeGroup 前置拦截）；删除后序号自动重排 1..N");
        DEFAULTS.put("demo.formlist.hint-collect", "「收集值」经 getValues 按组收集（每组 标签 → 值串）；预填 2 组经 setValues 先对齐组数再逐组回填（编辑场景）");
        DEFAULTS.put("demo.formlist.group-label", "联系方式");
        DEFAULTS.put("demo.formlist.field-type", "类型");
        DEFAULTS.put("demo.formlist.field-phone", "号码");
        DEFAULTS.put("demo.formlist.type-mobile", "手机");
        DEFAULTS.put("demo.formlist.type-tel", "座机");
        DEFAULTS.put("demo.formlist.type-email", "邮箱");
        DEFAULTS.put("demo.formlist.collect", "收集值");
        DEFAULTS.put("demo.formlist.collected", "{0} 组：{1}");
        DEFAULTS.put("demo.formlist.echo-init", "点击「收集值」回显 getValues");
        DEFAULTS.put("demo.icon.all", "全部图标（{0} 枚 · 每行 10 枚 · 中文名对照）");
        DEFAULTS.put("demo.icon.arrow-down", "向下箭头");
        DEFAULTS.put("demo.icon.arrow-left", "向左箭头");
        DEFAULTS.put("demo.icon.arrow-right", "向右箭头");
        DEFAULTS.put("demo.icon.arrow-up", "向上箭头");
        DEFAULTS.put("demo.icon.back", "返回");
        DEFAULTS.put("demo.icon.barcode", "条码");
        DEFAULTS.put("demo.icon.bell", "铃铛");
        DEFAULTS.put("demo.icon.bypass", "跳站");
        DEFAULTS.put("demo.icon.calendar", "日历");
        DEFAULTS.put("demo.icon.camera", "相机");
        DEFAULTS.put("demo.icon.caret-down", "细下箭头");
        DEFAULTS.put("demo.icon.caret-left", "细左箭头");
        DEFAULTS.put("demo.icon.caret-right", "细右箭头");
        DEFAULTS.put("demo.icon.caret-up", "细上箭头");
        DEFAULTS.put("demo.icon.cassette", "硅片盒");
        DEFAULTS.put("demo.icon.check", "对勾");
        DEFAULTS.put("demo.icon.chevron-down", "V形下箭头");
        DEFAULTS.put("demo.icon.chevron-left", "V形左箭头");
        DEFAULTS.put("demo.icon.chevron-right", "V形右箭头");
        DEFAULTS.put("demo.icon.chevron-up", "V形上箭头");
        DEFAULTS.put("demo.icon.circle-check", "圆形对勾");
        DEFAULTS.put("demo.icon.circle-close", "圆形叉号");
        DEFAULTS.put("demo.icon.circle-info", "圆形信息");
        DEFAULTS.put("demo.icon.circle-warning", "圆形警告");
        DEFAULTS.put("demo.icon.clock", "时钟");
        DEFAULTS.put("demo.icon.close", "关闭");
        DEFAULTS.put("demo.icon.collection", "收藏夹");
        DEFAULTS.put("demo.icon.copy", "复制");
        DEFAULTS.put("demo.icon.delete", "删除");
        DEFAULTS.put("demo.icon.delete-filled", "实心删除");
        DEFAULTS.put("demo.icon.die", "芯粒");
        DEFAULTS.put("demo.icon.double-chevron-left", "双V形左箭头");
        DEFAULTS.put("demo.icon.double-chevron-right", "双V形右箭头");
        DEFAULTS.put("demo.icon.down", "故障");
        DEFAULTS.put("demo.icon.download", "下载");
        DEFAULTS.put("demo.icon.edit", "编辑");
        DEFAULTS.put("demo.icon.equipment", "机台");
        DEFAULTS.put("demo.icon.error", "错误");
        DEFAULTS.put("demo.icon.eye", "查看");
        DEFAULTS.put("demo.icon.eye-off", "隐藏");
        DEFAULTS.put("demo.icon.filter-filled", "筛选");
        DEFAULTS.put("demo.icon.flow", "流量");
        DEFAULTS.put("demo.icon.full-screen", "全屏");
        DEFAULTS.put("demo.icon.idle", "待机");
        DEFAULTS.put("demo.icon.info", "信息");
        DEFAULTS.put("demo.icon.link", "链接");
        DEFAULTS.put("demo.icon.loading", "加载");
        DEFAULTS.put("demo.icon.location", "定位");
        DEFAULTS.put("demo.icon.lock", "锁定");
        DEFAULTS.put("demo.icon.lot", "批次");
        DEFAULTS.put("demo.icon.maintenance", "保养");
        DEFAULTS.put("demo.icon.material", "物料");
        DEFAULTS.put("demo.icon.menu", "菜单");
        DEFAULTS.put("demo.icon.merge", "合批");
        DEFAULTS.put("demo.icon.message", "消息");
        DEFAULTS.put("demo.icon.minus", "减号");
        DEFAULTS.put("demo.icon.more", "更多");
        DEFAULTS.put("demo.icon.phone", "电话");
        DEFAULTS.put("demo.icon.plus", "加号");
        DEFAULTS.put("demo.icon.power", "电力");
        DEFAULTS.put("demo.icon.pressure", "压力");
        DEFAULTS.put("demo.icon.print", "打印");
        DEFAULTS.put("demo.icon.qrcode", "二维码");
        DEFAULTS.put("demo.icon.question", "问号");
        DEFAULTS.put("demo.icon.recipe", "配方");
        DEFAULTS.put("demo.icon.refresh", "刷新");
        DEFAULTS.put("demo.icon.rework", "返工");
        DEFAULTS.put("demo.icon.route", "工序流转");
        DEFAULTS.put("demo.icon.run", "运行");
        DEFAULTS.put("demo.icon.scan", "扫码");
        DEFAULTS.put("demo.icon.search", "搜索");
        DEFAULTS.put("demo.icon.semantic", "语义色 + 尺寸 + 旋转");
        DEFAULTS.put("demo.icon.setting", "设置");
        DEFAULTS.put("demo.icon.share", "分享");
        DEFAULTS.put("demo.icon.sort", "排序");
        DEFAULTS.put("demo.icon.spin-hint", "← 旋转中");
        DEFAULTS.put("demo.icon.pulse-hint", "← 呼吸中");
        DEFAULTS.put("demo.icon.drawin-replay", "重播画入");
        DEFAULTS.put("demo.icon.drawin-hint", "← 画入");
        DEFAULTS.put("demo.result.switch", "切换状态（图标画入）");
        DEFAULTS.put("demo.icon.split", "拆批");
        DEFAULTS.put("demo.icon.star", "星标");
        DEFAULTS.put("demo.icon.star-filled", "实心星标");
        DEFAULTS.put("demo.icon.stop", "停机");
        DEFAULTS.put("demo.icon.success", "成功");
        DEFAULTS.put("demo.icon.temperature", "温度");
        DEFAULTS.put("demo.icon.thickness", "厚度");
        DEFAULTS.put("demo.icon.travel-card", "随工单");
        DEFAULTS.put("demo.icon.robot", "机器人");
        DEFAULTS.put("demo.icon.brain", "大脑");
        DEFAULTS.put("demo.icon.sparkles", "AI 星芒");
        DEFAULTS.put("demo.icon.ai-section", "AI / Agent 动态");
        DEFAULTS.put("demo.icon.ai-hint", "星芒呼吸 · 芯片自旋 · 闪电呼吸");
        DEFAULTS.put("demo.icon.chat-ai", "AI 对话");
        DEFAULTS.put("demo.icon.terminal", "终端");
        DEFAULTS.put("demo.icon.cpu", "芯片");
        DEFAULTS.put("demo.icon.graph", "知识图谱");
        DEFAULTS.put("demo.icon.microphone", "麦克风");
        DEFAULTS.put("demo.icon.send", "发送");
        DEFAULTS.put("demo.icon.lightning", "闪电");
        DEFAULTS.put("demo.icon.file", "文件");
        DEFAULTS.put("demo.icon.folder", "文件夹");
        DEFAULTS.put("demo.icon.save", "保存");
        DEFAULTS.put("demo.icon.undo", "撤销");
        DEFAULTS.put("demo.icon.redo", "重做");
        DEFAULTS.put("demo.icon.play", "播放");
        DEFAULTS.put("demo.icon.pause", "暂停");
        DEFAULTS.put("demo.icon.zoom-in", "放大");
        DEFAULTS.put("demo.icon.zoom-out", "缩小");
        DEFAULTS.put("demo.icon.volume", "音量");
        DEFAULTS.put("demo.icon.volume-off", "静音");
        DEFAULTS.put("demo.icon.user-group", "团队");
        DEFAULTS.put("demo.icon.heart", "收藏");
        DEFAULTS.put("demo.icon.shield", "安全");
        DEFAULTS.put("demo.icon.code", "代码");
        DEFAULTS.put("demo.icon.unlock", "解锁");
        DEFAULTS.put("demo.icon.upload", "上传");
        DEFAULTS.put("demo.icon.user", "用户");
        DEFAULTS.put("demo.icon.wafer", "晶圆");
        DEFAULTS.put("demo.icon.warehouse", "仓库");
        DEFAULTS.put("demo.icon.warning", "警告");
        DEFAULTS.put("demo.input-number.echo", "当前值：{0}");
        DEFAULTS.put("demo.input-number.echo-init", "当前值：10.0");
        DEFAULTS.put("demo.input-number.hint", "min=0 max=100 step=1 · 精度 1 位小数 · 禁用");
        DEFAULTS.put("demo.input-number.section", "数字输入（步进 / 精度 / 禁用）");
        DEFAULTS.put("demo.input-number.tip", "步进或输入提交后 addValueListener 实时回显");
        DEFAULTS.put("demo.input.compound-section", "复合输入框（setPrefixComponent / setSuffixComponent 框内嵌组件）");
        DEFAULTS.put("demo.input.default", "默认输入框");
        DEFAULTS.put("demo.input.disabled", "禁用状态");
        DEFAULTS.put("demo.input.echo", "内容：{0}");
        DEFAULTS.put("demo.input.large", "大号输入框");
        DEFAULTS.put("demo.input.limit", "最多 8 字符");
        DEFAULTS.put("demo.input.limit-hint", "超出 8 字符被拦截");
        DEFAULTS.put("demo.input.limit-section", "长度限制与后缀图标（setMaxLength / setSuffixIcon）");
        DEFAULTS.put("demo.input.live", "输入点什么…");
        DEFAULTS.put("demo.input.param", "工艺参数设定值");
        DEFAULTS.put("demo.input.password", "请输入密码");
        DEFAULTS.put("demo.input.placeholder", "请输入内容");
        DEFAULTS.put("demo.input.prefix-hint", "前缀 http://");
        DEFAULTS.put("demo.input.read", "读取内容");
        DEFAULTS.put("demo.input.read-tip", "输入文本后点「读取内容」回显（AstInput 未暴露文档监听）");
        DEFAULTS.put("demo.input.search", "搜索关键词");
        DEFAULTS.put("demo.input.section", "尺寸档位 / 密码 / 前缀图标");
        DEFAULTS.put("demo.input.small", "小号输入框");
        DEFAULTS.put("demo.input.suffix-hint", "后缀 SETTING 图标");
        DEFAULTS.put("demo.input.suggest", "输入工单号，如 WO-2609-018");
        DEFAULTS.put("demo.input.suggest-hint", "聚焦即弹候选 · ↑↓ 选择 Enter 回写");
        DEFAULTS.put("demo.input.suggest-section", "输入建议（setSuggestions 候选集 · 聚焦/输入触发候选浮层）");
        DEFAULTS.put("demo.input.tier-a", "档位输入甲");
        DEFAULTS.put("demo.input.tier-b", "档位输入乙");
        DEFAULTS.put("demo.input.unit-hint", "后缀 单位");
        DEFAULTS.put("demo.input.unit-suffix", " 件");
        DEFAULTS.put("demo.input.addon-section", "前置/后置内容（setPrepend / setAppend 灰色拼接块）");
        DEFAULTS.put("demo.input.addon-hint", "前置 https:// · 后置 .com");
        DEFAULTS.put("demo.keywords.alarm-panel", "alarm panel 报警面板 报警 确认 呼吸 车间");
        DEFAULTS.put("demo.keywords.anchor", "anchor 锚点 目录 导航 滚动 联动 长页");
        DEFAULTS.put("demo.keywords.affix", "affix 吸顶 固定 滚动 sticky 列头 标题条");
        DEFAULTS.put("demo.keywords.alert", "alert 警告 提示条 警告提示 closable");
        DEFAULTS.put("demo.keywords.autocomplete", "autocomplete 自动补全 候选");
        DEFAULTS.put("demo.keywords.avatar", "avatar 头像 circle square");
        DEFAULTS.put("demo.keywords.avatar-group", "avatar group 头像组 成员 班组 叠加 团队 人员");
        DEFAULTS.put("demo.keywords.badge", "badge 徽标 角标 dot count");
        DEFAULTS.put("demo.keywords.bullet-chart", "bullet chart 子弹图 目标 实际 KPI 达成 区间带 对比 gauge");
        DEFAULTS.put("demo.keywords.barcode", "barcode 条码 code128 一维码 标签 铭牌 追溯");
        DEFAULTS.put("demo.keywords.bar", "bar chart 柱状图 分组 堆叠 stacked horizontal 双轴");
        DEFAULTS.put("demo.keywords.bomexplorer", "BOM explorer 物料清单 浏览器 树表 详情 联动 setDetailRenderer expandAll 半成品 原料 用量");
        DEFAULTS.put("demo.keywords.box-plot", "box plot 箱线图 五数 中位数 异常点 outlier");
        DEFAULTS.put("demo.keywords.breadcrumb", "breadcrumb 面包屑 路径");
        DEFAULTS.put("demo.keywords.button", "button 按钮 click primary success warning danger plain round circle loading");
        DEFAULTS.put("demo.keywords.calendar", "calendar 日历 面板 month");
        DEFAULTS.put("demo.keywords.calendar-heatmap", "calendar heatmap 日历热力图 活跃 打卡 色标");
        DEFAULTS.put("demo.keywords.candlestick", "candlestick k线 蜡烛图 涨跌 dataZoom candle");
        DEFAULTS.put("demo.keywords.card", "card 卡片 shadow 阴影");
        DEFAULTS.put("demo.keywords.carousel", "carousel 走马灯 轮播 slide");
        DEFAULTS.put("demo.keywords.cascader", "cascader 级联选择 级联选择器 path");
        DEFAULTS.put("demo.keywords.checkbox", "checkbox 多选 复选框 button");
        DEFAULTS.put("demo.keywords.checklist-card", "checklist card 点检 设备点检 班前点检 TPM 正常 异常 点检卡");
        DEFAULTS.put("demo.keywords.circular-progress", "circular progress 环形进度 进度环 indeterminate");
        DEFAULTS.put("demo.keywords.close-button", "close button 关闭按钮");
        DEFAULTS.put("demo.keywords.collapse", "collapse 折叠面板 accordion 手风琴");
        DEFAULTS.put("demo.keywords.container", "container 布局容器 layout header aside main footer");
        DEFAULTS.put("demo.keywords.context-menu", "context menu 右键菜单 弹出菜单 危险项 分隔线");
        DEFAULTS.put("demo.keywords.control", "control chart 控制图 SPC 判异 I-MR Nelson UCL Cp Cpk 过程能力");
        DEFAULTS.put("demo.keywords.crudpage", "crud page 列表 增删改查 双模式 异步 loader 筛选 脏行 dirtybar");
        DEFAULTS.put("demo.keywords.date-picker", "date picker 日期选择 calendar range");
        DEFAULTS.put("demo.keywords.descriptions", "descriptions 描述列表 键值 工单详情 详情");
        DEFAULTS.put("demo.keywords.devicemonitor", "device monitor 设备监控 机台 状态 四态 实时 updateMetric 车间 监控墙");
        DEFAULTS.put("demo.keywords.dialog", "dialog 对话框 modal 模态");
        DEFAULTS.put("demo.keywords.divider", "divider 分割线 分隔");
        DEFAULTS.put("demo.keywords.drawer", "drawer 抽屉 滑出");
        DEFAULTS.put("demo.keywords.dropdown", "dropdown 下拉菜单");
        DEFAULTS.put("demo.keywords.dynamic-form", "dynamic form 动态表单 schema 检点 spec 校验");
        DEFAULTS.put("demo.keywords.empty", "empty 空状态 无数据");
        DEFAULTS.put("demo.keywords.float-button", "float button 悬浮按钮 回到顶部 快捷动作 浮动");
        DEFAULTS.put("demo.keywords.float-field", "float field 浮动标签输入");
        DEFAULTS.put("demo.keywords.form", "form 表单 校验 validate rule");
        DEFAULTS.put("demo.keywords.formdialog", "form dialog 弹窗表单 校验 提交 异步 回填 保窗");
        DEFAULTS.put("demo.keywords.formdrawer", "form drawer DrawerForm 抽屉表单 抽屉 滑出 编辑 校验 Esc setWidth setAsync");
        DEFAULTS.put("demo.keywords.iqc", "iqc 来料检验 抽检 检验项目 判定 让步接收 IqcItem passItem failItem submit suggestVerdict");

        DEFAULTS.put("demo.keywords.handover", "handover 交接班 班次 待办移交 确认 滚班 TodoItem HandoverEntry completeTodo confirm carried");

        DEFAULTS.put("demo.keywords.andon", "andon 安灯 呼叫 设备故障 质量异常 物料短缺 求助 响应 解决 升级 AndonCall respond resolve escalate statusFilter");

        DEFAULTS.put("demo.keywords.approval", "approval 审批 审批流 时间线 同意 驳回 退回 转交 报工审批 ApprovalRecord setStatus ActionListener");

        DEFAULTS.put("demo.keywords.desc-card", "desc card 描述卡 详情 键值 编辑 保存 ProDescriptions ItemSpec setEditing getValues SaveListener");

        DEFAULTS.put("demo.keywords.section-card", "section card 区块卡 折叠 页签 ProCard collapsible tabs loading setTabs setTabContent setCollapsible addExtra");

        DEFAULTS.put("demo.keywords.record-list", "record list 记录列表 行卡片 富行 勾选 全选 分页 RecordSpec setData setDataLoader ProList avatar tag actions");
        DEFAULTS.put("demo.keywords.formlist", "form list 动态字段组 联系方式 组 addGroup removeGroup getValues setValues GroupSpec 模板 序号");
        DEFAULTS.put("demo.keywords.funnel", "funnel chart 漏斗图 转化");
        DEFAULTS.put("demo.keywords.gantt", "gantt chart 甘特图 工序 排程 工单 进度 当前线");
        DEFAULTS.put("demo.keywords.gauge", "gauge chart 仪表盘 进度 阈值");
        DEFAULTS.put("demo.keywords.heatmap", "heatmap chart 热力图 色标 对数 log colorscale");
        DEFAULTS.put("demo.keywords.icon", "icon 图标 vector check search setting");
        DEFAULTS.put("demo.keywords.input", "input 输入框 text password search 搜索");
        DEFAULTS.put("demo.keywords.input-number", "input number 数字输入 计数器 step");
        DEFAULTS.put("demo.keywords.kpiboard", "kpi board 指标墙 看板 指标卡 delta 徽标 sparkline");
        DEFAULTS.put("demo.keywords.layout-system", "layout 布局 布局体系 row column grid form listpage split container");
        DEFAULTS.put("demo.keywords.line", "line chart 折线图 平滑 面积 smooth area 多系列 双轴 实时");
        DEFAULTS.put("demo.keywords.list-page", "list page 列表页 工单 筛选 分页 模板 bind");
        DEFAULTS.put("demo.keywords.loading", "loading 加载 加载中 遮罩 spinner wrap");
        DEFAULTS.put("demo.keywords.masterview", "master detail 主从 联动 详情 分栏 单选");
        DEFAULTS.put("demo.keywords.menu", "menu 菜单 导航 vertical unique-open");
        DEFAULTS.put("demo.keywords.message", "message 消息提示 toast 全局");
        DEFAULTS.put("demo.keywords.message-box", "message box 弹框 alert confirm");
        DEFAULTS.put("demo.keywords.notification", "notification 通知 角落");
        DEFAULTS.put("demo.keywords.page-header", "pageheader 页头 page header 返回 back");
        DEFAULTS.put("demo.keywords.pagination", "pagination 分页 页码");
        DEFAULTS.put("demo.keywords.pareto", "pareto chart 帕累托图 不良分类 主次 排列 80% 累积");
        DEFAULTS.put("demo.keywords.pie", "pie chart 饼图 环形 donut 引导线标签 label");
        DEFAULTS.put("demo.keywords.popconfirm", "popconfirm 确认 气泡 删除 危险");
        DEFAULTS.put("demo.keywords.popover", "popover 弹出卡片 点击");
        DEFAULTS.put("demo.keywords.progress", "progress 进度条 linear");
        DEFAULTS.put("demo.keywords.progress-overlay", "progress overlay 进度遮罩 全屏");
        DEFAULTS.put("demo.keywords.radar", "radar chart 雷达图 多维 极坐标");
        DEFAULTS.put("demo.keywords.radio", "radio 单选 group");
        DEFAULTS.put("demo.keywords.qrcode", "qrcode 二维码 QR code128 对码 扫码 标签 追溯 RS 纠错");
        DEFAULTS.put("demo.keywords.rate", "rate 评分 star 星级 half");
        DEFAULTS.put("demo.keywords.result", "result 结果页 成功 失败 反馈 收口 报工 提交");
        DEFAULTS.put("demo.keywords.rich-tooltip", "rich tooltip 富提示 富文本提示 标题描述");
        DEFAULTS.put("demo.keywords.sankey", "sankey chart 桑基图 能量流 流量");
        DEFAULTS.put("demo.keywords.scan-field", "scan field 扫码输入框 扫码枪 批码 报工 enter");
        DEFAULTS.put("demo.keywords.schedule-board", "schedule board 排产看板 排程 产线 班次 工单 时段");
        DEFAULTS.put("demo.keywords.search-input", "search input 搜索框 搜索 回车 按钮");
        DEFAULTS.put("demo.keywords.scatter", "scatter chart 散点图 气泡 bubble brush 框选 双轴");
        DEFAULTS.put("demo.keywords.segmented", "segmented 分段控制器 segment");
        DEFAULTS.put("demo.keywords.select", "select 选择器 下拉 multiple filterable");
        DEFAULTS.put("demo.keywords.shellpage", "shell page 工作台 壳 顶栏 折叠 侧栏 面包屑 setNav showPage setUserArea setCollapsed NavItem");
        DEFAULTS.put("demo.keywords.skeleton", "skeleton 骨架屏 占位 加载 扫光 呼吸 placeholder TEXT TITLE AVATAR CARD IMAGE BUTTON TABLE LIST of Kind setRows setActive setAnimationStyle");   // 批八统一：双骨架合一，关键词并集
        DEFAULTS.put("demo.keywords.slider", "slider 滑块 滑杆 滑动输入条");
        DEFAULTS.put("demo.keywords.sparkline", "sparkline chart 迷你图 走势 趋势线 sparkbar");
        DEFAULTS.put("demo.keywords.spcpage", "spc analysis page 判异 规格限 模式切换 过程能力 Cp Cpk 工作台");
        DEFAULTS.put("demo.keywords.split-button", "split button 拆分按钮");
        DEFAULTS.put("demo.keywords.statistic", "statistic 统计 数值 指标 delta");
        DEFAULTS.put("demo.keywords.steps", "steps 步骤条 流程");
        DEFAULTS.put("demo.keywords.styled-label", "styled label 富文本 标签 文字");
        DEFAULTS.put("demo.keywords.switch", "switch 开关 toggle draggable");
        DEFAULTS.put("demo.keywords.table", "table 表格 data grid 列");
        DEFAULTS.put("demo.keywords.tabs", "tabs 标签页 选项卡 vertical");
        DEFAULTS.put("demo.keywords.tag", "tag 标签 closable plain");
        DEFAULTS.put("demo.keywords.tour", "tour 引导 新手引导 onboarding 遮罩 高亮 步骤");
        DEFAULTS.put("demo.keywords.toollife", "tool life 刀具寿命 换刀 寿命比 临期 到期 消耗件 立铣刀 钻头");
        DEFAULTS.put("demo.keywords.textarea", "textarea 多行输入 文本域");
        DEFAULTS.put("demo.keywords.time-picker", "time picker 时间选择 seconds");
        DEFAULTS.put("demo.keywords.timeline", "timeline 时间线 活动");
        DEFAULTS.put("demo.keywords.tooltip", "tooltip 文字提示 hover");
        DEFAULTS.put("demo.keywords.traceability", "traceability 批次追溯 谱系 上溯 来料 工序 时间线 setTrace getSelected 批号");
        DEFAULTS.put("demo.keywords.transfer", "transfer 穿梭框 穿梭 双栏");
        DEFAULTS.put("demo.keywords.tree", "tree 树形节点 树形控件 hierarchy");
        DEFAULTS.put("demo.keywords.tree-select", "tree-select 树形选择 下拉树 部门树 分类树 区域树 filterable");
        DEFAULTS.put("demo.keywords.treemap", "treemap chart 矩形树图 下钻 squarify");
        DEFAULTS.put("demo.keywords.tri-state", "tri state 三态 复选 indeterminate");
        DEFAULTS.put("demo.keywords.upload", "upload 附件上传 上传队列 进度 拖拽 重试");
        DEFAULTS.put("demo.keywords.wafer", "wafer map 晶圆图 die 比对 良品 不良 半导体 缺陷");
        DEFAULTS.put("demo.keywords.waterfall", "waterfall chart 瀑布图 增量 合计 total");
        DEFAULTS.put("demo.keywords.watermark", "watermark 水印 防泄密 溯源 截图 版权 打印");
        DEFAULTS.put("demo.keywords.wizard", "wizard 向导 步骤 点检 流程 校验");
        DEFAULTS.put("demo.keywords.woreport", "work order report 工单 报工 报工台 连班 工位 班组 合格 不良 报废 setWorkOrder addReport 今日报工 汇总");
        DEFAULTS.put("demo.kpiboard.section", "指标墙（4 列×3 卡 MES 看板 · 数值 400ms 滚动 · sparkline · delta 徽标 · setKpis 整组刷新）");
        DEFAULTS.put("demo.kpiboard.hint-scroll", "数值卡复用 Statistic 既有 400ms 滚动（0→目标起步）；「刷新数据」经 setKpis 整组替换，数值随机扰动后重放动画");
        DEFAULTS.put("demo.kpiboard.hint-badge", "delta 徽标 ▲/▼ 为 token 系 AA 派生色（ensureContrast 4.5:1：正=success 系、负=danger 系）；产量/出货/等级三卡可点击（toast）");
        DEFAULTS.put("demo.kpiboard.hint-live", "实时通道（V2-2）：开关开 = setLiveSource 800ms 周期对 8 张数值卡 ±1% 扰动（走 Statistic 400ms 滚动）；关 = setLiveSource(null, 0) 停表；页面重建随组件 removeNotify 自熄");
        DEFAULTS.put("demo.kpiboard.refresh", "刷新数据");
        DEFAULTS.put("demo.kpiboard.live", "实时更新");
        DEFAULTS.put("demo.kpiboard.click-toast", "点击卡片：{0}");
        DEFAULTS.put("demo.kpiboard.unit-pcs", "件");
        DEFAULTS.put("demo.kpiboard.unit-percent", "%");
        DEFAULTS.put("demo.kpiboard.unit-kwh", "kWh/件");
        DEFAULTS.put("demo.kpiboard.unit-min", "分钟");
        DEFAULTS.put("demo.kpiboard.unit-sec", "秒/件");
        DEFAULTS.put("demo.kpiboard.unit-order", "单");
        DEFAULTS.put("demo.kpiboard.kpi-output", "今日产量");
        DEFAULTS.put("demo.kpiboard.kpi-yield", "一次良率");
        DEFAULTS.put("demo.kpiboard.kpi-oee", "设备稼动率");
        DEFAULTS.put("demo.kpiboard.kpi-energy", "单位能耗");
        DEFAULTS.put("demo.kpiboard.kpi-wip", "在制工单");
        DEFAULTS.put("demo.kpiboard.kpi-takt", "日节拍");
        DEFAULTS.put("demo.kpiboard.kpi-fpy", "直通率");
        DEFAULTS.put("demo.kpiboard.kpi-downtime", "停机时长");
        DEFAULTS.put("demo.kpiboard.kpi-shipment", "今日出货");
        DEFAULTS.put("demo.kpiboard.kpi-attendance", "人员出勤");
        DEFAULTS.put("demo.kpiboard.kpi-defect", "不良率");
        DEFAULTS.put("demo.kpiboard.kpi-grade", "能源效率等级");
        DEFAULTS.put("demo.layout.amount-range", "金额区间");
        DEFAULTS.put("demo.layout.aside-180", "Aside 180px（默认 220）");
        DEFAULTS.put("demo.layout.batch-export", "批量导出");
        DEFAULTS.put("demo.layout.bottom-pane", "下栏（工序明细）· 剩余 30%");
        DEFAULTS.put("demo.layout.btn-a", "按钮 A");
        DEFAULTS.put("demo.layout.btn-b", "按钮 B");
        DEFAULTS.put("demo.layout.cell", "格 {0}");
        DEFAULTS.put("demo.layout.col-amount", "金额（元）");
        DEFAULTS.put("demo.layout.col-customer", "客户");
        DEFAULTS.put("demo.layout.col-order", "订单号");
        DEFAULTS.put("demo.layout.f-city", "城市");
        DEFAULTS.put("demo.layout.f-name", "姓名");
        DEFAULTS.put("demo.layout.f-name-ph", "请输入姓名");
        DEFAULTS.put("demo.layout.f-phone", "手机号");
        DEFAULTS.put("demo.layout.f-phone-ph", "请输入手机号");
        DEFAULTS.put("demo.layout.fill-cell", "AstRow.FILL → 撑满剩余宽");
        DEFAULTS.put("demo.layout.fill-input", "AstColumn.FILL_WIDTH → 撑满列宽");
        DEFAULTS.put("demo.layout.footer-40", "Footer 40px（默认 48）");
        DEFAULTS.put("demo.layout.form-echo-init", "点击「提交」触发整表校验");
        DEFAULTS.put("demo.layout.gt3000", "3000 以上");
        DEFAULTS.put("demo.layout.h-gap", "← 隔 AstSpace.h(XL)");
        DEFAULTS.put("demo.layout.header-48", "Header 48px（默认 64）");
        DEFAULTS.put("demo.layout.hglue", "hglue 弹簧(FILL) 推右 → 右");
        DEFAULTS.put("demo.layout.kw-order", "订单号 / 客户");
        DEFAULTS.put("demo.layout.left", "左");
        DEFAULTS.put("demo.layout.main-action", "主操作");
        DEFAULTS.put("demo.layout.new-order", "新增订单");
        DEFAULTS.put("demo.layout.normal-item", "普通项");
        DEFAULTS.put("demo.layout.org", "组织（主栏）");
        DEFAULTS.put("demo.layout.org-biz", "业务中台部");
        DEFAULTS.put("demo.layout.org-infra", "基础架构部");
        DEFAULTS.put("demo.layout.org-owner", "负责人：陈晨");
        DEFAULTS.put("demo.layout.org-platform", "平台研发部");
        DEFAULTS.put("demo.layout.org-qa", "质量保障部");
        DEFAULTS.put("demo.layout.org-summary", "成员 32 人 · 本季度交付 6 个项目");
        DEFAULTS.put("demo.layout.panel-bordered", "AstPanel(true) 面板 + setPadding(MD)");
        DEFAULTS.put("demo.layout.panel-transparent", "AstPanel() 透明分组：背景由父级决定");
        DEFAULTS.put("demo.layout.pref-input", "preferred 宽（columns=18）");
        DEFAULTS.put("demo.layout.resize-hint", "分隔线可拖拽；窗口变高时增量按权重 70/30 分配");
        DEFAULTS.put("demo.layout.row-tag", "AstRow 默认 SM(8) 行距");
        DEFAULTS.put("demo.layout.s1-desc", "行+竖列+留白弹簧+面板双模式混排；FILL 撑满剩余宽，间距全部经 Space 档位");
        DEFAULTS.put("demo.layout.s1-title", "① 布局原语 · AstRow / AstColumn / AstSpace / AstPanel");
        DEFAULTS.put("demo.layout.s2-desc", "AstGrid(2) 两列筛选区（操作行 span 跨两列）；AstForm 双列 + setActions");
        DEFAULTS.put("demo.layout.s2-title", "② 结构层 · AstGrid 筛选区 + AstForm 双列表单");
        DEFAULTS.put("demo.layout.s3-desc", "筛选 + 工具行 + AstTable 3 列×25 行假数据 + 分页——bind 联动翻页真实可用");
        DEFAULTS.put("demo.layout.s3-title", "③ 模板层 · AstListPage 列表页实景");
        DEFAULTS.put("demo.layout.s4-desc", "AstSplit 1px 主题色分隔线可拖拽；AstContainer 页头/侧栏/页脚尺寸可配");
        DEFAULTS.put("demo.layout.s4-title", "④ 结构层 · AstSplit 主从分栏 + AstContainer 尺寸可配");
        DEFAULTS.put("demo.layout.selected-org", "已选组织：平台研发部");
        DEFAULTS.put("demo.layout.st-pay-pending", "待付款");
        DEFAULTS.put("demo.layout.st-shipped", "已发货");
        DEFAULTS.put("demo.layout.submit", "提交");
        DEFAULTS.put("demo.layout.top", "上");
        DEFAULTS.put("demo.layout.top-pane", "上栏（工单概览）· resizeWeight=0.7");
        DEFAULTS.put("demo.layout.v-gap", "↓ 隔 AstSpace.v(XL)");
        DEFAULTS.put("demo.layout.valign-bottom", "VAlign.BOTTOM：短项贴行底");
        DEFAULTS.put("demo.layout.valign-top", "VAlign.TOP：短项贴行顶");
        DEFAULTS.put("demo.layout.vglue", "vglue 竖向弹簧推底 → 下");
        DEFAULTS.put("demo.line.s1-head", "S1 缸盖线");
        DEFAULTS.put("demo.line.s2-cylinder", "S2 缸体线");
        DEFAULTS.put("demo.line.s3-crank", "S3 曲轴线");
        DEFAULTS.put("demo.listpage.batch-dispatch", "批量派工");
        DEFAULTS.put("demo.listpage.kw-placeholder", "工单号 / 产品");
        DEFAULTS.put("demo.listpage.new-wo", "新增工单");
        DEFAULTS.put("demo.listpage.section", "列表页模板（工单列表 · 筛选 + 工具行 + 表格 + 分页 bind 联动）");
        DEFAULTS.put("demo.loading.bg-hint", "自定义纱罩底色（setBgColor 含 alpha；null 回落模式默认色）");
        DEFAULTS.put("demo.loading.conv", "转化率 3.2%");
        DEFAULTS.put("demo.loading.fs-btn", "全屏提交（自动关闭）");
        DEFAULTS.put("demo.loading.fs-hint", "全屏期间鼠标/键盘被冻结（演示限时自动解锁）");
        DEFAULTS.put("demo.loading.fs-section", "全屏遮罩（Mode.FULLSCREEN：GlassPane 冻结输入，2.5 秒自动解除）");
        DEFAULTS.put("demo.loading.fs-text", "正在提交报工数据…（2.5 秒后自动解除）");
        DEFAULTS.put("demo.loading.orders", "订单量 1,024");
        DEFAULTS.put("demo.loading.panel", "数据面板");
        DEFAULTS.put("demo.loading.section", "局部加载遮罩（WRAP 模式，show / hide 切换）");
        DEFAULTS.put("demo.loading.start", "开始加载");
        DEFAULTS.put("demo.loading.stop", "停止加载");
        DEFAULTS.put("demo.loading.text", "拼命加载中…");
        DEFAULTS.put("demo.masterview.section", "主从视图（物料主数据 12 行 · 左表单选 → 右侧描述列表联动 · Split 可拖分栏 40/60）");
        DEFAULTS.put("demo.masterview.hint-select", "点击左侧任一行 → 右侧按行渲染物料详情；键盘上下键 / 程序选择同一联动（内层 ListSelectionModel 三路统一）");
        DEFAULTS.put("demo.masterview.hint-renderer", "renderer 收（行号, 行值快照）：切行即换装、同值重选不重复渲染；抛异常 / 返回 null 保持旧详情不炸");
        DEFAULTS.put("demo.masterview.hint-boundary", "master 数据 V1 内存全量（setMasterData 防御性拷贝，行宽须匹配列数）；loader 通道留批三");
        DEFAULTS.put("demo.masterview.hint-loader", "loader 模式（V2-3）：master 数据经 DataLoader 异步分页装载（80ms 模拟延迟、序号防串页、失败走 Notification 数据不动）；与内存模式互斥——后设者生效，回拨经 setMasterData 收回");
        DEFAULTS.put("demo.masterview.clear-sel", "清除选择");
        DEFAULTS.put("demo.masterview.clear-echo", "已清除选择（右侧回占位）");
        DEFAULTS.put("demo.masterview.to-loader", "切异步装载");
        DEFAULTS.put("demo.masterview.to-memory", "回内存模式");
        DEFAULTS.put("demo.masterview.loader-echo", "已切 loader 模式：80ms 模拟延迟异步分页（默认页大小 10 → 2 页）");
        DEFAULTS.put("demo.masterview.select-echo", "已选中：{0}（{1}）");
        DEFAULTS.put("demo.masterview.echo-init", "操作回显区");
        DEFAULTS.put("demo.masterview.detail-title", "物料详情（{0}）");
        DEFAULTS.put("demo.masterview.mat-7", "定位夹具");
        DEFAULTS.put("demo.masterview.mat-8", "伺服电机 750W");
        DEFAULTS.put("demo.masterview.mat-9", "过滤芯 5μm");
        DEFAULTS.put("demo.masterview.mat-10", "冷却液 EMU-10");
        DEFAULTS.put("demo.masterview.mat-11", "O 型圈 NBR70");
        DEFAULTS.put("demo.masterview.mat-12", "编码器线缆 2m");
        DEFAULTS.put("demo.masterview.remark-a", "重点物料，库位 A-12，双人复核发料");
        DEFAULTS.put("demo.masterview.remark-b", "定期盘点物料，安全库存 200，低于补货点自动生成请购");
        DEFAULTS.put("demo.masterview.remark-c", "易损件，按班次消耗统计，月度齐套率纳入供应商考核");
        DEFAULTS.put("demo.matrix.dark-col", "深色（快照）");
        DEFAULTS.put("demo.matrix.interaction-title", "交互演示");
        DEFAULTS.put("demo.matrix.light-col", "当前主题（实时）");
        DEFAULTS.put("demo.matrix.size-desc", "点右侧档位实时切换本行控件尺寸（setSize(SizeTier)，高度 40/32/28）");
        DEFAULTS.put("demo.matrix.size-title", "尺寸档位（LARGE / DEFAULT / SMALL）");
        DEFAULTS.put("demo.matrix.theme-desc", "左：当前主题实时组件 · 右：element-dark 快照（构建时离屏捕获，缓存复用）");
        DEFAULTS.put("demo.matrix.theme-title", "明暗主题对照");
        DEFAULTS.put("demo.matrix.tier-label", "档位：");
        DEFAULTS.put("demo.menu.h-messages", "消息");
        DEFAULTS.put("demo.menu.h-processing", "处理中心");
        DEFAULTS.put("demo.menu.h-section", "水平菜单（子菜单弹层）");
        DEFAULTS.put("demo.menu.h-workbench", "我的工作台");
        DEFAULTS.put("demo.menu.overview", "全部组件概览");
        DEFAULTS.put("demo.menu.read", "已读");
        DEFAULTS.put("demo.menu.unread", "未读");
        DEFAULTS.put("demo.menu.v-basic", "基础");
        DEFAULTS.put("demo.menu.v-components", "组件");
        DEFAULTS.put("demo.menu.v-feedback", "反馈");
        DEFAULTS.put("demo.menu.v-home", "首页");
        DEFAULTS.put("demo.menu.v-input", "输入");
        DEFAULTS.put("demo.menu.v-section", "竖向菜单（子菜单内联手风琴，本页左侧导航的同族）");
        DEFAULTS.put("demo.menu.v-settings", "设置");
        DEFAULTS.put("demo.message.duration-section", "自定义停留时长（show 四参重载：6 秒后消失）");
        DEFAULTS.put("demo.message.failed", "操作失败");
        DEFAULTS.put("demo.message.info", "这是一条信息提示");
        DEFAULTS.put("demo.message.offline", "离线暂存已启用，网络恢复后自动回传（6 秒后消失）");
        DEFAULTS.put("demo.message.one-second-success", "1 秒 Success");
        DEFAULTS.put("demo.message.params-sent", "参数已下发（1 秒后消失）");
        DEFAULTS.put("demo.message.risk", "请注意操作风险");
        DEFAULTS.put("demo.message.saved", "保存成功");
        DEFAULTS.put("demo.message.section", "全局消息提示（点击触发，右上角浮现自动消失）");
        DEFAULTS.put("demo.message.six-second-warning", "6 秒 Warning");
        DEFAULTS.put("demo.messagebox.alert-text", "这是一条 Alert 提示");
        DEFAULTS.put("demo.messagebox.confirm-text", "确认删除该条记录？");
        DEFAULTS.put("demo.messagebox.deleted", "已删除");
        DEFAULTS.put("demo.messagebox.icons-section", "四类型图标");
        DEFAULTS.put("demo.messagebox.section", "弹框（alert / confirm，点击触发）");
        DEFAULTS.put("demo.notification.bl", "左下 BOTTOM_LEFT");
        DEFAULTS.put("demo.notification.bl-desc", "BOTTOM_LEFT 角弹出");
        DEFAULTS.put("demo.notification.br", "右下 BOTTOM_RIGHT");
        DEFAULTS.put("demo.notification.br-desc", "BOTTOM_RIGHT 角弹出");
        DEFAULTS.put("demo.notification.build-fail", "构建失败");
        DEFAULTS.put("demo.notification.build-fail-desc", "请查看 CI 日志");
        DEFAULTS.put("demo.notification.build-ok", "构建成功");
        DEFAULTS.put("demo.notification.build-ok-desc", "module-swing 2.0 已发布");
        DEFAULTS.put("demo.notification.disk", "磁盘空间");
        DEFAULTS.put("demo.notification.disk-desc", "剩余空间不足 10%");
        DEFAULTS.put("demo.notification.feeder", "料站低位");
        DEFAULTS.put("demo.notification.lot-done", "批次完工");
        DEFAULTS.put("demo.notification.pop-error", "弹出 Error 通知");
        DEFAULTS.put("demo.notification.pop-success", "弹出 Success 通知");
        DEFAULTS.put("demo.notification.pos-section", "四角弹出位置（Position.TOP_LEFT / BOTTOM_LEFT / BOTTOM_RIGHT）");
        DEFAULTS.put("demo.notification.preview-info", "信息");
        DEFAULTS.put("demo.notification.preview-text", "静态预览卡（不弹出）");
        DEFAULTS.put("demo.notification.preview-warn", "警告");
        DEFAULTS.put("demo.notification.section", "通知（点击触发 + 静态预览卡）");
        DEFAULTS.put("demo.notification.sync", "同步开始");
        DEFAULTS.put("demo.notification.tl", "左上 TOP_LEFT");
        DEFAULTS.put("demo.notification.tl-desc", "TOP_LEFT 角弹出");
        DEFAULTS.put("demo.overview.desc", "共 {0} 个组件 · 点击组件名查看示例 · 顶部搜索框可实时过滤左侧菜单");
        DEFAULTS.put("demo.overview.title", "全部组件概览");
        DEFAULTS.put("demo.pageheader.content", "组件详情");
        DEFAULTS.put("demo.pageheader.echo-back", "已点击「返回」");
        DEFAULTS.put("demo.pageheader.echo-init", "点击返回或刷新：—");
        DEFAULTS.put("demo.pageheader.echo-refresh", "已点击 extra「刷新」");
        DEFAULTS.put("demo.pageheader.extra-refresh", "刷新");
        DEFAULTS.put("demo.pageheader.section", "页头（返回区回调 + 内容标题 + extra 右侧操作槽）");
        DEFAULTS.put("demo.pageheader.title-explicit", "返回列表");
        DEFAULTS.put("demo.pageheader.title-section", "显式标题（setTitle 后不再随语言切换）");
        DEFAULTS.put("demo.pagination.echo", "当前页：{0}");
        DEFAULTS.put("demo.pagination.echo-init", "当前页：3");
        DEFAULTS.put("demo.pagination.section", "分页（默认 / 小号，页码变化回显）");
        DEFAULTS.put("demo.person.chen", "陈晨");
        DEFAULTS.put("demo.person.li", "李强");
        DEFAULTS.put("demo.person.lin", "林芳");
        DEFAULTS.put("demo.person.wang", "王磊");
        DEFAULTS.put("demo.person.zhao", "赵敏");
        DEFAULTS.put("demo.popconfirm.delete-msg", "确认删除工单 WO-2609-021？此操作不可撤销。");
        DEFAULTS.put("demo.popconfirm.delete-trigger", "删除工单");
        DEFAULTS.put("demo.popconfirm.icon-hint", "图标变体（setIconType 警告 / 危险）");
        DEFAULTS.put("demo.popconfirm.msg-cancelled", "已取消：{0}");
        DEFAULTS.put("demo.popconfirm.msg-confirmed", "已确认：{0}");
        DEFAULTS.put("demo.popconfirm.report-msg", "确认提交本班次报工？");
        DEFAULTS.put("demo.popconfirm.report-trigger", "提交报工");
        DEFAULTS.put("demo.popconfirm.section", "危险操作确认（wrap 既有删除钮 · DANGER 确认钮）");
        DEFAULTS.put("demo.popconfirm.section2", "默认形态（自建触发钮 · PRIMARY 确认钮）");
        DEFAULTS.put("demo.popover.body", "这里是 Popover 正文。");
        DEFAULTS.put("demo.popover.close", "点击外部区域关闭。");
        DEFAULTS.put("demo.popover.dir-section", "悬停触发 + 弹出方位（setTrigger(HOVER) / Direction 构造）");
        DEFAULTS.put("demo.popover.hover-body", "悬停弹出，移出自动收起。");
        DEFAULTS.put("demo.popover.hover-title", "悬停卡片");
        DEFAULTS.put("demo.popover.hover-trigger", "悬停我（HOVER·ABOVE）");
        DEFAULTS.put("demo.popover.left-body", "气泡出现在触发器左侧。");
        DEFAULTS.put("demo.popover.left-title", "左侧弹出");
        DEFAULTS.put("demo.popover.left-trigger", "左侧 LEFT");
        DEFAULTS.put("demo.popover.right-body", "气泡出现在触发器右侧。");
        DEFAULTS.put("demo.popover.right-title", "右侧弹出");
        DEFAULTS.put("demo.popover.right-trigger", "右侧 RIGHT");
        DEFAULTS.put("demo.popover.section", "弹出卡片（点击触发器展开）");
        DEFAULTS.put("demo.popover.title", "提示");
        DEFAULTS.put("demo.popover.trigger", "点我展开 Popover");
        DEFAULTS.put("demo.product.brake-caliper", "制动卡钳");
        DEFAULTS.put("demo.product.crankshaft", "曲轴");
        DEFAULTS.put("demo.product.gearbox-housing", "变速箱壳体");
        DEFAULTS.put("demo.product.hub-cover", "轮毂端盖");
        DEFAULTS.put("demo.product.knuckle", "转向节");
        DEFAULTS.put("demo.progress-overlay.click", "点击「安装遮罩」观察冻结效果");
        DEFAULTS.put("demo.progress-overlay.install", "安装遮罩");
        DEFAULTS.put("demo.progress-overlay.mounted-hint", "组件需已挂到窗口层级（JLayeredPane 祖先）");
        DEFAULTS.put("demo.progress-overlay.running", "导出任务运行中…");
        DEFAULTS.put("demo.progress-overlay.section", "进度遮罩（install / remove，2.5s 自动移除）");
        DEFAULTS.put("demo.progress.color-hint", "默认派生 / SUCCESS(100) / WARNING(80) / EXCEPTION(45) / setColor 自定义紫(60) / setColorStops 渐变(88)");
        DEFAULTS.put("demo.progress.color-section", "颜色变体（语义状态 / 自定义色 / 渐变）");
        DEFAULTS.put("demo.progress.done", "导入完成：1,024 行已写入");
        DEFAULTS.put("demo.progress.dyn-section", "setValue 动态推进（按钮 + 定时器模拟导入进度）");
        DEFAULTS.put("demo.progress.dyn-tip", "点按钮启动：Timer 每 100ms 随机步进 setValue，到 100% 停表");
        DEFAULTS.put("demo.progress.hint", "70% / 30%（禁用）");
        DEFAULTS.put("demo.progress.idle", "待启动");
        DEFAULTS.put("demo.progress.importing", "导入中… {0}%");
        DEFAULTS.put("demo.progress.importing0", "导入中… 0%");
        DEFAULTS.put("demo.progress.section", "线性进度条（带文本 / 禁用）");
        DEFAULTS.put("demo.progress.start", "模拟导入批次数据");
        DEFAULTS.put("demo.radio.btn-section", "按钮样式单选组");
        DEFAULTS.put("demo.radio.section", "单选组（Group 互斥）");
        DEFAULTS.put("demo.radio.tier-a", "档位甲");
        DEFAULTS.put("demo.radio.tier-b", "档位乙");
        DEFAULTS.put("demo.rate.echo", "当前评分：{0}");
        DEFAULTS.put("demo.rate.echo-init", "当前评分：0.0");
        DEFAULTS.put("demo.rate.large", "大号");
        DEFAULTS.put("demo.rate.readonly", "只读");
        DEFAULTS.put("demo.rate.section", "评分（整数 / 半星 / 只读 / 大号）");
        DEFAULTS.put("demo.rate.tip", "点选星级，addValueListener 实时回显（半星粒度）");
        DEFAULTS.put("demo.region.east", "华东");
        DEFAULTS.put("demo.region.guangzhou", "广州");
        DEFAULTS.put("demo.region.hangzhou", "杭州");
        DEFAULTS.put("demo.region.pudong", "浦东新区");
        DEFAULTS.put("demo.region.shanghai", "上海");
        DEFAULTS.put("demo.region.south", "华南");
        DEFAULTS.put("demo.region.tianhe", "天河区");
        DEFAULTS.put("demo.region.xuhui", "徐汇区");
        DEFAULTS.put("demo.qrcode.hint", "纯手写 QR Model 2 编码（字节模式 UTF-8 + Reed-Solomon 纠错 L/M/Q/H 四档 + 8 掩码罚分择优，零第三方依赖）；暗模块 textPrimary、亮模块透明；版本 1..10 自选，超容量 IllegalArgumentException");
        DEFAULTS.put("demo.qrcode.section", "二维码（QR Model 2 · 纠错四档 · 版本 1-10 自选 · 与一维条码/扫码框构成码制三件套）");
        DEFAULTS.put("demo.result.back", "返回列表");
        DEFAULTS.put("demo.result.custom-icon-hint", "自定义图标与色（setIcon(STAR_FILLED, 橙)）");
        DEFAULTS.put("demo.result.hint", "大状态图标（AstIcon 圆环字形复用）+ 标题 + 副标题 + 操作钮区（居中横排）；四型固定映射 SUCCESS/WARNING/ERROR/INFO（自定义图标走 setIcon）；Element/AntD 对齐的流程收口反馈页");
        DEFAULTS.put("demo.result.print", "打印工单");
        DEFAULTS.put("demo.result.retry", "重试");
        DEFAULTS.put("demo.result.section", "结果页（成功 / 失败 · 报工完成与提交失败的标准收口——大图标 + 标题 + 操作钮）");
        DEFAULTS.put("demo.richtip.cmd", "命令面板");
        DEFAULTS.put("demo.richtip.cmd-desc", "Ctrl + Shift + P 打开，输入命令名快速执行");
        DEFAULTS.put("demo.richtip.save-desc", "Ctrl + S 保存当前文档到本地");
        DEFAULTS.put("demo.richtip.save-title", "保存文档");
        DEFAULTS.put("demo.richtip.section", "富文本提示（标题 + 描述，AstRichTooltipManager 注册）");
        DEFAULTS.put("demo.scanfield.col-barcode", "批次条码");
        DEFAULTS.put("demo.scanfield.col-time", "扫码时间");
        DEFAULTS.put("demo.scanfield.col-verdict", "判定");
        DEFAULTS.put("demo.scanfield.dedup-hint", "同码 500ms 窗口内重复扫入会被去重（仍清空重聚焦）；空码回车触发 danger 脉冲");
        DEFAULTS.put("demo.scanfield.pending", "待检");
        DEFAULTS.put("demo.scanfield.placeholder", "扫描批次条码（如 LOT-2609-118|OK）");
        DEFAULTS.put("demo.scanfield.section", "扫码输入框（扫码枪语义：字符流 + Enter 提交 · 空码脉冲 · 同码去重）");
        DEFAULTS.put("demo.scheduleboard.hint", "产线 × 时段槽位网格：槽内工单卡（状态 tag + 单号 + 产品 + 数量进度）；点击选中（primary 描边）；流转走 API——start/complete/delay/resume（非法迁移拒绝不回调）；执行中 updateProgress 增量汇报（越界 IllegalArgumentException）");
        DEFAULTS.put("demo.scheduleboard.section", "排产看板（产线 × 时段 · 工单卡状态流转 · 点击选中 · 行负载汇总——与安灯看板同族，安灯看异常、排产看计划）");
        // 搜索框页（AstSearchInput；demo.search.button 为库组件 AstSearchInput 默认按钮文案）
        DEFAULTS.put("demo.search.button", "搜索");
        DEFAULTS.put("demo.search.placeholder", "搜索关键词");
        DEFAULTS.put("demo.search.section", "搜索框（搜索图标 + 输入 + 回车/按钮触发回调）");
        DEFAULTS.put("demo.search.hint", "回车或点右侧「搜索」按钮触发 addSearchListener 回调");
        DEFAULTS.put("demo.search.no-button-section", "无按钮模式（setShowButton(false) 仅回车触发）");
        DEFAULTS.put("demo.search.echo", "搜索：{0}");
        DEFAULTS.put("demo.search.echo-init", "搜索：—");
        DEFAULTS.put("demo.season.autumn", "秋");
        DEFAULTS.put("demo.season.spring", "春");
        DEFAULTS.put("demo.season.summer", "夏");
        DEFAULTS.put("demo.season.winter", "冬");
        DEFAULTS.put("demo.section.code-btn", "示例代码");
        DEFAULTS.put("demo.section.code-hint", "本页 API 用法片段（试点组件 + 图表全量，防漂移经 SampleCodeCheck 编译级校验）：");
        DEFAULTS.put("demo.section.path", "{0} · 分类：{1} · 关键词：{2}");
        DEFAULTS.put("demo.segmented.board", "看板");
        DEFAULTS.put("demo.segmented.calendar", "日历");
        DEFAULTS.put("demo.segmented.echo", "选中：index {0}");
        DEFAULTS.put("demo.segmented.echo-init", "选中：日（index 0）");
        DEFAULTS.put("demo.segmented.find", "查找");
        DEFAULTS.put("demo.segmented.hint", "图标段 / 禁用");
        DEFAULTS.put("demo.segmented.list", "列表");
        DEFAULTS.put("demo.segmented.new", "新建");
        DEFAULTS.put("demo.segmented.section", "分段控制器（文字 / 图标 / 禁用）— 顶部主题切换即它");
        DEFAULTS.put("demo.select.agv", "AGV 转运车 01");
        DEFAULTS.put("demo.select.cmm", "三坐标测量机");
        DEFAULTS.put("demo.select.echo", "选中：{0}");
        DEFAULTS.put("demo.select.group-hint", "下拉按工段分组 · 维保中为禁用项");
        DEFAULTS.put("demo.select.group-inspection", "检测工段");
        DEFAULTS.put("demo.select.group-logistics", "物流工段");
        DEFAULTS.put("demo.select.group-machining", "机加工段");
        DEFAULTS.put("demo.select.group-section", "选项分组（Option 第 3 参 group · 下拉分组标题）");
        DEFAULTS.put("demo.select.lathe", "数控车床 CK-6140");
        DEFAULTS.put("demo.select.mc", "加工中心 MC-500");
        DEFAULTS.put("demo.select.multi-section", "多选 + 可过滤 + 禁用项");
        DEFAULTS.put("demo.select.open-hint", "← 点击展开下拉");
        DEFAULTS.put("demo.select.opt-disable-hint", "Groovy 构造期禁用 · Scala 运行时禁用（setOptionDisabled）");
        DEFAULTS.put("demo.select.read", "读取选中");
        DEFAULTS.put("demo.select.read-tip", "选择后点「读取选中」回显（AstSelect 未暴露选择监听）");
        DEFAULTS.put("demo.select.single-section", "单选（默认选中）");
        DEFAULTS.put("demo.select.vision", "影像仪（维保中）");
        // 骨架屏页（AstSkeleton；演示页文案）
        DEFAULTS.put("demo.skeleton.anim-off", "关闭扫光");
        DEFAULTS.put("demo.skeleton.anim-on", "开启扫光");
        DEFAULTS.put("demo.skeleton.loaded-1", "主轴温度 82°C · 正常");
        DEFAULTS.put("demo.skeleton.loaded-2", "冷却液流量 12 L/min");
        DEFAULTS.put("demo.skeleton.section", "八型各一（文本 / 标题 / 头像 / 卡片 / 图片 / 按钮 / 表格 / 列表）");   // 批八统一：六型并四形态合一
        DEFAULTS.put("demo.skeleton.start", "模拟加载");
        DEFAULTS.put("demo.skeleton.stop", "加载完成");
        DEFAULTS.put("demo.skeleton.switch-section", "加载切换（段落 5 行 · setActive 骨架↔内容 200ms 交叉过渡 · 扫光开关）");
        DEFAULTS.put("demo.skeleton.title", "设备状态");
        DEFAULTS.put("demo.slider.echo", "送丝速度：{0}");
        DEFAULTS.put("demo.slider.echo-init", "送丝速度：40");
        DEFAULTS.put("demo.slider.section", "滑块（正常 / 禁用）");
        DEFAULTS.put("demo.slider.tip", "拖动滑块，addChangeListener 实时回显（高频回调轻量刷新）");
        // 工作台壳演示节（AstShellPage；批七收尾 2026-10-05。产品名「SW Element MES」/工单号为中性数据不翻译）
        DEFAULTS.put("demo.shell.section", "工作台壳（顶栏产品名 + userArea · 可折叠侧栏 · 面包屑随页刷新 · setNav 三组树）");
        DEFAULTS.put("demo.shell.hint-nav", "侧栏菜单 = setNav 三组六叶（仪表盘 › 概览/设备、生产 › 工单列表/报工、质量 › SPC）；点击叶子换页——内容栈换卡、菜单选中联动（含自动展开父组）");
        DEFAULTS.put("demo.shell.hint-collapse", "折叠钮（或「折叠/展开侧栏」按钮）切换双态侧栏：宽版 200px 竖向菜单 ↔ 折叠 32px 图标列（图标列点组节点回展宽版）");
        DEFAULTS.put("demo.shell.hint-userarea", "顶栏右区 setUserArea 自备：AstAvatar 头像 + 退出按钮示意；产品名经 setTitle（面包屑根同步刷新）");
        DEFAULTS.put("demo.shell.hint-echo", "onPageChanged 仅页 id 实际变化时触发（同 id 重复 showPage 不触发）；每页页头自带面包屑（根 = 产品名 + 菜单树路径逐级），随换页整表刷新");
        DEFAULTS.put("demo.shell.collapse", "折叠/展开侧栏");
        DEFAULTS.put("demo.shell.logout", "退出");
        DEFAULTS.put("demo.shell.page-echo", "当前页：{0}");
        DEFAULTS.put("demo.shell.nav-dashboard", "仪表盘");
        DEFAULTS.put("demo.shell.nav-overview", "概览");
        DEFAULTS.put("demo.shell.nav-devices", "设备");
        DEFAULTS.put("demo.shell.nav-production", "生产");
        DEFAULTS.put("demo.shell.nav-orders", "工单列表");
        DEFAULTS.put("demo.shell.nav-report", "报工");
        DEFAULTS.put("demo.shell.nav-quality", "质量");
        DEFAULTS.put("demo.shell.nav-spc", "SPC");
        DEFAULTS.put("demo.shell.page-overview", "概览页内容（示意）：三线 OEE 92.4% · 今日产量 1,286 件 · 直通率 96.1%");
        DEFAULTS.put("demo.shell.page-devices", "设备页内容（示意）：CNC-01 运行中 · CNC-02 待机 · 热处理炉升温中");
        DEFAULTS.put("demo.shell.page-report", "报工页内容（示意）：甲班已报 3 笔 · 合格 214 / 不良 5");
        DEFAULTS.put("demo.shell.page-spc", "SPC 页内容（示意）：Cpk 1.42 · 连续 25 点无判异");
        DEFAULTS.put("demo.shell.order-col-no", "工单号");
        DEFAULTS.put("demo.shell.order-col-status", "状态");
        DEFAULTS.put("demo.shell.order-status-run", "加工中");
        DEFAULTS.put("demo.shell.order-status-wait", "待开工");
        DEFAULTS.put("demo.shell.order-status-done", "已完结");
        // 骨架屏演示节（AstSkeleton；批七收尾 2026-10-05）
        DEFAULTS.put("demo.record-list.section", "设备记录（五要素行：头像 / 标题+标签 / 描述 / 元信息 / 操作——7 条内存分页 + 勾选回显 + 刷新）");
        DEFAULTS.put("demo.record-list.hint", "双模式：setData 全量本地分页（本演示）/ setDataLoader 异步翻页（骨架占位 + 在途作废 + 错误通知）；批十一 V2：跨页选择（勾选翻页持久）+ 过滤通道（setFilterParams 直通 loader / setRecordFilter 内存谓词）；行渲染可经 setRowRenderer 全自定义");
        DEFAULTS.put("demo.record-list.detail", "详情");
        DEFAULTS.put("demo.record-list.refresh", "刷新");
        DEFAULTS.put("demo.record-list.checked", "勾选回显");
        DEFAULTS.put("demo.record-list.checked-echo", "已勾选 {0} 条");
        DEFAULTS.put("demo.record-list.extra-t3", "T3 工位");

        DEFAULTS.put("demo.record-list.cross-page", "跨页选择");   // 批十一 V2：跨页勾选开关（demo 按钮）

        DEFAULTS.put("demo.section-card.section", "区块卡（ProCard 对应：可折叠 / 页签 / 加载覆盖——壳 AstCard + 体 AstTabs + 覆盖 AstSkeleton）");

        DEFAULTS.put("demo.section-card.hint", "内容模式互斥后设生效：setContent 单内容 / setTabs 页签（setTabContent 逐页装配）；折叠瞬时收缩（展开动画 V2 申报）；加载骨架循环仅加载期间运行");

        DEFAULTS.put("demo.section-card.title-stats", "产能统计");

        DEFAULTS.put("demo.section-card.tab-live", "实时");

        DEFAULTS.put("demo.section-card.tab-history", "历史");

        DEFAULTS.put("demo.section-card.live-row-1", "今日 12,864 件 · 达成率 96.4%");

        DEFAULTS.put("demo.section-card.live-row-2", "OEE 87.2% · 停机 23min");

        DEFAULTS.put("demo.section-card.history-row", "近 7 日趋势：↑3.1%（示意）");

        DEFAULTS.put("demo.section-card.toggle-loading", "切换加载");

        DEFAULTS.put("demo.desc-card.section", "描述卡（ProDescriptions 对应：键值 schema + 浏览↔编辑切换——浏览态 AstDescriptions / 编辑态 AstDynamicForm 必填校验白得）");

        DEFAULTS.put("demo.desc-card.hint", "「编辑」以当前值建表单；「保存」校验通过落值回浏览（失败留编辑态，错误行自带呈现）；保存成功经 SaveListener 通知回显；编辑控件 V1 恒文本框");

        DEFAULTS.put("demo.desc-card.title", "设备档案");

        DEFAULTS.put("demo.desc-card.f-no", "设备编号");

        DEFAULTS.put("demo.desc-card.f-owner", "负责人");

        DEFAULTS.put("demo.desc-card.owner", "王工");

        DEFAULTS.put("demo.desc-card.f-loc", "安装位置");

        DEFAULTS.put("demo.desc-card.f-date", "投运日期");

        DEFAULTS.put("demo.desc-card.saved-title", "已保存");

        DEFAULTS.put("demo.desc-card.saved", "已提交 {0} 项，浏览态已刷新");

        DEFAULTS.put("demo.affix.hint", "setColumnHeader(affix) = Swing 列头机制原生吸顶；bind(JScrollPane) 挂纵向监听——滚离顶部底缘投影线出现、回顶消失；未 bind 为静态条");
        DEFAULTS.put("demo.affix.section", "吸顶条（长滚动页顶部固定 · 滚动态投影暗示——AntD Affix 对齐）");
        DEFAULTS.put("demo.affix.sect", "段落");
        DEFAULTS.put("demo.anchor.hint", "纵向锚点条：点击滚目标入视（scrollRectToVisible）+ bind(JScrollPane) 挂视口监听滚动联动高亮（视口顶越过哪枚目标哪枚亮 primary 加粗）；未 bind 时点击跳转 + 手动 setActive");
        DEFAULTS.put("demo.anchor.section", "锚点导航（长滚动页目录 · 点击跳转 + 滚动联动高亮——AntD Anchor 对齐）");
        DEFAULTS.put("demo.anchor.sect", "段落");
        DEFAULTS.put("demo.approval.section", "审批视图（新场景：状态徽标 + 记录时间线〔五动作节点色〕+ 意见/同意/驳回实操——驳回空意见被门禁拦截红字提示）");

        DEFAULTS.put("demo.approval.hint", "操作区仅待审批态显示；点击后组件不自动改状态——业务在回调内 setStatus/setRecords（持久化归业务）；驳回必填意见可配 setRejectCommentRequired");

        DEFAULTS.put("demo.approval.title", "WO-2211 报工审批");

        DEFAULTS.put("demo.approval.actor-1", "张三");

        DEFAULTS.put("demo.approval.actor-2", "李四");

        DEFAULTS.put("demo.approval.actor-3", "王五");

        DEFAULTS.put("demo.approval.c1", "数量与工时凭证不符，退回补充");

        DEFAULTS.put("demo.approval.echo", "已记录：{0}");

        DEFAULTS.put("demo.andon.section", "安灯看板（新场景：统计头 + 呼叫行〔类型/状态双标签 + 行内响应/解决/升级〕——非法迁移拒绝、终态无钮；状态过滤视图）");

        DEFAULTS.put("demo.andon.hint", "流转矩阵：待响应→处理中/已升级；处理中→已解决/已升级；终态不可再迁移（API 返回 false 不回调）；统计头恒全量、过滤仅影响行视图");

        DEFAULTS.put("demo.andon.title", "一号产线 安灯");

        DEFAULTS.put("demo.andon.d1", "主轴异响，请求设备维修");

        DEFAULTS.put("demo.andon.d2", "外观批退率超阈值");

        DEFAULTS.put("demo.andon.changed", "呼叫状态变更");

        DEFAULTS.put("demo.andon.echo", "{0} → {1}");

        DEFAULTS.put("demo.andon.filter-open", "仅看待响应");

        DEFAULTS.put("demo.andon.filter-all", "看全部");

        DEFAULTS.put("demo.handover.section", "交接班日志（新场景：待办移交〔勾选即完成划线 + 第 N 班警示〕+ 交接记录〔班次流向 + 待确认行内确认 → 已确认落确认人〕）");

        DEFAULTS.put("demo.handover.hint", "合法流转仅两条：待办未完成→完成（API 或勾选）、记录待确认→已确认（默认接班人确认）；滚班由业务改 carried 重灌——组件只展示警示；空确认人/池外/重复流转均拒绝");

        DEFAULTS.put("demo.handover.title", "一号产线 交接班");

        DEFAULTS.put("demo.handover.shift-1", "早班 A");

        DEFAULTS.put("demo.handover.shift-2", "中班 B");

        DEFAULTS.put("demo.handover.shift-3", "夜班 C");

        DEFAULTS.put("demo.handover.t1", "3# 机换刀后首件检未完成");

        DEFAULTS.put("demo.handover.t2", "补录 WO-2210 报工");

        DEFAULTS.put("demo.handover.t3", "冷却液浓度复检");

        DEFAULTS.put("demo.handover.n1", "夜班巡检 2 次");

        DEFAULTS.put("demo.handover.n2", "AGV 充电桩 P2 故障，夜班先用 P3");

        DEFAULTS.put("demo.handover.confirmed", "交接已确认");

        DEFAULTS.put("demo.iqc.section", "来料检验（新场景：检验项目逐项判定可改判 + 结论建议实时 + 让步接收〔仅不合格可用〕+ 提交锁定）");

        DEFAULTS.put("demo.iqc.hint", "建议规则：有未判→待检 / 全合格→合格 / 任一不合格→不合格；让步仅挂在不合格结论（改判脱离自动关）；提交需全判，成功后全卡锁定、重灌 setItems 复位");

        DEFAULTS.put("demo.iqc.title", "IQC-20261006-01");

        DEFAULTS.put("demo.iqc.material", "轴承 6204ZZ");

        DEFAULTS.put("demo.iqc.batch", "B-2210");

        DEFAULTS.put("demo.iqc.supplier", "华东轴承");

        DEFAULTS.put("demo.iqc.i1", "外观");

        DEFAULTS.put("demo.iqc.i1s", "无锈蚀划伤");

        DEFAULTS.put("demo.iqc.i1m", "目测");

        DEFAULTS.put("demo.iqc.i2", "外径");

        DEFAULTS.put("demo.iqc.i2s", "φ20+0/-0.01");

        DEFAULTS.put("demo.iqc.i2m", "千分尺");

        DEFAULTS.put("demo.iqc.i3", "径向游隙");

        DEFAULTS.put("demo.iqc.i3s", "0.005-0.015");

        DEFAULTS.put("demo.iqc.submitted-title", "检验已提交");
        DEFAULTS.put("demo.skeleton.hint-kinds", "八型各一：TEXT(N) 文本条（AntD 100/100/60/60/30 收尾比）/ TITLE 标题条（50% 宽）/ AVATAR 单圆 / CARD 卡片壳 / IMAGE 图片块 / BUTTON 按钮块 / TABLE(N) 表头 + 斑马行 / LIST(N) 头像 + 双条；行数经 of(Kind, rows) 或 setRows 调整（AVATAR/IMAGE/BUTTON 不参与行数几何）");
        DEFAULTS.put("demo.skeleton.hint-anim", "动画双风格：SHIMMER 扫光带（默认，1500ms 周期）/ PULSE 呼吸（alpha 0.55↔1.0 往返）；setAnimated 总开关；宿主隐藏零帧驱动；setActive(false) 骨架↔内容 200ms 交叉淡化");
        DEFAULTS.put("demo.skeleton.style-shimmer", "扫光 shimmer");
        DEFAULTS.put("demo.skeleton.style-pulse", "呼吸 pulse");
        // SPC 分析页（AstSpcAnalysisPage；模式 / 规则 / 规格限为 SPC 标准记号不翻译）
        DEFAULTS.put("demo.spcpage.section", "SPC 质量分析工作台（30 点样本 · 三模式切换 · 规格限参考线 · 判异清单 + 过程能力联动）");
        DEFAULTS.put("demo.spcpage.hint-mode", "顶部分段切换 I-MR ↔ X̄-R ↔ I：切换自身先解除互斥轴再落地（全程无 IAE）；X̄-R 默认子组 n=5（30 点恰 6 组）");
        DEFAULTS.put("demo.spcpage.hint-panels", "底部联动收口：左判异清单三列（样本号 / 规则 / 说明）行数 ≡ 底层 getViolations；右过程能力五项随模式 / 规格限 / 规则集重算");
        DEFAULTS.put("demo.spcpage.hint-spec", "setLslUsl(9.8, 10.2)：主图叠加 USL/LSL 默认墨色虚线参考线（与组件控制线互不干扰），能力面板出现 Cp/Cpk 行");
        DEFAULTS.put("demo.spcpage.hint-labels", "样本号列经 setSampleLabels 显示时间戳标签 T01–T30（按当前模式序列源下标取用，X̄-R 下为子组号回退数字号）");
        DEFAULTS.put("demo.spcpage.sample-label", "样本");
        DEFAULTS.put("demo.spcpage.sample-spike", "含尖峰");
        DEFAULTS.put("demo.spcpage.sample-drift", "漂移趋势");
        DEFAULTS.put("demo.spcpage.sample-steady", "稳态平线");
        DEFAULTS.put("demo.spcpage.rules-label", "判异规则");
        DEFAULTS.put("demo.spcpage.rules-all", "全四");
        DEFAULTS.put("demo.spcpage.rules-r1", "仅 R1");
        DEFAULTS.put("demo.splitbutton.disabled-hint", "右侧禁用（setEnabled false）");
        DEFAULTS.put("demo.splitbutton.export-pdf", "导出 PDF");
        DEFAULTS.put("demo.splitbutton.print-preview", "打印预览");
        DEFAULTS.put("demo.splitbutton.save-as", "另存为…");
        DEFAULTS.put("demo.splitbutton.section", "拆分按钮（主动作 + 菜单区）");
        DEFAULTS.put("demo.statistic.amount", "成交额");
        DEFAULTS.put("demo.statistic.orders", "订单量");
        DEFAULTS.put("demo.statistic.section", "统计数值 / 增长率 delta");
        DEFAULTS.put("demo.statistic.spark-section", "attachSparkline（统计值挂 7 点迷你趋势）");
        DEFAULTS.put("demo.statistic.users", "活跃用户");
        DEFAULTS.put("demo.statistic.yield", "近 7 日产出（件）");
        DEFAULTS.put("demo.status.done", "已完工");
        DEFAULTS.put("demo.status.paused", "暂停");
        DEFAULTS.put("demo.status.pending", "待开工");
        DEFAULTS.put("demo.status.processing", "加工中");
        DEFAULTS.put("demo.steps.assemble", "装配");
        DEFAULTS.put("demo.steps.cur-next", "当前步：{0}（next）");
        DEFAULTS.put("demo.steps.cur-prev", "当前步：{0}（prev）");
        DEFAULTS.put("demo.steps.first", "已是第一步，prev() 返回 false 不动");
        DEFAULTS.put("demo.steps.icon-hint", "第 3 步换自定义图标（setStepIcon）");
        DEFAULTS.put("demo.steps.last", "已是最后一步，next() 返回 false 不动");
        DEFAULTS.put("demo.steps.pay", "支付");
        DEFAULTS.put("demo.steps.pick", "领料");
        DEFAULTS.put("demo.steps.place-order", "提交订单");
        DEFAULTS.put("demo.steps.profile", "完善信息");
        DEFAULTS.put("demo.steps.qc", "质检");
        DEFAULTS.put("demo.steps.receive", "签收");
        DEFAULTS.put("demo.steps.register", "注册账号");
        DEFAULTS.put("demo.steps.section", "步骤条（当前第 2 步）");
        DEFAULTS.put("demo.steps.ship", "发货");
        DEFAULTS.put("demo.steps.simple-section", "简单模式（simple）");
        DEFAULTS.put("demo.steps.stock", "入库");
        DEFAULTS.put("demo.steps.verify", "验证邮箱");
        DEFAULTS.put("demo.steps.vert-echo-init", "当前步：1（装配）· 首步 SUCCESS · 质检步 ERROR");
        DEFAULTS.put("demo.steps.vert-section", "竖向 + 状态覆写 + 程序步进（setDirection / setStepStatus / next / prev）");
        DEFAULTS.put("demo.steps.vert-tip", "next()/prev() 程序步进；显式状态不被步进覆盖");
        DEFAULTS.put("demo.styled-label.overview", "Swing Element UI — 组件总览");
        DEFAULTS.put("demo.styled-label.section", "富文本区间（fg / bg / 粗体 / 下划线）");
        DEFAULTS.put("demo.styled-label.warn", "警告：磁盘空间不足（高亮背景）");
        DEFAULTS.put("demo.styled-label.warn-short", "警告：磁盘空间不足");
        DEFAULTS.put("demo.switch.draggable", "可拖拽");
        DEFAULTS.put("demo.switch.icon-section", "自定义图标（内置轨道内白色墨：开态 EYE / 关态 EYE_OFF）");
        DEFAULTS.put("demo.switch.loading-on", "加载中（交互已阻止）");
        DEFAULTS.put("demo.switch.loading-section", "加载状态（交互阻止 + 滑块加载标记；程序 setSelected 不受限）");
        DEFAULTS.put("demo.switch.pump", "冷却泵");
        DEFAULTS.put("demo.switch.running", "当前状态：运行中");
        DEFAULTS.put("demo.switch.section", "开关（开 / 关 / 禁用 / 可拖拽）");
        DEFAULTS.put("demo.switch.stopped", "当前状态：已停机");
        DEFAULTS.put("demo.switch.text-off", "日间模式");
        DEFAULTS.put("demo.switch.text-on", "夜间模式");
        DEFAULTS.put("demo.switch.text-section", "文字描述（开关固定居左，文字固定居右，内容随状态切换）");
DEFAULTS.put("demo.switch.inline-section", "内嵌文字（inlinePrompt：文字显示在轨道点内）");
DEFAULTS.put("demo.switch.inline-on", "开");
DEFAULTS.put("demo.switch.inline-off", "关");
        DEFAULTS.put("demo.switch.tip", "切换冷却泵开关，addItemListener 实时回显状态");
        DEFAULTS.put("demo.table.apply-filter", "应用筛选");
        DEFAULTS.put("demo.table.basic-hint", "编辑提交写覆盖层并标脏（见下方脏行区），Esc 取消");
        DEFAULTS.put("demo.table.basic-section", "基础数据表（4 列 × 6 行 · 单击选中 / 列头排序 / 双击单元格编辑）");
        DEFAULTS.put("demo.table.check-dirty", "检测脏行");
        DEFAULTS.put("demo.table.clear-filter", "清除筛选");
        DEFAULTS.put("demo.table.col-action", "操作");
        DEFAULTS.put("demo.table.col-actuals", "生产实绩");
        DEFAULTS.put("demo.table.col-defect", "不良数");
        DEFAULTS.put("demo.table.col-dept", "部门");
        DEFAULTS.put("demo.table.col-done-qty", "完工数量");
        DEFAULTS.put("demo.table.col-hire-date", "入职日期");
        DEFAULTS.put("demo.table.col-id", "工号");
        DEFAULTS.put("demo.table.col-line", "产线");
        DEFAULTS.put("demo.table.col-material", "物料");
        DEFAULTS.put("demo.table.col-name", "姓名");
        DEFAULTS.put("demo.table.col-plan-qty", "计划数量");
        DEFAULTS.put("demo.table.col-qc", "质检结论");
        DEFAULTS.put("demo.table.col-qty", "数量");
        DEFAULTS.put("demo.table.col-remark", "备注");
        DEFAULTS.put("demo.table.col-rework", "返修数");
        DEFAULTS.put("demo.table.col-route", "工艺路线");
        DEFAULTS.put("demo.table.col-spec", "规格");
        DEFAULTS.put("demo.table.col-usage", "单台用量");
        DEFAULTS.put("demo.table.col-wo", "工单号");
        DEFAULTS.put("demo.table.col-yield", "直通率");
        DEFAULTS.put("demo.table.color-hint", "行/格自定义色：setRowBackground(success 行) · setCellBackground(warning 格) · setCellForeground(danger 格墨) · setRowForeground(主色行墨)");
        DEFAULTS.put("demo.table.commit-dirty", "提交脏行");
        DEFAULTS.put("demo.table.committed", "已提交 {0} 行编辑：覆盖层清除、显示回模型原值（持久化在监听回调落库）");
        DEFAULTS.put("demo.table.copied", "已复制 {0} 行 × {1} 列 TSV 到剪贴板（Excel 可直接粘贴）");
        DEFAULTS.put("demo.table.copy-tsv", "复制 TSV");
        DEFAULTS.put("demo.table.dept-biz", "业务中台");
        DEFAULTS.put("demo.table.dept-infra", "基础架构");
        DEFAULTS.put("demo.table.dept-platform", "平台研发");
        DEFAULTS.put("demo.table.dept-qa", "质量保障");
        DEFAULTS.put("demo.table.detail-1", "工序进度：OP40 精加工加工中 · 设备 CNC-07 · 责任班组 甲班");
        DEFAULTS.put("demo.table.detail-2", "工序进度：OP20 铣面完成待转序 · 设备 CNC-03 · 责任班组 乙班");
        DEFAULTS.put("demo.table.detail-3", "工序进度：首件检验合格已批量放开 · 检验员 林芳");
        DEFAULTS.put("demo.table.detail-4", "工序进度：OP30 外协热处理在途 · 预计 09-28 回线");
        DEFAULTS.put("demo.table.drag-echo-init", "拖动一行到新位置：回调回显 from → to（原始行号）");
        DEFAULTS.put("demo.table.drag-moved", "已重排：原始行 {0} → 原始行 {1}（模型数据与行状态/编辑值随行移动）");
        DEFAULTS.put("demo.table.drag-section", "行拖拽排序（setDragSortable · addRowDragListener）");
        DEFAULTS.put("demo.table.drag-tip", "按住行左键拖动 ≥5px 触发（MOVE 光标 + 指示线）→ 松开重排并回调；Esc 取消还原；排序/筛选激活时不可用");
        DEFAULTS.put("demo.table.dirty-hint", "双击单元格进入编辑（Enter 提交 / Esc 取消）→ 提交即写覆盖层并标脏");
        DEFAULTS.put("demo.table.dirty-row-label", "脏行：");
        DEFAULTS.put("demo.table.dirty-rows", "脏行 {0} 行（0 起行号）：{1}");
        DEFAULTS.put("demo.table.dirty-section", "单元格编辑器与脏行批提交（editor NUMBER/COMBO · getDirtyRows / commitDirtyRows / discardDirtyRows）");
        DEFAULTS.put("demo.table.dirty-tip", "双击编辑（NUMBER 非法输入拒绝提交 / COMBO 选项 = 列元数据）→ Enter 提交产生脏行 → 批量提交 / 丢弃");
        DEFAULTS.put("demo.table.discard", "丢弃编辑");
        DEFAULTS.put("demo.table.discarded", "已丢弃全部未提交编辑（值回模型原值）");
        DEFAULTS.put("demo.table.expand-hint", "平表 + C7 展开（与树形模式互斥——树形展开见下方 BOM 区）；双击单元格为编辑，展开走行首箭头");
        DEFAULTS.put("demo.table.expand-section", "行展开详情（setRowExpandText · 行首箭头展开 / 收起）");
        DEFAULTS.put("demo.table.export-csv", "导出 CSV 文件");
        DEFAULTS.put("demo.table.export-csv-name", "工单导出.csv");
        DEFAULTS.put("demo.table.export-hint", "导出取值编辑覆盖层优先（所见即所得）；展开详情/合计行不参与");
        DEFAULTS.put("demo.table.export-section", "导出与复制（toTsv / copyTsvToClipboard / exportCsv · 导出当前视图）");
        DEFAULTS.put("demo.table.exported", "已导出 {0} 行 CSV（RFC 4180 · UTF-8 带 BOM）→ {1}");
        DEFAULTS.put("demo.table.filter-applied", "产线包含「{0}」：可见 {1}/{2} 行（筛到 0 行触发空状态显示）");
        DEFAULTS.put("demo.table.filter-cleared", "查询为空：该列筛选已清除，可见 {0}/{1} 行");
        DEFAULTS.put("demo.table.filter-cleared-all", "已 clearFilter：可见 {0}/{1} 行（空状态随之退场）");
        DEFAULTS.put("demo.table.filter-empty", "无匹配工单（筛选无结果）");
        DEFAULTS.put("demo.table.filter-hint", "输入产线子串应用筛选；表头漏斗图标可逐列筛选（窄列隐藏入口）");
        DEFAULTS.put("demo.table.filter-row-label", "产线筛选：");
        DEFAULTS.put("demo.table.filter-section", "列筛选与空状态（setFilter / clearFilter / setEmptyComponent）");
        DEFAULTS.put("demo.table.filter-tip", "setFilter 为无障碍路径（多列 AND · 列包含匹配）；筛到 0 行时 AstEmpty 居中显示");
        DEFAULTS.put("demo.table.frozen-hint", "总列宽 1100px 超出 860px 视口——横向滚动时工单号固定左缘、操作固定右缘、生产实绩四列滚动（本例保留溢出以演示冻结）");
        DEFAULTS.put("demo.table.frozen-section", "冻结列与多级表头（Fixed.LEFT / Fixed.RIGHT · children 分组两段式表头）");
        DEFAULTS.put("demo.table.line-query-placeholder", "如：S2 / 缸盖");
        DEFAULTS.put("demo.table.make-tsv", "构造示例 TSV 到剪贴板");
        DEFAULTS.put("demo.table.multi-echo-init", "开多选后 Ctrl+单击勾选多行，再点「读取多选」");
        DEFAULTS.put("demo.table.multi-label", "多选");
        DEFAULTS.put("demo.table.multi-section", "多选（setSelectionMode MULTIPLE · Ctrl 单击勾选 / Shift 区间 / Ctrl+A 全选）");
        DEFAULTS.put("demo.table.no-dirty", "当前无脏行（isRowDirty 全 false）");
        DEFAULTS.put("demo.table.no-selection", "当前无选中行");
        DEFAULTS.put("demo.table.nothing-commit", "无脏行可提交");
        DEFAULTS.put("demo.table.op-dispatch", "派工");
        DEFAULTS.put("demo.table.op-done", "完工");
        DEFAULTS.put("demo.table.op-pause", "暂停");
        DEFAULTS.put("demo.table.op-report", "报工");
        DEFAULTS.put("demo.table.paste-hint", "粘贴事务：从当前选中单元格起写入，逐格按列编辑器类型校验，任一不符整批拒绝");
        DEFAULTS.put("demo.table.paste-section", "Excel 粘贴导入（addPasteListener · 表格聚焦后 Ctrl+V 写入 TSV 矩形）");
        DEFAULTS.put("demo.table.paste-tip", "Excel 复制区域后可直接粘贴导入（TSV 口径，写入覆盖层并标脏）");
        DEFAULTS.put("demo.table.pasted", "粘贴完成：写入 {0} 行 × {1} 列（数据行 {2}–{3}，已标脏可在上方批量提交）");
        DEFAULTS.put("demo.table.preview", "TSV 共 {0} 数据行 + 表头；首行：{1}");
        DEFAULTS.put("demo.table.preview-tsv", "预览 TSV");
        DEFAULTS.put("demo.table.qc-pass", "合格");
        DEFAULTS.put("demo.table.qc-rework", "返修");
        DEFAULTS.put("demo.table.qc-scrap", "报废");
        DEFAULTS.put("demo.table.read-multi", "读取多选");
        DEFAULTS.put("demo.table.remark-first-article", "首件已检");
        DEFAULTS.put("demo.table.remark-op20", "OP20 尺寸超差");
        DEFAULTS.put("demo.table.remark-scratch", "外观划伤");
        DEFAULTS.put("demo.table.route-outsourced", "OP10→OP30（含外协热处理，说明文本较长）");
        DEFAULTS.put("demo.table.rowstatus-label", "行状态");
        DEFAULTS.put("demo.table.selected-rows", "已选 {0} 行（0 起行号）：{1}");
        DEFAULTS.put("demo.table.span-hint", "合并为渲染语义——被覆盖格取值仍按各自叶子格；排序/筛选后合并区随视图重算");
        DEFAULTS.put("demo.table.span-label", "合并");
        DEFAULTS.put("demo.table.span-section", "合并单元格与行状态（setSpan 行/列合并 · setRowStatus 着色）");
        DEFAULTS.put("demo.table.staff", "员工{0}");
        DEFAULTS.put("demo.table.summary-hint", "产品=COUNT 4 · 计划数量=SUM 1200 · 不良数=AVG 4.0 · 返修数=SUM 3");
        DEFAULTS.put("demo.table.summary-section", "表尾合计行（SUM 求和 / AVG 平均 / COUNT 计数 · setSummary / clearSummary）");
        DEFAULTS.put("demo.table.tree-section", "树形表格（BOM 三层 · 父行先行登记 · 行首箭头展开 / 收起）");
        DEFAULTS.put("demo.table.tsv-made", "已写入 2×2 示例 TSV——点击表格「工单号」列任一单元格后按 Ctrl+V（无选中回落首格）");
        DEFAULTS.put("demo.tabs.archived", "已归档");
        DEFAULTS.put("demo.tabs.closable-section", "可关闭标签页（setTabClosable + addTabCloseListener）");
        DEFAULTS.put("demo.tabs.closable-tip", "× 关闭 → addTabCloseListener 回调回显（索引为移除前值）");
        DEFAULTS.put("demo.tabs.close-init", "点标签行尾 × 关闭（当前 4 张）");
        DEFAULTS.put("demo.tabs.closed", "已关闭：「{0}」（index {1}），剩余 {2} 张");
        DEFAULTS.put("demo.tabs.doing", "处理中");
        DEFAULTS.put("demo.tabs.h-section", "水平标签页");
        DEFAULTS.put("demo.tabs.log", "操作日志");
        DEFAULTS.put("demo.tabs.log-body", "操作日志：审计追踪。");
        DEFAULTS.put("demo.tabs.order", "订单");
        DEFAULTS.put("demo.tabs.order-body", "订单内容。");
        DEFAULTS.put("demo.tabs.overview", "概览");
        DEFAULTS.put("demo.tabs.overview-body", "概览内容。");
        DEFAULTS.put("demo.tabs.restore", "还原标签页");
        DEFAULTS.put("demo.tabs.restored", "已还原 4 张标签——点 × 再次关闭");
        DEFAULTS.put("demo.tabs.role", "角色权限");
        DEFAULTS.put("demo.tabs.role-body", "角色权限：RBAC 模型。");
        DEFAULTS.put("demo.tabs.tab-body", "{0}：工单明细内容。");
        DEFAULTS.put("demo.tabs.todo", "待办工单");
        DEFAULTS.put("demo.tabs.user", "用户管理");
        DEFAULTS.put("demo.tabs.user-body", "用户管理：增删改查。");
        DEFAULTS.put("demo.tabs.v-section", "竖向标签页");
        DEFAULTS.put("demo.tag.closable", "可关闭");
        DEFAULTS.put("demo.tag.closed-echo", "已下挂标签：{0}（setOnClosed 回调移除本体）");
        DEFAULTS.put("demo.tag.closed-section", "可关闭标签 + setOnClosed 回显（关闭动画完成后回调）");
        DEFAULTS.put("demo.tag.closed-tip", "点标签行尾 × 关闭，setOnClosed 回调回显最近关闭项");
        DEFAULTS.put("demo.tag.plain-closable", "plain / closable / 禁用");
        DEFAULTS.put("demo.tag.spindle-01", "主轴-01");
        DEFAULTS.put("demo.tag.spindle-03", "主轴-03");
        DEFAULTS.put("demo.tag.table-02", "转台-02");
        DEFAULTS.put("demo.tag.tier", "档位标签");
        DEFAULTS.put("demo.tag.types", "五种类型 + plain 效果");
        DEFAULTS.put("demo.textarea.invalid-hint", "红框 = 表单校验未通过");
        DEFAULTS.put("demo.textarea.invalid-sample", "不良原因描述：密封面划伤，长度超差……");
        DEFAULTS.put("demo.textarea.invalid-section", "校验失败态（setInvalid 红框）");
        DEFAULTS.put("demo.textarea.placeholder", "请输入多行内容");
        DEFAULTS.put("demo.textarea.section", "多行文本（正常 / 禁用）");
        DEFAULTS.put("demo.textarea.tier", "档位文本域");
        DEFAULTS.put("demo.time-picker.not-selected", "（尚未选时）");
        DEFAULTS.put("demo.time-picker.open-hint", "← 点击展开时间列表");
        DEFAULTS.put("demo.time-picker.range-hint", "开 = 区间两端预置白班时段");
        DEFAULTS.put("demo.time-picker.range-section", "区间模式（setRangeMode + setTimeRange 白班 08:00:00–17:30:00）");
        DEFAULTS.put("demo.time-picker.section", "时间选择（含秒 / 不含秒）");
        DEFAULTS.put("demo.time-picker.selected", "已选 {0}");
        DEFAULTS.put("demo.time-picker.tip", "点选时/分/秒列块后 addTimeChangeListener 实时回显");
        DEFAULTS.put("demo.timeline.card-section", "卡片化（setCardEnabled）+ 描述行 + WARNING 型");
        DEFAULTS.put("demo.timeline.first-article", "首件检验通过");
        DEFAULTS.put("demo.timeline.first-article-desc", "抽检 3 件全尺寸合格，允许批量投产");
        DEFAULTS.put("demo.timeline.fix-dark", "修复暗色主题回归");
        DEFAULTS.put("demo.timeline.leak", "发现内存泄漏");
        DEFAULTS.put("demo.timeline.lot-done", "批次完工入库");
        DEFAULTS.put("demo.timeline.lot-done-desc", "WO-2609-018 共 120 件全部入库，待 OQC 抽检");
        DEFAULTS.put("demo.timeline.perf", "性能优化：共享动画时钟");
        DEFAULTS.put("demo.timeline.release", "发布 2.0");
        DEFAULTS.put("demo.timeline.section", "时间线（类型色节点）");
        DEFAULTS.put("demo.timeline.tool-warn", "刀具寿命预警");
        DEFAULTS.put("demo.timeline.tool-warn-desc", "T03 铣刀剩余寿命 8%，建议换刀后再继续加工");
        DEFAULTS.put("demo.toolbar.search-placeholder", "搜索组件名或关键词…");
        DEFAULTS.put("demo.toolbar.theme", "主题");
        DEFAULTS.put("demo.toolbar.title", "Swing Element UI 组件展示");
        DEFAULTS.put("demo.tooltip.above", "上方");
        DEFAULTS.put("demo.tooltip.above-tip", "弹出在按钮上方");
        DEFAULTS.put("demo.tooltip.below", "下方·默认");
        DEFAULTS.put("demo.tooltip.below-tip", "默认 BELOW · DARK");
        DEFAULTS.put("demo.tooltip.delete", "删除");
        DEFAULTS.put("demo.tooltip.delete-tip", "删除选中记录，不可恢复");
        DEFAULTS.put("demo.tooltip.dir-section", "四向方位 + 浅色效果（attach 重载）");
        DEFAULTS.put("demo.tooltip.left", "左侧");
        DEFAULTS.put("demo.tooltip.left-tip", "弹出在按钮左侧");
        DEFAULTS.put("demo.tooltip.light", "浅色效果");
        DEFAULTS.put("demo.tooltip.light-tip", "Effect.LIGHT 浅色气泡");
        DEFAULTS.put("demo.tooltip.right", "右侧");
        DEFAULTS.put("demo.tooltip.right-tip", "弹出在按钮右侧");
        DEFAULTS.put("demo.tooltip.save", "保存");
        DEFAULTS.put("demo.tooltip.save-tip", "保存当前文档（Ctrl+S）");
        DEFAULTS.put("demo.tooltip.section", "文字提示（悬停 500ms 弹出）");
        // 批次追溯页（AstTraceabilityView，批四收尾 demo；批号/「步骤 01」序号槽为业务数据不翻译）
        DEFAULTS.put("demo.trace.echo", "批号 {0} · 工序 {1} · 时间 {2}");
        DEFAULTS.put("demo.trace.echo-init", "点击谱系节点回显批号 / 工序 / 时间");
        DEFAULTS.put("demo.trace.echo-label", "选中节点：");
        DEFAULTS.put("demo.trace.hint-genealogy", "上区谱系树：根=中枢批次、children=upstreams 递归上溯，setTrace 构建后全展（成品批 ← 工序批 ← 来料批 ×2 三层）");
        DEFAULTS.put("demo.trace.hint-select", "节点选择回显（getSelected 拉取式——V1 无内置详情面板，回显区 150ms 轮询演示外部联动）");
        DEFAULTS.put("demo.trace.hint-suffix", "谱系节点真彩类型点（批六 B1 setNodeStyler 消费方）：来料=info / 工序=primary / 成品=success / 出货=warning——标签前缀位类型点 + 类型语义深墨；节点文案不带 [类型] 后缀（V1 后缀格式键 trace.kind.suffix 保留供外部复用）");
        DEFAULTS.put("demo.trace.hint-timeline", "下区工序时间线五步：步骤文案 → 标题、序号槽「步骤 01」式 → 时间戳、类型统一 PRIMARY；setTimeline 整体换装");
        DEFAULTS.put("demo.trace.hint-weight", "AstSplit 纵向 60/40（上谱系 / 下时间线）；空步骤列表回最小高占位（非 0 高）");
        DEFAULTS.put("demo.trace.mat-blank", "缸体毛坯");
        DEFAULTS.put("demo.trace.mat-finished", "V6 缸体");
        DEFAULTS.put("demo.trace.mat-ingot", "铝合金锭 A356");
        DEFAULTS.put("demo.trace.mat-steel", "主轴钢");
        DEFAULTS.put("demo.trace.none", "—");
        DEFAULTS.put("demo.trace.section", "批次追溯（谱系树上溯 · 工序时间线 · 节点选择回显）");
        DEFAULTS.put("demo.trace.step-1", "OP10 下料");
        DEFAULTS.put("demo.trace.step-2", "OP20 铣削");
        DEFAULTS.put("demo.trace.step-3", "OP40 精镗");
        DEFAULTS.put("demo.trace.step-4", "OP50 终检");
        DEFAULTS.put("demo.trace.step-5", "OP60 入库");
        DEFAULTS.put("demo.toollife.hint", "状态派生：寿命比 ≥100% 到期 / ≥80% 临期 / 其余在用；replace 流转已换（终态，usage 不可变 IAE）；累计分钟由业务汇报（域 0..寿命×2 防溢出）；同型号新刀以新实例入列，历史刀留列追溯");
        DEFAULTS.put("demo.toollife.section", "刀具寿命（消耗件额度追踪 · 状态派生 + 换刀流转——与设备监控同族，监控看状态、刀具看额度）");
        DEFAULTS.put("demo.tour.hint", "start(RootPane) 换装 glassPane：半透明暗幕 + 目标周界圆角镂空 + 洞旁说明卡（标题/描述/步号 + 上一步/下一步/完成）；引导期鼠标全拦截（防误操作）；end() 还原 glassPane 并触发完成回调");
        DEFAULTS.put("demo.tour.section", "新手引导（步骤化遮罩高亮 · 暗幕镂空 + 说明卡导航 · 91 组件演示页的首次使用引导）");
        DEFAULTS.put("demo.tour.start", "开始引导");
        DEFAULTS.put("demo.transfer.item-api", "接口定义");
        DEFAULTS.put("demo.transfer.item-deploy", "部署脚本");
        DEFAULTS.put("demo.transfer.item-design", "设计稿");
        DEFAULTS.put("demo.transfer.item-monitor", "监控面板");
        DEFAULTS.put("demo.transfer.item-requirement", "需求文档");
        DEFAULTS.put("demo.transfer.item-unit-test", "单元测试");
        DEFAULTS.put("demo.transfer.section", "穿梭框（可过滤 + 预选）");
        DEFAULTS.put("demo.transfer.selected-count", "已选 {0} 项");
        DEFAULTS.put("demo.transfer.tip", "左右穿梭条目，addChangeListener 实时回显已选数");
        DEFAULTS.put("demo.transfer.title-all", "全部条目");
        DEFAULTS.put("demo.transfer.title-done", "本次点检项");
        DEFAULTS.put("demo.transfer.title-selected", "已选条目");
        DEFAULTS.put("demo.transfer.title-todo", "待检项");
        DEFAULTS.put("demo.tree.basic", "基础组件");
        DEFAULTS.put("demo.tree.data", "数据展示");
        DEFAULTS.put("demo.tree.node-color-hint", "节点自定义色（setNodeColor：基础组件 warning / 数据展示 success，前置色点标记）");
        DEFAULTS.put("demo.tree.root", "组件库");
        DEFAULTS.put("demo.tree.section", "树形节点（默认展开）");
        DEFAULTS.put("demo.tree-select.filter-section", "可筛选（输入关键词实时过滤 · 匹配节点的祖先保持可见）");
        DEFAULTS.put("demo.tree-select.hint", "点击节点选中并收起；hover 触发框出现 × 可清空；Esc / 点击外部收起");
        DEFAULTS.put("demo.tree-select.none", "（未选择）");
        DEFAULTS.put("demo.tree-select.placeholder", "请选择区域");
        DEFAULTS.put("demo.tree-select.section", "树形选择（区域树 · 单选 · 选中即关）");
        DEFAULTS.put("demo.tree-select.selected", "当前选中：{0}");
        DEFAULTS.put("demo.tri-state.checked", "全选");
        DEFAULTS.put("demo.tri-state.indeterminate", "半选");
        DEFAULTS.put("demo.tri-state.section", "三态复选（未选 / 半选 / 全选）");
        DEFAULTS.put("demo.tri-state.unchecked", "未选");
        DEFAULTS.put("demo.upload.add-more", "再添加一个示例文件");
        DEFAULTS.put("demo.upload.add-tmp", "添加 .tmp（被过滤器忽略）");
        DEFAULTS.put("demo.upload.changed", "最近变化：{0} → {1}{2}");
        DEFAULTS.put("demo.upload.drag-hint", "拖文件进面板入队；悬停行尾 × 移除；失败行「重试」");
        DEFAULTS.put("demo.upload.enqueued", "已入队开始传输");
        DEFAULTS.put("demo.upload.file-change", "工艺变更单-{0}.pdf");
        DEFAULTS.put("demo.upload.file-drawing", "工单WO-2609-018图纸.pdf");
        DEFAULTS.put("demo.upload.file-inspection", "首件检验记录.csv");
        DEFAULTS.put("demo.upload.file-report", "质检报告扫描件.pdf");
        DEFAULTS.put("demo.upload.file-semicolon", "受控点检;变更单-v{0}.pdf");
        DEFAULTS.put("demo.upload.file-tmp", "临时导出-{0}.tmp");
        DEFAULTS.put("demo.upload.filter-row-label", "限额/过滤：");
        DEFAULTS.put("demo.upload.filtered", "已滤除：.tmp 不在白名单（setAcceptFilter 静默忽略，不计拒绝数）");
        DEFAULTS.put("demo.upload.limit-hint", "setLimit(4)：第 5 条起「超限被拒」；白名单外文件（如 .tmp）被静默忽略，支持 pdf/csv/docx/txt/md/log/png/jpg/jpeg/gif/xlsx/xls/zip");
        DEFAULTS.put("demo.upload.limit-rejected", "超限被拒 {0} 个");
        DEFAULTS.put("demo.upload.mock-failure", "存储桶不可写（模拟 502）");
        DEFAULTS.put("demo.upload.retry-hint", "（行内「重试」可重发）");
        DEFAULTS.put("demo.upload.section", "附件上传（队列状态机 WAITING→UPLOADING→SUCCESS/FAILED/CANCELED）");
        DEFAULTS.put("demo.upload.summary-btn", "队列摘要");
        DEFAULTS.put("demo.upload.summary-echo", "摘要：{0} 条 / 失败 {1}；名单 [ {2} ]；表单值 {3}（分号名切分膨胀）");
        DEFAULTS.put("demo.upload.summary-hint", "文件名含分号时 getFormValue 分号串切分有损，逐名消费改用 getFileNames");
        DEFAULTS.put("demo.upload.summary-row-label", "摘要 API：");
        DEFAULTS.put("demo.upload.tmp-leak", ".tmp 意外入队（过滤器未生效？）");
        DEFAULTS.put("demo.watermark.hint", "包装式容器：原位替换任意内容组件即得水印版（水印画在子层之上、纯装饰不挡交互）；文字 textPrimary 经透明度派生（默认 0.10——刻意低对比是反溯源功能属性，非内容文字不适用 AA 口径）；平铺间距与旋转角可调（越界 IllegalArgumentException）");
        DEFAULTS.put("demo.watermark.section", "水印（平铺旋转文字 · 打印防泄密 / 追溯截图带工号 · 内容照常交互）");
        DEFAULTS.put("demo.wizard.confirm-text", "确认前三步信息无误后点击「完成」归档点检记录。");
        DEFAULTS.put("demo.wizard.done", "设备点检记录已归档（模拟），可继续下一台设备");
        DEFAULTS.put("demo.wizard.door", "防护门联锁有效");
        DEFAULTS.put("demo.wizard.hint", "步骤一未勾齐时「下一步」被校验阻止");
        DEFAULTS.put("demo.wizard.loto", "已执行挂牌上锁（LOTO）");
        DEFAULTS.put("demo.wizard.powered", "已确认断电、气路泄压");
        DEFAULTS.put("demo.wizard.rail", "导轨无拉伤、锈蚀");
        DEFAULTS.put("demo.wizard.remark", "异常备注（可空）");
        DEFAULTS.put("demo.wizard.screw", "丝杠润滑正常");
        DEFAULTS.put("demo.wizard.section", "向导（设备点检三步流程 · 步骤校验 · 末步「完成」）");
        DEFAULTS.put("demo.wizard.step-confirm", "确认提交");
        DEFAULTS.put("demo.wizard.step-error", "该步骤未通过安全确认");
        DEFAULTS.put("demo.wizard.step-inspect", "点检作业");
        DEFAULTS.put("demo.wizard.step-safety", "安全确认");
        // 工单报工台页（AstWorkOrderReportPage，批四收尾 demo；工位 CNC-01/CNC-02 与时间为业务数据不翻译）
        DEFAULTS.put("demo.woreport.echo", "{0} · {1} · 合格 {2} / 不良 {3} / 报废 {4} · {5}");
        DEFAULTS.put("demo.woreport.echo-init", "点「报工」后回显 listener 收到的本笔与今日累计");
        DEFAULTS.put("demo.woreport.echo-label", "最近一笔报工：");
        DEFAULTS.put("demo.woreport.echo-sum", "今日累计：合格 {0} · 不良 {1} · 报废 {2} · 合计 {3}");
        DEFAULTS.put("demo.woreport.hint-continue", "提交成功后数字三字段清零、工位/班组保留（同工位同班组连报是产线常态）");
        DEFAULTS.put("demo.woreport.hint-form", "表单五字段：工位/班组 SELECT（setStations/setTeams）+ 合格/不良/报废 NUMBER（regex ≥ 0，负值提交在字段下方呈现错误行，不弹窗）");
        DEFAULTS.put("demo.woreport.hint-reject", "listener 抛异常 = 业务拒绝：本笔不入列、数字不清零");
        DEFAULTS.put("demo.woreport.hint-today", "今日报工表六列 + 汇总三颗 Statistic 随入列重算；listener 收到含本笔的汇总快照（先于入列）");
        DEFAULTS.put("demo.woreport.hint-unset", "「清空工单」看未设态：顶部 AstEmpty 占位 + 报工按钮禁用，表单可预填");
        DEFAULTS.put("demo.woreport.hint-wo", "工单卡：AstDescriptions 四项 + 完成进度条（320/500 = 64%）；setWorkOrder 由 MES 服务端唯一真相源驱动，报工不自动回写完成数");
        DEFAULTS.put("demo.woreport.hint-zero", "三项全 0 提交 → warning toast「合格/不良/报废不能全为 0」，不回调不入列");
        DEFAULTS.put("demo.woreport.section", "工单报工台（工单卡 · 五字段报工表单 · 今日报工表 + 汇总三 Statistic）");
        DEFAULTS.put("demo.woreport.st-bending", "折弯");
        DEFAULTS.put("demo.woreport.st-welding", "焊接");
        DEFAULTS.put("demo.woreport.team-a", "甲班");
        DEFAULTS.put("demo.woreport.team-b", "乙班");
        DEFAULTS.put("demo.woreport.team-c", "丙班");
        DEFAULTS.put("demo.woreport.wo-clear-btn", "清空工单");
        DEFAULTS.put("demo.woreport.wo-material", "铝合金支架");
        DEFAULTS.put("demo.woreport.wo-set-btn", "重设工单");
        // BOM 浏览器（AstBomExplorerView，批四追加；类型三名为结构推导默认：叶=原料/根=成品/中间=半成品）
        DEFAULTS.put("bom.col.material", "物料号");
        DEFAULTS.put("bom.col.name", "名称");
        DEFAULTS.put("bom.col.qty", "用量");
        DEFAULTS.put("bom.col.unit", "单位");
        DEFAULTS.put("bom.col.type", "类型");
        DEFAULTS.put("bom.detail.title", "BOM 节点详情");
        DEFAULTS.put("bom.detail.material", "物料号");
        DEFAULTS.put("bom.detail.name", "名称");
        DEFAULTS.put("bom.detail.qty", "用量");
        DEFAULTS.put("bom.detail.unit", "单位");
        DEFAULTS.put("bom.detail.type", "类型");
        DEFAULTS.put("bom.detail.depth", "层级深度");
        DEFAULTS.put("bom.placeholder", "选择左侧 BOM 节点查看详情");
        DEFAULTS.put("bom.empty", "暂无 BOM 数据");
        DEFAULTS.put("bom.type.raw", "原料");
        DEFAULTS.put("bom.type.semifinished", "半成品");
        DEFAULTS.put("bom.type.finished", "成品");
        DEFAULTS.put("crudpage.colpanel.button", "列设置");
        DEFAULTS.put("crudpage.colpanel.reset", "恢复默认");
        DEFAULTS.put("crudpage.colpanel.title", "列显示");
        DEFAULTS.put("crudpage.create", "新增");
        DEFAULTS.put("crudpage.delete", "删除");
        DEFAULTS.put("crudpage.delete-confirm", "确认删除选中的 {0} 行？");
        DEFAULTS.put("crudpage.delete-none", "请先选中要删除的行");
        DEFAULTS.put("crudpage.dirty-commit", "提交");
        DEFAULTS.put("crudpage.dirty-confirm-commit", "提交 {0} 行修改？");
        DEFAULTS.put("crudpage.dirty-confirm-discard", "放弃 {0} 行修改？");
        DEFAULTS.put("crudpage.dirty-count", "{0} 行已修改");
        DEFAULTS.put("crudpage.dirty-discard", "放弃");
        DEFAULTS.put("crudpage.load-error", "数据加载失败：{0}");
        DEFAULTS.put("crudpage.load-error-title", "加载失败");
        DEFAULTS.put("descriptions.accessible.name", "{0}：{1} 项");
        DEFAULTS.put("descriptions.title.default", "描述列表");
        DEFAULTS.put("devicemonitor.empty", "暂无设备");
        DEFAULTS.put("devicemonitor.status.fault", "故障");
        DEFAULTS.put("devicemonitor.status.idle", "待机");
        DEFAULTS.put("devicemonitor.status.offline", "离线");
        DEFAULTS.put("devicemonitor.status.running", "运行中");
        DEFAULTS.put("devicemonitor.status.unset", "未知");
        DEFAULTS.put("dynamicform.rule.invalid-format", "{0} 格式不正确");
        DEFAULTS.put("dynamicform.rule.must-check", "{0} 必须勾选");
        DEFAULTS.put("empty.default", "暂无数据");
        DEFAULTS.put("filterbar.query", "查询");
        DEFAULTS.put("filterbar.reset", "重置");
        DEFAULTS.put("form.field.upload-failed", "{0} 个文件，{1} 个失败");
        DEFAULTS.put("form.field.upload-summary", "{0} 个文件");
        DEFAULTS.put("form.validation.cross.date-after", "{0} 必须晚于 {1}");
        DEFAULTS.put("form.validation.cross.equals", "{0} 与 {1} 不一致");
        DEFAULTS.put("form.validation.date", "{0}日期格式应为 yyyy-MM-dd");
        DEFAULTS.put("form.validation.date-range", "{0} 日期超出允许范围");
        DEFAULTS.put("form.validation.email", "邮箱格式不正确");
        DEFAULTS.put("form.validation.maxlength", "{0}不超过{1}个字符");
        DEFAULTS.put("form.validation.minlength", "{0}至少{1}个字符");
        DEFAULTS.put("form.validation.number", "{0}必须是数字");
        DEFAULTS.put("form.validation.phone", "手机号格式不正确");
        DEFAULTS.put("form.validation.range", "{0} 必须在 {1} 与 {2} 之间");
        DEFAULTS.put("form.validation.required", "{0}不能为空");
        DEFAULTS.put("formdialog.saving", "保存中…");
        DEFAULTS.put("formdialog.step.next", "下一步");
        DEFAULTS.put("formdialog.step.prev", "上一步");
        DEFAULTS.put("formdialog.submit", "提交");
        DEFAULTS.put("formlist.add", "添加{0}");
        DEFAULTS.put("formlist.empty", "点击添加添加第一组");

        DEFAULTS.put("record-list.select-all", "全选");

        DEFAULTS.put("section-card.collapse", "折叠");   // 批十 AstSectionCard（ProCard 对应）：折叠钮文案双态

        DEFAULTS.put("section-card.expand", "展开");

        DEFAULTS.put("desc-card.edit", "编辑");   // 批十三 AstDescCard（ProDescriptions 对应）：编辑钮文案双态

        DEFAULTS.put("desc-card.save", "保存");

        DEFAULTS.put("desc-card.cancel", "取消");

        // 审批流（AstApprovalView，批十六）

        DEFAULTS.put("approval.status.pending", "待审批");

        DEFAULTS.put("approval.status.approved", "已通过");

        DEFAULTS.put("approval.status.rejected", "已驳回");

        DEFAULTS.put("approval.action.submitted", "提交");

        DEFAULTS.put("approval.action.approved", "通过");

        DEFAULTS.put("approval.action.rejected", "驳回");

        DEFAULTS.put("approval.action.returned", "退回");

        DEFAULTS.put("approval.action.transferred", "转交");

        DEFAULTS.put("approval.comment-label", "审批意见");

        DEFAULTS.put("approval.comment-required", "驳回时必须填写意见");

        DEFAULTS.put("approval.btn-approve", "同意");

        DEFAULTS.put("approval.btn-reject", "驳回");

        // 安灯呼叫（AstAndonBoard，批十七）

        DEFAULTS.put("andon.type.equipment", "设备故障");

        DEFAULTS.put("andon.type.quality", "质量异常");

        DEFAULTS.put("andon.type.material", "物料短缺");

        DEFAULTS.put("andon.type.help", "求助");

        DEFAULTS.put("andon.status.open", "待响应");

        DEFAULTS.put("andon.status.responding", "处理中");

        DEFAULTS.put("andon.status.resolved", "已解决");

        DEFAULTS.put("andon.status.escalated", "已升级");

        DEFAULTS.put("andon.btn-respond", "响应");

        DEFAULTS.put("andon.btn-resolve", "解决");

        DEFAULTS.put("andon.btn-escalate", "升级");

        DEFAULTS.put("andon.summary", "呼叫统计：待响应 {0} · 处理中 {1} · 已解决 {2} · 已升级 {3}");

        DEFAULTS.put("andon.responder-fmt", "响应人：{0}");

        DEFAULTS.put("andon.responder-default", "现场响应");   // 批二十复审：行内响应钮默认响应人（setCurrentUser 可注入真实用户）

        // 交接班（AstHandoverLog，批十八）

        DEFAULTS.put("handover.todo-section", "待办移交");

        DEFAULTS.put("handover.todo-empty", "无未完成待办");

        DEFAULTS.put("handover.carried-fmt", "第 {0} 班");

        DEFAULTS.put("handover.entry-section", "交接记录");

        DEFAULTS.put("handover.entry-empty", "暂无交接记录");

        DEFAULTS.put("handover.status-pending", "待确认");

        DEFAULTS.put("handover.status-confirmed", "已确认");

        DEFAULTS.put("handover.btn-confirm", "确认");

        DEFAULTS.put("handover.confirmed-by-fmt", "确认人：{0}");

        DEFAULTS.put("handover.open-count-fmt", "未完成 {0} 项");
        // 设备点检（AstChecklistCard，批二十九）
        DEFAULTS.put("checklist.btn-abnormal", "异常");
        DEFAULTS.put("checklist.btn-ok", "正常");
        DEFAULTS.put("checklist.btn-submit", "提交点检");
        DEFAULTS.put("checklist.col-cycle", "周期");
        DEFAULTS.put("checklist.col-item", "点检项目");
        DEFAULTS.put("checklist.col-standard", "点检基准");
        DEFAULTS.put("checklist.info.checker", "点检人");
        DEFAULTS.put("checklist.info.code", "设备编号");
        DEFAULTS.put("checklist.info.device", "设备");
        DEFAULTS.put("checklist.note-prefix", "备注：");
        DEFAULTS.put("checklist.result.abnormal", "存在异常");
        DEFAULTS.put("checklist.result.all-ok", "全部正常");
        DEFAULTS.put("checklist.result.pending", "待检");
        DEFAULTS.put("checklist.submitted", "已提交");
        DEFAULTS.put("checklist.unchecked-hint", "尚有 {0} 项未点检");
        // 来料检验（AstIqcCard，批十九）
        DEFAULTS.put("iqc.info.material", "物料");
        DEFAULTS.put("iqc.info.batch", "批次");
        DEFAULTS.put("iqc.info.supplier", "供应商");
        DEFAULTS.put("iqc.col-item", "检验项目");
        DEFAULTS.put("iqc.col-spec", "规格要求");
        DEFAULTS.put("iqc.col-method", "检验方法");
        DEFAULTS.put("iqc.btn-pass", "合格");
        DEFAULTS.put("iqc.btn-fail", "不合格");
        DEFAULTS.put("iqc.verdict.pending", "待检");
        DEFAULTS.put("iqc.verdict.pass", "合格");
        DEFAULTS.put("iqc.verdict.fail", "不合格");
        DEFAULTS.put("iqc.verdict.concession", "让步接收");
        DEFAULTS.put("iqc.btn-submit", "提交判定");
        DEFAULTS.put("iqc.btn-concession", "让步接收");
        DEFAULTS.put("iqc.untested-hint", "尚有 {0} 项未判定");
        DEFAULTS.put("iqc.submitted", "已提交");
        DEFAULTS.put("formlist.group-title", "{0} {1}");
        DEFAULTS.put("formlist.remove", "删除");
        DEFAULTS.put("masterview.load-error", "数据加载失败：{0}");
        DEFAULTS.put("masterview.load-error-title", "加载失败");
        DEFAULTS.put("masterview.placeholder", "选择左侧条目查看详情");
        DEFAULTS.put("messagebox.button.cancel", "取消");
        DEFAULTS.put("messagebox.button.ok", "确定");
        DEFAULTS.put("messagebox.question.title", "确认");
        DEFAULTS.put("messagebox.title.default", "消息");
        DEFAULTS.put("pagination.go-to", "前往");
        DEFAULTS.put("pagination.page", "页");
        DEFAULTS.put("pagination.total", "共 {0} 条");
        DEFAULTS.put("pareto.accessible.summary", "帕累托图：共 {0} 项，首位 {1} {2}");
        DEFAULTS.put("pareto.legend.count", "频次");
        DEFAULTS.put("pareto.legend.cumulative", "累积%");
        DEFAULTS.put("pie.item", "项目 {0}");
        DEFAULTS.put("pie.percent", "占比");
        DEFAULTS.put("print.preview.close", "关闭");
        DEFAULTS.put("print.preview.next", "下一页");
        DEFAULTS.put("print.preview.page-of", "第 {0} / {1} 页");
        DEFAULTS.put("print.preview.prev", "上一页");
        DEFAULTS.put("print.preview.print", "打印");
        DEFAULTS.put("radar.dimension", "维度 {0}");
        DEFAULTS.put("radar.min.dimensions", "雷达图至少需要 3 个维度");
        DEFAULTS.put("scanfield.accessible.name", "扫码输入：{0}");
        DEFAULTS.put("scheduleboard.col-line", "产线");
        DEFAULTS.put("scheduleboard.line-load", "{0} 单 · 计划 {1}");
        DEFAULTS.put("scheduleboard.qty-fmt", "{0}/{1}");
        DEFAULTS.put("scheduleboard.status.delayed", "延误");
        DEFAULTS.put("scheduleboard.status.done", "已完成");
        DEFAULTS.put("scheduleboard.status.planned", "已排产");
        DEFAULTS.put("scheduleboard.status.running", "执行中");
        DEFAULTS.put("scheduleboard.summary", "共 {0} 单 · 执行中 {1} · 延误 {2} · 已完成 {3}");
        DEFAULTS.put("scatter.size", "大小");
        DEFAULTS.put("select.create", "创建 “{0}”");
        DEFAULTS.put("select.no-match", "无匹配数据");
        DEFAULTS.put("select.remote-loading", "搜索中…");
        DEFAULTS.put("select.selected.count", "已选 {0} 项");
        DEFAULTS.put("select.collapseTags", "收起");
        DEFAULTS.put("select.deselectAll", "取消全选");
        DEFAULTS.put("select.moreTags", "+{0}");
        DEFAULTS.put("select.selectAll", "全选");
        // 批七追加 P2（2026-10-05 AstSkeleton 骨架屏）：无障碍名（键前缀 skeleton.*）
        DEFAULTS.put("skeleton.accessible.name", "加载中");
        DEFAULTS.put("spc.mr.ucl", "MR 上限");
        DEFAULTS.put("spc.mr.value", "移动极差");
        DEFAULTS.put("spc.xbar.lcl", "X̄ 下限");
        DEFAULTS.put("spc.xbar.mean", "子组均值");
        DEFAULTS.put("spc.xbar.r-lcl", "R 下限");
        DEFAULTS.put("spc.xbar.r-ucl", "R 上限");
        DEFAULTS.put("spc.xbar.range", "子组极差");
        DEFAULTS.put("spc.xbar.ucl", "X̄ 上限");
        DEFAULTS.put("spcpage.cap.cp", "Cp");
        DEFAULTS.put("spcpage.cap.cpk", "Cpk");
        DEFAULTS.put("spcpage.cap.mean", "均值 μ");
        DEFAULTS.put("spcpage.cap.sigma", "σ̂");
        DEFAULTS.put("spcpage.cap.violation-ratio", "违规点占比");
        DEFAULTS.put("spcpage.col.desc", "说明");
        DEFAULTS.put("spcpage.col.rule", "规则");
        DEFAULTS.put("spcpage.col.sample", "样本号");
        DEFAULTS.put("spcpage.mode.i", "I");
        DEFAULTS.put("spcpage.mode.imr", "I-MR");
        DEFAULTS.put("spcpage.mode.xbar-r", "X̄-R");
        DEFAULTS.put("spcpage.panel.capability", "过程能力");
        DEFAULTS.put("spcpage.panel.violations", "判异清单");
        DEFAULTS.put("spcpage.rule.mr-ucl", "移动极差超出 MR 上限");
        DEFAULTS.put("spcpage.rule.r-lcl", "子组极差低于 R 下限");
        DEFAULTS.put("spcpage.rule.r-ucl", "子组极差超出 R 上限");
        DEFAULTS.put("spcpage.rule.r1", "单点超出 3σ 控制限");
        DEFAULTS.put("spcpage.rule.r2", "连续 9 点落在中心线同一侧");
        DEFAULTS.put("spcpage.rule.r3", "连续 6 点单调上升或下降");
        DEFAULTS.put("spcpage.rule.r4", "连续 14 点交替上下");
        DEFAULTS.put("spcpage.spec-unset", "未设置");
        DEFAULTS.put("steps.accessible.name", "{0}/{1}");
        DEFAULTS.put("carousel.accessible.name", "{0}/{1}");
        DEFAULTS.put("toollife.btn-replace", "换刀");
        DEFAULTS.put("toollife.minutes", "{0}/{1} 分钟");
        DEFAULTS.put("toollife.status.active", "在用");
        DEFAULTS.put("toollife.status.expired", "到期");
        DEFAULTS.put("toollife.status.replaced", "已换");
        DEFAULTS.put("toollife.status.warning", "临期");
        DEFAULTS.put("toollife.summary", "共 {0} 把 · 在用 {1} · 临期 {2} · 到期 {3} · 已换 {4}");
        DEFAULTS.put("transfer.accessible.name", "{0}/{1}");
        DEFAULTS.put("table.accessible.name", "表格：{0} 行 × {1} 列");
        DEFAULTS.put("table.filter.clear", "清除");
        DEFAULTS.put("table.row-action-col", "操作");
        DEFAULTS.put("tabs.empty", "暂无标签页");
        DEFAULTS.put("tabs.empty-desc", "上方“+”或调用 addTab 添加标签页");
        DEFAULTS.put("carousel.empty", "暂无内容");
        DEFAULTS.put("collapse.empty", "暂无折叠项");
        DEFAULTS.put("table.filter.contains", "包含…");
        DEFAULTS.put("table.filter.title", "筛选");
        DEFAULTS.put("table.paste.rejected", "粘贴被拒绝：第 {0} 行第 {1} 格「{2}」与列「{3}」类型不符");
        DEFAULTS.put("table.paste.unavailable", "粘贴失败：剪贴板内容不可用");
        DEFAULTS.put("table.summary.total", "合计");
        DEFAULTS.put("timepicker.hour", "时");
        DEFAULTS.put("timepicker.minute", "分");
        DEFAULTS.put("timepicker.second", "秒");
        DEFAULTS.put("trace.kind.incoming", "来料");
        DEFAULTS.put("trace.kind.process", "工序");
        DEFAULTS.put("trace.kind.product", "成品");
        DEFAULTS.put("trace.kind.shipment", "出货");
        DEFAULTS.put("trace.kind.suffix", "[{0}]");
        DEFAULTS.put("trace.placeholder", "输入批次号查看谱系");
        DEFAULTS.put("trace.step.unit", "步骤 {0}");
        DEFAULTS.put("trace.timeline.empty", "暂无工序时间线");
        DEFAULTS.put("tour.btn-done", "完成");
        DEFAULTS.put("tour.btn-next", "下一步");
        DEFAULTS.put("tour.btn-prev", "上一步");
        DEFAULTS.put("tour.step-of", "{0}/{1}");
        DEFAULTS.put("transfer.empty", "无数据");
        DEFAULTS.put("transfer.title.left", "列表");
        DEFAULTS.put("transfer.title.right", "已选");
        DEFAULTS.put("transfer.selectAll", "全选");
        DEFAULTS.put("tree-select.filter-hint", "输入关键词过滤");
        DEFAULTS.put("upload.accessible.name", "附件上传：{0} 个条目");
        DEFAULTS.put("upload.canceled", "已取消");
        DEFAULTS.put("upload.clear-completed", "清除已完成");
        DEFAULTS.put("upload.completed", "{0}/{1} 已完成");
        DEFAULTS.put("upload.empty.hint", "拖拽文件到此处，或点击选择");
        DEFAULTS.put("upload.failed", "失败：{0}");
        DEFAULTS.put("upload.failed.default", "传输失败");
        DEFAULTS.put("upload.filter.description", "允许的文件");
        DEFAULTS.put("upload.pick", "选择文件");
        DEFAULTS.put("upload.retry", "重试");
        DEFAULTS.put("upload.waiting", "等待");
        DEFAULTS.put("wafermap.baseline", "基线: {0}");
        DEFAULTS.put("waterfall.cumulative", "累计");
        DEFAULTS.put("waterfall.increment", "增量");
        DEFAULTS.put("wizard.finish", "完成");
        DEFAULTS.put("wizard.next", "下一步");
        DEFAULTS.put("wizard.prev", "上一步");
        DEFAULTS.put("wizard.step.accessible", "向导步骤：{0}");
        DEFAULTS.put("wizard.validation-failed", "校验未通过，请检查当前步骤");
        DEFAULTS.put("woreport.col.defect", "不良");
        DEFAULTS.put("woreport.col.good", "合格");
        DEFAULTS.put("woreport.col.scrap", "报废");
        DEFAULTS.put("woreport.col.station", "工位");
        DEFAULTS.put("woreport.col.team", "班组");
        DEFAULTS.put("woreport.col.time", "时间");
        DEFAULTS.put("woreport.form.defect", "不良数量");
        DEFAULTS.put("woreport.form.good", "合格数量");
        DEFAULTS.put("woreport.form.scrap", "报废数量");
        DEFAULTS.put("woreport.form.station", "工位");
        DEFAULTS.put("woreport.form.submit", "报工");
        DEFAULTS.put("woreport.form.team", "班组");
        DEFAULTS.put("woreport.form.title", "报工录入");
        DEFAULTS.put("woreport.option.placeholder", "待下发");
        DEFAULTS.put("woreport.sum.defect", "累计不良");
        DEFAULTS.put("woreport.sum.good", "累计合格");
        DEFAULTS.put("woreport.sum.scrap", "累计报废");
        DEFAULTS.put("woreport.today.title", "今日报工");
        DEFAULTS.put("woreport.warn-all-zero", "合格/不良/报废不能全为 0");
        DEFAULTS.put("woreport.wo.completed", "已完成");
        DEFAULTS.put("woreport.wo-empty", "未设置工单，请先调用 setWorkOrder");
        DEFAULTS.put("woreport.wo.id", "工单号");
        DEFAULTS.put("woreport.wo.material", "物料");
        DEFAULTS.put("woreport.wo.planned", "计划数");
        DEFAULTS.put("woreport.wo.progress", "完成进度");
        DEFAULTS.put("woreport.wo.title", "工单信息");
        // 批七 P1 AstShellPage 工作台壳（2026-10-05）
        DEFAULTS.put("shell.collapse", "折叠侧栏");
        DEFAULTS.put("shell.expand", "展开侧栏");
        DEFAULTS.put("shell.title.default", "中后台工作台");
        // ---- W15-T7 交付面：demo 实景新键（T1-T5 组件一景）----
        DEFAULTS.put("demo.image.w15-state", "加载状态：{0}");
        DEFAULTS.put("demo.image.w15-good", "加载可用图（setSource）");
        DEFAULTS.put("demo.image.w15-bad", "加载坏图（失败→占位）");
        DEFAULTS.put("demo.image.w15-preview", "预览开关");
        DEFAULTS.put("demo.image.w15-tip", "W15-T2 实景：setSource(URL) 后台 worker 只跑读取、回填全经 invokeLater 路由（三态回调恒 EDT）——慢源代次不匹配即 EDT 丢弃；失败落 setErrorPlaceholder 占位 + FAILED 回调；预览开关 false 后点击图片不开预览窗（默认 true 零变化）。素材为本地临时文件（不触网）");
        DEFAULTS.put("demo.timeline.w15-a", "09:00 站会");
        DEFAULTS.put("demo.timeline.w15-b", "10:30 代码评审");
        DEFAULTS.put("demo.timeline.w15-c", "11:45 构建发布");
        DEFAULTS.put("demo.timeline.w15-updated", "10:32 评审通过（已更新）");
        DEFAULTS.put("demo.timeline.w15-echo", "条目数：{0}");
        DEFAULTS.put("demo.timeline.w15-update", "更新第 2 项（setItem）");
        DEFAULTS.put("demo.timeline.w15-clear", "清空（clearItems）");
        DEFAULTS.put("demo.timeline.w15-empty", "空表 setItems（容空）");
        DEFAULTS.put("demo.timeline.w15-restore", "恢复 3 项（非空 setItems）");
        DEFAULTS.put("demo.timeline.w15-section", "单项更新与清空（W15-T1）");
        DEFAULTS.put("demo.timeline.w15-tip", "W15-T1 实景：setItem(位, 新项) 只换槽位不整表重建（高按 token 重算）；clearItems 全清；setItems(空表) 契约变化——原「空表 IAE」放开为等效清空（行为变化见 CHANGELOG），构造器仍要求非空起步；null/含 null 元素仍 IAE");
        DEFAULTS.put("demo.collapse.w15-title", "懒加载详情（内容后装）");
        DEFAULTS.put("demo.collapse.w15-placeholder", "占位：内容尚未加载（项高按此定格）");
        DEFAULTS.put("demo.collapse.w15-line-a", "装回内容行甲：refreshItem 后按新内容重测项高");
        DEFAULTS.put("demo.collapse.w15-line-b", "装回内容行乙：与构造同式钳 40 下限");
        DEFAULTS.put("demo.collapse.w15-load", "模拟懒加载装回（refreshItem）");
        DEFAULTS.put("demo.collapse.w15-tip", "W15-T1 实景：refreshItem(位) 按内容现测项高——项高构造期定格，异步装回内容的场景装完后调用一次即可；越界 IOOBE");
        DEFAULTS.put("demo.statistic.w15-label", "秒");
        DEFAULTS.put("demo.statistic.w15-idle", "待启动：startCountdown(5) 秒起步 5 每秒递减");
        DEFAULTS.put("demo.statistic.w15-running", "倒计时中……每秒递减一格");
        DEFAULTS.put("demo.statistic.w15-stopped", "已中途停止，冻结在 {0}");
        DEFAULTS.put("demo.statistic.w15-finish", "onFinish 已触发（至 0 恰一次）");
        DEFAULTS.put("demo.statistic.w15-start", "开始倒计时（startCountdown 5）");
        DEFAULTS.put("demo.statistic.w15-stop", "中途停止（stopCountdown）");
        DEFAULTS.put("demo.statistic.w15-section", "倒计时（W15-T1）");
        DEFAULTS.put("demo.statistic.w15-tip", "W15-T1 实景：startCountdown(秒) 整数秒起步递减（Timer 每秒一拍经 setValue 通道滚动入格）；stopCountdown 中途停冻结值不触发回调；setOnFinish 单槽回调至 0 恰一次（重复 start 停旧表重起步；seconds=0 立即落 0 并触发）");
        DEFAULTS.put("demo.markdown.w15-seed", "**流式追加**示例：先点「追加分片」看增量合入，再点文内 [使用手册](https://example.com/manual) 看链接回调。\n\n- 文档对象身份恒定不重建\n- 已渲染样式全保留");
        DEFAULTS.put("demo.markdown.w15-chunks", "\n\n- 分片甲：增量合入——块结构等价求最长稳定前缀，已有区间不重画|\n\n- 分片乙：跨围栏流式 ```java\nSystem.out.println(\"hi\");\n``` 也能收敛（围栏行不进正文）|\n\n> 分片丙：引用块续写，装饰区间按块归属重派生");
        DEFAULTS.put("demo.markdown.w15-append", "追加分片（appendMarkdown）");
        DEFAULTS.put("demo.markdown.w15-link-echo", "点击文内「使用手册」链接试回调");
        DEFAULTS.put("demo.markdown.w15-link-hit", "链接回调收到：{0}");
        DEFAULTS.put("demo.markdown.w15-tip", "W15-T2 实景：appendMarkdown(分片) 增量合入（文档对象身份恒定不重建）；addLinkListener 收链接文本（URL 不入模型）；空分片/null no-op");
        DEFAULTS.put("demo.progress.w15-style", "样式循环（显式色/渐变/派生）");
        DEFAULTS.put("demo.progress.w15-stroke", "描边 6↔12（setStrokeWidth）");
        DEFAULTS.put("demo.progress.w15-format", "文案格式化开关（setFormat）");
        DEFAULTS.put("demo.progress.w15-tip", "W15-T4 实景：setColor/setColorStops 显式覆盖优先于主题派生（跨主题切换持续优先、null 清除回落）；优先级 stops > color > 派生；setStrokeWidth 描边宽（默认 6 零变化）；setFormat 文案槽（IntFunction 全责，null 回落内建）");
        DEFAULTS.put("demo.circular.w15-show", "环心文字开关（setShowText）");
        DEFAULTS.put("demo.circular.w15-success", "Status.SUCCESS");
        DEFAULTS.put("demo.circular.w15-exception", "Status.EXCEPTION");
        DEFAULTS.put("demo.circular.w15-revert", "回落主色（setStatus null）");
        DEFAULTS.put("demo.circular.w15-tip", "W15-T4 实景：setShowText 环心文字开关（默认 false 零变化）；setStatus(SUCCESS/EXCEPTION) 语义 token 派生弧色（双主题对轨道 ≥3:1）；setStatus(null) 回落主色派生；setFormat 文案槽");
        DEFAULTS.put("demo.alarm.w15-idle", "读回：待操作（点下方按钮读 getAlarm/getAlarms/isAcknowledged）");
        DEFAULTS.put("demo.alarm.w15-read-one", "getAlarm 读首条");
        DEFAULTS.put("demo.alarm.w15-missing", "getAlarm 返回 null（不存在 id）");
        DEFAULTS.put("demo.alarm.w15-one", "getAlarm({0,number,#}) → level={1} acknowledged={2}");
        DEFAULTS.put("demo.alarm.w15-read-all", "getAlarms 计数");
        DEFAULTS.put("demo.alarm.w15-all", "getAlarms() 快照 {0} 条（排序视图行序）");
        DEFAULTS.put("demo.alarm.w15-read-ack", "isAcknowledged 首条");
        DEFAULTS.put("demo.alarm.w15-ack", "isAcknowledged(首条) = {0}（先在行右缘「确认」再试）");
        DEFAULTS.put("demo.alarm.w15-tip", "W15-T1 读回三件：getAlarms 排序视图快照（防御性副本）、getAlarm 全字段（不存在 null）、isAcknowledged（不存在 false）");
        DEFAULTS.put("demo.typewriter.w15-idle", "打字中……试 stop（保留已打）/ finishNow（立即全文）");
        DEFAULTS.put("demo.typewriter.w15-done", "完成回调已触发（恰一次）");
        DEFAULTS.put("demo.typewriter.w15-stopped", "已 stop：已打文字保留、完成回调不触发（可重播或 finishNow 收尾）");
        DEFAULTS.put("demo.typewriter.w15-text", "（W15 stop/finishNow 演示文本）打字机逐字上屏：途中 stop 保留已打文字且不触发完成回调；finishNow 立即全文并触发一次完成回调；complete() 既有语义不变。");
        DEFAULTS.put("demo.typewriter.w15-replay", "重播（typeAll 慢拍）");
        DEFAULTS.put("demo.typewriter.w15-stop", "stop()");
        DEFAULTS.put("demo.typewriter.w15-finish", "finishNow()");
        DEFAULTS.put("demo.typewriter.w15-section", "stop / finishNow（W15-T2）");
        DEFAULTS.put("demo.model-status.w15-custom", "ERROR+自定义文案（setState 两参）");
        DEFAULTS.put("demo.model-status.w15-msg", "网络超时：代理不可达，请检查后重试");
        DEFAULTS.put("demo.model-status.w15-clear", "清除错误文案（setErrorMessage null）");
        DEFAULTS.put("demo.model-status.w15-hint", "「已取消」按钮随 CANCELLED 枚举自动出现（State.values() 派生）");
        DEFAULTS.put("demo.chatlist.w15-link-msg", "顺便一提：完整用法见 [产品手册](https://example.com/manual)（点链接试列表级回调）。");
        DEFAULTS.put("demo.chatlist.w15-link-echo", "点击助手气泡内链接试回调");
        DEFAULTS.put("demo.chatlist.w15-link-hit", "链接回调收到：{0}");
        DEFAULTS.put("demo.chatlist.w15-scroll", "贴底（scrollToBottom）");
        DEFAULTS.put("demo.chatlist.w15-remove", "删末条（removeLastMessage）");
        DEFAULTS.put("demo.chatlist.w15-thinking", "思考行开关（setThinking）");
        DEFAULTS.put("demo.chatlist.w15-auto", "贴底跟随");
        DEFAULTS.put("demo.chatlist.w15-tip", "W15-T2 五件：scrollToBottom 显式贴底；setAutoScroll 贴底跟随开关（默认 true，距底 40px 阈值带内跟随）；removeLastMessage 删末条（空表 no-op）；setThinking 独立思考行不占消息计数；addLinkListener 收链接文本");
        DEFAULTS.put("demo.watermark.w15-host", "保密文档卡");
        DEFAULTS.put("demo.watermark.w15-line-1", "内部资料 · 请勿外传");
        DEFAULTS.put("demo.watermark.w15-line-2", "审阅后自行销毁");
        DEFAULTS.put("demo.watermark.w15-text", "保密 · 张三");
        DEFAULTS.put("demo.watermark.w15-line-b", "2026-11-17 复核");
        DEFAULTS.put("demo.watermark.w15-toggle", "水印显隐（setWatermarkVisible）");
        DEFAULTS.put("demo.watermark.w15-lines", "两行文案（setText 多参）");
        DEFAULTS.put("demo.watermark.w15-tip", "W15-T3 实景：setWatermarkVisible(false) 整件不绘水印（内容照常）；setText(String...) 多行（换行连接）；isPaintingOrigin()={0}——子区脏区提升为整件重绘（滚动容器内水印不漂移）");
        DEFAULTS.put("demo.advint.sb-title", "全局滚动条主题（W15-T5 ScrollBarUI）");
        DEFAULTS.put("demo.advint.sb-tip", "installGlobally 只影响之后新建的滚动条（既有实例不追溯）；restore 现场回退（未安装态 no-op）。点安装后看下方新建滚动容器的细条样式，点恢复后重建回默认");
        DEFAULTS.put("demo.advint.sb-install", "全局安装细滚动条（installGlobally）");
        DEFAULTS.put("demo.advint.sb-restore", "恢复默认（restore）");
        DEFAULTS.put("demo.advint.sb-holder-init", "（点击上方按钮在此新建滚动容器）");
        DEFAULTS.put("demo.advint.sb-text", "全局滚动条演示文本（可滚动）\n第一行：安装后新建的滚动条走 AstScrollBarUI 细条圆角样式。\n第二行：restore 后新建的滚动条回到原 UI（如 Metal）。\n第三行：既有实例不追溯——安装前已存在的滚动条不变。\n第四行：restore 在未安装态是幂等 no-op。\n第五行：UIManager 键 = JScrollBar.UIClassID（ScrollBarUI）。\n第六行：再点一次安装会保留首次现场（幂等重入）。\n第七行：本行帮助撑出滚动高度。\n第八行：继续滚动观察 thumb 形态。\n第九行：演练完成可点恢复对比。");
        DEFAULTS.put("demo.ellipsis.w15-text", "超长工序描述 WO-2609-031-CNC-04（W15 字体前景基准演示用长文本）");
        DEFAULTS.put("demo.ellipsis.w15-echo", "首选高：{0}px");
        DEFAULTS.put("demo.ellipsis.w15-font", "大字号基准（setFont）");
        DEFAULTS.put("demo.ellipsis.w15-fg", "前景紫↔清除（setForeground null）");
        DEFAULTS.put("demo.ellipsis.w15-tip", "W15-T3 实景：setFont/setForeground 作度量与绘制基准（主题切换保留用户基准）；null 清除回落主题 token；回显行随首选高变化");
        DEFAULTS.put("demo.icon.w15-section", "跟随主题色（W15-T3）");
        DEFAULTS.put("demo.icon.w15-fixed", "显式色恒定");
        DEFAULTS.put("demo.icon.w15-follow", "setColor(null) 跟随");
        DEFAULTS.put("demo.icon.w15-follow-echo", "null=跟随主题（切亮/暗主题自动换色）");
        DEFAULTS.put("demo.icon.w15-theme", "setThemeColor()（等效口）");
        DEFAULTS.put("demo.icon.w15-pin", "固定红（setColor）");
        DEFAULTS.put("demo.icon.w15-hint", "一参便捷构造器是构造时刻主题色快照不跟随——跟随须显式 setColor(null)/setThemeColor()");
        DEFAULTS.put("demo.styled-label.w15-text", "富文本标签字体前景基准（W15-T3）");
        DEFAULTS.put("demo.styled-label.w15-echo", "首选高：{0}px");
        DEFAULTS.put("demo.styled-label.w15-font", "大字号基准（setFont）");
        DEFAULTS.put("demo.styled-label.w15-fg", "前景蓝↔清除（setForeground null）");
        DEFAULTS.put("demo.styled-label.w15-tip", "W15-T3 实景：setFont/setForeground 作基准（原主题切换强制重置解除——用户基准保留）；null 清除回落");
        DEFAULTS.put("demo.card.w15-title", "自定义头部与内边距（W15-T3）");
        DEFAULTS.put("demo.card.w15-header", "自定义头部开关（setHeader）");
        DEFAULTS.put("demo.card.w15-header-text", "头部已接管标题栏");
        DEFAULTS.put("demo.card.w15-header-on", "getHeader() 非 null（内置标题不绘、操作区让位）");
        DEFAULTS.put("demo.card.w15-header-off", "getHeader() 为 null（默认标题栏）");
        DEFAULTS.put("demo.card.w15-pad", "内边距 24↔清除（setBodyPadding）");
        DEFAULTS.put("demo.card.w15-tip", "W15-T3 实景：setHeader 占满 48px 标题栏区（null 摘除恢复）；setBodyPadding 档位/逐边双口，null 清除回落主题档——双 overload 裸传 null 编译歧义，须显式转型 (Insets) null");
        DEFAULTS.put("demo.container.w15-collapse", "折叠/展开侧栏（setAsideCollapsed）");
        DEFAULTS.put("demo.container.w15-echo", "isAsideCollapsed = {0}");
        DEFAULTS.put("demo.container.w15-tip", "W15-T3 实景：setAsideCollapsed(true) 侧栏槽隐藏、主区吸收其宽（ASIDE_W 220）；恢复复位侧栏宽");
        DEFAULTS.put("demo.layout.s5-title", "Section 写口与容器折叠（W15-T3）");
        DEFAULTS.put("demo.layout.s5-desc", "setTitle/setDescription 运行时改写（标题实写重排/说明行 null 隐藏首选高回落）；Split 折叠族与首显比例；Container aside 折叠");
        DEFAULTS.put("demo.layout.w15-target-title", "部署检查单");
        DEFAULTS.put("demo.layout.w15-target-desc", "构建期说明行（写口演示前原样）");
        DEFAULTS.put("demo.layout.w15-target-body", "区块正文：标题与说明可随时 setTitle/setDescription 改写。");
        DEFAULTS.put("demo.layout.w15-set-title", "改标题（setTitle）");
        DEFAULTS.put("demo.layout.w15-title-new", "部署检查单（已改写 v2）");
        DEFAULTS.put("demo.layout.w15-set-desc", "改说明（setDescription）");
        DEFAULTS.put("demo.layout.w15-desc-new", "说明行已改写：传 null 可隐藏并回落首选高");
        DEFAULTS.put("demo.layout.w15-clear-desc", "清说明（setDescription null）");
        DEFAULTS.put("demo.layout.w15-split-echo", "isCollapsed={0} getInitialRatio={1}");
        DEFAULTS.put("demo.layout.w15-fold-first", "折叠/展开左栏（setFirstCollapsed）");
        DEFAULTS.put("demo.layout.w15-aside-collapse", "折叠/展开侧栏（setAsideCollapsed）");
        DEFAULTS.put("demo.layout.w15-aside-echo", "isAsideCollapsed={0}");
        DEFAULTS.put("demo.gauge.w15-echo", "首选尺寸：{0}×{1}");
        DEFAULTS.put("demo.gauge.w15-size", "表盘 300×260（setGaugeSize）");
        DEFAULTS.put("demo.gauge.w15-reset", "复位（setPreferredSize null）");
        DEFAULTS.put("demo.gauge.w15-unit", "单位+两位小数开关");
        DEFAULTS.put("demo.gauge.w15-tip", "W15-T4 实景：setGaugeSize 直写 preferredSize 客户属性（坑②修正后 getPreferredSize 尊重客户属性——原写死 200×180 静默失效，行为修正见 CHANGELOG）；setPreferredSize(null) 回落 200×180；setDecimals(-1=auto)/setUnit 改中心文案（设 setValueFormatter 时 formatter 全责）");
        DEFAULTS.put("demo.chart.gantt.w15-none", "未选中（getSelectedBar = -1）");
        DEFAULTS.put("demo.chart.gantt.w15-select", "选中条 2（setSelectedBar）");
        DEFAULTS.put("demo.chart.gantt.w15-sel", "selectedBar={0} bounds=({1},{2} {3}×{4})");
        DEFAULTS.put("demo.chart.gantt.w15-clear", "清除选择");
        DEFAULTS.put("demo.chart.gantt.w15-scroll", "滚动到末条（scrollToBar）");
        DEFAULTS.put("demo.chart.gantt.w15-range", "收窄/回全时间窗（setTimeRange）");
        DEFAULTS.put("demo.chart.gantt.w15-tip", "W15-T5 实景：索引=行优先展平（-1 清除、越界 IOOBE）；选中环 focusRing 外扩 3px；getBarBounds 组件坐标可视矩形；scrollToBar 经视口滚动（无视口 no-op）；setTimeRange 显式窗口原样使用（不加 ±5% 边距）、越窗裁剪；无清除口——重设即回全窗");

        // ---- W16-T5：图表轴与状态控制收尾（demo 实景 14 场景） ----
        DEFAULTS.put("demo.chart.w16", "W16 实景");
        DEFAULTS.put("demo.chart.bar.w16-range", "钉死值域 0..50（setYRange）");
        DEFAULTS.put("demo.chart.bar.w16-auto", "恢复派生（setAutoRange）");
        DEFAULTS.put("demo.chart.bar.w16-echo", "值域 {0}");
        DEFAULTS.put("demo.chart.line.w16-pin-x", "钉死 X 域 [4,9)（setXRange）");
        DEFAULTS.put("demo.chart.line.w16-pin-y", "钉死 Y 域 [0,150]（setYRange）");
        DEFAULTS.put("demo.chart.line.w16-echo", "X={0} · Y={1}");
        DEFAULTS.put("demo.chart.line.w16-hint", "钉死随实例生命周期持续（本波无解除口——恢复 auto 派生请新建实例）；X 域为 dataZoom 分数基准");
        DEFAULTS.put("demo.chart.scatter.w16-pin-x", "钉死 X 域 [5,40]（setXRange）");
        DEFAULTS.put("demo.chart.scatter.w16-pin-y", "钉死 Y 域 [0,60]（setYRange）");
        DEFAULTS.put("demo.chart.scatter.w16-echo", "X={0} · Y={1}");
        DEFAULTS.put("demo.chart.scatter.w16-append", "追加点（appendPoint）");
        DEFAULTS.put("demo.chart.scatter.w16-append-echo", "系列 A 点数={0}");
        DEFAULTS.put("demo.chart.scatter.w16-visible", "系列 A 显隐（setXYSeriesVisible）");
        DEFAULTS.put("demo.chart.pie.w16-hide", "隐藏切片 A（setSliceVisible）");
        DEFAULTS.put("demo.chart.pie.w16-hide-echo", "切片 A 可见={0}");
        DEFAULTS.put("demo.chart.pie.w16-highlight", "持久高亮 C（setHighlightedSlice）");
        DEFAULTS.put("demo.chart.pie.w16-highlight-echo", "高亮={0}");
        DEFAULTS.put("demo.chart.pie.w16-hint", "高亮优先于 hover——悬停其他切片时 C 仍保持外扩；隐藏唯一可见切片被静默忽略（至少一个可见守卫）");
        DEFAULTS.put("demo.chart.control.w16-fixed", "固定限 12.72/12.86/12.58");
        DEFAULTS.put("demo.chart.control.w16-fixed-echo", "控制限 CL={0} UCL={1} LCL={2}");
        DEFAULTS.put("demo.chart.control.w16-append", "追加样本 12.65（appendSample）");
        DEFAULTS.put("demo.chart.control.w16-viol-echo", "违例点={0}");
        DEFAULTS.put("demo.chart.control.w16-hint", "σ=(UCL−CL)/3 反推；固定限不随 appendSample 滚动重算（限固定、数据滚动）；违例快照仅 appendSample/setSamples 派发");
        DEFAULTS.put("demo.chart.candle.w16-append", "追加 K 线（append）");
        DEFAULTS.put("demo.chart.candle.w16-remove", "移除最旧（removeOldest）");
        DEFAULTS.put("demo.chart.candle.w16-echo", "K 线 {0} 根 · 类目 {1} 个（两列表同步耦合）");
        DEFAULTS.put("demo.chart.funnel.w16-palette", "组件级色板覆写（setPalette）");
        DEFAULTS.put("demo.chart.funnel.w16-echo", "覆写生效={0}");
        DEFAULTS.put("demo.chart.radar.w16-dim", "分维锁定 dim0=60（setMax(int,double)）");
        DEFAULTS.put("demo.chart.radar.w16-dim-clear", "清除分维（clearMax(int)）");
        DEFAULTS.put("demo.chart.radar.w16-echo", "dim0 上界={0}（其余维走全局 100）");
        DEFAULTS.put("demo.chart.sankey.w16-add", "追加节点+连线（自动重排）");
        DEFAULTS.put("demo.chart.sankey.w16-refresh", "手动重排（refresh）");
        DEFAULTS.put("demo.chart.sankey.w16-new-node", "储能{0}");
        DEFAULTS.put("demo.chart.sankey.w16-echo", "节点 {0} · 连线 {1}（数据变更自动重排——合并去抖）");
        DEFAULTS.put("demo.chart.sparkline.w16-range", "固定域 [2,10]（setValueRange）");
        DEFAULTS.put("demo.chart.sparkline.w16-echo", "固定域生效={0}（BAR 零基线钳画布·越界值钳缘）");
        DEFAULTS.put("demo.chart.heatmap.w16-range", "固定域 [0,24]（setValueRange）");
        DEFAULTS.put("demo.chart.heatmap.w16-fmt", "格式化（setValueFormatter）");
        DEFAULTS.put("demo.chart.heatmap.w16-fmt-echo", "formatter={0}");
        DEFAULTS.put("demo.chart.heatmap.w16-fmt-val", "值 {0}");
        DEFAULTS.put("demo.chart.heatmap.w16-hint", "固定域驱动着色+色条标注同源；formatter 作用 hover tooltip+色条两处");
        DEFAULTS.put("demo.chart.treemap.w16-echo", "当前={0} · 路径={1} · 可上钻={2}");
        DEFAULTS.put("demo.qrcode.w16-echo", "requiredVersion：url 39B·M=v{0} · SN·H=v{1} · 2953B·M={2}（−1=超容量；canEncode 恒按 L 档判定为 true——2953B·L 恰容 v40）");
        DEFAULTS.put("demo.chart.box.w16-from", "fromSamples 换样本组（Tukey+1.5·IQR）");
        DEFAULTS.put("demo.chart.box.w16-echo", "9 样本 → 自动异常点 {0} 个（须尖取栅栏内极值）");
        DEFAULTS.put("demo.chart.box.w16-group", "样本组 W16");
        DEFAULTS.put("demo.chart.box.w16-hint", "fromSamples：样本升序排序后 Tukey hinges 四分位压缩为五数，越 1.5·IQR 栅栏样本自动成异常点");

        // ---- W17-T7：composite 域收尾（demo 实景 17 场景） ----
        DEFAULTS.put("demo.w17", "W17 实景");
        DEFAULTS.put("demo.w17.mv.echo-init", "回调回显：—");
        DEFAULTS.put("demo.w17.mv.echo-sel", "回调收 {0}（点击/键盘/程序三路统一）");
        DEFAULTS.put("demo.w17.mv.echo-cleared", "回调收 null（清选）");
        DEFAULTS.put("demo.w17.mv.add", "追加行（addMasterRow）");
        DEFAULTS.put("demo.w17.mv.update", "更新选中行（updateMasterRow）");
        DEFAULTS.put("demo.w17.mv.remove", "删除追加行（removeMasterRow）");
        DEFAULTS.put("demo.w17.mv.loading", "加载态 0.9s（setLoading）");
        DEFAULTS.put("demo.w17.mv.refresh", "强制刷新详情（refreshDetail）");
        DEFAULTS.put("demo.w17.mv.echo-added", "已追加 {0} · 视图 {1} 行");
        DEFAULTS.put("demo.w17.mv.echo-updated", "已更新 {0}（选中行详情即时重渲染）");
        DEFAULTS.put("demo.w17.mv.echo-removed", "已删第 {0} 行 · 视图剩 {1} 行");
        DEFAULTS.put("demo.w17.mv.echo-refreshed", "详情已重走 renderer（不触发选择回调）");
        DEFAULTS.put("demo.w17.mv.echo-loader", "loader 模式下不可用（内存全量不在档）");
        DEFAULTS.put("demo.w17.mv.echo-no-sel", "先选中一行");
        DEFAULTS.put("demo.w17.mv.echo-remove-base", "预置 12 行不在删除范围（先追加再删）");
        DEFAULTS.put("demo.w17.crud.echo-init", "回显：—");
        DEFAULTS.put("demo.w17.crud.echo-loaded", "装载成功 ×{0}（setOnLoaded）");
        DEFAULTS.put("demo.w17.crud.echo-error", "装载失败：{0}（setOnLoadError）");
        DEFAULTS.put("demo.w17.crud.row-action", "详情");
        DEFAULTS.put("demo.w17.crud.echo-action", "行级操作「{0}」@ 行 {1}（物料 {2}）");
        DEFAULTS.put("demo.w17.crud.fill", "回填筛选（setFilterValues）");
        DEFAULTS.put("demo.w17.crud.echo-filled", "已回填 名称/类型 → 页号回 1 重载");
        DEFAULTS.put("demo.w17.crud.reset", "筛选复位（resetFilter）");
        DEFAULTS.put("demo.w17.crud.echo-reset", "筛选已复位回默认");
        DEFAULTS.put("demo.w17.crud.bar", "筛选条读回（getFilterBar）");
        DEFAULTS.put("demo.w17.crud.echo-bar", "筛选条参数 {0} 项（与内部同源实例）");
        DEFAULTS.put("demo.w17.crud.loading", "加载态 0.9s（setLoading）");
        DEFAULTS.put("demo.w17.sb.remove", "移除末单（removeOrder）");
        DEFAULTS.put("demo.w17.sb.loading", "加载态 0.9s（setLoading）");
        DEFAULTS.put("demo.w17.sb.echo-remove", "已移除 {0} · 剩 {1} 单");
        DEFAULTS.put("demo.w17.sb.echo-empty", "板内无单——removeOrder 未命中 no-op");
        DEFAULTS.put("demo.w17.sb.echo-loading", "行区骨架 0.9s（统计头不遮）");
        DEFAULTS.put("demo.w17.approval.add", "追加记录（addRecord）");
        DEFAULTS.put("demo.w17.approval.draft", "预填意见（setComment）");
        DEFAULTS.put("demo.w17.approval.draft-text", "请核对工时与数量后通过");
        DEFAULTS.put("demo.w17.approval.echo-add", "记录 {0} 条（时间线同步渲染）");
        DEFAULTS.put("demo.w17.approval.echo-draft", "意见框已预填草稿");
        DEFAULTS.put("demo.w17.checklist.load", "回显结果（loadResults）");
        DEFAULTS.put("demo.w17.checklist.ro", "只读");
        DEFAULTS.put("demo.w17.checklist.echo-judged", "判定：{0} → {1}");
        DEFAULTS.put("demo.w17.checklist.echo-load", "回显生效={0}（submitted 拒 / readOnly 不拒 / 不触发判定回调）");
        DEFAULTS.put("demo.w17.checklist.echo-ro-on", "只读开：判定/备注/提交全拒（submitted 两态均拒）");
        DEFAULTS.put("demo.w17.checklist.echo-ro-off", "只读关：恢复可写");
        DEFAULTS.put("demo.w17.desccard.btn", "编辑钮");
        DEFAULTS.put("demo.w17.desccard.guard", "保存拦截");
        DEFAULTS.put("demo.w17.desccard.echo-btn-on", "编辑钮复显");
        DEFAULTS.put("demo.w17.desccard.echo-btn-off", "编辑钮隐藏（setEditing 程序通道仍可进编辑）");
        DEFAULTS.put("demo.w17.desccard.echo-guard-on", "拦截开：位置清空保存被拒（校验过后触发）");
        DEFAULTS.put("demo.w17.desccard.echo-guard-off", "拦截清除（保存直通）");
        DEFAULTS.put("demo.w17.desccard.echo-blocked", "拦截生效：保存被拒（保持编辑态、onSaved 不发）");
        DEFAULTS.put("demo.w17.iqc.fill", "整态灌入（setResults）");
        DEFAULTS.put("demo.w17.iqc.reopen", "撤销提交锁（reopen）");
        DEFAULTS.put("demo.w17.iqc.title", "运行时改题（setTitle）");
        DEFAULTS.put("demo.w17.iqc.ro", "只读");
        DEFAULTS.put("demo.w17.iqc.echo-judged", "判定：{0} → {1}");
        DEFAULTS.put("demo.w17.iqc.echo-fill", "已灌 PASS/FAIL/UNTESTED · 让步开 · 未提交");
        DEFAULTS.put("demo.w17.iqc.echo-reopen", "reopen={0}（只撤锁不改数据；未提交 no-op=false）");
        DEFAULTS.put("demo.w17.iqc.echo-title", "标题已更新 ×{0}");
        DEFAULTS.put("demo.w17.iqc.echo-ro-on", "只读开：判定/让步/提交全拒（reopen 不撤只读）");
        DEFAULTS.put("demo.w17.iqc.echo-ro-off", "只读关：恢复可写");
        DEFAULTS.put("demo.w17.kpi.remove", "移除「不良率」卡（removeKpi）");
        DEFAULTS.put("demo.w17.kpi.loading", "加载态 0.9s（setLoading）");
        DEFAULTS.put("demo.w17.kpi.echo-remove", "剩余 {0} 卡（未命中 no-op）");
        DEFAULTS.put("demo.w17.kpi.echo-loading", "骨架铺满 0.9s（显式 setLoading(false) 退出）");
        DEFAULTS.put("demo.w17.record.add", "追加记录（addRecord）");
        DEFAULTS.put("demo.w17.record.remove", "移除末条追加（removeRecord）");
        DEFAULTS.put("demo.w17.record.add-title", "AGV 补位车 {0}");
        DEFAULTS.put("demo.w17.record.add-tag", "运行中");
        DEFAULTS.put("demo.w17.record.add-desc", "W17 增量追加 · 站外待命");
        DEFAULTS.put("demo.w17.record.echo-click", "行点击：{0}");
        DEFAULTS.put("demo.w17.record.echo-checked", "勾选：{0} → {1}");
        DEFAULTS.put("demo.w17.record.echo-add", "已追加「{0}」");
        DEFAULTS.put("demo.w17.record.echo-remove", "已移除「{0}」");
        DEFAULTS.put("demo.w17.record.echo-remove-none", "无追加可移除（未命中 no-op）");
        DEFAULTS.put("demo.w17.section.title", "改题（setTitle）");
        DEFAULTS.put("demo.w17.section.new-title", "产能统计 · 实时");
        DEFAULTS.put("demo.w17.section.echo-tab", "页签 {0} → {1}（三入口单点）");
        DEFAULTS.put("demo.w17.section.echo-collapse", "折叠={0}（程序/折叠钮同路）");
        DEFAULTS.put("demo.w17.section.echo-title", "标题=「{0}」");
        DEFAULTS.put("demo.w17.shell.add", "追加页（addPage）");
        DEFAULTS.put("demo.w17.shell.remove", "摘除页（removePage）");
        DEFAULTS.put("demo.w17.shell.extra", "页头操作区（setPageExtra）");
        DEFAULTS.put("demo.w17.shell.page-title", "周报表");
        DEFAULTS.put("demo.w17.shell.page-content", "周报页内容示意");
        DEFAULTS.put("demo.w17.shell.extra-btn", "导出");
        DEFAULTS.put("demo.w17.shell.echo-add", "prod.weekly 已挂「生产」组（页卡重建、当前页保持）");
        DEFAULTS.put("demo.w17.shell.echo-dup", "已存在（重复 id IAE——demo 自查跳过）");
        DEFAULTS.put("demo.w17.shell.echo-remove", "已摘除 prod.weekly 及其子树");
        DEFAULTS.put("demo.w17.shell.echo-remove-none", "不存在（未知 id IAE——demo 自查跳过）");
        DEFAULTS.put("demo.w17.shell.echo-extra", "dash.overview 页头已挂「导出」钮（重建后存活）");
        DEFAULTS.put("demo.w17.shell.echo-extra-clear", "附加区已清除（extra=null）");
        DEFAULTS.put("demo.w17.tool.add", "追加刀具（addTool）");
        DEFAULTS.put("demo.w17.tool.find", "查刀 T03（findTool）");
        DEFAULTS.put("demo.w17.tool.guard", "换刀守卫");
        DEFAULTS.put("demo.w17.tool.ro", "只读");
        DEFAULTS.put("demo.w17.tool.loading", "加载态 0.9s");
        DEFAULTS.put("demo.w17.tool.name", "φ20 精镗刀");
        DEFAULTS.put("demo.w17.tool.echo-click", "行点击：{0}");
        DEFAULTS.put("demo.w17.tool.echo-add", "已追加 {0} · 共 {1} 刀");
        DEFAULTS.put("demo.w17.tool.echo-find", "findTool(T03)={0} · 站 {1}");
        DEFAULTS.put("demo.w17.tool.echo-find-none", "未命中 → null");
        DEFAULTS.put("demo.w17.tool.echo-guard-on", "守卫开：T03 换刀被拒（readOnly 先拒、守卫仅可写态咨询）");
        DEFAULTS.put("demo.w17.tool.echo-guard-off", "守卫清除（换刀直通）");
        DEFAULTS.put("demo.w17.tool.echo-guard-block", "守卫拦截：{0} 换刀被拒（状态/统计/回调均不动）");
        DEFAULTS.put("demo.w17.tool.echo-ro-on", "只读开：流转/用量拒；setTools/addTool 预灌不拒");
        DEFAULTS.put("demo.w17.tool.echo-ro-off", "只读关：恢复可写");
        DEFAULTS.put("demo.w17.tool.echo-loading", "行区骨架 0.9s（统计头不遮）");
        DEFAULTS.put("demo.w17.trace.sel", "选中批号（setSelected）");
        DEFAULTS.put("demo.w17.trace.locate", "定位滚动（selectLot）");
        DEFAULTS.put("demo.w17.trace.clear", "清空谱系（clearTrace）");
        DEFAULTS.put("demo.w17.trace.restore", "重灌谱系（setTrace）");
        DEFAULTS.put("demo.w17.trace.rich", "富时间线（setTimelineItems）");
        DEFAULTS.put("demo.w17.trace.loading", "加载态 0.9s");
        DEFAULTS.put("demo.w17.trace.t1", "来料检验合格（A356 铝锭）");
        DEFAULTS.put("demo.w17.trace.t2", "毛坯粗加工完成（缸体毛坯）");
        DEFAULTS.put("demo.w17.trace.t3", "成品下线入库（V6 缸体）");
        DEFAULTS.put("demo.w17.trace.echo-sel", "已选中 RM-2610-012（轮询回显同步）");
        DEFAULTS.put("demo.w17.trace.echo-locate", "已定位 SF-2610-044（祖先链展开+滚动）");
        DEFAULTS.put("demo.w17.trace.echo-clear", "谱系已清空（时间线不受影响；选择回 null）");
        DEFAULTS.put("demo.w17.trace.echo-restore", "谱系已重灌");
        DEFAULTS.put("demo.w17.trace.echo-rich", "时间线已换富 Item（类型/时间戳调用方携带）");
        DEFAULTS.put("demo.w17.trace.echo-loading", "主区骨架 0.9s");
        DEFAULTS.put("demo.w17.wo.update", "改首账 +10（updateReport）");
        DEFAULTS.put("demo.w17.wo.remove", "删末账（removeReport）");
        DEFAULTS.put("demo.w17.wo.form", "表单回填（setFormValues）");
        DEFAULTS.put("demo.w17.wo.ro", "只读");
        DEFAULTS.put("demo.w17.wo.submitting", "提交中");
        DEFAULTS.put("demo.w17.wo.async", "异步报工");
        DEFAULTS.put("demo.w17.wo.echo-update", "首账（{0}）合格 +10 · 汇总合计 {1}");
        DEFAULTS.put("demo.w17.wo.echo-remove", "已删末账 · 余 {0} 笔");
        DEFAULTS.put("demo.w17.wo.echo-remove-none", "今日无账可删（未命中 no-op）");
        DEFAULTS.put("demo.w17.wo.echo-form", "五字段已回填（不动选项列表；null 保留现值）");
        DEFAULTS.put("demo.w17.wo.echo-ro-on", "只读开：提交/删改拒；addReport/setFormValues 预灌不拒");
        DEFAULTS.put("demo.w17.wo.echo-ro-off", "只读关：恢复可写");
        DEFAULTS.put("demo.w17.wo.echo-sub-on", "提交中：报工按钮禁用防重（显式退出）");
        DEFAULTS.put("demo.w17.wo.echo-sub-off", "提交中解除");
        DEFAULTS.put("demo.w17.wo.echo-async-on", "异步通道开：同步监听挂起（两通道共存——异步优先）");
        DEFAULTS.put("demo.w17.wo.echo-async-off", "异步清除：同步通道恢复");
        DEFAULTS.put("demo.w17.wo.echo-async-accept", "受理 {0}（600ms 后收尾落列）");
        DEFAULTS.put("demo.w17.wo.echo-async-reject", "驳回 {0}（数字保留可重报）");
        DEFAULTS.put("demo.w17.wo.echo-async-done", "收尾完成 落列={0}（{1}）");
        DEFAULTS.put("demo.w17.bom.select", "选中 XF-300-A（select）");
        DEFAULTS.put("demo.w17.bom.bymat", "定位 CL-35（selectByMaterial）");
        DEFAULTS.put("demo.w17.bom.echo-select", "回调收 {0}（程序选中同样触发）");
        DEFAULTS.put("demo.w17.bom.echo-cleared", "回调收 null（清选）");
        DEFAULTS.put("demo.w17.handover.user", "设当前用户并交接（setCurrentUser）");
        DEFAULTS.put("demo.w17.handover.todo", "追加待办（addTodo）");
        DEFAULTS.put("demo.w17.handover.n-user", "夜班巡检完成，无异常");
        DEFAULTS.put("demo.w17.handover.todo-item", "备品领用 #{0}");
        DEFAULTS.put("demo.w17.handover.echo-user", "当前用户={0} · 记录 {1} 条（新记录缺省交班人）");
        DEFAULTS.put("demo.w17.handover.echo-todo", "待办 {0} 条");
        DEFAULTS.put("demo.w17.spc.append", "追加 5 样本（appendSamples）");
        DEFAULTS.put("demo.w17.spc.clearspec", "清除规格限（clearSpecLimits）");
        DEFAULTS.put("demo.w17.spc.setspec", "重设规格限（setLslUsl）");
        DEFAULTS.put("demo.w17.spc.loading", "加载态 0.9s");
        DEFAULTS.put("demo.w17.spc.echo-append", "已追加 5 点（末点 10.25 超 USL——判异清单联动）");
        DEFAULTS.put("demo.w17.spc.echo-clear", "规格限已清（参考线撤/角标隐/面板回未设置）");
        DEFAULTS.put("demo.w17.spc.echo-set", "规格限已重设 9.8 / 10.2");
        DEFAULTS.put("demo.w17.spc.echo-loading", "主图骨架 0.9s（分段/双面板不遮）");
        DEFAULTS.put("demo.w17.spc.echo-viol", "违规清单行 {0} · 违规点下标 {1}");
        DEFAULTS.put("demo.w17.spc.echo-mode", "模式分段={0} · MR={1} · 子组={2}");

    }

    /**
     * 语言变更监听器（批二十四 V2 兑现——已渲染组件自动刷新的广播通道）。
     * <p>镜像 {@code ThemeManager.ThemeChangeListener} 范式：identity 去重幂等注册、
     * 快照遍历、单监听器异常不阻断其他（留痕 System.err）。须 EDT 注册/触发
     * （{@link #setLocale} 在 EDT 上调用，广播同步内联）。
     */
    public interface LocaleChangeListener {
        /**
         * 语言已切换（bundle 已指向新语言——监听器内取值即新文案）。
         *
         * @param oldLocale 旧语言
         * @param newLocale 新语言
         */
        void onLocaleChanged(Locale oldLocale, Locale newLocale);
    }

    /**
     * 监听器表（identity 语义；A1 · 2026-10-26 弱引用化——离屏构造组件随 GC 自动出表，
     * 活组件强达不丢广播；WeakListenerList 全操作 synchronized）。
     */
    private static final org.swelement.core.WeakListenerList<LocaleChangeListener> localeListeners =
            new org.swelement.core.WeakListenerList<LocaleChangeListener>();

    /**
     * 注册语言变更监听器（identity 去重幂等——重复注册同一实例只保留一条；null 忽略）。
     *
     * @param l 监听器；null 忽略
     */
    public static void addLocaleChangeListener(LocaleChangeListener l) {
        localeListeners.add(l);
    }

    /**
     * 摘除语言变更监听器（幂等；null 忽略）。
     *
     * @param l 监听器；null 忽略
     */
    public static void removeLocaleChangeListener(LocaleChangeListener l) {
        localeListeners.remove(l);
    }

    /** 广播语言变更（活监听器快照——顺带清理死引用；单监听器 RuntimeException 留痕不阻断）。 */
    private static void fireLocaleChanged(Locale oldL, Locale newL) {
        java.util.List<LocaleChangeListener> snapshot = localeListeners.snapshot();
        for (LocaleChangeListener l : snapshot) {
            try {
                l.onLocaleChanged(oldL, newL);
            } catch (RuntimeException e) {
                System.err.println("[AstMessages] locale listener threw: " + e);
            }
        }
    }

    /**
     * 切换语言（null → IAE）；此后 {@link #get} 走新语言，并同步广播
     * {@link LocaleChangeListener}（批二十四 V2：已渲染组件经基类默认钩
     * revalidate+repaint 自动刷新；构造期缓存文案的组件重写 onLocaleUpdated 重建）。
     */
    public static void setLocale(Locale l) {
        if (l == null) throw new IllegalArgumentException("locale must not be null");
        Locale old = locale;
        locale = l;
        bundle = null;
        if (!old.equals(l)) fireLocaleChanged(old, l);
    }

    /** 当前语言。 */
    public static Locale getLocale() {
        return locale;
    }

    /** 取文案：目标语言 → 基础包（zh-CN）→ DEFAULTS → key 本身（永不抛；缺键告警一次）。 */
    public static String get(String key) {
        if (key == null || key.isEmpty()) throw new IllegalArgumentException("key must not be null or empty: " + key);
        try {
            // 并发不变量：synchronized 段之后不得再读 volatile bundle——并发 setLocale 置 null
            // 会让复评 NPE（违背"永不抛"契约）；全程用局部变量 b 承载。
            ResourceBundle b = bundle;
            if (b == null) {
                synchronized (AstMessages.class) {
                    b = bundle;
                    if (b == null) {
                        b = ResourceBundle.getBundle(BUNDLE_BASE, locale, UTF8_CONTROL);
                        bundle = b;
                    }
                }
            }
            return b.getString(key);
        } catch (java.util.MissingResourceException e) {
            try {
                ResourceBundle base = ResourceBundle.getBundle(BUNDLE_BASE, Locale.ROOT, UTF8_CONTROL);
                return base.getString(key);
            } catch (java.util.MissingResourceException e2) {
                // 三级回落终点 → 第四级：代码内嵌中文默认表（裸键防线——运行环境
                // classpath 上的 properties 过期/缺失时界面仍显示正确中文）。
                String fb = DEFAULTS.get(key);
                if (fb != null) return fb;
                // 四级回落终点：返回键名并告警一次。不用 assert（开发规范 §12.1）——
                // -da 下静默、-ea 下抛错，行为随启动参数变，也违背本方法「永不抛」的约定。
                // 键名笔误由门禁的 I18nKeyCheck 静态发现。
                warnMissingKey(key);
                return key;
            }
        }
    }

    /** 参数化文案（MessageFormat，按当前 Locale）。 */
    public static String getFmt(String key, Object... args) {
        return new java.text.MessageFormat(get(key), locale).format(args, new StringBuffer(), null).toString();
    }

    // ==================== 自检（java -ea）====================

    /** 三包 18 键（spec §3 Inventory + P2-C pareto.legend.*）：逐一可取且非空——键位缺失/空值即刻暴露。 */
    private static final String[] KEYS = {
        "common.title.info", "common.title.success", "common.title.warning", "common.title.error",
        "messagebox.button.ok", "messagebox.button.cancel",
        "pagination.total", "pagination.go-to", "pagination.page",
        "empty.default",
        "form.validation.required", "form.validation.minlength", "form.validation.maxlength",
        "form.validation.email", "form.validation.phone", "form.validation.number",
        "pareto.legend.count", "pareto.legend.cumulative",
    };

    /** i18n 批 1 新增键（34；spec 2026-09-27-i18n-assessment §6 首批清单）：三包齐落断言用。 */
    private static final String[] BATCH1_KEYS = {
        // AstTableCore（5）：筛选弹层（确定复用 messagebox.button.ok）+ 粘贴反馈
        "table.filter.contains", "table.filter.clear", "table.filter.title",
        "table.paste.unavailable", "table.paste.rejected",
        // AstUpload（11）
        "upload.empty.hint", "upload.pick", "upload.clear-completed", "upload.retry",
        "upload.waiting", "upload.canceled", "upload.accessible.name", "upload.completed",
        "upload.filter.description", "upload.failed", "upload.failed.default",
        // AstWizard（4）
        "wizard.prev", "wizard.next", "wizard.finish", "wizard.step.accessible",
        // AstAlarmPanel（5）
        "alarm.title", "alarm.unacknowledged", "alarm.empty", "alarm.confirm", "alarm.accessible.summary",
        // AstMessageBox（2）
        "messagebox.question.title", "messagebox.title.default",
        // AstButton（1）
        "button.loading",
        // AstSelect（2）
        "select.no-match", "select.selected.count",
        // AstTable（1）
        "table.summary.total",
        // AstForm（1）
        "form.validation.date",
        // AstDynamicForm（2）
        "dynamicform.rule.must-check", "dynamicform.rule.invalid-format",
    };

    /** i18n 批 2 新增键（45；spec 2026-09-27-i18n-assessment §4 批 2 清单）：三包齐落断言用。
     *  复用既有键不在清单（TimePicker「确定」→ messagebox.button.ok、Pie/Radar「暂无数据」→
     *  empty.default、Waterfall「合计」→ table.summary.total）。 */
    private static final String[] BATCH2_KEYS = {
        // AstDatePicker（12 处；星期 7 键与月份标题为日历族共用）
        "datepicker.placeholder", "datepicker.range.separator", "datepicker.today.hint",
        "calendar.weekday.sun", "calendar.weekday.mon", "calendar.weekday.tue", "calendar.weekday.wed",
        "calendar.weekday.thu", "calendar.weekday.fri", "calendar.weekday.sat",
        "calendar.month.title",
        // AstCalendar（8 处：星期 7 键 + 月份标题，均共用）
        // AstTimePicker（4 处：时/分/秒 3 键；「确定」复用 messagebox.button.ok）
        "timepicker.hour", "timepicker.minute", "timepicker.second",
        // AstCalendarHeatmap（4 处：月份短标签 + 星期 mon/wed/fri 共用）
        "calendar.month.short",
        // AstTransfer（3 处）
        "transfer.title.left", "transfer.title.right", "transfer.empty",
        // AstCascader（1 处）
        "cascader.placeholder",
        // AstScanField（1 处）
        "scanfield.accessible.name",
        // AstDescriptions（4 处）
        "descriptions.title.default", "descriptions.accessible.name",
        // AstControlChart（4 处）
        "controlchart.value", "controlchart.rule", "controlchart.violation", "controlchart.normal",
        // AstBoxPlotChart（5 处）
        "boxplot.min", "boxplot.median", "boxplot.max", "boxplot.outliers", "boxplot.outliers.count",
        // AstCandlestickChart（5 处）
        "candlestick.open", "candlestick.high", "candlestick.low", "candlestick.close", "candlestick.change",
        // AstWaterfallChart（3 处；「合计」复用 table.summary.total）
        "waterfall.increment", "waterfall.cumulative",
        // AstPieChart（3 处；「暂无数据」复用 empty.default）
        "pie.percent", "pie.item",
        // AstRadarChart（3 处；「暂无数据」复用 empty.default）
        "radar.min.dimensions", "radar.dimension",
        // AstScatterChart（1 处）
        "scatter.size",
        // AstWaferMap（1 处）
        "wafermap.baseline",
        // AstParetoChart（2 处）
        "pareto.accessible.summary",
    };

    /** i18n 批 3 新增键（4；2026-09-28 路线图批次 A：AstForm 校验规则补齐）：三包齐落断言用。 */
    private static final String[] BATCH3_KEYS = {
        "form.validation.range", "form.validation.date-range",
        "form.validation.cross.date-after", "form.validation.cross.equals",
    };

    /** i18n 批 4 新增键（2；2026-09-28 SPC MR 副图判异/hover）：三包齐落断言用。
     *  判异行复用 controlchart.rule/violation/normal（既有键）。 */
    private static final String[] BATCH4_KEYS = {
        "spc.mr.value", "spc.mr.ucl",
    };

    /** i18n 批 5 新增键（6；2026-09-28 SPC X̄-R 子组变体 hover/图题）：三包齐落断言用。
     *  判异行复用 controlchart.rule/violation/normal（既有键）。 */
    private static final String[] BATCH5_KEYS = {
        "spc.xbar.mean", "spc.xbar.range", "spc.xbar.ucl", "spc.xbar.lcl",
        "spc.xbar.r-ucl", "spc.xbar.r-lcl",
    };

    /** i18n 批 6 新增键（2；2026-09-30 组合层首期：AstFilterBar 声明式筛选条）：三包齐落断言用。 */
    private static final String[] BATCH6_KEYS = {
        "filterbar.query", "filterbar.reset",
    };

    /** i18n 批 7 新增键（2；2026-09-30 组合层首期：AstFormDialog Spec 驱动弹窗表单。
     *  取消按钮复用 messagebox.button.cancel，不另立键）：三包齐落断言用。 */
    private static final String[] BATCH7_KEYS = {
        "formdialog.submit", "formdialog.saving",
    };

    /** i18n 批 8 新增键（11；2026-09-30 组合层首期：AstCrudPage 三通道工作台。
     *  确认框标题/按钮复用 messagebox.* 既有键）：三包齐落断言用。 */
    private static final String[] BATCH8_KEYS = {
        "crudpage.create", "crudpage.delete", "crudpage.delete-confirm", "crudpage.delete-none",
        "crudpage.dirty-commit", "crudpage.dirty-confirm-commit", "crudpage.dirty-confirm-discard",
        "crudpage.dirty-count", "crudpage.dirty-discard", "crudpage.load-error",
        "crudpage.load-error-title",
    };

    /** i18n 批 9 新增键（55；2026-09-30 组合层 demo 批：Showcase「聚合组件」分类 +
     *  AstCrudPage/AstFormDialog 两演示节文案。节点内文案键复用 demo.crudpage.col-*
     *  列名键作 FilterBar 字段标签/FormDialog 字段标签，跨页复用同 demo.status.* 先例）：
     *  三包齐落断言用。 */
    private static final String[] BATCH9_KEYS = {
        // 注册表（分类 + 两 Entry 的显示名/关键词）
        "demo.category.composite",
        "demo.component.crudpage", "demo.keywords.crudpage",
        "demo.component.formdialog", "demo.keywords.formdialog",
        // AstCrudPage 演示节（33）
        "demo.crudpage.async-hint", "demo.crudpage.col-code", "demo.crudpage.col-date",
        "demo.crudpage.col-name", "demo.crudpage.col-qty", "demo.crudpage.col-type",
        "demo.crudpage.create-title", "demo.crudpage.deleted", "demo.crudpage.dirty-hint",
        "demo.crudpage.echo-created", "demo.crudpage.echo-deleted", "demo.crudpage.echo-init",
        "demo.crudpage.echo-updated", "demo.crudpage.edit-title", "demo.crudpage.fail-armed",
        "demo.crudpage.fail-next", "demo.crudpage.mat-1", "demo.crudpage.mat-2",
        "demo.crudpage.mat-3", "demo.crudpage.mat-4", "demo.crudpage.mat-5", "demo.crudpage.mat-6",
        "demo.crudpage.memory-hint", "demo.crudpage.mode-async", "demo.crudpage.mode-memory",
        "demo.crudpage.section", "demo.crudpage.to-async", "demo.crudpage.to-memory",
        "demo.crudpage.toolbar-hint", "demo.crudpage.type-aux", "demo.crudpage.type-raw",
        "demo.crudpage.type-spare", "demo.crudpage.type-std",
        // AstFormDialog 演示节（17）
        "demo.formdialog.async-boom", "demo.formdialog.async-btn", "demo.formdialog.async-done",
        "demo.formdialog.async-hint", "demo.formdialog.async-title", "demo.formdialog.boom-title",
        "demo.formdialog.contract-hint",
        "demo.formdialog.create-title", "demo.formdialog.echo-init", "demo.formdialog.edit-btn",
        "demo.formdialog.edit-echo", "demo.formdialog.edit-hint", "demo.formdialog.edit-title",
        "demo.formdialog.saved", "demo.formdialog.section", "demo.formdialog.sync-btn",
        "demo.formdialog.sync-hint",
    };

    /** i18n 批 10 新增键（1；2026-09-30 组合层批二：AstMasterDetailView 主从视图占位文案）：
     *  三包齐落断言用。 */
    private static final String[] BATCH10_KEYS = {
        "masterview.placeholder",
    };

    /** i18n 批 11 新增键（45；2026-09-30 组合层批二收尾：KpiBoard/MasterDetailView 演示节
     *  ——注册表 4 + 指标墙节 23 + 主从视图节 18）：三包齐落断言用。 */
    private static final String[] BATCH11_KEYS = {
        "demo.component.kpiboard", "demo.component.masterview",
        "demo.keywords.kpiboard", "demo.keywords.masterview",
        // AstKpiBoard 演示节（23）
        "demo.kpiboard.section", "demo.kpiboard.hint-scroll", "demo.kpiboard.hint-badge",
        "demo.kpiboard.refresh", "demo.kpiboard.click-toast",
        "demo.kpiboard.unit-pcs", "demo.kpiboard.unit-percent", "demo.kpiboard.unit-kwh",
        "demo.kpiboard.unit-min", "demo.kpiboard.unit-sec", "demo.kpiboard.unit-order",
        "demo.kpiboard.kpi-output", "demo.kpiboard.kpi-yield", "demo.kpiboard.kpi-oee",
        "demo.kpiboard.kpi-energy", "demo.kpiboard.kpi-wip", "demo.kpiboard.kpi-takt",
        "demo.kpiboard.kpi-fpy", "demo.kpiboard.kpi-downtime", "demo.kpiboard.kpi-shipment",
        "demo.kpiboard.kpi-attendance", "demo.kpiboard.kpi-defect", "demo.kpiboard.kpi-grade",
        // AstMasterDetailView 演示节（18；列名/类型/前六物料复用 demo.crudpage.*，备注标签
        // 复用 demo.descriptions.label-remark）
        "demo.masterview.section", "demo.masterview.hint-select", "demo.masterview.hint-renderer",
        "demo.masterview.hint-boundary", "demo.masterview.clear-sel", "demo.masterview.clear-echo",
        "demo.masterview.select-echo", "demo.masterview.echo-init", "demo.masterview.detail-title",
        "demo.masterview.mat-7", "demo.masterview.mat-8", "demo.masterview.mat-9",
        "demo.masterview.mat-10", "demo.masterview.mat-11", "demo.masterview.mat-12",
        "demo.masterview.remark-a", "demo.masterview.remark-b", "demo.masterview.remark-c",
    };


    /** i18n 批 12 新增键（21+6；2026-09-30 组合层批三双件合并：AstSpcAnalysisPage 21 键 +
     *  AstDeviceMonitorView 6 键。I-MR/X̄-R/I、Cp/Cpk/σ̂/μ、Nelson、"USL"/"LSL"、
     *  "MR-UCL"/"R-UCL"/"R-LCL" 为 SPC 标准记号不翻译；判异行复用 controlchart.* 既有键）：
     *  三包齐落断言用。 */
    private static final String[] BATCH12_KEYS = {
        // 模式切换（AstSegmented 三段）
        "spcpage.mode.imr", "spcpage.mode.xbar-r", "spcpage.mode.i",
        // 底部双面板标题 + 判异清单三列名
        "spcpage.panel.violations", "spcpage.panel.capability",
        "spcpage.col.sample", "spcpage.col.rule", "spcpage.col.desc",
        // 能力面板五条目 + 未设规格限占位
        "spcpage.cap.cp", "spcpage.cap.cpk", "spcpage.cap.sigma", "spcpage.cap.mean",
        "spcpage.cap.violation-ratio", "spcpage.spec-unset",
        // 判异规则说明（Nelson R1-R4 + 内建超限规则三 id）
        "spcpage.rule.r1", "spcpage.rule.r2", "spcpage.rule.r3", "spcpage.rule.r4",
        "spcpage.rule.mr-ucl", "spcpage.rule.r-ucl", "spcpage.rule.r-lcl",
        // 设备监控墙（状态五名〔四态 + 未设默认〕+ 空态描述）
        "devicemonitor.empty", "devicemonitor.status.fault", "devicemonitor.status.idle",
        "devicemonitor.status.offline", "devicemonitor.status.running",
        "devicemonitor.status.unset",
    };

    /** i18n 批 13 新增键（36；2026-09-30 组合层批三收尾：SpcAnalysisPage/DeviceMonitorView
     *  演示节——注册表 4 + SPC 分析页节 12 + 设备监控墙节 20。SPC 记号 / 单位为 locale
     *  中性串；节点内复用 demo.common.ops）：三包齐落断言用。 */
    private static final String[] BATCH13_KEYS = {
        "demo.component.spcpage", "demo.component.devicemonitor",
        "demo.keywords.spcpage", "demo.keywords.devicemonitor",
        // AstSpcAnalysisPage 演示节（12）
        "demo.spcpage.section", "demo.spcpage.hint-mode", "demo.spcpage.hint-panels",
        "demo.spcpage.hint-spec", "demo.spcpage.hint-labels", "demo.spcpage.sample-label",
        "demo.spcpage.sample-spike", "demo.spcpage.sample-drift", "demo.spcpage.sample-steady",
        "demo.spcpage.rules-label", "demo.spcpage.rules-all", "demo.spcpage.rules-r1",
        // AstDeviceMonitorView 演示节（20）
        "demo.devicemonitor.section", "demo.devicemonitor.hint-status",
        "demo.devicemonitor.hint-metrics", "demo.devicemonitor.hint-live",
        "demo.devicemonitor.live", "demo.devicemonitor.fault-toast",
        "demo.devicemonitor.dev-cnc", "demo.devicemonitor.dev-agv",
        "demo.devicemonitor.dev-oven", "demo.devicemonitor.dev-air",
        "demo.devicemonitor.dev-inspect", "demo.devicemonitor.dev-assembly",
        "demo.devicemonitor.dev-washer", "demo.devicemonitor.dev-conveyor",
        "demo.devicemonitor.m-load", "demo.devicemonitor.m-speed",
        "demo.devicemonitor.m-furnace", "demo.devicemonitor.m-oxygen",
        "demo.devicemonitor.m-pressure", "demo.devicemonitor.m-takt",
    };

    /** i18n 批 14 新增键（1+2；2026-09-30 双件合并：AstWizard 校验错误兜底 1 键 +
     *  AstUpload 队列摘要联动 2 键——DynamicForm UPLOAD 摘要行「N 个文件 / N 个文件，
     *  M 个失败」）：三包齐落断言用。 */
    private static final String[] BATCH14_KEYS = {
        "wizard.validation-failed",
        "form.field.upload-failed", "form.field.upload-summary",
    };

    /** i18n 批 15 新增键（6；2026-09-30 组合层复审 docs/demo 批：demoWizard 定制错误
     *  文案路（validateMessage → demo.wizard.step-error）1 键 + demoUpload 队列摘要
     *  演示行（按钮/行标/边界提示/分号文件名/回显）5 键）：三包齐落断言用。 */
    private static final String[] BATCH15_KEYS = {
        "demo.wizard.step-error",
        "demo.upload.summary-btn", "demo.upload.summary-echo",
        "demo.upload.summary-hint", "demo.upload.summary-row-label",
        "demo.upload.file-semicolon",
    };

    /** i18n 批 16 新增键（26+17+8；2026-10-01 组合层批四三件合并：AstWorkOrderReportPage
     *  工单报工台 26 键〔工单卡 7/表单 7/下拉占位 1/今日报工 7/汇总 3/全零警告 1〕+
     *  AstBomExplorerView BOM 浏览器 17 键〔树表五列名/详情六标签/详情标题/占位/空 BOM/类型三名〕+
     *  AstTraceabilityView 批次追溯 8 键〔占位/空时间线/步骤单位/Kind 四名/后缀〕）：
     *  三包齐落断言用。 */
    private static final String[] BATCH16_KEYS = {
        "woreport.wo.title", "woreport.wo.id", "woreport.wo.material",
        "woreport.wo.planned", "woreport.wo.completed", "woreport.wo.progress",
        "woreport.wo-empty",
        "woreport.form.title", "woreport.form.station", "woreport.form.team",
        "woreport.form.good", "woreport.form.defect", "woreport.form.scrap",
        "woreport.form.submit",
        "woreport.option.placeholder",
        "woreport.today.title", "woreport.col.time", "woreport.col.station",
        "woreport.col.good", "woreport.col.defect", "woreport.col.scrap",
        "woreport.col.team",
        "woreport.sum.good", "woreport.sum.defect", "woreport.sum.scrap",
        "woreport.warn-all-zero",
        "bom.col.material", "bom.col.name", "bom.col.qty", "bom.col.unit", "bom.col.type",
        "bom.detail.title",
        "bom.detail.material", "bom.detail.name", "bom.detail.qty",
        "bom.detail.unit", "bom.detail.type", "bom.detail.depth",
        "bom.placeholder", "bom.empty",
        "bom.type.raw", "bom.type.semifinished", "bom.type.finished",
        "trace.placeholder", "trace.timeline.empty", "trace.step.unit",
        "trace.kind.incoming", "trace.kind.process", "trace.kind.product", "trace.kind.shipment",
        "trace.kind.suffix",
    };

    /** i18n 批 17 新增键（60；2026-10-01 组合层批四收尾：三件演示节——AstWorkOrderReportPage
     *  22 键〔注册 2 + 节 1 + 提示 7 + 物料/工位/班组 6 + 工单切换 2 + 回显 4〕+
     *  AstBomExplorerView 17 键〔注册 2 + 节 1 + 提示 6 + 按钮 4 + 回显 2 + renderer 详情 2〕+
     *  AstTraceabilityView 21 键〔注册 2 + 节 1 + 提示 5 + 回显 4 + 物料 4 + 工序步骤 5〕
     *  ——节点名复用既有 demo.bom.assembly 等 7 键，renderer 详情标签复用 bom.detail.*）：
     *  三包齐落断言用。 */
    private static final String[] BATCH17_KEYS = {
        "demo.component.woreport", "demo.keywords.woreport",
        "demo.woreport.section", "demo.woreport.hint-wo", "demo.woreport.hint-form",
        "demo.woreport.hint-zero", "demo.woreport.hint-continue", "demo.woreport.hint-reject",
        "demo.woreport.hint-today", "demo.woreport.hint-unset", "demo.woreport.wo-material",
        "demo.woreport.st-bending", "demo.woreport.st-welding",
        "demo.woreport.team-a", "demo.woreport.team-b", "demo.woreport.team-c",
        "demo.woreport.wo-clear-btn", "demo.woreport.wo-set-btn",
        "demo.woreport.echo-label", "demo.woreport.echo-init",
        "demo.woreport.echo", "demo.woreport.echo-sum",
        "demo.component.bomexplorer", "demo.keywords.bomexplorer",
        "demo.bom.section", "demo.bom.hint-tree", "demo.bom.hint-select",
        "demo.bom.hint-renderer", "demo.bom.hint-qty", "demo.bom.hint-split",
        "demo.bom.hint-reload", "demo.bom.expand-all", "demo.bom.collapse-all",
        "demo.bom.custom-btn", "demo.bom.reload-btn", "demo.bom.echo-init",
        "demo.bom.echo", "demo.bom.render-title", "demo.bom.rd-children",
        "demo.component.traceability", "demo.keywords.traceability",
        "demo.trace.section", "demo.trace.hint-genealogy", "demo.trace.hint-suffix",
        "demo.trace.hint-timeline", "demo.trace.hint-weight", "demo.trace.hint-select",
        "demo.trace.echo-label", "demo.trace.echo-init", "demo.trace.echo",
        "demo.trace.none", "demo.trace.mat-finished", "demo.trace.mat-blank",
        "demo.trace.mat-ingot", "demo.trace.mat-steel",
        "demo.trace.step-1", "demo.trace.step-2", "demo.trace.step-3",
        "demo.trace.step-4", "demo.trace.step-5",
    };

    /** i18n 批 18 新增键（批五追加 V2-3/V2-4：AstMasterDetailView loader 失败呈现 +
     *  AstFormDialog 分步导航文案）：三包齐落断言用。 */
    private static final String[] BATCH18_KEYS = {
        "formdialog.step.next", "formdialog.step.prev",
        "masterview.load-error", "masterview.load-error-title",
    };

    /** i18n 批 19 新增键（15；2026-10-01 批六消费方升级 demo V2 四节增强——CrudPage 列设置
     *  开关 3 键 + KpiBoard 实时更新开关 2 键 + MasterDetailView 切异步开关 4 键 +
     *  FormDialog 分步表单按钮 6 键；另改值 1 键 demo.trace.hint-suffix——追溯节点视觉从
     *  文本后缀升级真彩类型点，非新增故不入本清单）：三包齐落断言用。 */
    private static final String[] BATCH19_KEYS = {
        "demo.crudpage.colpanel-on", "demo.crudpage.colpanel-off", "demo.crudpage.colpanel-hint",
        "demo.kpiboard.hint-live", "demo.kpiboard.live",
        "demo.masterview.hint-loader", "demo.masterview.to-loader",
        "demo.masterview.to-memory", "demo.masterview.loader-echo",
        "demo.formdialog.steps-btn", "demo.formdialog.steps-title",
        "demo.formdialog.step-basic", "demo.formdialog.step-confirm",
        "demo.formdialog.steps-echo", "demo.formdialog.steps-hint",
    };

    /** i18n 批 20 新增键（3+4；2026-10-05 批七合并：P1 AstShellPage 工作台壳 3 键
     *  〔折叠 tooltip 双态 + 产品名默认〕+ P3 AstFormList 动态字段组 4 键〔组标题/
     *  删除/添加/空态〕；P2 AstSkeleton 1 键随其分支、P4 FormDrawer 零新键复用
     *  formdialog.*）：三包齐落断言用。 */
    private static final String[] BATCH20_KEYS = {
        "shell.collapse", "shell.expand", "shell.title.default",
        "formlist.group-title", "formlist.remove", "formlist.add", "formlist.empty",
    };

    /** i18n 批 21 新增键（54；2026-10-05 批七收尾 demo、2026-10-06 批八缩编 65→54——聚合分类四节——P1 AstShellPage
     *  工作台壳 27 键〔component/keywords + section/4 hints + 折叠·退出·页回显 + 三组
     *  菜单 8 名 + 四子页示意 4 + 工单表格 5〕+ P2 AstSkeleton 骨架屏 12 键〔六型行 +
     *  呼吸 + 数据↔骨架切换 + 真内容 4〕+ P3 AstFormList 动态字段组 14 键〔模板/收集/
     *  预填 + 类型三选 + 字段 2〕+ P4 AstFormDrawer 抽屉表单 12 键〔三路 echo + 两字段
     *  + 打开按钮〕；FormDrawer 组件键零新增复用 formdialog.*，本批全为 demo.* 键。
     *  2026-10-06 批八修订：双骨架统一为 ui.AstSkeleton 单组件（组合层类撤除），原 P2 骨架
     *  12 键缩 1——hint-kinds 保留并改八型口径，其余 11 键删除；skeleton.accessible.name
     *  与风格三键入账批 24）：三包齐落断言用。 */
    private static final String[] BATCH21_KEYS = {
        "demo.component.shellpage", "demo.keywords.shellpage",
        "demo.shell.section", "demo.shell.hint-nav", "demo.shell.hint-collapse",
        "demo.shell.hint-userarea", "demo.shell.hint-echo",
        "demo.shell.collapse", "demo.shell.logout", "demo.shell.page-echo",
        "demo.shell.nav-dashboard", "demo.shell.nav-overview", "demo.shell.nav-devices",
        "demo.shell.nav-production", "demo.shell.nav-orders", "demo.shell.nav-report",
        "demo.shell.nav-quality", "demo.shell.nav-spc",
        "demo.shell.page-overview", "demo.shell.page-devices",
        "demo.shell.page-report", "demo.shell.page-spc",
        "demo.shell.order-col-no", "demo.shell.order-col-status",
        "demo.shell.order-status-run", "demo.shell.order-status-wait", "demo.shell.order-status-done",
        "demo.skeleton.hint-kinds",
        "demo.component.formlist", "demo.keywords.formlist",
        "demo.formlist.section", "demo.formlist.hint", "demo.formlist.hint-collect",
        "demo.formlist.group-label", "demo.formlist.field-type", "demo.formlist.field-phone",
        "demo.formlist.type-mobile", "demo.formlist.type-tel", "demo.formlist.type-email",
        "demo.formlist.collect", "demo.formlist.collected", "demo.formlist.echo-init",
        "demo.component.formdrawer", "demo.keywords.formdrawer",
        "demo.formdrawer.section", "demo.formdrawer.hint", "demo.formdrawer.open-btn",
        "demo.formdrawer.title", "demo.formdrawer.field-name", "demo.formdrawer.field-qty",
        "demo.formdrawer.echo-init", "demo.formdrawer.echo-submitted",
        "demo.formdrawer.echo-invalid", "demo.formdrawer.echo-cancel",
    };

    /** i18n 批 21 新增键（9；2026-10-03 AstTreeSelect 树形选择组件——组件级筛选提示 1 键 +
     *  demo 页注册 2 键 + 两节标题/占位/提示/回显 6 键）：三包齐落断言用。 */
    private static final String[] BATCH22_KEYS = {
        "tree-select.filter-hint",
        "demo.component.tree-select", "demo.keywords.tree-select",
        "demo.tree-select.section", "demo.tree-select.filter-section",
        "demo.tree-select.placeholder", "demo.tree-select.hint",
        "demo.tree-select.selected", "demo.tree-select.none",
    };

    /** i18n 批 23 新增键（11；2026-10-03 远端 3c3c4aa ui.AstSkeleton 基础件 demo——四形态
     *  静态展示 + setActive 加载切换 + 扫光开关；原远端批号 20，2026-10-05 批七合并时
     *  本会话批 20 已被 shell+formlist 占用而改host至此；批八 2026-10-06 双骨架统一后本批
     *  全部 11 键为统一件服务，section/keywords 值已更新八型口径）：三包齐落断言用。 */
    private static final String[] BATCH23_KEYS = {
        "demo.component.skeleton", "demo.keywords.skeleton",
        "demo.skeleton.section", "demo.skeleton.switch-section",
        "demo.skeleton.start", "demo.skeleton.stop",
        "demo.skeleton.anim-on", "demo.skeleton.anim-off",
        "demo.skeleton.title", "demo.skeleton.loaded-1", "demo.skeleton.loaded-2",
    };

    /** i18n 批 24 新增/补账键（4；2026-10-06 批八双骨架统一为 ui.AstSkeleton 单组件——
     *  八型 Kind + 双动画风格 + setActive 交叉淡化）：风格切换按钮 2 键〔SHIMMER 扫光 /
     *  PULSE 呼吸〕+ 动画口径提示 1 键；另补账 skeleton.accessible.name（组合层骨架件
     *  2026-10-05 随类落的组件键，其批声明在批七合并中蒸发、此前无批次承载；批 21 缩编
     *  删除的 11 个组合层旧键见批 21 注释）：三包齐落断言用。 */
    private static final String[] BATCH24_KEYS = {
        "demo.skeleton.style-shimmer", "demo.skeleton.style-pulse",
        "demo.skeleton.hint-anim",
        "skeleton.accessible.name",
    };

    /** i18n 批 25 新增键（1；2026-10-06 批九 AstRecordList 记录列表〔ProList 对应〕——
     *  组件级仅全选头 1 键：行内容经 RecordSpec 由业务自备、加载态复用 AstSkeleton、
     *  空态复用 AstEmpty、装载错误复用 crudpage.load-error-*，demo 键随 demo 节批入账）：
     *  三包齐落断言用。 */
    private static final String[] BATCH25_KEYS = {
        "record-list.select-all",
    };

    /** i18n 批 26 新增键（9；2026-10-06 批九收尾 demo：AstRecordList 记录列表（ProList 对应）
     *  聚合分类一节——component/keywords + section/hint + 详情·刷新·勾选回显三钮 +
     *  勾选计数回显 {0} + 工位元信息样例）：三包齐落断言用。 */
    /** i18n 批 27 新增键（2；2026-10-06 批十 AstSectionCard 区块卡〔ProCard 对应〕——
     *  折叠钮文案双态（折叠态显示「展开」/展开态显示「折叠」），demo 键随 demo 节批入账）：
     *  三包齐落断言用。 */
    private static final String[] BATCH27_KEYS = {
        "section-card.collapse", "section-card.expand",
    };

    /** i18n 批 28 新增键（11；2026-10-06 批十收尾 demo：AstSectionCard 区块卡（ProCard 对应）
     *  聚合分类一节——component/keywords + section/hint + 双卡标题·页签·统计行 + 切换加载钮）：
     *  三包齐落断言用。 */
    /** i18n 批 29 新增键（1；2026-10-06 批十一 AstRecordList V2——跨页选择 demo 开关；hint 值更新随本批）。 */
    private static final String[] BATCH29_KEYS = {
        "demo.record-list.cross-page",
    };

    /** i18n 批 30 新增键（2；2026-10-06 批十三 AstDescCard 描述卡〔ProDescriptions 对应〕——
     *  编辑钮文案双态（浏览态「编辑」/编辑态「保存」），demo 键随 demo 节批入账）。 */
    private static final String[] BATCH30_KEYS = {
        "desc-card.edit", "desc-card.save",
    };

    /** i18n 批 31 新增键（12；2026-10-06 批十三收尾 demo：AstDescCard 描述卡
     *  （ProDescriptions 对应）聚合分类一节——component/keywords + section/hint +
     *  卡标题/四字段标签·值 + 保存通知两键）。 */
    /** i18n 批 32 新增键（1；2026-10-06 批十四 V2 体验清偿——DescCard 取消编辑钮；hover/split 无键）。 */
    private static final String[] BATCH32_KEYS = {
        "desc-card.cancel",
    };

    /** i18n 批 33 新增键（12；2026-10-06 批十六 AstApprovalView 审批流〔新场景〕——
     *  状态三/动作五/意见标签/驳回必填提示/同意驳回双钮，demo 键随 demo 节批入账）。 */
    /** i18n 批 34 新增键（10；2026-10-06 批十六收尾 demo：AstApprovalView 审批视图
     *  聚合分类一节——component/keywords + section/hint + 单号/三审批人/退回意见/回显）。 */
    /** i18n 批 35 新增键（13；2026-10-06 批十七 AstAndonBoard 安灯呼叫〔新场景〕——
     *  类型四/状态四/操作三钮/统计行/响应人回显，demo 键随 demo 节批入账）。 */
    /** i18n 批 36 新增键（11；2026-10-06 批十七收尾 demo：AstAndonBoard 安灯看板
     *  聚合分类一节——component/keywords + section/hint + 单号/两描述/变更通知/回显/过滤双钮）。 */
    /** i18n 批 37 新增键（11；2026-10-06 批十八 AstHandoverLog 交接班〔新场景〕——
     *  待办/交接两节标题与空态/班次警示/状态双态/确认钮/确认人/未完成计数，demo 键随 demo 批入账）。 */
    /** i18n 批 38 新增键（14；2026-10-06 批十八收尾 demo：AstHandoverLog 交接班
     *  聚合分类一节——component/keywords + section/hint + 单号/三班次/三待办/两说明/确认通知）。 */
    /** i18n 批 39 新增键（16；2026-10-06 批十九 AstIqcCard 来料检验〔新场景〕——
     *  信息三/列三/项目判定双钮/结论四态/提交·让步钮/未判提示/已提交，demo 键随 demo 批入账）。 */
    /** i18n 批 40 新增键（16；2026-10-06 批十九收尾 demo：AstIqcCard 来料检验
     *  聚合分类一节——component/keywords + section/hint + 单号/物料/批次/供应商/三项目六规格 + 提交通知）。 */
    /** i18n 批 41 新增键（1；2026-10-06 批二十复审——AstAndonBoard 行内响应钮默认响应人标识）。 */
    private static final String[] BATCH41_KEYS = {
        "andon.responder-default",
    };

    /** i18n 批 42 新增键（4；2026-10-10 批二十六 AstBarcode 条码：component/keywords +
     *  section/hint——Code 128-B 一维码展示组件，与扫码输入框成对）。 */
    private static final String[] BATCH42_KEYS = {
        "demo.component.barcode", "demo.keywords.barcode",
        "demo.barcode.section", "demo.barcode.hint",
    };

    /** i18n 批 43 新增键（4；2026-10-10 批二十七 AstQrCode 二维码：component/keywords +
     *  section/hint——QR Model 2 展示组件，码制三件套之二）。 */
    private static final String[] BATCH43_KEYS = {
        "demo.component.qrcode", "demo.keywords.qrcode",
        "demo.qrcode.section", "demo.qrcode.hint",
    };

    /** i18n 批 44 新增键（8；2026-10-10 批二十八 AstScheduleBoard 排产看板：
     *  统计头 / 列头 / 行负载 / 数量比 / 四状态名——组件级键）。 */
    private static final String[] BATCH44_KEYS = {
        "scheduleboard.summary", "scheduleboard.col-line",
        "scheduleboard.line-load", "scheduleboard.qty-fmt",
        "scheduleboard.status.planned", "scheduleboard.status.running",
        "scheduleboard.status.done", "scheduleboard.status.delayed",
    };

    /** i18n 批 45 新增键（4；2026-10-10 批二十八 demo：排产看板演示节）。 */
    private static final String[] BATCH45_KEYS = {
        "demo.component.schedule-board", "demo.keywords.schedule-board",
        "demo.scheduleboard.section", "demo.scheduleboard.hint",
    };

    /** i18n 批 46 新增键（15；2026-10-10 批二十九 AstChecklistCard 设备点检卡：
     *  头部三字段 / 列三 / 双判定钮与提交 / 三态结论 / 未检提示与已提交 / 备注前缀）。 */
    private static final String[] BATCH46_KEYS = {
        "checklist.info.device", "checklist.info.code", "checklist.info.checker",
        "checklist.col-item", "checklist.col-standard", "checklist.col-cycle",
        "checklist.btn-ok", "checklist.btn-abnormal", "checklist.btn-submit",
        "checklist.result.pending", "checklist.result.all-ok", "checklist.result.abnormal",
        "checklist.unchecked-hint", "checklist.submitted", "checklist.note-prefix",
    };

    /** i18n 批 47 新增键（4；2026-10-10 批二十九 demo：点检卡演示节）。 */
    private static final String[] BATCH47_KEYS = {
        "demo.component.checklist-card", "demo.keywords.checklist-card",
        "demo.checklistcard.section", "demo.checklistcard.hint",
    };

    /** i18n 批 48 新增键（4；2026-10-10 批三十二 AstWatermark 水印：component/keywords +
     *  section/hint——包装式水印容器）。 */
    private static final String[] BATCH48_KEYS = {
        "demo.component.watermark", "demo.keywords.watermark",
        "demo.watermark.section", "demo.watermark.hint",
    };

    /** i18n 批 49 新增键（4；2026-10-10 批三十三 AstBulletChart 子弹图：component/keywords +
     *  section/hint——第 20 图）。 */
    private static final String[] BATCH49_KEYS = {
        "demo.component.bullet-chart", "demo.keywords.bullet-chart",
        "demo.bulletchart.section", "demo.bulletchart.hint",
    };

    /** i18n 批 50 新增键（4；2026-10-10 批三十九 AstTour 新手引导：三导航钮 + 步号）。 */
    private static final String[] BATCH50_KEYS = {
        "tour.btn-prev", "tour.btn-next", "tour.btn-done", "tour.step-of",
    };

    /** i18n 批 51 新增键（5；2026-10-10 批三十九 demo：新手引导演示节）。 */
    private static final String[] BATCH51_KEYS = {
        "demo.component.tour", "demo.keywords.tour",
        "demo.tour.section", "demo.tour.hint", "demo.tour.start",
    };

    /** i18n 批 52 新增键（1；2026-10-11 批四十 AstTable 无障碍语义名）。 */
    private static final String[] BATCH52_KEYS = {
        "table.accessible.name",
    };

    /** i18n 批 53 新增键（7；2026-10-11 批四十五 AstResult 结果页：component/keywords/section/hint + 三钮文案）。 */
    private static final String[] BATCH53_KEYS = {
        "demo.component.result", "demo.keywords.result", "demo.result.section", "demo.result.hint",
        "demo.result.print", "demo.result.back", "demo.result.retry",
    };

    /** i18n 批 54 新增键（7；2026-10-11 批四十六 AstFloatButton：component/keywords/section/hint + 两钮文案 + 滚动示例文）。 */
    private static final String[] BATCH54_KEYS = {
        "demo.component.float-button", "demo.keywords.float-button", "demo.floatbutton.section", "demo.floatbutton.hint",
        "demo.floatbutton.top", "demo.floatbutton.new-wo", "demo.floatbutton.lorem",
    };

    /** i18n 批 55 新增键（2；2026-10-11 批四十七无障碍第三批：Steps/Transfer 语义名——locale-neutral 无需翻译）。 */
    private static final String[] BATCH55_KEYS = {
        "steps.accessible.name", "transfer.accessible.name",
    };

    /** i18n 批 56 新增键（5；2026-10-11 批四十八 AstAnchor 锚点导航：component/keywords/section/hint + 段落名）。 */
    private static final String[] BATCH56_KEYS = {
        "demo.component.anchor", "demo.keywords.anchor", "demo.anchor.section", "demo.anchor.hint", "demo.anchor.sect",
    };

    /** i18n 批 57 新增键（8；2026-10-11 批四十九 AstToolLifeView：统计头/四状态/分钟格式/换刀钮）。 */
    private static final String[] BATCH57_KEYS = {
        "toollife.summary", "toollife.minutes", "toollife.btn-replace",
        "toollife.status.active", "toollife.status.warning", "toollife.status.expired", "toollife.status.replaced",
    };

    /** i18n 批 58 新增键（4；2026-10-11 批四十九 demo：刀具寿命演示节）。 */
    private static final String[] BATCH58_KEYS = {
        "demo.component.toollife", "demo.keywords.toollife", "demo.toollife.section", "demo.toollife.hint",
    };

    /** i18n 批 59 新增键（5；2026-10-11 批五十一 AstAffix 吸顶条：component/keywords/section/hint/段落名）。 */
    private static final String[] BATCH59_KEYS = {
        "demo.component.affix", "demo.keywords.affix", "demo.affix.section", "demo.affix.hint", "demo.affix.sect",
    };

    /** i18n 批 60 新增键（4；2026-10-11 批五十二 AstAvatarGroup 头像组：component/keywords/section/hint）。 */
    private static final String[] BATCH60_KEYS = {
        "demo.component.avatar-group", "demo.keywords.avatar-group", "demo.avatargroup.section", "demo.avatargroup.hint",
    };

    /** i18n 批 61 新增键（1；2026-10-11 批五十三 AstCarousel 语义名——locale-neutral）。 */
    private static final String[] BATCH61_KEYS = {
        "carousel.accessible.name",
    };

    private static final String[] BATCH62_KEYS = {
        "demo.icon.pulse-hint",
    };

    private static final String[] BATCH63_KEYS = {
        "demo.icon.drawin-replay",
        "demo.icon.drawin-hint",
        "demo.result.switch",
    };

    private static final String[] BATCH40_KEYS = {
        "demo.component.iqc", "demo.keywords.iqc",
        "demo.iqc.section", "demo.iqc.hint",
        "demo.iqc.title", "demo.iqc.material",
        "demo.iqc.batch", "demo.iqc.supplier",
        "demo.iqc.i1", "demo.iqc.i1s", "demo.iqc.i1m",
        "demo.iqc.i2", "demo.iqc.i2s", "demo.iqc.i2m",
        "demo.iqc.i3", "demo.iqc.i3s", "demo.iqc.submitted-title",
    };

    private static final String[] BATCH39_KEYS = {
        "iqc.info.material", "iqc.info.batch", "iqc.info.supplier",
        "iqc.col-item", "iqc.col-spec", "iqc.col-method",
        "iqc.btn-pass", "iqc.btn-fail",
        "iqc.verdict.pending", "iqc.verdict.pass", "iqc.verdict.fail", "iqc.verdict.concession",
        "iqc.btn-submit", "iqc.btn-concession", "iqc.untested-hint", "iqc.submitted",
    };

    private static final String[] BATCH38_KEYS = {
        "demo.component.handover", "demo.keywords.handover",
        "demo.handover.section", "demo.handover.hint",
        "demo.handover.title", "demo.handover.shift-1",
        "demo.handover.shift-2", "demo.handover.shift-3",
        "demo.handover.t1", "demo.handover.t2", "demo.handover.t3",
        "demo.handover.n1", "demo.handover.n2", "demo.handover.confirmed",
    };

    private static final String[] BATCH37_KEYS = {
        "handover.todo-section", "handover.todo-empty", "handover.carried-fmt",
        "handover.entry-section", "handover.entry-empty",
        "handover.status-pending", "handover.status-confirmed",
        "handover.btn-confirm", "handover.confirmed-by-fmt", "handover.open-count-fmt",
    };

    private static final String[] BATCH36_KEYS = {
        "demo.component.andon", "demo.keywords.andon",
        "demo.andon.section", "demo.andon.hint",
        "demo.andon.title", "demo.andon.d1", "demo.andon.d2",
        "demo.andon.changed", "demo.andon.echo",
        "demo.andon.filter-open", "demo.andon.filter-all",
    };

    private static final String[] BATCH35_KEYS = {
        "andon.type.equipment", "andon.type.quality", "andon.type.material", "andon.type.help",
        "andon.status.open", "andon.status.responding", "andon.status.resolved", "andon.status.escalated",
        "andon.btn-respond", "andon.btn-resolve", "andon.btn-escalate",
        "andon.summary", "andon.responder-fmt",
    };

    private static final String[] BATCH34_KEYS = {
        "demo.component.approval", "demo.keywords.approval",
        "demo.approval.section", "demo.approval.hint",
        "demo.approval.title", "demo.approval.actor-1",
        "demo.approval.actor-2", "demo.approval.actor-3",
        "demo.approval.c1", "demo.approval.echo",
    };

    private static final String[] BATCH33_KEYS = {
        "approval.status.pending", "approval.status.approved", "approval.status.rejected",
        "approval.action.submitted", "approval.action.approved", "approval.action.rejected",
        "approval.action.returned", "approval.action.transferred",
        "approval.comment-label", "approval.comment-required",
        "approval.btn-approve", "approval.btn-reject",
    };

    private static final String[] BATCH31_KEYS = {
        "demo.component.desc-card", "demo.keywords.desc-card",
        "demo.desc-card.section", "demo.desc-card.hint",
        "demo.desc-card.title", "demo.desc-card.f-no",
        "demo.desc-card.f-owner", "demo.desc-card.owner",
        "demo.desc-card.f-loc", "demo.desc-card.f-date",
        "demo.desc-card.saved-title", "demo.desc-card.saved",
    };

    private static final String[] BATCH28_KEYS = {
        "demo.component.section-card", "demo.keywords.section-card",
        "demo.section-card.section", "demo.section-card.hint",
        "demo.section-card.title-stats", "demo.section-card.tab-live",
        "demo.section-card.tab-history", "demo.section-card.live-row-1",
        "demo.section-card.live-row-2", "demo.section-card.history-row",
        "demo.section-card.toggle-loading",
    };

    private static final String[] BATCH26_KEYS = {
        "demo.component.record-list", "demo.keywords.record-list",
        "demo.record-list.section", "demo.record-list.hint",
        "demo.record-list.detail", "demo.record-list.refresh",
        "demo.record-list.checked", "demo.record-list.checked-echo",
        "demo.record-list.extra-t3",
    };

    /** 自检：zh 默认值 / setLocale(ENGLISH) 英文值 / 四级取值链 / getFmt 参数化 / IAE / 切换回 zh / 三包 completeness。 */
    public static void main(String[] args) {
        // ① zh 默认值（基础包 = zh-CN 内容）
        assert "信息".equals(get("common.title.info"))
                : "zh common.title.info=" + get("common.title.info");
        assert "确定".equals(get("messagebox.button.ok"))
                : "zh messagebox.button.ok=" + get("messagebox.button.ok");
        assert "暂无数据".equals(get("empty.default"))
                : "zh empty.default=" + get("empty.default");
        // 组合保形：AstPagination selfCheck 逐字断言 "共 100 条"（{0} 两侧空格必须在包值里）
        assert "共 100 条".equals(getFmt("pagination.total", 100))
                : "zh pagination.total(100)=" + getFmt("pagination.total", 100);
        // 批 2 保形锚点①：区间分隔符两侧各两空格（properties 以 \u0020 转义防首尾剥除）
        assert "  至  ".equals(get("datepicker.range.separator"))
                : "zh datepicker.range.separator=[" + get("datepicker.range.separator") + "]";
        // 批 2 保形锚点②：月份标题参数传字符串——MessageFormat 数值参数会千位分组
        // （2026 → "2,026"），且 Calendar 月份需 "%02d" 补零，故批 2 数值槽一律传
        // String.valueOf/String.format（keymap 契约，G1/G2 迁移同此口径）
        assert "2026 年 08 月".equals(getFmt("calendar.month.title", "2026", "08"))
                : "zh calendar.month.title(2026,08)=" + getFmt("calendar.month.title", "2026", "08");
        // 批 3 锚点：范围规则文案（数值槽传字符串，分组规避口径同上）
        assert "数量 必须在 1 与 100 之间".equals(getFmt("form.validation.range", "数量", "1", "100"))
                : "zh form.validation.range=" + getFmt("form.validation.range", "数量", "1", "100");
        // 批 4 锚点：MR 副图 hover 行名（AstControlChart I-MR 联图）
        assert "移动极差".equals(get("spc.mr.value"))
                : "zh spc.mr.value=" + get("spc.mr.value");
        assert "MR 上限".equals(get("spc.mr.ucl"))
                : "zh spc.mr.ucl=" + get("spc.mr.ucl");
        // 批 5 锚点：X̄-R 子组 hover 行名（AstControlChart X̄-R 联图）
        assert "子组均值".equals(get("spc.xbar.mean"))
                : "zh spc.xbar.mean=" + get("spc.xbar.mean");
        assert "子组极差".equals(get("spc.xbar.range"))
                : "zh spc.xbar.range=" + get("spc.xbar.range");
        assert "X̄ 上限".equals(get("spc.xbar.ucl"))
                : "zh spc.xbar.ucl=" + get("spc.xbar.ucl");
        assert "X̄ 下限".equals(get("spc.xbar.lcl"))
                : "zh spc.xbar.lcl=" + get("spc.xbar.lcl");
        assert "R 上限".equals(get("spc.xbar.r-ucl"))
                : "zh spc.xbar.r-ucl=" + get("spc.xbar.r-ucl");
        assert "R 下限".equals(get("spc.xbar.r-lcl"))
                : "zh spc.xbar.r-lcl=" + get("spc.xbar.r-lcl");
        // 批 6 锚点：FilterBar 查询/重置按钮文案
        assert "查询".equals(get("filterbar.query"))
                : "zh filterbar.query=" + get("filterbar.query");
        assert "重置".equals(get("filterbar.reset"))
                : "zh filterbar.reset=" + get("filterbar.reset");
        // 批 7 锚点：FormDialog 提交按钮/异步 loading 文案
        assert "提交".equals(get("formdialog.submit"))
                : "zh formdialog.submit=" + get("formdialog.submit");
        assert "保存中…".equals(get("formdialog.saving"))
                : "zh formdialog.saving=" + get("formdialog.saving");
        // 批 8 锚点（组合层 CrudPage 三通道/脏条/删除确认/加载失败）
        assert "新增".equals(get("crudpage.create"))
                : "zh crudpage.create=" + get("crudpage.create");
        assert "删除".equals(get("crudpage.delete"))
                : "zh crudpage.delete=" + get("crudpage.delete");
        assert "2 行已修改".equals(getFmt("crudpage.dirty-count", 2))
                : "zh crudpage.dirty-count(2)=" + getFmt("crudpage.dirty-count", 2);
        assert "确认删除选中的 3 行？".equals(getFmt("crudpage.delete-confirm", 3))
                : "zh crudpage.delete-confirm(3)=" + getFmt("crudpage.delete-confirm", 3);
        // 批 9 锚点（组合层 demo：聚合组件分类 + CrudPage/FormDialog 演示节）
        assert "聚合组件".equals(get("demo.category.composite"))
                : "zh demo.category.composite=" + get("demo.category.composite");
        assert "增删改查页".equals(get("demo.component.crudpage"))
                : "zh demo.component.crudpage=" + get("demo.component.crudpage");
        assert "弹窗表单".equals(get("demo.component.formdialog"))
                : "zh demo.component.formdialog=" + get("demo.component.formdialog");
        assert "已删除 2 行（清单与分页已重载）".equals(getFmt("demo.crudpage.deleted", 2))
                : "zh demo.crudpage.deleted(2)=" + getFmt("demo.crudpage.deleted", 2);
        assert "编辑提交：轴承座 → 铝锭 A356".equals(getFmt("demo.formdialog.edit-echo", "轴承座", "铝锭 A356"))
                : "zh demo.formdialog.edit-echo=" + getFmt("demo.formdialog.edit-echo", "轴承座", "铝锭 A356");
        // 批 10 锚点（组合层批二 MasterDetailView 占位）
        assert "选择左侧条目查看详情".equals(get("masterview.placeholder"))
                : "zh masterview.placeholder=" + get("masterview.placeholder");
        // 批 11 锚点（组合层批二收尾 demo：KpiBoard/MasterDetailView 演示节）
        assert "指标墙".equals(get("demo.component.kpiboard"))
                : "zh demo.component.kpiboard=" + get("demo.component.kpiboard");
        assert "主从视图".equals(get("demo.component.masterview"))
                : "zh demo.component.masterview=" + get("demo.component.masterview");
        assert "点击卡片：今日产量".equals(getFmt("demo.kpiboard.click-toast", "今日产量"))
                : "zh demo.kpiboard.click-toast=" + getFmt("demo.kpiboard.click-toast", "今日产量");
        assert "已选中：M-001（铝锭 A356）".equals(getFmt("demo.masterview.select-echo", "M-001", "铝锭 A356"))
                : "zh demo.masterview.select-echo=" + getFmt("demo.masterview.select-echo", "M-001", "铝锭 A356");

        // 批 12 锚点（组合层批三 SPC 分析页）
        assert "判异清单".equals(get("spcpage.panel.violations"))
                : "zh spcpage.panel.violations=" + get("spcpage.panel.violations");
        assert "未设置".equals(get("spcpage.spec-unset"))
                : "zh spcpage.spec-unset=" + get("spcpage.spec-unset");
        assert "单点超出 3σ 控制限".equals(get("spcpage.rule.r1"))
                : "zh spcpage.rule.r1=" + get("spcpage.rule.r1");
        assert "I-MR".equals(get("spcpage.mode.imr")) && "I".equals(get("spcpage.mode.i"))
                : "zh spcpage.mode.* 标准记号=" + get("spcpage.mode.imr") + "/" + get("spcpage.mode.i");

        // 批 12 锚点（组合层批三 AstDeviceMonitorView 设备监控墙：空态/状态名）
        assert "暂无设备".equals(get("devicemonitor.empty"))
                : "zh devicemonitor.empty=" + get("devicemonitor.empty");
        assert "故障".equals(get("devicemonitor.status.fault"))
                : "zh devicemonitor.status.fault=" + get("devicemonitor.status.fault");
        assert "未知".equals(get("devicemonitor.status.unset"))
                : "zh devicemonitor.status.unset=" + get("devicemonitor.status.unset");
        // 批 13 锚点（组合层批三收尾 demo：SPC 分析页 / 设备监控墙演示节）
        assert "SPC 分析页".equals(get("demo.component.spcpage"))
                : "zh demo.component.spcpage=" + get("demo.component.spcpage");
        assert "设备监控墙".equals(get("demo.component.devicemonitor"))
                : "zh demo.component.devicemonitor=" + get("demo.component.devicemonitor");
        assert "热处理炉（OVEN-02）处于故障状态，请派工检修"
                .equals(getFmt("demo.devicemonitor.fault-toast", "热处理炉", "OVEN-02"))
                : "zh demo.devicemonitor.fault-toast=" + getFmt("demo.devicemonitor.fault-toast", "热处理炉", "OVEN-02");
        // 批 14 锚点（AstWizard 校验错误行兜底文案）
        assert "校验未通过，请检查当前步骤".equals(get("wizard.validation-failed"))
                : "zh wizard.validation-failed=" + get("wizard.validation-failed");
        // 批 14 锚点（AstUpload 队列摘要联动：DynamicForm UPLOAD 字段摘要行；数值槽传字符串防千位分组）
        assert "3 个文件".equals(getFmt("form.field.upload-summary", "3"))
                : "zh form.field.upload-summary(3)=" + getFmt("form.field.upload-summary", "3");
        assert "2 个文件，1 个失败".equals(getFmt("form.field.upload-failed", "2", "1"))
                : "zh form.field.upload-failed(2,1)=" + getFmt("form.field.upload-failed", "2", "1");
        // 批 15 锚点（组合层复审 docs/demo 批：向导定制错误文案 + 上传队列摘要演示行）
        assert "该步骤未通过安全确认".equals(get("demo.wizard.step-error"))
                : "zh demo.wizard.step-error=" + get("demo.wizard.step-error");
        assert "摘要：2 条 / 失败 1；名单 [ 受控点检;变更单-v7.pdf ]；表单值 受控点检;变更单-v7.pdf（分号名切分膨胀）"
                .equals(getFmt("demo.upload.summary-echo", 2, 1, "受控点检;变更单-v7.pdf", "受控点检;变更单-v7.pdf"))
                : "zh demo.upload.summary-echo=" + getFmt("demo.upload.summary-echo", 2, 1,
                        "受控点检;变更单-v7.pdf", "受控点检;变更单-v7.pdf");
        // 批 16 锚点（组合层批四 AstWorkOrderReportPage 工单报工台）
        assert "报工".equals(get("woreport.form.submit"))
                : "zh woreport.form.submit=" + get("woreport.form.submit");
        assert "合格数量".equals(get("woreport.form.good"))
                && "报废数量".equals(get("woreport.form.scrap")) : "zh 表单数量字段标签";
        assert "工单信息".equals(get("woreport.wo.title"))
                && "今日报工".equals(get("woreport.today.title")) : "zh 三节标题";
        assert "未设置工单，请先调用 setWorkOrder".equals(get("woreport.wo-empty"))
                : "zh woreport.wo-empty=" + get("woreport.wo-empty");
        assert "合格/不良/报废不能全为 0".equals(get("woreport.warn-all-zero"))
                : "zh woreport.warn-all-zero=" + get("woreport.warn-all-zero");
        assert "累计报废".equals(get("woreport.sum.scrap")) : "zh 汇总名";
        // 批 16 锚点（组合层批四 AstTraceabilityView 批次追溯：占位/Kind 四名/后缀/步骤槽）
        assert "输入批次号查看谱系".equals(get("trace.placeholder"))
                : "zh trace.placeholder=" + get("trace.placeholder");
        assert "暂无工序时间线".equals(get("trace.timeline.empty"))
                : "zh trace.timeline.empty=" + get("trace.timeline.empty");
        assert "来料".equals(get("trace.kind.incoming")) && "工序".equals(get("trace.kind.process"))
                && "成品".equals(get("trace.kind.product")) && "出货".equals(get("trace.kind.shipment"))
                : "zh trace.kind.* 四名=" + get("trace.kind.incoming") + "/" + get("trace.kind.process")
                  + "/" + get("trace.kind.product") + "/" + get("trace.kind.shipment");
        assert "[来料]".equals(getFmt("trace.kind.suffix", "来料"))
                : "zh trace.kind.suffix(来料)=" + getFmt("trace.kind.suffix", "来料");
        assert "步骤 03".equals(getFmt("trace.step.unit", "03"))
                : "zh trace.step.unit(03)=" + getFmt("trace.step.unit", "03");
        // 批 17 锚点（组合层批四收尾 demo：工单报工台 / BOM 浏览器 / 批次追溯演示节；
        //      数值槽传字符串防千位分组——demo.kpiBoard/上传摘要同口径）
        assert "工单报工台".equals(get("demo.component.woreport"))
                : "zh demo.component.woreport=" + get("demo.component.woreport");
        assert "BOM 浏览器".equals(get("demo.component.bomexplorer"))
                : "zh demo.component.bomexplorer=" + get("demo.component.bomexplorer");
        assert "批次追溯".equals(get("demo.component.traceability"))
                : "zh demo.component.traceability=" + get("demo.component.traceability");
        assert "10:05:47 · 折弯 · 合格 74 / 不良 4 / 报废 2 · 甲班"
                .equals(getFmt("demo.woreport.echo", "10:05:47", "折弯", "74", "4", "2", "甲班"))
                : "zh demo.woreport.echo=" + getFmt("demo.woreport.echo",
                        "10:05:47", "折弯", "74", "4", "2", "甲班");
        assert "今日累计：合格 258 · 不良 9 · 报废 3 · 合计 270"
                .equals(getFmt("demo.woreport.echo-sum", "258", "9", "3", "270"))
                : "zh demo.woreport.echo-sum=" + getFmt("demo.woreport.echo-sum", "258", "9", "3", "270");
        assert "选中：ZC-62 · 轴承座（用量 2 个）"
                .equals(getFmt("demo.bom.echo", "ZC-62", "轴承座", "2", "个"))
                : "zh demo.bom.echo=" + getFmt("demo.bom.echo", "ZC-62", "轴承座", "2", "个");
        assert "批号 RM-2610-012 · 工序 — · 时间 2026-09-27"
                .equals(getFmt("demo.trace.echo", "RM-2610-012",
                        get("demo.trace.none"), "2026-09-27"))
                : "zh demo.trace.echo=" + getFmt("demo.trace.echo", "RM-2610-012",
                        get("demo.trace.none"), "2026-09-27");
        // 批 19 锚点（批六消费方升级 demo V2 四节增强；数值槽传字符串防千位分组）
        assert "开启列设置".equals(get("demo.crudpage.colpanel-on"))
                && "实时更新".equals(get("demo.kpiboard.live"))
                && "基本信息".equals(get("demo.formdialog.step-basic"))
                : "zh 批 19 三节按钮/步骤名";
        assert "分步提交：轴承座 × 18".equals(getFmt("demo.formdialog.steps-echo", "轴承座", "18"))
                : "zh demo.formdialog.steps-echo=" + getFmt("demo.formdialog.steps-echo", "轴承座", "18");
        assert get("demo.trace.hint-suffix").contains("真彩类型点")
                : "zh demo.trace.hint-suffix 应已改值为真彩类型点描述, got " + get("demo.trace.hint-suffix");
        // 批 20 锚点（批七 P1 AstShellPage 工作台壳：折叠钮 tooltip 双态 + 产品名默认值）
        assert "折叠侧栏".equals(get("shell.collapse"))
                : "zh shell.collapse=" + get("shell.collapse");
        assert "展开侧栏".equals(get("shell.expand"))
                : "zh shell.expand=" + get("shell.expand");
        assert "中后台工作台".equals(get("shell.title.default"))
                : "zh shell.title.default=" + get("shell.title.default");
        // 批 21 锚点（批七收尾 demo：聚合分类四节中文名 + 两处参数化回显）
        assert "工作台壳".equals(get("demo.component.shellpage"))
                : "zh demo.component.shellpage=" + get("demo.component.shellpage");
        assert "抽屉表单".equals(get("demo.component.formdrawer"))
                : "zh demo.component.formdrawer=" + get("demo.component.formdrawer");
        assert "当前页：prod.orders".equals(getFmt("demo.shell.page-echo", "prod.orders"))
                : "zh demo.shell.page-echo(prod.orders)=" + getFmt("demo.shell.page-echo", "prod.orders");
        assert "2 组：甲".equals(getFmt("demo.formlist.collected", "2", "甲"))
                : "zh demo.formlist.collected(2,甲)=" + getFmt("demo.formlist.collected", "2", "甲");
        assert "提交：轴承座 × 18（返回 true → 关抽屉）"
                .equals(getFmt("demo.formdrawer.echo-submitted", "轴承座", "18"))
                : "zh demo.formdrawer.echo-submitted=" + getFmt("demo.formdrawer.echo-submitted", "轴承座", "18");
        // 批 20 锚点（AstSkeleton 骨架屏 demo：组件名 + 切换节标题）
        assert "骨架屏".equals(get("demo.component.skeleton"))
                : "zh demo.component.skeleton=" + get("demo.component.skeleton");
        assert "加载切换（段落 5 行 · setActive 骨架↔内容 200ms 交叉过渡 · 扫光开关）"
                .equals(get("demo.skeleton.switch-section"))
                : "zh demo.skeleton.switch-section=" + get("demo.skeleton.switch-section");
        // 批 21 锚点（AstTreeSelect 树形选择：组件名 + 筛选提示 + 回显格式）
        assert "树形选择".equals(get("demo.component.tree-select"))
                : "zh demo.component.tree-select=" + get("demo.component.tree-select");
        assert "输入关键词过滤".equals(get("tree-select.filter-hint"))
                : "zh tree-select.filter-hint=" + get("tree-select.filter-hint");
        assert "当前选中：华东区/上海/浦东新区"
                .equals(getFmt("demo.tree-select.selected", "华东区/上海/浦东新区"))
                : "zh demo.tree-select.selected=" + getFmt("demo.tree-select.selected", "华东区/上海/浦东新区");
        Locale zhDefault = getLocale();
        assert Locale.SIMPLIFIED_CHINESE.equals(zhDefault) : "默认 locale 应为 zh-CN: " + zhDefault;

        // ② setLocale(ENGLISH) → 英文值（V1：新取值生效）
        setLocale(Locale.ENGLISH);
        assert "Info".equals(get("common.title.info"))
                : "en common.title.info=" + get("common.title.info");
        assert "OK".equals(get("messagebox.button.ok"))
                : "en messagebox.button.ok=" + get("messagebox.button.ok");
        assert "No data".equals(get("empty.default"))
                : "en empty.default=" + get("empty.default");
        assert "Total 100".equals(getFmt("pagination.total", 100))
                : "en pagination.total(100)=" + getFmt("pagination.total", 100);
        assert "姓名 is required".equals(getFmt("form.validation.required", "姓名"))
                : "en required=" + getFmt("form.validation.required", "姓名");
        assert "数量 must be between 1 and 100".equals(getFmt("form.validation.range", "数量", "1", "100"))
                : "en form.validation.range=" + getFmt("form.validation.range", "数量", "1", "100");
        assert "Moving range".equals(get("spc.mr.value"))
                : "en spc.mr.value=" + get("spc.mr.value");
        assert "MR UCL".equals(get("spc.mr.ucl"))
                : "en spc.mr.ucl=" + get("spc.mr.ucl");
        assert "Subgroup mean".equals(get("spc.xbar.mean"))
                : "en spc.xbar.mean=" + get("spc.xbar.mean");
        assert "Subgroup range".equals(get("spc.xbar.range"))
                : "en spc.xbar.range=" + get("spc.xbar.range");
        assert "X̄ UCL".equals(get("spc.xbar.ucl"))
                : "en spc.xbar.ucl=" + get("spc.xbar.ucl");
        assert "X̄ LCL".equals(get("spc.xbar.lcl"))
                : "en spc.xbar.lcl=" + get("spc.xbar.lcl");
        assert "R UCL".equals(get("spc.xbar.r-ucl"))
                : "en spc.xbar.r-ucl=" + get("spc.xbar.r-ucl");
        assert "R LCL".equals(get("spc.xbar.r-lcl"))
                : "en spc.xbar.r-lcl=" + get("spc.xbar.r-lcl");
        // 批 6 锚点（组合层 FilterBar）
        assert "Query".equals(get("filterbar.query"))
                : "en filterbar.query=" + get("filterbar.query");
        assert "Reset".equals(get("filterbar.reset"))
                : "en filterbar.reset=" + get("filterbar.reset");
        // 批 7 锚点（组合层 FormDialog）
        assert "Submit".equals(get("formdialog.submit"))
                : "en formdialog.submit=" + get("formdialog.submit");
        assert "Saving…".equals(get("formdialog.saving"))
                : "en formdialog.saving=" + get("formdialog.saving");
        // 批 8 锚点（组合层 CrudPage）
        assert "Create".equals(get("crudpage.create"))
                : "en crudpage.create=" + get("crudpage.create");
        assert "Delete".equals(get("crudpage.delete"))
                : "en crudpage.delete=" + get("crudpage.delete");
        assert "2 rows modified".equals(getFmt("crudpage.dirty-count", 2))
                : "en crudpage.dirty-count(2)=" + getFmt("crudpage.dirty-count", 2);
        // 批 9 锚点（组合层 demo）
        assert "Composite".equals(get("demo.category.composite"))
                : "en demo.category.composite=" + get("demo.category.composite");
        assert "CRUD page".equals(get("demo.component.crudpage"))
                : "en demo.component.crudpage=" + get("demo.component.crudpage");
        assert "Form dialog".equals(get("demo.component.formdialog"))
                : "en demo.component.formdialog=" + get("demo.component.formdialog");
        // 批 10 锚点（组合层批二 MasterDetailView 占位）
        assert "Select an item to view details".equals(get("masterview.placeholder"))
                : "en masterview.placeholder=" + get("masterview.placeholder");
        // 批 11 锚点（组合层批二收尾 demo）
        assert "KPI board".equals(get("demo.component.kpiboard"))
                : "en demo.component.kpiboard=" + get("demo.component.kpiboard");
        assert "Master-detail view".equals(get("demo.component.masterview"))
                : "en demo.component.masterview=" + get("demo.component.masterview");

        // 批 12 锚点（组合层批三 SPC 分析页）
        assert "Rule violations".equals(get("spcpage.panel.violations"))
                : "en spcpage.panel.violations=" + get("spcpage.panel.violations");
        assert "Not set".equals(get("spcpage.spec-unset"))
                : "en spcpage.spec-unset=" + get("spcpage.spec-unset");
        assert "One point beyond 3σ control limits".equals(get("spcpage.rule.r1"))
                : "en spcpage.rule.r1=" + get("spcpage.rule.r1");

        // 批 12 锚点（组合层批三 AstDeviceMonitorView 设备监控墙：空态/状态名）
        assert "No devices".equals(get("devicemonitor.empty"))
                : "en devicemonitor.empty=" + get("devicemonitor.empty");
        assert "Fault".equals(get("devicemonitor.status.fault"))
                : "en devicemonitor.status.fault=" + get("devicemonitor.status.fault");
        assert "Unknown".equals(get("devicemonitor.status.unset"))
                : "en devicemonitor.status.unset=" + get("devicemonitor.status.unset");
        // 批 13 锚点（组合层批三收尾 demo）
        assert "SPC analysis page".equals(get("demo.component.spcpage"))
                : "en demo.component.spcpage=" + get("demo.component.spcpage");
        assert "Device monitor wall".equals(get("demo.component.devicemonitor"))
                : "en demo.component.devicemonitor=" + get("demo.component.devicemonitor");
        // 批 14 锚点（AstWizard 校验错误行兜底文案）
        assert "Validation failed. Please check the current step."
                .equals(get("wizard.validation-failed"))
                : "en wizard.validation-failed=" + get("wizard.validation-failed");
        // 批 14 锚点（AstUpload 队列摘要联动：DynamicForm UPLOAD 字段摘要行）
        assert "3 files".equals(getFmt("form.field.upload-summary", "3"))
                : "en form.field.upload-summary(3)=" + getFmt("form.field.upload-summary", "3");
        assert "2 files, 1 failed".equals(getFmt("form.field.upload-failed", "2", "1"))
                : "en form.field.upload-failed(2,1)=" + getFmt("form.field.upload-failed", "2", "1");
        // 批 15 锚点（组合层复审 docs/demo 批：向导定制错误文案 + 上传队列摘要演示行）
        assert "This step has not passed the safety confirmation".equals(get("demo.wizard.step-error"))
                : "en demo.wizard.step-error=" + get("demo.wizard.step-error");
        assert "Queue summary".equals(get("demo.upload.summary-btn"))
                : "en demo.upload.summary-btn=" + get("demo.upload.summary-btn");
        // 批 16 锚点（组合层批四 AstWorkOrderReportPage 工单报工台）
        assert "Report".equals(get("woreport.form.submit"))
                : "en woreport.form.submit=" + get("woreport.form.submit");
        assert "Good qty".equals(get("woreport.form.good"))
                && "Scrap qty".equals(get("woreport.form.scrap")) : "en 表单数量字段标签";
        assert "Work order info".equals(get("woreport.wo.title"))
                && "Today's reports".equals(get("woreport.today.title")) : "en 三节标题";
        assert "No work order set. Call setWorkOrder first.".equals(get("woreport.wo-empty"))
                : "en woreport.wo-empty=" + get("woreport.wo-empty");
        assert "Good/defect/scrap cannot all be zero".equals(get("woreport.warn-all-zero"))
                : "en woreport.warn-all-zero=" + get("woreport.warn-all-zero");
        // 批 16 锚点（组合层批四 AstTraceabilityView 批次追溯）
        assert "Enter a lot number to view its genealogy".equals(get("trace.placeholder"))
                : "en trace.placeholder=" + get("trace.placeholder");
        assert "No process timeline".equals(get("trace.timeline.empty"))
                : "en trace.timeline.empty=" + get("trace.timeline.empty");
        assert "Incoming".equals(get("trace.kind.incoming")) && "Process".equals(get("trace.kind.process"))
                && "Product".equals(get("trace.kind.product")) && "Shipment".equals(get("trace.kind.shipment"))
                : "en trace.kind.* 四名=" + get("trace.kind.incoming") + "/" + get("trace.kind.process")
                  + "/" + get("trace.kind.product") + "/" + get("trace.kind.shipment");
        assert "[Incoming]".equals(getFmt("trace.kind.suffix", "Incoming"))
                : "en trace.kind.suffix(Incoming)=" + getFmt("trace.kind.suffix", "Incoming");
        assert "Step 03".equals(getFmt("trace.step.unit", "03"))
                : "en trace.step.unit(03)=" + getFmt("trace.step.unit", "03");
        // 批 17 锚点（组合层批四收尾 demo：三件演示节）
        assert "Work order report desk".equals(get("demo.component.woreport"))
                : "en demo.component.woreport=" + get("demo.component.woreport");
        assert "BOM explorer".equals(get("demo.component.bomexplorer"))
                : "en demo.component.bomexplorer=" + get("demo.component.bomexplorer");
        assert "Lot traceability".equals(get("demo.component.traceability"))
                : "en demo.component.traceability=" + get("demo.component.traceability");
        assert "10:05:47 · Bending · good 74 / defect 4 / scrap 2 · Shift A"
                .equals(getFmt("demo.woreport.echo", "10:05:47", "Bending", "74", "4", "2", "Shift A"))
                : "en demo.woreport.echo=" + getFmt("demo.woreport.echo",
                        "10:05:47", "Bending", "74", "4", "2", "Shift A");
        assert "Selected: ZC-62 · Bearing seat (qty 2 pcs)"
                .equals(getFmt("demo.bom.echo", "ZC-62", "Bearing seat", "2", "pcs"))
                : "en demo.bom.echo=" + getFmt("demo.bom.echo", "ZC-62", "Bearing seat", "2", "pcs");
        assert "Lot RM-2610-012 · process — · time 2026-09-27"
                .equals(getFmt("demo.trace.echo", "RM-2610-012", get("demo.trace.none"), "2026-09-27"))
                : "en demo.trace.echo=" + getFmt("demo.trace.echo", "RM-2610-012",
                        get("demo.trace.none"), "2026-09-27");
        // 批 20 锚点（批七 P1 AstShellPage 工作台壳：折叠钮 tooltip 双态 + 产品名默认值）
        assert "Collapse sidebar".equals(get("shell.collapse"))
                : "en shell.collapse=" + get("shell.collapse");
        assert "Expand sidebar".equals(get("shell.expand"))
                : "en shell.expand=" + get("shell.expand");
        assert "Admin workbench".equals(get("shell.title.default"))
                : "en shell.title.default=" + get("shell.title.default");
        // 批 21 锚点（批七收尾 demo：聚合分类四节英文名 + 两处参数化回显）
        assert "Workbench shell".equals(get("demo.component.shellpage"))
                : "en demo.component.shellpage=" + get("demo.component.shellpage");
        assert "Drawer form".equals(get("demo.component.formdrawer"))
                : "en demo.component.formdrawer=" + get("demo.component.formdrawer");
        assert "Current page: prod.orders".equals(getFmt("demo.shell.page-echo", "prod.orders"))
                : "en demo.shell.page-echo(prod.orders)=" + getFmt("demo.shell.page-echo", "prod.orders");
        assert "Submitted: ZC-62 × 18 (returned true → drawer closed)"
                .equals(getFmt("demo.formdrawer.echo-submitted", "ZC-62", "18"))
                : "en demo.formdrawer.echo-submitted=" + getFmt("demo.formdrawer.echo-submitted", "ZC-62", "18");
        // 批 20 锚点（AstSkeleton 骨架屏 demo）
        assert "Skeleton".equals(get("demo.component.skeleton"))
                : "en demo.component.skeleton=" + get("demo.component.skeleton");
        assert "Load finished".equals(get("demo.skeleton.stop"))
                : "en demo.skeleton.stop=" + get("demo.skeleton.stop");
        // 批 21 锚点（AstTreeSelect 树形选择：组件名 + 筛选提示）
        assert "TreeSelect".equals(get("demo.component.tree-select"))
                : "en demo.component.tree-select=" + get("demo.component.tree-select");
        assert "Type to filter".equals(get("tree-select.filter-hint"))
                : "en tree-select.filter-hint=" + get("tree-select.filter-hint");
        for (String k : KEYS) {
            String v = get(k);
            if ("pagination.page".equals(k)) {
                assert "".equals(v) : "en pagination.page 应为空串: '" + v + "'";
                continue;
            }
            assert v != null && !v.isEmpty() : "en 包 18 键应全可取且非空: " + k + "=" + v;
        }

        // ③ 三级回落。三包键位一致（spec 强制），键级"en 缺键→基础包"经公共 API 不可触发；
        //    回落第 2 级以包级演练：无语言包的 locale（ja）→ 基础包 zh-CN 值。
        setLocale(Locale.JAPANESE);
        assert "信息".equals(get("common.title.info"))
                : "ja 应回落基础包取 zh-CN 值, got " + get("common.title.info");
        // 第 3 级：三缺（当前包缺 + 基础包缺 + DEFAULTS 缺）→ 回落键名本身并告警一次，
        // 开不开 -ea 都不抛（键名笔误由门禁 I18nKeyCheck 静态发现；自检输出出现缺键告警
        // 时 tools/run-checks.py 判失败）——预期的告警行收进缓冲区，不往控制台漏
        // （漏了门禁会判失败）。
        setLocale(Locale.ENGLISH);
        java.io.PrintStream oldErr = System.err;
        java.io.ByteArrayOutputStream warnBuf = new java.io.ByteArrayOutputStream();
        System.setErr(new java.io.PrintStream(warnBuf, true));
        try {
            String v = get("no.such.key");
            assert "no.such.key".equals(v) : "双缺应返回 key 本身, got " + v;
        } finally {
            System.setErr(oldErr);
        }
        assert new String(warnBuf.toByteArray(), java.nio.charset.StandardCharsets.UTF_8)
                .contains("no.such.key")
            : "缺键告警应带键名, got " + warnBuf.toString();

        // ④ IAE（key/空 key/null locale）
        boolean threw = false;
        try { get(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null key 必须 IAE";
        threw = false;
        try { get(""); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "空 key 必须 IAE";
        threw = false;
        try { setLocale(null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null locale 必须 IAE";
        assert Locale.ENGLISH.equals(getLocale()) : "setLocale(null) 后 locale 应保持不变";

        // ⑤ 切换回 zh：恢复默认现场
        setLocale(Locale.SIMPLIFIED_CHINESE);
        assert "信息".equals(get("common.title.info"))
                : "切回 zh 后应恢复中文值, got " + get("common.title.info");
        assert Locale.SIMPLIFIED_CHINESE.equals(getLocale()) : "getLocale 应为 zh-CN";

        // ⑥ 三包 completeness（i18n 批 1 起）：键集两两相等 + 基础包值 == zh 包值
        //    + 批 1/批 2 键清单齐落（三包 keySet ⊇ BATCH1_KEYS/BATCH2_KEYS）+ en 值非空。
        //    显式加载三包（不经 get 缓存），键位漂移/漏落即刻暴露。
        ResourceBundle base6 = ResourceBundle.getBundle(BUNDLE_BASE, Locale.ROOT, UTF8_CONTROL);
        ResourceBundle zh6 = ResourceBundle.getBundle(BUNDLE_BASE, new Locale("zh", "CN"), UTF8_CONTROL);
        ResourceBundle en6 = ResourceBundle.getBundle(BUNDLE_BASE, Locale.ENGLISH, UTF8_CONTROL);
        // DEFAULTS ⇄ 基础包 双向一致（内嵌中文默认表与资源包防漂移；新增键漏同步即红）
        java.util.Set<String> baseKeys = new java.util.HashSet<String>(base6.keySet());
        java.util.Set<String> onlyDef = new java.util.HashSet<String>(DEFAULTS.keySet());
        onlyDef.removeAll(baseKeys);
        java.util.Set<String> onlyBase = new java.util.HashSet<String>(baseKeys);
        onlyBase.removeAll(DEFAULTS.keySet());
        assert DEFAULTS.keySet().equals(baseKeys)
            : "DEFAULTS 与基础包键集不一致, 仅表有: " + new java.util.TreeSet<String>(onlyDef)
              + ", 仅包有: " + new java.util.TreeSet<String>(onlyBase);
        for (String k : DEFAULTS.keySet())
            assert DEFAULTS.get(k).equals(base6.getString(k))
                : "DEFAULTS 值与基础包不一致: " + k;
        // 包真身校验：若 messages_zh_CN/_en.properties 缺失，getBundle 会静默回落基础包，
        // 键集相等断言即空转——先断言各自命中本语言包。
        assert new Locale("zh", "CN").equals(zh6.getLocale())
                : "zh_CN 应命中 messages_zh_CN.properties, got locale=" + zh6.getLocale();
        assert Locale.ENGLISH.equals(en6.getLocale())
                : "en 应命中 messages_en.properties, got locale=" + en6.getLocale();
        assert base6.keySet().equals(zh6.keySet())
                : "基础包与 zh_CN 包键集不一致, 仅基础包有: " + diffKeys(base6, zh6) + ", 仅 zh 有: " + diffKeys(zh6, base6);
        assert base6.keySet().equals(en6.keySet())
                : "基础包与 en 包键集不一致, 仅基础包有: " + diffKeys(base6, en6) + ", 仅 en 有: " + diffKeys(en6, base6);
        for (String k : BATCH1_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 1 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH2_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 2 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH3_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 3 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH4_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 4 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH5_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 5 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH6_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 6 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH7_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 7 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH8_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 8 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH9_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 9 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH10_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 10 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH11_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 11 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH12_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 12 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH13_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 13 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH14_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 14 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH15_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 15 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH16_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 16 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH17_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 17 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH18_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 18 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH19_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 19 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH20_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 20 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH21_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 21 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH22_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 22 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH23_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 23 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH24_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 24 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH25_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 25 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH26_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 26 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH27_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 27 键三包应齐落, 缺失: " + k;
        }

        for (String k : BATCH28_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 28 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH29_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 29 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH30_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 30 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH31_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 31 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH32_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 32 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH33_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 33 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH34_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 34 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH35_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 35 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH36_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 36 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH37_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 37 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH38_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 38 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH39_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 39 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH40_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 40 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH41_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 41 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH42_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 42 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH43_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 43 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH44_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 44 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH45_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 45 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH46_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 46 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH47_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 47 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH48_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 48 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH49_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 49 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH50_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 50 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH51_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 51 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH52_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 52 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH53_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 53 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH54_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 54 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH55_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 55 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH56_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 56 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH57_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 57 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH58_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 58 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH59_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 59 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH60_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 60 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH61_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 61 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH62_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 62 键三包应齐落, 缺失: " + k;
        }
        for (String k : BATCH63_KEYS) {
            assert base6.keySet().contains(k) : "i18n 批 63 键三包应齐落, 缺失: " + k;
        }
        for (String k : base6.keySet()) {
            assert base6.getString(k).equals(zh6.getString(k))
                    : "基础包值应与 zh_CN 包同值: " + k + " '" + base6.getString(k) + "' vs '" + zh6.getString(k) + "'";
        }
        for (String k : BATCH1_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 1 键不得为空串: " + k;
        }
        for (String k : BATCH2_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 2 键不得为空串: " + k;
        }
        for (String k : BATCH3_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 3 键不得为空串: " + k;
        }
        for (String k : BATCH4_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 4 键不得为空串: " + k;
        }
        for (String k : BATCH5_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 5 键不得为空串: " + k;
        }
        for (String k : BATCH6_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 6 键不得为空串: " + k;
        }
        for (String k : BATCH7_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 7 键不得为空串: " + k;
        }
        for (String k : BATCH8_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 8 键不得为空串: " + k;
        }
        for (String k : BATCH9_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 9 键不得为空串: " + k;
        }
        for (String k : BATCH10_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 10 键不得为空串: " + k;
        }
        for (String k : BATCH11_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 11 键不得为空串: " + k;
        }
        for (String k : BATCH12_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 12 键不得为空串: " + k;
        }
        for (String k : BATCH13_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 13 键不得为空串: " + k;
        }
        for (String k : BATCH14_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 14 键不得为空串: " + k;
        }
        for (String k : BATCH15_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 15 键不得为空串: " + k;
        }
        for (String k : BATCH16_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 16 键不得为空串: " + k;
        }
        for (String k : BATCH17_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 17 键不得为空串: " + k;
        }
        for (String k : BATCH18_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 18 键不得为空串: " + k;
        }
        for (String k : BATCH19_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 19 键不得为空串: " + k;
        }
        for (String k : BATCH20_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 20 键不得为空串: " + k;
        }
        for (String k : BATCH21_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 21 键不得为空串: " + k;
        }
        for (String k : BATCH22_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 22 键不得为空串: " + k;
        }
        for (String k : BATCH23_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 23 键不得为空串: " + k;
        }
        for (String k : BATCH24_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 24 键不得为空串: " + k;
        }
        for (String k : BATCH25_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 25 键不得为空串: " + k;
        }
        for (String k : BATCH26_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 26 键不得为空串: " + k;
        }
        for (String k : BATCH27_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 27 键不得为空串: " + k;
        }

        for (String k : BATCH28_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 28 键不得为空串: " + k;
        }
        for (String k : BATCH29_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 29 键不得为空串: " + k;
        }
        for (String k : BATCH30_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 30 键不得为空串: " + k;
        }
        for (String k : BATCH31_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 31 键不得为空串: " + k;
        }
        for (String k : BATCH32_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 32 键不得为空串: " + k;
        }
        for (String k : BATCH33_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 33 键不得为空串: " + k;
        }
        for (String k : BATCH34_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 34 键不得为空串: " + k;
        }
        for (String k : BATCH35_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 35 键不得为空串: " + k;
        }
        for (String k : BATCH36_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 36 键不得为空串: " + k;
        }
        for (String k : BATCH37_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 37 键不得为空串: " + k;
        }
        for (String k : BATCH38_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 38 键不得为空串: " + k;
        }
        for (String k : BATCH39_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 39 键不得为空串: " + k;
        }
        for (String k : BATCH40_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 40 键不得为空串: " + k;
        }
        for (String k : BATCH41_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 41 键不得为空串: " + k;
        }
        for (String k : BATCH42_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 42 键不得为空串: " + k;
        }
        for (String k : BATCH43_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 43 键不得为空串: " + k;
        }
        for (String k : BATCH44_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 44 键不得为空串: " + k;
        }
        for (String k : BATCH45_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 45 键不得为空串: " + k;
        }
        for (String k : BATCH46_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 46 键不得为空串: " + k;
        }
        for (String k : BATCH47_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 47 键不得为空串: " + k;
        }
        for (String k : BATCH48_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 48 键不得为空串: " + k;
        }
        for (String k : BATCH49_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 49 键不得为空串: " + k;
        }
        for (String k : BATCH50_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 50 键不得为空串: " + k;
        }
        for (String k : BATCH51_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 51 键不得为空串: " + k;
        }
        for (String k : BATCH52_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 52 键不得为空串: " + k;
        }
        for (String k : BATCH53_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 53 键不得为空串: " + k;
        }
        for (String k : BATCH54_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 54 键不得为空串: " + k;
        }
        for (String k : BATCH55_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 55 键不得为空串: " + k;
        }
        for (String k : BATCH56_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 56 键不得为空串: " + k;
        }
        for (String k : BATCH57_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 57 键不得为空串: " + k;
        }
        for (String k : BATCH58_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 58 键不得为空串: " + k;
        }
        for (String k : BATCH59_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 59 键不得为空串: " + k;
        }
        for (String k : BATCH60_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 60 键不得为空串: " + k;
        }
        for (String k : BATCH61_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 61 键不得为空串: " + k;
        }
        for (String k : BATCH62_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 62 键不得为空串: " + k;
        }
        for (String k : BATCH63_KEYS) {
            assert !en6.getString(k).isEmpty() : "en 包批 63 键不得为空串: " + k;
        }
        // demo 演示批起泛化：en 包任意键不得为空串（唯一白名单例外 pagination.page，spec §3）
        for (String k : en6.keySet()) {
            if ("pagination.page".equals(k)) continue;
            assert !en6.getString(k).isEmpty() : "en 包键不得为空串（白名单仅 pagination.page）: " + k;
        }

        // ---- A1 · 2026-10-26 弱引用泄漏防护：离屏注册、强引用即弃 → GC 后自动出表 ----
        int leakBase = localeListeners.liveCount();
        registerOffscreenLocaleProbe();
        assert localeListeners.liveCount() == leakBase + 1 : "离屏注册后活监听器应 +1";
        boolean purged = false;
        for (int i = 0; i < 50 && !purged; i++) {
            System.gc();
            try { Thread.sleep(10); } catch (InterruptedException ignore) { }
            purged = localeListeners.liveCount() == leakBase;
        }
        assert purged : "离屏语言监听器应随 GC 自动出表（A1 弱引用注册表）";

        System.out.println("AstMessages self-check OK");
    }

    /** A1 泄漏探针：独立方法内离屏注册（帧弹出即无强引用）。 */
    private static void registerOffscreenLocaleProbe() {
        addLocaleChangeListener(new LocaleChangeListener() {
            /** 空回调（仅注册表语义测试用）。 */
            public void onLocaleChanged(Locale oldLocale, Locale newLocale) { }
        });
    }

    /** completeness 断言辅助：a 键集中不在 b 键集里的键（消息用；不修改任一集合）。 */
    private static java.util.Set<String> diffKeys(ResourceBundle a, ResourceBundle b) {
        java.util.Set<String> d = new java.util.TreeSet<String>(a.keySet());
        d.removeAll(b.keySet());
        return d;
    }
}
