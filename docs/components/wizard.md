# Wizard 向导

阶段三收尾新增：步骤条（复用 [Steps](steps.md) 的 `AstSteps`）+ 内容卡 +
上一步/下一步/完成导航。每步可选 `StepValidator` 校验回调，校验失败阻止
next（previous 不校验——标准向导语义）并展示[校验错误行](#校验错误行)。

```java
import org.swelement.ui.AstWizard;
import javax.swing.JPanel;

AstWizard wizard = new AstWizard();
wizard.addStep("基本信息", new JPanel());
wizard.addStep("确认信息", new JPanel(), new AstWizard.StepValidator() {
    public boolean validateStep() { return true; }   // false = 阻止 next 并展示错误行
    public String validateMessage() { return "必填项未填齐"; }   // 可选：定制错误行文案
});
wizard.addStep("完成", new JPanel());
wizard.setFinishAction(new Runnable() { public void run() { /* 提交 */ } });
wizard.next();        // 前进一步（当前步校验失败则不动、展示错误行，返回 false）
wizard.previous();    // 回退（不做校验，收起错误行）
wizard.finish();      // 触发完成动作（与末步「完成」按钮同路径）
int total = wizard.getStepCount();      // 总步数
int cur = wizard.getCurrentStep();      // 当前步索引（0 起）
```

## 方法一览

| 方法 | 说明 |
|------|------|
| `addStep(String title, JComponent content)` / `addStep(title, content, StepValidator)` | 追加一步（导航中途添加允许，当前步不变）；title / content 为 null 抛 IAE |
| `next()` | 检查**当前步**校验器后前进一步：失败阻止并展示错误行、返回 false；已是末步返回 false（不隐式完成——完成走「完成」按钮/`finish()`） |
| `previous()` | 回退（不做校验）并收起错误行；首步返回 false |
| `finish()` | 触发完成动作（末步「完成」按钮同路径）；未设置 finishAction 时无操作 |
| `getCurrentStep()` | 当前步索引（0 起） |
| `getStepCount()` | 总步数 |
| `setFinishAction(Runnable)` | 完成回调（EDT 上执行；传 null 清除） |

## 导航语义

- `next()`：检查**当前步**校验器（有则先校验，false 阻止并展示错误行）；已是末步
  返回 false（不隐式完成——完成走「完成」按钮/`finish()`）；
- `previous()`：回退，不做校验（回退本身不受校验影响，错误行随步骤离开收起）；
  首步返回 false；
- 末步「下一步」按钮变「完成」，点击触发 `setFinishAction` 的动作（未设置则无操作）；
- 步骤中途 `addStep` 允许：当前步不变，步骤条重建并保持在当前位置。

## 校验错误行

校验失败**阻止即展示**：按钮栏上方展开错误行——dangerText 圆底叹号图标 +
fontSmall 文案 + 展开动画（0→20px，animBase/easeOut）+ 一次性 3px 衰减抖动
（animSlow 量级，AstForm 错误行同构先例）。文案双通道：

- `StepValidator.validateMessage()`（default 方法，可选覆写）返回非 null →
  **定制文案**——业务按步骤语义给提示（如「该步骤未通过安全确认」）；
- 返回 null / 未覆写 → 兜底 i18n 键 `wizard.validation-failed`
  （「校验未通过，请检查当前步骤」）。

只实现 `validateStep()` 的既有校验器**零改动兼容**（接口仍为单抽象方法，
lambda 可用）。错误行持续展示至**下一步成功或回退**时收起（「阻止即可见」
——持续可见直至解决，不闪现即隐）；AccessibleName 同步错误文案（B4 最小
语义，屏幕阅读器可感知失败原因）。对比度：dangerText 文案在 fillBlank 底
双主题 AA ≥4.5:1（selfCheck 断言）。

## 步骤条复用

步骤条即 `AstSteps`（横向，完成/进行中/等待三态与切换动画全部继承）；内容卡
CardLayout 按索引切换，与步骤条同步。切换时内容卡 AccessibleName 设为当前步
标题（最小语义，屏幕阅读器可感知当前步）。

步骤点击跳转（AstSteps.addStepClickListener，监听器由组件强引用持有，匿名 lambda 可直接传入；旧单槽
setStepClickListener 已弃用）已随 W6 批次 B 交付（release+无拖拽判据，见
Steps 组件页「点击事件」节）——向导可注册步序回调实现受控跳转，线性导航
仅为其默认形态。

## 自检与门禁

`java -ea -cp out org.swelement.ui.AstWizard`（build.bat / run-checks.bat 挂项）：
addStep 守卫（IAE）、next/previous 边界、校验阻止（阻止后 current 不变）、
末步 next 不隐式完成、`finish()` 与完成按钮点击路径（doClick → finish 回调
计数）、按钮状态（首步禁用上一步/末步文案「完成」）、步骤条复用同步、
AccessibleName 最小语义、校验错误行（兜底/自定义文案、下一步成功与回退
收起、像素与 AA 双主题）、双主题离屏绘制烟雾。

## 切步通知 / 跳步 / 重置（W14-T2）

`addStepChangeListener(BiConsumer<Integer, Integer>)` / `removeStepChangeListener(...)`（监听器由组件强引用持有，匿名 lambda 可直接传入；注册序触发；异常逐监听器隔离留痕）：回调 `(old, new)` 步索引——`next()` / `previous()` / 两按钮 / `setCurrentStep` / `reset` **全走 showStep 单点**（校验阻止与同值切换不触发）。`setCurrentStep(int)` 跳步**不过 validator**（javadoc 写死；拒绝态跳步仍成功；越界 IOOB；同值无操作；跳步同时收起错误行）。`reset()` 回步 0（经同一单点 → 通知照发 `(last, 0)`）+ 收起错误行 + 按钮态还原；`finishAction` 不在重置范围（业务侧自理）。`finish()` 完成后不自动重置——需要回步请调 `reset()`（W14-T7 勘误：javadoc 原句误指内部 `showStep(0)`）。

```java
import javax.swing.JPanel;
import org.swelement.ui.AstWizard;

AstWizard wizard = new AstWizard();
wizard.addStep("基本信息", new JPanel());
wizard.addStep("确认提交", new JPanel());
final java.util.function.BiConsumer<Integer, Integer> onStep = new java.util.function.BiConsumer<Integer, Integer>() {
    public void accept(Integer oldIdx, Integer newIdx) {
        System.out.println("切步 " + oldIdx + " → " + newIdx);   // reset() 后打印 "切步 1 → 0"
    }
};
wizard.addStepChangeListener(onStep);
wizard.setCurrentStep(1);               // 跳步：不过 validator（拒绝态同样成功）
wizard.reset();                         // 回步 0：通知 (1, 0) + 收起错误行
```
