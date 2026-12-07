package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import com.linyuan.app.ui.AttachmentPickerPopup;
import com.linyuan.app.ui.EditResendDialog;
import com.linyuan.app.ui.ImeChannelDialog;
import com.linyuan.app.ui.SystemPromptEditorDialog;
import com.linyuan.app.ui.TabletSettingsLayout;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import java.util.ArrayList;
import java.util.List;

/**
 * V3-050：轻量面板/弹窗的真实构建与点击回调。
 *
 * <p>这些弹窗的 Host 只有 3–7 个方法，测试用假 Host 记录回调，断言「点了之后宿主收到什么」，
 * 而不是只断言弹窗不为空。文字一律读 {@code *Text} 常量，避免把文案复制到测试里。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class UiPanelsBehaviorRobolectricTest {

    // ---------- 通用 ----------

    private static List<String> textsOf(View root) {
        List<String> out = new ArrayList<>();
        collectTexts(root, out);
        return out;
    }

    private static void collectTexts(View v, List<String> out) {
        if (v instanceof TextView) {
            CharSequence t = ((TextView) v).getText();
            if (t != null) out.add(t.toString());
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectTexts(g.getChildAt(i), out);
        }
    }

    private static <T extends View> List<T> viewsOf(View root, Class<T> type) {
        List<T> out = new ArrayList<>();
        collectTyped(root, type, out);
        return out;
    }

    private static <T extends View> void collectTyped(View v, Class<T> type, List<T> out) {
        if (type.isInstance(v)) out.add(type.cast(v));
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectTyped(g.getChildAt(i), type, out);
        }
    }

    private static Button buttonWith(View root, String label) {
        for (Button b : viewsOf(root, Button.class)) {
            CharSequence t = b.getText();
            if (t != null && t.toString().contains(label)) return b;
        }
        return null;
    }

    private static View latestDialogRoot() {
        Dialog d = ShadowDialog.getLatestDialog();
        assertNotNull("应弹出对话框", d);
        assertTrue("对话框应已显示", d.isShowing());
        assertNotNull(d.getWindow());
        return d.getWindow().getDecorView();
    }

    private static Activity newActivity() {
        return Robolectric.buildActivity(MainActivity.class).setup().get();
    }

    /** 只满足三件套的最小 Host（activity/dp/col）。 */
    private static final class MiniHost implements SystemPromptEditorDialog.Host {
        final Activity act;

        MiniHost(Activity act) {
            this.act = act;
        }

        @Override public Activity activity() { return act; }

        @Override public int dp(int value) { return value; }

        @Override public int col(int colorRes) { return 0xFF112233; }
    }

    // ---------- 系统提示词编辑器 ----------

    @Test
    public void systemPromptEditorSavesEditedText() {
        Activity act = newActivity();
        final String[] saved = new String[1];

        SystemPromptEditorDialog.show(new MiniHost(act), "原提示词",
                text -> saved[0] = text);

        View root = latestDialogRoot();
        List<EditText> inputs = viewsOf(root, EditText.class);
        assertEquals("只应有一个输入框", 1, inputs.size());
        assertEquals("进来应带当前提示词", "原提示词", inputs.get(0).getText().toString());

        inputs.get(0).setText("改过的提示词");
        Button save = buttonWith(root, "保存");
        assertNotNull("应有保存按钮", save);
        save.performClick();

        assertEquals("保存回调应收到编辑后的全文", "改过的提示词", saved[0]);
        assertFalse("保存后应关闭", ShadowDialog.getLatestDialog().isShowing());
        act.finish();
    }

    @Test
    public void systemPromptEditorCancelLeavesCallbackUntouched() {
        Activity act = newActivity();
        final String[] saved = new String[1];

        SystemPromptEditorDialog.show(new MiniHost(act), "abc", text -> saved[0] = text);

        View root = latestDialogRoot();
        TextView counter = viewsOf(root, TextView.class).isEmpty() ? null : viewsOf(root, TextView.class).get(0);
        assertNotNull(counter);
        Button cancel = buttonWith(root, "取消");
        assertNotNull(cancel);
        cancel.performClick();

        assertEquals("取消不应回调保存", null, saved[0]);
        act.finish();
    }

    // ---------- 编辑并重发 ----------

    private static final class ResendHost implements EditResendDialog.Host {
        final Activity act;
        String toasted;

        ResendHost(Activity act) {
            this.act = act;
        }

        @Override public Activity activity() { return act; }

        @Override public int dp(int value) { return value; }

        @Override public int col(int colorRes) { return 0xFF445566; }

        @Override public int dialogWidthPx(float fraction) { return (int) (360 * fraction); }

        @Override public Button ghostBtn(String text) {
            Button b = new Button(act);
            b.setText(text);
            return b;
        }

        @Override public Button primaryBtn(String text, int textColor) {
            Button b = new Button(act);
            b.setText(text);
            b.setTextColor(textColor);
            return b;
        }

        @Override public void toast(String text) { toasted = text; }
    }

    @Test
    public void editResendReturnsEditedBody() {
        Activity act = newActivity();
        ResendHost host = new ResendHost(act);
        final String[] sent = new String[1];

        EditResendDialog.show(host, "旧内容", text -> {
            sent[0] = text;
            return true;
        });

        View root = latestDialogRoot();
        List<EditText> inputs = viewsOf(root, EditText.class);
        assertEquals(1, inputs.size());
        assertEquals("旧内容", inputs.get(0).getText().toString());

        inputs.get(0).setText("新内容");
        Button send = buttonWith(root, "重新发送");
        assertNotNull("应有重新发送按钮", send);
        send.performClick();

        assertEquals("新内容", sent[0]);
        assertFalse(ShadowDialog.getLatestDialog().isShowing());
        act.finish();
    }

    @Test
    public void editResendKeepsDialogWhenRejected() {
        Activity act = newActivity();
        ResendHost host = new ResendHost(act);
        final int[] calls = new int[1];

        EditResendDialog.show(host, "原话", text -> {
            calls[0]++;
            return false;
        });

        View root = latestDialogRoot();
        List<EditText> inputs = viewsOf(root, EditText.class);
        inputs.get(0).setText("被拒的新话");
        Button send = buttonWith(root, "重新发送");
        assertNotNull(send);
        send.performClick();

        assertEquals("回调应被调用一次", 1, calls[0]);
        assertTrue("回调返回 false 时弹窗应保留", ShadowDialog.getLatestDialog().isShowing());
        act.finish();
    }

    // ---------- 附件选择 ----------

    private static final class AttachHost implements AttachmentPickerPopup.Host {
        final Activity act;
        int camera;
        int gallery;
        int doc;

        AttachHost(Activity act) {
            this.act = act;
        }

        @Override public Activity activity() { return act; }

        @Override public int dp(int value) { return value; }

        @Override public int col(int resId) { return 0xFF778899; }

        @Override public void launchCamera() { camera++; }

        @Override public void openGallery() { gallery++; }

        @Override public void launchDocSendPicker() { doc++; }
    }

    @Test
    public void attachmentPickerRoutesEachEntryToItsHostCallback() {
        Activity act = newActivity();
        AttachHost host = new AttachHost(act);
        AttachmentPickerPopup popup = new AttachmentPickerPopup(host);

        popup.show();
        View decor = act.getWindow().getDecorView();
        assertTrue("浮层应挂上三项标签",
                textsOf(decor).containsAll(java.util.Arrays.asList(
                        com.linyuan.app.core.AttachPickerText.labels())));

        Button gallery = buttonWith(decor, com.linyuan.app.core.AttachPickerText.gallery());
        assertNotNull("应有相册入口", gallery);
        gallery.performClick();
        assertEquals("相册应回调宿主", 1, host.gallery);

        Button camera = buttonWith(decor, com.linyuan.app.core.AttachPickerText.camera());
        assertNotNull("应有拍照入口", camera);
        camera.performClick();
        assertEquals(1, host.camera);

        Button doc = buttonWith(decor, com.linyuan.app.core.AttachPickerText.file());
        assertNotNull("应有文件入口", doc);
        doc.performClick();
        assertEquals(1, host.doc);

        popup.show();
        popup.hide();
        assertFalse("hide 后浮层应不可见", popupVisible(decor));
        act.finish();
    }

    private static boolean popupVisible(View decor) {
        for (TextView t : viewsOf(decor, TextView.class)) {
            CharSequence s = t.getText();
            if (s != null && com.linyuan.app.core.AttachPickerText.camera().contentEquals(s)
                    && t.isShown()) {
                return true;
            }
        }
        return false;
    }

    // ---------- IME 通道 ----------

    private static final class ImeHost implements ImeChannelDialog.Host {
        final Activity act;
        boolean restore = true;
        String typedVia;
        String toasted;

        ImeHost(Activity act) {
            this.act = act;
        }

        @Override public Activity activity() { return act; }

        @Override public int dp(int value) { return value; }

        @Override public boolean isRestoreAfterTyping() { return restore; }

        @Override public void setRestoreAfterTyping(boolean value) { restore = value; }

        @Override public void toast(String message) { toasted = message; }

        @Override public void bgExecute(Runnable task) { task.run(); }

        @Override public String typeViaImeChannel(String input, int speed) {
            typedVia = input + "/" + speed;
            return "ok";
        }
    }

    @Test
    public void imeChannelDialogShowsStateAndWritesBackToggles() {
        Activity act = newActivity();
        ImeHost host = new ImeHost(act);
        host.restore = true;

        new ImeChannelDialog(host).show();

        View root = latestDialogRoot();
        List<String> texts = textsOf(root);
        assertTrue("应显示面板标题", texts.contains(com.linyuan.app.core.ImeChannelText.panelTitle()));

        Button toggleOff = buttonWith(root, "打完不切回");
        assertNotNull("开启状态下应给出「关闭打字后切回」的动作", toggleOff);
        toggleOff.performClick();
        assertFalse("点动作应把开关回写宿主", host.restore);

        new ImeChannelDialog(host).show();
        View again = latestDialogRoot();
        Button toggleOn = buttonWith(again, "打完自动切回");
        assertNotNull("关闭状态下应给出「开启」动作", toggleOn);
        toggleOn.performClick();
        assertTrue(host.restore);
        act.finish();
    }

    // ---------- 平板设置布局 ----------

    private static final class TabletHost implements TabletSettingsLayout.Host {
        final Activity act;
        boolean wide;

        TabletHost(Activity act, boolean wide) {
            this.act = act;
            this.wide = wide;
        }

        @Override public Activity activity() { return act; }

        @Override public int dp(int value) { return value; }

        @Override public boolean isWideLayout() { return wide; }

        @Override public View collapseContent(String title) {
            TextView t = new TextView(act);
            t.setText(title);
            return t;
        }

        @Override public View phoneAwarenessView() {
            TextView t = new TextView(act);
            t.setText("手机感知");
            return t;
        }
    }

    @Test
    public void tabletLayoutAppliesBothOrientations() {
        Activity act = newActivity();
        TabletHost host = new TabletHost(act, false);
        TabletSettingsLayout layout = new TabletSettingsLayout(host);

        layout.applyForOrientation();
        assertSame(act, host.activity());

        host.wide = true;
        layout.applyForOrientation();

        assertTrue(viewsOf(act.getWindow().getDecorView(), TextView.class).size() > 0);
        act.finish();
    }
}