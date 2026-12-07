package org.swelement.ui;

import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * AstForm 字段值变更适配器的检查（开发规范 §12.1）。
 * 监听器表改为强引用之后，适配器会一直挂在输入组件上，所以字段摘除时必须主动注销。
 */
public class AstFormFieldChangeTest {

    @Test
    public void changeOnFieldFiresListenerWithLabelAndValue() throws Exception {
        final AstForm form = new AstForm();
        final AstInput in = new AstInput("");
        final List<String> hits = new ArrayList<String>();
        SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            form.addField("姓名", in);
            form.addFieldChangeListener(new java.util.function.BiConsumer<String, String>() {
                public void accept(String label, String value) { hits.add(label + "=" + value); }
            });
            in.setText("张三");
        }});
        assertEquals(1, hits.size());
        assertEquals("姓名=张三", hits.get(0));
    }

    @Test
    public void removedFieldStopsFiringEvenIfCallerKeepsTheInput() throws Exception {
        final AstForm form = new AstForm();
        final AstInput in = new AstInput("");
        final List<String> hits = new ArrayList<String>();
        SwingUtilities.invokeAndWait(new Runnable() { public void run() {
            form.addField("姓名", in);
            form.addFieldChangeListener(new java.util.function.BiConsumer<String, String>() {
                public void accept(String label, String value) { hits.add(label + "=" + value); }
            });
            form.removeField("姓名");
            in.setText("李四");     // 调用方自己创建的输入组件，摘除字段后仍在手里
        }});
        assertTrue("字段摘除后调用方仍持有输入组件，改值不得再触发字段变更回调, got " + hits, hits.isEmpty());
    }
}
