package com.linyuan.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.core.EditableMessageText;

/** 点用户气泡后的「✏️ 编辑并重新发送」弹窗。 */
public final class EditResendDialog {

    public interface Host {
        Activity activity();

        int dp(int value);

        int col(int colorRes);

        int dialogWidthPx(float fraction);

        Button ghostBtn(String text);

        Button primaryBtn(String text, int textColor);

        void toast(String text);
    }

    public interface OnResend {
        /** 返回 true 表示已受理（弹窗关闭）；false 表示被拒（弹窗保留）。 */
        boolean onResend(String newText);
    }

    private EditResendDialog() {
    }

    public static void show(Host host, String rawContent, OnResend onResend) {
        final Activity act = host.activity();
        final EditableMessageText parsed = EditableMessageText.of(rawContent);
        final String initial = parsed.text;
        final boolean hadAttachment = parsed.hadAttachment;

        LinearLayout box = createBox(host, act);
        addTitle(host, act, box);
        addWarn(host, act, box, hadAttachment);
        final EditText input = addInput(host, act, box, initial);
        Buttons buttons = addButtons(host, act, box);
        final Dialog dlg = createDialog(host, act, box);
        buttons.cancel.setOnClickListener(v -> dlg.dismiss());
        buttons.send.setOnClickListener(v -> {
            String newText = input.getText().toString().trim();
            if (newText.isEmpty()) { host.toast(AsstDialogsText.emptyContent()); return; }
            if (onResend != null && onResend.onResend(newText)) dlg.dismiss();
        });
        dlg.show();
    }

    private static LinearLayout createBox(Host host, Activity act) {
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(host.col(R.color.surface));
        bg.setCornerRadius(host.dp(20));
        bg.setStroke(host.dp(1), host.col(R.color.border));
        box.setBackground(bg);
        box.setPadding(host.dp(18), host.dp(18), host.dp(18), host.dp(14));
        return box;
    }

    private static void addTitle(Host host, Activity act, LinearLayout box) {
        TextView title = new TextView(act);
        title.setText(AsstDialogsText.editResendTitle());
        title.setTextColor(host.col(R.color.text));
        title.setTextSize(16);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        box.addView(title);
    }

    private static void addWarn(Host host, Activity act, LinearLayout box, boolean hadAttachment) {
        TextView warn = new TextView(act);
        warn.setText(AsstDialogsText.editResendWarn(hadAttachment));
        warn.setTextColor(host.col(R.color.muted));
        warn.setTextSize(12);
        warn.setLineSpacing(host.dp(3), 1f);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.topMargin = host.dp(8);
        box.addView(warn, wlp);
    }

    private static EditText addInput(Host host, Activity act, LinearLayout box, String initial) {
        final EditText input = new EditText(act);
        input.setText(initial);
        input.setSelection(input.getText().length());
        input.setTextColor(host.col(R.color.text));
        input.setTextSize(14);
        input.setBackgroundResource(R.drawable.bg_edit);
        input.setPadding(host.dp(12), host.dp(10), host.dp(12), host.dp(10));
        input.setMinLines(3);
        input.setGravity(Gravity.TOP | Gravity.START);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = host.dp(12);
        box.addView(input, ilp);
        return input;
    }

    private static Buttons addButtons(Host host, Activity act, LinearLayout box) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = host.dp(14);
        row.setLayoutParams(rlp);
        Button cancel = host.ghostBtn(CommonLabels.cancel());
        Button send = host.primaryBtn(AsstDialogsText.resendButton(), host.col(R.color.onAccent));
        row.addView(cancel);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMarginStart(host.dp(8));
        row.addView(send, slp);
        box.addView(row);
        return new Buttons(cancel, send);
    }

    private static Dialog createDialog(Host host, Activity act, LinearLayout box) {
        final Dialog dlg = new Dialog(act);
        dlg.setContentView(box);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            dlg.getWindow().setLayout(host.dialogWidthPx(0.92F), ViewGroup.LayoutParams.WRAP_CONTENT);
            dlg.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        return dlg;
    }

    private static final class Buttons {
        final Button cancel;
        final Button send;

        Buttons(Button cancel, Button send) {
            this.cancel = cancel;
            this.send = send;
        }
    }
}
