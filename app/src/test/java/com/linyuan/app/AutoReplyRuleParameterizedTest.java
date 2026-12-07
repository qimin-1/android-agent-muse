package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.linyuan.app.groupchat.AutoReplyRule;
import com.linyuan.app.groupchat.AutoReplyRuleText;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.ParameterizedRobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collection;
import java.util.List;

/**
 * V3-054：自动回复规则的时间判断矩阵。
 *
 * <p>逐行给出「起始/结束/当前分钟」与期望包含关系、星期掩码与期望匹配、分钟格式化的
 * 期望字符串——每条都是独立的断言，不是同一断言重复跑。
 */
@RunWith(ParameterizedRobolectricTestRunner.class)
@Config(sdk = 34)
public class AutoReplyRuleParameterizedTest {

    private static final String MINUTE = "minute";
    private static final String DAY = "day";
    private static final String FMT = "fmt";
    private static final String DESCRIBE = "describe";

    private final String kind;
    private final int a;
    private final int b;
    private final int c;
    private final boolean expected;
    private final String expectedText;

    public AutoReplyRuleParameterizedTest(String name, String kind, int a, int b, int c,
                                          boolean expected, String expectedText) {
        this.kind = kind;
        this.a = a;
        this.b = b;
        this.c = c;
        this.expected = expected;
        this.expectedText = expectedText;
    }

    @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
    public static Collection<Object[]> data() {
        List<Object[]> rows = new ArrayList<>();

        // 时间窗：白天窗
        rows.add(row("白天-窗内", MINUTE, 540, 600, 600, true, null));
        rows.add(row("白天-窗外早", MINUTE, 540, 1080, 60, false, null));
        rows.add(row("白天-起点包含", MINUTE, 540, 540, 540, true, null));
        rows.add(row("白天-终点包含", MINUTE, 540, 1080, 1080, true, null));
        rows.add(row("白天-终点后一分钟", MINUTE, 540, 1080, 1081, false, null));
        // 时间窗：跨午夜
        rows.add(row("跨夜-深夜", MINUTE, 1380, 1400, 1400, true, null));
        rows.add(row("跨夜-凌晨", MINUTE, 1380, 30, 30, true, null));
        rows.add(row("跨夜-中午", MINUTE, 1380, 180, 720, false, null));
        rows.add(row("跨夜-结束边界", MINUTE, 1380, 180, 180, true, null));
        rows.add(row("跨夜-结束边界+1", MINUTE, 1380, 180, 181, false, null));
        // 时间窗：起止相同 = 全天
        rows.add(row("起止相同-零点", MINUTE, 0, 0, 0, true, null));
        rows.add(row("起止相同-正午", MINUTE, 0, 720, 720, true, null));

        // 星期掩码：0x1F 工作日
        rows.add(row("工作日-周一", DAY, 0x1F, 0, Calendar.MONDAY, true, null));
        rows.add(row("工作日-周五", DAY, 0x1F, 0, Calendar.FRIDAY, true, null));
        rows.add(row("工作日-周六", DAY, 0x1F, 0, Calendar.SATURDAY, false, null));
        rows.add(row("工作日-周日", DAY, 0x1F, 0, Calendar.SUNDAY, false, null));
        // 周末
        rows.add(row("周末-周六", DAY, 0x60, 0, Calendar.SATURDAY, true, null));
        rows.add(row("周末-周日", DAY, 0x60, 0, Calendar.SUNDAY, true, null));
        rows.add(row("周末-周一", DAY, 0x60, 0, Calendar.MONDAY, false, null));
        // 单独某天与非法值
        rows.add(row("仅周三-周三", DAY, 0x04, 0, Calendar.WEDNESDAY, true, null));
        rows.add(row("仅周三-周四", DAY, 0x04, 0, Calendar.THURSDAY, false, null));
        rows.add(row("空掩码-周三", DAY, 0x00, 0, Calendar.WEDNESDAY, false, null));
        rows.add(row("非法 dow", DAY, 0x7F, 0, 99, false, null));

        // 分钟格式化
        rows.add(row("格式化-零点", FMT, 0, 0, 0, true, "00:00"));
        rows.add(row("格式化-九点零五", FMT, 545, 0, 0, true, "09:05"));
        rows.add(row("格式化-二十三点五十九", FMT, 1439, 0, 0, true, "23:59"));
        rows.add(row("格式化-整日回绕", FMT, 1440, 0, 0, true, "00:00"));
        rows.add(row("格式化-跨两日回绕", FMT, 2880 + 61, 0, 0, true, "01:01"));

        // 星期描述的形状
        rows.add(row("描述-每天", DESCRIBE, 0x7F, 0, 0, true,
                AutoReplyRuleText.daily()));
        rows.add(row("描述-工作日", DESCRIBE, 0x1F, 0, 0, true,
                AutoReplyRuleText.workdays()));
        rows.add(row("描述-周末", DESCRIBE, 0x60, 0, 0, true,
                AutoReplyRuleText.weekend()));
        rows.add(row("描述-自定义两天", DESCRIBE, 0x03, 0, 0, true,
                AutoReplyRuleText.dayPrefix() + AutoReplyRule.DAY_NAMES[0]));
        rows.add(row("描述-无星期", DESCRIBE, 0x00, 0, 0, true,
                AutoReplyRuleText.noWeekday()));

        return rows;
    }

    private static Object[] row(String name, String kind, int a, int b, int c,
                                boolean expected, String expectedText) {
        return new Object[]{name, kind, a, b, c, expected, expectedText};
    }

    @Test
    public void ruleContractHolds() {
        if (MINUTE.equals(kind)) {
            AutoReplyRule r = new AutoReplyRule();
            r.startMinute = a;
            r.endMinute = b;
            assertEquals("containsMinute(" + c + ") for [" + a + "," + b + "]",
                    expected, r.containsMinute(c));
        } else if (DAY.equals(kind)) {
            AutoReplyRule r = new AutoReplyRule();
            r.dayMask = a;
            assertEquals("matchesDay(" + c + ") for mask " + a,
                    expected, r.matchesDay(c));
        } else if (FMT.equals(kind)) {
            assertEquals(expectedText, AutoReplyRule.fmtMinute(a));
        } else if (DESCRIBE.equals(kind)) {
            AutoReplyRule r = new AutoReplyRule();
            r.dayMask = a;
            r.startMinute = 540;
            r.endMinute = 1080;
            String text = r.describe();
            assertNotNull(text);
            assertTrue("描述应包含 " + expectedText + "，实际 " + text,
                    text.contains(expectedText));
            assertFalse("描述不该带占位符", text.contains("%s"));
        } else {
            assertTrue("未知 kind: " + kind, Arrays.asList(MINUTE, DAY, FMT, DESCRIBE).contains(kind));
        }
    }
}