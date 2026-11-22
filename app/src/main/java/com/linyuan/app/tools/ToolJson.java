package com.linyuan.app.tools;

import org.json.JSONObject;

/** 工具返回值的最小 JSON 约定：成功带 message，失败带 error。 */
public final class ToolJson {

    private ToolJson() {
    }

    public static String ok(String msg) {
        try {
            return new JSONObject().put("success", true).put("message", msg).toString();
        } catch (Exception e) {
            return "{\"success\":true}";
        }
    }

    public static String err(String msg) {
        try {
            return new JSONObject().put("success", false).put("error", msg).toString();
        } catch (Exception e) {
            return "{\"success\":false}";
        }
    }
}
