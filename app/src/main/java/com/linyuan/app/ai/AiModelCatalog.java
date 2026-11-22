package com.linyuan.app.ai;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 模型目录与可用性测试：第 330 轮从 AiClient 原样搬出的「模型列表 + 单模型试打」一整段。
 *
 * <p>fetchModelList 依次试 根/models、原样、以及把 /chat/completions 之类尾巴剥掉后的根，遇到 401/403 优先
 * 用它给提示；testModel 发一条 max_tokens=5 的「hi」判断地址/密钥/模型是否可用。两处的报错文案（401/403、
 * 网页冒充接口、404 路径、429 限流、连不上）就是用户在设置页看到的原文，不能改。
 *
 * <p>HTTP 小工具（endpointFor / readAll / safeSnippet / isBlank）仍留在 AiClient，这里以包内可见方式调用，
 * 不复制第二份实现。
 */
public final class AiModelCatalog {

    private AiModelCatalog() { }

    public static String testModel(String baseUrl, String apiKey, String model) {
        try {
            String base = AiClient.isBlank(baseUrl) ? "" : baseUrl.trim();
            if (base.isEmpty()) return "❌ 没填请求地址";
            while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
            String endpoint = AiClient.endpointFor(base, "/chat/completions");
            JSONObject body = new JSONObject();
            body.put("model", model);
            JSONArray msgs = new JSONArray();
            msgs.put(new JSONObject().put("role", "user").put("content", "hi"));
            body.put("messages", msgs);
            body.put("max_tokens", 5);
            body.put("stream", false);
            HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
            try {
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(20000);
                connection.setReadTimeout(45000);
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json");
                connection.setRequestProperty("Authorization", "Bearer " + (AiClient.isBlank(apiKey) ? "" : apiKey.trim()));
                OutputStream output = connection.getOutputStream();
                output.write(body.toString().getBytes(StandardCharsets.UTF_8));
                output.flush();
                output.close();
                int code = connection.getResponseCode();
                if (code == 200) return "✅ 可用";
                InputStream err = connection.getErrorStream();
                String t = err == null ? "" : AiClient.readAll(err);
                String snip = AiClient.safeSnippet(t);
                if (code == 429) return "⚠️ 限流（稍后重试）";
                return "❌ HTTP " + code + (snip.isEmpty() ? "" : " " + snip);
            } finally {
                connection.disconnect();
            }
        } catch (Exception e) {
            return "❌ " + e.getMessage();
        }
    }

    public static java.util.List<String> fetchModelList(String baseUrl, String apiKey) throws Exception {
        String base = normalizeModelBaseUrl(baseUrl);
        java.util.List<String> candidates = buildModelCandidates(base);

        String lastErr = "";
        int lastCode = 0;

        int authCode = 0;
        String authEndpoint = "";
        String authDetail = "";
        for (String endpoint : candidates) {
            EndpointOutcome outcome = fetchModelsFromEndpoint(endpoint, apiKey);
            if (outcome.models != null) return outcome.models;
            if (outcome.code != null) lastCode = outcome.code;
            if (outcome.err != null) lastErr = outcome.err;
            if (outcome.authCode != 0 && authCode == 0) {
                authCode = outcome.authCode;
                authEndpoint = outcome.authEndpoint;
                authDetail = outcome.authDetail;
            }
        }

        if (authCode != 0) return throwHint(authCode, authEndpoint, authDetail);
        return throwHint(lastCode, candidates.get(0), lastErr);
    }

    private static String normalizeModelBaseUrl(String baseUrl) {
        String base = AiClient.isBlank(baseUrl) ? "" : baseUrl.trim();
        if (base.isEmpty()) throw new RuntimeException("请先填请求地址");
        while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        return base;
    }

    private static java.util.List<String> buildModelCandidates(String base) {
        java.util.List<String> candidates = new java.util.ArrayList<>();
        candidates.add(AiClient.endpointFor(base, "/models"));
        String raw = base + "/models";
        if (!candidates.contains(raw)) candidates.add(raw);

        for (String tail : new String[]{"/chat/completions", "/completions", "/models"}) {
            if (base.endsWith(tail)) {
                String root = base.substring(0, base.length() - tail.length());
                if (root.isEmpty()) break;
                String fix = AiClient.endpointFor(root, "/models");
                if (!candidates.contains(fix)) candidates.add(fix);
                break;
            }
        }
        return candidates;
    }

