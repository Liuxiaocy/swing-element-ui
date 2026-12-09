package org.swelement.ui;

import org.swelement.core.AstLog;
import org.swelement.core.ListenerList;
import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.util.AstMessages;
import org.swelement.framework.util.AwaitUtil;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Image 图片预览（F6 · 2026-10-26）——Element el-image 对齐。缩略图常态 + 点击弹全屏预览
 * （滚轮缩放 / 拖拽平移 / ←→ 旋转 / Esc 关闭）。查看逻辑（2026-12-06 优化）：右上角
 * 关闭钮 + 点击图外背景关闭（位移 <4px 判点击，与拖拽平移区分）；多图模式增左右翻页
 * 箭头与底部计数条（←→ 键同源 previewStep）。
 *
 * <pre>
 * AstImage img = new AstImage(icon, 120, 80);   // 缩略图 120×80
 * panel.add(img);                                // 点击即全屏预览
 * </pre>
 *
 * <p>W15-T2 扩展：{@link #setSource(URL)} 异步加载状态机（后台线程只跑
 * {@code ImageIO.read}，回填全经 EDT 路由；慢源结果按取数代次丢弃——W12-T2
 * AutoComplete 先例）；{@link #setErrorPlaceholder(Icon)} 失败占位；
 * {@link #addLoadListener(Consumer)} LOADING/LOADED/FAILED 三态回调（强引用，开发规范 §8.1）；
 * {@link #setPreviewEnabled(boolean)} 预览开关（默认 true 零变化）；
 * {@link #setPreviewImages(List, int)} 多图预览通道（←→ 步进换图）。</p>
 */
public class AstImage extends AstAbstractComponent {
    /** 日志记录器（开发规范 §10）。 */
    private static final AstLog.Logger LOG = AstLog.get(AstImage.class);

    /**
     * 异步加载状态（W15-T2 三态）：构造即同步给图故初始 {@link #LOADED}；
     * {@link #setSource(URL)} 进入 {@link #LOADING}，成功回填落 {@link #LOADED}、
     * 失败（读异常或无可用解码器）落 {@link #FAILED}。
     */
    public enum LoadState { LOADING, LOADED, FAILED }

    /** 原始图（Icon/Image）。W10-T1 去 final：运行时 {@link #setImage(Image)} 换图
     *  （审计定缺陷修复口径——此前 image 为 final，换图只能销毁重建）。 */
    private Image image;
    /** 缩略宽。 */
    private final int thumbW;
    /** 缩略高。 */
    private final int thumbH;
    /** 预览弹窗（null = 未开）。 */
    private JDialog previewDialog;
    /** 预览缩放系数。 */
    private double zoom = 1.0;
    /** 预览旋转角度（度）。 */
    private int rotation = 0;
    /** 预览平移 X。 */
    private int panX = 0;
    /** 预览平移 Y。 */
    private int panY = 0;

    // ===== W15-T2：异步加载状态机 + 预览开关 + 多图预览 =====
    /** 预览开关（默认 true——点击开全屏预览；false 时点击不开，零变化口径）。EDT 写。 */
    private boolean previewEnabled = true;
    /** 加载失败占位图（null = 失败时保留当前图）。 */
    private Icon errorPlaceholder;
    /** 当前加载状态（EDT 写、volatile 供跨线程读；初始 LOADED——构造即同步给图）。 */
    private volatile LoadState loadState = LoadState.LOADED;
    /** 最近一次 {@link #setSource(URL)} 的加载源（volatile 读回用）。 */
    private volatile URL source;
    /** 加载回调注册表（多播监听，强引用，开发规范 §8.1；W13-T1 先例）。 */
    private final ListenerList<Consumer<LoadState>> loadListeners = new ListenerList<Consumer<LoadState>>();
    /** 取数代次（每次 setSource 递增；慢加载返回时代次不匹配即陈旧结果，EDT 上丢弃——W12-T2 providerGeneration 先例）。 */
    private final AtomicInteger sourceGeneration = new AtomicInteger();
    /** 多图预览列表（null = 单图模式——预览当前 image；防御性副本）。 */
    private List<Image> previewList;
    /** 多图预览当前索引（钳位语义）。 */
    private int previewIndex;

    /**
     * 创建图片组件（缩略图 + 点击预览）。
     *
     * @param image 原始图（null IAE）
     * @param thumbWidth 缩略宽
     * @param thumbHeight 缩略高
     */
    public AstImage(Image image, int thumbWidth, int thumbHeight) {
        if (image == null) throw failConstruction("image must not be null");
        if (thumbWidth < 8 || thumbHeight < 8) throw failConstruction("thumb size must be >= 8");
        this.image = image;
        this.thumbW = thumbWidth;
        this.thumbH = thumbHeight;
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            /** 点击开预览（W15-T2：受 {@code previewEnabled} 开关守卫，默认 true 零变化）。 */
            @Override public void mousePressed(MouseEvent e) {
                if (isEnabled() && previewEnabled) {
                    previewList = null;   // 点击路径恒单图模式（多图仅经 setPreviewImages 通道）
                    showPreview();
                }
            }
        });
    }

    /**
     * 创建图片组件（Icon 转 Image）。
     *
     * @param icon 图标
     * @param thumbWidth 缩略宽
     * @param thumbHeight 缩略高
     */
    public AstImage(Icon icon, int thumbWidth, int thumbHeight) {
        this(iconToImage(icon), thumbWidth, thumbHeight);
    }

    /** Icon → Image。 */
    private static Image iconToImage(Icon icon) {
        if (icon == null) throw new IllegalArgumentException("icon must not be null");
        BufferedImage img = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        icon.paintIcon(null, g, 0, 0);
        g.dispose();
        return img;
    }

    /**
     * 运行时换图（W10-T1）。
     * <p>缩略框（构造期 {@code thumbWidth × thumbHeight}）是布局契约，不随图漂移；
     * 换图后内容按新图宽高重算等比缩放绘制，并 revalidate + repaint 使布局与画面即时
     * 刷新（正开着的全屏预览同样在下一次重绘时取到新图）。</p>
     *
     * @param image 新图，不可为 null
     * @throws IllegalArgumentException image 为 null（对齐构造器 IAE 惯例）
     */
    public void setImage(Image image) {
        if (image == null) throw new IllegalArgumentException("image must not be null");
        this.image = image;
        revalidate();
        repaint();
    }

    /**
     * 运行时换图（Icon 通道，W10-T1）：Icon 栅格化为 Image 后经 ImageIcon 包装走
     * {@link #setImage(Image)}（对齐既有 Icon 构造器的 iconToImage 口径）。
     *
     * @param icon 新图标，不可为 null
     * @throws IllegalArgumentException icon 为 null
     */
    public void setIcon(Icon icon) {
        if (icon == null) throw new IllegalArgumentException("icon must not be null");
        setImage(new ImageIcon(iconToImage(icon)).getImage());
    }

    /**
     * 获取原始图。
     *
     * @return Image
     */
    public Image getImage() { return image; }

    // ==================== W15-T2：异步加载状态机 ====================

    /**
     * 异步加载远程图片（W15-T2，任意线程可调）：立即进入 {@link LoadState#LOADING}
     * 并回调；后台守护线程只跑 {@code ImageIO.read}，结果经
     * {@code SwingUtilities.invokeLater} 回 EDT 回填（成功换图落 LOADED / 失败按
     * {@link #setErrorPlaceholder(Icon)} 占位落 FAILED，未设占位则保留当前图）。
     * <ul>
     *   <li>线程：worker 只做读图，全部 UI 写与回调均在 EDT（W12-T2 AutoComplete
     *       后台线程纪律同款）；</li>
     *   <li>收敛：返回前再次 {@code setSource} 会递增取数代次，慢加载的陈旧结果在
     *       EDT 上按代次不匹配直接丢弃（不回填、不触发 LOADED/FAILED 回调）；</li>
     *   <li>加载中缩略图保留当前图不变；</li>
     *   <li>回填走 {@link #setImage(Image)}（缩略框是构造契约，首选尺寸不随图漂移）。</li>
     * </ul>
     *
     * @param url 图片地址（本地 file 协议或网络 URL 均可），不可为 null
     * @throws IllegalArgumentException url 为 null
     */
    public void setSource(final URL url) {
        if (url == null) throw new IllegalArgumentException("url must not be null");
        final int gen = sourceGeneration.incrementAndGet();
        source = url;
        fireLoadState(LoadState.LOADING);
        Thread worker = new Thread(new Runnable() {
            public void run() {
                Image result = null;
                try {
                    result = ImageIO.read(url);
                } catch (Throwable t) {
                    result = null;   // 读失败（IO/无解码器）统一按失败态收敛
                }
                final Image loaded = result;
                SwingUtilities.invokeLater(new Runnable() {
                    public void run() {
                        if (gen != sourceGeneration.get()) return;   // 陈旧结果丢弃（W12-T2 口径）
                        if (loaded != null) {
                            setImage(loaded);
                            settleState(LoadState.LOADED);
                        } else {
                            if (errorPlaceholder != null) setImage(iconToImage(errorPlaceholder));
                            settleState(LoadState.FAILED);
                        }
                    }
                });
            }
        }, "ast-image-loader");
        worker.setDaemon(true);
        worker.start();
    }

    /**
     * 读回最近一次 {@link #setSource(URL)} 的加载源（未调用过返回 null）。
     *
     * @return 加载源；无则 null
     */
    public URL getSource() { return source; }

    /**
     * 当前加载状态（初始 LOADED——构造即同步给图）。
     *
     * @return 三态之一
     */
    public LoadState getLoadState() { return loadState; }

    /**
     * 设置加载失败占位图（W15-T2）：{@code setSource} 失败落 FAILED 时换装显示；
     * null 清除（清除后失败保留当前图）。任意线程可调（引用读写 atomic 单字段）。
     *
     * @param icon 占位图，null 为清除
     */
    public void setErrorPlaceholder(Icon icon) { errorPlaceholder = icon; }

    /**
     * 读回加载失败占位图。
     *
     * @return 占位图；未设返回 null
     */
    public Icon getErrorPlaceholder() { return errorPlaceholder; }

    /**
     * 注册加载状态回调（W15-T2 三态：LOADING/LOADED/FAILED，回调全在 EDT）。
     * <p>监听器由组件强引用持有（开发规范 §8.1），匿名 lambda 可以直接传入；
     * null 抛 IllegalArgumentException。</p>
     *
     * @param listener 回调（收 {@link LoadState}）
     * @throws IllegalArgumentException listener 为 null
     */
    public void addLoadListener(Consumer<LoadState> listener) {
        if (listener == null) throw new IllegalArgumentException("listener must not be null");
        loadListeners.add(listener);
    }

    /**
     * 摘除加载状态回调。null/未注册为无操作。
     *
     * @param listener 要摘除的回调
     */
    public void removeLoadListener(Consumer<LoadState> listener) {
        loadListeners.remove(listener);
    }

    /**
     * 状态流转公共口（EDT 调用）：落状态 + 快照多播（逐监听器异常隔离留痕——
     * W13-T1 AstCheckbox.Group 先例）。
     *
     * @param s 新状态
     */
    private void settleState(LoadState s) {
        loadState = s;
        for (Consumer<LoadState> l : loadListeners.snapshot()) {
            try {
                l.accept(s);
            } catch (RuntimeException e) {
                LOG.warn("load listener " + l.getClass().getName() + " threw: " + e);
            }
        }
    }

    /**
     * 状态广播 EDT 路由（非 EDT 调用方经 invokeLater 落 EDT——回调恒 EDT 契约）。
     *
     * @param s 新状态
     */
    private void fireLoadState(final LoadState s) {
        if (SwingUtilities.isEventDispatchThread()) {
            settleState(s);
        } else {
            SwingUtilities.invokeLater(new Runnable() {
                public void run() { settleState(s); }
            });
        }
    }

    // ==================== W15-T2：预览开关 + 多图预览 ====================

    /**
     * 预览开关（W15-T2，默认 true 零变化）：false 时点击缩略图不再打开全屏预览
     * （程序化 {@link #setPreviewImages(List, int)} 通道不受影响）。
     *
     * @param b true 允许点击预览
     */
    public void setPreviewEnabled(boolean b) { previewEnabled = b; }

    /**
     * 读回预览开关（默认 true）。
     *
     * @return true 允许点击预览
     */
    public boolean isPreviewEnabled() { return previewEnabled; }

    /**
     * 多图预览通道（W15-T2）：以指定起始索引打开全屏预览（Element el-image 多图
     * 语义）——弹窗内 ←→ 键步进切换图片（单图模式 ←→ 旋转语义不变），换图重置
     * 缩放/旋转/平移，滚轮缩放 / 拖拽平移 / Esc 关闭同既有口径。任意线程可调
     * （非 EDT 内部落 EDT）。已开着的预览弹窗先收再开。
     *
     * @param images     图片列表（不可为 null/空表/含 null 元素）
     * @param startIndex 起始索引（越界钳到 [0, size-1]）
     * @throws IllegalArgumentException images 为 null、空表或含 null 元素
     */
    public void setPreviewImages(final List<Image> images, final int startIndex) {
        if (images == null || images.isEmpty()) {
            throw new IllegalArgumentException("images must not be empty");
        }
        for (Image i : images) {
            if (i == null) throw new IllegalArgumentException("images must not contain null");
        }
        Runnable open = new Runnable() {
            public void run() {
                previewList = new ArrayList<Image>(images);   // 防御性副本
                previewIndex = Math.max(0, Math.min(startIndex, previewList.size() - 1));
                if (previewDialog != null && previewDialog.isVisible()) previewDialog.dispose();
                showPreview();
            }
        };
        if (SwingUtilities.isEventDispatchThread()) open.run();
        else SwingUtilities.invokeLater(open);
    }

    /**
     * 当前预览画面的图（多图模式取 {@code previewIndex} 钳位项；单图模式取 image）。
     *
     * @return 当前预览图
     */
    private Image currentPreviewImage() {
        if (previewList != null && !previewList.isEmpty()) {
            int i = Math.max(0, Math.min(previewIndex, previewList.size() - 1));
            return previewList.get(i);
        }
        return image;
    }

    /**
     * 多图步进（包内自检缝 + ←→ 键动作共用；{@code delta} 正负各一档）：
     * 越界钳位、单图模式 no-op（←→ 保持旋转语义）、换图重置缩放/旋转/平移。
     *
     * @param delta 步进量（-1 上一张 / +1 下一张）
     */
    void previewStep(int delta) {
        if (previewList == null || previewList.isEmpty()) return;
        previewIndex = Math.max(0, Math.min(previewIndex + delta, previewList.size() - 1));
        zoom = 1.0;
        rotation = 0;
        panX = 0;
        panY = 0;
        if (previewDialog != null) previewDialog.getContentPane().repaint();
    }

    @Override public Dimension getPreferredSize() { return new Dimension(thumbW, thumbH); }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = createGraphics(g);
        // 按缩略尺寸保持宽高比缩放绘制
        int iw = image.getWidth(null), ih = image.getHeight(null);
        if (iw <= 0 || ih <= 0) { g2.dispose(); return; }
        double scale = Math.min((double) thumbW / iw, (double) thumbH / ih);
        int dw = (int) (iw * scale), dh = (int) (ih * scale);
        int dx = (thumbW - dw) / 2, dy = (thumbH - dh) / 2;
        g2.drawImage(image, dx, dy, dw, dh, null);
        g2.dispose();
    }

    /**
     * 名称钩子：批次三 · 3b B 类平移（匿名 getAccessibleName 派生逐字平移进钩子，
     * AstChart 先例）；名称 = image.accessible i18n 值（每次取用即刷新——语言切换跟随）。
     */
    @Override
    protected String accessibleName() {
        return AstMessages.get("image.accessible");
    }

    /**
     * 无障碍角色（规范 §3.8，批次三 · 3b 设计 §4 映射表）：图标。
     * 上下文由基类统一提供（角色/名称钩子），本组件只声明角色。
     */
    @Override
    protected javax.accessibility.AccessibleRole accessibleRole() {
        return javax.accessibility.AccessibleRole.ICON;
    }

    /** 打开全屏预览弹窗。 */
    void showPreview() {
        Window owner = SwingUtilities.getWindowAncestor(this);
        if (owner == null) return;
        zoom = 1.0; rotation = 0; panX = 0; panY = 0;
        previewDialog = new JDialog(owner, AstMessages.get("image.preview.title"),
                java.awt.Dialog.ModalityType.MODELESS);
        previewDialog.setUndecorated(true);
        previewDialog.setBackground(new Color(0, 0, 0, 200));
        previewDialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        PreviewPane pane = new PreviewPane();
        previewDialog.setContentPane(pane);
        previewDialog.setSize(owner.getWidth(), owner.getHeight());
        previewDialog.setLocationRelativeTo(owner);
        previewDialog.setVisible(true);
        pane.requestFocusInWindow();   // M2：确保 Esc 键可达
    }

    /** 全屏预览画布。 */
    private final class PreviewPane extends JComponent {
        /** 右上角关闭钮热区（paint 与命中同源）。 */
        final Rectangle closeRect = new Rectangle(0, 0, 32, 32);
        /** 多图模式左右翻页箭头热区（竖直居中）；null = 单图无。 */
        Rectangle leftRect;
        Rectangle rightRect;
        /** 当前图片绘制矩形（paint 缓存——背景点击判定「点在图外」用）。 */
        Rectangle imageRect;
        /** 按下点（区分拖拽平移与点击）。 */
        final int[] pressPt = {-1, -1};

        PreviewPane() {
            setOpaque(true);
            setBackground(new Color(0, 0, 0, 200));
            setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
            installHandlers();
        }

        void installHandlers() {
            // 滚轮缩放
            addMouseWheelListener(e -> {
                zoom = Math.max(0.1, Math.min(10.0, zoom + (e.getWheelRotation() < 0 ? 0.2 : -0.2)));
                repaint();
            });
            // 拖拽平移；点击（位移 <4px）关闭钮/背景空白关闭——2026-12-06 查看逻辑优化：
            // 原先只有 Esc 一条退出通路（无任何可见 UI）
            final int[] lastX = {0}, lastY = {0};
            addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) {
                    lastX[0] = e.getX(); lastY[0] = e.getY();
                    pressPt[0] = e.getX(); pressPt[1] = e.getY();
                }
                @Override public void mouseReleased(MouseEvent e) {
                    panX += e.getX() - lastX[0]; panY += e.getY() - lastY[0];
                    boolean click = Math.abs(e.getX() - pressPt[0]) < 4
                            && Math.abs(e.getY() - pressPt[1]) < 4;
                    if (click) {
                        // 命中优先级：关闭钮 > 翻页箭头 > 背景空白关闭 > 图片区（平移）
                        //（大图铺满弹层时箭头/计数条叠在图上——chrome 恒优先于 imageRect 判定）
                        if (closeRect.contains(e.getPoint())) { previewDialog.dispose(); return; }
                        if (leftRect != null && leftRect.contains(e.getPoint())) { previewStep(-1); return; }
                        if (rightRect != null && rightRect.contains(e.getPoint())) { previewStep(+1); return; }
                        Rectangle r = imageRect;
                        if (r == null || !r.contains(e.getPoint())) {
                            previewDialog.dispose();   // 点击图外背景 = 关闭
                            return;
                        }
                    }
                    repaint();
                }
            });
            addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
                @Override public void mouseDragged(MouseEvent e) {
                    panX += e.getX() - lastX[0]; panY += e.getY() - lastY[0];
                    lastX[0] = e.getX(); lastY[0] = e.getY();
                    repaint();
                }
            });
            // 键盘：Esc 关 / ←→ 旋转
            getInputMap(WHEN_IN_FOCUSED_WINDOW).put(
                    KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0), "close");
            getActionMap().put("close", new AbstractAction() {
                public void actionPerformed(java.awt.event.ActionEvent e) { previewDialog.dispose(); }
            });
            getInputMap(WHEN_IN_FOCUSED_WINDOW).put(
                    KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_LEFT, 0), "rotL");
            getActionMap().put("rotL", new AbstractAction() {
                public void actionPerformed(java.awt.event.ActionEvent e) {
                    if (previewList != null && !previewList.isEmpty()) previewStep(-1);   // 多图：← 上一张
                    else { rotation -= 90; repaint(); }                                   // 单图：旋转（既有语义）
                }
            });
            getInputMap(WHEN_IN_FOCUSED_WINDOW).put(
                    KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_RIGHT, 0), "rotR");
            getActionMap().put("rotR", new AbstractAction() {
                public void actionPerformed(java.awt.event.ActionEvent e) {
                    if (previewList != null && !previewList.isEmpty()) previewStep(+1);   // 多图：→ 下一张
                    else { rotation += 90; repaint(); }
                }
            });
            setFocusable(true);
        }

        /** 白墨单色描画小图标（关闭 ×/翻页 ‹ ›，遮罩上恒白——与主题无关）。 */
        private void drawGlyph(Graphics2D g2, int cx, int cy, int kind) {
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            if (kind == 0) {   // ×
                g2.drawLine(cx - 7, cy - 7, cx + 7, cy + 7);
                g2.drawLine(cx + 7, cy - 7, cx - 7, cy + 7);
            } else if (kind == 1) {   // ‹
                g2.drawPolyline(new int[]{cx + 4, cx - 4, cx + 4}, new int[]{cy - 7, cy, cy + 7}, 3);
            } else {   // ›
                g2.drawPolyline(new int[]{cx - 4, cx + 4, cx - 4}, new int[]{cy - 7, cy, cy + 7}, 3);
            }
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setColor(getBackground());
            g2.fillRect(0, 0, getWidth(), getHeight());
            Image cur = currentPreviewImage();   // W15-T2：多图模式取 previewList 当前项
            int iw = cur.getWidth(null), ih = cur.getHeight(null);
            if (iw <= 0 || ih <= 0) { g2.dispose(); return; }
            double fitScale = Math.min((double) (getWidth() - 40) / iw, (double) (getHeight() - 40) / ih);
            double scale = fitScale * zoom;
            int dw = (int) (iw * scale), dh = (int) (ih * scale);
            int cx = getWidth() / 2 + panX - dw / 2;
            int cy = getHeight() / 2 + panY - dh / 2;
            AffineTransform tx = AffineTransform.getRotateInstance(
                    Math.toRadians(rotation), cx + dw / 2.0, cy + dh / 2.0);
            g2.setTransform(tx);
            g2.drawImage(cur, cx, cy, dw, dh, null);
            g2.dispose();
            g2 = (Graphics2D) g.create();   // 遮罩层 UI 恒屏幕对齐（不随图片旋转/平移变换）
            // 关闭钮：右上角白 × + 半透明圆底（悬停语义简化为恒显——遮罩上恒白可辨）
            closeRect.setBounds(getWidth() - 44, 12, 32, 32);
            g2.setColor(new Color(255, 255, 255, 40));
            g2.fillOval(closeRect.x, closeRect.y, closeRect.width, closeRect.height);
            drawGlyph(g2, closeRect.x + closeRect.width / 2, closeRect.y + closeRect.height / 2, 0);
            // 多图模式：左右翻页箭头（竖直居中）+ 底部计数条
            boolean multi = previewList != null && !previewList.isEmpty();
            leftRect = null;
            rightRect = null;
            if (multi) {
                int aY = getHeight() / 2 - 16;
                leftRect = new Rectangle(12, aY, 32, 32);
                rightRect = new Rectangle(getWidth() - 44, aY, 32, 32);
                g2.setColor(new Color(255, 255, 255, 40));
                g2.fillOval(leftRect.x, leftRect.y, 32, 32);
                g2.fillOval(rightRect.x, rightRect.y, 32, 32);
                drawGlyph(g2, leftRect.x + 16, leftRect.y + 16, 1);
                drawGlyph(g2, rightRect.x + 16, rightRect.y + 16, 2);
                g2.setFont(theme().getFontSmall());
                FontMetrics fm = g2.getFontMetrics();
                String counter = (previewIndex + 1) + " / " + previewList.size();
                g2.setColor(Color.WHITE);
                g2.drawString(counter, (getWidth() - fm.stringWidth(counter)) / 2,
                        getHeight() - 18);
            }
            // 图片绘制矩形缓存（背景点击判定）：旋转时取外接框（保守——点击图角误关概率低）
            double rad = Math.toRadians(rotation);
            double absCos = Math.abs(Math.cos(rad)), absSin = Math.abs(Math.sin(rad));
            int bw = (int) Math.round(dw * absCos + dh * absSin);
            int bh = (int) Math.round(dw * absSin + dh * absCos);
            imageRect = new Rectangle(getWidth() / 2 + panX - bw / 2,
                    getHeight() / 2 + panY - bh / 2, bw, bh);
            g2.dispose();
        }
    }

    /**
     * 自检：IAE / 缩略首选尺寸 / 离屏绘制不抛 / EDT 弹窗开合。
     */
    @Override
    protected void selfCheck() {
        boolean threw = false;
        BufferedImage img = new BufferedImage(100, 60, BufferedImage.TYPE_INT_RGB);
        try { new AstImage((Image) null, 100, 60); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null image IAE"; threw = false;
        try { new AstImage(img, 4, 60); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "thumb < 8 IAE";
        AstImage ai = new AstImage(img, 120, 80);
        assert ai.getPreferredSize().width == 120 && ai.getPreferredSize().height == 80 : "缩略首选尺寸";
        ai.setSize(120, 80);
        BufferedImage out = new BufferedImage(120, 80, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        try { ai.paint(g); } finally { g.dispose(); }
        assert (out.getRGB(60, 40) >>> 24) > 0 : "缩略图绘制有内容";

        final AstImage pi = new AstImage(img, 120, 80);
        final Throwable[] err = {null};
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try {
                    JFrame jf = new JFrame("Image SC"); jf.setSize(600, 400); jf.setVisible(true);
                    try {
                        jf.getContentPane().setLayout(new FlowLayout());
                        jf.getContentPane().add(pi);
                        jf.validate();
                        // ---- 预览查看逻辑（2026-12-06 优化）：关闭钮 / 背景点击关闭 / 多图翻页+计数 ----
                        pi.showPreview();
                        assert pi.previewDialog != null && pi.previewDialog.isVisible() : "预览弹窗应打开";
                        final JComponent pane = (JComponent) pi.previewDialog.getContentPane();
                        int pw = pane.getWidth(), ph = pane.getHeight();
                        java.awt.image.BufferedImage pimg = new java.awt.image.BufferedImage(
                                pw, ph, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        Graphics2D pg = pimg.createGraphics();
                        try { pane.paint(pg); } finally { pg.dispose(); }
                        Rectangle closeR = ((PreviewPane) pane).closeRect;
                        // ① 关闭钮白墨绘出（右上角区域白像素）
                        int whiteClose = 0;
                        for (int x = closeR.x; x < closeR.x + closeR.width; x++)
                            for (int y = closeR.y; y < closeR.y + closeR.height; y++)
                                if ((pimg.getRGB(x, y) & 0xFFFFFF) >= 0xF0F0F0) whiteClose++;
                        assert whiteClose > 5 : "① 关闭钮 × 应在右上角绘出白墨, hits=" + whiteClose;
                        // ② 点击关闭钮 → 关闭
                        int ccx = closeR.x + closeR.width / 2, ccy = closeR.y + closeR.height / 2;
                        long now2 = System.currentTimeMillis();
                        pane.dispatchEvent(new MouseEvent(pane, MouseEvent.MOUSE_PRESSED, now2, 0, ccx, ccy, 1, false));
                        pane.dispatchEvent(new MouseEvent(pane, MouseEvent.MOUSE_RELEASED, now2, 0, ccx, ccy, 1, false));
                        assert !pi.previewDialog.isShowing() : "② 点击关闭钮应关闭预览";
                        // ③ 点击图外背景 → 关闭
                        pi.showPreview();
                        assert pi.previewDialog.isVisible() : "③ 前置：重开预览";
                        final JComponent pane3 = (JComponent) pi.previewDialog.getContentPane();
                        java.awt.image.BufferedImage pimg3 = new java.awt.image.BufferedImage(
                                pane3.getWidth(), pane3.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        Graphics2D pg3 = pimg3.createGraphics();
                        try { pane3.paint(pg3); } finally { pg3.dispose(); }
                        Rectangle imgR = ((PreviewPane) pane3).imageRect;
                        assert imgR != null : "③ 前置：imageRect 已缓存";
                        int bx = 5, by = 5;   // 左上角：图外背景（图像居中约 (20,32) 起）
                        assert !imgR.contains(bx, by) : "③ 前置：采样点应在图外";
                        long now3 = System.currentTimeMillis();
                        pane3.dispatchEvent(new MouseEvent(pane3, MouseEvent.MOUSE_PRESSED, now3, 0, bx, by, 1, false));
                        pane3.dispatchEvent(new MouseEvent(pane3, MouseEvent.MOUSE_RELEASED, now3, 0, bx, by, 1, false));
                        assert !pi.previewDialog.isShowing() : "③ 点击图外背景应关闭预览";
                        // ④ 多图模式：翻页箭头 + 计数条
                        java.util.List<Image> imgs = new java.util.ArrayList<Image>();
                        for (int i = 0; i < 3; i++) imgs.add(img);
                        pi.setPreviewImages(imgs, 0);
                        pi.showPreview();
                        assert pi.previewDialog.isVisible() : "④ 前置：多图预览打开";
                        assert pi.previewIndex == 0 : "④ 前置：起始索引 0";
                        final JComponent pane4 = (JComponent) pi.previewDialog.getContentPane();
                        java.awt.image.BufferedImage mimg = new java.awt.image.BufferedImage(
                                pane4.getWidth(), pane4.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        Graphics2D mg = mimg.createGraphics();
                        try { pane4.paint(mg); } finally { mg.dispose(); }
                        Rectangle rightR = ((PreviewPane) pane4).rightRect;
                        Rectangle leftR = ((PreviewPane) pane4).leftRect;
                        assert rightR != null && leftR != null : "④ 多图模式应绘翻页箭头";
                        // 计数条白墨（底部中央带）
                        int counterInk = 0;
                        int cbY = pane4.getHeight() - 30;
                        for (int x = pane4.getWidth() / 2 - 40; x < pane4.getWidth() / 2 + 40; x++)
                            for (int y = cbY; y < cbY + 20; y++)
                                if ((mimg.getRGB(x, y) & 0xFFFFFF) >= 0xF0F0F0) counterInk++;
                        assert counterInk > 3 : "④ 计数条应绘出白墨, hits=" + counterInk;
                        // 右箭头点击 → 步进到 1
                        int rcx = rightR.x + 16, rcy = rightR.y + 16;
                        long now4 = System.currentTimeMillis();
                        pane4.dispatchEvent(new MouseEvent(pane4, MouseEvent.MOUSE_PRESSED, now4, 0, rcx, rcy, 1, false));
                        pane4.dispatchEvent(new MouseEvent(pane4, MouseEvent.MOUSE_RELEASED, now4, 0, rcx, rcy, 1, false));
                        assert pi.previewIndex == 1 : "④ 右箭头点击应步进到 1, got " + pi.previewIndex;
                        pi.previewDialog.dispose();
                    } finally { jf.dispose(); }
                } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);

        // ---- W10-T1：setImage / setIcon（final 解封——审计定缺陷修复口径）----
        {
            // 新图：60×40 纯红（旧 img 为 100×60 纯黑）——换图后画面可逐像素区分
            BufferedImage img2 = new BufferedImage(60, 40, BufferedImage.TYPE_INT_RGB);
            Graphics2D rg = img2.createGraphics();
            rg.setColor(Color.RED);
            rg.fillRect(0, 0, 60, 40);
            rg.dispose();
            AstImage sw = new AstImage(img, 120, 80);
            sw.setImage(img2);
            assert sw.getImage() == img2 : "setImage 后 getImage()==新引用";
            boolean swThrew = false;
            try { sw.setImage(null); } catch (IllegalArgumentException e) { swThrew = true; }
            assert swThrew : "setImage(null) 应 IAE（对齐构造器惯例）";
            // 首选尺寸口径：缩略框 thumbW×thumbH 是构造契约，不随换图漂移（重算=布局重排）
            assert sw.getPreferredSize().width == 120 && sw.getPreferredSize().height == 80
                    : "首选尺寸应保持缩略框 120×80, got " + sw.getPreferredSize();
            // 换图重绘：离屏中心像素应呈新图内容（红）而非旧图（黑）
            sw.setSize(120, 80);
            BufferedImage swOut = new BufferedImage(120, 80, BufferedImage.TYPE_INT_ARGB);
            Graphics2D sg = swOut.createGraphics();
            try { sw.paint(sg); } finally { sg.dispose(); }
            int cpx = swOut.getRGB(60, 40);
            assert ((cpx >> 16) & 0xFF) > 200 && ((cpx >> 8) & 0xFF) < 60
                    : "setImage 后绘制应呈新图内容, px=" + Integer.toHexString(cpx);
            // setIcon：Icon 经 ImageIcon 包装走 setImage
            AstImage si = new AstImage(img, 120, 80);
            si.setIcon(new ImageIcon(img2));
            assert si.getImage() != null && si.getImage() != img
                    : "setIcon 应包装为 Image 并落位";
            si.setSize(120, 80);
            BufferedImage siOut = new BufferedImage(120, 80, BufferedImage.TYPE_INT_ARGB);
            Graphics2D ig = siOut.createGraphics();
            try { si.paint(ig); } finally { ig.dispose(); }
            int ipx = siOut.getRGB(60, 40);
            assert ((ipx >> 16) & 0xFF) > 200 && ((ipx >> 8) & 0xFF) < 60
                    : "setIcon 后绘制应呈图标内容, px=" + Integer.toHexString(ipx);
            boolean icThrew = false;
            try { si.setIcon(null); } catch (IllegalArgumentException e) { icThrew = true; }
            assert icThrew : "setIcon(null) 应 IAE";
        }

        // ==================== W15-T2：异步加载状态机 + 预览开关 + 多图预览 ====================
        {
            // 本地字节 fixture（离屏不触网）：内存 PNG 写临时文件走 file 协议
            try {
                java.io.File fGreen = java.io.File.createTempFile("astimg-w15-green", ".png");
                java.io.File fBlue = java.io.File.createTempFile("astimg-w15-blue", ".png");
                fGreen.deleteOnExit();
                fBlue.deleteOnExit();
                BufferedImage greenImg = new BufferedImage(60, 40, BufferedImage.TYPE_INT_RGB);
                Graphics2D ggr = greenImg.createGraphics();
                ggr.setColor(Color.GREEN);
                ggr.fillRect(0, 0, 60, 40);
                ggr.dispose();
                BufferedImage blueImg = new BufferedImage(50, 50, BufferedImage.TYPE_INT_RGB);
                Graphics2D gbl = blueImg.createGraphics();
                gbl.setColor(Color.BLUE);
                gbl.fillRect(0, 0, 50, 50);
                gbl.dispose();
                javax.imageio.ImageIO.write(greenImg, "png", fGreen);
                javax.imageio.ImageIO.write(blueImg, "png", fBlue);
                final java.net.URL greenUrl = fGreen.toURI().toURL();
                final java.net.URL blueUrl = fBlue.toURI().toURL();
                final java.net.URL badUrl = new java.io.File(fGreen.getParentFile(),
                        "no-such-astimg.png").toURI().toURL();
                // 慢源：自定义协议 handler——首次读阻塞 400ms 后再给绿图字节（陈旧丢弃钉的时差源）
                java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                javax.imageio.ImageIO.write(greenImg, "png", bos);
                final byte[] slowBytes = bos.toByteArray();
                final java.net.URL slowUrl = new java.net.URL(null, "slowastimg://blocked/x.png",
                        new java.net.URLStreamHandler() {
                            @Override protected java.net.URLConnection openConnection(final java.net.URL u) {
                                return new java.net.URLConnection(u) {
                                    @Override public void connect() { /* 无真实连接 */ }
                                    @Override public java.io.InputStream getInputStream() {
                                        return new java.io.InputStream() {
                                            boolean slept = false;
                                            int pos = 0;
                                            @Override public int read() throws java.io.IOException {
                                                if (!slept) {
                                                    slept = true;
                                                    try { Thread.sleep(400); }
                                                    catch (InterruptedException e) { throw new java.io.IOException("interrupted"); }
                                                }
                                                return pos < slowBytes.length ? (slowBytes[pos++] & 0xFF) : -1;
                                            }
                                        };
                                    }
                                };
                            }
                        });

                final BufferedImage baseImg = img;
                // ---- a) 成功路径：LOADING→LOADED 回调全在 EDT，回填换图 ----
                final AtomicInteger ld1 = new AtomicInteger(), lo1 = new AtomicInteger(), fa1 = new AtomicInteger();
                final AtomicBoolean edtOk1 = new AtomicBoolean(true);
                AstImage a1 = new AstImage(baseImg, 120, 80);
                a1.addLoadListener(stateCounter(ld1, lo1, fa1, edtOk1));
                assert a1.getLoadState() == LoadState.LOADED : "W15 初始态应 LOADED（构造即同步给图）";
                assert a1.isPreviewEnabled() : "W15 预览开关默认应为 true（零变化）";
                boolean t15 = false;
                try { a1.addLoadListener(null); } catch (IllegalArgumentException e) { t15 = true; }
                assert t15 : "W15 addLoadListener(null) 应 IAE";
                a1.setSource(greenUrl);
                assert a1.getSource() == greenUrl : "W15 getSource 应读回加载源";
                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                    public boolean getAsBoolean() {
                        // 条件键在回调投递计数上（settleState 先落状态后广播——只等状态会出现投递中窗口）
                        return a1.getLoadState() == LoadState.LOADED
                                && a1.getImage() != baseImg && lo1.get() == 1;
                    }
                }, 5000, "W15 setSource 成功应 LOADED 并回填新图");
                assert a1.getLoadState() == LoadState.LOADED && lo1.get() == 1 && ld1.get() == 1
                        && fa1.get() == 0 : "W15 成功路径回调序列应 LOADING→LOADED, ld/lo/fa="
                        + ld1.get() + "/" + lo1.get() + "/" + fa1.get();
                assert edtOk1.get() : "W15 加载回调应全在 EDT（回填经 invokeLater 路由）";
                a1.setSize(120, 80);
                BufferedImage out1 = new BufferedImage(120, 80, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g1 = out1.createGraphics();
                try { a1.paint(g1); } finally { g1.dispose(); }
                int px1 = out1.getRGB(60, 40);
                assert ((px1 >> 8) & 0xFF) > 200 && ((px1 >> 16) & 0xFF) < 60
                        : "W15 回填后缩略图应呈新图（绿）, px=" + Integer.toHexString(px1);

                // ---- b) 失败路径：FAILED + errorPlaceholder 换装 ----
                final AtomicInteger ld2 = new AtomicInteger(), lo2 = new AtomicInteger(), fa2 = new AtomicInteger();
                final AtomicBoolean edtOk2 = new AtomicBoolean(true);
                AstImage a2 = new AstImage(baseImg, 120, 80);
                a2.addLoadListener(stateCounter(ld2, lo2, fa2, edtOk2));
                a2.setErrorPlaceholder(new ImageIcon(blueImg));
                a2.setSource(badUrl);
                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                    public boolean getAsBoolean() {
                        return a2.getLoadState() == LoadState.FAILED && fa2.get() == 1;   // 键在投递计数
                    }
                }, 5000, "W15 setSource 失败应 FAILED（回调投递完毕）");
                assert a2.getImage() != baseImg : "W15 失败应换装 errorPlaceholder";
                assert ld2.get() == 1 && lo2.get() == 0 && fa2.get() == 1
                        : "W15 失败路径回调序列应 LOADING→FAILED, ld/lo/fa="
                        + ld2.get() + "/" + lo2.get() + "/" + fa2.get();
                assert edtOk2.get() : "W15 失败回调也应全在 EDT";
                a2.setSize(120, 80);
                BufferedImage out2 = new BufferedImage(120, 80, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g2 = out2.createGraphics();
                try { a2.paint(g2); } finally { g2.dispose(); }
                int px2 = out2.getRGB(60, 40);
                assert ((px2 >> 16) & 0xFF) < 60 && (px2 & 0xFF) > 200
                        : "W15 失败占位应呈占位图（蓝）, px=" + Integer.toHexString(px2);

                // ---- c) 陈旧结果丢弃（W12-T2 代次口径平移）：慢源 400ms 后到，被代次检查丢弃 ----
                final AtomicInteger ld3 = new AtomicInteger(), lo3 = new AtomicInteger(), fa3 = new AtomicInteger();
                final AtomicBoolean edtOk3 = new AtomicBoolean(true);
                AstImage a3 = new AstImage(baseImg, 120, 80);
                a3.addLoadListener(stateCounter(ld3, lo3, fa3, edtOk3));
                a3.setSource(slowUrl);   // gen1：400ms 后才返回（绿）
                a3.setSource(blueUrl);   // gen2：立即返回（蓝）
                final long staleDeadline = System.currentTimeMillis() + 1200;   // 覆盖慢源返回窗口
                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                    public boolean getAsBoolean() {
                        return System.currentTimeMillis() >= staleDeadline
                                && a3.getLoadState() == LoadState.LOADED && lo3.get() == 1;   // 键在投递计数
                    }
                }, 5000, "W15 快源应 LOADED（回调投递完毕）");
                a3.setSize(120, 80);
                BufferedImage out3 = new BufferedImage(120, 80, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g3 = out3.createGraphics();
                try { a3.paint(g3); } finally { g3.dispose(); }
                int px3 = out3.getRGB(60, 40);
                assert ((px3 >> 16) & 0xFF) < 60 && (px3 & 0xFF) > 200
                        : "W15 陈旧慢源结果应被代次丢弃（画面应呈快源蓝而非慢源绿）, px="
                        + Integer.toHexString(px3);
                assert fa3.get() == 0 : "W15 陈旧慢源不得以 FAILED 落地";
                assert ld3.get() == 2 && lo3.get() == 1 : "W15 陈旧路径回调应 2×LOADING+1×LOADED, ld/lo="
                        + ld3.get() + "/" + lo3.get();
                assert edtOk3.get() : "W15 陈旧路径回调也应全在 EDT";

                // ---- d) 监听器四件套：异常隔离留痕 + remove 不再收 ----
                AstImage a4 = new AstImage(baseImg, 120, 80);
                final AtomicInteger got4 = new AtomicInteger();
                final java.util.function.Consumer<LoadState> bomb4 =
                        new java.util.function.Consumer<LoadState>() {
                            public void accept(LoadState s) { throw new RuntimeException("boom"); }
                        };
                a4.addLoadListener(bomb4);
                a4.addLoadListener(new java.util.function.Consumer<LoadState>() {
                    public void accept(LoadState s) { if (s == LoadState.FAILED) got4.incrementAndGet(); }
                });
                a4.setSource(badUrl);
                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                    public boolean getAsBoolean() { return got4.get() == 1; }
                }, 5000, "W15 异常监听器应被隔离（正常监听器仍收到 FAILED）");
                a4.removeLoadListener(bomb4);
                a4.setSource(greenUrl);
                final long calm4 = System.currentTimeMillis() + 600;
                AwaitUtil.edtAwait(new java.util.function.BooleanSupplier() {
                    public boolean getAsBoolean() { return System.currentTimeMillis() >= calm4; }
                }, 3000, "W15 remove 后静默窗口");
                assert got4.get() == 1 : "W15 removeLoadListener 后不得再收回调, got " + got4.get();

                // ---- e) 预览开关 + 多图预览（真窗：showPreview 依赖宿主窗口）----
                final Throwable[] err15 = {null};
                try {
                    SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                        try {
                            AstImage pv = new AstImage(baseImg, 120, 80);
                            JFrame jf15 = new JFrame("AstImage W15");
                            jf15.setSize(600, 400);
                            jf15.getContentPane().setLayout(new FlowLayout());
                            jf15.getContentPane().add(pv);
                            jf15.setVisible(true);
                            try {
                                jf15.validate();
                                // 开关 false：点击不开预览
                                pv.setPreviewEnabled(false);
                                pv.dispatchEvent(new java.awt.event.MouseEvent(pv,
                                        java.awt.event.MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                                        0, 10, 10, 1, false, java.awt.event.MouseEvent.BUTTON1));
                                assert pv.previewDialog == null || !pv.previewDialog.isVisible()
                                        : "W15 预览开关 false 应拦截点击预览";
                                // 开关 true（默认语义回归）：点击开预览
                                pv.setPreviewEnabled(true);
                                assert pv.isPreviewEnabled() : "W15 isPreviewEnabled 应读回 true";
                                pv.dispatchEvent(new java.awt.event.MouseEvent(pv,
                                        java.awt.event.MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
                                        0, 10, 10, 1, false, java.awt.event.MouseEvent.BUTTON1));
                                assert pv.previewDialog != null && pv.previewDialog.isVisible()
                                        : "W15 预览开关 true 点击应开预览";
                                pv.previewDialog.dispose();
                                // 多图预览：越界起始钳末位 + 包内步进
                                java.util.List<Image> two = new java.util.ArrayList<Image>();
                                two.add(baseImg);
                                two.add(greenImg);
                                pv.setPreviewImages(two, 5);
                                assert pv.previewDialog != null && pv.previewDialog.isVisible()
                                        : "W15 多图预览应开窗";
                                assert pv.currentPreviewImage() == greenImg : "W15 越界起始应钳到末位";
                                pv.previewStep(-1);
                                assert pv.currentPreviewImage() == baseImg : "W15 步进 -1 应切首图";
                                pv.previewStep(-1);
                                assert pv.currentPreviewImage() == baseImg : "W15 首位再步进应钳住";
                                pv.previewStep(1);
                                assert pv.currentPreviewImage() == greenImg : "W15 步进 +1 应切末图";
                                pv.previewDialog.dispose();
                                // IAE 家族
                                boolean i15 = false;
                                try { pv.setPreviewImages(null, 0); } catch (IllegalArgumentException e) { i15 = true; }
                                assert i15 : "W15 setPreviewImages(null) 应 IAE";
                                i15 = false;
                                try { pv.setPreviewImages(new java.util.ArrayList<Image>(), 0); }
                                catch (IllegalArgumentException e) { i15 = true; }
                                assert i15 : "W15 setPreviewImages(空表) 应 IAE";
                                i15 = false;
                                java.util.List<Image> withNull = new java.util.ArrayList<Image>();
                                withNull.add(baseImg);
                                withNull.add(null);
                                try { pv.setPreviewImages(withNull, 0); } catch (IllegalArgumentException e) { i15 = true; }
                                assert i15 : "W15 setPreviewImages(含 null) 应 IAE";
                            } finally { jf15.dispose(); }   // 可见窗必须撤（AWT 挂起 JVM 退出教训）
                        } catch (Throwable t) { err15[0] = t; }
                    }});
                } catch (Throwable t) { err15[0] = t; }
                if (err15[0] != null) throw new RuntimeException(err15[0]);
            } catch (java.io.IOException e) {
                throw new RuntimeException("W15 fixture 临时 PNG 构造失败", e);
            }
        }

        System.out.println("AstImage self-check OK");
    }

    /**
     * W15 自检：三态回调计数器工厂（回调 EDT 断言捆绑——loadListeners 广播必须全在 EDT）。
     *
     * @param loading LOADING 计数
     * @param loaded  LOADED 计数
     * @param failed  FAILED 计数
     * @param edtOk   回调线程全在 EDT 时保持 true
     * @return 三态计数监听器
     */
    private static java.util.function.Consumer<LoadState> stateCounter(final AtomicInteger loading,
            final AtomicInteger loaded, final AtomicInteger failed, final AtomicBoolean edtOk) {
        return new java.util.function.Consumer<LoadState>() {
            public void accept(LoadState s) {
                edtOk.set(edtOk.get() && SwingUtilities.isEventDispatchThread());
                if (s == LoadState.LOADING) loading.incrementAndGet();
                else if (s == LoadState.LOADED) loaded.incrementAndGet();
                else failed.incrementAndGet();
            }
        };
    }

    /** 自检入口。 */
    public static void main(String[] args) { new AstImage(new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB), 100, 60).selfCheck(); }
}
