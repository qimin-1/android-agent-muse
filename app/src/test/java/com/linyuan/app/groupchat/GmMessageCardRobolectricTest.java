package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.data.AppDatabase;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * V3-074：单条群消息气泡的真实构建。
 *
 * <p>GmMessageCard 304 行此前 0 行执行；这里用 Robolectric 的真实 View 树 + 真实 SQLite，
 * 直接构建用户消息、带思考/工具段的成员消息，断言正文与折叠段真的挂上了，并锁住角色色
 * 的稳定性。Host 只做最小桩：不跳转、不重试、没有待识别图片。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GmMessageCardRobolectricTest {

    private Activity activity;
    private AppDatabase db;
    private GmMessageCard card;
    private long roomId;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.deleteDatabase("voice_companion.db");
        db = new AppDatabase(activity);
        roomId = db.insertGmRoom("消息卡测试房", 1000000, 0, 30);
        card = new GmMessageCard(new StubHost(), activity, db, new GmUiKit(activity));
    }

    @After
    public void tearDown() {
        db.close();
        activity.deleteDatabase("voice_companion.db");
    }

    @Test
    public void userMessageRendersItsText() {
        AppDatabase.GmMessage m = message("我", "hello from user");
        View view = card.buildMessageCard(m);
        assertNotNull(view);
        assertTrue(anyText(view, "hello from user"));
    }

    @Test
    public void thinkingAndToolSectionsAreAttached() {
        AppDatabase.GmMessage m = message("甲", "答案@@THINKING:先想一下@@TOOLS:查了资料");
        View view = card.buildMessageCard(m);
        assertTrue(anyText(view, "答案"));
        assertTrue(anyText(view, "先想一下"));
        assertTrue(anyText(view, "查了资料"));
    }

    @Test
    public void assistantMessageKeepsTokenFooter() {
        AppDatabase.GmMessage m = message("乙", "最终回复");
        m.tokens = 123;
        m.promptTokens = 100;
        m.completionTokens = 23;
        m.genMs = 1500L;
        View view = card.buildMessageCard(m);
        assertTrue(anyText(view, "最终回复"));
        assertTrue(anyText(view, "23") || anyText(view, "123"));
    }

    @Test
    public void roleColorIsStableAndNameDependent() {
        assertEquals(GmMessageCard.roleColor("甲"), GmMessageCard.roleColor("甲"));
        assertNotEquals(GmMessageCard.roleColor("甲"), GmMessageCard.roleColor("乙"));
    }

    private AppDatabase.GmMessage message(String speaker, String content) {
        AppDatabase.GmMessage m = new AppDatabase.GmMessage();
        m.roomId = roomId;
        m.memberId = 0L;
        m.speaker = speaker;
        m.content = content;
        m.kind = "chat";
        m.tokens = 0;
        m.createdAt = 1700000000000L;
        return m;
    }

    private static boolean anyText(View root, String needle) {
        for (TextView tv : textsOf(root)) {
            if (tv.getText() != null && tv.getText().toString().contains(needle)) return true;
        }
        return false;
    }

    private static List<TextView> textsOf(View root) {
        List<TextView> out = new ArrayList<TextView>();
        collect(root, out);
        return out;
    }

    private static void collect(View v, List<TextView> out) {
        if (v instanceof TextView) out.add((TextView) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private final class StubHost implements GmMessageCard.Host {
        private final Set<Long> expandedIds = new HashSet<Long>();
        private final Set<String> expandedSections = new HashSet<String>();

        @Override public long viewRoomId() { return roomId; }

        @Override public Set<Long> expandedMsgIds() { return expandedIds; }

        @Override public Set<String> expandedSections() { return expandedSections; }

        @Override public void jumpToMessageSeq(int seq) { }

        @Override public LinearLayout chatList() { return new LinearLayout(activity); }

        @Override public String pendingFailureRoleName(long roomId) { return null; }

        @Override public String stripCooldownMarker(String reason) { return reason; }

        @Override public String fmtDuration(int seconds) { return seconds + "s"; }

        @Override public void onRetryButtonClick(long roomId) { }

        @Override public AppDatabase.GmMessage findPendingVisionMessage(long roomId) { return null; }

        @Override public void retryVisionForMessage(long roomId, long messageId) { }

        @Override public void showInquiryDraft(long inquiryId) { }
    }
}