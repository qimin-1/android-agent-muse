package com.linyuan.app;

import com.linyuan.app.auto.AutoReplyLog;
import com.linyuan.app.auto.AutoReplyPrompts;
import com.linyuan.app.auto.AutoReplyText;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;
import java.util.Set;

/** 自动回复侧的只读记忆检索（V3-018 从 AutoReplyService 外提，查询与打分逐字不变）。 */
final class AutoReplyMemorySearch {

    private static final String TAG = "VC_AUTOREPLY";

    private AutoReplyMemorySearch() { }

    static String forTest(android.content.Context ctx, String q, int limit) {
        return search(ctx, q, limit);
    }

    static String search(android.content.Context ctx, String q0, int limit0) {
        String q = q0 == null ? "" : q0.trim();
        if (q.isEmpty()) {
            return err("query must not be empty (use a person name / matter / keywords)");
        }
        int limit = clampLimit(limit0);

        AppDatabase db = null;
        try {
            db = new AppDatabase(ctx);
            AppSettings st = AutoReplyHeadless.load(ctx);
            JSONArray out = new JSONArray();
            Set<String> seen = new java.util.HashSet<>();
            String vecNote = runQueries(st, db, q, limit, out, seen);

            if (out.length() > limit) {
                JSONArray trimmed = new JSONArray();
                for (int i = 0; i < limit; i++) {
                    trimmed.put(out.opt(i));
                }
                out = trimmed;
            }

            return new JSONObject()
                    .put("success", true)
                    .put("count", out.length())
                    .put("results", out)
                    .put("note", out.length() == 0
                            ? AutoReplyPrompts.noMemoryNote(vecNote)
                            : AutoReplyPrompts.resultsNote(vecNote))
                    .toString();
        } catch (Throwable t) {
            android.util.Log.w(TAG, AutoReplyLog.searchMemoryFailed(t));
            return err("Search failed: " + t.getMessage());
        } finally {
            if (db != null) {
                try {
                    db.close();
                } catch (Throwable ignored) {
                    // 关闭失败不影响结果
                }
            }
        }
    }

    private static int clampLimit(int limit) {
        int n = limit;
        if (n < 1) {
            n = 1;
        }
        if (n > 40) {
            n = 40;
        }
        return n;
    }

    /** 关键词两路 + 向量两路；返回注脚用的向量状态文案。 */
    private static String runQueries(AppSettings st, AppDatabase db, String q, int limit,
                                     JSONArray out, Set<String> seen) {
        searchMemoryKeyword(db, q, limit, out, seen);
        AutoReplySearch.searchKnowledgeKeyword(db, q, out, seen);

        float[] qv = AutoReplySearch.embedQuery(st, q);
        if (qv == null) {
            return st.memoryUseVector
                    ? AutoReplyPrompts.noVectorThisTime()
                    : AutoReplyPrompts.vectorOff();
        }
        final float[] query = qv;
        AutoReplySearch.searchMemoryVector(db, query, limit, out, seen);
        AutoReplySearch.searchKnowledgeVector(db, query, out, seen);
        return AutoReplyPrompts.keywordAndVector();
    }

    /** 第一段：关键词搜记忆。 */
    private static void searchMemoryKeyword(AppDatabase db, String q, int limit, JSONArray out,
                                            Set<String> seen) {
        try {
            List<AppDatabase.MemoryItem> memHits = db.listMemoriesFiltered(q, false, null, limit);
            for (AppDatabase.MemoryItem m : memHits) {
                String key = "m" + m.id;
                if (!seen.add(key)) {
                    continue;
                }
                out.put(new JSONObject()
                        .put(AutoReplyText.sourceKey(), "memory · " + storeLabel(m.store))
                        .put(AutoReplyText.contentKey(), m.content));
            }
        } catch (Throwable t) {
            android.util.Log.w(TAG, AutoReplyLog.keywordMemoryFailed(t));
        }
    }

    static String storeLabel(String store) {
        if ("self".equals(store)) {
            return "self notes";
        }
        if ("memory".equals(store) || store == null) {
            return "long-term memory";
        }
        return store;
    }

    private static String err(String msg) {
        try {
            return new JSONObject().put("success", false).put("error", msg).toString();
        } catch (Exception e) {
            return "{\"success\":false}";
        }
    }
}