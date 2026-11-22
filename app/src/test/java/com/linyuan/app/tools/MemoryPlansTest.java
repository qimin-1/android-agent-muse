package com.linyuan.app.tools;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class MemoryPlansTest {

    @Test
    public void assistantTargetOnlyAcceptsOrderJudgeEpisode() {
        assertEquals("episode", MemoryPlans.normalizeTarget(true, null));
        assertEquals("episode", MemoryPlans.normalizeTarget(true, "  "));
        assertEquals("episode", MemoryPlans.normalizeTarget(true, "memory"));
        assertEquals("episode", MemoryPlans.normalizeTarget(true, "self"));
        assertEquals("order", MemoryPlans.normalizeTarget(true, "order"));
        assertEquals("judge", MemoryPlans.normalizeTarget(true, "judge"));
    }

    @Test
    public void userTargetOnlySelfOrMemory() {
        assertEquals("memory", MemoryPlans.normalizeTarget(false, null));
        assertEquals("memory", MemoryPlans.normalizeTarget(false, "order"));
        assertEquals("memory", MemoryPlans.normalizeTarget(false, "episode"));
        assertEquals("self", MemoryPlans.normalizeTarget(false, " self "));
    }

    @Test
    public void assistantCategoriesFollowTarget() {
        assertEquals("序", MemoryPlans.categoryFor(true, "order", "随便"));
        assertEquals("判", MemoryPlans.categoryFor(true, "judge", ""));
        assertEquals("事", MemoryPlans.categoryFor(true, "episode", "偏好"));
    }

    @Test
    public void userCategoryDefaultsDifferByStore() {
        assertEquals("笔记", MemoryPlans.categoryFor(false, "memory", ""));
        assertEquals("身份", MemoryPlans.categoryFor(false, "self", ""));
    }

    @Test
    public void userSelfPlanUsesSelfStoreAndBudget() {
        MemoryToolHandler.Plan p = MemoryPlans.manage(false, "self", "", 350000, 150000, 0);
        assertEquals("self", p.store);
        assertEquals("self", p.target);
        assertEquals("身份", p.category);
        assertEquals(100000, p.budget);
    }

    @Test
    public void userMemoryPlanUsesLongTermBudget() {
        MemoryToolHandler.Plan p = MemoryPlans.manage(false, "memory", "", 350000, 150000, 80000);
        assertEquals("memory", p.store);
        assertEquals("memory", p.target);
        assertEquals("笔记", p.category);
        assertEquals(350000, p.budget);
    }

    @Test
    public void assistantPlanUsesAssistantStoreAndPartitionBudget() {
        MemoryToolHandler.Plan p = MemoryPlans.manage(true, "judge", "", 350000, 150000, 80000);
        assertEquals("asst:judge", p.store);
        assertEquals("judge", p.target);
        assertEquals("判", p.category);
        assertEquals(150000, p.budget);
        assertEquals("已保存到「judge」区", p.addOk);
    }

    @Test
    public void selfNotePlanAlwaysWritesAssistantSelfStore() {
        MemoryToolHandler.Plan p = MemoryPlans.selfNote("", 80000);
        assertEquals("asst:self", p.store);
        assertEquals("self", p.target);
        assertEquals("身份", p.category);
        assertEquals(80000, p.budget);
        assertEquals("已写入你自己的笔记（身份）", p.addOk);
    }
}
