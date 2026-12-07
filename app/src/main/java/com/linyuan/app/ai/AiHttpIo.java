package com.linyuan.app.ai;

import com.linyuan.app.core.AppSettings;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** 非流式对话的 HTTP 收发（V3-020 从 AiStreamIo 外提，超时/错误语义不变）。 */
final class AiHttpIo {

    private AiHttpIo() { }

    static AiClient.ChatResult postChatHttp(AppSettings settings, String endpoint, JSONObject body)
            throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        AiStreamIo.registerActiveConn(connection);
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(settings != null ? settings.connectTimeout : 20000);
            connection.setReadTimeout(settings != null ? settings.readTimeout : 120000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + AiClient.chatKey(settings).trim());

            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
            OutputStream output = connection.getOutputStream();
            output.write(payload);
            output.flush();
            output.close();

            int code = connection.getResponseCode();
            InputStream input = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String responseText = AiClient.readAll(input);
            if (code >= 400) {
                throw new RuntimeException(AiResponseErrors.httpError(
                        code, AiClient.safeSnippet(responseText)));
            }
            JSONObject root = new JSONObject(responseText);
            JSONArray choices = root.optJSONArray("choices");
            if (choices == null || choices.length() == 0) {
                throw new RuntimeException(AiResponseErrors.missingChoices());
            }
            JSONObject message = choices.getJSONObject(0).optJSONObject("message");
            if (message == null) {
                throw new RuntimeException(AiResponseErrors.missingMessage());
            }
            String content = AiClient.safeOptString(message, "content").trim();
            String reasoning = AiClient.safeOptString(message, "reasoning_content").trim();
            if (reasoning.isEmpty()) {
                reasoning = AiClient.safeOptString(message, "reasoning").trim();
            }
            if (content.isEmpty()) {
                throw new RuntimeException(AiResponseErrors.emptyReply());
            }
            return new AiClient.ChatResult(content, reasoning);
        } finally {
            AiStreamIo.clearActiveConn(connection);
            connection.disconnect();
        }
    }

    static JSONObject postChatForMessage(AppSettings settings, String endpoint,
            JSONObject body, int iter, boolean sendTools) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        AiStreamIo.registerActiveConn(connection);
        String responseText;
        int code;
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(AiClient.connTimeoutMs(settings, 20000));
            connection.setReadTimeout(AiClient.readTimeoutMs(settings, 120000));
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + AiClient.chatKey(settings).trim());
            OutputStream output = connection.getOutputStream();
            output.write(body.toString().getBytes(StandardCharsets.UTF_8));
            output.flush();
            output.close();
            code = connection.getResponseCode();
            InputStream input = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            responseText = AiClient.readAll(input);
        } finally {
            AiStreamIo.clearActiveConn(connection);
            connection.disconnect();
        }
        if (code >= 400) {

            if (iter == 0 && sendTools && !HttpErrorRules.isRateLimited(code, responseText)) {
                throw new AiClient.ToolsUnsupportedException(
                        "HTTP " + code + " " + AiClient.safeSnippet(responseText));
            }
            throw new RuntimeException(AiResponseErrors.httpError(
                    code, AiClient.safeSnippet(responseText)));
        }
        JSONObject root = new JSONObject(responseText);
        JSONArray choices = root.optJSONArray("choices");
        if (choices == null || choices.length() == 0) {
            throw new RuntimeException(AiResponseErrors.missingChoices());
        }
        JSONObject message = choices.getJSONObject(0).optJSONObject("message");
        if (message == null) {
            throw new RuntimeException(AiResponseErrors.missingMessage());
        }
        return message;
    }
}