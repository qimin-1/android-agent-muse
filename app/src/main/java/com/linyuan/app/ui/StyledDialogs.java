package com.linyuan.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R;

import com.linyuan.app.core.CommonLabels;
import java.util.function.IntConsumer;

/** 全局通用的两张弹窗：确认框（可危险操作）与单选列表（服务商/模型等都在用）。 */
public final class StyledDialogs {

    public interface Host {
        Activity activity();
        int dp(int value);
        int col(int colorRes);
        int dialogWidthPx(float fraction);
        Button smallButton(String text);
    }

    public static Dialog confirm(Host host, String title, String message, String confirmText,
                                 boolean danger, Runnable onConfirm, Runnable onCancelOrDismiss) {
        Activity act = host.activity();
        LinearLayout root = buildConfirmBody(host, act, danger, title, message);
        Button[] btns = addConfirmButtons(host, act, root, danger, confirmText);
        Button cancelBtn = btns[0];
        Button okBtn = btns[1];

        final Dialog dialog = new Dialog(act);
        dialog.setContentView(root);
        applyConfirmWindow(host, dialog);

        final boolean[] confirmed = new boolean[]{false};
        cancelBtn.setOnClickListener(v -> dialog.dismiss());
        okBtn.setOnClickListener(v -> {
            confirmed[0] = true;
            dialog.dismiss();
            if (onConfirm != null) onConfirm.run();
        });
        if (onCancelOrDismiss != null) {
            dialog.setOnDismissListener(d -> {
                if (!confirmed[0]) onCancelOrDismiss.run();
            });
        }
        dialog.show();
        return dialog;
    }

    private static LinearLayout buildConfirmBody(Host host, Activity act, boolean danger,
                                              String title, String message) {
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable dlgBg = new GradientDrawable();
        dlgBg.setColor(host.col(R.color.surface));
        dlgBg.setCornerRadius(host.dp(22));
        dlgBg.setStroke(host.dp(1), host.col(R.color.border));
        root.setBackground(dlgBg);
        root.setPadding(host.dp(20), host.dp(20), host.dp(20), host.dp(16));

        TextView icon = new TextView(act);
        icon.setText(danger ? "🗑" : "❓");
        icon.setTextSize(22);
        root.addView(icon);

        TextView titleView = new TextView(act);
        titleView.setText(title);
        titleView.setTextColor(host.col(R.color.text));
        titleView.setTextSize(16);
        titleView.setTypeface(null, Typeface.BOLD);
        titleView.setPadding(0, host.dp(8), 0, 0);
        root.addView(titleView);

        TextView msgView = new TextView(act);
        msgView.setText(message);
        msgView.setTextColor(host.col(R.color.muted));
        msgView.setTextSize(13);
        msgView.setLineSpacing(host.dp(3), 1f);
        msgView.setPadding(0, host.dp(6), 0, 0);
        root.addView(msgView);
        return root;
    }

    private static Button[] addConfirmButtons(Host host, Activity act, LinearLayout root,
                                              boolean danger, String confirmText) {
        LinearLayout btnRow = new LinearLayout(act);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);
        LinearLayout.LayoutParams btnRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnRowLp.setMargins(0, host.dp(20), 0, 0);
        btnRow.setLayoutParams(btnRowLp);

        Button cancelBtn = new Button(act);
        cancelBtn.setText(CommonLabels.cancel());
        cancelBtn.setTextColor(host.col(R.color.muted));
        cancelBtn.setTextSize(13);
        cancelBtn.setAllCaps(false);
        cancelBtn.setBackgroundResource(R.drawable.btn_ghost);
        cancelBtn.setMinHeight(0);
        cancelBtn.setMinimumHeight(0);
        cancelBtn.setPadding(host.dp(20), host.dp(10), host.dp(20), host.dp(10));
        btnRow.addView(cancelBtn);

