package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import com.linyuan.app.data.AppDatabase;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * 自动回复侧的记忆检索（AutoReplyMemorySearch，0% → 实测）。
 *
 * <p>这个入口的返回是给模型看的 JSON：空查询要明确报错；命中要带「来源」（长期记忆 / 自己的笔记）和
 * 「内容」；一条都没有时 note 要说明「为什么没有」。limit 会被夹到 1~40。
 *
 * <p>向量那一路由 `memoryUseVector` 控制，本用例在 prefs 里关掉它——JVM 用例不联网。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AutoReplyMemorySearchRobolectricTest {

    private AppDatabase db;

    @Before
    public void setUp() {
        Context ctx = ctx();
        ctx.getSharedPreferences("voice_companion", Context.MODE_PRIVATE)
                .edit().putBoolean("memoryUseVector", false).commit();
        db = new AppDatabase(ctx);
    }

    @Test
    public void blankQueryIsRejected() throws Exception {
        JSONObject r = new JSONObject(AutoReplyMemorySearch.forTest(ctx(), "   ", 5));
        assertFalse(r.getBoolean("success"));
        assertTrue(r.getString("error").contains("must not be empty"));

        JSONObject nullQ = new JSONObject(AutoReplyMemorySearch.forTest(ctx(), null, 5));
        assertFalse(nullQ.getBoolean("success"));
    }

    @Test
    public void keywordHitCarriesSourceAndContent() throws Exception {
        db.insertMemory("预算每月三万元", "财务");

        JSONObject r = new JSONObject(AutoReplyMemorySearch.forTest(ctx(), "预算", 5));

        assertTrue(r.getBoolean("success"));
        assertEquals(1, r.getInt("count"));
        JSONArray results = r.getJSONArray("results");
        assertEquals("预算每月三万元", results.getJSONObject(0).getString("内容"));
        assertEquals("memory · long-term memory", results.getJSONObject(0).getString("来源"));
        assertTrue("有结果时 note 不能是空记忆提示", r.getString("note").length() > 0);
    }

    @Test
    public void selfNotesAreLabelledSeparately() throws Exception {
        db.insertMemory("我说话比较直", "性格", null, 0.5, "self");

        JSONObject r = new JSONObject(AutoReplyMemorySearch.forTest(ctx(), "我说话", 5));

        assertTrue(r.getBoolean("success"));
        assertEquals(1, r.getInt("count"));
        assertEquals("memory · self notes", r.getJSONArray("results").getJSONObject(0).getString("来源"));
    }

    @Test
    public void limitIsClampedToAtLeastOne() throws Exception {
        db.insertMemory("预算每月三万元", "财务");
        db.insertMemory("预算下月收紧", "财务");
        db.insertMemory("预算按季度看", "财务");

        JSONObject r = new JSONObject(AutoReplyMemorySearch.forTest(ctx(), "预算", 0));
        assertTrue(r.getBoolean("success"));
        assertEquals("limit 0 按 1 条处理", 1, r.getInt("count"));

        JSONObject wide = new JSONObject(AutoReplyMemorySearch.forTest(ctx(), "预算", 999));
        assertTrue(wide.getInt("count") <= 40);
        assertTrue("三条都要出来", wide.getInt("count") >= 3);
    }

    @Test
    public void noHitsStillExplainThemselves() throws Exception {
        db.insertMemory("预算每月三万元", "财务");

        JSONObject r = new JSONObject(AutoReplyMemorySearch.forTest(ctx(), "完全不存在的词", 5));

        assertTrue(r.getBoolean("success"));
        assertEquals(0, r.getInt("count"));
        assertEquals(0, r.getJSONArray("results").length());
        assertTrue("没命中也要解释", r.getString("note").length() > 0);
    }

    @Test
    public void storeLabels() {
        assertEquals("self notes", AutoReplyMemorySearch.storeLabel("self"));
        assertEquals("long-term memory", AutoReplyMemorySearch.storeLabel("memory"));
        assertEquals("long-term memory", AutoReplyMemorySearch.storeLabel(null));
        assertEquals("work", AutoReplyMemorySearch.storeLabel("work"));
    }

    private Context ctx() {
        return RuntimeEnvironment.getApplication();
    }
}