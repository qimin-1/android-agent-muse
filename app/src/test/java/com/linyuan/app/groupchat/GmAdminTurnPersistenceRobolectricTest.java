package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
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

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 管理员回合的落库与幻觉复核守卫（真实 SQLite，不发请求）。
 *
 * <p>这两条落库路径是管理员页「上一轮问过什么、模型回了什么、失败原因是什么」的唯一来源；
 * 幻觉复核的早退分支保证空回答不会被当成一次真实发言再发一遍。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GmAdminTurnPersistenceRobolectricTest {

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
        roomId = db.insertGmRoom("管理员测试房", 1000000, 0, 0);
    }

    @After
    public void tearDown() {
        db.close();
        activity.deleteDatabase("voice_companion.db");
    }

    @Test
    public void successfulTurnStoresUserQuestionAndAnswer() {
        AtomicBoolean flag = new AtomicBoolean(false);

        gm.saveAdminTurnResult(roomId, flag, "帮我看下还有哪些没做", "还剩两项。", "先查台账", "🔧 read_file");

        List<AppDatabase.GmAdminMessage> all = db.listGmAdminMessages(roomId, 50);
        assertEquals(2, all.size());
        assertEquals("user", all.get(0).role);
        assertEquals("帮我看下还有哪些没做", all.get(0).content);
        assertEquals("assistant", all.get(1).role);
        assertEquals("还剩两项。", all.get(1).content);
        assertEquals("先查台账", all.get(1).reasoning);
        assertEquals("🔧 read_file", all.get(1).toolLog);
    }

    @Test
    public void failedTurnStoresUserQuestionAndTheFailureLine() {
        AtomicBoolean flag = new AtomicBoolean(false);

        gm.saveAdminTurnFailure(roomId, flag, "继续", new RuntimeException("连接被重置"), new StringBuilder("  🔧 retry  "));

        List<AppDatabase.GmAdminMessage> all = db.listGmAdminMessages(roomId, 50);
        assertEquals(2, all.size());
        assertEquals("user", all.get(0).role);
        assertEquals("继续", all.get(0).content);
        assertEquals("assistant", all.get(1).role);
        assertEquals(GmAdminFailureText.turnFailed("连接被重置"), all.get(1).content);
        assertEquals("", all.get(1).reasoning);
        assertEquals("工具日志要去两端空白", "🔧 retry", all.get(1).toolLog);
    }

    @Test
    public void failureWithoutAMessageStillNamesTheException() {
        gm.saveAdminTurnFailure(roomId, new AtomicBoolean(false), "再来一次",
                new IllegalStateException(), new StringBuilder());

        List<AppDatabase.GmAdminMessage> all = db.listGmAdminMessages(roomId, 50);
        assertTrue(all.get(1).content.contains("java.lang.IllegalStateException"));
        assertEquals("", all.get(1).toolLog);
    }

    @Test
    public void phantomRecheckReturnsNullAndEmptyAnswersUntouched() {
        assertNull(gm.recheckPhantomClaim(roomId, null, new AppSettings(), "sys", null, "q", null, null));

        AiClient.ChatResult empty = new AiClient.ChatResult("   ", "");
        assertSame("空回答不该再走一次复核",
                empty, gm.recheckPhantomClaim(roomId, empty, new AppSettings(), "sys", null, "q", null, null));

        AiClient.ChatResult nullContent = new AiClient.ChatResult(null, "");
        assertSame(nullContent,
                gm.recheckPhantomClaim(roomId, nullContent, new AppSettings(), "sys", null, "q", null, null));
    }

    @Test
    public void phantomRecheckRespectsTheStopFlag() {
        AiClient.ChatResult res = new AiClient.ChatResult("我已经把文件建好了。", "");
        AtomicBoolean stopped = new AtomicBoolean(true);

        assertSame("已叫停就不再复核",
                res, gm.recheckPhantomClaim(roomId, res, new AppSettings(), "sys", null, "q", null, stopped));
    }

    @Test
    public void failureAndSuccessAreAppendedInCallOrder() {
        gm.saveAdminTurnResult(roomId, new AtomicBoolean(false), "第一问", "第一答", "", "");
        gm.saveAdminTurnFailure(roomId, new AtomicBoolean(false), "第二问",
                new RuntimeException("超时"), new StringBuilder());

        List<AppDatabase.GmAdminMessage> all = db.listGmAdminMessages(roomId, 50);
        assertEquals(4, all.size());
        assertEquals("第一问", all.get(0).content);
        assertEquals("第一答", all.get(1).content);
        assertEquals("第二问", all.get(2).content);
        assertNotNull(all.get(3).content);
    }
}