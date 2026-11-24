package com.linyuan.app.groupchat;

import android.content.Context;
import android.text.TextUtils;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.linyuan.app.groupchat.PhoneAwareness.BUCKET_MS;
import static com.linyuan.app.groupchat.PhoneAwareness.callTypeText;
import static com.linyuan.app.groupchat.PhoneAwareness.callsOn;
import static com.linyuan.app.groupchat.PhoneAwareness.enabled;
import static com.linyuan.app.groupchat.PhoneAwareness.flushNow;
import static com.linyuan.app.groupchat.PhoneAwareness.hasCallLogPermission;
import static com.linyuan.app.groupchat.PhoneAwareness.notifOn;
import static com.linyuan.app.groupchat.PhoneAwareness.promptBlock;
import java.util.Locale;

/**
 * 手机记录的「看历史」报表（calls / notifications / timeline / app 用量）（L-010 从 PhoneAwareness 外提）。
 *
 * <p>只读 AppDatabase；开关、权限与 flush 仍走 {@link PhoneAwareness} 的公开入口。
 */
final class PhoneHistory {

    private PhoneHistory() { }

    public static String historyText(Context c, AppDatabase d, double hours, String appFilter, String mode) {
        if (c == null || d == null) return "Phone awareness is unavailable.";
        if (!enabled(c)) return "Phone awareness is currently turned off.";
        try {

            flushNow(c);
            long now = System.currentTimeMillis();
            double h = hours <= 0 ? 24 : Math.min(hours, 24 * 365);
            long from = now - (long) (h * 3600L * 1000L);
            String m = mode == null ? "" : mode.trim().toLowerCase(Locale.ROOT);
            StringBuilder sb = new StringBuilder();
            sb.append("Phone records (last ").append(PhoneText.windowText(h));
            if (appFilter != null && !appFilter.trim().isEmpty()) sb.append(", only ").append(appFilter.trim());
            sb.append("):\n");
            if ("calls".equals(m)) return historyCalls(c, d, sb, from);
            if ("notifications".equals(m)) return historyNotifications(c, d, sb, from);
            if ("timeline".equals(m)) return historyTimeline(d, sb, from, now, h, appFilter);

            return historyAppTotals(d, sb, from, now, appFilter);
        } catch (Throwable t) {
            return "Failed to read phone records: " + t.getMessage();
        }
    }

    private static String historyCalls(Context c, AppDatabase d, StringBuilder sb, long from) {
        if (!callsOn(c) || !hasCallLogPermission(c)) return "Call logging is off or lacks permission.";
        List<AppDatabase.PhoneCall> calls = d.listPhoneCalls(from, 60);
        if (calls.isEmpty()) return sb.append("(no calls in this window)").toString();
        for (AppDatabase.PhoneCall cl : calls) {
            sb.append("· ").append(PhoneText.fullDay(cl.ts)).append(" ").append(PhoneText.hhmm(cl.ts)).append(" ")
                    .append(callTypeText(cl.type)).append(PhoneText.callWho(cl));
            if (cl.dur > 0) sb.append(" call ").append(cl.dur).append("s");
            sb.append("\n");
        }
        return sb.toString();
    }

    private static String historyNotifications(Context c, AppDatabase d, StringBuilder sb, long from) {
        if (!notifOn(c)) return "Notification reading is currently off.";
        List<AppDatabase.PhoneNotification> ns = d.listPhoneNotifications(from, 200);
        if (ns.isEmpty()) return sb.append("(no notifications in this window)").toString();
        for (AppDatabase.PhoneNotification n : ns) {
            sb.append("· ").append(PhoneText.fullDay(n.ts)).append(" ").append(PhoneText.hhmm(n.ts)).append(" ").append(n.app);
            if (!TextUtils.isEmpty(n.title)) sb.append(" · ").append(n.title);
            if (!TextUtils.isEmpty(n.text)) sb.append(": ").append(n.text);
            sb.append("\n");
        }
        return sb.toString();
    }

