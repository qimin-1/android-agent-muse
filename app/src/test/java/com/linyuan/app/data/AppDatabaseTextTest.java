package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r602：锁定数据库版本降级与建表日志。 */
public class AppDatabaseTextTest {

    @Test
    public void downgradeCarriesBothVersions() {
        assertEquals("库版本降级 5 → 4：放行（旧代码忽略多余的表/列）",
                AppDatabaseText.downgrade(5, 4));
    }

    @Test
    public void ensureFailuresCarryCause() {
        assertEquals("ensureGmPendingQuestionsTable 失败: boom",
                AppDatabaseText.ensurePendingQuestionsFailed("boom"));
        assertEquals("ensureGmFeedbackTable 失败: boom",
                AppDatabaseText.ensureFeedbackFailed("boom"));
        assertEquals("ensureAdminTables 失败: boom",
                AppDatabaseText.ensureAdminFailed("boom"));
    }
}