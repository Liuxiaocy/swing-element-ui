# Wave5 清账 + 1.12.0 发布 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 清账五散件（门禁重试/AstListPage 迁移/滑块窄带文档量化/框架 addNotify 主题补发/基线扩容）+ 发布 1.12.0。

**Architecture:** 唯一行为变化在框架基类 `AstAbstractComponent`（出层期主题切换→重新入层补发一次 `onThemeUpdated`）；其余为工具加固、demo 迁移、文档与基线；发布为版本坐标转正。

**Tech Stack:** Java 8 Swing / Python 3（run-checks）/ 纯文本 spec 体系。

**Spec:** `docs/superpowers/specs/2026-11-12-a-cleanup-wave5-design.md`

## Global Constraints

- 文字对比度 ≥4.5:1（WCAG AA），非文字 ≥3:1（1.4.11）——本波不新增取色，③为文档量化
- 无硬编码色值（token 派生）；Java 8 语法（无 var/lambda 推断依赖）
- 探针/注入试验一律放系统临时目录，**不入库**
- 冒烟需要杀进程时用 `jps -l` 差集只杀本次 PID（W4 误杀教训）
- `docs/generated/components.json` 禁止手工编辑（本波不触发）
- 分支 `feat/a-cleanup-wave5`；每任务独立提交；提交信息中文、格式随库内先例（`fix(ui): ...` 等）

---

### Task 1: 框架 addNotify 主题补发（spec ④——唯一行为风险项）

**Files:**
- Modify: `src/org/swelement/framework/AstAbstractComponent.java`（构造器 ~:55-62 / `onThemeChanged` ~:93-97 / `addNotify` ~:378-385 / `selfCheckRemoveNotify` ~:464-558）
- Test: 同文件 `selfCheckRemoveNotify`（既有探针扩展——本库自检即测试）

**Interfaces:**
- Produces: 框架新契约「组件重新入层时，若出层期间主题已变，补发一次 `onThemeUpdated(missed, current)`（old≠new 保证）」——Task 5 发布条目引用；不新增公开 API。

- [ ] **Step 1: RED——扩展 selfCheckRemoveNotify 探针，验证补发缺失**

把匿名子类的命中计数改为记录 (old,new) 对；在「出层后不得再收通知」断言之后、「re-add：hover 仍可播放」段内先加补发断言。改动两处：

①匿名子类（~:475-483）回调体替换：

```java
final java.util.List<String> themeLog = new java.util.ArrayList<>();
AstInteractiveComponent comp = new AstInteractiveComponent() {
    @Override protected void selfCheck() { }
    /** 记录每次主题回调的 old->new 对（Wave5 ④：补发契约可观测）。 */
    @Override protected void onThemeUpdated(org.swelement.core.theme.Theme o,
                                           org.swelement.core.theme.Theme n) {
        themeLog.add(o.getName() + "->" + n.getName());
    }
};
```

②既有三处计数断言改口径 + 新增补发断言（~:507-522 区域）：

```java
// 原：assert themeHits[0] == 1 : "入层后应收到主题变更通知, got " + themeHits[0];
assert themeLog.size() == 1 : "入层后应收到主题变更通知, got " + themeLog.size();
// 原：assert themeHits[0] == 1 : "出层后不得再收主题变更通知（removeNotify 摘除生效）, got " + themeHits[0];
assert themeLog.size() == 1 : "出层后不得再收主题变更通知（removeNotify 摘除生效）, got " + themeLog.size();
```

re-add 段（原 `assert themeHits[0] == 2` 前）插入：

```java
// Wave5 ④：出层期间 missed 的主题切换，重新入层时补发一次（old=dark→new=light，
// old≠new 保证）——修复 29 件 onThemeUpdated 派生缓存件的陈旧窗口
assert themeLog.size() == 2 : "re-add 应补发出层期间错过的主题切换, got " + themeLog.size();
assert themeLog.get(1).equals(otherTheme + "->" + initialTheme)
        : "补发参数应为 (missed, current), got " + themeLog.get(1);
javax.swing.SwingUtilities.invokeAndWait(new Runnable() { public void run() {
    ThemeManager.setCurrent(otherTheme);
}});
// 原：assert themeHits[0] == 2 : "re-add 后主题通知必须恢复（...）, got " + themeHits[0];
assert themeLog.size() == 3 : "re-add 后主题通知必须恢复（JTabbedPane 切页/动态表单重挂场景）, got " + themeLog.size();
```

