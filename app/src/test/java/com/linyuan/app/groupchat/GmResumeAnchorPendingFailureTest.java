package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.linyuan.app.data.AppDatabase;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 「最近一次失败是否已恢复」判定的行为测试。 */
public class GmResumeAnchorPendingFailureTest {

    @Test
    public void nullAndEmptyListsHaveNoPendingRole() {
        assertNull(GmResumeAnchor.pendingFailureRole(null, Collections.emptyList()));
        assertNull(GmResumeAnchor.pendingFailureRole(Collections.emptyList(), Collections.emptyList()));
    }

    @Test
    public void newestNonSystemMessageStopsTheScan() {
        List<AppDatabase.GmMessage> msgs = Arrays.asList(
                failure(1, "甲", 1),
                message(2, 1, "assistant", "继续说", false));
        assertEquals(null, GmResumeAnchor.pendingFailureRole(msgs, Collections.singletonList(member(1, "甲"))));
    }

    @Test
    public void returnsTheLatestUnrecoveredRole() {
        List<AppDatabase.GmMessage> msgs = Collections.singletonList(failure(5, "甲", 1));
        assertEquals("甲", GmResumeAnchor.pendingFailureRole(msgs, Collections.singletonList(member(1, "甲"))));
    }

    @Test
    public void laterRealSpeechMarksTheFailureRecovered() {
        List<AppDatabase.GmMessage> msgs = Arrays.asList(
                failure(5, "甲", 1),
                message(6, 1, "assistant", "补上了", false));
        assertNull(GmResumeAnchor.pendingFailureRole(msgs, Collections.singletonList(member(1, "甲"))));
    }

    @Test
    public void onlyThoughtsAfterwardsStillCountAsPending() {
        List<AppDatabase.GmMessage> msgs = Arrays.asList(
                failure(5, "甲", 1),
                message(6, 1, "system", "想法", true));
        assertEquals("甲", GmResumeAnchor.pendingFailureRole(msgs, Collections.singletonList(member(1, "甲"))));
    }

    @Test
    public void olderFailureIsUsedWhenNewerSystemMessagesAreNotFailures() {
        List<AppDatabase.GmMessage> msgs = Arrays.asList(
                failure(5, "乙", 2),
                message(6, 0, "system", "📌 阶段提示", false));
        assertEquals("乙", GmResumeAnchor.pendingFailureRole(msgs, Arrays.asList(
                member(1, "甲"), member(2, "乙"))));
    }

    @Test
    public void roleWithoutMatchingMemberIsSkipped() {
        List<AppDatabase.GmMessage> msgs = Collections.singletonList(failure(5, "甲", 1));
        assertNull(GmResumeAnchor.pendingFailureRole(msgs, Collections.singletonList(member(2, "乙"))));
    }

    @Test
    public void recoveredNewestFailureDoesNotFallBackToOlderOne() {
        List<AppDatabase.GmMessage> msgs = Arrays.asList(
                failure(1, "乙", 2),
                failure(5, "甲", 1),
                message(6, 1, "assistant", "已恢复", false));
        assertNull(GmResumeAnchor.pendingFailureRole(msgs, Arrays.asList(
                member(1, "甲"), member(2, "乙"))));
    }

    @Test
    public void retryAnchorReturnsTheNewestUnrecoveredMember() {
        List<AppDatabase.GmMessage> msgs = Collections.singletonList(failure(5, "甲", 1));
        AppDatabase.GmMember failed = GmResumeAnchor.unrecoveredFailureMember(
                msgs, Collections.singletonList(member(1, "甲")));
        assertEquals(1L, failed.id);
    }

    @Test
    public void retryAnchorFallsBackToOlderFailureWhenNewestRecovered() {
        List<AppDatabase.GmMessage> msgs = Arrays.asList(
                failure(1, "乙", 2),
                failure(5, "甲", 1),
                message(6, 1, "system", "📌 阶段提示", false));
        AppDatabase.GmMember failed = GmResumeAnchor.unrecoveredFailureMember(msgs, Arrays.asList(
                member(1, "甲"), member(2, "乙")));
        assertEquals(2L, failed.id);
    }

    @Test
    public void retryAnchorReturnsNullWhenNoFailureIsPending() {
        List<AppDatabase.GmMessage> msgs = Arrays.asList(
                failure(5, "甲", 1),
                message(6, 1, "assistant", "已恢复", false));
        assertNull(GmResumeAnchor.unrecoveredFailureMember(msgs,
                Collections.singletonList(member(1, "甲"))));
    }

    @Test
    public void retryAnchorSkipsFailuresWithoutKnownMember() {
        assertNull(GmResumeAnchor.unrecoveredFailureMember(
                Collections.singletonList(failure(5, "甲", 1)),
                Collections.singletonList(member(2, "乙"))));
    }

    private static AppDatabase.GmMessage failure(long id, String role, long memberId) {
        return message(id, 0, "system", "⚠️ " + role + " 请求失败：boom", false);
    }

    private static AppDatabase.GmMessage message(long id, long memberId, String kind,
                                                 String content, boolean thought) {
        AppDatabase.GmMessage m = new AppDatabase.GmMessage();
        m.id = id;
        m.memberId = memberId;
        m.kind = kind;
        m.content = content;
        m.isThought = thought;
        return m;
    }

    private static AppDatabase.GmMember member(long id, String name) {
        AppDatabase.GmMember m = new AppDatabase.GmMember();
        m.id = id;
        m.name = name;
        return m;
    }
}