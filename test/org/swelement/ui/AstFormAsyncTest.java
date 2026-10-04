package org.swelement.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;
import org.junit.Test;

/**
 * AstForm.AsyncRule 数据层单测（M2-8 异步校验，2026-10-04）。
 * 纯逻辑口径：同步路径恒通过 + 构造契约。EDT 集成路径（validateFormAsync 调度、
 * 错误置位、回调线程）由 AstForm selfCheck 覆盖（须真实 EDT 环境）。
 */
public class AstFormAsyncTest {

    @Test public void syncPathAlwaysPasses() {
        AstForm.AsyncRule r = new AstForm.AsyncRule(new AstForm.AsyncRule.Checker() {
            public String check(String value, String fieldLabel) { return "taken"; }
        });
        assertNull(r.validate("admin", "用户名"));
        assertNull(r.validate(null, "用户名"));
        assertNull(r.validate("", "用户名"));
    }

    @Test public void nullCheckerRejected() {
        try {
            new AstForm.AsyncRule(null);
            fail("null checker 应抛 IAE");
        } catch (IllegalArgumentException expected) { }
    }

    @Test public void checkerContractPassthrough() {
        final boolean[] ran = {false};
        AstForm.AsyncRule r = new AstForm.AsyncRule(new AstForm.AsyncRule.Checker() {
            public String check(String value, String fieldLabel) {
                ran[0] = true;
                return "admin".equals(value) ? "occupied" : null;
            }
        });
        assertEquals("occupied", r.checker().check("admin", "用户名"));
        assertNull(r.checker().check("bob", "用户名"));
        assertEquals(true, ran[0]);
    }
}
