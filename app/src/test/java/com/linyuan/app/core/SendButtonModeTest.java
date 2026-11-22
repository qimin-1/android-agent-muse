package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r423：发送按钮三态描述与旋转角的行为用例。 */
public class SendButtonModeTest {

    @Test
    public void pauseDescriptionIsExact() {
        assertEquals("暂停生成", SendButtonMode.pauseDescription());
    }

    @Test
    public void sendDescriptionIsExact() {
        assertEquals("发送", SendButtonMode.sendDescription());
    }

    @Test
    public void moreDescriptionIsExact() {
        assertEquals("更多", SendButtonMode.moreDescription());
    }

    @Test
    public void moreRotatesWhenPlusPanelOpen() {
        assertEquals(45f, SendButtonMode.moreRotation(true), 0f);
    }

    @Test
    public void moreStaysUprightWhenPlusPanelClosed() {
        assertEquals(0f, SendButtonMode.moreRotation(false), 0f);
    }
}