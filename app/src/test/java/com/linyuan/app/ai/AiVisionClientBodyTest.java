package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.linyuan.app.core.AppSettings;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * 图片识别的请求体与响应解析（AiVisionClient 的纯部分，0% → 实测）。
 *
 * <p>这两段以前是私有方法，只能靠真联网才能碰到；widened 到包内可见后可以在 JVM 里逐字钉住：
 * 默认提示词/默认模型、PNG data URL、max_tokens 与 stream 取值，以及「缺 choices / 缺 message /
 * 空正文」三种错误的原文——设置页「测试识图」看到的就是这些句子。
 */
public class AiVisionClientBodyTest {

    @Test
    public void bodyUsesChineseDefaultPromptAndDefaultModel() throws Exception {
        AppSettings st = new AppSettings();

        JSONObject body = AiVisionClient.buildVisionBody(st, "QUJD", null);

        assertEquals("shijue", body.getString("model"));
        assertFalse("识图必须非流式", body.getBoolean("stream"));
        assertEquals(1000, body.getInt("max_tokens"));

        JSONArray messages = body.getJSONArray("messages");
        assertEquals(1, messages.length());
        JSONObject msg = messages.getJSONObject(0);
        assertEquals("user", msg.getString("role"));

        JSONArray parts = msg.getJSONArray("content");
        assertEquals(2, parts.length());
        assertEquals("text", parts.getJSONObject(0).getString("type"));
        assertEquals("Describe the contents of this image in detail. Answer in Chinese.",
                parts.getJSONObject(0).getString("text"));
        assertEquals("image_url", parts.getJSONObject(1).getString("type"));
        assertEquals("data:image/png;base64,QUJD",
                parts.getJSONObject(1).getJSONObject("image_url").getString("url"));
    }

    @Test
    public void bodyHonoursExplicitPromptAndModel() throws Exception {
        AppSettings st = new AppSettings();
        st.visionModel = "  my-vision  ";

        JSONObject body = AiVisionClient.buildVisionBody(st, "QQ==", "  读出图中文字  ");

        assertEquals("my-vision", body.getString("model"));
        assertEquals("读出图中文字",
                body.getJSONArray("messages").getJSONObject(0).getJSONArray("content")
                        .getJSONObject(0).getString("text"));
        assertEquals("空提示词按默认处理",
                "Describe the contents of this image in detail. Answer in Chinese.",
                AiVisionClient.buildVisionBody(st, "QQ==", "   ")
                        .getJSONArray("messages").getJSONObject(0).getJSONArray("content")
                        .getJSONObject(0).getString("text"));
    }

    @Test
    public void responseContentIsTrimmed() throws Exception {
        assertEquals("图里是一张预算表",
                AiVisionClient.parseVisionResponse(
                        "{\"choices\":[{\"message\":{\"content\":\"  图里是一张预算表  \"}}]}"));
    }

    @Test
    public void missingChoicesIsReported() {
        assertError("{\"id\":\"x\"}", "图片识别接口没有返回 choices");
        assertError("{\"choices\":[]}", "图片识别接口没有返回 choices");
    }

    @Test
    public void missingMessageIsReported() {
        assertError("{\"choices\":[{\"text\":\"x\"}]}", "图片识别接口没有返回 message");
    }

    @Test
    public void emptyContentIsReported() {
        assertError("{\"choices\":[{\"message\":{\"content\":\"   \"}}]}",
                "图片识别接口返回了空内容");
        assertError("{\"choices\":[{\"message\":{}}]}", "图片识别接口返回了空内容");
    }

    @Test
    public void brokenJsonFailsLoudly() {
        try {
            AiVisionClient.parseVisionResponse("not json");
            fail("坏 JSON 必须抛错，而不是返回空串");
        } catch (Exception expected) {
            assertTrue(expected.getMessage() != null);
        }
    }

    private static void assertError(String response, String expected) {
        try {
            AiVisionClient.parseVisionResponse(response);
            fail("应当报错: " + expected);
        } catch (Exception e) {
            assertEquals(expected, e.getMessage());
        }
    }
}