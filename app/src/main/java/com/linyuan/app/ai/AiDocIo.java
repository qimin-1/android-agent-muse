package com.linyuan.app.ai;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONObject;

/** 文档请求的建连、非流式/流式读取与两个分支的错误抛出（L-012 从 AiClient 外提）。 */
final class AiDocIo {

    private AiDocIo() { }

    static JSONObject buildDocRequestBody(String model, String baseUrl, String roomTitle,
                                                  String docRoleSpeech, String discussion,
                                                  int thinkLevel, boolean stream) throws Exception {
        final String sysText = ImplementationDocPrompt.build(AiClient.timeLineForPrompt(), roomTitle, docRoleSpeech);

        JSONArray messages = new JSONArray();
        messages.put(new JSONObject().put("role", "system").put("content", sysText));
        messages.put(new JSONObject().put("role", "user").put("content",
                discussion == null ? "" : discussion));

        JSONObject body = new JSONObject();
        body.put("model", AiClient.isBlank(model) ? "deepseek-v4-flash-0731" : model.trim());
        body.put("messages", messages);
        body.put("stream", stream);
        body.put("temperature", 0.3);

        body.put("max_tokens", 110000);

        ReasoningNegotiator.applyReasoning(body, baseUrl, model, thinkLevel, 0);
        return body;
    }

    static void prepareDocConnection(HttpURLConnection connection, String apiKey, JSONObject body)
            throws Exception {
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(60000);
        connection.setReadTimeout(600000);
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setRequestProperty("Authorization", "Bearer " + (AiClient.isBlank(apiKey) ? "" : apiKey.trim()));
        OutputStream output = connection.getOutputStream();
        output.write(body.toString().getBytes(StandardCharsets.UTF_8));
        output.flush();
        output.close();
    }

    static void throwIfDocHttpError(HttpURLConnection connection, String apiKey, String endpoint)
            throws Exception {
        int code = connection.getResponseCode();
        if (code < 400) return;
        String err = AiClient.readAll(connection.getErrorStream());

        if (code == 401 || code == 403) {
            boolean emptyKey = AiClient.isBlank(apiKey);
            throw new RuntimeException(AiResponseErrors.authError(code, emptyKey, endpoint));
        }
        throw new RuntimeException(AiResponseErrors.httpError(code, AiClient.safeSnippet(err)));
    }

    static String readDocOnce(HttpURLConnection connection) throws Exception {
        String responseText = AiClient.readAll(connection.getInputStream());
        JSONObject root = new JSONObject(responseText);
        JSONArray choices = root.optJSONArray("choices");
        if (choices == null || choices.length() == 0) throw new RuntimeException(AiResponseErrors.missingChoices());
        JSONObject message = choices.getJSONObject(0).optJSONObject("message");
        if (message == null) throw new RuntimeException(AiResponseErrors.missingMessage());
        String content = AiClient.safeOptString(message, "content").trim();
        if (content.isEmpty()) throw new RuntimeException(AiResponseErrors.docEmpty());
        return content;
    }

    static String readDocStream(HttpURLConnection connection,
                                        java.util.concurrent.atomic.AtomicBoolean stopFlag,
                                        AiClient.StreamListener streamListener) throws Exception {
        StringBuilder contentAll = new StringBuilder();
        StringBuilder reasoningAll = new StringBuilder();
        java.io.BufferedReader sseReader = new java.io.BufferedReader(
                new java.io.InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8));
        String sseLine;
        while ((sseLine = sseReader.readLine()) != null) {
            if (stopFlag != null && stopFlag.get()) break;
            String payload = SseLine.payload(sseLine);
            if (payload == null) continue;
            if (SseLine.isDone(payload)) break;
            JSONObject chunk;
            try { chunk = new JSONObject(payload); } catch (Exception ignore) { continue; }

            JSONObject errObj = chunk.optJSONObject("error");
            if (errObj != null) throwIfDocStreamError(errObj);
            JSONArray chs = chunk.optJSONArray("choices");
            if (chs == null || chs.length() == 0) continue;
            JSONObject delta = chs.getJSONObject(0).optJSONObject("delta");
            if (delta == null) continue;
            String rd = AiClient.safeOptString(delta, "reasoning_content");
            if (rd.isEmpty()) rd = AiClient.safeOptString(delta, "reasoning");
            if (!rd.isEmpty()) { reasoningAll.append(rd); streamListener.onReasoningDelta(rd); }
            String cd = AiClient.safeOptString(delta, "content");
            if (!cd.isEmpty()) { contentAll.append(cd); streamListener.onContentDelta(cd); }
        }
        String content = contentAll.toString().trim();
        if (content.isEmpty()) throw new RuntimeException(AiResponseErrors.docEmpty());
        return content;
    }

    static void throwIfDocStreamError(JSONObject errObj) {
        String em = AiClient.safeOptString(errObj, "message");
        if (em.isEmpty()) em = errObj.toString();
        throw new RuntimeException(AiResponseErrors.upstreamErrorWithAdvice(em));
    }

}
