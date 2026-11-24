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
 * 联网搜索：第 333 轮从 AiClient 原样搬出的搜索池、限速器与两条出口（websearch 号池 / 自定义 API 或 Bing RSS）。
 *
 * <p>搜索顺序：设置里填了自定义搜索地址就直连；否则池子非空或配了 websearch Key 就走号池（每把 Key 冷却，
 * 轮询选最早可用的），失败降级 Bing RSS；结果来源写进 LAST_SEARCH_SOURCE 供 UI 标注。池空且没 Key 时
 * 直接走 Bing RSS，不再像旧条件那样把全新安装的机器卡死。
 *
 * <p>HTTP 小工具仍在 AiClient（包内可见），这里不复制第二份。
 */
public final class AiWebSearch {

    public static volatile long searchMinGapMs = 2500;
    public static volatile int searchPerMinute = 20;
    private static final java.util.concurrent.atomic.AtomicLong lastNetCallAt =
            new java.util.concurrent.atomic.AtomicLong(0);
    private static final java.util.concurrent.atomic.AtomicLong minuteWindowStart =
            new java.util.concurrent.atomic.AtomicLong(0);
    private static final java.util.concurrent.atomic.AtomicInteger minuteCount =
            new java.util.concurrent.atomic.AtomicInteger(0);

    public static final class PoolKey {
        public final String baseUrl;
        public final String apiKey;
        public PoolKey(String baseUrl, String apiKey) {
            this.baseUrl = baseUrl;
            this.apiKey = apiKey;
        }
        @Override public String toString() { return baseUrl + "|" + AiClient.maskKey(apiKey); }
    }

    private static final java.util.List<PoolKey> searchPool = new java.util.concurrent.CopyOnWriteArrayList<>();

    private static final java.util.Map<String, Long> poolLastUsedAt = new java.util.concurrent.ConcurrentHashMap<>();

    private static final java.util.concurrent.atomic.AtomicInteger poolCursor =
            new java.util.concurrent.atomic.AtomicInteger(0);

    public static volatile long poolCooldownMs = 10000;

    public static void refreshSearchPool(AppSettings settings) {
        searchPool.clear();
        if (settings == null) return;
        poolCooldownMs = Math.max(0, settings.searchPoolCooldownSec) * 1000L;

        StringBuilder poolText = new StringBuilder();
        java.util.Set<String> seenKeys = new java.util.HashSet<>();
        int userCount = appendUserSearchKeys(poolText, seenKeys, settings.searchKeyPool);
        int added = appendBuiltinSearchKeys(poolText, seenKeys);
        logSearchPoolSources(userCount, added, seenKeys.size());
        String raw = poolText.toString();
        if (raw.trim().isEmpty()) return;
        loadSearchPoolEntries(raw, defaultSearchBase(settings.searchBaseUrl));
    }

    private static int appendUserSearchKeys(StringBuilder poolText, java.util.Set<String> seenKeys, String userRaw) {
        int before = seenKeys.size();
        if (userRaw != null && !userRaw.trim().isEmpty()) {
            for (String line : userRaw.split("\n")) {
                String t = line.trim();
                if (t.isEmpty() || t.startsWith("#")) continue;
                String key = t.contains("|") ? t.substring(t.indexOf('|') + 1).trim() : t;
                if (!key.isEmpty() && seenKeys.add(key)) {
                    if (poolText.length() > 0) poolText.append("\n");
                    poolText.append(t);
                }
            }
        }
        return seenKeys.size() - before;
    }

    private static int appendBuiltinSearchKeys(StringBuilder poolText, java.util.Set<String> seenKeys) {
        int added = 0;
        for (String builtin : AppSettings.BUILTIN_SEARCH_KEY_POOL) {
            String t = builtin.trim();
            if (t.isEmpty()) continue;
            String key = t.contains("|") ? t.substring(t.indexOf('|') + 1).trim() : t;
            if (key.isEmpty() || !seenKeys.add(key)) continue;
            if (poolText.length() > 0) poolText.append("\n");
            poolText.append(t);
            added++;
        }
        return added;
    }

    private static void logSearchPoolSources(int userCount, int added, int total) {
        if (userCount > 0) {
            android.util.Log.i("VC_SEARCH", AiWebSearchText.poolSources(userCount, added, total));
        } else {
            android.util.Log.i("VC_SEARCH", AiWebSearchText.poolFallback(AppSettings.BUILTIN_SEARCH_KEY_POOL.length));
        }
    }

