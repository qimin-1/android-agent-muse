package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.linyuan.app.data.AppDatabase;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** 断点续跑锚点：失败通知解析、恢复判断、前一位成员定位。 */
public class GmResumeAnchorTest {

    @Test
    public void failureNoticeNameStripsWarningPrefix() {
        assertEquals("测试角色", GmResumeAnchor.roleNameFromFailureNotice("⚠️ 测试角色 请求失败：boom"));
        assertEquals("甲", GmResumeAnchor.roleNameFromFailureNotice("⚠ 甲 请求失败"));
        assertEquals("乙", GmResumeAnchor.roleNameFromFailureNotice("乙 请求失败：x"));
    }

    @Test
    public void failureNoticeRejectsMissingOrLeadingMarker() {
        assertNull(GmResumeAnchor.roleNameFromFailureNotice(null));
        assertNull(GmResumeAnchor.roleNameFromFailureNotice("请求失败：没有角色名"));
        assertNull(GmResumeAnchor.roleNameFromFailureNotice("一切正常"));
        assertNull(GmResumeAnchor.roleNameFromFailureNotice("⚠️ 请求失败：只有图标"));
    }

    @Test
    public void lastSpeakingMemberSkipsSystemAndUserMessages() {
        List<AppDatabase.GmMessage> msgs = new ArrayList<>(Arrays.asList(
                msg(1, 0, "我", "chat"),
                msg(2, 7, "甲", "chat"),
                msg(3, 0, "系统", "system"),
                msg(4, 0, "我", "chat")));
        assertEquals(7L, GmResumeAnchor.lastSpeakingMemberId(msgs));
        assertEquals(-1L, GmResumeAnchor.lastSpeakingMemberId(Collections.emptyList()));
        assertEquals(-1L, GmResumeAnchor.lastSpeakingMemberId(
                Collections.singletonList(msg(5, 0, "系统", "system"))));
    }

    @Test
    public void memberSpokeAfterDetectsRecovery() {
        List<AppDatabase.GmMessage> msgs = Arrays.asList(
                msg(10, 0, "系统", "system"),
                msg(11, 7, "甲", "chat"));
        assertTrue(GmResumeAnchor.memberSpokeAfter(msgs, 10, 7));
        assertFalse(GmResumeAnchor.memberSpokeAfter(msgs, 10, 8));
        assertFalse(GmResumeAnchor.memberSpokeAfter(msgs, 11, 7));
    }

    @Test
    public void anchorIsPreviousMemberInOrder() {
        List<AppDatabase.GmMember> ordered = Arrays.asList(
                member(19), member(20), member(26));
        assertEquals(0L, GmResumeAnchor.anchorBefore(ordered, 19));
        assertEquals(19L, GmResumeAnchor.anchorBefore(ordered, 20));
        assertEquals(20L, GmResumeAnchor.anchorBefore(ordered, 26));
    }

    @Test
    public void anchorFallsBackToLastWhenTargetMissing() {
        List<AppDatabase.GmMember> ordered = Arrays.asList(member(19), member(20));
        assertEquals(20L, GmResumeAnchor.anchorBefore(ordered, 999));
        assertEquals(0L, GmResumeAnchor.anchorBefore(Collections.emptyList(), 19));
    }

    @Test
    public void skipUntilIndexFindsAnchorPosition() {
        List<AppDatabase.GmMember> ordered = Arrays.asList(member(3), member(7), member(9));
        assertEquals(1, GmResumeAnchor.skipUntilIndex(ordered, 7L));
        assertEquals(-1, GmResumeAnchor.skipUntilIndex(ordered, 42L));
        assertEquals(-1, GmResumeAnchor.skipUntilIndex(ordered, 0L));
    }

    @Test
    public void skipForResumeUsesIndexWhenAnchorFound() {
        assertTrue(GmResumeAnchor.skipForResume(1, 7L, 1, 7L));
        assertFalse(GmResumeAnchor.skipForResume(2, 9L, 1, 7L));
    }

    @Test
    public void skipForResumeFallsBackToIdWhenAnchorMissing() {
        assertTrue(GmResumeAnchor.skipForResume(5, 5L, -1, 7L));
        assertFalse(GmResumeAnchor.skipForResume(0, 9L, -1, 7L));
    }

    @Test
    public void skipForResumeNeverSkipsWithoutAnchor() {
        assertFalse(GmResumeAnchor.skipForResume(0, 1L, -1, 0L));
    }

    // ---------- resolve：起跑点 ----------

    @Test
    public void resolveUsesRoomCheckpoint() {
        GmResumeAnchor.Resume r = GmResumeAnchor.resolve(3, 7L, -1L, 9999);
        assertEquals(3, r.round);
        assertEquals(3, r.startRound);
        assertEquals(7L, r.afterMemberId);
        assertTrue(r.resumed);
    }

    @Test
    public void resolveFallsBackToInferredAnchor() {
        GmResumeAnchor.Resume r = GmResumeAnchor.resolve(0, 0L, 5L, 9999);
        assertEquals(1, r.round);
        assertEquals(1, r.startRound);
        assertEquals(5L, r.afterMemberId);
        assertTrue(r.resumed);
    }

    @Test
    public void resolveWithoutAnyCheckpointStartsAtRoundOne() {
        GmResumeAnchor.Resume r = GmResumeAnchor.resolve(0, 0L, -1L, 9999);
        assertEquals(0, r.round);
        assertEquals(1, r.startRound);
        assertEquals(0L, r.afterMemberId);
        assertFalse(r.resumed);
    }

    @Test
    public void resolveClampsRoundToMax() {
        GmResumeAnchor.Resume r = GmResumeAnchor.resolve(12000, 3L, -1L, 9999);
        assertEquals(9999, r.round);
        assertEquals(9999, r.startRound);
        assertEquals(3L, r.afterMemberId);
        assertTrue(r.resumed);
    }

    @Test
    public void resolveKeepsRoomAnchorOverInferredOne() {
        GmResumeAnchor.Resume r = GmResumeAnchor.resolve(2, 9L, 5L, 9999);
        assertEquals(2, r.round);
        assertEquals(9L, r.afterMemberId);
    }

    private static AppDatabase.GmMessage msg(long id, long memberId, String speaker, String kind) {
        AppDatabase.GmMessage m = new AppDatabase.GmMessage();
        m.id = id;
        m.memberId = memberId;
        m.speaker = speaker;
        m.kind = kind;
        m.content = "";
        return m;
    }

    private static AppDatabase.GmMember member(long id) {
        AppDatabase.GmMember m = new AppDatabase.GmMember();
        m.id = id;
        m.name = "m" + id;
        return m;
    }
}