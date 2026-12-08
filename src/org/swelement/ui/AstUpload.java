package org.swelement.ui;

import org.swelement.core.AstLog;
import org.swelement.core.Easing;
import org.swelement.core.ElementTheme;
import org.swelement.core.ListenerList;
import org.swelement.core.theme.SizeTier;
import org.swelement.core.theme.Theme;
import org.swelement.framework.AstDisplayComponent;
import org.swelement.framework.util.AstMessages;

import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;
import javax.swing.TransferHandler;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.dnd.DropTarget;
import java.awt.dnd.DropTargetAdapter;
import java.awt.dnd.DropTargetDragEvent;
import java.awt.dnd.DropTargetDropEvent;
import java.awt.dnd.DropTargetEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileFilter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.TooManyListenersException;

/**
 * 附件上传面板（V2 备忘池销账，设计文档 docs/superpowers/specs/2026-09-27-upload-design）——
 * 选文件/拖入 → 队列（名称+大小+进度+状态）→ 传输进度与终态 → 移除/重试。
 *
 * <p><b>职责边界</b>：组件只负责<b>队列 UI 与状态机</b>；真实传输由业务实现
 * {@link UploadHandler} 执行（本库零网络依赖——与全库一致）。条目登记（或重试）
 * 即触发 {@code handler.upload}，并发度由 handler 自理（组件不排队节流）；
 * handler 完成后经 {@link Callback#progress(int)}/{@link Callback#success()}/
 * {@link Callback#failure(String)} 回报。
 *
 * <p><b>状态机</b>：{@code WAITING →（dispatch）→ UPLOADING →（cb）→ SUCCESS | FAILED}；
 * {@code UPLOADING --cancel--> CANCELED}；{@code FAILED --retry--> WAITING（再 dispatch）}。
 * <b>终态封印</b>：条目达 SUCCESS/FAILED/CANCELED 后，任何迟到的 progress/success/failure
 * 一律忽略（已移除条目的迟到回调同样忽略）。
 *
 * <p><b>EDT 纪律（spec §5）</b>：handler 回调可能来自任意线程——组件内部经
 * {@code SwingUtilities.invokeLater} 收敛到 EDT 后才改状态机/repaint（回调本就来自
 * EDT 时直行，等价收敛，且保证 handler 即答式同步回调语义确定）；所有公开方法须在
 * EDT 上调用（库内组件一致口径）。{@code removeNotify} 不中断进行中的上传
 * （业务自行决定 cancel——组件无从感知传输生命周期）。
 *
 * <p><b>渲染与命中（spec §4，「命中即绘制」硬规则）</b>：面板自绘（fillBlank 底 +
 * borderBase 圆角描边，AstAlarmPanel 同款）；行结构自左向右 = 文件名（ellipsis +
 * 全名 tooltip，宽随空间伸缩）→ 大小（caption 灰）→ 状态区（24px 下限，文字态自适应
 * 加宽）→ 操作区（FAILED 行恒显「重试」链接；非 UPLOADING 行 hover 显示 ×）。
 * 状态区：UPLOADING = 行内 4px 进度细条（自底随 pct 伸长；AstProgress 组件不嵌入，
 * 值域语义对齐其 0-100）+ 百分比 caption；SUCCESS = {@code CIRCLE_CHECK}（success 派生墨）；
 * FAILED = {@code CIRCLE_CLOSE}（danger 派生墨，tooltip=失败原因）；CANCELED = 灰
 * caption「已取消」；WAITING = 灰 caption「等待」。绘制时登记的命中矩形与命中判定
 * 用<b>同一实例</b>（hitTargetAt 返回绘制登记的原矩形）——× 未 hover 不绘制即不可命中。
 *
 * <p><b>拖入</b>：{@code TransferHandler} 支持 {@code javaFileListFlavor}——dragOver
 * 时边框高亮（primary 派生描边 1px→2px + 浅 primary 底，Animator 150ms 过渡），drop
 * 追加队列（统一走 addFiles：过滤/限额/守卫同口径）。头部「选择文件」按钮 →
 * {@code JFileChooser}（多选、FILES_ONLY、acceptFilter 应用）。
 * <p><b>禁用级联契约（W13-T4，声明面）</b>：{@code canImport} 判定<b>只看 flavor</b>、
 * 与组件启用态无关——禁用下拖入光标仍显示「可落放」（Swing 光标由 canImport 驱动，
 * 组件不伪造拒绝光标），实际落放被 {@code importData} 的启用门拒绝（返回 false 不入队）；
 * 拖入高亮与禁用同口径——禁用期间 dragEnter 不点亮；若拖入中途（高亮已点亮时）被
 * {@code setEnabled(false)}，已点亮高亮不立刻熄灭（禁用只拦新增点亮），dragExit/drop
 * 的既有撤除路径仍然在列——高亮自愈，不滞留到下一次交互。
 * {@link #setEnabled(boolean)} 级联其余面（pickBtn/clearBtn/syncHeader 写回）见该方法 javadoc。
 *
 * <p><b>限额与过滤</b>：{@link #setLimit}（0 = 无限制，默认）超限追加被拒——拒绝数由
 * {@link #addFiles} 返回（spec §7-3「返回被拒数」条款，故 addFiles 返回 int 而非 void）；
 * {@link #setAcceptFilter} 对选择/拖入/编程式追加统一生效，被滤除的忽略。
 * 逐文件拒绝归因经 {@link #addRejectListener}（{@link RejectReason} 的
 * OVER_LIMIT/FILTERED_OUT 两态，三路同源——W13-T4）。
 *
 * <p>用法示例：
 * <pre>
 *   AstUpload up = new AstUpload();
 *   up.setUploadHandler(new AstUpload.UploadHandler() {
 *       public void upload(AstUpload.Item item, AstUpload.Callback cb) {
 *           businessClient.asyncUpload(item.getName(), item.getSize(),
 *               pct -&gt; cb.progress(pct),      // 业务线程回调——组件内部收敛到 EDT
 *               ok -&gt; cb.success(),
 *               err -&gt; cb.failure(err.getMessage()));
 *       }
 *   });
 *   up.addFiles(file1, file2);            // 返回超限被拒数
 *   up.addListener(item -&gt; refreshRow(item));
 * </pre>
 *
 * <p>V1 边界：分片/断点续传（传输语义属业务层）、缩略预览/文件类型图标
 * （AstIcon 无通用文件图标，不强造）、并发调度、目录递归拖入均不做。
 * 文案经 {@link AstMessages} 键化（i18n 批 1；en 值开发直写，交付前业务校订）。
 *
 * <p><b>表单取值契约（FormValueProvider）</b>：值 = 已入队文件名按入队序分号连接
 * （"a.pdf;b.csv"）；{@link #setFormValue(String)} 为值级复位——清空队列并把分号串
 * 记录为<b>待补文件名</b>（仅表单回显用，不重建队列条目，边界见该方法 javadoc）。
 * 队列摘要（条目数/失败数/逐名列表）另经 {@link #getFileCount()}/
 * {@link #getFailedCount()}/{@link #getFileNames()} 暴露——表单级反馈
 * （摘要行「N 个文件 / M 个失败」）与提交方对账用；getFileNames 与 getFormValue
 * 同源但列表承载，文件名含分号的切分有损边界由列表口径闭合。
 */
