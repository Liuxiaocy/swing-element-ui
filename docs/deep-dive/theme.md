# 主题公式：派生链、AA 对比度数学与品牌主题

> 本文剖析主题系统的数学层（`org.swelement.core.ElementTheme`，636 行）与
> 品牌主题层（`BrandTheme`）。主题不是「一组颜色的集合」，而是一条
> **从语义槽到屏幕像素的派生链**——理解这条链，才能解释为什么换一个主色
> 整库的视觉仍然自洽。

## 1. 语义槽与派生分层

`Theme` 接口暴露约 40 个 getter，但设计上只有**一个自由度**：主色。
其余颜色分三层：

| 层 | 例 | 来源 |
|---|---|---|
| 基座槽 | fillBlank / fillBase / borderBase / textPrimary… | 主题定义（light/dark 各一套手调值） |
| 主色派生槽 | primaryFillTint / primaryBorderTint / primaryTextDeep | 主色 → 公式 |
| 运行时派生 | hover 淡染、焦点墨、错误shake墨 | paint 期 composite/lerp |

关键观察：**派生槽在 Theme 实现里是公式，不是字段**。light 基座的
`getPrimaryFillTint()` 是 `composite(α26 primary, fillBlank)`——这意味着
BrandTheme 覆写主色后，派生槽自动跟随，无需二次配置。

## 2. WCAG 对比度数学

### 2.1 相对亮度

```java
private static float srgb(int v) {
    float vv = v / 255f;
    return vv <= 0.03928f ? vv / 12.92f : (float) Math.pow((vv + 0.055) / 1.055, 2.4);
}
public static float luminance(Color c) {
    return 0.2126f * srgb(c.getRed()) + 0.7152f * srgb(c.getGreen())
         + 0.0722f * srgb(c.getBlue());
}
```

严格按 WCAG 2.1：sRGB 通道先做 gamma 展开（>0.03928 走 2.4 次幂曲线），
再加权求和（人眼绿敏感权重 0.7152）。对比度 = 亮度大者加 0.05 作分子，
范围 [1, 21]。

### 2.2 ensureContrast：迭代逼近而非解析解

「给颜色 c 找一个对参照面 reference ≥ minRatio 的变体」没有好的解析解
（对比度对 RGB 是非线性函数），实现是线性搜索：

```
1. base = composite(c, reference)        // 先与底合成（半透明输入语义）
2. 达标（≥ minRatio）→ 返回不透明 base
3. 不达标 → 向黑或白迭代（底亮走黑、底暗走白，40 步）
   每步重新合成 + 判比，首个达标即返回
```

三个设计点：

- **composite 在前**：半透明色（如 α80 的 flash 层）先与实际底合成再判比，
  否则对比度是虚的
- **40 步上限**：STEFS=40 覆盖极端输入；走满仍不达标返回末步（渐进尽力的
  诚实语义，而非抛错）
- **纯函数**：同输入必同输出——这是 §2.3 缓存的前提

### 2.3 热路径缓存：LRU 128

`ensureContrastMemo` 是 paint 期专用口。派生迭代最坏 40 步、每步 1-2 个
Color 分配 + 每次判比 2×3 次 `Math.pow`——曾是全库最广的每帧 CPU 热点。
缓存键是**值编码**（两色 ARGB 位模式 + 阈值位模式）而非 Color 引用：
调用点的入参多为主题单例，但合成参照面（如 hover 行的实效底）每帧新建
实例，按引用键控会永不命中。容量 128 完整覆盖「双主题 × 语义色 × 参照面 ×
阈值」的实际组合，满载 < 6KB。

### 2.4 绘制期断言：AA 不是文档是断言

`assertContrast(fg, bg, where)` 默认跟随 `-ea`，每次绘制时生效
（应用可用 `-Dswing.element.checks=false` 关闭，见开发规范 §12.1）——**对比度合规是
运行时断言不是评审清单**。这也是为什么批二/批三新增的 setNodeColor /
setCellForeground 消费方色不自动派生（底色族派生、墨色族不派生）：墨色派生
会让消费方「设什么色」与「显示什么色」脱钩，改为 javadoc 明示「选墨须自保
对比度」+ selfCheck 里对库内语义路径全量断言。

## 3. 派生 API 家族

