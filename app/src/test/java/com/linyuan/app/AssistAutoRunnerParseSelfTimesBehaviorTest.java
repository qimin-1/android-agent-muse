package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.linyuan.app.assistant.AssistAutoRunner;

import java.lang.reflect.Method;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import org.json.JSONObject;
import org.junit.Test;

/**
 * 第 164 轮把 handleScheduleSelf 里的时间点解析抽成 parseSelfTimes 之后，用反射直接跑真逻辑
 * （org.json 是测试依赖，AssistTimerStore.norm 是纯字符串处理，JVM 里跑得动）。
 *
 * <p>这条解析决定「助手说给我定个几点几分」到底定到什么时候，错一小时用户就会在半夜被叫起来；
 * 中文逗号、旧字段名 time、空格、越界时间（25:90）这些都是真实输入里出现过的。
 */
public class AssistAutoRunnerParseSelfTimesBehaviorTest {

    private static final SimpleDateFormat FMT =
            new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);

    @SuppressWarnings("unchecked")
    private static List<Long> parse(String argsJson) throws Exception {
        Method m = AssistAutoRunner.class.getDeclaredMethod("parseSelfTimes", JSONObject.class);
        m.setAccessible(true);
        return (List<Long>) m.invoke(null, new JSONObject(argsJson));
    }

    private static String at(long millis) {
        return FMT.format(new Date(millis));
    }

    @Test
    public void delayMinutesMeansNowPlusThatManyMinutes() throws Exception {
        long before = System.currentTimeMillis();
        List<Long> ats = parse("{\"delay_minutes\":\"30\"}");
        long after = System.currentTimeMillis();
        assertEquals(1, ats.size());
        assertTrue("too early: " + ats.get(0), ats.get(0) >= before + 30 * 60_000L - 1000);
        assertTrue("too late: " + ats.get(0), ats.get(0) <= after + 30 * 60_000L + 1000);
    }

    @Test
    public void datePlusTimesSplitsEveryEntry() throws Exception {
        List<Long> ats = parse("{\"date\":\"2026-11-05\",\"times\":\"03:00, 09:30\"}");
        assertEquals(2, ats.size());
        assertEquals("2026-11-05 03:00", at(ats.get(0)));
        assertEquals("2026-11-05 09:30", at(ats.get(1)));
    }

    @Test
    public void chineseCommaWorksToo() throws Exception {
        List<Long> ats = parse("{\"date\":\"2026-11-05\",\"times\":\"03:00，09:30\"}");
        assertEquals(2, ats.size());
        assertEquals("2026-11-05 09:30", at(ats.get(1)));
    }

    @Test
    public void legacyTimeKeyStillWorks() throws Exception {
        List<Long> ats = parse("{\"date\":\"2026-11-05\",\"time\":\"07:15\"}");
        assertEquals(1, ats.size());
        assertEquals("2026-11-05 07:15", at(ats.get(0)));
    }

    @Test
    public void outOfRangeTimeIsClampedInsteadOfDropped() throws Exception {
        List<Long> ats = parse("{\"date\":\"2026-11-05\",\"times\":\"25:90\"}");
        assertEquals("25:90 应被 norm 夹到 23:59，而不是静默丢掉", 1, ats.size());
        assertEquals("2026-11-05 23:59", at(ats.get(0)));
    }

    @Test
    public void inputOrderIsPreserved() throws Exception {
        List<Long> ats = parse("{\"date\":\"2026-11-05\",\"times\":\"09:30, 03:00\"}");
        assertEquals(2, ats.size());
        assertEquals("2026-11-05 09:30", at(ats.get(0)));
        assertEquals("2026-11-05 03:00", at(ats.get(1)));
    }

    @Test
    public void garbageGivesNothingRatherThanAGuess() throws Exception {
        assertEquals(0, parse("{}").size());
        assertEquals(0, parse("{\"delay_minutes\":\"abc\"}").size());
        assertEquals(0, parse("{\"date\":\"2026-11-05\"}").size());
        assertEquals(0, parse("{\"times\":\"03:00\"}").size());
        assertEquals(0, parse("{\"delay_minutes\":\"\",\"date\":\"\",\"times\":\"\"}").size());
    }
}
