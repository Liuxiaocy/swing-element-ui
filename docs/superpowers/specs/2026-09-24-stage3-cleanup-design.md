# 阶段三收尾批量计划设计（剩余池四批）

日期：2026-09-25
状态：生效中
来源：roadmap 阶段三池剩余项 + 各里程碑 V2 备忘
范围裁定：四批——**B1 可关闭 Tabs**（新交互能力）**B2 多选级联**（新交互能力）**B3 动态表单 + Wizard**（两个新组件）**B4 杂项收尾**（Upload 降 V2 备忘、树表格降 V2 备忘、a11y 文案巡检、内存探针脚本、javadoc 池补全清单、CI 挂 run-checks 样例）。HiDPI 真机实测与 a11y AccessibleContext 全面改造需真机/外部评审——降 V2 备忘（超出本轮无真机环境）。

## 1. B1 可关闭 Tabs（AstTabs 增强）

- `setTabClosable(int index, boolean)` + `removeTab(int index)` + `addTabCloseListener(Consumer<Integer>)`；可关闭 tab 标题带 ×（AstIcon.CLOSE，hit 区自绘——P2-E/报警面板自绘命中先例）；关闭选中 tab → 焦点移相邻；多监听器。
- 交互回归：既有 addTab/selected 断言不回退。

## 2. B2 多选级联（AstCascader 增强）

- 构造/开关 `setMultiple(true)`：叶级勾选（CHECKBOX 自绘复用风格），`getSelectedPaths()` → `List<List<String>>`（多条完整路径）；单选 API 不变（multiple 时 getSelectedPath 返回首条或空——javadoc 声明）；显示区多选标签（Tag 样式简化直绘）。
- 交互回归：单选路径断言不回退（multiple=false 全兼容）。

## 3. B3 动态表单 + Wizard

- **AstDynamicForm**（新组件，extends AstForm 复用校验）：`addFieldSpec(FieldSpec)`——FieldSpec{label, inputType(TEXT/NUMBER/DATE/SELECT(options)/CHECKBOX), required, regex, defaultValue}；`clearFieldSpecs()`；构建期一次性展开为 addField 调用（MES specs JSON 驱动录入的落地基础；JSON 解析不做——业务侧供 spec 列表，保持零依赖）。
- **AstWizard**（新组件）：步骤条（复用 AstSteps）+ 内容卡 + 上一步/下一步/完成导航 + `addStep(title, JComponent)`/`setFinishAction(Runnable)`/`getStepCount()`/`next()/previous()`；每步可选校验回调（`StepValidator`）——校验失败阻止 next。
- 两组件均 selfCheck + 组件页 + 挂项（/138→/139→/140）。

## 4. B4 杂项收尾

- **Upload/树表格降 V2 备忘**：CHANGELOG/spec 附注不做的理由（Upload 场景弱耦合；树表格为 AstTable 大改造）——记录性文档。
- **a11y 文案巡检**：新组件（P2-C 至 P3-④ 五个）`setToolTipText`/accessibleName 缺口扫描——补 AccessibleName（设计理念 ⑤ 屏幕阅读器基本语义）。
- **内存探针脚本**：`framework/MemoryProbe.java` 手动 runner（照 UiLargeBench 惯例）：面板/表格/弹层开合 500 轮后 gc×2 堆对照（7×24 挂机口径的起步版）。
- **CI 样例**：`docs/framework/ci.md`——run-checks.bat 挂 GitHub Actions/Jenkins 的最小 YAML 片段（文档页，非仓库 CI 配置——零基础设施承诺）。
- **javadoc 池补全清单**：`docs/framework/api-checklist.md`——公共 API 覆盖现状清单 + 待补列表（工作台账，非本轮全量补写）。

## 5. 验收

每批独立提交 + build.bat 门禁；B3 两新组件挂项 /138→/140；B4 零脚本改动（MemoryProbe 手动 runner 惯例）；全量 run-checks 收尾 FAILED=0。

## 6. 环境发现（Fix Round 1 备案）

门禁机 JDK 1.8.0_311 的 rt.jar 为**内容级修改的非原厂 rt.jar**（javap 实证 `JComponent` 未实现
`Accessible`/无 `getAccessibleContext` 覆写——标准 JDK 8 必有；jar 体积正常 ≈62MB）：
B4 a11y 最小语义补丁（AccessibleName）在此门禁 JVM 上取到 null AccessibleContext，补丁已带
null 守卫（标准 JDK 8 上正常生效）。控制器将**单独立项换装复验**（原厂 JDK 8 重跑全量门禁 +
a11y 探针）。换装复验前，a11y 相关断言/探针结论以「门禁 JVM 受限」口径解读。
