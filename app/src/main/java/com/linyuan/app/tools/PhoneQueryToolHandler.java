package com.linyuan.app.tools;

import android.content.Context;

import com.linyuan.app.PhoneNotificationListener;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.groupchat.ContactsHelper;
import com.linyuan.app.groupchat.PhoneAwareness;

import org.json.JSONObject;

/** phone_status / media_control / contacts：手机状态与通讯录查询。 */
public final class PhoneQueryToolHandler {

    public interface Host {
        Context context();

        AppDatabase db();
    }

    public static boolean handles(String name) {
        return "phone_status".equals(name) || "media_control".equals(name) || "contacts".equals(name);
    }

    public static String handle(Host host, String name, JSONObject args) throws Exception {
        Context ctx = host.context();
        if ("phone_status".equals(name)) {
            return new JSONObject().put("status", PhoneAwareness.statusText(ctx, host.db())).toString();
        }
        if ("media_control".equals(name)) {
            String action = args.optString("action", "").trim();
            return new JSONObject().put("result", PhoneNotificationListener.control(ctx, action)).toString();
        }
        return contacts(ctx, args);
    }

    private static String contacts(Context ctx, JSONObject args) throws Exception {
        String action = args.optString("action", "").trim();
        if ("search".equals(action)) {
            return new JSONObject().put("result",
                    ContactsHelper.searchText(ctx, args.optString("query", ""), 20)).toString();
        }
        if ("call".equals(action)) {
            return new JSONObject().put("result", ContactsHelper.call(ctx, args.optString("who", ""))).toString();
        }
        if ("add".equals(action)) {
            return new JSONObject().put("result", ContactsHelper.add(ctx,
                    args.optString("name", "").trim(), args.optString("number", "").trim())).toString();
        }
        if ("update".equals(action)) {
            return new JSONObject().put("result", ContactsHelper.update(ctx,
                    args.optString("name", "").trim(), args.optString("new_name", "").trim(),
                    args.optString("new_number", "").trim())).toString();
        }
        if ("delete".equals(action)) {
            return new JSONObject().put("result", ContactsHelper.delete(ctx,
                    args.optString("name", "").trim())).toString();
        }
        return new JSONObject().put("success", false)
                .put("error", "contacts 的 action 要是 search / call / add / update / delete").toString();
    }
}
