package com.linyuan.app.ai;

import android.content.Context;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** 思考风格的记忆体：内存 LRU + 磁盘回填（V3-020 从 ReasoningNegotiator 外提，键名与 TTL 不变）。 */
final class ReasoningStyleCache {

    private ReasoningStyleCache() { }

    static final class Entry {
        final ReasoningNegotiator.Style style;
        final int valueIndex;
        final long at;

        Entry(ReasoningNegotiator.Style s, int vi, long t) {
            style = s;
            valueIndex = vi;
            at = t;
        }

        boolean isFailure() {
            return style == null;
        }
    }

    private static final int CACHE_MAX = 64;

    private static final long FAIL_TTL_MS = 10 * 60 * 1000L;

    private static final Map<String, Entry> CACHE = Collections.synchronizedMap(
            new LinkedHashMap<String, ReasoningStyleCache.Entry>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(
                        Map.Entry<String, ReasoningStyleCache.Entry> e) {
                    return size() > CACHE_MAX;
                }
            });

    private static final String PREFS_NAME = "reasoning_negotiator";
    private static final String KEY_PREFIX = "style_";
    private static Context appCtx;

    private static final int CACHE_FORMAT_VERSION = 3;
    private static final String KEY_VERSION = "cache_format_version";

    static Entry get(String baseUrl, String model) {
        return CACHE.get(cacheKey(baseUrl, model));
    }

    static void init(Context ctx) {
        if (ctx == null) {
            return;
        }
        appCtx = ctx.getApplicationContext();
        migrateCacheIfNeeded();
        loadFromDisk();
    }

    private static void migrateCacheIfNeeded() {
        if (appCtx == null) {
            return;
        }
        try {
            android.content.SharedPreferences sp =
                    appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            int v = sp.getInt(KEY_VERSION, 1);
            if (v >= CACHE_FORMAT_VERSION) {
                return;
            }

            android.content.SharedPreferences.Editor ed = sp.edit();
            for (String k : sp.getAll().keySet()) {
                if (k != null && k.startsWith(KEY_PREFIX)) {
                    ed.remove(k);
                }
            }
            ed.putInt(KEY_VERSION, CACHE_FORMAT_VERSION).apply();
            android.util.Log.i("VC_REASON",
                    ReasoningText.cacheMigrated(v, CACHE_FORMAT_VERSION));
        } catch (Exception e) {
            android.util.Log.w("VC_REASON", ReasoningText.cacheMigrationFailed(e.getMessage()));
        }
    }

    private static String diskKey(String baseUrl, String model) {
        return KEY_PREFIX + Integer.toHexString(cacheKey(baseUrl, model).hashCode());
    }

    private static void loadFromDisk() {
        if (appCtx == null) {
            return;
        }
        try {
            android.content.SharedPreferences sp =
                    appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            int n = 0;
            for (Map.Entry<String, ?> e : sp.getAll().entrySet()) {
                String k = e.getKey();
                if (k == null || !k.startsWith(KEY_PREFIX)) {
                    continue;
                }

                String v = String.valueOf(e.getValue());
                String[] parts = v.split("\n", -1);
                if (parts.length != 4) {
                    continue;
                }
                int valueIndex;
                try {
                    valueIndex = Integer.parseInt(parts[3]);
                } catch (Exception ex) {
                    continue;
                }
                ReasoningNegotiator.Style s = styleById(parts[2]);
                if (s == null) {
                    continue;
                }
                CACHE.put(cacheKey(parts[0], parts[1]),
                        new Entry(s, valueIndex, System.currentTimeMillis()));
                ++n;
            }
            android.util.Log.i("VC_REASON", ReasoningText.cacheRestored(n));
        } catch (Exception ex) {
            android.util.Log.w("VC_REASON", ReasoningText.cacheRestoreFailed(ex.getMessage()));
        }
    }

    private static void saveToDisk(String baseUrl, String model,
                                   ReasoningNegotiator.Style style, int valueIndex) {
        if (appCtx == null || style == null) {
            return;
        }
        try {
            String raw = cacheKey(baseUrl, model);
            appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_PREFIX + Integer.toHexString(raw.hashCode()),
                            (baseUrl == null ? "" : baseUrl.trim()) + "\n"
                                    + (model == null ? "" : model.trim()) + "\n"
                                    + style.id + "\n" + valueIndex)
                    .apply();
        } catch (Exception ignored) {
            /* 落盘失败不影响本轮 */
        }
    }

    private static ReasoningNegotiator.Style styleById(String id) {
        for (ReasoningNegotiator.Style s : ReasoningNegotiator.CANDIDATES) {
            if (s != null && s.id != null && s.id.equals(id)) {
                return s;
            }
        }
        return null;
    }

    static String cacheKey(String baseUrl, String model) {
        return (baseUrl == null ? "" : baseUrl.trim()) + "|"
                + (model == null ? "" : model.trim());
    }

    static void remember(String baseUrl, String model,
                         ReasoningNegotiator.Style style, int valueIndex) {
        CACHE.put(cacheKey(baseUrl, model),
                new Entry(style, valueIndex, System.currentTimeMillis()));
        saveToDisk(baseUrl, model, style, valueIndex);
    }

    static void rememberFailure(String baseUrl, String model) {
        CACHE.put(cacheKey(baseUrl, model), new Entry(null, 0, System.currentTimeMillis()));
    }

    static void forget(String baseUrl, String model) {
        CACHE.remove(cacheKey(baseUrl, model));

        if (appCtx != null) {
            try {
                appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit().remove(diskKey(baseUrl, model)).apply();
            } catch (Exception ignored) {
                /* 删除失败不影响内存缓存 */
            }
        }
    }

    static void clearAll() {
        CACHE.clear();

        if (appCtx != null) {
            try {
                android.content.SharedPreferences sp =
                        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                android.content.SharedPreferences.Editor ed = sp.edit();
                for (String k : sp.getAll().keySet()) {
                    if (k != null && k.startsWith(KEY_PREFIX)) {
                        ed.remove(k);
                    }
                }
                ed.apply();
            } catch (Exception ignored) {
                /* 清盘失败不影响内存缓存 */
            }
        }
    }

    static boolean failureFresh(String baseUrl, String model) {
        Entry e = CACHE.get(cacheKey(baseUrl, model));
        return e != null && e.isFailure()
                && (System.currentTimeMillis() - e.at) < FAIL_TTL_MS;
    }

    static int indexOf(ReasoningNegotiator.Style s) {
        if (s == null) {
            return 0;
        }
        for (int i = 0; i < ReasoningNegotiator.CANDIDATES.length; i++) {
            if (ReasoningNegotiator.CANDIDATES[i] == s) {
                return i;
            }
        }
        return 0;
    }
}