package org.swelement.core;

/** {@code AstLogTest.thresholdPropertyIsReadAtStartup} 的子进程探针：各打一条 debug 和一条 warn，原样留在标准错误上。 */
public final class LogLevelPropertyProbe {

    private LogLevelPropertyProbe() {
    }

    public static void main(String[] args) {
        AstLog.Logger log = AstLog.get(LogLevelPropertyProbe.class);
        log.debug("d");
        log.warn("w");
    }
}
