package com.linyuan.app.ai;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ToolSummaryTest {

   @Test public void argSummarySkipsInternalKeysAndTruncates() throws Exception {
      JSONObject args = new JSONObject();
      args.put("__secret", "x");
      args.put("q", "hello");
      args.put("long", "012345678901234567890123456789012345678901");
      assertEquals("q=hello, long=0123456789012345678901234567890123456789…",
              ToolSummary.argSummary("web_search", args));
      assertEquals("", ToolSummary.argSummary("web_search", new JSONObject()));
      assertEquals("", ToolSummary.argSummary("web_search", null));
   }

   @Test public void resultSummaryCountsKnownTools() throws Exception {
      JSONArray results = new JSONArray();
      results.put(new JSONObject().put("title", "a"));
      results.put(new JSONObject().put("title", "b"));
      results.put(new JSONObject().put("title", "c"));
      assertEquals("搜到 3 条网页结果",
              ToolSummary.resultSummary("web_search", new JSONObject().put("results", results).toString()));
      assertEquals("搜到 0 条网页结果", ToolSummary.resultSummary("web_search", "{}"));
      assertEquals("检索到 3 条历史",
              ToolSummary.resultSummary("search_sessions", new JSONObject().put("results", results).toString()));

      JSONObject page = new JSONObject().put("text", "一二三四五");
      assertEquals("抓取 5 字", ToolSummary.resultSummary("fetch_url", page.toString()));

      JSONObject archive = new JSONObject().put("list", "a\nb\nc\nd\ne");
      assertEquals("查到 2 行需求清单", ToolSummary.resultSummary("search_user_archive", archive.toString()));
      JSONObject fetched = new JSONObject().put("content", "答案");
      assertEquals("取回 2 字历史问答", ToolSummary.resultSummary("fetch_user_archive", fetched.toString()));
   }

   @Test public void resultSummaryHandlesGroupTools() throws Exception {
      assertEquals("已确认收敛",
              ToolSummary.resultSummary("confirm_convergence", new JSONObject().put("success", true).toString()));
      assertEquals("确认被拒：nope",
              ToolSummary.resultSummary("confirm_convergence",
                      new JSONObject().put("success", false).put("error", "nope").toString()));
      assertEquals("本轮不发言", ToolSummary.resultSummary("pass_round", "{}"));
      assertEquals("未记为沉默：busy",
              ToolSummary.resultSummary("pass_round",
                      new JSONObject().put("success", false).put("error", "busy").toString()));
   }

   @Test public void resultSummaryFallsBackToSuccessAndOk() throws Exception {
      assertEquals("成功",
              ToolSummary.resultSummary("some_tool", new JSONObject().put("success", true).toString()));
      assertEquals("完成",
              ToolSummary.resultSummary("some_tool",
                      new JSONObject().put("success", true).put("message", "完成").toString()));
      assertEquals("失败：bad",
              ToolSummary.resultSummary("some_tool",
                      new JSONObject().put("success", false).put("error", "bad").toString()));
      assertEquals("失败：", ToolSummary.resultSummary("some_tool",
              new JSONObject().put("success", false).put("error", "").toString()));
      assertEquals("失败",
              ToolSummary.resultSummary("some_tool", new JSONObject().put("ok", false).toString()));
   }

   @Test public void resultSummaryTruncatesPlainJsonAndSurvivesBadJson() {
      StringBuilder longJson = new StringBuilder();
      for (int i = 0; i < 30; i++) longJson.append("abc");
      String raw = longJson.toString();
      assertEquals(raw.substring(0, 80), ToolSummary.resultSummary("unknown_tool", raw));
      assertEquals(raw.substring(0, 80), ToolSummary.resultSummary("unknown_tool", raw + "not-json{"));
      assertEquals("", ToolSummary.resultSummary("unknown_tool", null));
   }

   @Test public void webDetailBuildsSearchDigest() throws Exception {
      JSONArray results = new JSONArray();
      results.put(new JSONObject().put("title", "标题").put("url", "https://x")
              .put("snippet", "摘要"));
      results.put(new JSONObject().put("title", "第二").put("url", "https://y")
              .put("content", "正文摘要"));
      String raw = new JSONObject().put("results", results).toString();
      assertEquals("标题 <https://x>：摘要 ｜ 第二 <https://y>：正文摘要",
              ToolSummary.webDetail("web_search", raw, 120000));
      assertNull(ToolSummary.webDetail("web_search", "{}", 120000));
      assertTrue(ToolSummary.webDetail("web_search", raw, 5).startsWith("标题"));
   }

   @Test public void webDetailExtractsPageAndArchiveBodies() throws Exception {
      assertEquals("正文", ToolSummary.webDetail("fetch_url",
              new JSONObject().put("text", "正文").toString(), 120000));
      assertEquals("备用正文", ToolSummary.webDetail("fetch_url",
              new JSONObject().put("content", "备用正文").toString(), 120000));
      assertNull(ToolSummary.webDetail("fetch_url", "{}", 120000));
      assertEquals("清单", ToolSummary.webDetail("search_user_archive",
              new JSONObject().put("list", "清单").toString(), 120000));
      assertEquals("答案", ToolSummary.webDetail("fetch_user_archive",
              new JSONObject().put("content", "答案").toString(), 120000));
      assertNull(ToolSummary.webDetail("other_tool", "{\"text\":\"x\"}", 120000));
      assertNull(ToolSummary.webDetail("fetch_url", null, 120000));
   }
}
