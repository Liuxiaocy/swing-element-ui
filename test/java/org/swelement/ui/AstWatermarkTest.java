package org.swelement.ui;

import javax.swing.JPanel;
import org.junit.Assert;
import org.junit.Test;

/**
 * AstWatermark.setText(String) 二进制兼容回归（2026-12-07）。
 * <p>
 * 缺陷：1.11.0 发布的签名是 {@code setText(String)}；W15-T3（2026-11-17）加多行水印时
 * 把它换成了 {@code setText(String...)}，旧签名没有保留。源码调用 {@code setText("abc")}
 * 照样编译（可变参吃单参），但按 1.11.0 编译的使用方在运行期找
 * {@code setText(Ljava/lang/String;)V} 会抛 NoSuchMethodError——规范 §9.3：公共方法的
 * 删除和签名更改只在主版本号里做。
 * 修复：恢复 {@code setText(String)} 单参重载，委托给可变参版（校验口径一致）。
 * 不开窗口、不依赖字体度量与像素。
 */
public class AstWatermarkTest {

    /** 按旧签名的字节码寻址方式（形参类型精确查找）：单参重载必须存在。 */
    @Test
    public void singleStringOverloadExists() throws Exception {
        java.lang.reflect.Method m = AstWatermark.class.getMethod("setText", String.class);
        Assert.assertEquals(void.class, m.getReturnType());
    }

    /** 单参调用：换文字并重绘请求，被包装内容不变。 */
    @Test
    public void singleStringOverloadReplacesText() {
        JPanel card = new JPanel();
        AstWatermark wm = new AstWatermark(card, "内审资料 · 张三");
        wm.setText("工号 10086");
        Assert.assertEquals("工号 10086", wm.getText());
        Assert.assertSame(card, wm.getContent());
    }

    /** 可变参多行口不受影响：多参以 '\n' 连接。 */
    @Test
    public void varargsStillJoinsLinesWithNewline() {
        AstWatermark wm = new AstWatermark(new JPanel(), "x");
        wm.setText("内部资料 · 张三", "2026-11-17 复核");
        Assert.assertEquals("内部资料 · 张三\n2026-11-17 复核", wm.getText());
    }

    /** 单参重载的校验与可变参同口径：null / 空白抛 IAE，且失败不改文字。 */
    @Test
    public void singleStringOverloadRejectsNullAndBlank() {
        AstWatermark wm = new AstWatermark(new JPanel(), "原文字");
        String nothing = null;
        try {
            wm.setText(nothing);
            Assert.fail("null 应 IAE");
        } catch (IllegalArgumentException expected) {
            // 期望
        }
        try {
            wm.setText("  ");
            Assert.fail("空白应 IAE");
        } catch (IllegalArgumentException expected) {
            // 期望
        }
        Assert.assertEquals("原文字", wm.getText());
    }
}
