package com.linyuan.app.auto;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 自动回复的用户可见文案与 JSON 键精确值（r524 收口）。 */
public class AutoReplyTextTest {

    @Test
    public void runStatusCopyIsExact() {
        assertEquals("正在看微信消息…", AutoReplyText.watching());
        assertEquals("未完成", AutoReplyText.unfinished());
        assertEquals("出错：boom", AutoReplyText.errorOutcome("boom"));
        assertEquals("已完成：完成", AutoReplyText.completedPrefix("完成"));
        assertEquals("被拦：无障碍没开", AutoReplyText.blockedOutcome());
        assertEquals("无障碍服务被系统撤销了", AutoReplyText.blockedReason());
    }

    @Test
    public void replyCardCopyIsExact() {
        assertEquals("📱 【微信自动回复】\n", AutoReplyText.replyCardHeader());
        assertEquals("（无内容）", AutoReplyText.noContent());
        assertEquals("完成（无内容）", AutoReplyText.doneNoContent());
        assertEquals("完成", AutoReplyText.done());
        assertEquals("来源", AutoReplyText.sourceKey());
        assertEquals("内容", AutoReplyText.contentKey());
    }

    @Test
    public void notificationCopyIsExact() {
        assertEquals("微信自动回复", AutoReplyText.channelName());
        assertEquals("自动回复运行中的临时通知，跑完自动消失", AutoReplyText.channelDescription());
        assertEquals("微信自动回复", AutoReplyText.notificationTitle());
        assertEquals("微信", AutoReplyText.wechatAlias());
        assertEquals("企业", AutoReplyText.enterpriseAlias());
    }

    @Test
    public void blockedNotificationCopyIsExact() {
        assertEquals("自动回复相关的状态提醒（例如授权被系统撤销）",
                AutoReplyText.blockedChannelDescription());
        assertEquals("⚠️ 自动回复没能生效", AutoReplyText.blockedNotifyTitle());
        assertEquals("微信来消息了，但我没法动手：授权被撤销。点这里去打开。",
                AutoReplyText.blockedNotifyText("授权被撤销"));
    }
}