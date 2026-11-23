package com.linyuan.app.tools;

import android.content.ClipboardManager;
import android.content.Context;

import com.linyuan.app.AssistantAccessibilityService;

import org.json.JSONObject;

/** 无障碍操作：点按、滑动、返回/桌面/通知/最近任务、解锁、读屏、剪贴板、输入文字。 */
public final class AccessibilityToolHandler {

    public interface Host {
        Context context();

        boolean imeTypingEnabled();

        boolean imeInstalled();

        /** 走输入法打字通道；返回 null 表示通道不可用。 */
        String typeViaIme(String input, int speed, boolean send);
    }

    private AccessibilityToolHandler() { }

    public static String handle(Host host, JSONObject args) throws Exception {
        String action = args.optString("action", "");

        if (!"type".equals(action) && !AssistantAccessibilityService.isEnabled()) {
            return err(AccessibilityToolText.serviceOff());
        }
        switch (action) {
            case "tap": return tap(args);
            case "swipe": return swipe(args);
            case "click_text": return clickText(args);
            case "back": return back();
            case "home": return home();
            case "notifications": return notifications();
            case "recents": return recents();
            case "wake": return wake(host);
            case "read_screen": return readScreen();
            case "read_clipboard": return readClipboard(host);
            case "copy_clipboard": return copyClipboard(args);
            case "paste": return paste(args);
            case "type": return type(host, args);
            case "set_text": return setText(host, args);
            default:
                return err(AccessibilityToolText.unknownAction());
        }
    }

    private static String tap(JSONObject args) {
        float x = (float) args.optDouble("x", 50);
        float y = (float) args.optDouble("y", 50);
        return AssistantAccessibilityService.tap(x, y)
                ? ok(AccessibilityToolText.tapDone(x, y))
                : err(AccessibilityToolText.tapFailed());
    }

    private static String swipe(JSONObject args) {
        float x1 = (float) args.optDouble("x", 50), y1 = (float) args.optDouble("y", 80);
        float x2 = (float) args.optDouble("x2", 50), y2 = (float) args.optDouble("y2", 20);
        int dur = args.optInt("duration", 300);
        return AssistantAccessibilityService.swipe(x1, y1, x2, y2, dur)
                ? ok(AccessibilityToolText.swiped())
                : err(AccessibilityToolText.swipeFailed());
    }

    private static String clickText(JSONObject args) {
        String text = args.optString("text", "").trim();
        if (text.isEmpty()) return err(AccessibilityToolText.clickNeedsText());
        return AssistantAccessibilityService.clickByText(text)
                ? ok(AccessibilityToolText.clicked(text))
                : err(AccessibilityToolText.textNotFound(text));
    }

    private static String back() {
        return AssistantAccessibilityService.goBack() ? ok(AccessibilityToolText.backDone()) : err(AccessibilityToolText.backFailed());
    }

    private static String home() {
        return AssistantAccessibilityService.goHome() ? ok(AccessibilityToolText.homeDone()) : err(AccessibilityToolText.homeFailed());
    }

    private static String notifications() {
        return AssistantAccessibilityService.openNotifications() ? ok(AccessibilityToolText.notificationsDone()) : err(AccessibilityToolText.notificationsFailed());
    }

    private static String recents() {
        return AssistantAccessibilityService.openRecents() ? ok(AccessibilityToolText.recentsDone()) : err(AccessibilityToolText.recentsFailed());
    }

    private static String wake(Host host) {
        Context c = host.context();
        boolean wasOn = AssistantAccessibilityService.isScreenOn(c);
        boolean wasLocked = AssistantAccessibilityService.isLocked(c);
        if (AssistantAccessibilityService.isSecureLock(c)) {
            return err(AccessibilityToolText.secureLock());
        }
        boolean done = AssistantAccessibilityService.unlockIfSlidingLock(c);
        if (done) {
            String how = (wasOn ? "" : AccessibilityToolText.screenLit())
                    + (wasLocked ? AccessibilityToolText.unlockSlid() : "");
            return ok(how.isEmpty() ? AccessibilityToolText.alreadyUnlocked() : AccessibilityToolText.unlockReady(how));
        }
        return err(AccessibilityToolText.unlockFailed());
    }

