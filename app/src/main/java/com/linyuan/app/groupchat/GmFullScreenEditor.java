package com.linyuan.app.groupchat;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;

/** 群聊里点输入框弹出的「全屏编辑」弹窗：确定/返回都回写，取消丢弃。 */
public final class GmFullScreenEditor {

    public interface Host {
        Activity activity();

        int dp(int value);

        int col(int colorRes);

        Button ghostButton(String text);
    }

    private GmFullScreenEditor() {
    }

    public static void show(Host host, EditText target) {
        final Activity act = host.activity();
        final Dialog dlg = new Dialog(act);
        LinearLayout root = buildRoot(host, act);
        final EditText big = addBigEditor(root, host, act, target);
        final EditorFooter footer = addFooterRow(root, host, act);

        final Runnable saveAndClose = () -> {
            target.setText(big.getText().toString());
            target.setSelection(target.getText().length());
            dlg.dismiss();
        };
        footer.ok.setOnClickListener(v -> saveAndClose.run());
        footer.cancel.setOnClickListener(v -> dlg.dismiss());
        dlg.setContentView(root);
        dlg.setCanceledOnTouchOutside(false);

        dlg.setOnKeyListener((d, keyCode, ev) -> {
            if (keyCode == KeyEvent.KEYCODE_BACK && ev.getAction() == KeyEvent.ACTION_UP) {
                saveAndClose.run();
                return true;
            }
            return false;
        });
        applyWindowSize(act, dlg);
        dlg.show();
        big.requestFocus();
    }

    /** 圆角卡片底板。 */
    private static LinearLayout buildRoot(final Host host, final Activity act) {
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);

        GradientDrawable editorBg = new GradientDrawable();
        editorBg.setColor(host.col(R.color.surface));
        editorBg.setCornerRadius(host.dp(20));
        editorBg.setStroke(host.dp(1), host.col(R.color.border));
        root.setBackground(editorBg);
        root.setClipToOutline(true);
        root.setPadding(host.dp(16), host.dp(14), host.dp(16), host.dp(14));
        return root;
    }

    /** 带原文与提示语的多行编辑框（占满剩余高度）。 */
    private static EditText addBigEditor(LinearLayout root, final Host host, final Activity act,
                                         EditText target) {
        final EditText big = new EditText(act);
        big.setText(target.getText().toString());
        big.setSelection(big.getText().length());

        CharSequence srcHint = target.getHint();
        big.setHint(srcHint == null ? "" : srcHint);
        big.setTextColor(host.col(R.color.text));
        big.setHintTextColor(host.col(R.color.muted));
        big.setTextSize(15.0F);
        big.setGravity(Gravity.TOP | Gravity.START);
        big.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);

        big.setBackgroundResource(R.drawable.bg_edit_soft);
        big.setPadding(host.dp(14), host.dp(14), host.dp(14), host.dp(14));
        big.setVerticalScrollBarEnabled(true);
        root.addView(big, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.0F));
        return big;
    }

    /** 底部「编辑消息」标题 + 完成/取消。 */
    private static final class EditorFooter {
        final Button ok;
        final Button cancel;

        EditorFooter(Button ok, Button cancel) {
            this.ok = ok;
            this.cancel = cancel;
        }
    }

    private static EditorFooter addFooterRow(LinearLayout root, final Host host, final Activity act) {
        LinearLayout footRow = new LinearLayout(act);
        footRow.setOrientation(LinearLayout.HORIZONTAL);
        footRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams frlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        frlp.setMargins(0, host.dp(10), 0, 0);

        TextView title = new TextView(act);
        title.setText(GmShellText.editMessageTitle());
        title.setTextColor(host.col(R.color.text));
        title.setTextSize(15.0F);
        title.setTypeface((Typeface) null, Typeface.BOLD);
        footRow.addView(title, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0F));

        Button ok = host.ghostButton(GmShellText.doneLabel());
        ok.setTextColor(host.col(R.color.accent));
        ok.setTextSize(13.0F);
        ok.setMinWidth(0);
        ok.setMinimumWidth(0);
        ok.setMinHeight(0);
        ok.setMinimumHeight(0);
        ok.setPadding(host.dp(16), 0, host.dp(16), 0);
        footRow.addView(ok, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, host.dp(36)));

        Button cancel = host.ghostButton(GmShellText.cancelLabel());
        cancel.setTextSize(13.0F);
        cancel.setMinWidth(0);
        cancel.setMinimumWidth(0);
        cancel.setMinHeight(0);
        cancel.setMinimumHeight(0);
        cancel.setPadding(host.dp(16), 0, host.dp(16), 0);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, host.dp(36));
        clp.setMarginStart(host.dp(8));
        footRow.addView(cancel, clp);
        root.addView(footRow, frlp);
        return new EditorFooter(ok, cancel);
    }

    /** 透明底、贴底、宽 96% 高 56%，弹出即拉起键盘。 */
    private static void applyWindowSize(final Activity act, final Dialog dlg) {
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawableResource(android.R.color.transparent);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                    | WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
            w.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            DisplayMetrics dm = act.getResources().getDisplayMetrics();
            w.setLayout((int) ((float) dm.widthPixels * 0.96F),
                    (int) ((float) dm.heightPixels * 0.56F));
        }
    }
}
