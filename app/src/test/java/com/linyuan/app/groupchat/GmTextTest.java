package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

/** 群聊展示辅助：拼名字、退化检测。 */
public class GmTextTest {

    @Test
    public void joinNamesKeepsOrderAndTruncates() {
        assertEquals("", GmText.joinNames(null, 3));
        assertEquals("", GmText.joinNames(Collections.emptyList(), 3));
        assertEquals("甲、乙", GmText.joinNames(Arrays.asList("甲", "乙"), 3));
        assertEquals("甲、乙…等 3 人", GmText.joinNames(Arrays.asList("甲", "乙", "丙"), 2));
    }

    @Test
    public void degenerateNeedsLengthAndRepeatedSample() {
        assertFalse(GmText.isLikelyDegenerate(null));
        assertFalse(GmText.isLikelyDegenerate("短文本"));
        StringBuilder normal = new StringBuilder();
        for (int i = 0; i < 2000; i++) normal.append("第").append(i).append("句。");
        assertFalse(GmText.isLikelyDegenerate(normal.toString()));
        String looped = "A".repeat(5000);
        assertTrue(GmText.isLikelyDegenerate(looped));
    }
}
