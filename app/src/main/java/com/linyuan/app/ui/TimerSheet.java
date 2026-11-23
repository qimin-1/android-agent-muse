package com.linyuan.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.assistant.AssistTimer;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.data.AssistTimerStore;

import java.util.ArrayList;
import java.util.List;

/** 助手「定时」面板：时间点、重复日、一次性活儿和失败记录。 */
public class TimerSheet {

    public static final class JobInfo {
        public String who;
        public String task;
        public String state;
        public long startedAt;
        public long dueAt;
    }

    public interface Host {
        UiHost ui();

        SharedPreferences prefs();

        List<String> mainGrantedTools();

        void saveGrantedTools(List<String> sel);

        List<String> defaults();

        List<JobInfo> timerJobs();

        int stopTimerJob(String who);
    }

    private final Activity act;
    private final Host host;
    private final UiHost ui;

    public TimerSheet(Activity act, Host host) {
        this.act = act;
        this.host = host;
        this.ui = host.ui();
    }

    public void show(final Runnable onSaved) {
        final Dialog d = new Dialog(act);
        LinearLayout root = buildRootShell();
        final LinearLayout body = buildScrollBody(root);

        // ---- 暂存区（保存才落盘） ----
        final boolean[] on = {AssistTimerStore.enabled(act)};
        final List<String> times = new ArrayList<>(AssistTimerStore.times(act));
        final String[] days = {AssistTimerStore.daysRaw(act) == null ? "" : AssistTimerStore.daysRaw(act)};
        // 用户给每个时间点写的「任务内容」（到点让助手干什么）。跟 times 平行，保存时一起落盘。
        final java.util.Map<String, String> notes =
                new java.util.LinkedHashMap<>(AssistTimerStore.notesMap(act));

        // ===== 1) 总开关 =====
        final android.widget.Switch sw = buildMasterSwitch(body, on);

        // ===== 2) 触发时间：我的 + 它的，统一列表，各带标签 =====
        final LinearLayout[] timesBox = new LinearLayout[1];
        final Runnable[] refreshTimes = new Runnable[1];
        refreshTimes[0] = buildTimesRefresher(timesBox, times, notes);

        // ===== 2.5) 子智能体的活儿（用户 2026-10-20 定）=====
        // 背景：那天 22:44 用户看到手机自己在跑，以为"取消了"，其实他撤掉的是唤醒定时，
        // 而真正在跑的是 `call_subagent(delay_minutes=…)` 派出去的活儿 —— 它只在内存里，
        // 面板上看不见、也撤不掉。这一节就是把它们摊出来：看得见 + 撤得掉。
        final LinearLayout[] jobsBox = new LinearLayout[1];
        final Runnable[] refreshJobs = new Runnable[1];
        refreshJobs[0] = buildJobsRefresher(jobsBox);

        // ===== 3) 重复 =====
        final LinearLayout[] daysBox = new LinearLayout[1];
        final Runnable[] refreshDays = new Runnable[1];
        refreshDays[0] = buildDaysRefresher(days, daysBox);

        // ===== 4) 失败记录 =====
        LinearLayout failBox = buildFailSection(onSaved, d);

        mountBox(body, timesBox, refreshTimes[0]);

        mountSpacedBox(body, jobsBox, refreshJobs[0]);
        mountSpacedBox(body, daysBox, refreshDays[0]);
        mountFailBox(body, failBox);

        // ===== 底部：取消 / 保存 =====
        buildButtonRow(root, d, sw, times, notes, days, onSaved);

        applyAndShow(d, root);
    }

    /** 无上边距的区块：挂进 body 后立即填充。 */
    private void mountBox(LinearLayout body, final LinearLayout[] slot, Runnable refresh) {
        body.addView(slot[0] = new LinearLayout(act));
        slot[0].setOrientation(LinearLayout.VERTICAL);
        refresh.run();
    }

