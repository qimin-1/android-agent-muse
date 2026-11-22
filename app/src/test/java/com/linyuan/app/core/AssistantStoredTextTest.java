package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class AssistantStoredTextTest {

    @Test
    public void plainTextRoundTrips() {
        String stored = AssistantStoredText.encode("你好", null, null, null, null, null, null);
        AssistantStoredText.Parts p = AssistantStoredText.decode(stored);
        assertEquals("你好", p.text);
        assertNull(p.thinking);
        assertTrue(p.imgPaths.isEmpty());
    }

    @Test
    public void allSectionsRoundTrip() {
        String stored = AssistantStoredText.encode(
                "正文", "文档内容", Collections.singletonList("/a.jpg"),
                "想了一下", "🔧 web_search(x)", "记了一条", "1,2");
        AssistantStoredText.Parts p = AssistantStoredText.decode(stored);
        assertEquals("正文", p.text);
        assertEquals("文档内容", p.docBody);
        assertEquals(Collections.singletonList("/a.jpg"), p.imgPaths);
        assertEquals("想了一下", p.thinking);
        assertEquals("🔧 web_search(x)", p.toolLog);
        assertEquals("记了一条", p.memoryLog);
        assertEquals("1,2", p.memUse);
    }

    @Test
    public void twoImagesBothSurviveRoundTrip() {
        // 老实现只解析第一条，第二条会漏进正文
        List<String> imgs = Arrays.asList("/a.jpg", "/b.jpg");
        String stored = AssistantStoredText.encode("看这两张", null, imgs, null, null, null, null);
        AssistantStoredText.Parts p = AssistantStoredText.decode(stored);
        assertEquals("看这两张", p.text);
        assertEquals(imgs, p.imgPaths);
    }

    @Test
    public void blankOptionalSectionsAreNotWritten() {
        String stored = AssistantStoredText.encode("正文", null, null, "  ", "", null, null);
        assertEquals("正文", stored);
    }

    @Test
    public void nullStoredDecodesToEmpty() {
        AssistantStoredText.Parts p = AssistantStoredText.decode(null);
        assertEquals("", p.text);
        assertTrue(p.imgPaths.isEmpty());
    }

    @Test
    public void errLineIsDropped() {
        AssistantStoredText.Parts p = AssistantStoredText.decode("正文\n@@ERR:网络炸了\n后续");
        assertTrue(p.text.startsWith("正文"));
        assertTrue(!p.text.contains("网络炸了"));
    }

    @Test
    public void memUseStopsAtNewline() {
        AssistantStoredText.Parts p =
                AssistantStoredText.decode("正文\n@@MEMUSE:1,2\n后面的话");
        assertEquals("1,2", p.memUse);
        assertTrue(p.text.contains("后面的话"));
    }

    @Test
    public void emptyTextWithImagesStaysEmpty() {
        AssistantStoredText.Parts p =
                AssistantStoredText.decode("@@IMG:/a.jpg");
        assertEquals("", p.text);
        assertEquals(Collections.singletonList("/a.jpg"), p.imgPaths);
    }

    @Test
    public void thinkingBeforeToolsIsSeparated() {
        String stored = AssistantStoredText.encode("正文", null, null,
                "思考内容", "工具日志", null, null);
        AssistantStoredText.Parts p = AssistantStoredText.decode(stored);
        assertEquals("思考内容", p.thinking);
        assertEquals("工具日志", p.toolLog);
        assertEquals("正文", p.text);
    }
}
