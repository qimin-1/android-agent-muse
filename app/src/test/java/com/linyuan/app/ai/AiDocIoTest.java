package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * 文档请求体的构造（不建连、不发请求）：默认模型、系统/用户两条消息、流式开关与固定采样参数，
 * 以及流式错误对象到用户提示的转换。
 *
 * <p>这里钉住的是「发出去的东西」：模型名空着时必须落到内置默认值，讨论正文为空时要发空串
 * 而不是 null，`stream` 必须与调用方一致。
 */
public class AiDocIoTest {

    @Test
    public void blankModelFallsBackToTheBuiltInDefault() throws Exception {
        assertEquals("deepseek-v4-flash-0731",
                AiDocIo.buildDocRequestBody("", "https://example.test/v1", "t", "r", "d", 0, false)
                        .getString("model"));
        assertEquals("deepseek-v4-flash-0731",
                AiDocIo.buildDocRequestBody(null, "https://example.test/v1", "t", "r", "d", 0, false)
                        .getString("model"));
        assertEquals("deepseek-v4-flash-0731",
                AiDocIo.buildDocRequestBody("   ", "https://example.test/v1", "t", "r", "d", 0, false)
                        .getString("model"));
    }

    @Test
    public void explicitModelKeepsItsTrimmedName() throws Exception {
        JSONObject body = AiDocIo.buildDocRequestBody(
                "  my-model  ", "https://example.test/v1", "房间", "角色", "讨论", 0, false);
        assertEquals("my-model", body.getString("model"));
    }

    @Test
    public void bodyCarriesSystemAndUserMessagesInOrder() throws Exception {
        JSONObject body = AiDocIo.buildDocRequestBody(
                "m", "https://example.test/v1", "讨论房", "文档角色说话", "成员甲的发言", 0, false);
        JSONArray messages = body.getJSONArray("messages");
        assertEquals(2, messages.length());
        JSONObject sys = messages.getJSONObject(0);
        assertEquals("system", sys.getString("role"));
        assertTrue("系统提示要带上房间标题", sys.getString("content").contains("讨论房"));
        assertTrue("系统提示要带上角色发言", sys.getString("content").contains("文档角色说话"));
        JSONObject usr = messages.getJSONObject(1);
        assertEquals("user", usr.getString("role"));
        assertEquals("成员甲的发言", usr.getString("content"));
    }

    @Test
    public void nullDiscussionBecomesAnEmptyString() throws Exception {
        JSONObject body = AiDocIo.buildDocRequestBody(
                "m", "https://example.test/v1", "t", "r", null, 0, false);
        assertEquals("", body.getJSONArray("messages").getJSONObject(1).getString("content"));
    }

    @Test
    public void streamFlagAndSamplingParametersAreFixed() throws Exception {
        JSONObject streamed = AiDocIo.buildDocRequestBody(
                "m", "https://example.test/v1", "t", "r", "d", 3, true);
        assertTrue(streamed.getBoolean("stream"));
        assertEquals(0.3, streamed.getDouble("temperature"), 0.0001);
        assertEquals(110000, streamed.getInt("max_tokens"));

        JSONObject once = AiDocIo.buildDocRequestBody(
                "m", "https://example.test/v1", "t", "r", "d", 3, false);
        assertFalse(once.getBoolean("stream"));
    }

    @Test
    public void streamErrorObjectBecomesARuntimeException() throws Exception {
        try {
            AiDocIo.throwIfDocStreamError(new JSONObject().put("message", "context too long"));
            fail("应当抛出 RuntimeException");
        } catch (RuntimeException e) {
            assertTrue("要把上游原文带出来", e.getMessage().contains("context too long"));
        }
    }

    @Test
    public void streamErrorWithoutMessageFallsBackToTheWholeObject() throws Exception {
        try {
            AiDocIo.throwIfDocStreamError(new JSONObject().put("code", "E42"));
            fail("应当抛出 RuntimeException");
        } catch (RuntimeException e) {
            assertTrue("没有 message 时至少带出原始 JSON", e.getMessage().contains("E42"));
        }
    }
}