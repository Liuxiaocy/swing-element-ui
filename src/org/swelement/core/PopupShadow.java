package org.swelement.core;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 预烘焙弹层投影（Core Animation 层阴影的软件渲染近似）。
 * <p>
 * 按 (内容宽, 内容高, 圆角) 缓存整幅阴影图（同心圆角矩形多层叠加近似高斯衰减，
 * 烘焙一次后逐帧仅 drawImage），LRU 上限 32 幅。禁止运行时 ConvolveOp/逐帧模糊——
 * 那是 Material-UI-Swing DropShadowBorder 的性能热点教训（spec §3.4）。
 */
final class PopupShadow {

    /** 阴影四边外扩像素。 */
    private static final int PAD = 8;
    private static final int MAX_CACHE = 32;

    private static final Map<String, BufferedImage> CACHE =
            new LinkedHashMap<String, BufferedImage>(32, 0.75f, true) {
                /** LRU 淘汰：访问序 LinkedHashMap 上限 32 幅，超出淘汰最久未用条目。 */
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, BufferedImage> eldest) {
                    return size() > MAX_CACHE;
                }
            };

    private PopupShadow() { }

    /** 阴影外扩量（四边），弹层 bounds 补偿用。 */
    static int pad() { return PAD; }

    /**
     * 取或烘焙阴影图：内容 (w,h)、圆角 radius，返回尺寸 (w+2*PAD, h+2*PAD) 的 ARGB 图，
     * 内容区域位于 (PAD, PAD)。同参数命中缓存返回同一实例。
     */
    static synchronized BufferedImage get(int w, int h, int radius) {
        String key = w + "|" + h + "|" + radius;
        BufferedImage img = CACHE.get(key);
        if (img != null) return img;
        img = new BufferedImage(w + 2 * PAD, h + 2 * PAD, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int layers = 6;
        for (int i = layers; i >= 1; i--) {
            int grow = PAD * i / layers;
            int alpha = 18 / i; // 内层最浓 18，外层 3，中心累计 ≈ 16% 黑（SrcOver 逐层叠加实测）
            g.setColor(new java.awt.Color(0, 0, 0, alpha));
            g.fill(new RoundRectangle2D.Float(
                    PAD - grow, PAD - grow, w + 2f * grow, h + 2f * grow,
                    (radius + grow) * 2f, (radius + grow) * 2f));
        }
        g.dispose();
        CACHE.put(key, img);
        return img;
    }

    /** 自检：缓存命中同实例、尺寸正确、内容区有阴影、外围角透明。 */
    static void selfCheck() {
        BufferedImage a = get(120, 80, 8);
        BufferedImage b = get(120, 80, 8);
        assert a == b : "同参数应命中缓存返回同一实例";
        assert a.getWidth() == 120 + 2 * PAD && a.getHeight() == 80 + 2 * PAD : "尺寸 = 内容 + 2*PAD";
        assert (a.getRGB(PAD + 60, PAD + 40) >>> 24) > 0 : "内容区中心应有阴影累积";
        assert (a.getRGB(0, 0) >>> 24) == 0 : "最外围角应完全透明";
        BufferedImage c = get(200, 60, 8);
        assert c != a : "不同尺寸应各自烘焙";
        System.out.println("PopupShadow self-check OK");
    }

    /** 自检入口：缓存命中同实例/参数化键/烘焙图规格等断言。 */
    public static void main(String[] args) { selfCheck(); }
}
