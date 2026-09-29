# 入门指南

## 环境要求

- JDK 8 或更高版本
- 零外部依赖（纯 JDK 标准库）

## 获取框架

当前框架以源码形式提供，需要自行编译。以下是编译方式：

### 方式一：命令行编译

```bash
# 进入项目根目录
cd swing-element-ui

# 创建输出目录
mkdir out

# 编译所有源码
javac -d out -sourcepath src src/org/swelement/core/*.java src/org/swelement/core/theme/*.java src/org/swelement/framework/*.java src/org/swelement/framework/util/*.java
```

### 方式二：IDE 导入

使用 IntelliJ IDEA 或 Eclipse 等 IDE：

1. 打开项目，将 `src` 目录标记为源码根目录
2. 确保 JDK 版本设置为 1.8 或更高
3. 编译项目

## 第一个组件

让我们创建一个继承 `AstInteractiveComponent` 的自定义按钮，体验框架的核心能力。

### 完整代码示例

```java
import org.swelement.framework.AstInteractiveComponent;
import org.swelement.core.theme.Theme;
import javax.swing.*;
import java.awt.*;

public class MyFirstButton extends AstInteractiveComponent {

    private String text = "Click Me";

    @Override
    protected void paintComponent(Graphics g) {
        // 1. 创建带抗锯齿的 Graphics2D（必须）
        Graphics2D g2 = createGraphics(g);
        Theme t = theme();

        // 2. 获取动画进度，用于颜色插值
        float hover = hoverProgress();
        float active = activeProgress();

        // 3. 计算背景色：默认 → hover → active 三级插值
        Color baseColor = isEnabled() ? t.getFillBlank() : t.getFillBase();
        Color hoverColor = isEnabled() ? t.getPrimary() : t.getFillBase();
        Color activeColor = isEnabled() ? darkenForDemo(t.getPrimary()) : t.getFillBase();

        Color bg = lerp(lerp(baseColor, hoverColor, hover), activeColor, active);

        // 4. 计算文字颜色
        Color fg;
        if (!isEnabled()) {
            fg = t.getTextDisabled();
        } else if (hover > 0.5f) {
            fg = Color.WHITE;
        } else {
            fg = t.getTextRegular();
        }

        // 5. 绘制圆角背景
        g2.setColor(bg);
        fillRoundRect(g2, 0, 0, getWidth() - 1, getHeight() - 1, radius());

        // 6. 绘制居中文本
        g2.setColor(fg);
        g2.setFont(t.getFontBase());
        FontMetrics fm = g2.getFontMetrics();
        float baselineY = getHeight() / 2f + fm.getAscent() / 2f - fm.getDescent();
        drawCenteredText(g2, text, 0, getWidth(), baselineY);

        // 7. 释放 Graphics2D 资源（必须）
        g2.dispose();
    }

    private Color darkenForDemo(Color c) {
        // 简单变暗示例，实际项目中建议使用 PaintingHelper.darken()
        int r = Math.max(0, c.getRed() - 30);
        int g = Math.max(0, c.getGreen() - 30);
        int b = Math.max(0, c.getBlue() - 30);
        return new Color(r, g, b, c.getAlpha());
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(120, 36);
    }

    public String getText() { return text; }
    public void setText(String text) {
        this.text = text;
        repaint();
    }

    @Override
    protected void selfCheck() {
        // 自检逻辑，详见自定义组件开发指南
    }
}
```

### 运行组件

```java
import javax.swing.*;

public class Demo {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("My First Button");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setLayout(new FlowLayout());

            MyFirstButton button = new MyFirstButton();
            frame.add(button);

            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}
```

## 运行 Demo

项目中包含框架演示程序，编译后可运行：

```bash
# 编译后运行
java -cp out org.swelement.demo.ComponentShowcase
```

## 常用概念速查表

| 概念 | 说明 | 位置 |
|------|------|------|
| `theme()` | 获取当前主题实例 | AstAbstractComponent |
| `anim` | AnimationManager 实例，管理所有命名动画 | AstAbstractComponent |
| `createGraphics(g)` | 创建带抗锯齿的 Graphics2D 副本 | AstAbstractComponent |
| `lerp(a, b, t)` | RGBA 四通道颜色线性插值 | AstAbstractComponent |
| `fillRoundRect(g2,x,y,w,h,r)` | 填充圆角矩形 | AstAbstractComponent |
| `drawRoundRect(g2,x,y,w,h,r)` | 绘制圆角矩形边框 | AstAbstractComponent |
| `drawCenteredText(g2,text,x,w,baselineY)` | 水平居中文本绘制 | AstAbstractComponent |
| `radius()` | 获取主题基础圆角半径 | AstAbstractComponent |
| `hoverProgress()` | hover 动画进度 [0, 1] | AstInteractiveComponent |
| `activeProgress()` | active 动画进度 [0, 1] | AstInteractiveComponent |
| `focusProgress()` | focus 动画进度 [0, 1] | AstInteractiveComponent |
| `isHovering()` | 是否处于悬停状态 | AstInteractiveComponent |
| `isPressing()` | 是否处于按下状态 | AstInteractiveComponent |
| `isFocusedFlag()` | 是否处于焦点状态 | AstInteractiveComponent |
| `paintContainer(g2)` | 绘制标准容器外观（背景+边框） | AstContainerComponent |

