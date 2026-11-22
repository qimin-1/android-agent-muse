package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AiErrorTextTest {

    @Test
    public void rateLimitDetectsAllProviderWordings() {
        assertTrue(AiErrorText.isRateLimited("HTTP 429 Too Many Requests"));
        assertTrue(AiErrorText.isRateLimited("rate_limit_exceeded"));
        assertTrue(AiErrorText.isRateLimited("insufficient_quota"));
        assertTrue(AiErrorText.isRateLimited("TPM exceeded"));
        assertTrue(AiErrorText.isRateLimited("RPM limit"));
    }

    @Test
    public void rateLimitIgnoresUnrelatedErrors() {
        assertFalse(AiErrorText.isRateLimited("connection reset"));
        assertFalse(AiErrorText.isRateLimited("401 unauthorized"));
        assertFalse(AiErrorText.isRateLimited(null));
        assertFalse(AiErrorText.isRateLimited(""));
    }

    @Test
    public void authErrorMentionsKey() {
        String s = AiErrorText.describe(new RuntimeException("401 Unauthorized"));
        assertTrue(s.startsWith("鉴权失败"));
        assertTrue(s.contains("401 Unauthorized"));
    }

    @Test
    public void invalidApiKeyIsAuthError() {
        String s = AiErrorText.describe(new RuntimeException("invalid_api_key provided"));
        assertTrue(s.startsWith("鉴权失败"));
    }

    @Test
    public void quotaErrorIsReportedAsRateLimit() {
        String s = AiErrorText.describe(new RuntimeException("insufficient_quota: you exceeded your quota"));
        assertTrue("额度用完应归到限流，而不是普通错误", s.startsWith("被限流"));
    }

    @Test
    public void notFoundIsEndpointError() {
        String s = AiErrorText.describe(new RuntimeException("HTTP 404 not found"));
        assertTrue(s.startsWith("接口地址不对"));
    }

    @Test
    public void timeoutIsRecognized() {
        assertTrue(AiErrorText.describe(new RuntimeException("Read timed out")).startsWith("请求超时"));
        assertTrue(AiErrorText.describe(new RuntimeException("timeout after 60s")).startsWith("请求超时"));
    }

    @Test
    public void dnsFailureIsRecognized() {
        String s = AiErrorText.describe(new RuntimeException("Unable to resolve host \"api.example.com\""));
        assertTrue(s.startsWith("域名解析不了"));
    }

    @Test
    public void connectionDropIsRecognized() {
        assertTrue(AiErrorText.describe(new RuntimeException("Connection reset by peer")).startsWith("连接被中断"));
        assertTrue(AiErrorText.describe(new RuntimeException("unexpected end of stream (EOF)")).startsWith("连接被中断"));
    }

    @Test
    public void jsonParseFailureIsRecognized() {
        assertTrue(AiErrorText.describe(new RuntimeException("JSON error: expected value")).startsWith("返回内容解析失败"));
    }

    @Test
    public void toolUnsupportedIsRecognized() {
        String s = AiErrorText.describe(new RuntimeException("model does not support tool calls"));
        assertTrue(s.startsWith("该服务商/模型可能不支持工具调用"));
    }

    @Test
    public void unknownErrorFallsBackToClassAndMessage() {
        String s = AiErrorText.describe(new IllegalStateException("something odd"));
        assertEquals("IllegalStateException：something odd", s);
    }

    @Test
    public void emptyMessageFallsBackToClassName() {
        assertEquals("IllegalStateException", AiErrorText.describe(new IllegalStateException()));
    }

    @Test
    public void nullThrowableGivesUnknown() {
        assertEquals("未知错误", AiErrorText.describe(null));
    }

    @Test
    public void localDemoFallbackKeepsFailure() {
        assertEquals("AI接口失败，已用本地演示回复：boom",
                AiErrorText.localDemoFallback("boom"));
    }

    @Test
    public void localDemoFallbackKeepsNullAsText() {
        assertEquals("AI接口失败，已用本地演示回复：null",
                AiErrorText.localDemoFallback(null));
    }
}