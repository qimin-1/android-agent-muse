package com.linyuan.app.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.data.AppDatabase;

/** 网页标签的长按操作（改名/删除）与改名弹窗。 */
public final class WebLinkDialogs {

    public interface Host {
        Activity activity();

        int dp(int value);

        int col(int colorRes);

        int dialogWidthPx(float fraction);

        Button ghostBtn(String text);

        Button primaryBtn(String text, int textColor);

        void confirm(String title, String message, Runnable onConfirm);

        void updateLink(long id, String title, String url);

        void deleteLink(long id);

        void onLinksChanged();

        void toast(String msg);
    }

    private WebLinkDialogs() { }

    /** 长按网页标签：改名 / 删除。 */
    public static void showActions(final Host host, final AppDatabase.WebLink w) {
        final Activity act = host.activity();
        final Dialog d = new Dialog(act);
        LinearLayout root = buildRoot(host, act);
        addTitle(root, host, act, w);
        addUrl(root, host, act, w);
        addRenameButton(root, host, act, d, w);
        addDeleteButton(root, host, act, d, w);
        addCloseButton(root, host, act, d);
        showDialog(host, d, root);
    }

    /** 弹窗底板：圆角、描边、内边距。 */
    private static LinearLayout buildRoot(final Host host, final Activity act) {
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(host.col(R.color.surface));
        bg.setCornerRadius(host.dp(18));
        bg.setStroke(host.dp(1), host.col(R.color.border));
        root.setBackground(bg);
        root.setPadding(host.dp(16), host.dp(14), host.dp(16), host.dp(12));
        return root;
    }

    /** 标题行：🌐 + 网页名（单行省略）。 */
    private static void addTitle(LinearLayout root, final Host host, final Activity act,
                                 final AppDatabase.WebLink w) {
        TextView t1 = new TextView(act);
        t1.setText("🌐 " + w.title);
        t1.setTextColor(host.col(R.color.text));
        t1.setTextSize(15);
        t1.setTypeface(null, Typeface.BOLD);
        t1.setSingleLine(true);
        t1.setEllipsize(TextUtils.TruncateAt.END);
        root.addView(t1);
    }

    /** 地址行：中部省略。 */
    private static void addUrl(LinearLayout root, final Host host, final Activity act,
                               final AppDatabase.WebLink w) {
        TextView t2 = new TextView(act);
        t2.setText(w.url);
        t2.setTextColor(host.col(R.color.muted));
        t2.setTextSize(11);
        t2.setSingleLine(true);
        t2.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        t2.setPadding(0, host.dp(4), 0, 0);
        root.addView(t2);
    }

