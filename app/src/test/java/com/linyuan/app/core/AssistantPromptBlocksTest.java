package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public class AssistantPromptBlocksTest {

    @Test public void workBlockCoversAllSections() {
        String s = AssistantPromptBlocks.work();
        assertTrue(s.startsWith("\n【How you work】\n"));
        assertTrue(s.contains("■ Three modes"));
        assertTrue(s.contains("■ Node method"));
        assertTrue(s.contains("■ Recording discipline"));
        assertTrue(s.contains("■ Reporting"));
        assertTrue(s.length() > 2000);
    }

    /** 拆成 working loop / survival 两段后，拼出来的全文必须逐字节不变。 */
    @Test public void businessBlockTextIsStable() throws Exception {
        String s = AssistantPromptBlocks.businessFramework();
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest(s.getBytes(StandardCharsets.UTF_8))) sb.append(String.format("%02x", b));
        assertEquals("b4b342f1371c40995ac610a4b9dacd5a65f75315c57a43dd71c964697e30dbc3", sb.toString());
        assertEquals(12106, s.length());
    }

    @Test public void businessBlockHasBothParts() {
        String s = AssistantPromptBlocks.businessFramework();
        assertTrue(s.startsWith("\n【Business frameworks"));
        assertTrue(s.contains("◆ Part one — the working loop"));
        assertTrue(s.contains("◆ Part two — the survival framework"));
        assertTrue(s.contains("outranks everything above"));
        assertTrue(s.length() > 10000);
    }
}