    private static String historyTimeline(AppDatabase d, StringBuilder sb, long from, long now,
                                          double h, String appFilter) {
        long chunk = h <= 6 ? BUCKET_MS
                : (h <= 48 ? 30 * 60 * 1000L
                : (h <= 24 * 20 ? 3600L * 1000L : 24 * 3600L * 1000L));
        List<AppDatabase.PhoneBucketCell> cells = d.aggregatePhoneBuckets(from, now, chunk, appFilter, 400);
        if (cells.isEmpty()) return sb.append("(no records in this window)").toString();
        long curChunk = -1;
        for (AppDatabase.PhoneBucketCell cell : cells) {
            if (cell.bucketTs != curChunk) {
                if (curChunk >= 0) sb.append("\n");
                sb.append("· ").append(chunk >= 3600000L
                        ? PhoneText.fullDay(cell.bucketTs) + " " + PhoneText.hhmm(cell.bucketTs) : PhoneText.hhmm(cell.bucketTs)).append(": ");
                curChunk = cell.bucketTs;
            } else {
                sb.append(", ");
            }
            sb.append(PhoneText.cellText(cell));
        }
        sb.append("\n");
        sb.append(snapshotsLine(d, from, now));
        return sb.toString();
    }

    private static String historyAppTotals(AppDatabase d, StringBuilder sb, long from, long now, String appFilter) {
        List<AppDatabase.PhoneAppTotal> totals = d.phoneAppTotals(from, now, appFilter);
        if (totals.isEmpty()) return sb.append("(no records in this window)").toString();
        for (AppDatabase.PhoneAppTotal t : totals) {
            sb.append("· ").append(t.app).append(": ").append(PhoneText.durationText(t.fgMs));
            if (t.switches > 0) sb.append(", opened ").append(t.switches).append(" times");
            if (t.clicks > 0) sb.append(", ").append(t.clicks).append(" taps");
            if (t.scrolls > 0) sb.append(", ").append(t.scrolls).append(" scrolls");
            sb.append("\n");
        }
        sb.append(snapshotsLine(d, from, now));
        return sb.toString();
    }

    private static String snapshotsLine(AppDatabase d, long from, long to) {
        try {
            List<AppDatabase.PhoneSnapshot> snaps = d.listPhoneSnapshots(from, to, 400);
            if (snaps.isEmpty()) return "";
            LinkedHashMap<String, long[]> byPlace = new LinkedHashMap<>();
            int minBat = -1, maxBat = -1;
            for (AppDatabase.PhoneSnapshot s : snaps) {
                if (!TextUtils.isEmpty(s.place)) {
                    long[] v = byPlace.get(s.place);
                    if (v == null) { v = new long[]{0, s.ts}; byPlace.put(s.place, v); }
                    v[0]++;
                    if (s.ts > v[1]) v[1] = s.ts;
                } else if (s.lat != 0 || s.lon != 0) {
                    String k = String.format(Locale.US, "%.3f,%.3f", s.lat, s.lon);
                    long[] v = byPlace.get(k);
                    if (v == null) { v = new long[]{0, s.ts}; byPlace.put(k, v); }
                    v[0]++;
                }
                if (s.battery >= 0) {
                    if (minBat < 0 || s.battery < minBat) minBat = s.battery;
                    if (maxBat < 0 || s.battery > maxBat) maxBat = s.battery;
                }
            }
            StringBuilder sb = new StringBuilder();
            if (!byPlace.isEmpty()) {
                sb.append("Places: ");
                int i = 0;
                for (Map.Entry<String, long[]> e : byPlace.entrySet()) {
                    if (i > 0) sb.append(", ");
                    sb.append(e.getKey()).append(" (").append(e.getValue()[0]).append(" samples)");
                    if (++i >= 6) break;
                }
                sb.append("\n");
            }
            if (minBat >= 0) sb.append("Battery range: ").append(minBat).append("%–").append(maxBat).append("%\n");
            return sb.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    public static int tokenCost(Context c, AppDatabase d) {
        try {
            return AiClient.estimateTokensText(promptBlock(c, d));
        } catch (Throwable t) {
            return 0;
        }
    }

}
