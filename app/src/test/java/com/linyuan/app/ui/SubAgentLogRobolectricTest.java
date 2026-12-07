package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

/**
 * 子智能体运行记录（SharedPreferences 持久化）：写入即最新在前、满 60 条淘汰最旧、
 * 损坏 JSON 不崩、时间/耗时/类型文案。
 *
 * <p>这类记录是失败复盘唯一的证据来源（成功与否、几步、耗时、教训）。全部用真实
 * SharedPreferences 跑，断言的是回读后的数据，不是内存对象。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SubAgentLogRobolectricTest {

    private static final String SUB = "sub-1";

    private Activity activity;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        SubAgentLog.clear(activity, SUB);
    }

    @Test
    public void blankIdIsFilledBeforePersisting() {
        SubAgentLog.Run r = run("", "ok");
        SubAgentLog.add(activity, SUB, r);

        assertTrue(r.id.startsWith("run_"));
        List<SubAgentLog.Run> all = SubAgentLog.list(activity, SUB);
        assertEquals(1, all.size());
        assertEquals(r.id, all.get(0).id);
    }

    @Test
    public void newestRunComesFirstAndEveryFieldSurvives() {
        SubAgentLog.Run first = run("a", "ok");
        first.costMs = 1500L;
        first.caller = "main";
        first.task = "拉取日志";
        first.summary = "拿到 3 条错误";
        first.nodes = 7;
        first.lesson = "先看时间戳";
        SubAgentLog.Node n = new SubAgentLog.Node();
        n.type = "ACT";
        n.judge = "先确认文件在不在";
        n.action = "读取";
        n.result = "存在";
        n.remark = "";
        first.steps.add(n);
        SubAgentLog.add(activity, SUB, first);

        SubAgentLog.Run second = run("b", "error");
        SubAgentLog.add(activity, SUB, second);

        List<SubAgentLog.Run> all = SubAgentLog.list(activity, SUB);
        assertEquals(2, all.size());
        assertEquals("最新的在最前", "b", all.get(0).id);
        SubAgentLog.Run back = all.get(1);
        assertEquals("a", back.id);
        assertEquals(1500L, back.costMs);
        assertEquals("main", back.caller);
        assertEquals("拉取日志", back.task);
        assertEquals("拿到 3 条错误", back.summary);
        assertEquals(7, back.nodes);
        assertEquals("先看时间戳", back.lesson);
        assertEquals(1, back.steps.size());
        assertEquals("先确认文件在不在", back.steps.get(0).judge);
        assertEquals("读取", back.steps.get(0).action);
        assertEquals("存在", back.steps.get(0).result);
    }

    @Test
    public void runsAreCappedAtSixtyAndDropTheOldest() {
        for (int i = 0; i < 61; i++) {
            SubAgentLog.add(activity, SUB, run("r" + i, "ok"));
        }
        List<SubAgentLog.Run> all = SubAgentLog.list(activity, SUB);
        assertEquals(60, all.size());
        assertEquals("r60", all.get(0).id);
        assertEquals("r1", all.get(59).id);
        for (SubAgentLog.Run r : all) {
            assertFalse("最旧的 r0 应被淘汰", "r0".equals(r.id));
        }
    }

    @Test
    public void clearOnlyAffectsTheGivenSubAgent() {
        SubAgentLog.add(activity, "s1", run("a", "ok"));
        SubAgentLog.add(activity, "s2", run("b", "ok"));
        SubAgentLog.clear(activity, "s1");

        assertEquals(0, SubAgentLog.list(activity, "s1").size());
        assertEquals(1, SubAgentLog.list(activity, "s2").size());
    }

    @Test
    public void corruptJsonReadsAsEmptyInsteadOfCrashing() {
        activity.getSharedPreferences("assistant_panel", Context.MODE_PRIVATE)
                .edit().putString("subagent_log_" + SUB, "[{not json").commit();
        assertEquals(0, SubAgentLog.list(activity, SUB).size());
    }

    @Test
    public void nullAndEmptySubIdShareOneBucket() {
        SubAgentLog.add(activity, null, run("n", "ok"));
        assertEquals(1, SubAgentLog.list(activity, null).size());
        assertEquals("null 与空串落同一个 key", 1, SubAgentLog.list(activity, "").size());
    }

    @Test
    public void fmtTimeHidesNonPositiveAndFormatsTheRest() {
        assertEquals("", SubAgentLog.fmtTime(0L));
        assertEquals("", SubAgentLog.fmtTime(-5L));
        assertTrue(SubAgentLog.fmtTime(1_700_000_000_000L).matches("\\d{2}-\\d{2} \\d{2}:\\d{2}"));
    }

    @Test
    public void fmtCostSwitchesUnitsAtTheBoundaries() {
        assertEquals("", SubAgentLog.fmtCost(0L));
        assertEquals("1ms", SubAgentLog.fmtCost(1L));
        assertEquals("999ms", SubAgentLog.fmtCost(999L));
        assertEquals("1s", SubAgentLog.fmtCost(1000L));
        assertEquals("59s", SubAgentLog.fmtCost(59_000L));
        assertEquals("1m0s", SubAgentLog.fmtCost(60_000L));
        assertEquals("2m5s", SubAgentLog.fmtCost(125_000L));
    }

    @Test
    public void typeNameMapsTheSixStepCodesAndPassesOthersThrough() {
        assertEquals("判断", SubAgentLog.typeName("DECIDE"));
        assertEquals("动作", SubAgentLog.typeName("ACT"));
        assertEquals("获知", SubAgentLog.typeName("OBSERVE"));
        assertEquals("改动", SubAgentLog.typeName("MUTATE"));
        assertEquals("异常", SubAgentLog.typeName("EXCEPTION"));
        assertEquals("产出", SubAgentLog.typeName("OUTPUT"));
        assertEquals("教训", SubAgentLog.typeName("LEARN"));
        assertEquals("自定义", SubAgentLog.typeName("自定义"));
        assertEquals("动作", SubAgentLog.typeName(null));
        assertEquals("动作", SubAgentLog.typeName(""));
    }

    @Test
    public void okOnlyAcceptsTheOkOutcome() {
        assertTrue(run("x", "ok").ok());
        assertFalse(run("x", "error").ok());
        assertFalse(run("x", "").ok());
    }

    private static SubAgentLog.Run run(String id, String outcome) {
        SubAgentLog.Run r = new SubAgentLog.Run();
        r.id = id;
        r.at = 1_700_000_000_000L;
        r.outcome = outcome;
        return r;
    }
}