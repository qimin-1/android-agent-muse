package com.linyuan.app.ui;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.assistant.AssistTimer;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.data.AssistTimerStore;
import com.linyuan.app.ui.TimerSheet.JobInfo;

import java.util.List;

/** 定时面板的三类行：用户时间点、助手一次性、子智能体任务；含各自的刷新闭包。V3-015 外提。 */
final class TimerRows {

    private final TimerSheet p;
    private final Activity act;
    private final UiHost ui;
    private final TimerSheet.Host host;

    TimerRows(TimerSheet p) {
        this.p = p;
        this.act = p.act;
        this.ui = p.ui;
        this.host = p.host;
    }

    Runnable buildTimesRefresher(final LinearLayout[] timesBox, final List<String> times,
                                 final java.util.Map<String, String> notes) {
        final Runnable[] refreshTimes = new Runnable[1];
        refreshTimes[0] = () -> {
            if (timesBox[0] == null) {
                return;
            }
            timesBox[0].removeAllViews();
            timesBox[0].addView(p.sectionTitle(TimerText.sectionTriggerTimes()));

            addUserTimeRows(timesBox[0], times, notes, refreshTimes);
            addSelfTimeRows(timesBox[0], refreshTimes);
        };
        return refreshTimes[0];
    }

    private void addUserTimeRows(LinearLayout box, List<String> times,
                                 java.util.Map<String, String> notes, Runnable[] refreshTimes) {
        // --- 我的（周期性）---
        TextView myHead = new TextView(act);
        myHead.setText(TimerText.userHead());
        myHead.setTextColor(ui.col(R.color.muted));
        myHead.setTextSize(10.5f);
        myHead.setPadding(ui.dp(2), ui.dp(2), 0, ui.dp(4));
        box.addView(myHead);

        if (times.isEmpty()) {
            TextView e = new TextView(act);
            e.setText(TimerText.userEmpty());
            e.setTextColor(ui.col(R.color.faint));
            e.setTextSize(11.5f);
            e.setPadding(ui.dp(2), 0, 0, ui.dp(6));
            box.addView(e);
        }
        java.util.Collections.sort(times);
        for (int i = 0; i < times.size(); i++) {
            final String t = times.get(i);
            final String note = notes.get(t) == null ? "" : notes.get(t);
            addUserTimeRow(box, t, note, times, notes, refreshTimes);
        }

        TextView add = mkSheetBtn(TimerText.addTime());
        add.setTextColor(ui.col(R.color.accent));
        add.setBackgroundResource(R.drawable.btn_ghost);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.setMargins(0, ui.dp(2), 0, ui.dp(10));
        add.setLayoutParams(alp);
        add.setOnClickListener(v -> p.editUserTimeEntry("", "", (tm, note) -> {
            String nt = AssistTimerStore.norm(tm);
            times.remove(nt);
            times.add(nt);
            notes.put(nt, note);
            java.util.Collections.sort(times);
            refreshTimes[0].run();
        }));
        box.addView(add);
    }

    private void addUserTimeRow(LinearLayout box, final String t, final String note,
                                final List<String> times, final java.util.Map<String, String> notes,
                                final Runnable[] refreshTimes) {
        LinearLayout row = newTimerRow();

        row.addView(ownerTag(TimerText.ownerUser(), false));
        row.addView(buildUserTimeLabel(t, note),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        addEditUserTimeButton(row, t, note, times, notes, refreshTimes);
        addDeleteUserTimeButton(row, t, times, notes, refreshTimes);
        box.addView(row);
    }

    /** 两种行共用的外壳：浅底、10 圆角、1px 边框、10/8/8/8 内距、下方 5dp 间隔。 */
    private LinearLayout newTimerRow() {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable rb = new GradientDrawable();
        rb.setColor(ui.col(R.color.bg));
        rb.setCornerRadius(ui.dp(10));
        rb.setStroke(ui.dp(1), ui.col(R.color.border));
        row.setBackground(rb);
        row.setPadding(ui.dp(10), ui.dp(8), ui.dp(8), ui.dp(8));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, 0, 0, ui.dp(5));
        row.setLayoutParams(rlp);
        return row;
    }

    /** 「🕐 时间」+（有备注时）两行小字，占满剩余宽度。 */
    private LinearLayout buildUserTimeLabel(String t, String note) {
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView tv = new TextView(act);
        tv.setText("🕐 " + t);
        tv.setTextColor(ui.col(R.color.text));
        tv.setTextSize(14);
        tv.setTypeface(null, Typeface.BOLD);
        col.addView(tv);
        if (!note.trim().isEmpty()) {
            TextView nt = new TextView(act);
            nt.setText(note.trim());
            nt.setTextColor(ui.col(R.color.faint));
            nt.setTextSize(10.5f);
            nt.setMaxLines(2);
            nt.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(nt);
        }
        return col;
    }

