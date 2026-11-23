package com.linyuan.app.groupchat;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class GmUsageTextTest {

    @Test
    public void headerAndSummary() {
        assertEquals("实时跟随已开（每 3 秒刷新）", GmUsageText.liveFollowOn());
        assertEquals("📊 用量统计 · 群聊", GmUsageText.title(null));
        assertEquals("📊 用量统计 · 产品讨论", GmUsageText.title("产品讨论"));
        assertEquals("🔄 刷新", GmUsageText.refreshButton());
        assertEquals("实时", GmUsageText.liveLabel());
        assertEquals("这个群还没有成员。", GmUsageText.emptyMembers());
        assertEquals("本群累计消耗 1.2 万 · 发言 8 次 · 涉及 3 个模型",
                GmUsageText.totalSummary("1.2 万", 8, 3));
        assertEquals("📚 共享讨论 4,000", GmUsageText.poolLabel("4,000"));
    }

    @Test
    public void memberLines() {
        assertEquals("消耗 1,000  ·  发言 2 次  ·  3 个角色在用   ·  占本群 25%",
                GmUsageText.memberStat("1,000", 2, 3, 25));
        assertEquals("👥 各角色明细  ▾", GmUsageText.roleHeadCollapsed());
        assertEquals("👥 各角色明细  ▴", GmUsageText.roleHeadToggle(true));
        assertEquals("👥 各角色明细  ▾", GmUsageText.roleHeadToggle(false));
        assertEquals("(未设模型)", GmUsageText.modelUnsetLong());
        assertEquals("(未设)", GmUsageText.modelUnsetShort());
        assertEquals("🦊 小明", GmUsageText.roleName("🦊", "小明", true));
        assertEquals(" 小明（待命）", GmUsageText.roleName(null, "小明", false));
    }

    @Test
    public void contextRealtime() {
        assertEquals("📊 实时上下文占用 6.0 万　/　上限 100 万（6%）",
                GmUsageText.contextRealtime("6.0 万", "100 万", 6));
    }

    @Test
    public void contextFragments() {
        assertEquals("　├ 共享讨论 ", GmUsageText.contextSharedPrefix());
        assertEquals("（各角色相同）\n", GmUsageText.contextSharedSuffix());
        assertEquals("　└ 它自己 ", GmUsageText.contextOwnPrefix());
        assertEquals("（基础提示词 ", GmUsageText.contextBasePrefix());
        assertEquals(" + 资料 ", GmUsageText.contextToolsPrefix());
        assertEquals("，其中原文 ", GmUsageText.contextOriginPrefix());
        assertEquals(" + 结论 ", GmUsageText.contextConclusionPrefix());
        assertEquals("；资料额度共 3 万）", GmUsageText.contextCapPrefix(3));
        assertEquals("\n　　（该角色已把原始资料压成结论，原文不再注入）",
                GmUsageText.contextCompressedNote());
    }

    @Test
    public void roleFooter() {
        assertEquals("token 消耗用量", GmUsageText.tokenCardTitle());
        assertEquals("（累计 · 发言 12 次）", GmUsageText.msgCountSuffix(12));
    }
}