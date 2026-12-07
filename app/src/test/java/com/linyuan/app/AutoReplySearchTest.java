package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.data.EmbeddingClient;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.HashSet;
import java.util.Set;

/**
 * 自动回复检索的四段（AutoReplySearch，0% → 实测）。
 *
 * <p>两段关键词、两段向量，共同约定：来源必须写清是哪一类（知识库 / 记忆）、正文超过 400 字要截断、
 * 同一 id 只出现一次（`seen` 去重）、向量相似度低于 0.35 的不许进结果。查询嵌入这一步单独测
 * 「向量开关关掉时直接返回 null、不发请求」。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AutoReplySearchTest {

    private AppDatabase db;

    @Before
    public void setUp() {
        db = new AppDatabase(RuntimeEnvironment.getApplication());
    }

    @Test
    public void knowledgeKeywordHitCarriesTitleAndTruncates() throws Exception {
        String longChunk = "退款".repeat(250);          // 500 字
        long id = db.insertKnowledgeChunk("产品手册", longChunk, "doc", 0, null);
        JSONArray out = new JSONArray();
        Set<String> seen = new HashSet<>();

        AutoReplySearch.searchKnowledgeKeyword(db, "退款", out, seen);

        assertEquals(1, out.length());
        assertEquals("knowledge base · 产品手册", out.getJSONObject(0).getString("来源"));
        String content = out.getJSONObject(0).getString("内容");
        assertEquals("超过 400 字要截断加省略号", 401, content.length());
        assertTrue(content.endsWith("…"));
        assertTrue("去重集合要记下这条", seen.contains("k" + id));
    }

    @Test
    public void knowledgeKeywordSkipsAlreadySeenIds() {
        long id = db.insertKnowledgeChunk("手册", "退款流程三步走", "doc", 0, null);
        JSONArray out = new JSONArray();
        Set<String> seen = new HashSet<>();
        seen.add("k" + id);

        AutoReplySearch.searchKnowledgeKeyword(db, "退款", out, seen);

        assertEquals(0, out.length());
    }

    @Test
    public void knowledgeKeywordFallsBackToDocumentWhenTitleIsMissing() throws Exception {
        db.insertKnowledgeChunk(null, "退款流程三步走", "doc", 0, null);
        JSONArray out = new JSONArray();

        AutoReplySearch.searchKnowledgeKeyword(db, "退款", out, new HashSet<String>());

        assertEquals("knowledge base · document", out.getJSONObject(0).getString("来源"));
    }

    @Test
    public void embedQueryStaysOfflineWhenVectorIsDisabled() {
        AppSettings st = new AppSettings();
        st.memoryUseVector = false;

        assertNull("关掉向量就不该发请求", AutoReplySearch.embedQuery(st, "预算"));
    }

    @Test
    public void memoryVectorKeepsOnlySimilarEnoughHits() throws Exception {
        long near = db.insertMemory("预算每月三万元", "财务",
                EmbeddingClient.floatsToBytes(new float[]{1f, 0f}), 0.9, "memory");
        db.insertMemory("今天天气不错", "闲聊",
                EmbeddingClient.floatsToBytes(new float[]{0f, 1f}), 0.5, "memory");
        JSONArray out = new JSONArray();
        Set<String> seen = new HashSet<>();

        AutoReplySearch.searchMemoryVector(db, new float[]{1f, 0f}, 10, out, seen);

        assertEquals("正交的那条不该进结果", 1, out.length());
        String source = out.getJSONObject(0).getString("来源");
        assertTrue("来源要带相关度: " + source,
                source.startsWith("memory · long-term memory (relevance 1.00"));
        assertEquals("预算每月三万元", out.getJSONObject(0).getString("内容"));
        assertTrue(seen.contains("m" + near));
    }

    @Test
    public void memoryVectorSkipsSeenIds() {
        long id = db.insertMemory("预算每月三万元", "财务",
                EmbeddingClient.floatsToBytes(new float[]{1f, 0f}), 0.9, "memory");
        JSONArray out = new JSONArray();
        Set<String> seen = new HashSet<>();
        seen.add("m" + id);

        AutoReplySearch.searchMemoryVector(db, new float[]{1f, 0f}, 10, out, seen);

        assertEquals(0, out.length());
    }

    @Test
    public void memoryVectorIgnoresRowsWithoutEmbedding() {
        db.insertMemory("没有向量的记忆", "财务");
        JSONArray out = new JSONArray();

        AutoReplySearch.searchMemoryVector(db, new float[]{1f, 0f}, 10, out, new HashSet<String>());

        assertEquals(0, out.length());
    }

    @Test
    public void knowledgeVectorCapsAtFivePerQuery() throws Exception {
        for (int i = 0; i < 7; i++) {
            db.insertKnowledgeChunk("手册" + i, "片段" + i, "doc", i,
                    EmbeddingClient.floatsToBytes(new float[]{1f, 0f}));
        }
        JSONArray out = new JSONArray();

        AutoReplySearch.searchKnowledgeVector(db, new float[]{1f, 0f}, out, new HashSet<String>());

        assertEquals("第四段最多 5 条", 5, out.length());
        String source = out.getJSONObject(0).getString("来源");
        assertTrue(source, source.startsWith("knowledge base · 手册"));
        assertTrue(source, source.contains("(relevance 1.00"));
    }

    @Test
    public void knowledgeVectorDropsDissimilarAndEmbeddinglessRows() {
        db.insertKnowledgeChunk("手册", "远的那条", "doc", 0,
                EmbeddingClient.floatsToBytes(new float[]{0f, 1f}));
        db.insertKnowledgeChunk("手册", "没向量", "doc", 1, null);
        JSONArray out = new JSONArray();

        AutoReplySearch.searchKnowledgeVector(db, new float[]{1f, 0f}, out, new HashSet<String>());

        assertEquals(0, out.length());
    }

    @Test
    public void emptyQueryFindsNothingInEitherKeywordSegment() {
        db.insertKnowledgeChunk("手册", "退款流程", "doc", 0, null);
        JSONArray out = new JSONArray();

        AutoReplySearch.searchKnowledgeKeyword(db, "   ", out, new HashSet<String>());

        assertEquals(0, out.length());
        assertFalse("不该写入任何 JSON 元素", out.length() > 0);
    }
}