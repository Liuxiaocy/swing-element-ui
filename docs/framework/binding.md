## 属性绑定层（A3 · 2026-10-26）

`AstBindings`（`framework.util`）把 Ast 组件的表单值接入**标准 PropertyChange 观察**——
企业评审识别的「全库无 firePropertyChange」缺口清偿。

```java
import org.swelement.framework.util.AstBindings;
import org.swelement.ui.AstInput;

// ① 单向绑定（组件 → Map）
AstInput field = new AstInput("设备编号");
Map<String, String> model = new HashMap<>();
Runnable unbind = AstBindings.bind(field, model, "deviceCode");

// ② 双向绑定（两 FormValueProvider 互相同步，循环抑制）
Runnable unbind2 = AstBindings.bindBidirectional(input1, input2);

// ③ 表单级聚合（快照式）
Map<String, String> snapshot = AstBindings.aggregate(fields);  // 一次取全
AstBindings.disaggregate(fields, snapshot);                     // 一次回填
```

### 值变更广播协议

组件在值变写点调用 `AstBindings.fireValueChange(this, oldValue, newValue)`（一行零侵入）；
外部经 `addValueChangeListener` / `removeValueChangeListener` 观察——**AstBindings 自持
PropertyChangeSupport 通道**（Component 的 firePropertyChange(Object) 是 protected，不能外部调）。

### 方法

| 方法 | 说明 |
|---|---|
| `fireValueChange(source, old, new)` | 值变广播（组件值变写点调用） |
| `addValueChangeListener(field, l)` / `removeValueChangeListener(field, l)` | 观察注册/摘除 |
| `bind(field, map, key)` → `Runnable` | 单向绑定（解绑器返回） |
| `bindBidirectional(a, b)` → `Runnable` | 双向绑定（循环抑制） |
| `aggregate(fields)` / `disaggregate(fields, model)` | 表单级聚合快照/回填 |

自检：`java -ea -cp out org.swelement.framework.util.AstBindings`
