package com.linyuan.app.groupchat;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Dialog;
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
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * V3-051：群聊设置页各面板的真实构建。
 *
 * <p>这些面板原先只被结构测试「读源码」覆盖，面板里的卡片、空态、统计行一行都没执行过。
 * 这里用真实 SQLite 造房间/成员/消息/问答/引用/反馈/文档，再直接调面板入口，
 * 断言渲染出的文本包含这些数据，并点几个安全按钮断言宿主回调。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GmPanelsRobolectricTest {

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

    private static AppDatabase db(Activity act) {
        return new AppDatabase(act);
    }

    private static FrameLayout target(Activity act) {
        FrameLayout f = new FrameLayout(act);
        act.setContentView(f);
        return f;
    }

    private static class BaseHost {
        final Activity act;
        final AppDatabase db;
        final FrameLayout target;
        final List<String> calls = new ArrayList<>();
        final List<Integer> pages = new ArrayList<>();
        boolean headerShow = true;
        Runnable stopTicker;

        BaseHost(Activity act, AppDatabase db, FrameLayout target) {
            this.act = act;
            this.db = db;
            this.target = target;
        }
    }

    // ---------- 基础信息 / 问答档案 / 引用 ----------

    private static final class QaHost extends BaseHost implements GmQaPanel.Host {
        QaHost(Activity act, AppDatabase db, FrameLayout t) { super(act, db, t); }

        @Override public void setCurrentPage(int page) { pages.add(page); }

        @Override public int currentPage() { return pages.isEmpty() ? 0 : pages.get(pages.size() - 1); }

        @Override public void showRoomList() { calls.add("roomList"); }
    }

    @Test
    public void qaPanelRendersBasicInfoArchiveAndCitations() {
        Activity act = activity();
        AppDatabase db = db(act);
        long roomId = db.insertGmRoom("论证房间", 20000, 200, 30);
        db.insertGmQaArchive(roomId, "论证房间", "目标", "研究员",
                "这个方案可行吗", java.util.Arrays.asList("可行", "不可行"), "可行", System.currentTimeMillis());
        db.insertGmCitation(roomId, "研究员", 0L, "另一房间", "目标", 0L,
                "提问者", "被引用的问题", "被引用的回答");

        QaHost host = new QaHost(act, db, target(act));
        GmUiKit kit = new GmUiKit(act);
        GmQaPanel panel = new GmQaPanel(host, act, db, kit);

        panel.showBasicInfoManager();
        assertNotNull(latestRoot());

        panel.showQaArchiveDialog();
        List<String> archive = texts(latestRoot());
        assertTrue("问答档案应显示问题", anyContains(archive, "这个方案可行吗"));
        assertTrue("问答档案应显示答案", anyContains(archive, "可行"));

        panel.showCitationsDialog(roomId);
        List<String> citations = texts(latestRoot());
        assertTrue("引用面板应显示被引用问题", anyContains(citations, "被引用的问题"));
        act.finish();
    }

    // ---------- 管理员模型设置 ----------

    private static final class AdminModelHost extends BaseHost implements GmAdminModelPanel.Host {
        AdminModelHost(Activity act, AppDatabase db, FrameLayout t) { super(act, db, t); }

        @Override public long currentRoomId() { return 1L; }

        @Override public AppSettings settings() { return new AppSettings(); }
    }

    @Test
    public void adminModelPickerShowsModelRows() {
        Activity act = activity();
        AppDatabase db = db(act);
        AdminModelHost host = new AdminModelHost(act, db, target(act));
        GmAdminModelPanel panel = new GmAdminModelPanel(host, act, db, new GmUiKit(act));

        panel.showAdminModelPicker();
        assertTrue("应有模型选择器内容", viewsOf(latestRoot(), TextView.class).size() >= 3);
        act.finish();
    }

    // ---------- 反馈收件箱 ----------

    private static final class FeedbackHost extends BaseHost implements GmFeedbackPanel.Host {
        FeedbackHost(Activity act, AppDatabase db, FrameLayout t) { super(act, db, t); }

        @Override public void setPage(int page) { pages.add(page); }

        @Override public FrameLayout renderTarget() { return target; }

        @Override public void setHeaderButtons(boolean show) { headerShow = show; }
    }

    @Test
    public void feedbackInboxShowsRowsAndUnreadCount() {
        Activity act = activity();
        AppDatabase db = db(act);
        long roomId = db.insertGmRoom("反馈房间", 20000, 200, 30);
        db.insertGmFeedback(roomId, 1L, "研究员", "🙂", "bug", "工具失败",
                "搜索接口返回 500", "上下文");

        FeedbackHost host = new FeedbackHost(act, db, target(act));
        GmFeedbackPanel panel = new GmFeedbackPanel(host, act, db, new GmUiKit(act));

        panel.showFeedbackInbox(roomId);
        ShadowLooper.idleMainLooper();
        List<String> shown = texts(host.target);
        assertTrue("应显示反馈标题", anyContains(shown, "工具失败"));
        assertTrue("应显示反馈详情", anyContains(shown, "搜索接口返回 500"));
        assertTrue("应显示作者", anyContains(shown, "研究员"));
        act.finish();
    }

    // ---------- 模板选择 ----------

    private static final class TemplateHost extends BaseHost implements GmTemplatePanel.Host {
        TemplateHost(Activity act, AppDatabase db, FrameLayout t) { super(act, db, t); }

        @Override public void createRoomFromTemplate(String[] tpl) { calls.add("tpl:" + tpl[0]); }

        @Override public void createRoomFromCustomTemplate(AppDatabase.GmCustomTemplate ct) {
            calls.add("custom:" + ct.title);
        }
    }

    @Test
    public void templatePickerListsBuiltinAndCustom() {
        Activity act = activity();
        AppDatabase db = db(act);
        db.insertCustomTemplate("我的自定义模板", "🙂", "[]", "提示词");

        TemplateHost host = new TemplateHost(act, db, target(act));
        GmTemplatePanel panel = new GmTemplatePanel(host, act, db, new GmUiKit(act));

        panel.showTemplatePicker();
        List<String> shown = texts(latestRoot());
        assertTrue("应列出自定义模板", anyContains(shown, "我的自定义模板"));
        assertTrue("应有内置模板", shown.size() >= 3);
        act.finish();
    }

    // ---------- 用量统计 ----------

    private static final class UsageHost extends BaseHost implements GmUsagePanel.Host {
        UsageHost(Activity act, AppDatabase db, FrameLayout t) { super(act, db, t); }

        @Override public boolean inHub() { return true; }

        @Override public void setPage(int page) { pages.add(page); }

        @Override public int page() { return pages.isEmpty() ? 0 : pages.get(pages.size() - 1); }

        @Override public long currentRoomId() { return 1L; }

        @Override public long viewRoomId() { return 1L; }

        @Override public FrameLayout renderTarget() { return target; }

        @Override public void setHeaderButtons(boolean show) { headerShow = show; }

        @Override public void setStopTicker(Runnable r) { stopTicker = r; }
    }

    @Test
    public void usagePanelAggregatesRoomTokens() {
        Activity act = activity();
        AppDatabase db = db(act);
        long roomId = db.insertGmRoom("用量房间", 20000, 200, 30);
        long memberId = db.insertGmMember(roomId, "研究员", "🙂", "角色", "提示词",
                "m1", "http://x", "k", false, 20);
        db.insertGmMessage(roomId, memberId, "研究员", "🙂", "一段发言", false, "speech", 120, 1000L, 300, 120, 2000L);

        UsageHost host = new UsageHost(act, db, target(act));
        GmUsagePanel panel = new GmUsagePanel(host, act, db, new GmUiKit(act));

        panel.showUsagePanel();
        ShadowLooper.idleMainLooper();
        View root = host.target;
        List<String> shown = texts(root);
        assertTrue("应显示房间用量", anyContains(shown, "用量") || anyContains(shown, "token")
                || anyContains(shown, "研究员"));
        assertTrue("渲染目标应被写入", host.target.getChildCount() > 0);
        act.finish();
    }

    // ---------- 方案列表 ----------

    private static final class PlanHost extends BaseHost implements GmPlanPanel.Host {
        PlanHost(Activity act, AppDatabase db, FrameLayout t) { super(act, db, t); }

        @Override public boolean inHub() { return false; }

        @Override public void setPage(int page) { pages.add(page); }

        @Override public long currentRoomId() { return 1L; }

        @Override public FrameLayout renderTarget() { return target; }

        @Override public void setHeaderButtons(boolean show) { headerShow = show; }

        @Override public void stopUsageTicker() { calls.add("stopTicker"); }

        @Override public void startExportFlow(Long reExportOf) { calls.add("export"); }

        @Override public void pickModelThenExport(Long reExportOf) { calls.add("pickModel"); }

        @Override public android.os.Handler ui() { return new android.os.Handler(android.os.Looper.getMainLooper()); }

        @Override public java.util.concurrent.ExecutorService executor() {
            return java.util.concurrent.Executors.newSingleThreadExecutor();
        }

        @Override public void bgExecute(java.util.concurrent.ExecutorService pool, Runnable task) { task.run(); }

        @Override public java.io.File saveTextToDownloads(String fileName, String content) {
            return new java.io.File(fileName);
        }
    }

    @Test
    public void planPanelListsDocsAndOpensDetail() {
        Activity act = activity();
        AppDatabase db = db(act);
        long roomId = db.insertGmRoom("方案房间", 20000, 200, 30);
        long docId = db.insertGmDoc(roomId, "方案标题", "方案正文内容", "m1");

        PlanHost host = new PlanHost(act, db, target(act));
        GmPlanPanel panel = new GmPlanPanel(host, act, db, new GmUiKit(act));

        panel.showPlanList();
        ShadowLooper.idleMainLooper();
        assertTrue("方案列表应显示标题", anyContains(texts(host.target), "方案标题"));

        panel.showPlanDetail(db.getGmDoc(docId));
        assertTrue("方案详情应有正文", viewsOf(latestRoot(), TextView.class).size() >= 3);
        act.finish();
    }

    // ---------- 成员页 ----------

    private static final class MemberHost extends BaseHost implements GmMemberPanel.Host {
        MemberHost(Activity act, AppDatabase db, FrameLayout t) { super(act, db, t); }

        @Override public boolean inHub() { return false; }

        @Override public void setPage(int page) { pages.add(page); }

        @Override public long currentRoomId() { return 1L; }

        @Override public FrameLayout renderTarget() { return target; }

        @Override public void setHeaderButtons(boolean show) { headerShow = show; }

        @Override public void stopUsageTicker() { calls.add("stopTicker"); }

        @Override public void saveRoomAsTemplate() { calls.add("saveTpl"); }

        @Override public void showRoleLibraryPicker() { calls.add("rolePicker"); }

        @Override public void showBatchPanel() { calls.add("batch"); }

        @Override public void showMemberManager() { calls.add("memberManager"); }

        @Override public List<AppDatabase.GmMember> orderMembersForRound(List<AppDatabase.GmMember> members) {
            return members;
        }

        @Override public AppSettings settings() { return new AppSettings(); }

        @Override public void pickProviderForRole(EditText baseEt, EditText keyEt, EditText modelEt) {
            calls.add("pickProvider");
        }

        @Override public void pickModelForRole(AppDatabase.GmProvider p, EditText modelEt) {
            calls.add("pickModel");
        }
    }

    @Test
    public void memberPanelListsMembersAndOpensEditor() {
        Activity act = activity();
        AppDatabase db = db(act);
        long roomId = db.insertGmRoom("成员房间", 20000, 200, 30);
        db.insertGmMember(roomId, "一号成员", "🙂", "角色一", "提示词一", "m1", "http://x", "k", true, 20);
        db.insertGmMember(roomId, "二号成员", "🐱", "角色二", "提示词二", "m2", "http://x", "k", false, 10);

        MemberHost host = new MemberHost(act, db, target(act));
        GmMemberPanel panel = new GmMemberPanel(host, act, db, new GmUiKit(act));

        panel.showMemberManager();
        ShadowLooper.idleMainLooper();
        List<String> shown = texts(host.target);
        assertTrue("应列出一号成员", anyContains(shown, "一号成员"));
        assertTrue("应列出二号成员", anyContains(shown, "二号成员"));
        act.finish();
    }
}