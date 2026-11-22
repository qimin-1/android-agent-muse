package com.linyuan.app.ai;

import com.linyuan.app.core.AppSettings;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import org.json.JSONObject;

/**
 * 抓网页：第 332 轮从 AiClient 原样搬出的整条抓取链（取字符窗口 / websearch 优先 / 自解析降级 / 重定向）。
 *
 * <p>抓取顺序：websearch 有 Key 先走远端抓取，失败记原因后降级到自解析；自解析只补协议、最多跟 4 跳
 * 重定向、正文最多读 4MB、编码按 Content-Type 猜且失败回落 UTF-8，优先抽 h1-3/p/li/blockquote，
 * 没有结构化段落退回全文，全空才报「页面没有可读文本」。
 *
 * <p>HTTP 小工具仍在 AiClient（包内可见），这里不复制第二份；LAST_FETCH_SOURCE 跟着链路走，
 * 供 UI 标注这一条结果来自 websearch 还是自解析。
 */
public final class AiWebFetch {

    public static final int FETCH_ONCE_CHARS = 6000;

    public static final int FETCH_MAX_CHARS = 20000;

    public static volatile String LAST_FETCH_SOURCE = "";

    private AiWebFetch() { }

    public static String fetchUrlText(AppSettings settings, String url) throws Exception {
        return fetchUrlText(settings, url, 0, 0);
    }

    public static String fetchUrlText(AppSettings settings, String url, int offset, int maxChars) throws Exception {
        String full = fetchUrlRaw(settings, url);
        int once = maxChars > 0 ? Math.min(FETCH_MAX_CHARS, maxChars) : FETCH_ONCE_CHARS;
        int total = full.length();

        if (offset >= total) {
            return "(offset=" + offset + " is past the end of the text (" + total + " characters in total); there is nothing to return."
                    + " Valid offsets are 0~" + Math.max(0, total - 1)
                    + "; to fetch from the beginning, set offset to 0.)";
        }
        int start = Math.max(0, offset);
        int end = Math.min(total, start + once);
        StringBuilder sb = new StringBuilder();
        sb.append("[Fetched characters ").append(start + 1).append("~").append(end).append(" of ")
          .append(total).append(" total]\n");
        sb.append(full, start, end);
        if (end < total) {
            sb.append("\n\n(").append(total - end).append(" characters not yet fetched. To continue, call fetch_url again ")
              .append("with the same url and offset=").append(end).append("; to jump straight to a certain part, estimate an offset by character count.)");
        } else {
            sb.append("\n\n(End of text reached.)");
        }
        return sb.toString();
    }

    private static String fetchUrlRaw(AppSettings settings, String url) throws Exception {
        if (settings != null && !AiClient.isBlank(settings.searchApiKey)) {
            try {
                String t = fetchViaWebsearch(settings, url);
                LAST_FETCH_SOURCE = "websearch";
                return t;
            } catch (Exception e) {
                android.util.Log.w("VC_SEARCH", "websearch 抓网页失败，降级自解析: " + e.getMessage());
                LAST_FETCH_SOURCE = "self(fallback): " + e.getMessage();
            }
        } else {
            LAST_FETCH_SOURCE = "self";
        }
        return fetchUrlText(settings, url, 0);
    }