    /** 「改名」按钮：关掉本弹窗，开改名页。 */
    private static void addRenameButton(LinearLayout root, final Host host, final Activity act,
                                        final Dialog d, final AppDatabase.WebLink w) {
        TextView rename = new TextView(act);
        rename.setText(WebLinkDialogsText.renameButton());
        rename.setTextColor(host.col(R.color.accent));
        rename.setTextSize(13);
        rename.setGravity(Gravity.CENTER);
        rename.setBackgroundResource(R.drawable.btn_secondary);
        rename.setPadding(host.dp(12), host.dp(9), host.dp(12), host.dp(9));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, host.dp(14), 0, 0);
        rename.setLayoutParams(rlp);
        rename.setOnClickListener(v -> { d.dismiss(); showRename(host, w); });
        root.addView(rename);
    }

    /** 「删除」按钮：先确认，确认后删库并刷新列表。 */
    private static void addDeleteButton(LinearLayout root, final Host host, final Activity act,
                                        final Dialog d, final AppDatabase.WebLink w) {
        TextView del = new TextView(act);
        del.setText(CommonLabels.delete());
        del.setTextColor(host.col(R.color.danger));
        del.setTextSize(13);
        del.setGravity(Gravity.CENTER);
        del.setBackgroundResource(R.drawable.btn_ghost);
        del.setPadding(host.dp(12), host.dp(9), host.dp(12), host.dp(9));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.setMargins(0, host.dp(6), 0, 0);
        del.setLayoutParams(dlp);
        del.setOnClickListener(v -> {
            d.dismiss();
            host.confirm(WebLinkDialogsText.deleteTitle(), WebLinkDialogsText.deleteBody(w.title, w.url),
                    () -> {
                        host.deleteLink(w.id);
                        host.onLinksChanged();
                        host.toast(WebLinkDialogsText.deleted(w.title));
                    });
        });
        root.addView(del);
    }

    /** 「关闭」按钮。 */
    private static void addCloseButton(LinearLayout root, final Host host, final Activity act,
                                       final Dialog d) {
        TextView close = new TextView(act);
        close.setText(CommonLabels.close());
        close.setTextColor(host.col(R.color.muted));
        close.setTextSize(13);
        close.setGravity(Gravity.CENTER);
        close.setBackgroundResource(R.drawable.btn_ghost);
        close.setPadding(host.dp(12), host.dp(9), host.dp(12), host.dp(9));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, host.dp(6), 0, 0);
        close.setLayoutParams(clp);
        close.setOnClickListener(v -> d.dismiss());
        root.addView(close);
    }

    /** 透明底、固定 85% 宽的弹窗。 */
    private static void showDialog(final Host host, final Dialog d, LinearLayout root) {
        d.setContentView(root);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = d.getWindow().getAttributes();
            lp.width = host.dialogWidthPx(0.85F);
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            d.getWindow().setAttributes(lp);
        }
        d.show();
    }

    /** 改名弹窗（名称和地址都能改）。 */
    public static void showRename(final Host host, final AppDatabase.WebLink w) {
        final Activity act = host.activity();
        LinearLayout root = buildRenameRoot(host, act);
        final EditText nameInput = addNameInput(root, host, act, w);
        final EditText urlInput = addUrlInput(root, host, act, w);
        RenameButtons buttons = addRenameButtons(root, host, act);

        final AlertDialog dlg = new AlertDialog.Builder(act).setView(root).create();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
        }
        buttons.cancel.setOnClickListener(v -> dlg.dismiss());
        buttons.save.setOnClickListener(v -> saveRename(host, w, dlg, nameInput, urlInput));
        dlg.show();
    }

    /** 改名页的底板（圆角 22dp）与标题。 */
    private static LinearLayout buildRenameRoot(final Host host, final Activity act) {
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(host.col(R.color.surface));
        bg.setCornerRadius(host.dp(22));
        bg.setStroke(host.dp(1), host.col(R.color.border));
        root.setBackground(bg);
        root.setPadding(host.dp(18), host.dp(18), host.dp(18), host.dp(16));

        TextView title = new TextView(act);
        title.setText(WebLinkDialogsText.editTitle());
        title.setTextColor(host.col(R.color.text));
        title.setTextSize(16);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);
        return root;
    }

    /** 名称输入框（带上边距 14dp）。 */
    private static EditText addNameInput(LinearLayout root, final Host host, final Activity act,
                                         final AppDatabase.WebLink w) {
        final EditText nameInput = new EditText(act);
        nameInput.setText(w.title);
        nameInput.setHint(WebLinkDialogsText.nameHint());
        nameInput.setBackgroundResource(R.drawable.bg_edit);
        nameInput.setPadding(host.dp(12), host.dp(12), host.dp(12), host.dp(12));
        nameInput.setTextColor(host.col(R.color.text));
        nameInput.setHintTextColor(host.col(R.color.muted));
        nameInput.setTextSize(14);
        nameInput.setSingleLine(true);
        LinearLayout.LayoutParams inLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inLp.setMargins(0, host.dp(14), 0, 0);
        root.addView(nameInput, inLp);
        return nameInput;
    }

    /** 地址输入框（字号比名称小一号，上边距 8dp）。 */
    private static EditText addUrlInput(LinearLayout root, final Host host, final Activity act,
                                        final AppDatabase.WebLink w) {
        final EditText urlInput = new EditText(act);
        urlInput.setText(w.url);
        urlInput.setHint(WebLinkDialogsText.urlHint());
        urlInput.setBackgroundResource(R.drawable.bg_edit);
        urlInput.setPadding(host.dp(12), host.dp(12), host.dp(12), host.dp(12));
        urlInput.setTextColor(host.col(R.color.text));
        urlInput.setHintTextColor(host.col(R.color.muted));
        urlInput.setTextSize(13);
        urlInput.setSingleLine(true);
        LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        uLp.setMargins(0, host.dp(8), 0, 0);
        root.addView(urlInput, uLp);
        return urlInput;
    }

    /** 取消 / 保存两个按钮。 */
    private static final class RenameButtons {
        final Button cancel;
        final Button save;

        RenameButtons(Button cancel, Button save) {
            this.cancel = cancel;
            this.save = save;
        }
    }

    private static RenameButtons addRenameButtons(LinearLayout root, final Host host, final Activity act) {
        LinearLayout btnRow = new LinearLayout(act);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);
        LinearLayout.LayoutParams btnRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnRowLp.setMargins(0, host.dp(18), 0, 0);
        btnRow.setLayoutParams(btnRowLp);

        Button cancelBtn = host.ghostBtn(CommonLabels.cancel());
        Button saveBtn = host.primaryBtn(CommonLabels.save(), host.col(R.color.onAccent));
        btnRow.addView(cancelBtn);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMarginStart(host.dp(10));
        btnRow.addView(saveBtn, slp);
        root.addView(btnRow);
        return new RenameButtons(cancelBtn, saveBtn);
    }

    /** 保存：网址为空就只提示不落库，否则更新并刷新列表。 */
    private static void saveRename(final Host host, final AppDatabase.WebLink w, final AlertDialog dlg,
                                   final EditText nameInput, final EditText urlInput) {
        String nm = nameInput.getText().toString().trim();
        String u = urlInput.getText().toString().trim();
        if (u.isEmpty()) { host.toast(WebLinkDialogsText.urlRequired()); return; }
        host.updateLink(w.id, nm, u);
        host.onLinksChanged();
        host.toast(WebLinkDialogsText.saved());
        dlg.dismiss();
    }
}
