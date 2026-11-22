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
            return err("无障碍服务未开启。请到 系统设置-无障碍-已下载的服务-lin渊无障碍控制 里打开开关，之后我就能操作任意应用。你也可以直接说：帮我打开无障碍，由我帮你跳到设置页。");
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
                return err("未知无障碍操作");
        }
    }

    private static String tap(JSONObject args) {
        float x = (float) args.optDouble("x", 50);
        float y = (float) args.optDouble("y", 50);
        return AssistantAccessibilityService.tap(x, y)
                ? ok("已点击屏幕 " + Math.round(x) + "%," + Math.round(y) + "% 位置")
                : err("点击失败");
    }

    private static String swipe(JSONObject args) {
        float x1 = (float) args.optDouble("x", 50), y1 = (float) args.optDouble("y", 80);
        float x2 = (float) args.optDouble("x2", 50), y2 = (float) args.optDouble("y2", 20);
        int dur = args.optInt("duration", 300);
        return AssistantAccessibilityService.swipe(x1, y1, x2, y2, dur)
                ? ok("已滑动")
                : err("滑动失败");
    }

    private static String clickText(JSONObject args) {
        String text = args.optString("text", "").trim();
        if (text.isEmpty()) return err("click_text 需要 text 参数");
        return AssistantAccessibilityService.clickByText(text)
                ? ok("已点击「" + text + "」")
                : err("屏幕上没找到「" + text + "」，可以先 read_screen 看当前界面文字再点");
    }

    private static String back() {
        return AssistantAccessibilityService.goBack() ? ok("已按返回") : err("返回失败");
    }

    private static String home() {
        return AssistantAccessibilityService.goHome() ? ok("已回桌面") : err("回桌面失败");
    }

    private static String notifications() {
        return AssistantAccessibilityService.openNotifications() ? ok("已打开通知栏") : err("打开通知栏失败");
    }

    private static String recents() {
        return AssistantAccessibilityService.openRecents() ? ok("已打开最近任务") : err("打开最近任务失败");
    }

    private static String wake(Host host) {
        Context c = host.context();
        boolean wasOn = AssistantAccessibilityService.isScreenOn(c);
        boolean wasLocked = AssistantAccessibilityService.isLocked(c);
        if (AssistantAccessibilityService.isSecureLock(c)) {
            return err("屏幕现在是安全锁屏（要密码/图案/指纹）。系统不允许应用解锁安全锁屏 —— "
                    + "我不会去猜密码（连试会触发系统锁定）。请先手动解锁，或告诉我你想做什么，我等你解锁后再操作。");
        }
        boolean done = AssistantAccessibilityService.unlockIfSlidingLock(c);
        if (done) {
            String how = (wasOn ? "" : "已点亮屏幕；") + (wasLocked ? "已划开锁屏；" : "");
            return ok(how.isEmpty() ? "屏幕本来就是亮的、没锁" : how + "现在可以操作界面了");
        }
        return err("解锁失败：无障碍服务未生效（划动手势注入不出去）。请检查系统的无障碍里本应用是否开启");
    }

    private static String readScreen() {
        String text = AssistantAccessibilityService.getScreenText();
        return text.isEmpty() ? ok("当前屏幕没有可读文字") : ok("当前屏幕内容：\n" + text);
    }

    private static String readClipboard(Host host) {
        try {
            ClipboardManager cm = (ClipboardManager)
                    host.context().getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null || !cm.hasPrimaryClip() || cm.getPrimaryClip() == null
                    || cm.getPrimaryClip().getItemCount() == 0) {
                return ok("剪贴板现在是空的");
            }
            CharSequence cs = cm.getPrimaryClip().getItemAt(0).coerceToText(host.context());
            String t = cs == null ? "" : cs.toString().trim();
            return t.isEmpty() ? ok("剪贴板里没有文字") : ok("剪贴板内容：\n" + t);
        } catch (Exception e) {
            return err("读剪贴板失败：" + e.getMessage());
        }
    }

    private static String copyClipboard(JSONObject args) {
        String value = args.optString("value", "").trim();
        if (value.isEmpty()) return err("copy_clipboard 需要 value 参数");
        AssistantAccessibilityService.copyToClipboard(value);
        return ok("已把「" + value + "」放进剪贴板");
    }

    private static String paste(JSONObject args) {
        String value = args.optString("value", "");
        if (value != null && !value.trim().isEmpty()) {
            AssistantAccessibilityService.copyToClipboard(value.trim());
        }
        return AssistantAccessibilityService.paste()
                ? ok("已长按输入框，请在弹出的菜单里点「粘贴」（或输入框已粘贴）")
                : err("粘贴失败：找不到可输入的区域");
    }

    private static String type(Host host, JSONObject args) {
        String input = args.optString("input", "");
        if (input.isEmpty()) return err("type 需要 input 参数");
        int speed = args.optInt("speed", 0);
        boolean wantSend = args.optBoolean("send", false);

        int done = -1;
        if (AssistantAccessibilityService.isEnabled()) {
            done = AssistantAccessibilityService.typeGradually(input, speed);
        }
        if (done >= input.length()) {
            if (!wantSend) return ok("已逐字打进去：" + input);
            return ok("已逐字打进去：" + input
                    + "。注意：发送需要走打字通道或点击发送按钮，本次未发送。"
                    + "如果这是搜索框/聊天框，可以改用「先点发送按钮」或让我重试带 send。");
        }

        if (host.imeTypingEnabled() && host.imeInstalled()) {
            String viaIme = host.typeViaIme(input, speed, wantSend);
            if (viaIme != null) return viaIme;
        }

        if (done > 0) {
            return err("只打进去前 " + done + " 个字就停了（「" + input.substring(0, done)
                    + "」）。输入法通道也不可用。可改用 set_text 一次性填入");
        }
        if (!host.imeTypingEnabled()) {
            return err("打不进去，且「输入法打字通道」已在设置里关闭。可改用 set_text / paste");
        }
        if (!host.imeInstalled()) {
            return err("这个输入框读不到（微信等应用会屏蔽无障碍读取），需要开启打字通道："
                    + "到 系统设置→系统与更新→输入法 里勾选「lin渊打字通道」再试。");
        }
        return err("打不进去：请先用 tap/click_text 点一下输入框让光标出现，再试一次");
    }

    private static String setText(Host host, JSONObject args) {
        String value = args.optString("value", "").trim();
        if (value.isEmpty()) return err("set_text 需要 value 参数");

        if (AssistantAccessibilityService.isEnabled() && AssistantAccessibilityService.setText(value)) {
            return ok("已把输入框内容整体替换为「" + value + "」");
        }

        if (host.imeTypingEnabled() && host.imeInstalled()) {
            String viaIme = host.typeViaIme(value, 1, false);
            if (viaIme != null && viaIme.contains("\"success\":true")) {
                return ok("已填入「" + value + "」（该输入框读不到，改走打字通道）");
            }
        }
        return err("设置失败：找不到可输入的输入框，可改用 paste 粘贴");
    }

    private static String ok(String msg) { return ToolJson.ok(msg); }

    private static String err(String msg) { return ToolJson.err(msg); }
}