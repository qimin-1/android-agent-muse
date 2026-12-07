package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/**
 * V3-031 外提后的讨论回合接缝：说话前闸门、轮末收尾、续跑跳过与收尾清理。
 *
 * <p>这些方法原先埋在 GroupChatManager 里，只能靠结构测试读源码；外提后仍以管理器
 * 为宿主，所以这里用真实 SQLite 造房间/成员，直接验证「谁被跳过、何时结束、进度
 * 何时清」这些状态结果。真正调模型的路径不在此类覆盖范围。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GmDiscussionOpsRobolectricTest {

    private Activity activity;
    private AppDatabase db;
    private GroupChatManager gm;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.deleteDatabase("voice_companion.db");
        db = new AppDatabase(activity);
        gm = new GroupChatManager(activity, db, new AppSettings());
    }

    @After
    public void tearDown() {
        db.close();
        activity.deleteDatabase("voice_companion.db");
    }

    @Test
    public void inactiveMemberIsSkippedBeforeAnySpeech() throws Exception {
        long roomId = room(1000000, 0);
        long id = member(roomId, "甲", false, 0);
        RoomRun run = new RoomRun();

        GmLoopModels.SpeakGate gate = GmDiscussionOps.speakMemberTurn(gm, roomId, 1,
                db.getGmMember(id), run, 1000000, null);

        assertEquals(GmLoopModels.SpeakGate.Kind.SKIP_MEMBER, gate.kind);
        assertNull(gate.outcome);
        assertEquals(0, db.countGmMessages(roomId));
    }

    @Test
    public void memberAtMessageQuotaIsSkipped() throws Exception {
        long roomId = room(1000000, 0);
        long id = member(roomId, "甲", true, 1);
        db.insertGmMessage(roomId, id, "甲", null, "已经说过一次", false, "chat", 1);

        GmLoopModels.SpeakGate gate = GmDiscussionOps.speakMemberTurn(gm, roomId, 1,
                db.getGmMember(id), new RoomRun(), 1000000, null);

        assertEquals(GmLoopModels.SpeakGate.Kind.SKIP_MEMBER, gate.kind);
        assertEquals(1, db.countGmMemberSpeeches(roomId, id));
    }

    @Test
    public void roomMessageLimitEndsTheRoundAndLeavesNotice() throws Exception {
        long roomId = room(1000000, 1);
        long id = member(roomId, "甲", true, 0);
        db.insertGmMessage(roomId, 0L, "系统", null, "占位", false, "system", 0);

        GmLoopModels.SpeakGate gate = GmDiscussionOps.speakMemberTurn(gm, roomId, 1,
                db.getGmMember(id), new RoomRun(), 1000000, null);

        assertEquals(GmLoopModels.SpeakGate.Kind.END_LIMIT, gate.kind);
        List<AppDatabase.GmMessage> msgs = db.listGmMessages(roomId, 100);
        assertEquals(2, msgs.size());
        assertEquals(GmDiscussionText.messageLimit(), last(msgs).content);
        assertEquals("system", last(msgs).kind);
    }

    @Test
    public void finishRoundStopsImmediatelyWhenFlagSet() {
        long roomId = room(1000000, 0);
        RoomRun run = new RoomRun();
        run.stop.set(true);

        GmLoopModels.RoundOutcome outcome = GmDiscussionOps.finishRound(gm, roomId, 3,
                false, 0, false, false, run);

        assertEquals(GmLoopModels.RoundOutcome.STOP, outcome);
        assertEquals(0, db.countGmMessages(roomId));
    }

    @Test
    public void resumeSkippedRoundAdvancesToNextRound() {
        long roomId = room(1000000, 0);
        RoomRun run = new RoomRun();

        GmLoopModels.RoundOutcome outcome = GmDiscussionOps.finishRound(gm, roomId, 4,
                false, 2, false, false, run);

        assertEquals(GmLoopModels.RoundOutcome.SKIPPED_TO_NEXT, outcome);
        assertEquals(5, db.getGmRoom(roomId).lastRound);
        List<AppDatabase.GmMessage> msgs = db.listGmMessages(roomId, 100);
        assertEquals(1, msgs.size());
        assertEquals(GmRoundText.resumeSkipped(2, 5), last(msgs).content);
    }

    @Test
    public void runRoundMembersSkipsResumePrefixAndInactiveTail() throws Exception {
        long roomId = room(1000000, 0);
        long anchor = member(roomId, "甲", true, 0);
        member(roomId, "乙", false, 0);
        List<AppDatabase.GmMember> members = db.listGmMembers(roomId);
        members.sort(new java.util.Comparator<AppDatabase.GmMember>() {
            public int compare(AppDatabase.GmMember a, AppDatabase.GmMember b) {
                return Long.compare(a.id, b.id);
            }
        });

        GmLoopModels.RoundTally tally = GmDiscussionOps.runRoundMembers(gm, roomId, 3, 3,
                anchor, members, new RoomRun(), 1000000, null);

        assertEquals("锚点本人应被续跑跳过", 1, tally.resumeSkipped);
        assertFalse(tally.anySpoke);
        assertFalse(tally.endLimit);
        assertEquals(0, db.countGmMessages(roomId));
    }

    @Test
    public void runRoundMembersDoesNothingWhenStopped() throws Exception {
        long roomId = room(1000000, 0);
        member(roomId, "甲", true, 0);
        List<AppDatabase.GmMember> members = db.listGmMembers(roomId);
        RoomRun run = new RoomRun();
        run.stop.set(true);

        GmLoopModels.RoundTally tally = GmDiscussionOps.runRoundMembers(gm, roomId, 1, 1,
                0L, members, run, 1000000, null);

        assertEquals(0, tally.resumeSkipped);
        assertFalse(tally.anySpoke);
        assertEquals(0, db.countGmMessages(roomId));
    }

    @Test
    public void naturalEndClearsProgressAndRunningState() {
        long roomId = room(1000000, 0);
        db.setGmRoomProgress(roomId, 7, 42L);
        gm.running = true;
        gm.runningRoomId = roomId;
        gm.viewRoomId = roomId;
        RoomRun run = new RoomRun();
        gm.roomRuns.put(roomId, run);

        GmDiscussionOps.teardownDiscussion(gm, roomId, run, true);

        AppDatabase.GmRoom after = db.getGmRoom(roomId);
        assertEquals(0, after.lastRound);
        assertEquals(0L, after.lastMemberId);
        assertEquals(0L, after.blockedUntil);
        assertTrue(gm.roomRuns.isEmpty());
        assertFalse(gm.running);
        assertEquals(0L, gm.runningRoomId);
    }

    @Test
    public void stoppedDiscussionKeepsProgressForResume() {
        long roomId = room(1000000, 0);
        db.setGmRoomProgress(roomId, 7, 42L);
        RoomRun run = new RoomRun();
        gm.roomRuns.put(roomId, run);

        GmDiscussionOps.teardownDiscussion(gm, roomId, run, false);

        AppDatabase.GmRoom after = db.getGmRoom(roomId);
        assertEquals("非自然结束要保留断点", 7, after.lastRound);
        assertEquals(42L, after.lastMemberId);
        assertTrue(gm.roomRuns.isEmpty());
    }

    @Test
    public void plainFailureWithinBudgetSchedulesAutoRetry() {
        long roomId = room(1000000, 0);
        long id = member(roomId, "甲", true, 0);
        long before = System.currentTimeMillis();

        GmLoopModels.FailureVerdict verdict = GmDiscussionOps.handleSpeakFailure(gm, roomId, 2,
                db.getGmMember(id), "连接被重置", 0, 0);
        long after = System.currentTimeMillis();

        assertEquals(GmLoopModels.FailureVerdict.Kind.WAIT_THEN_RETRY, verdict.kind);
        assertEquals(0, verdict.takeoverCount);
        long blocked = db.getGmRoom(roomId).blockedUntil;
        assertTrue("冷却应落在 30s 附近", blocked >= before + 29000L && blocked <= after + 31000L);

        List<AppDatabase.GmMessage> msgs = db.listGmMessages(roomId, 100);
        assertEquals(GmFailureText.systemNotice("甲", "连接被重置"), last(msgs).content);
        assertEquals("system", last(msgs).kind);

        List<AppDatabase.GmAnomaly> anomalies = db.listGmAnomalies(roomId, 10);
        assertEquals(1, anomalies.size());
        assertEquals("api_fail", anomalies.get(0).kind);
        assertEquals(2, anomalies.get(0).round);
        assertEquals(GmFailureText.anomalySummary(false, 0, 0, true), anomalies.get(0).detail);
    }

    @Test
    public void rateLimitedFailureStripsMarkerAndWaitsCooldown() {
        long roomId = room(1000000, 0);
        long id = member(roomId, "乙", true, 0);
        long before = System.currentTimeMillis();

        GmLoopModels.FailureVerdict verdict = GmDiscussionOps.handleSpeakFailure(gm, roomId, 1,
                db.getGmMember(id), "HTTP 429 @@CD:10 retry later", 0, 0);
        long after = System.currentTimeMillis();

        assertEquals(GmLoopModels.FailureVerdict.Kind.WAIT_THEN_RETRY, verdict.kind);
        long blocked = db.getGmRoom(roomId).blockedUntil;
        assertTrue("限流冷却 = 10s + 5s 余量", blocked >= before + 14000L && blocked <= after + 16000L);

        List<AppDatabase.GmMessage> msgs = db.listGmMessages(roomId, 100);
        // 库里保留原始标记供失败卡片解析冷却秒数，卡片渲染时再由 cleanFailureReason 剥离。
        assertEquals(GmFailureText.systemNotice("乙", "HTTP 429 @@CD:10 retry later"),
                last(msgs).content);

        List<AppDatabase.GmAnomaly> anomalies = db.listGmAnomalies(roomId, 10);
        assertEquals(GmFailureText.anomalySummary(true, 10, 0, true), anomalies.get(0).detail);
        assertEquals("HTTP 429 retry later", anomalies.get(0).sample);
    }

    @Test
    public void memberTurnPersistsSpeechAndCountsIt() {
        long roomId = room(1000000, 0);
        long id = member(roomId, "甲", true, 0);
        AiClient.GmSpeakResult res = new AiClient.GmSpeakResult();
        res.speech = "我的看法是先复现。";
        res.tokens = 42;
        GmLoopModels.RoundTally tally = new GmLoopModels.RoundTally();

        boolean stopRound = GmDiscussionOps.applyMemberTurn(gm, roomId, 1,
                db.getGmMember(id), res, new RoomRun(), 120L, tally);

        assertFalse("第 1 轮的新问题不打断本轮", stopRound);
        assertTrue(tally.anySpoke);
        assertFalse(tally.brokeForQuestion);
        List<AppDatabase.GmMessage> msgs = db.listGmMessages(roomId, 100);
        assertEquals(1, msgs.size());
        assertEquals("我的看法是先复现。", last(msgs).content);
        assertEquals(id, last(msgs).memberId);
        assertEquals(1, db.getGmRoom(roomId).lastRound);
        assertEquals(id, db.getGmRoom(roomId).lastMemberId);
    }

    @Test
    public void runRoundMembersPropagatesRoomLimit() throws Exception {
        long roomId = room(1000000, 1);
        member(roomId, "甲", true, 0);
        db.insertGmMessage(roomId, 0L, "系统", null, "占位", false, "system", 0);
        List<AppDatabase.GmMember> members = db.listGmMembers(roomId);
        RoomRun run = new RoomRun();

        GmLoopModels.RoundTally tally = GmDiscussionOps.runRoundMembers(gm, roomId, 1, 1,
                0L, members, run, 1000000, null);

        assertTrue(tally.endLimit);
        assertTrue("触顶要停掉整条运行", run.stop.get());
        assertEquals(GmDiscussionText.messageLimit(), last(db.listGmMessages(roomId, 100)).content);
    }

    @Test
    public void adminCountActiveOnlyCountsActiveMembers() {
        AppDatabase.GmMember a = new AppDatabase.GmMember();
        a.active = true;
        AppDatabase.GmMember b = new AppDatabase.GmMember();
        b.active = false;
        AppDatabase.GmMember c = new AppDatabase.GmMember();
        c.active = false;
        List<AppDatabase.GmMember> list = new ArrayList<AppDatabase.GmMember>();
        list.add(a);
        list.add(b);
        list.add(c);

        assertEquals(1, GmAdminOps.countActive(list));
        assertEquals(0, GmAdminOps.countActive(new ArrayList<AppDatabase.GmMember>()));
    }

    @Test
    public void orderReviewListenerSeparatesThinkingContentAndTools() {
        StringBuilder think = new StringBuilder();
        StringBuilder tools = new StringBuilder();
        String[] streamed = new String[]{""};
        AiClient.StreamListener listener = GmAdminOps.orderReviewListener(think, tools, streamed);

        listener.onReasoningDelta("想");
        listener.onReasoningDelta("法");
        listener.onContentDelta("答");
        listener.onContentDelta("复");
        listener.onToolStart("检索", "关键词");
        listener.onToolEnd("检索", "3 条");
        listener.onToolStart("写入", "");

        assertEquals("想法", think.toString());
        assertEquals("答复", streamed[0]);
        assertEquals(GmText.toolCallLine("检索", "关键词") + "\n"
                + GmText.toolResultLine("检索", "3 条") + "\n"
                + GmText.toolCallLine("写入", ""), tools.toString());
    }

    private long room(int contextLimit, int maxTotalMsgs) {
        return db.insertGmRoom("讨论测试房", contextLimit, maxTotalMsgs, 0);
    }

    private long member(long roomId, String name, boolean active, int maxMsgs) {
        long id = db.insertGmMember(roomId, name, null, "角色", "提示", "model", "base", "key",
                false, maxMsgs);
        db.getWritableDatabase().execSQL(
                "UPDATE gm_members SET active=? WHERE id=?",
                new Object[]{active ? 1 : 0, id});
        return id;
    }

    private static AppDatabase.GmMessage last(List<AppDatabase.GmMessage> msgs) {
        return msgs.get(msgs.size() - 1);
    }
}