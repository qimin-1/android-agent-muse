package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r593：锁定实时成员卡片的输入后缀、三段标题与降级计数。 */
public class GmLiveMemberCardTextTest {

    @Test
    public void typingSuffixKeepsLeadingSpaces() {
        assertEquals("  ✍️ 正在输入…", GmLiveMemberCardText.typingSuffix());
        assertTrue(GmLiveMemberCardText.typingSuffix().startsWith("  "));
    }

    @Test
    public void sectionTags() {
        assertEquals("💭 思考过程", GmLiveMemberCardText.thoughtTag());
        assertEquals("🔧 工具调用", GmLiveMemberCardText.toolTag());
        assertEquals("💬 回复", GmLiveMemberCardText.replyTag());
    }

    @Test
    public void fallbackCountCarriesBothNumbers() {
        assertEquals("（2/5 条降级）", GmLiveMemberCardText.fallbackCount(2, 5));
        assertEquals("（0/0 条降级）", GmLiveMemberCardText.fallbackCount(0, 0));
    }

    @Test
    public void degradedPrefix() {
        assertEquals("⚠ 降级 · ", GmLiveMemberCardText.degradedPrefix());
    }

    @Test
    public void adminThinkingCarriesPilotEmoji() {
        assertEquals("\ud83e\uddd1\u200d\u2708\ufe0f 管理员 思考中…",
                GmLiveMemberCardText.adminThinking());
        assertTrue(GmLiveMemberCardText.adminThinking().endsWith(" 管理员 思考中…"));
    }
}