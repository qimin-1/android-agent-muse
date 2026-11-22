package com.linyuan.app.ai;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ChatBodyTest {

    private static JSONArray msgs() throws Exception {
        JSONArray a = new JSONArray();
        a.put(new JSONObject().put("role", "system").put("content", "hi"));
        return a;
    }

    @Test public void fillsDefaultsWhenSettingsBlank() throws Exception {
        JSONObject b = ChatBody.build(null, msgs(), false, null, null, null);
        assertEquals("qwen-plus", b.getString("model"));
        assertEquals(110000, b.getInt("max_tokens"));
        assertEquals(0.6, b.getDouble("temperature"), 1e-9);
        assertEquals(1.0, b.getDouble("top_p"), 1e-9);
        assertFalse(b.getBoolean("stream"));
        assertEquals(1, b.getJSONArray("messages").length());
    }

    @Test public void trimsModelAndParsesNumbers() throws Exception {
        JSONObject b = ChatBody.build("  deepseek-v4-flash  ", msgs(), true,
                " 200000 ", " 0.3 ", " 0.9 ");
        assertEquals("deepseek-v4-flash", b.getString("model"));
        assertEquals(200000, b.getInt("max_tokens"));
        assertEquals(0.3, b.getDouble("temperature"), 1e-9);
        assertEquals(0.9, b.getDouble("top_p"), 1e-9);
        assertTrue(b.getBoolean("stream"));
    }

    @Test public void garbageNumbersFallBackToDefaults() throws Exception {
        JSONObject b = ChatBody.build("m", msgs(), false, "abc", "xyz", "");
        assertEquals(110000, b.getInt("max_tokens"));
        assertEquals(0.6, b.getDouble("temperature"), 1e-9);
        assertEquals(1.0, b.getDouble("top_p"), 1e-9);
    }

    @Test public void blankModelStringTreatedAsMissing() throws Exception {
        assertEquals("qwen-plus", ChatBody.build("   ", msgs(), false, null, null, null).getString("model"));
    }

    @Test public void explicitZeroAndFractionalValuesAreHonoured() throws Exception {
        JSONObject b = ChatBody.build("m", msgs(), false, "0", "0", "0.25");
        assertEquals(0, b.getInt("max_tokens"));
        assertEquals(0.0, b.getDouble("temperature"), 1e-9);
        assertEquals(0.25, b.getDouble("top_p"), 1e-9);
    }
}
