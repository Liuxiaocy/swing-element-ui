# AstUpload 实施计划（V2 备忘池·阶段三降 V2 正式项）

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Goal:** 新组件 AstUpload——附件上传列表面板（选择/拖入 → 队列状态机 → 进度/终态 → 移除/重试），真实传输由业务 UploadHandler 承担（库零网络依赖）。

**Architecture:** 单新文件（嵌套 UploadHandler/Callback/Item/Listener 类型）+ 自绘队列渲染；回调 invokeLater 收敛 EDT；终态封印状态机；B3 注册先例（build.bat 自检块 + run-checks 重编号 140→141）。

**Tech Stack:** Java 8；**新文件 1 个**（AstUpload.java）；build.bat/run-checks.bat 注册改动（新组件必备，spec §6）。

**Spec:** `docs/superpowers/specs/2026-09-27-upload-design.md`（§2 API、§5 线程纪律、§6 注册、§7 自检门禁为其裁决）

## Global Constraints

- 新文件仅 AstUpload.java；build.bat/run-checks.bat 仅注册与重编号改动；既有 140 项零回退。
- IAE 附值（addFiles null/不存在、setLimit 负值）；终态封印；非法状态转换静默忽略。
- EDT 纪律：业务回调一律 invokeLater 收敛；有界轮询等待（B3 收尾防挂惯例，禁止 Thread.sleep 断言）。
- 对比度 AA 双主题全状态断言；文案中文直写（B3 Ruling-1）；间距/字体/颜色全 token。
- 每任务一提交；快速循环 JDK8 + `-encoding UTF-8`；门禁 build.bat；T4 收尾 run-checks.bat（141 项）。

## File Structure

- Create: `src/org/swelement/ui/AstUpload.java`（T1/T2/T3 渐进）
- Modify: `build.bat`、`run-checks.bat`（T3 注册+重编号）
- Create: `docs/components/upload.md`；Modify: `README.md`、`CHANGELOG.md`、`docs/components.md`（若含清单）（T4）

---

### Task 1: 队列状态机与 API

**Files:**
- Create: `src/org/swelement/ui/AstUpload.java`

**Interfaces:**
- Produces: spec §2 全部（嵌套 UploadHandler/Callback/Item/Listener；addFiles/setLimit/setAcceptFilter/cancel/retry/remove/clearFinished/getItems/addListener）。

- [ ] **Step 1: RED**：AstUpload.selfCheck 追加 spec §7-1/2/3（状态机全链/终态封印/cancel-retry-remove 转换规则/EDT 后台回调有界轮询/IAE/limit/clearFinished）。无实现 → **RED**（编译失败）。
- [ ] **Step 2: GREEN**：嵌套类型 + 状态机 + 触发 dispatch + EDT 收敛 + 监听通知（渲染先占位空实现——paintComponent 空底，T2 补齐；headless 断言全部走状态/快照 API）。
- [ ] **Step 3: 快速循环（GREEN）→ `build.bat` → 0**（自检块暂不注册，聚焦直跑）
- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/ui/AstUpload.java
git commit -m "feat(upload): 队列状态机与 UploadHandler 回报通道（V2 Upload）"
```

---

### Task 2: 自绘渲染与交互命中

**Files:**
- Modify: `src/org/swelement/ui/AstUpload.java`

**Interfaces:**
- Produces: spec §3/§4（头部按钮/聚合进度/清除已完成；行结构/状态区/操作区/空态/拖入高亮）；包私有命中与绘制几何探针（selfCheck 用）。

- [ ] **Step 1: RED**：selfCheck 追加 spec §7-4/5/6/7（像素墨迹/进度条随 pct 伸长/ellipsis+tooltip/命中=绘制矩形/hover 显隐/importData 直喂入齐/双主题对比度）。→ **RED**。
- [ ] **Step 2: GREEN**：paintComponent 全量（头部带 + 队列行 + 空态）；mouse 移动/点击/hover；TransferHandler（dragOver 高亮 Animator 150ms + drop 追加）；AstButton 复用头部按钮。
- [ ] **Step 3: 快速循环（GREEN）→ `build.bat` → 0**
- [ ] **Step 4: 提交**

```bash
git add src/org/swelement/ui/AstUpload.java
git commit -m "feat(upload): 自绘队列渲染、命中与拖入（V2 Upload）"
```

---

### Task 3: 注册与门禁挂项

**Files:**
- Modify: `build.bat`、`run-checks.bat`

- [ ] **Step 1:** build.bat SOURCES + 自检块（`--- AstUpload self-check（V2）---`，AstWizard 块 :448-450 同式）；run-checks.bat 插入检查项 + **[N/140]→[N/141] 全文重编号**（python 字节安全重编号，B3 先例；TOTAL 行同改）。
- [ ] **Step 2: `build.bat` → 0；`run-checks.bat` → FAILED=0（141 项，ALL 141 CHECKS PASSED）**
- [ ] **Step 3: 提交**

```bash
git add build.bat run-checks.bat
git commit -m "chore(gate): AstUpload 注册与门禁挂项 140→141（V2 Upload）"
```

---

### Task 4: 组件页 + 索引 + CHANGELOG

**Files:**
- Create: `docs/components/upload.md`
- Modify: `README.md`、`docs/components.md`（若含组件清单）、`CHANGELOG.md`

- [ ] **Step 1:** upload.md：定位段/用法（handler 实现 + addFiles + 监听，片段可编译）/交互表/V1 边界（分片/预览/并发调度不做，真实传输属业务）。README 与 components.md 索引追加（字母序）。CHANGELOG：

```markdown
- 新组件 AstUpload 附件上传面板（V2 备忘池销账）：选择/拖入 → 队列状态机（等待/上传/成功/失败/取消，终态封印）→ 进度与终态 → 移除/重试；真实传输由业务 UploadHandler 回报（库零网络依赖）；门禁 140→141。
```

- [ ] **Step 2: `cmd //c run-checks.bat` → FAILED=0（141）**
- [ ] **Step 3: 提交**

```bash
git add docs/components/upload.md README.md docs/components.md CHANGELOG.md
git commit -m "docs(upload): 组件页/索引/CHANGELOG（V2 Upload）"
```

## 验收标准（整计划）

1. 状态机/终态封印/EDT 收敛/IAE 断言全绿（spec §7-1/2/3）。
2. 像素与命中断言全绿（§7-4/5/6，含拖入与双主题对比度）。
3. 门禁 141 项全绿（重编号正确、组件页片段真编译）。
4. 每任务一提交，触及文件限定（T1/T2：AstUpload.java；T3：两 bat；T4：docs 三四件）。