    private static String defaultSearchBase(String configured) {
        String defBase = AiClient.isBlank(configured) ? "" : configured.trim();
        while (defBase.endsWith("/")) defBase = defBase.substring(0, defBase.length() - 1);
        return defBase;
    }

    private static void loadSearchPoolEntries(String raw, final String defBase) {
        for (String line : raw.split("\n")) {
            String s = line.trim();
            if (s.isEmpty() || s.startsWith("#")) continue;
            String base = defBase, key;
            int bar = s.indexOf('|');
            if (bar > 0) {
                base = s.substring(0, bar).trim();
                key = s.substring(bar + 1).trim();
                while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
            } else {
                key = s;
            }
            if (!key.isEmpty()) searchPool.add(new PoolKey(base, key));
        }
        android.util.Log.i("VC_SEARCH", AiWebSearchText.poolLoaded(searchPool.size(), poolCooldownMs / 1000));
    }

    public static int searchPoolSize() { return searchPool.size(); }

    private static PoolKey nextPoolKey() {
        int n = searchPool.size();
        if (n == 0) return null;
        long now = System.currentTimeMillis();
        int start = Math.floorMod(poolCursor.getAndIncrement(), n);
        PoolKey earliest = null;
        long earliestAt = Long.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            PoolKey k = searchPool.get((start + i) % n);
            Long last = poolLastUsedAt.get(k.apiKey);
            long usedAt = last == null ? 0L : last;
            if (now - usedAt >= poolCooldownMs) {
                poolLastUsedAt.put(k.apiKey, now);
                return k;
            }
            if (usedAt < earliestAt) {
                earliestAt = usedAt;
                earliest = k;
            }
        }

