package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r575：锁定群聊消息查询失败日志的三种写法。 */
public class GmMessageStoreTextTest {

    @Test
    public void operationLogs() {
        assertEquals("listGmMessagesBySpeaker 失败: db closed",
                GmMessageStoreText.failed("listGmMessagesBySpeaker", "db closed"));
        assertEquals("mapGmMemberPrivateTokens 失败: timeout",
                GmMessageStoreText.failed("mapGmMemberPrivateTokens", "timeout"));
    }

    @Test
    public void readEntryLogs() {
        assertEquals("读取群聊消息失败: cursor null",
                GmMessageStoreText.loadMessagesFailed("cursor null"));
        assertEquals("读取含思考的消息失败: bad column",
                GmMessageStoreText.loadWithThinkingFailed("bad column"));
    }
}