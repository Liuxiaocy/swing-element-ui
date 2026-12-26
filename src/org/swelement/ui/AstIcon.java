package org.swelement.ui;

import org.swelement.framework.AstDisplayComponent;
import org.swelement.core.Animator;
import org.swelement.core.Easing;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;

/**
 * 图标组件 — Element UI Icon 风格的自绘图标库（无图片文件依赖）。
 * 所有图标用 Graphics2D 路径/线条绘制，可指定颜色和尺寸。
 * <p>
 * 用法（新枚举 API）：
 * AstIcon check = new AstIcon(AstIcon.Type.CHECK, ThemeManager.getCurrent().getSuccess(), 16);
 * AstIcon loading = new AstIcon(AstIcon.Type.LOADING, ThemeManager.getCurrent().getPrimary(), 16);
 * loading.setSpinEnabled(true);
 * <p>
 * 零组件复用（任意 JComponent 内部直接绘制）：
 * AstIcon.paintIcon(g, Type.CARET_DOWN, ThemeManager.getCurrent().getTextRegular(), 12, 0f);
 * <p>
 * 图标清单（112 个，0..1 归一化坐标 ×size）：
 * CHECK, CLOSE, ARROW_UP/DOWN/LEFT/RIGHT, PLUS, MINUS, SEARCH, INFO, SUCCESS,
 * WARNING, ERROR, SETTING, USER, EYE, REFRESH, EDIT, DELETE, EYE_OFF,
 * CALENDAR, CLOCK, STAR, STAR_FILLED, BELL, MESSAGE, MORE, MENU, LINK, LOCATION,
 * PHONE, CAMERA, COLLECTION, UPLOAD, DOWNLOAD, LOCK, UNLOCK, SORT, FILTER_FILLED,
 * FULL_SCREEN, COPY, SHARE, PRINT, CIRCLE_CHECK, CIRCLE_CLOSE, CIRCLE_WARNING,
 * CIRCLE_INFO, QUESTION, LOADING, CARET_UP/DOWN/LEFT/RIGHT,
 * CHEVRON_UP/DOWN/LEFT/RIGHT, DOUBLE_CHEVRON_LEFT/RIGHT, DELETE_FILLED,
 * EQUIPMENT, RUN, STOP, IDLE, DOWN, MAINTENANCE,
 * WAFER, DIE, CASSETTE, LOT, MATERIAL, WAREHOUSE,
 * TEMPERATURE, PRESSURE, FLOW, POWER, RECIPE, THICKNESS,
 * SPLIT, MERGE, BYPASS, REWORK,
 * BARCODE, QRCODE, SCAN, ROUTE, TRAVEL_CARD,
 * ROBOT, BRAIN, SPARKLES, CHAT_AI, TERMINAL, CPU, GRAPH, MICROPHONE, SEND, LIGHTNING,
 * FILE, FOLDER, SAVE, UNDO, REDO, PLAY, PAUSE, ZOOM_IN, ZOOM_OUT, VOLUME, VOLUME_OFF,
 * USER_GROUP, HEART, SHIELD, CODE。
 * SF Symbols 风格线条语言：笔画宽统一 max(1.5, s×0.075) 随 size 缩放
 * （评审批 D S-15 描边加粗：16px→1.5、24px→1.8、32px→2.4），
 * 圆头线帽（CAP_ROUND）+ 圆角连接（JOIN_ROUND），直角/尖角转折用 arc/quad 曲线圆角化；
 * LOADING 可配合 spin 相位旋转（任意型可 spin / pulse——批六十九动画口径）。
 */
public class AstIcon extends AstDisplayComponent implements Icon {
    // --- Icon type enum (新增 API；序号即旧 int 常量值) ---
    /**
     * 图标类型，共 <b>112</b> 个，全部为矢量自绘（线宽随 {@code size} 缩放），下按用途分组：
     * <ul>
     *   <li><b>基础操作</b>：{@link #CHECK} {@link #CLOSE} {@link #PLUS} {@link #MINUS}
     *       {@link #SEARCH} {@link #REFRESH} {@link #EDIT} {@link #DELETE} {@link #COPY}
     *       {@link #SHARE} {@link #PRINT} {@link #SORT} {@link #FILTER_FILLED}
     *       {@link #FULL_SCREEN} {@link #MORE} {@link #MENU} {@link #SETTING}
     *       {@link #LINK} {@link #COLLECTION}</li>
     *   <li><b>方向箭头</b>：{@link #ARROW_UP} {@link #ARROW_DOWN} {@link #ARROW_LEFT}
     *       {@link #ARROW_RIGHT}（实心三角）；{@link #CARET_UP} {@link #CARET_DOWN}
     *       {@link #CARET_LEFT} {@link #CARET_RIGHT}（细箭头，用于展开/收起指示）；
     *       {@link #CHEVRON_UP} {@link #CHEVRON_DOWN} {@link #CHEVRON_LEFT}
     *       {@link #CHEVRON_RIGHT}（细 V 形折线，翻页/轻量导航）；
     *       {@link #DOUBLE_CHEVRON_LEFT} {@link #DOUBLE_CHEVRON_RIGHT}
     *       （双 V 形，翻年/快进快退）</li>
     *   <li><b>状态提示</b>：{@link #INFO} {@link #SUCCESS} {@link #WARNING} {@link #ERROR}
     *       {@link #QUESTION} {@link #LOADING} {@link #CIRCLE_CHECK} {@link #CIRCLE_CLOSE}
     *       {@link #CIRCLE_WARNING} {@link #CIRCLE_INFO} {@link #STAR} {@link #STAR_FILLED}</li>
     *   <li><b>用户与交互</b>：{@link #USER} {@link #EYE} {@link #EYE_OFF} {@link #LOCK}
     *       {@link #UNLOCK} {@link #BELL} {@link #MESSAGE}</li>
     *   <li><b>内容与媒体</b>：{@link #CALENDAR} {@link #CLOCK} {@link #CAMERA} {@link #PHONE}
     *       {@link #LOCATION} {@link #UPLOAD} {@link #DOWNLOAD} {@link #DELETE_FILLED}</li>
     *   <li><b>MES 设备状态</b>：{@link #EQUIPMENT} {@link #RUN} {@link #STOP}
     *       {@link #IDLE} {@link #DOWN} {@link #MAINTENANCE}</li>
     *   <li><b>MES 晶圆物料</b>：{@link #WAFER} {@link #DIE} {@link #CASSETTE}
     *       {@link #LOT} {@link #MATERIAL} {@link #WAREHOUSE}</li>
     *   <li><b>MES 工艺参数</b>：{@link #TEMPERATURE} {@link #PRESSURE} {@link #FLOW} {@link #POWER} {@link #RECIPE} {@link #THICKNESS}</li>
     *   <li><b>MES 批次操作</b>：{@link #SPLIT} {@link #MERGE} {@link #BYPASS} {@link #REWORK}</li>
     *   <li><b>MES 扫码流转</b>：{@link #BARCODE} {@link #QRCODE} {@link #SCAN} {@link #ROUTE} {@link #TRAVEL_CARD}</li>
     *   <li><b>AI / Agent</b>（2026-11-03）：{@link #ROBOT} {@link #BRAIN} {@link #SPARKLES} {@link #CHAT_AI}
     *       {@link #TERMINAL} {@link #CPU} {@link #GRAPH} {@link #MICROPHONE} {@link #SEND} {@link #LIGHTNING}</li>
     *   <li><b>通用补充</b>（2026-11-03）：{@link #FILE} {@link #FOLDER} {@link #SAVE} {@link #UNDO} {@link #REDO}
     *       {@link #PLAY} {@link #PAUSE} {@link #ZOOM_IN} {@link #ZOOM_OUT} {@link #VOLUME} {@link #VOLUME_OFF}
     *       {@link #USER_GROUP} {@link #HEART} {@link #SHIELD} {@link #CODE}</li>
     * </ul>
     * <p>
     * 每个常量的中文说明见各自的 javadoc（IDE 悬停 / 补全时可提示）。
     */
    public enum Type {
        // ---------- 基础操作 ----------
        /** 对勾：选中态 / 成功确认 */
        CHECK,
        /** 关闭：× 号，用于弹窗、标签、抽屉的关闭按钮 */
        CLOSE,
        /** 向上箭头（实心三角）：收起 / 上升 */
        ARROW_UP,
        /** 向下箭头（实心三角）：展开 / 下降 */
        ARROW_DOWN,
        /** 向左箭头（实心三角）：返回 / 后退 */
        ARROW_LEFT,
        /** 向右箭头（实心三角）：前进 / 进入 */
        ARROW_RIGHT,
        /** 加号：新增 / 放大 */
        PLUS,
        /** 减号：移除 / 收起 / 缩小 */
        MINUS,
        /** 放大镜：搜索 */
        SEARCH,
        /** 信息（i）：普通提示、说明性文案前缀 */
        INFO,
        /** 成功（对勾）：操作成功提示 */
        SUCCESS,
        /** 警告（感叹号）：需要注意但非致命 */
        WARNING,
        /** 错误（叉号）：操作失败 / 校验不通过 */
        ERROR,
        /** 齿轮：设置 / 配置 */
        SETTING,
        /** 用户头像轮廓：账号、个人中心 */
        USER,
        /** 睁眼：可见 / 显示密码 */
        EYE,
        /** 循环箭头：刷新 / 重新加载 */
        REFRESH,
        /** 铅笔：编辑 / 修改 */
        EDIT,
        /** 垃圾桶：删除（空心，常规删除） */
        DELETE,
        /** 闭眼（带斜线）：不可见 / 隐藏密码 */
        EYE_OFF,
        /**
         * 返回（带杆左箭头）：页头返回、上级导航（el-icon-back 同款字形）。
         * 插入位在 legacy int 契约锁（ordinal 0–19，见 selfCheck 断言）之后——
         * 新增图标一律从 20 段起插，不得推移已锁定序号。
         */
        BACK,
        /** 日历：日期选择、日程 */
        CALENDAR,
        /** 时钟：时间选择、耗时 */
        CLOCK,
        /** 星标（空心）：未收藏 / 未评分 */
        STAR,
        /** 星标（实心）：已收藏 / 已评分 */
        STAR_FILLED,
        /** 铃铛：通知 / 提醒 */
        BELL,
        /** 消息气泡：消息、留言、会话 */
        MESSAGE,
        /** 三个点：更多操作（更多菜单入口） */
        MORE,
        /** 三横线（汉堡）：菜单 / 导航展开 */
        MENU,
        /** 链条：链接 / 复制链接 */
        LINK,
        /** 定位大头针：地址、位置 */
        LOCATION,
        /** 电话听筒：联系电话 */
        PHONE,
        /** 相机：拍照 / 上传图片 */
        CAMERA,
        /** 收藏夹（书签状）：收藏、加入集合 */
        COLLECTION,
        /** 上传：箭头向上进入托盘 */
        UPLOAD,
        /** 下载：箭头向下离开托盘 */
        DOWNLOAD,
        /** 闭合挂锁：已锁定 / 只读 */
        LOCK,
        /** 打开挂锁：未锁定 / 可编辑 */
        UNLOCK,
        /** 上下双箭头：排序（可按大小切换） */
        SORT,
        /** 实心漏斗：筛选（已启用筛选的实心态） */
        FILTER_FILLED,
        /** 四角外扩：全屏 / 最大化 */
        FULL_SCREEN,
        /** 双页重叠：复制 / 拷贝 */
        COPY,
        /** 节点连线：分享 / 转发 */
        SHARE,
        /** 打印机：打印 / 导出打印 */
        PRINT,
        /** 圆形对勾：步骤已完成、列表项成功（圆形底 + 对勾） */
        CIRCLE_CHECK,
        /** 圆形叉号：步骤失败、列表项错误（圆形底 + 叉） */
        CIRCLE_CLOSE,
        /** 圆形警告：圆形底 + 感叹号 */
        CIRCLE_WARNING,
        /** 圆形信息：圆形底 + i */
        CIRCLE_INFO,
        /** 问号：帮助 / 疑问（常用于 tooltip 触发点） */
        QUESTION,
        /** 加载弧线：loading 态，可配合 {@code setSpinEnabled(true)} 旋转 */
        LOADING,
        /** 细上箭头：展开 / 收起指示（向上，折叠三角） */
        CARET_UP,
        /** 细下箭头：展开 / 收起指示（向下，折叠三角，默认方向） */
        CARET_DOWN,
        /** 细左箭头：上一页 / 向左翻页 */
        CARET_LEFT,
        /** 细右箭头：下一页 / 向右翻页 */
        CARET_RIGHT,
        /** 细 V 形上箭头（chevron）：收起 / 向上轻量导航（区别于实心三角 ARROW_UP 与实心小三角 CARET_UP） */
        CHEVRON_UP,
        /** 细 V 形下箭头（chevron）：展开 / 下拉轻量指示 */
        CHEVRON_DOWN,
        /** 细 V 形左箭头（chevron）：上一张 / 上一页（走马灯、日历、分页的轻量返回） */
        CHEVRON_LEFT,
        /** 细 V 形右箭头（chevron）：下一张 / 下一页（走马灯、级联、分页的轻量前进） */
        CHEVRON_RIGHT,
        /** 双 V 形左箭头（‹‹）：翻到上一年 / 快退（日历年导航） */
        DOUBLE_CHEVRON_LEFT,
        /** 双 V 形右箭头（››）：翻到下一年 / 快进（日历年导航） */
        DOUBLE_CHEVRON_RIGHT,
        /** 实心垃圾桶：删除（危险操作、强调态） */
        DELETE_FILLED,

        // ---------- MES 行业（设备/晶圆/工艺/批次/扫码，2026-09-23 扩展） ----------
        /** 机台设备：设备台账、机台列表 */
        EQUIPMENT,
        /** 运行（圆 + 实心三角）：设备运行态 */
        RUN,
        /** 停机（圆 + 实心方块）：设备停机态 */
        STOP,
        /** 待机（圆 + 双竖条）：设备待机/闲置态 */
        IDLE,
        /** 故障（八角 + 实心横杠）：设备故障/报警停机 */
        DOWN,
        /** 保养（扳手）：设备保养/维修（PM） */
        MAINTENANCE,
        /** 晶圆（外圆 + die 网格 + 底部 notch）：硅片、晶圆相关页面 */
        WAFER,
        /** 芯粒（2×2 分格正方形）：die、颗粒 */
        DIE,
        /** 硅片盒（开口容器 + 晶圆侧视线）：cassette、花篮 */
        CASSETTE,
        /** 批次（叠放两层）：lot、批次列表 */
        LOT,
        /** 物料（纸箱 + 开盖）：物料、耗材 */
        MATERIAL,
        /** 仓库（山墙房形 + 门）：仓库、库存 */
        WAREHOUSE,
        /** 温度（温度计）：温度工艺参数 */
        TEMPERATURE,
        /** 压力（表盘 + 指针）：压力工艺参数 */
        PRESSURE,
        /** 流量（三条波线）：流量工艺参数 */
        FLOW,
        /** 电力（闪电轮廓）：电压/功率工艺参数 */
        POWER,
        /** 配方（文件 + 参数行）：recipe、程序 */
        RECIPE,
        /** 厚度（上下被测面 + 双向箭头）：厚度/尺寸测量 */
        THICKNESS,
        /** 拆批（一入两出，实心节点）：批次拆分 */
        SPLIT,
        /** 合批（两入一出，实心节点）：批次合并 */
        MERGE,
        /** 跳站（拱形绕过站点）：bypass、越站 */
        BYPASS,
        /** 返工（U 形回转箭头）：rework、重入 */
        REWORK,
        /** 条码（粗细相间竖条 + 基线）：一维码 */
        BARCODE,
        /** 二维码（三个定位角框 + 数据点）：QR 码 */
        QRCODE,
        /** 扫码（四角取景框 + 扫描中线）：扫码枪输入 */
        SCAN,
        /** 工序流转（S 形路径 + 三节点）：route、工艺路线 */
        ROUTE,
        /** 随工单（文件 + 行内容 + 签名条）：travel card、批次单据 */
        TRAVEL_CARD,
        // ---------- AI / Agent（2026-11-03 扩展：AI 应用界面高频图形） ----------
        /** 机器人（天线 + 头 + 双眼）：AI 助手、agent 主体；推荐 pulse 呼吸 */
        ROBOT,
        /** 大脑（双叶轮廓 + 中缝 + 突触点）：模型/推理；推荐 pulse */
        BRAIN,
        /** 星芒（一大两小四角星）：AI 能力标志 glyph；推荐 pulse（闪烁感） */
        SPARKLES,
        /** AI 对话（气泡 + 星芒）：chat with AI；推荐 pulse */
        CHAT_AI,
        /** 终端（方框 + &gt;_ 提示符）：命令行/agent 执行环境 */
        TERMINAL,
        /** 芯片（方核 + 四边引脚）：算力/推理硬件；推荐 spin */
        CPU,
        /** 知识图谱（三节点连线）：agent 编排/依赖图 */
        GRAPH,
        /** 麦克风：语音输入/输出；推荐 pulse */
        MICROPHONE,
        /** 发送（纸飞机 + 折线）：发送消息 */
        SEND,
        /** 闪电（实心折线 bolt）：快速推理/低延迟；推荐 pulse */
        LIGHTNING,
        // ---------- 通用补充（2026-11-03 扩展：桌面应用高频缺口） ----------
        /** 文件（折角页 + 内容行）：文档 */
        FILE,
        /** 文件夹（带页签）：目录 */
        FOLDER,
        /** 保存（软盘 + 标签槽）：save */
        SAVE,
        /** 撤销（左端左向箭头 + 右绕半圆弧的「返回」钩形）：undo */
        UNDO,
        /** 重做（撤销的水平镜像）：redo */
        REDO,
        /** 播放（实心三角）：通用媒体控制（RUN 为工业态色语义，此为黑白通用） */
        PLAY,
        /** 暂停（双圆角竖条）：通用媒体控制 */
        PAUSE,
        /** 放大（放大镜 + 十字）：zoom in */
        ZOOM_IN,
        /** 缩小（放大镜 + 竖线）：zoom out */
        ZOOM_OUT,
        /** 音量（喇叭 + 双声波弧）：声音开；推荐 pulse */
        VOLUME,
        /** 静音（喇叭 + 叉）：声音关 */
        VOLUME_OFF,
        /** 团队（双人）：用户组/协作 */
        USER_GROUP,
        /** 收藏（心形轮廓）：点赞/收藏 */
        HEART,
        /** 安全（盾牌 + 对勾）：权限/防护 */
        SHIELD,
        /** 代码（双 chevron + 斜杠）：源码视图（TERMINAL 为终端，此为代码） */
        CODE
    }

    private static final Type[] TYPES = Type.values();

    // --- 旧 int 常量（值 = 枚举序号，向后兼容；自检锁定一致性） ---
    public static final int CHECK = Type.CHECK.ordinal();
    public static final int CLOSE = Type.CLOSE.ordinal();
    public static final int ARROW_UP = Type.ARROW_UP.ordinal();
    public static final int ARROW_DOWN = Type.ARROW_DOWN.ordinal();
    public static final int ARROW_LEFT = Type.ARROW_LEFT.ordinal();
    public static final int ARROW_RIGHT = Type.ARROW_RIGHT.ordinal();
    public static final int PLUS = Type.PLUS.ordinal();
    public static final int MINUS = Type.MINUS.ordinal();
    public static final int SEARCH = Type.SEARCH.ordinal();
    public static final int INFO = Type.INFO.ordinal();
    public static final int SUCCESS = Type.SUCCESS.ordinal();
    public static final int WARNING = Type.WARNING.ordinal();
    public static final int ERROR = Type.ERROR.ordinal();
    public static final int SETTING = Type.SETTING.ordinal();
    public static final int USER = Type.USER.ordinal();
    public static final int EYE = Type.EYE.ordinal();
    public static final int REFRESH = Type.REFRESH.ordinal();
    public static final int EDIT = Type.EDIT.ordinal();
    public static final int DELETE = Type.DELETE.ordinal();
    public static final int EYE_OFF = Type.EYE_OFF.ordinal();

