package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ContextUsageTextTest {

    @Test
    public void buildPrintsBulletsCapsAndRemainder() {
        String expected = "这个助手自己的三本记忆 + 自述 + 这一段对话，都算在这里。\n\n"
                + "\uD83D\uDDC2 序（偏好/规则/技能）: 1.2万 / 10万 tok\n"
                + "\uD83D\uDCCB 事（做过的事与结果）: 500 / 2万 tok\n"
                + "\u2696\uFE0F 判（判断与规则变更）: 300 / 2万 tok\n"
                + "\uD83E\uDE9E 自述（私人笔记）: 0 / 10万 tok\n"
                + "\uD83D\uDCAC 这段对话: 800 / 40万 tok\n\n"
                + "总占用: 1.3万 / 100万 tok（1%）\n"
                + "剩余可用: 98.6万 tok\n";
        assertEquals(expected, ContextUsageText.build(
                12000, 100000, 500, 20000, 300, 20000, 0, 100000,
                800, 400000, 13600, 1000000, 1));
    }

    @Test
    public void buildKeepsPlainNumbersBelowTenThousand() {
        String out = ContextUsageText.build(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 999, 10000, 9);
        assertTrue(out.contains("总占用: 999 / 1万 tok（9%）"));
    }

    @Test
    public void remainingNeverGoesNegative() {
        String out = ContextUsageText.build(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 200, 100, 200);
        assertTrue(out.endsWith("剩余可用: 0 tok\n"));
    }
}
