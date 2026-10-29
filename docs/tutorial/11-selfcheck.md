# 第 11 章：🔧 维护指南——selfCheck 与门禁

> ⏱ 20 分钟 · 面向维护者

## 这章你将学到

- selfCheck 编写规范
- 208 项门禁体系
- CI / CD

---

## 11.1 selfCheck 规范

```java
@Override
protected void selfCheck() {
    // ① IAE 家族
    boolean threw = false;
    try { new AstXxx(null); } catch (IllegalArgumentException e) { threw = true; }
    assert threw : "null must throw";

    // ② 对比度 AA（全状态）
    assertContrast(theme().getTextPrimary(), theme().getFillBlank(), "normal");
    assertContrast(Color.WHITE, selectedBg(), "selected");

    // ③ 行为断言（EDT 实窗）
    // ...

    // ④ 绘制级像素断言
    BufferedImage img = new BufferedImage(w, h, TYPE_INT_ARGB);
    component.paint(img.createGraphics());
    assert (img.getRGB(x, y) >>> 24) > 0 : "paint 不为空";

    System.out.println("AstXxx self-check OK");
}
```

### 反向验证

每个断言必须做过**反向验证**（临时破坏代码 → 确认断言真的 exit=1 → 还原）。

## 11.2 门禁体系

| 命令 | 项数 | 内容 |
|---|---|---|
| `build.bat` | — | 编译 + 资源 + 自检 |
| `run-checks.bat` | 208 | 全部 selfCheck + DocSnippetCheck |
| `run-tests.bat` | 117 | JUnit 数据层 |
| `all-gates.bat` | — | 三链一次 |
| `run-visual.bat` | — | 视觉基线 |

## 11.3 禁止事项

- ❌ 禁新增 `Thread.sleep` → 用 `AwaitUtil.edtAwait()`
- ❌ 禁硬编码色值 / 间距 / 字号
- ❌ 禁私建 `javax.swing.Timer`（动画用 Animator）
- ❌ 禁裸 i18n 键（走 `AstMessages.get()`）
- ❌ 禁自绘阴影（用 AnimatedPopup / AstCard）

---

→ [第 12 章：FAQ](12-faq.md)