    private static String readScreen() {
        String text = AssistantAccessibilityService.getScreenText();
        return text.isEmpty() ? ok(AccessibilityToolText.noScreenText()) : ok(AccessibilityToolText.screenContent(text));
    }

    private static String readClipboard(Host host) {
        try {
            ClipboardManager cm = (ClipboardManager)
                    host.context().getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null || !cm.hasPrimaryClip() || cm.getPrimaryClip() == null
                    || cm.getPrimaryClip().getItemCount() == 0) {
                return ok(AccessibilityToolText.clipboardEmpty());
            }
            CharSequence cs = cm.getPrimaryClip().getItemAt(0).coerceToText(host.context());
            String t = cs == null ? "" : cs.toString().trim();
            return t.isEmpty() ? ok(AccessibilityToolText.clipboardNoText()) : ok(AccessibilityToolText.clipboardContent(t));
        } catch (Exception e) {
            return err(AccessibilityToolText.clipboardReadFailed(e.getMessage()));
        }
    }

    private static String copyClipboard(JSONObject args) {
        String value = args.optString("value", "").trim();
        if (value.isEmpty()) return err(AccessibilityToolText.copyNeedsValue());
        AssistantAccessibilityService.copyToClipboard(value);
        return ok(AccessibilityToolText.copied(value));
    }

    private static String paste(JSONObject args) {
        String value = args.optString("value", "");
        if (value != null && !value.trim().isEmpty()) {
            AssistantAccessibilityService.copyToClipboard(value.trim());
        }
        return AssistantAccessibilityService.paste()
                ? ok(AccessibilityToolText.pasteDone())
                : err(AccessibilityToolText.pasteFailed());
    }

    private static String type(Host host, JSONObject args) {
        String input = args.optString("input", "");
        if (input.isEmpty()) return err(AccessibilityToolText.typeNeedsInput());
        int speed = args.optInt("speed", 0);
        boolean wantSend = args.optBoolean("send", false);

        int done = -1;
        if (AssistantAccessibilityService.isEnabled()) {
            done = AssistantAccessibilityService.typeGradually(input, speed);
        }
        if (done >= input.length()) {
            if (!wantSend) return ok(AccessibilityToolText.typed(input));
            return ok(AccessibilityToolText.typedNotSent(input));
        }

        if (host.imeTypingEnabled() && host.imeInstalled()) {
            String viaIme = host.typeViaIme(input, speed, wantSend);
            if (viaIme != null) return viaIme;
        }

        if (done > 0) {
            return err(AccessibilityToolText.typedPartial(done, input.substring(0, done)));
        }
        if (!host.imeTypingEnabled()) {
            return err(AccessibilityToolText.imeDisabled());
        }
        if (!host.imeInstalled()) {
            return err(AccessibilityToolText.imeMissing());
        }
        return err(AccessibilityToolText.typeNeedTap());
    }

    private static String setText(Host host, JSONObject args) {
        String value = args.optString("value", "").trim();
        if (value.isEmpty()) return err(AccessibilityToolText.setNeedsValue());

        if (AssistantAccessibilityService.isEnabled() && AssistantAccessibilityService.setText(value)) {
            return ok(AccessibilityToolText.setReplaced(value));
        }

        if (host.imeTypingEnabled() && host.imeInstalled()) {
            String viaIme = host.typeViaIme(value, 1, false);
            if (viaIme != null && viaIme.contains("\"success\":true")) {
                return ok(AccessibilityToolText.setViaIme(value));
            }
        }
        return err(AccessibilityToolText.setFailed());
    }

    private static String ok(String msg) { return ToolJson.ok(msg); }

    private static String err(String msg) { return ToolJson.err(msg); }
}