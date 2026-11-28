# CircularProgress 环形进度

环形进度指示：确定态按 0~100 顺时针生长弧段，不确定态循环旋转。

## 基本用法

```java
import org.swelement.ui.AstCircularProgress;

AstCircularProgress progress = new AstCircularProgress();  // 默认外径 40、描边 4
progress.setValue(30);   // 0~100，超范围自动钳制；弧段 300ms 插值生长（可中断续接）
progress.setValue(70);
```

## 不确定态

```java
import org.swelement.ui.AstCircularProgress;

AstCircularProgress spin = new AstCircularProgress();
spin.setIndeterminate(true);   // 循环旋转的弧段（1000ms/圈，重复调用幂等）
spin.setIndeterminate(false);  // 停止旋转并续接回目标进度
```

旋转不会自行停止（含全局动画禁用场景，只落静态首帧），停止一律经 `setIndeterminate(false)` 收口。

## 自定义环径与描边

```java
import org.swelement.ui.AstCircularProgress;

AstCircularProgress big = new AstCircularProgress();
big.setDiameter(64);   // 环外径（最小 16，非法值抛 IAE），首选尺寸 = 外径 + 4
big.setStroke(6);      // 描边宽度，范围 [1, diameter/2]，越界抛 IAE
big.setValue(50);
```

## CircularProgress 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| value | 进度值（不确定态下仅记录目标值，切回确定态时生效） | int | 0 ~ 100 | 0 |
| indeterminate | 不确定态开关（开启启动旋转，关闭续接回目标进度） | boolean | — | false |
| diameter | 环外径（px，影响首选尺寸） | int | ≥ 16 | 40 |
| stroke | 描边宽度（px） | int | [1, diameter/2] | 4 |

## 方法

| 方法 | 说明 |
|---|---|
| `getValue()` / `setValue(int)` | 进度值读写 |
| `isIndeterminate()` / `setIndeterminate(boolean)` | 不确定态开关 |
| `getDiameter()` / `setDiameter(int)` | 环外径读写 |
| `getStroke()` / `setStroke(int)` | 描边宽度读写 |

颜色取主题 token（2026-11-28 提亮裁定）：弧段 = **primary 原色**、轨道 = `getProgressTrack()`（light #EBEEF5 / dark #414243 浅灰底槽）——fill-vs-track 契约 ≥2:1（「进度填充对轨道」豁免，guidelines §1.5）；极端自定义主题（<2:1）自动派生兜底。

自检：`java -ea -cp out org.swelement.ui.AstCircularProgress`

## 环心文字与状态语义色（W15-T4）

`setShowText(boolean)` / `isShowText()` 环心文字开关（**默认 false 零变化**）；`setStatus(Status)`
状态语义色（`Status.SUCCESS` / `Status.EXCEPTION` 枚举，语义 token 派生弧色——双主题对
轨道 ≥3:1，`setStatus(null)` 回落主色派生）；`setFormat(IntFunction<String>)` 文案槽
（全责，null 回落内建口径）。

```java
import org.swelement.ui.AstCircularProgress;

AstCircularProgress ring = new AstCircularProgress();
ring.setValue(62);
ring.setShowText(true);                              // 环心文字（默认 false 零变化）
ring.setStatus(AstCircularProgress.Status.SUCCESS);  // 语义绿弧（双主题对轨道 >=3:1）
ring.setStatus(AstCircularProgress.Status.EXCEPTION);// 语义红弧
ring.setStatus(null);                                // 回落主色派生
