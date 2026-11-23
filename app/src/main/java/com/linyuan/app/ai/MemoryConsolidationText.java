package com.linyuan.app.ai;

/**
 * 长期记忆整理（MemoryConsolidation）的三条响应校验错误（r603 收口）。
 */
public final class MemoryConsolidationText {

    private MemoryConsolidationText() {
    }

    public static String emptyResponse() {
        return "模型没有返回内容";
    }

    public static String badStructure() {
        return "模型返回结构异常";
    }

    public static String notJson() {
        return "模型返回的不是 JSON";
    }
}