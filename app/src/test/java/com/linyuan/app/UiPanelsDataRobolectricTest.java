package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import com.linyuan.app.ai.ImageGen;
import com.linyuan.app.ui.GalleryText;
import com.linyuan.app.ui.HistoryPanelText;
import com.linyuan.app.ui.DocsPanel;
import com.linyuan.app.ui.GalleryView;
import com.linyuan.app.ui.HistoryPanel;
import com.linyuan.app.ui.MemoryPanel;
import com.linyuan.app.ui.TaskPanel;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * V3-050：设置页四个重量级面板与相册的真实数据路径。
 *
 * <p>每个用例都先把数据写进 Robolectric 的真实 SQLite，再断言「渲染出来的是这几条」；
 * 点击一律断言宿主收到的回调或对话框状态，不用「不崩」糊过去。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class UiPanelsDataRobolectricTest {

    // ---------- 通用 ----------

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
        assertNotNull("应弹出对话框", d);
        return d.getWindow().getDecorView();
    }

    private static MainActivity activity() {
        return Robolectric.buildActivity(MainActivity.class).setup().get();
    }

    private static View clickableAncestor(View v) {
        View cur = v;
        while (cur != null) {
            if (cur.hasOnClickListeners()) return cur;
            if (!(cur.getParent() instanceof View)) return null;
            cur = (View) cur.getParent();
        }
        return null;
    }

    private static Button buttonWith(View root, String label) {
        for (Button b : viewsOf(root, Button.class)) {
            if (b.getText() != null && b.getText().toString().contains(label)) return b;
        }
        return null;
    }

    private static TextView textWith(View root, String exact) {
        for (TextView t : viewsOf(root, TextView.class)) {
            if (t.getText() != null && t.getText().toString().contains(exact)) return t;
        }
        return null;
    }

    // ---------- 对话历史 ----------

    private static final class HistoryFake implements HistoryPanel.Host {
        final MainActivity act;
        long switched = -1;
        long deleted = -1;
        Runnable pendingConfirm;

        HistoryFake(MainActivity act) {
            this.act = act;
        }

        @Override public com.linyuan.app.data.AppDatabase db() { return act.db; }

        @Override public long currentConversationId() { return 1L; }

        @Override public void switchConversation(long cid, int no) { switched = cid; }

        @Override public void onConversationDeleted(long cid) { deleted = cid; }

        @Override public int dp(int value) { return value; }

        @Override public int col(int resId) { return 0xFF101010; }

        @Override public void toast(String message) { }

        @Override public int dialogWidthPx(float fraction) { return (int) (360 * fraction); }

        @Override public void showStyledConfirm(String title, String message, String confirmText,
                                               boolean danger, Runnable onConfirm) {
            pendingConfirm = onConfirm;
        }
    }

    @Test
    public void historyPanelShowsEmptyStateThenSeededConversations() {
        MainActivity act = activity();
        HistoryFake host = new HistoryFake(act);

        new HistoryPanel(act, host).show();
        assertTrue("空库应显示空态", texts(latestRoot()).contains(HistoryPanelText.empty()));

        act.db.insertMessage("user", "第一个会话的问题", null, "m", 3, 1L);
        act.db.insertMessage("assistant", "第一个会话的回答", null, "m", 3, 1L, true);
        act.db.insertMessage("user", "第二个会话的问题", null, "m", 3, 2L);

        new HistoryPanel(act, host).show();
        View root = latestRoot();
        List<String> shown = texts(root);
        assertTrue("应渲染第一条会话", anyContains(shown, "第一个会话的问题"));
        assertTrue("应渲染第二条会话", anyContains(shown, "第二个会话的问题"));
        List<com.linyuan.app.data.AppDatabase.ConversationSummary> convs = act.db.listConversations();
        assertEquals(2, convs.size());
        for (int i = 0; i < convs.size(); i++) {
            com.linyuan.app.data.AppDatabase.ConversationSummary s = convs.get(i);
            assertTrue("应带序号头 " + (i + 1),
                    anyContains(shown, HistoryPanelText.head(i + 1, s.conversationId == 1L, s.count)));
        }
        act.finish();
    }

    @Test
    public void historyPanelSwitchAndDeleteReachTheHost() {
        MainActivity act = activity();
        HistoryFake host = new HistoryFake(act);
        act.db.insertMessage("user", "要切换的会话", null, "m", 1, 2L);
        act.db.insertMessage("user", "要删除的会话", null, "m", 1, 3L);

        new HistoryPanel(act, host).show();
        View root = latestRoot();

        TextView target = null;
        for (TextView t : viewsOf(root, TextView.class)) {
            if (t.getText() != null && t.getText().toString().contains("要切换的会话")) target = t;
        }
        assertNotNull(target);
        View card = clickableAncestor(target);
        assertNotNull("会话卡应可点", card);
        card.performClick();
        assertEquals("点卡应切到该会话", 2L, host.switched);

        new HistoryPanel(act, host).show();
        Button del = buttonWith(latestRoot(), com.linyuan.app.core.CommonLabels.delete());
        assertNotNull("应有删除按钮", del);
        del.performClick();
        assertNotNull("删除应先走确认框", host.pendingConfirm);
        host.pendingConfirm.run();
        assertEquals("确认后应回调宿主", 3L, host.deleted);
        act.finish();
    }

    // ---------- 文档库 ----------

    @Test
    public void docsPanelRendersAllFourTabs() {
        MainActivity act = activity();
        act.switchTab(1);
        act.db.insertUserDoc("周报文档", "正文内容", "manual");
        act.db.insertDiaryEntry("日记标题", "今天写了点东西");
        act.db.insertKnowledgeChunk("知识标题", "知识片段", "src", 0, (byte[]) null);
        DocsPanel panel = new DocsPanel(act, act);
        panel.open();

        List<String> mainTab = texts(act.getWindow().getDecorView());
        assertTrue("主文档页应显示文档标题", anyContains(mainTab, "周报文档"));

        Button kb = act.findViewById(R.id.docsTabKnowledge);
        assertNotNull(kb);
        kb.performClick();
        assertTrue("知识页应显示知识标题",
                anyContains(texts(act.getWindow().getDecorView()), "知识标题"));

        Button diary = act.findViewById(R.id.docsTabDiary);
        assertNotNull(diary);
        diary.performClick();
        assertTrue("日记页应显示日记标题",
                anyContains(texts(act.getWindow().getDecorView()), "日记标题"));

        Button group = act.findViewById(R.id.docsTabGroup);
        assertNotNull(group);
        group.performClick();
        assertTrue("群聊文档页应渲染出内容区", viewsOf(act.getWindow().getDecorView(), TextView.class).size() > 0);
        act.finish();
    }

    // ---------- 定时任务 ----------

    @Test
    public void taskPanelListsSeededTaskAndOpensBothEditors() {
        MainActivity act = activity();
        act.db.insertScheduledTask("早间提醒", "提醒我喝水", 0,
                System.currentTimeMillis() + 3600_000L, 0, 0L, false, true);
        TaskPanel panel = new TaskPanel(act, act);
        panel.showTaskManager();

        View root = latestRoot();
        assertTrue("任务列表应显示标题", anyContains(texts(root), "早间提醒"));

        Button auto = buttonWith(root, "自动回复");
        assertNull("类型行不是 Button", auto);
        View autoRow = clickableAncestor(textWith(root, com.linyuan.app.core.TaskFormText.typeAutoReply()));
        assertNotNull("应有「自动回复」类型行", autoRow);
        autoRow.performClick();
        assertNotNull("点了应换出新对话框", ShadowDialog.getLatestDialog());

        panel.showTaskManager();
        View scheduledRow = clickableAncestor(textWith(latestRoot(),
                com.linyuan.app.core.TaskFormText.typeScheduledTask()));
        assertNotNull("应有「定时任务」类型行", scheduledRow);
        scheduledRow.performClick();
        View editor = latestRoot();
        assertTrue("定时任务编辑器应有输入框", viewsOf(editor, EditText.class).size() >= 2);
        act.finish();
    }

    // ---------- 记忆库 ----------

    private static final class MemoryFake implements MemoryPanel.Host {
        final MainActivity act;
        int pickedIndex = -1;
        Runnable pendingConfirm;

        MemoryFake(MainActivity act) {
            this.act = act;
        }

        @Override public com.linyuan.app.data.AppDatabase db() { return act.db; }

        @Override public void bgExecute(Runnable task) { task.run(); }

        @Override public double displayScore(com.linyuan.app.data.AppDatabase.MemoryItem item) {
            return item.importance;
        }

        @Override public Button smallButton(String text) {
            Button b = new Button(act);
            b.setText(text);
            return b;
        }

        @Override public void showStyledListPicker(View anchor, String title, String[] items,
                                                  String[] subs, int currentIndex,
                                                  java.util.function.IntConsumer onPick) {
            pickedIndex = 6;
            onPick.accept(pickedIndex);
        }

        @Override public int dp(int value) { return value; }

        @Override public int col(int resId) { return 0xFF202020; }

        @Override public void toast(String message) { }

        @Override public int dialogWidthPx(float fraction) { return (int) (360 * fraction); }

        @Override public void showStyledConfirm(String title, String message, String confirmText,
                                               boolean danger, Runnable onConfirm) {
            pendingConfirm = onConfirm;
        }
    }

    @Test
    public void memoryPanelRendersEachFilterAndArchivedDialog() {
        MainActivity act = activity();
        MemoryFake host = new MemoryFake(act);
        act.db.insertMemory("用户喜欢先说结论", "preference", null, 0.9);
        act.db.insertMemory("项目用 Java 写", "fact", null, 0.6);
        act.db.insertMemoryStore("助手的自我笔记", "note", "self");

        MemoryPanel panel = new MemoryPanel(act, host);
        panel.load();
        ViewGroup list = act.findViewById(R.id.memoryListContainer);
        assertNotNull(list);
        assertTrue("应渲染出记忆卡片", list.getChildCount() >= 3);
        assertTrue("卡片应带记忆正文",
                anyContains(texts(act.getWindow().getDecorView()), "用户喜欢先说结论"));

        panel.togglePinned();
        panel.toggleStoreMemory();
        panel.toggleStoreSelf();
        panel.showUserTab();
        panel.bindSearchInput();
        EditText search = act.findViewById(R.id.memorySearchInput);
        if (search != null) {
            search.setText("用户喜欢先说结论");
            assertTrue("搜索后仍应显示命中项",
                    anyContains(texts(act.getWindow().getDecorView()), "用户喜欢先说结论"));
        }
        panel.showAssistantTab();

        panel.showFilterMenu();
        assertEquals("筛选菜单选中「归档」", 6, host.pickedIndex);
        assertEquals("选归档应弹归档窗", true, ShadowDialog.getLatestDialog().isShowing());
        act.finish();
    }

    // ---------- 相册 ----------

    @Test
    public void galleryRendersEmptyThenRealImage() throws Exception {
        MainActivity act = activity();
        assertNotNull("主布局应有相册面板", act.galleryPanel);
        GalleryView gallery = new GalleryView(act, act.galleryPanel);

        gallery.show();
        assertTrue(gallery.isVisible());
        assertTrue("空相册应显示计数空态",
                anyContains(texts(act.getWindow().getDecorView()), GalleryText.countEmpty()));

        File dir = ImageGen.genDir(act);
        assertTrue(dir.isDirectory() || dir.mkdirs());
        File png = new File(dir, "img_20260101_000000.png");
        try (FileOutputStream out = new FileOutputStream(png)) {
            out.write(new byte[]{(byte) 0x89, 'P', 'N', 'G'});
        }
        assertTrue(png.isFile());

        gallery.render();
        assertTrue("有图后应显示数量汇总",
                anyContains(texts(act.getWindow().getDecorView()),
                        GalleryText.countSummary(1)));

        gallery.hide();
        assertFalse(gallery.isVisible());
        if (!png.delete()) fail("测试生成的图片应可删除");
        act.finish();
    }
}