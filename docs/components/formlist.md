# FormList 动态字段组

组合层（`org.swelement.composite` 包）聚合组件：**动态字段组**——ProComponents
`ProFormList` 对应。同一份字段模板复制出 N 组可增删的子表单：联系方式多行、
多道工序参数、多收货地址等「一组字段 × 未知组数」录入场景的一行级收敛。
每组内嵌**独立** [AstDynamicForm](dynamicform.md)——组内校验、错误行呈现、
touched 语义全部白得，组间互不影响。

## 快速开始

```java
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.swelement.composite.AstFormList;
import org.swelement.ui.AstDynamicForm;

AstFormList list = new AstFormList("联系方式", new AstFormList.GroupSpec(
        new AstDynamicForm.FieldSpec("类型", AstDynamicForm.InputType.SELECT)
                .options("手机", "座机", "邮箱"),
        new AstDynamicForm.FieldSpec("号码", AstDynamicForm.InputType.TEXT).required(true)));
list.addGroup();  list.addGroup();                  // 「联系方式 1」「联系方式 2」…
List<Map<String, String>> values = list.getValues();  // 每组 label → 表单值串
list.validateGroup(0);                                // 组内校验（必填/正则白得）
```

## API

| 方法 | 说明 |
|------|------|
| `AstFormList(String groupLabel, GroupSpec template)` | 创建动态字段组列表（初始零组，显示空态提示）；groupLabel null/空串、template null IAE |
| `GroupSpec(AstDynamicForm.FieldSpec... fields)` | 一组的字段模板（每组构建时**防御性拷贝**——FieldSpec 可变且被表单按引用保留，模板可安全复用/多列表共享）；null / 含 null 元素 IAE |
| `addGroup()` | 追加一组（组标题序号 = 当前组数 + 1；字段按模板拷贝构建、应用模板默认值） |
| `removeGroup(int index)` | 删除指定组（后续组标题序号自动重排 1..N；**V1 直接删无确认**——业务需要确认时继承本类重写前置拦截，确认后 `super.removeGroup(idx)`）；越界 IAE |
| `getGroupCount()` | 当前组数 |
| `getGroupForm(int index)` | 指定组的子表单（字段级读写/校验下钻入口）；越界 IAE |
| `validateGroup(int index)` | 校验指定组（= 该组 `AstDynamicForm.validateForm()`：必填/正则/类型规则 + 错误行呈现 + 首错语义） |
| `getValues()` | 收集全部组值（组序；每组 label → 值串，模板字段构造序；FormValueProvider 优先、JTextComponent 兜底——与 AstFormDialog 同口径） |
| `setValues(List<Map<String, String>> values)` | 回填（编辑场景）：先对齐组数（超出截删、不足补建，组标题随之重排）再逐组回填；未知标签静默忽略、null 值条目跳过；null / 含 null 元素 IAE |

## 结构契约

- 每组 = AstSection（标题 = 组标签 + 空格 + 序号，i18n `formlist.group-title`
  「{0} {1}」）内嵌独立 AstDynamicForm；组头部右侧「删除」按钮（textStyle 小号）；
- 组间间距 `Space.LG`（区块级）、组列 ↔ 底部「添加」按钮行 `Space.MD`；
  「添加{0}」文案 i18n `formlist.add`；
- 零组空态 = 轻提示行（i18n `formlist.empty`，textSecondary 派生 AA 4.5 对比度
  ——不用大插图 AstEmpty，表单内联占位场景过重）；
- 删除即弃其值（无暂存）；组标题序号增删后始终 1..N 连续。

## V1 边界

- `FormValueProvider` 整体取值通道不做——值经 `getValues` 由业务在
  [AstFormDialog](formdialog.md) onSubmit 内自行组装；
- 嵌入 AstFormDialog 时本件作为普通字段组件（JComponent）添加即可；
- i18n V1 语义：组件构造时取值，`setLocale` 后需重建组件方刷新。

自检：`java -ea -cp out org.swelement.composite.AstFormList`
（Showcase 演示：「聚合组件 → 动态字段组」，预填 2 组 + 添加/删除实操 + 收集值回显）
