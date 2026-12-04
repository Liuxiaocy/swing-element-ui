package org.swelement.framework.util;

import java.awt.Component;
import java.awt.Container;

import javax.swing.JComponent;

/**
 * 递归禁用工具（2026-11-30 审计挂账清偿）：库组件 {@code setEnabled(false)} 只影响自身状态，
 * 不向子件传播（Swing 契约）——宿主禁用后子件仍可交互/高亮。本工具按需显式传播：
 *
 * <pre>
 * EnablePropagation.setDeep(card, false);   // 卡片整体灰显、子件全部阻断
 * EnablePropagation.setDeep(card, true);    // 恢复（子件保持 false 的不被误启）
 * </pre>
 *
 * <p><b>恢复语义</b>：false→true 传播时只把「此前由本工具禁用」的子件恢复为 true
 * （子件自身在宿主禁用前就是 disabled 的不被误启）——实现方式：禁用时在子件上记
 * client property 标记；恢复时仅清除带标记的子件并摘标记。</p>
 *
 * <p>自检：嵌套容器 / 子件原有 disabled 保留 / 标记清除完整性。</p>
 */
public final class EnablePropagation {

    /** 禁用标记 client property 键（仅本工具写入/读取/清除）。 */
    private static final String MARKER = "swelement.enablePropagation.disabledByTool";

    private EnablePropagation() { }

    /** 自检：嵌套传播 / 原有 disabled 保留 / 恢复只作用于本工具禁用的子件。 */
    public static void main(String[] args) {
        javax.swing.JPanel root = new javax.swing.JPanel();
        javax.swing.JButton a = new javax.swing.JButton("a");
        javax.swing.JButton b = new javax.swing.JButton("b");
        javax.swing.JPanel nested = new javax.swing.JPanel();
        javax.swing.JButton c = new javax.swing.JButton("c");
        nested.add(c);
        b.setEnabled(false);   // 原有 disabled
        root.add(a); root.add(b); root.add(nested);
        setDeep(root, false);
        assert !a.isEnabled() && !c.isEnabled() : "嵌套子件应全部禁用";
        assert !b.isEnabled() : "子件原有 disabled 应保留";
        assert Boolean.TRUE.equals(a.getClientProperty(MARKER)) : "禁用子件应带标记";
        assert b.getClientProperty(MARKER) == null : "原有 disabled 子件不应带标记";
        setDeep(root, true);
        assert a.isEnabled() && c.isEnabled() : "恢复应只启本工具禁用的子件";
        assert !b.isEnabled() : "原有 disabled 不应被误启";
        assert a.getClientProperty(MARKER) == null && c.getClientProperty(MARKER) == null
                : "恢复后标记应清除";
        setDeep(root, false);
        setDeep(root, false);   // 幂等
        setDeep(root, true);
        setDeep(null, true);    // null 无操作
        System.out.println("EnablePropagation self-check OK");
    }

    /**
     * 把 {@code enabled} 递归传播到 {@code root} 的全部子孙组件（不含 root 自身——
     * 调用方通常已对 root 调过 setEnabled）。恢复（enabled=true）只作用于此前由本工具
     * 禁用的子件。非 JComponent 子件直接setEnabled（无 client property 载体，恢复按
     * enabled=true 全启——调用方对含非 JComponent 子件的树请自行管理）。
     *
     * @param root    宿主容器（含其子孙；root 自身不改动）
     * @param enabled true = 启用传播；false = 递归禁用
     */
    public static void setDeep(Container root, boolean enabled) {
        if (root == null) return;
        setDeepChildren(root, enabled);
    }

    private static void setDeepChildren(Container root, boolean enabled) {
        for (Component c : root.getComponents()) {
            if (enabled) {
                if (c instanceof JComponent
                        && Boolean.TRUE.equals(((JComponent) c).getClientProperty(MARKER))) {
                    c.setEnabled(true);
                    ((JComponent) c).putClientProperty(MARKER, null);
                }
            } else {
                if (c.isEnabled()) {
                    if (c instanceof JComponent) ((JComponent) c).putClientProperty(MARKER, Boolean.TRUE);
                    c.setEnabled(false);
                }
            }
            if (c instanceof Container) setDeepChildren((Container) c, enabled);
        }
    }
}
