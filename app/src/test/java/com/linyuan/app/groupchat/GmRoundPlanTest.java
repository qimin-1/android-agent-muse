package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.linyuan.app.data.AppDatabase;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 每轮排程：成员排序、少数派筛选、重复提问判定。 */
public class GmRoundPlanTest {

    @Test
    public void explicitSortOrderWinsOverGroupAndId() {
        AppDatabase.GmMember a = member(1, "普通角色", 0);
        AppDatabase.GmMember b = member(2, "总协调", 5);
        AppDatabase.GmMember c = member(3, "安全审查", 0);

        List<AppDatabase.GmMember> out = GmRoundPlan.orderMembers(Arrays.asList(a, b, c));
        assertEquals(2L, out.get(0).id);
        assertEquals(1L, out.get(1).id);
        assertEquals(3L, out.get(2).id);
    }

    @Test
    public void unsetSortOrderFallsBackToGroupThenId() {
        AppDatabase.GmMember explorer1 = member(10, "普通角色", 0);
        AppDatabase.GmMember challenger = member(7, "可行性分析师", 0);
        AppDatabase.GmMember explorer2 = member(3, "创意专家", 0);
        AppDatabase.GmMember summarizer = member(9, "风险定级专家", 0);

        List<AppDatabase.GmMember> out = GmRoundPlan.orderMembers(
                Arrays.asList(explorer1, challenger, explorer2, summarizer));
        assertEquals(3L, out.get(0).id);
        assertEquals(10L, out.get(1).id);
        assertEquals(7L, out.get(2).id);
        assertEquals(9L, out.get(3).id);
    }

    @Test
    public void orderMembersDoesNotMutateInput() {
        AppDatabase.GmMember a = member(2, "乙", 0);
        AppDatabase.GmMember b = member(1, "甲", 0);
        List<AppDatabase.GmMember> in = new ArrayList<>(Arrays.asList(a, b));
        GmRoundPlan.orderMembers(in);
        assertEquals(2L, in.get(0).id);
    }

    @Test
    public void minorityNeedsMajorityAndAtLeastTwoActive() {
        AppDatabase.GmMember a = member(1, "甲", 0);
        AppDatabase.GmMember b = member(2, "乙", 0);
        AppDatabase.GmMember inactive = member(3, "丙", 0);
        inactive.active = false;
        List<AppDatabase.GmMember> ordered = Arrays.asList(a, b, inactive);

        // 两位活跃、一位确认：正好 50%，不算"过半"，不进入少数派
        assertTrue(GmRoundPlan.minority(ordered, 1, Collections.singletonList("乙")).isEmpty());
        assertTrue(GmRoundPlan.minority(ordered, 0, Collections.singletonList("乙")).isEmpty());

        // 三位活跃、两位确认：超过 50%，剩下未确认的乙进入少数派
        AppDatabase.GmMember c = member(4, "丁", 0);
        List<AppDatabase.GmMember> threeActive = Arrays.asList(a, b, c);
        List<AppDatabase.GmMember> left = GmRoundPlan.minority(
                threeActive, 2, Collections.singletonList("乙"));
        assertEquals(1, left.size());
        assertEquals(2L, left.get(0).id);
    }

    @Test
    public void minorityExcludesInactiveMembers() {
        AppDatabase.GmMember a = member(1, "甲", 0);
        AppDatabase.GmMember b = member(2, "乙", 0);
        b.active = false;
        AppDatabase.GmMember c = member(3, "丙", 0);
        List<AppDatabase.GmMember> left = GmRoundPlan.minority(
                Arrays.asList(a, b, c), 2, Arrays.asList("乙", "丙"));
        assertEquals(1, left.size());
        assertEquals(3L, left.get(0).id);
    }

    @Test
    public void questionShorterThanFourCharsIsAlwaysSkipped() {
        assertTrue(GmRoundPlan.shouldSkipQuestion(Collections.emptyList(), null));
        assertTrue(GmRoundPlan.shouldSkipQuestion(Collections.emptyList(), "好"));
        assertTrue(GmRoundPlan.shouldSkipQuestion(Collections.emptyList(), "你好吗"));
        assertFalse(GmRoundPlan.shouldSkipQuestion(Collections.emptyList(), "这个方案要不要拆"));
    }

    @Test
    public void identicalNormalizedQuestionIsSkipped() {
        List<AppDatabase.GmInquiryItem> existing = Collections.singletonList(
                new AppDatabase.GmInquiryItem("甲", "这个方案要不要拆？"));
        assertTrue(GmRoundPlan.shouldSkipQuestion(existing, "这个方案要不要拆"));
    }

    @Test
    public void substringOfSixCharsOrMoreIsSkipped() {
        List<AppDatabase.GmInquiryItem> existing = Collections.singletonList(
                new AppDatabase.GmInquiryItem("甲", "这个方案要不要拆成两个阶段"));
        assertTrue(GmRoundPlan.shouldSkipQuestion(existing, "这个方案要不要拆"));
    }

    @Test
    public void shortSubstringBelowSixCharsIsNotSkipped() {
        // 已问的只有 5 个字，够不上"包含即重复"的门槛
        List<AppDatabase.GmInquiryItem> existing = Collections.singletonList(
                new AppDatabase.GmInquiryItem("甲", "要不要拆分"));
        assertFalse(GmRoundPlan.shouldSkipQuestion(existing, "要不要拆分上线节奏怎么定"));
    }

    @Test
    public void distinctQuestionsBothPass() {
        List<AppDatabase.GmInquiryItem> existing = Collections.singletonList(
                new AppDatabase.GmInquiryItem("甲", "先做移动端还是先做桌面端"));
        assertFalse(GmRoundPlan.shouldSkipQuestion(existing, "预算大概控制在多少"));
    }

    @Test
    public void narrowToMinorityKeepsUnconfirmedPulledAndInactive() {
        AppDatabase.GmMember confirmed = member(1, "甲", 0);
        AppDatabase.GmMember pending = member(2, "乙", 0);
        AppDatabase.GmMember pulled = member(3, "丙", 0);
        AppDatabase.GmMember idle = member(4, "丁", 0);
        idle.active = false;

        List<AppDatabase.GmMember> out = GmRoundPlan.narrowToMinority(
                Arrays.asList(confirmed, pending, pulled, idle),
                Collections.singletonList("乙"),
                new java.util.HashSet<>(Collections.singletonList(3L)));

        assertEquals(3, out.size());
        assertEquals(2L, out.get(0).id);
        assertEquals(3L, out.get(1).id);
        assertEquals(4L, out.get(2).id);
    }

    @Test
    public void narrowToMinorityKeepsOrderAndHandlesEmptyInputs() {
        AppDatabase.GmMember a = member(9, "甲", 0);
        AppDatabase.GmMember b = member(5, "乙", 0);
        List<AppDatabase.GmMember> out = GmRoundPlan.narrowToMinority(
                Arrays.asList(a, b),
                Arrays.asList("乙", "甲"),
                new java.util.HashSet<Long>());
        assertEquals(9L, out.get(0).id);
        assertEquals(5L, out.get(1).id);

        assertTrue(GmRoundPlan.narrowToMinority(
                new ArrayList<AppDatabase.GmMember>(),
                Collections.<String>emptyList(),
                new java.util.HashSet<Long>()).isEmpty());
    }

    private static AppDatabase.GmMember member(long id, String name, int sortOrder) {
        AppDatabase.GmMember m = new AppDatabase.GmMember();
        m.id = id;
        m.name = name;
        m.sortOrder = sortOrder;
        m.active = true;
        return m;
    }
}
