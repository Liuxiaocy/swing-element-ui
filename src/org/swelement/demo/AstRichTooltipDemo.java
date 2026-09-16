package org.swelement.demo;

import org.swelement.core.AnimatedPopup;
import org.swelement.core.theme.ThemeManager;
import org.swelement.ui.AstRichTooltip;
import org.swelement.ui.AstRichTooltipManager;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.Method;

/**
 * AstRichTooltip 综合 Demo — 富文本 Tooltip（标题 + 分隔线 + 多段描述）。
 *
 * 两种用法对比：
 *  - 悬停跟踪：下方「保存文档」按钮 / 网络状态标签 / 快捷键输入框已通过
 *    {@link AstRichTooltipManager#register} 注册，鼠标悬停 500ms 后弹出、离开消失。
 *  - 手动弹出：「手动显示」按钮点击后立即 {@link AstRichTooltip#show}（无延迟），
 *    「手动隐藏」按钮调用 {@link AstRichTooltip#hide()}。
 *  - 顶部按钮可切换主题（含 element-mac / element-mac-dark）观察气泡配色
 *    （标题 textPrimary / 描述 textRegular / 分隔线 borderLight）。
 *
 * 自检：{@code java -ea -cp out org.swelement.demo.AstRichTooltipDemo --selfcheck}
 * 走 {@link AstRichTooltip#show} 直接断言弹层与内容面板：内容模型（\n 拆段 / 空行过滤 /
 * null 校验）、悬停注册后弹层挂载到宿主窗口 JLayeredPane、面板标题/段落内容与注册一致
 * （反射读取包私有 TooltipPanel 内容，并离屏渲染触发内部对比度断言）、离开消失、
 * 手动 show / hide 往返，逐条断言后打印 OK。
 */
public class AstRichTooltipDemo {

