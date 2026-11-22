package com.linyuan.app.core;

/** 记忆 / 知识检索结果块的纯拼装，便于在 JVM 上断言标点与兜底规则。 */
public final class ContextBlockText {

    private ContextBlockText() { }

    public static String entityBlock(String type, String name, String attributes) {
        return "[实体:" + type + "] " + name
                + (attributes != null && !attributes.isEmpty() && !attributes.equals("null")
                        ? " — " + attributes : "");
    }

    public static String knowledgeBlock(String head, int chunkIndex, String chunk) {
        return "[知识库 " + head + " #" + chunkIndex + "] " + chunk.trim();
    }
}
