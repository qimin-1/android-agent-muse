package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Behavior tests for browser island status normalization. */
public class IslandStatusTextTest {

    @Test
    public void blankStatusFallsBack() {
        assertEquals("正在处理…", IslandStatusText.normalize(null));
        assertEquals("正在处理…", IslandStatusText.normalize(""));
        assertEquals("正在处理…", IslandStatusText.normalize("   "));
    }

    @Test
    public void plainTextIsTrimmed() {
        assertEquals("正在搜索", IslandStatusText.normalize("  正在搜索  "));
    }

    @Test
    public void leadingStatusEmojiIsStripped() {
        assertEquals("搜索中", IslandStatusText.normalize("⏳搜索中"));
    }

    @Test
    public void repeatedLeadingEmojiAndSpacesAreStripped() {
        assertEquals("完成", IslandStatusText.normalize("✅ 💬 完成"));
    }

    @Test
    public void variationSelectorAtTheStartIsStripped() {
        assertEquals("正常", IslandStatusText.normalize("\uFE0F正常"));
    }

    @Test
    public void unknownLeadingEmojiAndInnerEmojiAreKept() {
        assertEquals("😀 hi", IslandStatusText.normalize("😀 hi"));
        assertEquals("正在😀处理", IslandStatusText.normalize("正在😀处理"));
    }

    @Test
    public void statusEmojiSetMatchesTheIslandUi() {
        int[] stripped = {0x23F3, 0x1F4AD, 0x1F527, 0x2705, 0x1F4DE, 0x1F4AC, 0x26A0, 0xFE0F};
        for (int cp : stripped) {
            assertTrue("cp=" + Integer.toHexString(cp), IslandStatusText.isStatusEmoji(cp));
        }
        assertFalse(IslandStatusText.isStatusEmoji('a'));
        assertFalse(IslandStatusText.isStatusEmoji(0x1F600));
    }

    @Test
    public void processingIsExact() {
        assertEquals("正在处理…", IslandStatusText.processing());
    }

    @Test
    public void navigationKeepsStatus() {
        assertEquals("导航：前方右转", IslandStatusText.navigation("前方右转"));
    }

    @Test
    public void navigationKeepsNullAsText() {
        assertEquals("导航：null", IslandStatusText.navigation(null));
    }
}