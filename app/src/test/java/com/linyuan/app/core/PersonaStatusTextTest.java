package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 人格档案状态文案的行为测试。 */
public class PersonaStatusTextTest {

    private static final String EMPTY =
            "尚未蒸馏。点「立即蒸馏」，模型会分析你的所有对话（单聊 + 群聊），"
                    + "提炼出你的思维方式（表达习惯 / 心智模型 / 决策规则 / 价值观）。";

    @Test
    public void blankProfileShowsTheEmptyHint() {
        assertEquals(EMPTY, PersonaStatusText.build(null, 0, 0L));
        assertEquals(EMPTY, PersonaStatusText.build("", 0, 0L));
        assertEquals(EMPTY, PersonaStatusText.build("   ", 99, 123L));
    }

    @Test
    public void profileWithoutTimeShowsCountAndPreview() {
        assertEquals("已蒸馏 12 条对话\n\n档案预览：\nabc",
                PersonaStatusText.build("abc", 12, 0L));
    }

    @Test
    public void profileWithTimeAddsLocalFormat() {
        String text = PersonaStatusText.build("abc", 7, 1700000000000L);
        assertTrue(text.startsWith("已蒸馏 7 条对话（"));
        assertTrue(text.matches("已蒸馏 7 条对话（\\d+月\\d+日 \\d{2}:\\d{2}）\\n\\n档案预览：\\nabc"));
    }

    @Test
    public void previewIsCappedAtTwoHundredChars() {
        StringBuilder profile = new StringBuilder();
        for (int i = 0; i < 250; i++) {
            profile.append('x');
        }
        String text = PersonaStatusText.build(profile.toString(), 3, 0L);
        assertTrue(text.endsWith("…"));
        assertEquals(200, text.substring(text.indexOf("档案预览：\n") + "档案预览：\n".length(),
                text.length() - 1).length());
    }

    @Test
    public void exactlyTwoHundredCharsHasNoEllipsis() {
        StringBuilder profile = new StringBuilder();
        for (int i = 0; i < 200; i++) {
            profile.append('y');
        }
        String text = PersonaStatusText.build(profile.toString(), 3, 0L);
        assertFalse(text.endsWith("…"));
        assertTrue(text.endsWith(profile.toString()));
    }

    @Test
    public void shortProfileKeepsVerbatimText() {
        String profile = "第一行\n第二行";
        assertEquals("已蒸馏 1 条对话\n\n档案预览：\n" + profile,
                PersonaStatusText.build(profile, 1, 0L));
    }

    @Test
    public void countIsPrintedEvenWhenZero() {
        assertTrue(PersonaStatusText.build("p", 0, 0L).startsWith("已蒸馏 0 条对话"));
    }

    @Test
    public void negativeOrZeroTimeIsTreatedAsMissing() {
        assertFalse(PersonaStatusText.build("p", 1, -1L).contains("（"));
    }
}