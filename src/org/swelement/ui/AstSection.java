package org.swelement.ui;

import org.swelement.core.theme.Space;
import org.swelement.core.theme.Theme;
import org.swelement.framework.AstContainerComponent;

import javax.swing.*;
import java.awt.*;

/**
 * 区块骨架 —— "标题 + 说明 + 内容"的页面分区容器（spec §6.4）。
 * <p>10 个 demo 各自复制私有 section() 帮助方法即此组件的需求实证。
 *
 * 用法：
 *   AstSection sec = new AstSection("基础用法", "展示常规用法");
 *   sec.add(form);
 *
 * 设计要点：
 *  - 排版：标题(副标题预设 getFontSubtitle，默认=base 加粗 16px 档) - 说明 XS(4) - 内容 MD(16)（间距 S1：SM→MD）；内容块之间 MD(16)
 *  - 区块底部大间距（section 档）由外部 AstColumn gap 或页面承担，
 *    Section 自身不带底部间距，避免双层间距叠加
 */
public class AstSection extends AstContainerComponent {
    /** 区块标题。 */
    private final JLabel title;
    /** 区块说明（可为 null）。 */
    private final JLabel desc;
    /** 内容堆叠列（块间 MD）。 */
    private final AstColumn content;

    /** 仅标题的区块。 */
    public AstSection(String title) { this(title, null); }

