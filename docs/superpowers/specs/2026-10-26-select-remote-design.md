# W2-3 Select 远程搜索 + allowCreate 设计（F1）

日期：2026-10-26 · 批次：W2 数据链路第二项 · 状态：已实现
前置：A1 生命周期契约（spec 2026-10-26-dispose-lifecycle——句柄 + 代数 + isDisposed 守卫范式）。

## 目标

选项来自服务端（万级物料/客户）时，AstSelect 不再要求一次性灌入全量：键入（去抖）→ 后台取数 →
弹层展示；无匹配时允许把键入文本直接创建为新选项（标签录入场景）。

## API

```java
select.setOptions(list);                                  // W2-3 顺带补：全量替换（选中保留）
select.setRemoteOptionsProvider((kw) -> service.search(kw)); // 后台线程执行，返回 List<Option>
select.setRemoteDebounceMs(300);                          // 默认主题 getDelayDebounce()（200）
select.setAllowCreate(true);                              // 键入无精确匹配 → 首行「创建 "xxx"」
```

## 行为语义

- **远程模式**（provider 已设且 filterable）：键入不去本地过滤——去抖到期发起
  `AsyncTasks.run(fetch)`（句柄保存 + 代数 remoteSeq + cancel(false) 旧者，A1 范式）；
  取数期间弹层列表区显示 loading 文案行；结果**整组替换 options 直接展示**（服务端已按关键词
  过滤，客户端不二次过滤——服务端模糊匹配不被客户端前缀口径截胡）；弹层打开时以当前输入框
  文本发起一次初始取数（Element remote 语义）。provider 抛异常/null：静默按空结果处理
  （System.err 留痕，不弹通知——弹通知在键入场景过于打扰）。选中集不随 options 替换丢失
  （标签常驻，Element remote 语义）。回调 EDT；dispose/世代守卫同 CrudPage。
- **allowCreate**（本地/远程皆可，需 filterable）：rebuildList 时键入文本非空且 options 中
  无 **label 严格 equals** 匹配 → entries 首位插入 CreateOption（显示 i18n
  `select.create`「创建 "xxx"」）；选中它 = 物化为普通 Option 入 options（去重）后走既有
  choose 路径——标签/表单值/回调都是干净文本，不含装饰前缀。键盘 Enter 落在首行即创建
  （activeIndex 重置首项既有语义）。
- **setOptions(List)**：全量替换（防御拷贝），selected 原样保留（remote 语义同源）。

## 自检

去抖（连打两键只发最后一次关键词）/ loading 状态文案 / 结果替换与选择回读 / 防串台（慢旧请求
结果不覆盖新关键词）/ allowCreate 物化全链路（键入→创建→selected 干净文本→options 含新项）/
精确匹配不出现创建行 / dispose 终局在途不落 / IAE（负去抖）/ 停点（去抖定时器单发自熄 + onDispose
停表取消句柄）。反向验证：中和终局守卫后断言咬合。

## i18n

`select.remote-loading`（搜索中…）/ `select.create`（创建 "{0}"）+ demo 远程搜紾示例键，四源。

## 决策记录

| # | 决策 | 被弃备选（原因） |
|---|---|---|
| 1 | 远程结果不做客户端二次过滤 | 双重过滤口径不一（服务端模糊 vs 客户端 contains）会截胡服务端结果 |
| 2 | provider 异常静默空结果 + err 留痕 | 弹 AstNotification（键入场景反复打扰）；抛到调用线程（后台线程无处接） |
| 3 | 创建行 = CreateOption 子类走既有 choose 路径 | 独立行组件 + 独立选择分支（复用键盘/窗口化/激活语义成本更低） |
| 4 | 精确匹配判定 label 严格 equals（大小写敏感） | ignoreCase（Element 同款为精确匹配；宽松判定会让「已存在不同大小写项」仍弹创建行） |
| 5 | 去抖用单发 Swing Timer（功能定时器，非动画通道） | Animator 通道（去抖是调度语义非动画语义；AstPopover/AstSearchInput 先例） |
