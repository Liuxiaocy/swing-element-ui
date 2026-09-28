# 令牌覆盖补全批实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 补齐审核 §三.2 令牌覆盖缺口中可安全落地的部分：字体族回退栈（跨平台健壮性）、link 色 token；阴影三级/行高/色板阶梯三项做现状盘点与规范记录（代码迁移留待视觉轮——会改渲染像素）。

**Architecture:** 字体解析器在 ElementTheme 提供静态 `familyFont(...)`：偏好序列 Microsoft YaHei → PingFang SC → Noto Sans CJK SC → Source Han Sans SC → SimHei → Dialog，按可用性解析并缓存；Windows 上解析结果即 YaHei，**渲染逐位不变**。两主题的三个 Font 常量与自检断言改走解析器。

**Tech Stack:** Java 8、-ea selfCheck 体系（145 项门禁）。

**Spec:** 系统审核报告 §三.2（令牌覆盖面 vs AntD）。

## Global Constraints

- 145 项门禁全绿底线；分支 `feat/token-coverage`；Windows 开发机上字体渲染逐位不变（YaHei 可用时必选 YaHei）。
- 不改任何渲染像素（本批字体解析在 YaHei 存在的机器上结果不变；阴影/行高不动代码）。

---

### Task 1: 字体族回退栈

**Files:** Modify `ElementTheme.java`（新增解析器）、`ElementLightTheme.java` / `ElementDarkTheme.java`（FONT_* 改走解析器 + 自检断言改口径）

- [ ] ElementTheme 实现：

```java
    /** 中文字体族偏好序列（跨平台回退栈）：Windows 微软雅黑 → macOS 苹方 →
     *  Linux Noto/思源 → 老系统黑体 → 逻辑字体 Dialog（保底可用）。 */
    private static final String[] FONT_FAMILY_STACK = {
            "Microsoft YaHei", "PingFang SC", "Noto Sans CJK SC", "Source Han Sans SC", "SimHei"
    };
    private static String resolvedFamily;

    /** 解析首个可用的中文字体族（缓存；headless 或均不可用返回 "Dialog"）。 */
    public static String resolveCjkFamily() {
        if (resolvedFamily != null) return resolvedFamily;
        try {
            java.util.Set<String> available = new java.util.HashSet<String>(java.util.Arrays.asList(
                    java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
                            .getAvailableFontFamilyNames()));
            for (String f : FONT_FAMILY_STACK) {
                if (available.contains(f)) { resolvedFamily = f; return f; }
            }
        } catch (Throwable ignore) { /* headless 等极端环境 */ }
        resolvedFamily = "Dialog";
        return resolvedFamily;
    }

    /** 按解析出的族名创建字体。 */
    public static Font familyFont(int style, int size) {
        return new Font(resolveCjkFamily(), style, size);
    }
```

- [ ] 两主题 FONT_SMALL/BASE/LARGE 改 `ElementTheme.familyFont(Font.PLAIN, 14/16/18)`；自检断言 `"Microsoft YaHei".equals(...)` 改为「当 YaHei 可用时字体名必须是 YaHei；否则必须等于 resolveCjkFamily()」的口径（跨平台不再锁死）。RED：先改断言（当前锁死字面值，本机 YaHei 可用时仍通过——本项 RED 体现在解析器不存在=编译错）→ GREEN：ElementTheme 自检加解析器断言（YaHei 可用时 resolveCjkFamily()=="Microsoft YaHei"）。
- [ ] 提交 `fix(theme): 字体族回退栈——非 Windows 机器不再静默回退 Dialog 逻辑字体（YaHei 可用时逐位不变）`

### Task 2: link 色 token

**Files:** Modify `Theme.java`（getLink/getLinkHover default）、`AstStyledLabel.java`（javadoc 示例改用 token）

- [ ] Theme 新增：

```java
    /**
     * 链接色（AntD colorLink 对应物）：默认 primary（Element 惯例链接与主色同源）；
     * 主题可覆写独立链接色。文字场景使用，对比度须达 AA（primary dark 6.63:1 已达标）。
     *
     * @return 链接色
     */
    default Color getLink() { return getPrimary(); }

    /**
     * 链接 hover 色：默认 primaryTextDeep（light=#1d6fb5 深化，白底 5.0:1）。
     *
     * @return 链接 hover 色
     */
    default Color getLinkHover() { return getPrimaryTextDeep(); }
```

- [ ] AstStyledLabel javadoc 示例 `.fg(ThemeManager.getCurrent().getPrimary())` → `.fg(ThemeManager.getCurrent().getLink())`（文档级迁移示范）；grep 全库确认无其他链接色硬编码点。DocSnippetCheck 验证。
- [ ] 提交 `feat(theme): link/linkHover token——链接色不再直取 primary（主题可独立覆写）`

### Task 3: 阴影/行高/色板现状盘点入规范

**Files:** Modify `docs/superpowers/specs/component-design-guidelines.md`（新增「阴影现状与目标档位」「行高与色板：留待消费者设计」节）

- [ ] 盘点（执行时 grep 各文件阴影 alpha/radius 数值列成表）：PopupShadow（统一烘焙入口，radius 8）、AstCard/AstDialog/AstPopover 等各自绘制值；记录目标三级档位建议（sm/md/lg 的 alpha+blur）与迁移原则（视觉轮统一，改像素须评审）。行高/色板阶梯注明「无消费者前不设 token」（YAGNI）。
- [ ] 提交 `docs(specs): 阴影现状盘点与目标档位、行高/色板留待消费者设计`

### Task 4: 全量门禁 + CHANGELOG

- [ ] build + run-checks 全绿；CHANGELOG 记录；收尾报告 + 分支菜单。
