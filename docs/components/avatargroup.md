# AvatarGroup 头像组

成员头像叠加横排（批五十二，AntD AvatarGroup 对齐）：后枚左压 40% 直径、
fillBlank 描边环分隔，尾枚「+N」超出计数。班组 / 审批链 / 值班表的人员集合展示。

```java
import org.swelement.ui.AstAvatarGroup;

AstAvatarGroup group = new AstAvatarGroup();
group.addMembers("张三", "李四", "王五");
group.setOverflow(3);        // 另有 3 人未展示 → +3 尾枚
group.setSize(40);           // 直径 24..48（默认 32）
```

## 视觉

- 直径 32px 默认（`setSize(24..48)` 统一调节），叠加节距 = 直径 × 0.4；
- 色环六色档按成员索引轮换 + 白字（char 型文字头像）；
- 枚间 fillBlank 2px 描边环；+N 尾枚 fillBase 底 textRegular 字（计数非身份，
  弱化为次要色）；
- 首选尺寸 = 首枚 + (枚数−1)×节距 +（+N 时）0.7×直径。

## AvatarGroup 方法

| 方法 | 说明 |
|---|---|
| `addMembers(String...)` | 批量追加（每名取首字符；**原子**——IAE 不留半态；null/空元素 IAE）；链式 |
| `setOverflow(int)` / `getOverflow()` | 超出计数（负值 IAE） |
| `setSize(int)` / `getDiameter()` | 直径 24..48（越界 IAE） |
| `getMemberCount()` / `clear()` | 计数 / 清空（含计数） |

## V1 边界

- **char 文字头像**（图片头像走 [AstAvatar](avatar.md) 单枚自组）；
- **不可交互**（点击成员回调 V2）；
- 上限无硬钳（业务自控——超 8 枚建议用 overflow）。

自检：`java -ea -cp out org.swelement.ui.AstAvatarGroup`
