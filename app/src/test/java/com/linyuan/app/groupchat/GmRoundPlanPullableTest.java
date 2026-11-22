package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.linyuan.app.data.AppDatabase;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 少数派阶段可拉取名单的行为测试。 */
public class GmRoundPlanPullableTest {

    @Test
    public void listsEveryEligibleMemberInGivenOrder() {
        List<AppDatabase.GmMember> members = Arrays.asList(member(1, "甲"), member(2, "乙"));
        assertEquals("甲\n乙\n", GmRoundPlan.pullableNames(members, Collections.emptyList(),
                Collections.emptySet()));
    }

    @Test
    public void skipsInactiveMembers() {
        AppDatabase.GmMember off = member(1, "甲");
        off.active = false;
        List<AppDatabase.GmMember> members = Arrays.asList(off, member(2, "乙"));
        assertEquals("乙\n", GmRoundPlan.pullableNames(members, Collections.emptyList(),
                Collections.emptySet()));
    }

    @Test
    public void skipsMembersStillMarkedNotConfirmed() {
        List<AppDatabase.GmMember> members = Arrays.asList(member(1, "甲"), member(2, "乙"));
        assertEquals("乙\n", GmRoundPlan.pullableNames(members, Collections.singletonList("甲"),
                Collections.emptySet()));
    }

    @Test
    public void skipsMembersAlreadyPulled() {
        Set<Long> pulled = new HashSet<>(Collections.singletonList(2L));
        List<AppDatabase.GmMember> members = Arrays.asList(member(1, "甲"), member(2, "乙"));
        assertEquals("甲\n", GmRoundPlan.pullableNames(members, Collections.emptyList(), pulled));
    }

    @Test
    public void returnsNullWhenEveryoneIsFiltered() {
        Set<Long> pulled = new HashSet<>(Collections.singletonList(1L));
        List<AppDatabase.GmMember> members = Collections.singletonList(member(1, "甲"));
        assertNull(GmRoundPlan.pullableNames(members, Collections.singletonList("乙"), pulled));
    }

    @Test
    public void returnsNullForEmptyInput() {
        assertNull(GmRoundPlan.pullableNames(Collections.emptyList(), Collections.emptyList(),
                Collections.emptySet()));
    }

    @Test
    public void duplicateNameIsSkippedWhenNotConfirmedContainsIt() {
        List<AppDatabase.GmMember> members = Arrays.asList(member(1, "同名"), member(2, "同名"));
        assertNull(GmRoundPlan.pullableNames(members, Collections.singletonList("同名"),
                Collections.emptySet()));
    }

    @Test
    public void nullNameKeepsExistingVerbatimBehaviour() {
        List<AppDatabase.GmMember> members = Collections.singletonList(member(1, null));
        assertEquals("null\n", GmRoundPlan.pullableNames(members, Collections.emptyList(),
                Collections.emptySet()));
    }

    private static AppDatabase.GmMember member(long id, String name) {
        AppDatabase.GmMember m = new AppDatabase.GmMember();
        m.id = id;
        m.name = name;
        m.active = true;
        return m;
    }
}