    /** 「编辑」：改时间就重排（去重后 sort），改备注，刷新列表。 */
    private void addEditUserTimeButton(LinearLayout row, final String t, final String note,
                                       final List<String> times, final java.util.Map<String, String> notes,
                                       final Runnable[] refreshTimes) {
        TextView edit = mkSheetBtn(CommonLabels.edit());
        edit.setTextColor(ui.col(R.color.accent));
        edit.setBackgroundResource(R.drawable.btn_ghost);
        edit.setOnClickListener(v -> p.editUserTimeEntry(t, note, (newTm, newNote) -> {
            times.remove(t);
            notes.remove(t);
            String nt = AssistTimerStore.norm(newTm);
            if (!times.contains(nt)) {
                times.add(nt);
            }
            notes.put(nt, newNote);
            java.util.Collections.sort(times);
            refreshTimes[0].run();
        }));
        row.addView(edit);
    }

    /** 「删除」：时间与备注一起删，刷新列表。 */
    private void addDeleteUserTimeButton(LinearLayout row, final String t,
                                         final List<String> times, final java.util.Map<String, String> notes,
                                         final Runnable[] refreshTimes) {
        TextView del = mkSheetBtn(CommonLabels.delete());
        del.setTextColor(ui.col(R.color.danger));
        del.setBackgroundResource(R.drawable.btn_ghost);
        del.setOnClickListener(v -> {
            times.remove(t);
            notes.remove(t);
            refreshTimes[0].run();
        });
        row.addView(del);
    }

