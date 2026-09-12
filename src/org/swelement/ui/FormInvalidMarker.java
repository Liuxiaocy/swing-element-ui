package org.swelement.ui;

/**
 * 表单错误态标记接口。
 * 让自绘字段组件能呈现校验错误视觉（红色边框）。
 * <p>
 * 实现示例：
 * <pre>{@code
 * public class MyField extends JComponent implements FormInvalidMarker {
 *     private boolean invalid;
 *     // @Override setInvalid(invalid): 更新错误态并调用 repaint() 显示/隐藏红框
 * }
 * }</pre>
 */
public interface FormInvalidMarker {
    /**
     * 设置组件的校验错误状态。
     * 实现类应在此方法中更新视觉表现（如显示红色边框）。
     * @param invalid true 表示处于错误态，false 表示正常态
     */
    void setInvalid(boolean invalid);
}
