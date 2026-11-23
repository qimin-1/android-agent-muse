package com.linyuan.app.ui;

import android.app.Activity;
import android.content.ContextWrapper;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.PhoneNotificationListener;
import com.linyuan.app.R;
import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.core.TaskScheduler;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.groupchat.AutoReply;
import com.linyuan.app.groupchat.AutoReplyNotice;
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
    private final Host host;

    public TaskPanel(Activity act, Host host) {
        super(act);
        this.act = act;
        this.host = host;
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

    private android.widget.Switch buildAutoReplyTopBar(LinearLayout root) {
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

    private void showAutoReplyManager() {
        final android.app.Dialog dlg = new android.app.Dialog(act);
        LinearLayout root = buildAutoReplyManagerRoot();

        final android.widget.Switch master = this.buildAutoReplyTopBar(root);

        addHiddenHint(root);

        final TextView perm = addPermHint(root);
        addLastEventLine(root);

        addNewRuleButton(root, dlg);
        LinearLayout list = addRuleList(root);
        addRuleListContent(list, dlg);

        Button cBtn = addManagerCloseRow(root);

        dlg.setContentView(root);
        this.applyDialogWindow(dlg, 0.84f);

        cBtn.setOnClickListener(v -> {
            dlg.dismiss();
            showTaskManager();
        });

        wireMasterSwitch(master, perm);

        dlg.show();
    }

    private LinearLayout buildAutoReplyManagerRoot() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(host.col(R.color.surface));
        bg.setCornerRadius(host.dp(20));
        bg.setStroke(host.dp(1), host.col(R.color.border));
        root.setBackground(bg);
        root.setPadding(host.dp(16), host.dp(16), host.dp(16), host.dp(12));
        return root;
    }

    /** 预留的一段说明位（目前恒隐藏，保留占位）。 */
    private void addHiddenHint(LinearLayout root) {
        TextView hint = new TextView(this);
        hint.setVisibility(android.view.View.GONE);
        hint.setTextColor(host.col(R.color.muted));
        hint.setTextSize(11);
        hint.setLineSpacing(host.dp(3), 1f);
        hint.setPadding(0, host.dp(8), 0, 0);
        root.addView(hint);
    }

    private TextView addPermHint(LinearLayout root) {
        final TextView perm = new TextView(this);
        perm.setTextSize(11);
        perm.setLineSpacing(host.dp(3), 1f);
        perm.setPadding(0, host.dp(8), 0, 0);
        root.addView(perm);
        refreshAutoReplyPermHint(perm);
        return perm;
    }

    private void addLastEventLine(LinearLayout root) {
        final TextView lastEv = new TextView(this);
        lastEv.setTextSize(11);
        lastEv.setLineSpacing(host.dp(3), 1f);
        lastEv.setPadding(0, host.dp(8), 0, 0);
        refreshAutoReplyLastEvent(lastEv);
        root.addView(lastEv);
    }

    private void addNewRuleButton(LinearLayout root, final android.app.Dialog dlg) {
        LinearLayout barRow = new LinearLayout(this);
        barRow.setGravity(Gravity.END);
        LinearLayout.LayoutParams brlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brlp.setMargins(0, host.dp(10), 0, 0);
        Button add = host.primaryBtn(com.linyuan.app.core.AutoReplyText.newRuleButton(), host.col(R.color.onAccent));
        add.setOnClickListener(v -> {

            dlg.dismiss();
            showAutoReplyEditor(null);
        });
        barRow.addView(add);
        root.addView(barRow, brlp);
    }

    private LinearLayout addRuleList(LinearLayout root) {
        ScrollView sv = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        slp.setMargins(0, host.dp(10), 0, 0);
        root.addView(sv, slp);
        return list;
    }

    private void addRuleListContent(LinearLayout list, android.app.Dialog dlg) {
        List<AutoReplyRule> rules = AutoReplyRule.list(this, false);
        if (rules.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(com.linyuan.app.core.TaskFormText.ruleEmpty());
            empty.setTextColor(host.col(R.color.muted));
            empty.setTextSize(13);
            empty.setLineSpacing(host.dp(3), 1f);
            LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            elp.setMargins(0, host.dp(12), 0, 0);
            list.addView(empty, elp);
        } else {
            for (final AutoReplyRule r : rules) {
                this.addAutoReplyCard(list, dlg, r, false);
            }
        }
    }

    private Button addManagerCloseRow(LinearLayout root) {
        LinearLayout cRow = new LinearLayout(this);
        cRow.setGravity(Gravity.END);
        Button cBtn = host.ghostBtn(CommonLabels.close());
        cRow.addView(cBtn);
        root.addView(cRow);
        return cBtn;
    }

    /** 总开关：没权限时弹提示并回弹；开/关都要刷新权限提示行。 */
    private void wireMasterSwitch(final android.widget.Switch master, final TextView perm) {
        master.setOnCheckedChangeListener((v, checked) -> {
            if (checked && !AutoReply.ready(this)) {
                master.setChecked(false);
                showAutoReplyPermissionPrompt();
                return;
            }
            AutoReply.setEnabled(this, checked);
            if (checked) {
                AutoReplyNotice.clearBlocked(this);
                host.toast(com.linyuan.app.core.AutoReplyText.enabledToast());
            } else {
                host.toast(com.linyuan.app.core.AutoReplyText.disabledToast());
            }
            refreshAutoReplyPermHint(perm);
        });
    }

    private void refreshAutoReplyLastEvent(TextView tv) {
        if (tv == null) return;
        String s = AutoReply.lastEventText(this);
        if (s == null) {
            tv.setText(com.linyuan.app.core.AutoReplyText.neverTriggered());
            tv.setTextColor(host.col(R.color.faint));
            return;
        }
        tv.setText(com.linyuan.app.core.AutoReplyText.lastTriggered(s));

        boolean blocked = s.contains("没动");
        tv.setTextColor(blocked ? host.col(R.color.danger) : host.col(R.color.accent));
    }

    private void refreshAutoReplyPermHint(TextView tv) {
        if (tv == null) return;
        boolean n = AutoReply.notifGranted(this);
        boolean a = AutoReply.accessibilityGranted(this);
        if (n && a) {
            tv.setText(com.linyuan.app.core.AutoReplyText.permissionsReady());
            tv.setTextColor(host.col(R.color.accent));
        } else {
            tv.setText(com.linyuan.app.core.AutoReplyText.missingPermissions(n, a));
            tv.setTextColor(host.col(R.color.danger));
            tv.setOnClickListener(v -> showAutoReplyPermissionPrompt());
        }
    }

    private void showAutoReplyPermissionPrompt() {
        String hint = AutoReply.missingPermissionHint(this);
        if (hint == null) {
            host.toast(com.linyuan.app.core.AutoReplyText.permissionsAllGood());
            return;
        }
        host.showStyledConfirm(com.linyuan.app.core.AutoReplyText.cannotEnableTitle(), hint, com.linyuan.app.core.AutoReplyText.openSettings(), false, () -> {

            if (!AutoReply.notifGranted(this)) {
                PhoneNotificationListener.openSettings(this);
            } else {
                openAccessibilitySettings();
            }
        });
    }

    private void openAccessibilitySettings() {
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            host.toast(com.linyuan.app.core.AutoReplyText.accessibilityListHint());
        } catch (Throwable t) {
            host.toast(com.linyuan.app.core.AutoReplyText.accessibilitySettingsHint());
        }
    }

    private void buildDayPicker(LinearLayout form, final int[] mask,
                               final Runnable[] refreshAll, final Button[] dayBtns) {
        final int DAY_BTN = host.dp(44);
        LinearLayout dayRow1 = new LinearLayout(this);
        LinearLayout dayRow2 = new LinearLayout(this);
        dayRow1.setGravity(Gravity.START);
        dayRow2.setGravity(Gravity.START);
        for (int i = 0; i < 7; i++) {
            final int idx = i;
            Button b = host.smallButton(com.linyuan.app.core.AutoReplyText.weekdayButton(AutoReplyRule.DAY_NAMES[i]));

            b.setPadding(0, 0, 0, 0);
            b.setTextSize(12);
            dayBtns[i] = b;
            b.setOnClickListener(v -> {
                mask[0] ^= (1 << idx);
                refreshAll[0].run();
            });
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(DAY_BTN, DAY_BTN);
            blp.setMargins(i % 4 == 0 ? 0 : host.dp(8), 0, 0, 0);
            if (i < 4) dayRow1.addView(b, blp); else dayRow2.addView(b, blp);
        }
        form.addView(dayRow1);
        LinearLayout.LayoutParams r2lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        r2lp.setMargins(0, host.dp(6), 0, 0);
        form.addView(dayRow2, r2lp);
    }

    private void buildDayQuickRow(LinearLayout form, final int[] mask, final Runnable[] refreshAll) {
        LinearLayout quick = new LinearLayout(this);
        quick.setGravity(Gravity.START);
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qlp.setMargins(0, host.dp(8), 0, 0);

        Button qNone = host.smallButton(com.linyuan.app.core.AutoReplyText.quickClear());
        qNone.setTextColor(host.col(R.color.muted));
        qNone.setBackgroundResource(R.drawable.btn_day_off);
        qNone.setOnClickListener(v -> { mask[0] = 0; refreshAll[0].run(); });
        Button qAll = host.smallButton(com.linyuan.app.core.AutoReplyText.quickEveryDay());
        qAll.setTextColor(host.col(R.color.accent));
        qAll.setBackgroundResource(R.drawable.btn_day_off);
        qAll.setOnClickListener(v -> { mask[0] = 0x7F; refreshAll[0].run(); });
        Button qWork = host.smallButton(com.linyuan.app.core.AutoReplyText.quickWorkday());
        qWork.setTextColor(host.col(R.color.accent));
        qWork.setBackgroundResource(R.drawable.btn_day_off);
        qWork.setOnClickListener(v -> { mask[0] = 0x1F; refreshAll[0].run(); });

        LinearLayout.LayoutParams qb1 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        LinearLayout.LayoutParams qb2 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        qb2.setMarginStart(host.dp(8));
        LinearLayout.LayoutParams qb3 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        qb3.setMarginStart(host.dp(8));
        quick.addView(qNone, qb1);
        quick.addView(qAll, qb2);
        quick.addView(qWork, qb3);
        form.addView(quick, qlp);
    }

    private void buildTimeRow(LinearLayout form, String labelText, String pickTitle,
                              final TextView[] ref, final int[] minutes, final Runnable[] refreshAll) {
        final TextView startBtn = new TextView(this);
        startBtn.setTextColor(host.col(R.color.text));
        startBtn.setTextSize(13);
        startBtn.setBackgroundResource(R.drawable.bg_edit);
        startBtn.setPadding(host.dp(12), host.dp(12), host.dp(12), host.dp(12));
        ref[0] = startBtn;
        TextView sl = new TextView(this);
        sl.setText(labelText);
        sl.setTextColor(host.col(R.color.muted));
        sl.setTextSize(11);
        sl.setPadding(0, host.dp(12), 0, host.dp(4));
        form.addView(sl);
        startBtn.setOnClickListener(v -> pickTime(pickTitle, minutes[0],
                m -> { minutes[0] = m; refreshAll[0].run(); }));
        form.addView(startBtn);
    }

    private void addModelPickerRow(LinearLayout form, final TextView modelBtn, final String[] ruleModel,
                                   final String[] ruleBase, final String[] ruleKey, Runnable refreshModel) {
        refreshModel.run();
        modelBtn.setTextColor(host.col(R.color.text));
        modelBtn.setTextSize(13);
        modelBtn.setBackgroundResource(R.drawable.bg_edit);
        modelBtn.setPadding(host.dp(12), host.dp(12), host.dp(12), host.dp(12));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.setMargins(0, host.dp(14), 0, 0);
        modelBtn.setOnClickListener(v -> host.showTaskModelPicker(
                ruleModel, ruleBase, ruleKey, refreshModel));
        form.addView(modelBtn, mlp);
    }

    private void addThinkPickerRow(LinearLayout form, final TextView thinkBtn, final int[] ruleThink,
                                   final Runnable refreshThink) {
        refreshThink.run();
        thinkBtn.setTextColor(host.col(R.color.text));
        thinkBtn.setTextSize(13);
        thinkBtn.setBackgroundResource(R.drawable.bg_edit);
        thinkBtn.setPadding(host.dp(12), host.dp(12), host.dp(12), host.dp(12));
        LinearLayout.LayoutParams thlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        thlp.setMargins(0, host.dp(10), 0, 0);
        String[] ruleThinkItems = new String[ReasoningNegotiator.LEVEL_COUNT + 1];
        ruleThinkItems[0] = com.linyuan.app.core.TaskFormText.followGlobal();
        for (int i = 0; i < ReasoningNegotiator.LEVEL_COUNT; i++) {
            ruleThinkItems[i + 1] = ReasoningNegotiator.levelNames()[i];
        }
        thinkBtn.setOnClickListener(v -> host.showStyledListPicker(thinkBtn, com.linyuan.app.core.AutoReplyText.thinkPickerTitle(),
                ruleThinkItems, new String[ruleThinkItems.length], ruleThink[0] + 1, which -> {
                    ruleThink[0] = which - 1;
                    refreshThink.run();
                }));
        form.addView(thinkBtn, thlp);
    }

    private void saveAutoReplyRule(boolean isNew, AutoReplyRule r, EditText nameEt,
                                   int[] mask, int[] startMin, int[] endMin,
                                   String[] ruleModel, String[] ruleBase, String[] ruleKey,
                                   int[] ruleThink, final android.app.Dialog dlg) {
        if (mask[0] == 0) { host.toast(com.linyuan.app.core.TaskFormText.atLeastOneDay()); return; }
        r.name = nameEt.getText().toString().trim();
        if (r.name.isEmpty()) r.name = com.linyuan.app.core.TaskFormText.defaultRuleName();
        r.dayMask = mask[0];
        r.startMinute = startMin[0];
        r.endMinute = endMin[0];

        r.model = ruleModel[0] == null ? "" : ruleModel[0];
        r.baseUrl = ruleBase[0] == null ? "" : ruleBase[0];
        r.apiKey = ruleKey[0] == null ? "" : ruleKey[0];
        r.thinkLevel = ruleThink[0];
        if (isNew) r.enabled = true;
        AutoReplyRule.upsert(this, r);
        dlg.dismiss();
        host.toast(isNew ? com.linyuan.app.core.TaskFormText.ruleCreated(r.describe()) : com.linyuan.app.core.TaskFormText.saved());
        showAutoReplyManager();
    }

    private void showAutoReplyEditor(final AutoReplyRule existing) {
        final boolean isNew = existing == null;
        final AutoReplyRule r = isNew ? new AutoReplyRule() : existing;

        final android.app.Dialog dlg = new android.app.Dialog(act);
        LinearLayout root = buildAutoReplyEditorRoot();
        LinearLayout form = addAutoReplyForm(root);

        final EditText nameEt = host.field(form, com.linyuan.app.core.TaskFormText.ruleNameLabel(),
                isNew ? "" : r.name, com.linyuan.app.core.TaskFormText.ruleNameHint());
        addDaysLabel(form);

        final int[] mask = {isNew ? 0x7F : r.dayMask};
        final int[] startMin = {isNew ? 1380 : r.startMinute};
        final int[] endMin = {isNew ? 180 : r.endMinute};

        wireAutoReplySchedule(form, mask, startMin, endMin);

        final String[] ruleModel = {r.model == null ? "" : r.model};
        final String[] ruleBase = {r.baseUrl == null ? "" : r.baseUrl};
        final String[] ruleKey = {r.apiKey == null ? "" : r.apiKey};
        final int[] ruleThink = {r.thinkLevel};

        addRuleModelRow(form, ruleModel, ruleBase, ruleKey);
        addRuleThinkRow(form, ruleThink);

        Button[] btns = addEditorButtons(root, isNew);
        final Button cancel = btns[0];
        final Button okBtn = btns[1];

        dlg.setContentView(root);
        this.applyDialogWindow(dlg, 0.86f);
        dlg.show();

        cancel.setOnClickListener(v -> { dlg.dismiss(); showAutoReplyManager(); });
        okBtn.setOnClickListener(v -> this.saveAutoReplyRule(isNew, r, nameEt, mask, startMin, endMin,
                ruleModel, ruleBase, ruleKey, ruleThink, dlg));
    }

    /** 日期选择 + 快捷行 + 起止时间 + 预览，并先跑一次让预览有值。 */
    private void wireAutoReplySchedule(LinearLayout form, final int[] mask, final int[] startMin,
                                       final int[] endMin) {
        final TextView[] previewRef = new TextView[1];
        final Runnable[] refreshAll = new Runnable[1];
        final Button[] dayBtns = new Button[7];
        final TextView[] startRef = new TextView[1];
        final TextView[] endRef = new TextView[1];

        refreshAll[0] = buildRefreshAll(dayBtns, mask, startMin, endMin, startRef, endRef, previewRef);

        this.buildDayPicker(form, mask, refreshAll, dayBtns);

        this.buildDayQuickRow(form, mask, refreshAll);

        this.buildTimeRow(form, com.linyuan.app.core.TaskScheduleText.startLabel(),
                com.linyuan.app.core.TaskScheduleText.startHint(),
                startRef, startMin, refreshAll);

        this.buildTimeRow(form, com.linyuan.app.core.TaskScheduleText.endLabel(),
                com.linyuan.app.core.TaskScheduleText.endHint(),
                endRef, endMin, refreshAll);

        previewRef[0] = addPreviewLine(form);

        refreshAll[0].run();
    }

    private LinearLayout buildAutoReplyEditorRoot() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(host.col(R.color.surface));
        bg.setCornerRadius(host.dp(20));
        bg.setStroke(host.dp(1), host.col(R.color.border));
        root.setBackground(bg);
        root.setPadding(host.dp(16), host.dp(16), host.dp(16), host.dp(12));
        return root;
    }

    /** 表单区放在占满剩余高度的滚动容器里，返回表单 LinearLayout。 */
    private LinearLayout addAutoReplyForm(LinearLayout root) {
        ScrollView sv = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        sv.addView(form);
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return form;
    }

    private void addDaysLabel(LinearLayout form) {
        TextView dl = new TextView(this);
        dl.setText(com.linyuan.app.core.TaskScheduleText.daysLabel());
        dl.setTextColor(host.col(R.color.muted));
        dl.setTextSize(11);
        dl.setPadding(0, host.dp(12), 0, host.dp(4));
        form.addView(dl);
    }

    /** 星期 / 起止时间 / 预览三者共用的刷新动作：任何一处改了都重画整组。 */
    private Runnable buildRefreshAll(final Button[] dayBtns, final int[] mask,
                                     final int[] startMin, final int[] endMin,
                                     final TextView[] startRef, final TextView[] endRef,
                                     final TextView[] previewRef) {
        return () -> {
            refreshDayButtons(dayBtns, mask[0]);
            if (startRef[0] != null) {
                startRef[0].setText(com.linyuan.app.core.AutoReplyText.startDisplay(AutoReplyRule.fmtMinute(startMin[0])));
            }
            if (endRef[0] != null) {
                endRef[0].setText(com.linyuan.app.core.AutoReplyText.endDisplay(AutoReplyRule.fmtMinute(endMin[0])));
            }
            if (previewRef[0] != null) {
                AutoReplyRule tmp = new AutoReplyRule();
                tmp.dayMask = mask[0];
                tmp.startMinute = startMin[0];
                tmp.endMinute = endMin[0];
                previewRef[0].setText(com.linyuan.app.core.AutoReplyText.previewLine(tmp.describe()));
            }
        };
    }

    private TextView addPreviewLine(LinearLayout form) {
        final TextView preview = new TextView(this);
        preview.setTextSize(12);
        preview.setTextColor(host.col(R.color.accent));
        preview.setPadding(0, host.dp(10), 0, 0);
        form.addView(preview);
        return preview;
    }

    /** 这条规则自己的模型（留空 = 跟随全局）。 */
    private void addRuleModelRow(LinearLayout form, final String[] ruleModel,
                                 final String[] ruleBase, final String[] ruleKey) {
        final TextView modelBtn = new TextView(this);
        final Runnable refreshModel = () -> {
            String show = (ruleModel[0] == null || ruleModel[0].isEmpty())
                    ? com.linyuan.app.core.TaskFormText.followGlobal() : ruleModel[0];
            modelBtn.setText(com.linyuan.app.core.TaskFormText.modelButton(show));
        };
        this.addModelPickerRow(form, modelBtn, ruleModel, ruleBase, ruleKey, refreshModel);
    }

    /** 这条规则自己的思考档位（-1 = 跟随全局）。 */
    private void addRuleThinkRow(LinearLayout form, final int[] ruleThink) {
        final TextView thinkBtn = new TextView(this);
        final Runnable refreshThink = () -> {
            String show = ruleThink[0] < 0 ? com.linyuan.app.core.TaskFormText.followGlobal()
                    : ReasoningNegotiator.levelName(ruleThink[0]);
            thinkBtn.setText(com.linyuan.app.core.TaskFormText.thinkButton(show));
        };
        this.addThinkPickerRow(form, thinkBtn, ruleThink, refreshThink);
    }

    /** 底部「取消 / 创建(保存)」一行，返回 {取消, 确认}；点击事件由调用方接线。 */
    private Button[] addEditorButtons(LinearLayout root, boolean isNew) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, host.dp(14), 0, 0);
        row.setLayoutParams(rlp);
        Button cancel = host.ghostBtn(CommonLabels.cancel());
        Button okBtn = host.primaryBtn(isNew ? CommonLabels.create() : CommonLabels.save(), host.col(R.color.onAccent));
        row.addView(cancel);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.setMarginStart(host.dp(8));
        row.addView(okBtn, olp);
        root.addView(row);
        return new Button[]{cancel, okBtn};
    }

    private void refreshDayButtons(Button[] btns, int mask) {
        for (int i = 0; i < 7; i++) {
            boolean on = (mask & (1 << i)) != 0;
            btns[i].setTextColor(on ? host.col(R.color.onAccent) : host.col(R.color.text2));

            btns[i].setBackgroundResource(on ? R.drawable.btn_day_on : R.drawable.btn_day_off);
        }
    }

    private void pickTime(String title, int current, java.util.function.IntConsumer onPick) {
        String[] hours = com.linyuan.app.core.TaskScheduleText.hourItems();
        final int curH = current / 60;
        host.showStyledListPicker(null, com.linyuan.app.core.TaskScheduleText.hourPickerTitle(title),
                hours, new String[24], curH, hIdx -> {
            String[] mins = com.linyuan.app.core.TaskScheduleText.minuteItems();
            int curM = current % 60;
            int mIdx = Math.max(0, Math.min(11, Math.round(curM / 5f)));
            host.showStyledListPicker(null, com.linyuan.app.core.TaskScheduleText.minutePickerTitle(title),
                    mins, new String[12], mIdx,
                    m2 -> onPick.accept(hIdx * 60 + m2 * 5));
        });
    }

    public void maybeShowBlockedNotice() {
        try {
            if (!AutoReply.enabled(this)) return;
            if (!AutoReplyNotice.hasPendingBlocked(this)) return;
            String reason = AutoReplyNotice.pendingReason(this);
            if (reason == null) return;

            if (AutoReply.ready(this)) {
                AutoReplyNotice.clearBlocked(this);
                return;
            }
            AutoReplyNotice.clearBlocked(this);
            host.showStyledConfirm(com.linyuan.app.core.AutoReplyText.blockedTitle(),
                    com.linyuan.app.core.AutoReplyText.blockedBody(reason, AutoReply.missingPermissionHint(this)),
                    com.linyuan.app.core.AutoReplyText.openSettings(), false, () -> {
                        if (!AutoReply.notifGranted(this)) PhoneNotificationListener.openSettings(this);
                        else openAccessibilitySettings();
                    });
        } catch (Throwable t) {
            android.util.Log.w("VC_AUTOREPLY", com.linyuan.app.core.AutoReplyText.reminderFailed() + t);
        }
    }

    private String scheduleText(AppDatabase.ScheduledTask t) {
        return com.linyuan.app.core.TaskScheduleText.scheduleText(t.scheduleType, t.timeMillis, t.dayOfWeek);
    }

    private void showTaskEditor(final AppDatabase.ScheduledTask existing) {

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

    private void addFrequencyRow(LinearLayout form, final TextView typeBtn, final int[] type,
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

    private void addWeekdayRow(LinearLayout form, final TextView dowBtn, String[] wdNames,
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

    private android.widget.Switch[] addTaskSwitches(LinearLayout form, boolean isNew,
                                                    AppDatabase.ScheduledTask existing) {
        android.widget.Switch importantSw = new android.widget.Switch(this);
        importantSw.setText(com.linyuan.app.core.TaskFormText.importantOnlySwitch());
        importantSw.setTextColor(host.col(R.color.text));
        importantSw.setTextSize(12);
        importantSw.setChecked(!isNew && existing.onlyIfImportant);
        LinearLayout.LayoutParams swlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        swlp.setMargins(0, host.dp(12), 0, 0);
        form.addView(importantSw, swlp);

        android.widget.Switch notifySw = new android.widget.Switch(this);
        notifySw.setText(com.linyuan.app.core.TaskFormText.notifySwitch());
        notifySw.setTextColor(host.col(R.color.text));
        notifySw.setTextSize(12);
        notifySw.setChecked(isNew || existing.notify);
        form.addView(notifySw);

        return new android.widget.Switch[]{importantSw, notifySw};
    }

    private void addTaskModelPickerRow(LinearLayout form, final TextView modelBtn, final String[] taskModel,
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

    private void saveScheduledTask(boolean isNew, AppDatabase.ScheduledTask existing, EditText titleEt,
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
        final boolean isNew = existing == null;
        final android.app.Dialog dlg = new android.app.Dialog(act);
        LinearLayout root = buildTaskEditorRoot();
        LinearLayout form = addTaskEditorForm(root);

        final EditText titleEt = host.field(form, com.linyuan.app.core.TaskFormText.taskTitleLabel(),
                isNew ? "" : existing.title, com.linyuan.app.core.TaskFormText.taskTitleHint());
        final EditText promptEt = host.field(form, com.linyuan.app.core.TaskFormText.taskPromptLabel(),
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

        final android.widget.Switch[] switches = this.addTaskSwitches(form, isNew, existing);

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
        this.applyDialogWindow(dlg, 0.86f);
        dlg.show();

        cancel.setOnClickListener(v -> { dlg.dismiss(); showTaskManager(); });
        ok.setOnClickListener(v -> this.saveScheduledTask(isNew, existing, titleEt, promptEt, type, hourEt,
                minEt, delayEt, dow, switches[0], switches[1], taskModel, taskBase, taskKey, taskThink));
    }

    private LinearLayout buildTaskEditorRoot() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable ebg = new GradientDrawable();
        ebg.setColor(host.col(R.color.surface));
        ebg.setCornerRadius(host.dp(20));
        ebg.setStroke(host.dp(1), host.col(R.color.border));
        root.setBackground(ebg);
        root.setPadding(host.dp(16), host.dp(16), host.dp(16), host.dp(12));
        return root;
    }

    private LinearLayout addTaskEditorForm(LinearLayout root) {
        ScrollView sv = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        sv.addView(form);
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return form;
    }

    private void addTaskFrequencyRow(LinearLayout form, final int[] type) {
        final TextView typeBtn = new TextView(this);
        final Runnable refreshType = () ->
                typeBtn.setText(com.linyuan.app.core.TaskScheduleText.frequencyButton(type[0]));
        this.addFrequencyRow(form, typeBtn, type, refreshType);
    }

    /** 小时 / 分钟两个输入框；编辑已有定时任务时用 timeMillis 的时、分做初值。 */
    private EditText[] addTaskHourMinFields(LinearLayout form, boolean isNew,
                                            AppDatabase.ScheduledTask existing) {
        int initHour = 8, initMin = 0;
        if (!isNew && existing.scheduleType != 0) {
            initHour = (int) (existing.timeMillis / 60);
            initMin = (int) (existing.timeMillis % 60);
        }
        final EditText hourEt = host.field(form, com.linyuan.app.core.TaskScheduleText.hourLabel(),
                String.valueOf(initHour), com.linyuan.app.core.TaskScheduleText.hourExample());
        final EditText minEt = host.field(form, com.linyuan.app.core.TaskScheduleText.minuteLabel(),
                String.valueOf(initMin), com.linyuan.app.core.TaskScheduleText.minuteExample());
        return new EditText[]{hourEt, minEt};
    }

    private int[] addTaskWeekdayRow(LinearLayout form, boolean isNew,
                                    AppDatabase.ScheduledTask existing) {
        int initDow = (!isNew && existing.scheduleType == 2) ? existing.dayOfWeek : 1;
        final int[] dow = {initDow};
        final TextView dowBtn = new TextView(this);
        String[] wdNames = com.linyuan.app.core.TaskScheduleText.weekdayNames();
        final Runnable refreshDow = () ->
                dowBtn.setText(com.linyuan.app.core.TaskScheduleText.weekdayButton(dow[0]));
        this.addWeekdayRow(form, dowBtn, wdNames, dow, refreshDow);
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
        return host.field(form, com.linyuan.app.core.TaskScheduleText.delayLabel(),
                String.valueOf(initDelay), com.linyuan.app.core.TaskScheduleText.delayExample());
    }

    private void addTaskModelRow(LinearLayout form, final String[] taskModel,
                                 final String[] taskBase, final String[] taskKey) {
        final TextView modelBtn = new TextView(this);
        final Runnable refreshModel = () -> {
            String show = (taskModel[0] == null || taskModel[0].isEmpty())
                    ? com.linyuan.app.core.TaskFormText.followGlobal() : taskModel[0];
            modelBtn.setText(com.linyuan.app.core.TaskFormText.modelButton(show));
        };
        this.addTaskModelPickerRow(form, modelBtn, taskModel, taskBase, taskKey, refreshModel);
    }

    private void addTaskThinkRow(LinearLayout form, final int[] taskThink) {
        final TextView thinkBtn = new TextView(this);
        final Runnable refreshThink = () -> {
            String show = taskThink[0] < 0 ? com.linyuan.app.core.TaskFormText.followGlobal()
                    : ReasoningNegotiator.levelName(taskThink[0]);
            thinkBtn.setText(com.linyuan.app.core.TaskFormText.thinkButton(show));
        };
        this.addThinkPickerRow(form, thinkBtn, taskThink, refreshThink);
    }

    /** 底部「取消 / 创建(保存)」一行，返回 {取消, 确认}；点击事件由调用方接线。 */
    private Button[] addTaskEditorButtons(LinearLayout root, boolean isNew) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, host.dp(14), 0, 0);
        row.setLayoutParams(rlp);
        Button cancel = host.ghostBtn(CommonLabels.cancel());
        Button ok = host.primaryBtn(isNew ? CommonLabels.create() : CommonLabels.save(), host.col(R.color.onAccent));
        row.addView(cancel);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.setMarginStart(host.dp(8));
        row.addView(ok, olp);
        root.addView(row);
        return new Button[]{cancel, ok};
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

    private void applyDialogWindow(android.app.Dialog dlg, float heightFactor) {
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

    private void addAutoReplyCard(LinearLayout list, final android.app.Dialog dlg, final AutoReplyRule r,
                                    final boolean masterNote) {
        LinearLayout card = buildAutoReplyCardShell(r);
        card.addView(buildAutoReplyTitle(r, masterNote));
        card.addView(buildAutoReplyWhen(r));
        card.addView(buildAutoReplyButtonRow(dlg, r, masterNote));

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, 0, 0, host.dp(10));
        list.addView(card, clp);
    }

    /** 时段卡片外壳：竖排、14dp 圆角、1dp 描边（启用/暂停用不同色）。 */
    private LinearLayout buildAutoReplyCardShell(AutoReplyRule r) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cbg = new GradientDrawable();
        cbg.setColor(host.col(R.color.surface));
        cbg.setCornerRadius(host.dp(14));
        cbg.setStroke(host.dp(1), r.enabled ? host.col(R.color.border) : host.col(R.color.borderStrong));
        card.setBackground(cbg);
        card.setPadding(host.dp(14), host.dp(12), host.dp(14), host.dp(10));
        return card;
    }

    /** 标题：📱 + 名称 +（已暂停）+（总开关关着），暂停时字色转灰。 */
    private TextView buildAutoReplyTitle(AutoReplyRule r, boolean masterNote) {
        TextView title = new TextView(this);
        String nm = (r.name == null || r.name.isEmpty()) ? com.linyuan.app.core.TaskFormText.defaultRuleName() : r.name;
        title.setText(com.linyuan.app.core.AutoReplyText.cardTitle(nm, r.enabled,
                masterNote && !AutoReply.enabled(this)));
        title.setTextColor(r.enabled ? host.col(R.color.text) : host.col(R.color.muted));
        title.setTextSize(15);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        return title;
    }

    /** 时段行：describe 文本 + 命中窗口且启用时追加窗口提示（文案在 whenLine）。 */
    private TextView buildAutoReplyWhen(AutoReplyRule r) {
        TextView when = new TextView(this);
        boolean nowIn = AutoReply.inTimeWindow(this, System.currentTimeMillis());
        when.setText(com.linyuan.app.core.AutoReplyText.whenLine(r.describe(), nowIn, r.enabled));
        when.setTextColor(nowIn && r.enabled ? host.col(R.color.accent) : host.col(R.color.text2));
        when.setTextSize(12);
        when.setPadding(0, host.dp(5), 0, 0);
        return when;
    }

    /** 右下操作行：删除（二次确认）/ 暂停启用 / 编辑，改动后回到来源页。 */
    private LinearLayout buildAutoReplyButtonRow(final android.app.Dialog dlg, final AutoReplyRule r,
                                                  final boolean masterNote) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, host.dp(8), 0, 0);
        row.setLayoutParams(rlp);

        Button del = host.smallButton(CommonLabels.delete());
        del.setTextColor(host.col(R.color.danger));
        del.setOnClickListener(v -> host.showStyledConfirm(
                com.linyuan.app.core.AutoReplyText.deleteTitle(),
                com.linyuan.app.core.AutoReplyText.deleteBody(
                        (r.name == null || r.name.isEmpty())
                                ? com.linyuan.app.core.TaskFormText.defaultRuleName() : r.name,
                        r.describe()),
                CommonLabels.delete(), true, () -> {
                    AutoReplyRule.delete(this, r.id);
                    dlg.dismiss();
                    if (masterNote) showTaskManager(); else showAutoReplyManager();
                }));
        row.addView(del);

        Button toggle = host.smallButton(com.linyuan.app.core.AutoReplyText.toggleLabel(r.enabled));
        toggle.setTextColor(host.col(R.color.accent));
        toggle.setOnClickListener(v -> {
            r.enabled = !r.enabled;
            AutoReplyRule.upsert(this, r);
            dlg.dismiss();
                    if (masterNote) showTaskManager(); else showAutoReplyManager();
            host.toast(com.linyuan.app.core.AutoReplyText.toggleToast(r.enabled));
        });
        row.addView(toggle);

        Button edit = host.smallButton(CommonLabels.edit());
        edit.setTextColor(host.col(R.color.accent));
        edit.setOnClickListener(v -> {
            dlg.dismiss();
            showAutoReplyEditor(r);
        });
        row.addView(edit);
        return row;
    }

    private void buildTaskCard(LinearLayout list, final android.app.Dialog dlg,
                               final AppDatabase.ScheduledTask t, java.text.SimpleDateFormat fmt) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(host.col(R.color.surface));
        bg.setCornerRadius(host.dp(14));
        bg.setStroke(host.dp(1), t.enabled ? host.col(R.color.border) : host.col(R.color.borderStrong));
        card.setBackground(bg);
        card.setPadding(host.dp(14), host.dp(12), host.dp(14), host.dp(10));

        this.addTaskCardHeader(card, t, fmt);

        this.addTaskCardButtons(card, dlg, t);

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, 0, 0, host.dp(10));
        list.addView(card, clp);
    }


    private void addTaskCardHeader(LinearLayout card, AppDatabase.ScheduledTask t,
                                   java.text.SimpleDateFormat fmt) {
        TextView title = new TextView(this);
        title.setText(com.linyuan.app.core.TaskCardText.title(t.title, t.enabled));
        title.setTextColor(t.enabled ? host.col(R.color.text) : host.col(R.color.muted));
        title.setTextSize(15);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        card.addView(title);

        TextView when = new TextView(this);
        long next = TaskScheduler.nextTriggerAt(t);
        when.setText(scheduleText(t) + (next > 0
                ? com.linyuan.app.core.TaskCardText.nextSuffix(fmt.format(new Date(next))) : ""));
        when.setTextColor(host.col(R.color.accent));
        when.setTextSize(11);
        when.setPadding(0, host.dp(4), 0, 0);
        card.addView(when);

        TextView prompt = new TextView(this);
        prompt.setText(com.linyuan.app.core.TaskCardText.promptLine(t.prompt));
        prompt.setTextColor(host.col(R.color.text2));
        prompt.setTextSize(12);
        prompt.setLineSpacing(host.dp(2), 1.1f);
        prompt.setPadding(0, host.dp(6), 0, 0);
        card.addView(prompt);

        TextView stat = new TextView(this);
        stat.setText(com.linyuan.app.core.TaskCardText.statusLine(t.runCount, t.failCount, t.onlyIfImportant));
        stat.setTextColor(host.col(R.color.faint));
        stat.setTextSize(10);
        stat.setPadding(0, host.dp(4), 0, 0);
        card.addView(stat);

        if ((t.model != null && !t.model.isEmpty()) || t.thinkLevel >= 0) {
            TextView mdl = new TextView(this);
            mdl.setText(com.linyuan.app.core.TaskCardText.modelLine(t.model, t.thinkLevel));
            mdl.setTextColor(host.col(R.color.accent));
            mdl.setTextSize(10);
            mdl.setPadding(0, host.dp(3), 0, 0);
            card.addView(mdl);
        }
    }

    private void addTaskCardButtons(LinearLayout card, final android.app.Dialog dlg,
                                    final AppDatabase.ScheduledTask t) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, host.dp(8), 0, 0);
        row.setLayoutParams(rlp);

        Button del = host.smallButton(CommonLabels.delete());
        del.setTextColor(host.col(R.color.danger));
        del.setOnClickListener(v -> host.showStyledConfirm(
                com.linyuan.app.core.TaskCardText.deleteTitle(),
                com.linyuan.app.core.TaskCardText.deleteBody(t.title, scheduleText(t)),
                CommonLabels.delete(), true, () -> {
                    TaskScheduler.cancel(this, t.id);
                    host.db().deleteScheduledTask(t.id);

                    dlg.dismiss();
                    showTaskManager();
                }));
        row.addView(del);

        Button toggle = host.smallButton(com.linyuan.app.core.AutoReplyText.toggleLabel(t.enabled));
        toggle.setTextColor(host.col(R.color.accent));
        toggle.setOnClickListener(v -> {
            boolean nowEnabled = !t.enabled;
            host.db().setScheduledTaskEnabled(t.id, nowEnabled);
            if (nowEnabled) {
                AppDatabase.ScheduledTask fresh = host.db().getScheduledTask(t.id);
                TaskScheduler.schedule(this, fresh);
            } else {
                TaskScheduler.cancel(this, t.id);
            }
            dlg.dismiss();
            showTaskManager();
            host.toast(com.linyuan.app.core.AutoReplyText.taskToggleToast(nowEnabled));
        });
        row.addView(toggle);

        Button edit = host.smallButton(CommonLabels.edit());
        edit.setTextColor(host.col(R.color.accent));
        edit.setOnClickListener(v -> {
            dlg.dismiss();
            showTaskEditor(t);
        });
        row.addView(edit);
        card.addView(row);
    }

}