（场景时序：initial=light 下入层→切 dark 命中 1 次→出层→切 light 错过→re-add 补发 dark→light 为第 2 次→再切 dark 为第 3 次。）

- [ ] **Step 2: 跑自检确认 RED**

Run: `javac -encoding UTF-8 -d out $(find src -name "*.java") 2>/dev/null || cmd //c build.bat`（用库内 `build.bat`）后 `java -ea -cp "out;lib/*" org.swelement.framework.AstAbstractComponent`
Expected: FAIL——`re-add 应补发出层期间错过的主题切换, got 1`

- [ ] **Step 3: 实现——lastThemeSeen 字段 + 构造器初始化 + onThemeChanged 记录 + addNotify 补发**

字段（放 `disposed` 标记附近，~:412）：

```java
/** 最近一次经主题回调看到的主题实例（Wave5 ④补发判据）。出层期间（removeNotify
 *  已摘除广播）的主题切换收不到 onThemeUpdated；重新入层时据此补发一次，
 *  根治子类 onThemeUpdated 派生缓存（29 件）的陈旧窗口。 */
private Theme lastThemeSeen;
```

构造器（`ThemeManager.ensureDefaultTheme();` 之后一行）：

```java
this.lastThemeSeen = ThemeManager.getCurrent();
```

`onThemeChanged`（final 回调，记录后分发）：

```java
@Override
public final void onThemeChanged(Theme oldTheme, Theme newTheme) {
    lastThemeSeen = newTheme;
    onThemeUpdated(oldTheme, newTheme);
}
```

`addNotify`（重挂两行监听之后、方法结束前追加；`disposed` 早退守卫已在方法首——终态不补发）：

```java
Theme cur = ThemeManager.getCurrent();
if (cur != lastThemeSeen) {          // 出层期间主题确实变了（身份比较：同名同实例）
    Theme missed = lastThemeSeen;
    lastThemeSeen = cur;
    onThemeUpdated(missed, cur);     // 补发一次（old≠new 保证）
}
```

- [ ] **Step 4: 跑自检确认 GREEN + 变异验证**

Run: `cmd //c build.bat && java -ea -cp "out;lib/*" org.swelement.framework.AstAbstractComponent`
Expected: `AstAbstractComponent self-check OK`
变异：注释掉 addNotify 补发四行 → 重编译重跑 → 应回到 Step 2 的 RED → 恢复四行重编译确认绿。

- [ ] **Step 5: 受益方抽查钉——AstTable（缓存 Swing 子组件底色件）**

`AstTableCore.themeSync()`（:1113）首行 `scroll.getViewport().setBackground(fillBlank())`——即钉的可观测值。先在 `AstTableCore` 加断言用访问器（先例：`setViewportView` 上方「断言用」getter，:1124 附近）：

```java
/**
 * 断言用：当前滚动视口背景（Wave5 ④受益方钉——themeSync 首行所设值的可观测口）。
 */
Color viewportBackground() { return scroll.getViewport().getBackground(); }
```

再在 `src/org/swelement/ui/AstTable.java` `selfCheck` 末尾（主题现场恢复段之前）加钉（`core` 为本类私有字段、`fillBlank()` 包内可达——断言口径与 themeSync 首行逐字镜像，不硬编码色值）：

