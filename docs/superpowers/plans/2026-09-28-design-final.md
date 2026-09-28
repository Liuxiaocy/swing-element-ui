# 设计深化收官批实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 处置审核报告最后三项设计项：PopupLayer z-order 语义落地（F8）、Message/Notification 全局挂载模式（F10 尾巴）、pickTextColorForBg 双策略差异显式化。

**Architecture:** z-order 改用真实层值（POPUP=POPUP_LAYER 300 / TOOL=350 / MODAL=400，随卡片生命周期语义递增）；全局挂载经 KeyboardFocusManager 解析活动窗口为 owner；策略差异以文档显式化（不做行为统一——AstAvatar 像素会变，留待视觉轮决断）。

**Tech Stack:** Java 8、-ea selfCheck 体系（145 项门禁）。

**Spec:** 系统审核报告 F8/F10 尾巴/策略差异记录。

## Global Constraints

- 145 项门禁全绿底线；分支 `feat/design-final`；light 渲染逐位不变（本批不触及 light 像素——z-order 只在多弹层叠放场景生效）。

---

### Task 1: PopupLayer z-order 真实层值

**Files:** Modify `AnimatedPopup.java`（layerZ 值、show 的 lp.add 两参形式、selfCheck 层断言）

- [ ] layerZ 值改 `{POPUP: JLayeredPane.POPUP_LAYER(300), TOOL: 350, MODAL: 400}`；`:756` `lp.add(this, layerZ.get(assignedLayer))`（constraints=真实层值，去掉层内 position 参数——原实现把 0/100/200 当层内 position 用，审计 F8）；selfCheck 断言 `JLayeredPane.getLayer(popup) == 300`（POPUP 默认）与 registerGlobal(TOOL) 后 `getLayer == 350`。RED→GREEN→提交 `fix(core): PopupLayer z-order 落地为真实层值——TOOL/MODAL 不再是层内 position`

### Task 2: Message/Notification 全局挂载

**Files:** Modify `AstMessage.java`、`AstNotification.java`（各加 `activeWindow()` 解析 + 4 个无 owner 门面 + selfCheck 用例）

- [ ] 实现：
```java
    /** 活动窗口解析（全局挂载用）：活动窗口优先，退焦点窗口；均无返回 null。 */
    private static Window activeWindow() {
        java.awt.KeyboardFocusManager kfm = java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager();
        Window w = kfm.getActiveWindow();
        return w != null ? w : kfm.getFocusedWindow();
    }
    public static void info(String text) { Window w = activeWindow(); show(w, MessageType.INFO, text); }
    // success/warning/error 同构
```
（show 的 owner null 守卫已有——无活动窗口时抛 IAE，消息即「无活动窗口」语义；javadoc 注明。）selfCheck：frame 显示 + sleep 后调 `AstMessage.info("全局挂载")` → 断言 visible ≥1 且 toast 落在该 frame（toastTextAt）。Notification 同构。GREEN → 提交 `feat(message,notification): 全局挂载门面——无 owner 自动解析活动窗口（AntD message 全局用法）`

### Task 3: pickTextColorForBg 双策略差异显式化

**Files:** Modify `AstAbstractComponent.java`（pickTextColorForBg javadoc 交叉引用）、`ElementTheme.java:353`（javadoc 交叉引用）

- [ ] 两处 javadoc 互相引用并写明差异：基类版=白/黑二选一（AstAvatar 头像字用）；ElementTheme 版=白/textPrimary/黑三候选（图表标签用，中底可选深灰主文字）。**不做行为统一**——统一会改 AstAvatar 像素，留待视觉轮决断。提交 `docs(ui): pickTextColorForBg 双策略差异显式化——基类二候选/ElementTheme 三候选，行为统一留待视觉轮`

### Task 4: 全量门禁 + CHANGELOG

- [ ] build + run-checks 全绿；CHANGELOG 记录；收尾报告 + 分支菜单。