        Button okBtn = new Button(act);
        okBtn.setText(confirmText);
        okBtn.setTextColor(danger ? host.col(R.color.danger) : host.col(R.color.onAccent));
        okBtn.setTextSize(13);
        okBtn.setTypeface(null, Typeface.BOLD);
        okBtn.setAllCaps(false);
        okBtn.setBackgroundResource(danger ? R.drawable.btn_danger : R.drawable.btn_primary);
        okBtn.setMinHeight(0);
        okBtn.setMinimumHeight(0);
        okBtn.setPadding(host.dp(24), host.dp(10), host.dp(24), host.dp(10));
        LinearLayout.LayoutParams okLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        okLp.setMarginStart(host.dp(10));
        btnRow.addView(okBtn, okLp);
        root.addView(btnRow);
        return new Button[]{cancelBtn, okBtn};
    }

    private static void applyConfirmWindow(Host host, final Dialog dialog) {
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = dialog.getWindow().getAttributes();
            lp.width = host.dialogWidthPx(0.86F);
            dialog.getWindow().setAttributes(lp);
        }
    }

    public static void listPicker(Host host, String title, final String[] items, final String[] subs,
                                  int currentIndex, IntConsumer onPick) {
        Activity act = host.activity();
        final Dialog dlg = new Dialog(act);
        LinearLayout card = buildPickerCard(host, title);
        addPickerList(host, card, items, subs, currentIndex, dlg, onPick);
        addPickerFooter(host, card, dlg);

        dlg.setContentView(card);
        applyPickerWindow(host, dlg, items);
        dlg.show();
    }

    private static LinearLayout buildPickerCard(Host host, String title) {
        Activity act = host.activity();
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(host.col(R.color.surface));
        bg.setCornerRadius(host.dp(16));
        bg.setStroke(host.dp(1), host.col(R.color.border));
        card.setBackground(bg);
        card.setPadding(host.dp(16), host.dp(14), host.dp(16), host.dp(10));

        TextView h = new TextView(act);
        h.setText(title);
        h.setTextColor(host.col(R.color.text));
        h.setTextSize(15);
        h.setTypeface(null, Typeface.BOLD);
        card.addView(h);
        return card;
    }

    private static void addPickerList(Host host, LinearLayout card, final String[] items,
                                      final String[] subs, int currentIndex,
                                      final Dialog dlg, final IntConsumer onPick) {
        Activity act = host.activity();
        ScrollView sv = new ScrollView(act);
        LinearLayout list = new LinearLayout(act);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        slp.setMargins(0, host.dp(10), 0, 0);
        card.addView(sv, slp);

        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            boolean selected = (i == currentIndex);
            LinearLayout row = new LinearLayout(act);
            row.setOrientation(LinearLayout.VERTICAL);
            GradientDrawable rowBg = new GradientDrawable();
            rowBg.setColor(selected ? host.col(R.color.accentSoft) : host.col(R.color.surfaceInput));
            rowBg.setCornerRadius(host.dp(12));
            rowBg.setStroke(host.dp(1), selected ? host.col(R.color.accent) : host.col(R.color.border));
            row.setBackground(rowBg);
            row.setPadding(host.dp(14), host.dp(12), host.dp(14), host.dp(12));

            TextView t = new TextView(act);
            t.setText(items[i]);
            t.setTextColor(selected ? host.col(R.color.accent) : host.col(R.color.text));
            t.setTextSize(14);
            if (selected) t.setTypeface(null, Typeface.BOLD);
            row.addView(t);

            if (subs != null && i < subs.length && subs[i] != null && !subs[i].isEmpty()) {
                TextView d = new TextView(act);
                d.setText(subs[i]);
                d.setTextColor(host.col(R.color.muted));
                d.setTextSize(11);
                d.setPadding(0, host.dp(3), 0, 0);
                row.addView(d);
            }
            row.setOnClickListener(v -> {
                dlg.dismiss();
                onPick.accept(idx);
            });
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.setMargins(0, 0, 0, host.dp(8));
            list.addView(row, rlp);
        }
    }

    private static void addPickerFooter(Host host, LinearLayout card, final Dialog dlg) {
        Activity act = host.activity();
        Button cancel = host.smallButton(CommonLabels.cancel());
        LinearLayout btnRow = new LinearLayout(act);
        btnRow.setGravity(Gravity.END);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brLp.setMargins(0, host.dp(6), 0, 0);
        btnRow.setLayoutParams(brLp);
        btnRow.addView(cancel);
        card.addView(btnRow);
        cancel.setOnClickListener(v -> dlg.dismiss());
    }

    private static void applyPickerWindow(Host host, final Dialog dlg, final String[] items) {
        Activity act = host.activity();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
            lp.width = host.dialogWidthPx(0.88F);
            int estDp = 100 + items.length * 46;
            int maxPx = (int) (act.getResources().getDisplayMetrics().heightPixels * 0.7f);
            lp.height = Math.min(host.dp(estDp), maxPx);
            dlg.getWindow().setAttributes(lp);
        }
    }
}
