# Tag 标记

用于标记和选择。

## 基本用法

不同类型的标记。

![基本用法](../screenshots/tag-default.png)

```java
import org.swelement.ui.AstTag;

// 主要标记
AstTag primaryTag = new AstTag("标签一", AstTag.PRIMARY, false);

// 成功标记
AstTag successTag = new AstTag("标签二", AstTag.SUCCESS, false);

// 警告标记
AstTag warningTag = new AstTag("标签三", AstTag.WARNING, false);

// 危险标记
AstTag dangerTag = new AstTag("标签四", AstTag.DANGER, false);

// 信息标记
AstTag infoTag = new AstTag("标签五", AstTag.INFO, false);
```

## 可关闭标记

点击关闭按钮可以移除标记。

![可关闭标记](../screenshots/tag-closable.png)

```java
import org.swelement.ui.AstTag;

// 可关闭标记
AstTag closableTag = new AstTag("可关闭标签", AstTag.PRIMARY, true);
closableTag.close(() -> {
    System.out.println("标签已关闭");
});
```

## Tag 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| text | 标记文字 | String | — | — |
| type | 标记类型 | int | PRIMARY / SUCCESS / WARNING / DANGER / INFO | PRIMARY |
| closable | 是否可关闭 | boolean | — | false |

## 运行时类型切换（W10）

`setType` 运行时切换标签类型：芯片底/边/字色全部在 paint 期按当前 type 从 token 派生，
换 type 零特判——repaint 即生效（此前换色系只能销毁重建）；可关闭标签的 × 墨随之重刷
（与 setEffect 同口径）。配套 `getType()` 读口。type 为 null 抛 IllegalArgumentException。

```java
import org.swelement.ui.AstTag;

AstTag tag = new AstTag("运行中", AstTag.Type.SUCCESS, false);
tag.setType(AstTag.Type.DANGER);      // 运行时换色系：DANGER 红系芯片（repaint 即生效）
tag.setText("停机");                   // 文字与类型可独立变更
AstTag.Type t = tag.getType();        // → DANGER
```

## Tag 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| getText | 获取标记文字 | — | String |
| setText | 设置标记文字 | String t | void |
| setType / getType | 运行时类型切换（W10：paint 期按 type 派生色，repaint 即生效；null 抛 IAE）/ 当前类型 | Type type / — | void / Type |
| close | 关闭标记 | Runnable onClosed | void |
