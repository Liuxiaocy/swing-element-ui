# 弹层生命周期

## AnimatedPopup 架构

```
AnimatedPopup extends JComponent
  ├── 挂载：JLayeredPane.POPUP_LAYER（随 invoker 窗口）
  ├── 阴影：PopupShadow 预烘焙 8px PNG（非实时高斯）
  ├── 动画：openAnim / closeAnim（fade + 位移）
  ├── 关闭通道 ×3：
  │   ├── 外部点击（AWT 全局监听）
  │   ├── Esc（全局栈，只关存活栈顶）
  │   └── 上下文变化（滚动/缩放/移动 → dismiss）
  └── D13 修复：insideAwtTeardown() 栈判别器
```

## D13：关窗级联崩溃

**症状**：弹层开着 + dispose 宿主窗口 → `IndexOutOfBoundsException` in `Container.removeNotify`

**根因**：层级监听在 AWT removeNotify 级联中同步 `parent.remove(popup)`，打断父容器 children 迭代。

**修复**：`insideAwtTeardown()` 检查调用栈——有 `removeNotify` 帧时走 `hidePopupOnTeardown()`（静默收尾，不动组件树）。

```java
private static boolean insideAwtTeardown() {
    for (StackTraceElement e : Thread.currentThread().getStackTrace()) {
        if ("removeNotify".equals(e.getMethodName())) {
            String c = e.getClassName();
            if (c.startsWith("java.awt.") || c.startsWith("javax.swing.")) return true;
        }
    }
    return false;
}
```

## 为什么不用 JPopupMenu？

JPopupMenu 有 L&F 依赖、无法自定义阴影/动画、生命周期不受控。AnimatedPopup 完全自绘 = 跨平台视觉一致。
