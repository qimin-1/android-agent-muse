package com.linyuan.app.groupchat;

import com.linyuan.app.AssistantAccessibilityService;
import com.linyuan.app.AutoReplyService;
import com.linyuan.app.PhoneNotificationListener;
import android.content.Context;
import android.content.SharedPreferences;

import java.util.Calendar;
import java.util.List;

public final class AutoReply {

    private static final String PREFS = "auto_reply";
    private static final String K_ENABLED = "enabled";

    private AutoReply() { }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean enabled(Context c) {
        return prefs(c).getBoolean(K_ENABLED, false);
    }

    public static void setEnabled(Context c, boolean v) {
        prefs(c).edit().putBoolean(K_ENABLED, v).apply();
    }

    private static volatile boolean userInMainChat = false;

    public static void setUserInMainChat(boolean in) {
        userInMainChat = in;
    }

    public static boolean isUserInMainChat() {
        return userInMainChat;
    }

    private static volatile boolean callActive = false;

    public static void setCallActive(boolean on) {
        callActive = on;
    }

    public static boolean isCallActive() {
        return callActive;
    }

    public static boolean inTimeWindow(Context c, long nowMs) {
        List<AutoReplyRule> rules = AutoReplyRule.list(c, true);
        if (rules.isEmpty()) return false;
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(nowMs);
        int dow = cal.get(Calendar.DAY_OF_WEEK);
        int minutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);

        for (AutoReplyRule r : rules) {

            if (!r.matchesDay(dow)) continue;
            if (r.containsMinute(minutes)) return true;
        }
        return false;
    }

    public static boolean notifGranted(Context c) {
        return PhoneNotificationListener.granted(c);
    }

    public static boolean accessibilityGranted(Context c) {
        return AssistantAccessibilityService.isEnabled();
    }

    public static boolean ready(Context c) {
        return notifGranted(c) && accessibilityGranted(c);
    }

    public static String missingPermissionHint(Context c) {
        boolean n = notifGranted(c);
        boolean a = accessibilityGranted(c);
        if (n && a) return null;
        if (!n && !a) {
            return AutoReplyFlowText.missingBothPermissions();
        }
        if (!n) {
            return AutoReplyFlowText.missingNotifPermission();
        }
        return AutoReplyFlowText.missingAccessibilityPermission();
    }

    private static volatile boolean busy = false;

    private static volatile String currentTrigger = null;

    public static synchronized boolean tryAcquire(String trigger) {
        if (busy) return false;
        busy = true;
        currentTrigger = trigger;
        android.util.Log.i("VC_AUTOREPLY", AutoReplyFlowText.acquiredLog(trigger));
        return true;
    }

    public static synchronized void release(String reason) {
        if (!busy) return;
        busy = false;
        android.util.Log.i("VC_AUTOREPLY", AutoReplyFlowText.releasedLog(reason, currentTrigger));
        currentTrigger = null;
    }

    public static boolean isBusy() {
        return busy;
    }

    private static final String K_LAST_AT = "lastEventAt";
    private static final String K_LAST_WHAT = "lastEventWhat";

    public static void rememberEvent(Context c, String what) {
        prefs(c).edit()
                .putLong(K_LAST_AT, System.currentTimeMillis())
                .putString(K_LAST_WHAT, what)
                .apply();
    }

    public static String lastEventText(Context c) {
        long at = prefs(c).getLong(K_LAST_AT, 0);
        String what = prefs(c).getString(K_LAST_WHAT, null);
        if (at <= 0 || what == null || what.isEmpty()) return null;
        java.text.SimpleDateFormat f =
                new java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA);
        return f.format(new java.util.Date(at)) + "　" + what;
    }

    private static volatile long lastBlockedToastAt = 0;

    private static void toastBlocked(Context ctx, String why) {
        if (ctx == null) return;
        long now = System.currentTimeMillis();
        if (now - lastBlockedToastAt < 20000) return;
        lastBlockedToastAt = now;
        try {

            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                try {
                    android.widget.Toast.makeText(ctx.getApplicationContext(), why,
                            android.widget.Toast.LENGTH_LONG).show();
                } catch (Throwable ignored) { }
            });
        } catch (Throwable ignored) { }
    }

    public static void onNotification(Context ctx, String pkg) {
        if (ctx == null) return;
        try {
            if (!enabled(ctx)) return;
            if (!isWeChat(pkg)) return;

            if (blockedByUserContext(ctx)) return;

            if (!inTimeWindow(ctx, System.currentTimeMillis())) {
                android.util.Log.i("VC_AUTOREPLY", AutoReplyFlowText.outOfWindowLog());
                rememberEvent(ctx, AutoReplyFlowText.outOfWindowEvent());

                return;
            }

            if (busy) {
                android.util.Log.i("VC_AUTOREPLY", AutoReplyFlowText.busyLog());
                return;
            }

            if (blockedByPermissions(ctx)) return;

            startReplyService(ctx);
        } catch (Throwable t) {
            android.util.Log.w("VC_AUTOREPLY", AutoReplyFlowText.notificationError(t));
        }
    }

    /** 用户正在主对话 / 正在通话时一律让路：各记一条事件、弹一次提示，返回 true 表示本次不抢手机。 */
    private static boolean blockedByUserContext(Context ctx) {
        if (userInMainChat) {
            android.util.Log.i("VC_AUTOREPLY", AutoReplyFlowText.inMainChatLog());

            rememberEvent(ctx, AutoReplyFlowText.inMainChatEvent());
            toastBlocked(ctx, AutoReplyFlowText.inMainChatToast());
            return true;
        }

        if (callActive) {
            android.util.Log.i("VC_AUTOREPLY", AutoReplyFlowText.inCallLog());
            rememberEvent(ctx, AutoReplyFlowText.inCallEvent());
            toastBlocked(ctx, AutoReplyFlowText.inCallToast());
            return true;
        }
        return false;
    }

    /** 无障碍服务或通知使用权被系统收回：标记被拦原因并提示，返回 true。 */
    private static boolean blockedByPermissions(Context ctx) {
        if (!accessibilityGranted(ctx)) {
            AutoReplyNotice.markBlocked(ctx, AutoReplyFlowText.blockedNoAccessibility());
            rememberEvent(ctx, AutoReplyFlowText.accessibilityRevokedEvent());
            toastBlocked(ctx, AutoReplyFlowText.accessibilityRevokedToast());
            return true;
        }
        if (!notifGranted(ctx)) {

            AutoReplyNotice.markBlocked(ctx, AutoReplyFlowText.blockedNoNotif());
            rememberEvent(ctx, AutoReplyFlowText.noNotifEvent());
            return true;
        }
        return false;
    }

    /** 抢到占用位后起服务；起不来就立刻释放占用并把原因记下来。 */
    private static void startReplyService(Context ctx) {
        if (!tryAcquire(AutoReplyFlowText.triggerWeChat())) return;

        try {
            AutoReplyService.start(ctx);
            rememberEvent(ctx, AutoReplyFlowText.triggeredEvent());
        } catch (Throwable t) {

            String reason = String.valueOf(t.getMessage());
            release(AutoReplyFlowText.serviceFailRelease(reason));
            android.util.Log.w("VC_AUTOREPLY", AutoReplyFlowText.serviceFailLog(t));
            rememberEvent(ctx, AutoReplyFlowText.serviceFailEvent(reason));
        }
    }

    private static boolean isWeChat(String pkg) {
        return "com.tencent.mm".equals(pkg);
    }
}