    private void addSelfTimeRows(LinearLayout box, Runnable[] refreshTimes) {
        // --- 它的（一次性）---
        TextView itHead = new TextView(act);
        itHead.setText(TimerText.selfHead());
        itHead.setTextColor(ui.col(R.color.muted));
        itHead.setTextSize(10.5f);
        itHead.setPadding(ui.dp(2), 0, 0, ui.dp(4));
        box.addView(itHead);

        List<AssistTimerStore.SelfAt> selfList = AssistTimerStore.selfList(act);
        if (selfList.isEmpty()) {
            TextView e = new TextView(act);
            e.setText(TimerText.selfEmpty());
            e.setTextColor(ui.col(R.color.faint));
            e.setTextSize(11.5f);
            e.setPadding(ui.dp(2), 0, 0, 0);
            box.addView(e);
        } else {
            java.text.SimpleDateFormat f =
                    new java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA);
            for (AssistTimerStore.SelfAt a : selfList) {
                addSelfTimeRow(box, a, f, refreshTimes);
            }
        }
    }

    private void addSelfTimeRow(LinearLayout box, AssistTimerStore.SelfAt a,
                                java.text.SimpleDateFormat f, final Runnable[] refreshTimes) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable rb = new GradientDrawable();
        rb.setColor(ui.col(R.color.bg));
        rb.setCornerRadius(ui.dp(10));
        rb.setStroke(ui.dp(1), ui.col(R.color.border));
        row.setBackground(rb);
        row.setPadding(ui.dp(10), ui.dp(8), ui.dp(8), ui.dp(8));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, 0, 0, ui.dp(5));
        row.setLayoutParams(rlp);

        row.addView(ownerTag(TimerText.ownerAssistant(), true));

        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView tv = new TextView(act);
        tv.setText("⏱ " + f.format(new java.util.Date(a.at)));
        tv.setTextColor(ui.col(R.color.text));
        tv.setTextSize(13.5f);
        tv.setTypeface(null, Typeface.BOLD);
        col.addView(tv);
        if (a.note != null && !a.note.trim().isEmpty()) {
            TextView nt = new TextView(act);
            nt.setText(a.note.trim());
            nt.setTextColor(ui.col(R.color.faint));
            nt.setTextSize(10.5f);
            col.addView(nt);
        }
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.setMarginStart(ui.dp(6));
        row.addView(col, clp);

        TextView rm = mkSheetBtn(TimerText.remove());
        rm.setTextColor(ui.col(R.color.danger));
        rm.setBackgroundResource(R.drawable.btn_ghost);
        rm.setOnClickListener(v -> {
            AssistTimerStore.removeSelf(act, a.id);
            AssistTimer.reschedule(act);
            ui.toast(TimerText.removed());
            refreshTimes[0].run();
        });
        row.addView(rm);
        box.addView(row);
    }

    Runnable buildJobsRefresher(final LinearLayout[] jobsBox) {
        final Runnable[] refreshJobs = new Runnable[1];
        refreshJobs[0] = () -> {
            if (jobsBox[0] == null) {
                return;
            }
            jobsBox[0].removeAllViews();
            fillJobs(jobsBox[0], refreshJobs);
        };
        return refreshJobs[0];
    }

    private void fillJobs(LinearLayout box, Runnable[] refreshJobs) {
        TextView jh = new TextView(act);
        jh.setText(TimerText.jobsHead());
        jh.setTextColor(ui.col(R.color.muted));
        jh.setTextSize(10.5f);
        jh.setPadding(ui.dp(2), 0, 0, ui.dp(4));
        box.addView(jh);

        List<JobInfo> jobs = host.timerJobs();
        if (jobs.isEmpty()) {
            TextView e = new TextView(act);
            e.setText(TimerText.jobsEmpty());
            e.setTextColor(ui.col(R.color.faint));
            e.setTextSize(11.5f);
            e.setPadding(ui.dp(2), 0, 0, 0);
            box.addView(e);
        } else {
            java.text.SimpleDateFormat jf =
                    new java.text.SimpleDateFormat("HH:mm", java.util.Locale.CHINA);
            for (final JobInfo j : jobs) {
                addJobRow(box, j, refreshJobs);
            }
        }
    }

    private void addJobRow(LinearLayout box, final JobInfo j, final Runnable[] refreshJobs) {
        LinearLayout row = newTimerRow();

        // 专属标签：只有两个字，塞得下（用户 2026-10-20：长标签会把文字挤掉）
        row.addView(ownerTag(TimerText.ownerJob(), false));

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.setMarginStart(ui.dp(6));
        row.addView(buildJobLabel(j), clp);

        addStopJobButton(row, j, refreshJobs);
        box.addView(row);
    }

    /** 第一行「🧩 谁 · 何时开工 / 已跑多久」，第二行状态 +（截到 40 字的）任务。 */
    private LinearLayout buildJobLabel(JobInfo j) {
        LinearLayout col = new LinearLayout(act);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView tv = new TextView(act);
        String who = j.who;
        long nowMs = System.currentTimeMillis();
        String when;
        if (j.dueAt > 0) {
            long leftMin = Math.max(0, (j.dueAt - nowMs + 59_999L) / 60_000L);
            when = TimerText.jobDue(leftMin);
        } else {
            when = TimerText.jobRunning(Math.max(0, (nowMs - j.startedAt) / 1000));
        }
        tv.setText(TimerText.jobLine(who, when));
        tv.setTextColor(ui.col(R.color.text));
        tv.setTextSize(13.5f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(tv);
        TextView st = new TextView(act);
        String brief = j.task == null ? "" : j.task.trim();
        if (brief.length() > 40) {
            brief = brief.substring(0, 40) + "…";
        }
        st.setText(j.state + (brief.isEmpty() ? "" : " · " + brief));
        st.setTextColor(ui.col(R.color.faint));
        st.setTextSize(10.5f);
        st.setMaxLines(2);
        st.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(st);
        return col;
    }

    /** 「撤掉」：叫停这个活儿并刷新列表；已经不在了就说明一下。 */
    private void addStopJobButton(LinearLayout row, final JobInfo j, final Runnable[] refreshJobs) {
        final String who = j.who;
        TextView rm = mkSheetBtn(TimerText.remove());
        rm.setTextColor(ui.col(R.color.danger));
        rm.setBackgroundResource(R.drawable.btn_ghost);
        rm.setOnClickListener(v -> {
            int n = host.stopTimerJob(who);
            ui.toast(n == 0 ? TimerText.jobGone() : TimerText.jobStopped(who));
            refreshJobs[0].run();
        });
        row.addView(rm);
    }

    /**
     * 归属标签：这条定时是谁建的。
     * 「用户」=你设的（重复触发，助手动不了）；「助手」=它自己排的（只响一次，可撤）。
     */
    private TextView ownerTag(String who, boolean isAssistant) {
        TextView t = new TextView(act);
        t.setText(who);
        t.setTextSize(9.5f);
        t.setTypeface(null, Typeface.BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(ui.dp(6), ui.dp(2), ui.dp(6), ui.dp(2));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ui.col(isAssistant ? R.color.accentSoft : R.color.surfaceInput));
        bg.setCornerRadius(ui.dp(999));
        bg.setStroke(ui.dp(1), ui.col(isAssistant ? R.color.accent : R.color.borderStrong));
        t.setBackground(bg);
        t.setTextColor(ui.col(isAssistant ? R.color.accent : R.color.muted));
        t.setSingleLine(true);
        return t;
    }

    private TextView mkSheetBtn(String text) {
        TextView b = new TextView(act);
        b.setText(text);
        b.setTextColor(ui.col(R.color.text));
        b.setTextSize(12);
        b.setBackgroundResource(R.drawable.btn_secondary);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setEllipsize(TextUtils.TruncateAt.END);
        b.setPadding(ui.dp(10), ui.dp(6), ui.dp(10), ui.dp(6));
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        return b;
    }
}