# 贡献指南

## 环境要求

- JDK 8（目标）+ JDK 11/17/21（兼容验证）
- 零第三方依赖（纯 JDK 标准库）
- Windows / macOS / Linux

## 开发流程

1. `git clone` + `setup-idea.bat`
2. 新建分支 `feat/xxx` 或 `fix/xxx`
3. 写代码 + selfCheck + 反向验证
4. 全链 `run-checks.bat` 全绿
5. PR（含验证证据）

## 硬性约定

- 所有颜色/间距/字号/动画时长走 `theme()` token
- 所有文案走 `AstMessages.get()` i18n 键
- 禁新增 `Thread.sleep`（用 `AwaitUtil.edtAwait()`）
- 禁私建 `javax.swing.Timer`（动画用 `Animator`）
- 禁自绘阴影（用 `AnimatedPopup` / `AstCard`）
- 每个新组件交付四件套（selfCheck / 文档 / README / Demo）

## 提交规范

```
<type>(<scope>): 中文描述

feat(ui): 新增 Ctrl+K 命令面板
fix(table): 行闪示浓度加强
docs(readme): 展示页重写
```

详见 [CONTRIBUTING.md](../../CONTRIBUTING.md)
