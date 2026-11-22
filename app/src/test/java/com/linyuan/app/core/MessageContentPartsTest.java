package com.linyuan.app.core;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class MessageContentPartsTest {

   @Test public void plainContentPassesThrough() {
      MessageContentParts p = MessageContentParts.parse("你好，世界");
      assertEquals("你好，世界", p.content);
      assertEquals("", p.toolLog);
      assertEquals("", p.thinkingContent);
      assertNull(p.imagePath);
      assertNull(p.docName);
      assertTrue(p.imgPaths.isEmpty());
   }

   @Test public void toolsAndThinkingSplitOut() {
      String raw = "正文\n@@THINKING: 想一想 \n@@TOOLS: 调用 web_search\n返回 3 条";
      MessageContentParts p = MessageContentParts.parse(raw);
      assertEquals("正文", p.content);
      assertEquals("想一想", p.thinkingContent);
      assertEquals("调用 web_search\n返回 3 条", p.toolLog);
   }

   @Test public void memuseDurUptoAreCut() {
      String raw = "正文\n@@MEMUSE: 12 tok\n@@DUR: 30\n@@UPTO: #8";
      MessageContentParts p = MessageContentParts.parse(raw);
      assertEquals("正文", p.content);
   }

   @Test public void imageMarkersCollectedAndToolLogCleaned() {
      String raw = "看图\n@@IMG: /a/one.png\n@@IMG: /a/two.png\n@@IMGMODEL: gpt-image-1\n"
              + "@@TOOLS: 生成 @@IMG: /a/three.png\n@@IMGMODEL: x\n真实调用";
      MessageContentParts p = MessageContentParts.parse(raw);
      assertEquals("看图", p.content);
      assertEquals("/a/one.png", p.imagePath);
      assertEquals(2, p.imgPaths.size());
      assertEquals("/a/one.png", p.imgPaths.get(0));
      assertEquals("/a/two.png", p.imgPaths.get(1));
      assertEquals("x", p.genImgModel);
      assertEquals("生成 @@IMG: /a/three.png\n真实调用", p.toolLog);
   }

   @Test public void errorAndMemoryLinesAreRemoved() {
      String raw = "第一行\n@@ERR: 失败了\n第二行\n@@MEMORY: x\n";
      MessageContentParts p = MessageContentParts.parse(raw);
      assertEquals("第一行\n第二行", p.content);
   }

   @Test public void docNameAndBodyParsedAndTruncationMarkRemoved() {
      String raw = "说明\n@@DOC: 方案.md\n# 标题\n正文（文档过长已截断）";
      MessageContentParts p = MessageContentParts.parse(raw);
      assertEquals("说明", p.content);
      assertEquals("方案.md", p.docName);
      assertEquals("# 标题\n正文", p.docBody);
   }
}
