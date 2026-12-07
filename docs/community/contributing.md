# 贡献指南

完整的贡献流程、验证步骤和提交规范只在根目录维护一份：[CONTRIBUTING.md](../../CONTRIBUTING.md)。组件设计与开发规则见[开发规范](../superpowers/specs/component-design-guidelines.md)。

## 速记

- JDK 8 是基准，11/17/21 做兼容验证；零第三方依赖
- 改动后先跑快检 `python tools/quick-checks.py`，提交前跑全量门禁 `run-checks.bat`
- 颜色、间距、字号、动画时长走 `theme()` 令牌；文案走 `AstMessages`
- 提交格式 `<type>(<scope>): 中文描述`
