# 批次 A 收尾清理（Wave 2）设计

- **日期**：2026-11-10
- **状态**：已批准（两项裁定经用户确认）
- **来源**：Wave1 终审遗留（表头收口组）+ 五批终审 ④ 视觉类立案；⑥ 非文字对比度留 Wave3
- **分支**：`feat/a-cleanup-wave2`（自 main@2b8bd22）
- **性质**：修复方向均出自终审报告与本波确认裁定

## 1. 范围与验收（9 项）

### A 表头收口组（4 项——编辑串行缺陷最后用户可达路径）

| # | 项 | 锚点 | 修复方向 | 验收 |
|---|---|---|---|---|
| A1 | core.setSort 编辑器收口（一处覆盖表头点击+门面） | core setSort:1302；表头点击 :482 汇入 | 方法体首 `closeEditSession(true)`（stop 优先——排序 raw 稳定；门面路径双重关闭无害：isEditing=false 即跳过） | 编辑中**点表头**排序→提交落原行（Wave1 终审探针 c/b改/b 场景复现为钉） |
| A2 | setPageSize 收口 | 门面 setPageSize:1036 | 首行 `closeEditSession(true)`（同 setPage——翻页 raw 稳定） | 编辑中 setPageSize→提交落原行 |
| A3 | setFilter/clearFilter 收口 | 门面 :996/:1005 | 首行 `closeEditSession(true)`（过滤可能隐藏被编辑行——先提交保数据） | 编辑中 setFilter→提交落原行（行被隐藏也数据不丢） |
| A4 | Wave1 注记删除 + CHANGELOG | table.md/api/table.md 两处注记 | A1-A3 落地后删「未收口」注记；CHANGELOG Wave2 句（编辑会话收口自此覆盖全部结构变更路径：removeRows/setRows/clearRows/setSort/setPage/setPageSize/setFilter/clearFilter） | 文档三面一致 |

### B ④ 视觉类（5 项）

| # | 项 | 锚点 | 修复方向 | 验收 |
|---|---|---|---|---|
| B1 | 光标基类统一 | AstInteractiveComponent :85（构造期恒 HAND）/setEnabled:510 | setEnabled 覆写内加 `setCursor(Cursor.getPredefinedCursor(enabled ? HAND_CURSOR : DEFAULT_CURSOR))`——**全库交互件（24 件）禁用态不再显手型**；已自设光标的组件不冲突（setEnabled 只在切换时设置）；A2 批 ColorPicker 先例对齐 | 任一交互件禁用后 getCursor 非 HAND；启用恢复 HAND；既有用例零回归；CHANGELOG 行为变化声明 |
| B2 | 16 文件类头 javadoc 示例清扫 | 各 A5 弃用 setter 使用处（类 javadoc 示例） | 示例改 add/removeXxxListener 新 API + 弱引用持纪律一句 | 全库类头示例零弃用 API 引用 |
| B3 | AstPagination 存量登记 | guidelines 监听器注册规范节 | 存量登记表补一行（强引用 ArrayList、add(null) 无 IAE——遗留形态，新代码勿学） | guidelines 落地 |
| B4 | Cascader setSelectedPath 父级路径文档化 | setSelectedPath javadoc/cascader.md | 补一句：单选模式接受父级路径（交互不可达态，多选侧叶级强制——不对称为已知语义） | 两处落地 |
| B5 | A3 两条微项 | AstDialog/AstDrawer Completion 结算 | 宿主 dispose 后迟到结算：现状静默忽略（无害——确认即可，如 dispose 竞态窗口有异常则修）；取消后 220ms Enter 再入：**不修**（弹层已关语义上属新交互，登记即可） | 结论记录于报告 |

## 2. 不做

⑥ 非文字对比度专项（WCAG 1.4.11 3:1——独立视觉轮 Wave3）；其余各批散落 minor（账本顺延）。

## 3. 兼容性

A 组零公开 API 变化（缺陷态修复）；B1 为全库可见行为变化（禁用手型消失——修复方向，CHANGELOG 声明）；B2-B4 纯文档。

## 4. 任务分组（3 个）

T1＝A 组四项+钉；T2＝B1 光标统一+钉+回归（24 件交互件抽查）；T3＝B2-B4 清扫+登记（纯文档）+CHANGELOG+全量门禁收口。
