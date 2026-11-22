package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ContextBlockTextTest {

    @Test
    public void entityBlockKeepsAttributesAfterDash() {
        assertEquals("[实体:人物] 小明 — 爱吃鱼",
                ContextBlockText.entityBlock("人物", "小明", "爱吃鱼"));
    }

    @Test
    public void entityBlockDropsEmptyAndNullAttributes() {
        assertEquals("[实体:人物] 小明", ContextBlockText.entityBlock("人物", "小明", ""));
        assertEquals("[实体:人物] 小明", ContextBlockText.entityBlock("人物", "小明", null));
        assertEquals("[实体:人物] 小明", ContextBlockText.entityBlock("人物", "小明", "null"));
    }

    @Test
    public void knowledgeBlockKeepsHeadIndexAndTrims() {
        assertEquals("[知识库 手册 #2] 正文",
                ContextBlockText.knowledgeBlock("手册", 2, "  正文  "));
    }
}
