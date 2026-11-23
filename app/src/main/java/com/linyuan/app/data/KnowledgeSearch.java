package com.linyuan.app.data;

import com.linyuan.app.core.AppSettings;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 知识库检索与注入：先关键词命中 8 条，再（非预览且开启向量时）按余弦相似度补最多 5 条、
 * 相似度须 ≥0.35；已命中的 id 记进 {@code seen} 供记忆侧去重。
 *
 * <p>只通过 {@link Host} 取库、设置、预览开关与 token 估算，不直接依赖 MainActivity。
 */
public final class KnowledgeSearch {

    public interface Host {
        AppDatabase db();

        AppSettings settings();

        boolean previewNoSideEffects();

        void markPreviewKnowledgeKeywordOnly();

        int estimateTokens(String text);
    }

    private final Host host;

    public KnowledgeSearch(Host host) {
        this.host = host;
    }

    public List<AppDatabase.KnowledgeItem> collect(String queryText, Set<Long> seen) {
        List<AppDatabase.KnowledgeItem> hits = new ArrayList<>();
        if (queryText != null && !queryText.trim().isEmpty()) {
            hits.addAll(host.db().searchKnowledgeLike(queryText.trim(), 8));
        }
        for (AppDatabase.KnowledgeItem k : hits) {
            seen.add(k.id);
        }

        float[] queryVec = null;

        if (host.previewNoSideEffects()) {
            host.markPreviewKnowledgeKeywordOnly();
        }
        AppSettings settings = host.settings();
        if (!host.previewNoSideEffects() && settings.memoryUseVector
                && queryText != null && !queryText.trim().isEmpty()) {
            try {
                queryVec = EmbeddingClient.embed(settings, queryText.trim());
            } catch (Exception e) {
                android.util.Log.w("VC_EMB", com.linyuan.app.core.EmbeddingLogText.knowledgeQueryVectorFailed(e.getMessage()));
            }
        }
        if (queryVec != null) {
            List<AppDatabase.KnowledgeItem> all = host.db().listKnowledgeWithEmbeddings(1000);
            List<AppDatabase.KnowledgeItem> scored = new ArrayList<>();
            for (AppDatabase.KnowledgeItem k : all) {
                if (k.embedding == null || seen.contains(k.id)) {
                    continue;
                }
                float[] v = EmbeddingClient.bytesToFloats(k.embedding);
                if (v != null) {
                    scored.add(k);
                }
            }
            final float[] qv2 = queryVec;
            scored.sort((a, b) -> {
                double sa = EmbeddingClient.cosineSimilarity(qv2, EmbeddingClient.bytesToFloats(a.embedding));
                double sb = EmbeddingClient.cosineSimilarity(qv2, EmbeddingClient.bytesToFloats(b.embedding));
                return Double.compare(sb, sa);
            });
            int n = Math.min(5, scored.size());
            for (int i = 0; i < n; i++) {
                AppDatabase.KnowledgeItem k = scored.get(i);
                double sim = EmbeddingClient.cosineSimilarity(qv2, EmbeddingClient.bytesToFloats(k.embedding));
                if (sim < 0.35d) {
                    continue;
                }
                hits.add(k);
                seen.add(k.id);
            }
        }
        return hits;
    }

    /** 按预算把命中拼成「[知识库 标题 #片号] 正文」；第一条无论多长都放进去。 */
    public void append(List<String> result, List<AppDatabase.KnowledgeItem> hits, int budget) {
        int used = 0;
        for (AppDatabase.KnowledgeItem k : hits) {
            int t = host.estimateTokens(k.chunk);
            if (used + t > budget && !result.isEmpty()) {
                break;
            }
            String head = k.title != null && !k.title.isEmpty()
                    ? k.title : com.linyuan.app.core.ImportStatusText.documentLabel();
            result.add(com.linyuan.app.core.ContextBlockText.knowledgeBlock(head, k.chunkIndex, k.chunk));
            used += t;
        }
    }
}