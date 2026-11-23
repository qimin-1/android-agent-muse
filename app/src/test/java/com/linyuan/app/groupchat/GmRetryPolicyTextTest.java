package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r574：锁定限流/普通失败两种提示、重试次数与成员兜底。 */
public class GmRetryPolicyTextTest {

    @Test
    public void actorFallsBack() {
        assertEquals("该角色", GmRetryPolicyText.actor(null));
        assertEquals("该角色", GmRetryPolicyText.actor(""));
        assertEquals("甲", GmRetryPolicyText.actor("甲"));
    }

    @Test
    public void rateLimitedTips() {
        assertEquals("上游限流：约 2分 后可再请求，会自动重试（第 1/3 次）。"
                        + "想更快可先换服务商（「👥 成员」或批量面板「🔁 统一设置模型」）。",
                GmRetryPolicyText.rateLimitedRetrying("2分", 1, 3));
        assertEquals("上游限流：约 2分 后可再请求，自动重试已用完。"
                        + "已交给管理员判断下一步（他会给你发消息）。",
                GmRetryPolicyText.rateLimitedExhausted("2分"));
    }

    @Test
    public void plainTips() {
        assertEquals("请求没成功（非限流）。约 30秒后自动重试（第 1/2 次）。"
                        + "若一直失败，可到「👥 成员」给 乙 换模型/服务商。",
                GmRetryPolicyText.plainRetrying("30秒", 1, 2, "乙"));
        assertEquals("已自动重试 2 次仍未成功，已交给管理员判断下一步"
                        + "（他会给你发消息）。也可到「👥 成员」给 乙 换模型/服务商。",
                GmRetryPolicyText.plainExhausted(2, "乙"));
    }
}