## 从原生 Swing 迁移

本库组件均继承 Swing 基类，可直接混用在普通 `JFrame`/布局里，按控件逐个替换即可，无需一次性重写。

### 对照表

| 原生 Swing | 本库替代 | 要点 |
|---|---|---|
| `JTextField` | `AstInput` | 占位符即构造参数；有文本时 hover/focus 淡入清空按钮；`PASSWORD` 模式自带明/掩码眼睛按钮；`setEnabled` 级联禁用内嵌控件（含眼睛不可切换明文）；`setSuggestions` 输入建议 |
| `JTextArea` | `AstTextArea` | `new AstTextArea(占位符, rows, columns)`；`setInvalid` 表单标错 |
| `JTable` | `AstTable` | 列定义 `Column[]`；排序/筛选/编辑/粘贴/分页/撤销重做/CSV 导出内建（见下文） |
| `JOptionPane` | `AstMessageBox` / `AstDialog` | 静态门面 + 回调取结果；Esc=取消、Enter=确认（见下文） |
| `System.out` 提示 / 自绘气泡 | `AstMessage` | 顶部居中 Toast，不拦截操作；支持 key 合并与无 owner 全局用法（见下文） |
| 手工 ResourceBundle 双语 | `AstMessages` | `get/getFmt/setLocale` 一行切语言；已渲染组件不自动刷新（V2 全局监听），详见[国际化](i18n.md) |
| `BoxLayout`/`GridBagLayout` + strut | `AstRow`/`AstColumn`/`AstGrid` | 间距只收 `Space` 枚举，零参构造即规范布局（见下文） |
| `UIManager.setLookAndFeel` | `ThemeManager.setCurrent` | 不装 LookAndFeel，运行时一行切主题（见下文） |

### JTable → AstTable

```java
import org.swelement.ui.AstTable;
import org.swelement.ui.AstTableModel;

AstTable table = new AstTable(new AstTable.Column[] {
        new AstTable.Column("名称", 160),
        new AstTable.Column("数量", 80, AstTable.Align.RIGHT),
});
table.setRows(rows);            // List<Object[]>，一行一个 Object[]
table.setPageSize(20);          // 客户端分页（<=0 关闭）；setPage 切页
table.setSort(1, AstTableModel.SortDir.ASC);   // 列排序（DESC/NONE 同族）
table.setFilter(0, "关键词");   // 列筛选
table.undo();                   // 编辑/粘贴撤销（redo/canUndo/canRedo 同族）
table.exportCsv(new java.io.File("out.csv"));  // 导出当前视图（排序+筛选后）
```

能力一览：单元格编辑与剪贴板粘贴（脏行 `isRowDirty`，`commitDirtyRows`/`discardDirtyRows` 结算）、
分页（切片序固定「筛选 → 排序 → 分页」；树模式不支持分页，`setPageSize` 抛 IAE）、
撤销/重做（编辑与整次粘贴各为一个撤销单元）、导出（`exportCsv` RFC 4180 CSV / `toTsv` 剪贴板 TSV）、
行展开、合并（`setSpan`）、表尾合计（`setSummary`）、右键菜单与空态。

**桥模型概念**：AstTable 2.0 的内核就是 `javax.swing.JTable`——自研数据内核 `AstTableModel`
（排序/筛选/分页切片、树形 DFS 视图）经包私有适配器 `AstTableBridgeModel` 装配到 JTable 上。
业务面只使用 `AstTable` 门面 API，不接触 JTable 与 Swing `TableModel`；需要原始数据口径时用
`getModel()`（返回 `AstTableModel`），视图变更后由门面负责同步，业务代码无需手动刷新。

### JOptionPane → AstMessageBox / AstDialog

```java
import org.swelement.ui.AstDialog;
import org.swelement.ui.AstMessageBox;

// 消息提醒（INFO/SUCCESS/WARNING/ERROR/QUESTION）
AstMessageBox.alert(frame, AstMessageBox.MessageBoxType.WARNING, "请先选择一行");

// 确认（非阻塞，结果经回调）
AstMessageBox.confirm(frame, "确认删除？", new AstMessageBox.ConfirmCallback() {
    public void onConfirm() { /* 删除 */ }
    public void onCancel() { /* 取消 */ }
});

// 带正文与确定/取消按钮的对话框
AstDialog.show(frame, "编辑", body, new AstDialog.ResultCallback() {
    public void onResult(int resultCode) {
        if (resultCode == AstDialog.RESULT_OK) { /* 提交 */ }
    }
});
```

