# 设计取舍

## 为什么自绘而不用 L&F？

Swing L&F（如 FlatLaf）改变原生组件外观，但：
1. **不一致**——不同 L&F 主题的组件行为差异大
2. **不可控**——无法保证 WCAG AA 对比度（L&F 主题颜色不可预知）
3. **动画困难**——L&F 不提供动画基础设施

自绘 = 每个像素可控 + 208 项门禁断言 + 跨平台逐位一致。

## 为什么不用 JTree？

AstTree 用自有 TreeNode 模型而非 Swing TreeModel，因为：
1. **懒装载**——JTree 的 TreeWillExpandListener 回调复杂，自有模型一行搞定
2. **增量更新**——setRoot 整体重建 vs 自有模型按节点增量插入
3. **选中态控制**——自有模型直接管理 selected/expanded 状态

## 为什么零依赖？

工业客户经常在**离线环境**部署：
1. 无 Maven Central 访问 → 不能有第三方 jar
2. 安全审计 → 依赖越少攻击面越小
3. 版本升级 → 零依赖 = 升级 JDK 时零兼容风险

## 为什么 JDK 8 而不是 11/17？

工业现场大量设备仍在跑 JDK 8。编译为 `--release 8` 字节码 = 最低兼容性保证。
JDK 11/17/21/26 兼容性由 CI 矩阵验证。

---

> 对以上取舍有不同看法？欢迎在 [Issue](https://gitee.com/liux1224/swing-element-ui/issues) 讨论。