public class AstUpload extends AstDisplayComponent implements FormValueProvider {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstUpload.class);

    // ==================== 常量（spec §4 锚点；间距均引用主题语义 token） ====================

    /** 状态区最小宽（spec §4 24px 锚点：图标态；文字态自适应加宽）。 */
    static final int STATUS_ZONE_MIN = 24;
    /** 操作区 × 命中方边长（spec §4 24px）。 */
    static final int ACTION_CLOSE_ZONE = 24;
    /** 进度细条宽（spec §4 行内 4px）。 */
    static final int STRIP_W = 4;
    /** 状态图标边长（CIRCLE_CHECK/CIRCLE_CLOSE/CLOSE；AstIcon 合法域 [12,64]）。 */
    static final int ICON_SIZE = 16;
    /** 首选宽（业务可入 JScrollPane 滚动/自行拉伸）。 */
    private static final int PREF_W = 380;
    /** 空态提示区高（约两行行高，提示行居中）。 */
    static final int EMPTY_AREA_H = 64;
    /** 空态提示文案（i18n 键 upload.empty.hint）。 */
    static String emptyHint() { return AstMessages.get("upload.empty.hint"); }
    /** 重试链接文案（i18n 键 upload.retry）。 */
    static String retryText() { return AstMessages.get("upload.retry"); }
    /** 等待态文案（i18n 键 upload.waiting）。 */
    static String waitingText() { return AstMessages.get("upload.waiting"); }
    /** 已取消态文案（i18n 键 upload.canceled）。 */
    static String canceledText() { return AstMessages.get("upload.canceled"); }
    /** 省略号（名称 ellipsis）。 */
    static final String ELLIPSIS = "…";
    /** 拖入高亮动画通道（150ms = getAnimFast hover/微反馈档）。 */
    private static final String ANIM_DRAG = "drag";
    /** 拖入底色向 primary 的最大渗色比例（浅 primary 底；组件级视觉常量）。 */
    private static final float DRAG_TINT = 0.10f;

    // ==================== 公共类型 ====================

    /**
     * 传输执行者：组件在条目登记/重试时调用 {@link #upload}；实现须在完成后经
     * {@code cb} 回报。回调可能来自任意线程——组件内部 invokeLater 收敛（EDT 纪律）。
     */
    public interface UploadHandler {
        /**
         * 执行一条附件的真实传输。
         *
         * @param item 队列条目（业务只读：name/size/status/pct/reason）
         * @param cb   回报通道（progress/success/failure；终态封印后的回报被组件忽略）
         */
        void upload(Item item, Callback cb);
    }

    /**
     * 回报通道：{@code progress(0-100)} / {@code success} / {@code failure(reason)}。
     * 终态封印：Item 达 SUCCESS/FAILED/CANCELED 后任何迟到的 progress/success/failure
     * 一律忽略。
     */
    public interface Callback {
        /**
         * 回报进度（0-100，越界钳制；仅在 UPLOADING 态生效）。
         *
         * @param pct 进度百分比
         */
        void progress(int pct);

        /** 回报成功（仅 UPLOADING 态生效；条目转入 SUCCESS，pct 定格 100）。 */
        void success();

        /**
         * 回报失败（仅 UPLOADING 态生效；条目转入 FAILED，reason 显示在行内
         * 状态图标 tooltip）。
         *
         * @param reason 失败原因（可 null——tooltip 回落「传输失败」）
         */
        void failure(String reason);
    }

    /**
     * 追加入队拒绝原因（W13-T4）：{@link #addRejectListener} 回调的拒绝分类——
     * 超限（{@link #OVER_LIMIT}）与过滤滤除（{@link #FILTERED_OUT}）两态。
     * 既有 addFiles 返回值口径不变（仍只计超限被拒数），本枚举供需要逐文件归因的业务消费。
     */
    public enum RejectReason {
        /** 超出队列上限被拒（{@link AstUpload#setLimit}；0 = 无限制时不产生本类拒绝）。 */
        OVER_LIMIT,
        /** 未通过 acceptFilter 被滤除（{@link AstUpload#setAcceptFilter}；null = 不过滤时不产生本类拒绝）。 */
        FILTERED_OUT
    }

    /**
     * 通知接口（EDT）。{@link #onChanged}：登记（WAITING）、每次状态转移与进度变化各
     * 触发一次（经 {@link AstUpload#addListener} 注册）；列表成员变化仍不触发
     * onChanged——其中<b>移除另经 {@link #onRemoved} 通知</b>（W13-T4 推翻
     * 「移除不是状态变化不通知」裁定，注册口 {@link AstUpload#addRemoveListener}），
     * clearFinished/setFormValue 依旧不通知。
     * <p>{@link #onRemoved} 为 default 空实现：既有 Listener 实现<b>零破坏</b>
     * （未覆写即不接收移除通知；一个实现类可同时承载两路通知）。
     */
    public interface Listener {
        /**
         * 条目状态变化。
         *
         * @param item 变化后的条目（业务只读）
         */
        void onChanged(Item item);

        /**
         * 条目被移除（W13-T4）：行内 × 按钮与程序 {@link AstUpload#remove(Item)}
         * 双路同源回调；静默路径（UPLOADING 不可移除、已移除条目）不通知。
         * default 空实现——经 {@link AstUpload#addListener} 注册且未覆写本方法的
         * 监听器不接收移除通知（零破坏）；需要移除通知请覆写本方法并经
         * {@link AstUpload#addRemoveListener} 注册。
         *
         * @param item 被移除的条目（业务只读——已不在队列）
         */
        default void onRemoved(Item item) {
        }
    }

    /**
     * 单条队列项（组件内状态机，业务只读）：name/size(字节)/status/pct/reason。
     * 条目仅由组件创建（构造器私有）；状态/pct/reason 只在 EDT 上变化。
     */
    public static final class Item {
        /** 条目状态：等待 → 上传中 → 成功/失败；上传中可取消。 */
        public enum Status { WAITING, UPLOADING, SUCCESS, FAILED, CANCELED }

        private final String name;
        private final long size;
        private Status status = Status.WAITING;
        private int pct;
        private String reason;

        private Item(File f) {
            this.name = f.getName();
            this.size = f.length();   // 登记时定格
        }

        /** 程序回显口构造（W13-T4）：名称/大小由调用方定格（无文件本体——addUploadedItem 语义）。 */
        private Item(String name, long size) {
            this.name = name;
            this.size = size;
        }

        /** @return 文件名（登记时定格） */
        public String getName() { return name; }

        /** @return 文件大小（字节，登记时定格） */
        public long getSize() { return size; }

        /** @return 当前状态 */
        public Status getStatus() { return status; }

        /** @return 当前进度（0-100；仅 UPLOADING 态语义有效） */
        public int getPct() { return pct; }

        /** @return 失败原因（仅 FAILED 态非 null；原样回报，可为 null） */
        public String getReason() { return reason; }

        /**
         * 条目概览串（调试用）：名称 + 状态 + 进度，FAILED 附原因。
         *
         * @return "Item[name status pct=N (reason=..)]" 形式字符串
         */
        @Override
        public String toString() {
            return "Item[" + name + " " + status + " pct=" + pct
                    + (reason != null ? " reason=" + reason : "") + "]";
        }
    }

    /**
     * 单行绘制几何（paintComponent 每次重绘时重建）：既是绘制布局的产物，也是
     * 命中判定/tooltip 的唯一数据源——保证「命中即绘制」。selfCheck 经
     * {@link #paintedRows()} 读取（像素/命中探针用）。
     */
    static final class RowGeom {
        final Item item;
        final int index;
        Rectangle row;
        Rectangle name;
        Rectangle size;
        Rectangle status;
        /** × 命中方（仅 hover 且非 UPLOADING 行绘制/登记；未绘制 = null = 不可命中）。 */
        Rectangle close;
        /** 重试链接命中方（仅 FAILED 行）。 */
        Rectangle retry;
        /** UPLOADING 进度细条矩形（像素探针）。 */
        Rectangle strip;
        /** 实际绘制的名称文本（ellipsis 后）。 */
        String paintedName;

        RowGeom(Item item, int index) {
            this.item = item;
            this.index = index;
        }
    }

    // ==================== 状态域 ====================

    /** 队列（只在 EDT 上变异；getItems 返回快照）。 */
    private final List<Item> items = new ArrayList<Item>();
    /** 状态监听器（fire 时拷贝快照，允许监听器内再操作队列）。 */
    private final List<Listener> listeners = new ArrayList<Listener>();
    /** 移除监听器（W13-T4；强引用多播，纪律见 addRemoveListener javadoc）。 */
    private final ListenerList<Listener> removeListeners = new ListenerList<Listener>();
    /** 拒绝监听器（W13-T4；强引用多播，纪律见 addRejectListener javadoc）。 */
    private final ListenerList<java.util.function.BiConsumer<File, RejectReason>> rejectListeners =
            new ListenerList<java.util.function.BiConsumer<File, RejectReason>>();
    /** 传输执行者；null = 暂停（WAITING 条目挂起，置回非 null 时统一 dispatch）。 */
    private UploadHandler handler;
    /** 队列上限；0 = 无限制（默认）。 */
    private int limit;
    /** 文件过滤器（选择/拖入/编程式统一生效；null = 不过滤）。volatile：回调线程可能读。 */
    private volatile FileFilter acceptFilterRef;

    /** 头部「选择文件」按钮（AstButton 复用，spec §3；i18n 键 upload.pick）。 */
    private final AstButton pickBtn = new AstButton(AstMessages.get("upload.pick"));
    /** 头部「清除已完成」按钮（有终态条目时可用；i18n 键 upload.clear-completed）。 */
    private final AstButton clearBtn = new AstButton(AstMessages.get("upload.clear-completed"));

    /** 最近一次绘制的行几何（EDT 上重绘重建；命中/tooltip/探针唯一数据源）。 */
    private final List<RowGeom> paintedRows = new ArrayList<RowGeom>();
    /** hover 行下标（-1 = 无）。 */
    private int hoverRow = -1;
    /** hover 是否悬于 × 命中方上（墨从 placeholder 派生 → regular 派生）。 */
    private boolean hoverClose;
    /** 最近鼠标位置（× 墨级判定：仅指针确在 × 命中方上时提亮）。 */
    private final Point lastMouse = new Point(-1, -1);
    /** 拖入悬停（dragOver 高亮开关，动画经 ANIM_DRAG 通道过渡）。 */
    private boolean dragHover;
    /** 待补文件名（setFormValue 写入；null = 未启用——表单值以 items 队列为准）。
     *  仅 {@link #getFormValue()} 回显用，不产生队列条目（见 setFormValue 边界）。 */
    private List<String> pendingNames;

    /** 创建空上传面板（无 handler——登记条目挂起 WAITING，setUploadHandler 后恢复）。 */
    public AstUpload() {
        clearBtn.setTextStyle(true);   // 次级动作：文字按钮
        // 拖入高亮：150ms 快档（hover/微反馈语义，easeInOut）
        anim.register(ANIM_DRAG, theme().getAnimFast(), Easing::easeInOut);
        add(pickBtn);
        add(clearBtn);
        installPickAction();
        installMouse();
        installTransferHandler();
        ToolTipManager.sharedInstance().registerComponent(this);   // 动态 tooltip（getToolTipText(MouseEvent)）
        syncHeader();
    }

    // ==================== 公开 API ====================

    /**
     * 设置传输执行者。传 null 清除（允许置空暂停：后续登记挂起 WAITING）；
     * 置回非 null 时，全部 WAITING 条目立即 dispatch（暂停恢复语义）。
     *
     * @param h 传输执行者（null 清除）
     */
    public void setUploadHandler(UploadHandler h) {
        this.handler = h;
        if (h != null) {
            // 恢复：逐条 dispatch 挂起的 WAITING。快照迭代——handler 即答式回调会在
            // EDT 上同步触发监听器，监听器若 remove/addFiles 变异队列，按下标扫活列表
            // 会跳项（审查 Minor ②）；dispatch 内部守卫对已不在队列的快照项失效静默。
            for (Item it : new java.util.ArrayList<>(items)) {
                dispatch(it);
            }
        }
        repaint();
    }

    /**
     * 追加文件入队并逐条触发传输。
     * <p>守卫口径：入参<b>全部</b>为 null/不存在/非普通文件（目录）→
     * {@code IllegalArgumentException}（消息附非法数量）；<b>部分</b>非法 → 非法项跳过、
     * 合法子集追加（不抛）。acceptFilter 对本入口同样生效（选择/拖入/编程式统一过滤），
     * 被滤除的忽略。超出 {@link #getLimit()} 的合法文件被拒。两类拒绝逐文件归因回调
     * {@link #addRejectListener}（W13-T4；对话框/拖入路径统一经本方法，三路同源）。
     *
     * @param files 待追加文件（变参；可含 null/不存在项——见守卫口径）
     * @return 本次因超出限额被拒的数量（0 = 全部入队）
     * @throws IllegalArgumentException files 为 null/空，或全部非法
     */
    public int addFiles(File... files) {
        if (files == null || files.length == 0) {
            throw new IllegalArgumentException(
                    "addFiles: files must not be null/empty, got "
                            + (files == null ? "null" : "0 files"));
        }
        // 守卫口径：null/不存在/非普通文件（目录——V1 仅文件级）均非法
        int bad = 0;
        List<File> valid = new ArrayList<File>();
        for (File f : files) {
            if (f == null || !f.isFile()) {
                bad++;
            } else {
                valid.add(f);
            }
        }
        if (bad == files.length) {
            throw new IllegalArgumentException(
                    "addFiles: all " + bad + " files invalid (null or not an existing normal file)");
        }
        int rejected = 0;
        for (File f : valid) {
            FileFilter ff = acceptFilterRef;
            if (ff != null && !ff.accept(f)) {
                fireRejected(f, RejectReason.FILTERED_OUT);   // W13-T4：滤除归因（返回值口径不变）
                continue;   // 被滤除的忽略（不算拒绝数）
            }
            if (limit > 0 && items.size() >= limit) {
                rejected++;   // 超限被拒（spec §7-3：返回被拒数）
                fireRejected(f, RejectReason.OVER_LIMIT);   // W13-T4：超限归因
                continue;
            }
            Item it = new Item(f);
            items.add(it);
            pendingNames = null;   // 真实条目取代待补文件名（表单值回到真实队列口径）
            fireChanged(it);   // 登记即通知（WAITING）
            dispatch(it);      // 即加即触发（handler 为 null 时挂起 WAITING）
        }
        syncHeader();
        repaint();
        revalidate();
        return rejected;
    }

    /**
     * 合成已上传条目（程序回显口，W13-T4）：以给定名称/大小直接登记一条
     * {@link Item.Status#SUCCESS} 终态条目——供业务回显「服务端已有/已上传完成」的文件
     * （表单回显、记录恢复等场景）。条目与真实入队条目同队列共存：
     * {@link #getItems()}/{@link #getFormValue()}/{@link #getFileCount()} 同口径计入，
     * 终态可经 {@link #clearFinished()}/{@link #remove(Item)} 清除。
     *
     * <p><b>绕过 dispatch（W13-T4 裁定钉）</b>：合成条目登记即终态——<b>不触发</b>
     * {@code handler.upload}（无传输语义，回调计数不变）、<b>不触发</b>
     * {@link Listener#onChanged}（列表成员变化且无状态转移可通知——与移除同口径，
     * 通知只走 onChanged 的状态变化面）。既有「不伪造条目」裁定（
     * {@link #setFormValue(String)} 边界裁定）自此<b>收窄：程序回显口除外</b>——
     * 本入口 size 由调用方定格、直接落 SUCCESS 且绕过 dispatch，「size 无从定格、
     * 假名触发传输」的状态机破坏面不存在，属裁定允许的合成例外。
     *
     * @param name 文件名（登记时定格；null/空串拒绝）
     * @param size 文件大小（字节，登记时定格；负值拒绝）
     * @throws IllegalArgumentException name 为 null/空串，或 size 为负
     */
    public void addUploadedItem(String name, long size) {
        if (name == null || name.isEmpty()) {
            throw new IllegalArgumentException("addUploadedItem: name must not be null/empty");
        }
        if (size < 0) {
            throw new IllegalArgumentException("addUploadedItem: size must be >= 0, got " + size);
        }
        Item it = new Item(name, size);
        it.status = Item.Status.SUCCESS;   // 登记即终态（回显语义：无传输可推进）
        it.pct = 100;
        items.add(it);
        pendingNames = null;   // 真实条目取代待补文件名（与 addFiles 同口径）
        // 绕过 dispatch（W13-T4 裁定钉）：不调 handler.upload、不 fireChanged——
        // onChanged 计数不变；setUploadHandler 恢复扫描仅 dispatch WAITING，本条目不受影响
        syncHeader();
        repaint();
        revalidate();
    }

    /**
     * 设置队列上限；超限追加被拒（拒绝数由 {@link #addFiles} 返回），既有条目不回收。
     *
     * @param max 上限；0 = 无限制
     * @throws IllegalArgumentException max 为负
     */
    public void setLimit(int max) {
        if (max < 0) {
            throw new IllegalArgumentException("setLimit: limit must be >= 0, got " + max);
        }
        this.limit = max;
    }

    /** @return 队列上限（0 = 无限制，默认） */
    public int getLimit() {
        return limit;
    }

    /**
     * 设置文件过滤器：对选择/拖入/编程式追加统一生效，被滤除的忽略。
     * 传 null 清除（不过滤）。
     *
     * @param f 过滤器（null 清除）
     */
    public void setAcceptFilter(FileFilter f) {
        this.acceptFilterRef = f;
    }

    /**
     * 注册追加拒绝监听器（W13-T4）：文件被拒绝入队时回调 {@code accept(被拒文件, 原因)}
     * ——覆盖全部拒绝路径（编程式 addFiles /「选择文件」对话框 enqueuePicked / 拖入
     * importData 三路同源，统一经 {@link #addFiles} 拒绝判定点）：超限归因
     * {@link RejectReason#OVER_LIMIT}、acceptFilter 滤除归因
     * {@link RejectReason#FILTERED_OUT}。既有口径不变：addFiles 返回值仍只计超限被拒数
     * （滤除不计）、被拒文件不入队。守卫拒绝（null/不存在/目录的部分非法跳过路径）
     * 不在本回调范围（非法入参无归因价值；全部非法直接 IAE）。
     * <p>监听器经 {@link ListenerList} 强引用持有（开发规范 §8.1；null 忽略、identity 去重幂等），
     * 匿名 lambda 可以直接传入
     * （AstSwitch/AstCheckbox 的 B6 注册口同口径）。
     *
     * @param l 监听器（null 忽略）
     */
    public void addRejectListener(java.util.function.BiConsumer<File, RejectReason> l) {
        rejectListeners.add(l);
    }

    /** 注销追加拒绝监听器（未注册时无操作）。 */
    public void removeRejectListener(java.util.function.BiConsumer<File, RejectReason> l) {
        rejectListeners.remove(l);
    }

    /**
     * 取消上传：仅 UPLOADING 态有效（转 CANCELED 终态）；其余状态（含 null/已移除）
     * 静默忽略。取消不中断业务侧传输——迟到的 handler 回报被终态封印忽略。
     *
     * @param it 目标条目
     */
    public void cancel(Item it) {
        if (it == null || !items.contains(it) || it.status != Item.Status.UPLOADING) {
            return;   // 非法状态转换静默忽略（spec §2）
        }
        it.status = Item.Status.CANCELED;
        fireChanged(it);
        syncHeader();
        repaint();
    }

    /**
     * 重试：仅 FAILED 态有效（转 WAITING 并立即再 dispatch）；其余状态静默忽略。
     *
     * @param it 目标条目
     */
    public void retry(Item it) {
        if (it == null || !items.contains(it) || it.status != Item.Status.FAILED) {
            return;   // retry 仅 FAILED（spec §2）
        }
        it.status = Item.Status.WAITING;
        it.reason = null;
        it.pct = 0;   // 清残留进度：重试行不得回显上一轮百分比（审查 Minor ①）
        fireChanged(it);
        dispatch(it);   // 再 dispatch（handler 为 null 时挂回 WAITING）
        syncHeader();
        repaint();
    }

    /**
     * 移除条目：仅非 UPLOADING 态可移除（上传中不可移除——spec §5）；UPLOADING
     * 或已移除条目静默忽略（静默路径不通知）。移除不是状态变化，不触发
     * {@code onChanged}；但经 {@link Listener#onRemoved} 通知
     * {@link #addRemoveListener} 注册口（W13-T4 推翻「移除不通知」裁定——行内 ×
     * 按钮与程序 remove 双路同源，均经本方法回调；clearFinished/setFormValue 不在此列）。
     *
     * @param it 目标条目
     */
    public void remove(Item it) {
        if (it == null || !items.contains(it) || it.status == Item.Status.UPLOADING) {
            return;   // 上传中不可移除（spec §5），非法静默
        }
        items.remove(it);
        fireRemoved(it);
        syncHeader();
        repaint();
        revalidate();
    }

    /** 清除全部终态条目（SUCCESS/FAILED/CANCELED）；进行中/等待条目保留。 */
    public void clearFinished() {
        boolean changed = false;
        for (int i = items.size() - 1; i >= 0; i--) {
            Item it = items.get(i);
            if (it.status == Item.Status.SUCCESS || it.status == Item.Status.FAILED
                    || it.status == Item.Status.CANCELED) {
                items.remove(i);
                changed = true;
            }
        }
        if (changed) {
            syncHeader();
            repaint();
            revalidate();
        }
    }

    /**
     * 添加状态监听器（EDT 通知；同一监听器重复添加会重复通知，业务自行去重）。
     *
     * @param l 监听器（null 忽略）
     */
    public void addListener(Listener l) {
        if (l != null) {
            listeners.add(l);
        }
    }

    /** 移除状态监听器。 */
    public void removeListener(Listener l) {
        listeners.remove(l);
    }

    /**
     * 注册移除监听器（W13-T4）：条目被移除时回调 {@link Listener#onRemoved}——行内
     * × 按钮与程序 {@link #remove(Item)} 双路同源；静默路径（UPLOADING 不可移除、
     * 已移除条目）不通知。监听器经 {@link ListenerList} 强引用持有（开发规范 §8.1，null 忽略、
     * identity 去重幂等），匿名 lambda 可以直接传入
     * （AstSwitch/AstCheckbox 的 B6 注册口同口径）。同一监听器也可经
     * {@link #addListener} 注册——两注册口独立，onChanged/onRemoved 各走各的广播面。
     *
     * @param l 监听器（其 {@link Listener#onRemoved} 被回调；null 忽略）
     */
    public void addRemoveListener(Listener l) {
        removeListeners.add(l);
    }

    /** 注销移除监听器（未注册时无操作）。 */
    public void removeRemoveListener(Listener l) {
        removeListeners.remove(l);
    }

    /**
     * @return 队列条目不可变快照（下游修改抛 UnsupportedOperationException）
     */
    public List<Item> getItems() {
        return Collections.unmodifiableList(new ArrayList<Item>(items));
    }

    // ==================== 队列摘要（表单摘要行/提交方消费口径） ====================

    /**
     * 队列条目数：WAITING/UPLOADING/SUCCESS/FAILED/CANCELED 全部计入（非终态+终态之和）。
     * 表单级反馈（如 AstDynamicForm UPLOAD 字段的「N 个文件」摘要行）与提交方对账用；
     * {@link #setFormValue(String)} 写入的<b>待补文件名不计入</b>（仅表单值回显口径，
     * 逐名列表见 {@link #getFileNames()}）。
     *
     * @return 队列条目数（EDT 上调用，与公开 API 线程口径一致）
     */
    public int getFileCount() {
        return items.size();
    }

    /**
     * 失败条目数：状态恰为 {@link Item.Status#FAILED} 的条目数（摘要行「M 个失败」/
     * 提交方失败对账口径）。
     *
     * @return FAILED 条目数（EDT 上调用）
     */
    public int getFailedCount() {
        int n = 0;
        for (Item it : items) {
            if (it.status == Item.Status.FAILED) {
                n++;
            }
        }
        return n;
    }

    /**
     * 文件名列表（按入队序）：与 {@link #getFormValue()} <b>同源口径</b>但以列表承载。
     * {@code getFormValue()} 的分号连接串在<b>文件名本身含分号</b>时无法无损切分
     * （"a;b.pdf;c.csv" 既可能是两个含分号名、也可能是三个名）——需要逐名的消费方
     * （表单摘要行/提交方）应改用本方法，分号串切分损失文件名的边界就此闭合。
     * 待补文件名（{@link #setFormValue(String)} 写入且此后无真实入队）按记录序返回
     * （与 getFormValue 回显同源；写入侧 split 的有损为既定边界，见该方法 javadoc）。
     *
     * @return 不可变名字列表（下游修改抛 UnsupportedOperationException；EDT 上调用）
     */
    public List<String> getFileNames() {
        if (pendingNames != null) {
            return Collections.unmodifiableList(new ArrayList<String>(pendingNames));
        }
        List<String> names = new ArrayList<String>(items.size());
        for (Item it : items) {
            names.add(it.getName());
        }
        return Collections.unmodifiableList(names);
    }

    // ==================== 表单取值契约（FormValueProvider 清偿） ====================

    /**
     * 表单值：已入队文件名按入队序分号连接（"a.pdf;b.csv"）；空队列为空串。
     * 若 {@link #setFormValue(String)} 写入过待补文件名（且此后无真实文件入队），
     * 返回待补名分号串（回显口径）。
     * <p><b>边界申报</b>：分号即分隔符，<b>文件名本身含分号</b>时本串无法无损切分
     * （切分消费方会得到膨胀的段集）——需要逐名列表的消费方改用
     * {@link #getFileNames()}（同源口径，列表无损承载）。
     *
     * @return 文件名分号连接串（EDT 上调用，与公开 API 线程口径一致）
     */
    @Override
    public String getFormValue() {
        if (pendingNames != null) {
            return String.join(";", pendingNames);
        }
        StringBuilder sb = new StringBuilder();
        for (Item it : items) {
            if (sb.length() > 0) sb.append(';');
            sb.append(it.getName());
        }
        return sb.toString();
    }

    /**
     * 表单值写回（值级复位，EDT 上调用）：清空队列后把分号串拆分为文件名，
     * 记录为<b>待补文件名</b>——仅用于表单值回显（{@link #getFormValue()} 读回、
     * 表单必填校验），<b>不重建队列条目</b>。
     * <p><b>边界裁定（W13-T4 收窄）</b>：{@link #addFiles(File...)} 要求文件真实存在
     * （全非法抛 IAE），表单回填的文件名在本地往往无对应文件，绕过守卫伪造条目会破坏
     * 状态机（size 无从定格、dispatch 会用假名触发传输）。故本方法语义定为：清空队列 +
     * 记录名字供回显；真实文件仍须经 addFiles 入队（入队后待补名被真实条目取代）。
     * <b>程序回显口除外</b>：业务确需登记「服务端已有」条目时走
     * {@link #addUploadedItem(String, long)}——size 由调用方定格、直接落 SUCCESS 且绕过
     * dispatch（不会用假名触发传输），状态机破坏面不存在，属裁定允许的合成例外。
     * 进行中（UPLOADING）条目同样被移除——不中断业务侧传输，迟到回报按已移除条目忽略。
     * null / 空段（";;"）按无名字处理（值为空串）；不触发 {@link Listener}
     * （本方法不产生条目也无移除回调——clearFinished 同口径；remove 的移除回调见
     * addRemoveListener）。
     *
     * @param value 文件名分号连接串（null = 清空为空值）
     */
    @Override
    public void setFormValue(String value) {
        items.clear();
        pendingNames = new ArrayList<String>();
        if (value != null) {
            for (String seg : value.split(";")) {
                if (!seg.isEmpty()) pendingNames.add(seg);
            }
        }
        syncHeader();
        repaint();
        revalidate();
    }

    /**
     * 级联禁用（W13-T4）：整体禁用时头部「选择文件」/「清除已完成」按钮一并禁用、
     * 拖入导入拒绝且拖入高亮不点亮；启用时头部按钮按队列状态复位（清除按钮仍须有
     * 终态条目——语义复位，非无条件复活）。{@link #syncHeader} 写回 clearBtn 可用性
     * 以组件级 enabled 为门——禁用下队列变化不会把 clearBtn 复活（级联压过头部同步写回）。
     *
     * @param enabled true 启用（恢复级联可用性）
     */
    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        pickBtn.setEnabled(enabled);
        clearBtn.setEnabled(enabled && hasTerminal());
    }

    // ==================== 内部：状态机 ====================

    /**
     * dispatch：WAITING 条目在有 handler 时立即转 UPLOADING 并触发
     * {@code handler.upload}（登记即触发，并发度 handler 自理——spec §1）。
     */
    private void dispatch(Item it) {
        if (handler == null || it.status != Item.Status.WAITING || !items.contains(it)) {
            return;   // 无 handler = 暂停；非 WAITING / 已移除不动
        }
        it.status = Item.Status.UPLOADING;
        fireChanged(it);
        handler.upload(it, callbackFor(it));
    }

    /**
     * 条目回报通道：非 EDT 回调一律 invokeLater 收敛到 EDT 后再动状态机
     * （spec §5 线程纪律）；回调本就来自 EDT 时直行（等价收敛，且保证 handler
     * 即答式同步回调语义确定）。
     */
    private Callback callbackFor(final Item it) {
        return new Callback() {
            /**
             * 进度回报入口：非 EDT 来源先收敛，再转 {@code applyProgress}（钳制与终态封印在那里统一处理）。
             *
             * @param pct 业务侧回报的进度百分比（原样透传，0-100 语义）
             */
            @Override
            public void progress(int pct) {
                converge(new Runnable() { public void run() { applyProgress(it, pct); } });
            }

            /**
             * 成功回报入口：非 EDT 来源先收敛，再转 {@code applySuccess}。
             */
            @Override
            public void success() {
                converge(new Runnable() { public void run() { applySuccess(it); } });
            }

            /**
             * 失败回报入口：非 EDT 来源先收敛，再转 {@code applyFailure}。
             *
             * @param reason 失败原因（可 null，原样透传）
             */
            @Override
            public void failure(final String reason) {
                converge(new Runnable() { public void run() { applyFailure(it, reason); } });
            }
        };
    }

    /** EDT 收敛：EDT 直行，其余线程 invokeLater。 */
    private static void converge(Runnable r) {
        if (SwingUtilities.isEventDispatchThread()) {
            r.run();
        } else {
            SwingUtilities.invokeLater(r);
        }
    }

    /** 进度回报（EDT）：仅队列中 UPLOADING 条目生效（终态封印）；pct 钳制 0-100。 */
    private void applyProgress(Item it, int pct) {
        if (!items.contains(it) || it.status != Item.Status.UPLOADING) {
            return;   // 已移除 / 终态封印：迟到回调忽略
        }
        int v = Math.max(0, Math.min(100, pct));
        if (v == it.pct) {
            return;   // 无变化不通知（监听器/repaint 去抖）
        }
        it.pct = v;
        fireChanged(it);
        repaint();
    }

    /** 成功回报（EDT）：仅队列中 UPLOADING 条目生效；pct 定格 100。 */
    private void applySuccess(Item it) {
        if (!items.contains(it) || it.status != Item.Status.UPLOADING) {
            return;
        }
        it.pct = 100;
        it.status = Item.Status.SUCCESS;
        fireChanged(it);
        syncHeader();
        repaint();
    }

    /** 失败回报（EDT）：仅队列中 UPLOADING 条目生效；reason 行内 tooltip 展示。 */
    private void applyFailure(Item it, String reason) {
        if (!items.contains(it) || it.status != Item.Status.UPLOADING) {
            return;
        }
        it.reason = reason;
        it.status = Item.Status.FAILED;
        fireChanged(it);
        syncHeader();
        repaint();
    }

    /** 通知监听器（快照迭代——监听器内允许再操作队列）。 */
    private void fireChanged(Item it) {
        for (Listener l : listeners.toArray(new Listener[listeners.size()])) {
            l.onChanged(it);
        }
    }

    /**
     * 移除通知（W13-T4，EDT）：快照广播 {@code onRemoved}；单监听器异常隔离
     * （fireFieldChange/ThemeManager 先例——异常留痕不窜出移除调用链）。
     */
    private void fireRemoved(Item it) {
        for (Listener l : removeListeners.snapshot()) {
            try {
                l.onRemoved(it);
            } catch (RuntimeException e) {
                // 单监听器异常不影响其余监听器、不窜出 remove()（B7 留痕附类名）
                LOG.warn("remove listener "
                        + l.getClass().getName() + " threw: " + e);
            }
        }
    }

    /**
     * 拒绝归因通知（W13-T4，EDT）：快照广播 {@code accept(file, reason)}；
     * 单监听器异常隔离同 {@link #fireRemoved}。
     */
    private void fireRejected(File f, RejectReason reason) {
        for (java.util.function.BiConsumer<File, RejectReason> l : rejectListeners.snapshot()) {
            try {
                l.accept(f, reason);
            } catch (RuntimeException e) {
                // 单监听器异常不影响其余监听器、不窜出 addFiles()（B7 留痕附类名）
                LOG.warn("reject listener "
                        + l.getClass().getName() + " threw: " + e);
            }
        }
    }

    /** @return 是否存在终态条目（清除已完成按钮的可用条件）。 */
    boolean hasTerminal() {
        for (Item it : items) {
            if (it.status == Item.Status.SUCCESS || it.status == Item.Status.FAILED
                    || it.status == Item.Status.CANCELED) {
                return true;
            }
        }
        return false;
    }

    /**
     * 头部状态同步：清除已完成按钮可用性（以组件级 enabled 为门——W13-T4 setEnabled
     * 级联压过本写回：禁用下队列变化不得复活 clearBtn）+ 最小语义 AccessibleName
     * （B4 口径，ac 缺省即跳过）。
     */
    private void syncHeader() {
        clearBtn.setEnabled(isEnabled() && hasTerminal());
        javax.accessibility.AccessibleContext ac = getAccessibleContext();
        if (ac != null) {
            ac.setAccessibleName(AstMessages.getFmt("upload.accessible.name", items.size()));
        }
    }

    /** @return 聚合进度文案「已成功/总数 已完成」（spec §3；空队列不绘制）。 */
    String aggregateText() {
        int done = 0;
        for (Item it : items) {
            if (it.status == Item.Status.SUCCESS) {
                done++;
            }
        }
        return AstMessages.getFmt("upload.completed", done, items.size());
    }

    // ==================== 内部：入口交互 ====================

    /**
     * 「选择文件」→ JFileChooser（多选、FILES_ONLY、acceptFilter 应用）。
     * approve 后的入库链经 {@link #enqueuePicked}（空选集守卫 + 统一走 addFiles）。
     */
    private void installPickAction() {
        pickBtn.addActionListener(new java.awt.event.ActionListener() {
            /**
             * 「选择文件」点击：弹出 JFileChooser（多选、仅文件、应用 acceptFilter），approve 后经 {@code enqueuePicked} 入库。
             *
             * @param e 动作事件（未使用）
             */
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                JFileChooser chooser = new JFileChooser();
                chooser.setMultiSelectionEnabled(true);
                chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
                final FileFilter ff = acceptFilterRef;
                if (ff != null) {
                    chooser.setFileFilter(new javax.swing.filechooser.FileFilter() {
                        /**
                         * chooser 过滤器包装：目录恒放行（保证可浏览），文件按业务 {@code acceptFilterRef} 判定。
                         *
                         * @param f 待判定文件
                         * @return 目录或通过业务过滤器的文件返回 true
                         */
                        @Override
                        public boolean accept(File f) {
                            return f.isDirectory() || ff.accept(f);
                        }

                        /**
                         * 过滤器下拉描述文案（i18n 键 upload.filter.description）。
                         *
                         * @return 描述文案
                         */
                        @Override
                        public String getDescription() {
                            return AstMessages.get("upload.filter.description");
                        }
                    });
                }
                if (chooser.showOpenDialog(AstUpload.this) == JFileChooser.APPROVE_OPTION) {
                    enqueuePicked(chooser.getSelectedFiles());   // 守卫/过滤/限额统一走 addFiles
                }
            }
        });
        clearBtn.addActionListener(new java.awt.event.ActionListener() {
            /**
             * 「清除已完成」点击：移除全部终态条目（委托 clearFinished）。
             *
             * @param e 动作事件（未使用）
             */
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                clearFinished();
            }
        });
    }

    /**
     * 「文件已选择」处理入口（选择按钮 approve 后的入库链；自检直调本方法断言
     * 入队/状态机/handler 推进——文件选择器不可无头合成）。空选集/空数组<b>静默
     * 无操作</b>：JFileChooser approve 的极端路径（如文件名框键入不存在的文件名）
     * 下 {@code getSelectedFiles()} 可能为空，此前直接透传 {@link #addFiles} 会在
     * ActionListener 内抛 IAE 且被 EDT 事件派发吞掉（控制台独报错、用户视角
     * 「点了没反应」）；非空集走 addFiles 统一守卫/过滤/限额口径。
     *
     * @param chosen chooser 选中的文件（可 null/空——静默无操作）
     * @return 本次因超出限额被拒的数量（无文件入库时 0）
     */
    int enqueuePicked(File[] chosen) {
        if (chosen == null || chosen.length == 0) {
            return 0;   // 空选集：无文件可入库，不抛（守卫在 addFiles 之上一道）
        }
        return addFiles(chosen);
    }

    /** 行内命中：重试链接 → retry；× → remove（命中矩形 = 绘制登记矩形）。 */
    private void installMouse() {
        addMouseListener(new MouseAdapter() {
            /**
             * 按下：记录指针位置并按绘制登记的命中矩形分发点击（重试链接 / ×）。
             *
             * @param e 鼠标事件
             */
            @Override
            public void mousePressed(MouseEvent e) {
                lastMouse.setLocation(e.getX(), e.getY());
                handleClick(e.getPoint());
            }

            /**
             * 移出：清空指针位置并撤销 hover 态。
             *
             * @param e 鼠标事件（未使用）
             */
            @Override
            public void mouseExited(MouseEvent e) {
                lastMouse.setLocation(-1, -1);
                updateHover(null);
            }
        });
        addMouseMotionListener(new MouseMotionAdapter() {
            /**
             * 移动：记录指针位置并更新 hover 行与 × 悬停墨级。
             *
             * @param e 鼠标事件
             */
            @Override
            public void mouseMoved(MouseEvent e) {
                lastMouse.setLocation(e.getX(), e.getY());
                updateHover(e.getPoint());
            }
        });
    }

    /** hover 状态维护：hover 行变化 / × 悬停变化时重绘（× 显隐与墨级随动）。 */
    private void updateHover(Point p) {
        RowGeom g = (p == null) ? null : rowGeomAt(p.x, p.y);
        int row = (g == null) ? -1 : g.index;
        boolean onX = (g != null && g.close != null && g.close.contains(p));
        if (row != hoverRow || onX != hoverClose) {
            hoverRow = row;
            hoverClose = onX;
            repaint();
        }
    }

    /** 行内点击：重试链接 / × 移除（其余区域无动作）。 */
    private void handleClick(Point p) {
        RowGeom g = rowGeomAt(p.x, p.y);
        if (g == null) {
            return;
        }
        if (g.retry != null && g.retry.contains(p)) {
            retry(g.item);
        } else if (g.close != null && g.close.contains(p)) {
            remove(g.item);
        }
    }

    /** @return 命中行几何（paintedRows 为唯一数据源——命中即绘制）。 */
    RowGeom rowGeomAt(int x, int y) {
        for (RowGeom g : paintedRows) {
            if (g.row.contains(x, y)) {
                return g;
            }
        }
        return null;
    }

    /**
     * @return 命中目标矩形（重试链接 / ×）；返回<b>绘制时登记的同一实例</b>——
     *         「命中矩形 == 绘制矩形」硬规则的结构性保证。未绘制即不可命中（返回 null）。
     */
    Rectangle hitTargetAt(int x, int y) {
        for (RowGeom g : paintedRows) {
            if (g.retry != null && g.retry.contains(x, y)) {
                return g.retry;
            }
            if (g.close != null && g.close.contains(x, y)) {
                return g.close;
            }
        }
        return null;
    }

    /** @return 最近一次绘制的行几何（selfCheck 探针用；未绘制过为空表）。 */
    List<RowGeom> paintedRows() {
        return paintedRows;
    }

    /**
     * 动态 tooltip：名称区返回全名（ellipsis 截断的完整信息）；FAILED 行状态区返回失败原因文案；其余区域返回 null。
     *
     * @param event 悬停事件（以坐标判定命中区）
     * @return 对应 tooltip 文案；无命中或不适用时 null
     */
    @Override
    public String getToolTipText(MouseEvent event) {
        RowGeom g = rowGeomAt(event.getX(), event.getY());
        if (g == null) {
            return null;
        }
        if (g.name != null && g.name.contains(event.getX(), event.getY())) {
            return g.item.getName();   // 名称区：全名 tooltip（ellipsis 对应的完整信息）
        }
        if (g.status != null && g.status.contains(event.getX(), event.getY())
                && g.item.getStatus() == Item.Status.FAILED) {
            String reason = g.item.getReason();
            return AstMessages.getFmt("upload.failed",
                    reason != null ? reason : AstMessages.get("upload.failed.default"));
        }
        return null;
    }

    // ==================== 内部：拖入 ====================

    /** 拖入悬停高亮开关（dragEnter/exit 驱动；drop 撤除）；组件禁用时不点亮（W13-T4 级联，importData 同口径拒绝）。 */
    void setDragHover(boolean on) {
        if (on && !isEnabled()) {
            return;   // 禁用：拖入高亮不点亮
        }
        if (dragHover == on) {
            return;
        }
        dragHover = on;
        anim.goTo(ANIM_DRAG, on ? 1f : 0f);
        repaint();
    }

    /** TransferHandler（javaFileListFlavor）+ DropTarget 附加监听（拖入高亮驱动）。 */
    private void installTransferHandler() {
        setTransferHandler(new TransferHandler() {
            /**
             * 拖入可导入判定：仅接受 javaFileListFlavor，其余 flavor 拒绝。
             *
             * @param ts 传输描述
             * @return 数据含文件列表 flavor 时 true
             */
            @Override
            public boolean canImport(TransferSupport ts) {
                for (DataFlavor f : ts.getDataFlavors()) {
                    if (DataFlavor.javaFileListFlavor.equals(f)) {
                        return true;
                    }
                }
                return false;
            }

            /**
             * 拖放导入：取文件列表后撤除拖入高亮，统一走 {@code addFiles}（守卫/过滤/限额同口径，拒绝归因回调同源）；flavor 不符、组件禁用（W13-T4 级联）或取数失败返回 false 而不抛。
             *
             * @param ts 传输描述
             * @return 导入成功 true；否则 false
             */
            @Override
            public boolean importData(TransferSupport ts) {
                if (!canImport(ts)) {
                    return false;
                }
                if (!isEnabled()) {
                    return false;   // W13-T4：级联禁用拒绝拖入（高亮开关同口径不点亮）
                }
                try {
                    @SuppressWarnings("unchecked")
                    List<File> files = (List<File>)
                            ts.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
                    setDragHover(false);   // drop 落定，高亮撤除
                    addFiles(files.toArray(new File[files.size()]));   // 守卫/过滤/限额同口径
                    return true;
                } catch (Exception e) {
                    return false;   // 取数失败 / 全非法（addFiles IAE）
                }
            }
        });
        // 拖入高亮驱动：向 Swing 内建 DropTarget 追加监听（SwingDropTarget 多播，
        // 不与 TransferHandler 内建监听冲突）；dragExit/drop 均撤除高亮。
        DropTarget dt = getDropTarget();
        if (dt != null) {
            try {
                dt.addDropTargetListener(new DropTargetAdapter() {
                    /**
                     * 拖入进入：开启高亮（150ms 动画过渡）。
                     *
                     * @param e 拖拽事件（未使用）
                     */
                    @Override
                    public void dragEnter(DropTargetDragEvent e) {
                        setDragHover(true);
                    }

                    /**
                     * 拖离：撤除高亮。
                     *
                     * @param e 拖拽事件（未使用）
                     */
                    @Override
                    public void dragExit(DropTargetEvent e) {
                        setDragHover(false);
                    }

                    /**
                     * 落放：撤除高亮（实际导入由 TransferHandler 的 importData 承担）。
                     *
                     * @param e 落放事件（未使用）
                     */
                    @Override
                    public void drop(DropTargetDropEvent e) {
                        setDragHover(false);
                    }
                });
            } catch (TooManyListenersException impossible) {
                // SwingDropTarget 支持多监听器（内部 List 多播），不会触发
            }
        }
    }

    // ==================== 布局与绘制 ====================

    private int padX() {
        return theme().getSpaceElement();   // 面板左右内边距
    }

    private int padV() {
        return theme().getSpaceMd();   // 上下内边距（间距 S2：8→16；首选高/布局公式经 padV() 同步）
    }

    private int gapHeaderRows() {
        return theme().getSpaceSm();   // 头部带与队列的组内间距
    }

    private int rowH() {
        return theme().getControlHeight(SizeTier.DEFAULT);   // 行高 = 控件默认档（32）
    }

    /**
     * 首选尺寸：宽固定 {@code PREF_W}；高 = 上下内边距 + 头部行 + 间距 + 队列行数×行高（空队列取空态提示区高）。
     *
     * @return 首选尺寸
     */
    @Override
    public Dimension getPreferredSize() {
        int rows = items.size();
        int h = padV() + rowH() + gapHeaderRows()
                + (rows == 0 ? EMPTY_AREA_H : rows * rowH()) + padV();
        return new Dimension(PREF_W, h);
    }

    /**
     * 头部按钮定位：「选择文件」靠左、「清除已完成」靠右，按各自首选尺寸置于头部行高内。
     */
    @Override
    public void doLayout() {
        int headerH = rowH();
        Dimension pf = pickBtn.getPreferredSize();
        pickBtn.setBounds(padX(), padV(), pf.width, headerH);
        Dimension cf = clearBtn.getPreferredSize();
        clearBtn.setBounds(Math.max(padX(), getWidth() - padX() - cf.width), padV(), cf.width, headerH);
    }

    // T2-GREEN：paintComponent 渲染 + 几何登记（命中/tooltip 唯一数据源）

    /**
     * 面板自绘与几何登记：fillBlank 圆角底 + 边框（拖入态 primary 描边/渗色过渡）、头部聚合进度、逐行名称/大小/状态区/重试链接/× 绘制（命中矩形登记进 paintedRows，命中即绘制）；空队列绘制居中提示行。
     *
     * @param g 画布
     */
    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        try {
            int w = getWidth(), h = getHeight();
            Theme t = theme();
            Color bg = bgRef();
            // 面板底：fillBlank 圆角底 + borderBase 圆角描边（AstAlarmPanel 同款容器面）
            g2.setColor(bg);
            g2.fillRoundRect(0, 0, w, h, radius(), radius());
            // 拖入高亮：浅 primary 渗色底 + primary 派生描边 1px→2px（Animator 150ms 过渡）
            float dragP = anim.getProgress(ANIM_DRAG);
            if (dragP > 0f) {
                g2.setColor(ElementTheme.lerp(bg, t.getPrimary(), DRAG_TINT * dragP));
                g2.fillRoundRect(0, 0, w, h, radius(), radius());
                g2.setColor(borderInk());
                g2.setStroke(new BasicStroke(1f + dragP));
            } else {
                g2.setColor(t.getControlBorder());
                g2.setStroke(new BasicStroke(1f));
            }
            g2.drawRoundRect(0, 0, w - 1, h - 1, radius(), radius());

            int headerH = rowH();
            int top = padV();
            // 头部右侧：聚合进度「n/m 已完成」（空队列不绘制；caption 派生墨 AA）
            if (!items.isEmpty()) {
                g2.setFont(t.getFontCaption());
                FontMetrics fmCap = g2.getFontMetrics();
                String agg = aggregateText();
                int aggX = clearBtn.getX() - theme().getSpaceInline() - fmCap.stringWidth(agg);
                if (aggX > pickBtn.getX() + pickBtn.getWidth()) {
                    g2.setColor(captionInk());
                    g2.drawString(agg, aggX, baselineY(top, headerH, fmCap));
                }
            }

            // 队列行：几何自右向左布置（操作区→状态区→大小→名称），绘制与登记一体
            paintedRows.clear();
            int rowTop = top + headerH + gapHeaderRows();
            int colW = Math.max(0, w - 2 * padX());
            g2.setFont(t.getFontBody());
            FontMetrics fmName = g2.getFontMetrics();
            g2.setFont(t.getFontCaption());
            FontMetrics fmCap = g2.getFontMetrics();
            // 重试文案一次取值：命中矩形测量与后续绘制同一来源（换 locale 不错位）
            final String retryText = retryText();
            int y = rowTop;
            for (int i = 0; i < items.size(); i++) {
                Item it = items.get(i);
                RowGeom geom = new RowGeom(it, i);
                geom.row = new Rectangle(padX(), y, colW, rowH());
                int rx = geom.row.x + geom.row.width;
                // 操作区（最右）：× 仅 hover 且非 UPLOADING 时绘制+登记（未绘制 = 不可命中）
                boolean hovered = (hoverRow == i);
                if (it.status != Item.Status.UPLOADING && hovered) {
                    geom.close = new Rectangle(rx - ACTION_CLOSE_ZONE,
                            y + (rowH() - ACTION_CLOSE_ZONE) / 2, ACTION_CLOSE_ZONE, ACTION_CLOSE_ZONE);
                    rx = geom.close.x - theme().getSpaceXs();
                }
                // FAILED 行：「重试」caption 链接恒显（primary 派生墨 AA）
                if (it.status == Item.Status.FAILED) {
                    int tw = fmCap.stringWidth(retryText);
                    geom.retry = new Rectangle(rx - tw,
                            y + (rowH() - fmCap.getHeight()) / 2, tw, fmCap.getHeight());
                    rx = geom.retry.x - theme().getSpaceInline();
                }
                // 状态区（24px 下限，文字态自适应加宽）
                int sw = statusZoneWidth(it, fmCap);
                geom.status = new Rectangle(rx - sw, y, sw, rowH());
                rx = geom.status.x - theme().getSpaceInline();
                // 大小区（caption 派生墨）
                String sizeText = formatSize(it.getSize());
                int zw = fmCap.stringWidth(sizeText);
                geom.size = new Rectangle(rx - zw, y + (rowH() - fmCap.getHeight()) / 2,
                        zw, fmCap.getHeight());
                rx = geom.size.x - theme().getSpaceInline();
                // 名称区（余下全部宽度；ellipsis + 全名 tooltip）
                geom.name = new Rectangle(geom.row.x, y, Math.max(0, rx - geom.row.x), rowH());
                geom.paintedName = elide(it.getName(), fmName, geom.name.width);

                // 绘制：名称（body 派生墨）
                g2.setFont(t.getFontBody());
                g2.setColor(nameInk());
                g2.drawString(geom.paintedName, geom.name.x, baselineY(y, rowH(), fmName));
                // 大小
                g2.setFont(t.getFontCaption());
                g2.setColor(captionInk());
                g2.drawString(sizeText, geom.size.x, baselineY(geom.size.y, geom.size.height, fmCap));
                // 状态区 + 操作区
                paintStatus(g2, geom, fmCap);
                if (geom.retry != null) {
                    g2.setColor(retryInk());
                    g2.drawString(retryText, geom.retry.x,
                            baselineY(geom.retry.y, geom.retry.height, fmCap));
                }
                if (geom.close != null) {
                    Color xink = (hoverClose && geom.close.contains(lastMouse.x, lastMouse.y))
                            ? xHoverInk() : xInk();
                    Graphics2D ig = (Graphics2D) g2.create();
                    try {
                        ig.translate(geom.close.x + (geom.close.width - ICON_SIZE) / 2,
                                geom.close.y + (geom.close.height - ICON_SIZE) / 2);
                        AstIcon.paintIcon(ig, AstIcon.Type.CLOSE, xink, ICON_SIZE, 0f);
                    } finally {
                        ig.dispose();
                    }
                }
                paintedRows.add(geom);
                y += rowH();
            }

            // 空态：提示行居中（placeholder 派生墨 AA；测量与绘制同一取值）
            if (items.isEmpty()) {
                g2.setFont(t.getFontCaption());
                FontMetrics fm = g2.getFontMetrics();
                g2.setColor(emptyInk());
                String hint = emptyHint();
                int tx = (w - fm.stringWidth(hint)) / 2;
                g2.drawString(hint, tx, baselineY(rowTop, EMPTY_AREA_H, fm));
            }
        } finally {
            g2.dispose();
        }
    }

    /** 状态区绘制（UPLOADING 细条+百分比 / SUCCESS·FAILED 图标 / WAITING·CANCELED 文案）。 */
    private void paintStatus(Graphics2D g2, RowGeom geom, FontMetrics fmCap) {
        Item it = geom.item;
        int sy = geom.status.y;
        switch (it.status) {
            case WAITING:
                g2.setColor(captionInk());
                g2.drawString(waitingText(), geom.status.x, baselineY(sy, rowH(), fmCap));
                break;
            case UPLOADING:
                // 行内 4px 竖向进度细条：fill 自底随 pct 伸长（值域语义对齐 AstProgress 0-100）
                geom.strip = new Rectangle(geom.status.x, sy + theme().getSpaceXs(), STRIP_W,
                        rowH() - 2 * theme().getSpaceXs());
                int fillH = Math.round(geom.strip.height * it.getPct() / 100f);
                if (fillH > 0) {
                    g2.setColor(stripInk());
                    g2.fillRect(geom.strip.x, geom.strip.y + geom.strip.height - fillH,
                            geom.strip.width, fillH);
                }
                String pctText = it.getPct() + "%";
                g2.setColor(captionInk());
                g2.drawString(pctText, geom.strip.x + geom.strip.width + theme().getSpaceXs(),
                        baselineY(sy, rowH(), fmCap));
                break;
            case SUCCESS:
                paintStatusIcon(g2, geom, AstIcon.Type.CIRCLE_CHECK, successInk());
                break;
            case FAILED:
                paintStatusIcon(g2, geom, AstIcon.Type.CIRCLE_CLOSE, dangerInk());
                break;
            case CANCELED:
            default:
                g2.setColor(captionInk());
                g2.drawString(canceledText(), geom.status.x, baselineY(sy, rowH(), fmCap));
                break;
        }
    }

    /** 状态图标居中绘制（16px，AstIcon 静态绘制器零实例复用）。 */
    private void paintStatusIcon(Graphics2D g2, RowGeom geom, AstIcon.Type type, Color ink) {
        Graphics2D ig = (Graphics2D) g2.create();
        try {
            ig.translate(geom.status.x + (geom.status.width - ICON_SIZE) / 2,
                    geom.status.y + (rowH() - ICON_SIZE) / 2);
            AstIcon.paintIcon(ig, type, ink, ICON_SIZE, 0f);
        } finally {
            ig.dispose();
        }
    }

    /** 状态区宽度：图标态 = 24（spec §4 锚点）；文字态自适应；UPLOADING = 细条+间隙+「100%」。
     * 文字态宽度与 {@link #paintStatus} 绘制取同一 i18n 键（同源不错位）。 */
    private int statusZoneWidth(Item it, FontMetrics fmCap) {
        switch (it.status) {
            case WAITING:
                return Math.max(STATUS_ZONE_MIN, fmCap.stringWidth(waitingText()));
            case UPLOADING:
                return STRIP_W + theme().getSpaceXs() + fmCap.stringWidth("100%");   // 定宽防抖动
            case SUCCESS:
            case FAILED:
                return STATUS_ZONE_MIN;
            case CANCELED:
            default:
                return Math.max(STATUS_ZONE_MIN, fmCap.stringWidth(canceledText()));
        }
    }

    // ==================== 绘制用派生墨（token → 对面板底派生，spec §4） ====================

    private Color bgRef() {
        return theme().getFillBlank();   // 面板自绘底（双主题均为不透明 token）
    }

    /** 文件名墨：textPrimary 派生（AA 4.5）。 */
    private Color nameInk() {
        return ElementTheme.ensureContrast(theme().getTextPrimary(), bgRef(), 4.5f);
    }

    /** caption 墨（大小/百分比/等待/已取消/聚合进度）：textSecondary 派生（AA 4.5）。 */
    private Color captionInk() {
        return ElementTheme.ensureContrast(theme().getTextSecondary(), bgRef(), 4.5f);
    }

    /** × 常态墨：placeholder 淡化语义保留，派生到非文字 3.0（可见即达标）。 */
    private Color xInk() {
        return ElementTheme.ensureContrast(theme().getTextPlaceholder(), bgRef(), 3.0f);
    }

    /** × 悬停墨：textRegular 派生（AA 4.5）。 */
    private Color xHoverInk() {
        return ElementTheme.ensureContrast(theme().getTextRegular(), bgRef(), 4.5f);
    }

    /** 重试链接墨：primary 派生（链接文字 AA 4.5）。 */
    private Color retryInk() {
        return ElementTheme.ensureContrast(theme().getPrimary(), bgRef(), 4.5f);
    }

    /** 成功图标墨：success 派生（非文字 3.0）。 */
    private Color successInk() {
        return ElementTheme.ensureContrast(theme().getSuccess(), bgRef(), 3.0f);
    }

    /** 失败图标墨：danger 派生（非文字 3.0）。 */
    private Color dangerInk() {
        return ElementTheme.ensureContrast(theme().getDanger(), bgRef(), 3.0f);
    }

    /** 进度细条墨：primary 派生（非文字 3.0，AstProgress barInk 同款公式）。 */
    private Color stripInk() {
        return ElementTheme.ensureContrast(theme().getPrimary(), bgRef(), 3.0f);
    }

    /** 拖入描边墨：primary 派生（状态信号，非文字 3.0）。 */
    private Color borderInk() {
        return ElementTheme.ensureContrast(theme().getPrimary(), bgRef(), 3.0f);
    }

    /** 空态提示墨：placeholder 派生（提示文字 AA 4.5）。 */
    private Color emptyInk() {
        return ElementTheme.ensureContrast(theme().getTextPlaceholder(), bgRef(), 4.5f);
    }

    // ==================== 自检工具（shot/hasInk 同 AstTableCore 先例，本地镜像） ====================

    private static float baselineY(int y, int zoneH, FontMetrics fm) {
        return y + (zoneH - fm.getHeight()) / 2f + fm.getAscent();
    }

    /** 文件大小格式化：B / KB / MB / GB（1024 标准，1 位小数，Locale.ROOT 防逗号小数点）。 */
    static String formatSize(long bytes) {
        if (bytes < 1024L) {
            return bytes + " B";
        }
        double kb = bytes / 1024.0;
        if (kb < 1024.0) {
            return String.format(Locale.ROOT, "%.1f KB", kb);
        }
        double mb = kb / 1024.0;
        if (mb < 1024.0) {
            return String.format(Locale.ROOT, "%.1f MB", mb);
        }
        return String.format(Locale.ROOT, "%.1f GB", mb / 1024.0);
    }

    /** 名称 ellipsis：超宽时从尾部裁字并补「…」（结果必不超 maxW）。 */
    static String elide(String s, FontMetrics fm, int maxW) {
        if (s == null || s.isEmpty() || fm.stringWidth(s) <= maxW) {
            return s;
        }
        String t = s;
        while (!t.isEmpty() && fm.stringWidth(t + ELLIPSIS) > maxW) {
            t = t.substring(0, t.length() - 1);
        }
        return t + ELLIPSIS;
    }

    /** 离屏渲染面板（像素探针用；调用方须在 EDT）。 */
    private static BufferedImage shot(AstUpload p, int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try {
            p.setSize(w, h);
            p.doLayout();
            p.paint(g);
        } finally {
            g.dispose();
        }
        return img;
    }

    /** 采样色与期望色的通道差 ≤ 6 视为一致（抗锯齿边缘即算命中）。 */
    private static boolean rgbNear(int rgb, Color c) {
        return Math.abs(((rgb >> 16) & 0xFF) - c.getRed())
                + Math.abs(((rgb >> 8) & 0xFF) - c.getGreen())
                + Math.abs((rgb & 0xFF) - c.getBlue()) <= 6;
    }

    /** 矩形内是否存在异于底色的墨迹像素。 */
    private static boolean hasInk(BufferedImage img, int x0, int y0, int x1, int y1, Color bg) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                if (!rgbNear(img.getRGB(x, y), bg)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 矩形内是否存在近于给定色的像素（探针定位到具体墨色）。 */
    private static boolean hasColorInk(BufferedImage img, int x0, int y0, int x1, int y1, Color c) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                if (rgbNear(img.getRGB(x, y), c)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 竖向区间内的墨迹像素高度（进度细条随 pct 伸长的判据）。 */
    private static int inkHeight(BufferedImage img, Rectangle col, Color bg) {
        int h = 0;
        for (int y = col.y; y < col.y + col.height; y++) {
            if (!rgbNear(img.getRGB(col.x + col.width / 2, y), bg)) {
                h++;
            }
        }
        return h;
    }

    // ==================== 自检 ====================

    /** EDT 上同步执行（selfCheck 从 main 线程驱动，公开 API 按 EDT 口径交互）。 */
    private static void edtr(Runnable r) {
        if (SwingUtilities.isEventDispatchThread()) { r.run(); return; }
        try {
            SwingUtilities.invokeAndWait(r);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /** 有界轮询：条件在 deadline 内成立（B3 收尾防挂惯例，禁裸 sleep 断言）。 */
    private static void awaitTrue(String what, long timeoutMs, java.util.concurrent.Callable<Boolean> cond)
            throws Exception {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (!cond.call()) {
            if (System.currentTimeMillis() > deadline) {
                throw new AssertionError("awaitTrue 超时: " + what);
            }
            Thread.sleep(10);
        }
    }

    /** 创建清理挂号的临时文件（自检用；IO 失败按自检错误上抛）。 */
    private static File tempFile() {
        return tempFile("astupload-selfcheck-", ".tmp");
    }

    /** 创建指定后缀的清理挂号临时文件（acceptFilter 按扩展名过滤场景）。 */
    private static File tempFile(String suffix) {
        return tempFile("astupload-selfcheck-", suffix);
    }

    /** 创建指定前缀+后缀的临时文件（自检用：按名称区分 handler 行为分支）。 */
    private static File tempFile(String prefix, String suffix) {
        try {
            File f = File.createTempFile(prefix, suffix);
            f.deleteOnExit();
            return f;
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * 自检（spec §7 全量：T1 §7-1/2/3 状态机域；T2 §7-4/5/6/7 渲染/命中/拖入/对比度域）。
     */
    @Override
    protected void selfCheck() {
        // ---- ⑴ addFiles 守卫 / 合法子集 / getItems 快照（spec §7-3）----
        edtr(new Runnable() { public void run() {
            AstUpload up = new AstUpload();
            boolean threw = false;
            try { up.addFiles((File[]) null); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "null 数组必须 IAE";
            threw = false;
            try { up.addFiles(); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "空参必须 IAE";
            File ghost = new File("no-such-astupload-" + System.nanoTime());
            threw = false;
            try { up.addFiles(null, ghost); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "全 null/不存在必须 IAE（附值）";
            threw = false;
            try { up.setLimit(-1); } catch (IllegalArgumentException e) { threw = true; }
            assert threw : "setLimit 负值必须 IAE";

            // 合法子集追加（部分 null/不存在不抛，非法项跳过）
            File ok1 = tempFile(), ok2 = tempFile();
            assert up.addFiles(ok1, null, ghost, ok2) == 0 : "合法子集全部入队且无超限拒绝";
            assert up.getItems().size() == 2 : "2 条入队, got " + up.getItems().size();
            assert up.getItems().get(0).getStatus() == AstUpload.Item.Status.WAITING
                    : "无 handler 登记 = WAITING 挂起";
            // 目录非法（V1 仅文件级）——部分非法路径不抛，合法项照常入队
            File dir = ok1.getParentFile();
            assert up.addFiles(dir, ok1) == 0 : "目录 + 合法文件 = 合法子集路径，不抛";
            assert up.getItems().size() == 3 : "目录被跳过，合法文件追加, got " + up.getItems().size();
            // getItems 不可变快照
            boolean ro = false;
            try { up.getItems().clear(); } catch (UnsupportedOperationException e) { ro = true; }
            assert ro : "getItems 必须不可变";
            // 名称/大小定格自文件本体
            assert ok1.getName().equals(up.getItems().get(2).getName()) : "name 定格";
            assert up.getItems().get(2).getSize() == ok1.length() : "size 定格";
        }});

        // ---- ⑵ limit 拒绝 / acceptFilter / clearFinished 只清终态（spec §7-3）----
        edtr(new Runnable() { public void run() {
            AstUpload up = new AstUpload();
            up.setLimit(2);
            assert up.getLimit() == 2 : "getLimit 回读";
            File f1 = tempFile(), f2 = tempFile(), f3 = tempFile(), f4 = tempFile();
            assert up.addFiles(f1, f2, f3, f4) == 2 : "超限被拒数 = 2";
            assert up.getItems().size() == 2 : "限额 2 条";
            up.setLimit(0);   // 恢复无限制
            assert up.addFiles(f3) == 0 : "无限制不再拒";
            assert up.getItems().size() == 3 : "3 条";

            // acceptFilter：选择/拖入/编程式统一过滤，被滤除的忽略（不算拒绝数）
            AstUpload upf = new AstUpload();
            upf.setAcceptFilter(new FileFilter() {
                /**
                 * 自检 ⑵ 过滤器：仅放行 .pdf 后缀。
                 *
                 * @param pathname 待判定文件
                 * @return 名称以 .pdf 结尾时 true
                 */
                public boolean accept(File pathname) { return pathname.getName().endsWith(".pdf"); }
            });
            File pdf = tempFile(".pdf"), txt = tempFile();
            assert upf.addFiles(pdf, txt) == 0 : "滤除不算拒绝数";
            assert upf.getItems().size() == 1 : "仅 pdf 入队, got " + upf.getItems().size();

            // clearFinished 只清终态（SUCCESS/FAILED/CANCELED 清，WAITING 保留）
            AstUpload upc = new AstUpload();   // 无 handler：f1 挂起 WAITING
            upc.addFiles(f1);
            upc.setUploadHandler(new AstUpload.UploadHandler() {
                /**
                 * 自检 ⑵ 即答式 handler：立即回报成功。
                 *
                 * @param item 条目（按名称分流时读取）
                 * @param cb 回报通道
                 */
                public void upload(AstUpload.Item item, AstUpload.Callback cb) { cb.success(); }
            });
            upc.addFiles(f2);   // → SUCCESS
            upc.setUploadHandler(new AstUpload.UploadHandler() {
                /**
                 * 自检 ⑵ 即答式 handler：立即回报失败（验证 handler 更换只对新 dispatch 生效）。
                 *
                 * @param item 条目（未使用）
                 * @param cb 回报通道
                 */
                public void upload(AstUpload.Item item, AstUpload.Callback cb) { cb.failure("x"); }
            });
            // handler 更换只对「新 dispatch」生效——已 SUCCESS 的 f2 不回退
            upc.addFiles(f3);   // → FAILED
            assert upc.getItems().get(2).getStatus() == AstUpload.Item.Status.FAILED
                    : "前置：一笔 FAILED";
            upc.setUploadHandler(null);   // 置空暂停：f4 挂起 WAITING
            upc.addFiles(f4);
            assert upc.getItems().size() == 4
                    && upc.getItems().get(3).getStatus() == AstUpload.Item.Status.WAITING
                    : "前置：WAITING/SUCCESS/FAILED/WAITING";
            upc.clearFinished();
            assert upc.getItems().size() == 1 : "终态 3 笔清除（2 成功 1 失败）, got " + upc.getItems().size();
            assert upc.getItems().get(0).getStatus() == AstUpload.Item.Status.WAITING
                    : "WAITING 保留";
        }});

        // ---- ⑶ 状态机全链（handler 即答式）：success 链 + failure 链（spec §7-1）----
        final File fa = tempFile();
        edtr(new Runnable() { public void run() {
            final List<AstUpload.Item.Status> seen = new ArrayList<AstUpload.Item.Status>();
            final boolean[] allOnEdt = {true};
            AstUpload up = new AstUpload();
            up.addListener(new AstUpload.Listener() {
                /**
                 * 自检 ⑶ 探针：记录状态通知序列并断言全程 EDT。
                 *
                 * @param item 变化后的条目
                 */
                public void onChanged(AstUpload.Item item) {
                    seen.add(item.getStatus());
                    if (!SwingUtilities.isEventDispatchThread()) {
                        allOnEdt[0] = false;   // 同步链必须全程 EDT（即答式在调用线程直行）
                    }
                }
            });
            up.setUploadHandler(new AstUpload.UploadHandler() {
                /**
                 * 自检 ⑶ 即答式 handler：progress(30)→progress(80)→success 依次回报。
                 *
                 * @param item 条目（按名称分流时读取）
                 * @param cb 回报通道
                 */
                public void upload(AstUpload.Item item, AstUpload.Callback cb) {
                    cb.progress(30);
                    cb.progress(80);
                    cb.success();
                }
            });
            up.addFiles(fa);
            AstUpload.Item it = up.getItems().get(0);
            assert it.getStatus() == AstUpload.Item.Status.SUCCESS
                    : "success 全链终态 SUCCESS, got " + it.getStatus();
            assert it.getPct() == 100 : "成功 pct 定格 100, got " + it.getPct();
            assert seen.equals(java.util.Arrays.asList(
                    AstUpload.Item.Status.WAITING, AstUpload.Item.Status.UPLOADING,
                    AstUpload.Item.Status.UPLOADING, AstUpload.Item.Status.UPLOADING,
                    AstUpload.Item.Status.SUCCESS))
                    : "登记/转移/进度×2/终态通知序列, got " + seen;
            assert allOnEdt[0] : "即答式回调全程 EDT 直行";

            // failure 链：reason 回报 + pct 定格最后进度
            AstUpload uf = new AstUpload();
            uf.setUploadHandler(new AstUpload.UploadHandler() {
                /**
                 * 自检 ⑶ 即答式 handler：progress(10) 后 failure（失败定格进度断言）。
                 *
                 * @param item 条目（按名称分流时读取）
                 * @param cb 回报通道
                 */
                public void upload(AstUpload.Item item, AstUpload.Callback cb) {
                    cb.progress(10);
                    cb.failure("磁盘已满");
                }
            });
            uf.addFiles(fa);
            AstUpload.Item fit = uf.getItems().get(0);
            assert fit.getStatus() == AstUpload.Item.Status.FAILED
                    : "失败链终态 FAILED, got " + fit.getStatus();
            assert "磁盘已满".equals(fit.getReason()) : "失败原因回报, got " + fit.getReason();
            assert fit.getPct() == 10 : "失败时 pct 定格最后进度, got " + fit.getPct();
        }});

        // ---- ⑷ 终态封印：SUCCESS 后迟到 progress/failure/success 一律忽略（spec §7-1）----
        final File fb = tempFile();
        edtr(new Runnable() { public void run() {
            final AstUpload.Callback[] late = {null};
            final int[] fired = {0};
            AstUpload up = new AstUpload();
            up.addListener(new AstUpload.Listener() {
                /**
                 * 自检 ⑷ 计数探针：为终态封印断言提供监听触发基线。
                 *
                 * @param item 变化后的条目
                 */
                public void onChanged(AstUpload.Item item) { fired[0]++; }
            });
            up.setUploadHandler(new AstUpload.UploadHandler() {
                /**
                 * 自检 ⑷ handler：扣下回报通道并立即成功（供迟到回报封印断言）。
                 *
                 * @param item 条目（按名称分流时读取）
                 * @param cb 回报通道
                 */
                public void upload(AstUpload.Item item, AstUpload.Callback cb) {
                    late[0] = cb;
                    cb.success();
                }
            });
            up.addFiles(fb);
            AstUpload.Item it = up.getItems().get(0);
            assert it.getStatus() == AstUpload.Item.Status.SUCCESS : "前置：已 SUCCESS";
            int before = fired[0];
            // 迟到回报（EDT 到达 = 收敛后语义）：封印——状态/pct/监听计数全部不动
            late[0].progress(99);
            late[0].failure("迟到失败");
            late[0].success();
            assert it.getStatus() == AstUpload.Item.Status.SUCCESS : "封印：终态不变";
            assert it.getPct() == 100 : "封印：pct 不被迟到 progress 改写";
            assert it.getReason() == null : "封印：不被迟到 failure 写入 reason";
            assert fired[0] == before : "封印：迟到回报不触发监听, got " + fired[0] + " vs " + before;
        }});

        // ---- ⑸ cancel / retry / remove 转换规则（spec §7-1 / §2）----
        final File fc = tempFile();
        edtr(new Runnable() { public void run() {
            // cancel 只在 UPLOADING 有效；CANCELED 后封印 + retry 静默
            final AstUpload.Callback[] cap = {null};
            AstUpload up = new AstUpload();
            up.setUploadHandler(new AstUpload.UploadHandler() {
                /**
                 * 自检 ⑸ handler：扣下通道不回报（制造 UPLOADING 挂起态）。
                 *
                 * @param item 条目（按名称分流时读取）
                 * @param cb 回报通道
                 */
                public void upload(AstUpload.Item item, AstUpload.Callback cb) { cap[0] = cb; }
            });
            up.addFiles(fc);
            AstUpload.Item it = up.getItems().get(0);
            assert it.getStatus() == AstUpload.Item.Status.UPLOADING : "前置：挂起中 UPLOADING";
            up.cancel(it);
            assert it.getStatus() == AstUpload.Item.Status.CANCELED : "cancel：UPLOADING→CANCELED";
            up.cancel(it);   // 终态再 cancel 静默
            assert it.getStatus() == AstUpload.Item.Status.CANCELED : "cancel 幂等（终态静默）";
            up.retry(it);    // retry 仅 FAILED：CANCELED 静默
            assert it.getStatus() == AstUpload.Item.Status.CANCELED : "CANCELED retry 静默";
            cap[0].success();   // 取消后迟到的 success：封印
            assert it.getStatus() == AstUpload.Item.Status.CANCELED : "取消后迟到 success 封印";
            up.remove(it);   // 终态可移除
            assert up.getItems().isEmpty() : "CANCELED 可移除";

            // cancel(WAITING) 静默（仅 UPLOADING 有效）
            AstUpload uw = new AstUpload();   // 无 handler → WAITING
            uw.addFiles(fc);
            AstUpload.Item w = uw.getItems().get(0);
            uw.cancel(w);
            assert w.getStatus() == AstUpload.Item.Status.WAITING : "WAITING cancel 静默";
            uw.retry(w);     // retry 仅 FAILED：WAITING 静默
            assert w.getStatus() == AstUpload.Item.Status.WAITING : "WAITING retry 静默";
            uw.remove(w);    // WAITING 可移除
            assert uw.getItems().isEmpty() : "WAITING 可移除";

            // remove(UPLOADING) 静默（上传中不可移除——spec §5）；retry(UPLOADING) 静默
            AstUpload ur = new AstUpload();
            ur.setUploadHandler(new AstUpload.UploadHandler() {
                /**
                 * 自检 ⑸ handler：挂起不回报（remove(UPLOADING) 静默断言）。
                 *
                 * @param item 条目（未使用）
                 * @param cb 回报通道（未使用）
                 */
                public void upload(AstUpload.Item item, AstUpload.Callback cb) { /* 挂起不回报 */ }
            });
            ur.addFiles(fc);
            AstUpload.Item r = ur.getItems().get(0);
            ur.remove(r);
            assert ur.getItems().size() == 1 && r.getStatus() == AstUpload.Item.Status.UPLOADING
                    : "UPLOADING remove 静默";
            ur.retry(r);
            assert r.getStatus() == AstUpload.Item.Status.UPLOADING : "UPLOADING retry 静默";
            // UPLOADING cancel 生效（转终态）后可移除
            ur.cancel(r);
            assert r.getStatus() == AstUpload.Item.Status.CANCELED : "UPLOADING cancel 转终态";
            ur.remove(r);
            assert ur.getItems().isEmpty() : "cancel 后（终态）可移除";

            // retry(FAILED) 重走全链：FAILED →（retry）→ WAITING → UPLOADING → SUCCESS
            AstUpload ut = new AstUpload();
            final boolean[] failMode = {true};
            ut.setUploadHandler(new AstUpload.UploadHandler() {
                /**
                 * 自检 ⑸ 可切换 handler：首次失败、retry 后成功（重走全链断言）。
                 *
                 * @param item 条目（读取名称，未使用）
                 * @param cb 回报通道
                 */
                public void upload(AstUpload.Item item, AstUpload.Callback cb) {
                    if (failMode[0]) { cb.failure("超时"); } else { cb.progress(50); cb.success(); }
                }
            });
            ut.addFiles(fc);
            AstUpload.Item t = ut.getItems().get(0);
            assert t.getStatus() == AstUpload.Item.Status.FAILED : "前置：首次失败";
            failMode[0] = false;
            ut.retry(t);
            assert t.getStatus() == AstUpload.Item.Status.SUCCESS : "retry 后重走全链至 SUCCESS";
            assert t.getReason() == null : "retry 清除旧 reason";
            assert t.getPct() == 100 : "retry 成功后 pct=100, got " + t.getPct();

            // retry 清残留 pct（审查 Minor ①）：50% 失败 → retry（handler 暂不应答）
            // → pct 立即归零，UPLOADING 行不回显上一轮进度
            AstUpload ut2 = new AstUpload();
            final AstUpload.Callback[] hold = {null};
            ut2.setUploadHandler(new AstUpload.UploadHandler() {
                /**
                 * 自检 ⑸ handler：扣下通道（retry 清残留 pct 断言）。
                 *
                 * @param item 条目（按名称分流时读取）
                 * @param cb 回报通道
                 */
                public void upload(AstUpload.Item item, AstUpload.Callback cb) { hold[0] = cb; }
            });
            ut2.addFiles(fc);
            AstUpload.Item t2 = ut2.getItems().get(0);
            hold[0].progress(50);
            hold[0].failure("中途失败");
            assert t2.getStatus() == AstUpload.Item.Status.FAILED && t2.getPct() == 50
                : "前置：50% 失败, got " + t2.getStatus() + "/" + t2.getPct();
            ut2.retry(t2);
            assert t2.getPct() == 0 : "retry 清残留 pct（不回显上一轮）, got " + t2.getPct();
            assert t2.getStatus() == AstUpload.Item.Status.UPLOADING
                : "retry 后 handler 非空 → 再 dispatch 至 UPLOADING";
        }});

        // ---- ⑹ EDT 收敛：后台线程回调 → 状态最终一致（spec §7-2，有界轮询）----
        // 注意：轮询必须在主线程做——EDT 若被 invokeAndWait 占住，invokeLater 收敛
        // 永远无法执行（B3 防挂惯例的成因）。
        final File fd = tempFile();
        final AstUpload.Item[] bgItem = {null};
        final List<Boolean> edtFlags = new ArrayList<Boolean>();
        edtr(new Runnable() { public void run() {
            final AstUpload.Callback[] cap = {null};
            final AstUpload up = new AstUpload();
            up.addListener(new AstUpload.Listener() {
                /**
                 * 自检 ⑹ 探针：记录每笔通知是否到达 EDT（后台回调收敛断言）。
                 *
                 * @param item 变化后的条目
                 */
                public void onChanged(AstUpload.Item item) {
                    synchronized (edtFlags) {
                        edtFlags.add(SwingUtilities.isEventDispatchThread());
                    }
                }
            });
            up.setUploadHandler(new AstUpload.UploadHandler() {
                /**
                 * 自检 ⑹ handler：扣下通道交后台线程回报（非 EDT 来源收敛断言）。
                 *
                 * @param item 条目（未使用）
                 * @param cb 回报通道
                 */
                public void upload(AstUpload.Item item, AstUpload.Callback cb) {
                    cap[0] = cb;   // 扣下通道，交由后台线程回报
                }
            });
            up.addFiles(fd);
            bgItem[0] = up.getItems().get(0);
            final AstUpload.Callback cb = cap[0];
            new Thread(new Runnable() {
                /**
                 * 自检 ⑹ 后台线程：经扣下的通道回报 progress(50)/success（非 EDT 来源）。
                 */
                public void run() {
                    cb.progress(50);
                    cb.success();
                }
            }, "astupload-selfcheck-bg").start();
        }});
        try {
            awaitTrue("后台回调收敛至 SUCCESS", 5000, new java.util.concurrent.Callable<Boolean>() {
                /**
                 * 自检 ⑹ 轮询条件：EDT 快照读目标条目是否已收敛至 SUCCESS。
                 *
                 * @return 已达 SUCCESS 时 true
                 */
                public Boolean call() {
                    // 每次 EDT 快照读（invokeAndWait 同步可见性）
                    final boolean[] ok = {false};
                    try {
                        SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                            ok[0] = bgItem[0].getStatus() == AstUpload.Item.Status.SUCCESS;
                        }});
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                    return ok[0];
                }
            });
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        edtr(new Runnable() { public void run() {
            assert bgItem[0].getPct() == 100 : "后台链 pct=100, got " + bgItem[0].getPct();
            synchronized (edtFlags) {
                assert !edtFlags.isEmpty() : "应收到后台链的通知";
                for (Boolean b : edtFlags) {
                    assert b : "收敛后监听通知必须全部在 EDT, got " + b;
                }
            }
        }});

        // ---- ⑺ handler 置空暂停 / 置回恢复（spec §2）----
        final File fe = tempFile();
        edtr(new Runnable() { public void run() {
            AstUpload up = new AstUpload();
            up.setUploadHandler(null);   // 显式置空
            up.addFiles(fe, tempFile());
            assert up.getItems().get(0).getStatus() == AstUpload.Item.Status.WAITING
                    && up.getItems().get(1).getStatus() == AstUpload.Item.Status.WAITING
                    : "无 handler：登记挂起 WAITING";
            up.setUploadHandler(new AstUpload.UploadHandler() {
                /**
                 * 自检 ⑦ 即答式 handler：回报成功（置回恢复断言）。
                 *
                 * @param item 条目（未使用）
                 * @param cb 回报通道
                 */
                public void upload(AstUpload.Item item, AstUpload.Callback cb) { cb.success(); }
            });
            assert up.getItems().get(0).getStatus() == AstUpload.Item.Status.SUCCESS
                    && up.getItems().get(1).getStatus() == AstUpload.Item.Status.SUCCESS
                    : "置回 handler：全部 WAITING 恢复 dispatch";
        }});

        // ---- ⑻-⑫ 共用样本面板：a=SUCCESS，b=UPLOADING（挂起可回报），c=FAILED，e=CANCELED ----
        final AstUpload[] smp = {null};
        final AstUpload.Callback[] smpCb = {null};
        final int[] smpUploads = {0};
        edtr(new Runnable() { public void run() {
            AstUpload p = new AstUpload();
            p.setUploadHandler(new AstUpload.UploadHandler() {
                /**
                 * 自检 ⑻-⑪ 样本 handler：按文件名前缀分流——a 成功、b 挂起供进度探针、c 失败、e 挂起待取消。
                 *
                 * @param item 条目（读取名称分流）
                 * @param cb 回报通道
                 */
                public void upload(AstUpload.Item item, AstUpload.Callback cb) {
                    smpUploads[0]++;
                    String n = item.getName();
                    if (n.startsWith("astup-smp-a")) {
                        cb.progress(60);
                        cb.success();
                    } else if (n.startsWith("astup-smp-b")) {
                        smpCb[0] = cb;   // 挂起：进度探针驱动
                    } else if (n.startsWith("astup-smp-c")) {
                        cb.progress(10);
                        cb.failure("磁盘已满");
                    } else if (n.startsWith("astup-smp-e")) {
                        // 挂起后由外部 cancel → CANCELED 行
                    }
                }
            });
            p.addFiles(tempFile("astup-smp-a", ".pdf"),
                    tempFile("astup-smp-b", ".pdf"),
                    tempFile("astup-smp-c", ".pdf"),
                    tempFile("astup-smp-e", ".pdf"));
            for (AstUpload.Item it : p.getItems()) {
                if (it.getName().startsWith("astup-smp-e")) {
                    p.cancel(it);
                    assert it.getStatus() == AstUpload.Item.Status.CANCELED : "前置：e 行已取消";
                }
            }
            smp[0] = p;
        }});

        // ---- ⑻ 渲染像素与行结构（spec §7-4）----
        edtr(new Runnable() { public void run() {
            AstUpload p = smp[0];
            BufferedImage img = shot(p, 420, p.getPreferredSize().height);
            List<RowGeom> rows = p.paintedRows();
            assert rows.size() == 4 : "前置：4 行几何, got " + rows.size();
            Color bg = p.bgRef();
            for (RowGeom g : rows) {
                assert g.name != null && g.name.width > 0 : "名称区存在";
                assert hasInk(img, g.name.x + 1, g.name.y + 8,
                        g.name.x + g.name.width - 1, g.name.y + g.name.height - 8, bg)
                        : "名称墨迹 行" + g.index;
                assert hasInk(img, g.size.x, g.size.y,
                        g.size.x + g.size.width, g.size.y + g.size.height, bg)
                        : "大小墨迹 行" + g.index + " (" + formatSize(g.item.getSize()) + ")";
            }
            // 状态区：SUCCESS 图标 / UPLOADING 百分比 / FAILED 图标 / CANCELED 文案
            RowGeom gs = rows.get(0);
            assert gs.item.getStatus() == AstUpload.Item.Status.SUCCESS : "前置 行0=SUCCESS";
            assert hasInk(img, gs.status.x, gs.status.y + 6,
                    gs.status.x + gs.status.width, gs.status.y + gs.status.height - 6, bg)
                    : "SUCCESS 状态图标墨迹";
            RowGeom gu = rows.get(1);
            assert gu.item.getStatus() == AstUpload.Item.Status.UPLOADING : "前置 行1=UPLOADING";
            assert gu.strip != null : "UPLOADING 行登记进度细条矩形";
            assert hasInk(img, gu.status.x, gu.status.y + 6,
                    gu.status.x + gu.status.width, gu.status.y + gu.status.height - 6, bg)
                    : "UPLOADING 百分比墨迹";
            RowGeom gf = rows.get(2);
            assert gf.item.getStatus() == AstUpload.Item.Status.FAILED : "前置 行2=FAILED";
            assert hasInk(img, gf.status.x, gf.status.y + 6,
                    gf.status.x + gf.status.width, gf.status.y + gf.status.height - 6, bg)
                    : "FAILED 状态图标墨迹";
            assert gf.retry != null : "FAILED 行登记重试链接";
            RowGeom gc = rows.get(3);
            assert gc.item.getStatus() == AstUpload.Item.Status.CANCELED : "前置 行3=CANCELED";
            assert hasInk(img, gc.status.x, gc.status.y + 6,
                    gc.status.x + gc.status.width, gc.status.y + gc.status.height - 6, bg)
                    : "CANCELED「已取消」墨迹";

            // 空态提示：空面板出现，入队后消失（spec §7-4；两次同高渲染，探针带 = 原提示行
            // 下半带（行高以下区域），入队后该带无任何墨迹）
            AstUpload pe = new AstUpload();
            BufferedImage imgEmpty = shot(pe, 420, 200);
            assert hasInk(imgEmpty, 10, 82, 410, 100, pe.bgRef()) : "空态提示墨迹出现";
            pe.addFiles(tempFile());
            BufferedImage imgRow = shot(pe, 420, 200);
            assert pe.paintedRows().size() == 1 : "入队后 1 行";
            assert !hasInk(imgRow, 10, 82, 410, 100, pe.bgRef())
                    : "入队后原提示行区域无墨迹（提示消失）";
        }});

        // ---- ⑼ 进度细条随 pct 伸长（spec §7-4 像素探针）----
        edtr(new Runnable() { public void run() {
            AstUpload p = smp[0];
            RowGeom gu = p.paintedRows().get(1);
            Color bg = p.bgRef();
            BufferedImage i0 = shot(p, 420, p.getPreferredSize().height);
            int h0 = inkHeight(i0, gu.strip, bg);
            assert h0 == 0 : "pct=0 细条无墨, got " + h0;
            smpCb[0].progress(25);
            BufferedImage i25 = shot(p, 420, p.getPreferredSize().height);
            int h25 = inkHeight(i25, gu.strip, bg);
            assert h25 > 0 : "pct=25 细条有墨";
            smpCb[0].progress(75);
            BufferedImage i75 = shot(p, 420, p.getPreferredSize().height);
            int h75 = inkHeight(i75, gu.strip, bg);
            assert h75 > h25 : "pct 25→75 细条伸长 (" + h25 + "→" + h75 + ")";
        }});

        // ---- ⑽ ellipsis + tooltip（spec §7-4，窄面板构造）----
        edtr(new Runnable() { public void run() {
            AstUpload p = smp[0];
            shot(p, 240, p.getPreferredSize().height);   // 窄面板重绘
            RowGeom gu = p.paintedRows().get(1);
            assert gu.paintedName.endsWith(ELLIPSIS) : "窄面板名称截断补省略号, got " + gu.paintedName;
            FontMetrics fm = p.getFontMetrics(p.theme().getFontBody());
            assert fm.stringWidth(gu.paintedName) <= gu.name.width : "截断后文本不超名称区";
            assert fm.stringWidth(gu.item.getName()) > gu.name.width : "前置：全名确实放不下";
            // tooltip：名称区 = 全名；FAILED 状态区 = 失败原因
            Object tipName = p.getToolTipText(new MouseEvent(p, MouseEvent.MOUSE_MOVED,
                    0L, 0, gu.name.x + gu.name.width / 2, gu.name.y + gu.name.height / 2, 0, false));
            assert gu.item.getName().equals(tipName) : "名称区 tooltip=全名, got " + tipName;
            RowGeom gf = p.paintedRows().get(2);
            Object tipFail = p.getToolTipText(new MouseEvent(p, MouseEvent.MOUSE_MOVED,
                    0L, 0, gf.status.x + gf.status.width / 2, gf.status.y + gf.status.height / 2, 0, false));
            assert AstMessages.getFmt("upload.failed", "磁盘已满").equals(tipFail)
                    : "FAILED 状态区 tooltip=失败：reason, got " + tipFail;
            Object tipNone = p.getToolTipText(new MouseEvent(p, MouseEvent.MOUSE_MOVED,
                    0L, 0, 5, 5, 0, false));
            assert tipNone == null : "头部空白区无 tooltip";
        }});

        // ---- ⑪ 命中=绘制 + hover 显隐 ×（spec §7-5）----
        edtr(new Runnable() { public void run() {
            AstUpload p = smp[0];
            shot(p, 420, p.getPreferredSize().height);   // 先产生几何
            RowGeom gf = p.paintedRows().get(2);         // FAILED 行：重试链接恒显
            assert gf.retry != null : "FAILED 行重试链接已绘制登记";
            // 命中矩形 == 绘制矩形（同一实例——命中即绘制硬规则）
            assert p.hitTargetAt(gf.retry.x + gf.retry.width / 2, gf.retry.y + gf.retry.height / 2) == gf.retry
                    : "重试链接命中方 == 绘制方（同一实例）";
            // 点击重试：handler 再次被调用（smpUploads 计数）
            int before = smpUploads[0];
            p.dispatchEvent(new MouseEvent(p, MouseEvent.MOUSE_PRESSED, 0L, 0,
                    gf.retry.x + gf.retry.width / 2, gf.retry.y + gf.retry.height / 2, 0, false));
            assert smpUploads[0] == before + 1 : "重试链接点击触发 handler 重走";

            // × 显隐：未 hover 不绘制（不可命中）；hover 行出现并有墨；点击 × 移除
            shot(p, 420, p.getPreferredSize().height);   // 重试后重取几何
            RowGeom gs = null;
            for (RowGeom g : p.paintedRows()) {
                if (g.item.getStatus() == AstUpload.Item.Status.SUCCESS) { gs = g; }
            }
            assert gs != null : "仍有 SUCCESS 行";
            assert gs.close == null : "未 hover：× 不绘制即不可命中";
            p.dispatchEvent(new MouseEvent(p, MouseEvent.MOUSE_MOVED, 0L, 0,
                    gs.name.x + 10, gs.name.y + gs.name.height / 2, 0, false));
            assert p.hoverRow == gs.index : "hover 行登记";
            BufferedImage imgHover = shot(p, 420, p.getPreferredSize().height);
            RowGeom gs2 = null;
            for (RowGeom g : p.paintedRows()) {
                if (g.item.getStatus() == AstUpload.Item.Status.SUCCESS) { gs2 = g; }
            }
            assert gs2.close != null : "hover 后 × 绘制并登记命中方";
            assert p.hitTargetAt(gs2.close.x + gs2.close.width / 2, gs2.close.y + gs2.close.height / 2)
                    == gs2.close : "× 命中方 == 绘制方（同一实例）";
            assert hasInk(imgHover, gs2.close.x, gs2.close.y,
                    gs2.close.x + gs2.close.width, gs2.close.y + gs2.close.height, p.bgRef())
                    : "hover 行 × 有墨";
            int itemCount = p.getItems().size();
            p.dispatchEvent(new MouseEvent(p, MouseEvent.MOUSE_PRESSED, 0L, 0,
                    gs2.close.x + gs2.close.width / 2, gs2.close.y + gs2.close.height / 2, 0, false));
            assert p.getItems().size() == itemCount - 1 : "× 点击移除条目";

            // UPLOADING 行 hover 也不出 ×（上传中不可移除）
            shot(p, 420, p.getPreferredSize().height);
            RowGeom guNow = null;
            for (RowGeom g : p.paintedRows()) {
                if (g.item.getStatus() == AstUpload.Item.Status.UPLOADING) { guNow = g; }
            }
            assert guNow != null : "仍有 UPLOADING 行";
            p.dispatchEvent(new MouseEvent(p, MouseEvent.MOUSE_MOVED, 0L, 0,
                    guNow.name.x + 10, guNow.name.y + guNow.name.height / 2, 0, false));
            shot(p, 420, p.getPreferredSize().height);
            for (RowGeom g : p.paintedRows()) {
                if (g.item.getStatus() == AstUpload.Item.Status.UPLOADING) {
                    assert g.close == null : "UPLOADING 行 hover 也不出 ×";
                }
            }
        }});

        // ---- ⑫ 拖入 importData + 高亮（spec §7-6）----
        edtr(new Runnable() { public void run() {
            // 直喂 javaFileListFlavor Transferable（headless 可测路径）
            final File pdf = tempFile("astup-drop-a", ".pdf");
            final File txt = tempFile("astup-drop-b", ".txt");
            AstUpload pd = new AstUpload();
            pd.setAcceptFilter(new FileFilter() {
                /**
                 * 自检 ⑫ 过滤器：仅放行 .pdf（drop 过滤同口径断言）。
                 *
                 * @param pathname 待判定文件
                 * @return 名称以 .pdf 结尾时 true
                 */
                public boolean accept(File pathname) { return pathname.getName().endsWith(".pdf"); }
            });
            Transferable fileList = new Transferable() {
                /**
                 * 自检 ⑫ 测试 Transferable：声明文件列表 flavor。
                 *
                 * @return 仅含 javaFileListFlavor
                 */
                public DataFlavor[] getTransferDataFlavors() {
                    return new DataFlavor[]{DataFlavor.javaFileListFlavor};
                }

                /**
                 * 自检 ⑫ 测试 Transferable：仅支持文件列表 flavor。
                 *
                 * @param flavor 待查询 flavor
                 * @return 为 javaFileListFlavor 时 true
                 */
                public boolean isDataFlavorSupported(DataFlavor flavor) {
                    return DataFlavor.javaFileListFlavor.equals(flavor);
                }

                /**
                 * 自检 ⑫ 测试 Transferable：返回 pdf+txt 两个测试文件（供过滤断言）。
                 *
                 * @param flavor 请求的 flavor
                 * @return 测试文件列表
                 */
                public Object getTransferData(DataFlavor flavor) {
                    return java.util.Arrays.asList(pdf, txt);
                }
            };
            TransferHandler.TransferSupport ts =
                    new TransferHandler.TransferSupport(pd, fileList);
            assert pd.getTransferHandler().canImport(ts) : "文件列表 flavor 可导入";
            assert pd.getTransferHandler().importData(ts) : "drop 导入成功";
            assert pd.getItems().size() == 1 : "过滤同口径：仅 pdf 入队, got " + pd.getItems().size();
            assert pd.getItems().get(0).getStatus() == AstUpload.Item.Status.WAITING
                    : "drop 无 handler → WAITING";
            // 非 flavor 拒绝
            Transferable text = new Transferable() {
                /**
                 * 自检 ⑫ 测试 Transferable：仅声明字符串 flavor（非文件 flavor 拒绝断言）。
                 *
                 * @return 仅含 stringFlavor
                 */
                public DataFlavor[] getTransferDataFlavors() { return new DataFlavor[]{DataFlavor.stringFlavor}; }
                /**
                 * 自检 ⑫ 测试 Transferable：仅支持字符串 flavor。
                 *
                 * @param flavor 待查询 flavor
                 * @return 为 stringFlavor 时 true
                 */
                public boolean isDataFlavorSupported(DataFlavor flavor) { return DataFlavor.stringFlavor.equals(flavor); }
                /**
                 * 自检 ⑫ 测试 Transferable：返回占位字符串。
                 *
                 * @param flavor 请求的 flavor
                 * @return "x"
                 */
                public Object getTransferData(DataFlavor flavor) { return "x"; }
            };
            assert !pd.getTransferHandler().canImport(new TransferHandler.TransferSupport(pd, text))
                    : "非文件 flavor 拒绝";

            // 拖入高亮：2px primary 派生描边 + 浅 primary 底；撤除后回常态
            AstUpload ph = smp[0];
            int w = 420, h = ph.getPreferredSize().height;
            BufferedImage base = shot(ph, w, h);
            int midY = h / 2;
            assert !hasColorInk(base, 1, midY, 1, midY, ph.borderInk())
                    : "基线：x=1 无 primary 描边（常态 1px controlBorder 描边）";
            ph.setDragHover(true);
            ph.anim.setProgress(ANIM_DRAG, 1f);   // 硬置终点（离屏探针不依赖时钟）
            BufferedImage drag = shot(ph, w, h);
            assert hasColorInk(drag, 0, midY - 1, 1, midY + 1, ph.borderInk())
                    : "拖入态 x∈[0,1] 出现 primary 派生描边（2px）";
            Color tint = ElementTheme.lerp(ph.bgRef(), ph.theme().getPrimary(), DRAG_TINT);
            assert hasColorInk(drag, w / 2, 18, w / 2, 22, tint) : "拖入态面板底为浅 primary 渗色";
            ph.setDragHover(false);
            ph.anim.setProgress(ANIM_DRAG, 0f);
            BufferedImage rest = shot(ph, w, h);
            assert !hasColorInk(rest, 1, midY, 1, midY, ph.borderInk()) : "撤除后回常态描边";
        }});

        // ---- ⑬ 双主题对比度 + 离屏烟雾（spec §7-7）----
        String savedTheme = theme().getName();
        try {
            for (final String tn : new String[]{"element-light", "element-dark"}) {
                org.swelement.core.theme.ThemeManager.setCurrent(tn);
                edtr(new Runnable() { public void run() {
                    AstUpload p = new AstUpload();   // 新面板按当前主题派生墨
                    p.addFiles(tempFile());          // WAITING 行
                    p.setUploadHandler(new AstUpload.UploadHandler() {
                        /**
                         * 自检 ⑬ 主题探针 handler：.pdf 成功、.png 失败、其余挂起供 cancel 成 CANCELED 行。
                         *
                         * @param item 条目（读取名称分流）
                         * @param cb 回报通道
                         */
                        public void upload(AstUpload.Item item, AstUpload.Callback cb) {
                            if (item.getName().endsWith(".pdf")) {
                                cb.success();
                            } else if (item.getName().endsWith(".png")) {
                                cb.failure("网络中断");
                            } else {
                                // 挂起 UPLOADING（供 cancel 成 CANCELED 行）
                            }
                        }
                    });
                    p.addFiles(tempFile(".pdf"), tempFile(".png"), tempFile(".dat"));
                    for (AstUpload.Item it : p.getItems()) {
                        if (it.getStatus() == AstUpload.Item.Status.UPLOADING) {
                            p.cancel(it);
                        }
                    }
                    Color bg = p.bgRef();
                    // 文字墨 AA 4.5
                    assertContrast(p.nameInk(), bg, tn + " 名称文字");
                    assertContrast(p.captionInk(), bg, tn + " caption 文字（大小/百分比/等待/已取消/聚合）");
                    assertContrast(p.retryInk(), bg, tn + " 重试链接文字");
                    assertContrast(p.emptyInk(), bg, tn + " 空态提示文字");
                    assertContrast(p.xHoverInk(), bg, tn + " × 悬停墨");
                    // 图形墨 3.0
                    assertContrast(p.successInk(), bg, tn + " 成功图标", 3.0f);
                    assertContrast(p.dangerInk(), bg, tn + " 失败图标", 3.0f);
                    assertContrast(p.stripInk(), bg, tn + " 进度细条", 3.0f);
                    assertContrast(p.xInk(), bg, tn + " × 常态墨", 3.0f);
                    assertContrast(p.borderInk(), bg, tn + " 拖入描边", 3.0f);
                    // Wave3 ⑥ N1：拖落区常态 1px 外框（controlBorder token，1.4.11 ≥3:1）
                    assertContrast(theme().getControlBorder(), bg, tn + " 拖落区常态外框 (1.4.11)", 3.0f);
                    // 离屏烟雾：双主题渲染不崩（常态 / 拖入态 / 空态）
                    assert shot(p, 420, p.getPreferredSize().height) != null : tn + " 队列渲染";
                    p.setDragHover(true);
                    p.anim.setProgress(ANIM_DRAG, 1f);
                    assert shot(p, 420, p.getPreferredSize().height) != null : tn + " 拖入态渲染";
                    p.setDragHover(false);
                    AstUpload pe = new AstUpload();
                    assert shot(pe, 420, pe.getPreferredSize().height) != null : tn + " 空态渲染";
                }});
            }
        } finally {
            org.swelement.core.theme.ThemeManager.setCurrent(savedTheme);
        }
        assert savedTheme.equals(theme().getName()) : "自检后主题现场应恢复";

        // ---- ⑭ 选择路径端到端（真实窗口 + 真实 JFileChooser：用户实测「点按钮没反应」回归）----
        // 合成点击「选择文件」→ ActionListener 真实执行 → JFileChooser 模态对话框弹出
        // （后台扫描线程捕获并 dispose 解除模态阻塞——模态泵期间 EDT 仍派发事件）。
        // 证明按钮→监听器→选择器接线完好（空选集守卫在 ⑮，状态机在 ⑮⑯）。
        edtr(new Runnable() { public void run() {
            final AstUpload p = new AstUpload();
            final JFrame jf = new JFrame("AstUpload pick e2e self-check");
            final boolean[] chooserSeen = {false};
            try {
                jf.setSize(500, 300);
                jf.getContentPane().setLayout(null);
                p.setBounds(20, 20, 440, 200);
                jf.getContentPane().add(p);
                jf.setVisible(true);   // 层级 validate → doLayout → pickBtn 定界
                Thread closer = new Thread(new Runnable() { public void run() {
                    long deadline = System.currentTimeMillis() + 5000;
                    while (System.currentTimeMillis() < deadline) {
                        for (final Window w : Window.getWindows()) {
                            if (w instanceof javax.swing.JDialog && w.isVisible()
                                    && containsFileChooser(w)) {
                                chooserSeen[0] = true;
                                try {
                                    SwingUtilities.invokeAndWait(new Runnable() { public void run() { w.dispose(); }});
                                } catch (Exception ignore) {}
                                return;
                            }
                        }
                        try { Thread.sleep(25); } catch (InterruptedException ignore) { return; }
                    }
                }}, "astupload-chooser-closer");
                closer.start();
                final java.awt.Component pick = p.pickBtn;
                int px = pick.getWidth() / 2, py = pick.getHeight() / 2;
                long when = System.currentTimeMillis();
                pick.dispatchEvent(new MouseEvent(pick, MouseEvent.MOUSE_PRESSED, when, 0,
                        px, py, 1, false, MouseEvent.BUTTON1));
                pick.dispatchEvent(new MouseEvent(pick, MouseEvent.MOUSE_RELEASED, when, 0,
                        px, py, 1, false, MouseEvent.BUTTON1));
                try { closer.join(6000); } catch (InterruptedException ignore) {}
                assert chooserSeen[0] : "⑭ 点击「选择文件」应真实弹出 JFileChooser（选择路径接线）";
                assert p.getItems().isEmpty() : "⑭ 对话框被 dispose（DISAPPROVE）不入队";
            } finally {
                jf.dispose();
            }
        }});

        // ---- ⑮ choose 后处理入口：文件已选择 → 入队 → handler 推进全链 + 空选集守卫 ----
        final File fp = tempFile();
        edtr(new Runnable() { public void run() {
            AstUpload up = new AstUpload();
            final int[] uploads = {0};
            up.setUploadHandler(new AstUpload.UploadHandler() {
                /**
                 * 自检 ⑮ 即答式 handler：计数并回报 progress(40)/success（choose 入口全链断言）。
                 *
                 * @param item 条目（按名称分流时读取）
                 * @param cb 回报通道
                 */
                public void upload(AstUpload.Item item, AstUpload.Callback cb) {
                    uploads[0]++;
                    cb.progress(40);
                    cb.success();
                }
            });
            int rejected = up.enqueuePicked(new File[]{fp});
            assert rejected == 0 : "⑮ choose 入口：无超限拒绝";
            assert up.getItems().size() == 1 : "⑮ choose 入口：文件入队";
            assert up.getItems().get(0).getStatus() == AstUpload.Item.Status.SUCCESS
                    : "⑮ choose 入口：WAITING→UPLOADING→SUCCESS 全链推进, got "
                      + up.getItems().get(0).getStatus();
            assert uploads[0] == 1 : "⑮ choose 入口：handler 被调用（登记即 dispatch）";
            // 空选集守卫（approve 极端路径）：空数组/null 静默无操作——不得抛 IAE
            // 穿透 ActionListener（此前直接透传 addFiles 会被 EDT 派发吞掉）
            up.enqueuePicked(new File[0]);
            up.enqueuePicked(null);
            assert up.getItems().size() == 1 : "⑮ 空选集静默无操作（无入队、无 IAE）";
        }});

        // ---- ⑯ 拖拽路径状态机（importData + handler：drop → 入队 → UPLOADING → SUCCESS）----
        edtr(new Runnable() { public void run() {
            final File fd2 = tempFile("astup-drop-sm", ".pdf");
            final int[] uploads = {0};
            AstUpload pd = new AstUpload();
            pd.setUploadHandler(new AstUpload.UploadHandler() {
                /**
                 * 自检 ⑯ 即答式 handler：计数并回报成功（drop 路径状态机断言）。
                 *
                 * @param item 条目（未使用）
                 * @param cb 回报通道
                 */
                public void upload(AstUpload.Item item, AstUpload.Callback cb) {
                    uploads[0]++;
                    cb.success();
                }
            });
            Transferable fileList = new Transferable() {
                /**
                 * 自检 ⑯ 测试 Transferable：声明文件列表 flavor。
                 *
                 * @return 仅含 javaFileListFlavor
                 */
                public DataFlavor[] getTransferDataFlavors() {
                    return new DataFlavor[]{DataFlavor.javaFileListFlavor};
                }

                /**
                 * 自检 ⑯ 测试 Transferable：仅支持文件列表 flavor。
                 *
                 * @param flavor 待查询 flavor
                 * @return 为 javaFileListFlavor 时 true
                 */
                public boolean isDataFlavorSupported(DataFlavor flavor) {
                    return DataFlavor.javaFileListFlavor.equals(flavor);
                }

                /**
                 * 自检 ⑯ 测试 Transferable：返回单个测试文件。
                 *
                 * @param flavor 请求的 flavor
                 * @return 测试文件列表
                 */
                public Object getTransferData(DataFlavor flavor) {
                    return java.util.Arrays.asList((Object) fd2);
                }
            };
            assert pd.getTransferHandler().canImport(new TransferHandler.TransferSupport(pd, fileList))
                    : "⑯ 文件列表 flavor 可导入";
            assert pd.getTransferHandler().importData(new TransferHandler.TransferSupport(pd, fileList))
                    : "⑯ drop 导入成功";
            assert uploads[0] == 1 : "⑯ drop 即触发 handler（登记即 dispatch）";
            assert pd.getItems().size() == 1
                    && pd.getItems().get(0).getStatus() == AstUpload.Item.Status.SUCCESS
                    : "⑯ drop 路径状态机推进至 SUCCESS, got "
                      + (pd.getItems().isEmpty() ? "empty" : pd.getItems().get(0).getStatus());
        }});

        // ---- ⑰ FormValueProvider 契约（表单取值清偿）：入队名分号串 + setFormValue 待补文件名边界 ----
        edtr(new Runnable() { public void run() {
            AstUpload fvpUp = new AstUpload();
            assert fvpUp instanceof FormValueProvider : "AstUpload 应实现 FormValueProvider";
            FormValueProvider ufvp = (FormValueProvider) fvpUp;
            assert "".equals(ufvp.getFormValue()) : "空队列值应为空串";
            File n1 = tempFile("astup-fvp-a", ".pdf"), n2 = tempFile("astup-fvp-b", ".csv");
            fvpUp.addFiles(n1, n2);
            assert (n1.getName() + ";" + n2.getName()).equals(ufvp.getFormValue())
                    : "⑰ 已入队文件名应按入队序分号连接, got " + ufvp.getFormValue();
            // setFormValue：清空队列 + 记录待补文件名（仅表单回显，不重建队列条目——边界见 javadoc）
            ufvp.setFormValue("a.pdf;b.csv");
            assert fvpUp.getItems().isEmpty() : "⑰ setFormValue 应清空队列";
            assert "a.pdf;b.csv".equals(ufvp.getFormValue()) : "⑰ 待补文件名回显, got " + ufvp.getFormValue();
            // null / 空段：值为空串、队列仍空
            ufvp.setFormValue(null);
            assert fvpUp.getItems().isEmpty() && "".equals(ufvp.getFormValue()) : "⑰ null 值 → 空串";
            ufvp.setFormValue(";;");
            assert "".equals(ufvp.getFormValue()) : "⑰ 空段应跳过, got '" + ufvp.getFormValue() + "'";
            // 真实入队后回到真实队列口径（待补名被真实条目取代）
            ufvp.setFormValue("x.pdf;y.xlsx");
            fvpUp.addFiles(n1);
            assert n1.getName().equals(ufvp.getFormValue())
                    : "⑰ 入队后值应为真实文件名, got " + ufvp.getFormValue();
        }});

        // ---- ⑱ 队列摘要 API（getFileCount/getFailedCount/getFileNames）：表单摘要行/提交方消费口径 ----
        final File fq = tempFile();
        edtr(new Runnable() { public void run() {
            // 空队列：0/0/空列表；getFileNames 不可变快照
            AstUpload up = new AstUpload();
            assert up.getFileCount() == 0 && up.getFailedCount() == 0
                    : "⑱ 空队列计数 0/0, got " + up.getFileCount() + "/" + up.getFailedCount();
            assert up.getFileNames().isEmpty() : "⑱ 空队列名字列表为空";
            boolean ro18 = false;
            try { up.getFileNames().clear(); } catch (UnsupportedOperationException e) { ro18 = true; }
            assert ro18 : "⑱ getFileNames 必须不可变";

            // 非终态（无 handler 挂起 WAITING）全部计入；名字按入队序
            File f1 = tempFile(), f2 = tempFile();
            up.addFiles(f1, f2);
            assert up.getFileCount() == 2 : "⑱ 非终态条目计入计数, got " + up.getFileCount();
            assert up.getFailedCount() == 0 : "⑱ 无失败 0, got " + up.getFailedCount();
            assert up.getFileNames().equals(java.util.Arrays.asList(f1.getName(), f2.getName()))
                    : "⑱ 名字按入队序, got " + up.getFileNames();

            // 终态计入 + FAILED 恰计 + 移除/清终态后计数同步（拉取口径恒正确）
            AstUpload uf = new AstUpload();
            uf.setUploadHandler(new AstUpload.UploadHandler() {
                /**
                 * 自检 ⑱ 即答式 handler：.bad 失败、其余成功（队列摘要计数口径断言）。
                 *
                 * @param item 条目（读取名称分流）
                 * @param cb 回报通道
                 */
                public void upload(AstUpload.Item item, AstUpload.Callback cb) {
                    if (item.getName().endsWith(".bad")) cb.failure("x"); else cb.success();
                }
            });
            File g1 = tempFile(".bad"), g2 = tempFile(".pdf"), g3 = tempFile(".dat");
            uf.addFiles(g1, g2, g3);
            assert uf.getFileCount() == 3 : "⑱ 终态条目同样计入, got " + uf.getFileCount();
            assert uf.getFailedCount() == 1 : "⑱ 恰计 1 笔 FAILED, got " + uf.getFailedCount();
            assert uf.getFileNames().size() == 3 : "⑱ 名字列表与队列同长";
            for (AstUpload.Item it : uf.getItems()) {
                if (it.getStatus() == AstUpload.Item.Status.FAILED) uf.remove(it);
            }
            assert uf.getFileCount() == 2 && uf.getFailedCount() == 0
                    : "⑱ 移除失败行后计数同步, got " + uf.getFileCount() + "/" + uf.getFailedCount();
            uf.clearFinished();
            assert uf.getFileCount() == 0 && uf.getFileNames().isEmpty()
                    : "⑱ clearFinished 后归零, got " + uf.getFileCount();

            // 文件名含分号：getFormValue 分号串切分有损，getFileNames 无损承载（边界闭合）
            File s1 = tempFile("astup-semi-a;b", ".pdf"), s2 = tempFile("astup-semi-b", ".csv");
            AstUpload us = new AstUpload();
            us.addFiles(s1, s2);
            assert us.getFileNames().equals(java.util.Arrays.asList(s1.getName(), s2.getName()))
                    : "⑱ 含分号名列表无损往返, got " + us.getFileNames();
            assert us.getFormValue().split(";").length > us.getFileNames().size()
                    : "⑱ 前置：分号串按分号切分确实有损（段数膨胀）——列表口径的必要性实证";

            // 待补文件名分支：与 getFormValue 同源（记录序返回），不计入队列计数
            AstUpload upn = new AstUpload();
            upn.setFormValue("a.pdf;b.csv");
            assert upn.getFileNames().equals(java.util.Arrays.asList("a.pdf", "b.csv"))
                    : "⑱ 待补名同源口径（getFormValue 同源返回列表）, got " + upn.getFileNames();
            assert upn.getFileCount() == 0 && upn.getFailedCount() == 0
                    : "⑱ 待补名不计入队列计数（仅表单值回显）";
            upn.addFiles(fq);
            assert upn.getFileCount() == 1 && upn.getFileNames().equals(
                    java.util.Collections.singletonList(fq.getName()))
                    : "⑱ 真实入队后回到真实队列口径";
        }});

        // ---- ⑲ W13-T4 ①：onRemoved 移除通知（推翻「移除不是状态变化不触发」裁定）——按钮 × / 程序 remove 双路回调 ----
        edtr(new Runnable() { public void run() {
            AstUpload up = new AstUpload();
            final List<String> removed = new ArrayList<String>();
            final int[] changed = {0};
            up.addListener(new AstUpload.Listener() {
                /**
                 * 自检 ⑲ 探针：计数 onChanged（移除不得触发——通知只走 onRemoved）。
                 *
                 * @param item 变化后的条目
                 */
                public void onChanged(AstUpload.Item item) { changed[0]++; }
            });
            final AstUpload.Listener rl = new AstUpload.Listener() {
                /**
                 * 自检 ⑲ 探针：记录移除通知序列（onChanged 不关心）。
                 *
                 * @param item 变化后的条目
                 */
                public void onChanged(AstUpload.Item item) { /* 本探针只关注移除 */ }

                /**
                 * 自检 ⑲ 探针：记录被移除条目名（双路回调断言）。
                 *
                 * @param item 被移除的条目
                 */
                public void onRemoved(AstUpload.Item item) { removed.add(item.getName()); }
            };
            up.addRemoveListener(rl);
            File fr = tempFile("astup-rm-a", ".pdf");
            up.addFiles(fr);   // 无 handler → WAITING
            assert removed.isEmpty() : "登记（非移除）不触发 onRemoved";

            // 程序路：remove(Item) → onRemoved 恰一次（onChanged 以移除前基线断言无增量——
            // 登记本身的 WAITING 通知先入基线）
            AstUpload.Item it = up.getItems().get(0);
            int changedBefore = changed[0];
            up.remove(it);
            assert removed.size() == 1 && fr.getName().equals(removed.get(0))
                    : "程序 remove(Item) 触发 onRemoved, got " + removed;
            assert changed[0] == changedBefore
                    : "移除不触发 onChanged（通知只走 onRemoved 注册口）, got "
                      + changed[0] + " vs " + changedBefore;
            assert up.getItems().isEmpty() : "条目确已移除";

            // 按钮路：行内 × 点击（hover 后 close 绘制登记，MOUSE_PRESSED 直派）→ onRemoved
            up.addFiles(fr);
            assert up.getItems().size() == 1 : "前置：重新入队";
            shot(up, 420, up.getPreferredSize().height);
            RowGeom g19 = up.paintedRows().get(0);
            up.dispatchEvent(new MouseEvent(up, MouseEvent.MOUSE_MOVED, 0L, 0,
                    g19.name.x + 10, g19.name.y + g19.name.height / 2, 0, false));
            shot(up, 420, up.getPreferredSize().height);
            RowGeom g19b = up.paintedRows().get(0);
            assert g19b.close != null : "前置：hover 后 × 绘制登记";
            changedBefore = changed[0];
            up.dispatchEvent(new MouseEvent(up, MouseEvent.MOUSE_PRESSED, 0L, 0,
                    g19b.close.x + g19b.close.width / 2,
                    g19b.close.y + g19b.close.height / 2, 0, false));
            assert removed.size() == 2 && fr.getName().equals(removed.get(1))
                    : "按钮 × 移除触发 onRemoved（与程序 remove 双路同源）, got " + removed;
            assert changed[0] == changedBefore : "双路移除均不触发 onChanged";
            assert up.getItems().isEmpty() : "按钮路确已移除";

            // 静默路径不通知：UPLOADING remove 被拒 → 无 onRemoved
            final List<String> removed19 = new ArrayList<String>();
            AstUpload ur19 = new AstUpload();
            ur19.setUploadHandler(new AstUpload.UploadHandler() {
                /**
                 * 自检 ⑲ handler：扣下通道不回报（制造 UPLOADING 挂起）。
                 *
                 * @param item 条目（未使用）
                 * @param cb 回报通道
                 */
                public void upload(AstUpload.Item item, AstUpload.Callback cb) { /* 挂起 */ }
            });
            final AstUpload.Listener rl19 = new AstUpload.Listener() {
                /**
                 * 自检 ⑲ 探针：记录静默路径是否误通知。
                 *
                 * @param item 变化后的条目（未使用）
                 */
                public void onChanged(AstUpload.Item item) { /* 未使用 */ }

                /**
                 * 自检 ⑲ 探针：记录误通知（应为空）。
                 *
                 * @param item 被移除的条目
                 */
                public void onRemoved(AstUpload.Item item) { removed19.add(item.getName()); }
            };
            ur19.addRemoveListener(rl19);
            ur19.addFiles(tempFile("astup-rm-up", ".pdf"));
            ur19.remove(ur19.getItems().get(0));   // UPLOADING 不可移除——静默
            assert removed19.isEmpty() && ur19.getItems().size() == 1
                    : "UPLOADING remove 静默且不通知 onRemoved";

            // 摘除监听器后再移除：静默（removeRemoveListener 伴随口）
            up.addFiles(fr);
            AstUpload.Item keep = up.getItems().get(0);
            up.removeRemoveListener(rl);
            up.remove(keep);
            assert removed.size() == 2 : "removeRemoveListener 后不再通知, got " + removed;
            assert up.getItems().isEmpty() : "移除本身照常生效";

            // null 宽容（存量口径：ListenerList.add 忽略 null）
            up.addRemoveListener(null);
            up.removeRemoveListener(null);
        }});

        // ---- ⑳ W13-T4 ②：RejectReason 拒绝归因三路径（addFiles 超限/acceptFilter 滤除/对话框+拖入同源） ----
        edtr(new Runnable() { public void run() {
            // 路径 1：addFiles 超限 → OVER_LIMIT（既有返回值口径不变）
            AstUpload up = new AstUpload();
            up.setLimit(1);
            final List<File> rejFiles = new ArrayList<File>();
            final List<AstUpload.RejectReason> rejReasons = new ArrayList<AstUpload.RejectReason>();
            final java.util.function.BiConsumer<File, AstUpload.RejectReason> probe =
                    new java.util.function.BiConsumer<File, AstUpload.RejectReason>() {
                        /**
                         * 自检 ⑳ 探针：记录超限拒绝归因（文件引用 + 原因枚举）。
                         *
                         * @param f 被拒文件
                         * @param r 拒绝原因
                         */
                        public void accept(File f, AstUpload.RejectReason r) {
                            rejFiles.add(f);
                            rejReasons.add(r);
                        }
                    };
            up.addRejectListener(probe);
            File ra = tempFile("astup-rej-a", ".pdf"), rb = tempFile("astup-rej-b", ".pdf");
            assert up.addFiles(ra, rb) == 1 : "前置：第 2 笔超限被拒（返回值口径不变）";
            assert rejFiles.size() == 1 && rejFiles.get(0) == rb
                    : "超限回调恰一次且归因第 2 笔, got " + rejFiles;
            assert rejReasons.size() == 1 && rejReasons.get(0) == AstUpload.RejectReason.OVER_LIMIT
                    : "超限归因 OVER_LIMIT, got " + rejReasons;
            assert up.getItems().size() == 1 : "入队文件不受拒绝回调影响";

            // 路径 2：acceptFilter 滤除 → FILTERED_OUT（既有「滤除忽略/不算拒绝数」口径不变）
            AstUpload upf = new AstUpload();
            upf.setAcceptFilter(new FileFilter() {
                /**
                 * 自检 ⑳ 过滤器：仅放行 .pdf（滤除归因断言）。
                 *
                 * @param pathname 待判定文件
                 * @return 名称以 .pdf 结尾时 true
                 */
                public boolean accept(File pathname) { return pathname.getName().endsWith(".pdf"); }
            });
            final List<File> fFiles = new ArrayList<File>();
            final List<AstUpload.RejectReason> fReasons = new ArrayList<AstUpload.RejectReason>();
            final java.util.function.BiConsumer<File, AstUpload.RejectReason> fProbe =
                    new java.util.function.BiConsumer<File, AstUpload.RejectReason>() {
                        /**
                         * 自检 ⑳ 探针：记录滤除归因。
                         *
                         * @param f 被滤除文件
                         * @param r 拒绝原因
                         */
                        public void accept(File f, AstUpload.RejectReason r) {
                            fFiles.add(f);
                            fReasons.add(r);
                        }
                    };
            upf.addRejectListener(fProbe);
            File fp = tempFile("astup-rej-p", ".pdf"), ft = tempFile("astup-rej-t", ".txt");
            assert upf.addFiles(fp, ft) == 0 : "滤除不算拒绝数（口径不变）";
            assert fFiles.size() == 1 && fFiles.get(0) == ft
                    : "滤除回调恰一次且归因 txt, got " + fFiles;
            assert fReasons.size() == 1 && fReasons.get(0) == AstUpload.RejectReason.FILTERED_OUT
                    : "滤除归因 FILTERED_OUT, got " + fReasons;
            assert upf.getItems().size() == 1 : "放行文件照常入队";

            // 路径 3a：对话框路径（enqueuePicked 统一走 addFiles——回调同源）
            final List<File> dFiles = new ArrayList<File>();
            final List<AstUpload.RejectReason> dReasons = new ArrayList<AstUpload.RejectReason>();
            AstUpload upd = new AstUpload();
            upd.setAcceptFilter(new FileFilter() {
                /**
                 * 自检 ⑳ 过滤器：仅放行 .pdf（对话框/拖入路径同口径）。
                 *
                 * @param pathname 待判定文件
                 * @return 名称以 .pdf 结尾时 true
                 */
                public boolean accept(File pathname) { return pathname.getName().endsWith(".pdf"); }
            });
            final java.util.function.BiConsumer<File, AstUpload.RejectReason> dProbe =
                    new java.util.function.BiConsumer<File, AstUpload.RejectReason>() {
                        /**
                         * 自检 ⑳ 探针：记录对话框/拖入路径拒绝归因。
                         *
                         * @param f 被拒文件
                         * @param r 拒绝原因
                         */
                        public void accept(File f, AstUpload.RejectReason r) {
                            dFiles.add(f);
                            dReasons.add(r);
                        }
                    };
            upd.addRejectListener(dProbe);
            assert upd.enqueuePicked(new File[]{fp, ft}) == 0 : "对话框路径滤除不算拒绝数";
            assert dFiles.size() == 1 && dFiles.get(0) == ft
                    && dReasons.get(0) == AstUpload.RejectReason.FILTERED_OUT
                    : "对话框路径滤除回调同源, got " + dFiles;
            assert upd.getItems().size() == 1 : "对话框路径放行文件入队";

            // 路径 3b：拖入路径（importData → addFiles 同源回调）
            Transferable dropList = new Transferable() {
                /**
                 * 自检 ⑳ 测试 Transferable：声明文件列表 flavor。
                 *
                 * @return 仅含 javaFileListFlavor
                 */
                public DataFlavor[] getTransferDataFlavors() {
                    return new DataFlavor[]{DataFlavor.javaFileListFlavor};
                }

                /**
                 * 自检 ⑳ 测试 Transferable：仅支持文件列表 flavor。
                 *
                 * @param flavor 待查询 flavor
                 * @return 为 javaFileListFlavor 时 true
                 */
                public boolean isDataFlavorSupported(DataFlavor flavor) {
                    return DataFlavor.javaFileListFlavor.equals(flavor);
                }

                /**
                 * 自检 ⑳ 测试 Transferable：txt+pdf 两文件（txt 应被滤除并回调）。
                 *
                 * @param flavor 请求的 flavor
                 * @return 测试文件列表
                 */
                public Object getTransferData(DataFlavor flavor) {
                    return java.util.Arrays.asList(ft, fp);
                }
            };
            assert upd.getTransferHandler().importData(
                    new TransferHandler.TransferSupport(upd, dropList)) : "drop 导入成功";
            assert dFiles.size() == 2 && dFiles.get(1) == ft
                    : "拖入路径滤除回调同源, got " + dFiles;
            assert upd.getItems().size() == 2 : "拖入路径放行文件入队（对话框 1 + 拖入 1）";

            // 拖入超限路径：limit=1 已满，drop 两笔 → OVER_LIMIT×2（importData 返回值口径不变）
            AstUpload upl = new AstUpload();
            upl.setLimit(1);
            final List<File> lFiles = new ArrayList<File>();
            final List<AstUpload.RejectReason> lReasons = new ArrayList<AstUpload.RejectReason>();
            final java.util.function.BiConsumer<File, AstUpload.RejectReason> lProbe =
                    new java.util.function.BiConsumer<File, AstUpload.RejectReason>() {
                        /**
                         * 自检 ⑳ 探针：记录拖入超限归因。
                         *
                         * @param f 被拒文件
                         * @param r 拒绝原因
                         */
                        public void accept(File f, AstUpload.RejectReason r) {
                            lFiles.add(f);
                            lReasons.add(r);
                        }
                    };
            upl.addRejectListener(lProbe);
            upl.addFiles(ra);   // 占满限额
            Transferable overList = new Transferable() {
                /**
                 * 自检 ⑳ 测试 Transferable：声明文件列表 flavor。
                 *
                 * @return 仅含 javaFileListFlavor
                 */
                public DataFlavor[] getTransferDataFlavors() {
                    return new DataFlavor[]{DataFlavor.javaFileListFlavor};
                }

                /**
                 * 自检 ⑳ 测试 Transferable：仅支持文件列表 flavor。
                 *
                 * @param flavor 待查询 flavor
                 * @return 为 javaFileListFlavor 时 true
                 */
                public boolean isDataFlavorSupported(DataFlavor flavor) {
                    return DataFlavor.javaFileListFlavor.equals(flavor);
                }

                /**
                 * 自检 ⑳ 测试 Transferable：两笔均超限的文件列表。
                 *
                 * @param flavor 请求的 flavor
                 * @return 测试文件列表
                 */
                public Object getTransferData(DataFlavor flavor) {
                    return java.util.Arrays.asList(rb, ra);
                }
            };
            assert upl.getTransferHandler().importData(
                    new TransferHandler.TransferSupport(upl, overList)) : "drop 导入返回 true（口径不变）";
            assert lFiles.equals(java.util.Arrays.asList(rb, ra))
                    && lReasons.size() == 2
                    && lReasons.get(0) == AstUpload.RejectReason.OVER_LIMIT
                    && lReasons.get(1) == AstUpload.RejectReason.OVER_LIMIT
                    : "拖入超限逐笔 OVER_LIMIT 回调, got " + lFiles + "/" + lReasons;
            assert upl.getItems().size() == 1 : "超限 drop 不入队";

            // 摘除监听器 + null 宽容（存量口径：ListenerList.add 忽略 null）
            up.removeRejectListener(probe);
            up.addRejectListener(null);
            up.removeRejectListener(null);
            File rc = tempFile("astup-rej-c", ".pdf");
            assert up.addFiles(rc) == 1 : "摘除后超限拒绝照常（返回值口径不变）";
            assert rejFiles.size() == 1 : "removeRejectListener 后不再通知";
        }});

        // ---- ㉑ W13-T4 ③：addUploadedItem 合成回显（程序回显口——「不伪造」裁定收窄例外）----
        edtr(new Runnable() { public void run() {
            AstUpload up = new AstUpload();
            final int[] changed = {0};
            final int[] uploads = {0};
            up.addListener(new AstUpload.Listener() {
                /**
                 * 自检 ㉑ 探针：计数 onChanged（合成回显不得触发——绕过 dispatch 裁定钉）。
                 *
                 * @param item 变化后的条目
                 */
                public void onChanged(AstUpload.Item item) { changed[0]++; }
            });
            up.setUploadHandler(new AstUpload.UploadHandler() {
                /**
                 * 自检 ㉑ handler：计数传输触发并即答成功（合成回显不得触发——无传输语义）。
                 *
                 * @param item 条目（未使用）
                 * @param cb 回报通道
                 */
                public void upload(AstUpload.Item item, AstUpload.Callback cb) {
                    uploads[0]++;
                    cb.success();
                }
            });
            up.addUploadedItem("已上传回显.pdf", 2048);
            assert up.getItems().size() == 1 : "合成条目登记";
            AstUpload.Item it = up.getItems().get(0);
            assert "已上传回显.pdf".equals(it.getName()) : "名称定格自入参, got " + it.getName();
            assert it.getSize() == 2048 : "大小定格自入参, got " + it.getSize();
            assert it.getStatus() == AstUpload.Item.Status.SUCCESS
                    : "合成条目直接 SUCCESS 终态, got " + it.getStatus();
            assert it.getPct() == 100 : "pct 定格 100";
            assert changed[0] == 0
                    : "合成回显绕过 dispatch——不触发 onChanged（W13-T4 裁定钉）, got " + changed[0];
            assert uploads[0] == 0 : "合成回显不触发 handler（无传输语义）";
            // 表单/摘要口径联动
            assert "已上传回显.pdf".equals(up.getFormValue()) : "合成条目计入表单值";
            assert up.getFileCount() == 1 && up.getFailedCount() == 0
                    : "队列摘要计入 SUCCESS 合成条目";
            assert up.clearBtn.isEnabled() : "合成 SUCCESS 为终态——syncHeader 后清除按钮可用";
            // 与真实入队共存：入队序保持、真实条目照常全链推进
            File mix = tempFile("astup-echo-mix", ".pdf");
            up.addFiles(mix);
            assert up.getItems().size() == 2
                    && "已上传回显.pdf".equals(up.getItems().get(0).getName())
                    && mix.getName().equals(up.getItems().get(1).getName())
                    : "合成条目与真实条目共存且入队序保持";
            assert up.getItems().get(1).getStatus() == AstUpload.Item.Status.SUCCESS
                    : "真实条目照常全链推进（合成不干扰状态机）";
            // 终态同口径：clearFinished 可清
            up.clearFinished();
            assert up.getItems().isEmpty() : "合成 SUCCESS 条目可经 clearFinished 清除";
            // 守卫：null/空名/负 size IAE；拒绝不产生条目
            boolean threw21 = false;
            try { up.addUploadedItem(null, 1); } catch (IllegalArgumentException e) { threw21 = true; }
            assert threw21 : "null 名 IAE";
            threw21 = false;
            try { up.addUploadedItem("", 1); } catch (IllegalArgumentException e) { threw21 = true; }
            assert threw21 : "空名 IAE";
            threw21 = false;
            try { up.addUploadedItem("x.pdf", -1); } catch (IllegalArgumentException e) { threw21 = true; }
            assert threw21 : "负 size IAE";
            assert up.getItems().isEmpty() : "守卫拒绝不产生条目";
        }});

        // ---- ㉒ W13-T4 ④：setEnabled 级联（pickBtn/clearBtn/拖入同禁——syncHeader 写回后仍禁）----
        edtr(new Runnable() { public void run() {
            AstUpload up = new AstUpload();
            File fe22 = tempFile("astup-en-a", ".pdf");
            up.addUploadedItem("已上传.pdf", 1);   // 终态 → clearBtn 前置可用
            assert up.pickBtn.isEnabled() && up.clearBtn.isEnabled() : "前置：两按钮可用";
            up.setEnabled(false);
            assert !up.isEnabled() : "组件整体禁用";
            assert !up.pickBtn.isEnabled() : "pickBtn 级联禁用";
            assert !up.clearBtn.isEnabled() : "clearBtn 级联禁用（有终态条目也禁）";
            // syncHeader 写回后仍禁（enabled 门）：队列变化触发写回
            up.addFiles(fe22);   // WAITING 入队 → syncHeader 重算 clearBtn 可用性
            assert !up.clearBtn.isEnabled() : "syncHeader 写回以 enabled 为门——禁用下不复活";
            up.clearFinished();  // 清终态 → syncHeader 再写回
            assert !up.clearBtn.isEnabled() : "clearFinished 写回后仍禁";
            // 拖入禁：importData 拒绝 + 高亮不点亮（canImport 与启用无关——flavor 判定）
            Transferable tl22 = new Transferable() {
                /**
                 * 自检 ㉒ 测试 Transferable：声明文件列表 flavor。
                 *
                 * @return 仅含 javaFileListFlavor
                 */
                public DataFlavor[] getTransferDataFlavors() {
                    return new DataFlavor[]{DataFlavor.javaFileListFlavor};
                }

                /**
                 * 自检 ㉒ 测试 Transferable：仅支持文件列表 flavor。
                 *
                 * @param flavor 待查询 flavor
                 * @return 为 javaFileListFlavor 时 true
                 */
                public boolean isDataFlavorSupported(DataFlavor flavor) {
                    return DataFlavor.javaFileListFlavor.equals(flavor);
                }

                /**
                 * 自检 ㉒ 测试 Transferable：单个测试文件（禁用/恢复两态共用）。
                 *
                 * @param flavor 请求的 flavor
                 * @return 测试文件列表
                 */
                public Object getTransferData(DataFlavor flavor) {
                    return java.util.Arrays.asList(fe22);
                }
            };
            TransferHandler.TransferSupport ts22 = new TransferHandler.TransferSupport(up, tl22);
            assert up.getTransferHandler().canImport(ts22) : "canImport 与启用态无关（flavor 判定）";
            int before22 = up.getItems().size();
            assert !up.getTransferHandler().importData(ts22) : "禁用拖入拒绝导入";
            assert up.getItems().size() == before22 : "禁用拖入不入队";
            up.setDragHover(true);
            assert !up.dragHover : "禁用拖入高亮不点亮";
            // 恢复：按钮按队列状态复位（语义复位非无条件复活）
            up.setEnabled(true);
            assert up.isEnabled() && up.pickBtn.isEnabled() : "恢复后 pickBtn 可用";
            assert !up.clearBtn.isEnabled() : "恢复后无终态条目——clearBtn 仍禁";
            up.addUploadedItem("再回显.pdf", 1);
            assert up.clearBtn.isEnabled() : "恢复后再有终态条目——clearBtn 可用";
            // 恢复后拖入照常
            int beforeRestore = up.getItems().size();
            assert up.getTransferHandler().importData(ts22) : "恢复后拖入照常";
            assert up.getItems().size() == beforeRestore + 1 : "恢复后拖入入队";
        }});

        System.out.println("AstUpload self-check OK");
    }

    /** ⑭ 探针辅助：窗口组件树内是否含 JFileChooser（locale 无关的 chooser 识别）。 */
    private static boolean containsFileChooser(Window w) {
        java.util.Queue<Container> q = new java.util.LinkedList<Container>();
        q.add(w);
        while (!q.isEmpty()) {
            Container c = q.poll();
            if (c instanceof JFileChooser) return true;
            for (int i = 0; i < c.getComponentCount(); i++) {
                Component ch = c.getComponent(i);
                if (ch instanceof JFileChooser) return true;
                if (ch instanceof Container) q.add((Container) ch);
            }
        }
        return false;
    }

    /**
     * 自检入口。
     *
     * @param args 命令行参数（未使用）
     */
    public static void main(String[] args) {
        new AstUpload().selfCheck();
    }
}
