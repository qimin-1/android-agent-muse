package com.linyuan.app.core;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** 消息时间：今天只给时分，昨天加前缀，今年给月日，更早给完整年月日。 */
public final class RelativeTime {

    private RelativeTime() {
    }

    public static String format(long millis, long nowMillis) {
        try {
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(millis);
            Calendar now = Calendar.getInstance();
            now.setTimeInMillis(nowMillis);

            SimpleDateFormat hm = new SimpleDateFormat("HH:mm", Locale.CHINA);
            if (sameDay(c, now)) return hm.format(new Date(millis));

            Calendar yesterday = (Calendar) now.clone();
            yesterday.add(Calendar.DAY_OF_YEAR, -1);
            if (sameDay(c, yesterday)) return "昨天 " + hm.format(new Date(millis));

            if (c.get(Calendar.YEAR) == now.get(Calendar.YEAR)) {
                return new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(new Date(millis));
            }
            return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(new Date(millis));
        } catch (Exception e) {
            return new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(new Date(millis));
        }
    }

    /** 只要时分（HH:mm），用在面板里那些不需要「昨天/今年」判断的短时间戳。 */
    public static String clock(long millis) {
        return new SimpleDateFormat("HH:mm", Locale.CHINA).format(new Date(millis));
    }

    private static boolean sameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }
}
