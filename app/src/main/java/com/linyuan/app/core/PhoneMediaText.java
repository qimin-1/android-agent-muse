package com.linyuan.app.core;

/**
 * 手机媒体控制的回复、权限提示与播放状态文案（r562 收口）。
 *
 * <p>八个动作的成功回执、三种失败（系统拒绝/看不到会话/没有会话）、
 * 未知动作与播放状态五态都在这里；状态值按 Android PlaybackState 常量取值。
 */
public final class PhoneMediaText {

    private PhoneMediaText() {
    }

    public static String sessionLog(Object error) {
        return "取媒体会话失败: " + error;
    }

    public static String actionRequired() {
        return "要指定动作：play / pause / toggle / next / prev / stop。";
    }

    public static String permissionDenied(String message) {
        return "拿媒体会话时被系统拒绝：" + message
                + "（媒体控制需要「通知使用权」，设置 → 手机感知 → 通知使用权）";
    }

    public static String noSessionsVisible() {
        return "系统没让我看媒体会话（可能「通知使用权」被关了或系统刚重启）。"
                + "去「设置 → 手机感知 → 通知使用权」确认一下，再让我试。";
    }

    public static String noActiveSessions(boolean granted) {
        return "系统现在没有任何可控制的媒体会话（我这边能看到 0 个）——"
                + "也就是没有音乐/视频在播放，或者那个 App 没把会话开放给通知监听。"
                + (granted ? "" : "另外「通知使用权」还没给。");
    }

    public static String actionPlayed() {
        return "已播放";
    }

    public static String actionPaused() {
        return "已暂停";
    }

    public static String actionToggled() {
        return "已切换播放";
    }

    public static String actionNext() {
        return "已切到下一首";
    }

    public static String actionPrevious() {
        return "已回到上一首";
    }

    public static String actionStopped() {
        return "已停止";
    }

    public static String actionForward() {
        return "已快进";
    }

    public static String actionRewind() {
        return "已快退";
    }

    public static String unknownAction(String action) {
        return "不认识的动作：" + action + "（可用 play/pause/toggle/next/prev/stop/forward/rewind）";
    }

    public static String controlFailed(String message) {
        return "控制失败：" + message;
    }

    /** 状态值对应 PlaybackState：1 停止、2 暂停、3 播放、6 缓冲中，其他按空闲。 */
    public static String playStateText(int state) {
        switch (state) {
            case 3: return "正在播放";
            case 2: return "已暂停";
            case 1: return "已停止";
            case 6: return "缓冲中";
            default: return "空闲";
        }
    }

    /** 动作回执后附当前播放信息；没有可播会话时只留动作本身。 */
    public static String result(String what, String nowPlaying) {
        return what + " —— " + (nowPlaying == null ? "" : nowPlaying);
    }
}