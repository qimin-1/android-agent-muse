package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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

import java.lang.reflect.Proxy;

/**
 * V3-079：导出流水线里两个不碰界面的纯函数。
 *
 * <p>apiKeyFallbackFor 依次查群成员（地址去尾斜杠、只认非空 Key）和全局设置；
 * isBlankSafe 只按 trim 判空。这两个函数此前 0 行执行。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GmExportFlowPureTest {

    private Activity activity;
    private AppDatabase db;
    private AppSettings settings;
    private GmExportFlow flow;
    private long roomId;

    private static String fake(String role) {
        return "test-" + role + "-value";
    }

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.deleteDatabase("voice_companion.db");
        db = new AppDatabase(activity);
        roomId = db.insertGmRoom("导出纯函数测试房", 1000000, 0, 30);
        settings = new AppSettings();
        settings.chatBaseUrl = "https://global.example/v1";
        settings.chatApiKey = fake("global");
        flow = new GmExportFlow(host(), activity, new GmUiKit(activity));
    }

    @After
    public void tearDown() {
        db.close();
        activity.deleteDatabase("voice_companion.db");
    }

    @Test
    public void memberKeyWinsWhenBaseUrlMatchesAfterTrim() {
        db.insertGmMember(roomId, "甲", "", "", "", "m", "https://member.example/v1/",
                fake("member"), true, 0, true, 0);
        assertEquals(fake("member"), flow.apiKeyFallbackFor("https://member.example/v1"));
        assertEquals(fake("member"), flow.apiKeyFallbackFor(" https://member.example/v1/ "));
    }

    @Test
    public void globalKeyIsUsedWhenNoMemberMatches() {
        db.insertGmMember(roomId, "乙", "", "", "", "m", "https://other.example/v1",
                "", true, 0, true, 0);
        assertEquals(fake("global"), flow.apiKeyFallbackFor("https://global.example/v1"));
        assertEquals("", flow.apiKeyFallbackFor("https://unknown.example/v1"));
        assertEquals("", flow.apiKeyFallbackFor(null));
    }

    @Test
    public void isBlankSafeOnlyTrims() {
        assertTrue(flow.isBlankSafe(null));
        assertTrue(flow.isBlankSafe(""));
        assertTrue(flow.isBlankSafe("   "));
        assertFalse(flow.isBlankSafe("x"));
    }

    private GmExportFlow.Host host() {
        return (GmExportFlow.Host) Proxy.newProxyInstance(
                GmExportFlow.Host.class.getClassLoader(),
                new Class<?>[]{GmExportFlow.Host.class},
                (proxy, method, args) -> {
                    if ("db".equals(method.getName())) return db;
                    if ("settings".equals(method.getName())) return settings;
                    if ("currentRoomId".equals(method.getName())) return roomId;
                    return null;
                });
    }
}