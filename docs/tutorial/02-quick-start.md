# 第 2 章：快速开始

> ⏱ 10 分钟 · 先修：第 1 章

## 这章你将学到

- Maven 引入 + 第一个组件
- 运行 126 页组件演示
- 在 IDEA 中开发

## 1. 引入依赖

```xml
<dependency>
    <groupId>io.github.Liuxiaocy</groupId>
    <artifactId>swing-element-ui</artifactId>
    <version>1.9.2</version>
</dependency>
```

## 2. 第一个组件

```java
import org.swelement.ui.AstButton;
import javax.swing.*;

public class Hello {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame f = new JFrame("Hello");
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            f.add(new AstButton("你好，Element 风格"));
            f.setSize(360, 200);
            f.setLocationRelativeTo(null);
            f.setVisible(true);
        });
    }
}
```

AstButton 继承 JComponent——**可以直接放进任何普通 Swing 容器**，与原生组件混排。

## 3. 试试更多组件

```java
import org.swelement.ui.*;

// 表单行
AstInput input = new AstInput("设备编号");
AstSelect<String> select = new AstSelect<>();
AstDatePicker datePicker = new AstDatePicker();

// 按钮
AstButton primary = new AstButton("提交", AstButton.Type.PRIMARY, false);
AstButton danger = new AstButton("删除", AstButton.Type.DANGER, false);

// 提示
AstAlert alert = new AstAlert("操作成功", AstAlert.Type.SUCCESS);
```

## 4. 运行组件演示

```bash
git clone https://gitee.com/liux1224/swing-element-ui.git
cd swing-element-ui

# Windows
setup-idea.bat    # 一键编译 + 资源 + 验证
run-demo.bat      # 打开 126 页演示

# macOS / Linux
python3 tools/run-checks.py --all
java -cp out org.swelement.demo.ComponentShowcase
```

演示包含：**126 页组件展示**（八大分类 + 搜索 + Ctrl+K 命令面板 + 主题热切 + 密度切换）。

## 5. 在 IDEA 中开发

1. `File → Open` → 选项目根目录
2. **Maven 面板 → Reload All Maven Projects**（右上角刷新图标）
3. `Build → Rebuild Project`
4. 对 `ComponentShowcase` 的 `main` 右键 **Run**

> 若报「找不到或无法加载主类」，先跑一次 `setup-idea.bat` 再 Reload Maven。

## 6. 切换暗色模式

```java
import org.swelement.core.theme.ThemeManager;

ThemeManager.setCurrent("element-dark");   // 全库热切 + 过渡动画
```

## 下一章

→ [第 3 章：核心概念](03-core-concepts.md)——主题 token / EDT / 弹层 / 动画四大基石
