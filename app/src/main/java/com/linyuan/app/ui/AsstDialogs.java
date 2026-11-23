package com.linyuan.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;

import com.linyuan.app.core.CommonLabels;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** 助手面板里的两个编辑弹窗：编辑并重发、编辑对话备注。 */
public final class AsstDialogs {

    public interface Ui {
        Activity activity();

        int dp(int value);

        int col(int colorRes);

        int dialogWidthPx(float fraction);

        TextView mkSheetBtn(String text);

        void toast(String msg);
    }

    private AsstDialogs() { }

    public static void showEditAndResend(final Ui ui, String initialText,
                                         final BooleanSupplier busy,
                                         final Consumer<String> onResend) {
        final Activity act = ui.activity();
        LinearLayout root = buildResendRoot(ui, act);
        addResendTitle(ui, act, root);
        addResendWarning(ui, act, root);
        final EditText editor = addResendEditor(ui, act, root, initialText);
        LinearLayout row = buildResendRow(ui, act);
        final Dialog d = new Dialog(act);
        addResendCancel(ui, row, d);
        TextView resend = addResendSend(ui, row);
        root.addView(row);

        d.setContentView(root);
        applyResendWindow(ui, d);
        wireResend(ui, editor, resend, busy, d, onResend);
        d.show();
    }

