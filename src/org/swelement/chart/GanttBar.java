package org.swelement.chart;

/**
 * 甘特条——一段工序/状态（P2-B spec §2）。不可变值对象（WaferMapData 范式：final、零 UI 依赖）。
 * <p>
 * 时间值允许任意 long（不校验"合理 epoch"）：业务可建相对时间轴（如毫秒计数）做单测。
 * 类别码为纯数据（默认 1/2/3 的语义色与标签在组件层注册表，见 ui.AstGantt——
 * chart/ 引入 java.awt.Color 会破坏零 UI 依赖裁定）。
 */
public final class GanttBar {

    private final long startMs;
    private final long endMs;
    private final String label;
    private final int category;

    /**
     * 构造甘特条。
     *
     * @param startMs  起始时刻（毫秒）
     * @param endMs    结束时刻（毫秒），必须 &gt; startMs
     * @param label    条上标签；可 null（组件层回退类别标签）
     * @param category 类别码（&ge; 0 业务码；组件层默认注册 1/2/3）
     * @throws IllegalArgumentException endMs &le; startMs（消息附 start/end 值）
     */
    public GanttBar(long startMs, long endMs, String label, int category) {
        if (endMs <= startMs) {
            throw new IllegalArgumentException(
                    "endMs must be > startMs: startMs=" + startMs + " endMs=" + endMs);
        }
        this.startMs = startMs;
        this.endMs = endMs;
        this.label = label;
        this.category = category;
    }

    /** 起始时刻（毫秒，可为负/相对时间轴）。 */
    public long getStartMs() { return startMs; }

    /** 结束时刻（毫秒，恒 &gt; startMs）。 */
    public long getEndMs() { return endMs; }

    /** 条上标签；可 null。 */
    public String getLabel() { return label; }

    /** 类别码（纯数据；语义色/标签由组件层注册表解析）。 */
    public int getCategory() { return category; }

    // ==================== 自检 ====================

    static void selfCheck() {
        GanttBar b = new GanttBar(1000L, 2000L, "备料", 1);
        assert b.getStartMs() == 1000L && b.getEndMs() == 2000L : "取值";
        assert "备料".equals(b.getLabel()) : "标签";
        assert b.getCategory() == 1 : "类别码";
        // label 可 null（不抛）
        GanttBar nl = new GanttBar(0L, 1L, null, 3);
        assert nl.getLabel() == null : "label 可 null";
        // 负 epoch / 相对时间轴合法（不校验"合理 epoch"）
        GanttBar neg = new GanttBar(-5000L, -1000L, "负域", 2);
        assert neg.getStartMs() == -5000L && neg.getEndMs() == -1000L : "负时间值合法";
        // endMs <= startMs → IAE（消息附 start/end 值）
        boolean threw = false;
        try { new GanttBar(2000L, 2000L, "零长", 1); }
        catch (IllegalArgumentException e) {
            threw = e.getMessage().contains("2000") && e.getMessage().contains("startMs") && e.getMessage().contains("endMs");
        }
        assert threw : "endMs == startMs 应抛 IAE 附值";
        threw = false;
        try { new GanttBar(3000L, 1000L, "倒序", 1); }
        catch (IllegalArgumentException e) {
            threw = e.getMessage().contains("3000") && e.getMessage().contains("1000");
        }
        assert threw : "endMs < startMs 应抛 IAE 附值";
        // 零 UI 依赖：公共 API 面（字段/方法签名类型）不得引用 UI 包
        for (java.lang.reflect.Field f : GanttBar.class.getDeclaredFields()) {
            assert !isUiType(f.getType()) : "零 UI 依赖（字段 " + f.getName() + "）";
        }
        for (java.lang.reflect.Method m : GanttBar.class.getDeclaredMethods()) {
            assert !isUiType(m.getReturnType()) : "零 UI 依赖（方法返回 " + m.getName() + "）";
            for (Class<?> p : m.getParameterTypes()) {
                assert !isUiType(p) : "零 UI 依赖（方法参数 " + m.getName() + "）";
            }
        }
        System.out.println("GanttBar self-check OK");
    }

    /** UI 包类型判定（AWT/Swing/组件层——数据类不得触及）。 */
    private static boolean isUiType(Class<?> t) {
        String n = t.getName();
        return n.startsWith("java.awt.") || n.startsWith("javax.swing.") || n.startsWith("org.swelement.ui.");
    }

    /** 自检入口：取值/null 标签/负时间域/区间校验/零 UI 依赖反射断言。 */
    public static void main(String[] args) { selfCheck(); }
}