        if (earliest != null) poolLastUsedAt.put(earliest.apiKey, now);
        return earliest;
    }

    public static int poolReadyCount() {
        long now = System.currentTimeMillis();
        int n = 0;
        for (PoolKey k : searchPool) {
            Long last = poolLastUsedAt.get(k.apiKey);
            if (last == null || now - last >= poolCooldownMs) n++;
        }
        return n;
    }

    public static <T> T withSearchLimit(java.util.function.Supplier<T> task,
                                        java.util.concurrent.atomic.AtomicBoolean stopFlag) throws Exception {
        long now = System.currentTimeMillis();

        boolean poolActive = !searchPool.isEmpty();
        boolean gapDisabled = searchMinGapMs <= 0L;
        boolean minuteDisabled = searchPerMinute <= 0;
        if (!poolActive && !gapDisabled) {

            long last = lastNetCallAt.get();
            long wait = searchMinGapMs - (now - last);
            while (wait > 0) {
                if (stopFlag != null && stopFlag.get()) return null;
                Thread.sleep(Math.min(wait, 300));
                now = System.currentTimeMillis();
                wait = searchMinGapMs - (now - lastNetCallAt.get());
            }
        }
        if (!poolActive && !minuteDisabled) {

            long winStart = minuteWindowStart.get();
            if (now - winStart >= 60000) {
                minuteWindowStart.set(now);
                minuteCount.set(0);
            }
            if (minuteCount.get() >= searchPerMinute) {
                long sleepMs = 60000 - (now - minuteWindowStart.get()) + 200;
                while (sleepMs > 0) {
                    if (stopFlag != null && stopFlag.get()) return null;
                    Thread.sleep(Math.min(sleepMs, 500));
                    sleepMs -= 500;
                }
                minuteWindowStart.set(System.currentTimeMillis());
                minuteCount.set(0);
            }
        }
        lastNetCallAt.set(System.currentTimeMillis());
        minuteCount.incrementAndGet();
        return task.get();
    }

    public static JSONArray searchWebPublic(AppSettings settings, String query) throws Exception {
        return searchWeb(settings, query, null);
    }

    public static JSONArray searchWebPublic(AppSettings settings, String query, String freshness) throws Exception {
        return searchWeb(settings, query, freshness);
    }

    private static JSONArray searchWeb(AppSettings settings, String query, String freshness) throws Exception {
        if (!AiClient.isBlank(settings.webSearchApiUrl)) {
            LAST_SEARCH_SOURCE = "custom";
            return searchViaApi(settings, query);
        }

        // 内置搜索池本身就可用（13 把内置 key），旧条件"只有配了用户 key 才走 websearch"会让
        // 全新安装的机器（searchKeyPool/searchApiKey 都空）直接掉到 Bing RSS —— 2026-10-13 新机实测搜不了。
        // 池子非空就走 websearch，失败照旧降级 Bing。
        if (!AiClient.isBlank(settings.searchApiKey) || searchPoolSize() > 0) {
            try {
                JSONArray r = searchViaWebsearch(settings, query, freshness);
                LAST_SEARCH_SOURCE = "websearch";
                return r;
            } catch (Exception e) {
                android.util.Log.w("VC_SEARCH", AiWebSearchText.fallbackLog("websearch", e.getMessage()));
                LAST_SEARCH_SOURCE = "bing(fallback): " + e.getMessage();
            }
        } else {
            LAST_SEARCH_SOURCE = "bing";
        }
        return searchViaBingRss(settings, query);
    }

    public static volatile String LAST_SEARCH_SOURCE = "";

    private static JSONArray searchViaWebsearch(AppSettings settings, String query, String freshness) throws Exception {

        SearchTarget target = pickSearchTarget(settings);
        String endpoint = target.base + "/v1/search";
        JSONObject body = buildSearchBody(settings, query, freshness);

        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        try {
            postSearchBody(connection, settings, target.key, body);
            int code = connection.getResponseCode();
            InputStream input = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String responseText = AiClient.readAll(input);
            if (code >= 400) {
                throw new RuntimeException("HTTP " + code + " " + AiClient.safeSnippet(responseText));
            }
            return parseSearchResults(responseText);
        } finally {
            connection.disconnect();
        }
    }

    /** 搜索出口：优先号池，池空则回落设置里的地址与 Key（去掉尾部斜杠）。 */
    private static SearchTarget pickSearchTarget(AppSettings settings) {
        PoolKey picked = nextPoolKey();
        String base;
        String key;
        if (picked != null) {
            base = picked.baseUrl;
            key = picked.apiKey;
            LAST_SEARCH_SOURCE = AiWebSearchText.poolSource(poolReadyCount(), searchPool.size());
        } else {
            base = AiClient.isBlank(settings.searchBaseUrl) ? "" : settings.searchBaseUrl.trim();
            while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
            key = settings.searchApiKey;
        }
        return new SearchTarget(base, key);
    }

    /** 请求体：query / count（默认 8）/ 可选 freshness（调用方优先，其次设置）。 */
    private static JSONObject buildSearchBody(AppSettings settings, String query, String freshness) throws Exception {
        JSONObject body = new JSONObject();
        body.put("query", query);
        body.put("count", settings.searchCount > 0 ? settings.searchCount : 8);

        String fresh = normalizeFreshness(
                !AiClient.isBlank(freshness) ? freshness.trim() : (AiClient.isBlank(settings.searchFreshness) ? "" : settings.searchFreshness.trim()));
        if (!fresh.isEmpty()) {
            body.put("freshness", fresh);
        }
        return body;
    }

    /** POST + 60s 读超时 + Bearer；请求体 UTF-8 写完即关。 */
    private static void postSearchBody(HttpURLConnection connection, AppSettings settings, String key,
                                       JSONObject body) throws Exception {
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(settings.connectTimeout > 0 ? settings.connectTimeout : 20000);
        connection.setReadTimeout(settings.readTimeout > 0 ? settings.readTimeout : 60000);
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setRequestProperty("Authorization", "Bearer " + (key == null ? "" : key.trim()));
        OutputStream output = connection.getOutputStream();
        output.write(body.toString().getBytes(StandardCharsets.UTF_8));
        output.flush();
        output.close();
    }

    /** 结果映射：title/url/snippet + 六种日期字段取第一个非空；全空视为无结果。 */
    private static JSONArray parseSearchResults(String responseText) throws Exception {
        JSONObject root = new JSONObject(responseText);
        JSONArray results = root.optJSONArray("results");
        JSONArray out = new JSONArray();
        if (results != null) {
            for (int i = 0; i < results.length(); i++) {
                JSONObject r = results.optJSONObject(i);
                if (r == null) continue;
                JSONObject item = new JSONObject();
                item.put("title", r.optString("title", ""));
                item.put("url", r.optString("url", ""));
                item.put("snippet", r.optString("snippet", ""));

                item.put("date", firstNonBlank(
                        r.optString("date", ""), r.optString("datePublished", ""),
                        r.optString("published_at", ""), r.optString("publishedTime", ""),
                        r.optString("publish_date", ""), r.optString("dateLastCrawled", "")));
                out.put(item);
            }
        }
        if (out.length() == 0) throw new RuntimeException(AiWebSearchText.noResults());
        return out;
    }

    /** 一次搜索的出口地址与 Key。 */
    private static final class SearchTarget {
        final String base;
        final String key;

        SearchTarget(String base, String key) {
            this.base = base;
            this.key = key;
        }
    }

    private static JSONArray searchViaBingRss(AppSettings settings, String query) throws Exception {

        String url = "https://www.bing.com/search?q=" + java.net.URLEncoder.encode(query, "UTF-8")
                + "&format=rss&setlang=zh-CN&cc=CN&count=12";
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        try {
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(settings.connectTimeout > 0 ? settings.connectTimeout : 20000);
            connection.setReadTimeout(settings.readTimeout > 0 ? settings.readTimeout : 30000);
            connection.setRequestProperty("User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36");
            connection.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9");
            int code = connection.getResponseCode();
            InputStream input = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String xml = AiClient.readAll(input);
            if (code >= 400) {
                throw new RuntimeException("HTTP " + code + " " + AiClient.safeSnippet(xml));
            }
            return parseBingRss(xml, 8);
        } finally {
            connection.disconnect();
        }
    }

    private static JSONArray searchViaApi(AppSettings settings, String query) throws Exception {
        String base = settings.webSearchApiUrl.trim();
        String endpoint = base.endsWith("/chat/completions") ? base
                : (base.endsWith("/v1") ? base + "/chat/completions" : base + "/v1/chat/completions");
        JSONObject body = new JSONObject();
        body.put("model", "search");
        JSONArray msgs = new JSONArray();
        msgs.put(new JSONObject().put("role", "user").put("content", query));
        body.put("messages", msgs);
        body.put("stream", false);
        body.put("max_tokens", 110000);
        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(settings.connectTimeout > 0 ? settings.connectTimeout : 20000);
            connection.setReadTimeout(settings.readTimeout > 0 ? settings.readTimeout : 60000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Authorization", "Bearer " + AiClient.chatKey(settings).trim());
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
            JSONArray choices = root.optJSONArray("choices");
            if (choices != null && choices.length() > 0) {
                JSONObject choice = choices.optJSONObject(0);
                if (choice != null) {

                    JSONObject msgObj = choice.optJSONObject("message");
                    String snippet = msgObj == null ? "" : AiClient.safeOptString(msgObj, "content");
                    if (snippet.isEmpty()) snippet = AiClient.safeOptString(choice, "content");
                    if (snippet.isEmpty()) snippet = responseText;
                    JSONArray arr = new JSONArray();
                    arr.put(new JSONObject().put("title", AiWebSearchText.apiResultTitle()).put("url", "")
                            .put("snippet", snippet));
                    return arr;
                }
            }
            throw new RuntimeException(AiWebSearchText.apiEmpty());
        } finally {
            connection.disconnect();
        }
    }

    private static JSONArray parseBingRss(String xml, int max) {
        JSONArray results = new JSONArray();
        try {
            for (RssFeed.Item it : RssFeed.parse(xml, max)) {
                results.put(new JSONObject().put("title", it.title)
                        .put("url", it.url).put("snippet", it.snippet).put("date", it.date));
            }
        } catch (Exception ignored) { }
        return results;
    }

    private static String firstNonBlank(String... candidates) {
        if (candidates == null) return "";
        for (String c : candidates) {
            if (c != null && !c.trim().isEmpty()) return c.trim();
        }
        return "";
    }

    public static String normalizeFreshness(String fresh) {
        if (fresh == null) return "";
        String f = fresh.trim();
        if (f.isEmpty()) return "";
        String low = f.toLowerCase(java.util.Locale.ROOT);
        if ("nolimit".equals(low) || "none".equals(low) || "all".equals(low)
                || AiWebSearchText.isUnlimited(f)) return "";

        if (f.matches("^[dmyDMy]\\d{1,2}$")) return low;

        if ("oneday".equals(low) || "1d".equals(low) || "day".equals(low)) return "d1";
        if ("oneweek".equals(low) || "1w".equals(low) || "week".equals(low)) return "d7";
        if ("onemonth".equals(low) || "1m".equals(low) || "month".equals(low)) return "m1";
        if ("oneyear".equals(low) || "1y".equals(low) || "year".equals(low)) return "y1";

        if (AiWebSearchText.isToday(f)) return "d1";
        if (AiWebSearchText.isThisWeek(f)) return "d7";
        if (AiWebSearchText.isThisMonth(f)) return "m1";
        if (AiWebSearchText.isThisYear(f)) return "y1";

        return "";
    }
}
