package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;

import com.linyuan.app.data.AppDatabase;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNotificationManager;

import java.util.List;

/**
 * 询问提醒的投递（V3-035 外提）：不在看这个房 → 发通知；正在看 → 只响提示音，不发通知。
 *
 * <p>真实 NotificationManager（Robolectric）。通知 id 用 `roomId + 100`，标题取房间名，
 * 正文说明还有几条待答——错了用户只会看到「有人提问」却点不进正确的房。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GmRoomNotifyOpsRobolectricTest {

    private Activity activity;
    private AppDatabase db;
    private NotificationManager manager;
    private ShadowNotificationManager shadow;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.deleteDatabase("voice_companion.db");
        db = new AppDatabase(activity);
        manager = (NotificationManager) activity.getSystemService(Context.NOTIFICATION_SERVICE);
        shadow = Shadows.shadowOf(manager);
        manager.cancelAll();
        activity.getSharedPreferences("voice_companion", Context.MODE_PRIVATE)
                .edit().putBoolean(ChatNotifier.KEY_GROUP_ENABLED, true).commit();
    }

    @After
    public void tearDown() {
        db.close();
        activity.deleteDatabase("voice_companion.db");
    }

    @Test
    public void awayFromTheRoomPostsOneNotification() {
        long roomId = db.insertGmRoom("需求讨论房", 1000000, 0, 0);

        GmRoomNotifyOps.inquiry(activity.getApplicationContext(), db, roomId, 3, false);

        List<Notification> all = shadow.getAllNotifications();
        assertEquals(1, all.size());
        assertNotNull("通知 id 由通知器统一加 7000（本处传 roomId+100）",
                shadow.getNotification((int) (roomId + 100 + 7000)));
        String text = all.get(0).extras.getCharSequence(Notification.EXTRA_TITLE)
                + "|" + all.get(0).extras.getCharSequence(Notification.EXTRA_TEXT);
        assertTrue("标题带房间名: " + text, text.contains("需求讨论房"));
        assertTrue("正文说明待答条数: " + text, text.contains(String.valueOf(3)));
    }

    @Test
    public void missingRoomStillNotifiesWithTheFallbackTitle() {
        GmRoomNotifyOps.inquiry(activity.getApplicationContext(), db, 777777L, 1, false);

        List<Notification> all = shadow.getAllNotifications();
        assertEquals(1, all.size());
        String title = String.valueOf(
                all.get(0).extras.getCharSequence(Notification.EXTRA_TITLE));
        assertEquals(ChatNotifyText.groupDoneTitle(GmShellText.roomTitle(null)), title);
    }

    @Test
    public void watchingTheRoomSuppressesTheNotification() {
        long roomId = db.insertGmRoom("正在看的房", 1000000, 0, 0);

        GmRoomNotifyOps.inquiry(activity.getApplicationContext(), db, roomId, 2, true);

        assertEquals("正在看就不发通知", 0, shadow.getAllNotifications().size());
    }

    @Test
    public void notificationBodyNamesThePendingCount() {
        long roomId = db.insertGmRoom("提问房", 1000000, 0, 0);

        GmRoomNotifyOps.inquiry(activity.getApplicationContext(), db, roomId, 5, false);

        Notification n = shadow.getAllNotifications().get(0);
        assertNotNull(n.extras.getCharSequence(Notification.EXTRA_TEXT));
        assertEquals(GmShellText.inquiryBody(5),
                String.valueOf(n.extras.getCharSequence(Notification.EXTRA_TEXT)));
    }
}