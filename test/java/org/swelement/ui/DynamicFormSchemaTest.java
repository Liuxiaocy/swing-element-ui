package org.swelement.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

/** DynamicFormSchema 数据层单测（无 EDT）。 */
public class DynamicFormSchemaTest {

    /** 合法 schema 校验零错误 + 转译字段数。 */
    @Test
    public void validSchemaPasses() {
        List<String> errs = DynamicFormSchema.validate(
                "{\"fields\":[{\"label\":\"x\",\"type\":\"TEXT\"},{\"label\":\"y\",\"type\":\"select\",\"options\":[\"a\"]}]}");
        assertTrue(errs.toString(), errs.isEmpty());
        assertEquals(2, DynamicFormSchema.fromJson(
                "{\"fields\":[{\"label\":\"x\",\"type\":\"TEXT\"},{\"label\":\"y\",\"type\":\"select\",\"options\":[\"a\"]}]}").size());
    }

    /** RADIO 别名归一 SELECT。 */
    @Test
    public void radioAliasNormalized() {
        List<AstDynamicForm.FieldSpec> specs = DynamicFormSchema.fromJson(
                "{\"fields\":[{\"label\":\"r\",\"type\":\"radio\",\"options\":[\"1\",\"2\"]}]}");
        assertEquals(AstDynamicForm.InputType.SELECT, specs.get(0).getInputType());
    }

    /** 逐类错误消息非空。 */
    @Test
    public void errorMessagesPrecise() {
        assertTrue(!DynamicFormSchema.validate("{bad").isEmpty());
        assertTrue(!DynamicFormSchema.validate("{\"fields\":[{\"label\":\"x\",\"type\":\"BOGUS\"}]}").isEmpty());
        assertTrue(!DynamicFormSchema.validate("{\"fields\":[{\"label\":\"x\",\"type\":\"TEXT\",\"unknown\":1}]}").isEmpty());
    }
}
