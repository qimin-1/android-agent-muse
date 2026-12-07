package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * 人格蒸馏的请求体与响应解析（PersonaDistillClient 的纯部分，0% → 实测）。
 *
 * <p>三件事值得钉住：默认模型与采样参数、思考档位开时移除 `enable_thinking`、以及把
 * `<｜end▁of▁thinking｜>` 之前的思考段整段剥掉——剥不干净，思考内容会混进人格档案。
 */
public class PersonaDistillClientBodyTest {

    private static final String THINK_END = "<｜end▁of▁thinking｜>";

    @Test
    public void bodyDefaultsToTheSharedFlashModel() throws Exception {
        JSONObject body = PersonaDistillClient.buildPersonaDistillBody(
                null, "https://dashscope.aliyuncs.com/compatible-mode/v1", messages(), 0);

        assertEquals("deepseek-v4-flash-0731", body.getString("model"));
        assertFalse(body.getBoolean("stream"));
        assertEquals(0.3, body.getDouble("temperature"), 0.0001);
        assertEquals(110000, body.getInt("max_tokens"));
        assertFalse("默认关思考（保持原行为）", body.getBoolean("enable_thinking"));
        assertEquals(2, body.getJSONArray("messages").length());
    }

    @Test
    public void explicitModelIsTrimmed() throws Exception {
        JSONObject body = PersonaDistillClient.buildPersonaDistillBody(
                "  my-model  ", "https://dashscope.aliyuncs.com/compatible-mode/v1", messages(), 0);

        assertEquals("my-model", body.getString("model"));
    }

    @Test
    public void thinkingLevelRemovesTheHardOffSwitch() throws Exception {
        JSONObject body = PersonaDistillClient.buildPersonaDistillBody(
                "m", "https://dashscope.aliyuncs.com/compatible-mode/v1", messages(), ReasoningNegotiator.LEVEL_LOW);

        assertFalse("开思考档位就不许再硬关", body.has("enable_thinking"));
    }

    @Test
    public void offLevelKeepsTheHardOffSwitch() throws Exception {
        JSONObject body = PersonaDistillClient.buildPersonaDistillBody(
                "m", "https://dashscope.aliyuncs.com/compatible-mode/v1", messages(), 0);

        assertTrue("0 档保留 enable_thinking 字段", body.has("enable_thinking"));
        assertFalse(body.getBoolean("enable_thinking"));
    }

    @Test
    public void responseContentIsTrimmed() throws Exception {
        assertEquals("性格：说话直接",
                PersonaDistillClient.parsePersonaDistillResponse(
                        "{\"choices\":[{\"message\":{\"content\":\"  性格：说话直接  \"}}]}"));
    }

    @Test
    public void thinkingPrefixIsStripped() throws Exception {
        String content = "先想一想用户喜欢什么" + THINK_END + "最终档案：偏好简短回复";

        assertEquals("最终档案：偏好简短回复",
                PersonaDistillClient.parsePersonaDistillResponse(
                        "{\"choices\":[{\"message\":{\"content\":\"" + content + "\"}}]}"));
    }

    @Test
    public void emptyAfterStrippingIsReported() {
        assertError("{\"choices\":[{\"message\":{\"content\":\"思考" + THINK_END + "  \"}}]}",
                AiResponseErrors.distillEmpty());
        assertError("{\"choices\":[{\"message\":{\"content\":\"   \"}}]}",
                AiResponseErrors.distillEmpty());
    }

    @Test
    public void protocolErrorsAreReported() {
        assertError("{}", AiResponseErrors.missingChoices());
        assertError("{\"choices\":[]}", AiResponseErrors.missingChoices());
        assertError("{\"choices\":[{\"x\":1}]}", AiResponseErrors.missingMessage());
    }

    @Test
    public void brokenJsonFailsLoudly() {
        try {
            PersonaDistillClient.parsePersonaDistillResponse("not json");
            fail("坏 JSON 必须抛错");
        } catch (Exception expected) {
            assertTrue(expected.getMessage() != null);
        }
    }

    private static JSONArray messages() throws Exception {
        JSONArray arr = new JSONArray();
        arr.put(new JSONObject().put("role", "system").put("content", "sys"));
        arr.put(new JSONObject().put("role", "user").put("content", "dialogue"));
        return arr;
    }

    private static void assertError(String response, String expected) {
        try {
            PersonaDistillClient.parsePersonaDistillResponse(response);
            fail("应当报错: " + expected);
        } catch (Exception e) {
            assertEquals(expected, e.getMessage());
        }
    }
}