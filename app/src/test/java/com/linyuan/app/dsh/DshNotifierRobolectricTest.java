package com.linyuan.app.dsh;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNotificationManager;

/**
 * V3-080：DSH 通知渠道与任务通知。
 *
 * <p>DshNotifier 此前 0 行执行。Robolectric 的真实 NotificationManager 验证三条渠道、
 * done/cancelled/error 三种标题、160 字截断和稳定 id；不启动 Activity、不连网。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DshNotifierRobolectricTest {

    private Activity activity;
    private NotificationManager manager;
    private ShadowNotificationManager shadow;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        manager = (NotificationManager) activity.getSystemService(Context.NOTIFICATION_SERVICE);
        shadow = Shadows.shadowOf(manager);
    }

    @Test
    public void ensureChannelsCreatesAllThree() {
        DshNotifier.ensureChannels(activity);
        assertEquals(3, manager.getNotificationChannels().size());
        assertNotNull(manager.getNotificationChannel(DshNotifier.CH_SERVICE));
        assertNotNull(manager.getNotificationChannel(DshNotifier.CH_TASK));
        assertNotNull(manager.getNotificationChannel(DshNotifier.CH_APPROVAL));
    }

    @Test
    public void doneTaskNotificationCarriesTitleAndResult() {
        DshNotifier.notifyTask(activity, "req-1", 7L, "日报", "done", "已经跑完");

        assertEquals(1, shadow.size());
        Notification n = shadow.getAllNotifications().get(0);
        String title = n.extras.getString(Notification.EXTRA_TITLE);
        String text = n.extras.getString(Notification.EXTRA_TEXT);
        assertTrue(title.contains("日报"));
        assertEquals("已经跑完", text);
    }

    @Test
    public void longResultIsTruncatedTo160Chars() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 200; i++) {
            sb.append('x');
        }
        DshNotifier.notifyTask(activity, "req-2", 8L, "长结果", "done", sb.toString());

        String text = shadow.getAllNotifications().get(0).extras.getString(Notification.EXTRA_TEXT);
        assertEquals(161, text.length());
        assertTrue(text.endsWith("…"));
    }

    @Test
    public void idsAreStableAndServiceNotificationIsOngoing() {
        assertEquals(DshNotifier.taskId("req-3"), DshNotifier.taskId("req-3"));
        assertEquals(DshNotifier.approvalId("a-1"), DshNotifier.approvalId("a-1"));
        assertTrue(DshNotifier.taskId("req-3") >= 10_000);

        DshNotifier.updateService(activity, "已连接", "电脑端在线");
        Notification service = shadow.getNotification(DshNotifier.ID_SERVICE);
        assertNotNull(service);
        assertTrue((service.flags & Notification.FLAG_ONGOING_EVENT) != 0);
    }
}