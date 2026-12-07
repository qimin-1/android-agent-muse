package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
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
 * V3-075：群聊小工具的纯行为测试。
 *
 * <p>覆盖两个此前 0 行执行的类：GmAdminConfigResolver（管理员模型覆盖与六项夹取）和
 * GmQuestionBoard（问题板分节、第一句用户发言）。两者都只依赖真实 SQLite/内存对象，
 * 不需要启动讨论，也不会访问网络。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GmSmallHelpersRobolectricTest {

    private Activity activity;
    private AppDatabase db;
    private long roomId;
    private GroupChatManager gm;

    /** 测试用占位值，运行时拼出来，避免在源码里放像凭据的字面量。 */
    private static String fake(String role) {
        return "test-" + role + "-value";
    }

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.deleteDatabase("voice_companion.db");
        db = new AppDatabase(activity);
        roomId = db.insertGmRoom("小工具测试房", 1000000, 0, 30);
        AppSettings settings = new AppSettings();
        settings.baseUrl = "https://host.example/v1";
        settings.apiKey = fake("host");
        settings.model = "host-model";
        settings.thinkLevel = 3;
        settings.maxToolIterations = 77;
        settings.webSearchEnabled = true;
        gm = new GroupChatManager(activity, db, settings);
    }

    @After
    public void tearDown() {
        db.close();
        activity.deleteDatabase("voice_companion.db");
    }

    @Test
    public void adminSettingsFallsBackToHostSettings() {
        AppSettings st = new GmAdminConfigResolver(gm, db).adminSettings(roomId);
        assertEquals("https://host.example/v1", st.baseUrl);
        assertEquals(fake("host"), st.apiKey);
        assertEquals("host-model", st.model);
        assertEquals("https://host.example/v1", st.chatBaseUrl);
        assertEquals("host-model", st.chatModel);
        assertEquals("1.0", st.temperature);
        assertEquals("110000", st.maxTokens);
        assertEquals(3, st.thinkLevel);
        assertTrue(st.enableThinking);
        assertTrue(st.webSearchEnabled);
    }

    @Test
    public void adminConfigOverridesAndSelfHealsExtremes() {
        AppDatabase.GmAdminConfig cfg = new AppDatabase.GmAdminConfig();
        cfg.roomId = roomId;
        cfg.baseUrl = "https://cfg.example/v1";
        cfg.apiKey = fake("cfg");
        cfg.model = "cfg-model";
        cfg.thinkLevel = 1;
        cfg.repeatMinChars = 1;
        cfg.repeatLen = 1;
        cfg.repeatWindow = 1;
        cfg.repeatMax = 999;
        cfg.toolMaxIter = 999;
        cfg.repeatRetry = 99;
        db.setGmAdminConfig(cfg);

        GmAdminConfigResolver r = new GmAdminConfigResolver(gm, db);
        AppSettings st = r.adminSettings(roomId);
        assertEquals("https://cfg.example/v1", st.baseUrl);
        assertEquals(fake("cfg"), st.apiKey);
        assertEquals("cfg-model", st.model);
        assertEquals(1, st.thinkLevel);

        AiClient.SpeakLimits lim = r.speakLimitsFor(roomId);
        assertEquals(500, lim.repeatMinChars);
        assertEquals(100, lim.repeatLen);
        assertEquals(300, lim.repeatWindow);
        assertEquals(100, lim.repeatMax);
        assertEquals(100, lim.toolMaxIter);
        assertEquals(10, lim.repeatRetry);
        assertEquals(1_000_000, r.adminContextLimit(roomId));
        st.maxToolIterations = 0;
        assertEquals(77, r.adminIters(st));
        st.maxToolIterations = 5;
        assertEquals(5, r.adminIters(st));
    }

    @Test
    public void questionBoardListsPendingQuestions() {
        db.addGmPendingQuestion(roomId, 1L, "甲", "要不要上线？", null, false);
        GmQuestionBoard board = new GmQuestionBoard(db);
        String text = board.buildQuestionBoard(roomId, false);
        assertTrue(text.contains("待答 1 条"));
        assertTrue(text.contains("甲"));
        assertTrue(text.contains("要不要上线？"));
    }

    @Test
    public void firstUserAskSkipsEmptyAndStripsMarkers() {
        List<AppDatabase.GmMessage> msgs = new ArrayList<>();
        msgs.add(message("甲", "hi"));
        msgs.add(message(GmShellText.selfRole(), "帮我看看@@THINKING:想一下@@IMG:/tmp/a.jpg"));
        assertEquals("帮我看看", GmQuestionBoard.firstUserAsk(msgs));
        assertEquals("", GmQuestionBoard.firstUserAsk(null));
    }

    private static AppDatabase.GmMessage message(String speaker, String content) {
        AppDatabase.GmMessage m = new AppDatabase.GmMessage();
        m.speaker = speaker;
        m.content = content;
        m.kind = "chat";
        m.createdAt = 1700000000000L;
        return m;
    }
}