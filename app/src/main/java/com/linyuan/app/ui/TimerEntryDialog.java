package com.linyuan.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.data.AssistTimerStore;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * 「添加 / 编辑时间点」弹窗：选时间 + 写「到点让助手干什么」（L-010 从 TimerSheet 外提）。
 *
 * <p>isNew 时 initTime 传空串；确定前必须选时间，否则只提示不关窗。
 */
final class TimerEntryDialog {

    interface Buttons {
        TextView sheet(String text);

        void pickTime(Consumer<String> onPicked);
    }

    private final Activity act;
    private final UiHost ui;
    private final Buttons buttons;

    private TimerEntryDialog(Activity act, UiHost ui, Buttons buttons) {
        this.act = act;
        this.ui = ui;
        this.buttons = buttons;
    }

    static void show(Activity act, UiHost ui, Buttons buttons, String initTime, String initNote,
                     BiConsumer<String, String> onDone) {
        new TimerEntryDialog(act, ui, buttons).open(initTime, initNote, onDone);
    }

    private void open(String initTime, String initNote, final BiConsumer<String, String> onDone) {
        final Dialog d = new Dialog(act);
        LinearLayout root = buildShell();
        addTitle(root, initTime);

        final String[] cur = {initTime == null ? "" : initTime};
        addTimeButton(root, cur);
        addNoteLabel(root);
        final EditText contentEt = addNoteField(root, initNote);

        addButtons(root, d, cur, contentEt, onDone);

        d.setContentView(root);
        applyWindow(d);
        d.show();
    }

    private LinearLayout buildShell() {
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ui.col(R.color.surface));
        bg.setCornerRadius(ui.dp(18));
        bg.setStroke(ui.dp(1), ui.col(R.color.border));
        root.setBackground(bg);
        root.setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(12));
        return root;
    }

    private void addTitle(LinearLayout root, String initTime) {
        TextView title = new TextView(act);
        title.setText(initTime == null || initTime.isEmpty() ? TimerText.timeEntryAdd() : TimerText.timeEntryEdit());
        title.setTextColor(ui.col(R.color.text));
        title.setTextSize(15);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);
    }

    private void addTimeButton(LinearLayout root, final String[] cur) {
        final TextView timeBtn = new TextView(act);
        final Runnable refreshTime = () -> timeBtn.setText(TimerText.pickTimeButton(cur[0]));
        refreshTime.run();
        timeBtn.setTextColor(ui.col(R.color.text));
        timeBtn.setTextSize(13);
        timeBtn.setBackgroundResource(R.drawable.bg_edit);
        timeBtn.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.setMargins(0, ui.dp(12), 0, 0);
        timeBtn.setLayoutParams(tlp);
        timeBtn.setOnClickListener(v -> buttons.pickTime(t -> {
            cur[0] = AssistTimerStore.norm(t);
            refreshTime.run();
        }));
        root.addView(timeBtn);
    }

    private void addNoteLabel(LinearLayout root) {
        TextView contentLabel = new TextView(act);
        contentLabel.setText(TimerText.contentLabel());
        contentLabel.setTextColor(ui.col(R.color.muted));
        contentLabel.setTextSize(11);
        LinearLayout.LayoutParams cllp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cllp.setMargins(0, ui.dp(10), 0, ui.dp(2));
        contentLabel.setLayoutParams(cllp);
        root.addView(contentLabel);
    }

    private EditText addNoteField(LinearLayout root, String initNote) {
        EditText contentEt = new EditText(act);
        contentEt.setText(initNote == null ? "" : initNote);
        contentEt.setHint(TimerText.contentHint());
        contentEt.setHintTextColor(ui.col(R.color.faint));
        contentEt.setTextColor(ui.col(R.color.text));
        contentEt.setBackgroundResource(R.drawable.bg_edit);
        contentEt.setMinLines(2);
        contentEt.setGravity(Gravity.TOP);
        contentEt.setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8));
        root.addView(contentEt, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return contentEt;
    }

    private void addButtons(LinearLayout root, final Dialog d, final String[] cur,
                            final EditText contentEt,
                            final BiConsumer<String, String> onDone) {
        LinearLayout btnRow = new LinearLayout(act);
        btnRow.setGravity(Gravity.END);
        LinearLayout.LayoutParams brlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brlp.setMargins(0, ui.dp(12), 0, 0);
        btnRow.setLayoutParams(brlp);

        TextView cancel = buttons.sheet(CommonLabels.cancel());
        cancel.setTextColor(ui.col(R.color.muted));
        cancel.setBackgroundResource(R.drawable.btn_ghost);
        cancel.setOnClickListener(v -> d.dismiss());

        TextView ok = buttons.sheet(CommonLabels.confirm());
        ok.setTextColor(ui.col(R.color.onAccent));
        ok.setTypeface(null, Typeface.BOLD);
        ok.setBackgroundResource(R.drawable.btn_primary);
        LinearLayout.LayoutParams oklp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        oklp.setMarginStart(ui.dp(8));
        ok.setLayoutParams(oklp);
        ok.setOnClickListener(v -> {
            String tm = cur[0];
            if (tm.isEmpty()) { ui.toast(TimerText.needTime()); return; }
            String note = contentEt.getText().toString().trim();
            d.dismiss();
            onDone.accept(tm, note);
        });
        btnRow.addView(cancel);
        btnRow.addView(ok);
        root.addView(btnRow);
    }

    private void applyWindow(final Dialog d) {
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            WindowManager.LayoutParams lp = d.getWindow().getAttributes();
            lp.width = ui.dialogWidthPx(0.86F);
            d.getWindow().setAttributes(lp);
        }
    }
}