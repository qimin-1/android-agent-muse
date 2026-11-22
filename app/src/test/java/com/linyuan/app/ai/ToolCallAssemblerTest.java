package com.linyuan.app.ai;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ToolCallAssemblerTest {

   private static JSONObject chunk(int index, String id, String name, String args) throws Exception {
      JSONObject tc = new JSONObject();
      if (index >= 0) tc.put("index", index);
      if (id != null) tc.put("id", id);
      if (name != null || args != null) {
         JSONObject fn = new JSONObject();
         if (name != null) fn.put("name", name);
         if (args != null) fn.put("arguments", args);
         tc.put("function", fn);
      }
      return tc;
   }

   @Test public void mergesSplitArguments() throws Exception {
      ToolCallAssembler a = new ToolCallAssembler();
      a.accept(chunk(0, "call_1", "browser_open", "{\"url\":"), 0);
      a.accept(chunk(0, null, null, "\"https://x\"}"), 0);

      assertEquals(1, a.size());
      JSONObject one = a.values().iterator().next();
      assertEquals("call_1", one.getString("id"));
      assertEquals("browser_open", one.getString("name"));
      assertEquals("{\"url\":\"https://x\"}", one.getString("args"));
   }

   @Test public void ordersByIndexNotArrival() throws Exception {
      ToolCallAssembler a = new ToolCallAssembler();
      a.accept(chunk(1, "b", "web_search", "{}"), 0);
      a.accept(chunk(0, "a", "take_screenshot", "{}"), 0);

      List<String> ids = new ArrayList<>();
      for (JSONObject o : a.values()) ids.add(o.getString("id"));
      assertEquals("[a, b]", ids.toString());
   }

   @Test public void fallsBackToArrayPositionWhenIndexMissing() throws Exception {
      ToolCallAssembler a = new ToolCallAssembler();
      JSONArray arr = new JSONArray();
      arr.put(chunk(-1, "x", "open_app", "{}"));
      arr.put(chunk(-1, "y", "set_volume", "{}"));
      a.acceptAll(arr);

      assertEquals(2, a.size());
      JSONObject first = a.values().iterator().next();
      assertEquals("x", first.getString("id"));
   }

   @Test public void emptyFragmentsDoNotOverwrite() throws Exception {
      ToolCallAssembler a = new ToolCallAssembler();
      a.accept(chunk(0, "id1", "web_search", "{\"q\""), 0);
      a.accept(chunk(0, "", "", ""), 0);
      a.accept(chunk(0, null, null, ":1}"), 0);

      JSONObject one = a.values().iterator().next();
      assertEquals("id1", one.getString("id"));
      assertEquals("web_search", one.getString("name"));
      assertEquals("{\"q\":1}", one.getString("args"));
   }

   @Test public void nullAndEmptyInputsAreIgnored() {
      ToolCallAssembler a = new ToolCallAssembler();
      a.acceptAll(null);
      a.accept(null, 0);
      assertTrue(a.isEmpty());
      assertEquals(0, a.size());
      assertFalse(a.values().iterator().hasNext());
   }

   @Test public void assistantMessageKeepsOrderAndArguments() throws Exception {
      ToolCallAssembler a = new ToolCallAssembler();
      a.accept(chunk(1, "b", "web_search", "{\"q\":\"x\"}"), 0);
      a.accept(chunk(0, "a", "take_screenshot", "{}"), 0);

      JSONObject msg = a.toAssistantMessage("我先看看屏幕");
      assertEquals("assistant", msg.getString("role"));
      assertEquals("我先看看屏幕", msg.getString("content"));

      JSONArray calls = msg.getJSONArray("tool_calls");
      assertEquals(2, calls.length());
      assertEquals("a", calls.getJSONObject(0).getString("id"));
      assertEquals("function", calls.getJSONObject(0).getString("type"));
      assertEquals("take_screenshot", calls.getJSONObject(0).getJSONObject("function").getString("name"));
      assertEquals("{}", calls.getJSONObject(0).getJSONObject("function").getString("arguments"));
      assertEquals("b", calls.getJSONObject(1).getString("id"));
      assertEquals("{\"q\":\"x\"}", calls.getJSONObject(1).getJSONObject("function").getString("arguments"));
   }

   @Test public void assistantMessageFillsDefaultsForMissingIdAndArgs() throws Exception {
      ToolCallAssembler a = new ToolCallAssembler();
      JSONObject bare = new JSONObject();
      bare.put("index", 0);
      bare.put("function", new JSONObject().put("name", "open_app"));
      a.accept(bare, 0);

      JSONArray calls = a.toAssistantMessage(null).getJSONArray("tool_calls");
      assertEquals("call_0", calls.getJSONObject(0).getString("id"));
      assertEquals("{}", calls.getJSONObject(0).getJSONObject("function").getString("arguments"));
      assertEquals("", a.toAssistantMessage(null).getString("content"));
   }
}
