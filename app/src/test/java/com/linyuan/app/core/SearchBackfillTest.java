package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Behavior tests for the historical-search backfill that used to live inside
 * MainActivity.  The function is pure string/JSON logic, so it can be tested
 * without an Android device.
 */
public class SearchBackfillTest {

    private static String snapshot(String... texts) {
        StringBuilder sb = new StringBuilder("{\"results\":[");
        for (int i = 0; i < texts.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append("{\"text\":\"").append(texts[i]).append("\"}");
        }
        return sb.append("]}").toString();
    }

    @Test
    public void nullOrEmptyReplyReturnsNull() {
        assertNull(SearchBackfill.build(null, snapshot("历史内容")));
        assertNull(SearchBackfill.build("", snapshot("历史内容")));
    }

    @Test
    public void nullSnapshotReturnsNull() {
        assertNull(SearchBackfill.build("你上次说的", null));
    }

    @Test
    public void emptyOrMissingResultsReturnsNull() {
        assertNull(SearchBackfill.build("你上次说的", "{}"));
        assertNull(SearchBackfill.build("你上次说的", "{\"results\":[]}"));
    }

    @Test
    public void malformedJsonReturnsNull() {
        assertNull(SearchBackfill.build("你上次说的", "{not-json"));
    }

    @Test
    public void referringPhraseIncludesAtMostThreeSnippets() {
        String out = SearchBackfill.build("你上次说的",
                snapshot("第一段历史内容", "第二段历史内容", "第三段历史内容", "第四段历史内容"));
        assertEquals("📎 历史对话回忆\n"
                + "用户提到了相关旧话题，AI 从历史对话中检索到以下内容：\n"
                + "- 第一段历史内容\n"
                + "- 第二段历史内容\n"
                + "- 第三段历史内容", out);
    }

    @Test
    public void contentHitWorksWithoutReferringPhrase() {
        String out = SearchBackfill.build("今天天气很好",
                snapshot("今天天气很好，我们去公园散步"));
        assertTrue(out != null && out.contains("今天天气很好"));
    }

    @Test
    public void blankAndAlreadyPrefixedSnippetsAreSkipped() {
        String out = SearchBackfill.build("你上次说的",
                snapshot("", "📎 已经带前缀的内容", "有效历史内容"));
        assertTrue(out != null && out.contains("有效历史内容"));
        assertTrue(!out.contains("已经带前缀"));
    }

    @Test
    public void allSnippetsSkippedReturnsNull() {
        assertNull(SearchBackfill.build("你上次说的",
                snapshot("", "📎 已经带前缀的内容")));
    }

    @Test
    public void shortSnippetsAreRenderedOnceReferring() {
        String out = SearchBackfill.build("你上次说的", snapshot("短", "也短"));
        assertEquals("📎 历史对话回忆\n"
                + "用户提到了相关旧话题，AI 从历史对话中检索到以下内容：\n"
                + "- 短\n"
                + "- 也短", out);
    }
}