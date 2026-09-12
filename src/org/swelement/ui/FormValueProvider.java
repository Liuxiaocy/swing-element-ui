package org.swelement.ui;

/**
 * 表单取值契约接口。
 * 让自绘字段组件能被 {@code AstForm} 统一取值与回填。
 * <p>
 * 实现示例：
 * <pre>{@code
 * public class MyField extends JComponent implements FormValueProvider {
 *     private String inputValue;
 *     // @Override getFormValue(): 返回 inputValue
 *     // @Override setFormValue(v): 写入 inputValue 并 repaint()
 * }
 * }</pre>
 */
public interface FormValueProvider {
    /**
     * 返回组件当前值的字符串表示。
     * 在密码模式下应返回明文值。
     * @return 当前值的字符串形式
     */
    String getFormValue();

    /**
     * 用字符串写回组件值，用于表单 reset 操作。
     * @param value 要写入的值
     */
    void setFormValue(String value);
}
