package com.linyuan.app.groupchat;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Dialog;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowLooper;

import java.util.ArrayList;
import java.util.List;

/**
 * V3-051：群聊页面的第二批真实构建——服务商页/编辑器、批量面板、角色库、
 * 房间设置、提问草稿、房间列表。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GmPanelsExtraRobolectricTest {

    private static <T extends View> List<T> viewsOf(View root, Class<T> type) {
        List<T> out = new ArrayList<>();
        collect(root, type, out);
        return out;
    }

    private static <T extends View> void collect(View v, Class<T> type, List<T> out) {
        if (type.isInstance(v)) out.add(type.cast(v));
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), type, out);
        }
    }

    private static List<String> texts(View root) {
        List<String> out = new ArrayList<>();
        for (TextView t : viewsOf(root, TextView.class)) {
            if (t.getText() != null) out.add(t.getText().toString());
        }
        return out;
    }

    private static boolean anyContains(List<String> texts, String needle) {
        for (String t : texts) if (t.contains(needle)) return true;
        return false;
    }

    private static View latestRoot() {
        Dialog d = ShadowDialog.getLatestDialog();
        assertNotNull("应弹出面板对话框", d);
        return d.getWindow().getDecorView();
    }

    private static Activity activity() {
        return Robolectric.buildActivity(Activity.class).setup().get();
    }

    private static FrameLayout target(Activity act) {
        FrameLayout f = new FrameLayout(act);
        act.setContentView(f);
        return f;
    }

    private static class Base {
        final Activity act;
        final AppDatabase db;
        final FrameLayout target;
        final List<String> calls = new ArrayList<>();

        Base(Activity act, AppDatabase db, FrameLayout target) {
            this.act = act;
            this.db = db;
            this.target = target;
        }
    }

    // ---------- 服务商页 ----------

    private static final class ProviderHost extends Base implements GmProviderPanel.Host {
        ProviderHost(Activity act, AppDatabase db, FrameLayout t) { super(act, db, t); }

        @Override public void setCurrentPage(int page) { calls.add("page:" + page); }

        @Override public void setHeaderButtons(boolean show) { calls.add("header:" + show); }

        @Override public void showProviderManager() { calls.add("manager"); }

        @Override public void showProviderManagerDialog() { calls.add("dialog"); }
    }

    @Test
    public void providerPageListsProvidersAndOpensDialog() {
        Activity act = activity();
        AppDatabase db = new AppDatabase(act);
        db.insertGmProvider("主服务商", "https://api.example.com/v1", "sk-test", "m1,m2");

        ProviderHost host = new ProviderHost(act, db, target(act));
        Handler ui = new Handler(Looper.getMainLooper());
        GmProviderPanel panel = new GmProviderPanel(host, act, db, new GmUiKit(act), ui, host.target);

        panel.showProviderManager();
        ShadowLooper.idleMainLooper();
        List<String> page = texts(host.target);
        assertTrue("服务商页应显示名称", anyContains(page, "主服务商"));
        assertTrue("服务商页应显示地址", anyContains(page, "api.example.com"));

        panel.showProviderManagerDialog();
        ShadowLooper.idleMainLooper();
        assertNotNull(ShadowDialog.getLatestDialog());
        act.finish();
    }

    @Test
    public void providerEditorFromSettingsBuildsFields() {
        Activity act = activity();
        AppDatabase db = new AppDatabase(act);
        long id = db.insertGmProvider("待编辑", "https://a.example.com", "sk-a", "m1");
        AppDatabase.GmProvider p = null;
        for (AppDatabase.GmProvider row : db.listGmProviders()) {
            if (row.id == id) p = row;
        }
        assertNotNull(p);

        ProviderHost host = new ProviderHost(act, db, target(act));
        GmProviderPanel panel = new GmProviderPanel(host, act, db, new GmUiKit(act),
                new Handler(Looper.getMainLooper()), host.target);

        panel.showProviderEditorFromSettings(p, () -> host.calls.add("done"));
        ShadowLooper.idleMainLooper();
        View root = latestRoot();
        List<EditText> inputs = viewsOf(root, EditText.class);
        assertTrue("编辑器应有名称/地址/Key/模型等输入框", inputs.size() >= 3);
        assertTrue("编辑器应带现有名称", texts(root).toString().contains("待编辑")
                || inputs.toString().contains("待编辑"));
        act.finish();
    }

    // ---------- 批量面板 ----------

    private static final class BatchHost extends Base implements GmBatchPanel.Host {
        final List<AppDatabase.GmMember> members;

        BatchHost(Activity act, AppDatabase db, FrameLayout t, List<AppDatabase.GmMember> members) {
            super(act, db, t);
            this.members = members;
        }

        @Override public boolean inHub() { return false; }

        @Override public int page() { return 0; }

        @Override public long currentRoomId() { return 1L; }

        @Override public List<AppDatabase.GmMember> orderMembersForRound(List<AppDatabase.GmMember> m) {
            return m;
        }

        @Override public void showMemberManager() { calls.add("memberManager"); }
    }

    @Test
    public void batchPanelListsAllMembers() {
        Activity act = activity();
        AppDatabase db = new AppDatabase(act);
        long roomId = db.insertGmRoom("批量房间", 20000, 200, 30);
        db.insertGmMember(roomId, "批一", "🙂", "角色一", "提示词", "m1", "http://x", "k", false, 20);
        db.insertGmMember(roomId, "批二", "🐱", "角色二", "提示词", "m2", "http://x", "k", false, 20);
        List<AppDatabase.GmMember> members = db.listGmMembers(roomId);

        BatchHost host = new BatchHost(act, db, target(act), members);
        GmBatchPanel panel = new GmBatchPanel(host, act, db, new GmUiKit(act));
        panel.showBatchPanel();
        ShadowLooper.idleMainLooper();

        List<String> shown = texts(latestRoot());
        assertTrue("批量面板应列出批一", anyContains(shown, "批一"));
        assertTrue("批量面板应列出批二", anyContains(shown, "批二"));
        act.finish();
    }

    // ---------- 角色库 ----------

    private static final class RoleHost extends Base implements GmRolePickerPanel.Host {
        RoleHost(Activity act, AppDatabase db, FrameLayout t) { super(act, db, t); }

        @Override public long currentRoomId() { return 1L; }

        @Override public AppSettings settings() { return new AppSettings(); }

        @Override public String celebrityPrompt(String[] personaRow) { return "名人提示词"; }

        @Override public String assetPrompt(String fileName, String fallbackDesc) { return fallbackDesc; }

        @Override public void showMemberManager() { calls.add("memberManager"); }
    }

    @Test
    public void rolePickerOpensWithCandidates() {
        Activity act = activity();
        AppDatabase db = new AppDatabase(act);
        RoleHost host = new RoleHost(act, db, target(act));
        GmRolePickerPanel panel = new GmRolePickerPanel(host, act, db, new GmUiKit(act));

        panel.showRoleLibraryPicker();
        ShadowLooper.idleMainLooper();
        View root = latestRoot();
        List<String> shown = texts(root);
        assertTrue("角色库应有内容", shown.size() >= 3);
        assertTrue("应带搜索框", viewsOf(root, EditText.class).size() >= 1);
        act.finish();
    }

    // ---------- 房间设置 ----------

    private static final class RoomSettingsHost extends Base implements GmRoomSettingsPanel.Host {
        RoomSettingsHost(Activity act, AppDatabase db, FrameLayout t) { super(act, db, t); }

        @Override public boolean inHub() { return false; }

        @Override public void setPage(int page) { calls.add("page:" + page); }

        @Override public long currentRoomId() { return 1L; }

        @Override public FrameLayout renderTarget() { return target; }

        @Override public void setHeaderButtons(boolean show) { calls.add("header:" + show); }

        @Override public void stopUsageTicker() { calls.add("stopTicker"); }

        @Override public void openRoom(long roomId) { calls.add("room:" + roomId); }
    }

    @Test
    public void roomSettingsRendersCurrentValues() {
        Activity act = activity();
        AppDatabase db = new AppDatabase(act);
        long roomId = db.insertGmRoom("设置房间", 33000, 240, 45);

        RoomSettingsHost host = new RoomSettingsHost(act, db, target(act));
        GmRoomSettingsPanel panel = new GmRoomSettingsPanel(host, act, db, new GmUiKit(act));
        panel.showRoomSettings();
        ShadowLooper.idleMainLooper();

        assertTrue("应把表单挂到渲染目标", host.target.getChildCount() >= 1);
        assertTrue("表单应有多个输入框", viewsOf(host.target, EditText.class).size() >= 4);
        act.finish();
    }

    // ---------- 提问草稿 ----------

    private static final class InquiryHost extends Base implements GmInquiryPanel.Host {
        InquiryHost(Activity act, AppDatabase db, FrameLayout t) { super(act, db, t); }

        @Override public void runClarification(long roomId, String asker, String question, String priorLog,
                                               String ask, java.util.function.BiConsumer<String, String> onDone) {
            calls.add("clarify:" + question);
        }

        @Override public void resumeAfterInquiry(long roomId) { calls.add("resume"); }
    }

    @Test
    public void inquiryDraftShowsQuestionsAndOptions() {
        Activity act = activity();
        AppDatabase db = new AppDatabase(act);
        long roomId = db.insertGmRoom("提问房间", 20000, 200, 30);
        List<AppDatabase.GmInquiryItem> items = new ArrayList<>();
        items.add(new AppDatabase.GmInquiryItem("研究员", "选哪个方案",
                java.util.Arrays.asList("甲方案", "乙方案"), false));
        long id = db.insertGmInquiry(roomId, "方案确认", items);

        InquiryHost host = new InquiryHost(act, db, target(act));
        GmInquiryPanel panel = new GmInquiryPanel(host, act, db, new GmUiKit(act));
        panel.showInquiryDraft(id);

        List<String> shown = texts(latestRoot());
        assertTrue("草稿应显示提问", anyContains(shown, "选哪个方案"));
        assertTrue("草稿应显示选项", anyContains(shown, "甲方案"));
        assertTrue("草稿应显示回答框", viewsOf(latestRoot(), EditText.class).size() >= 1);
        act.finish();
    }

    // ---------- 房间列表 ----------

    private static final class RoomListHost extends Base implements GmRoomListPanel.Host {
        String title;
        long viewRoomId;

        RoomListHost(Activity act, AppDatabase db, FrameLayout t) { super(act, db, t); }

        @Override public void stopUsageTicker() { calls.add("stopTicker"); }

        @Override public void stopRoomTypeAnimations() { calls.add("stopAnim"); }

        @Override public FrameLayout content() { return target; }

        @Override public void setPage(int page) { calls.add("page:" + page); }

        @Override public void setInHub(boolean inHub) { calls.add("hub:" + inHub); }

        @Override public void setCurrentRoomId(long id) { calls.add("cur:" + id); }

        @Override public void setViewRoomId(long id) { viewRoomId = id; }

        @Override public void setTitleText(String text) { title = text; }

        @Override public void syncTopBarTitle(String text) { title = text; }

        @Override public void setHeaderButtons(boolean show) { calls.add("header:" + show); }

        @Override public void detachLiveMemberCard() { calls.add("detach"); }

        @Override public void backfillArchiveOnce() { calls.add("backfill"); }

        @Override public void promptNewRoom() { calls.add("newRoom"); }

        @Override public void showTemplatePicker() { calls.add("templates"); }

        @Override public void showBasicInfoManager() { calls.add("basicInfo"); }

        @Override public int roomStatusOf(long roomId) { return 0; }

        @Override public void startRoomTypewriter(TextView tv, String text) { if (tv != null) tv.setText(text); }

        @Override public void showCitationsDialog(long roomId) { calls.add("citations"); }

        @Override public void showFeedbackInbox(long roomId) { calls.add("feedback"); }

        @Override public void confirmDeleteRoom(AppDatabase.GmRoom room) { calls.add("delete:" + room.title); }

        @Override public void promptDuplicateRoom(AppDatabase.GmRoom room) { calls.add("dup:" + room.title); }

        @Override public void openRoom(long roomId) { calls.add("open:" + roomId); }

        @Override public java.util.Map<Long, View> cardAdminBadges() { return new java.util.HashMap<>(); }
    }

    @Test
    public void roomListShowsSeededRooms() {
        Activity act = activity();
        AppDatabase db = new AppDatabase(act);
        db.insertGmRoom("第一个房间", 20000, 200, 30);
        db.insertGmRoom("第二个房间", 30000, 300, 40);

        RoomListHost host = new RoomListHost(act, db, target(act));
        GmRoomListPanel panel = new GmRoomListPanel(host, act, db, new GmUiKit(act));
        panel.showRoomList();
        ShadowLooper.idleMainLooper();

        List<String> shown = texts(host.target);
        assertTrue("列表应显示第一个房间", anyContains(shown, "第一个房间"));
        assertTrue("列表应显示第二个房间", anyContains(shown, "第二个房间"));
        assertTrue("设置页时应通知宿主", !host.calls.isEmpty());
        act.finish();
    }
}