    public static void main(String[] args) {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Throwable ignore) {}
        SwingUtilities.invokeLater(new Runnable() { public void run() { start(); } });
    }

    private static void start() {
        JFrame f = new JFrame("AstRichTooltip Demo — 富文本 Tooltip");
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        final AstRichTooltipManager mgr = AstRichTooltipManager.getInstance();

        // 悬停跟踪：注册若干组件（500ms 延迟弹出）
        JButton btnSave = new JButton("保存文档");
        mgr.register(btnSave, new AstRichTooltip("保存文档",
                "将所有未保存的更改写入磁盘。\n快捷键：⌘S\n上次保存：今天 14:32"));
        JLabel lbNet = new JLabel("网络状态：Wi-Fi");
        lbNet.setForeground(new Color(0x303133));
        mgr.register(lbNet, new AstRichTooltip("网络",
                "当前连接：Wi-Fi\n信号强度：良好\nIP：192.168.1.8"));
        JTextField tfShortcut = new JTextField("⌘⇧P", 10);
        mgr.register(tfShortcut, new AstRichTooltip("命令面板",
                "搜索并执行任意命令。\n回车执行，Esc 关闭。"));

        // 手动弹出对比（无悬停延迟）
        final JButton btnShow = new JButton("手动显示（show）");
        btnShow.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                AstRichTooltip.show(btnShow, "手动弹出",
                        "调用 AstRichTooltip.show 立即显示，无 500ms 悬停延迟。\n"
                                + "适合放在操作结果反馈里。");
                System.out.println("[AstRichTooltipDemo] show → 手动弹出");
            }
        });
        JButton btnHide = new JButton("手动隐藏（hide）");
        btnHide.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent e) {
                AstRichTooltip.hide();
                System.out.println("[AstRichTooltipDemo] hide");
            }
        });

        JPanel themeBar = themeBar();

        JPanel root = new JPanel(new GridBagLayout());
        root.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0; gc.gridy = 0; gc.anchor = GridBagConstraints.WEST;
        gc.insets = new Insets(4, 0, 4, 0);
        root.add(themeBar, gc);
        gc.gridy = 1; root.add(row("悬停跟踪：", btnSave, lbNet, tfShortcut), gc);
        gc.gridy = 2; root.add(row("手动弹出：", btnShow, btnHide), gc);
        JLabel hint = new JLabel("<html><body style='width:420px'>交互：把鼠标悬停在「保存文档」/ "
            + "「网络状态」/ 快捷键输入框上 500ms，弹出富文本气泡（标题 + 分隔线 + 多段描述），"
            + "移开即消失；「手动显示」按钮立即弹出（无延迟），「手动隐藏」立即收起。"
            + "顶部按钮切换主题观察气泡配色。</body></html>");
        hint.setFont(ThemeManager.getCurrent().getFontSmall());
        hint.setForeground(new Color(0x606266));
        gc.gridy = 3; root.add(hint, gc);

        f.setContentPane(root);
        f.setSize(720, 320);
        f.setLocationRelativeTo(null);
        f.setVisible(true);
    }

    private static JPanel row(String title, JComponent... comps) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        p.setOpaque(false);
        JLabel t = new JLabel(title);
        t.setForeground(new Color(0x303133));
        p.add(t);
        for (JComponent c : comps) p.add(c);
        return p;
    }

    /** 主题切换按钮条（light / dark / mac / mac-dark）。 */
    private static JPanel themeBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        bar.setOpaque(false);
        String[] themes = { "element-light", "element-dark", "element-mac", "element-mac-dark" };
        for (final String name : themes) {
            JButton b = new JButton(name);
            b.addActionListener(new java.awt.event.ActionListener() {
                public void actionPerformed(java.awt.event.ActionEvent e) {
                    ThemeManager.setCurrent(name);
                }
            });
            bar.add(b);
        }
        return bar;
    }

    // ===================== 自检 =====================

    /**
     * 走 {@link AstRichTooltip#show} 直接断言弹层与面板内容（公开 API + 反射读取
     * 包私有 TooltipPanel + 离屏渲染触发对比度断言）：
     * ① 内容模型：title 读取、{@code \n} 拆段、空行过滤、getParagraphs 返回克隆数组、
     *    null title/description/invoker/register 参数抛异常；
     * ② 注册悬停：MOUSE_ENTERED 500ms 后弹层挂载到宿主窗口 JLayeredPane，
     *    内容面板标题/段落与注册一致（反射），离屏渲染不抛异常（paint 内含 assertContrast）；
     * ③ 离开消失：MOUSE_EXITED 后弹层脱离层级；
     * ④ 手动 show / hide 往返：内容面板即时更新为手动内容；
     * ⑤ 收尾：注销注册、弹层脱离层级、窗口 dispose。
     */
    static void selfCheck() {
        // ---- ① 内容模型 ----
        AstRichTooltip tip = new AstRichTooltip("保存文档",
                "第一段\n\n第二段\n第三段\n");
        assert "保存文档".equals(tip.getTitle()) : "getTitle 应读回标题";
        assert tip.getParagraphs().length == 3
                : "\\n 拆段且空行过滤后应剩 3 段, got " + tip.getParagraphs().length;
        assert "第一段".equals(tip.getParagraphs()[0]) : "段落顺序应保留";
        String[] mutated = tip.getParagraphs();
        mutated[0] = "X";
        assert !"X".equals(tip.getParagraphs()[0]) : "getParagraphs 应返回克隆数组";
        boolean threw = false;
        try { new AstRichTooltip(null, "d"); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null title 应抛 IAE";
        threw = false;
        try { new AstRichTooltip("t", null); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null description 应抛 IAE";
        threw = false;
        try { AstRichTooltip.show(null, "t", "d"); } catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "null invoker 应抛 IAE";
        threw = false;
        try { AstRichTooltipManager.getInstance().register(null, tip); }
        catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "register(null component) 应抛 IAE";
        threw = false;
        try { AstRichTooltipManager.getInstance().register(new JLabel(), null); }
        catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "register(null tooltip) 应抛 IAE";
        threw = false;
        try { AstRichTooltipManager.getInstance().unregister(null); }
        catch (IllegalArgumentException iae) { threw = true; }
        assert threw : "unregister(null) 应抛 IAE";

        // ---- ②③④ 弹层生命周期（真实窗口）----
        final AstRichTooltipManager mgr = AstRichTooltipManager.getInstance();
        final JFrame[] jf = { null };
        final JButton[] btn = { null };
        onEDT(new Runnable() { public void run() {
            jf[0] = new JFrame("AstRichTooltipDemo self-check");
            jf[0].getContentPane().setLayout(new BorderLayout());
            JButton b = new JButton("保存文档");
            jf[0].getContentPane().add(b, BorderLayout.CENTER);
            jf[0].setSize(420, 260);
            jf[0].setVisible(true);
            btn[0] = b;
            mgr.register(b, new AstRichTooltip("保存文档",
                    "将所有未保存的更改写入磁盘。\n快捷键：⌘S"));
        }});
        assert countPopups(jf[0]) == 0 : "初始无富文本弹层";

        // 悬停 500ms → 弹层挂载 + 面板内容一致
        onEDT(new Runnable() { public void run() {
            btn[0].dispatchEvent(new MouseEvent(btn[0], MouseEvent.MOUSE_ENTERED,
                    System.currentTimeMillis(), 0, 4, 4, 0, false));
        }});
        sleep(1100); // 500ms 延迟 + 200ms 开启动画 + 余量
        onEDT(new Runnable() { public void run() {
            assert countPopups(jf[0]) == 1 : "悬停 500ms 后应有 1 个富文本弹层, got "
                    + countPopups(jf[0]);
            assert "保存文档".equals(panelTitle(jf[0])) : "面板标题应与注册一致";
            String[] paras = panelParagraphs(jf[0]);
            assert paras != null && paras.length == 2 : "面板应含 2 段描述, got "
                    + (paras == null ? "null" : paras.length);
            assert "快捷键：⌘S".equals(paras[1]) : "段落内容应一致";
            // 离屏渲染面板（paint 内 assertContrast 校验标题/描述对比度）
            JComponent panel = tooltipPanel(jf[0]);
            BufferedImage img = new BufferedImage(Math.max(1, panel.getWidth()),
                    Math.max(1, panel.getHeight()), BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            try { panel.paint(g); } finally { g.dispose(); }
        }});

        // 离开消失
        onEDT(new Runnable() { public void run() {
            btn[0].dispatchEvent(new MouseEvent(btn[0], MouseEvent.MOUSE_EXITED,
                    System.currentTimeMillis(), 0, 4, 4, 0, false));
        }});
        sleep(600); // 淡出动画 + detach
        onEDT(new Runnable() { public void run() {
            assert countPopups(jf[0]) == 0 : "离开后弹层应脱离宿主层级, got " + countPopups(jf[0]);
        }});

        // ---- ④ 手动 show / hide 往返 ----
        onEDT(new Runnable() { public void run() {
            AstRichTooltip.show(btn[0], "手动标题", "手动描述第一段\n手动描述第二段");
        }});
        sleep(500); // 开启动画
        onEDT(new Runnable() { public void run() {
            assert countPopups(jf[0]) == 1 : "手动 show 后应有 1 个弹层, got " + countPopups(jf[0]);
            assert "手动标题".equals(panelTitle(jf[0])) : "手动 show 后面板标题应更新";
            String[] paras = panelParagraphs(jf[0]);
            assert paras != null && paras.length == 2
                    && "手动描述第二段".equals(paras[1]) : "手动 show 段落内容应一致";
            AstRichTooltip.hide();
        }});
        sleep(600);
        onEDT(new Runnable() { public void run() {
            assert countPopups(jf[0]) == 0 : "手动 hide 后弹层应脱离宿主层级";
        }});

        // ---- ⑤ 收尾（停掉弹层动画 Swing Timer，避免批量自检 JVM 滞留）----
        onEDT(new Runnable() { public void run() {
            mgr.unregister(btn[0]);
            jf[0].dispose();
        }});
        System.out.println("AstRichTooltipDemo self-check OK");
    }

    /** EDT 同步执行：内部 Throwable 转为 RuntimeException 直接抛出（断言失败不静默）。 */
    private static void onEDT(final Runnable r) {
        final Throwable[] inner = { null };
        try {
            SwingUtilities.invokeAndWait(new Runnable() { public void run() {
                try { r.run(); } catch (Throwable t) { inner[0] = t; }
            }});
        } catch (Throwable t) { inner[0] = t; }
        if (inner[0] != null) throw new RuntimeException(inner[0]);
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignore) { }
    }

    /** 统计宿主窗口 JLayeredPane 中的 AnimatedPopup 弹层数。 */
    private static int countPopups(JFrame frame) {
        int n = 0;
        for (Component c : frame.getLayeredPane().getComponents()) {
            if (c instanceof AnimatedPopup) n++;
        }
        return n;
    }

    /** 取当前弹层的富文本内容面板（AnimatedPopup content 的唯一子组件）。 */
    private static JComponent tooltipPanel(JFrame frame) {
        for (Component c : frame.getLayeredPane().getComponents()) {
            if (!(c instanceof AnimatedPopup)) continue;
            Container content = ((AnimatedPopup) c).getContent();
            if (content != null && content.getComponentCount() > 0) {
                Component child = content.getComponent(0);
                if (child instanceof JComponent) return (JComponent) child;
            }
        }
        return null;
    }

    /** 反射读取包私有 TooltipPanel.currentTitle()。 */
    private static String panelTitle(JFrame frame) {
        try {
            JComponent panel = tooltipPanel(frame);
            if (panel == null) return null;
            Method m = panel.getClass().getDeclaredMethod("currentTitle");
            m.setAccessible(true);
            return (String) m.invoke(panel);
        } catch (Exception e) {
            throw new RuntimeException("读取 TooltipPanel.currentTitle 失败", e);
        }
    }

    /** 反射读取包私有 TooltipPanel.currentParagraphs()。 */
    private static String[] panelParagraphs(JFrame frame) {
        try {
            JComponent panel = tooltipPanel(frame);
            if (panel == null) return null;
            Method m = panel.getClass().getDeclaredMethod("currentParagraphs");
            m.setAccessible(true);
            return (String[]) m.invoke(panel);
        } catch (Exception e) {
            throw new RuntimeException("读取 TooltipPanel.currentParagraphs 失败", e);
        }
    }
}
