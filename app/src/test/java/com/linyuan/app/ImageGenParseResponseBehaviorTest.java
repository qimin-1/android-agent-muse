package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Method;

import org.junit.Test;

/**
 * 真逻辑测试：直接调 ai/ImageGen 的私有 parseImageResponse，用真 org.json 喂五种响应形态。
 *
 * <p>模拟器没有外网，生图真链路在 CI / 本地都跑不到，而这条分支决定了「HTTP 500 会不会被当成成功」
 * 「没有 url 会不会落成一张空图」。这里把落点钉在 GenResult 的字段上（ok / error / imageUrl），
 * 不碰 saveBase64 那条（它会写文件、需要 Context），base64 分支只验「没有 b64 就走没 url」。
 */
public class ImageGenParseResponseBehaviorTest {

    @SuppressWarnings("unchecked")
    private static Object parse(int code, String text) throws Exception {
        Class<?> gen = Class.forName("com.linyuan.app.ai.ImageGen");
        Class<?> resultCls = Class.forName("com.linyuan.app.ai.ImageGen$GenResult");
        Object r = resultCls.getDeclaredConstructor().newInstance();
        for (Method m : gen.getDeclaredMethods()) {
            if (!m.getName().equals("parseImageResponse")) continue;
            Class<?>[] p = m.getParameterTypes();
            if (p.length != 4) continue;
            m.setAccessible(true);
            m.invoke(null, new Object[] {null, r, Integer.valueOf(code), text});
            return r;
        }
        throw new AssertionError("parseImageResponse(Context, GenResult, int, String) not found");
    }

    private static boolean ok(Object r) throws Exception {
        return r.getClass().getField("ok").getBoolean(r);
    }

    private static String str(Object r, String field) throws Exception {
        return (String) r.getClass().getField(field).get(r);
    }

    private static long num(Object r, String field) throws Exception {
        return r.getClass().getField(field).getLong(r);
    }

    @Test
    public void httpErrorCarriesStatusAndServerMessage() throws Exception {
        Object r = parse(500, "{\"error\":{\"message\":\"boom\"}}");
        assertFalse(ok(r));
        assertTrue(str(r, "error"), str(r, "error").startsWith("HTTP 500："));
        assertTrue(str(r, "error"), str(r, "error").contains("boom"));
        assertNull(str(r, "imageUrl"));
    }

    @Test
    public void httpErrorWithPlainTextIsTruncatedNotLost() throws Exception {
        Object r = parse(400, "bad gateway");
        assertFalse(ok(r));
        assertTrue(str(r, "error"), str(r, "error").endsWith("bad gateway"));
    }

    @Test
    public void plainTextErrorsStopAt200Chars() throws Exception {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 250; i++) sb.append('x');
        Object r = parse(500, sb.toString());
        assertFalse(ok(r));
        assertEquals("HTTP 500：" + sb.substring(0, 200), str(r, "error"));
    }

    @Test
    public void emptyDataArrayIsAnError() throws Exception {
        Object r = parse(200, "{\"data\":[]}");
        assertFalse(ok(r));
        assertTrue(str(r, "error"), str(r, "error").startsWith("返回里没有图片："));
        assertNull(str(r, "localPath"));
    }

    @Test
    public void missingDataFieldIsAnError() throws Exception {
        Object r = parse(200, "{}");
        assertFalse(ok(r));
        assertTrue(str(r, "error"), str(r, "error").startsWith("返回里没有图片："));
    }

    @Test
    public void nullFirstEntryFallsThroughToNoUrl() throws Exception {
        Object r = parse(200, "{\"data\":[null]}");
        assertFalse(ok(r));
        assertTrue(str(r, "error"), str(r, "error").startsWith("返回里没有 url："));
    }

    @Test
    public void entryWithoutUrlOrB64IsAnError() throws Exception {
        Object r = parse(200, "{\"data\":[{}]}");
        assertFalse(ok(r));
        assertTrue(str(r, "error"), str(r, "error").startsWith("返回里没有 url："));
        assertNull(str(r, "localPath"));
        assertNull(str(r, "imageUrl"));
    }

    @Test
    public void directUrlIsSuccess() throws Exception {
        Object r = parse(200, "{\"data\":[{\"url\":\"https://img.example/x.png\"}]}");
        assertTrue(ok(r));
        assertEquals("https://img.example/x.png", str(r, "imageUrl"));
        assertNull(str(r, "error"));
        assertNull(str(r, "localPath"));
    }

    @Test
    public void twoHundredBoundariesAreInclusiveOf299() throws Exception {
        Object r = parse(299, "{\"data\":[{\"url\":\"https://img.example/299.png\"}]}");
        assertTrue(ok(r));
        assertEquals("https://img.example/299.png", str(r, "imageUrl"));
    }

    @Test
    public void threeHundredIsAlreadyAnError() throws Exception {
        Object r = parse(300, "{\"data\":[{\"url\":\"https://img.example/300.png\"}]}");
        assertFalse(ok(r));
        assertTrue(str(r, "error"), str(r, "error").startsWith("HTTP 300："));
        assertNull(str(r, "imageUrl"));
    }

    @Test
    public void parseNeverTouchesCostOrPrompt() throws Exception {
        Object r = parse(200, "{\"data\":[{\"url\":\"https://img.example/x.png\"}]}");
        assertEquals(0L, num(r, "costMs"));
        assertNull(str(r, "prompt"));
        assertNull(str(r, "model"));
        assertNull(str(r, "size"));
    }
}
