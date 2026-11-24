package com.linyuan.app.ui;

import android.app.Dialog;
import android.content.Context;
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
import com.linyuan.app.groupchat.AutoReply;
import com.linyuan.app.groupchat.AutoReplyNotice;
import com.linyuan.app.groupchat.AutoReplyRule;

/** 自动回复的权限行、总开关与规则编辑器（r629 从 TaskPanel 外提）。 */
final class AutoReplyEditor {

    interface Host {
        int dp(int v);

        int col(int res);

        void toast(String s);

        void showStyledConfirm(String title, String message, String ok, boolean danger, Runnable onOk);

        Button smallButton(String text);

        Button ghostBtn(String text);

        Button primaryBtn(String text, int textColor);

        EditText field(LinearLayout parent, String label, String value, String hint);

        void showStyledListPicker(View anchor, String title, String[] items, String[] subs,
                                  int currentIndex, java.util.function.IntConsumer onPick);

        void showTaskModelPicker(String[] mo, String[] bo, String[] ko, Runnable onDone);

        void openManager();

        void applyWindow(Dialog d, float heightFactor);
    }

    private final Context ctx;
    private final Host host;

    AutoReplyEditor(Context ctx, Host host) {
        this.ctx = ctx;
        this.host = host;
    }

    /** 总开关：没权限时弹提示并回弹；开/关都要刷新权限提示行。 */
    void wireMasterSwitch(final android.widget.Switch master, final TextView perm) {
        master.setOnCheckedChangeListener((v, checked) -> {
            if (checked && !AutoReply.ready(ctx)) {
                master.setChecked(false);
                showPermissionPrompt();
                return;
            }
            AutoReply.setEnabled(ctx, checked);
            if (checked) {
                AutoReplyNotice.clearBlocked(ctx);
                host.toast(com.linyuan.app.core.AutoReplyText.enabledToast());
            } else {
                host.toast(com.linyuan.app.core.AutoReplyText.disabledToast());
            }
            refreshPermHint(perm);
        });
    }

    void refreshLastEvent(TextView tv) {
        if (tv == null) {
            return;
        }
        String s = AutoReply.lastEventText(ctx);
        if (s == null) {
            tv.setText(com.linyuan.app.core.AutoReplyText.neverTriggered());
            tv.setTextColor(host.col(R.color.faint));
            return;
        }
        tv.setText(com.linyuan.app.core.AutoReplyText.lastTriggered(s));

        boolean blocked = s.contains("没动");
        tv.setTextColor(blocked ? host.col(R.color.danger) : host.col(R.color.accent));
    }

    void refreshPermHint(TextView tv) {
        if (tv == null) {
            return;
        }
        boolean n = AutoReply.notifGranted(ctx);
        boolean a = AutoReply.accessibilityGranted(ctx);
        if (n && a) {
            tv.setText(com.linyuan.app.core.AutoReplyText.permissionsReady());
            tv.setTextColor(host.col(R.color.accent));
        } else {
            tv.setText(com.linyuan.app.core.AutoReplyText.missingPermissions(n, a));
            tv.setTextColor(host.col(R.color.danger));
            tv.setOnClickListener(v -> showPermissionPrompt());
        }
    }

    void showPermissionPrompt() {
        String hint = AutoReply.missingPermissionHint(ctx);
        if (hint == null) {
            host.toast(com.linyuan.app.core.AutoReplyText.permissionsAllGood());
            return;
        }
        host.showStyledConfirm(com.linyuan.app.core.AutoReplyText.cannotEnableTitle(), hint,
                com.linyuan.app.core.AutoReplyText.openSettings(), false, () -> {

            if (!AutoReply.notifGranted(ctx)) {
                PhoneNotificationListener.openSettings(ctx);
            } else {
                openAccessibilitySettings();
            }
        });
    }

