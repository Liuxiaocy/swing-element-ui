# Result 结果页

流程收口的标准反馈页（批四十五，Element/AntD 对齐）：大状态图标（圆环字形，
[AstIcon](icon.md) 复用）+ 标题 + 副标题 + 操作钮区（居中横排）。报工完成 /
提交失败 / 维护中等业务终态的整页反馈。

```java
import org.swelement.ui.AstButton;
import org.swelement.ui.AstResult;

AstResult result = new AstResult(AstResult.Type.SUCCESS, "报工完成");
result.setSubtitle("工单 WO-2601-001 · 产量 500 件");
result.addAction(new AstButton("打印工单", AstButton.Type.PRIMARY, false));
result.addAction(new AstButton("返回列表", AstButton.Type.DEFAULT, false));
```

## 四型

| 型 | 图标 | 语义色 |
|---|---|---|
| SUCCESS | CIRCLE_CHECK | success |
| WARNING | CIRCLE_WARNING | warning |
| ERROR | CIRCLE_CLOSE | danger |
| INFO | CIRCLE_INFO | primary |

自定义图标走 `setIcon(AstIcon.Type, Color)`（null 恢复按型映射）。标题
textPrimary / 副标题 textSecondary（AA 随主题 token 既有保证）；图标 56px。

## Result 方法

| 方法 | 说明 |
|---|---|
| `AstResult(Type, String)` | 构造（null 型 / 空白标题 IAE） |
| `setType(Type)` / `getType()` | 换型（图标色重映射 + √/× 图标画入 220ms——批六十九二期；null IAE） |
| `setTitle(String)` / `getTitle()` | 换标题（空白 IAE） |
| `setSubtitle(String)` / `getSubtitle()` | 副标题（null/空清除） |
| `setIcon(AstIcon.Type, Color)` | 自定义图标（null 恢复映射） |
| `addAction(AstButton)` / `clearActions()` / `getActionCount()` | 操作钮区（居中横排；null IAE；链式） |

## V1 边界

- **四型固定映射**（自定义走 setIcon）；
- **无 404/403/500 预设文案**（业务标题即语义）；
- 无返回顶部长流程动效。

自检：`java -ea -cp out org.swelement.ui.AstResult`
