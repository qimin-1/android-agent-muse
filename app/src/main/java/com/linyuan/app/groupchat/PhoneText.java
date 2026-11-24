package com.linyuan.app.groupchat;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 手机感知的文本格式化与分桶分组（r628 从 PhoneAwareness 外提，全部为静态纯函数）。 */
final class PhoneText {

    private PhoneText() { }

    static String windowText(double h) {
        if (h >= 48) {
            return ((int) Math.round(h / 24)) + " days";
        }
        if (h >= 1) {
            return ((int) Math.round(h)) + " hours";
        }
        return Math.max(1, (int) Math.round(h * 60)) + " minutes";
    }

    static String durationText(long ms) {
        if (ms <= 0) {
            return "0 min";
        }
        long mins = ms / 60000L;
        if (mins < 1) {
            return "<1 min";
        }
        if (mins < 60) {
            return mins + " min";
        }
        return (mins / 60) + "h " + (mins % 60) + "m";
    }

    static String kindText(String kind) {
        if ("switch".equals(kind)) {
            return "switched to";
        }
        if ("click".equals(kind)) {
            return "tapped";
        }
        if ("scroll".equals(kind)) {
            return "scrolled";
        }
        if ("inapp".equals(kind)) {
            return "";
        }
        return String.valueOf(kind);
    }

    static String callWho(AppDatabase.PhoneCall cl) {
        if (cl.name != null && !cl.name.isEmpty()) {
            return " " + cl.name;
        }
        String n = cl.number == null ? "" : cl.number.trim();
        if (n.isEmpty()) {
            return " unknown number";
        }
        if (n.length() <= 4) {
            return " " + n;
        }
        return " number ending " + n.substring(n.length() - 4);
    }

    static String hhmm(long ts) {
        return com.linyuan.app.core.RelativeTime.clock(ts);
    }

    static String fullDay(long ts) {
        return new java.text.SimpleDateFormat("MM-dd", Locale.CHINA).format(new java.util.Date(ts));
    }

    static String capTokens(String s, int maxTokens) {
        try {
            if (AiClient.estimateTokensText(s) <= maxTokens) {
                return s;
            }
            int maxChars = maxTokens * 2;
            if (s.length() <= maxChars) {
                return s;
            }
            return s.substring(0, maxChars) + "…(awareness block too long, truncated)\n";
        } catch (Throwable t) {
            return s;
        }
    }

    static String shorten(String s, int max) {
        if (s == null) {
            return "";
        }
        String t = s.trim().replace("\n", " ");
        return t.length() <= max ? t : t.substring(0, max) + "…";
    }

    static String bucketLine(List<AppDatabase.PhoneBucketCell> cells, int maxAppsPerBucket) {
        LinkedHashMap<Long, List<AppDatabase.PhoneBucketCell>> byBucket = new LinkedHashMap<>();
        for (AppDatabase.PhoneBucketCell cell : cells) {
            List<AppDatabase.PhoneBucketCell> l = byBucket.get(cell.bucketTs);
            if (l == null) {
                l = new ArrayList<>();
                byBucket.put(cell.bucketTs, l);
            }
            l.add(cell);
        }
        StringBuilder sb = new StringBuilder();
        int rows = 0;
        for (Map.Entry<Long, List<AppDatabase.PhoneBucketCell>> e : byBucket.entrySet()) {
            if (rows >= 12) {
                break;
            }
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append(hhmm(e.getKey())).append(" ");
            List<AppDatabase.PhoneBucketCell> l = new ArrayList<>(e.getValue());
            Collections.sort(l, new Comparator<AppDatabase.PhoneBucketCell>() {
                @Override public int compare(AppDatabase.PhoneBucketCell a, AppDatabase.PhoneBucketCell b) {
                    return Long.compare(b.fgMs, a.fgMs);
                }
            });
            for (int i = 0; i < l.size() && i < maxAppsPerBucket; i++) {
                if (i > 0) {
                    sb.append(", ");
                }
                sb.append(cellText(l.get(i)));
            }
            rows++;
        }
        return sb.toString();
    }