| API | 语义 | 复杂度 | 适用 |
|---|---|---|---|
| `lerp(a, b, t)` | RGB 逐通道线性插值（alpha 同步） | O(1) | 过渡动画帧 |
| `composite(fg, bg)` | alpha 合成（Porter-Duff SRC-over 展开式） | O(1) | 半透明叠层实效色 |
| `luminance` / `contrastRatio` | WCAG 2.1 | O(1)（含 Math.pow） | 判定 |
| `ensureContrast` | 迭代派生达标色 | 最坏 O(STEPS) | 一次性 |
| `ensureContrastMemo` | 同上 + LRU 128 | 命中 O(1) | paint 期 |

## 4. 品牌主题：一行换主色的实现细节

```java
import org.swelement.core.theme.BrandTheme;
import org.swelement.core.theme.Theme;
import org.swelement.core.theme.ThemeManager;

Theme brand = BrandTheme.overlay(ThemeManager.getCurrent())
        .primary(new Color(0x2BB3C0)).build();
```

`build()` 做了三件事：

1. **按基座暗度选子类**（`base.isDark()` → Light/Dark 内部类，继承对应
   基座主题）——不是装饰器包装，而是**继承覆写**：getter 虚调用在 paint
   热路径上与普通主题无差异
2. **覆写主色 + 按公式重算三个派生槽**（primaryFillTint / primaryBorderTint /
   primaryTextDeep）。dark 基座必须显式重算的原因很微妙：`ElementDarkTheme`
   的部分派生槽以 `static final` 字段**短路了接口默认的虚调用**（性能历史
   选择），品牌子类若不重算会静默拿到基座主色的旧值
3. **registerTheme** 注册（名称缺省按主色 + 明暗自动生成，如 `2BB3C0-dark`）

### 4.1 B2 案例：getColor 键查询的脱钩

`ElementDarkTheme.getColor("primary")` 曾直接返回 `static final PRIMARY`
常量——继承覆写 `getPrimary()` 后两条路径返回不同值。实测全库组件走实例
getter（键查询零消费），但第三方扩展键消费方会踩坑。修复后 17 键全走实例
getter：**覆写即全局生效，与绘制路径同口径**。教训：同一语义的两条读取
路径必须在实现层收敛到单点。

## 5. 热切换：名称驱动的监听广播

`ThemeManager.setCurrent(name)` → `ThemeTransition.crossFade(切换体)` →
`fireThemeChanged(old, new)` 逐监听器回调。组件侧的接入点是基类构造注册 +
`onThemeUpdated(Theme, Theme)` 钩子——组件不自听 ThemeManager，统一经
`AstAbstractComponent` 中转（final 方法防覆写漏 super）。

监听器异常隔离（B7 噪声教训）：单监听器抛错不影响其他监听器，但日志附
**监听器类名**——半构造僵尸实例（构造器 IAE 时基类已注册、字段未赋值）的
NPE 从「无法定位」变为「一眼定位」。这类噪声的源头在 2026-12-08 堵上：
构造器校验失败经基类的 `failConstruction` 先摘监听再抛（规范 §9.2，
见[监听器生命周期](listener-lifecycle.md) §4）。

线程（2026-12-08 契约，规范 §6.2）：有窗口显示时 `setCurrent` 整个切换在 EDT 上
执行（含 `ThemeTransition` 的窗口快照与淡出）；从别的线程调用则投递到 EDT、稍后生效并
告警一次。没有窗口显示时在调用线程上同步执行。

## 6. 不变式清单

| 不变式 | 锚 |
|---|---|
| 对比度判定 = WCAG 2.1 严格数学，库内唯一实现在 ElementTheme | 各组件基类 protected 委托 |
| ensureContrast 纯函数 → memo 合法 | 值键缓存，128 LRU |
| 品牌派生槽 = 公式（light）/ 显式重算（dark） | BrandTheme Light/Dark 内部类 |
| getColor(String) ≡ 对应实例 getter | ElementDarkTheme selfCheck 逐键断言 |
| 隐藏字段仍参与全量校验 | AstFormDialog 分步向导回归钉 |
| 绘制期 AA 断言 | assertContrast 遍布 paint 路径 |

## 7. 小结

主题系统的核心洞察：**把「颜色」变成「颜色的函数」**。主色是自变量，
派生槽是函数，paint 期的运行时派生是复合函数，AA 断言是这个函数系的
边界条件检查。品牌主题一行换色的体验，本质是函数复合的自动重算。
