package com.linyuan.app.ui;

import android.app.Activity;
import android.content.ContextWrapper;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.core.TaskScheduler;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.groupchat.AutoReply;
import com.linyuan.app.groupchat.AutoReplyRule;

import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/** 定时任务与微信自动回复：任务列表、两种编辑器、权限提示。 */
public class TaskPanel extends ContextWrapper {

    public interface Host extends UiHost {
        AppDatabase db();

        long currentConversationId();

        Button primaryBtn(String text, int textColor);

        Button ghostBtn(String text);

        Button smallButton(String text);

        EditText field(LinearLayout parent, String label, String value, String hint);

        void showStyledListPicker(View anchor, String title, String[] items, String[] subs,
                                  int currentIndex, IntConsumer onPick);

        void showTaskModelPicker(String[] modelOut, String[] baseOut, String[] keyOut,
                                 Runnable onDone);
    }

    private final Activity act;
    final Host host;
    final AutoReplyEditor autoReplyEditor;
    private final TaskCardViews cardViews;

    public TaskPanel(Activity act, Host host) {
        super(act);
        this.act = act;
        this.host = host;
        this.autoReplyEditor = new AutoReplyEditor(this, makeEditorHost());
        this.cardViews = new TaskCardViews(this);
    }

    Activity activity() {
        return act;
    }

    private AutoReplyEditor.Host makeEditorHost() {
        return new AutoReplyEditor.Host() {
            @Override public int dp(int v) { return host.dp(v); }
            @Override public int col(int res) { return host.col(res); }
            @Override public void toast(String s) { host.toast(s); }
            @Override public void showStyledConfirm(String title, String message, String ok,
                                                    boolean danger, Runnable onOk) {
                host.showStyledConfirm(title, message, ok, danger, onOk);
            }
            @Override public Button smallButton(String text) { return host.smallButton(text); }
            @Override public Button ghostBtn(String text) { return host.ghostBtn(text); }
            @Override public Button primaryBtn(String text, int textColor) {
                return host.primaryBtn(text, textColor);
            }
            @Override public EditText field(LinearLayout parent, String label, String value, String hint) {
                return host.field(parent, label, value, hint);
            }
            @Override public void showStyledListPicker(View anchor, String title, String[] items,
                                                       String[] subs, int currentIndex, IntConsumer onPick) {
                host.showStyledListPicker(anchor, title, items, subs, currentIndex, onPick);
            }
            @Override public void showTaskModelPicker(String[] mo, String[] bo, String[] ko, Runnable onDone) {
                host.showTaskModelPicker(mo, bo, ko, onDone);
            }
            @Override public void openManager() { TaskPanel.this.showAutoReplyManager(); }
            @Override public void applyWindow(android.app.Dialog d, float h) {
                TaskPanel.this.applyDialogWindow(d, h);
            }
        };
    }

    public void showTaskManager() {
        final android.app.Dialog dlg = new android.app.Dialog(act);
        LinearLayout root = buildTaskManagerRoot();
        root.addView(buildTaskManagerNewLabel());

        addTypeRow(root, dlg, com.linyuan.app.core.TaskFormText.typeAutoReply(),
                "",
                () -> showAutoReplyManager());

        addTypeRow(root, dlg, com.linyuan.app.core.TaskFormText.typeScheduledTask(),
                "",
                () -> showNormalTaskEditor(null));

        root.addView(buildTaskManagerHint());

        List<AutoReplyRule> rules = AutoReplyRule.list(this, false);
        List<AppDatabase.ScheduledTask> tasks = host.db().listScheduledTasks(false);
        if (rules.isEmpty() && tasks.isEmpty()) {
            this.showEmptyTaskManager(dlg, root);
            return;
        }

        addTaskManagerList(root, dlg, rules, tasks);

        Button close = addTaskManagerCloseRow(root);
        dlg.setContentView(root);
            this.applyDialogWindow(dlg, 0f);
        close.setOnClickListener(v -> dlg.dismiss());
        dlg.show();
    }

