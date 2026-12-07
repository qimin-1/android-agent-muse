package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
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

/**
 * V3-070：群聊收敛取数的真实数据库行为测试。
 *
 * <p>GroupChatManager 原先 computedConvergence 只有结构测试读源码；这里用真实
 * SQLite 造房间/成员/尾部思考，直接验证「活跃/确认/沉默」口径，并确认管理器
 * 的一行委托没有改变结果。纯规则（Convergence.phase / GmRoundPlan）已有单测，
 * 本类只覆盖它们与数据库之间的接缝。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GmConvergenceOpsRobolectricTest {

    private Activity activity;
    private AppDatabase db;
    private long roomId;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.deleteDatabase("voice_companion.db");
        db = new AppDatabase(activity);
        roomId = db.insertGmRoom("收敛测试房", 1000000, 0, 30);
    }

    @After
    public void tearDown() {
        db.close();
        activity.deleteDatabase("voice_companion.db");
    }

    @Test
    public void countsOnlyActiveMembersAndTrailingThoughts() {
        long a = member("甲", true, 1, 2);
        long b = member("乙", true, 1, 1);
        long c = member("丙", true, 0, 3);
        member("丁", true, 0, 4);
        member("戊", false, 1, 5);

        insertThought(c, "丙的思考一");
        insertThought(c, "丙的思考二");

        Convergence conv = GmConvergenceOps.compute(db, roomId, null);
        assertEquals(4, conv.active);
        assertEquals(2, conv.confirmed);
        assertEquals(2, conv.notConfirmed.size());
        assertEquals(1, conv.notConfirmedButSilent2);
        assertTrue(conv.notConfirmed.contains("丙"));
        assertTrue(conv.notConfirmed.contains("丁"));

        GroupChatManager gm = new GroupChatManager(activity, db, new AppSettings());
        Convergence viaManager = gm.computeConvergence(roomId, null);
        assertEquals(conv.active, viaManager.active);
        assertEquals(conv.confirmed, viaManager.confirmed);
        assertEquals(conv.notConfirmed, viaManager.notConfirmed);
        assertEquals(conv.notConfirmedButSilent2, viaManager.notConfirmedButSilent2);
    }

    @Test
    public void confirmedRoundMarksConvergedAndDone() {
        member("甲", true, 1, 1);
        member("乙", true, 1, 2);
        Convergence conv = GmConvergenceOps.compute(db, roomId, null);
        assertEquals(2, conv.active);
        assertEquals(2, conv.confirmed);
        assertTrue(conv.done());
    }

    @Test
    public void pullableNamesFollowsSortedOrderAndSkipsPulled() {
        long a = member("甲", true, 1, 2);
        member("乙", true, 1, 1);
        member("丙", true, 0, 3);

        RoomRun run = new RoomRun();
        run.minorityPhase = true;
        String names = GmConvergenceOps.pullableNames(db, roomId, run);
        assertEquals("乙\n甲\n", names);

        run.pulledMemberIds.add(a);
        assertEquals("乙\n", GmConvergenceOps.pullableNames(db, roomId, run));
    }

    @Test
    public void pullableNamesIsNullOutsideMinorityPhase() {
        member("甲", true, 1, 1);
        assertNull(GmConvergenceOps.pullableNames(db, roomId, null));
        RoomRun run = new RoomRun();
        assertNull(GmConvergenceOps.pullableNames(db, roomId, run));
    }

    private long member(String name, boolean active, int confirmedRound, int sortOrder) {
        long id = db.insertGmMember(roomId, name, null, "角色", "提示", "model", "base", "key", false, 0);
        db.getWritableDatabase().execSQL(
                "UPDATE gm_members SET active=?, confirmed_round=?, sort_order=? WHERE id=?",
                new Object[]{active ? 1 : 0, confirmedRound, sortOrder, id});
        return id;
    }

    private void insertThought(long memberId, String text) {
        db.insertGmMessage(roomId, memberId, "丙", null, text, true, "chat", 1);
    }
}