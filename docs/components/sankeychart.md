# SankeyChart 桑基图

能量流/流量分布桑基图：列分层布局（无入边节点 = 列 0，其余 = 最长入边路径深度）→ 列 x 坐标
均分 → 同列排序（名称字典序初始 + 3 轮重心松弛，扫掠方向逐轮交替）→ 节点高 ∝ 吞吐
（throughput = 入流 + 出流之和，全图统一归一）。流量连线为「带状贝塞尔」缎带——段宽 ∝ 链接值
占源节点吞吐比例，颜色 = 源节点色板色 alpha 0.35；同一目标节点的各段按源侧 y 中心排序、
目标带自节点顶无缝平铺。

交互：hover 节点 → tooltip「名称 + 吞吐」；hover 连线 → 「src → dst + 值」（节点命中优先）。

```java
import org.swelement.chart.SankeyData;
import org.swelement.ui.AstSankey;

SankeyData data = new SankeyData();
data.addNode("煤炭"); data.addNode("风电"); data.addNode("电网"); data.addNode("用户");
data.addLink("煤炭", "电网", 300);
data.addLink("风电", "电网", 150);
data.addLink("电网", "用户", 450);
AstSankey sankey = new AstSankey(data);
```

## 数据模型 SankeyData

- `addNode(name)`：非空（null/空串/全空白 → IAE）且唯一（重名 → IAE）。
- `addLink(src, dst, value)`：两端必须已注册；value 必须有限且 &gt; 0——NaN/±∞ 统一拒绝
  （IAE，消息含 "must be finite"，**V5 破坏性收紧**：NaN 会让 ≤0 比较恒 false 静默漏过）；
  自环（src==dst）与成环拒绝——addLink 前从 dst 出发沿既有链接 DFS 检查可达 src，
  可达则新链接首尾相接成环（消息含 "link would create a cycle"）。
- `nodeThroughput(name)`：入流 + 出流之和（布局归一口径）；孤立节点返回 0；未命中 → IAE。
- `getNodes()`/`getLinks()` 为不可变视图；变更经 `SankeyDataListener` 通知（组件自动重布局）。

## SankeyChart 方法

| 方法 | 说明 |
|---|---|
| `AstSankey(SankeyData)` | 构造（data null → IAE） |
| `setSankeyData(SankeyData)` | 换数据：清空 hover/tooltip，fade 渐入（null → IAE） |

布局为纯数学件可独立使用：`SankeyLayout.layout(data, width, height, nodeWidth, gap)`
返回 `Result`（`nodePosition`/`nodeHeight`/`columnOf`/`linkSegments()`；width/height/nodeWidth
非有限或 ≤0、gap 非有限或 &lt;0 → IAE）。

自检：`java -ea -cp out org.swelement.ui.AstSankey`（数据模型与布局另见
`java -ea -cp out org.swelement.chart.SankeyData`、`java -ea -cp out org.swelement.chart.SankeyLayout`）

## 点击事件（W6 批次 B）

双监听器注册：`addNodeClickListener(Consumer<String>)` / `addLinkClickListener(Consumer<SankeyData.Link>)`
（各配 remove 对偶）。mouseReleased 左键、无拖拽（<4px）时——命中节点矩形回调节点名
（`hitNode`，节点命中优先于连线：重叠容差带内先判节点）；未命中节点而命中缎带回调
`SankeyData.Link` 实例（`getSrc()/getDst()/getValue()` 可查，连中点取样在缎带 y 带内源/
目标端线性插值）。A5 持有纪律：弱引用多播——匿名 lambda 无外部引用会被 GC 后静默失效，
请以页面字段或 `putClientProperty` 挂事件源保持引用。

```java
import org.swelement.chart.SankeyData;
import org.swelement.ui.AstSankey;

SankeyData data = new SankeyData();
data.addNode("煤炭"); data.addNode("电网"); data.addNode("用户");
data.addLink("煤炭", "电网", 300);
data.addLink("电网", "用户", 300);
AstSankey sankey = new AstSankey(data);
final java.util.function.Consumer<String> onNode = new java.util.function.Consumer<String>() {
    public void accept(String node) {
        System.out.println("命中节点：" + node);
    }
};
sankey.addNodeClickListener(onNode);   // onNode 须保持外部引用（A5 弱引用纪律）
final java.util.function.Consumer<SankeyData.Link> onLink =
        new java.util.function.Consumer<SankeyData.Link>() {
    public void accept(SankeyData.Link link) {
        System.out.println("命中连线：" + link.getSrc() + " → " + link.getDst());
    }
};
sankey.addLinkClickListener(onLink);   // onLink 须保持外部引用（A5 弱引用纪律）
```

## 数据变更自动重排与 refresh（W16）

构造即订阅 `SankeyData.addListener`——数据 `addNode`/`addLink` 等变更后**自动重排**：
惰性失效布局缓存 + **单次 repaint 合并去抖**（连续多变异合并为一帧重排，免调用方逐次
手动 `refresh`）。`refresh()`——手动立即重排口：清布局/缎带缓存与 hover 命中态并重绘，
**不经去抖窗口**（调用后恰一次 repaint）。重排后 W6 点击/hover **命中态随新布局同步
重建**（lastLayout 单点重登——点击命中测试防陈旧布局窗口）。

```java
import org.swelement.chart.SankeyData;
import org.swelement.ui.AstSankey;

SankeyData data = new SankeyData();
data.addNode("火电");
data.addNode("电网");
data.addLink("火电", "电网", 60);
AstSankey chart = new AstSankey(data);   // 构造即订阅——自动重排生效
data.addNode("储能");                     // 数据变更 → 惰性失效 + 合并去抖单次重排
data.addLink("电网", "储能", 20);         // 与上一变异合并为一次 repaint
chart.refresh();                          // 可选：手动立即重排（不经去抖窗口）
```