```java
// Wave5 ④受益方钉：表出层期间切主题→重新入层，内核 viewport 底色应随补发刷新
{
    String savedT = theme().getName();
    try {
        javax.swing.JPanel host = new javax.swing.JPanel();
        AstTable tbl = new AstTable(new AstTableColumn[]{
                new AstTableColumn("列甲", 100), new AstTableColumn("列乙", 100)});
        host.add(tbl);                            // 入层
        ThemeManager.setCurrent("element-light"); // 常规回调路径先刷一遍
        host.remove(tbl);                         // 出层：removeNotify 摘除主题广播
        ThemeManager.setCurrent("element-dark");  // missed（无补发时 viewport 停留 light）
        host.add(tbl);                            // 重新入层：addNotify 补发 → themeSync
        assert tbl.core.viewportBackground().getRGB() == tbl.core.fillBlank().getRGB()
                : "re-add 后 viewport 底色应随补发刷新为当前主题 fillBlank";
    } finally { ThemeManager.setCurrent(savedT); }
}
```

（先红：无补发时 viewport 停留 element-light 的 fillBlank，断言不等→红。注意与 Step 1 实现的先后——本钉在 Step 4 变异验证之后、与框架钉同批跑先红后绿亦可；实施顺序取「先加钉跑红→实现→跑绿」与本任务其余钉一致。）

- [ ] **Step 6: 相关件回归 + 全量门禁**

Run: `java -ea -cp "out;lib/*" org.swelement.ui.AstSlider` / `org.swelement.ui.AstProgress` / `org.swelement.ui.AstCircularProgress` / `org.swelement.ui.AstTable`（Wave4 B2③④ 同实例/出层缓存钉不回归），然后 `cmd //c run-checks.bat`
Expected: 全绿（B2 系钉与补发共存——滑块身份键缓存本就不依赖补发，计数不变；AstAbstractComponent 系两断言更新后口径一致）。

- [ ] **Step 7: Commit**

```bash
git add src/org/swelement/framework/AstAbstractComponent.java src/org/swelement/ui/AstTable.java
git commit -m "fix(framework): Wave5 ④——addNotify 补发出层期间错过的主题切换（lastThemeSeen 身份判据+old≠new 保证），29 件 onThemeUpdated 派生缓存件陈旧窗口根治；AstTable 受益方钉+对称性自检计数口径随补发更新"
```

---

### Task 2: run-checks 门禁级重试一次（spec ①）

**Files:**
- Modify: `tools/run-checks.py:165-179`（`run_one`）

**Interfaces:**
- Produces: `run_one(label, idx, total, args, records, timeout=120, retries=1)`——失败自动重试一次；`--json` records 含 `"retries"` 字段（int，实际重试次数）。

- [ ] **Step 1: 注入探针（临时目录，不入库）**

写 `%TEMP%/w5_retry/fake_once.py`（首次运行建标记退出 1，二次见标记退出 0）与 `fake_always.py`（恒退出 1），及驱动 `probe.py`（importlib 载入 `tools/run-checks.py` 调 `run_one`，捕获 stdout）：

```python
# probe.py 骨架
import importlib.util, io, sys, contextlib, os
spec = importlib.util.spec_from_file_location("rc", "tools/run-checks.py")
rc = importlib.util.module_from_spec(spec); spec.loader.exec_module(rc)
# 用例 1：瞬时失败——exit 0 期望 + stdout 含 "RETRY"
buf = io.StringIO()
with contextlib.redirect_stdout(buf):
    code, out, disp = rc.run_one("probe", 1, 1, [sys.executable, os.path.join(os.environ["TEMP"], "w5_retry", "fake_once.py")], records=None)
assert code == 0 and "RETRY" in buf.getvalue(), (code, buf.getvalue())
# 用例 2：持续失败——exit 非 0（重试不吞真失败）+ stdout 含 "RETRY" 与两行 FAIL
...
print("W5 retry probe OK")
```

Run: `python probe.py`（工作目录＝仓库根）
Expected: 用例断言失败（现 `run_one` 无重试，用例 1 code==1）。

- [ ] **Step 2: 实现重试**

`run_one` 替换为：

