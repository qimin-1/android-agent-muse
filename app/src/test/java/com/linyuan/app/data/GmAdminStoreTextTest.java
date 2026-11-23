package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r586：锁定管理员配置库的失败日志与异常提问丢弃日志。 */
public class GmAdminStoreTextTest {

    @Test
    public void plainFailuresKeepOperationName() {
        assertEquals("getGmAdminConfig 失败: disk", GmAdminStoreText.getConfigFailed("disk"));
        assertEquals("setGmAdminConfig 失败: disk", GmAdminStoreText.setConfigFailed("disk"));
        assertEquals("insertGmAnomaly 失败: disk", GmAdminStoreText.insertAnomalyFailed("disk"));
        assertEquals("listGmAnomalies 失败: disk", GmAdminStoreText.listAnomaliesFailed("disk"));
        assertEquals("listGmAdminMessages 失败: disk", GmAdminStoreText.listMessagesFailed("disk"));
        assertEquals("listPendingGmAdminProposals 失败: disk",
                GmAdminStoreText.listPendingProposalsFailed("disk"));
        assertEquals("listGmFeedback 失败: disk", GmAdminStoreText.listFeedbackFailed("disk"));
        assertEquals("markGmFeedbackRead 失败: disk", GmAdminStoreText.markFeedbackReadFailed("disk"));
        assertEquals("queryPendingQuestions 失败: disk",
                GmAdminStoreText.queryPendingQuestionsFailed("disk"));
        assertEquals("sumGmRoomTokens 失败: disk", GmAdminStoreText.sumRoomTokensFailed("disk"));
    }

    @Test
    public void sortFailureMentionsRollback() {
        assertEquals("setGmMemberSortOrder 失败（已回滚，顺序保持原样）: busy",
                GmAdminStoreText.setMemberSortFailed("busy"));
    }

    @Test
    public void droppedQuestionCarriesLengthLimitAndSample() {
        assertEquals("丢弃异常提问（长度 5001，上限 5000）：很长…",
                GmAdminStoreText.droppedQuestion(5001, 5000, "很长…"));
        assertEquals("丢弃异常提问（长度 0，上限 5000）：",
                GmAdminStoreText.droppedQuestion(0, 5000, ""));
    }
}