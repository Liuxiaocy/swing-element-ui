package org.swelement.ui;

import org.swelement.framework.AstDisplayComponent;

import javax.swing.SwingUtilities;
import java.awt.Graphics;
import java.io.File;
import java.io.FileFilter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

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
 * <p><b>限额与过滤</b>：{@link #setLimit}（0 = 无限制，默认）超限追加被拒——拒绝数由
 * {@link #addFiles} 返回（spec §7-3「返回被拒数」条款，故 addFiles 返回 int 而非 void）；
 * {@link #setAcceptFilter} 对选择/拖入/编程式追加统一生效，被滤除的忽略。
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
 * 文案（"选择文件"/"清除已完成"/"等待"/"已取消"等）本轮中文直写（Ruling-1 先例，
 * i18n 迁移随后续批次）。
 */
public class AstUpload extends AstDisplayComponent {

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
     * 状态变更通知（EDT）。登记（WAITING）、每次状态转移与进度变化各触发一次；
     * remove/clearFinished（列表成员变化，非状态变化）不触发。
     */
    public interface Listener {
        /**
         * 条目状态变化。
         *
         * @param item 变化后的条目（业务只读）
         */
        void onChanged(Item item);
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

        @Override
        public String toString() {
            return "Item[" + name + " " + status + " pct=" + pct
                    + (reason != null ? " reason=" + reason : "") + "]";
        }
    }

    // ==================== 状态域 ====================

    /** 队列（只在 EDT 上变异；getItems 返回快照）。 */
    private final List<Item> items = new ArrayList<Item>();
    /** 状态监听器（fire 时拷贝快照，允许监听器内再操作队列）。 */
    private final List<Listener> listeners = new ArrayList<Listener>();
    /** 传输执行者；null = 暂停（WAITING 条目挂起，置回非 null 时统一 dispatch）。 */
    private UploadHandler handler;
    /** 队列上限；0 = 无限制（默认）。 */
    private int limit;
    /** 文件过滤器（选择/拖入/编程式统一生效；null = 不过滤）。volatile：回调线程可能读。 */
    private volatile FileFilter acceptFilterRef;

    /** 创建空上传面板（无 handler——登记条目挂起 WAITING，setUploadHandler 后恢复）。 */
    public AstUpload() {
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
            // 恢复：逐条 dispatch 挂起的 WAITING（handler 即答式回调会改状态但不增删
            // 列表；按下标扫描 + dispatch 内部守卫足够）
            for (int i = 0; i < items.size(); i++) {
                dispatch(items.get(i));
            }
        }
        repaint();
    }

    /**
     * 追加文件入队并逐条触发传输。
     * <p>守卫口径：入参<b>全部</b>为 null/不存在/非普通文件（目录）→
     * {@code IllegalArgumentException}（消息附非法数量）；<b>部分</b>非法 → 非法项跳过、
     * 合法子集追加（不抛）。acceptFilter 对本入口同样生效（选择/拖入/编程式统一过滤），
     * 被滤除的忽略。超出 {@link #getLimit()} 的合法文件被拒。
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
                continue;   // 被滤除的忽略（不算拒绝数）
            }
            if (limit > 0 && items.size() >= limit) {
                rejected++;   // 超限被拒（spec §7-3：返回被拒数）
                continue;
            }
            Item it = new Item(f);
            items.add(it);
            fireChanged(it);   // 登记即通知（WAITING）
            dispatch(it);      // 即加即触发（handler 为 null 时挂起 WAITING）
        }
        repaint();
        revalidate();
        return rejected;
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
        fireChanged(it);
        dispatch(it);   // 再 dispatch（handler 为 null 时挂回 WAITING）
        repaint();
    }

    /**
     * 移除条目：仅非 UPLOADING 态可移除（上传中不可移除——spec §5）；UPLOADING
     * 或已移除条目静默忽略。移除不是状态变化，不触发 {@link Listener}。
     *
     * @param it 目标条目
     */
    public void remove(Item it) {
        if (it == null || !items.contains(it) || it.status == Item.Status.UPLOADING) {
            return;   // 上传中不可移除（spec §5），非法静默
        }
        items.remove(it);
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
     * @return 队列条目不可变快照（下游修改抛 UnsupportedOperationException）
     */
    public List<Item> getItems() {
        return Collections.unmodifiableList(new ArrayList<Item>(items));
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
            @Override
            public void progress(int pct) {
                converge(new Runnable() { public void run() { applyProgress(it, pct); } });
            }

            @Override
            public void success() {
                converge(new Runnable() { public void run() { applySuccess(it); } });
            }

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
        repaint();
    }

    /** 通知监听器（快照迭代——监听器内允许再操作队列）。 */
    private void fireChanged(Item it) {
        for (Listener l : listeners.toArray(new Listener[listeners.size()])) {
            l.onChanged(it);
        }
    }

    // ==================== 绘制（T1 占位：T2 补齐自绘渲染） ====================

    @Override
    protected void paintComponent(Graphics g) {
        // T2：头部带 + 队列行 + 空态自绘渲染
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
        return tempFile(".tmp");
    }

    /** 创建指定后缀的清理挂号临时文件（自检用：acceptFilter 按扩展名过滤场景）。 */
    private static File tempFile(String suffix) {
        try {
            File f = File.createTempFile("astupload-selfcheck-", suffix);
            f.deleteOnExit();
            return f;
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * 自检（T1：spec §7-1/2/3——状态机全链/终态封印/转换规则/EDT 收敛/IAE/limit/
     * clearFinished；T2 追加 §7-4/5/6/7 渲染与交互域）。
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
                public boolean accept(File pathname) { return pathname.getName().endsWith(".pdf"); }
            });
            File pdf = tempFile(".pdf"), txt = tempFile();
            assert upf.addFiles(pdf, txt) == 0 : "滤除不算拒绝数";
            assert upf.getItems().size() == 1 : "仅 pdf 入队, got " + upf.getItems().size();

            // clearFinished 只清终态（SUCCESS/FAILED/CANCELED 清，WAITING 保留）
            AstUpload upc = new AstUpload();   // 无 handler：f1 挂起 WAITING
            upc.addFiles(f1);
            upc.setUploadHandler(new AstUpload.UploadHandler() {
                public void upload(AstUpload.Item item, AstUpload.Callback cb) { cb.success(); }
            });
            upc.addFiles(f2);   // → SUCCESS
            upc.setUploadHandler(new AstUpload.UploadHandler() {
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
                public void onChanged(AstUpload.Item item) {
                    seen.add(item.getStatus());
                    if (!SwingUtilities.isEventDispatchThread()) {
                        allOnEdt[0] = false;   // 同步链必须全程 EDT（即答式在调用线程直行）
                    }
                }
            });
            up.setUploadHandler(new AstUpload.UploadHandler() {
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
            final AstUpload.Item[] fitem = {null};
            AstUpload uf = new AstUpload();
            uf.setUploadHandler(new AstUpload.UploadHandler() {
                public void upload(AstUpload.Item item, AstUpload.Callback cb) {
                    cb.progress(10);
                    cb.failure("磁盘已满");
                }
            });
            uf.addFiles(fa);
            fitem[0] = uf.getItems().get(0);
            assert fitem[0].getStatus() == AstUpload.Item.Status.FAILED
                    : "失败链终态 FAILED, got " + fitem[0].getStatus();
            assert "磁盘已满".equals(fitem[0].getReason()) : "失败原因回报, got " + fitem[0].getReason();
            assert fitem[0].getPct() == 10 : "失败时 pct 定格最后进度, got " + fitem[0].getPct();
        }});

        // ---- ⑷ 终态封印：SUCCESS 后迟到 progress/failure/success 一律忽略（spec §7-1）----
        final File fb = tempFile();
        edtr(new Runnable() { public void run() {
            final AstUpload.Callback[] late = {null};
            final int[] fired = {0};
            AstUpload up = new AstUpload();
            up.addListener(new AstUpload.Listener() {
                public void onChanged(AstUpload.Item item) { fired[0]++; }
            });
            up.setUploadHandler(new AstUpload.UploadHandler() {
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
                public void onChanged(AstUpload.Item item) {
                    synchronized (edtFlags) {
                        edtFlags.add(SwingUtilities.isEventDispatchThread());
                    }
                }
            });
            up.setUploadHandler(new AstUpload.UploadHandler() {
                public void upload(AstUpload.Item item, AstUpload.Callback cb) {
                    cap[0] = cb;   // 扣下通道，交由后台线程回报
                }
            });
            up.addFiles(fd);
            bgItem[0] = up.getItems().get(0);
            final AstUpload.Callback cb = cap[0];
            new Thread(new Runnable() {
                public void run() {
                    cb.progress(50);
                    cb.success();
                }
            }, "astupload-selfcheck-bg").start();
        }});
        try {
            awaitTrue("后台回调收敛至 SUCCESS", 5000, new java.util.concurrent.Callable<Boolean>() {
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
                public void upload(AstUpload.Item item, AstUpload.Callback cb) { cb.success(); }
            });
            assert up.getItems().get(0).getStatus() == AstUpload.Item.Status.SUCCESS
                    && up.getItems().get(1).getStatus() == AstUpload.Item.Status.SUCCESS
                    : "置回 handler：全部 WAITING 恢复 dispatch";
        }});

        System.out.println("AstUpload self-check OK");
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