```python
def run_one(label, idx, total, args, records, timeout=120, retries=1):
    """执行单条自检命令的最小单元（single 与批量清单共用，P2-2.3）：
    进度行走 print（--json 时 stdout 已整体切到 stderr），records 非 None 时追加
    --json 结构化结果 {idx, cmd, status, elapsed_ms, retries}（records 构造唯一落点）。
    Wave5 ①：失败时重试 retries 次（默认 1）——Robot 合成交互探针（edtAwait 3s/hover）
    在满载门禁下偶发超时，一次复跑即绿（W4 合并前 3 轮实证）；两次均失败才算失败，
    RETRY 行显式标注不吞真失败。返回 (rc, out, display)——rc/取值为末次尝试。"""
    display = " ".join(args[1:6])
    t0 = time.time()
    rc, out = run_cmd(args, timeout=timeout)
    status = "PASS" if rc == 0 else "FAIL"
    print("[%s %d/%d] %s  %s" % (label, idx, total, status, display), flush=True)
    retried = 0
    while rc != 0 and retried < retries:
        retried += 1
        print("[%s %d/%d] RETRY %s" % (label, idx, total, display), flush=True)
        rc, out = run_cmd(args, timeout=timeout)
        status = "PASS" if rc == 0 else "FAIL"
        print("[%s %d/%d] %s  %s  (retry)" % (label, idx, total, status, display), flush=True)
    if records is not None:
        records.append({"idx": idx, "cmd": " ".join(args), "status": status,
                        "elapsed_ms": int(round((time.time() - t0) * 1000)),
                        "retries": retried})
    return rc, out, display
```

- [ ] **Step 3: 探针转绿 + 单条真检查冒烟**

Run: `python probe.py` → `W5 retry probe OK`；`python tools/run-checks.py --single org.swelement.ui.AstTag` → 常规路径输出不变（无 RETRY）。

- [ ] **Step 4: 全量门禁 2 轮**

Run: `cmd //c run-checks.bat` ×2（约 7 分钟/轮）
Expected: 2 轮全绿、无 RETRY 行为最佳（偶现 RETRY 后 PASS 亦合格——重试即为此）。

- [ ] **Step 5: Commit**

```bash
git add tools/run-checks.py
git commit -m "fix(tools): Wave5 ①——run-checks 门禁级失败重试一次（RETRY 显式标注+records 补 retries 字段；时序探针满载偶发超时一次复跑即绿，两次均败才算败）"
```

---

### Task 3: AstListPage 11 处弃用 import 迁移（spec ②）

**Files:**
- Modify: `src/org/swelement/demo/showcase/DataPages.java`（:111 import + :953/:958 使用）
- Modify: `src/org/swelement/demo/showcase/LayoutPages.java`（:110 import + :421/:426 使用）
- Modify: `src/org/swelement/demo/ComponentShowcase.java`、`showcase/CompositePages/FeedbackPages/ChartPages/ShowcaseKit/OtherPages/BasicPages/NavPages/InputPages.java`（各 1 处纯残留 import 删除；ComponentShowcase :269/:992 为导航目录字符串，**不动**）
- Modify: `src/org/swelement/ui/AstListPage.java`（javadoc「demo 三处实景即兼容基线」句更新）

**Interfaces:** 无——纯 demo 迁移（薄别名 extends 新址，槽位/bind 签名原样继承，调用代码零改动）。

- [ ] **Step 1: 全量核实清单**

Run: `grep -rn "new AstListPage\|AstListPage\.\(bind\|set\)" src/org/swelement/demo/ | grep -v import`
Expected: 恰 DataPages 2 行 + LayoutPages 2 行（若多出第三处实景——javadoc 所记「三处」——一并迁移）。

- [ ] **Step 2: 两处实景迁移 + 9 处残留删除**

DataPages/LayoutPages：`import org.swelement.ui.AstListPage;` → `import org.swelement.composite.AstListPage;`（调用行零改动）。其余 9 文件：整行删除该 import。

- [ ] **Step 3: 弃用垫片 javadoc 更新**

`ui/AstListPage.java` :15 句「既有调用零改动编译通过（demo 三处实景即兼容基线）」改为「既有调用零改动编译通过（demo 实景已于 Wave5 迁至新址，兼容基线现为空）」。

- [ ] **Step 4: 编译 + 收口验证**

Run: `cmd //c build.bat` → 成功；`grep -rn "org.swelement.ui.AstListPage" src/org/swelement/demo/` → 零命中。
（showcase 冒烟可选——纯 import 迁移无行为面；若跑，杀进程用 jps -l 差集只杀本次 PID。）

