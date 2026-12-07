package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;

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
 * V3-073：阶段提示只播一次的行为测试。
 *
 * <p>原实现埋在 GroupChatManager 里，测试只能读源码。抽到 GmPhaseAnnouncer 后，
 * 用真实 SQLite 造房间/成员，喂固定的 token 估算与运行态，验证：
 * ① 0 阶段不播；② 首次进入阶段写一条 system；③ 重复调用不重播；
 * ④ 库里已有同阶段标记时只记 announced、不再插消息；⑤ 预算 95% 直接定稿阶段。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GmPhaseAnnouncerRobolectricTest {

    private Activity activity;
    private AppDatabase db;
    private long roomId;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.deleteDatabase("voice_companion.db");
        db = new AppDatabase(activity);
        roomId = db.insertGmRoom("阶段测试房", 1000000, 0, 30);
    }

    @After
    public void tearDown() {
        db.close();
        activity.deleteDatabase("voice_companion.db");
    }

    @Test
    public void zeroPhaseDoesNotAnnounce() {
        member("甲", true, 0);
        member("乙", true, 0);
        RoomRun run = new RoomRun();
        GmPhaseAnnouncer.announceIfNeeded(db, roomId, id -> 0, id -> run);
        assertEquals(0, systemMessages().size());
        assertTrue(run.announcedPhases.isEmpty());
    }

    @Test
    public void announcesOnceAndDeduplicates() {
        member("甲", true, 1);
        member("乙", true, 0);
        RoomRun run = new RoomRun();
        GmPhaseAnnouncer.announceIfNeeded(db, roomId, id -> 0, id -> run);

        List<AppDatabase.GmMessage> first = systemMessages();
        assertEquals(1, first.size());
        String stage = Convergence.phaseName(2);
        assertTrue(first.get(0).content.contains(GmPhaseNotice.marker(stage)));
        assertTrue(run.announcedPhases.contains(2));

        GmPhaseAnnouncer.announceIfNeeded(db, roomId, id -> 0, id -> run);
        assertEquals("同一阶段不能重播", 1, systemMessages().size());
    }

    @Test
    public void existingMarkerIsRememberedWithoutAnotherInsert() {
        member("甲", true, 1);
        member("乙", true, 0);
        String stage = Convergence.phaseName(2);
        db.insertGmMessage(roomId, 0L, GmShellText.systemRole(), GmIcons.pin(),
                GmPhaseNotice.marker(stage), false, "system", 0);

        RoomRun run = new RoomRun();
        GmPhaseAnnouncer.announceIfNeeded(db, roomId, id -> 0, id -> run);
        assertEquals("已有标记时不应再插一条", 1, systemMessages().size());
        assertTrue(run.announcedPhases.contains(2));
    }

    @Test
    public void budgetAlmostFullJumpsToFinalPhase() {
        member("甲", true, 1);
        member("乙", true, 0);
        RoomRun run = new RoomRun();
        GmPhaseAnnouncer.announceIfNeeded(db, roomId, id -> 960000, id -> run);
        List<AppDatabase.GmMessage> msgs = systemMessages();
        assertEquals(1, msgs.size());
        assertTrue(msgs.get(0).content.contains(GmPhaseNotice.marker(Convergence.phaseName(3))));
    }

    @Test
    public void managerDelegationKeepsTheSameBehavior() {
        member("甲", true, 1);
        member("乙", true, 0);
        GroupChatManager gm = new GroupChatManager(activity, db, new AppSettings());
        gm.announcePhaseIfNeeded(roomId, 1);
        assertEquals(1, systemMessages().size());
    }

    private void member(String name, boolean active, int confirmedRound) {
        long id = db.insertGmMember(roomId, name, null, "角色", "提示", "model", "base", "key", false, 0);
        db.getWritableDatabase().execSQL(
                "UPDATE gm_members SET active=?, confirmed_round=? WHERE id=?",
                new Object[]{active ? 1 : 0, confirmedRound, id});
    }

    private List<AppDatabase.GmMessage> systemMessages() {
        List<AppDatabase.GmMessage> out = new ArrayList<AppDatabase.GmMessage>();
        for (AppDatabase.GmMessage m : db.listGmMessages(roomId, 400)) {
            if ("system".equals(m.kind)) out.add(m);
        }
        return out;
    }
}