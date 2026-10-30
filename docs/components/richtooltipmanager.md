# RichTooltipManager 富文本提示跟踪器

为任意组件注册 [RichTooltip](richtooltip.md)：悬停 500ms 后弹出、离开（或按下）立即消失
——Swing ToolTipManager 模式的富文本版，全局单例。

## 基本用法

```java
import org.swelement.ui.AstButton;
import org.swelement.ui.AstRichTooltip;
import org.swelement.ui.AstRichTooltipManager;

AstButton del = new AstButton("删除");
AstRichTooltipManager.getInstance().register(del,
        new AstRichTooltip("删除", "该操作不可撤销。\n确认后立即生效。"));

AstRichTooltipManager.getInstance().unregister(del);   // 主动注销（可选）
```

## 防泄漏设计

- 注册表为 `WeakHashMap<Component, AstRichTooltip>`：宿主组件失去强引用后自动从注册表
  清理，不阻止 GC（手动 unregister 非必需，但推荐在明确卸载时调用）；
- 鼠标监听器是所有组件共用的一个无状态实例（经事件 source 定位组件），不持有任何组件
  引用，不破坏弱键回收；
- 重复 register 同一组件覆盖旧 Tooltip（监听器按 AWT 语义去重，重复注册安全）。

## 方法

| 方法 | 说明 |
|---|---|
| `getInstance()` | 全局单例 |
| `register(component, tooltip)` | 注册（component/tooltip 为 null 抛 IAE；悬停 500ms 弹出） |
| `unregister(component)` | 注销（移除监听、取消待弹定时器、显示中则立即隐藏；null 抛 IAE） |

自检：`java -ea -cp out org.swelement.ui.AstRichTooltipManager`