- [ ] **Step 5: Commit**

```bash
git add src/org/swelement/demo/ src/org/swelement/ui/AstListPage.java
git commit -m "refactor(demo): Wave5 ②——AstListPage 11 处弃用 import 清账（2 处实景迁 composite 新址+9 处残留删除+垫片 javadoc 基线句更新）"
```

---

### Task 4: 滑块窄带文档量化 + 基线扩容 4 场景（spec ③⑤）

**Files:**
- Modify: `src/org/swelement/ui/AstSlider.java`（`deriveTrackInk`/`deriveThumbBorderInk` javadoc，~:364-380 区域）
- Modify: `docs/superpowers/specs/component-design-guidelines.md`（§1.6 末补一句）
- Modify: `tools/VisualBaselineCheck.java`（items 清单 +4，~:91-125 区域）
- Create: `docs/screenshots-baseline/`（transfer.png/carousel.png/table-summary.png/ast-form.png，经 `--refresh` 生成后入库）

**Interfaces:** 无——纯文档/基线（不加代码逻辑）。

- [ ] **Step 1: 窄带数学推导探针（临时目录）**

约束系（Wave4 B2⑦⑧ 先例）：描边 B 需 `ratio(B, fill) ≥ 3` 且 `ratio(B, WHITE) ≥ 3`（滑块圆点硬编码白）。由 WCAG 公式：`ratio(B,WHITE)≥3 → L_B ≤ 0.30`；`ratio(B,fill)≥3` 的 B-暗侧需 `L_B ≤ (L_F+0.05)/3 − 0.05`（要求 L_F ≥ 0.10 才有非负解）、B-亮侧需 `L_B ≥ 3L_F + 0.10`（要求 L_F ≤ 0.0667 才 ≤0.30）——**数学不可兼得带 L_F ∈ (0.0667, 0.10)（相对亮度）**。写 `%TEMP%/W5BandProbe.java` 逐步扫描验证（gray #4D–#5C 落带内、Wave4 样点 (82,82,82)≈0.084 落带内、(90,90,90)≈0.102 落带外纯黑可达——两探针样点均应与推导吻合），跑通后丢弃。

- [ ] **Step 2: 两处 javadoc + guidelines 落地**

`deriveTrackInk` 与 `deriveThumbBorderInk` javadoc 各补（措辞可润，数字以探针验证值为准）：

> 极端自定义主题：滑块圆点为白色硬约束（Element 视觉），当已选填充相对亮度落于约 (0.067, 0.100) 带内时，「描边对白点 ≥3」与「对填充 ≥3」在数学上不可兼得——派生保首要约束（对白点恒 ≥3），带内放弃次级约束（W4 B2⑦ 探针钉此行为；带界推导见 Wave5 ③）。

guidelines §1.6（Wave4 邻外侧口径句之后）补一句：滑块描边双约束不可兼得带（相对亮度约 0.067–0.100）的取舍口径——首要约束对白点 ≥3，带内放弃对填充 ≥3，登记为已知数学限制。

- [ ] **Step 3: VisualBaselineCheck 扩容 4 条**

清单加（构造以现有 API 为准，实施时读各组件构造器签名）：

```java
// Wave5 ⑤扩容：Wave4 C1-C4 边角视觉的基线看守（均静态无动画通道；Carousel 需验确定性）
AstTransfer xf = new AstTransfer(java.util.Arrays.asList(
        new AstTransfer.Item("k1", "选项甲"), new AstTransfer.Item("k2", "选项乙"),
        new AstTransfer.Item("k3", "选项丙"), new AstTransfer.Item("k4", "选项丁")));
items.add(new Item("transfer", xf));
items.add(new Item("carousel", new AstCarousel(buildCarouselSlides())));   // 复用/仿 buildTimeline 先例写 3-4 张文字 SlidePainter
AstTable sumTable = new AstTable(new AstTableColumn[]{
        new AstTableColumn("科目", 110), new AstTableColumn("数值", 90)});
sumTable.addRow("一月", 120);
sumTable.addRow("二月", 80);
sumTable.addRow("三月", 200);
sumTable.setSummary(1, null);   // 默认求和——C4 合计线随基线
items.add(new Item("table-summary", sumTable));
AstForm form = new AstForm();   // C3 路径：裸 JTextField 经 addField 入表（兜底边框 controlBorder）
form.addField("名称", new javax.swing.JTextField());
form.addField("数量", new javax.swing.JTextField());
items.add(new Item("ast-form", form));
```

