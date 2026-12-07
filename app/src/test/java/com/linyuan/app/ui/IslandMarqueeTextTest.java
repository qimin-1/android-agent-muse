package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * 灵动岛跑马灯文本（IslandMarqueeText，0% → 实测，纯函数）。
 *
 * <p>两个容易出事的点：截尾必须保留尾部（`…` 在最前），且不能把 emoji 的代理对劈成半个
 * （否则界面会渲染成乱码方块）；思考点的数量按 400ms 一格、到顶回 0。
 */
public class IslandMarqueeTextTest {

    @Test
    public void tailReturnsShortTextUntouched() {
        assertEquals("", IslandMarqueeText.tail(null, 10));
        assertEquals("", IslandMarqueeText.tail("", 10));
        assertEquals("abc", IslandMarqueeText.tail("abc", 10));
        assertEquals("恰好等于上限", "abcdefghij", IslandMarqueeText.tail("abcdefghij", 10));
    }

    @Test
    public void tailKeepsTheEndAndFlattensNewlines() {
        String got = IslandMarqueeText.tail("第一行\n第二行第三行", 5);
        assertTrue(got, got.startsWith("…"));
        assertEquals("…二行第三行", got);

        String flat = IslandMarqueeText.tail("a\nb", 10);
        assertEquals("换行压成空格", "a b", flat);
    }

    @Test
    public void tailNeverSplitsASurrogatePair() {
        String emoji = "\uD83D\uDE00";          // 😀
        // "abc😀" 共 5 个 char；max=1 时 start 正好落在低位代理上
        String got = IslandMarqueeText.tail("abc" + emoji, 1);

        assertEquals("整颗 emoji 一起留下", "…" + emoji, got);
        assertFalseHalfSurrogate(got);
    }

    @Test
    public void tailStaysStableOnExactBoundaries() {
        String emoji = "\uD83D\uDE00";
        String text = "abcd" + emoji;
        // start 落在高位代理上：不需要前移，但仍必须整颗留下
        String got = IslandMarqueeText.tail(text, 2);
        assertEquals("…" + emoji, got);
        assertFalseHalfSurrogate(got);
    }

    @Test
    public void thinkingDotsCycleEveryFourHundredMillis() {
        assertEquals("", IslandMarqueeText.dots(0, 3));
        assertEquals("·", IslandMarqueeText.dots(400, 3));
        assertEquals("··", IslandMarqueeText.dots(800, 3));
        assertEquals("···", IslandMarqueeText.dots(1200, 3));
        assertEquals("到顶回空", "", IslandMarqueeText.dots(1600, 3));
        assertEquals("不属于 400 的整数倍也不多给", "·", IslandMarqueeText.dots(799, 3));
        assertEquals("max=0 永远空", "", IslandMarqueeText.dots(1200, 0));
    }

    private static void assertFalseHalfSurrogate(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isHighSurrogate(c)) {
                assertTrue("高位代理必须跟着低位", i + 1 < s.length()
                        && Character.isLowSurrogate(s.charAt(i + 1)));
            } else if (Character.isLowSurrogate(c)) {
                assertTrue("低位代理前面必须有高位", i > 0
                        && Character.isHighSurrogate(s.charAt(i - 1)));
            }
        }
    }
}