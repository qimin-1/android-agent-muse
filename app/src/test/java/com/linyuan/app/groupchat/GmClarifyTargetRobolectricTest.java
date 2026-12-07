package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * 澄清回合的目标解析（GmClarifyTarget，GmClarifyOps 的 0% 部分外提后实测）。
 *
 * <p>两条回退链都要钉住：成员自己填的地址/模型 > 主对话 chat 那套 > 默认站；
 * 目标锚点 = 群 goalText > 用户第一句 > 空串。任何一环取不到都不许把澄清回合整个打断。
 * 凭据字段只验证「有值就跟随设置」的路径，测试里不写任何形似密钥的字面量。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GmClarifyTargetRobolectricTest {

    private AppDatabase db;
    private AppSettings st;
    private long roomId;

    @Before
    public void setUp() {
        db = new AppDatabase(RuntimeEnvironment.getApplication());
        st = new AppSettings();
        st.chatBaseUrl = "https://global-chat.example/v1";
        st.chatModel = "global-chat-model";
        roomId = db.insertGmRoom("澄清房", 1000000, 0, 0);
    }

    @Test
    public void memberSettingsWinOverGlobalSettings() {
        db.insertGmMember(roomId, "甲", null, "角色", "提示", "member-model",
                "https://member.example/v1", null, false, 0);

        GmClarifyTarget t = GmClarifyTarget.resolve(db, st, roomId, "甲", null);

        assertNotNull(t.member);
        assertEquals("甲", t.member.name);
        assertEquals("https://member.example/v1", t.base);
        assertEquals("member-model", t.model);
    }

    @Test
    public void blankMemberValuesFallBackToGlobalSettings() {
        db.insertGmMember(roomId, "乙", null, "角色", "提示", "  ",
                "  ", null, false, 0);

        GmClarifyTarget t = GmClarifyTarget.resolve(db, st, roomId, "乙", null);

        assertEquals("乙", t.member.name);
        assertEquals("https://global-chat.example/v1", t.base);
        assertEquals("global-chat-model", t.model);
    }

    @Test
    public void unknownAskerUsesGlobalSettingsAndNoMember() {
        GmClarifyTarget t = GmClarifyTarget.resolve(db, st, roomId, "查无此人", null);

        assertNull("找不到成员就不该造一个", t.member);
        assertEquals("https://global-chat.example/v1", t.base);
        assertEquals("global-chat-model", t.model);
    }

    @Test
    public void emptyBaseFallsBackToTheDefaultEndpoint() {
        st.chatBaseUrl = "   ";

        assertEquals("https://dashscope.aliyuncs.com/compatible-mode/v1",
                GmClarifyTarget.resolve(db, st, roomId, "谁", null).base);
    }

    @Test
    public void goalTextWinsAndIsTrimmed() {
        db.setGmRoomGoalMode(roomId, true, "  把预算表核对完  ");

        assertEquals("把预算表核对完",
                GmClarifyTarget.resolve(db, st, roomId, "甲", "用户第一句").goalLine);
    }

    @Test
    public void blankGoalFallsBackToTheFirstUserAsk() {
        db.setGmRoomGoalMode(roomId, true, "   ");

        assertEquals("用户第一句",
                GmClarifyTarget.resolve(db, st, roomId, "甲", "用户第一句").goalLine);
    }

    @Test
    public void bothMissingYieldEmptyGoal() {
        GmClarifyTarget t = GmClarifyTarget.resolve(db, st, roomId, "甲", null);

        assertEquals("", t.goalLine);
        assertTrue(t.goalLine.isEmpty());
    }
}