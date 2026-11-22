package com.linyuan.app.ai;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Collection;
import java.util.TreeMap;

/** 把流式响应里分片下发的 tool_calls 合并成完整调用（按 index 归位，参数逐片拼接）。 */
public final class ToolCallAssembler {

   private final TreeMap<Integer, JSONObject> acc = new TreeMap<>();

   public void acceptAll(JSONArray tcs) {
      if (tcs == null) return;
      for (int i = 0; i < tcs.length(); i++) {
         accept(tcs.optJSONObject(i), i);
      }
   }

   public void accept(JSONObject tc, int fallbackIndex) {
      if (tc == null) return;
      try {
         int idx = tc.optInt("index", fallbackIndex);
         JSONObject slot = acc.get(idx);
         if (slot == null) {
            slot = new JSONObject();
            acc.put(idx, slot);
         }
         String id = optString(tc, "id");
         if (!id.isEmpty()) slot.put("id", id);
         JSONObject fn = tc.optJSONObject("function");
         if (fn != null) {
            String nm = optString(fn, "name");
            if (!nm.isEmpty()) slot.put("name", nm);
            String args = optString(fn, "arguments");
            if (!args.isEmpty()) slot.put("args", slot.optString("args", "") + args);
         }
      } catch (org.json.JSONException ignored) { }
   }

   public boolean isEmpty() { return acc.isEmpty(); }

   public int size() { return acc.size(); }

   public Collection<JSONObject> values() { return acc.values(); }

   /** 拼成回灌给上游的 assistant 消息（content + tool_calls），形状与 OpenAI 协议一致。 */
   public JSONObject toAssistantMessage(String content) {
      JSONArray toolCalls = new JSONArray();
      for (JSONObject slot : acc.values()) {
         JSONObject call = new JSONObject();
         JSONObject fn = new JSONObject();
         try {
            call.put("id", slot.optString("id", "call_" + toolCalls.length()));
            call.put("type", "function");
            fn.put("name", slot.optString("name", ""));
            fn.put("arguments", slot.optString("args", "{}"));
            call.put("function", fn);
            toolCalls.put(call);
         } catch (org.json.JSONException ignored) { }
      }
      JSONObject msg = new JSONObject();
      try {
         msg.put("role", "assistant");
         msg.put("content", content == null ? "" : content);
         msg.put("tool_calls", toolCalls);
      } catch (org.json.JSONException ignored) { }
      return msg;
   }

   private static String optString(JSONObject obj, String key) {
      if (obj == null || obj.isNull(key)) return "";
      Object v = obj.opt(key);
      if (v == null || v == JSONObject.NULL) return "";
      return v instanceof String ? (String) v : String.valueOf(v);
   }
}
