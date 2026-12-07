package org.swelement.core;

import org.junit.Test;

/** AnimatedPopup 可见性入口的 JUnit 检查（开发规范 §12.1）。 */
public class AnimatedPopupTest {

    @Test(expected = UnsupportedOperationException.class)
    public void setVisibleTrueIsRejected() {
        new AnimatedPopup().setVisible(true);   // 弹层显示需要锚点，只能走 show(...)
    }

    @Test
    public void hidingANeverShownPopupIsHarmless() {
        new AnimatedPopup().setVisible(false);
    }
}
