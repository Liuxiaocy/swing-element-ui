# 第 12 章：FAQ

## 常见问题

### Q: 组件能和原生 Swing 混排吗？
**A**: 可以。所有 Ast* 继承 JComponent，直接 `add()` 到任意 Swing 容器。但视觉上原生组件走 L&F、Ast 走自绘，混排会「一半原生一半现代」。

### Q: 支持 LookAndFeel 吗？
**A**: 不支持。组件完全不读 UIManager，切 L&F 不影响 Ast 组件。这是设计决定——保证跨平台视觉一致。

### Q: 性能怎样？
**A**: 桌面级场景（<100 组件同屏）无感知。基准：Table 10 万行 ~1.3ms/帧。全库有分层渲染优化（静态几何离屏缓存）。

### Q: 内存占用？
**A**: 纯 Swing 应用 ~100MB（vs Electron ~500MB）。无第三方运行时依赖。

### Q: 换主题要改代码吗？
**A**: 不需要。`ThemeManager.setCurrent()` 全库热切，已渲染组件自动刷新。品牌色用 `BrandTheme.overlay()` 一行搞定。

### Q: 支持 Right-to-Left（阿拉伯语）吗？
**A**: 暂不支持。工业场景以中英日为主，RTL 等真实需求触发再做。

### Q: 怎么贡献新组件？
**A**: 见[第 10 章 扩展指南](10-custom-component.md) + [第 11 章 维护指南](11-selfcheck.md)。

### Q: 怎么部署到 Gitee/GitHub Pages？
**A**: `docs/` 目录就是静态站点。Gitee/GitHub 仓库 Settings → Pages → 选 `docs/` 目录即可。

### Q: IDEA 打开后 Demo 空白？
**A**: 先跑 `setup-idea.bat`（编译+资源+验证），然后 IDEA Maven Reload → Rebuild → Run。

---

## 反馈

- [Gitee Issue](https://gitee.com/liux1224/swing-element-ui/issues)
- [GitHub Issue](https://github.com/Liuxiaocy/swing-element-ui/issues)
