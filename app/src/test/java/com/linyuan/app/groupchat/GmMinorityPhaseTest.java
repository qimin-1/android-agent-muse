package com.linyuan.app.groupchat;

import com.linyuan.app.data.AppDatabase;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class GmMinorityPhaseTest {

    private static final int SPLIT = 3;

    @Test
    public void doesNotActivateBeforeSplitRound() {
        assertEquals(GmMinorityPhase.Step.NONE,
                GmMinorityPhase.decide(false, 1, SPLIT, 1, false));
        assertEquals(GmMinorityPhase.Step.NONE,
                GmMinorityPhase.decide(false, 2, SPLIT, 2, false));
    }

    @Test
    public void activatesAtSplitRoundWhenMinorityExists() {
        assertEquals(GmMinorityPhase.Step.ACTIVATE,
                GmMinorityPhase.decide(false, SPLIT, SPLIT, 1, false));
        assertEquals(GmMinorityPhase.Step.ACTIVATE,
                GmMinorityPhase.decide(false, 9, SPLIT, 2, false));
    }

    @Test
    public void staysNoneWhenNoMinorityAtOrAfterSplitRound() {
        assertEquals(GmMinorityPhase.Step.NONE,
                GmMinorityPhase.decide(false, SPLIT, SPLIT, 0, false));
        assertEquals(GmMinorityPhase.Step.NONE,
                GmMinorityPhase.decide(false, 7, SPLIT, 0, true));
    }

    @Test
    public void keepsRunningWhileMinorityRemains() {
        assertEquals(GmMinorityPhase.Step.NONE,
                GmMinorityPhase.decide(true, 5, SPLIT, 1, false));
        assertEquals(GmMinorityPhase.Step.NONE,
                GmMinorityPhase.decide(true, 5, SPLIT, 2, false));
    }

    @Test
    public void endsOnlyWhenMinorityGoneAndEveryoneConfirmed() {
        assertEquals(GmMinorityPhase.Step.END,
                GmMinorityPhase.decide(true, 6, SPLIT, 0, true));
    }

    @Test
    public void doesNotEndWhenMinorityGoneButNotConverged() {
        assertEquals(GmMinorityPhase.Step.NONE,
                GmMinorityPhase.decide(true, 6, SPLIT, 0, false));
    }

    @Test
    public void alreadyInPhaseIgnoresSplitRound() {
        // 续议阶段一旦进入，轮次门槛不再约束收尾判定
        assertEquals(GmMinorityPhase.Step.END,
                GmMinorityPhase.decide(true, 1, SPLIT, 0, true));
    }

    /** 与真实调用处同一套输入：先由 GmRoundPlan 算少数派，再交给状态机判定。 */
    @Test
    public void roundPlanAndPhaseAgreeOnActivation() {
        AppDatabase.GmMember a = member(1, "甲");
        AppDatabase.GmMember b = member(2, "乙");
        AppDatabase.GmMember c = member(3, "丙");
        List<AppDatabase.GmMember> ordered = Arrays.asList(a, b, c);

        // 三位活跃、两位确认 → 乙是少数派，够轮次就激活
        List<AppDatabase.GmMember> minority = GmRoundPlan.minority(
                ordered, 2, Collections.singletonList("乙"));
        assertEquals(1, minority.size());
        assertEquals(GmMinorityPhase.Step.ACTIVATE,
                GmMinorityPhase.decide(false, SPLIT, SPLIT, minority.size(), false));

        // 轮次不够时同样的少数派不激活
        assertEquals(GmMinorityPhase.Step.NONE,
                GmMinorityPhase.decide(false, SPLIT - 1, SPLIT, minority.size(), false));

        // 全部确认 → 没有少数派，续议中判定为收尾
        List<AppDatabase.GmMember> none = GmRoundPlan.minority(ordered, 3, Collections.emptyList());
        assertEquals(0, none.size());
        assertEquals(GmMinorityPhase.Step.END,
                GmMinorityPhase.decide(true, SPLIT + 1, SPLIT, none.size(), true));
    }

    private static AppDatabase.GmMember member(long id, String name) {
        AppDatabase.GmMember m = new AppDatabase.GmMember();
        m.id = id;
        m.name = name;
        m.active = true;
        return m;
    }
}