    /** 总览外壳：竖排、20dp 圆角、1dp 描边、16/16/16/12 内边距。 */
    private LinearLayout buildTaskManagerRoot() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable mbg = new GradientDrawable();
        mbg.setColor(host.col(R.color.surface));
        mbg.setCornerRadius(host.dp(20));
        mbg.setStroke(host.dp(1), host.col(R.color.border));
        root.setBackground(mbg);
        root.setPadding(host.dp(16), host.dp(16), host.dp(16), host.dp(12));
        return root;
    }

    /** 「新建 / 管理」小标题。 */
    private TextView buildTaskManagerNewLabel() {
        TextView newLabel = new TextView(this);
        newLabel.setText(com.linyuan.app.core.AutoReplyText.newManageLabel());
        newLabel.setTextColor(host.col(R.color.muted));
        newLabel.setTextSize(11);
        newLabel.setPadding(0, host.dp(10), 0, 0);
        return newLabel;
    }

    /** 提示行占位（当前隐藏），保留给后续说明文案。 */
    private TextView buildTaskManagerHint() {
        TextView hint = new TextView(this);
        hint.setVisibility(android.view.View.GONE);
        hint.setTextColor(host.col(R.color.muted));
        hint.setTextSize(11);
        hint.setLineSpacing(host.dp(3), 1f);
        hint.setPadding(0, host.dp(10), 0, 0);
        return hint;
    }

    /** 可滚动列表：先时段卡（masterNote=true）再定时任务卡，日期格式 MM-dd HH:mm。 */
    private void addTaskManagerList(LinearLayout root, final android.app.Dialog dlg,
                                    List<AutoReplyRule> rules, List<AppDatabase.ScheduledTask> tasks) {
        ScrollView sv = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        slp.setMargins(0, host.dp(10), 0, 0);
        root.addView(sv, slp);

        java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("MM-dd HH:mm", Locale.CHINA);

        for (final AutoReplyRule r : rules) {
            this.addAutoReplyCard(list, dlg, r, true);
        }

        for (final AppDatabase.ScheduledTask t : tasks) {
            this.buildTaskCard(list, dlg, t, fmt);
        }
    }

    /** 右下「关闭」按钮行；按钮返回给调用方接 dismiss。 */
    private Button addTaskManagerCloseRow(LinearLayout root) {
        LinearLayout cRow = new LinearLayout(this);
        cRow.setGravity(Gravity.END);
        LinearLayout.LayoutParams crLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        crLp.setMargins(0, host.dp(6), 0, 0);
        Button cBtn = host.ghostBtn(CommonLabels.close());
        cRow.addView(cBtn);
        root.addView(cRow, crLp);
        return cBtn;
    }

    android.widget.Switch buildAutoReplyTopBar(LinearLayout root) {
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView ht = new TextView(this);
        ht.setText(com.linyuan.app.core.TaskFormText.defaultRuleName());
        ht.setTextColor(host.col(R.color.text));
        ht.setTextSize(16);
        ht.setTypeface(null, android.graphics.Typeface.BOLD);
        head.addView(ht, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final android.widget.Switch master = new android.widget.Switch(this);
        master.setChecked(AutoReply.enabled(this));
        head.addView(master);
        root.addView(head);
        return master;
    }

    void showAutoReplyManager() {
        this.cardViews.showAutoReplyManager();
    }

    /** 总开关：没权限时弹提示并回弹；开/关都要刷新权限提示行。 */
    void wireMasterSwitch(final android.widget.Switch master, final TextView perm) {
        autoReplyEditor.wireMasterSwitch(master, perm);
    }

    void refreshAutoReplyLastEvent(TextView tv) {
        autoReplyEditor.refreshLastEvent(tv);
    }

    void refreshAutoReplyPermHint(TextView tv) {
        autoReplyEditor.refreshPermHint(tv);
    }

    private void showAutoReplyPermissionPrompt() {
        autoReplyEditor.showPermissionPrompt();
    }

    
    
    void showAutoReplyEditor(final AutoReplyRule existing) {
        autoReplyEditor.showEditor(existing);
    }

    
    public void maybeShowBlockedNotice() {
        autoReplyEditor.maybeShowBlockedNotice();
    }

    String scheduleText(AppDatabase.ScheduledTask t) {
        return com.linyuan.app.core.TaskScheduleText.scheduleText(t.scheduleType, t.timeMillis, t.dayOfWeek);
    }

    void showTaskEditor(final AppDatabase.ScheduledTask existing) {

        showNormalTaskEditor(existing);
    }

    private void addTypeRow(LinearLayout parent, android.app.Dialog dlg,
                            String title, String desc, Runnable onPick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable rowBg = new GradientDrawable();
        rowBg.setColor(host.col(R.color.surfaceInput));
        rowBg.setCornerRadius(host.dp(12));
        rowBg.setStroke(host.dp(1), host.col(R.color.border));
        row.setBackground(rowBg);
        row.setPadding(host.dp(14), host.dp(12), host.dp(14), host.dp(12));

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(host.col(R.color.text));
        t.setTextSize(14);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        row.addView(t);

        TextView d = new TextView(this);
        d.setText(desc);
        d.setTextColor(host.col(R.color.muted));
        d.setTextSize(11);
        d.setLineSpacing(host.dp(2), 1.1f);
        d.setPadding(0, host.dp(4), 0, 0);
        row.addView(d);

        row.setOnClickListener(v -> {
            dlg.dismiss();
            onPick.run();
        });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, host.dp(10), 0, 0);
        parent.addView(row, rlp);
    }

    void addFrequencyRow(LinearLayout form, final TextView typeBtn, final int[] type,
                                 final Runnable refreshType) {
        refreshType.run();
        typeBtn.setTextColor(host.col(R.color.text));
        typeBtn.setTextSize(13);
        typeBtn.setBackgroundResource(R.drawable.bg_edit);
        typeBtn.setPadding(host.dp(12), host.dp(12), host.dp(12), host.dp(12));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.setMargins(0, host.dp(12), 0, 0);
        typeBtn.setOnClickListener(v -> host.showStyledListPicker(typeBtn,
                com.linyuan.app.core.TaskScheduleText.frequencyPickerTitle(),
                com.linyuan.app.core.TaskScheduleText.frequencyNames(), new String[]{"", "", ""},
                type[0], which -> { type[0] = which; refreshType.run(); }));
        form.addView(typeBtn, tlp);
    }

    void addWeekdayRow(LinearLayout form, final TextView dowBtn, String[] wdNames,
                               final int[] dow, final Runnable refreshDow) {
        refreshDow.run();
        dowBtn.setTextColor(host.col(R.color.text));
        dowBtn.setTextSize(13);
        dowBtn.setBackgroundResource(R.drawable.bg_edit);
        dowBtn.setPadding(host.dp(12), host.dp(12), host.dp(12), host.dp(12));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.setMargins(0, host.dp(10), 0, 0);
        dowBtn.setOnClickListener(v -> host.showStyledListPicker(dowBtn, com.linyuan.app.core.AutoReplyText.weekdayPickerTitle(),
                wdNames, new String[]{"", "", "", "", "", "", ""},
                dow[0] - 1, which -> { dow[0] = which + 1; refreshDow.run(); }));
        form.addView(dowBtn, dlp);
    }


    void addTaskModelPickerRow(LinearLayout form, final TextView modelBtn, final String[] taskModel,
                                       final String[] taskBase, final String[] taskKey, Runnable refreshModel) {
        refreshModel.run();
        modelBtn.setTextColor(host.col(R.color.text));
        modelBtn.setTextSize(13);
        modelBtn.setBackgroundResource(R.drawable.bg_edit);
        modelBtn.setPadding(host.dp(12), host.dp(12), host.dp(12), host.dp(12));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.setMargins(0, host.dp(12), 0, 0);
        modelBtn.setOnClickListener(v -> host.showTaskModelPicker(
                taskModel, taskBase, taskKey, refreshModel));
        form.addView(modelBtn, mlp);
    }

    void saveScheduledTask(boolean isNew, AppDatabase.ScheduledTask existing, EditText titleEt,
                                   EditText promptEt, int[] type, EditText hourEt, EditText minEt,
                                   EditText delayEt, int[] dow, android.widget.Switch importantSw,
                                   android.widget.Switch notifySw, String[] taskModel, String[] taskBase,
                                   String[] taskKey, int[] taskThink) {
        String title = titleEt.getText().toString().trim();
        String prompt = promptEt.getText().toString().trim();
        if (prompt.isEmpty()) { host.toast(com.linyuan.app.core.TaskFormText.promptRequired()); return; }
        if (title.isEmpty()) title = prompt.length() > 12 ? prompt.substring(0, 12) : prompt;
        int[] hm = parseTimeFields(hourEt, minEt, delayEt);
        int h = hm[0], m = hm[1], delay = hm[2];

        long timeMillis;
        if (type[0] == 0) {
            timeMillis = System.currentTimeMillis() + Math.max(1, delay) * 60_000L;
        } else {
            timeMillis = (long) h * 60 + m;
        }
        if (isNew) {
            createScheduledTask(title, prompt, type, timeMillis, dow, importantSw, notifySw,
                    taskModel, taskBase, taskKey, taskThink);
        } else {
            updateScheduledTask(existing, title, prompt, type, timeMillis, dow, importantSw, notifySw,
                    taskModel, taskBase, taskKey, taskThink);
        }
        showTaskManager();
    }

    /** 时/分/延迟的解析与夹取：非法值分别退回 8 点 / 0 分 / 10 分钟。 */
    private static int[] parseTimeFields(EditText hourEt, EditText minEt, EditText delayEt) {
        int h, m, delay;
        try { h = Integer.parseInt(hourEt.getText().toString().trim()); } catch (Exception e) { h = 8; }
        try { m = Integer.parseInt(minEt.getText().toString().trim()); } catch (Exception e) { m = 0; }
        try { delay = Integer.parseInt(delayEt.getText().toString().trim()); } catch (Exception e) { delay = 10; }
        h = Math.max(0, Math.min(23, h));
        m = Math.max(0, Math.min(59, m));
        return new int[]{h, m, delay};
    }

    /** 新建：插入 → 有模型覆盖就写回再取回 → 排班 → 报「已创建」。 */
    private void createScheduledTask(String title, String prompt, int[] type, long timeMillis, int[] dow,
                                     android.widget.Switch importantSw, android.widget.Switch notifySw,
                                     String[] taskModel, String[] taskBase, String[] taskKey, int[] taskThink) {
        long id = host.db().insertScheduledTask(title, prompt, type[0], timeMillis, dow[0],
                host.currentConversationId(), importantSw.isChecked(), notifySw.isChecked());
        AppDatabase.ScheduledTask t = host.db().getScheduledTask(id);

        if (t != null && ((taskModel[0] != null && !taskModel[0].isEmpty()) || taskThink[0] >= 0)) {
            t.model = taskModel[0];
            t.baseUrl = taskBase[0];
            t.apiKey = taskKey[0];
            t.thinkLevel = taskThink[0];
            host.db().updateScheduledTask(t);
            t = host.db().getScheduledTask(id);
        }
        TaskScheduler.schedule(this, t);
        host.toast(com.linyuan.app.core.TaskFormText.created(scheduleText(t)));
    }

    /** 保存已有：写回全部字段 → 取消旧排班 → 仍启用就重新排班 → 报「已保存」。 */
    private void updateScheduledTask(AppDatabase.ScheduledTask existing, String title, String prompt, int[] type,
                                     long timeMillis, int[] dow, android.widget.Switch importantSw,
                                     android.widget.Switch notifySw, String[] taskModel, String[] taskBase,
                                     String[] taskKey, int[] taskThink) {
        existing.title = title;
        existing.prompt = prompt;
        existing.scheduleType = type[0];
        existing.timeMillis = timeMillis;
        existing.dayOfWeek = dow[0];
        existing.onlyIfImportant = importantSw.isChecked();
        existing.notify = notifySw.isChecked();

        existing.model = taskModel[0] == null ? "" : taskModel[0];
        existing.baseUrl = taskBase[0] == null ? "" : taskBase[0];
        existing.apiKey = taskKey[0] == null ? "" : taskKey[0];
        existing.thinkLevel = taskThink[0];
        host.db().updateScheduledTask(existing);
        TaskScheduler.cancel(this, existing.id);
        if (existing.enabled) {
            AppDatabase.ScheduledTask fresh = host.db().getScheduledTask(existing.id);
            TaskScheduler.schedule(this, fresh);
        }
        host.toast(com.linyuan.app.core.TaskFormText.saved());
    }

    private void showNormalTaskEditor(final AppDatabase.ScheduledTask existing) {
        TaskEditorViews.show(this, existing);
    }

    private void showEmptyTaskManager(android.app.Dialog dlg, LinearLayout root) {
        TextView empty = new TextView(this);
        empty.setText(com.linyuan.app.core.TaskFormText.taskEmpty());
        empty.setTextColor(host.col(R.color.muted));
        empty.setTextSize(13);
        empty.setLineSpacing(host.dp(3), 1f);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.setMargins(0, host.dp(12), 0, 0);
        root.addView(empty, elp);
        LinearLayout cRow0 = new LinearLayout(this);
        cRow0.setGravity(Gravity.END);
        Button c0 = host.ghostBtn(CommonLabels.close());
        cRow0.addView(c0);
        root.addView(cRow0);
        dlg.setContentView(root);
        this.applyDialogWindow(dlg, 0f);
        c0.setOnClickListener(v -> dlg.dismiss());
        dlg.show();
    }

    void applyDialogWindow(android.app.Dialog dlg, float heightFactor) {
        if (dlg.getWindow() == null) {
            return;
        }
        dlg.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
        android.view.WindowManager.LayoutParams lp = dlg.getWindow().getAttributes();
        lp.width = host.dialogWidthPx(0.94F);
        if (heightFactor > 0f) {
            lp.height = (int) (getResources().getDisplayMetrics().heightPixels * heightFactor);
        }
        dlg.getWindow().setAttributes(lp);
    }

    void addAutoReplyCard(LinearLayout list, final android.app.Dialog dlg, final AutoReplyRule r,
                          final boolean masterNote) {
        this.cardViews.addAutoReplyCard(list, dlg, r, masterNote);
    }

    void buildTaskCard(LinearLayout list, final android.app.Dialog dlg,
                       final AppDatabase.ScheduledTask t, java.text.SimpleDateFormat fmt) {
        this.cardViews.buildTaskCard(list, dlg, t, fmt);
    }

}
