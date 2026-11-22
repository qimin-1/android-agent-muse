package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DocImportNoteTest {

    @Test
    public void smallDocIsFullyLoaded() {
        DocImportNote.Imported r = DocImportNote.prepare("正文内容");
        assertEquals("正文内容", r.body);
        assertEquals(4, r.rawLength);
        assertFalse(r.truncated);
        assertTrue(r.withNote.startsWith("正文内容"));
        assertTrue(r.withNote.contains("· 原件共 4 字"));
        assertTrue(r.withNote.contains("· 实际载入 4 字"));
        assertTrue(r.withNote.contains("· 未载入 0 字"));
        assertTrue(r.withNote.contains("**已完整载入**"));
    }

    @Test
    public void exactlyAtLimitIsNotTruncated() {
        String text = repeat("a", DocImportNote.MAX_CHARS);
        DocImportNote.Imported r = DocImportNote.prepare(text);
        assertFalse(r.truncated);
        assertEquals(DocImportNote.MAX_CHARS, r.body.length());
        assertTrue(r.withNote.contains("· 未载入 0 字"));
    }

    @Test
    public void overLimitTruncatesAndWarns() {
        String text = repeat("a", DocImportNote.MAX_CHARS + 1234);
        DocImportNote.Imported r = DocImportNote.prepare(text);
        assertTrue(r.truncated);
        assertEquals(DocImportNote.MAX_CHARS, r.body.length());
        assertEquals(DocImportNote.MAX_CHARS + 1234, r.rawLength);
        assertTrue(r.withNote.contains("**有 1234 字未载入**"));
        assertTrue(r.withNote.contains("超出单份文档上限 40 万字"));
        assertTrue(r.withNote.contains("专家看不到未被载入的那部分内容"));
    }

    @Test
    public void noteHeaderIsAlwaysPresent() {
        DocImportNote.Imported r = DocImportNote.prepare("x");
        assertTrue(r.withNote.contains("── 文档载入说明（系统自动生成，请用户与专家都注意） ──"));
    }

    @Test
    public void nullContentIsTreatedAsEmpty() {
        DocImportNote.Imported r = DocImportNote.prepare(null);
        assertEquals("", r.body);
        assertEquals(0, r.rawLength);
        assertFalse(r.truncated);
        assertTrue(r.withNote.contains("· 原件共 0 字"));
    }

    private static String repeat(String s, int n) {
        StringBuilder sb = new StringBuilder(n);
        for (int i = 0; i < n; i++) sb.append(s);
        return sb.toString();
    }
}
