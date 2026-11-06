# 第 3 章：核心概念

> ⏱ 20 分钟 · 先修：第 2 章

## 这章你将学到

- Theme token 体系（颜色 / 间距 / 字号 / 动画时长）
- EDT 线程模型
- AnimatedPopup 弹层机制
- Animator / AnimationManager 动画

---

## 3.1 主题 Token 体系

所有组件的视觉属性**不写死**，从 `Theme` 接口获取：

```java
// ❌ 错误：硬编码
g2.setColor(new Color(0x40, 0x9E, 0xFF));

// ✅ 正确：token 化
g2.setColor(theme().getPrimary());
```

### Token 分类

| 类别 | 示例 | 用途 |
|---|---|---|
| 颜色 | `getPrimary()` / `getDanger()` / `getTextPrimary()` | 语义色 / 文字 / 边框 / 背景 |
| 间距 | `getSpaceSm()` / `getSpaceMd()` / `getSpaceXl()` | 4/8/16/24/32px 栅格 |
| 字号 | `getFontBase()` / `getFontSmall()` / `getFontTitle()` | 14/12/18px |
| 圆角 | `getRadiusBase()` | 控件圆角 |
| 动画时长 | `getAnimFast()` / `getAnimBase()` / `getAnimSlow()` | 150/200/300ms |
| 控件高度 | `getControlHeight(SizeTier.DEFAULT)` | 密度档联动 |

### 为什么 Token 化？

换主题时**零改码**——`ThemeManager.setCurrent("element-dark")` 全库自动切暗色。

### 密度档

```java
ThemeManager.setDensity(Density.COMPACT);   // 34/28/24（车间密集屏）
ThemeManager.setDensity(Density.DEFAULT);   // 40/32/28（默认）
ThemeManager.setDensity(Density.LARGE);    // 46/38/32（驾驶舱）
```

挂接点是 `Theme.getControlHeight(SizeTier)` 档位唯一来源——全库组件高度自动跟随。

---

## 3.2 EDT 线程模型

**所有组件 API 必须在 EDT 调用**。

```java
// ❌ 错误：主线程直接操作组件
button.setText("clicked");

// ✅ 正确：EDT
SwingUtilities.invokeLater(() -> button.setText("clicked"));
```

### 异步数据装载

```java
// CrudPage 的 DataLoader 契约
page.setDataLoader((page, size, filter) -> {
    // 后台线程执行（非 EDT）
    return dao.query(page, size, filter);
});
// 回填自动切回 EDT
```

---

## 3.3 AnimatedPopup 弹层机制

所有弹层（Select 下拉 / DatePicker / Popconfirm / Tooltip）共享 `AnimatedPopup`：

```
┌─────────────────────────────────────────┐
│ AnimatedPopup                           │
│  ├── 自动阴影（PopupShadow 预烘焙）      │
│  ├── 开合动画（fade + 位移）             │
│  ├── 外部点击关闭（AWT 全局监听）        │
│  ├── Esc 关闭（全局栈，只关栈顶）        │
│  └── 滚动/缩放自动关闭                   │
└─────────────────────────────────────────┘
```

新弹层组件只需：
1. `new AnimatedPopup()`
2. `popup.show(invoker, Direction.BELOW)`
3. 内容加到 `popup.getContent()`

阴影 / 动画 / 外部关闭 / Esc **全部白得**。

---

## 3.4 动画系统

```
AnimationClock（全局时钟，每 16ms tick）
  └── Animator（单动画实例，驱动回调）
       └── AnimationManager（组件级通道注册表）
            └── 组件 paintComponent 读通道进度绘制
```

```java
// 注册通道（构造器）
anim.register("hover", theme().getAnimBase(), Easing::easeOut);

// 驱动
anim.goTo("hover", 1f);   // hover 进入 → 进度动画到 1

// 绘制（paintComponent 内）
float hover = anim.getProgress("hover");
g2.setColor(lerp(baseColor, hoverColor, hover));
```

### 全局禁用

```java
Animator.setAnimationsEnabled(false);   // 或 -Dswelement.animation=false
```

---

## 3.5 自检体系

每个组件内建 `selfCheck()` + `main()` 入口：

```java
@Override
protected void selfCheck() {
    // IAE 家族
    boolean threw = false;
    try { new AstButton(null); } catch (IllegalArgumentException e) { threw = true; }
    assert threw : "null text must throw";

    // 对比度 AA 断言
    assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "button text");

    // 绘制级像素断言
    // ...

    System.out.println("AstButton self-check OK");
}

public static void main(String[] args) {
    new AstButton("test").selfCheck();
}
```

运行：`java -ea -cp out org.swelement.ui.AstButton`

208 项门禁 = 每个组件的 selfCheck + JUnit + 文档一致性 + 视觉基线。

---

## 下一章

### 深入阅读

- 主题 Token 体系 → [主题公式：派生链与 AA 数学](../deep-dive/theme.md)
- AnimatedPopup 弹层机制 → [弹层生命周期](../deep-dive/popup.md)
- 动画系统 → [动画引擎：单时钟与空闲纪律](../deep-dive/animation.md)
- 性能话题 → [性能工程：分配归零与 memo 体系](../deep-dive/performance.md)

---

→ [第 4 章：表单族实战](04-form-deep-dive.md)——校验 / 异步 / 动态表单 / LLM 生成
