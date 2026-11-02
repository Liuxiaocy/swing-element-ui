# 第 14 章：实战 Cookbook——真实项目踩坑与配方

> 来自 swing-project-hub 项目的实战沉淀（M0-M5 里程碑），每条都经过真实项目验证。

---

## 14.1 消费方工程脚手架（无 Maven 环境）

**场景**：从零新建一个使用 swing-element-ui 的 JDK 8 桌面项目。

```bat
rem javac + argfile（避开 cmd 8191 字符限制）
javac -encoding UTF-8 -cp "lib\*" -d out "@out\sources.txt"

rem 运行（chcp 防中文乱码）
chcp 65001
java -Dfile.encoding=UTF-8 -cp "out;lib\*" com.example.Main
```

**关键点**：
- 源文件路径写**正斜杠相对路径**（绕开 `Program Files` 空格 + 反斜杠转义）
- `.bat` 文件保持 **ASCII**（中文 Windows cmd 以 GBK 解析，UTF-8 中文注释会破坏 bat）
- 入口：`SwingUtilities.invokeLater()` + 无需手工初始化 ThemeManager

---

## 14.2 自定义主题标准工作流

**场景**：给应用做一套专属主题（非内置 light/dark）。

**三步流程**：
1. `theme_tokens(dark)` 取基准 tokens 作底稿
2. 设计色板后**逐对过 contrast 预检**——主色按钮底最易翻车
3. 继承 `ElementDarkTheme` 覆写 getter，`registerTheme + setCurrent` 生效

> **2026-11 更新（A1）**：写好主题类后即可用 FQCN 预览，无需先集成——
> `theme_tokens(theme="com.example.MyTheme")` 导出 tokens、`render(target="button", theme="com.example.MyTheme")` 按该主题渲染组件（公共无参构造即可）。

**易翻车点**：
```
亮青 #2BB3C0 + 白字 = 2.53:1 ❌ 不达标
深青 #0B7A8A + 白字 = 5.04:1 ✓
亮色放 accent 槽做文字强调：#45CDDC 深底 = 9.23:1 ✓
```

---

## 14.3 卡片墙自适应列数

**场景**：AstGrid 铺响应式卡片墙（3 列网格在窄容器中被截断）。

> **2026-11 更新（B5 已框架化）**：截断的根因是 AstGrid 默认 `minimum = preferred`，视口无法把栅格压到首选宽以下。现在 `grid.setFillWidth(true)` 一行放开宽度下限，列宽随容器实时重分——下面 ① 的动态重建列数可省，②③ 的 Scrollable 铺宽建议保留。

**三个坑的组合解法**：

```java
// ① 按视口宽动态计算列数（B5 后可由 setFillWidth(true) 替代）
int cols = (viewportWidth + gap) / (cardW + gap);

// ② view 实现 Scrollable 铺满宽度
public boolean getScrollableTracksViewportWidth() { return true; }

// ③ 列数用 getViewport().getWidth()（非 body.getWidth()——布局中间态会偏小）
int avail = scrollPane.getViewport().getWidth();
```

**连带坑**：透明容器 + 默认白底视口 = 深色界面"白条"→ view 设 opaque + 主题底色。

---

## 14.4 深色滚动条（60 行配方）

**场景**：深色主题 + 系统 LaF 的 JScrollPane = 白色滚动条刺眼。

> **2026-11 更新（B4 已框架化）**：本节 60 行配方已收敛为框架组件 `AstScrollBarUI`——`AstScrollBarUI.install(scrollPane);` 一行安装（主题 token 配色、8px 细条、圆角 thumb、自动步进 16），详见 [ScrollBarUI 文档](../components/scrollbarui.md)。以下原配方保留作原理参考。

```java
public class DarkScrollBar extends BasicScrollBarUI {
    @Override protected void configureScrollBarColors() {
        thumbColor = theme.getBorderBase();
        trackColor = theme.getFillBase();
    }
    @Override protected JButton createDecreaseButton(int orientation) { return zeroButton(); }
    @Override protected JButton createIncreaseButton(int orientation) { return zeroButton(); }
    // 隐藏左右按钮
    private JButton zeroButton() { JButton b = new JButton(); b.setPreferredSize(new Dimension(0,0)); return b; }
}
// 使用
scrollBar.setUI(new DarkScrollBar());
scrollBar.setPreferredSize(new Dimension(10, 0));   // 变细
```

---

## 14.5 深色抽屉 / 复杂面板装配配方

**场景**：AstDrawer 里塞竖排区块（Descriptions + 标签编辑 + Timeline + 按钮）。

**四个坑与收敛方案**：

| # | 坑 | 解法 |
|---|---|---|
| 1 | AstDescriptions 首选宽 = columns × 160，1 列仅 ~208px | 给它确定宽度的容器 |
| 2 | Scrollable + BoxLayout.Y 多子件宽度分配不稳 | 改用 GridBagLayout |
| 3 | JViewport 按 alignmentY 垂直居中（假渲染失败） | 收敛方案里不需要处理 |
| 4 | setMaximumSize(Integer.MAX_VALUE) int 溢出 | 最终方案不需要 maximumSize |

**推荐照抄**：
```java
// GridBagLayout 单列 + 末尾隐形标尺行钉死宽度
JPanel inner = new JPanel(new GridBagLayout());
GridBagConstraints gc = new GridBagConstraints();
gc.fill = GridBagConstraints.HORIZONTAL;
gc.weightx = 1.0;
gc.anchor = GridBagConstraints.NORTH;
// 逐行 add(inner, gc) ...
// 末尾隐形标尺（600×0）——把网格宽钉死
gc.gridy++;
inner.add(Box.createRigidArea(new Dimension(600, 0)), gc);
scroll.setPreferredSize(new Dimension(600, 720));
```

---

## 14.6 文件编码策略

**场景**：读用户上传的文本文件。

```java
// ① 先探测 BOM（UTF-16LE = FF FE，UTF-8 BOM = EF BB BF）
// ② UTF-8 严格解码
// ③ 失败回退 GBK
// 教训：跳过 BOM 检测，UTF-16LE 文件走 GBK 会产出乱码
```

---

## 14.7 Agent 验收通道

**场景**：无人值守 UI 验收。

```java
// 应用内置 --screenshot 模式
if (args.length > 0 && "--screenshot".equals(args[0])) {
    SwingUtilities.invokeAndWait(() -> { /* 显示窗口 */ });
    Thread.sleep(500);   // 等渲染
    // Robot 截窗 → PNG → System.exit(0)
    captureAndExit(args[1]);
}
```

**推荐所有消费项目复制此模式**——CI / Agent 无需人工看图。
