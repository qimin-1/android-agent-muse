package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 群聊通知文案的行为测试。 */
public class GmNotifyTextTest {

    @Test
    public void failureBodyJoinsReasonAndCardTip() {
        assertEquals("HTTP 500\n点开群聊完成重试", GmNotifyText.failureBody("HTTP 500", "点开群聊完成重试"));
        assertEquals("\n", GmNotifyText.failureBody("", ""));
        assertEquals("限流\n", GmNotifyText.failureBody("限流", ""));
    }

    @Test
    public void feedbackRoleUsesSingularForOne() {
        assertEquals("小明 反馈", GmNotifyText.feedbackRole("小明", 1));
        assertEquals("小明 反馈", GmNotifyText.feedbackRole("小明", 0));
        assertEquals("小明 反馈", GmNotifyText.feedbackRole("小明", -1));
    }

    @Test
    public void feedbackRoleCountsMultiple() {
        assertEquals("小明 等 2 条反馈", GmNotifyText.feedbackRole("小明", 2));
        assertEquals("小明 等 12 条反馈", GmNotifyText.feedbackRole("小明", 12));
    }

    @Test
    public void doneTitleIsExact() {
        assertEquals("讨论已结束，回来看结论", GmNotifyText.doneTitle());
    }

    @Test
    public void feedbackBodyAppendsInboxHint() {
        assertEquals("第一条反馈\n（在群聊列表点「💬 反馈」查看）",
                GmNotifyText.feedbackBody("第一条反馈"));
        assertEquals("\n（在群聊列表点「💬 反馈」查看）", GmNotifyText.feedbackBody(""));
    }
}