    private void openAccessibilitySettings() {
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            host.toast(com.linyuan.app.core.AutoReplyText.accessibilityListHint());
        } catch (Throwable t) {
            host.toast(com.linyuan.app.core.AutoReplyText.accessibilitySettingsHint());
        }
    }

    void maybeShowBlockedNotice() {
        try {
            if (!AutoReply.enabled(ctx)) {
                return;
            }
            if (!AutoReplyNotice.hasPendingBlocked(ctx)) {
                return;
            }
            String reason = AutoReplyNotice.pendingReason(ctx);
            if (reason == null) {
                return;
            }

            if (AutoReply.ready(ctx)) {
                AutoReplyNotice.clearBlocked(ctx);
                return;
            }
            AutoReplyNotice.clearBlocked(ctx);
            host.showStyledConfirm(com.linyuan.app.core.AutoReplyText.blockedTitle(),
                    com.linyuan.app.core.AutoReplyText.blockedBody(reason, AutoReply.missingPermissionHint(ctx)),
                    com.linyuan.app.core.AutoReplyText.openSettings(), false, () -> {
                        if (!AutoReply.notifGranted(ctx)) {
                            PhoneNotificationListener.openSettings(ctx);
                        }
                        else {
                            openAccessibilitySettings();
                        }
                    });
        } catch (Throwable t) {
            android.util.Log.w("VC_AUTOREPLY", com.linyuan.app.core.AutoReplyText.reminderFailed() + t);
        }
    }

    void showEditor(final AutoReplyRule existing) {
        final boolean isNew = existing == null;
        final AutoReplyRule r = isNew ? new AutoReplyRule() : existing;

        final Dialog dlg = new Dialog(ctx);
        LinearLayout root = buildEditorRoot();
        LinearLayout form = addForm(root);

        final EditText nameEt = host.field(form, com.linyuan.app.core.TaskFormText.ruleNameLabel(),
                isNew ? "" : r.name, com.linyuan.app.core.TaskFormText.ruleNameHint());
        addDaysLabel(form);

        final int[] mask = {isNew ? 0x7F : r.dayMask};
        final int[] startMin = {isNew ? 1380 : r.startMinute};
        final int[] endMin = {isNew ? 180 : r.endMinute};

        wireSchedule(form, mask, startMin, endMin);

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
        host.applyWindow(dlg, 0.86f);
        dlg.show();

        cancel.setOnClickListener(v -> {
            dlg.dismiss();
            host.openManager();
        });
        okBtn.setOnClickListener(v -> saveRule(isNew, r, nameEt, mask, startMin, endMin,
                ruleModel, ruleBase, ruleKey, ruleThink, dlg));
    }

    private void saveRule(boolean isNew, AutoReplyRule r, EditText nameEt,
                          int[] mask, int[] startMin, int[] endMin,
                          String[] ruleModel, String[] ruleBase, String[] ruleKey,
                          int[] ruleThink, final Dialog dlg) {
        if (mask[0] == 0) {
            host.toast(com.linyuan.app.core.TaskFormText.atLeastOneDay());
            return;
        }
        r.name = nameEt.getText().toString().trim();
        if (r.name.isEmpty()) {
            r.name = com.linyuan.app.core.TaskFormText.defaultRuleName();
        }
        r.dayMask = mask[0];
        r.startMinute = startMin[0];
        r.endMinute = endMin[0];

        r.model = ruleModel[0] == null ? "" : ruleModel[0];
        r.baseUrl = ruleBase[0] == null ? "" : ruleBase[0];
        r.apiKey = ruleKey[0] == null ? "" : ruleKey[0];
        r.thinkLevel = ruleThink[0];
        if (isNew) {
            r.enabled = true;
        }
        AutoReplyRule.upsert(ctx, r);
        dlg.dismiss();
        host.toast(isNew ? com.linyuan.app.core.TaskFormText.ruleCreated(r.describe())
                : com.linyuan.app.core.TaskFormText.saved());
        host.openManager();
    }

    /** 日期选择 + 快捷行 + 起止时间 + 预览，并先跑一次让预览有值。 */
    private void wireSchedule(LinearLayout form, final int[] mask, final int[] startMin,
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

    private LinearLayout buildEditorRoot() {
        LinearLayout root = new LinearLayout(ctx);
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
    private LinearLayout addForm(LinearLayout root) {
        ScrollView sv = new ScrollView(ctx);
        LinearLayout form = new LinearLayout(ctx);
        form.setOrientation(LinearLayout.VERTICAL);
        sv.addView(form);
        root.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return form;
    }

    private void addDaysLabel(LinearLayout form) {
        TextView dl = new TextView(ctx);
        dl.setText(com.linyuan.app.core.TaskScheduleText.daysLabel());
        dl.setTextColor(host.col(R.color.muted));
        dl.setTextSize(11);
        dl.setPadding(0, host.dp(12), 0, host.dp(4));
        form.addView(dl);
    }

    private void buildDayPicker(LinearLayout form, final int[] mask,
                                final Runnable[] refreshAll, final Button[] dayBtns) {
        final int DAY_BTN = host.dp(44);
        LinearLayout dayRow1 = new LinearLayout(ctx);
        LinearLayout dayRow2 = new LinearLayout(ctx);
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
            if (i < 4) {
                dayRow1.addView(b, blp);
            } else {
                dayRow2.addView(b, blp);
            }
        }
        form.addView(dayRow1);
        LinearLayout.LayoutParams r2lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        r2lp.setMargins(0, host.dp(6), 0, 0);
        form.addView(dayRow2, r2lp);
    }

    private void buildDayQuickRow(LinearLayout form, final int[] mask, final Runnable[] refreshAll) {
        LinearLayout quick = new LinearLayout(ctx);
        quick.setGravity(Gravity.START);
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qlp.setMargins(0, host.dp(8), 0, 0);

        Button qNone = host.smallButton(com.linyuan.app.core.AutoReplyText.quickClear());
        qNone.setTextColor(host.col(R.color.muted));
        qNone.setBackgroundResource(R.drawable.btn_day_off);
        qNone.setOnClickListener(v -> {
            mask[0] = 0;
            refreshAll[0].run();
        });
        Button qAll = host.smallButton(com.linyuan.app.core.AutoReplyText.quickEveryDay());
        qAll.setTextColor(host.col(R.color.accent));
        qAll.setBackgroundResource(R.drawable.btn_day_off);
        qAll.setOnClickListener(v -> {
            mask[0] = 0x7F;
            refreshAll[0].run();
        });
        Button qWork = host.smallButton(com.linyuan.app.core.AutoReplyText.quickWorkday());
        qWork.setTextColor(host.col(R.color.accent));
        qWork.setBackgroundResource(R.drawable.btn_day_off);
        qWork.setOnClickListener(v -> {
            mask[0] = 0x1F;
            refreshAll[0].run();
        });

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
        final TextView startBtn = new TextView(ctx);
        startBtn.setTextColor(host.col(R.color.text));
        startBtn.setTextSize(13);
        startBtn.setBackgroundResource(R.drawable.bg_edit);
        startBtn.setPadding(host.dp(12), host.dp(12), host.dp(12), host.dp(12));
        ref[0] = startBtn;
        TextView sl = new TextView(ctx);
        sl.setText(labelText);
        sl.setTextColor(host.col(R.color.muted));
        sl.setTextSize(11);
        sl.setPadding(0, host.dp(12), 0, host.dp(4));
        form.addView(sl);
        startBtn.setOnClickListener(v -> pickTime(pickTitle, minutes[0],
                m -> {
                    minutes[0] = m;
                    refreshAll[0].run();
                }));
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

    /** 思考档位选择行；任务编辑器也复用这一份（唯一的差别只是初始档位）。 */
    void addThinkPickerRow(LinearLayout form, final TextView thinkBtn, final int[] ruleThink,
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
        thinkBtn.setOnClickListener(v -> host.showStyledListPicker(thinkBtn,
                com.linyuan.app.core.AutoReplyText.thinkPickerTitle(),
                ruleThinkItems, new String[ruleThinkItems.length], ruleThink[0] + 1, which -> {
                    ruleThink[0] = which - 1;
                    refreshThink.run();
                }));
        form.addView(thinkBtn, thlp);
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
        final TextView preview = new TextView(ctx);
        preview.setTextSize(12);
        preview.setTextColor(host.col(R.color.accent));
        preview.setPadding(0, host.dp(10), 0, 0);
        form.addView(preview);
        return preview;
    }

    /** 这条规则自己的模型（留空 = 跟随全局）。 */
    private void addRuleModelRow(LinearLayout form, final String[] ruleModel,
                                 final String[] ruleBase, final String[] ruleKey) {
        final TextView modelBtn = new TextView(ctx);
        final Runnable refreshModel = () -> {
            String show = (ruleModel[0] == null || ruleModel[0].isEmpty())
                    ? com.linyuan.app.core.TaskFormText.followGlobal() : ruleModel[0];
            modelBtn.setText(com.linyuan.app.core.TaskFormText.modelButton(show));
        };
        this.addModelPickerRow(form, modelBtn, ruleModel, ruleBase, ruleKey, refreshModel);
    }

    /** 这条规则自己的思考档位（-1 = 跟随全局）。 */
    private void addRuleThinkRow(LinearLayout form, final int[] ruleThink) {
        final TextView thinkBtn = new TextView(ctx);
        final Runnable refreshThink = () -> {
            String show = ruleThink[0] < 0 ? com.linyuan.app.core.TaskFormText.followGlobal()
                    : ReasoningNegotiator.levelName(ruleThink[0]);
            thinkBtn.setText(com.linyuan.app.core.TaskFormText.thinkButton(show));
        };
        this.addThinkPickerRow(form, thinkBtn, ruleThink, refreshThink);
    }

    /** 底部「取消 / 创建(保存)」一行，返回 {取消, 确认}；点击事件由调用方接线。 */
    private Button[] addEditorButtons(LinearLayout root, boolean isNew) {
        LinearLayout row = new LinearLayout(ctx);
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
}