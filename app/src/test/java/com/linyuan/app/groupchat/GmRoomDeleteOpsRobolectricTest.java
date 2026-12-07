package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import android.app.Activity;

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
 * 删除房间的收尾顺序（V3-036 外提）：停讨论/清缓冲 → 删库 → 关窗回列表。
 *
 * <p>顺序是契约：先删库会让还在跑的回合往已删除的房写消息。真实 SQLite 断言
 * 「before 执行时房间还在、after 执行时房间已经没了」。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GmRoomDeleteOpsRobolectricTest {

    private Activity activity;
    private AppDatabase db;
    private long roomId;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.deleteDatabase("voice_companion.db");
        db = new AppDatabase(activity);
        roomId = db.insertGmRoom("待删房", 1000000, 0, 0);
    }

    @After
    public void tearDown() {
        db.close();
        activity.deleteDatabase("voice_companion.db");
    }

    @Test
    public void cascadeDeletesTheRowBetweenTheTwoHooks() {
        final List<String> events = new ArrayList<String>();
        final boolean[] existedBefore = new boolean[1];
        final boolean[] goneAfter = new boolean[1];

        GmRoomDeleteOps.cascade(db, roomId, () -> {
            events.add("before");
            existedBefore[0] = db.getGmRoom(roomId) != null;
        }, () -> {
            events.add("after");
            goneAfter[0] = db.getGmRoom(roomId) == null;
        });

        assertEquals("顺序固定为 before → after", 2, events.size());
        assertEquals("before", events.get(0));
        assertEquals("after", events.get(1));
        assertNotNull("删除前房间必须还在", Boolean.valueOf(existedBefore[0]));
        assertNotNull("删除后房间必须已消失", Boolean.valueOf(goneAfter[0]));
        assertNull(db.getGmRoom(roomId));
    }

    @Test
    public void nullHooksAreTolerated() {
        GmRoomDeleteOps.cascade(db, roomId, null, null);
        assertNull(db.getGmRoom(roomId));
    }

    @Test
    public void deletingAMissingRoomDoesNotThrow() {
        GmRoomDeleteOps.cascade(db, 999999L, () -> { }, null);
    }

    @Test
    public void membersOfTheDeletedRoomAreGoneToo() {
        long memberId = db.insertGmMember(roomId, "甲", null, "角色", "提示", "model", "base", "key",
                false, 0);

        GmRoomDeleteOps.cascade(db, roomId, null, null);

        assertEquals("成员随房删除", 0, db.listGmMembers(roomId).size());
        assertNull(db.getGmMember(memberId));
    }
}