    /** 上方 12dp 的区块：先定布局参数再填充，保持与总开关的间距。 */
    private void mountSpacedBox(LinearLayout body, final LinearLayout[] slot, Runnable refresh) {
        body.addView(slot[0] = new LinearLayout(act));
        slot[0].setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, ui.dp(12), 0, 0);
        slot[0].setLayoutParams(lp);
        refresh.run();
    }

    /** 失败记录区块：自身已是成品视图，只补上边距再挂。 */
    private void mountFailBox(LinearLayout body, LinearLayout failBox) {
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.setMargins(0, ui.dp(12), 0, 0);
        failBox.setLayoutParams(flp);
        body.addView(failBox);
    }

    private LinearLayout buildRootShell() {
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ui.col(R.color.surface));
        bg.setCornerRadius(ui.dp(18));
        bg.setStroke(ui.dp(1), ui.col(R.color.border));
        root.setBackground(bg);
        root.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(10));

        TextView title = new TextView(act);
        title.setText(TimerText.title());
        title.setTextColor(ui.col(R.color.text));
        title.setTextSize(15);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);

        TextView hint = new TextView(act);
        hint.setText(TimerText.hint());
        hint.setTextColor(ui.col(R.color.muted));
        hint.setTextSize(11);
        hint.setPadding(0, ui.dp(3), 0, ui.dp(2));
        root.addView(hint);
        return root;
    }

    private LinearLayout buildScrollBody(LinearLayout root) {
        MaxHeightScrollView sc = new MaxHeightScrollView(act);
        sc.setMaxHeightPx((int) (act.getResources().getDisplayMetrics().heightPixels * 0.52f));
        final LinearLayout body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        sc.addView(body, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sc, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return body;
    }

    private android.widget.Switch buildMasterSwitch(LinearLayout body, final boolean[] on) {
        LinearLayout swRow = new LinearLayout(act);
        swRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams swlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        swlp.setMargins(0, ui.dp(10), 0, 0);
        swRow.setLayoutParams(swlp);
        GradientDrawable swBg = new GradientDrawable();
        swBg.setColor(ui.col(R.color.bg));
        swBg.setCornerRadius(ui.dp(12));
        swBg.setStroke(ui.dp(1), ui.col(R.color.border));
        swRow.setBackground(swBg);
        swRow.setPadding(ui.dp(12), ui.dp(8), ui.dp(8), ui.dp(8));

        TextView swLabel = new TextView(act);
        swLabel.setText(TimerText.masterLabel());
        swLabel.setTextColor(ui.col(R.color.text));
        swLabel.setTextSize(13.5f);
        swLabel.setTypeface(null, Typeface.BOLD);
        swRow.addView(swLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final android.widget.Switch sw = new android.widget.Switch(act);
        sw.setChecked(on[0]);
        swRow.addView(sw);
        body.addView(swRow);
        return sw;
    }

    private Runnable buildTimesRefresher(final LinearLayout[] timesBox, final List<String> times,
                                        final java.util.Map<String, String> notes) {
        final Runnable[] refreshTimes = new Runnable[1];
        refreshTimes[0] = () -> {
            if (timesBox[0] == null) return;
            timesBox[0].removeAllViews();
            timesBox[0].addView(sectionTitle(TimerText.sectionTriggerTimes()));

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
        add.setOnClickListener(v -> editUserTimeEntry("", "", (tm, note) -> {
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
            nt.setEllipsize(android.text.TextUtils.TruncateAt.END);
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
        edit.setOnClickListener(v -> editUserTimeEntry(t, note, (newTm, newNote) -> {
            times.remove(t);
            notes.remove(t);
            String nt = AssistTimerStore.norm(newTm);
            if (!times.contains(nt)) times.add(nt);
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

    private Runnable buildJobsRefresher(final LinearLayout[] jobsBox) {
        final Runnable[] refreshJobs = new Runnable[1];
        refreshJobs[0] = () -> {
            if (jobsBox[0] == null) return;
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
        tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(tv);
        TextView st = new TextView(act);
        String brief = j.task == null ? "" : j.task.trim();
        if (brief.length() > 40) brief = brief.substring(0, 40) + "…";
        st.setText(j.state + (brief.isEmpty() ? "" : " · " + brief));
        st.setTextColor(ui.col(R.color.faint));
        st.setTextSize(10.5f);
        st.setMaxLines(2);
        st.setEllipsize(android.text.TextUtils.TruncateAt.END);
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

    private Runnable buildDaysRefresher(final String[] days, final LinearLayout[] daysBox) {
        final Runnable[] refreshDays = new Runnable[1];
        refreshDays[0] = () -> {
            if (daysBox[0] == null) return;
            daysBox[0].removeAllViews();
            fillDays(daysBox[0], days, refreshDays);
        };
        return refreshDays[0];
    }

    private void fillDays(LinearLayout box, String[] days, Runnable[] refreshDays) {
        box.addView(sectionTitle(TimerText.sectionRepeat()));

        final boolean everyDay = days[0].trim().isEmpty();

        addDayToggleRow(box, days, everyDay, refreshDays);

        if (!everyDay) {
            addDayChips(box, days, refreshDays);
        }
    }

    private void addDayToggleRow(LinearLayout box, final String[] days, final boolean everyDay,
                                final Runnable[] refreshDays) {
        LinearLayout two = new LinearLayout(act);
        two.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.setMargins(0, 0, 0, ui.dp(6));
        two.setLayoutParams(tlp);

        TextView bEvery = mkSheetBtn(TimerText.everyDay());
        TextView bPick = mkSheetBtn(TimerText.pickDays());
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

    private void addDayChips(LinearLayout box, final String[] days, final Runnable[] refreshDays) {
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

    private LinearLayout buildFailSection(final Runnable onSaved, final Dialog d) {
        LinearLayout failBox = new LinearLayout(act);
        failBox.setOrientation(LinearLayout.VERTICAL);
        failBox.addView(sectionTitle(TimerText.sectionFails()));
        List<AssistTimerStore.FailRec> fails = AssistTimerStore.failLog(act);
        if (fails.isEmpty()) {
            TextView e = new TextView(act);
            e.setText(TimerText.failsEmpty());
            e.setTextColor(ui.col(R.color.faint));
            e.setTextSize(11.5f);
            e.setPadding(ui.dp(2), ui.dp(2), 0, 0);
            failBox.addView(e);
        } else {
            java.text.SimpleDateFormat f =
                    new java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA);
            for (AssistTimerStore.FailRec fr : fails) {
                TextView tv = new TextView(act);
                tv.setText("✕ " + f.format(new java.util.Date(fr.at)) + "  " + fr.reason);
                tv.setTextColor(ui.col(R.color.danger));
                tv.setTextSize(11f);
                tv.setPadding(ui.dp(2), ui.dp(2), 0, ui.dp(2));
                failBox.addView(tv);
            }
            TextView clr = mkSheetBtn(TimerText.clearFails());
            LinearLayout.LayoutParams clp2 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp2.setMargins(0, ui.dp(4), 0, 0);
            clr.setLayoutParams(clp2);
            clr.setOnClickListener(v -> {
                AssistTimerStore.clearFailLog(act);
                if (onSaved != null) onSaved.run();
                d.dismiss();
            });
            failBox.addView(clr);
        }
        return failBox;
    }

    private void buildButtonRow(LinearLayout root, final Dialog d, final android.widget.Switch sw,
                               final List<String> times, final java.util.Map<String, String> notes,
                               final String[] days, final Runnable onSaved) {
        LinearLayout btnRow = new LinearLayout(act);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.setMargins(0, ui.dp(12), 0, 0);
        btnRow.setLayoutParams(blp);

        TextView cancel = mkSheetBtn(CommonLabels.cancel());
        cancel.setTextColor(ui.col(R.color.muted));
        cancel.setBackgroundResource(R.drawable.btn_ghost);
        cancel.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        cancel.setOnClickListener(v -> d.dismiss());

        TextView save = mkSheetBtn(CommonLabels.save());
        save.setTextColor(ui.col(R.color.onAccent));
        save.setTypeface(null, Typeface.BOLD);
        save.setBackgroundResource(R.drawable.btn_primary);
        LinearLayout.LayoutParams slp3 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        slp3.setMarginStart(ui.dp(8));
        save.setLayoutParams(slp3);
        save.setOnClickListener(v -> {
            boolean want = sw.isChecked();
            AssistTimerStore.setEnabled(act, want);
            AssistTimerStore.setTimes(act, times);
            AssistTimerStore.saveNotes(act, times, notes);
            AssistTimerStore.setDays(act, days[0]);
            AssistTimerStore.clearFailUnseen(act);
            AssistTimer.reschedule(act);
            ui.toast(TimerText.savedToast(want));
            if (onSaved != null) onSaved.run();
            d.dismiss();
        });
        btnRow.addView(cancel);
        btnRow.addView(save);
        root.addView(btnRow);
    }

    private void applyAndShow(final Dialog d, LinearLayout root) {
        d.setContentView(root);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = d.getWindow().getAttributes();
            lp.width = ui.dialogWidthPx(0.92F);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            d.getWindow().setAttributes(lp);
        }
        d.show();
    }

    private TextView sectionTitle(String text) {
        TextView h = new TextView(act);
        h.setText(text);
        h.setTextColor(ui.col(R.color.accent));
        h.setTextSize(11.5f);
        h.setTypeface(null, Typeface.BOLD);
        h.setPadding(ui.dp(2), ui.dp(10), 0, ui.dp(5));
        return h;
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

    private static String currentIsoDow() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        return String.valueOf((c.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7 + 1);
    }

    /**
     * 选时间：像系统闹钟那样两个滚轮直接滑（小时 + 分钟），滑完点「确定」。
     *
     * <p>为什么不用两步列表选择器：用户明确要求"像手机系统里面的那种定时闹钟一样，
     * 直接滑动就可以了，滑动多少时间多少分钟，然后点击创建一个就可以了。
     * 把所有的时间节点做成两个窗口去选择"。
     *
     * <p>为什么不用系统 {@link android.widget.NumberPicker}：它上下两行是画在画布上的、
     * 颜色字号在私有字段里，反射改在 ColorOS 上实测"只看得见中间一行，一滑动整片空白"
     * （用户 2026-10-13 反馈）。改用自绘的 {@link WheelView}：三行全部自己画。
     *
     * <p>分钟 **00–59 自由选**（用户 2026-10-13 澄清：5 分钟是**助手自己创建**时的节流，
     * 不是选择器的档位限制）。
     */
    /**
     * 添加 / 编辑用户时间点：选时间 + 写「到点让助手干什么」（可留空）。
     * isNew 时 initTime 传 ""。
     */
    private void editUserTimeEntry(String initTime, String initNote,
                                   final java.util.function.BiConsumer<String, String> onDone) {
        final Dialog d = new Dialog(act);
        LinearLayout root = buildTimeEntryShell();
        addTimeEntryTitle(root, initTime);

        final String[] cur = {initTime == null ? "" : initTime};
        TextView timeBtn = addTimeButton(root, cur);
        addTimeNoteLabel(root);
        final android.widget.EditText contentEt = addTimeNoteField(root, initNote);

        addTimeEntryButtons(root, d, cur, contentEt, onDone);

        d.setContentView(root);
        applyTimeEntryWindow(d);
        d.show();
    }

    private LinearLayout buildTimeEntryShell() {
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

    private void addTimeEntryTitle(LinearLayout root, String initTime) {
        TextView title = new TextView(act);
        title.setText(initTime == null || initTime.isEmpty() ? TimerText.timeEntryAdd() : TimerText.timeEntryEdit());
        title.setTextColor(ui.col(R.color.text));
        title.setTextSize(15);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);
    }

    private TextView addTimeButton(LinearLayout root, final String[] cur) {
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
        timeBtn.setOnClickListener(v -> pickTime(t -> { cur[0] = AssistTimerStore.norm(t); refreshTime.run(); }));
        root.addView(timeBtn);
        return timeBtn;
    }

    private void addTimeNoteLabel(LinearLayout root) {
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

    private android.widget.EditText addTimeNoteField(LinearLayout root, String initNote) {
        android.widget.EditText contentEt = new android.widget.EditText(act);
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

    private void addTimeEntryButtons(final LinearLayout root, final Dialog d, final String[] cur,
                                    final android.widget.EditText contentEt,
                                    final java.util.function.BiConsumer<String, String> onDone) {
        LinearLayout btnRow = new LinearLayout(act);
        btnRow.setGravity(Gravity.END);
        LinearLayout.LayoutParams brlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brlp.setMargins(0, ui.dp(12), 0, 0);
        btnRow.setLayoutParams(brlp);

        TextView cancel = mkSheetBtn(CommonLabels.cancel());
        cancel.setTextColor(ui.col(R.color.muted));
        cancel.setBackgroundResource(R.drawable.btn_ghost);
        cancel.setOnClickListener(v -> d.dismiss());

        TextView ok = mkSheetBtn(CommonLabels.confirm());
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

    private void applyTimeEntryWindow(final Dialog d) {
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            WindowManager.LayoutParams lp = d.getWindow().getAttributes();
            lp.width = ui.dialogWidthPx(0.86F);
            d.getWindow().setAttributes(lp);
        }
    }

    private void pickTime(final java.util.function.Consumer<String> onPicked) {
        pickTime(onPicked, 0, 0);
    }

    private void pickTime(final java.util.function.Consumer<String> onPicked, int initH, int initM) {
        final Dialog d = new Dialog(act);
        LinearLayout root = buildTimePickerRoot();

        // ---- 两个自绘滚轮（上/中/下三行都画）----
        WheelView[] picks = addWheelPickers(root, initH, initM);
        final WheelView hourPick = picks[0];
        final WheelView minPick = picks[1];

        // ---- 底部按钮（跟 App 其它弹窗同一套样式）----
        addTimeFooterButtons(root, d, hourPick, minPick, onPicked);

        d.setContentView(root);
        applyTimePickerWindow(d);
        d.show();
    }

    private LinearLayout buildTimePickerRoot() {
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ui.col(R.color.surface));
        bg.setCornerRadius(ui.dp(18));
        bg.setStroke(ui.dp(1), ui.col(R.color.border));
        root.setBackground(bg);
        root.setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(12));

        TextView title = new TextView(act);
        title.setText(TimerText.pickTimeTitle());
        title.setTextColor(ui.col(R.color.text));
        title.setTextSize(15);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);
        return root;
    }

    /** 加滚轮 + 预览行 + 提示，返回 {时, 分} 两个滚轮供按钮读值。 */
    private WheelView[] addWheelPickers(LinearLayout root, int initH, int initM) {
        LinearLayout wheels = buildWheelRow();

        // 预览行：随滚轮实时更新（"当前是几点了"一眼可见）
        TextView preview = buildWheelPreview();

        final WheelView hourPick = new WheelView(act);
        final WheelView minPick = new WheelView(act);
        for (WheelView w : new WheelView[]{hourPick, minPick}) {
            w.applyColors(ui.col(R.color.text), ui.col(R.color.accent),
                    ui.col(R.color.accentSoft), ui.col(R.color.border), ui.col(R.color.surface));
        }
        String[] hours = new String[24];
        for (int i = 0; i < 24; i++) hours[i] = TimerText.hourLabel(i);
        String[] mins = new String[60];
        for (int i = 0; i < 60; i++) mins[i] = TimerText.minuteLabel(i);

        final Runnable refreshPreview = buildWheelPreviewRefresher(preview, hourPick, minPick);
        hourPick.setUp(hours, Math.max(0, Math.min(23, initH)), refreshPreview);
        minPick.setUp(mins, Math.max(0, Math.min(59, initM)), refreshPreview);
        refreshPreview.run();

        addWheelColumn(wheels, hourPick, 0);
        addWheelColumn(wheels, minPick, ui.dp(10));
        root.addView(wheels);

        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.setMargins(0, ui.dp(6), 0, 0);
        root.addView(preview, plp);

        addWheelTip(root);
        return new WheelView[]{hourPick, minPick};
    }

    /** 两轮并排的容器：水平居中、上 12dp 下 4dp。 */
    private LinearLayout buildWheelRow() {
        LinearLayout wheels = new LinearLayout(act);
        wheels.setOrientation(LinearLayout.HORIZONTAL);
        wheels.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.setMargins(0, ui.dp(12), 0, ui.dp(4));
        wheels.setLayoutParams(wlp);
        return wheels;
    }

    /** 22sp 加粗 accent 色的预览文字（内容由 refresher 填）。 */
    private TextView buildWheelPreview() {
        TextView preview = new TextView(act);
        preview.setTextSize(22);
        preview.setTypeface(null, Typeface.BOLD);
        preview.setTextColor(ui.col(R.color.accent));
        preview.setGravity(Gravity.CENTER);
        return preview;
    }

    /** 滚轮一动就把预览刷成「时:分」。 */
    private Runnable buildWheelPreviewRefresher(TextView preview, WheelView hourPick, WheelView minPick) {
        return () -> preview.setText(
                String.format(java.util.Locale.ROOT, "%02d:%02d",
                        hourPick.getIndex(), minPick.getIndex()));
    }

    /** 两个滚轮各占一半宽度；第二个用 marginStartPx 与第一个隔开。 */
    private void addWheelColumn(LinearLayout wheels, WheelView w, int marginStartPx) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginStart(marginStartPx);
        w.setLayoutParams(lp);
        wheels.addView(w);
    }

    /** 底部一行「上下滑动选择」提示。 */
    private void addWheelTip(LinearLayout root) {
        TextView tip = new TextView(act);
        tip.setText(TimerText.wheelTip());
        tip.setTextColor(ui.col(R.color.faint));
        tip.setTextSize(11);
        tip.setGravity(Gravity.CENTER);
        root.addView(tip);
    }

    private void addTimeFooterButtons(LinearLayout root, final Dialog d,
                                      final WheelView hourPick, final WheelView minPick,
                                      final java.util.function.Consumer<String> onPicked) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, ui.dp(14), 0, 0);
        row.setLayoutParams(rlp);

        TextView cancel = mkSheetBtn(CommonLabels.cancel());
        cancel.setTextColor(ui.col(R.color.muted));
        cancel.setBackgroundResource(R.drawable.btn_ghost);
        cancel.setOnClickListener(v -> d.dismiss());
        row.addView(cancel);

        TextView ok = mkSheetBtn(CommonLabels.confirm());
        ok.setTextColor(ui.col(R.color.onAccent));
        ok.setTypeface(null, Typeface.BOLD);
        ok.setBackgroundResource(R.drawable.btn_primary);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.setMarginStart(ui.dp(8));
        ok.setOnClickListener(v -> {
            int h = hourPick.getIndex();
            int m = minPick.getIndex();
            d.dismiss();
            onPicked.accept(String.format(java.util.Locale.ROOT, "%02d:%02d", h, m));
        });
        row.addView(ok, olp);
        root.addView(row);
    }

    private void applyTimePickerWindow(Dialog d) {
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = d.getWindow().getAttributes();
            lp.width = ui.dialogWidthPx(0.86F);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            d.getWindow().setAttributes(lp);
        }
    }

    private TextView mkSheetBtn(String text) {
        TextView b = new TextView(act);
        b.setText(text);
        b.setTextColor(ui.col(R.color.text));
        b.setTextSize(12);
        b.setBackgroundResource(R.drawable.btn_secondary);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setEllipsize(android.text.TextUtils.TruncateAt.END);
        b.setPadding(ui.dp(10), ui.dp(6), ui.dp(10), ui.dp(6));
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        return b;
    }
}
