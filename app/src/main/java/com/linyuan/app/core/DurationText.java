package com.linyuan.app.core;

import java.util.Locale;

/** 时长文案：播放进度、气泡时长、冷却提示三种风格，边界一律向下取整。 */
public final class DurationText {

    private DurationText() {
    }

    /** 播放进度：mm:ss（分钟不封顶），负数按 0 处理。 */
    public static String clock(int ms) {
        if (ms < 0) return "0:00";
        int totalSec = ms / 1000;
        return (totalSec / 60) + ":" + String.format(Locale.US, "%02d", totalSec % 60);
    }

    /** 气泡时长徽标：12s / 1分5秒 / 1小时5分。 */
    public static String chip(long ms) {
        long sec = ms / 1000;
        if (sec < 60) return sec + "s";
        long min = sec / 60;
        long rem = sec % 60;
        if (min < 60) return min + "分" + (rem > 0 ? rem + "秒" : "");
        long hour = min / 60;
        long remMin = min % 60;
        return hour + "小时" + (remMin > 0 ? remMin + "分" : "");
    }

    /** 冷却提示：0秒 / N秒 / N分 / N分S秒 / H小时 / H小时M分。 */
    public static String cooldown(int seconds) {
        if (seconds <= 0) return "0秒";
        if (seconds < 60) return seconds + "秒";
        if (seconds >= 3600) {
            int h = seconds / 3600;
            int m = (seconds % 3600) / 60;
            return m == 0 ? h + "小时" : h + "小时" + m + "分";
        }
        int m = seconds / 60;
        int s = seconds % 60;
        return s == 0 ? m + "分" : m + "分" + s + "秒";
    }
}
