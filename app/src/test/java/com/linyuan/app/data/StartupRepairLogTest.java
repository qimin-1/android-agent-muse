package com.linyuan.app.data;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class StartupRepairLogTest {

    @Test
    public void conversationBackfillCopy() {
        assertEquals("会话归属回填完成：12 条 / 3 段", StartupRepairLog.convBackfillDone(12, 3));
        assertEquals("会话归属回填失败（下次启动重试）: disk", StartupRepairLog.convBackfillFailed("disk"));
    }

    @Test
    public void memoryMigrationCopy() {
        assertEquals("记忆提取额度 2000 → 110000（老的过小默认值）", StartupRepairLog.memoryExtractRaised(2000));
        assertEquals("记忆维度迁移：用户侧 5 条归入长期记忆，自述 2 条归入十维",
                StartupRepairLog.memoryDimsMigrated(5, 2));
        assertEquals("记忆维度迁移失败（下次启动重试）: disk", StartupRepairLog.memoryDimsFailed("disk"));
    }

    @Test
    public void profileAndSelfBackfillCopy() {
        assertEquals("画像归位完成：4 条从长期记忆挪到用户画像", StartupRepairLog.profileBackfillDone(4));
        assertEquals("画像归位失败（下次启动重试）: disk", StartupRepairLog.profileBackfillFailed("disk"));
        assertEquals("自述归位完成：1 条从长期记忆挪到自述（store=self）", StartupRepairLog.selfBackfillDone(1));
        assertEquals("自述归位失败（下次启动重试）: disk", StartupRepairLog.selfBackfillFailed("disk"));
    }

    @Test
    public void embeddingBackfillCopy() {
        assertEquals("记忆向量无缺口，无需回填", StartupRepairLog.noEmbeddingGap());
        assertEquals("发现 7 条记忆缺向量，开始后台补算", StartupRepairLog.embeddingMissing(7));
        assertEquals("补向量失败（本批中止，下次启动再试）: http 500",
                StartupRepairLog.embeddingBatchFailed("http 500"));
        assertEquals("向量回填结束：成功 6 条，失败 1，剩余 0 条", StartupRepairLog.embeddingDone(6, 1, 0));
        assertEquals("向量回填异常（下次启动重试）: boom", StartupRepairLog.embeddingError("boom"));
    }

    @Test
    public void sessionAndThinkingRepairCopy() {
        assertEquals("修正被拆散的一问一答边界 2 处 → 10,20",
                StartupRepairLog.sessionBoundariesFixed(2, "10,20"));
        assertEquals("会话边界自检失败: disk", StartupRepairLog.sessionBoundaryCheckFailed("disk"));
        assertEquals("清理伪造的思考区块 3 处", StartupRepairLog.fakeThinkingCleaned(3));
        assertEquals("清理伪造思考区块失败: disk", StartupRepairLog.fakeThinkingCleanFailed("disk"));
    }
}