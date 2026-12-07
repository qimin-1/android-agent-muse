package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import com.linyuan.app.data.AppDatabase;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 「确认发言顺序」列表装配（V3-036 外提）：待确认在前、已确认在后，未激活成员跳过，
 * seq 跟随成员 id 由注入的查询器给出。
 *
 * <p>顺序错了，用户点第一行跳到的会是别人的发言——所以这里把顺序和 seq 的对应关系钉住。
 */
public class GmConfirmListOpsTest {

    @Test
    public void pendingComesFirstThenConfirmed() {
        List<AppDatabase.GmMember> members = Arrays.asList(member(1L, "甲", true), member(2L, "乙", true));
        GmConfirmListOps.Plan plan = GmConfirmListOps.build(members,
                Collections.singletonList("甲"), mid -> (int) mid * 10);

        assertEquals(2, plan.labels.size());
        assertEquals(GmConfirmText.pending("甲"), plan.labels.get(0));
        assertEquals(GmConfirmText.confirmed("乙"), plan.labels.get(1));
        assertEquals(1, plan.waiting);
        assertEquals(Integer.valueOf(10), plan.seqs.get(0));
        assertEquals(Integer.valueOf(20), plan.seqs.get(1));
    }

    @Test
    public void inactiveMembersAreSkippedEntirely() {
        List<AppDatabase.GmMember> members = Arrays.asList(
                member(1L, "甲", false), member(2L, "乙", true), member(3L, "丙", false));
        GmConfirmListOps.Plan plan = GmConfirmListOps.build(members,
                Arrays.asList("甲", "乙", "丙"), mid -> 1);

        assertEquals("只有激活成员进列表", 1, plan.labels.size());
        assertEquals(GmConfirmText.pending("乙"), plan.labels.get(0));
        assertEquals(1, plan.waiting);
    }

    @Test
    public void everyoneNotInTheWaitingListIsConfirmed() {
        List<AppDatabase.GmMember> members = Arrays.asList(member(1L, "甲", true), member(2L, "乙", true));
        GmConfirmListOps.Plan plan = GmConfirmListOps.build(members,
                Collections.<String>emptyList(), mid -> 0);

        assertEquals(0, plan.waiting);
        assertEquals(GmConfirmText.confirmed("甲"), plan.labels.get(0));
        assertEquals(GmConfirmText.confirmed("乙"), plan.labels.get(1));
    }

    @Test
    public void seqZeroIsKeptSoTheCallerCanSkipUnjumpableRows() {
        List<AppDatabase.GmMember> members = Collections.singletonList(member(7L, "甲", true));
        GmConfirmListOps.Plan plan = GmConfirmListOps.build(members,
                Collections.singletonList("甲"), mid -> 0);

        assertEquals(Integer.valueOf(0), plan.seqs.get(0));
    }

    @Test
    public void emptyAndNullInputProduceAnEmptyPlan() {
        GmConfirmListOps.Plan empty = GmConfirmListOps.build(
                new ArrayList<AppDatabase.GmMember>(), Collections.<String>emptyList(), mid -> 1);
        assertEquals(0, empty.labels.size());
        assertEquals(0, empty.seqs.size());
        assertEquals(0, empty.waiting);

        GmConfirmListOps.Plan nullMembers = GmConfirmListOps.build(
                null, Collections.<String>emptyList(), mid -> 1);
        assertEquals(0, nullMembers.labels.size());
        assertEquals(0, nullMembers.waiting);
    }

    private static AppDatabase.GmMember member(long id, String name, boolean active) {
        AppDatabase.GmMember m = new AppDatabase.GmMember();
        m.id = id;
        m.name = name;
        m.active = active;
        return m;
    }
}