与 `JOptionPane` 的阻塞语义不同，两者 `show`/`confirm` 立即返回、结果经回调续接。
键位按 AntD Modal 对齐：**Esc=取消**、**Enter=确认**。

### System.out / 日志提示 → AstMessage

```java
import org.swelement.ui.AstMessage;

AstMessage.success(frame, "保存成功");        // 顶部居中 Toast，3 秒自动关闭
AstMessage.show(frame, AstMessage.MessageType.INFO, "已加载", 800);  // 自定义时长
AstMessage.info("导入完成");                   // 全局用法：自动解析活动窗口为宿主
AstMessage.show(frame, AstMessage.MessageType.INFO, "已同步", 3000, "sync"); // key 合并
```

- Toast 不拦截后台操作（区别于模态对话框），适合操作结果反馈；
- **key 合并**：五参 `show` 的最后一位传 key，同 owner 同 key 已可见时更新文本、复位存活时长并置顶，不新增条目；
- 全局无 owner 重载自动解析活动窗口，无活动窗口时抛 `IllegalArgumentException`（见 README「已知限制」）。

### 布局：BoxLayout/GridBagLayout → AstRow/AstColumn/AstGrid

```java
import org.swelement.core.theme.Space;
import org.swelement.ui.AstColumn;
import org.swelement.ui.AstGrid;
import org.swelement.ui.AstRow;

AstRow actions = new AstRow(Space.SM);      // 组内间距 sm(8)，默认垂直居中
actions.add(saveButton);
actions.add(cancelButton);

AstColumn page = new AstColumn(Space.LG);   // 组间间距 lg(24)
page.add(title);
page.add(actions, AstColumn.FILL_WIDTH);    // 显式声明才拉伸

AstGrid form = new AstGrid(2, Space.SM, Space.MD);  // 两列，水平/垂直间距分设
form.add(nameField);
form.add(descField, 2);                     // 跨 2 列
```

确定性四律（完整设计见[布局体系设计](../superpowers/specs/2026-09-21-layout-system-design.md)）：

1. **间距唯一定义**：gap 参数只收 `Space` 枚举（XS/SM/MD/LG/XL/XXL = 4/8/16/24/32/48），不接受任意像素——不再有 `Box.createHorizontalStrut(13)` 式魔法数；
2. **尺寸唯一定义**：控件高度唯一来源是 `SizeTier` + `Theme.getControlHeight(SizeTier)`（40/32/28），同档同行控件中心线对齐；
3. **默认值即推荐值**：`new AstRow()` 默认 `Space.SM` 且垂直居中、`new AstColumn()` 默认 `Space.MD` 且水平靠左——零参构造就是规范布局；
4. **preferredSize 契约**：布局原语永不把子组件压到 preferredSize 以下，拉伸只发生在显式 `add(c, AstRow.FILL)` / `add(c, AstColumn.FILL_WIDTH)`——不再手写 `setAlignmentX`/`setMaximumSize` 防御。

### 主题 / LookAndFeel

不需要（也不应该）安装 `LookAndFeel`、不碰 `UIManager`——组件自绘，视觉全部来自 `Theme` 实例令牌。运行时一行切换：

```java
import org.swelement.core.theme.ThemeManager;

ThemeManager.setCurrent("element-dark");    // 内置 element-light / element-dark
```

切换后所有已挂载组件自动收到通知并重绘；自定义主题经 `ThemeManager.registerTheme` 注册，详见[主题系统](theme-system.md)。

### 迁移注意事项（2026-09-28 实证）

三条是迁移与评审中实际踩到的 AWT/Swing 行为，迁移时留意：

1. **离层组件不投递焦点事件**——`addFocusListener` 挂在未加入显示窗口层级的组件上收不到任何 FOCUS 事件（`focusGained`/`focusLost` 均不回调）。本库 AstForm 的失焦校验因此经内部入口直驱判定而非依赖事件投递；迁移时不要依赖"构造后尚未显示就收到焦点回调"。
2. **AWT 监听器重复挂载不去重**——对同一组件重复 `addMouseListener` 同一实例会叠加回调（AWT 并不去重）。挂载/摘除必须用同一引用严格配对。本库曾因 javadoc 误信"AWT 自动去重"产生监听器叠加缺陷，自检当场实证。
3. **字体族名枚举返回本地化名**——`GraphicsEnvironment.getAvailableFontFamilyNames()` 在 zh-CN locale 下返回「微软雅黑」而非 "Microsoft YaHei"，按英文名做 `contains` 匹配在中文系统上整表落空。判定字体可用性请用构造探针（`new Font(name)` 未知名统一落 Dialog，再以 `canDisplay('中')` 做 CJK 兜底），参考 `ElementTheme.resolveCjkFamily()`。
