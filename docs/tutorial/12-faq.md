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

## 实战已知问题与 Workaround

以下来自 swing-project-hub 真实项目反馈，**不阻塞使用但需知悉**：

### 自定义主题无法通过 MCP 预览
- **现象**：MCP `theme_tokens` 硬编码仅接受 `light|dark`，自定义主题走 MCP 预览抛错
- **Workaround**：色板用 `contrast` 工具逐对预检；组件预览退回内置主题近似 + 真机截图验收
- **状态**：open（框架级待改进）

### MCP render 无法实例化带必选构造参数的组件
- **现象**：如 AstCalendarHeatmap 需要 CalendarHeatmapData + ColorScale，反射工厂无法构造
- **Workaround**：直接集成 + 应用内截图验收
- **状态**：open

### 深色主题下系统滚动条不适配
- **现象**：JScrollPane 系统滚动条为浅灰白条，深色主题中视觉割裂
- **Workaround**：自写 DarkScrollBar（见 [第 14 章 Cookbook §14.4](14-cookbook.md)），约 60 行
- **状态**：open（建议框架提供主题化滚动条 UI）

### AstGrid 列宽不随容器收缩
- **现象**：固定 3 列网格在窄容器中被右缘截断
- **Workaround**：按视口宽动态重建列数，见 [第 14 章 Cookbook §14.3](14-cookbook.md)
- **状态**：open

### AstTimeline.Item 无自定义组件槽位
- **现象**：Item 只有 timestamp/title/description 三个文本字段，放不进卡片/按钮
- **Workaround**：改用 AstGrid 卡片墙，Timeline 用于纯文本事件流
- **状态**：open（建议 Item 支持 setContent(JComponent)）

### getColor(String) 与实例 getter 脱钩
- **现象**：继承 ElementDarkTheme 覆写 getter 后，getColor("primary") 返回静态常量而非覆写值
- **影响**：实测全库零组件走 getColor 键查询（全部走实例 getter），方式二实际有效；但第三方扩展键消费方会踩坑
- **状态**：open（建议 getColor 改为调实例 getter）

### AI 组件族缺失
- **需求**：流式打字机文本 / chat 气泡列表 / markdown 渲染 / 模型推理状态指示器
- **状态**：open（组件缺口请求，不阻塞当前项目）

---

## 反馈

- [Gitee Issue](https://gitee.com/liux1224/swing-element-ui/issues)
- [GitHub Issue](https://github.com/Liuxiaocy/swing-element-ui/issues)
