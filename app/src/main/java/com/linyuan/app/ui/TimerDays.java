package com.linyuan.app.ui;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * 定时面板的「每天 / 选星期几」两态切换与星期芯片（L-010 从 TimerSheet 外提）。
 *
 * <p>只画控件与回写 days[0]；选中态用主色实心、未选用描边，与 App 其它二选一按钮一致。
 */
final class TimerDays {

    private TimerDays() { }

    static void addToggleRow(Activity act, UiHost ui, Function<String, TextView> sheetBtn,
                            LinearLayout box, final String[] days, final boolean everyDay,
                            final Runnable[] refreshDays) {
        LinearLayout two = new LinearLayout(act);
        two.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.setMargins(0, 0, 0, ui.dp(6));
        two.setLayoutParams(tlp);

        TextView bEvery = sheetBtn.apply(TimerText.everyDay());
        TextView bPick = sheetBtn.apply(TimerText.pickDays());
        LinearLayout.LayoutParams h1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        LinearLayout.LayoutParams h2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        h2.setMarginStart(ui.dp(6));
        bEvery.setLayoutParams(h1);
        bPick.setLayoutParams(h2);
        // 选中的那个用实心（btn_primary），没选中的用描边（btn_ghost）——
        // 跟 App 里其它"二选一"的按钮同一套样式，不另造。
        bEvery.setBackgroundResource(everyDay ? R.drawable.btn_primary : R.drawable.btn_ghost);
        bEvery.setTextColor(ui.col(everyDay ? R.color.onAccent : R.color.muted));
        bEvery.setTypeface(null, everyDay ? Typeface.BOLD : Typeface.NORMAL);
        bPick.setBackgroundResource(everyDay ? R.drawable.btn_ghost : R.drawable.btn_primary);
        bPick.setTextColor(ui.col(everyDay ? R.color.muted : R.color.onAccent));
        bPick.setTypeface(null, everyDay ? Typeface.NORMAL : Typeface.BOLD);
        bEvery.setOnClickListener(v -> {
            days[0] = "";
            refreshDays[0].run();
        });
        bPick.setOnClickListener(v -> {
            if (days[0].trim().isEmpty()) days[0] = currentIsoDow();
            refreshDays[0].run();
        });
        two.addView(bEvery);
        two.addView(bPick);
        box.addView(two);
    }

    static void addChips(Activity act, UiHost ui, LinearLayout box, final String[] days,
                         final Runnable[] refreshDays) {
        final String[][] DAY_NAMES = TimerText.weekdayLabels();
        final List<String> sel = new ArrayList<>();
        for (String s : days[0].split(",")) if (!s.trim().isEmpty()) sel.add(s.trim());
        LinearLayout chips = new LinearLayout(act);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        for (String[] dn : DAY_NAMES) {
            final String iso = dn[0];
            final boolean on2 = sel.contains(iso);
            TextView chip = new TextView(act);
            chip.setText(dn[1]);
            chip.setTextSize(11.5f);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(ui.dp(6), ui.dp(6), ui.dp(6), ui.dp(6));
            GradientDrawable cb = new GradientDrawable();
            cb.setColor(on2 ? ui.col(R.color.accentSoft) : ui.col(R.color.bg));
            cb.setCornerRadius(ui.dp(10));
            cb.setStroke(ui.dp(on2 ? 2 : 1),
                    on2 ? ui.col(R.color.accent) : ui.col(R.color.border));
            chip.setBackground(cb);
            chip.setTextColor(on2 ? ui.col(R.color.accent) : ui.col(R.color.text));
            chip.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            chip.setOnClickListener(v -> {
                if (sel.contains(iso)) sel.remove(iso);
                else sel.add(iso);
                java.util.Collections.sort(sel);
                StringBuilder sb = new StringBuilder();
                for (String s : sel) {
                    if (sb.length() > 0) sb.append(",");
                    sb.append(s);
                }
                days[0] = sb.toString();
                refreshDays[0].run();
            });
            chips.addView(chip);
        }
        box.addView(chips);

        TextView tip = new TextView(act);
        tip.setText(TimerText.daysTip());
        tip.setTextColor(ui.col(R.color.faint));
        tip.setTextSize(10.5f);
        tip.setPadding(ui.dp(2), ui.dp(5), 0, 0);
        box.addView(tip);
    }

    private static String currentIsoDow() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        return String.valueOf((c.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7 + 1);
    }
}