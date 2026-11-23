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
        if (target.isEmpty()) return err(IntentToolText.targetRequired());
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(mapUri(target, mode)));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            return ok(IntentToolText.mapOpened(target));
        } catch (Exception e) {
            return err(IntentToolText.noMapApp(e.getMessage()));
        }
    }

    private static String sendSms(Host host, JSONObject args) {
        Context ctx = host.context();
        String to = args.optString("to", "").trim();
        String text = args.optString("text", "");
        if (to.isEmpty() || text.isEmpty()) return err(IntentToolText.toAndTextRequired());

        if (!looksLikePhoneNumber(to)) {
            String num = ContactsHelper.canRead(ctx) ? ContactsHelper.firstNumber(ctx, to) : null;
            if (num != null) to = num;
            else return err(IntentToolText.contactMissing(to));
        }
        if (host.canSendSmsDirectly()) {
            try {
                SmsManager sm = SmsManager.getDefault();
                sm.sendTextMessage(to, null, text, null, null);
                return ok(IntentToolText.smsSent(to, text));
            } catch (Exception e) {
                return err(IntentToolText.sendFailed(e.getMessage()));
            }
        }

        try {
            Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + to));
            i.putExtra("sms_body", text);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            return ok(IntentToolText.noSmsPermission());
        } catch (Exception e) {
            return err(IntentToolText.smsOpenFailed(e.getMessage()));
        }
    }

    private static String ok(String msg) { return ToolJson.ok(msg); }

    private static String err(String msg) { return ToolJson.err(msg); }
}