    /** 标题 + 说明的区块（说明为空串/null 时不显示说明行）。 */
    public AstSection(String title, String description) {
        setLayout(new BorderLayout(0, theme().getSpaceMd())); // 头部-内容 md(16)（间距 S1：sm→md）
        this.title = new JLabel(title == null ? "" : title);
        this.title.setFont(theme().getFontSubtitle()); // 排版预设：默认派生=base 加粗，与原就地 deriveFont 逐像素等价
        this.title.setForeground(theme().getTextPrimary());
        assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "AstSection title");
        AstColumn head = new AstColumn(Space.XS); // 标题-说明 xs(4)
        head.add(this.title);
        if (description != null && !description.isEmpty()) {
            this.desc = new JLabel(description);
            this.desc.setFont(theme().getFontBody());
            this.desc.setForeground(theme().getTextRegular());
            assertContrast(theme().getTextRegular(), theme().getFillBlank(), "AstSection desc");
            head.add(this.desc);
        } else {
            this.desc = null;
        }
        super.add(head, BorderLayout.NORTH); // super：约束式 add 已公开劫持为委托内容列
        content = new AstColumn(Space.MD); // 内容块间 element(16)
        super.add(content, BorderLayout.CENTER);
    }

    /** 追加内容块（纵向堆叠，块间 MD）。 */
    @Override public Component add(Component c) { return content.add(c); }

    /** 索引/约束式 add 一律委托内容列：直落本组件会顶掉 BorderLayout 的内容布局槽（静默丢内容）。 */
    @Override public Component add(Component c, int index) { return content.add(c); }

    @Override public void add(Component c, Object constraints) { content.add(c); }

    @Override public Component add(String name, Component c) { return content.add(c); }

    @Override public void remove(Component c) { content.remove(c); }

    @Override public void removeAll() { content.removeAll(); }

    /** 获取内容堆叠容器（高级用法：直接操作内部列）。 */
    public AstColumn getContentColumn() { return content; }

    /** 区块标题（W11 getters；构造定格）。
     * @return 标题文本（非 null） */
    public String getTitle() { return title.getText(); }

    /** 区块说明（W11 getters；构造定格）。
     * @return 说明文本；未设说明返回 null */
    public String getDescription() { return desc == null ? null : desc.getText(); }

    /** 主题变更：刷新 title/desc 的字体与前景色（构造器一次性设置的值需跟随主题）。 */
    @Override protected void onThemeUpdated(Theme oldTheme, Theme newTheme) {
        super.onThemeUpdated(oldTheme, newTheme); // 基类 repaint
        this.title.setFont(newTheme.getFontSubtitle()); // 与构造器同源：副标题预设（默认=base 加粗）
        this.title.setForeground(newTheme.getTextPrimary());
        if (this.desc != null) {
            this.desc.setFont(newTheme.getFontBody());
            this.desc.setForeground(newTheme.getTextRegular());
        }
    }

    @Override protected void selfCheck() {
        final Throwable[] err = {null};
        try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            try {
                // W11 getters 钉：getTitle/getDescription 读回
                AstSection w11sec = new AstSection("W11 标题", "W11 说明");
                assert "W11 标题".equals(w11sec.getTitle()) : "getTitle 读回";
                assert "W11 说明".equals(w11sec.getDescription()) : "getDescription 读回";
                AstSection w11only = new AstSection("W11 仅标题");
                assert "W11 仅标题".equals(w11only.getTitle()) && w11only.getDescription() == null
                        : "无说明 getDescription null";

                AstSection sec = new AstSection("基础用法", "展示常规用法");
                // 排版预设：标题字体 == theme().getFontSubtitle()（来源唯一，不再就地 deriveFont）
                assert sec.title.getFont().equals(theme().getFontSubtitle())
                        : "标题字体应为 getFontSubtitle(), got " + sec.title.getFont();
                JLabel blockA = new JLabel("块甲"); blockA.setFont(theme().getFontBase());
                JLabel blockB = new JLabel("块乙"); blockB.setFont(theme().getFontBase());
                sec.add(blockA); sec.add(blockB);
                sec.setSize(400, sec.getPreferredSize().height); sec.doLayout();
                // Container.doLayout() 不级孙布局：显式布局内部两列（title/desc 属 head，block* 属 sec.content）
                ((Container) sec.title.getParent()).doLayout();
                sec.content.doLayout();
                // 标题-说明 xs(4)
                int gapTD = sec.desc.getY() - (sec.title.getY() + sec.title.getHeight());
                assert gapTD == theme().getSpaceXs()
                        : "标题-说明间距应为 xs=" + theme().getSpaceXs() + ", got " + gapTD;
                // 说明-内容 md(16)（间距 S1：sm→md）——注意坐标系：内容块 y 相对内部 content 列，先换算到 Section 坐标
                int gapDC = (sec.content.getY() + blockA.getY())
                        - (sec.desc.getY() + sec.desc.getHeight());
                assert gapDC == theme().getSpaceMd()
                        : "说明-内容间距应为 md=" + theme().getSpaceMd() + ", got " + gapDC;
                // 内容块间 md(16)
                int gapBB = blockB.getY() - (blockA.getY() + blockA.getHeight());
                assert gapBB == theme().getSpaceMd()
                        : "内容块间距应为 md=" + theme().getSpaceMd() + ", got " + gapBB;
                // 无说明：标题-内容 md(16)（间距 S1：sm→md）
                AstSection sec2 = new AstSection("仅标题");
                JLabel only = new JLabel("内容"); only.setFont(theme().getFontBase());
                sec2.add(only);
                sec2.setSize(400, sec2.getPreferredSize().height); sec2.doLayout();
                ((Container) sec2.title.getParent()).doLayout();
                sec2.content.doLayout();
                int gapTC = (sec2.content.getY() + only.getY())
                        - (sec2.title.getY() + sec2.title.getHeight());
                assert gapTC == theme().getSpaceMd()
                        : "无说明时标题-内容间距应为 md, got " + gapTC;
                // 索引/约束式 add 必须委托内容列（直落本组件会顶掉 BorderLayout 布局槽，静默丢内容）
                AstSection sec3 = new AstSection("索引式");
                JLabel idx1 = new JLabel("甲"); idx1.setFont(theme().getFontBase());
                JLabel idx2 = new JLabel("乙"); idx2.setFont(theme().getFontBase());
                sec3.add(idx1, 0);
                sec3.add(idx2, BorderLayout.CENTER);
                assert sec3.content.getComponentCount() == 2
                        : "索引/约束式 add 应委托内容列, count=" + sec3.content.getComponentCount();
                assert sec3.getComponentCount() == 2
                        : "Section 自身只应有 head+content 两子项, count=" + sec3.getComponentCount();
            } catch (Throwable t) { err[0] = t; }
        }}); } catch (Throwable t) { err[0] = t; }
        if (err[0] != null) throw new RuntimeException(err[0]);
        System.out.println("AstSection self-check OK");
    }

    /** 程序入口：运行自检。 */
    public static void main(String[] args) { new AstSection("自检").selfCheck(); }
}
