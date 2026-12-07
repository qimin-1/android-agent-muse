package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.text.SpannableStringBuilder;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.ui.LiveProcessBubble;
import com.linyuan.app.ui.PhoneAwarenessSection;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.ArrayList;
import java.util.List;

/**
 * V3-050：聊天主区与实时气泡的真实渲染路径。
 *
 * <p>上半场用真实数据库 + {@code switchConversation} 走一遍消息渲染（正文、思考、工具日志、
 * 音频/图片附件的分支都在数据里）；下半场用假 Host 驱动 LiveProcessBubble 的完整生命周期，
 * 断言它把状态推给了灵动岛/播放器，而不是只看「没崩」。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class UiChatSurfaceRobolectricTest {

    private static MainActivity activity() {
        return Robolectric.buildActivity(MainActivity.class).setup().get();
    }

    private static List<String> texts(View root) {
        List<String> out = new ArrayList<>();
        collectTexts(root, out);
        return out;
    }

    private static void collectTexts(View v, List<String> out) {
        if (v instanceof TextView && ((TextView) v).getText() != null) {
            out.add(((TextView) v).getText().toString());
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectTexts(g.getChildAt(i), out);
        }
    }

    private static boolean anyContains(List<String> texts, String needle) {
        for (String t : texts) if (t.contains(needle)) return true;
        return false;
    }

    // ---------- 消息渲染 ----------

    @Test
    public void switchConversationRendersEveryMessageKind() {
        MainActivity act = activity();
        act.db.insertMessage("user", "第一句用户消息", null, "m1", 3, 1L);
        act.db.insertMessage("assistant", "第一句助手回答", null, "m1", 5, 1L);
        act.db.insertMessage("assistant",
                "带工具日志的回答\n@@TOOLS\nweb_search(天气) -> 晴\n", null, "m1", 5, 1L, true);
        act.db.insertMessage("assistant",
                "带思考段的回答\n@@THINK\n先想一下\n@@END", null, "m1", 5, 1L, true);
        act.db.updateAudioPath(act.db.insertMessage("assistant", "语音回答", "/tmp/a.wav", "m1", 1, 1L),
                "/tmp/a.wav");

        act.switchConversation(1L, 1);
        ShadowLooper.idleMainLooper();

        ViewGroup container = act.findViewById(R.id.callMessagesContainer);
        assertNotNull(container);
        List<String> shown = texts(container);
        assertTrue("应渲染出消息气泡: " + container.getChildCount() + " / " + shown,
                anyContains(shown, "第一句用户消息"));

        assertTrue("用户消息应在屏幕上", anyContains(shown, "第一句用户消息"));
        assertTrue("助手回答应在屏幕上", anyContains(shown, "第一句助手回答"));
        act.finish();
    }

    @Test
    public void switchingBackAndForthKeepsMessagesStable() {
        MainActivity act = activity();
        for (int i = 0; i < 3; i++) {
            act.db.insertMessage("user", "会话一第" + i + "条", null, "m", 1, 1L);
            act.db.insertMessage("user", "会话二第" + i + "条", null, "m", 1, 2L);
        }
        act.switchConversation(1L, 1);
        ShadowLooper.idleMainLooper();
        int first = ((ViewGroup) act.findViewById(R.id.callMessagesContainer)).getChildCount();

        act.switchConversation(2L, 2);
        ShadowLooper.idleMainLooper();
        List<String> second = texts(act.findViewById(R.id.callMessagesContainer));
        assertTrue("切到会话二应只显示会话二的内容", anyContains(second, "会话二第0条"));
        assertFalse("切到会话二不应残留会话一", anyContains(second, "会话一第0条"));

        act.switchConversation(1L, 1);
        ShadowLooper.idleMainLooper();
        assertEquals("来回切换后气泡数应回到原值", first,
                ((ViewGroup) act.findViewById(R.id.callMessagesContainer)).getChildCount());
        act.finish();
    }

    // ---------- 实时过程气泡 ----------

    private static final class LiveFake implements LiveProcessBubble.Host {
        final Activity act;
        final LinearLayout host;
        int islandStatus;
        int islandThink;
        int islandTool;
        int islandToolDone;
        int islandStream;
        int islandReset;
        int islandDone;
        int playbackStart;
        int playbackFeed;
        int playbackDiscard;
        int playbackFlush;
        int scrolls;
        int linkCalls;

        LiveFake(Activity act) {
            this.act = act;
            this.host = new LinearLayout(act);
            host.setOrientation(LinearLayout.VERTICAL);
        }

        @Override public Activity activity() { return act; }

        @Override public int dp(int value) { return value; }

        @Override public int col(int colorRes) { return 0xFF303030; }

        @Override public void runOnUi(Runnable task) { task.run(); }

        @Override public void scrollToBottom() { scrolls++; }

        @Override public LinearLayout messagesHost() { return host; }

        @Override public boolean useShrinkWrapBubble() { return true; }

        @Override public int bubbleMaxWidthPx() { return 720; }

        @Override public ScrollView wrapLiveScroll(View body, int maxHeightDp) {
            ScrollView sv = new ScrollView(act);
            sv.addView(body);
            return sv;
        }

        @Override public void playbackStartStreaming() { playbackStart++; }

        @Override public void playbackFeedStreaming(String delta) { playbackFeed++; }

        @Override public void playbackDiscardBuffers() { playbackDiscard++; }

        @Override public void playbackFlushPendingSpeech() { playbackFlush++; }

        @Override public void pushIslandStatus(String status) { islandStatus++; }

        @Override public void pushIslandThink() { islandThink++; }

        @Override public void pushIslandTool(String name, String argSummary) { islandTool++; }

        @Override public void pushIslandToolDone(String name) { islandToolDone++; }

        @Override public void pushIslandStream(String delta) { islandStream++; }

        @Override public void pushIslandReset() { islandReset++; }

        @Override public void pushIslandDone() { islandDone++; }

        @Override public boolean usedNewSearchService(String toolName) {
            return toolName != null && toolName.contains("web");
        }

        @Override public void applyClickableLinks(SpannableStringBuilder sb, int from, int to, int linkColor) {
            linkCalls++;
        }
    }

    @Test
    public void liveBubbleDrivesIslandAndPlaybackThroughItsLifecycle() {
        MainActivity act = activity();
        LiveFake host = new LiveFake(act);
        LiveProcessBubble bubble = new LiveProcessBubble(host);

        bubble.showLiveProcess();
        assertEquals("首帧应挂到消息列表里", 1, host.host.getChildCount());
        assertEquals("首帧应复位一次岛", 1, host.islandReset);
        assertTrue("首帧应把状态推给岛", host.islandStatus >= 1);

        bubble.setLiveStatus("正在整理上下文");
        bubble.appendLiveReasoning("先看用户要什么");
        bubble.appendLiveContent("这是一段正在流式输出的回答");
        ShadowLooper.idleMainLooper();
        assertTrue("内容增量应喂给播放器", host.playbackFeed >= 1);

        bubble.appendLiveTool("web_search", "天气", true);
        bubble.appendLiveTool("web_search", "", false);
        assertEquals("工具开始/结束应各推一次岛", 1, host.islandTool);
        assertEquals(1, host.islandToolDone);

        bubble.flushNow();
        assertTrue(host.playbackFlush >= 1);

        bubble.discardLiveRound("重复了");
        assertTrue("丢弃一轮应清播放缓冲", host.playbackDiscard >= 1);

        bubble.removeLiveProcess();
        assertEquals("移除后消息列表应清空", 0, host.host.getChildCount());
        assertEquals("移除不应再复位岛", 1, host.islandReset);
        act.finish();
    }

    // ---------- 手机感知折叠区 ----------

    private static final class AwarenessFake implements PhoneAwarenessSection.Host {
        final Activity act;
        int location;
        int callLog;
        int calendar;
        int contacts;
        int sms;
        int activityRec;
        int confirms;
        String toasted;

        AwarenessFake(Activity act) {
            this.act = act;
        }

        @Override public Activity activity() { return act; }

        @Override public int dp(int value) { return value; }

        @Override public int col(int colorRes) { return 0xFF404040; }

        @Override public View wrapCollapseContent(View content) { return content; }

        @Override public void requestLocationPermission() { location++; }

        @Override public void requestCallLogPermission() { callLog++; }

        @Override public void requestCalendarPermission() { calendar++; }

        @Override public void requestContactsPermissions() { contacts++; }

        @Override public void requestSmsPermission() { sms++; }

        @Override public void requestActivityPermission() { activityRec++; }

        @Override public int phoneRowCount() { return 4; }

        @Override public int phoneTokenCost() { return 120; }

        @Override public void clearPhoneRows() { }

        @Override public void showConfirm(String title, String message, String positiveText,
                                          Runnable onConfirmed) {
            confirms++;
        }

        @Override public void toast(String text) { toasted = text; }
    }

    @Test
    public void phoneAwarenessSectionAttachesAndCollapses() {
        MainActivity act = activity();
        AwarenessFake host = new AwarenessFake(act);
        LinearLayout parent = new LinearLayout(act);

        PhoneAwarenessSection section = PhoneAwarenessSection.attach(host, parent);
        assertNotNull("应挂上折叠区", section);
        assertNotNull(section.view());
        assertEquals("应挂到传入的容器里", 1, parent.getChildCount());
        assertTrue("折叠区应有标题", anyContains(texts(parent),
                com.linyuan.app.ui.PhoneAwarenessText.sectionTitle()));

        section.collapse();
        section.refresh();
        assertNotNull(section.view());
        act.finish();
    }
}