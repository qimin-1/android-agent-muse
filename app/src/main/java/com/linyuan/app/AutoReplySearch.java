package com.linyuan.app;

import com.linyuan.app.auto.AutoReplyLog;
import com.linyuan.app.auto.AutoReplyText;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.data.EmbeddingClient;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

/**
 * 自动回复的记忆检索（关键词/向量四段 + 查询嵌入）（L-010 从 AutoReplyService 外提）。
 *
 * <p>纯静态：只读 AppDatabase，检索结果按调用方给的 JSONArray/seen 集合累加。
 */
final class AutoReplySearch {

    private static final String TAG = "VC_AUTOREPLY";

    private AutoReplySearch() { }

    /** 第二段：关键词搜知识库片段（最多 8 条，正文截 400 字）。 */
    static void searchKnowledgeKeyword(AppDatabase db, String q, JSONArray out,
                                               java.util.Set<String> seen) {
        try {
            List<AppDatabase.KnowledgeItem> kHits = db.searchKnowledgeLike(q, 8);
            for (AppDatabase.KnowledgeItem k : kHits) {
                String key = "k" + k.id;
                if (!seen.add(key)) continue;
                String txt = k.chunk == null ? "" : k.chunk.trim();
                if (txt.length() > 400) txt = txt.substring(0, 400) + "…";
                out.put(new JSONObject()
                        .put(AutoReplyText.sourceKey(), "knowledge base · " + (k.title == null ? "document" : k.title))
                        .put(AutoReplyText.contentKey(), txt));
            }
        } catch (Throwable t) {
            android.util.Log.w(TAG, AutoReplyLog.keywordKnowledgeFailed(t));
        }
    }

    /** 向量检索可用时把查询文本嵌入；不可用（开关关掉或 embedding 失败）返回 null。 */
    static float[] embedQuery(AppSettings st, String q) {
        float[] qv = null;
        if (st.memoryUseVector) {
            try {
                qv = EmbeddingClient.embed(st, q);
            } catch (Throwable t) {
                android.util.Log.w(TAG, AutoReplyLog.vectorUnavailable(t));
            }
        }
        return qv;
    }

    /** 第三段：向量搜记忆（余弦 ≥ 0.35，最多 limit 条）。 */
    static void searchMemoryVector(AppDatabase db, final float[] query, int limit, JSONArray out,
                                           java.util.Set<String> seen) {
        try {
            List<AppDatabase.MemoryItem> all = db.listAllMemoriesWithEmbeddings(2000);
            List<AppDatabase.MemoryItem> scored = new java.util.ArrayList<>();
            for (AppDatabase.MemoryItem m : all) {
                if (m.embedding == null) continue;
                scored.add(m);
            }
            scored.sort((a, b) -> {
                double sa = EmbeddingClient.cosineSimilarity(query, EmbeddingClient.bytesToFloats(a.embedding));
                double sb = EmbeddingClient.cosineSimilarity(query, EmbeddingClient.bytesToFloats(b.embedding));
                return Double.compare(sb, sa);
            });
            int n = Math.min(limit, scored.size());
            for (int i = 0; i < n; i++) {
                AppDatabase.MemoryItem m = scored.get(i);
                String key = "m" + m.id;
                if (seen.contains(key)) continue;
                double sim = EmbeddingClient.cosineSimilarity(query, EmbeddingClient.bytesToFloats(m.embedding));

                if (sim < 0.35d) continue;
                seen.add(key);
                out.put(new JSONObject()
                        .put(AutoReplyText.sourceKey(), "memory · " + AutoReplyService.storeLabel(m.store) + " (relevance "
                                + String.format(java.util.Locale.CHINA, "%.2f", sim) + ")")
                        .put(AutoReplyText.contentKey(), m.content));
            }
        } catch (Throwable t) {
            android.util.Log.w(TAG, AutoReplyLog.vectorMemoryFailed(t));
        }
    }

    /** 第四段：向量搜知识库片段（余弦 ≥ 0.35，最多 5 条）。 */
    static void searchKnowledgeVector(AppDatabase db, final float[] query, JSONArray out,
                                              java.util.Set<String> seen) {
        try {
            List<AppDatabase.KnowledgeItem> all = db.listKnowledgeWithEmbeddings(1000);
            List<AppDatabase.KnowledgeItem> scored = new java.util.ArrayList<>();
            for (AppDatabase.KnowledgeItem k : all) {
                if (k.embedding == null) continue;
                scored.add(k);
            }
            scored.sort((a, b) -> {
                double sa = EmbeddingClient.cosineSimilarity(query, EmbeddingClient.bytesToFloats(a.embedding));
                double sb = EmbeddingClient.cosineSimilarity(query, EmbeddingClient.bytesToFloats(b.embedding));
                return Double.compare(sb, sa);
            });
            int n = Math.min(5, scored.size());
            for (int i = 0; i < n; i++) {
                AppDatabase.KnowledgeItem k = scored.get(i);
                String key = "k" + k.id;
                if (seen.contains(key)) continue;
                double sim = EmbeddingClient.cosineSimilarity(query, EmbeddingClient.bytesToFloats(k.embedding));
                if (sim < 0.35d) continue;
                seen.add(key);
                String txt = k.chunk == null ? "" : k.chunk.trim();
                if (txt.length() > 400) txt = txt.substring(0, 400) + "…";
                out.put(new JSONObject()
                        .put(AutoReplyText.sourceKey(), "knowledge base · " + (k.title == null ? "document" : k.title)
                                + " (relevance " + String.format(java.util.Locale.CHINA, "%.2f", sim) + ")")
                        .put(AutoReplyText.contentKey(), txt));
            }
        } catch (Throwable t) {
            android.util.Log.w(TAG, AutoReplyLog.vectorKnowledgeFailed(t));
        }
    }
}
