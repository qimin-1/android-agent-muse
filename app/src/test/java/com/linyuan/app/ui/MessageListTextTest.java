package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r603：锁定空对话提示与展开更早按钮。 */
public class MessageListTextTest {

    @Test
    public void newChatHint() {
        assertEquals("新对话已开启", MessageListText.newChat());
    }

    @Test
    public void expandEarlierCarriesCount() {
        assertEquals("↑ 展开更早的消息（还有 12 条）", MessageListText.expandEarlier(12));
    }
}