package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;

import com.linyuan.app.data.AppDatabase;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Collections;

/**
 * 房间视图取数（V3-034 外提）：导出完成、待答问题数、当前发言人名字。真实 SQLite。
 *
 * <p>这三处都参与房间列表的状态点与「谁在说」标题；读库失败必须安静降级，
 * 不能把整个列表拖崩。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GmRoomViewOpsRobolectricTest {

    private Activity activity;
    private AppDatabase db;
    private long roomId;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.deleteDatabase("voice_companion.db");
        db = new AppDatabase(activity);
        roomId = db.insertGmRoom("视图取数房", 1000000, 0, 0);
    }

    @After
    public void tearDown() {
        db.close();
        activity.deleteDatabase("voice_companion.db");
    }

    @Test
    public void exportIsOnlyDoneWhenTheStateSaysDone() {
        assertFalse("新房默认未导出", GmRoomViewOps.exportDone(db, roomId));

        db.setGmRoomExportState(roomId, "done", "");
        assertTrue(GmRoomViewOps.exportDone(db, roomId));

        db.setGmRoomExportState(roomId, "failed", "超时");
        assertFalse(GmRoomViewOps.exportDone(db, roomId));
    }

    @Test
    public void missingRoomIsNotAnExportedRoom() {
        assertFalse(GmRoomViewOps.exportDone(db, 987654L));
    }

    @Test
    public void unansweredCountsPendingQuestionsUntilTheyAreAnswered() {
        assertEquals(0, GmRoomViewOps.unanswered(db, roomId));

        db.addGmPendingQuestion(roomId, 1L, "甲", "要不要先复现？",
                Collections.singletonList("要"), false);
        db.addGmPendingQuestion(roomId, 2L, "乙", "版本号是多少？", null, false);
        assertEquals(2, GmRoomViewOps.unanswered(db, roomId));

        db.markGmQuestionsAnswered(roomId);
        assertEquals("全部答复后归零", 0, GmRoomViewOps.unanswered(db, roomId));
    }

    @Test
    public void pendingQuestionsInAnotherRoomDoNotCount() {
        long other = db.insertGmRoom("另一个房", 1000000, 0, 0);
        db.addGmPendingQuestion(other, 1L, "甲", "问题", null, false);

        assertEquals(0, GmRoomViewOps.unanswered(db, roomId));
        assertEquals(1, GmRoomViewOps.unanswered(db, other));
    }

    @Test
    public void speakerNameComesFromTheMemberRow() {
        long id = db.insertGmMember(roomId, "甲", null, "角色", "提示", "model", "base", "key",
                false, 0);

        assertEquals("甲", GmRoomViewOps.speakerName(db, roomId, id));
    }

    @Test
    public void unknownOrNamelessMemberFallsBackToThePlaceholder() {
        assertEquals(GmShellText.memberName(null),
                GmRoomViewOps.speakerName(db, roomId, 424242L));

        long nameless = db.insertGmMember(roomId, null, null, "角色", "提示", "model", "base", "key",
                false, 0);
        assertEquals(GmShellText.memberName(null), GmRoomViewOps.speakerName(db, roomId, nameless));
    }

    @Test
    public void memberFromAnotherRoomIsNotTheSpeaker() {
        long other = db.insertGmRoom("另一个房", 1000000, 0, 0);
        long id = db.insertGmMember(other, "乙", null, "角色", "提示", "model", "base", "key",
                false, 0);

        assertEquals(GmShellText.memberName(null), GmRoomViewOps.speakerName(db, roomId, id));
    }
}