    /** 当前图标类型。 */
    private Type type;
    /** 图标前景色；null = 跟随主题（每次 paint 现取主题色——W15-T3 陷阱⑨推翻）。 */
    private Color color;
    /** 图标边长（px），范围 [12, 64]。 */
    private int size;
    /** 旋转相位（弧度），用于 LOADING 等图标的自旋动画。 */
    private float spinPhase = 0f;
    /** 旋转循环动画（共享时钟 Animator），仅在 spin 启用时运行。 */
    private final Animator spinLoop;
    /** spin 语义意图（组件应处于旋转态）：移出层级暂停、重挂恢复的依据（perf-idle ②）。 */
    private boolean spinWanted;
    /** 旋转周期（ms）= 40ms × 16 步（每步 π/8 rad）：与旧 40ms×π/8rad/tick 转速逐毫秒一致。 */
    private static final int SPIN_CYCLE_MS = 640;
    /** 呼吸相位包络（0=静息满尺寸；cos 半波 0→1→0）。 */
    private float pulseT;
    /** 呼吸循环动画（共享时钟 Animator），仅 pulse 启用时运行。 */
    private final Animator pulseLoop;
    /** pulse 语义意图：removeNotify 暂停、addNotify 恢复（与 spin 同律，perf-idle ②）。 */
    private boolean pulseWanted;
    /** 呼吸周期（ms）：状态提示节奏——比 spin 慢（自旋语义是"进行中"，呼吸语义是"存在感"）。 */
    private static final int PULSE_CYCLE_MS = 1600;
    /** 呼吸幅度：向内缩 12%。只缩不放——图标盒即绘制界，放大即四边裁切（FloatButton 同坑）。 */
    static final float PULSE_AMPLITUDE = 0.12f;

    /** 画入进度（1=完成态）；√/× 状态图标的一次性画入（批六十九二期）。 */
    private float drawProgress = 1f;
    /** 画入一次性动画（go ≤ animBase 自释放——非循环，无空闲负担）。 */
    private final Animator drawInAnim;

    /**
     * 使用旧版 int 常量构造图标，默认颜色和 16px 尺寸。
     *
     * @param type 图标类型常量（对应 {@link Type} 枚举序号）
     */
    public AstIcon(int type) {
        this(type, ThemeManager.getCurrent().getTextRegular(), 16);
    }

    /**
     * 使用旧版 int 常量构造图标，指定颜色和尺寸。
     *
     * @param type  图标类型常量
     * @param color 前景色
     * @param size  边长（px），范围 [12, 64]
     */
    public AstIcon(int type, Color color, int size) {
        this(typeOf(type), color, size);
    }

    /**
     * 使用枚举类型构造图标，默认颜色和 16px 尺寸。
     *
     * @param type 图标类型枚举
     */
    public AstIcon(Type type) {
        this(type, ThemeManager.getCurrent().getTextRegular(), 16);
    }

    /**
     * 使用枚举类型构造图标，指定颜色和尺寸。
     *
     * <p>初始颜色契约（W15-T3 后）：构造器仍要求显式颜色（不能为 null）；
     * 要<b>跟随主题</b>请在构造后调 {@link #setThemeColor()} 或 {@link #setColor(null)}。</p>
     *
     * @param type  图标类型枚举，不能为 null
     * @param color 前景色，不能为 null
     * @param size  边长（px），范围 [12, 64]
     * @throws IllegalArgumentException 参数不合法时抛出
     */
    public AstIcon(Type type, Color color, int size) {
        if (type == null) throw failConstruction("type must not be null");
        if (color == null) throw failConstruction("color must not be null");
        if (size < 12 || size > 64) throw failConstruction("size must be in [12,64]");
        this.type = type;
        this.color = color;
        this.size = size;
        // 旋转收编共享时钟：spinPhase 由循环相位 v∈[0,1) 映射为 0..2π，
        // 周期 640ms 与旧 40ms×π/8 逐步等速；每轮从 0 起步（旋转周期性 → 视觉等价）。
        spinLoop = new Animator(SPIN_CYCLE_MS, Easing::linear, new Animator.Listener() {
            public void update(float v) {
                spinPhase = v * 2f * (float) Math.PI;
                repaint();
            }
        });
        // 呼吸收编共享时钟（批六十九，一期动画图标路线 B）：包络 = cos 半波，
        // 相位 0 静息满尺寸（禁用动画/基线快照确定性直落此态）。
        pulseLoop = new Animator(PULSE_CYCLE_MS, Easing::linear, new Animator.Listener() {
            public void update(float v) {
                pulseT = pulseEnvelope(v);
                repaint();
            }
        });
        // 画入（批六十九二期）：画入档 600ms（两段式形变需可读时长）+ easeInOut 匀称分段
        drawInAnim = new Animator(theme().getAnimDrawIn(), Easing::easeInOut, new Animator.Listener() {
            public void update(float v) {
                drawProgress = v;
                repaint();
            }
        });
    }

    /**
     * 将旧版 int 常量转换为枚举类型。
     *
     * @param t 图标类型序号
     * @return 对应的 {@link Type} 枚举值
     * @throws IllegalArgumentException 序号越界时抛出
     */
    private static Type typeOf(int t) {
        if (t < 0 || t >= TYPES.length)
            throw new IllegalArgumentException("invalid icon type: " + t);
        return TYPES[t];
    }

    /**
     * 获取图标类型（旧版 int 常量）。
     *
     * @return 图标类型序号
     */
    public int getType() {
        return type.ordinal();
    }

    /**
     * 获取图标类型枚举。
     *
     * @return 当前 {@link Type} 枚举值
     */
    public Type getTypeEnum() {
        return type;
    }

    /**
     * 获取图标前景色。
     *
     * @return 当前颜色；null = 跟随主题（{@link #setColor(null)}/{@link #setThemeColor()}
     *         后的哨兵值——每次 paint 现取主题色，W15-T3）
     */
    public Color getColor() {
        return color;
    }

    /**
     * 获取图标边长（px）。
     *
     * @return 边长值
     */
    public int getSizeValue() {
        return size;
    }

    /**
     * 通过旧版 int 常量设置图标类型。
     *
     * @param t 图标类型序号
     */
    public void setType(int t) {
        setType(typeOf(t));
    }

    /**
     * 通过枚举设置图标类型，设置后自动重绘。
     *
     * @param t 图标类型枚举，不能为 null
     */
    public void setType(Type t) {
        if (t == null) throw new IllegalArgumentException("type must not be null");
        this.type = t;
        repaint();
    }

    /**
     * 设置图标前景色，设置后自动重绘（W15-T3 陷阱⑨推翻——行为变化，随 T7 CHANGELOG 声明）：
     * {@code null} 不再抛 {@code IllegalArgumentException}，表示<b>跟随主题</b>——每次
     * 绘制现取主题色（状态图标取语义色 token：INFO→getInfo、SUCCESS→getSuccess、
     * WARNING→getWarning、ERROR→getDanger；其余类型取 {@code getTextRegular()}），
     * 主题切换后下次绘制自动换色；显式颜色恒定使用。
     * <p>具名等价口：{@link #setThemeColor()}（语义与 {@code setColor(null)} 等效，
     * javadoc 写死关系）。
     *
     * @param c 前景色；null = 跟随主题
     */
    public void setColor(Color c) {
        this.color = c;
        repaint();
    }

    /**
     * 跟随主题色（W15-T3 具名口）：与 {@code setColor(null)} 语义<b>等效</b>——每次绘制
     * 现取主题色（状态图标取语义色 token、其余取 {@code getTextRegular()}），主题切换后
     * 自动换色；显式色恢复走 {@link #setColor(Color)}。
     */
    public void setThemeColor() {
        this.color = null;
        repaint();
    }

    /**
     * 有效前景色（绘制单源）：显式色优先；null（跟随主题）现取主题 token——状态图标
     * 取语义色（INFO→getInfo、SUCCESS→getSuccess、WARNING→getWarning、ERROR→getDanger，
     * 与静态绘制器 null 回落契约同源），其余类型取 {@code getTextRegular()}。
     */
    private Color effectiveColor() {
        if (color != null) return color;
        Theme t = ThemeManager.getCurrent();
        switch (type) {
            case INFO:    return t.getInfo();
            case SUCCESS: return t.getSuccess();
            case WARNING: return t.getWarning();
            case ERROR:   return t.getDanger();
            default:      return t.getTextRegular();
        }
    }

    /**
     * 设置图标边长（px），设置后自动重新布局并重绘。
     *
     * @param s 边长值，范围 [12, 64]
     */
    public void setSizeValue(int s) {
        if (s < 12 || s > 64) throw new IllegalArgumentException("size must be in [12,64]");
        this.size = s;
        revalidate();
        repaint();
    }

    /** LOADING 等图标的旋转动画（默认关）。
     *  @param on true 开启旋转，false 停止旋转并复位相位 */
    public void setSpinEnabled(boolean on) {
        spinWanted = on;   // 记录语义意图：removeNotify 暂停后，addNotify 按此恢复（perf-idle ②）
        if (on) {
            spinLoop.goLoop(SPIN_CYCLE_MS);
        } else {
            spinLoop.stop();
            spinPhase = 0f; // 复位相位（goLoop 起步也从 0，语义闭环）
        }
    }

    /**
     * 移出显示层级时补停自旋循环（perf-idle ②）。
     * <p>
     * spinLoop 是本组件<b>直持</b>的 Animator（不经 AnimationManager），基类 removeNotify
     * 的 {@code anim.stopAll()} 管不到它——不在此停，图标移出层级（切页/关窗）后循环仍注册
     * 在共享时钟上空转（每帧 update+repaint 打到不可见组件），并把这枚图标钉在时钟活跃集里。
     * <p>
     * 行为不变论证：移出层级的组件不产像素，停掉其自旋对外零差别；重挂由
     * {@link #addNotify()} 按 {@code spinWanted} 恢复（周期性旋转，重启相位 0 视觉等价）。
     */
    @Override
    public void removeNotify() {
        super.removeNotify();   // 先 super（库内纪律，AstAbstractComponent.removeNotify 同序）
        spinLoop.stop();
        pulseLoop.stop();   // 呼吸同律（批六十九）
        if (drawInAnim.isRunning()) {   // 画入中断即定格完成态（一次性：重挂不续播）
            drawInAnim.stop();
            drawProgress = 1f;
        }
    }

    /**
     * 重新加入显示层级时恢复自旋：spin 语义仍开启（setSpinEnabled(true) 后曾移出层级）则重启；
     * {@code isRunning} 守卫保证常规入层（本来就在转）不重置相位、不重复注册。
     */
    @Override
    public void addNotify() {
        super.addNotify();
        if (spinWanted && !spinLoop.isRunning()) {
            spinLoop.goLoop(SPIN_CYCLE_MS);
        }
        if (pulseWanted && !pulseLoop.isRunning()) {   // 呼吸同律（批六十九）
            pulseLoop.goLoop(PULSE_CYCLE_MS);
        }
    }

    /**
     * 判断旋转动画是否正在运行。
     *
     * @return 正在旋转返回 true
     */
    public boolean isSpinRunning() {
        return spinLoop.isRunning();
    }

    /**
     * 获取当前旋转相位（弧度）。
     *
     * @return 旋转相位值
     */
    public float getSpinPhase() {
        return spinPhase;
    }

    /**
     * 呼吸（脉冲）动画（批六十九一期，默认关）：图标绕中心向内缩 12% 的正弦呼吸，
     * 周期 1.6s——状态图标的"存在感"提示（告警 / 待处理红点语义）。与 spin 同律：
     * 生命周期意图记忆（removeNotify 暂停 / addNotify 恢复）、禁用动画直落静息满尺寸。
     *
     * @param on true 开启呼吸，false 停止并复位包络（满尺寸）
     */
    public void setPulseEnabled(boolean on) {
        pulseWanted = on;   // 语义意图：与 spinWanted 同律（perf-idle ②）
        if (on) {
            pulseLoop.goLoop(PULSE_CYCLE_MS);
        } else {
            pulseLoop.stop();
            pulseT = 0f;   // 复位包络（静息满尺寸——与禁用动画终态一致）
        }
    }

    /** @return 呼吸动画是否正在运行 */
    public boolean isPulseRunning() {
        return pulseLoop.isRunning();
    }

    /** @return 当前呼吸包络（0=满尺寸 … 1=最深） */
    public float getPulseEnvelope() {
        return pulseT;
    }

    /** 呼吸包络：循环相位 v∈[0,1) → [0,1]（余弦半波——0 起步满尺寸、半周期最深、整周期回满）。 */
    static float pulseEnvelope(float v) {
        return 0.5f - 0.5f * (float) Math.cos(v * 2f * (float) Math.PI);
    }

    /** 呼吸缩放：包络 0 → 1.0（静息满尺寸），包络 1 → 1 − 幅度（0.88，向内缩）。 */
    static float pulseScale(float envelope) {
        return 1f - PULSE_AMPLITUDE * envelope;
    }

    /**
     * 播放画入（批六十九二期，一次性画入档 600ms 过渡）：CIRCLE_CHECK / CIRCLE_CLOSE
     * 的圆环扫入 + √/× 符号段长画入；其余类型无视觉差异（画入字形范围 V1 申报）。
     * 一次性 go ≤ 时长自释放（非循环，无空闲负担）；禁用动画直落完成态。
     */
    public void playDrawIn() {
        drawInAnim.go(0f, 1f);
    }

    /** @return 画入动画是否正在运行 */
    public boolean isDrawInRunning() {
        return drawInAnim.isRunning();
    }

    /** @return 当前画入进度（1=完成） */
    public float getDrawProgress() {
        return drawProgress;
    }

    /**
     * 首选尺寸 = size×size（正方形图标）。
     */
    @Override
    public Dimension getPreferredSize() {
        return new Dimension(size, size);
    }

    /**
     * 最小尺寸与首选一致。
     */
    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    /**
     * 图标宽（Icon 契约）= size。
     */
    @Override
    public int getIconWidth() {
        return size;
    }

    /**
     * 图标高（Icon 契约）= size。
     */
    @Override
    public int getIconHeight() {
        return size;
    }

