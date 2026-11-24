package com.linyuan.app.ui;

import android.app.Dialog;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.data.AppDatabase;

/**
 * 「普通任务」编辑器（新建/编辑）的控件装配（L-010 从 TaskPanel 外提）。
 *
 * <p>只搭界面与取值；保存、调度与窗口参数仍走 {@link TaskPanel}。
 */
final class TaskEditorViews {

    private final TaskPanel p;

    private TaskEditorViews(TaskPanel p) { this.p = p; }

    static void show(TaskPanel p, final AppDatabase.ScheduledTask existing) {
        new TaskEditorViews(p).open(existing);
    }

    private void open(final AppDatabase.ScheduledTask existing) {
        final boolean isNew = existing == null;
        final android.app.Dialog dlg = new android.app.Dialog(p);
        LinearLayout root = buildTaskEditorRoot();
        LinearLayout form = addTaskEditorForm(root);

        final EditText titleEt = p.host.field(form, com.linyuan.app.core.TaskFormText.taskTitleLabel(),
                isNew ? "" : existing.title, com.linyuan.app.core.TaskFormText.taskTitleHint());
        final EditText promptEt = p.host.field(form, com.linyuan.app.core.TaskFormText.taskPromptLabel(),
                isNew ? "" : existing.prompt, com.linyuan.app.core.TaskFormText.taskPromptHint());
        promptEt.setMinLines(3);
        promptEt.setGravity(Gravity.TOP);

        final int[] type = {isNew ? 1 : existing.scheduleType};
        addTaskFrequencyRow(form, type);

        final EditText[] hm = addTaskHourMinFields(form, isNew, existing);
        final EditText hourEt = hm[0];
        final EditText minEt = hm[1];

        final int[] dow = addTaskWeekdayRow(form, isNew, existing);

        final EditText delayEt = addTaskDelayField(form, isNew, existing);

        final android.widget.Switch[] switches = addSwitches(p, form, isNew, existing);

        final String[] taskModel = {isNew ? "" : (existing.model == null ? "" : existing.model)};
        final String[] taskBase = {isNew ? "" : (existing.baseUrl == null ? "" : existing.baseUrl)};
        final String[] taskKey = {isNew ? "" : (existing.apiKey == null ? "" : existing.apiKey)};
        final int[] taskThink = {isNew ? -1 : existing.thinkLevel};

        addTaskModelRow(form, taskModel, taskBase, taskKey);
        addTaskThinkRow(form, taskThink);

        Button[] btns = addTaskEditorButtons(root, isNew);
        final Button cancel = btns[0];
        final Button ok = btns[1];

        dlg.setContentView(root);
        p.applyDialogWindow(dlg, 0.86f);
        dlg.show();

        cancel.setOnClickListener(v -> { dlg.dismiss(); p.showTaskManager(); });
        ok.setOnClickListener(v -> p.saveScheduledTask(isNew, existing, titleEt, promptEt, type, hourEt,
                minEt, delayEt, dow, switches[0], switches[1], taskModel, taskBase, taskKey, taskThink));
    }

    private LinearLayout buildTaskEditorRoot() {
        LinearLayout root = new LinearLayout(p);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable ebg = new GradientDrawable();
        ebg.setColor(p.host.col(R.color.surface));
        ebg.setCornerRadius(p.host.dp(20));
        ebg.setStroke(p.host.dp(1), p.host.col(R.color.border));
        root.setBackground(ebg);
        root.setPadding(p.host.dp(16), p.host.dp(16), p.host.dp(16), p.host.dp(12));
        return root;
    }

    private LinearLayout addTaskEditorForm(LinearLayout root) {
        ScrollView sv = new ScrollView(p);
        LinearLayout form = new LinearLayout(p);
        form.setOrientation(LinearLayout.VERTICAL);
        sv.addView(form);
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return form;
    }

    private void addTaskFrequencyRow(LinearLayout form, final int[] type) {
        final TextView typeBtn = new TextView(p);
        final Runnable refreshType = () ->
                typeBtn.setText(com.linyuan.app.core.TaskScheduleText.frequencyButton(type[0]));
        p.addFrequencyRow(form, typeBtn, type, refreshType);
    }

    /** 小时 / 分钟两个输入框；编辑已有定时任务时用 timeMillis 的时、分做初值。 */
    private EditText[] addTaskHourMinFields(LinearLayout form, boolean isNew,
                                            AppDatabase.ScheduledTask existing) {
        int initHour = 8, initMin = 0;
        if (!isNew && existing.scheduleType != 0) {
            initHour = (int) (existing.timeMillis / 60);
            initMin = (int) (existing.timeMillis % 60);
        }
        final EditText hourEt = p.host.field(form, com.linyuan.app.core.TaskScheduleText.hourLabel(),
                String.valueOf(initHour), com.linyuan.app.core.TaskScheduleText.hourExample());
        final EditText minEt = p.host.field(form, com.linyuan.app.core.TaskScheduleText.minuteLabel(),
                String.valueOf(initMin), com.linyuan.app.core.TaskScheduleText.minuteExample());
        return new EditText[]{hourEt, minEt};
    }

