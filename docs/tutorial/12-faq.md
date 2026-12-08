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

以下来自 swing-project-hub 真实项目反馈。**2026-11 批次已修复 7 项**（标注 ✅ 并给出新用法）：

### ✅（已修复）自定义主题无法通过 MCP 预览
- **现象**：MCP `theme_tokens` 硬编码仅接受 `light|dark`，自定义主题走 MCP 预览抛错
- **修复**：`theme_tokens` 与 `render`/`example` 的 `theme` 参数均接受**自定义主题 FQCN**（公共无参构造、实现 Theme）——`ThemeTool.resolveTheme` 反射实例化（A1）
- **新用法**：`theme_tokens(theme="com.example.MyTheme")`；CLI `--theme com.example.MyTheme`；**消费方类路径注入**（A4，2026-11-03 补）：MCP 场景 mcp-config 加 `"env": {"SWING_ELEMENT_EXTRA_CP": "<消费方out或jar路径>"}`，CLI 用 `-Dswing.element.extra.cp=<路径>`——自定义主题类不在工具进程 classpath 上时由此注入（见 [MCP README](../../mcp-server/README.md)）
- **状态**：fixed（2026-11-02；2026-11-03 A4 类路径可达性补）

### ✅（已修复）MCP render 无法实例化带必选构造参数的组件
- **现象**：如 AstCalendarHeatmap 需要 CalendarHeatmapData + ColorScale，反射工厂无法构造
- **修复**：反射工厂新增库内类型采样合成（A3）——接口注册表（ColorScale → LinearColorScale.blueGreenRed）、跨参数一致性类型定向样本（HeatmapData 1×1）、数组单元素、具体类无参构造/递归最短构造
- **新用法**：`render(target="calendarheatmap")` 直接可渲染。2026-12-08 起稀疏默认值被拒后工厂还会试富默认值和定向样本，组件目录里凡是有公共构造器的组件都能直接 `render`，包括此前只能走 `example` 的 varargs 组件（如 `render(target="anchor")`、`render(target="tour")`）；要看真实数据的样子仍用 `example`
- **状态**：fixed（2026-11-02，AstCalendarHeatmap/AstHeatmap/AstAutoComplete 已验证）

### ✅（已修复）深色主题下系统滚动条不适配
- **现象**：JScrollPane 系统滚动条为浅灰白条，深色主题中视觉割裂
- **修复**：新增 `AstScrollBarUI` 组件（B4）——主题 token 配色、8px 细条、圆角 thumb、零尺寸箭头按钮，详见 [ScrollBarUI 文档](../components/scrollbarui.md)
- **新用法**：`AstScrollBarUI.install(scrollPane);` 一行替代原 60 行自写配方（[§14.4](14-cookbook.md)）
- **状态**：fixed（2026-11-02）

### ✅（已修复）AstGrid 列宽不随容器收缩
- **现象**：固定 3 列网格在窄容器中被右缘截断
- **修复**：新增 `setFillWidth(true)`（B5）——根因是 minimum=preferred 把视口钉在首选宽；开启后 minimum 放开（每列最低 1px），栅格随容器收缩、列宽实时重分
- **新用法**：`grid.setFillWidth(true)` 可替代 [§14.3](14-cookbook.md) 的动态重建列数方案（Scrollable 视口建议保留）
- **状态**：fixed（2026-11-02）

### ✅（已修复）AstTimeline.Item 无自定义组件槽位
- **现象**：Item 只有 timestamp/title/description 三个文本字段，放不进卡片/按钮
- **修复**：Item 新增 `content` 槽位（B3）——完整构造器 `Item(timestamp, title, description, type, icon, JComponent content)` 与便捷构造器 `Item(timestamp, title, type, content)`；组件渲染在时间戳下方、宽度对齐文字区、高度计入布局
- **新用法**：`new AstTimeline.Item("2026-11-02", "里程碑", Type.PRIMARY, myCardPanel)`
- **状态**：fixed（2026-11-02）

### ✅（已修复）getColor(String) 与实例 getter 脱钩
- **现象**：继承 ElementDarkTheme 覆写 getter 后，getColor("primary") 返回静态常量而非覆写值
- **修复**：`getColor(String)` 全部 17 键改走实例 getter（B2）——覆写即生效，与组件绘制路径同一取值口径
- **状态**：fixed（2026-11-02）

### ✅（已修复）AI 组件族缺失
- **现象**：流式打字机文本 / chat 气泡列表 / markdown 渲染 / 模型推理状态指示器四件缺口，此前需自绘或引第三方依赖
- **修复**：新增 AI 组件族四件（1.11.0）——[AstTypewriter](../components/typewriter.md) / [AstMarkdown](../components/markdown.md) / [AstChatList](../components/chatlist.md) / [AstModelStatus](../components/modelstatus.md)，零依赖、双主题、全状态 WCAG AA
- **新用法**：`tw.append("分片"); tw.complete();` 流式上屏并停光标；`md.setMarkdown("# 标题\n\n正文 **粗体**")` 零依赖渲染；`chat.beginStreaming(); chat.appendStreaming("分片"); chat.endStreaming();` 流式气泡结束换装 Markdown 终渲；`status.setState(AstModelStatus.State.STREAMING); status.updateTokens(128);` 推理状态 + token 计数
- **状态**：fixed（2026-11-02）

---

## 反馈

- [Gitee Issue](https://gitee.com/liux1224/swing-element-ui/issues)
- [GitHub Issue](https://github.com/Liuxiaocy/swing-element-ui/issues)
