package com.linyuan.app.ai;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class AdminSystemPromptTest {

   @Test public void countsAndTitleAreInserted() {
      String text = AdminSystemPrompt.build("TIME\n", "项目群", 6, 4);
      assertTrue(text.contains("6 experts (4 of them taking part"));
      assertTrue(text.contains("Group name: 项目群"));
      assertTrue(text.endsWith("no long explanations of methodology."));
      assertTrue(text.contains("TIME\n"));

      String fallback = AdminSystemPrompt.build("T\n", null, 2, 2);
      assertTrue(fallback.contains("Group name: 群聊"));
   }

   @Test public void hardRulesAndAuthorityRemain() {
      String text = AdminSystemPrompt.build("T\n", "群", 3, 3);
      assertTrue(text.contains("**You may only submit proposals; you cannot change anything directly.**"));
      assertTrue(text.contains("propose_order"));
      assertTrue(text.contains("propose_member_config"));
      assertTrue(text.contains("**read_progress**"));
      assertTrue(text.contains("the tool's answer is the only authority"));
   }

   @Test public void reportStructureIsPresent() {
      String text = AdminSystemPrompt.build("T\n", "群", 3, 3);
      assertTrue(text.contains("**What happened**"));
      assertTrue(text.contains("**What you found**"));
      assertTrue(text.contains("**Your judgment**"));
      assertTrue(text.contains("**What happens next**"));
      assertTrue(text.contains("Keep your answers short and direct, in Chinese."));
   }

   /** 拆成 9 个小节后，拼出来的全文必须逐字节不变。 */
   @Test public void promptTextIsStable() throws Exception {
      String s = AdminSystemPrompt.build("TIME\n", "项目群", 6, 4);
      MessageDigest md = MessageDigest.getInstance("SHA-256");
      StringBuilder sb = new StringBuilder();
      for (byte b : md.digest(s.getBytes(StandardCharsets.UTF_8))) sb.append(String.format("%02x", b));
      assertEquals("7c8e74d9cfb9a76c5be61b690a5e8081ff9fc320bde1a70b4f237c58083c3ec0", sb.toString());
      assertEquals(8209, s.length());
   }
}