    private static EndpointOutcome fetchModelsFromEndpoint(String endpoint, String apiKey) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(30000);
            connection.setReadTimeout(60000);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + (AiClient.isBlank(apiKey) ? "" : apiKey.trim()));
            int code = connection.getResponseCode();
            InputStream input = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String text = AiClient.readAll(input);
            return interpretModelResponse(endpoint, code, text);
        } catch (Exception e) {
            EndpointOutcome outcome = new EndpointOutcome();
            outcome.err = String.valueOf(e.getMessage());
            return outcome;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static EndpointOutcome interpretModelResponse(String endpoint, int code, String text) {
        EndpointOutcome outcome = new EndpointOutcome();
        if (code >= 400) {
            outcome.code = code;
            outcome.err = "HTTP " + code + " " + AiClient.safeSnippet(text);
            if (code == 401 || code == 403) {
                outcome.authCode = code;
                outcome.authEndpoint = endpoint;
                outcome.authDetail = text;
            }
            return outcome;
        }
        java.util.List<String> models = parseModelIds(text);
        if (models == null) {
            outcome.code = -1;
            outcome.err = "返回的不是接口数据（像是网页）";
            return outcome;
        }
        if (models.isEmpty()) {
            outcome.err = "接口没返回模型列表";
            return outcome;
        }
        outcome.models = models;
        return outcome;
    }

    private static java.util.List<String> parseModelIds(String text) {
        JSONObject root;
        try {
            root = new JSONObject(text);
        } catch (Exception notJson) {
            return null;
        }
        JSONArray data = root.optJSONArray("data");
        if (data == null) data = root.optJSONArray("models");
        java.util.List<String> out = new java.util.ArrayList<>();
        if (data != null) {
            for (int i = 0; i < data.length(); i++) {
                Object o = data.opt(i);
                String id = null;
                if (o instanceof JSONObject) {
                    id = ((JSONObject) o).optString("id", "");
                    if (id.isEmpty()) id = ((JSONObject) o).optString("name", "");
                } else if (o != null) {
                    id = String.valueOf(o);
                }
                if (id != null && !id.trim().isEmpty()) out.add(id.trim());
            }
        }
        java.util.Collections.sort(out);
        return out;
    }

    private static final class EndpointOutcome {
        private java.util.List<String> models;
        private Integer code;
        private String err;
        private int authCode;
        private String authEndpoint = "";
        private String authDetail = "";
    }

    private static java.util.List<String> throwHint(int code, String endpoint, String detail) {
        throw new RuntimeException(hintFor(code, endpoint, detail));
    }

    private static String hintFor(int code, String endpoint, String detail) {
        if (code == 401 || code == 403) {
            return "HTTP " + code + "：密钥无效或没权限。\n"
                    + "· 请确认 API Key 完整（不要带引号/空格）且该账号已开通\n"
                    + "· 地址： " + endpoint;
        }
        if (code == -1) {
            return "这个地址返回的是网页、不是接口数据。\n"
                    + "· 你填的多半是「控制台/网页版」地址，不是 API 地址\n"
                    + "· DeepSeek 官方 API 地址应填： https://api.deepseek.com/v1\n"
                    + "· 别填 chat.deepseek.com 或 platform.deepseek.com";
        }
        if (code == 404) {
            return "HTTP 404：地址路径不对。\n"
                    + "· 试过的地址： " + endpoint + "\n"
                    + "· 多数服务商要带 /v1，例如 https://api.deepseek.com/v1\n"
                    + "· 别把 /chat/completions 一起填进「请求地址」";
        }
        if (code == 429) {

            return "HTTP 429：被限流，或这个地址不是 API 接口。\n"
                    + "· 稍等再试；若一直这样，检查地址对不对\n"
                    + "· DeepSeek 官方应填： https://api.deepseek.com/v1";
        }
        if (code == 0) {
            return "连不上服务器：请检查网络/地址拼写。\n"
                    + "· 试过的地址： " + endpoint + "\n"
                    + "· " + detail;
        }
        return "HTTP " + code + " " + detail;
    }
}
