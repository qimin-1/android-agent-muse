package com.linyuan.app.ai;

import com.linyuan.app.assistant.PersonaLibrary;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import static com.linyuan.app.ai.AiClient.endpointFor;
import static com.linyuan.app.ai.AiClient.isBlank;
import static com.linyuan.app.ai.AiClient.readAll;
import static com.linyuan.app.ai.AiClient.safeOptString;
import static com.linyuan.app.ai.AiClient.safeSnippet;

/**
 * V3-032：人格蒸馏与实施文档两条独立请求链。
 *
 * <p>从 AiClient 外提：蒸馏 body/HTTP/响应解析，以及实施文档的建连与流式/非流式读取分派。
 * 公开重载仍留在 AiClient，只把实现搬走。
 */
final class PersonaDistillClient {

    private PersonaDistillClient() {
    }

    static String distill(String personaModel, String personaBaseUrl, String personaApiKey,
                          String previousPersona, String dialogueText,
                          int privateCount, int groupCount, int thinkLevel) throws Exception {
        String base = isBlank(personaBaseUrl) ? "https://dashscope.aliyuncs.com/compatible-mode/v1" : personaBaseUrl.trim();
        String endpoint = endpointFor(base, "/chat/completions");

        String sysPrompt = PersonaLibrary.buildDistillPrompt(privateCount, groupCount, previousPersona);

        JSONArray messages = new JSONArray();
        messages.put(new JSONObject().put("role", "system").put("content", sysPrompt));
        messages.put(new JSONObject().put("role", "user").put("content", dialogueText));

        JSONObject body = buildPersonaDistillBody(personaModel, base, messages, thinkLevel);

        return parsePersonaDistillResponse(postPersonaDistill(endpoint, personaApiKey, body.toString()));
    }

    static JSONObject buildPersonaDistillBody(String personaModel, String base, JSONArray messages,
                                                      int thinkLevel) throws Exception {
        JSONObject body = new JSONObject();
        body.put("model", isBlank(personaModel) ? "deepseek-v4-flash-0731" : personaModel.trim());
        body.put("messages", messages);
        body.put("stream", false);
        body.put("temperature", 0.3);
        body.put("max_tokens", 110000);
        body.put("enable_thinking", false);
        // 蒸馏思考档位（用户 2026-10-13；0=关，保持原行为）。
        if (thinkLevel >= ReasoningNegotiator.LEVEL_LOW) {
            body.remove("enable_thinking");
            try { ReasoningNegotiator.applyReasoning(body, base, personaModel, thinkLevel, 0); }
            catch (Exception ignored) { }
        }
        return body;
    }

    private static String postPersonaDistill(String endpoint, String personaApiKey, String bodyJson) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(60000);
            connection.setReadTimeout(300000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + (isBlank(personaApiKey) ? "" : personaApiKey.trim()));
            OutputStream output = connection.getOutputStream();
            output.write(bodyJson.getBytes(StandardCharsets.UTF_8));
            output.flush();
            output.close();

            int code = connection.getResponseCode();
            InputStream input = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String responseText = readAll(input);
            if (code >= 400) {
                throw new RuntimeException(AiResponseErrors.httpError(code, safeSnippet(responseText)));
            }
            return responseText;
        } finally {
            connection.disconnect();
        }
    }

    static String parsePersonaDistillResponse(String responseText) throws Exception {
        JSONObject root = new JSONObject(responseText);
        JSONArray choices = root.optJSONArray("choices");
        if (choices == null || choices.length() == 0) {
            throw new RuntimeException(AiResponseErrors.missingChoices());
        }
        JSONObject message = choices.getJSONObject(0).optJSONObject("message");
        if (message == null) {
            throw new RuntimeException(AiResponseErrors.missingMessage());
        }
        String content = safeOptString(message, "content").trim();
        // 开思考档位后，部分中转会把思考写进 content（带 <｜end▁of▁thinking｜> 分隔）；
        // 只取分隔符之后的部分，避免思考混进人格档案（压缩那边同样处理）。
        final String endThink = "<｜end▁of▁thinking｜>";
        int et = content.indexOf(endThink);
        if (et >= 0) {
            content = content.substring(et + endThink.length()).trim();
        }
        if (content.isEmpty()) {
            throw new RuntimeException(AiResponseErrors.distillEmpty());
        }
        return content;
    }

    static String buildImplementationDoc(String model, String baseUrl, String apiKey,
                                         String roomTitle, String docRoleSpeech,
                                         String discussion,
                                         java.util.concurrent.atomic.AtomicBoolean stopFlag,
                                         int thinkLevel, AiClient.StreamListener streamListener) throws Exception {
        String base = isBlank(baseUrl) ? "https://dashscope.aliyuncs.com/compatible-mode/v1" : baseUrl.trim();
        String endpoint = endpointFor(base, "/chat/completions");
        JSONObject body = AiDocIo.buildDocRequestBody(model, baseUrl, roomTitle, docRoleSpeech, discussion,
                thinkLevel, streamListener != null);

        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        try {
            AiDocIo.prepareDocConnection(connection, apiKey, body);
            AiDocIo.throwIfDocHttpError(connection, apiKey, endpoint);
            if (streamListener == null) {
                return AiDocIo.readDocOnce(connection);
            }
            return AiDocIo.readDocStream(connection, stopFlag, streamListener);
        } finally {
            connection.disconnect();
        }
    }
}