    /**
     * Icon 契约绘制：在指定位置以当前旋转相位绘制矢量图标（供 JLabel/JButton 等
     * 宿主使用；组件自绘走 {@code paintComponent} 同一底层绘制函数）。
     * 颜色经 {@link #effectiveColor()} 单源解析（null 跟随主题现取，W15-T3）。
     */
    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.translate(x, y);
        AstIcon.paintIcon(g2, type, effectiveColor(), size, spinPhase);
        g2.dispose();
    }

    /**
     * 组件自绘：在组件原点按类型/颜色/尺寸与旋转相位绘制矢量图标（自旋动画驱动
     * spinPhase）。颜色经 {@link #effectiveColor()} 单源解析（null 跟随主题现取，W15-T3）。
     */
    @Override
    protected void paintComponent(Graphics g) {
        Color effective = effectiveColor();
        if (pulseT <= 0f) {
            paintIcon((Graphics2D) g, type, effective, size, spinPhase, drawProgress);
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            // 呼吸：绕中心向内缩（scale ≤ 1 恒在盒内——不裁切、不占邻位）
            float s = pulseScale(pulseT);
            float cx = size / 2f, cy = size / 2f;
            g2.translate(cx, cy);
            g2.scale(s, s);
            g2.translate(-cx, -cy);
            paintIcon(g2, type, effective, size, spinPhase, drawProgress);
        } finally {
            g2.dispose();
        }
    }

    /**
     * 静态绘制器 — 任意组件可零实例调用。
     *
     * @param g    目标画布（调用方坐标原点即图标左上角）
     * @param t    图标类型
     * @param c    前景色（S-7 落地：INFO/SUCCESS/WARNING/ERROR 状态图标同样跟随传入色，
     *             与其余图标「颜色由调用方定」契约一致；语义色由调用方传 theme token，
     *             语义色圆底 + 白色符号的图标内部用白色画符号。评审批 D 恢复评审原意：
     *             状态图标传 {@code null} 回落当前主题语义色，其余类型传 {@code null}
     *             仍抛 IllegalArgumentException；实例路径（构造器/setColor）保持非空契约不变）
     * @param size 边长 [12,64]
     * @param spin 旋转相位（弧度，绕图标中心；LOADING 自旋用，通常传 0）
     */
    public static void paintIcon(Graphics2D g, Type t, Color c, int size, float spin) {
        paintIcon(g, t, c, size, spin, 1f);   // 旧签名 = 完成态（批六十九二期源码兼容）
    }

    /**
     * 六参重载（批六十九二期）：drawProgress 画入进度 [0,1]（夹取）——CIRCLE_CHECK /
     * CIRCLE_CLOSE 的圆环按进度扫入、√/× 符号按段长比例画入；1 = 与旧签名逐像素一致
     * 的完成态；其余类型忽略该参数（画入字形范围 V1 申报：√/×）。
     *
     * @param drawProgress 画入进度 [0,1]（1=完成）
     */
    public static void paintIcon(Graphics2D g, Type t, Color c, int size, float spin,
            float drawProgress) {
        if (drawProgress < 0f) drawProgress = 0f;
        if (drawProgress > 1f) drawProgress = 1f;
        if (g == null) throw new IllegalArgumentException("graphics must not be null");
        if (t == null) throw new IllegalArgumentException("type must not be null");
        if (c == null) {
            // 评审批 D（AstIcon 状态图标传色契约）：状态图标 null → 回落当前主题语义色
            // （INFO→getInfo、SUCCESS→getSuccess、WARNING→getWarning、ERROR→getDanger）；
            // 其余类型 null 仍非法（非状态图标无语义色可回落）。
            if (t == Type.INFO) c = ThemeManager.getCurrent().getInfo();
            else if (t == Type.SUCCESS) c = ThemeManager.getCurrent().getSuccess();
            else if (t == Type.WARNING) c = ThemeManager.getCurrent().getWarning();
            else if (t == Type.ERROR) c = ThemeManager.getCurrent().getDanger();
            else throw new IllegalArgumentException("color must not be null");
        }
        if (size < 12 || size > 64) throw new IllegalArgumentException("size must be in [12,64]");
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        if (spin != 0f) {
            double half = size / 2.0;
            g2.rotate(spin, half, half);
        }
        g2.setColor(c);
        // 2026-11-30 审计（挂账清偿）：字形坐标系 0..1s、描边半宽 0.75px（12px 盒占 6%）——
        // ~40 型墨迹贴边（margin=0，父组件按盒裁剪时剃 1px）。统一安全内缩 5%（居中缩放），
        // 12px 盒留白 ~0.6px、48px 盒 ~2.4px；字形间距观感不变，"全型墨迹不出盒"守护钉仍成立
        double insetHalf = size * 0.025;
        g2.scale((size - 2 * insetHalf) / (double) size, (size - 2 * insetHalf) / (double) size);
        g2.translate(insetHalf, insetHalf);
        draw(g2, t, (float) size, drawProgress);
        g2.dispose();
    }

    private static void draw(Graphics2D g2, Type t, float s, float progress) {
        switch (t) {
            case CHECK: drawCheck(g2, s); break;
            case CLOSE: drawClose(g2, s); break;
            case ARROW_UP: drawArrow(g2, s, 0); break;
            case ARROW_DOWN: drawArrow(g2, s, 1); break;
            case ARROW_LEFT: drawArrow(g2, s, 2); break;
            case ARROW_RIGHT: drawArrow(g2, s, 3); break;
            case BACK: drawBack(g2, s); break;
            case PLUS: drawPlusMinus(g2, s, true); break;
            case MINUS: drawPlusMinus(g2, s, false); break;
            case SEARCH: drawSearch(g2, s); break;
            case INFO:
                drawInfoCircle(g2, s, g2.getColor());   // S-7 落地：状态图标跟随调用方传入色（评审 AstIcon 节：与其余图标「颜色由调用方定」契约一致）
                drawInfo(g2, s);
                break;
            case SUCCESS:
                drawInfoCircle(g2, s, g2.getColor());
                drawCheckWhite(g2, s);
                break;
            case WARNING: drawTriangle(g2, s, g2.getColor()); break;
            case ERROR:
                drawInfoCircle(g2, s, g2.getColor());
                drawXWhite(g2, s);
                break;
            case SETTING: drawSetting(g2, s); break;
            case USER: drawUser(g2, s); break;
            case EYE: drawEye(g2, s); break;
            case REFRESH: drawRefresh(g2, s); break;
            case EDIT: drawEdit(g2, s); break;
            case DELETE: drawDelete(g2, s); break;
            case EYE_OFF: drawEyeOff(g2, s); break;
            case CALENDAR: drawCalendar(g2, s); break;
            case CLOCK: drawClock(g2, s); break;
            case STAR: drawStar(g2, s, false); break;
            case STAR_FILLED: drawStar(g2, s, true); break;
            case BELL: drawBell(g2, s); break;
            case MESSAGE: drawMessage(g2, s); break;
            case MORE: drawMore(g2, s); break;
            case MENU: drawMenu(g2, s); break;
            case LINK: drawLink(g2, s); break;
            case LOCATION: drawLocation(g2, s); break;
            case PHONE: drawPhone(g2, s); break;
            case CAMERA: drawCamera(g2, s); break;
            case COLLECTION: drawCollection(g2, s); break;
            case UPLOAD: drawUploadDownload(g2, s, true); break;
            case DOWNLOAD: drawUploadDownload(g2, s, false); break;
            case LOCK: drawLock(g2, s, false); break;
            case UNLOCK: drawLock(g2, s, true); break;
            case SORT: drawSort(g2, s); break;
            case FILTER_FILLED: drawFilterFilled(g2, s); break;
            case FULL_SCREEN: drawFullScreen(g2, s); break;
            case COPY: drawCopy(g2, s); break;
            case SHARE: drawShare(g2, s); break;
            case PRINT: drawPrint(g2, s); break;
            case CIRCLE_CHECK: drawCircleGlyph(g2, s, 0, progress); break;
            case CIRCLE_CLOSE: drawCircleGlyph(g2, s, 1, progress); break;
            case CIRCLE_WARNING: drawCircleGlyph(g2, s, 2, 1f); break;   // 画入范围：√/×
            case CIRCLE_INFO: drawCircleGlyph(g2, s, 3, 1f); break;
            case QUESTION: drawQuestion(g2, s); break;
            case LOADING: drawLoading(g2, s); break;
            case CARET_UP: drawCaret(g2, s, 0); break;
            case CARET_DOWN: drawCaret(g2, s, 1); break;
            case CARET_LEFT: drawCaret(g2, s, 2); break;
            case CARET_RIGHT: drawCaret(g2, s, 3); break;
            case CHEVRON_UP: drawChevron(g2, s, 0); break;
            case CHEVRON_DOWN: drawChevron(g2, s, 1); break;
            case CHEVRON_LEFT: drawChevron(g2, s, 2); break;
            case CHEVRON_RIGHT: drawChevron(g2, s, 3); break;
            case DOUBLE_CHEVRON_LEFT: drawDoubleChevron(g2, s, 2); break;
            case DOUBLE_CHEVRON_RIGHT: drawDoubleChevron(g2, s, 3); break;
            case DELETE_FILLED: drawDeleteFilled(g2, s); break;
            case EQUIPMENT: drawEquipment(g2, s); break;
            case RUN: drawRun(g2, s); break;
            case STOP: drawStop(g2, s); break;
            case IDLE: drawIdle(g2, s); break;
            case DOWN: drawDown(g2, s); break;
            case MAINTENANCE: drawMaintenance(g2, s); break;
            case WAFER: drawWafer(g2, s); break;
            case DIE: drawDie(g2, s); break;
            case CASSETTE: drawCassette(g2, s); break;
            case LOT: drawLot(g2, s); break;
            case MATERIAL: drawMaterial(g2, s); break;
            case WAREHOUSE: drawWarehouse(g2, s); break;
            case TEMPERATURE: drawTemperature(g2, s); break;
            case PRESSURE: drawPressure(g2, s); break;
            case FLOW: drawFlow(g2, s); break;
            case POWER: drawPower(g2, s); break;
            case RECIPE: drawRecipe(g2, s); break;
            case THICKNESS: drawThickness(g2, s); break;
            case SPLIT: drawSplit(g2, s); break;
            case MERGE: drawMerge(g2, s); break;
            case BYPASS: drawBypass(g2, s); break;
            case REWORK: drawRework(g2, s); break;
            case BARCODE: drawBarcode(g2, s); break;
            case QRCODE: drawQrcode(g2, s); break;
            case SCAN: drawScan(g2, s); break;
            case ROUTE: drawRoute(g2, s); break;
            case TRAVEL_CARD: drawTravelCard(g2, s); break;
            // AI / Agent（2026-11-03）
            case ROBOT: drawRobot(g2, s); break;
            case BRAIN: drawBrain(g2, s); break;
            case SPARKLES: drawSparkles(g2, s); break;
            case CHAT_AI: drawChatAi(g2, s); break;
            case TERMINAL: drawTerminal(g2, s); break;
            case CPU: drawCpu(g2, s); break;
            case GRAPH: drawGraph(g2, s); break;
            case MICROPHONE: drawMicrophone(g2, s); break;
            case SEND: drawSend(g2, s); break;
            case LIGHTNING: drawLightning(g2, s); break;
            // 通用补充（2026-11-03）
            case FILE: drawFile(g2, s); break;
            case FOLDER: drawFolder(g2, s); break;
            case SAVE: drawSave(g2, s); break;
            case UNDO: drawUndo(g2, s); break;
            case REDO: drawRedo(g2, s); break;
            case PLAY: drawPlay(g2, s); break;
            case PAUSE: drawPause(g2, s); break;
            case ZOOM_IN: drawZoom(g2, s, true); break;
            case ZOOM_OUT: drawZoom(g2, s, false); break;
            case VOLUME: drawVolume(g2, s); break;
            case VOLUME_OFF: drawVolumeOff(g2, s); break;
            case USER_GROUP: drawUserGroup(g2, s); break;
            case HEART: drawHeart(g2, s); break;
            case SHIELD: drawShield(g2, s); break;
            case CODE: drawCode(g2, s); break;
            default: break;
        }
    }

    // ============ 原有 20 图标 ============

    /**
     * SF Symbols 风格统一笔画宽度：随图标尺寸 s 缩放（s×0.075），下限 1.5px。
     * <p>评审批 D（S-15 描边偏细）：原 max(1.0, s×0.0625) 在 16px 仅 1px 描边，小尺寸
     * 偏淡偏虚；EP/SF 惯例 16px 约 1.5px。改 {@code max(1.5, s×0.075)}：
     * 16px→1.5、24px→1.8、32px→2.4。</p>
     *
     * @param s 图标边长
     * @return 笔画宽度（px）
     */
    private static float strokeW(float s) {
        return Math.max(1.5f, s * 0.075f);
    }

    /** 统一画笔：{@link #strokeW} 宽度 + 圆头线帽 + 圆角连接（SF 风格核心参数）。 */
    private static void stroke(Graphics2D g2, float s) {
        g2.setStroke(new BasicStroke(strokeW(s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    }

    private static void drawCheck(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.18f, s * 0.52f);
        p.lineTo(s * 0.40f, s * 0.72f);
        // 勾的拐点用二次曲线圆角化（SF 风格）
        p.quadTo(s * 0.44f, s * 0.76f, s * 0.48f, s * 0.72f);
        p.lineTo(s * 0.82f, s * 0.26f);
        g2.draw(p);
    }

    private static void drawClose(Graphics2D g2, float s) {
        stroke(g2, s);
        float m = s * 0.25f, mx = s * 0.75f;
        g2.draw(new Line2D.Float(m, m, mx, mx));
        g2.draw(new Line2D.Float(m, mx, mx, m));
    }

    private static void drawArrow(Graphics2D g2, float s, int dir) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        // dir: 0=up,1=down,2=left,3=right（连续折线绘制，JOIN_ROUND 圆化箭头尖角）
        float cx = cx(s);
        if (dir == 0) {
            p.moveTo(s * 0.2f, s * 0.55f);
            p.lineTo(cx, s * 0.2f);
            p.lineTo(s * 0.8f, s * 0.55f);
            g2.draw(p);
            g2.draw(new Line2D.Float(cx, s * 0.2f, cx, s * 0.8f));
        } else if (dir == 1) {
            p.moveTo(s * 0.2f, s * 0.45f);
            p.lineTo(cx, s * 0.8f);
            p.lineTo(s * 0.8f, s * 0.45f);
            g2.draw(p);
            g2.draw(new Line2D.Float(cx, s * 0.2f, cx, s * 0.8f));
        } else if (dir == 2) {
            p.moveTo(s * 0.55f, s * 0.2f);
            p.lineTo(s * 0.2f, cx);
            p.lineTo(s * 0.55f, s * 0.8f);
            g2.draw(p);
            g2.draw(new Line2D.Float(s * 0.2f, cx, s * 0.8f, cx));
        } else {
            p.moveTo(s * 0.45f, s * 0.2f);
            p.lineTo(s * 0.8f, cx);
            p.lineTo(s * 0.45f, s * 0.8f);
            g2.draw(p);
            g2.draw(new Line2D.Float(s * 0.2f, cx, s * 0.8f, cx));
        }
    }

    private static void drawPlusMinus(Graphics2D g2, float s, boolean plus) {
        stroke(g2, s);
        float m = s * 0.2f, mx = s * 0.8f, cy = s * 0.5f;
        g2.draw(new Line2D.Float(m, cy, mx, cy));
        if (plus) g2.draw(new Line2D.Float(cx(s), m, cx(s), mx));
    }

    private static float cx(float s) {
        return s * 0.5f;
    }

    /**
     * 多边形顶点圆角化（SF 风格转折圆角）：每个顶点沿两边各收缩 {@code cut} 像素，
     * 再用二次曲线过原顶点连接，把直角/尖角转折变为圆角。
     *
     * @param s   图标边长（坐标为 0..1 归一化值 ×s）
     * @param cut 圆角收缩量（px）
     * @param xy  归一化顶点序列 x1,y1,x2,y2,...
     * @return 圆角化后的闭合路径
     */
    private static Path2D rounded(float s, float cut, float... xy) {
        float[] abs = new float[xy.length];
        for (int i = 0; i < xy.length; i++) abs[i] = xy[i] * s;
        return roundedAbs(cut, abs);
    }

    /** 同 {@link #rounded(float, float, float...)}，但顶点为绝对坐标。 */
    private static Path2D roundedAbs(float cut, float... xy) {
        int n = xy.length / 2;
        Path2D p = new Path2D.Float();
        for (int i = 0; i <= n; i++) {
            int cur = i % n, prev = (i - 1 + n) % n, next = (i + 1) % n;
            float vx = xy[2 * cur], vy = xy[2 * cur + 1];
            float ax = xy[2 * prev] - vx, ay = xy[2 * prev + 1] - vy;
            float bx = xy[2 * next] - vx, by = xy[2 * next + 1] - vy;
            float al = (float) Math.hypot(ax, ay), bl = (float) Math.hypot(bx, by);
            float a2 = Math.min(cut, al * 0.5f), b2 = Math.min(cut, bl * 0.5f);
            float x1 = vx + ax / al * a2, y1 = vy + ay / al * a2;
            float x2 = vx + bx / bl * b2, y2 = vy + by / bl * b2;
            if (i == 0) p.moveTo(x1, y1);
            else p.lineTo(x1, y1);
            p.quadTo(vx, vy, x2, y2);
        }
        p.closePath();
        return p;
    }

    private static void drawSearch(Graphics2D g2, float s) {
        stroke(g2, s);
        float r = s * 0.28f;
        float cx = s * 0.42f, cy = s * 0.42f;
        g2.draw(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2));
        g2.draw(new Line2D.Float(cx + r * 0.7f, cy + r * 0.7f, s * 0.82f, s * 0.82f));
    }

    private static void drawInfo(Graphics2D g2, float s) {
        Color save = g2.getColor();
        // "i" dot + stem
        g2.setColor(Color.WHITE);
        float w = s * 0.1f;
        g2.fill(new RoundRectangle2D.Float(cx(s) - w / 2, s * 0.24f, w, s * 0.18f, w, w));
        g2.fill(new RoundRectangle2D.Float(cx(s) - w / 2, s * 0.5f, w, s * 0.26f, w, w));
        g2.setColor(save);
    }

    private static void drawInfoCircle(Graphics2D g2, float s, Color bg) {
        g2.setColor(bg);
        g2.fill(new Ellipse2D.Float(s * 0.06f, s * 0.06f, s * 0.88f, s * 0.88f));
    }

    private static void drawCheckWhite(Graphics2D g2, float s) {
        g2.setColor(Color.WHITE);
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.3f, s * 0.52f);
        p.lineTo(s * 0.45f, s * 0.66f);
        p.lineTo(s * 0.72f, s * 0.34f);
        g2.draw(p);
    }

    private static void drawXWhite(Graphics2D g2, float s) {
        g2.setColor(Color.WHITE);
        stroke(g2, s);
        g2.draw(new Line2D.Float(s * 0.34f, s * 0.34f, s * 0.66f, s * 0.66f));
        g2.draw(new Line2D.Float(s * 0.34f, s * 0.66f, s * 0.66f, s * 0.34f));
    }

    private static void drawTriangle(Graphics2D g2, float s, Color bg) {
        Color save = g2.getColor();
        g2.setColor(bg);
        // 警示三角三顶点圆角化（SF 风格）
        g2.fill(rounded(s, s * 0.07f, 0.5f, 0.1f, 0.92f, 0.84f, 0.08f, 0.84f));
        g2.setColor(Color.WHITE);
        g2.fill(new RoundRectangle2D.Float(cx(s) - s * 0.05f, s * 0.34f, s * 0.1f, s * 0.26f, s * 0.1f, s * 0.1f));
        g2.fill(new Ellipse2D.Float(cx(s) - s * 0.05f, s * 0.66f, s * 0.1f, s * 0.1f));
        g2.setColor(save);
    }

    private static void drawSetting(Graphics2D g2, float s) {
        stroke(g2, s);
        float cx = cx(s), cy = cx(s);
        float rOut = s * 0.38f, rIn = s * 0.16f;
        int teeth = 8;
        float[] xy = new float[teeth * 2 * 2];
        for (int i = 0; i < teeth * 2; i++) {
            double ang = (Math.PI * i) / teeth;
            float r = (i % 2 == 0) ? rOut : rOut * 0.78f;
            xy[2 * i] = cx + (float) Math.cos(ang) * r;
            xy[2 * i + 1] = cy + (float) Math.sin(ang) * r;
        }
        // 齿尖圆角化（SF 风格齿轮）
        g2.draw(roundedAbs(s * 0.025f, xy));
        g2.draw(new Ellipse2D.Float(cx - rIn, cy - rIn, rIn * 2, rIn * 2));
    }

    private static void drawUser(Graphics2D g2, float s) {
        stroke(g2, s);
        float cx = cx(s);
        // head
        float hr = s * 0.16f;
        g2.draw(new Ellipse2D.Float(cx - hr, s * 0.18f, hr * 2, hr * 2));
        // shoulders
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.18f, s * 0.82f);
        p.curveTo(s * 0.22f, s * 0.5f, s * 0.78f, s * 0.5f, s * 0.82f, s * 0.82f);
        g2.draw(p);
    }

    private static void drawEye(Graphics2D g2, float s) {
        stroke(g2, s);
        float cy = cx(s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.1f, cy);
        p.curveTo(s * 0.3f, s * 0.2f, s * 0.7f, s * 0.2f, s * 0.9f, cy);
        p.curveTo(s * 0.7f, s * 0.8f, s * 0.3f, s * 0.8f, s * 0.1f, cy);
        g2.draw(p);
        float pr = s * 0.1f;
        g2.draw(new Ellipse2D.Float(cy - pr, cy - pr, pr * 2, pr * 2));
    }

    private static void drawEyeOff(Graphics2D g2, float s) {
        stroke(g2, s);
        float cy = cx(s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.1f, cy);
        p.curveTo(s * 0.3f, s * 0.2f, s * 0.7f, s * 0.2f, s * 0.9f, cy);
        p.curveTo(s * 0.7f, s * 0.8f, s * 0.3f, s * 0.8f, s * 0.1f, cy);
        g2.draw(p);
        // 斜杠贯穿（闭眼）
        g2.draw(new Line2D.Float(s * 0.14f, s * 0.84f, s * 0.86f, s * 0.16f));
    }

    private static void drawRefresh(Graphics2D g2, float s) {
        stroke(g2, s);
        // 圆心略下移 (0.5, 0.52)、半径 0.30s：给右上角箭头翼留出盒内余量
        float cx = cx(s), cy = s * 0.52f;
        float r = s * 0.30f;
        // arc 270°：30° 起顺时针扫到 300°（右上），缺口留在右侧
        g2.draw(new Arc2D.Float(cx - r, cy - r, 2 * r, 2 * r, 30f, 270f, Arc2D.OPEN));
        // arrow head 接在弧终点（300°）、沿顺时针切向；两翼关于切线对称（夹角 ±25°）。
        // 修复前箭尖画在 330°（不在弧上），一翼长 0.44s 伸到 y=-0.10s 出盒被裁。
        double a = Math.toRadians(300);
        float ex = cx + r * (float) Math.cos(a), ey = cy + r * (float) Math.sin(a);
        float tx = (float) -Math.sin(a), ty = (float) Math.cos(a);     // 切向（行进方向）
        float nx = (float) Math.cos(a), ny = (float) Math.sin(a);      // 径向外法向
        float len = s * 0.16f;
        float ca = (float) Math.cos(Math.toRadians(25)), sa = (float) Math.sin(Math.toRadians(25));
        g2.draw(new Line2D.Float(ex, ey, ex - len * (ca * tx - sa * nx), ey - len * (ca * ty - sa * ny)));
        g2.draw(new Line2D.Float(ex, ey, ex - len * (ca * tx + sa * nx), ey - len * (ca * ty + sa * ny)));
    }

    private static void drawEdit(Graphics2D g2, float s) {
        stroke(g2, s);
        // 铅笔轮廓：单一闭合路径，JOIN_ROUND 圆化所有折角
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.18f, s * 0.86f);
        p.lineTo(s * 0.16f, s * 0.66f);
        p.lineTo(s * 0.49f, s * 0.14f);
        p.lineTo(s * 0.72f, s * 0.27f);
        p.lineTo(s * 0.38f, s * 0.78f);
        p.closePath();
        g2.draw(p);

        g2.draw(new Line2D.Float(s * 0.41f, s * 0.26f, s * 0.63f, s * 0.39f));
        g2.draw(new Line2D.Float(s * 0.48f, s * 0.87f, s * 0.89f, s * 0.87f));
    }

    private static void drawDelete(Graphics2D g2, float s) {
        stroke(g2, s);
        // 盖
        g2.draw(new Line2D.Float(s * 0.2f, s * 0.24f, s * 0.8f, s * 0.24f));
        // 提手（连续折线，圆角连接）
        Path2D h = new Path2D.Float();
        h.moveTo(s * 0.4f, s * 0.24f);
        h.lineTo(s * 0.4f, s * 0.16f);
        h.lineTo(s * 0.6f, s * 0.16f);
        h.lineTo(s * 0.6f, s * 0.24f);
        g2.draw(h);
        // 桶身（连续折线，底部转折圆角化）
        Path2D b = new Path2D.Float();
        b.moveTo(s * 0.28f, s * 0.24f);
        b.lineTo(s * 0.32f, s * 0.84f);
        b.lineTo(s * 0.68f, s * 0.84f);
        b.lineTo(s * 0.72f, s * 0.24f);
        g2.draw(b);
        // inner lines
        g2.draw(new Line2D.Float(s * 0.42f, s * 0.36f, s * 0.42f, s * 0.72f));
        g2.draw(new Line2D.Float(s * 0.58f, s * 0.36f, s * 0.58f, s * 0.72f));
    }

    // ============ 新增 34 图标（0..1 归一化坐标） ============

    private static void drawCalendar(Graphics2D g2, float s) {
        stroke(g2, s);
        // 外框
        g2.draw(new RoundRectangle2D.Float(s * 0.1f, s * 0.16f, s * 0.8f, s * 0.74f, s * 0.08f, s * 0.08f));
        // 顶部两个挂环
        g2.draw(new Line2D.Float(s * 0.3f, s * 0.08f, s * 0.3f, s * 0.22f));
        g2.draw(new Line2D.Float(s * 0.7f, s * 0.08f, s * 0.7f, s * 0.22f));
        // 表头分隔线
        g2.draw(new Line2D.Float(s * 0.1f, s * 0.36f, s * 0.9f, s * 0.36f));
        // 日期点
        float d = s * 0.07f;
        g2.fill(new Ellipse2D.Float(s * 0.3f - d / 2, s * 0.52f - d / 2, d, d));
        g2.fill(new Ellipse2D.Float(s * 0.5f - d / 2, s * 0.52f - d / 2, d, d));
        g2.fill(new Ellipse2D.Float(s * 0.3f - d / 2, s * 0.7f - d / 2, d, d));
        g2.fill(new Ellipse2D.Float(s * 0.5f - d / 2, s * 0.7f - d / 2, d, d));
    }

    private static void drawClock(Graphics2D g2, float s) {
        stroke(g2, s);
        float r = s * 0.38f;
        g2.draw(new Ellipse2D.Float(cx(s) - r, cx(s) - r, r * 2, r * 2));
        // 指针
        g2.draw(new Line2D.Float(cx(s), cx(s), cx(s), s * 0.28f));
        g2.draw(new Line2D.Float(cx(s), cx(s), s * 0.66f, cx(s) + s * 0.06f));
    }

    private static void drawStar(Graphics2D g2, float s, boolean filled) {
        float cx = cx(s), cy = cx(s);
        float outer = s * 0.4f, inner = s * 0.17f;
        float[] xy = new float[20];
        for (int i = 0; i < 10; i++) {
            double ang = -Math.PI / 2 + i * Math.PI / 5;
            float r = (i % 2 == 0) ? outer : inner;
            xy[2 * i] = cx + (float) Math.cos(ang) * r;
            xy[2 * i + 1] = cy + (float) Math.sin(ang) * r;
        }
        // 五角尖圆角化（SF 风格星标）
        Path2D p = roundedAbs(s * 0.035f, xy);
        if (filled) g2.fill(p);
        else {
            stroke(g2, s);
            g2.draw(p);
        }
    }

    private static void drawBell(Graphics2D g2, float s) {
        stroke(g2, s);
        // 钟身
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.2f, s * 0.72f);
        p.curveTo(s * 0.22f, s * 0.3f, s * 0.34f, s * 0.16f, s * 0.5f, s * 0.16f);
        p.curveTo(s * 0.66f, s * 0.16f, s * 0.78f, s * 0.3f, s * 0.8f, s * 0.72f);
        p.closePath();
        g2.draw(p);
        // 底沿 + 铃锤
        g2.draw(new Line2D.Float(s * 0.12f, s * 0.72f, s * 0.88f, s * 0.72f));
        g2.draw(new Arc2D.Float(cx(s) - s * 0.08f, s * 0.72f, s * 0.16f, s * 0.14f, 0, 180, Arc2D.OPEN));
    }

    private static void drawMessage(Graphics2D g2, float s) {
        stroke(g2, s);
        // 气泡 + 尾巴
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.2f, s * 0.2f);
        p.lineTo(s * 0.8f, s * 0.2f);
        p.curveTo(s * 0.88f, s * 0.2f, s * 0.88f, s * 0.26f, s * 0.88f, s * 0.32f);
        p.lineTo(s * 0.88f, s * 0.56f);
        p.curveTo(s * 0.88f, s * 0.62f, s * 0.88f, s * 0.68f, s * 0.8f, s * 0.68f);
        p.lineTo(s * 0.42f, s * 0.68f);
        p.lineTo(s * 0.26f, s * 0.84f);
        p.lineTo(s * 0.26f, s * 0.68f);
        p.lineTo(s * 0.2f, s * 0.68f);
        p.curveTo(s * 0.12f, s * 0.68f, s * 0.12f, s * 0.62f, s * 0.12f, s * 0.56f);
        p.lineTo(s * 0.12f, s * 0.32f);
        p.curveTo(s * 0.12f, s * 0.26f, s * 0.12f, s * 0.2f, s * 0.2f, s * 0.2f);
        p.closePath();
        g2.draw(p);
        // 三点
        float d = s * 0.06f;
        for (int i = 0; i < 3; i++)
            g2.fill(new Ellipse2D.Float(s * 0.3f + i * s * 0.2f - d / 2, s * 0.44f - d / 2, d, d));
    }

    private static void drawMore(Graphics2D g2, float s) {
        float d = s * 0.12f;
        for (int i = 0; i < 3; i++)
            g2.fill(new Ellipse2D.Float(cx(s) + (i - 1) * s * 0.24f - d / 2, cx(s) - d / 2, d, d));
    }

    private static void drawMenu(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new Line2D.Float(s * 0.14f, s * 0.28f, s * 0.86f, s * 0.28f));
        g2.draw(new Line2D.Float(s * 0.14f, s * 0.5f, s * 0.86f, s * 0.5f));
        g2.draw(new Line2D.Float(s * 0.14f, s * 0.72f, s * 0.86f, s * 0.72f));
    }

    private static void drawLink(Graphics2D g2, float s) {
        stroke(g2, s);
        // 两个斜向链环
        Path2D ring = new Path2D.Float();
        ring.moveTo(s * 0.58f, s * 0.18f);
        ring.lineTo(s * 0.82f, s * 0.42f);
        ring.curveTo(s * 0.94f, s * 0.54f, s * 0.78f, s * 0.7f, s * 0.66f, s * 0.58f);
        ring.lineTo(s * 0.42f, s * 0.34f);
        ring.curveTo(s * 0.3f, s * 0.22f, s * 0.46f, s * 0.06f, s * 0.58f, s * 0.18f);
        ring.closePath();
        g2.draw(ring);
        Path2D ring2 = new Path2D.Float();
        ring2.moveTo(s * 0.42f, s * 0.82f);
        ring2.lineTo(s * 0.18f, s * 0.58f);
        ring2.curveTo(s * 0.06f, s * 0.46f, s * 0.22f, s * 0.3f, s * 0.34f, s * 0.42f);
        ring2.lineTo(s * 0.58f, s * 0.66f);
        ring2.curveTo(s * 0.7f, s * 0.78f, s * 0.54f, s * 0.94f, s * 0.42f, s * 0.82f);
        ring2.closePath();
        g2.draw(ring2);
    }

    private static void drawLocation(Graphics2D g2, float s) {
        // 大头针：圆头 + 尖尾
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.5f, s * 0.92f);
        p.curveTo(s * 0.16f, s * 0.58f, s * 0.14f, s * 0.4f, s * 0.14f, s * 0.34f);
        p.curveTo(s * 0.14f, s * 0.16f, s * 0.3f, s * 0.06f, s * 0.5f, s * 0.06f);
        p.curveTo(s * 0.7f, s * 0.06f, s * 0.86f, s * 0.16f, s * 0.86f, s * 0.34f);
        p.curveTo(s * 0.86f, s * 0.4f, s * 0.84f, s * 0.58f, s * 0.5f, s * 0.92f);
        p.closePath();
        g2.fill(p);
        // 中心挖孔（透明，适配任意底色）
        punch(g2, new Ellipse2D.Float(cx(s) - s * 0.1f, s * 0.32f, s * 0.2f, s * 0.2f));
    }

    /** 用 Clear 组合模式挖透明孔（任意底色下均正确）。 */
    private static void punch(Graphics2D g2, Shape hole) {
        Composite save = g2.getComposite();
        g2.setComposite(AlphaComposite.Clear);
        g2.fill(hole);
        g2.setComposite(save);
    }

    private static void drawPhone(Graphics2D g2, float s) {
        stroke(g2, s);
        // 话筒
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.2f, s * 0.32f);
        p.curveTo(s * 0.2f, s * 0.2f, s * 0.32f, s * 0.12f, s * 0.4f, s * 0.2f);
        p.lineTo(s * 0.48f, s * 0.32f);
        p.curveTo(s * 0.54f, s * 0.38f, s * 0.5f, s * 0.46f, s * 0.44f, s * 0.52f);
        p.curveTo(s * 0.5f, s * 0.62f, s * 0.6f, s * 0.72f, s * 0.72f, s * 0.78f);
        p.curveTo(s * 0.78f, s * 0.72f, s * 0.86f, s * 0.68f, s * 0.9f, s * 0.76f);
        p.lineTo(s * 0.94f, s * 0.86f);
        p.curveTo(s * 0.9f, s * 0.94f, s * 0.76f, s * 0.92f, s * 0.62f, s * 0.82f);
        p.curveTo(s * 0.44f, s * 0.68f, s * 0.28f, s * 0.5f, s * 0.2f, s * 0.32f);
        p.closePath();
        g2.draw(p);
    }

    private static void drawCamera(Graphics2D g2, float s) {
        stroke(g2, s);
        // 机身
        g2.draw(new RoundRectangle2D.Float(s * 0.1f, s * 0.28f, s * 0.8f, s * 0.6f, s * 0.08f, s * 0.08f));
        // 顶部取景窗
        g2.draw(new RoundRectangle2D.Float(s * 0.36f, s * 0.16f, s * 0.28f, s * 0.12f, s * 0.04f, s * 0.04f));
        // 镜头
        float r = s * 0.16f;
        g2.draw(new Ellipse2D.Float(cx(s) - r, s * 0.58f - r, r * 2, r * 2));
    }

    private static void drawCollection(Graphics2D g2, float s) {
        // 书签（收藏），顶点圆角化（SF 风格）
        g2.fill(rounded(s, s * 0.045f,
            0.24f, 0.1f, 0.76f, 0.1f, 0.76f, 0.92f, 0.5f, 0.68f, 0.24f, 0.92f));
    }

    private static void drawUploadDownload(Graphics2D g2, float s, boolean up) {
        stroke(g2, s);
        // 箭头（连续折线，尖角由 JOIN_ROUND 圆化）。2026-11-30 审计修复：down 分支 tip=0.62
        // 与杆终点 0.62 相等 → 零长线段不渲染（箭头无杆、与 UPLOAD 不对称）——杆自 tip 延到
        // 托盘上方 0.78，与 up 分支镜像等长
        Path2D a = new Path2D.Float();
        float tip = up ? s * 0.12f : s * 0.62f;
        float wing = up ? s * 0.42f : s * 0.32f;
        a.moveTo(s * 0.28f, wing);
        a.lineTo(cx(s), tip);
        a.lineTo(s * 0.72f, wing);
        g2.draw(a);
        // 2026-11-30 二次修正（用户实测：杆挂到了箭头下方）——download 的杆应与 upload
        // 同构：自盒顶 0.12 垂直下探到箭头尖 0.62（穿入箭头内），托盘线保持 0.78
        g2.draw(new Line2D.Float(cx(s), s * 0.12f, cx(s), s * 0.62f));
        // 托盘
        g2.draw(new Line2D.Float(s * 0.16f, s * 0.78f, s * 0.34f, s * 0.78f));
        g2.draw(new Line2D.Float(s * 0.66f, s * 0.78f, s * 0.84f, s * 0.78f));
    }

    private static void drawBack(Graphics2D g2, float s) {
        stroke(g2, s);
        // el-icon-back 同款：左向带杆箭头（箭头尖 + 折线翼 + 水平杆；
        // 杆两端均非零长线段——DOWNLOAD 零长杆教训：端点必须错开）
        Path2D head = new Path2D.Float();
        head.moveTo(s * 0.44f, s * 0.24f);
        head.lineTo(s * 0.16f, s * 0.5f);
        head.lineTo(s * 0.44f, s * 0.76f);
        g2.draw(head);
        g2.draw(new Line2D.Float(s * 0.16f, s * 0.5f, s * 0.84f, s * 0.5f));
    }

    private static void drawLock(Graphics2D g2, float s, boolean open) {
        stroke(g2, s);
        // 锁体
        g2.draw(new RoundRectangle2D.Float(s * 0.22f, s * 0.44f, s * 0.56f, s * 0.44f, s * 0.06f, s * 0.06f));
        // 锁梁
        if (open) {
            g2.draw(new Arc2D.Float(s * 0.54f, s * 0.1f, s * 0.24f, s * 0.4f, 0, 180, Arc2D.OPEN));
            g2.draw(new Line2D.Float(s * 0.54f, s * 0.3f, s * 0.54f, s * 0.44f));
            g2.draw(new Line2D.Float(s * 0.78f, s * 0.3f, s * 0.78f, s * 0.44f));
        } else {
            g2.draw(new Arc2D.Float(s * 0.32f, s * 0.1f, s * 0.36f, s * 0.4f, 0, 180, Arc2D.OPEN));
            g2.draw(new Line2D.Float(s * 0.32f, s * 0.3f, s * 0.32f, s * 0.44f));
            g2.draw(new Line2D.Float(s * 0.68f, s * 0.3f, s * 0.68f, s * 0.44f));
        }
        // 锁孔
        float d = s * 0.07f;
        g2.fill(new Ellipse2D.Float(cx(s) - d / 2, s * 0.56f, d, d));
        g2.draw(new Line2D.Float(cx(s), s * 0.62f, cx(s), s * 0.72f));
    }

    private static void drawSort(Graphics2D g2, float s) {
        stroke(g2, s);
        // 左侧两横线
        g2.draw(new Line2D.Float(s * 0.08f, s * 0.3f, s * 0.5f, s * 0.3f));
        g2.draw(new Line2D.Float(s * 0.08f, s * 0.62f, s * 0.36f, s * 0.62f));
        // 右侧上下三角（顶点圆角化）
        g2.fill(rounded(s, s * 0.02f, 0.74f, 0.08f, 0.62f, 0.26f, 0.86f, 0.26f));
        g2.fill(rounded(s, s * 0.02f, 0.74f, 0.92f, 0.62f, 0.74f, 0.86f, 0.74f));
    }

    private static void drawFilterFilled(Graphics2D g2, float s) {
        // 实心漏斗（顶点圆角化）
        g2.fill(rounded(s, s * 0.035f,
            0.08f, 0.14f, 0.92f, 0.14f, 0.62f, 0.5f, 0.62f, 0.9f, 0.38f, 0.78f, 0.38f, 0.5f));
    }

    private static void drawFullScreen(Graphics2D g2, float s) {
        stroke(g2, s);
        float m = s * 0.1f, mx = s * 0.9f, arm = s * 0.22f, k = arm * 0.4f;
        // 四角括号：直角转折用二次曲线圆角化
        Path2D tl = new Path2D.Float();
        tl.moveTo(m, m + arm);
        tl.lineTo(m, m + k);
        tl.quadTo(m, m, m + k, m);
        tl.lineTo(m + arm, m);
        g2.draw(tl);
        Path2D tr = new Path2D.Float();
        tr.moveTo(mx - arm, m);
        tr.lineTo(mx - k, m);
        tr.quadTo(mx, m, mx, m + k);
        tr.lineTo(mx, m + arm);
        g2.draw(tr);
        Path2D bl = new Path2D.Float();
        bl.moveTo(m, mx - arm);
        bl.lineTo(m, mx - k);
        bl.quadTo(m, mx, m + k, mx);
        bl.lineTo(m + arm, mx);
        g2.draw(bl);
        Path2D br = new Path2D.Float();
        br.moveTo(mx - arm, mx);
        br.lineTo(mx - k, mx);
        br.quadTo(mx, mx, mx, mx - k);
        br.lineTo(mx, mx - arm);
        g2.draw(br);
    }

    private static void drawCopy(Graphics2D g2, float s) {
        stroke(g2, s);
        // 后卡
        g2.draw(new RoundRectangle2D.Float(s * 0.3f, s * 0.08f, s * 0.6f, s * 0.6f, s * 0.06f, s * 0.06f));
        // 前卡
        g2.draw(new RoundRectangle2D.Float(s * 0.1f, s * 0.32f, s * 0.6f, s * 0.6f, s * 0.06f, s * 0.06f));
        // 前卡内容线
        g2.draw(new Line2D.Float(s * 0.22f, s * 0.5f, s * 0.56f, s * 0.5f));
        g2.draw(new Line2D.Float(s * 0.22f, s * 0.64f, s * 0.56f, s * 0.64f));
    }

    private static void drawShare(Graphics2D g2, float s) {
        stroke(g2, s);
        float r = s * 0.11f;
        float[][] nodes = {{s * 0.5f, s * 0.14f}, {s * 0.16f, s * 0.7f}, {s * 0.84f, s * 0.7f}};
        // 连线
        g2.draw(new Line2D.Float(nodes[0][0], nodes[0][1] + r, nodes[1][0] + r * 0.5f, nodes[1][1] - r));
        g2.draw(new Line2D.Float(nodes[0][0], nodes[0][1] + r, nodes[2][0] - r * 0.5f, nodes[2][1] - r));
        // 节点
        for (float[] n : nodes)
            g2.fill(new Ellipse2D.Float(n[0] - r, n[1] - r, r * 2, r * 2));
    }

    private static void drawPrint(Graphics2D g2, float s) {
        stroke(g2, s);
        // 出纸
        g2.draw(new RoundRectangle2D.Float(s * 0.24f, s * 0.08f, s * 0.52f, s * 0.24f, s * 0.04f, s * 0.04f));
        // 机身
        g2.draw(new RoundRectangle2D.Float(s * 0.1f, s * 0.3f, s * 0.8f, s * 0.34f, s * 0.06f, s * 0.06f));
        // 进纸
        g2.draw(new RoundRectangle2D.Float(s * 0.26f, s * 0.64f, s * 0.48f, s * 0.28f, s * 0.04f, s * 0.04f));
        // 按钮点
        float d = s * 0.07f;
        g2.fill(new Ellipse2D.Float(s * 0.76f - d / 2, s * 0.42f - d / 2, d, d));
    }

    /** 带圆圈的状态图标。glyph: 0=√ 1=× 2=! 3=i（前景色线条版，统一笔画）。 */
    private static void drawCircleGlyph(Graphics2D g2, float s, int glyph, float progress) {
        if (progress < 1f && (glyph == 0 || glyph == 1)) {   // √/× 画入（批六十九二期）
            drawCircleGlyphIn(g2, s, glyph, progress);
            return;
        }
        stroke(g2, s);
        float r = s * 0.4f;
        g2.draw(new Ellipse2D.Float(cx(s) - r, cx(s) - r, r * 2, r * 2));
        if (glyph == 0) { // √（拐点圆角化）
            Path2D p = new Path2D.Float();
            p.moveTo(s * 0.34f, s * 0.52f);
            p.lineTo(s * 0.445f, s * 0.625f);
            p.quadTo(s * 0.46f, s * 0.64f, s * 0.475f, s * 0.625f);
            p.lineTo(s * 0.68f, s * 0.36f);
            g2.draw(p);
        } else if (glyph == 1) { // ×
            g2.draw(new Line2D.Float(s * 0.36f, s * 0.36f, s * 0.64f, s * 0.64f));
            g2.draw(new Line2D.Float(s * 0.36f, s * 0.64f, s * 0.64f, s * 0.36f));
        } else if (glyph == 2) { // !
            g2.draw(new Line2D.Float(cx(s), s * 0.32f, cx(s), s * 0.56f));
            float d = s * 0.09f;
            g2.fill(new Ellipse2D.Float(cx(s) - d / 2, s * 0.62f, d, d));
        } else { // i
            g2.draw(new Line2D.Float(cx(s), s * 0.44f, cx(s), s * 0.66f));
            float d = s * 0.09f;
            g2.fill(new Ellipse2D.Float(cx(s) - d / 2, s * 0.28f, d, d));
        }
    }

    /**
     * √/× 画入（批六十九二期）：圆环 p∈[0,0.6] 从顶顺时针扫入；符号 p∈[0.55,1]
     * 按段长比例画入（√ 三段折走、× 两笔各半；拐点圆角段以直线近似——过渡态容差，
     * p→1 与完成态逐像素一致由完成态分支保证）。
     */
    private static void drawCircleGlyphIn(Graphics2D g2, float s, int glyph, float progress) {
        stroke(g2, s);
        float r = s * 0.4f;
        float sweep = 360f * Math.min(1f, progress / 0.6f);
        if (sweep > 0f) {
            g2.draw(new java.awt.geom.Arc2D.Float(
                    cx(s) - r, cx(s) - r, r * 2, r * 2, 90f, sweep, java.awt.geom.Arc2D.OPEN));
        }
        float f = progressFrac(progress, 0.55f, 1f);
        if (f <= 0f) return;
        if (glyph == 0) {   // √：A→B 直线 / B→M 圆角拐 / M→E 直线，按段长比例折走
            float ax = s * 0.34f, ay = s * 0.52f;
            float bx = s * 0.445f, by = s * 0.625f;
            float mx = s * 0.475f, my = s * 0.625f;
            float ex = s * 0.68f, ey = s * 0.36f;
            float l1 = (float) Math.hypot(bx - ax, by - ay);
            float l2 = s * 0.04f;   // 拐点圆角段近似长
            float l3 = (float) Math.hypot(ex - mx, ey - my);
            float target = f * (l1 + l2 + l3);
            java.awt.geom.Path2D p = new java.awt.geom.Path2D.Float();
            p.moveTo(ax, ay);
            if (target <= l1) {
                p.lineTo(ax + (bx - ax) * (target / l1), ay + (by - ay) * (target / l1));
            } else {
                p.lineTo(bx, by);
                target -= l1;
                if (target <= l2) {
                    p.lineTo(bx + (mx - bx) * (target / l2), by + (my - by) * (target / l2));
                } else {
                    target -= l2;
                    p.lineTo(mx, my);
                    p.lineTo(mx + (ex - mx) * (target / l3), my + (ey - my) * (target / l3));
                }
            }
            g2.draw(p);
        } else {   // ×：两笔各半
            float f1 = Math.min(1f, f * 2f);
            float f2 = Math.max(0f, f * 2f - 1f);
            float x1 = s * 0.36f, y1 = s * 0.36f, x2 = s * 0.64f, y2 = s * 0.64f;
            if (f1 > 0f) {
                g2.draw(new java.awt.geom.Line2D.Float(
                        x1, y1, x1 + (x2 - x1) * f1, y1 + (y2 - y1) * f1));
            }
            if (f2 > 0f) {
                g2.draw(new java.awt.geom.Line2D.Float(
                        x2, y1, x2 + (x1 - x2) * f2, y1 + (y2 - y1) * f2));
            }
        }
    }

    /** 画入进度 → 子区间 [a,b] 局部比例（线性夹取 0..1）。 */
    static float progressFrac(float p, float a, float b) {
        return Math.max(0f, Math.min(1f, (p - a) / (b - a)));
    }

    private static void drawQuestion(Graphics2D g2, float s) {
        stroke(g2, s);
        float r = s * 0.4f;
        g2.draw(new Ellipse2D.Float(cx(s) - r, cx(s) - r, r * 2, r * 2));
        // 问号钩
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.38f, s * 0.42f);
        p.curveTo(s * 0.38f, s * 0.26f, s * 0.62f, s * 0.26f, s * 0.62f, s * 0.42f);
        p.curveTo(s * 0.62f, s * 0.54f, s * 0.5f, s * 0.52f, s * 0.5f, s * 0.62f);
        g2.draw(p);
        float d = s * 0.09f;
        g2.fill(new Ellipse2D.Float(cx(s) - d / 2, s * 0.68f, d, d));
    }

    private static void drawLoading(Graphics2D g2, float s) {
        stroke(g2, s);
        float r = s * 0.36f;
        // 270° 开口环（配合 spin 相位旋转）
        g2.draw(new Arc2D.Float(cx(s) - r, cx(s) - r, r * 2, r * 2, 0, 270, Arc2D.OPEN));
    }

    /** 实心小三角（表格排序指示等），顶点圆角化。dir: 0=up 1=down 2=left 3=right。 */
    private static void drawCaret(Graphics2D g2, float s, int dir) {
        float cx = cx(s), cy = cx(s), w = s * 0.3f, h = s * 0.22f;
        Path2D p;
        if (dir == 0) {
            p = roundedAbs(s * 0.03f, cx, cy - h, cx - w, cy + h, cx + w, cy + h);
        } else if (dir == 1) {
            p = roundedAbs(s * 0.03f, cx, cy + h, cx - w, cy - h, cx + w, cy - h);
        } else if (dir == 2) {
            p = roundedAbs(s * 0.03f, cx - h, cy, cx + h, cy - w, cx + h, cy + w);
        } else {
            p = roundedAbs(s * 0.03f, cx + h, cy, cx - h, cy - w, cx - h, cy + w);
        }
        g2.fill(p);
    }

    /**
     * 细 V 形箭头（chevron）：单一折线，转折由 JOIN_ROUND 圆化（SF 风格轻量导航符号）。
     * dir: 0=up 1=down 2=left 3=right（与 {@link #drawArrow}/​{@link #drawCaret} 方向序一致）。
     */
    private static void drawChevron(Graphics2D g2, float s, int dir) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        if (dir == 2 || dir == 3) {
            // 水平 V：顶点在 0.32s（左）或 0.68s（右），两臂展开至 0.22s..0.78s
            float tipX = (dir == 2) ? s * 0.32f : s * 0.68f;
            float armX = (dir == 2) ? s * 0.68f : s * 0.32f;
            p.moveTo(armX, s * 0.22f);
            p.lineTo(tipX, s * 0.5f);
            p.lineTo(armX, s * 0.78f);
        } else {
            // 垂直 V：顶点在 0.32s（上）或 0.68s（下），两臂展开至 0.22s..0.78s
            float tipY = (dir == 0) ? s * 0.32f : s * 0.68f;
            float armY = (dir == 0) ? s * 0.68f : s * 0.32f;
            p.moveTo(s * 0.22f, armY);
            p.lineTo(s * 0.5f, tipY);
            p.lineTo(s * 0.78f, armY);
        }
        g2.draw(p);
    }

    /**
     * 双 V 形箭头（‹‹ / ››）：两道同向 chevron 沿指向方向排布，
     * 用于「大步长」导航（日历翻年、快进快退）。dir: 2=left 3=right（水平用法）。
     */
    private static void drawDoubleChevron(Graphics2D g2, float s, int dir) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        // 两道 V 顶点相距 0.27s，臂展 0.15s，整体居中（0.29s..0.71s）
        float t1, t2, armSign;
        if (dir == 2) { t1 = s * 0.29f; t2 = s * 0.56f; armSign = s * 0.15f; }   // 左向：臂向右展开
        else          { t1 = s * 0.71f; t2 = s * 0.44f; armSign = -s * 0.15f; }  // 右向：臂向左展开（镜像）
        // 第一道（指向侧）
        p.moveTo(t1 + armSign, s * 0.22f);
        p.lineTo(t1, s * 0.5f);
        p.lineTo(t1 + armSign, s * 0.78f);
        // 第二道（跟随侧）
        p.moveTo(t2 + armSign, s * 0.22f);
        p.lineTo(t2, s * 0.5f);
        p.lineTo(t2 + armSign, s * 0.78f);
        g2.draw(p);
    }

    private static void drawDeleteFilled(Graphics2D g2, float s) {
        // 实心垃圾桶（顶部两角圆角化）
        g2.fill(rounded(s, s * 0.03f,
            0.28f, 0.26f, 0.72f, 0.26f, 0.68f, 0.9f, 0.32f, 0.9f));
        // 盖
        g2.fill(new RoundRectangle2D.Float(s * 0.2f, s * 0.14f, s * 0.6f, s * 0.1f, s * 0.05f, s * 0.05f));
        g2.fill(new RoundRectangle2D.Float(s * 0.42f, s * 0.06f, s * 0.16f, s * 0.1f, s * 0.04f, s * 0.04f));
        // 挖空竖条（透明）
        punch(g2, new RoundRectangle2D.Float(s * 0.42f, s * 0.38f, s * 0.06f, s * 0.4f, s * 0.03f, s * 0.03f));
        punch(g2, new RoundRectangle2D.Float(s * 0.54f, s * 0.38f, s * 0.06f, s * 0.4f, s * 0.03f, s * 0.03f));
    }

    // ============ MES 行业图标（2026-09-23 扩展） ============

    /** 机台：方形机身 + 顶部主轴立柱 + 机身内主轴端圆 + 两条底脚。 */
    private static void drawEquipment(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new RoundRectangle2D.Float(s * 0.14f, s * 0.34f, s * 0.72f, s * 0.42f, s * 0.08f, s * 0.08f));
        Path2D p = new Path2D.Float();                       // 主轴立柱 + 底脚
        p.moveTo(s * 0.50f, s * 0.10f);
        p.lineTo(s * 0.50f, s * 0.34f);
        p.moveTo(s * 0.24f, s * 0.76f);
        p.lineTo(s * 0.24f, s * 0.86f);
        p.moveTo(s * 0.76f, s * 0.76f);
        p.lineTo(s * 0.76f, s * 0.86f);
        g2.draw(p);
        g2.draw(new Ellipse2D.Float(s * 0.42f, s * 0.47f, s * 0.16f, s * 0.16f)); // 主轴端
    }

    /** 运行：圆 + 内接实心三角（播放态）。 */
    private static void drawRun(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new Ellipse2D.Float(s * 0.10f, s * 0.10f, s * 0.80f, s * 0.80f));
        Path2D t = new Path2D.Float();
        t.moveTo(s * 0.40f, s * 0.32f);
        t.lineTo(s * 0.68f, s * 0.50f);
        t.lineTo(s * 0.40f, s * 0.68f);
        t.closePath();
        g2.fill(t);
    }

    /** 停机：圆 + 内接实心圆角方块。 */
    private static void drawStop(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new Ellipse2D.Float(s * 0.10f, s * 0.10f, s * 0.80f, s * 0.80f));
        g2.fill(new RoundRectangle2D.Float(s * 0.36f, s * 0.36f, s * 0.28f, s * 0.28f, s * 0.04f, s * 0.04f));
    }

    /** 待机：圆 + 两条实心竖条（暂停态）。 */
    private static void drawIdle(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new Ellipse2D.Float(s * 0.10f, s * 0.10f, s * 0.80f, s * 0.80f));
        g2.fill(new RoundRectangle2D.Float(s * 0.34f, s * 0.33f, s * 0.10f, s * 0.34f, s * 0.04f, s * 0.04f));
        g2.fill(new RoundRectangle2D.Float(s * 0.56f, s * 0.33f, s * 0.10f, s * 0.34f, s * 0.04f, s * 0.04f));
    }

    /** 故障：正八边形警示 + 中部实心横杠（禁止运行）。 */
    private static void drawDown(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D o = new Path2D.Float();
        o.moveTo(s * 0.30f, s * 0.10f);
        o.lineTo(s * 0.70f, s * 0.10f);
        o.lineTo(s * 0.90f, s * 0.30f);
        o.lineTo(s * 0.90f, s * 0.70f);
        o.lineTo(s * 0.70f, s * 0.90f);
        o.lineTo(s * 0.30f, s * 0.90f);
        o.lineTo(s * 0.10f, s * 0.70f);
        o.lineTo(s * 0.10f, s * 0.30f);
        o.closePath();
        g2.draw(o);
        Path2D bar = new Path2D.Float();
        bar.moveTo(s * 0.34f, s * 0.44f);
        bar.lineTo(s * 0.66f, s * 0.44f);
        bar.lineTo(s * 0.66f, s * 0.56f);
        bar.lineTo(s * 0.34f, s * 0.56f);
        bar.closePath();
        g2.fill(bar);
    }

    /** 保养：扳手——开口朝左上的圆弧钳头 + 朝右下的斜柄。 */
    private static void drawMaintenance(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new Arc2D.Float(s * 0.10f, s * 0.10f, s * 0.42f, s * 0.42f, 165f, 300f, Arc2D.OPEN));
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.42f, s * 0.42f);
        p.lineTo(s * 0.84f, s * 0.84f);
        g2.draw(p);
    }

    /** 晶圆：外圆 + 内部 2×2 die 网格 + 底部 notch 缺口。 */
    private static void drawWafer(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new Ellipse2D.Float(s * 0.08f, s * 0.08f, s * 0.84f, s * 0.84f));
        Path2D p = new Path2D.Float();                       // die 网格（内接方区内 2H+2V）
        p.moveTo(s * 0.26f, s * 0.42f);
        p.lineTo(s * 0.74f, s * 0.42f);
        p.moveTo(s * 0.26f, s * 0.58f);
        p.lineTo(s * 0.74f, s * 0.58f);
        p.moveTo(s * 0.42f, s * 0.26f);
        p.lineTo(s * 0.42f, s * 0.74f);
        p.moveTo(s * 0.58f, s * 0.26f);
        p.lineTo(s * 0.58f, s * 0.74f);
        g2.draw(p);
        Path2D n = new Path2D.Float();                       // 底部 notch 缺口
        n.moveTo(s * 0.46f, s * 0.916f);
        n.lineTo(s * 0.50f, s * 0.948f);
        n.lineTo(s * 0.54f, s * 0.916f);
        g2.draw(n);
    }

    /** 芯粒：圆角正方形 + 十字分为 2×2。 */
    private static void drawDie(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new RoundRectangle2D.Float(s * 0.16f, s * 0.16f, s * 0.68f, s * 0.68f, s * 0.06f, s * 0.06f));
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.50f, s * 0.16f);
        p.lineTo(s * 0.50f, s * 0.84f);
        p.moveTo(s * 0.16f, s * 0.50f);
        p.lineTo(s * 0.84f, s * 0.50f);
        g2.draw(p);
    }

    /** 硅片盒：U 形开口容器 + 内部 3 条晶圆侧视横线。 */
    private static void drawCassette(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.24f, s * 0.14f);
        p.lineTo(s * 0.24f, s * 0.86f);
        p.lineTo(s * 0.76f, s * 0.86f);
        p.lineTo(s * 0.76f, s * 0.14f);
        g2.draw(p);
        Path2D w = new Path2D.Float();
        w.moveTo(s * 0.32f, s * 0.32f);
        w.lineTo(s * 0.68f, s * 0.32f);
        w.moveTo(s * 0.32f, s * 0.50f);
        w.lineTo(s * 0.68f, s * 0.50f);
        w.moveTo(s * 0.32f, s * 0.68f);
        w.lineTo(s * 0.68f, s * 0.68f);
        g2.draw(w);
    }

    /** 批次：上下叠放的两层圆角矩形。 */
    private static void drawLot(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new RoundRectangle2D.Float(s * 0.16f, s * 0.18f, s * 0.68f, s * 0.28f, s * 0.06f, s * 0.06f));
        g2.draw(new RoundRectangle2D.Float(s * 0.16f, s * 0.54f, s * 0.68f, s * 0.28f, s * 0.06f, s * 0.06f));
    }

    /** 物料：纸箱 + 顶部开盖折线 + 中缝胶带短竖线。 */
    private static void drawMaterial(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new RoundRectangle2D.Float(s * 0.16f, s * 0.26f, s * 0.68f, s * 0.56f, s * 0.06f, s * 0.06f));
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.16f, s * 0.26f);
        p.lineTo(s * 0.32f, s * 0.12f);
        p.lineTo(s * 0.84f, s * 0.12f);
        p.lineTo(s * 0.84f, s * 0.26f);
        p.moveTo(s * 0.50f, s * 0.44f);
        p.lineTo(s * 0.50f, s * 0.60f);
        g2.draw(p);
    }

    /** 仓库：山墙屋顶 + 墙体 + 门。 */
    private static void drawWarehouse(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D r = new Path2D.Float();
        r.moveTo(s * 0.08f, s * 0.44f);
        r.lineTo(s * 0.50f, s * 0.12f);
        r.lineTo(s * 0.92f, s * 0.44f);
        g2.draw(r);
        Path2D b = new Path2D.Float();
        b.moveTo(s * 0.18f, s * 0.42f);
        b.lineTo(s * 0.18f, s * 0.86f);
        b.lineTo(s * 0.82f, s * 0.86f);
        b.lineTo(s * 0.82f, s * 0.42f);
        b.moveTo(s * 0.40f, s * 0.86f);
        b.lineTo(s * 0.40f, s * 0.62f);
        b.lineTo(s * 0.60f, s * 0.62f);
        b.lineTo(s * 0.60f, s * 0.86f);
        g2.draw(b);
    }

    /** 温度计：双竖线管 + 底部感温球 + 实心水银柱。 */
    private static void drawTemperature(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.42f, s * 0.14f);
        p.lineTo(s * 0.42f, s * 0.60f);
        p.moveTo(s * 0.58f, s * 0.14f);
        p.lineTo(s * 0.58f, s * 0.60f);
        g2.draw(p);
        g2.draw(new Ellipse2D.Float(s * 0.34f, s * 0.56f, s * 0.32f, s * 0.32f));
        g2.fill(new RoundRectangle2D.Float(s * 0.455f, s * 0.30f, s * 0.09f, s * 0.42f, s * 0.04f, s * 0.04f));
    }

    /** 压力表：上半圆表盘 + 底弦线 + 45° 指针 + 实心轴心。 */
    private static void drawPressure(Graphics2D g2, float s) {
        stroke(g2, s);
        // 2026-11-30 审计修复：原墨迹 y≈0.16..0.58 偏上（48px 时下缘 40% 全空）——整体下移
        // 0.16 使弧顶/基线/指针在盒内垂直居中（墨迹 y≈0.28..0.74）
        g2.draw(new Arc2D.Float(s * 0.12f, s * 0.28f, s * 0.76f, s * 0.76f, 0f, 180f, Arc2D.OPEN));
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.12f, s * 0.66f);
        p.lineTo(s * 0.88f, s * 0.66f);
        p.moveTo(s * 0.50f, s * 0.66f);
        p.lineTo(s * 0.70f, s * 0.42f);
        g2.draw(p);
        g2.fill(new Ellipse2D.Float(s * 0.46f, s * 0.62f, s * 0.08f, s * 0.08f));
    }

    /** 流量：三条水平波线（quadTo 圆滑波峰波谷）。 */
    private static void drawFlow(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.10f, s * 0.28f);
        p.quadTo(s * 0.30f, s * 0.14f, s * 0.50f, s * 0.28f);
        p.quadTo(s * 0.70f, s * 0.42f, s * 0.90f, s * 0.28f);
        p.moveTo(s * 0.10f, s * 0.54f);
        p.quadTo(s * 0.30f, s * 0.40f, s * 0.50f, s * 0.54f);
        p.quadTo(s * 0.70f, s * 0.68f, s * 0.90f, s * 0.54f);
        p.moveTo(s * 0.10f, s * 0.80f);
        p.quadTo(s * 0.30f, s * 0.66f, s * 0.50f, s * 0.80f);
        p.quadTo(s * 0.70f, s * 0.94f, s * 0.90f, s * 0.80f);
        g2.draw(p);
    }

    /** 电力：闪电轮廓（六点折线闭合）。 */
    private static void drawPower(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.56f, s * 0.08f);
        p.lineTo(s * 0.28f, s * 0.54f);
        p.lineTo(s * 0.48f, s * 0.54f);
        p.lineTo(s * 0.42f, s * 0.92f);
        p.lineTo(s * 0.72f, s * 0.42f);
        p.lineTo(s * 0.52f, s * 0.42f);
        p.closePath();
        g2.draw(p);
    }

    /** 配方：右上折角文件轮廓 + 两行参数横线。 */
    private static void drawRecipe(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.24f, s * 0.08f);
        p.lineTo(s * 0.58f, s * 0.08f);
        p.lineTo(s * 0.80f, s * 0.30f);
        p.lineTo(s * 0.80f, s * 0.92f);
        p.lineTo(s * 0.24f, s * 0.92f);
        p.closePath();
        g2.draw(p);
        Path2D d = new Path2D.Float();
        d.moveTo(s * 0.36f, s * 0.46f);
        d.lineTo(s * 0.68f, s * 0.46f);
        d.moveTo(s * 0.36f, s * 0.62f);
        d.lineTo(s * 0.68f, s * 0.62f);
        g2.draw(d);
    }

    /** 厚度：上下被测面横线 + 中间测量线 + 上下实心箭头。 */
    private static void drawThickness(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.16f, s * 0.24f);
        p.lineTo(s * 0.84f, s * 0.24f);
        p.moveTo(s * 0.16f, s * 0.76f);
        p.lineTo(s * 0.84f, s * 0.76f);
        p.moveTo(s * 0.50f, s * 0.38f);
        p.lineTo(s * 0.50f, s * 0.62f);
        g2.draw(p);
        Path2D a = new Path2D.Float();
        a.moveTo(s * 0.50f, s * 0.28f);
        a.lineTo(s * 0.44f, s * 0.38f);
        a.lineTo(s * 0.56f, s * 0.38f);
        a.closePath();
        a.moveTo(s * 0.50f, s * 0.72f);
        a.lineTo(s * 0.44f, s * 0.62f);
        a.lineTo(s * 0.56f, s * 0.62f);
        a.closePath();
        g2.fill(a);
    }

    /** 拆批：源节点 → 主干 → 上下两分支，各带实心批次节点。 */
    private static void drawSplit(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.14f, s * 0.50f);
        p.lineTo(s * 0.44f, s * 0.50f);
        p.lineTo(s * 0.82f, s * 0.20f);
        p.moveTo(s * 0.44f, s * 0.50f);
        p.lineTo(s * 0.82f, s * 0.80f);
        g2.draw(p);
        g2.fill(new Ellipse2D.Float(s * 0.06f, s * 0.44f, s * 0.12f, s * 0.12f));
        g2.fill(new Ellipse2D.Float(s * 0.80f, s * 0.14f, s * 0.12f, s * 0.12f));
        g2.fill(new Ellipse2D.Float(s * 0.80f, s * 0.74f, s * 0.12f, s * 0.12f));
    }

    /** 合批：左右两源节点汇入主干 → 目标节点。 */
    private static void drawMerge(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.18f, s * 0.20f);
        p.lineTo(s * 0.56f, s * 0.50f);
        p.lineTo(s * 0.84f, s * 0.50f);
        p.moveTo(s * 0.18f, s * 0.80f);
        p.lineTo(s * 0.56f, s * 0.50f);
        g2.draw(p);
        g2.fill(new Ellipse2D.Float(s * 0.06f, s * 0.14f, s * 0.12f, s * 0.12f));
        g2.fill(new Ellipse2D.Float(s * 0.06f, s * 0.74f, s * 0.12f, s * 0.12f));
        g2.fill(new Ellipse2D.Float(s * 0.80f, s * 0.44f, s * 0.12f, s * 0.12f));
    }

    /** 跳站：入口线 → 拱形越过站点框 → 出口线。 */
    private static void drawBypass(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new RoundRectangle2D.Float(s * 0.34f, s * 0.44f, s * 0.32f, s * 0.32f, s * 0.06f, s * 0.06f));
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.08f, s * 0.60f);
        p.lineTo(s * 0.20f, s * 0.60f);
        p.quadTo(s * 0.50f, s * 0.00f, s * 0.80f, s * 0.60f);
        p.lineTo(s * 0.92f, s * 0.60f);
        g2.draw(p);
    }

    /** 返工：右侧下行 → 圆角 U 形回转 → 左侧上行 + 实心上箭头。 */
    private static void drawRework(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.70f, s * 0.12f);
        p.lineTo(s * 0.70f, s * 0.58f);
        p.quadTo(s * 0.70f, s * 0.84f, s * 0.44f, s * 0.84f);
        p.quadTo(s * 0.24f, s * 0.84f, s * 0.24f, s * 0.58f);
        p.lineTo(s * 0.24f, s * 0.30f);
        g2.draw(p);
        Path2D a = new Path2D.Float();
        a.moveTo(s * 0.24f, s * 0.12f);
        a.lineTo(s * 0.15f, s * 0.28f);
        a.lineTo(s * 0.33f, s * 0.28f);
        a.closePath();
        g2.fill(a);
    }

    /** 条码：4 条描边细条 + 2 条实心粗条 + 底部基线。 */
    private static void drawBarcode(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D thin = new Path2D.Float();
        thin.moveTo(s * 0.14f, s * 0.20f);
        thin.lineTo(s * 0.14f, s * 0.80f);
        thin.moveTo(s * 0.40f, s * 0.20f);
        thin.lineTo(s * 0.40f, s * 0.80f);
        thin.moveTo(s * 0.56f, s * 0.20f);
        thin.lineTo(s * 0.56f, s * 0.80f);
        thin.moveTo(s * 0.82f, s * 0.20f);
        thin.lineTo(s * 0.82f, s * 0.80f);
        g2.draw(thin);
        g2.fill(new Rectangle2D.Float(s * 0.24f, s * 0.20f, s * 0.10f, s * 0.60f));
        g2.fill(new Rectangle2D.Float(s * 0.66f, s * 0.20f, s * 0.10f, s * 0.60f));
        Path2D base = new Path2D.Float();
        base.moveTo(s * 0.16f, s * 0.90f);
        base.lineTo(s * 0.84f, s * 0.90f);
        g2.draw(base);
    }

    /** 二维码：三个定位角框 + 十字数据线 + 两枚实心数据点。 */
    private static void drawQrcode(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new Rectangle2D.Float(s * 0.10f, s * 0.10f, s * 0.28f, s * 0.28f));
        g2.draw(new Rectangle2D.Float(s * 0.62f, s * 0.10f, s * 0.28f, s * 0.28f));
        g2.draw(new Rectangle2D.Float(s * 0.10f, s * 0.62f, s * 0.28f, s * 0.28f));
        Path2D d = new Path2D.Float();
        d.moveTo(s * 0.68f, s * 0.68f);
        d.lineTo(s * 0.84f, s * 0.68f);
        d.moveTo(s * 0.76f, s * 0.60f);
        d.lineTo(s * 0.76f, s * 0.76f);
        g2.draw(d);
        g2.fill(new Rectangle2D.Float(s * 0.62f, s * 0.80f, s * 0.08f, s * 0.08f));
        g2.fill(new Rectangle2D.Float(s * 0.82f, s * 0.62f, s * 0.08f, s * 0.08f));
    }

    /** 扫码：四角取景括号 + 中部扫描横线。 */
    private static void drawScan(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D c = new Path2D.Float();
        c.moveTo(s * 0.10f, s * 0.30f);
        c.lineTo(s * 0.10f, s * 0.10f);
        c.lineTo(s * 0.30f, s * 0.10f);
        c.moveTo(s * 0.70f, s * 0.10f);
        c.lineTo(s * 0.90f, s * 0.10f);
        c.lineTo(s * 0.90f, s * 0.30f);
        c.moveTo(s * 0.90f, s * 0.70f);
        c.lineTo(s * 0.90f, s * 0.90f);
        c.lineTo(s * 0.70f, s * 0.90f);
        c.moveTo(s * 0.30f, s * 0.90f);
        c.lineTo(s * 0.10f, s * 0.90f);
        c.lineTo(s * 0.10f, s * 0.70f);
        g2.draw(c);
        Path2D l = new Path2D.Float();
        l.moveTo(s * 0.22f, s * 0.50f);
        l.lineTo(s * 0.78f, s * 0.50f);
        g2.draw(l);
    }

    /** 工序流转：S 形路径（右向折弯）连接起/中/终三个实心节点。 */
    private static void drawRoute(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.24f, s * 0.20f);
        p.lineTo(s * 0.62f, s * 0.20f);
        p.quadTo(s * 0.84f, s * 0.20f, s * 0.84f, s * 0.44f);
        p.lineTo(s * 0.84f, s * 0.56f);
        p.quadTo(s * 0.84f, s * 0.80f, s * 0.62f, s * 0.80f);
        p.lineTo(s * 0.30f, s * 0.80f);
        g2.draw(p);
        g2.fill(new Ellipse2D.Float(s * 0.08f, s * 0.14f, s * 0.12f, s * 0.12f));
        g2.fill(new Ellipse2D.Float(s * 0.78f, s * 0.44f, s * 0.12f, s * 0.12f));
        g2.fill(new Ellipse2D.Float(s * 0.18f, s * 0.74f, s * 0.12f, s * 0.12f));
    }

    /** 随工单：右上折角文件 + 标题行/两行内容 + 底部实心签名条。 */
    private static void drawTravelCard(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.22f, s * 0.08f);
        p.lineTo(s * 0.56f, s * 0.08f);
        p.lineTo(s * 0.80f, s * 0.32f);
        p.lineTo(s * 0.80f, s * 0.92f);
        p.lineTo(s * 0.22f, s * 0.92f);
        p.closePath();
        g2.draw(p);
        Path2D d = new Path2D.Float();
        d.moveTo(s * 0.32f, s * 0.24f);
        d.lineTo(s * 0.50f, s * 0.24f);
        d.moveTo(s * 0.32f, s * 0.50f);
        d.lineTo(s * 0.68f, s * 0.50f);
        d.moveTo(s * 0.32f, s * 0.64f);
        d.lineTo(s * 0.68f, s * 0.64f);
        g2.draw(d);
        g2.fill(new Rectangle2D.Float(s * 0.32f, s * 0.78f, s * 0.24f, s * 0.05f));
    }

    // ============ AI / Agent 图标（2026-11-03） ============

    /** 四角星（凹边菱形星芒）：cx/cy 中心、r 外接半径、w 腰宽比（0.2~0.3）。 */
    private static void sparkle(Graphics2D g2, float cx, float cy, float r, float w) {
        Path2D p = new Path2D.Float();
        p.moveTo(cx, cy - r);
        p.lineTo(cx + r * w, cy - r * w);
        p.lineTo(cx + r, cy);
        p.lineTo(cx + r * w, cy + r * w);
        p.lineTo(cx, cy + r);
        p.lineTo(cx - r * w, cy + r * w);
        p.lineTo(cx - r, cy);
        p.lineTo(cx - r * w, cy - r * w);
        p.closePath();
        g2.fill(p);
    }

    /** 机器人：天线 + 圆角头 + 双实心眼 + 嘴线。 */
    private static void drawRobot(Graphics2D g2, float s) {
        stroke(g2, s);
        // 天线
        g2.draw(new Line2D.Float(s * 0.5f, s * 0.3f, s * 0.5f, s * 0.16f));
        g2.fill(new Ellipse2D.Float(s * 0.46f, s * 0.08f, s * 0.08f, s * 0.08f));
        // 头（圆角矩形）
        g2.draw(new RoundRectangle2D.Float(s * 0.18f, s * 0.3f, s * 0.64f, s * 0.54f,
                s * 0.14f, s * 0.14f));
        // 双眼
        g2.fill(new Ellipse2D.Float(s * 0.31f, s * 0.44f, s * 0.1f, s * 0.1f));
        g2.fill(new Ellipse2D.Float(s * 0.59f, s * 0.44f, s * 0.1f, s * 0.1f));
        // 嘴
        g2.draw(new Line2D.Float(s * 0.38f, s * 0.66f, s * 0.62f, s * 0.66f));
    }

    /** 大脑：双叶轮廓 + 中缝 + 三突触点。 */
    private static void drawBrain(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.5f, s * 0.14f);
        p.quadTo(s * 0.66f, s * 0.14f, s * 0.72f, s * 0.28f);
        p.quadTo(s * 0.88f, s * 0.32f, s * 0.84f, s * 0.5f);
        p.quadTo(s * 0.9f, s * 0.66f, s * 0.76f, s * 0.74f);
        p.quadTo(s * 0.7f, s * 0.88f, s * 0.5f, s * 0.86f);
        p.quadTo(s * 0.3f, s * 0.88f, s * 0.24f, s * 0.74f);
        p.quadTo(s * 0.1f, s * 0.66f, s * 0.16f, s * 0.5f);
        p.quadTo(s * 0.12f, s * 0.32f, s * 0.28f, s * 0.28f);
        p.quadTo(s * 0.34f, s * 0.14f, s * 0.5f, s * 0.14f);
        p.closePath();
        g2.draw(p);
        g2.draw(new Line2D.Float(s * 0.5f, s * 0.16f, s * 0.5f, s * 0.84f));
        g2.fill(new Ellipse2D.Float(s * 0.32f, s * 0.38f, s * 0.08f, s * 0.08f));
        g2.fill(new Ellipse2D.Float(s * 0.62f, s * 0.44f, s * 0.08f, s * 0.08f));
        g2.fill(new Ellipse2D.Float(s * 0.4f, s * 0.62f, s * 0.08f, s * 0.08f));
    }

    /** 星芒：中央大四角星 + 右上/左下小星（AI 能力 glyph）。 */
    private static void drawSparkles(Graphics2D g2, float s) {
        sparkle(g2, s * 0.46f, s * 0.52f, s * 0.3f, 0.26f);
        sparkle(g2, s * 0.76f, s * 0.26f, s * 0.13f, 0.3f);
        sparkle(g2, s * 0.24f, s * 0.76f, s * 0.11f, 0.3f);
    }

    /** AI 对话：圆角气泡 + 尾巴 + 内嵌小星芒 + 两点。 */
    private static void drawChatAi(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new RoundRectangle2D.Float(s * 0.12f, s * 0.16f, s * 0.76f, s * 0.52f,
                s * 0.16f, s * 0.16f));
        Path2D tail = new Path2D.Float();
        tail.moveTo(s * 0.3f, s * 0.68f);
        tail.lineTo(s * 0.24f, s * 0.86f);
        tail.lineTo(s * 0.46f, s * 0.68f);
        g2.draw(tail);
        sparkle(g2, s * 0.5f, s * 0.42f, s * 0.14f, 0.28f);
        g2.fill(new Ellipse2D.Float(s * 0.28f, s * 0.4f, s * 0.06f, s * 0.06f));
        g2.fill(new Ellipse2D.Float(s * 0.66f, s * 0.4f, s * 0.06f, s * 0.06f));
    }

    /** 终端：圆角方框 + &gt; 折线 + 下划线。 */
    private static void drawTerminal(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new RoundRectangle2D.Float(s * 0.1f, s * 0.14f, s * 0.8f, s * 0.72f,
                s * 0.12f, s * 0.12f));
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.24f, s * 0.34f);
        p.lineTo(s * 0.4f, s * 0.48f);
        p.lineTo(s * 0.24f, s * 0.62f);
        g2.draw(p);
        g2.draw(new Line2D.Float(s * 0.5f, s * 0.64f, s * 0.72f, s * 0.64f));
    }

    /** 芯片：方核 + 内实心块 + 四边各三引脚。 */
    private static void drawCpu(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new RoundRectangle2D.Float(s * 0.26f, s * 0.26f, s * 0.48f, s * 0.48f,
                s * 0.08f, s * 0.08f));
        g2.fill(new Rectangle2D.Float(s * 0.42f, s * 0.42f, s * 0.16f, s * 0.16f));
        Path2D pins = new Path2D.Float();
        for (float x = 0.36f; x <= 0.64f; x += 0.14f) {
            pins.moveTo(s * x, s * 0.26f); pins.lineTo(s * x, s * 0.14f);      // 上
            pins.moveTo(s * x, s * 0.74f); pins.lineTo(s * x, s * 0.86f);      // 下
            pins.moveTo(s * 0.26f, s * x); pins.lineTo(s * 0.14f, s * x);      // 左
            pins.moveTo(s * 0.74f, s * x); pins.lineTo(s * 0.86f, s * x);      // 右
        }
        g2.draw(pins);
    }

    /** 知识图谱：三实心节点 + 两两连线。 */
    private static void drawGraph(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new Line2D.Float(s * 0.26f, s * 0.28f, s * 0.74f, s * 0.4f));
        g2.draw(new Line2D.Float(s * 0.26f, s * 0.28f, s * 0.42f, s * 0.76f));
        g2.draw(new Line2D.Float(s * 0.74f, s * 0.4f, s * 0.42f, s * 0.76f));
        g2.fill(new Ellipse2D.Float(s * 0.17f, s * 0.19f, s * 0.18f, s * 0.18f));
        g2.fill(new Ellipse2D.Float(s * 0.65f, s * 0.31f, s * 0.18f, s * 0.18f));
        g2.fill(new Ellipse2D.Float(s * 0.33f, s * 0.67f, s * 0.18f, s * 0.18f));
    }

    /** 麦克风：胶囊 + 底部托弧 + 立柱 + 底座。 */
    private static void drawMicrophone(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new RoundRectangle2D.Float(s * 0.34f, s * 0.1f, s * 0.32f, s * 0.46f,
                s * 0.16f, s * 0.16f));
        g2.draw(new Arc2D.Float(s * 0.2f, s * 0.22f, s * 0.6f, s * 0.6f,
                180f, -180f, Arc2D.OPEN));
        g2.draw(new Line2D.Float(s * 0.5f, s * 0.82f, s * 0.5f, s * 0.9f));
        g2.draw(new Line2D.Float(s * 0.36f, s * 0.9f, s * 0.64f, s * 0.9f));
    }

    /** 发送：纸飞机轮廓 + 折线。 */
    private static void drawSend(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.88f, s * 0.12f);
        p.lineTo(s * 0.12f, s * 0.44f);
        p.lineTo(s * 0.4f, s * 0.58f);
        p.lineTo(s * 0.54f, s * 0.88f);
        p.closePath();
        g2.draw(p);
        g2.draw(new Line2D.Float(s * 0.88f, s * 0.12f, s * 0.4f, s * 0.58f));
    }

    /** 闪电：实心折线 bolt。 */
    private static void drawLightning(Graphics2D g2, float s) {
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.58f, s * 0.08f);
        p.lineTo(s * 0.24f, s * 0.54f);
        p.lineTo(s * 0.44f, s * 0.54f);
        p.lineTo(s * 0.36f, s * 0.92f);
        p.lineTo(s * 0.74f, s * 0.42f);
        p.lineTo(s * 0.52f, s * 0.42f);
        p.closePath();
        g2.fill(p);
    }

    // ============ 通用补充图标（2026-11-03） ============

    /** 文件：折角页 + 两内容行。 */
    private static void drawFile(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.24f, s * 0.1f);
        p.lineTo(s * 0.58f, s * 0.1f);
        p.lineTo(s * 0.78f, s * 0.3f);
        p.lineTo(s * 0.78f, s * 0.9f);
        p.lineTo(s * 0.24f, s * 0.9f);
        p.closePath();
        g2.draw(p);
        Path2D fold = new Path2D.Float();
        fold.moveTo(s * 0.58f, s * 0.1f);
        fold.lineTo(s * 0.58f, s * 0.3f);
        fold.lineTo(s * 0.78f, s * 0.3f);
        g2.draw(fold);
        g2.draw(new Line2D.Float(s * 0.36f, s * 0.5f, s * 0.66f, s * 0.5f));
        g2.draw(new Line2D.Float(s * 0.36f, s * 0.66f, s * 0.66f, s * 0.66f));
    }

    /** 文件夹：带页签外形。 */
    private static void drawFolder(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.12f, s * 0.78f);
        p.lineTo(s * 0.12f, s * 0.24f);
        p.lineTo(s * 0.38f, s * 0.24f);
        p.lineTo(s * 0.46f, s * 0.34f);
        p.lineTo(s * 0.88f, s * 0.34f);
        p.lineTo(s * 0.88f, s * 0.78f);
        p.closePath();
        g2.draw(p);
    }

    /** 保存：软盘外形 + 上标签槽 + 下标签块。 */
    private static void drawSave(Graphics2D g2, float s) {
        stroke(g2, s);
        g2.draw(new Rectangle2D.Float(s * 0.14f, s * 0.14f, s * 0.72f, s * 0.72f));
        g2.draw(new Rectangle2D.Float(s * 0.34f, s * 0.14f, s * 0.32f, s * 0.28f));
        g2.draw(new Line2D.Float(s * 0.58f, s * 0.18f, s * 0.58f, s * 0.3f));
        g2.fill(new Rectangle2D.Float(s * 0.34f, s * 0.56f, s * 0.32f, s * 0.3f));
    }

    /**
     * 撤销/重做共用：「返回」钩形——箭头在左端指向左（撤销 = 回退），上横杆自箭尖向右接
     * 右侧顺时针半圆弧，下杆回收到左（mirror=true 为水平镜像的重做）。
     * 2026-11-27 修复：原实现是开口朝右的 C 弧 + 挂在弧末端的箭头，且箭头两翼同向朝上
     * （合成朝向与弧切线脱节的 V 形折角）；改为通行「undo」字形。
     */
    private static void drawArcArrow(Graphics2D g2, float s, boolean mirror) {
        if (mirror) {
            g2.translate(s, 0f);
            g2.scale(-1f, 1f);
        }
        stroke(g2, s);
        // 箭头：尖 (0.15, 0.36)，两翼在尖端右侧上下张开
        Path2D a = new Path2D.Float();
        a.moveTo(s * 0.30f, s * 0.21f);
        a.lineTo(s * 0.15f, s * 0.36f);
        a.lineTo(s * 0.30f, s * 0.51f);
        g2.draw(a);
        // 杆分三笔画（箭尖 → 上横杆 | 右侧半圆弧 | 底横杆回收）。弧不 append 进杆路径：Arc2D 的路径
        // 迭代自止角向起角遍历（与角度方向相反），connect 进同一路径会先连到弧的底端——画出
        // 「上横杆 → 竖弦 → 半环 → 斜线」且丢掉底横杆；单独成笔则与遍历方向无关。
        g2.draw(new Line2D.Float(s * 0.15f, s * 0.36f, s * 0.62f, s * 0.36f));
        g2.draw(new Arc2D.Float(s * 0.40f, s * 0.36f, s * 0.44f, s * 0.44f, -90f, 180f, Arc2D.OPEN));
        g2.draw(new Line2D.Float(s * 0.62f, s * 0.80f, s * 0.44f, s * 0.80f));
        if (mirror) {
            g2.scale(-1f, 1f);
            g2.translate(s, 0f);
        }
    }

    /** 撤销：左端左向箭头 + 右绕半圆弧的「返回」钩形。 */
    private static void drawUndo(Graphics2D g2, float s) { drawArcArrow(g2, s, false); }

    /** 重做：撤销的水平镜像。 */
    private static void drawRedo(Graphics2D g2, float s) { drawArcArrow(g2, s, true); }

    /** 播放：实心圆角三角。 */
    private static void drawPlay(Graphics2D g2, float s) {
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.32f, s * 0.2f);
        p.lineTo(s * 0.32f, s * 0.8f);
        p.lineTo(s * 0.82f, s * 0.5f);
        p.closePath();
        g2.fill(p);
    }

    /** 暂停：双圆角实心竖条。 */
    private static void drawPause(Graphics2D g2, float s) {
        g2.fill(new RoundRectangle2D.Float(s * 0.3f, s * 0.22f, s * 0.14f, s * 0.56f,
                s * 0.05f, s * 0.05f));
        g2.fill(new RoundRectangle2D.Float(s * 0.56f, s * 0.22f, s * 0.14f, s * 0.56f,
                s * 0.05f, s * 0.05f));
    }

    /** 放大/缩小：放大镜 + 十字（竖线）。 */
    private static void drawZoom(Graphics2D g2, float s, boolean plus) {
        stroke(g2, s);
        g2.draw(new Ellipse2D.Float(s * 0.14f, s * 0.14f, s * 0.54f, s * 0.54f));
        g2.draw(new Line2D.Float(s * 0.6f, s * 0.6f, s * 0.84f, s * 0.84f));
        g2.draw(new Line2D.Float(s * 0.41f, s * 0.29f, s * 0.41f, s * 0.53f));
        if (plus) g2.draw(new Line2D.Float(s * 0.29f, s * 0.41f, s * 0.53f, s * 0.41f));
    }

    /** 音量：喇叭轮廓 + 双声波弧。 */
    private static void drawVolume(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.14f, s * 0.4f);
        p.lineTo(s * 0.28f, s * 0.4f);
        p.lineTo(s * 0.46f, s * 0.24f);
        p.lineTo(s * 0.46f, s * 0.76f);
        p.lineTo(s * 0.28f, s * 0.6f);
        p.lineTo(s * 0.14f, s * 0.6f);
        p.closePath();
        g2.draw(p);
        // 双声波弧同以喇叭锥口右侧 (0.63, 0.5) 为圆心（外圈 rx=0.21/ry=0.26）——外圈右缘 0.84s，
        // 加半个笔画仍在图标盒内（修复前外圈 x 起点偏右致右缘到 1.02s，出盒被裁）
        g2.draw(new Arc2D.Float(s * 0.50f, s * 0.34f, s * 0.26f, s * 0.32f,
                -55f, 110f, Arc2D.OPEN));
        g2.draw(new Arc2D.Float(s * 0.42f, s * 0.24f, s * 0.42f, s * 0.52f,
                -52f, 104f, Arc2D.OPEN));
    }

    /** 静音：喇叭 + 叉。 */
    private static void drawVolumeOff(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.14f, s * 0.4f);
        p.lineTo(s * 0.28f, s * 0.4f);
        p.lineTo(s * 0.46f, s * 0.24f);
        p.lineTo(s * 0.46f, s * 0.76f);
        p.lineTo(s * 0.28f, s * 0.6f);
        p.lineTo(s * 0.14f, s * 0.6f);
        p.closePath();
        g2.draw(p);
        g2.draw(new Line2D.Float(s * 0.56f, s * 0.42f, s * 0.84f, s * 0.7f));
        g2.draw(new Line2D.Float(s * 0.84f, s * 0.42f, s * 0.56f, s * 0.7f));
    }

    /** 团队：前人（头+肩弧）+ 后人偏移轮廓。 */
    private static void drawUserGroup(Graphics2D g2, float s) {
        stroke(g2, s);
        // 后人（右上偏移）
        g2.draw(new Ellipse2D.Float(s * 0.58f, s * 0.16f, s * 0.22f, s * 0.22f));
        g2.draw(new Arc2D.Float(s * 0.52f, s * 0.46f, s * 0.42f, s * 0.4f,
                180f, -180f, Arc2D.OPEN));
        // 前人（左下，实心头）
        g2.fill(new Ellipse2D.Float(s * 0.2f, s * 0.2f, s * 0.26f, s * 0.26f));
        g2.draw(new Arc2D.Float(s * 0.12f, s * 0.56f, s * 0.5f, s * 0.44f,
                180f, -180f, Arc2D.OPEN));
    }

    /** 收藏：心形轮廓。 */
    private static void drawHeart(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.5f, s * 0.3f);
        p.quadTo(s * 0.34f, s * 0.12f, s * 0.22f, s * 0.24f);
        p.quadTo(s * 0.1f, s * 0.36f, s * 0.24f, s * 0.56f);
        p.quadTo(s * 0.36f, s * 0.72f, s * 0.5f, s * 0.84f);
        p.quadTo(s * 0.64f, s * 0.72f, s * 0.76f, s * 0.56f);
        p.quadTo(s * 0.9f, s * 0.36f, s * 0.78f, s * 0.24f);
        p.quadTo(s * 0.66f, s * 0.12f, s * 0.5f, s * 0.3f);
        p.closePath();
        g2.draw(p);
    }

    /** 安全：盾牌轮廓 + 内对勾。 */
    private static void drawShield(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.5f, s * 0.1f);
        p.lineTo(s * 0.84f, s * 0.22f);
        p.lineTo(s * 0.84f, s * 0.5f);
        p.quadTo(s * 0.84f, s * 0.72f, s * 0.5f, s * 0.9f);
        p.quadTo(s * 0.16f, s * 0.72f, s * 0.16f, s * 0.5f);
        p.lineTo(s * 0.16f, s * 0.22f);
        p.closePath();
        g2.draw(p);
        Path2D ck = new Path2D.Float();
        ck.moveTo(s * 0.38f, s * 0.48f);
        ck.lineTo(s * 0.47f, s * 0.58f);
        ck.lineTo(s * 0.64f, s * 0.36f);
        g2.draw(ck);
    }

    /** 代码：双 chevron + 斜杠。 */
    private static void drawCode(Graphics2D g2, float s) {
        stroke(g2, s);
        Path2D p = new Path2D.Float();
        p.moveTo(s * 0.38f, s * 0.28f);
        p.lineTo(s * 0.18f, s * 0.5f);
        p.lineTo(s * 0.38f, s * 0.72f);
        p.moveTo(s * 0.62f, s * 0.28f);
        p.lineTo(s * 0.82f, s * 0.5f);
        p.lineTo(s * 0.62f, s * 0.72f);
        g2.draw(p);
        g2.draw(new Line2D.Float(s * 0.55f, s * 0.22f, s * 0.45f, s * 0.78f));
    }

    // --- Self-check ---
    /**
     * 断言自检：构造参数防御（类型越界/null 色/尺寸过小抛 IAE）、各类型图标离屏渲染
     * 不抛异常与像素出现、对比度等契约。
     */
    @Override
    protected void selfCheck() {
        boolean threw = false;
        try {
            new AstIcon(-1);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : "bad type";
        threw = false;
        try {
            new AstIcon(TYPES.length);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : "type out of range";
        threw = false;
        try {
            new AstIcon(CHECK, null, 16);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : "null color";
        threw = false;
        try {
            new AstIcon(CHECK, Color.BLACK, 4);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : "size too small";
        threw = false;
        try {
            new AstIcon(CHECK, Color.BLACK, 99);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : "size too large";
        threw = false;
        try {
            new AstIcon(CHECK).setType(TYPES.length);   // 永远越界（原魔数 99 在 112 型下已合法）
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : "setType bad";
        threw = false;
        // W15-T3 陷阱⑨推翻：setColor(null) = 跟随主题（每次 paint 现取主题色），不再 IAE
        AstIcon followPin = new AstIcon(Type.CHECK, Color.BLACK, 16);
        followPin.setColor(null);   // null 不再抛——跟随主题哨兵
        assert followPin.getColor() == null : "setColor(null) 后 getColor()==null（跟随主题哨兵）";
        followPin.setThemeColor();   // 具名口与 setColor(null) 等效
        assert followPin.getColor() == null : "setThemeColor() 应与 setColor(null) 等效";
        threw = false;
        try {
            new AstIcon(CHECK).setSizeValue(4);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : "setSizeValue too small";
        threw = false;
        try {
            new AstIcon(null);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : "null enum type";
        threw = false;
        try {
            AstIcon.paintIcon(null, Type.CHECK, Color.BLACK, 16, 0f);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : "paintIcon null graphics";
        // 迁自 AstIconDemo（T1 断言审计）：null type 同样非法（组件原只断 null graphics）
        threw = false;
        try {
            AstIcon.paintIcon(new java.awt.image.BufferedImage(16, 16,
                    java.awt.image.BufferedImage.TYPE_INT_ARGB).createGraphics(),
                    null, Color.BLACK, 16, 0f);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assert threw : "paintIcon null type";

        // 迁自 AstIconDemo（T1 断言审计）：尺寸档位生效——prefSize 随构造/setSizeValue 更新
        AstIcon szMi = new AstIcon(Type.CHECK, ThemeManager.getCurrent().getPrimary(), 16);
        assert szMi.getPreferredSize().width == 16 : "pref size 16, got " + szMi.getPreferredSize();
        szMi.setSizeValue(48);
        assert szMi.getPreferredSize().width == 48 : "pref size 48, got " + szMi.getPreferredSize();

        // 旧 int 常量与枚举序号一致（向后兼容锁定）
        assert CHECK == 0 && CLOSE == 1 && ARROW_UP == 2 && ARROW_DOWN == 3
            && ARROW_LEFT == 4 && ARROW_RIGHT == 5 && PLUS == 6 && MINUS == 7
            && SEARCH == 8 && INFO == 9 && SUCCESS == 10 && WARNING == 11
            && ERROR == 12 && SETTING == 13 && USER == 14 && EYE == 15
            && REFRESH == 16 && EDIT == 17 && DELETE == 18 && EYE_OFF == 19
            : "legacy int constants must keep original values";
        // 旧 int 构造器与枚举构造器等价
        assert new AstIcon(CLOSE).getTypeEnum() == Type.CLOSE : "int ctor must map to enum";
        assert new AstIcon(Type.LOADING).getType() == Type.LOADING.ordinal() : "enum ctor ordinal";
        assert TYPES.length == 113 : "icon count, got " + TYPES.length;

        // 每个图标绘制非空（对比白底，非白像素 > 3）
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    for (Type t : TYPES) {
                        java.awt.image.BufferedImage img =
                            new java.awt.image.BufferedImage(24, 24, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        Graphics2D gg = img.createGraphics();
                        gg.setColor(Color.WHITE);
                        gg.fillRect(0, 0, 24, 24);
                        try {
                            paintIcon(gg, t, ThemeManager.getCurrent().getPrimary(), 24, 0f);
                        } finally {
                            gg.dispose();
                        }
                        int nonWhite = 0;
                        for (int x = 0; x < 24; x++)
                            for (int y = 0; y < 24; y++) {
                                int p = img.getRGB(x, y);
                                if (((p >> 16) & 0xFF) < 200 || ((p >> 8) & 0xFF) < 200 || (p & 0xFF) < 200) nonWhite++;
                            }
                        assert nonWhite > 3 : "icon " + t + " should draw visible pixels, nonWhite=" + nonWhite;
                    }
                }
            });
        } catch (Throwable t) {
            err[0] = t;
        }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // SF 风格守护 1：统一笔画宽度公式 max(1.5, s×0.075)（评审批 D S-15 描边加粗：
        // 16px→1.5、24px→1.8、32px→2.4，小尺寸不再偏淡偏虚）
        assert Math.abs(strokeW(12) - 1.5f) < 1e-4f : "strokeW(12) should hit 1.5px floor";
        assert Math.abs(strokeW(16) - 1.5f) < 1e-4f : "strokeW(16) should be 1.5px";
        assert Math.abs(strokeW(24) - 1.8f) < 1e-4f : "strokeW(24) should be 1.8px";
        assert Math.abs(strokeW(32) - 2.4f) < 1e-4f : "strokeW(32) should be 2.4px";

        // 状态图标 null 回落语义色（评审批 D）：INFO/SUCCESS/WARNING/ERROR 传 null 不抛且
        // 以主题语义色渲染出非空墨迹；非状态图标（CHECK）传 null 仍抛 IllegalArgumentException
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    Type[] stateTypes = {Type.INFO, Type.SUCCESS, Type.WARNING, Type.ERROR};
                    Theme th = ThemeManager.getCurrent();
                    Color[] semantics = {th.getInfo(), th.getSuccess(), th.getWarning(), th.getDanger()};
                    for (int i = 0; i < stateTypes.length; i++) {
                        java.awt.image.BufferedImage img =
                            new java.awt.image.BufferedImage(24, 24, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        Graphics2D gg = img.createGraphics();
                        gg.setColor(Color.WHITE);
                        gg.fillRect(0, 0, 24, 24);
                        boolean threw = false;
                        try {
                            paintIcon(gg, stateTypes[i], null, 24, 0f);
                        } catch (IllegalArgumentException e) {
                            threw = true;
                        } finally {
                            gg.dispose();
                        }
                        assert !threw : "状态图标 " + stateTypes[i] + " 传 null 应回落语义色而非抛异常";
                        int semanticHits = 0;
                        for (int x = 0; x < 24; x++)
                            for (int y = 0; y < 24; y++) {
                                int p = img.getRGB(x, y);
                                if (((p >> 16) & 0xFF) < 200 || ((p >> 8) & 0xFF) < 200 || (p & 0xFF) < 200) semanticHits++;
                            }
                        assert semanticHits > 3 : "状态图标 " + stateTypes[i] + " null 回落后应绘出语义色墨迹";
                        assert semantics[i] != null : "主题语义色不应为 null";
                    }
                    boolean nonStateThrew = false;
                    Graphics2D gg2 = new java.awt.image.BufferedImage(
                            16, 16, java.awt.image.BufferedImage.TYPE_INT_ARGB).createGraphics();
                    try { paintIcon(gg2, Type.CHECK, null, 16, 0f); }
                    catch (IllegalArgumentException e) { nonStateThrew = true; }
                    finally { gg2.dispose(); }
                    assert nonStateThrew : "非状态图标传 null 仍应抛 IllegalArgumentException";
                }
            });
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }

        // SF 风格守护 2：笔画粗细抽样 —— MINUS 水平线中线竖直切片的着色厚度
        // 应 ≈ strokeW(size)（含抗锯齿容差），且随尺寸增大不减（均匀笔画）。
        // CLOSE / CHECK 语义轮廓抽测：以纯红前景渲染，断言描边像素颜色命中（渲染无异常且非空白）。
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    int[] sizes = {16, 24, 32};
                    int prevThick = 0;
                    for (int sz : sizes) {
                        java.awt.image.BufferedImage img =
                            new java.awt.image.BufferedImage(sz, sz, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        Graphics2D gg = img.createGraphics();
                        gg.setColor(Color.WHITE);
                        gg.fillRect(0, 0, sz, sz);
                        try {
                            paintIcon(gg, Type.MINUS, Color.BLACK, sz, 0f);
                        } finally {
                            gg.dispose();
                        }
                        int thick = 0;
                        for (int y = 0; y < sz; y++) {
                            int p = img.getRGB(sz / 2, y);
                            int lum = (((p >> 16) & 0xFF) + ((p >> 8) & 0xFF) + (p & 0xFF)) / 3;
                            if (lum < 160) thick++;
                        }
                        float expect = strokeW(sz);
                        assert thick >= 1 : "MINUS stroke should hit pixels at size " + sz;
                        assert thick <= expect + 1.5f
                            : "MINUS stroke too thick at size " + sz + ": " + thick + " vs " + expect;
                        assert thick >= expect - 1.5f
                            : "MINUS stroke too thin at size " + sz + ": " + thick + " vs " + expect;
                        assert thick >= prevThick
                            : "stroke width must not shrink as size grows: " + thick + " < " + prevThick;
                        prevThick = thick;
                    }
                    // CLOSE / CHECK / CHEVRON 家族颜色命中（描边像素应接近前景色；
                    // 新增 chevron 图标在此获得非空白 + 前景色双重断言）
                    for (Type t : new Type[]{Type.CHECK, Type.CLOSE, Type.CHEVRON_UP,
                            Type.CHEVRON_DOWN, Type.CHEVRON_LEFT, Type.CHEVRON_RIGHT,
                            Type.DOUBLE_CHEVRON_LEFT, Type.DOUBLE_CHEVRON_RIGHT}) {
                        java.awt.image.BufferedImage img =
                            new java.awt.image.BufferedImage(24, 24, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        Graphics2D gg = img.createGraphics();
                        gg.setColor(Color.WHITE);
                        gg.fillRect(0, 0, 24, 24);
                        try {
                            paintIcon(gg, t, Color.RED, 24, 0f);
                        } finally {
                            gg.dispose();
                        }
                        int hits = 0;
                        for (int x = 0; x < 24; x++)
                            for (int y = 0; y < 24; y++) {
                                int p = img.getRGB(x, y);
                                if (((p >> 16) & 0xFF) > 200 && ((p >> 8) & 0xFF) < 80 && (p & 0xFF) < 80) hits++;
                            }
                        assert hits > 3 : "icon " + t + " should paint stroke-colored pixels, hits=" + hits;
                    }
                }
            });
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }

        // SF 风格守护 3：方向类图标（CHEVRON / DOUBLE_CHEVRON）LEFT↔RIGHT 成对镜像对称 ——
        // RIGHT 墨迹 bbox 绕自身中心水平镜像后与 LEFT 的像素重合率 ≥95%
        //（防朝向回归：臂展开方向写反、整体偏心等），并断言墨迹 bbox 水平居中。
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    Type[][] pairs = {{Type.CHEVRON_LEFT, Type.CHEVRON_RIGHT},
                                      {Type.DOUBLE_CHEVRON_LEFT, Type.DOUBLE_CHEVRON_RIGHT}};
                    int sz = 32;
                    for (Type[] pair : pairs) {
                        boolean[][] lm = renderInkMask(pair[0], sz);
                        boolean[][] rm = renderInkMask(pair[1], sz);
                        int lc = 0, rc = 0, lx0 = sz, lx1 = -1, rx0 = sz, rx1 = -1;
                        for (int x = 0; x < sz; x++)
                            for (int y = 0; y < sz; y++) {
                                if (lm[x][y]) { lc++; lx0 = Math.min(lx0, x); lx1 = Math.max(lx1, x); }
                                if (rm[x][y]) { rc++; rx0 = Math.min(rx0, x); rx1 = Math.max(rx1, x); }
                            }
                        assert lc > 0 && rc > 0 : pair[0] + "/" + pair[1] + " must paint ink pixels";
                        // bbox 水平居中：中心偏离画布中线 ≤1.5px
                        assert Math.abs((lx0 + lx1) / 2.0 - (sz - 1) / 2.0) <= 1.5
                            : pair[0] + " ink bbox not centered: [" + lx0 + ".." + lx1 + "]";
                        assert Math.abs((rx0 + rx1) / 2.0 - (sz - 1) / 2.0) <= 1.5
                            : pair[1] + " ink bbox not centered: [" + rx0 + ".." + rx1 + "]";
                        // RIGHT 墨迹 bbox 水平镜像（x → rx0+rx1−x）后与 LEFT 像素重合率 ≥95%
                        // 容 1px 栅格抖动：命中 = 镜像后的墨迹像素落在 LEFT 墨迹的 3×3 邻域内。
                        // 较新的 JDK（8u514、JDK 26）下圆头线帽的栅格化与 8u311 不同，左右两个
                        // 箭头的臂端相差 1px，不再是严格的逐像素镜像，严格比对只有 83.6%
                        // （8u311 是 100%）。容 1px 后两种渲染都是 100%；方向画反的负例仍在
                        // 60% 以下，95% 的门槛照旧有区分度（2026-12-07 实测）。
                        int hit = 0;
                        for (int x = rx0; x <= rx1; x++)
                            for (int y = 0; y < sz; y++) {
                                if (!rm[x][y]) continue;
                                int mx = rx0 + rx1 - x;
                                outer:
                                for (int dx = -1; dx <= 1; dx++)
                                    for (int dy = -1; dy <= 1; dy++) {
                                        int nx = mx + dx, ny = y + dy;
                                        if (nx >= 0 && nx < sz && ny >= 0 && ny < sz && lm[nx][ny]) {
                                            hit++;
                                            break outer;
                                        }
                                    }
                            }
                        float ratio = hit / (float) Math.min(lc, rc);
                        assert ratio >= 0.95f : pair[0] + "/" + pair[1] + " mirror overlap only "
                            + Math.round(ratio * 1000f) / 10f + "% (< 95%)";
                    }
                }
            });
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }

        // 守护 4（2026-11-27 用户实测缺陷修复）：全类型墨迹不出图标盒——64px 离屏渲染的墨迹 bbox
        // 不得触到最外圈像素（触边 = 几何越出 [0,s] 被组件裁切。修复前 VOLUME 外圈声波弧右缘
        // 到 1.02s、REFRESH 箭头一翼伸至 y=-0.10s，均被裁）。
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    final int sz = 64;
                    java.util.List<String> clipped = new java.util.ArrayList<String>();
                    for (Type t : TYPES) {
                        boolean[][] m = renderInkMask(t, sz);
                        int x0 = sz, x1 = -1, y0 = sz, y1 = -1;
                        for (int x = 0; x < sz; x++)
                            for (int y = 0; y < sz; y++)
                                if (m[x][y]) {
                                    x0 = Math.min(x0, x); x1 = Math.max(x1, x);
                                    y0 = Math.min(y0, y); y1 = Math.max(y1, y);
                                }
                        if (x0 <= 0 || y0 <= 0 || x1 >= sz - 1 || y1 >= sz - 1)
                            clipped.add(t + " bbox=[" + x0 + ".." + x1 + "]x[" + y0 + ".." + y1 + "]");
                    }
                    assert clipped.isEmpty()
                            : "icon ink must stay inside the icon box (touching edge = clipped): " + clipped;
                }
            });
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }

        // 守护 5（同上缺陷修复）：UNDO/REDO 为「返回」钩形——箭头在行进方向的前端（UNDO 左端）指向
        // 回退方向，箭尖是该侧最外墨迹（短墨段，≈一个笔画宽）且两翼在其后方上下张开；REDO 为
        // UNDO 的水平镜像。修复前箭头挂在 C 弧末端且两翼同向朝上（与弧走向脱节的 V 形折角）。
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    final int sz = 64;
                    for (Type t : new Type[]{Type.UNDO, Type.REDO}) {
                        boolean leftTip = t == Type.UNDO;
                        boolean[][] m = renderInkMask(t, sz);
                        int x0 = sz, x1 = -1;
                        for (int x = 0; x < sz; x++)
                            for (int y = 0; y < sz; y++)
                                if (m[x][y]) { x0 = Math.min(x0, x); x1 = Math.max(x1, x); }
                        // 距箭尖 1 列 / 0.14s 列（均朝箭身方向）的墨迹竖向跨度
                        int tip = leftTip ? x0 : x1;
                        int dir = leftTip ? 1 : -1;
                        int capSpan = inkColumnSpan(m, tip + dir);
                        int wingSpan = inkColumnSpan(m, tip + dir * Math.round(sz * 0.14f));
                        assert capSpan > 0 && capSpan <= Math.round(strokeW(sz)) + 3
                                : t + " arrow tip should be the outermost ink as a short segment (≈ one stroke), span=" + capSpan;
                        assert wingSpan >= Math.round(sz * 0.20f)
                                : t + " arrowhead barbs should open behind the tip (up/down), span=" + wingSpan;
                        // 字形主体（评审发现补充）：箭尖 → 上横杆 → 右侧半圆弧 → 底横杆回收到左，环内空白。
                        // 首版修复把弧 append 进杆路径：Arc2D 的路径迭代自止角向起角遍历，实际画出
                        // 「上横杆 → 竖弦 → 半环 → 斜线」且丢掉底横杆（D 形加一斜）——只看箭尖的钉发现不了。
                        int topBarY = Math.round(0.36f * sz), ringMidY = Math.round(0.58f * sz), botBarY = Math.round(0.80f * sz);
                        int topBarX = leftTip ? Math.round(0.38f * sz) : sz - 1 - Math.round(0.38f * sz);
                        int botBarX = leftTip ? Math.round(0.53f * sz) : sz - 1 - Math.round(0.53f * sz);
                        int centerBlankX = leftTip ? Math.round(0.62f * sz) : sz - 1 - Math.round(0.62f * sz);
                        int innerBlankX = leftTip ? Math.round(0.53f * sz) : sz - 1 - Math.round(0.53f * sz);
                        assert m[topBarX][topBarY] : t + " 上横杆中点应有墨迹";
                        assert m[botBarX][botBarY] : t + " 底横杆中点应有墨迹（杆应回收到底）";
                        assert !m[centerBlankX][ringMidY] : t + " 半圆弧圆心处不应有墨迹（多出的竖弦）";
                        assert !m[innerBlankX][ringMidY] : t + " 半圆环内不应有墨迹（多出的斜线）";
                    }
                }
            });
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }

        // spin：启用后相位推进（LOADING 旋转）
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    AstIcon ld = new AstIcon(Type.LOADING, ThemeManager.getCurrent().getPrimary(), 20);
                    ld.setBounds(0, 0, 20, 20);
                    assert !ld.isSpinRunning() : "spin default off";
                    ld.setSpinEnabled(true);
                    assert ld.isSpinRunning() : "spin should start";
                    assert ld.getSpinPhase() == 0f : "spin 起步相位应为 0, got " + ld.getSpinPhase();
                    ld.setSpinEnabled(false);
                    assert !ld.isSpinRunning() : "spin should stop";
                    assert ld.getSpinPhase() == 0f : "stop 应复位相位为 0, got " + ld.getSpinPhase();
                    // 特征断言：spin 周期 640ms = 旧 40ms tick × 16 步（每步 π/8 rad），转速逐毫秒一致
                    assert SPIN_CYCLE_MS == 640 : "spin 周期应为 640ms, got " + SPIN_CYCLE_MS;
                    // ---- 生命周期收尾（perf-idle ②）：移出层级停自旋、重挂恢复 ----
                    // spinLoop 直持不经 AnimationManager（基类 stopAll 管不到），removeNotify 补停。
                    // Animator 不变量：isRunning == 已注册共享时钟（stop 即注销），故此处以
                    // isRunning 翻转锁定"时钟活跃集复原"（AnimationClock 包私有，跨包不可直读）。
                    AstIcon spin2 = new AstIcon(Type.LOADING, ThemeManager.getCurrent().getPrimary(), 20);
                    spin2.setSpinEnabled(true);
                    assert spin2.isSpinRunning() : "spin 开启应注册时钟（isRunning=true）";
                    JFrame sf = new JFrame();
                    sf.getContentPane().add(spin2);
                    sf.pack();   // → addNotify：isRunning 守卫，运行中不得中断/重置
                    assert spin2.isSpinRunning() : "入层不得中断运行中的自旋";
                    sf.getContentPane().remove(spin2);   // → removeNotify → 补停（时钟注销）
                    assert !spin2.isSpinRunning() : "移出层级应停自旋并从时钟注销（修复前常驻空转）";
                    sf.getContentPane().add(spin2);      // → addNotify → spinWanted 重启
                    assert spin2.isSpinRunning() : "重挂应按 spinWanted 恢复自旋";
                    spin2.setSpinEnabled(false);
                    assert !spin2.isSpinRunning() : "重挂后 setSpinEnabled(false) 应停";
                    sf.dispose();
                }
            });
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        // pulse（批六十九一期）：包络纯函数锚 / 启停复位 / 禁用直落静息 / 缩放绘制路径 / 生命周期镜像
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    assert pulseEnvelope(0f) == 0f
                            && Math.abs(pulseEnvelope(0.25f) - 0.5f) < 1e-6f
                            && Math.abs(pulseEnvelope(0.5f) - 1f) < 1e-6f
                            && Math.abs(pulseEnvelope(0.75f) - 0.5f) < 1e-6f : "包络余弦半波锚";
                    assert pulseScale(0f) == 1f && Math.abs(pulseScale(1f) - 0.88f) < 1e-6f
                            : "缩放锚：静息 1.0 / 最深 0.88";
                    AstIcon pl = new AstIcon(Type.CIRCLE_CHECK, ThemeManager.getCurrent().getSuccess(), 20);
                    pl.setBounds(0, 0, 20, 20);
                    assert !pl.isPulseRunning() && pl.getPulseEnvelope() == 0f : "pulse 默认关且静息";
                    pl.setPulseEnabled(true);
                    assert pl.isPulseRunning() && pl.getPulseEnvelope() == 0f : "开启注册时钟且起步静息";
                    pl.setPulseEnabled(false);
                    assert !pl.isPulseRunning() && pl.getPulseEnvelope() == 0f : "停止复位满尺寸";
                    // 禁用动画：开启也不入时钟（isRunning=false 兜底）且渲染 = 关闭态逐像素同一
                    boolean prevAnim = org.swelement.core.Animator.isAnimationsEnabled();
                    org.swelement.core.Animator.setAnimationsEnabled(false);
                    try {
                        pl.setPulseEnabled(true);
                        assert !pl.isPulseRunning() : "禁用动画下 pulse 不入时钟";
                        assert pl.getPulseEnvelope() == 0f : "禁用直落静息（beginLoop 落相位 0）";
                        java.awt.image.BufferedImage a = paintToImage(pl);
                        pl.setPulseEnabled(false);
                        java.awt.image.BufferedImage b = paintToImage(pl);
                        boolean same = a.getWidth() == b.getWidth() && a.getHeight() == b.getHeight();
                        outer:
                        for (int y = 0; y < a.getHeight() && same; y++) {
                            for (int x = 0; x < a.getWidth(); x++) {
                                if (a.getRGB(x, y) != b.getRGB(x, y)) { same = false; break outer; }
                            }
                        }
                        assert same : "禁用态开启/关闭渲染应逐像素同一（基线确定性口径）";
                    } finally {
                        org.swelement.core.Animator.setAnimationsEnabled(prevAnim);
                    }
                    // 缩放绘制路径：pulseT=1（最深）→ 墨迹面积小于静息（向内缩 12% 可见）
                    pl.pulseT = 1f;
                    int deepInk = countInk(paintToImage(pl));
                    pl.pulseT = 0f;
                    int restInk = countInk(paintToImage(pl));
                    assert deepInk > 0 && deepInk < restInk
                            : "呼吸最深墨迹应在 (0, 静息) 开区间, got " + deepInk + "/" + restInk;
                    // 生命周期镜像（perf-idle ② 同律）：移出层级停 / 重挂按意图恢复
                    AstIcon pl2 = new AstIcon(Type.WARNING, ThemeManager.getCurrent().getWarning(), 20);
                    pl2.setPulseEnabled(true);
                    assert pl2.isPulseRunning() : "开启注册时钟";
                    JFrame pf = new JFrame();
                    pf.getContentPane().add(pl2);
                    pf.pack();
                    assert pl2.isPulseRunning() : "入层不得中断运行中的呼吸";
                    pf.getContentPane().remove(pl2);
                    assert !pl2.isPulseRunning() : "移出层级应停呼吸并从时钟注销";
                    pf.getContentPane().add(pl2);
                    assert pl2.isPulseRunning() : "重挂应按 pulseWanted 恢复呼吸";
                    pl2.setPulseEnabled(false);
                    pf.dispose();
                }
            });
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        // draw-in（批六十九二期）：进度锚 / 墨迹单调 / 完成态=旧签名 / 一次性启停与中断定格
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    assert theme().getAnimDrawIn() == 600 : "画入档 600ms 锚（可读时长）";
                    assert progressFrac(0f, 0.55f, 1f) == 0f
                            && Math.abs(progressFrac(0.775f, 0.55f, 1f) - 0.5f) < 1e-6f
                            && progressFrac(1f, 0.55f, 1f) == 1f : "progressFrac 线性夹取锚";
                    AstIcon di = new AstIcon(Type.CIRCLE_CHECK, Color.BLACK, 20);
                    di.setBounds(0, 0, 20, 20);
                    assert di.getDrawProgress() == 1f && !di.isDrawInRunning() : "默认完成态不运行动画";
                    int full = countInk(paintToImage(di));
                    boolean[][] mask = renderInkMask(Type.CIRCLE_CHECK, 20);   // 旧签名（5 参委托 1f）
                    int legacy = 0;
                    for (boolean[] row : mask) for (boolean b : row) if (b) legacy++;
                    assert full == legacy : "完成态墨迹应与旧签名一致: " + full + " vs " + legacy;
                    di.drawProgress = 0.8f;
                    int p8 = countInk(paintToImage(di));
                    di.drawProgress = 0.3f;
                    int p3 = countInk(paintToImage(di));
                    di.drawProgress = 0f;
                    int p0 = countInk(paintToImage(di));
                    assert p0 < p3 && p3 < p8 && p8 < full
                            : "墨迹随画入进度严格单调: " + p0 + "/" + p3 + "/" + p8 + "/" + full;
                    boolean prevAnim = org.swelement.core.Animator.isAnimationsEnabled();
                    org.swelement.core.Animator.setAnimationsEnabled(false);
                    try {
                        di.drawProgress = 1f;
                        di.playDrawIn();
                        assert di.getDrawProgress() == 1f && !di.isDrawInRunning()
                                : "禁用动画直落完成态";
                    } finally {
                        org.swelement.core.Animator.setAnimationsEnabled(prevAnim);
                    }
                    di.playDrawIn();
                    assert di.isDrawInRunning() && di.getDrawProgress() == 0f : "开启起步首帧 0";
                    di.removeNotify();   // 中断 → 定格完成态（一次性语义：重挂不续播）
                    assert di.getDrawProgress() == 1f && !di.isDrawInRunning() : "中断定格完成态";
                }
            });
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        // Icon 接口验证
        AstIcon iface = new AstIcon(Type.CHECK, ThemeManager.getCurrent().getPrimary(), 24);
        assert iface instanceof Icon : "AstIcon must implement javax.swing.Icon";
        assert iface.getIconWidth() == 24 : "icon width 24, got " + iface.getIconWidth();
        assert iface.getIconHeight() == 24 : "icon height 24, got " + iface.getIconHeight();
        java.awt.image.BufferedImage iimg = new java.awt.image.BufferedImage(24, 24, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D ig = iimg.createGraphics();
        try {
            iface.paintIcon(null, ig, 0, 0);
        } finally {
            ig.dispose();
        }

        // W15-T3 跟随主题钉：setColor(null) 每次 paint 现取主题色（状态图标取语义 token，
        // 其余取 textRegular）；setThemeColor() 具名口等效；主题切换后墨色随主题变化。
        try {
            SwingUtilities.invokeAndWait(new Runnable() {
                public void run() {
                    AstIcon fol = new AstIcon(Type.CHECK, Color.BLACK, 24);
                    fol.setColor(null);
                    fol.setBounds(0, 0, 24, 24);
                    // 注：tol=40——白底(255)与暗色主题 textRegular(≈207 灰)逐通道差可能
                    // 邻近，故 sameImage 交叉验证前置（跟随渲染须随主题切换变化）。
                    Color trLight = ThemeManager.getCurrent().getTextRegular();
                    java.awt.image.BufferedImage imgL = paintToImage(fol);
                    assert hasNearInk(imgL, trLight, 40)
                            : "setColor(null) 应以当前主题 textRegular 渲染";
                    // setThemeColor() 具名口等效（显式色 → 具名口 → 现取主题）
                    AstIcon fol2 = new AstIcon(Type.CHECK, Color.RED, 24);
                    fol2.setThemeColor();
                    fol2.setBounds(0, 0, 24, 24);   // paintToImage 需组件 bounds（clip 源）
                    assert fol2.getColor() == null : "setThemeColor() 应与 setColor(null) 等效";
                    java.awt.image.BufferedImage imgL2 = paintToImage(fol2);
                    assert hasNearInk(imgL2, trLight, 40) : "setThemeColor() 后应现取主题色渲染";
                    // 状态图标 null 跟随语义色 token
                    AstIcon info = new AstIcon(Type.INFO, Color.BLACK, 24);
                    info.setColor(null);
                    info.setBounds(0, 0, 24, 24);
                    java.awt.image.BufferedImage imgInfo = paintToImage(info);
                    assert hasNearInk(imgInfo, ThemeManager.getCurrent().getInfo(), 40)
                            : "状态图标 setColor(null) 应跟随语义色 token";
                    // 主题切换 → null 跟随应现取新主题色（墨色随主题变化）
                    String savedFol = ThemeManager.getCurrent().getName();
                    try {
                        ThemeManager.setCurrent("element-light".equals(savedFol)
                                ? "element-dark" : "element-light");
                        Color trNew = ThemeManager.getCurrent().getTextRegular();
                        java.awt.image.BufferedImage imgD = paintToImage(fol);
                        assert !sameImage(imgL, imgD) : "null 跟随渲染应随主题切换变化";
                        assert hasNearInk(imgD, trNew, 40)
                                : "主题切换后 null 跟随应现取新主题色";
                    } finally {
                        if (!ThemeManager.getCurrent().getName().equals(savedFol)) {
                            ThemeManager.setCurrent(savedFol);
                        }
                    }
                    assert savedFol.equals(ThemeManager.getCurrent().getName()) : "主题现场应恢复";
                }
            });
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }

        // ---- 对比度（AGENTS 规范）：跟随主题的常规图标墨 = textRegular，须在三种常用底上 ≥4.5:1
        //      （图标承载信息，按文字口径从严；显式 setColor 的自定义墨由调用方负责，不在此口径内）。
        //      状态图标（INFO/SUCCESS/WARNING/ERROR）按实心语义色绘制，属 Element 同款观感例外，
        //      这里改用「等值断言」防派生回潮：effectiveColor() 必须逐位等于主题语义 token。
        for (String tn : new String[]{"element-light", "element-dark"}) {
            String pick = ThemeManager.getCurrent().getName();
            try {
                ThemeManager.setCurrent(tn);
                org.swelement.core.ElementTheme.assertContrast(
                        theme().getTextRegular(), theme().getFillBlank(), tn + " AstIcon 主题墨 on fillBlank");
                org.swelement.core.ElementTheme.assertContrast(
                        theme().getTextRegular(), theme().getFillBase(), tn + " AstIcon 主题墨 on fillBase");
                if (!theme().isDark()) {
                    org.swelement.core.ElementTheme.assertContrast(
                            theme().getTextRegular(), Color.WHITE, tn + " AstIcon 主题墨 on 白底");
                }
                Type[] stateTypes = {Type.INFO, Type.SUCCESS, Type.WARNING, Type.ERROR};
                Color[] stateColors = {theme().getInfo(), theme().getSuccess(),
                        theme().getWarning(), theme().getDanger()};
                for (int i = 0; i < stateTypes.length; i++) {
                    AstIcon probe = new AstIcon(stateTypes[i]);
                    probe.setThemeColor();   // null = 跟随主题（构造器默认给主色，非跟随态）
                    assert probe.effectiveColor().getRGB() == stateColors[i].getRGB()
                            : tn + " " + stateTypes[i] + " 跟随态应取语义 token, got " + probe.effectiveColor();
                }
            } finally {
                ThemeManager.setCurrent(pick);
            }
        }

        System.out.println("AstIcon self-check OK (" + TYPES.length + " icons)");
    }

    /** W15-T3 跟随钉辅助：白底图中是否存在与 target 距离 ≤ tol 的像素（逐通道距离）。 */
    private static boolean hasNearInk(java.awt.image.BufferedImage img, Color target, int tol) {
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int px = img.getRGB(x, y);
                int dr = Math.abs(((px >> 16) & 0xFF) - target.getRed());
                int dg = Math.abs(((px >> 8) & 0xFF) - target.getGreen());
                int db = Math.abs((px & 0xFF) - target.getBlue());
                if (dr <= tol && dg <= tol && db <= tol) return true;
            }
        }
        return false;
    }

    /** W15-T3 跟随钉辅助：两图是否逐像素相同（尺寸不同即不同）。 */
    private static boolean sameImage(java.awt.image.BufferedImage a, java.awt.image.BufferedImage b) {
        if (a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) return false;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) {
                if (a.getRGB(x, y) != b.getRGB(x, y)) return false;
            }
        }
        return true;
    }

    /** selfCheck 辅助：组件本体离屏渲染（白底——墨迹面积可比）。 */
    private static java.awt.image.BufferedImage paintToImage(AstIcon icon) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                icon.size, icon.size, java.awt.image.BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, icon.size, icon.size);
        try {
            icon.paint(g);
        } finally {
            g.dispose();
        }
        return img;
    }

    /** selfCheck 辅助：白底图上的墨迹像素数（亮度 < 160）。 */
    private static int countInk(java.awt.image.BufferedImage img) {
        int n = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int p = img.getRGB(x, y);
                int lum = (((p >> 16) & 0xFF) + ((p >> 8) & 0xFF) + (p & 0xFF)) / 3;
                if (lum < 160) n++;
            }
        }
        return n;
    }

    /**
     * selfCheck 辅助：离屏渲染图标为墨迹掩码（白底 + 黑前景，亮度阈值 160）。
     *
     * @param t  图标类型
     * @param sz 渲染边长（px）
     * @return {@code mask[x][y]}，{@code true} 表示该像素为墨迹
     */
    private static boolean[][] renderInkMask(Type t, int sz) {
        java.awt.image.BufferedImage img =
            new java.awt.image.BufferedImage(sz, sz, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = img.createGraphics();
        gg.setColor(Color.WHITE);
        gg.fillRect(0, 0, sz, sz);
        try {
            paintIcon(gg, t, Color.BLACK, sz, 0f);
        } finally {
            gg.dispose();
        }
        boolean[][] mask = new boolean[sz][sz];
        for (int x = 0; x < sz; x++)
            for (int y = 0; y < sz; y++) {
                int p = img.getRGB(x, y);
                int lum = (((p >> 16) & 0xFF) + ((p >> 8) & 0xFF) + (p & 0xFF)) / 3;
                mask[x][y] = lum < 160;
            }
        return mask;
    }

    /**
     * selfCheck 辅助：墨迹掩码某一列的竖向跨度（最上墨迹到最下墨迹的像素数）；该列无墨记 0。
     *
     * @param m 墨迹掩码（{@link #renderInkMask} 口径，{@code mask[x][y]}）
     * @param x 列号
     * @return 竖向跨度（px），无墨为 0
     */
    private static int inkColumnSpan(boolean[][] m, int x) {
        if (x < 0 || x >= m.length) return 0;
        int y0 = -1, y1 = -1;
        for (int y = 0; y < m[x].length; y++) {
            if (m[x][y]) {
                if (y0 < 0) y0 = y;
                y1 = y;
            }
        }
        return y0 < 0 ? 0 : y1 - y0 + 1;
    }

    /**
     * 自检入口：验证构造器参数校验、旧版常量兼容性、图标绘制可见性及旋转动画。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstIcon(CHECK).selfCheck();
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：图标。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.ICON;
    }
}
