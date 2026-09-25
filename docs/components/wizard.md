# Wizard 向导

阶段三收尾新增：步骤条（复用 [Steps](steps.md) 的 `AstSteps`）+ 内容卡 +
上一步/下一步/完成导航。每步可选 `StepValidator` 校验回调，校验失败阻止
next（previous 不校验——标准向导语义）。

```java
import org.swelement.ui.AstWizard;
import javax.swing.JPanel;

AstWizard wizard = new AstWizard();
wizard.addStep("基本信息", new JPanel());
wizard.addStep("确认信息", new JPanel(), new AstWizard.StepValidator() {
    public boolean validateStep() { return true; }   // false = 阻止 next
});
wizard.addStep("完成", new JPanel());
wizard.setFinishAction(new Runnable() { public void run() { /* 提交 */ } });
wizard.next();        // 前进一步（当前步校验失败则不动，返回 false）
wizard.previous();    // 回退（不做校验）
int total = wizard.getStepCount();
```

## 导航语义

- `next()`：检查**当前步**校验器（有则先校验，false 阻止）；已是末步返回 false
  （不隐式完成——完成走「完成」按钮/`finish()`）；
- `previous()`：回退，不做校验；首步返回 false；
- 末步「下一步」按钮变「完成」，点击触发 `setFinishAction` 的动作（未设置则无操作）；
- 步骤中途 `addStep` 允许：当前步不变，步骤条重建并保持在当前位置。

## 步骤条复用

步骤条即 `AstSteps`（横向，完成/进行中/等待三态与切换动画全部继承）；内容卡
CardLayout 按索引切换，与步骤条同步。切换时内容卡 AccessibleName 设为当前步
标题（最小语义，屏幕阅读器可感知当前步）。

V1 边界：校验失败不展示错误文案（由业务在步骤内容内自行承载）；步骤点击跳转
（AstSteps.setStepClickListener）未接入——线性导航为 V1 语义。

## 自检与门禁

`java -ea -cp out org.swelement.ui.AstWizard`（build.bat / run-checks.bat 挂项）：
addStep 守卫（IAE）、next/previous 边界、校验阻止（阻止后 current 不变）、
末步 next 不隐式完成、完成按钮点击路径（doClick → finish 回调计数）、按钮状态
（首步禁用上一步/末步文案「完成」）、步骤条复用同步、AccessibleName 最小语义、
双主题离屏绘制烟雾。
