package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import com.linyuan.app.ui.AsstDialogs;
import com.linyuan.app.ui.AsstDialogsText;
import com.linyuan.app.ui.TokenUsagePanel;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import java.util.ArrayList;
import java.util.List;

/**
 * V3-050：助手侧三个编辑弹窗与用量面板的构建分支。
 *
 * <p>弹窗断言「点了保存/重发，宿主收到什么」；用量面板断言「加载态不出现假 0」与
 * 「明细行按角色渲染出来」，这两条是面板注释里写明的既有约定。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class UiPanelsMiscRobolectricTest {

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

    private static Button buttonWith(View root, String label) {
        for (Button b : viewsOf(root, Button.class)) {
            if (b.getText() != null && b.getText().toString().contains(label)) return b;
        }
        return null;
    }

    private static boolean clickLabel(View root, String label) {
        TextView fallback = null;
        for (TextView t : viewsOf(root, TextView.class)) {
            if (t.getText() == null) continue;
            String s = t.getText().toString();
            if (s.equals(label)) {
                t.performClick();
                return true;
            }
            if (fallback == null && s.contains(label) && t.hasOnClickListeners()) fallback = t;
        }
        if (fallback != null) {
            fallback.performClick();
            return true;
        }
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

    private static final class AsstFake implements AsstDialogs.Ui {
        final Activity act;
        String toasted;

        AsstFake(Activity act) {
            this.act = act;
        }

        @Override public Activity activity() { return act; }

        @Override public int dp(int value) { return value; }

        @Override public int col(int colorRes) { return 0xFF505050; }

        @Override public int dialogWidthPx(float fraction) { return (int) (360 * fraction); }

        @Override public TextView mkSheetBtn(String text) {
            TextView t = new TextView(act);
            t.setText(text);
            return t;
        }

        @Override public void toast(String msg) { toasted = msg; }
    }

    @Test
    public void asstResendDialogSendsEditedTextUnlessBusy() {
        MainActivity act = activity();
        AsstFake ui = new AsstFake(act);
        final String[] sent = new String[1];

        AsstDialogs.showEditAndResend(ui, "旧提问", () -> false, text -> sent[0] = text);
        View root = latestRoot();
        assertEquals("应带原始提问", "旧提问", viewsOf(root, EditText.class).get(0).getText().toString());
        viewsOf(root, EditText.class).get(0).setText("新提问");
        assertTrue("应能点到重发", clickLabel(root, AsstDialogsText.resendButton()));
        assertEquals("新提问", sent[0]);

        AsstDialogs.showEditAndResend(ui, "忙时", () -> true, text -> sent[0] = text);
        View busyRoot = latestRoot();
        viewsOf(busyRoot, EditText.class).get(0).setText("不该发出去");
        assertTrue("应能点到重发", clickLabel(busyRoot, AsstDialogsText.resendButton()));
        assertEquals("忙时不应回调重发", "新提问", sent[0]);
        assertEquals("忙时应有提示", AsstDialogsText.busyThinking(), ui.toasted);
        act.finish();
    }

    @Test
    public void asstNoteDialogSavesThenRunsDone() {
        MainActivity act = activity();
        AsstFake ui = new AsstFake(act);
        final String[] saved = new String[1];
        final int[] done = new int[1];

        AsstDialogs.showEditNote(ui, "旧备注", text -> saved[0] = text, () -> done[0]++);
        View root = latestRoot();
        assertTrue("应显示备注标题", anyContains(texts(root), AsstDialogsText.editNoteTitle()));
        viewsOf(root, EditText.class).get(0).setText("新备注");
        assertTrue("应能点到保存", clickLabel(root, com.linyuan.app.core.CommonLabels.save()));

        assertEquals("新备注", saved[0]);
        assertEquals("保存后应回调 onDone", 1, done[0]);
        assertFalse("保存后应关闭", ShadowDialog.getLatestDialog().isShowing());
        act.finish();
    }

    @Test
    public void asstRolePromptSetsEmptyWhenEqualToDefault() {
        MainActivity act = activity();
        AsstFake ui = new AsstFake(act);
        final String[] saved = new String[1];

        AsstDialogs.showRolePrompt(ui, "研究员", "", "默认角色提示词", text -> saved[0] = text, null);
        View root = latestRoot();
        assertTrue("应带角色名标题", anyContains(texts(root), "研究员"));
        assertTrue("应能点到保存", clickLabel(root, com.linyuan.app.core.CommonLabels.save()));
        assertEquals("与默认值一致时应存空串（走默认）", "", saved[0]);

        AsstDialogs.showRolePrompt(ui, "研究员", "", "默认角色提示词", text -> saved[0] = text, null);
        View again = latestRoot();
        viewsOf(again, EditText.class).get(0).setText("自定义提示词");
        assertTrue("应能点到保存", clickLabel(again, com.linyuan.app.core.CommonLabels.save()));
        assertEquals("自定义提示词", saved[0]);
        act.finish();
    }

    // ---------- 用量面板 ----------

    private static TokenUsagePanel.Data usageData(boolean loading) {
        TokenUsagePanel.Data d = new TokenUsagePanel.Data();
        d.loading = loading;
        d.total = 12000;
        d.limit = 64000;
        d.remaining = 52000;
        d.reported = 11800;
        d.stack.add(new TokenUsagePanel.Item("用户消息", 5000, 0, false));
        d.stack.add(new TokenUsagePanel.Item("助手回复", 7000, 1, false));
        d.rows.add(new TokenUsagePanel.Item("历史消息", 9000, 0, false));
        d.rows.add(new TokenUsagePanel.Item("其中图片", 1500, 0, true));
        d.rows.add(new TokenUsagePanel.Item("说明：本次只做了关键词检索", 0, 2, false, true));
        return d;
    }

    @Test
    public void usagePanelRendersStackRowsAndNotes() {
        MainActivity act = activity();
        View panel = TokenUsagePanel.build(act, usageData(false), 1200, false);
        assertNotNull(panel);

        List<String> shown = texts(panel);
        assertTrue("应显示用户消息分段", anyContains(shown, "用户消息"));
        assertTrue("应显示助手回复分段", anyContains(shown, "助手回复"));
        assertTrue("应显示明细分项", anyContains(shown, "其中图片"));
        assertTrue("说明行应原样显示", anyContains(shown, "只做了关键词检索"));
        assertTrue("应显示总量数字", anyContains(shown, "12") || anyContains(shown, "12000"));

        View dark = TokenUsagePanel.build(act, usageData(false), 0, true);
        assertNotNull(dark);
        assertTrue(viewsOf(dark, TextView.class).size() > 3);
        act.finish();
    }

    @Test
    public void usagePanelLoadingHidesFakeZeros() {
        MainActivity act = activity();
        View panel = TokenUsagePanel.build(act, usageData(true), 1200, false);
        List<String> shown = texts(panel);
        assertFalse("加载态不应出现 0 tok 假数据", anyContains(shown, "0 tok"));
        assertFalse("加载态不应出现 0% 假占比", anyContains(shown, "0%"));
        act.finish();
    }
}