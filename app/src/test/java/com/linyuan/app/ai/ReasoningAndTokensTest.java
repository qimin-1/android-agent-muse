package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 思考档位映射与 token 估算：纯函数，改错会让请求参数/上下文预算整体偏移。 */
public class ReasoningAndTokensTest {

    @Test
    public void clampLevelKeepsValidLevels() {
        for (int i = 0; i <= ReasoningNegotiator.LEVEL_MAX; i++) {
            assertEquals(i, ReasoningNegotiator.clampLevel(i));
        }
    }

    @Test
    public void clampLevelBoundsOutOfRange() {
        assertEquals(ReasoningNegotiator.LEVEL_OFF, ReasoningNegotiator.clampLevel(-0));
        assertEquals(ReasoningNegotiator.LEVEL_OFF, ReasoningNegotiator.clampLevel(-9));
        assertEquals(ReasoningNegotiator.LEVEL_MAX, ReasoningNegotiator.clampLevel(99));
    }

    @Test
    public void levelNameUsesClampedLevel() {
        assertEquals("关", ReasoningNegotiator.levelName(-3));
        assertEquals("关", ReasoningNegotiator.levelName(ReasoningNegotiator.LEVEL_OFF));
        assertEquals("Ultra", ReasoningNegotiator.levelName(ReasoningNegotiator.LEVEL_MAX));
        assertEquals("Ultra", ReasoningNegotiator.levelName(99));
        assertEquals(ReasoningNegotiator.LEVEL_COUNT, ReasoningNegotiator.levelNames().length);
    }

    @Test
    public void rungForMapsLevelsOntoLadderInOrder() {
        String[] expected = {"none", "low", "medium", "high", "xhigh", "max"};
        for (int i = 0; i < expected.length; i++) {
            assertEquals(expected[i], ReasoningNegotiator.rungFor(i));
        }
    }

    @Test
    public void ladderDepthGrowsWithLevelAndCapsAtTop() {
        assertEquals(1, ReasoningNegotiator.ladderDepth(0));
        int prev = 0;
        for (int i = 1; i <= ReasoningNegotiator.LEVEL_MAX; i++) {
            int d = ReasoningNegotiator.ladderDepth(i);
            assertTrue("档位 " + i + " 的降档链不应变短", d >= prev);
            assertTrue(d <= ReasoningNegotiator.LADDER.length);
            prev = d;
        }
        assertEquals(ReasoningNegotiator.LADDER.length - 1,
                ReasoningNegotiator.ladderDepth(ReasoningNegotiator.LEVEL_MAX));
    }

    @Test
    public void budgetIsZeroAtOffAndGrowsWithLevel() {
        assertEquals(0, ReasoningNegotiator.budgetFor(ReasoningNegotiator.LEVEL_OFF));
        int prev = 0;
        for (int i = 1; i <= ReasoningNegotiator.LEVEL_MAX; i++) {
            int b = ReasoningNegotiator.budgetFor(i);
            assertTrue("档位 " + i + " 的预算应大于上一档", b > prev);
            prev = b;
        }
    }

    @Test
    public void estimateTokensHandlesEmptyAndAscii() {
        assertEquals(0, AiClient.estimateTokensText(null));
        assertEquals(0, AiClient.estimateTokensText(""));
        assertEquals(1, AiClient.estimateTokensText("abcd"));
        assertEquals(2, AiClient.estimateTokensText("abcdefgh"));
        assertEquals(5, AiClient.estimateTokensText("abcdefghijklmnopqrst"));
    }

    @Test
    public void estimateTokensCountsCjkHeavierThanAscii() {
        assertEquals(3, AiClient.estimateTokensText("你好"));
        assertEquals(2, AiClient.estimateTokensText("a你"));
        assertTrue(AiClient.estimateTokensText("你好世界")
                > AiClient.estimateTokensText("abcd"));
    }

    @Test
    public void estimateTokensNeverReturnsZeroForNonEmptyText() {
        assertEquals(1, AiClient.estimateTokensText("a"));
        assertEquals(2, AiClient.estimateTokensText("你"));
    }
}
