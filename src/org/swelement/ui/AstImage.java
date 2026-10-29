package org.swelement.ui;

import org.swelement.framework.AstAbstractComponent;
import org.swelement.framework.util.AstMessages;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;

/**
 * Image 图片预览（F6 · 2026-10-26）——Element el-image 对齐。缩略图常态 + 点击弹全屏预览
 * （滚轮缩放 / 拖拽平移 / ←→ 旋转 / Esc 关闭）。
 *
 * <pre>
 * AstImage img = new AstImage(icon, 120, 80);   // 缩略图 120×80
 * panel.add(img);                                // 点击即全屏预览
 * </pre>
 */
public class AstImage extends AstAbstractComponent {
    /** 原始图（Icon/Image）。 */
    private final Image image;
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

    /**
     * 创建图片组件（缩略图 + 点击预览）。
     *
     * @param image 原始图（null IAE）
     * @param thumbWidth 缩略宽
     * @param thumbHeight 缩略高
     */
    public AstImage(Image image, int thumbWidth, int thumbHeight) {
        if (image == null) throw new IllegalArgumentException("image must not be null");
        if (thumbWidth < 8 || thumbHeight < 8) throw new IllegalArgumentException("thumb size must be >= 8");
        this.image = image;
        this.thumbW = thumbWidth;
        this.thumbH = thumbHeight;
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            /** 点击开预览。 */
            @Override public void mousePressed(MouseEvent e) { if (isEnabled()) showPreview(); }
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
     * 获取原始图。
     *
     * @return Image
     */
    public Image getImage() { return image; }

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

    /** M3-14 语义名。 */
    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new javax.swing.JComponent.AccessibleJComponent() {
                /** 语义名。 */
                @Override public String getAccessibleName() { return AstMessages.get("image.accessible"); }
            };
        }
        return accessibleContext;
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
            // 拖拽平移
            final int[] lastX = {0}, lastY = {0};
            addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) { lastX[0] = e.getX(); lastY[0] = e.getY(); }
                @Override public void mouseReleased(MouseEvent e) { panX += e.getX() - lastX[0]; panY += e.getY() - lastY[0]; repaint(); }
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
                public void actionPerformed(java.awt.event.ActionEvent e) { rotation -= 90; repaint(); }
            });
            getInputMap(WHEN_IN_FOCUSED_WINDOW).put(
                    KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_RIGHT, 0), "rotR");
            getActionMap().put("rotR", new AbstractAction() {
                public void actionPerformed(java.awt.event.ActionEvent e) { rotation += 90; repaint(); }
            });
            setFocusable(true);
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setColor(getBackground());
            g2.fillRect(0, 0, getWidth(), getHeight());
            int iw = image.getWidth(null), ih = image.getHeight(null);
            if (iw <= 0 || ih <= 0) { g2.dispose(); return; }
            double fitScale = Math.min((double) (getWidth() - 40) / iw, (double) (getHeight() - 40) / ih);
            double scale = fitScale * zoom;
            int dw = (int) (iw * scale), dh = (int) (ih * scale);
            int cx = getWidth() / 2 + panX - dw / 2;
            int cy = getHeight() / 2 + panY - dh / 2;
            AffineTransform tx = AffineTransform.getRotateInstance(
                    Math.toRadians(rotation), cx + dw / 2.0, cy + dh / 2.0);
            g2.setTransform(tx);
            g2.drawImage(image, cx, cy, dw, dh, null);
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
                        pi.showPreview();
                        assert pi.previewDialog != null && pi.previewDialog.isVisible() : "预览弹窗应打开";
                        pi.previewDialog.dispose();
                    } finally { jf.dispose(); }
                } catch (Throwable t) { err[0] = t; }
            }});
        } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstImage self-check OK");
    }

    /** 自检入口。 */
    public static void main(String[] args) { new AstImage(new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB), 100, 60).selfCheck(); }
}
