package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 工具错误文案的行为测试。 */
public class ToolErrorTextTest {

    @Test
    public void unknownAndExecutionFailureAreExact() {
        assertEquals("未知错误", ToolErrorText.unknown());
        assertEquals("{\"error\":\"工具执行失败\"}", ToolErrorText.executionFailedJson());
    }

    @Test
    public void truncatedSuffixIsExact() {
        assertEquals("…（已截断）", ToolErrorText.truncatedSuffix());
    }

    @Test
    public void badJsonExplanationKeepsRawArguments() {
        assertEquals("工具参数不是合法 JSON，这次调用**没有执行**。请用完整合法的 JSON 重新发起调用。"
                        + "收到的原始参数分片：{\"a\":",
                ToolErrorText.badJsonExplanation("{\"a\":"));
        assertEquals("工具参数不是合法 JSON，这次调用**没有执行**。请用完整合法的 JSON 重新发起调用。"
                        + "收到的原始参数分片：",
                ToolErrorText.badJsonExplanation(""));
    }

    @Test
    public void badJsonFallbackJsonIsExact() {
        assertEquals("{\"error\":\"工具参数不是合法 JSON，这次调用没有执行，请重新发起\"}",
                ToolErrorText.badJsonJson());
    }
}