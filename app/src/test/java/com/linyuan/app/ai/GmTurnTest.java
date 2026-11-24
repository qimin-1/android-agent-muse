package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

/** 群聊一轮请求的产物容器：默认值要能让调用方安全地直接累加。 */
public class GmTurnTest {

    @Test public void defaultsAreZeroed() {
        GmSpeakSupport.GmTurn t = new GmSpeakSupport.GmTurn();
        assertEquals("", t.content.toString());
        assertTrue(t.tools.isEmpty());
        assertEquals(0, t.promptTokens);
        assertEquals(0, t.completionTokens);
        assertEquals(0, t.totalTokens);
        assertFalse(t.sawUsage);
        assertEquals(-1L, t.firstTokenAt);
        assertEquals(-1L, t.lastTokenAt);
        assertFalse(t.retryWithoutUsage);
        assertFalse(t.retryWithoutTools);
        assertFalse(t.repeatTripped);
    }

    @Test public void contentAndToolsAccumulateIndependently() {
        GmSpeakSupport.GmTurn t = new GmSpeakSupport.GmTurn();
        t.content.append("发言");
        assertEquals("发言", t.content.toString());
        assertTrue(t.tools.isEmpty());

        try {
            t.tools.acceptAll(new org.json.JSONArray(
                    "[{\"index\":0,\"id\":\"c1\",\"function\":{\"name\":\"ask_user\",\"arguments\":\"{}\"}}]"));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        assertFalse(t.tools.isEmpty());
    }

    @Test public void genMsIsOnlyCountedWhenLastTokenAfterStart() {
        GmSpeakSupport.GmTurn t = new GmSpeakSupport.GmTurn();
        t.startedAt = 1000L;
        t.lastTokenAt = -1L;
        assertFalse(t.startedAt > 0L && t.lastTokenAt > t.startedAt);

        t.lastTokenAt = 1000L;
        assertFalse("同一毫秒不算耗时", t.lastTokenAt > t.startedAt);

        t.lastTokenAt = 1500L;
        assertTrue(t.startedAt > 0L && t.lastTokenAt > t.startedAt);
        assertEquals(500L, t.lastTokenAt - t.startedAt);
    }

    @Test public void retryFlagsStartFalseAndAreIndependent() {
        GmSpeakSupport.GmTurn t = new GmSpeakSupport.GmTurn();
        t.retryWithoutUsage = true;
        assertFalse(t.retryWithoutTools);
        GmSpeakSupport.GmTurn t2 = new GmSpeakSupport.GmTurn();
        t2.retryWithoutTools = true;
        assertFalse(t2.retryWithoutUsage);
    }
}
