package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;
import java.util.Set;

/**
 * 基础信息公告的读/写（V3-032 外提后的新归属）：清单与「已注入」标记、其它需求房摘要、
 * 缺失 ids 的错误、按 id 注入后的系统消息与回执。
 *
 * <p>真实 SQLite。这两个动作决定模型「本群能看到哪些基础信息」，读错会把别的群的需求带进来，
 * 写错会让公告与实际注入集合不一致。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GmBasicInfoOpsRobolectricTest {

    private Activity activity;
    private AppDatabase db;
    private GroupChatManager gm;
    private long roomId;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.deleteDatabase("voice_companion.db");
        db = new AppDatabase(activity);
        gm = new GroupChatManager(activity, db, new AppSettings());
        roomId = db.insertGmRoom("基础信息测试房", 1000000, 0, 0);
    }

    @After
    public void tearDown() {
        db.close();
        activity.deleteDatabase("voice_companion.db");
    }

    @Test
    public void readListsBasicInfoWithItsInjectedFlag() throws Exception {
        long first = db.insertGmBasicInfo("项目背景", "单模块 Android 项目", "背景");
        long second = db.insertGmBasicInfo("偏好", "不要 androidx", "约束");
        db.setInjectedBasicInfoIds(roomId, new java.util.HashSet<>(java.util.Collections.singletonList(first)));

        JSONObject json = new JSONObject(GmBasicInfoOps.read(db, roomId));
        JSONArray list = json.getJSONArray("basic_info");
        assertEquals(2, list.length());
        assertEquals(first, list.getJSONObject(0).getLong("id"));
        assertTrue(list.getJSONObject(0).getBoolean("already_injected"));
        assertEquals(second, list.getJSONObject(1).getLong("id"));
        assertFalse(list.getJSONObject(1).getBoolean("already_injected"));
        assertEquals("项目背景", list.getJSONObject(0).getString("title"));
        assertEquals("背景", list.getJSONObject(0).getString("category"));
        assertTrue("提示字段要带上使用说明", json.getString("hint").length() > 0);
    }

    @Test
    public void readExcludesTheCurrentRoomFromArchiveDemands() throws Exception {
        JSONObject json = new JSONObject(GmBasicInfoOps.read(db, roomId));
        JSONArray demands = json.getJSONArray("user_archive_demands");
        for (int i = 0; i < demands.length(); i++) {
            assertFalse("当前房不该出现在需求摘要里",
                    demands.getJSONObject(i).getLong("demand_id") == roomId);
        }
    }

    @Test
    public void applyWithoutIdsIsAnExplicitError() {
        assertEquals(GmAdminJson.missingIdsError(), GmBasicInfoOps.apply(gm, roomId, null));

        JSONObject args = new JSONObject();
        assertEquals(GmAdminJson.missingIdsError(), GmBasicInfoOps.apply(gm, roomId, args));
    }

    @Test
    public void applyStoresTheWantedIdsAndLeavesANotice() throws Exception {
        long id = db.insertGmBasicInfo("项目背景", "内容", "背景");
        JSONObject args = new JSONObject().put("ids", String.valueOf(id));

        JSONObject res = new JSONObject(GmBasicInfoOps.apply(gm, roomId, args));

        assertTrue(res.getBoolean("success"));
        assertEquals(1, res.getInt("injected_count"));
        Set<Long> injected = db.getInjectedBasicInfoIds(roomId);
        assertEquals(1, injected.size());
        assertTrue(injected.contains(id));

        List<AppDatabase.GmMessage> msgs = db.listGmMessages(roomId, 50);
        assertEquals(1, msgs.size());
        assertEquals("system", msgs.get(0).kind);
        assertEquals(GmAdminNotices.basicInfoNote(1, 1, "项目背景", 1, 0), msgs.get(0).content);
        assertTrue(res.getString("message").contains(msgs.get(0).content));
    }

    @Test
    public void applyWithUnknownIdReportsZeroMatchedAndSaysSo() throws Exception {
        JSONObject args = new JSONObject().put("ids", "999999");

        JSONObject res = new JSONObject(GmBasicInfoOps.apply(gm, roomId, args));

        assertEquals(0, res.getInt("injected_count"));
        List<AppDatabase.GmMessage> msgs = db.listGmMessages(roomId, 50);
        assertTrue("要提示 id 不存在，让模型核对后重传",
                msgs.get(0).content.contains("不存在"));
        assertEquals("注入集合仍按请求写入（即使没命中任何条目）",
                1, db.getInjectedBasicInfoIds(roomId).size());
    }

    @Test
    public void applyReplacesThePreviousSetInsteadOfAppending() throws Exception {
        long a = db.insertGmBasicInfo("A", "", "背景");
        long b = db.insertGmBasicInfo("B", "", "背景");

        GmBasicInfoOps.apply(gm, roomId, new JSONObject().put("ids", String.valueOf(a)));
        JSONObject res = new JSONObject(
                GmBasicInfoOps.apply(gm, roomId, new JSONObject().put("ids", String.valueOf(b))));

        assertEquals(1, res.getInt("injected_count"));
        Set<Long> injected = db.getInjectedBasicInfoIds(roomId);
        assertEquals(1, injected.size());
        assertTrue(injected.contains(b));
        assertFalse(injected.contains(a));
        List<AppDatabase.GmMessage> msgs = db.listGmMessages(roomId, 50);
        assertEquals("每次注入都要留一条系统消息", 2, msgs.size());
    }
}