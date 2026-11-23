package com.linyuan.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;

/** 系统提示词的整屏编辑弹窗：进来带当前文本，保存时回调新文本。 */
public final class SystemPromptEditorDialog {

    public interface Host {
        Activity activity();

        int dp(int value);

        int col(int colorRes);
    }

    public interface OnSave {
        void onSaved(String text);
    }

    private SystemPromptEditorDialog() {
    }

    public static void show(Host host, String current, OnSave onSave) {
        final String cur = current == null ? "" : current;
        final Activity act = host.activity();

        LinearLayout root = buildRoot(host, act);
        final TextView counter = addHeader(root, host, act, cur);
        addHint(root, host, act);
        final EditText input = addInput(root, host, act, cur, counter);
        LinearLayout btnRow = buildFooterRow(host, act);
        Button cancelBtn = addCancelButton(btnRow, host, act);
        Button saveBtn = addSaveButton(btnRow, host, act);
        root.addView(btnRow);

        final Dialog dialog = new Dialog(act, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.setContentView(root);
        applyFullscreen(dialog);
        cancelBtn.setOnClickListener(v -> dialog.dismiss());
        saveBtn.setOnClickListener(v -> {
            dialog.dismiss();
            if (onSave != null) onSave.onSaved(input.getText().toString());
        });
        dialog.show();
    }

    private static LinearLayout buildRoot(Host host, Activity act) {
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(host.col(R.color.bg));
        root.setPadding(host.dp(16), host.dp(16), host.dp(16), host.dp(16));
        return root;
    }

    private static TextView addHeader(LinearLayout root, Host host, Activity act, String cur) {
        LinearLayout head = new LinearLayout(act);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView title = new TextView(act);
        title.setText(SystemPromptEditorText.title());
        title.setTextColor(host.col(R.color.text));
        title.setTextSize(17);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final TextView counter = new TextView(act);
        counter.setTextColor(host.col(R.color.muted));
        counter.setTextSize(12);
        counter.setText(SystemPromptEditorText.counter(cur.length()));
        head.addView(counter);
        root.addView(head);
        return counter;
    }

    private static void addHint(LinearLayout root, Host host, Activity act) {
        TextView hint = new TextView(act);
        hint.setText(SystemPromptEditorText.hint());
        hint.setTextColor(host.col(R.color.muted));
        hint.setTextSize(12);
        hint.setPadding(0, host.dp(4), 0, host.dp(10));
        root.addView(hint);
    }

    private static EditText addInput(LinearLayout root, Host host, Activity act, String cur,
                                     final TextView counter) {
        final EditText input = new EditText(act);
        input.setText(cur);
        input.setSelection(cur.length());
        input.setHint(SystemPromptEditorText.placeholder());
        input.setBackgroundResource(R.drawable.bg_edit);
        input.setPadding(host.dp(12), host.dp(12), host.dp(12), host.dp(12));
        input.setTextColor(host.col(R.color.text));
        input.setHintTextColor(host.col(R.color.muted));
        input.setTextSize(14);
        input.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setVerticalScrollBarEnabled(true);
        input.setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
        input.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        LinearLayout.LayoutParams inLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        inLp.setMargins(0, 0, 0, host.dp(12));
        root.addView(input, inLp);
        input.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable s) { counter.setText(SystemPromptEditorText.counter(s.length())); }
        });
        return input;
    }

    private static LinearLayout buildFooterRow(Host host, Activity act) {
        LinearLayout btnRow = new LinearLayout(act);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(android.view.Gravity.END);
        return btnRow;
    }

    private static Button addCancelButton(LinearLayout btnRow, Host host, Activity act) {
        Button cancelBtn = new Button(act);
        cancelBtn.setText(CommonLabels.cancel());
        cancelBtn.setTextColor(host.col(R.color.muted));
        cancelBtn.setTextSize(14);
        cancelBtn.setAllCaps(false);
        cancelBtn.setBackgroundResource(R.drawable.btn_ghost);
        cancelBtn.setMinHeight(0);
        cancelBtn.setMinimumHeight(0);
        cancelBtn.setPadding(host.dp(22), host.dp(12), host.dp(22), host.dp(12));
        btnRow.addView(cancelBtn);
        return cancelBtn;
    }

    private static Button addSaveButton(LinearLayout btnRow, Host host, Activity act) {
        Button saveBtn = new Button(act);
        saveBtn.setText(CommonLabels.save());
        saveBtn.setTextColor(host.col(R.color.onAccent));
        saveBtn.setTextSize(14);
        saveBtn.setTypeface(null, android.graphics.Typeface.BOLD);
        saveBtn.setAllCaps(false);
        saveBtn.setBackgroundResource(R.drawable.btn_primary);
        saveBtn.setMinHeight(0);
        saveBtn.setMinimumHeight(0);
        saveBtn.setPadding(host.dp(26), host.dp(12), host.dp(26), host.dp(12));
        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        saveLp.setMarginStart(host.dp(10));
        btnRow.addView(saveBtn, saveLp);
        return saveBtn;
    }

    private static void applyFullscreen(Dialog dialog) {
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            dialog.getWindow().setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
    }
}
