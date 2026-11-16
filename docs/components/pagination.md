# Pagination 分页

当数据量过多时，使用分页分解数据。

## 基本用法

基础的分页用法。

![基本用法](../screenshots/pagination-default.png)

```java
import org.swelement.ui.AstPagination;

// 创建分页组件（总数据量100，每页10条，初始第1页）
AstPagination pagination = new AstPagination(100, 10, 1);

// 监听页码变化
pagination.addPageChangeListener(page -> {
    System.out.println("当前页: " + page);
});
```

## 自定义每页数量

修改每页显示的数据量。

![自定义每页数量](../screenshots/pagination-pagesize.png)

```java
import org.swelement.ui.AstPagination;

// 创建分页组件（总数据量200，每页20条）
AstPagination pagination = new AstPagination(200, 20, 1);

// 动态修改每页数量
pagination.setPageSize(50);
```

## Pagination 属性

| 参数 | 说明 | 类型 | 可选值 | 默认值 |
|------|------|------|--------|--------|
| totalCount | 总数据量 | int | — | 0 |
| pageSize | 每页数量 | int | — | 10 |
| initialPage | 初始页码 | int | — | 1 |

## Pagination 方法

| 方法名 | 说明 | 参数 | 返回值 |
|--------|------|------|--------|
| getTotalCount | 获取总数据量 | — | int |
| setTotal | 设置总数据量 | int t | void |
| getPageSize | 获取每页数量 | — | int |
| setPageSize | 设置每页数量（**W14-T3 行为变化**：每次调用〔含同值〕重置回第 1 页并派发 size-change；页码监听不因重置触发） | int s | void |
| getCurrentPage | 获取当前页码 | — | int |
| setCurrentPage | 设置当前页码 | int v | void |
| getTotalPages | 获取总页数 | — | int |
| addPageChangeListener | 添加页码变化监听器 | IntConsumer l | void |
| addPageSizeChangeListener | 添加每页条数变化监听器（W14-T3；A5 弱引用多播——add(null) 抛 IAE、remove(null) 无操作；回调内 getCurrentPage() 已重置回 1） | IntConsumer l | void |
| removePageSizeChangeListener | 注销每页条数变化监听器（W14-T3） | IntConsumer l | void |

## 每页条数变化事件（W14-T3）

`addPageSizeChangeListener(IntConsumer)` / `removePageSizeChangeListener(...)`（A5 弱引用多播）：载荷 = 新每页条数。**行为变化（随 W14 CHANGELOG 声明）**：`setPageSize(int)` 此前不重置页号（越界页码可滞留），现**每次调用（含同值）重置回第 1 页并派发 size-change**——重置先于派发（回调内 `getCurrentPage()` 已为 1）；页码变更监听器**不**因重置触发（单一 size 通知）。

```java
import org.swelement.ui.AstPagination;

final AstPagination pager = new AstPagination(250, 10, 3);
final java.util.function.IntConsumer onSize = new java.util.function.IntConsumer() {
    public void accept(int size) {
        System.out.println("size=" + size + " · page=" + pager.getCurrentPage());   // setPageSize(50) → "size=50 · page=1"
    }
};
pager.addPageSizeChangeListener(onSize);   // onSize 须保持外部引用（A5 弱引用纪律——匿名 lambda 无外部引用会被 GC 后静默失效）
pager.setPageSize(50);                     // 重置回第 1 页 + 派发 size-change（页码监听不触发）
```