    private int[] addTaskWeekdayRow(LinearLayout form, boolean isNew,
                                    AppDatabase.ScheduledTask existing) {
        int initDow = (!isNew && existing.scheduleType == 2) ? existing.dayOfWeek : 1;
        final int[] dow = {initDow};
        final TextView dowBtn = new TextView(p);
        String[] wdNames = com.linyuan.app.core.TaskScheduleText.weekdayNames();
        final Runnable refreshDow = () ->
                dowBtn.setText(com.linyuan.app.core.TaskScheduleText.weekdayButton(dow[0]));
        p.addWeekdayRow(form, dowBtn, wdNames, dow, refreshDow);
        return dow;
    }

    /** 「只执行一次」的延时（分钟）：编辑时按剩余时间回填，至少 1 分钟。 */
    private EditText addTaskDelayField(LinearLayout form, boolean isNew,
                                       AppDatabase.ScheduledTask existing) {
        int initDelay = 10;
        if (!isNew && existing.scheduleType == 0 && existing.timeMillis > 0) {
            long remainMin = (existing.timeMillis - System.currentTimeMillis()) / 60000L;
            initDelay = (int) Math.max(1L, remainMin);
        }
        return p.host.field(form, com.linyuan.app.core.TaskScheduleText.delayLabel(),
                String.valueOf(initDelay), com.linyuan.app.core.TaskScheduleText.delayExample());
    }

    private void addTaskModelRow(LinearLayout form, final String[] taskModel,
                                 final String[] taskBase, final String[] taskKey) {
        final TextView modelBtn = new TextView(p);
        final Runnable refreshModel = () -> {
            String show = (taskModel[0] == null || taskModel[0].isEmpty())
                    ? com.linyuan.app.core.TaskFormText.followGlobal() : taskModel[0];
            modelBtn.setText(com.linyuan.app.core.TaskFormText.modelButton(show));
        };
        p.addTaskModelPickerRow(form, modelBtn, taskModel, taskBase, taskKey, refreshModel);
    }

    private void addTaskThinkRow(LinearLayout form, final int[] taskThink) {
        final TextView thinkBtn = new TextView(p);
        final Runnable refreshThink = () -> {
            String show = taskThink[0] < 0 ? com.linyuan.app.core.TaskFormText.followGlobal()
                    : ReasoningNegotiator.levelName(taskThink[0]);
            thinkBtn.setText(com.linyuan.app.core.TaskFormText.thinkButton(show));
        };
        p.autoReplyEditor.addThinkPickerRow(form, thinkBtn, taskThink, refreshThink);
    }

    /** 底部「取消 / 创建(保存)」一行，返回 {取消, 确认}；点击事件由调用方接线。 */
    private Button[] addTaskEditorButtons(LinearLayout root, boolean isNew) {
        LinearLayout row = new LinearLayout(p);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, p.host.dp(14), 0, 0);
        row.setLayoutParams(rlp);
        Button cancel = p.host.ghostBtn(CommonLabels.cancel());
        Button ok = p.host.primaryBtn(isNew ? CommonLabels.create() : CommonLabels.save(), p.host.col(R.color.onAccent));
        row.addView(cancel);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.setMarginStart(p.host.dp(8));
        row.addView(ok, olp);
        root.addView(row);
        return new Button[]{cancel, ok};
    }

    static android.widget.Switch[] addSwitches(TaskPanel p, LinearLayout form, boolean isNew,
                                                    AppDatabase.ScheduledTask existing) {
        android.widget.Switch importantSw = new android.widget.Switch(p);
        importantSw.setText(com.linyuan.app.core.TaskFormText.importantOnlySwitch());
        importantSw.setTextColor(p.host.col(R.color.text));
        importantSw.setTextSize(12);
        importantSw.setChecked(!isNew && existing.onlyIfImportant);
        LinearLayout.LayoutParams swlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        swlp.setMargins(0, p.host.dp(12), 0, 0);
        form.addView(importantSw, swlp);

        android.widget.Switch notifySw = new android.widget.Switch(p);
        notifySw.setText(com.linyuan.app.core.TaskFormText.notifySwitch());
        notifySw.setTextColor(p.host.col(R.color.text));
        notifySw.setTextSize(12);
        notifySw.setChecked(isNew || existing.notify);
        form.addView(notifySw);

        return new android.widget.Switch[]{importantSw, notifySw};
    }
}
