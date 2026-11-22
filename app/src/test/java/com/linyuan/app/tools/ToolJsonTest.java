package com.linyuan.app.tools;

import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ToolJsonTest {

    @Test public void okCarriesSuccessAndMessage() throws Exception {
        JSONObject o = new JSONObject(ToolJson.ok("已打开"));
        assertTrue(o.getBoolean("success"));
        assertEquals("已打开", o.getString("message"));
        assertFalse(o.has("error"));
    }

    @Test public void errCarriesFailureAndReason() throws Exception {
        JSONObject o = new JSONObject(ToolJson.err("找不到设备"));
        assertFalse(o.getBoolean("success"));
        assertEquals("找不到设备", o.getString("error"));
        assertFalse(o.has("message"));
    }

    @Test public void emptyAndMultilineMessagesSurvive() throws Exception {
        assertEquals("", new JSONObject(ToolJson.ok("")).getString("message"));
        assertEquals("第一行\n第二行", new JSONObject(ToolJson.err("第一行\n第二行")).getString("error"));
    }

    @Test public void quotesAndBackslashesAreEscaped() throws Exception {
        String tricky = "路径 C:\\temp\\\"x\" 不存在";
        assertEquals(tricky, new JSONObject(ToolJson.err(tricky)).getString("error"));
    }

    @Test public void nullMessageBecomesJsonNullNotFailure() throws Exception {
        JSONObject ok = new JSONObject(ToolJson.ok(null));
        assertTrue(ok.getBoolean("success"));
        assertTrue(ok.isNull("message"));
    }
}
