package com.linyuan.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewGroup.LayoutParams;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.core.StyledDialog;
import com.linyuan.app.data.AppDatabase;

import java.util.List;

/** 「已记住的登录账号」弹窗：看站点/用户名/使用次数，可逐个删除（密码不显示）。 */
public final class SavedLoginsDialog {

    public interface Host {
        Activity activity();

        List<AppDatabase.WebLogin> loadLogins();

        void deleteLogin(long id);

        void confirm(String title, String body, Runnable onDelete);

        void toast(String msg);

        void onListChanged();

        int dp(int value);

        int col(int colorRes);
    }

    private SavedLoginsDialog() { }

    public static void show(Host host) {
        final Activity act = host.activity();
        List<AppDatabase.WebLogin> list = host.loadLogins();

        LinearLayout root = buildRoot(host, act);
        addTitle(root, host, act);
        addSubtitle(root, host, act);

        final Dialog dlg = StyledDialog.show(act, root, 0.88f);

        if (list.isEmpty()) {
            addEmptyState(root, host, act);
        } else {
            addLoginList(root, host, act, list, dlg);
        }

        addCloseButton(root, host, act, dlg);
    }

    private static LinearLayout buildRoot(Host host, Activity act) {
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(host.col(R.color.surface));
        bg.setCornerRadius(host.dp(20));
        bg.setStroke(host.dp(1), host.col(R.color.border));
        root.setBackground(bg);
        root.setPadding(host.dp(18), host.dp(16), host.dp(18), host.dp(14));
        return root;
    }

    private static void addTitle(LinearLayout root, Host host, Activity act) {
        TextView title = new TextView(act);
        title.setText(SavedLoginsText.title());
        title.setTextColor(host.col(R.color.text));
        title.setTextSize(16);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(title);
    }

    private static void addSubtitle(LinearLayout root, Host host, Activity act) {
        TextView sub = new TextView(act);
        sub.setText(SavedLoginsText.subtitle());
        sub.setTextColor(host.col(R.color.muted));
        sub.setTextSize(11.5F);
        sub.setLineSpacing(host.dp(3), 1f);
        sub.setPadding(0, host.dp(6), 0, 0);
        root.addView(sub);
    }

    private static void addEmptyState(LinearLayout root, Host host, Activity act) {
        TextView empty = new TextView(act);
        empty.setText(SavedLoginsText.empty());
        empty.setTextColor(host.col(R.color.muted));
        empty.setTextSize(12.5F);
        empty.setPadding(0, host.dp(14), 0, host.dp(4));
        root.addView(empty);
    }

    private static void addLoginList(LinearLayout root, Host host, Activity act,
                                     List<AppDatabase.WebLogin> list, Dialog dlg) {
        NestedLimitScrollView sc = new NestedLimitScrollView(act);
        sc.setMaxHeightPx(host.dp(300));
        LinearLayout inner = new LinearLayout(act);
        inner.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMargins(0, host.dp(12), 0, 0);
        sc.setLayoutParams(slp);
        sc.addView(inner, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        for (final AppDatabase.WebLogin w : list) {
            addLoginRow(inner, host, act, w, dlg);
        }
        root.addView(sc);
    }

    private static void addLoginRow(LinearLayout inner, Host host, Activity act,
                                    AppDatabase.WebLogin w, Dialog dlg) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.btn_secondary);
        row.setPadding(host.dp(12), host.dp(9), host.dp(8), host.dp(9));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, 0, 0, host.dp(6));
        row.setLayoutParams(rlp);

        TextView info = new TextView(act);
        String who = (w.username == null || w.username.isEmpty()) ? SavedLoginsText.unknownUser() : w.username;
        info.setText(w.host + "\n" + who + (w.useCount > 0 ? SavedLoginsText.usedCount(w.useCount) : ""));
        info.setTextColor(host.col(R.color.text));
        info.setTextSize(12.5F);
        info.setLineSpacing(host.dp(2), 1f);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                0, LayoutParams.WRAP_CONTENT, 1f);
        info.setLayoutParams(ilp);
        row.addView(info);

        TextView del = new TextView(act);
        del.setText(CommonLabels.delete());
        del.setTextColor(host.col(R.color.danger));
        del.setTextSize(12);
        del.setGravity(Gravity.CENTER);
        del.setPadding(host.dp(10), host.dp(6), host.dp(10), host.dp(6));
        del.setOnClickListener(v -> {
            dlg.dismiss();
            host.confirm(SavedLoginsText.deleteTitle(),
                    SavedLoginsText.deleteBody(w.host),
                    () -> {
                        host.deleteLogin(w.id);
                        host.onListChanged();
                        host.toast(SavedLoginsText.deleted(w.host));
                    });
        });
        row.addView(del);
        inner.addView(row);
    }

    private static void addCloseButton(LinearLayout root, Host host, Activity act, Dialog dlg) {
        android.widget.Button close = StyledDialog.ghostBtn(act, CommonLabels.close());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, host.dp(14), 0, 0);
        close.setLayoutParams(clp);
        close.setOnClickListener(v -> dlg.dismiss());
        root.addView(close);
    }
}