（`AstTransfer.Item(key,label)` 见 AstTransfer.java:55；`AstCarousel(List<SlidePainter>)` 见 :123；`setSummary(leafCol, null)`=默认求和见 AstTable.java:1424/3573；`addField(label, field)` 见 AstForm javadoc :25。）

- [ ] **Step 4: 确定性验证 → 入基线 → 复检**

Run: `java -cp "out;lib/*" tools.VisualBaselineCheck` → 首跑因基线缺失报 4 项 missing（其余 OK）；连续再跑一次确认两跑间像素零漂移（Carousel 若有 autoplay/动画致漂移：关动画先例在 main 内 `Animator.setAnimationsEnabled(false)` 已有——若仍漂移，该件改投确定性静止构造或弃入并在提交信息注明）；`--refresh` 入基线 → 再跑 `VISUAL BASELINE OK`。

- [ ] **Step 5: 门禁相关段 + Commit**

Run: `cmd //c run-checks.bat`（全量——基线项已入清单）
```bash
git add src/org/swelement/ui/AstSlider.java docs/superpowers/specs/component-design-guidelines.md tools/VisualBaselineCheck.java docs/screenshots-baseline/
git commit -m "docs(ui,tools): Wave5 ③⑤——滑块描边不可兼得带量化入 javadoc/guidelines（相对亮度≈0.067-0.100，首要约束保白点）+基线扩容 4 场景（Transfer/Carousel/Table 合计行/AstForm 裸字段兜底边框）"
```

---

### Task 5: 发布 1.12.0（spec ⑥）

**Files:**
- Modify: `pom.xml:14`（`<version>1.11.0</version>` → `1.12.0`）
- Modify: `CHANGELOG.md`（`## [未发布]` → `## [1.12.0] - 2026-11-12`，Wave5 条目置顶并入）

**Interfaces:** 交付本体；tag `v1.12.0`。

- [ ] **Step 1: CHANGELOG 转正 + Wave5 条目**

`[未发布]` 段九批条目整体转入 `[1.12.0] - 2026-11-12` 段；段首新增 Wave5 条目（格式随先例，要点）：框架 addNotify 主题补发（行为修复——出层期切主题重新入层派生缓存不再陈旧，29 件受益）/run-checks 失败重试一次（RETRY 标注）/demo AstListPage 弃用引用清账/滑块描边不可兼得带文档量化/基线扩容 4 场景。

- [ ] **Step 2: pom 升版**

`pom.xml:14` → `<version>1.12.0</version>`。

- [ ] **Step 3: 全量门禁 1 轮**

Run: `cmd //c run-checks.bat`
Expected: ALL CHECKS PASSED（项数含 4 新基线项——报告实际数，不写死）。

- [ ] **Step 4: Commit + tag（本地）**

```bash
git add pom.xml CHANGELOG.md
git commit -m "chore(release): 1.12.0——批次 A 审计五子项目+Wave1-5 清账全量转正（A5 监听器规范/编辑会话收口全覆盖/1.4.11 非文字对比度专项/框架 addNotify 主题补发等）"
git tag v1.12.0   # 若 v1.10.0 为 annotated（git cat-file -t v1.10.0 核对口径）则用 -a -m 同款
```

tag 类型核对：`git cat-file -t v1.10.0`（commit=轻量 / tag=annotated）——**v1.12.0 随其先例**。

- [ ] **Step 5: 合并/推送（集成阶段执行，非本任务内）**

本任务止于本地 tag。Wave5 终审通过、用户选择合并后：merge → push main → `git push origin v1.12.0`。
