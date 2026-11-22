package com.linyuan.app.ai;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class SpeechToolSplitterTest {

   @Test public void plainTextStaysAsSpeech() {
      assertEquals("你好", SpeechToolSplitter.split("你好")[0]);
      assertEquals("", SpeechToolSplitter.split("你好")[1]);
   }

   @Test public void handlesNullAndEmpty() {
      assertEquals("", SpeechToolSplitter.split(null)[0]);
      assertEquals("", SpeechToolSplitter.split(null)[1]);
      assertEquals("", SpeechToolSplitter.split("")[0]);
      assertEquals("", SpeechToolSplitter.split("")[1]);
   }

   @Test public void splitsSpeechFromTools() {
      String[] parts = SpeechToolSplitter.split("正文\n@@THINKING:想一想\n@@TOOLS:🔧 web_search(q=x)");
      assertEquals("正文", parts[0]);
      assertEquals("🔧 web_search(q=x)", parts[1]);
   }

   @Test public void thinkingOnlyLeavesToolsEmpty() {
      String[] parts = SpeechToolSplitter.split("正文\n@@THINKING:想一想");
      assertEquals("正文", parts[0]);
      assertEquals("", parts[1]);
      parts = SpeechToolSplitter.split("@@THINKING:只有思考");
      assertEquals("", parts[0]);
      assertEquals("", parts[1]);
   }

   @Test public void lateThinkingInsideToolsIsRemoved() {
      String[] parts = SpeechToolSplitter.split("正文\n@@TOOLS:line1\nline2\n@@THINKING:迟到的思考");
      assertEquals("正文", parts[0]);
      assertEquals("line1\nline2", parts[1]);
   }

   @Test public void memoryProtocolLinesAreDropped() {
      String[] parts = SpeechToolSplitter.split("甲\n@@MEMORY: 用户喜欢猫\n乙");
      assertEquals("甲\n乙", parts[0]);
   }

   @Test public void memuseTwoLinesAreDropped() {
      assertEquals("正文", SpeechToolSplitter.split("@@MEMUSE: 12 tok\n1,2\n正文")[0]);
      assertEquals("正文", SpeechToolSplitter.split("正文\n@@MEMUSE: 12 tok")[0]);
   }

   @Test public void finalMarkersAreStripped() {
      assertEquals("正文", SpeechToolSplitter.split("正文@@FINAL:2")[0]);
      assertEquals("正文", SpeechToolSplitter.split("正文@@CONFIRM:0")[0]);
   }
}
