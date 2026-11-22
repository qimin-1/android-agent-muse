package com.linyuan.app.tools;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.telephony.SmsManager;

import com.linyuan.app.groupchat.ContactsHelper;

import org.json.JSONObject;

/** open_maps_app / send_sms：把目标拼成系统 Intent，交给外部 App。 */
public final class IntentToolHandler {

    public interface Host {
        Context context();

        boolean canSendSmsDirectly();
    }

    public static boolean handles(String name) {
        return "open_maps_app".equals(name) || "send_sms".equals(name);
    }

    public static String handle(Host host, String name, JSONObject args) throws Exception {
        if ("open_maps_app".equals(name)) return openMaps(host.context(), args);
        return sendSms(host, args);
    }

    static String mapUri(String target, String mode) throws Exception {
        String q = java.net.URLEncoder.encode(target, "UTF-8");
        String uri;
        if (target.matches("\\s*-?\\d+(\\.\\d+)?\\s*,\\s*-?\\d+(\\.\\d+)?\\s*")) {
            uri = "geo:" + target.replace(" ", "") + "?q=" + target.replace(" ", "");
        } else {
            uri = "geo:0,0?q=" + q;
        }
        if ("walk".equals(mode)) uri += "&mode=w";
        else if ("transit".equals(mode)) uri += "&mode=r";
        else uri += "&mode=d";
        return uri;
    }

    static boolean looksLikePhoneNumber(String to) {
        return to != null && to.matches("[+0-9\\-\\s*#]+");
    }

    private static String openMaps(Context ctx, JSONObject args) {
        String target = args.optString("target", "").trim();
        String mode = args.optString("mode", "drive").trim();
        if (target.isEmpty()) return err("target 不能为空");
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(mapUri(target, mode)));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            return ok("已打开系统地图 App，目的地：" + target + "（路线和开始导航请在那边确认）");
        } catch (Exception e) {
            return err("没有可用的地图应用：" + e.getMessage());
        }
    }

    private static String sendSms(Host host, JSONObject args) {
        Context ctx = host.context();
        String to = args.optString("to", "").trim();
        String text = args.optString("text", "");
        if (to.isEmpty() || text.isEmpty()) return err("to 和 text 都要给");

        if (!looksLikePhoneNumber(to)) {
            String num = ContactsHelper.canRead(ctx) ? ContactsHelper.firstNumber(ctx, to) : null;
            if (num != null) to = num;
            else return err("联系人里没找到「" + to + "」，请直接给号码");
        }
        if (host.canSendSmsDirectly()) {
            try {
                SmsManager sm = SmsManager.getDefault();
                sm.sendTextMessage(to, null, text, null, null);
                return ok("短信已发出：" + to + " ← " + text);
            } catch (Exception e) {
                return err("发送失败：" + e.getMessage());
            }
        }

        try {
            Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + to));
            i.putExtra("sms_body", text);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            return ok("没有直接发短信的权限，已打开短信界面并填好收件人和内容，请点发送。");
        } catch (Exception e) {
            return err("打不开短信界面：" + e.getMessage());
        }
    }

    private static String ok(String msg) { return ToolJson.ok(msg); }

    private static String err(String msg) { return ToolJson.err(msg); }
}
