package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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

import java.lang.reflect.Proxy;

/**
 * V3-079：导出全文与 token 估算的真实 SQLite 行为。
 *
 * <p>GmExportTranscript 此前 0 行执行。这里不启动界面、不调模型：只验证系统消息/空正文
 * 被跳过、正文标记被剥掉、token 估算按「文本 + 8」累加，以及空房间返回空串。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GmExportTranscriptRobolectricTest {

    private Activity activity;
    private AppDatabase db;
    private GmExportTranscript transcript;
    private long roomId;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.deleteDatabase("voice_companion.db");
        db = new AppDatabase(activity);
        roomId = db.insertGmRoom("导出测试房", 1000000, 0, 30);
        transcript = new GmExportTranscript(host());
    }

    @After
    public void tearDown() {
        db.close();
        activity.deleteDatabase("voice_companion.db");
    }

    @Test
    public void estimateTokensSkipsSystemAndBlankMessages() {
        db.insertGmMessage(roomId, 0L, "系统", "", "系统公告不该计入", false, "system", 0);
        db.insertGmMessage(roomId, 0L, "甲", "", "   ", false, "chat", 0);
        db.insertGmMessage(roomId, 0L, "甲", "", "hello", false, "chat", 0);
        db.insertGmMessage(roomId, 0L, "乙", "", "世界", false, "chat", 0);

        long expected = AiClient.estimateTokensText("hello") + 8L
                + AiClient.estimateTokensText("世界") + 8L;
        assertEquals(expected, transcript.estimateTokens());
    }

    @Test
    public void fullTranscriptKeepsSpeakersAndStripsMarkers() {
        db.insertGmMessage(roomId, 0L, "甲", "", "第一段@@THINKING:内部想法", false, "chat", 0);
        db.insertGmMessage(roomId, 0L, "乙", "", "第二段", false, "chat", 0);

        String text = transcript.buildFullTranscript(roomId);
        assertTrue(text.contains("导出测试房"));
        assertTrue(text.contains("甲"));
        assertTrue(text.contains("第一段"));
        assertTrue(text.contains("第二段"));
        assertFalse(text.contains("内部想法"));
        assertTrue(text.contains("---"));
    }

    @Test
    public void emptyRoomProducesEmptyTranscript() {
        assertEquals("", transcript.buildFullTranscript(roomId));
    }

    private GmExportFlow.Host host() {
        return (GmExportFlow.Host) Proxy.newProxyInstance(
                GmExportFlow.Host.class.getClassLoader(),
                new Class<?>[]{GmExportFlow.Host.class},
                (proxy, method, args) -> {
                    if ("db".equals(method.getName())) return db;
                    if ("currentRoomId".equals(method.getName())) return roomId;
                    if ("settings".equals(method.getName())) return new AppSettings();
                    return null;
                });
    }
}