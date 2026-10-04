package org.swelement.chart;

/**
 * 晶圆图数据（P2-A spec §2，HeatmapData 同范式）：rows × cols die 码矩阵。
 * <p>
 * {@code codes[r][c]} = die 类别码；<b>-1 = 无 die（NONE，不绘制）</b>，&ge;0 为业务类别码
 * （组件层默认注册 1=PASS、2=FAIL、3=EDGE，见 ui.AstWaferMap）。数据层是纯码矩阵——
 * 不持 label/color（引入 java.awt.Color 会破坏 chart/ 零 UI 依赖，类别注册表裁定放组件层）。
 * <p>
 * 契约（HeatmapData 范式）：final、构造时深拷贝入参、{@link #codesCopy()} 返回独立副本、
 * 全部校验在构造期完成（IAE 消息附越界值，IOOBE 消息附 r/c）。
 */
public final class WaferMapData {

    /** 无 die 哨兵码（该格不绘制、不命中 hover）。 */
    public static final int NONE = -1;

    private final int rows;
    private final int cols;
    private final int[][] codes;

    /**
     * 构造 die 码矩阵。
     *
     * @param rows  行数，&ge; 1
     * @param cols  列数，&ge; 1
     * @param codes 码矩阵（矩形、尺寸匹配、每个码 &ge; {@link #NONE}）；构造时深拷贝
     * @throws IllegalArgumentException rows/cols &lt; 1、codes 为 null、行列数不符（消息附行号）、码 &lt; -1（消息附 r/c/值）
     */
    public WaferMapData(int rows, int cols, int[][] codes) {
        if (rows < 1) throw new IllegalArgumentException("rows must be >= 1: " + rows);
        if (cols < 1) throw new IllegalArgumentException("cols must be >= 1: " + cols);
        if (codes == null || codes.length != rows) {
            throw new IllegalArgumentException("codes must be " + rows + " x " + cols
                    + " matrix, got " + (codes == null ? "null" : codes.length + " rows"));
        }
        this.rows = rows;
        this.cols = cols;
        this.codes = new int[rows][];
        for (int r = 0; r < rows; r++) {
            int[] row = codes[r];
            if (row == null || row.length != cols) {
                throw new IllegalArgumentException("codes must be " + rows + " x " + cols
                        + " matrix: row " + r + " has "
                        + (row == null ? "null" : String.valueOf(row.length)) + " cols");
            }
            for (int c = 0; c < cols; c++) {
                if (row[c] < NONE) {
                    throw new IllegalArgumentException("die code must be >= " + NONE
                            + " (NONE): r=" + r + " c=" + c + " value=" + row[c]);
                }
            }
            this.codes[r] = row.clone();
        }
    }

    /** die 矩阵行数（晶圆径向格数）。 */
    public int getRows() { return rows; }

    /** die 矩阵列数。 */
    public int getCols() { return cols; }

    /**
     * 取 die 码。-1 = 无 die。
     *
     * @throws IndexOutOfBoundsException r/c 越界（消息附 r/c）
     */
    public int getCode(int r, int c) {
        if (r < 0 || r >= rows || c < 0 || c >= cols) {
            throw new IndexOutOfBoundsException("die index out of bounds: r=" + r + " c=" + c
                    + " (rows=" + rows + " cols=" + cols + ")");
        }
        return codes[r][c];
    }

    /** 深拷贝码矩阵（独立副本，外部改动互不影响）。 */
    public int[][] codesCopy() {
        int[][] out = new int[rows][];
        for (int r = 0; r < rows; r++) out[r] = codes[r].clone();
        return out;
    }

    // ==================== 自检 ====================