    static String groupLine(List<AppDatabase.PhoneBucketCell> cells, String mode) {
        boolean byHour = "hour".equals(mode);
        java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat(byHour ? "HH" : "MM-dd", Locale.CHINA);
        LinkedHashMap<String, LinkedHashMap<String, long[]>> groups = new LinkedHashMap<>();
        for (AppDatabase.PhoneBucketCell cell : cells) {
            String key = fmt.format(new java.util.Date(cell.bucketTs));
            LinkedHashMap<String, long[]> g = groups.get(key);
            if (g == null) {
                g = new LinkedHashMap<>();
                groups.put(key, g);
            }
            long[] v = g.get(cell.app);
            if (v == null) {
                v = new long[4];
                g.put(cell.app, v);
            }
            addCellTo(v, cell);
        }
        StringBuilder sb = new StringBuilder();
        int rows = 0;
        for (Map.Entry<String, LinkedHashMap<String, long[]>> e : groups.entrySet()) {
            if (rows >= (byHour ? 24 : 7)) {
                break;
            }
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            long total = 0;
            for (long[] v : e.getValue().values()) {
                total += v[0];
            }
            sb.append(e.getKey()).append(" ").append(durationText(total));
            List<Map.Entry<String, long[]>> apps = new ArrayList<>(e.getValue().entrySet());
            sortApps(apps);
            if (byHour) {
                appendHourApps(sb, apps);
            } else if (!appendAllApps(sb, apps)) {
                continue;
            }
            rows++;
        }
        return sb.toString();
    }

    /** 按前台时长降序。 */
    private static void sortApps(List<Map.Entry<String, long[]>> apps) {
        Collections.sort(apps, new Comparator<Map.Entry<String, long[]>>() {
            @Override public int compare(Map.Entry<String, long[]> a, Map.Entry<String, long[]> b) {
                return Long.compare(b.getValue()[0], a.getValue()[0]);
            }
        });
    }

    /** 小时视图：只列前两个应用，附点击/滚动计数。 */
    private static void appendHourApps(StringBuilder sb, List<Map.Entry<String, long[]>> apps) {
        for (int i = 0; i < apps.size() && i < 2; i++) {
            sb.append(i == 0 ? " " : ", ");
            sb.append(apps.get(i).getKey());
            long[] v = apps.get(i).getValue();
            StringBuilder ext = new StringBuilder();
            if (v[1] > 0) {
                ext.append(v[1]).append(" taps");
            }
            if (v[2] > 0) {
                if (ext.length() > 0) {
                    ext.append("/");
                }
                ext.append(v[2]).append(" scrolls");
            }
            if (ext.length() > 0) {
                sb.append("(").append(ext).append(")");
            }
        }
    }

    /** 天视图：列前三个应用，多出来的用计数概括；返回是否写入了内容。 */
    private static boolean appendAllApps(StringBuilder sb, List<Map.Entry<String, long[]>> apps) {
        if (apps.isEmpty()) {
            return false;
        }
        sb.append("(");
        for (int i = 0; i < apps.size() && i < 3; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(apps.get(i).getKey()).append(" ").append(durationText(apps.get(i).getValue()[0]));
        }
        if (apps.size() > 3) {
            sb.append(" etc., ").append(apps.size()).append(" apps");
        }
        sb.append(")");
        return true;
    }

    /** 把一格的前台时长/点击/滚动/切屏累加进四元组。 */
    private static void addCellTo(long[] v, AppDatabase.PhoneBucketCell cell) {
        v[0] += cell.fgMs;
        v[1] += cell.clicks;
        v[2] += cell.scrolls;
        v[3] += cell.switches;
    }

    static String cellText(AppDatabase.PhoneBucketCell cell) {
        StringBuilder sb = new StringBuilder();
        sb.append(cell.app);
        if (cell.fgMs >= 30000L) {
            sb.append(" ").append(durationText(cell.fgMs));
        }
        StringBuilder ext = new StringBuilder();
        if (cell.clicks > 0) {
            ext.append(cell.clicks).append(" taps");
        }
        if (cell.scrolls > 0) {
            if (ext.length() > 0) {
                ext.append("/");
            }
            ext.append(cell.scrolls).append(" scrolls");
        }
        if (ext.length() > 0) {
            sb.append("(").append(ext).append(")");
        }
        return sb.toString();
    }

    static long startOfToday() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }
}