    private static LinearLayout buildResendRoot(Ui ui, Activity act) {
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ui.col(R.color.surface));
        bg.setCornerRadius(ui.dp(20));
        bg.setStroke(ui.dp(1), ui.col(R.color.border));
        root.setBackground(bg);
        root.setPadding(ui.dp(18), ui.dp(18), ui.dp(18), ui.dp(14));
        return root;
    }

    private static void addResendTitle(Ui ui, Activity act, LinearLayout root) {
        TextView title = new TextView(act);
        title.setText(AsstDialogsText.editResendTitle());
        title.setTextColor(ui.col(R.color.text));
        title.setTextSize(16);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);
    }

    private static void addResendWarning(Ui ui, Activity act, LinearLayout root) {
        TextView warn = new TextView(act);
        warn.setText(AsstDialogsText.resendWarning());
        warn.setTextColor(ui.col(R.color.muted));
        warn.setTextSize(12);
        warn.setLineSpacing(ui.dp(3), 1f);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.topMargin = ui.dp(8);
        root.addView(warn, wlp);
    }

    private static EditText addResendEditor(Ui ui, Activity act, LinearLayout root,
                                            String initialText) {
        final EditText editor = new EditText(act);
        editor.setText(initialText == null ? "" : initialText);
        editor.setSelection(editor.getText().length());
        editor.setTextColor(ui.col(R.color.text));
        editor.setTextSize(14);
        editor.setBackgroundResource(R.drawable.bg_edit);
        editor.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10));
        editor.setMinLines(3);
        editor.setGravity(Gravity.TOP | Gravity.START);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.topMargin = ui.dp(12);
        root.addView(editor, elp);
        return editor;
    }

    private static LinearLayout buildResendRow(Ui ui, Activity act) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = ui.dp(14);
        row.setLayoutParams(rlp);
        return row;
    }

    private static void addResendCancel(Ui ui, LinearLayout row, final Dialog d) {
        TextView cancel = ui.mkSheetBtn(CommonLabels.cancel());
        cancel.setTextColor(ui.col(R.color.muted));
        cancel.setBackgroundResource(R.drawable.btn_ghost);
        cancel.setOnClickListener(v -> d.dismiss());
        row.addView(cancel);
    }

    private static TextView addResendSend(Ui ui, LinearLayout row) {
        TextView resend = ui.mkSheetBtn(AsstDialogsText.resendButton());
        resend.setTextColor(ui.col(R.color.onAccent));
        resend.setBackgroundResource(R.drawable.btn_primary);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMarginStart(ui.dp(8));
        row.addView(resend, slp);
        return resend;
    }

    private static void applyResendWindow(Ui ui, Dialog d) {
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = d.getWindow().getAttributes();
            lp.width = ui.dialogWidthPx(0.9F);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            d.getWindow().setAttributes(lp);
            d.getWindow().setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
    }

    private static void wireResend(Ui ui, final EditText editor, TextView resend,
                                   final BooleanSupplier busy, final Dialog d,
                                   final Consumer<String> onResend) {
        resend.setOnClickListener(v -> {
            String newText = editor.getText().toString().trim();
            if (newText.isEmpty()) { ui.toast(AsstDialogsText.emptyContent()); return; }
            if (busy.getAsBoolean()) { ui.toast(AsstDialogsText.busyThinking()); return; }
            d.dismiss();
            onResend.accept(newText);
        });
    }

    public static void showEditNote(final Ui ui, String initialNote,
                                    final Consumer<String> onSave, final Runnable onDone) {
        final Activity act = ui.activity();
        LinearLayout root = buildNoteRoot(ui, act);
        addNoteTitle(ui, act, root);
        final EditText editor = addNoteEditor(ui, act, root, initialNote);
        LinearLayout row = buildNoteRow(ui, act);
        final Dialog d = new Dialog(act);
        addNoteCancel(ui, row, d);
        TextView save = addNoteSave(ui, row);
        root.addView(row);

        d.setContentView(root);
        applyNoteWindow(ui, d);
        wireNoteSave(ui, editor, save, onSave, d, onDone);
        d.show();
    }

    private static LinearLayout buildNoteRoot(Ui ui, Activity act) {
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ui.col(R.color.surface));
        bg.setCornerRadius(ui.dp(20));
        bg.setStroke(ui.dp(1), ui.col(R.color.border));
        root.setBackground(bg);
        root.setPadding(ui.dp(18), ui.dp(18), ui.dp(18), ui.dp(14));
        return root;
    }

    private static void addNoteTitle(Ui ui, Activity act, LinearLayout root) {
        TextView title = new TextView(act);
        title.setText(AsstDialogsText.editNoteTitle());
        title.setTextColor(ui.col(R.color.text));
        title.setTextSize(16);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);
    }

    private static EditText addNoteEditor(Ui ui, Activity act, LinearLayout root,
                                          String initialNote) {
        String init = initialNote == null ? "" : initialNote;
        if (init.trim().isEmpty()) init = "";

        final EditText editor = new EditText(act);
        editor.setText(init);
        editor.setSelection(editor.getText().length());
        editor.setTextColor(ui.col(R.color.text));
        editor.setTextSize(14);
        editor.setHint(AsstDialogsText.noteHint());
        editor.setHintTextColor(ui.col(R.color.muted));
        editor.setBackgroundResource(R.drawable.bg_edit);
        editor.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10));
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.topMargin = ui.dp(12);
        root.addView(editor, elp);
        return editor;
    }

    private static LinearLayout buildNoteRow(Ui ui, Activity act) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = ui.dp(14);
        row.setLayoutParams(rlp);
        return row;
    }

    private static void addNoteCancel(Ui ui, LinearLayout row, final Dialog d) {
        TextView cancel = ui.mkSheetBtn(CommonLabels.cancel());
        cancel.setTextColor(ui.col(R.color.muted));
        cancel.setBackgroundResource(R.drawable.btn_ghost);
        cancel.setOnClickListener(v -> d.dismiss());
        row.addView(cancel);
    }

    private static TextView addNoteSave(Ui ui, LinearLayout row) {
        TextView save = ui.mkSheetBtn(CommonLabels.save());
        save.setTextColor(ui.col(R.color.onAccent));
        save.setBackgroundResource(R.drawable.btn_primary);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMarginStart(ui.dp(8));
        row.addView(save, slp);
        return save;
    }

    private static void applyNoteWindow(Ui ui, Dialog d) {
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = d.getWindow().getAttributes();
            lp.width = ui.dialogWidthPx(0.9F);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            d.getWindow().setAttributes(lp);
        }
    }

    private static void wireNoteSave(Ui ui, final EditText editor, TextView save,
                                     final Consumer<String> onSave, final Dialog d,
                                     final Runnable onDone) {
        save.setOnClickListener(v -> {
            String note = editor.getText().toString().trim();
            onSave.accept(note);
            d.dismiss();
            if (onDone != null) onDone.run();
        });
    }

    public static void showRolePrompt(final Ui ui, final String agentName,
                                      String initialPrompt, final String defaultPrompt,
                                      final Consumer<String> onSave, final Runnable onDone) {
        final Activity act = ui.activity();
        final Dialog d = new Dialog(act);
        LinearLayout root = buildRolePromptRoot(ui, act);
        addRolePromptHeader(ui, act, root, agentName);
        final EditText editor = addRolePromptEditor(ui, act, root, initialPrompt, defaultPrompt);
        TextView save = addRolePromptButtons(ui, act, root, editor, defaultPrompt);

        d.setContentView(root);
        applyRolePromptWindow(ui, d);
        save.setOnClickListener(v -> {
            String t = editor.getText() == null ? "" : editor.getText().toString().trim();
            String def = defaultPrompt == null ? "" : defaultPrompt.trim();
            boolean sameAsDefault = t.equals(def);
            onSave.accept(sameAsDefault ? "" : t);
            d.dismiss();
            if (onDone != null) onDone.run();
        });
        d.show();
    }

    private static LinearLayout buildRolePromptRoot(Ui ui, Activity act) {
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ui.col(R.color.surface));
        bg.setCornerRadius(ui.dp(20));
        bg.setStroke(ui.dp(1), ui.col(R.color.border));
        root.setBackground(bg);
        root.setPadding(ui.dp(18), ui.dp(18), ui.dp(18), ui.dp(14));
        return root;
    }

    private static void addRolePromptHeader(Ui ui, Activity act, LinearLayout root,
                                            String agentName) {
        TextView title = new TextView(act);
        title.setText(AsstDialogsText.rolePromptTitle(agentName));
        title.setTextColor(ui.col(R.color.text));
        title.setTextSize(16);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);

        TextView tip = new TextView(act);
        tip.setText(AsstDialogsText.rolePromptTip(agentName));
        tip.setTextColor(ui.col(R.color.muted));
        tip.setTextSize(12);
        tip.setPadding(0, ui.dp(6), 0, 0);
        root.addView(tip);
    }

    private static EditText addRolePromptEditor(Ui ui, Activity act, LinearLayout root,
                                                String initialPrompt, String defaultPrompt) {
        final EditText editor = new EditText(act);
        String saved = initialPrompt;
        editor.setText(saved != null && !saved.trim().isEmpty() ? saved : defaultPrompt);
        editor.setSelection(editor.getText().length());
        editor.setHint(AsstDialogsText.rolePromptHint());
        editor.setHintTextColor(ui.col(R.color.muted));
        editor.setTextColor(ui.col(R.color.text));
        editor.setTextSize(14);
        editor.setGravity(Gravity.TOP | Gravity.START);
        editor.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        editor.setBackgroundResource(R.drawable.bg_edit);
        editor.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10));
        editor.setMinLines(5);

        MaxHeightScrollView sc = new MaxHeightScrollView(act);
        sc.setMaxHeightPx((int) (act.getResources().getDisplayMetrics().heightPixels * 0.26f));
        sc.addView(editor, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.topMargin = ui.dp(12);
        root.addView(sc, elp);
        return editor;
    }

    private static TextView addRolePromptButtons(Ui ui, Activity act, LinearLayout root,
                                                 final EditText editor, final String defaultPrompt) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = ui.dp(14);
        row.setLayoutParams(rlp);

        TextView reset = ui.mkSheetBtn(AsstDialogsText.restoreDefault());
        reset.setTextColor(ui.col(R.color.muted));
        reset.setBackgroundResource(R.drawable.btn_ghost);
        reset.setOnClickListener(v -> {
            editor.setText(defaultPrompt);
            editor.setSelection(editor.getText().length());
            ui.toast(AsstDialogsText.restoredDefaultToast());
        });
        row.addView(reset);

        row.addView(new View(act), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView save = ui.mkSheetBtn(CommonLabels.save());
        save.setTextColor(ui.col(R.color.onAccent));
        save.setBackgroundResource(R.drawable.btn_primary);
        save.setPadding(ui.dp(18), ui.dp(6), ui.dp(18), ui.dp(6));
        row.addView(save);
        root.addView(row);
        return save;
    }

    private static void applyRolePromptWindow(Ui ui, final Dialog d) {
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = d.getWindow().getAttributes();
            lp.width = ui.dialogWidthPx(0.92F);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            d.getWindow().setAttributes(lp);
        }
    }
}
