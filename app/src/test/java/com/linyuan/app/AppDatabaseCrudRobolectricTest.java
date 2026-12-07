package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.data.DbModelTypes.DshTask;
import com.linyuan.app.data.DbModelTypes.MessageItem;
import com.linyuan.app.data.DbModelTypes.TapScript;
import com.linyuan.app.data.DbModelTypes.UserDoc;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

/** L-016：真实 SQLite（Robolectric）下 AppDatabase 的写入/读取/更新/删除闭环。 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class AppDatabaseCrudRobolectricTest {

    @Test
    public void userDocsRoundTrip() {
        AppDatabase db = new AppDatabase(RuntimeEnvironment.getApplication());
        long id = db.insertUserDoc("周报", "第一版内容", "manual");
        assertTrue(id > 0);

        UserDoc doc = db.getUserDoc(id);
        assertNotNull(doc);
        assertEquals("周报", doc.title);
        assertEquals("第一版内容", db.getUserDocContent(id));
        assertEquals(1, db.listUserDocs().size());
        assertTrue(db.findUserDocsByTitle("周报").size() >= 1);

        db.updateUserDoc(id, "周报 v2", "第二版内容");
        assertEquals("第二版内容", db.getUserDocContent(id));
        assertEquals("周报 v2", db.getUserDoc(id).title);

        db.deleteUserDoc(id);
        assertNull(db.getUserDoc(id));
    }

    @Test
    public void messagesRoundTripAndOrder() {
        AppDatabase db = new AppDatabase(RuntimeEnvironment.getApplication());
        long a = db.insertMessage("user", "你好", null, "m1", 3, 7L);
        long b = db.insertMessage("assistant", "在的", "/tmp/a.wav", "m1", 5, 7L, true);
        assertTrue(a > 0 && b > a);

        List<MessageItem> recent = db.listRecentMessages(10);
        assertTrue(recent.size() >= 2);

        db.updateMessageContent(a, "你好呀");
        db.updateAudioPath(b, "/tmp/b.wav");
        boolean updated = false;
        for (MessageItem m : db.listMessages(10)) {
            if (m.id == a && "你好呀".equals(m.content)) updated = true;
        }
        assertTrue("更新后的内容应能读回", updated);
        assertEquals("user", db.getMessageRole(a));
        assertTrue(db.getMaxMessageId() >= b);
        assertTrue(db.listRecentMessagesSince(0L, 10).size() >= 2);
    }

    @Test
    public void tapScriptsRoundTripAndFlowDelete() {
        AppDatabase db = new AppDatabase(RuntimeEnvironment.getApplication());
        long id = db.insertTapScript("登录", "com.demo", ".Main", "home", 0.5, 0.6, 1,
                "login", "点登录");
        assertTrue(id > 0);
        TapScript script = db.getTapScript(id);
        assertNotNull(script);
        assertEquals("登录", script.label);
        assertEquals(1, db.listTapScripts("com.demo", 10).size());
        assertEquals(1, db.listTapScriptsByFlow("login").size());

        db.updateTapScript(id, "登录 v2", "再点一次");
        db.updateTapScriptPos(id, 0.8, 0.9);
        db.touchTapScript(id);
        TapScript updated = db.getTapScript(id);
        assertEquals("登录 v2", updated.label);
        assertEquals(0.8, updated.xPercent, 0.0001);
        assertTrue(updated.usedCount >= 1);

        db.deleteTapScriptFlow("login");
        assertTrue(db.listTapScriptsByFlow("login").isEmpty());
        db.deleteTapScript(id);
        assertNull(db.getTapScript(id));
    }

    @Test
    public void dshTaskLifecycleAndBinding() {
        AppDatabase db = new AppDatabase(RuntimeEnvironment.getApplication());
        long conversation = 42L;
        db.createDshTask("req-1", conversation, "标题", "提示词");
        assertNotNull(db.getDshTask("req-1"));

        db.updateDshTaskAccepted("req-1", "server-9", "session-9");
        db.updateDshTaskProgress("req-1", "进度 50%");
        DshTask running = db.getDshTask("req-1");
        assertEquals("server-9", running.dshTaskId);
        assertEquals("session-9", running.sessionId);

        db.finishDshTask("req-1", "done", "结果文本");
        DshTask done = db.getDshTask("req-1");
        assertEquals("done", done.status);
        assertEquals("结果文本", done.result);
        assertNull("已完成任务不应出现在未完成清单",
                findIn(db.listUnfinishedDshTasks(), "req-1"));

        assertNotNull(db.findDshTaskByServerId("server-9"));
        assertNotNull(db.latestDshTask(conversation));
        assertNotNull(db.findLatestDshTaskForConversation(conversation));

        db.bindConversation(conversation, "session-9", "会话标题");
        assertNotNull(db.getDshBinding(conversation));

        db.deleteDshConversationData(conversation);
        assertNull(db.getDshBinding(conversation));
        assertNull(db.getDshTask("req-1"));
    }

    private static DshTask findIn(List<DshTask> tasks, String requestId) {
        for (DshTask t : tasks) {
            if (requestId.equals(t.requestId)) return t;
        }
        return null;
    }
}