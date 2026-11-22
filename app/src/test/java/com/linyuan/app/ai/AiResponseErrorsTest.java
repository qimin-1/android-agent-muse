package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AiResponseErrorsTest {

    @Test
    public void parseFailuresAreExact() {
        assertEquals("接口没有返回 choices", AiResponseErrors.missingChoices());
        assertEquals("接口没有返回 message", AiResponseErrors.missingMessage());
        assertEquals("汇总没有返回内容", AiResponseErrors.docEmpty());
        assertEquals("接口返回了空内容", AiResponseErrors.emptyReply());
        assertEquals("蒸馏没有返回内容", AiResponseErrors.distillEmpty());
    }

    @Test
    public void httpErrorKeepsCodeAndSnippet() {
        assertEquals("HTTP 500 boom", AiResponseErrors.httpError(500, "boom"));
        assertEquals("HTTP 429 ", AiResponseErrors.httpError(429, ""));
    }

    @Test
    public void authErrorExplainsMissingKey() {
        String empty = AiResponseErrors.authError(401, true, "https://api.example.com/v1");
        assertTrue(empty.startsWith("HTTP 401：鉴权失败（这次请求没有带 API Key）。"));
        assertTrue(empty.contains("· 地址：https://api.example.com/v1"));
        String invalid = AiResponseErrors.authError(403, false, "https://api.example.com/v1");
        assertTrue(invalid.contains("（密钥无效或没权限）"));
    }

    @Test
    public void upstreamErrorAddsOnlyKnownAdvice() {
        assertEquals("上游返回错误：boom", AiResponseErrors.upstreamError("boom"));
        assertEquals("", AiResponseErrors.advice("boom"));
        assertEquals("上游返回错误：boom", AiResponseErrors.upstreamErrorWithAdvice("boom"));
    }

    @Test
    public void contextLengthAdviceCoversBothLanguages() {
        for (String message : new String[]{
                "maximum context length exceeded",
                "context_length_exceeded",
                "too many tokens",
                "too long",
                "输入超长",
                "error 11115",
        }) {
            String advice = AiResponseErrors.advice(message);
            assertTrue(message, advice.startsWith("\n· 这次是**输入太长**"));
            assertTrue(message, advice.contains("1M/128k"));
        }
    }

    @Test
    public void temporaryFailureAdviceIsSeparate() {
        for (String message : new String[]{"temporary unavailable", "服务不可用"}) {
            assertEquals("\n· 这是上游账号侧的临时故障，稍后重试，或换一个服务商/模型。",
                    AiResponseErrors.advice(message));
        }
    }
}