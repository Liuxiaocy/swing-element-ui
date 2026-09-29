package org.swelement.framework.util;

/**
 * 可打印表格契约（P2 备案兑现：{@link PrintUtil} 分层依赖反转，2026-09-28）。
 * <p>
 * {@code PrintUtil.printTable}/{@code previewTable} 的表格参数面——参数类型由
 * {@code org.swelement.ui.AstTable} 反转为本 framework 侧接口，framework util 包对
 * ui 包的 import 清零（ui 实现本接口完成依赖倒置，方向 ui→framework 合法）。
 * {@link org.swelement.ui.AstTable} 即实现者，既有 {@code printTable(astTable, ...)}
 * 调用向上兼容、零改动编译通过；自定义表格组件实现本接口同样可打印/预览。
 * </p>
 * <p>
 * 契约（实现者义务——本接口的「真实依赖面」）：
 * <ul>
 *   <li><b>实现类必须同时是 {@link java.awt.Component}</b>（打印走组件渲染管线
 *       {@code Component.print}；Java 接口无法约束基类，PrintUtil 在入口运行期校验，
 *       非 Component 实现抛 {@code IllegalArgumentException} 附类名）；</li>
 *   <li><b>{@code getPreferredSize()} 须返回全表尺寸</b>——当前排序 + 过滤视图的全表
 *       （与导出口径一致），PrintUtil 据此适宽缩放 + 纵向分页切片；</li>
 *   <li>打印为<b>全表普通渲染</b>——冻结带按普通列绘制，不做打印特殊处理。</li>
 * </ul>
 * 接口零方法：上述义务全部由 Component API 承载（getSize/setSize/getPreferredSize/print），
 * 无需额外方法面（收敛自 PrintUtil 对表格的实际用法——未调用任何表格专有方法）。
 * </p>
 *
 * @see PrintUtil#printTable(PrintableTable, String, boolean)
 * @see PrintUtil#previewTable(PrintableTable, String)
 */
public interface PrintableTable {
}
