package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;

import com.linyuan.app.assistant.DevRoleLibrary;
import com.linyuan.app.assistant.PersonaLibrary;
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
 * V3-076：建群工厂的真实落库行为。
 *
 * <p>GmRoomFactory 此前没有直接测试。这里用真实 SQLite 走两条路径：自定义模板（成员 JSON 解析、
 * 激活状态、宿主设置继承）和内置开发群模板（模板分发、按 phase 装配）。Toast / openRoom 由
 * 测试子类截获，不启动讨论、不访问网络。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GmRoomFactoryRobolectricTest {

    private Activity activity;
    private AppDatabase db;
    private RecordingManager gm;
    private GmRoomFactory factory;

    /** 测试用占位值，运行时拼出来，避免在源码里放像凭据的字面量。 */
    private static String fake(String role) {
        return "test-" + role + "-value";
    }

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.deleteDatabase("voice_companion.db");
        db = new AppDatabase(activity);
        AppSettings settings = new AppSettings();
        settings.chatModel = "chat-model";
        settings.chatBaseUrl = "https://chat.example/v1";
        settings.chatApiKey = fake("chat");
        gm = new RecordingManager(activity, db, settings);
        factory = new GmRoomFactory(gm, activity, db);
    }

    @After
    public void tearDown() {
        db.close();
        activity.deleteDatabase("voice_companion.db");
    }

    @Test
    public void customTemplateCreatesMembersAndOpensRoom() {
        AppDatabase.GmCustomTemplate ct = new AppDatabase.GmCustomTemplate();
        ct.title = "自定义测试房";
        ct.roomPrompt = "只讨论测试";
        ct.membersJson = "["
                + "{\"name\":\"甲\",\"avatar\":\"🅰\",\"roleDesc\":\"核心\",\"prompt\":\"甲提示词\","
                + "\"canSearch\":false,\"phase\":0,\"active\":true},"
                + "{\"name\":\"乙\",\"avatar\":\"🅱\",\"roleDesc\":\"后置\",\"prompt\":\"乙提示词\","
                + "\"canSearch\":true,\"phase\":1,\"active\":false},"
                + "{\"name\":\"\"}"
                + "]";

        factory.createRoomFromCustomTemplate(ct);

        List<AppDatabase.GmRoom> rooms = db.listGmRooms();
        assertEquals(1, rooms.size());
        AppDatabase.GmRoom room = rooms.get(0);
        assertEquals("自定义测试房", room.title);
        assertEquals("只讨论测试", room.globalPrompt);
        assertEquals(room.id, gm.openedRoomId);

        List<AppDatabase.GmMember> members = db.listGmMembers(room.id);
        assertEquals(2, members.size());

        AppDatabase.GmMember first = byName(members, "甲");
        assertNotNull(first);
        assertTrue(first.active);
        assertEquals(0, first.phase);
        assertFalse(first.canSearch);
        assertEquals("甲提示词", first.prompt);
        assertEquals("chat-model", first.model);
        assertEquals("https://chat.example/v1", first.baseUrl);
        assertEquals(fake("chat"), first.apiKey);

        AppDatabase.GmMember second = byName(members, "乙");
        assertNotNull(second);
        assertFalse(second.active);
        assertEquals(1, second.phase);
        assertTrue(second.canSearch);
        assertEquals("乙提示词", second.prompt);

        assertNotNull(gm.lastToast);
        assertTrue(gm.lastToast.contains("自定义测试房"));
    }

    @Test
    public void brokenMemberJsonReportsFailureWithoutOpeningRoom() {
        AppDatabase.GmCustomTemplate ct = new AppDatabase.GmCustomTemplate();
        ct.title = "坏模板房";
        ct.membersJson = "{\"name\":";

        factory.createRoomFromCustomTemplate(ct);

        assertEquals(-1L, gm.openedRoomId);
        assertNotNull(gm.lastToast);
        assertFalse(gm.lastToast.isEmpty());
        assertEquals(1, db.listGmRooms().size());
        assertTrue(db.listGmMembers(db.listGmRooms().get(0).id).isEmpty());
    }

    @Test
    public void specialTemplateBuildsSoloDevRoomByPhase() {
        factory.createRoomFromTemplate(new String[]{"被忽略的标题", "", "", "__DEV_SOLO__"});

        List<AppDatabase.GmRoom> rooms = db.listGmRooms();
        assertEquals(1, rooms.size());
        AppDatabase.GmRoom room = rooms.get(0);
        assertEquals(GmRoomText.titleSolo(), room.title);
        assertEquals(room.id, gm.openedRoomId);
        assertEquals(GmRoomText.devRoomPrompt(true), room.globalPrompt);

        List<AppDatabase.GmMember> members = db.listGmMembers(room.id);
        assertEquals(DevRoleLibrary.soloRoles().size(), members.size());
        assertFalse(members.isEmpty());
        for (AppDatabase.GmMember m : members) {
            assertEquals(m.phase == 0, m.active);
            assertEquals("chat-model", m.model);
            assertEquals(fake("chat"), m.apiKey);
        }
        assertNotNull(gm.lastToast);
        assertTrue(gm.lastToast.contains(room.title));
    }

    @Test
    public void celebrityPromptFallsBackWhenArchiveIsMissing() {
        String[] row = {"某名人", "🎩", "原始提示词", "definitely-not-a-persona-asset"};
        assertEquals("原始提示词", factory.buildCelebrityPrompt(row));

        String[] noAsset = {"某名人", "🎩", "另一段提示词"};
        assertEquals("另一段提示词", factory.buildCelebrityPrompt(noAsset));
    }

    @Test
    public void celebrityPromptUsesBundledArchiveWhenPresent() {
        String[] row = {"芒格式思维", "🎩", "兜底描述", "munger"};
        String prompt = factory.buildCelebrityPrompt(row);
        assertNotEquals("兜底描述", prompt);
        assertTrue(prompt.length() > row[2].length());
    }

    private static AppDatabase.GmMember byName(List<AppDatabase.GmMember> members, String name) {
        for (AppDatabase.GmMember m : members) {
            if (name.equals(m.name)) return m;
        }
        return null;
    }

    /** 只截获展示副作用；其余行为沿用真实 GroupChatManager。 */
    private static final class RecordingManager extends GroupChatManager {
        private String lastToast;
        private long openedRoomId = -1L;

        RecordingManager(Activity activity, AppDatabase db, AppSettings settings) {
            super(activity, db, settings);
        }

        @Override
        void showToast(String s) {
            lastToast = s;
        }

        @Override
        void openRoom(long roomId) {
            openedRoomId = roomId;
        }
    }
}