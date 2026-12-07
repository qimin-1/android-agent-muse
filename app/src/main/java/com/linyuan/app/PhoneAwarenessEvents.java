package com.linyuan.app;

import android.view.accessibility.AccessibilityEvent;

import com.linyuan.app.groupchat.PhoneAwareness;

/** 无障碍事件 → PhoneAwareness 前台/切换记录（V3-019 从 AssistantAccessibilityService 外提）。 */
final class PhoneAwarenessEvents {

    private PhoneAwarenessEvents() { }

    static void log(AssistantAccessibilityService svc, AccessibilityEvent event) {
        try {
            if (!PhoneAwareness.enabled(svc)) {
                return;
            }
            int t = event.getEventType();
            String pkg = event.getPackageName() == null ? "" : event.getPackageName().toString();
            if (t == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                PhoneAwareness.setForegroundPkg(pkg);
                CharSequence cls = event.getClassName();
                String win = cls == null ? "" : cls.toString();
                int dot = win.lastIndexOf('.');
                if (dot >= 0 && dot + 1 < win.length()) {
                    win = win.substring(dot + 1);
                }
                String app = PhoneAwareness.appLabel(svc, pkg);
                PhoneAwareness.noteForeground(svc, app);
                PhoneAwareness.recordEvent(svc, app, "switch", win);
            }
        } catch (Throwable ignored) {
            /* 记录失败不影响无障碍主流程 */
        }
    }
}