    private static String fetchViaWebsearch(AppSettings settings, String url) throws Exception {
        if (AiClient.isBlank(url)) throw new RuntimeException("url 不能为空");
        String base = AiClient.isBlank(settings.searchBaseUrl) ? "" : settings.searchBaseUrl.trim();
        while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        JSONObject body = new JSONObject();
        body.put("url", url.trim());
        HttpURLConnection connection = (HttpURLConnection) new URL(base + "/v1/webfetch").openConnection();
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(settings.connectTimeout > 0 ? settings.connectTimeout : 20000);
            connection.setReadTimeout(settings.readTimeout > 0 ? settings.readTimeout : 90000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + settings.searchApiKey.trim());
            OutputStream output = connection.getOutputStream();
            output.write(body.toString().getBytes(StandardCharsets.UTF_8));
            output.flush();
            output.close();
            int code = connection.getResponseCode();
            InputStream input = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String responseText = AiClient.readAll(input);
            if (code >= 400) {
                throw new RuntimeException("HTTP " + code + " " + AiClient.safeSnippet(responseText));
            }
            JSONObject root = new JSONObject(responseText);
            String content = root.optString("content", "").trim();
            if (content.isEmpty()) throw new RuntimeException("抓取无正文");
            String title = root.optString("title", "").trim();
            String header = title.isEmpty() ? "" : "【" + title + "】\n";
            String full = header + content;

            return full;
        } finally {
            connection.disconnect();
        }
    }

    private static String fetchUrlText(AppSettings settings, String url, final int depth) throws Exception {
        String target = normalizeFetchUrl(url);
        HttpURLConnection connection = (HttpURLConnection) new URL(target).openConnection();
        try {
            configureFetchConnection(connection, settings);
            int code = connection.getResponseCode();
            if (isRedirectCode(code) && depth < 4) {
                String loc = connection.getHeaderField("Location");
                if (loc != null && !loc.isEmpty()) {
                    connection.disconnect();

                    String next = resolveRedirectTarget(target, loc);
                    return fetchUrlText(settings, next, depth + 1);
                }
            }
            if (code >= 400) {
                InputStream err = connection.getErrorStream();
                throw new RuntimeException("HTTP " + code + " " + (err == null ? "" : AiClient.safeSnippet(AiClient.readAll(err))));
            }
            String html = readFetchBody(connection);
            return extractReadableText(html);
        } finally {
            connection.disconnect();
        }
    }

    /** 空串直接报错；没写协议的补 https://。 */
    private static String normalizeFetchUrl(String url) {
        if (AiClient.isBlank(url)) throw new RuntimeException("url 不能为空");
        String target = url.trim();
        if (!target.startsWith("http://") && !target.startsWith("https://")) {
            target = "https://" + target;
        }
        return target;
    }

    /** GET + 超时兜底 + 跟随重定向 + 桌面 UA / 中文优先。 */
    private static void configureFetchConnection(HttpURLConnection connection, AppSettings settings) throws Exception {
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(settings.connectTimeout > 0 ? settings.connectTimeout : 20000);
        connection.setReadTimeout(settings.readTimeout > 0 ? settings.readTimeout : 30000);
        connection.setInstanceFollowRedirects(true);
        connection.setRequestProperty("User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36");
        connection.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9");
    }

    private static boolean isRedirectCode(int code) {
        return code == HttpURLConnection.HTTP_MOVED_PERM || code == HttpURLConnection.HTTP_MOVED_TEMP
                || code == HttpURLConnection.HTTP_SEE_OTHER || code == 307 || code == 308;
    }

    /** Location 是绝对地址就用它，否则相对当前地址解析。 */
    private static String resolveRedirectTarget(String target, String loc) throws Exception {
        return loc.startsWith("http") ? loc
                : new java.net.URL(new java.net.URL(target), loc).toString();
    }

    /** 最多读 4MB；编码优先取 Content-Type 的 charset，失败回退 UTF-8。 */
    private static String readFetchBody(HttpURLConnection connection) throws Exception {
        InputStream input = connection.getInputStream();
        byte[] raw = new byte[1024 * 1024];
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        int n;
        int total = 0;
        while ((n = input.read(raw)) != -1 && total < 4 * 1024 * 1024) {
            buffer.write(raw, 0, n);
            total += n;
        }
        String charset = "UTF-8";
        String contentType = connection.getHeaderField("Content-Type");
        if (contentType != null) {
            int ci = contentType.toLowerCase().indexOf("charset=");
            if (ci >= 0) {
                String cs = contentType.substring(ci + 8).trim().split(";")[0].trim();
                if (!cs.isEmpty() && cs.length() < 32) charset = cs;
            }
        }
        try {
            return new String(buffer.toByteArray(), charset);
        } catch (Exception e) {
            return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    /** 优先取 h1-3/p/li/blockquote 文本（标题用【】包），无结构化文本时退回全文；仍为空则报错。 */
    private static String extractReadableText(String html) {
        StringBuilder text = new StringBuilder();
        java.util.regex.Pattern tagPattern = java.util.regex.Pattern.compile(
                "(?is)<(h[1-3]|p|li|blockquote)[^>]*>(.*?)</\\1>");
        java.util.regex.Matcher m = tagPattern.matcher(html);
        while (m.find()) {
            String piece = AiClient.stripXmlTags(m.group(2));
            if (piece.length() < 2) continue;
            String tag = m.group(1).toLowerCase();
            if (tag.startsWith("h")) text.append("【").append(piece).append("】\n");
            else text.append(piece).append("\n");

            if (text.length() > FETCH_ONCE_CHARS * 4) break;
        }
        String result = text.toString().trim();
        if (result.isEmpty()) {
            String plain = AiClient.stripXmlTags(html);
            result = plain.length() > FETCH_ONCE_CHARS * 4 ? plain.substring(0, FETCH_ONCE_CHARS * 4) : plain;
        }
        if (result.isEmpty()) throw new RuntimeException("页面没有可读文本");
        return result;
    }
}
