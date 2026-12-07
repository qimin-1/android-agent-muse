package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;

import com.linyuan.app.auto.AutoReplyText;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNotificationManager;

/**
 * 自动回复被挡住时的提醒（AutoReplyNotice，0% → 实测）。
 *
 * <p>行为契约：记下原因后「待展示」为真；同一个 10 分钟窗口内重复被挡只发一条通知（否则每来一条
 * 微信就响一次）；清空后连通知节流一起复位，下一次被挡还能再提醒。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AutoReplyNoticeRobolectricTest {

    @Before
    public void setUp() {
        prefs().edit().clear().commit();
    }

    @Test
    public void markBlockedRecordsTheReasonAndPostsOnce() {
        AutoReplyNotice.markBlocked(ctx(), "没开无障碍服务");

        assertTrue(AutoReplyNotice.hasPendingBlocked(ctx()));
        assertEquals("没开无障碍服务", AutoReplyNotice.pendingReason(ctx()));

        ShadowNotificationManager snm = Shadows.shadowOf(nm());
        assertEquals(1, snm.size());
        Notification n = snm.getAllNotifications().get(0);
        assertEquals(AutoReplyText.blockedNotifyTitle(),
                n.extras.getString(Notification.EXTRA_TITLE));
        assertTrue("通知正文要带原因",
                n.extras.getString(Notification.EXTRA_TEXT).contains("没开无障碍服务"));
    }

    @Test
    public void repeatedBlocksInsideTheWindowDoNotSpam() {
        AutoReplyNotice.markBlocked(ctx(), "第一次");
        AutoReplyNotice.markBlocked(ctx(), "第二次");

        ShadowNotificationManager snm = Shadows.shadowOf(nm());
        assertEquals(1, snm.size());
        assertTrue("10 分钟内不许重发，通知正文还是第一次的原因",
                snm.getAllNotifications().get(0).extras
                        .getString(Notification.EXTRA_TEXT).contains("第一次"));
        assertEquals("原因仍更新为最新一次", "第二次", AutoReplyNotice.pendingReason(ctx()));
    }

    @Test
    public void clearingResetsTheThrottleToo() {
        AutoReplyNotice.markBlocked(ctx(), "第一次");
        AutoReplyNotice.clearBlocked(ctx());

        assertFalse(AutoReplyNotice.hasPendingBlocked(ctx()));
        assertNull(AutoReplyNotice.pendingReason(ctx()));

        AutoReplyNotice.markBlocked(ctx(), "第二次");
        assertTrue("清空后节流一起复位，要能再提醒",
                Shadows.shadowOf(nm()).getAllNotifications().get(0).extras
                        .getString(Notification.EXTRA_TEXT).contains("第二次"));
    }

    @Test
    public void nullContextIsTolerated() {
        AutoReplyNotice.markBlocked(null, "不会有人看到");
        assertFalse(AutoReplyNotice.hasPendingBlocked(ctx()));
    }

    private static Context ctx() {
        return RuntimeEnvironment.getApplication();
    }

    private static android.content.SharedPreferences prefs() {
        return ctx().getSharedPreferences("auto_reply", Context.MODE_PRIVATE);
    }

    private static NotificationManager nm() {
        return (NotificationManager) ctx().getSystemService(Context.NOTIFICATION_SERVICE);
    }
}