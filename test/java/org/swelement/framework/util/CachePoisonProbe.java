package org.swelement.framework.util;

import java.util.Locale;
import java.util.ResourceBundle;

/**
 * 缓存键串味探针（不是测试类，由 {@code AstMessagesTest} 起独立 JVM 运行）：
 * 先用默认 {@code Control} 读一次库的基础包（JDK 8 上按 ISO-8859-1 解码），再让 {@link AstMessages}
 * 走一次基础包回落。修复前两步共用同一个缓存槽，取值是乱码；修复后 AstMessages 经私有垫片
 * 加载器取包，取值干净。结果以 {@code RESULT=CLEAN} / {@code RESULT=POISONED} 打到标准输出
 * （纯 ASCII，断言不依赖机器的默认字符集）。
 */
public final class CachePoisonProbe {

    private CachePoisonProbe() { }

    public static void main(String[] args) {
        ResourceBundle.getBundle(AstMessages.BUNDLE_BASE, Locale.ROOT);   // 默认 Control，先占槽
        AstMessages.setLocale(Locale.JAPANESE);                            // 无 ja 包：父链落基础包
        String value = AstMessages.get("common.title.info");
        if ("信息".equals(value)) {
            System.out.println("RESULT=CLEAN");
        } else {
            System.out.println("RESULT=POISONED value=" + value.hashCode());
        }
    }
}
