package org.swelement.demo;

import org.swelement.core.theme.ThemeManager;
import org.swelement.ui.AstButton;
import org.swelement.ui.AstNotification;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

public class AstNotificationDemo {
    public static void main(String[] args) {
        if (args.length > 0 && "--selfcheck".equals(args[0])) { selfCheck(); return; }
        SwingUtilities.invokeLater(() -> {
            JFrame f = new JFrame("AstNotification Demo - 四角位置 / 四种类型 / 手动关闭");
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            JPanel root = new JPanel();
            root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
            root.setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));
            root.setBackground(Color.WHITE);
            root.add(button("成功（右上角，默认）", () ->
                    AstNotification.show(f, AstNotification.NotificationType.SUCCESS, "成功", "数据已保存")));
            root.add(Box.createVerticalStrut(10));
            root.add(button("警告（左下角）", () ->
                    AstNotification.show(f, AstNotification.NotificationType.WARNING, "警告", "表单存在未填写项", 0, AstNotification.Position.BOTTOM_LEFT, null)));
            root.add(Box.createVerticalStrut(10));
            root.add(button("错误（左上角）", () ->
                    AstNotification.show(f, AstNotification.NotificationType.ERROR, "错误", "提交失败，请重试", 0, AstNotification.Position.TOP_LEFT, null)));
            root.add(Box.createVerticalStrut(10));
            root.add(button("信息（右下角，常驻 6s）", () ->
                    AstNotification.show(f, AstNotification.NotificationType.INFO, "提示", "这是一条较长的通知内容，用于演示描述换行", 6000, AstNotification.Position.BOTTOM_RIGHT, null)));
            root.add(Box.createVerticalStrut(10));
            root.add(button("小面板也能看到（屏幕级窗口，不受裁剪）", AstNotificationDemo::showFromTinyFrame));
            f.setContentPane(root);
            f.pack();
            f.setSize(440, 360);
            f.setLocationRelativeTo(null);
            f.setVisible(true);
        });
    }

    static AstButton button(String label, Runnable action) {
        AstButton b = new AstButton(label, AstButton.PRIMARY, false);
        b.addActionListener(e -> action.run());
        return b;
    }

    /**
     * 打开一个 240×160 的小窗口并从中弹通知。
     * 通知挂在<b>屏幕级窗口</b>（ScreenLayer）上、按屏幕坐标定位，
     * 因此会完整显示在屏幕右上角，不会被这个小窗口的边界裁掉 —— 这正是「面板不放大就看不到通知」的修法。
     */
    static void showFromTinyFrame() {
        JFrame tiny = new JFrame("小面板（240×160）");
        tiny.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        JPanel p = new JPanel();
        p.setBackground(Color.WHITE);
        p.add(new JLabel("<html><body style='width:180px'>这是一个 240×160 的小面板。<br><br>"
                + "通知挂在<b>屏幕级窗口</b>上，会显示在屏幕右上角，不受本窗口裁剪。</body></html>"));
        tiny.setContentPane(p);
        tiny.setSize(240, 160);
        tiny.setLocation(80, 80);
        tiny.setVisible(true);
        AstNotification.show(tiny, AstNotification.NotificationType.INFO,
                "提示", "面板再小，我也能显示在屏幕上", 6000);
    }

    static void selfCheck() {
        ThemeManager.ensureDefaultTheme();
        // 验证 demo 面板构建不抛异常（组件自身的 show / 堆叠 / 离屏绘制由 build.bat 的组件自检覆盖）
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.add(button("成功", () -> { }));
        panel.add(button("警告", () -> { }));
        panel.setSize(panel.getPreferredSize());
        BufferedImage img = new BufferedImage(Math.max(1, panel.getWidth()), Math.max(1, panel.getHeight()), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        try { panel.paint(g); } finally { g.dispose(); }
        System.out.println("AstNotificationDemo self-check OK");
    }
}
