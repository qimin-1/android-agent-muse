package com.linyuan.app.ai;

import org.json.JSONArray;
import org.json.JSONObject;

/** 主对话请求体的公共字段：模型兜底、采样参数解析。 */
public final class ChatBody {

    public static final String DEFAULT_MODEL = "qwen-plus";
    public static final int DEFAULT_MAX_TOKENS = 110000;
    public static final double DEFAULT_TEMPERATURE = 0.6;
    public static final double DEFAULT_TOP_P = 1.0;

    private ChatBody() {
    }

    public static JSONObject build(String model, JSONArray messages, boolean stream,
                                   String maxTokens, String temperature, String topP) {
        JSONObject body = new JSONObject();
        try {
            body.put("model", isBlank(model) ? DEFAULT_MODEL : model.trim());
            body.put("messages", messages);
            body.put("stream", stream);
            body.put("max_tokens", parseInt(maxTokens, DEFAULT_MAX_TOKENS));
            body.put("temperature", parseDouble(temperature, DEFAULT_TEMPERATURE));
            body.put("top_p", parseDouble(topP, DEFAULT_TOP_P));
        } catch (Exception ignored) { }
        return body;
    }

    static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value == null ? "" : value.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    static double parseDouble(String value, double fallback) {
        try {
            return Double.parseDouble(value == null ? "" : value.trim());
        } catch (Exception e) {
            return fallback;
        }
    }
}
