# CommandPalette 命令面板

Ctrl+K 唤起的居中搜索面板——模糊输入 → 匹配命令/页面/动作 → 键盘直达执行。现代桌面应用的
「第二导航入口」，[ShellPage](shellpage.md) 工作台壳的搭配件（功能深、菜单层级多的工业软件
效率倍增器）。

```java
import org.swelement.ui.AstCommandPalette;

AstCommandPalette palette = new AstCommandPalette();
final java.util.List<String> fired = new java.util.ArrayList<String>();
palette.register("nav.device", "设备监控", "Device monitor", new Runnable() {
    public void run() { fired.add("nav"); }        // 换成你的页面跳转
});
palette.register("act.export", "导出当前页", "Export", new Runnable() {
    public void run() { fired.add("export"); }      // 换成你的导出动作
});
palette.setHotKey(javax.swing.KeyStroke.getKeyStroke("control K"));
new javax.swing.JFrame().add(palette);   // 零尺寸组件——挂窗口树内承载热键
```

## 交互语义

- **唤起**：热键（默认 Ctrl+K，`setHotKey` 可换；WHEN_IN_FOCUSED_WINDOW）或 `showPalette()`；
  弹层 TOP_CENTER 居中（AnimatedPopup 阴影/开合动画/外部点击关闭）。
- **过滤**：键入实时过滤（title/keywords 大小写不敏感 contains；**title 命中排前**；空查询列全部）。
- **执行**：↑/↓ 移动激活行（clamp 不环绕）；Enter **先收起再执行**（回调里弹窗/导航不与关闭链
  冲突）；鼠标点击行同径；Esc/外部点击收起（AnimatedPopup 全局栈）。
- **注册**：`register` 幂等（同 id 覆盖）、`unregister` 幂等；动作 EDT；关闭后搜索词与激活行复位。

## 方法

| 方法 | 说明 |
|---|---|
| `register(id, title, keywords, action)` | 注册命令（链式；空白 id/title、null action IAE） |
| `unregister(id)` / `getCommandCount()` | 注销（幂等）/计数 |
| `setHotKey(KeyStroke)` | 唤起热键（默认 Ctrl+K；null IAE） |
| `showPalette()` / `hidePalette()` / `toggle()` / `isOpen()` | 开合（EDT） |
| `getActiveIndex()` | 激活行（探针；关闭 -1） |

自检：`java -ea -cp out org.swelement.ui.AstCommandPalette`
