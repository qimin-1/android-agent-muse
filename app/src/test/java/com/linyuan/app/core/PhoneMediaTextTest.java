package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r562：锁定媒体控制的动作回执、三种失败与播放状态文案。 */
public class PhoneMediaTextTest {

    @Test
    public void actionRequiredAndUnknown() {
        assertEquals("要指定动作：play / pause / toggle / next / prev / stop。",
                PhoneMediaText.actionRequired());
        assertEquals("不认识的动作：jump（可用 play/pause/toggle/next/prev/stop/forward/rewind）",
                PhoneMediaText.unknownAction("jump"));
    }

    @Test
    public void permissionFailures() {
        assertEquals("取媒体会话失败: boom", PhoneMediaText.sessionLog("boom"));
        assertEquals("拿媒体会话时被系统拒绝：denied（媒体控制需要「通知使用权」，设置 → 手机感知 → 通知使用权）",
                PhoneMediaText.permissionDenied("denied"));
        assertEquals("系统没让我看媒体会话（可能「通知使用权」被关了或系统刚重启）。"
                        + "去「设置 → 手机感知 → 通知使用权」确认一下，再让我试。",
                PhoneMediaText.noSessionsVisible());
    }

    @Test
    public void noActiveSessionsDependsOnGrant() {
        assertEquals("系统现在没有任何可控制的媒体会话（我这边能看到 0 个）——"
                        + "也就是没有音乐/视频在播放，或者那个 App 没把会话开放给通知监听。",
                PhoneMediaText.noActiveSessions(true));
        assertEquals("系统现在没有任何可控制的媒体会话（我这边能看到 0 个）——"
                        + "也就是没有音乐/视频在播放，或者那个 App 没把会话开放给通知监听。"
                        + "另外「通知使用权」还没给。",
                PhoneMediaText.noActiveSessions(false));
    }

    @Test
    public void eightActionReplies() {
        assertEquals("已播放", PhoneMediaText.actionPlayed());
        assertEquals("已暂停", PhoneMediaText.actionPaused());
        assertEquals("已切换播放", PhoneMediaText.actionToggled());
        assertEquals("已切到下一首", PhoneMediaText.actionNext());
        assertEquals("已回到上一首", PhoneMediaText.actionPrevious());
        assertEquals("已停止", PhoneMediaText.actionStopped());
        assertEquals("已快进", PhoneMediaText.actionForward());
        assertEquals("已快退", PhoneMediaText.actionRewind());
        assertEquals("控制失败：nope", PhoneMediaText.controlFailed("nope"));
    }

    @Test
    public void playbackStatesAndResultLine() {
        assertEquals("正在播放", PhoneMediaText.playStateText(3));
        assertEquals("已暂停", PhoneMediaText.playStateText(2));
        assertEquals("已停止", PhoneMediaText.playStateText(1));
        assertEquals("缓冲中", PhoneMediaText.playStateText(6));
        assertEquals("空闲", PhoneMediaText.playStateText(0));
        assertEquals("已播放 —— 网易云音乐（正在播放）",
                PhoneMediaText.result("已播放", "网易云音乐（正在播放）"));
        assertEquals("已播放 —— ", PhoneMediaText.result("已播放", null));
    }
}