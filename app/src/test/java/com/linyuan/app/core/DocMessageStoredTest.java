package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DocMessageStoredTest {

    @Test
    public void blankTextUsesDefaultAsk() {
        assertEquals(DocMessageStored.DEFAULT_ASK, DocMessageStored.askText(""));
        assertEquals(DocMessageStored.DEFAULT_ASK, DocMessageStored.askText("   "));
        assertEquals(DocMessageStored.DEFAULT_ASK, DocMessageStored.askText(null));
    }

    @Test
    public void realTextIsKeptTrimmed() {
        assertEquals("帮我总结", DocMessageStored.askText("  帮我总结  "));
    }

    @Test
    public void buildHasDocMarkerAndName() {
        String s = DocMessageStored.build("帮我看看", "a.pdf", "正文内容", false);
        assertEquals("帮我看看\n@@DOC:a.pdf\n正文内容", s);
    }

    @Test
    public void buildAddsTruncationNoteOnlyWhenTruncated() {
        String cut = DocMessageStored.build("q", "a.pdf", "body", true);
        assertTrue(cut.endsWith("\n" + DocMessageStored.TRUNCATED_NOTE));
        String full = DocMessageStored.build("q", "a.pdf", "body", false);
        assertFalse(full.contains(DocMessageStored.TRUNCATED_NOTE));
    }

    @Test
    public void roundTripRecoversNameAndBody() {
        String stored = DocMessageStored.build("帮我看看", "报告.docx", "第一行\n第二行", false);
        DocMessageStored.Parsed p = DocMessageStored.parse(stored);
        assertEquals("报告.docx", p.docName);
        assertEquals("第一行\n第二行", p.docBody);
    }

    @Test
    public void parseStripsTruncationNote() {
        String stored = DocMessageStored.build("q", "a.pdf", "正文", true);
        DocMessageStored.Parsed p = DocMessageStored.parse(stored);
        assertEquals("正文", p.docBody);
        assertFalse(p.docBody.contains(DocMessageStored.TRUNCATED_NOTE));
    }

    @Test
    public void parseWithoutMarkerGivesEmpty() {
        DocMessageStored.Parsed p = DocMessageStored.parse("普通消息");
        assertEquals("", p.docName);
        assertEquals("", p.docBody);
        assertEquals("", DocMessageStored.parse(null).docName);
    }

    @Test
    public void parseNameOnlyWhenNoNewline() {
        DocMessageStored.Parsed p = DocMessageStored.parse("q\n@@DOC:only-name");
        assertEquals("only-name", p.docName);
        assertEquals("", p.docBody);
    }

    @Test
    public void buildToleratesNulls() {
        String s = DocMessageStored.build(null, null, null, false);
        assertEquals("\n@@DOC:\n", s);
    }
}
