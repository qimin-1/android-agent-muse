package com.linyuan.app.core;

import org.json.JSONObject;

/**
 * Pure string reads from tool JSON.
 *
 * <p>The desktop bridge sends JSON where a missing field, a JSON null and the
 * literal string {@code "null"} all mean "no value"; callers only want the
 * real text.
 */
public final class JsonText {

    private JsonText() { }

    public static String text(JSONObject o, String key) {
        String v = o == null ? "" : o.optString(key, "");
        return "null".equals(v) ? "" : v;
    }
}