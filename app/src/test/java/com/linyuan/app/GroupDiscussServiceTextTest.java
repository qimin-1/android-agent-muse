package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r600：锁定讨论保活服务的启动日志与通知文案。 */
public class GroupDiscussServiceTextTest {

    @Test
    public void failureLogsCarryCause() {
        assertEquals("启动讨论保活服务失败: boom", GroupDiscussServiceText.startFailed("boom"));
        assertEquals("讨论保活 startForeground 失败: boom",
                GroupDiscussServiceText.foregroundFailed("boom"));
    }

    @Test
    public void channelAndNotificationTitleMatch() {
        assertEquals("群聊讨论进行中", GroupDiscussServiceText.channelName());
        assertEquals("群聊讨论进行中", GroupDiscussServiceText.notificationTitle());
    }

    @Test
    public void descriptions() {
        assertEquals("群聊多角色讨论运行期间的保活通知，讨论结束自动消失",
                GroupDiscussServiceText.channelDescription());
        assertEquals("专家们在后台讨论，可放心锁屏；结束后自动停止",
                GroupDiscussServiceText.notificationText());
    }

    @Test
    public void logsAndNotificationDiffer() {
        assertTrue(!GroupDiscussServiceText.startFailed("x")
                .equals(GroupDiscussServiceText.foregroundFailed("x")));
        assertTrue(!GroupDiscussServiceText.channelDescription()
                .equals(GroupDiscussServiceText.notificationText()));
    }
}