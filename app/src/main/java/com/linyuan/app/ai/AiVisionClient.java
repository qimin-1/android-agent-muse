package com.linyuan.app.ai;

import com.linyuan.app.core.AppSettings;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 图片识别：第 331 轮从 AiClient 原样搬出的视觉三件套（请求体 / POST / 应解析）加图片压缩编码。
 *
 * <p>fileToBase64Jpeg 按最长边做 2 的幂次采样再缩放，压 JPEG 后转 Base64；失败记 VC_IMG 并返回 null。
 * describeImage 走独立的视觉 Key/地址（默认 https://dashscope.aliyuncs.com/compatible-mode/v1），默认模型 shijue，max_tokens 1000，
 * 非流式；接口缺 choices / 缺 message / 空正文分别报错——这些就是设置页「测试识图」看到的原文。
 *
 * <p>HTTP 小工具仍在 AiClient（包内可见），这里不复制第二份。
 */
public final class AiVisionClient {

    private AiVisionClient() { }

    public static String fileToBase64Jpeg(String path, int maxSide, int quality) {
        android.graphics.Bitmap bmp = null, scaled = null;
        try {
            android.graphics.BitmapFactory.Options probe = new android.graphics.BitmapFactory.Options();
            probe.inJustDecodeBounds = true;
            android.graphics.BitmapFactory.decodeFile(path, probe);
            if (probe.outWidth <= 0 || probe.outHeight <= 0) return null;
            int sample = 1;
            while (probe.outWidth / (sample * 2) >= maxSide || probe.outHeight / (sample * 2) >= maxSide) {
                sample *= 2;
            }
            android.graphics.BitmapFactory.Options opts = new android.graphics.BitmapFactory.Options();
            opts.inSampleSize = sample;
            bmp = android.graphics.BitmapFactory.decodeFile(path, opts);
            if (bmp == null) return null;
            scaled = bmp;
            int w = bmp.getWidth(), h = bmp.getHeight();
            if (w > maxSide || h > maxSide) {
                float k = Math.min((float) maxSide / w, (float) maxSide / h);
                scaled = android.graphics.Bitmap.createScaledBitmap(bmp,
                        Math.max(1, (int) (w * k)), Math.max(1, (int) (h * k)), true);
            }
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality, out);
            return java.util.Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (Throwable t) {
            android.util.Log.w("VC_IMG", "fileToBase64Jpeg 失败: " + t);
            return null;
        } finally {
            try { if (scaled != null && scaled != bmp) scaled.recycle(); } catch (Throwable ignored) { }
            try { if (bmp != null) bmp.recycle(); } catch (Throwable ignored) { }
        }
    }

    public static String describeImage(AppSettings settings, String base64Png, String userPrompt) throws Exception {
        if (settings == null || AiClient.isBlank(settings.visionApiKey)) {
            throw new RuntimeException("没有配置图片识别 API Key，请在设置页填写");
        }
        String base = AiClient.isBlank(settings.visionBaseUrl) ? "https://dashscope.aliyuncs.com/compatible-mode/v1" : settings.visionBaseUrl.trim();
        String endpoint = AiClient.endpointFor(base, "/chat/completions");

        JSONObject body = buildVisionBody(settings, base64Png, userPrompt);

        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        try {
            postVisionRequest(connection, settings, body);

            int code = connection.getResponseCode();
            InputStream input = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String responseText = AiClient.readAll(input);
            if (code >= 400) {
                throw new RuntimeException("HTTP " + code + " " + AiClient.safeSnippet(responseText));
            }
            return parseVisionResponse(responseText);
        } finally {
            connection.disconnect();
        }
    }

    /** 单图请求体：默认中文描述提示词、PNG data URL、模型默认 shijue、max_tokens 1000、非流式。 */
    static JSONObject buildVisionBody(AppSettings settings, String base64Png, String userPrompt) throws Exception {
        String prompt = AiClient.isBlank(userPrompt)
                ? "Describe the contents of this image in detail. Answer in Chinese."
                : userPrompt.trim();

        JSONArray contentArr = new JSONArray();
        contentArr.put(new JSONObject().put("type", "text").put("text", prompt));
        JSONObject imageUrl = new JSONObject().put("url", "data:image/png;base64," + base64Png);
        contentArr.put(new JSONObject().put("type", "image_url").put("image_url", imageUrl));

        JSONArray messages = new JSONArray();
        messages.put(new JSONObject().put("role", "user").put("content", contentArr));

        JSONObject body = new JSONObject();
        body.put("model", AiClient.isBlank(settings.visionModel) ? "shijue" : settings.visionModel.trim());
        body.put("messages", messages);
        body.put("stream", false);
        body.put("max_tokens", 1000);
        return body;
    }

    /** 视觉请求：POST、连接 60s / 读 120s 兜底、Bearer 用视觉 Key。 */
    private static void postVisionRequest(HttpURLConnection connection, AppSettings settings, JSONObject body) throws Exception {
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(settings.connectTimeout > 0 ? settings.connectTimeout : 60000);
        connection.setReadTimeout(settings.readTimeout > 0 ? settings.readTimeout : 120000);
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setRequestProperty("Authorization", "Bearer " + settings.visionApiKey.trim());

        OutputStream output = connection.getOutputStream();
        output.write(body.toString().getBytes(StandardCharsets.UTF_8));
        output.flush();
        output.close();
    }

    /** 取 choices[0].message.content；缺 choices / 缺 message / 空正文分别报错。 */
    static String parseVisionResponse(String responseText) throws Exception {
        JSONObject root = new JSONObject(responseText);
        JSONArray choices = root.optJSONArray("choices");
        if (choices == null || choices.length() == 0) {
            throw new RuntimeException("图片识别接口没有返回 choices");
        }
        JSONObject message = choices.getJSONObject(0).optJSONObject("message");
        if (message == null) {
            throw new RuntimeException("图片识别接口没有返回 message");
        }
        String text = AiClient.safeOptString(message, "content").trim();
        if (text.isEmpty()) {
            throw new RuntimeException("图片识别接口返回了空内容");
        }
        return text;
    }
}
