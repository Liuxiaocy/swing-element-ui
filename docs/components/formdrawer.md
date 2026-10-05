# FormDrawer 抽屉表单

组合层（`org.swelement.composite` 包）聚合组件：**Spec 驱动抽屉表单**——
ProComponents `DrawerForm` 对应。与 [AstFormDialog](formdialog.md) **完全同构**的
Spec / 配置 / `SubmitListener` 契约，仅承载从 `AstDialog.show`（居中卡片弹窗）换为
[AstDrawer](drawer.md) 右侧滑出抽屉；校验闸、异步 loading、分步 setSteps、
取消-Esc 不回调等语义逐句同款（契约细节见 FormDialog 文档，本页不重复展开）。

## 快速开始

```java
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.JFrame;
import org.swelement.composite.AstFormDrawer;
import org.swelement.ui.AstDynamicForm;

Map<String, String> row = new LinkedHashMap<String, String>();
row.put("名称", "轴承座");
row.put("数量", "18");
JFrame frame = new JFrame();                  // 任一 RootPaneContainer 宿主窗口（须已可作 owner）
new AstFormDrawer("编辑物料",
        new AstDynamicForm.FieldSpec("名称", AstDynamicForm.InputType.TEXT).required(true),
        new AstDynamicForm.FieldSpec("数量", AstDynamicForm.InputType.NUMBER))
        .setInitialValues(row)                // 回填（未知标签静默忽略）
        .setWidth(560)                        // 抽屉宽（钳制 [240, 宿主宽 × 0.6]，默认 480）
        .show(frame, values -> {
            // dao.update(values);           业务持久化
            return true;                      // true 关抽屉；false / 抛异常保抽屉
        });
```

## API（差异项；其余同 AstFormDialog）

| 方法 | 说明 |
|------|------|
| `AstFormDrawer(String title, AstDynamicForm.FieldSpec... specs)` | 构造期即按 specs 构建 AstDynamicForm（抽屉在 `show` 时创建；重复 `show` 复用同一表单实例，用户输入保留）。IAE：title / specs 为 null |
| `setInitialValues(Map<String, String> values)` | 回填初始值（构造后、show 前调用，对已构建表单立即生效）；与 FormDialog 同语义 |
| `setOkText(String t)` / `setCancelText(String t)` | 确定 / 取消按钮文字（默认「提交」`formdialog.submit` / 「取消」`messagebox.button.cancel`）；取消传空串**隐藏按钮**（Esc / × / 遮罩仍可关闭） |
| `setWidth(int w)` | 抽屉宽度（AstDrawer DrawerPanel 卡宽口径：钳制 [240, 宿主宽 × 0.6]，默认 480——FormDialog 的 480–720 居中卡钳制不同）；w ≤ 0 IAE |
| `setAsync(boolean async)` | 异步提交：提交时确定按钮 loading（`formdialog.saving`），契约同 FormDialog |
| `setSteps(List<String> titles)` | 分步表单模式（`FieldSpec.step(标题)` 归组 + AstSteps 迷你指示 + 上一步 + 每步独立校验），须 show 前调用，契约同 FormDialog |
| `show(Window owner, AstFormDialog.SubmitListener listener)` | 显示抽屉（任意线程可调：非 EDT 自动 invokeLater；方向固定 RIGHT）。IAE：owner / listener 为 null，owner 非 RootPaneContainer |

## 与 AstFormDialog 的差异（仅承载层）

- 方向固定 `AstDrawer.Direction.RIGHT`，抽屉高度恒为宿主全高（AstDrawer 既有口径）；
- 按钮行随 body 组装（右对齐，按钮间距 Space token）——AstDrawer 无卡片页脚；
  AstDrawer 将整个 body 置入滚动视口，超长表单时按钮行随内容滚动（V1 申报，
  无固定页脚位）；
- Enter = 提交（body 窗口级按键绑定；非末步 = 下一步，两路语义与 FormDialog
  确认通道对齐；文本组件自身消费 Enter 时不受影响）；
- 取消按钮 / Esc / × / 点遮罩走 AstDrawer 既有关闭契约——**不回调 onSubmit**；
- 提交成功后的程序化关闭经单点反射 `DrawerPanel.close()`（包私有不可跨包
  instanceof，BFS 按类名定位；结构变更即 `IllegalStateException` fail-fast）。

i18n 零新键——复用 `formdialog.*` 与 `messagebox.button.cancel`。

## V1 边界

- 薄变体：方向固定右侧（LEFT/TOP/BOTTOM 不做）；
- 无程序化关闭 API（同 FormDialog：异步「先返回 false」路完成后只能重新触发
  提交关抽屉）；
- 分步模式 / 字段类型九型 / 校验失败行为（保抽屉 + 首错聚焦 + 错误行）全部
  见 [FormDialog 文档](formdialog.md)——两件行为一致。

自检：`java -ea -cp out org.swelement.composite.AstFormDrawer`
（Showcase 演示：「聚合组件 → 抽屉表单」，提交 / 校验失败 / Esc 三路回显）
