package com.linyuan.app.groupchat;

import android.content.Context;

import com.linyuan.app.AssistantAccessibilityService;
import com.linyuan.app.PhoneNotificationListener;
import com.linyuan.app.ai.AiClient;
import com.linyuan.app.core.SecretBox;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.ui.PhoneAwarenessText;

import java.util.List;
import java.util.Locale;

/** 手机感知的「自检」文本（r628 从 PhoneAwareness 外提）。 */
final class PhoneStatus {

    private PhoneStatus() { }

    static String statusText(Context c, AppDatabase d) {
        if (c == null || d == null) {
            return "Phone awareness is unavailable.";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("[Phone awareness self-check] ").append(AiClient.nowText()).append("\n");
        sb.append("· Master switch: ").append(PhoneAwareness.enabled(c) ? "on" : "off")
                .append(" (background silent logging ").append(PhoneAwareness.idleLog(c) ? "on" : "off (only logs during conversations)").append(")\n");

        appendUsageLine(c, sb);
        appendAccessibilityLine(c, sb);
        appendLocationLine(c, d, sb);
        appendCallsLine(c, d, sb);
        appendNotificationsLine(c, d, sb);
        appendCalendarLine(c, sb);
        appendContactsLine(c, sb);
        appendStepsLine(c, sb);
        appendSmsLine(c, sb);
        appendCapabilityLine(c, sb);
        appendFootprintLine(c, d, sb);
        sb.append("(If the data you want is not here: first check which item is missing permission and turn on the corresponding switch or grant; "
                + "parameters and thresholds like these need not be asked of the user - this self-check can verify them.)");
        return sb.toString();
    }

    /** 用量访问：有权限时报今天读到几个 App。 */
    private static void appendUsageLine(Context c, StringBuilder sb) {
        boolean usage = PhoneAwareness.hasUsageAccess(c);
        List<String[]> u = usage ? PhoneAwareness.usageToday(c) : null;
        sb.append("· Usage access: ").append(usage ? "granted" : "not granted")
                .append(usage ? (" (read " + (u == null ? 0 : u.size()) + " apps today)") : " (cannot read today's app stats)").append("\n");
    }

    /** 无障碍服务：开没开决定了能不能读别家 App 的点按/滑动。 */
    private static void appendAccessibilityLine(Context c, StringBuilder sb) {
        sb.append("· Accessibility service: ").append(PhoneAwareness.accessibilityOn() ? "on (app action log available)"
                : "off (cannot read taps/scrolls in other apps)").append("\n");
    }

    /** 位置：先看开关，再看权限，最后给最近地点或坐标。 */
    private static void appendLocationLine(Context c, AppDatabase d, StringBuilder sb) {
        boolean loc = PhoneAwareness.hasLocationPermission(c);
        String place = loc ? d.latestPhonePlace() : null;
        double[] coords = loc ? d.latestPhoneCoords() : null;
        sb.append("· Location: ").append(!PhoneAwareness.locationOn(c) ? "off" : (loc ? "granted" : "missing permission"))
                .append(place != null ? (" (latest place " + place + ")")
                        : (coords != null ? String.format(Locale.US, " (latest coords %.5f,%.5f)", coords[0], coords[1]) : ""))
                .append("\n");
    }

    /** 通话记录：开关 / 权限 / 库中行数。 */
    private static void appendCallsLine(Context c, AppDatabase d, StringBuilder sb) {
        int callCnt = d.listPhoneCalls(0, 500).size();
        sb.append("· Calls: ").append(!PhoneAwareness.callsOn(c) ? "off"
                : (PhoneAwareness.hasCallLogPermission(c) ? "granted" : "missing permission"))
                .append(" (").append(callCnt).append(" rows in DB)").append("\n");
    }

    /** 通知读取：开关 / 授权 / 库中行数。 */
    private static void appendNotificationsLine(Context c, AppDatabase d, StringBuilder sb) {
        int notifCnt = d.listPhoneNotifications(0, 500).size();
        sb.append("· Notifications: ").append(!PhoneAwareness.notifOn(c) ? "off"
                : (PhoneNotificationListener.granted(c) ? "granted" : "missing grant"))
                .append(" (").append(notifCnt).append(" rows in DB)").append("\n");
    }

    /** 日程：权限与近期事件数。 */
    private static void appendCalendarLine(Context c, StringBuilder sb) {
        sb.append("· Calendar: ").append(PhoneAwareness.hasCalendarPermission(c) ? "granted" : "not granted");
        List<String> cal = PhoneAwareness.calendarSoon(c);
        sb.append(cal != null ? (" (" + cal.size() + " upcoming events)") : "").append("\n");
    }

    /** 联系人：读 / 写 / 直拨三项权限与总数。 */
    private static void appendContactsLine(Context c, StringBuilder sb) {
        int contacts = ContactsHelper.count(c);
        sb.append("· Contacts: read ").append(ContactsHelper.canRead(c) ? "OK" : "missing permission")
                .append(", write ").append(ContactsHelper.canWrite(c) ? "OK" : "missing permission")
                .append(", direct dial ").append(ContactsHelper.canCall(c) ? "OK" : "missing permission")
                .append(contacts >= 0 ? (" (" + contacts + " contacts total)") : "").append("\n");
    }

    /** 步数与网络：步数按四种状态说明（正常/缺运动权限/待读数/无传感器）再附网络。 */
    private static void appendStepsLine(Context c, StringBuilder sb) {
        long st = PhoneAwareness.stepsToday(c);
        String nt = PhoneAwareness.networkText(c);
        String stepText;
        if (st >= 0) {
            stepText = st + " steps today";
            String since = PhoneAwareness.stepsSinceText(c);
            if (since != null) {
                stepText += since;
            }
            stepText += " (counting basis: the sensor reports a total since boot and we take the difference for the day; "
                    + "time before a phone reboot or before the app was first opened today cannot be counted)";
        } else if (st == PhoneAwareness.STEP_NO_PERM) {
            stepText = PhoneAwarenessText.stepPermissionMissing();
        } else if (st == PhoneAwareness.STEP_PENDING) {
            stepText = "sensor present but no reading yet; try again shortly";
        } else {
            stepText = "this device has no step sensor";
        }
        sb.append("· Steps/network: ").append(stepText)
                .append(" · ").append(nt == null ? "network unreadable" : nt).append("\n");
    }

    /** 短信：权限与今日条数（只读不存）。 */
    private static void appendSmsLine(Context c, StringBuilder sb) {
        List<String> sm = PhoneAwareness.smsToday(c);
        sb.append("· SMS: ").append(PhoneAwareness.hasSmsPermission(c)
                        ? ("granted (" + (sm == null ? 0 : sm.size()) + " today, read live, not stored)")
                : "not granted (cannot read today's SMS)").append("\n");
    }

    /** 当前可做的事：截图、媒体控制与正在播放。 */
    private static void appendCapabilityLine(Context c, StringBuilder sb) {
        String playing = PhoneNotificationListener.nowPlaying(c);
        sb.append("· What can be done right now: screenshot ").append(AssistantAccessibilityService.canScreenshot() ? "OK" : "not possible (accessibility off)")
                .append(" · media control ").append(PhoneNotificationListener.granted(c) ? "OK" : "missing notification grant")
                .append(" (").append(PhoneNotificationListener.sessionCount(c)).append(" visible sessions")
                .append(playing == null ? ", nothing playing now" : (", now playing: " + playing)).append(")")
                .append("\n");
    }

    /** 归档与开销：保留策略、库中行数与每轮注入 token 估算；另报加密是否生效。 */
    private static void appendFootprintLine(Context c, AppDatabase d, StringBuilder sb) {
        sb.append("· Archive & footprint: 5-minute granularity kept 7 days, daily totals kept 1 year; ")
                .append(d.countPhoneAwarenessRows()).append(" rows in DB; about ")
                .append(PhoneAwareness.tokenCost(c, d)).append(" tokens injected per turn (cap ")
                .append(PhoneAwareness.PROMPT_TOKEN_CAP).append(")\n");
        sb.append("· Encryption: ").append(SecretBox.active(c) ? "on (system key)" : "unavailable, stored in plaintext").append("\n");
    }
}