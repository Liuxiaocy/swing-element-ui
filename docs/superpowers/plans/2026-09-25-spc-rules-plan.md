# SPC 判异规则可配置实施计划（V2 备忘池首项）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** Nelson 四规则任选子集（SpcRule 枚举 + 重载）+ 归因单源化（violatedRulesAt 收编组件层复刻）+ 组件 setViolationRules API。

**Architecture:** SpcStatistics 新增 SpcRule 枚举与集合重载（既有三参委托零行为变化）；组件层三个归因 helper（sameSideRun/monotonicRun/alternateRun）上收为统计层单点归因 `violatedRulesAt`；AstControlChart 规则集状态驱动 violations 与 hover 归因。

**Tech Stack:** Java 8；零新依赖、零新文件（两文件改造）。

**Spec:** `docs/superpowers/specs/2026-09-25-spc-rules-design.md`（§2-5；归因口径与兼容性为其裁决）

## Global Constraints

- 零新文件、零脚本改动；既有 140 项不回退（三参重载零行为变化——同输入同输出断言）。
- 归因口径不变："点属于某启用规则的违规 run 即标注该规则号"（单点成员判定，run 全标口径的成员视角）。
- rules 参数：null 集合或含 null 元素 → IAE 附值；空集合 → IAE（"rules must not be empty"）。
- IAE 消息附违规值；每任务一提交；快速循环 JDK8 + `-encoding UTF-8`；门禁 build.bat；T2 收尾 run-checks.bat。

## File Structure

- Modify: `src/org/swelement/chart/SpcStatistics.java`（T1）
- Modify: `src/org/swelement/ui/AstControlChart.java`（T2）
- Modify: `docs/components/controlchart.md`、`CHANGELOG.md`（T2）

---

### Task 1: SpcStatistics 规则集重载 + 归因单源

**Files:**
- Modify: `src/org/swelement/chart/SpcStatistics.java`

**Interfaces:**
- Produces:
  - `public enum SpcRule { R1, R2, R3, R4 }`
  - `public static List<Integer> nelsonViolations(double[] v, double cl, double sigma, Collection<SpcRule> rules)`
  - `public static List<SpcRule> violatedRulesAt(double[] v, int idx, double cl, double sigma, Collection<SpcRule> rules)`
  - 既有三参重载保留（= 全四规则委托）

- [ ] **Step 1: RED（行为断言先行）**

selfCheck 追加：子集断言（仅 R1 → R2 内部点不标；仅 R4 → 只标交替违规）；三参与四参全四等价；空集/含 null IAE；violatedRulesAt 单点归因断言（违规点归因非空且 ⊆ 启用集；正常点空）。现实现无 → **RED**（编译失败"找不到符号"）。

- [ ] **Step 2: 实现（GREEN）**

1. SpcRule 枚举（内聚）。
2. 归因 helper 上收：组件层 sameSideRun/monotonicRun/alternateRun 迁入 SpcStatistics（私有静态），markR2/R3/R4 内部复用（消除既有内部循环的潜在漂移——报告说明选择）。
3. 新重载：按 rules 子集调用对应 markR*；violatedRulesAt：单点对每启用规则做成员判定（R1 直接/R2R3R4 沿链扩展成员判定——从组件层 helper 移植），返回升序命中的 SpcRule 列表。
4. 既有三参委托全四。

- [ ] **Step 3: 快速循环（GREEN）→ `build.bat` → 0 → `run-checks.bat` → FAILED=0（140）**

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/chart/SpcStatistics.java
git commit -m "feat(spc): 判异规则集重载与单点归因单源化（SPC V2）"
```

---

### Task 2: AstControlChart 规则集 API + 文档

**Files:**
- Modify: `src/org/swelement/ui/AstControlChart.java`
- Modify: `docs/components/controlchart.md`、`CHANGELOG.md`

**Interfaces:**
- Consumes: T1 的 SpcRule/violatedRulesAt。
- Produces:
  - `public void setViolationRules(java.util.Collection<SpcRule> rules)`（null/空 → IAE 附值；默认全四）
  - `public java.util.Set<SpcRule> getViolationRules()`（不可变快照）

- [ ] **Step 1: RED**

selfCheck 追加：setViolationRules(仅 R1) → 超限点仍标红 + R2 内部点不标红；hover 归因只含启用规则；IAE（null/空集）。现实现无 → **RED**。

- [ ] **Step 2: 实现（GREEN）**

1. 规则集字段（EnumSet 快照语义）+ setViolationRules/getViolationRules（不可变）。
2. rebuild 的 violations 计算 → nelsonViolations(v, cl, sigma, rules)；violatedRuleLabel → SpcStatistics.violatedRulesAt(...) 拼标签（组件层三个 helper 删除）；σ̂=0 降级路径不变。
3. 规则变更 → repaint。

- [ ] **Step 3: 快速循环（GREEN）→ `build.bat` → 0 → `run-checks.bat` → FAILED=0（140）**

- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/ui/AstControlChart.java
git commit -m "feat(spc): AstControlChart 判异规则集 API（SPC V2）"
```

---

### Task 3: 组件页 + CHANGELOG + 收尾

**Files:**
- Modify: `docs/components/controlchart.md`、`CHANGELOG.md`

- [ ] **Step 1: controlchart.md** 追加「判异规则配置」节：setViolationRules 片段（可编译；仅 R1 的 MES 场景示例）、规则表（R1-R4 一句话口径）、V1 边界（自定义谓词/Westgard V2+）。
- [ ] **Step 2: CHANGELOG**：

```markdown
- SPC 判异规则可配置（V2）：SpcStatistics 新增 SpcRule 枚举与规则集重载/单点归因 violatedRulesAt（显示层复刻收编单源）；AstControlChart 新增 setViolationRules/getViolationRules（默认全四规则，既有用法零变化）。
```

- [ ] **Step 3: `cmd //c run-checks.bat` → FAILED=0（140）**

- [ ] **Step 4: 提交**

```bash
git add docs/components/controlchart.md CHANGELOG.md
git commit -m "docs(spc): 判异规则配置组件页节与 CHANGELOG 条目（SPC V2）"
```

## 验收标准（整计划）

1. 规则子集断言全绿（仅 R1/仅 R4/等价性）；IAE 全套；归因单源（组件层 helper 删除）。
2. 组件规则集 API + hover 归因按启用集；既有 140 项不回退。
3. build.bat/run-checks.bat 全绿（组件页片段真实编译）。
4. 每任务一提交，触及文件限定（T1：SpcStatistics；T2：AstControlChart；T3：两 docs）。