    static void selfCheck() {
        int[][] src = {
                {1, 1, 2},
                {1, NONE, 3}
        };
        WaferMapData d = new WaferMapData(2, 3, src);
        assert d.getRows() == 2 && d.getCols() == 3 : "尺寸";
        assert d.getCode(0, 0) == 1 : "取值";
        assert d.getCode(1, 1) == NONE : "NONE = -1";
        // 越界 → IndexOutOfBoundsException（附 r/c）
        boolean threw = false;
        try { d.getCode(2, 0); } catch (IndexOutOfBoundsException e) { threw = e.getMessage().contains("r=2"); }
        assert threw : "行越界应抛 IOOBE 附 r";
        threw = false;
        try { d.getCode(0, 3); } catch (IndexOutOfBoundsException e) { threw = e.getMessage().contains("c=3"); }
        assert threw : "列越界应抛 IOOBE 附 c";
        threw = false;
        try { d.getCode(-1, 0); } catch (IndexOutOfBoundsException e) { threw = true; }
        assert threw : "负索引应抛 IOOBE";
        // 防御性拷贝：构造深拷贝入参；codesCopy 独立副本（双向互不影响）
        src[1][1] = 50;
        assert d.getCode(1, 1) == NONE : "构造应拷贝入参";
        int[][] copy = d.codesCopy();
        copy[0][0] = 99;
        assert d.getCode(0, 0) == 1 : "codesCopy 应独立副本";
        d.codesCopy()[1][2] = 77;
        assert d.getCode(1, 2) == 3 : "codesCopy 改动不影响原数据";
        // rows/cols < 1 → IAE 附值
        threw = false;
        try { new WaferMapData(0, 3, new int[1][3]); } catch (IllegalArgumentException e) { threw = e.getMessage().contains("0"); }
        assert threw : "rows=0 应抛 IAE 附值";
        threw = false;
        try { new WaferMapData(2, -1, new int[2][1]); } catch (IllegalArgumentException e) { threw = e.getMessage().contains("-1"); }
        assert threw : "cols<1 应抛 IAE 附值";
        // null / 行数不符 → IAE
        threw = false;
        try { new WaferMapData(2, 2, null); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "null codes 应抛 IAE";
        threw = false;
        try { new WaferMapData(2, 2, new int[3][2]); } catch (IllegalArgumentException e) { threw = true; }
        assert threw : "行数不符应抛 IAE";
        // 列数不符 / null 行 → IAE 附行号
        threw = false;
        try { new WaferMapData(2, 2, new int[][]{{1, 2}, {3}}); }
        catch (IllegalArgumentException e) { threw = e.getMessage().contains("row 1"); }
        assert threw : "锯齿行应抛 IAE 附行号";
        threw = false;
        try { new WaferMapData(2, 2, new int[][]{{1, 2}, null}); }
        catch (IllegalArgumentException e) { threw = e.getMessage().contains("row 1"); }
        assert threw : "null 行应抛 IAE 附行号";
        // 码 < -1 → IAE（消息附 r/c/值）
        threw = false;
        try { new WaferMapData(2, 2, new int[][]{{1, 2}, {3, -2}}); }
        catch (IllegalArgumentException e) { threw = e.getMessage().contains("r=1") && e.getMessage().contains("c=1") && e.getMessage().contains("-2"); }
        assert threw : "码 < -1 应抛 IAE 附 r/c/值";
        // 零 UI 依赖：公共 API 面（字段/方法签名类型）不得引用 UI 包
        for (java.lang.reflect.Field f : WaferMapData.class.getDeclaredFields()) {
            assert !isUiType(f.getType()) : "零 UI 依赖（字段 " + f.getName() + "）";
        }
        for (java.lang.reflect.Method m : WaferMapData.class.getDeclaredMethods()) {
            assert !isUiType(m.getReturnType()) : "零 UI 依赖（方法返回 " + m.getName() + "）";
            for (Class<?> p : m.getParameterTypes()) {
                assert !isUiType(p) : "零 UI 依赖（方法参数 " + m.getName() + "）";
            }
        }
        System.out.println("WaferMapData self-check OK");
    }

    /** UI 包类型判定（AWT/Swing/组件层——数据类不得触及）。 */
    private static boolean isUiType(Class<?> t) {
        String n = t.getName();
        return n.startsWith("java.awt.") || n.startsWith("javax.swing.") || n.startsWith("org.swelement.ui.");
    }

    /** 自检入口：取值/越界/深拷贝契约/构造校验/零 UI 依赖反射断言。 */
    public static void main(String[] args) { selfCheck(); }
}
