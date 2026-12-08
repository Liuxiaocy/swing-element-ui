# selfCheck 体系：把质量契约编译进组件

> 本文剖析全库的质量门禁机制：`selfCheck()` 方法体系、`-ea` 断言的语义
> 定位、三层结构（方法级 → 组件级 → 全库级）、以及「断言什么/不断言什么」
> 的裁定纪律。这不是测试入门——这是把 **369+ 条断言**（AstTable 单类
> 383 条）组织成可维护契约的工程方法。

## 1. 定位：selfCheck 不是单元测试

它与 JUnit 测试的三点本质差异：

| 维度 | JUnit 测试 | selfCheck |
|---|---|---|
| 依赖 | 测试框架 + 测试类目录 | **零依赖**，`java -ea -cp out org.swelement.ui.AstButton` 直接跑 |
| 携带 | 测试在仓库，jar 用户没有 | selfCheck 编译进 jar——**消费方一条命令即可验收交付物** |
| 断言对象 | 外部可见行为 | 内部契约 + 绘制像素 + 对比度 |

「selfCheck 编译进 jar」是整个体系的灵魂决策：`tools/release.py` 的 `package` 验收段
直接对**交付 jar** 跑打包冒烟清单（`JAR_SMOKE`）里的入口类自检——交付物自带质量证明，
而非「仓库里测试绿 = 交付物没问题」的间接推断。

## 2. 三层结构

### 2.1 方法级：断言分组与 EDT 骨架

组件 selfCheck 的标准骨架（以 AstTimeline 为例）：

```java
protected void selfCheck() {
    final Throwable[] err = {null};
    try { SwingUtilities.invokeAndWait(new Runnable() { public void run() {
        try {
            // ① IAE 守卫组  ② 几何/token 组  ③ 离屏绘制组  ④ 交互模拟组 …
        } catch (Throwable t) { err[0] = t; }
    }}); } catch (Throwable t) { err[0] = t; }
    if (err[0] != null) throw new RuntimeException(err[0]);
    System.out.println("Xxx self-check OK");
}
```

- **EDT 骨架是强制的**：Swing 组件构造/绘制/几何查询必须在 EDT；
  invokeAndWait 的双层 try 确保断言失败（而非框架错）能以可读的
  RuntimeException 上抛
- **分组注释**：每组一个 `// ===== 组名 =====` 锚——369 条断言靠分组
  定位，失败消息里的组名即修复入口
- 断言消息必须**自含期望值**：`"应 [0,2], got " + Arrays.toString(all)`
  ——回喂 AI 自纠时无需二次读码（A5 语义的经验来源）

### 2.2 组件级：assertContrast 与像素断言

- **对比度**：`assertContrast(fg, bg, where, minRatio)` 遍布 paint 路径
  （默认跟随 `-ea`，`-Dswing.element.checks=false` 可关闭）——AA 合规是运行时断言。绘制路径上的这些检查不用 `assert` 关键字，改走 `ElementTheme.assertContrast` 与
  `ElementTheme.check`；新增的检查写成 JUnit（开发规范 §12.1）。非文字图形（语义色点）
  走 3.0f 阈值 + 豁免注释（WCAG 1.4.11：语义由相邻文字承载）
- **像素级**：离屏渲染 → 采样直方图众数色为背景参照 → 断言非背景像素
  存在（ComponentShowcase `assertRendered`——129 面板渲染冒烟，「全图
  单色」闸门。注意参照取众数而非 (0,0)：badge 类小件 (0,0) 恰为内容色）
- **通道级**（动画组件）：断言 AnimationManager 通道注册数与进度值——
  像素受主题/抗锯齿影响，通道进度是确定性的

### 2.3 全库级：run-checks 门禁

`run-checks.bat`（跨平台等价 `tools/run-checks.py`）把全部自检命令
（javac 编译 + java -ea 运行）串成清单，Python 运行器提供 `--all`（批量）、
`--single FQCN`（秒级单项回路）、`--json`（结构化）。CatalogGen 把
「组件 ↔ 文档页 ↔ bat 清单项」三者对账（docGap / 缺文档页 / selfCheck
未入清单均红）——**门禁防漂移**，清单是唯一事实源（禁止写死项数的
原因：项数随批次增长，死数字必然腐烂）。

## 3. 断言裁定纪律（什么值得断言）

| 断言 | 理由 |
|---|---|
| IAE 守卫（null/越界/非法组合） | 契约边界，回喂可自纠 |
| 几何 = token 表达式 | 间距/高度走 token 后，期望值可精确计算（非魔数） |
| 离屏像素存在性 / 像素差分 | 渲染真实性（B1 的 ⑨ 组：相位差分限于末行带） |
| 对比度（全部状态） | AGENTS.md 最高优先级 |
| 覆盖层/通道状态 | 确定性内部状态（不比像素） |
| 竞态条件 | **轮询条件**（awaitCell/awaitRowsMin）非固定 sleep——固定窗负载下必然漏窗（AstCrudPage 12 处竞态根除的教训） |
| ❌ 实现细节（私有字段值/调用次数无语义时） | 锁死重构空间 |

## 4. 失败案例驱动的体系进化

- **B7 半构造僵尸监听器**：ThemeManager 噪声日志附监听器类名 + 两组件
  selfCheck 补 stderr 捕获断言（切主题零「theme listener」行）——噪声
  本身成为被断言消灭的对象；源头在 2026-12-08 治掉（构造器经
  `failConstruction` 先摘监听再抛，`AstAbstractComponentTest` 对全部后代类
  做构造器普查，见[监听器生命周期](listener-lifecycle.md) §4）
- **A5/A6 failures 污染**：预期异常不打栈（单行标记附消息）——selfCheck
  的输出卫生成为组件纪律
- **awaitCell 家族**：竞态修复的产物直接变成测试基建（后续组件复用）
- **批八统一**（组件自检历史）：离屏渲染断言的 harness 口径缺陷（全图
  单色未被抓出）——修 harness 不放宽阈值，「闸门有牙」

## 5. 消费方视角

```bash
# 验收交付 jar（打包时由 tools/release.py 自动跑；下面是手工复跑）
java -ea -cp dist\swing-element-ui-1.11.0.jar org.swelement.ui.AstTag

# AI 编程闭环：verify 单组件（结构化回喂）
java -cp out org.swelement.agent.UiVerifyTool org.swelement.ui.AstButton
# → {ok:true, exitCode:0, failures:[], durationMs:5031, hint:"docs/components/button.md"}
```

AssertionError 消息可回喂模型自纠；hint 给出文档页——**失败即知识入口**。

## 6. 小结

selfCheck 体系把「质量」从评审清单变成可执行契约：零依赖（进 jar）、
三层（方法/组件/全库）、带牙齿（AA 断言 + 像素冒烟 + 门禁对缺键告警的检查）、
可回喂（消息自含期望值）。它的维护成本与断言数量线性，而它抓住的问题
（对比度、渲染空白、竞态、噪声污染）恰好都是评审最容易漏的。
