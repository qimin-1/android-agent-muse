package com.linyuan.app.ui;

import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.core.TaskScheduler;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.groupchat.AutoReply;
import com.linyuan.app.groupchat.AutoReplyRule;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

/** 任务页的两个列表弹窗：自动回复管理与卡片（时段/定时任务）。 */
final class TaskCardViews {

    private final TaskPanel p;

    TaskCardViews(TaskPanel p) {
        this.p = p;
    }

    void showAutoReplyManager() {
        final Dialog dlg = new Dialog(p.activity());
        LinearLayout root = buildAutoReplyManagerRoot();

        final Switch master = p.buildAutoReplyTopBar(root);

        addHiddenHint(root);

        final TextView perm = addPermHint(root);
        addLastEventLine(root);

        addNewRuleButton(root, dlg);
        LinearLayout list = addRuleList(root);
        addRuleListContent(list, dlg);

        Button cBtn = addManagerCloseRow(root);

        dlg.setContentView(root);
        p.applyDialogWindow(dlg, 0.84f);

        cBtn.setOnClickListener(v -> {
            dlg.dismiss();
            p.showTaskManager();
        });

        p.wireMasterSwitch(master, perm);

        dlg.show();
    }

    private LinearLayout buildAutoReplyManagerRoot() {
        LinearLayout root = new LinearLayout(p);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(p.host.col(R.color.surface));
        bg.setCornerRadius(p.host.dp(20));
        bg.setStroke(p.host.dp(1), p.host.col(R.color.border));
        root.setBackground(bg);
        root.setPadding(p.host.dp(16), p.host.dp(16), p.host.dp(16), p.host.dp(12));
        return root;
    }

    /** 预留的一段说明位（目前恒隐藏，保留占位）。 */
    private void addHiddenHint(LinearLayout root) {
        TextView hint = new TextView(p);
        hint.setVisibility(android.view.View.GONE);
        hint.setTextColor(p.host.col(R.color.muted));
        hint.setTextSize(11);
        hint.setLineSpacing(p.host.dp(3), 1f);
        hint.setPadding(0, p.host.dp(8), 0, 0);
        root.addView(hint);
    }

    private TextView addPermHint(LinearLayout root) {
        final TextView perm = new TextView(p);
        perm.setTextSize(11);
        perm.setLineSpacing(p.host.dp(3), 1f);
        perm.setPadding(0, p.host.dp(8), 0, 0);
        root.addView(perm);
        p.refreshAutoReplyPermHint(perm);
        return perm;
    }

    private void addLastEventLine(LinearLayout root) {
        final TextView lastEv = new TextView(p);
        lastEv.setTextSize(11);
        lastEv.setLineSpacing(p.host.dp(3), 1f);
        lastEv.setPadding(0, p.host.dp(8), 0, 0);
        p.refreshAutoReplyLastEvent(lastEv);
        root.addView(lastEv);
    }

    private void addNewRuleButton(LinearLayout root, final Dialog dlg) {
        LinearLayout barRow = new LinearLayout(p);
        barRow.setGravity(Gravity.END);
        LinearLayout.LayoutParams brlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brlp.setMargins(0, p.host.dp(10), 0, 0);
        Button add = p.host.primaryBtn(com.linyuan.app.core.AutoReplyText.newRuleButton(),
                p.host.col(R.color.onAccent));
        add.setOnClickListener(v -> {
            dlg.dismiss();
            p.showAutoReplyEditor(null);
        });
        barRow.addView(add);
        root.addView(barRow, brlp);
    }

    private LinearLayout addRuleList(LinearLayout root) {
        ScrollView sv = new ScrollView(p);
        LinearLayout list = new LinearLayout(p);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        slp.setMargins(0, p.host.dp(10), 0, 0);
        root.addView(sv, slp);
        return list;
    }

    private void addRuleListContent(LinearLayout list, Dialog dlg) {
        List<AutoReplyRule> rules = AutoReplyRule.list(p, false);
        if (rules.isEmpty()) {
            TextView empty = new TextView(p);
            empty.setText(com.linyuan.app.core.TaskFormText.ruleEmpty());
            empty.setTextColor(p.host.col(R.color.muted));
            empty.setTextSize(13);
            empty.setLineSpacing(p.host.dp(3), 1f);
            LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            elp.setMargins(0, p.host.dp(12), 0, 0);
            list.addView(empty, elp);
        } else {
            for (final AutoReplyRule r : rules) {
                this.addAutoReplyCard(list, dlg, r, false);
            }
        }
    }

    private Button addManagerCloseRow(LinearLayout root) {
        LinearLayout cRow = new LinearLayout(p);
        cRow.setGravity(Gravity.END);
        Button cBtn = p.host.ghostBtn(CommonLabels.close());
        cRow.addView(cBtn);
        root.addView(cRow);
        return cBtn;
    }

    void addAutoReplyCard(LinearLayout list, final Dialog dlg, final AutoReplyRule r,
                          final boolean masterNote) {
        LinearLayout card = buildAutoReplyCardShell(r);
        card.addView(buildAutoReplyTitle(r, masterNote));
        card.addView(buildAutoReplyWhen(r));
        card.addView(buildAutoReplyButtonRow(dlg, r, masterNote));

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, 0, 0, p.host.dp(10));
        list.addView(card, clp);
    }

    /** 时段卡片外壳：竖排、14dp 圆角、1dp 描边（启用/暂停用不同色）。 */
    private LinearLayout buildAutoReplyCardShell(AutoReplyRule r) {
        LinearLayout card = new LinearLayout(p);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cbg = new GradientDrawable();
        cbg.setColor(p.host.col(R.color.surface));
        cbg.setCornerRadius(p.host.dp(14));
        cbg.setStroke(p.host.dp(1), r.enabled ? p.host.col(R.color.border) : p.host.col(R.color.borderStrong));
        card.setBackground(cbg);
        card.setPadding(p.host.dp(14), p.host.dp(12), p.host.dp(14), p.host.dp(10));
        return card;
    }

    /** 标题：📱 + 名称 +（已暂停）+（总开关关着），暂停时字色转灰。 */
    private TextView buildAutoReplyTitle(AutoReplyRule r, boolean masterNote) {
        TextView title = new TextView(p);
        String nm = (r.name == null || r.name.isEmpty())
                ? com.linyuan.app.core.TaskFormText.defaultRuleName() : r.name;
        title.setText(com.linyuan.app.core.AutoReplyText.cardTitle(nm, r.enabled,
                masterNote && !AutoReply.enabled(p)));
        title.setTextColor(r.enabled ? p.host.col(R.color.text) : p.host.col(R.color.muted));
        title.setTextSize(15);
        title.setTypeface(null, Typeface.BOLD);
        return title;
    }

    /** 时段行：describe 文本 + 命中窗口且启用时追加窗口提示（文案在 whenLine）。 */
    private TextView buildAutoReplyWhen(AutoReplyRule r) {
        TextView when = new TextView(p);
        boolean nowIn = AutoReply.inTimeWindow(p, System.currentTimeMillis());
        when.setText(com.linyuan.app.core.AutoReplyText.whenLine(r.describe(), nowIn, r.enabled));
        when.setTextColor(nowIn && r.enabled ? p.host.col(R.color.accent) : p.host.col(R.color.text2));
        when.setTextSize(12);
        when.setPadding(0, p.host.dp(5), 0, 0);
        return when;
    }

    /** 右下操作行：删除（二次确认）/ 暂停启用 / 编辑，改动后回到来源页。 */
    private LinearLayout buildAutoReplyButtonRow(final Dialog dlg, final AutoReplyRule r,
                                                 final boolean masterNote) {
        LinearLayout row = new LinearLayout(p);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, p.host.dp(8), 0, 0);
        row.setLayoutParams(rlp);

        Button del = p.host.smallButton(CommonLabels.delete());
        del.setTextColor(p.host.col(R.color.danger));
        del.setOnClickListener(v -> p.host.showStyledConfirm(
                com.linyuan.app.core.AutoReplyText.deleteTitle(),
                com.linyuan.app.core.AutoReplyText.deleteBody(
                        (r.name == null || r.name.isEmpty())
                                ? com.linyuan.app.core.TaskFormText.defaultRuleName() : r.name,
                        r.describe()),
                CommonLabels.delete(), true, () -> {
                    AutoReplyRule.delete(p, r.id);
                    dlg.dismiss();
                    if (masterNote) {
                        p.showTaskManager();
                    } else {
                        p.showAutoReplyManager();
                    }
                }));
        row.addView(del);

        Button toggle = p.host.smallButton(com.linyuan.app.core.AutoReplyText.toggleLabel(r.enabled));
        toggle.setTextColor(p.host.col(R.color.accent));
        toggle.setOnClickListener(v -> {
            r.enabled = !r.enabled;
            AutoReplyRule.upsert(p, r);
            dlg.dismiss();
            if (masterNote) {
                p.showTaskManager();
            } else {
                p.showAutoReplyManager();
            }
            p.host.toast(com.linyuan.app.core.AutoReplyText.toggleToast(r.enabled));
        });
        row.addView(toggle);

        Button edit = p.host.smallButton(CommonLabels.edit());
        edit.setTextColor(p.host.col(R.color.accent));
        edit.setOnClickListener(v -> {
            dlg.dismiss();
            p.showAutoReplyEditor(r);
        });
        row.addView(edit);
        return row;
    }

    void buildTaskCard(LinearLayout list, final Dialog dlg, final AppDatabase.ScheduledTask t,
                       SimpleDateFormat fmt) {
        LinearLayout card = new LinearLayout(p);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(p.host.col(R.color.surface));
        bg.setCornerRadius(p.host.dp(14));
        bg.setStroke(p.host.dp(1), t.enabled ? p.host.col(R.color.border) : p.host.col(R.color.borderStrong));
        card.setBackground(bg);
        card.setPadding(p.host.dp(14), p.host.dp(12), p.host.dp(14), p.host.dp(10));

        this.addTaskCardHeader(card, t, fmt);

        this.addTaskCardButtons(card, dlg, t);

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, 0, 0, p.host.dp(10));
        list.addView(card, clp);
    }

    private void addTaskCardHeader(LinearLayout card, AppDatabase.ScheduledTask t, SimpleDateFormat fmt) {
        TextView title = new TextView(p);
        title.setText(com.linyuan.app.core.TaskCardText.title(t.title, t.enabled));
        title.setTextColor(t.enabled ? p.host.col(R.color.text) : p.host.col(R.color.muted));
        title.setTextSize(15);
        title.setTypeface(null, Typeface.BOLD);
        card.addView(title);

        TextView when = new TextView(p);
        long next = TaskScheduler.nextTriggerAt(t);
        when.setText(p.scheduleText(t) + (next > 0
                ? com.linyuan.app.core.TaskCardText.nextSuffix(fmt.format(new Date(next))) : ""));
        when.setTextColor(p.host.col(R.color.accent));
        when.setTextSize(11);
        when.setPadding(0, p.host.dp(4), 0, 0);
        card.addView(when);

        TextView prompt = new TextView(p);
        prompt.setText(com.linyuan.app.core.TaskCardText.promptLine(t.prompt));
        prompt.setTextColor(p.host.col(R.color.text2));
        prompt.setTextSize(12);
        prompt.setLineSpacing(p.host.dp(2), 1.1f);
        prompt.setPadding(0, p.host.dp(6), 0, 0);
        card.addView(prompt);

        TextView stat = new TextView(p);
        stat.setText(com.linyuan.app.core.TaskCardText.statusLine(t.runCount, t.failCount, t.onlyIfImportant));
        stat.setTextColor(p.host.col(R.color.faint));
        stat.setTextSize(10);
        stat.setPadding(0, p.host.dp(4), 0, 0);
        card.addView(stat);

        if ((t.model != null && !t.model.isEmpty()) || t.thinkLevel >= 0) {
            TextView mdl = new TextView(p);
            mdl.setText(com.linyuan.app.core.TaskCardText.modelLine(t.model, t.thinkLevel));
            mdl.setTextColor(p.host.col(R.color.accent));
            mdl.setTextSize(10);
            mdl.setPadding(0, p.host.dp(3), 0, 0);
            card.addView(mdl);
        }
    }

    private void addTaskCardButtons(LinearLayout card, final Dialog dlg,
                                    final AppDatabase.ScheduledTask t) {
        LinearLayout row = new LinearLayout(p);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, p.host.dp(8), 0, 0);
        row.setLayoutParams(rlp);

        Button del = p.host.smallButton(CommonLabels.delete());
        del.setTextColor(p.host.col(R.color.danger));
        del.setOnClickListener(v -> p.host.showStyledConfirm(
                com.linyuan.app.core.TaskCardText.deleteTitle(),
                com.linyuan.app.core.TaskCardText.deleteBody(t.title, p.scheduleText(t)),
                CommonLabels.delete(), true, () -> {
                    TaskScheduler.cancel(p, t.id);
                    p.host.db().deleteScheduledTask(t.id);

                    dlg.dismiss();
                    p.showTaskManager();
                }));
        row.addView(del);

        Button toggle = p.host.smallButton(com.linyuan.app.core.AutoReplyText.toggleLabel(t.enabled));
        toggle.setTextColor(p.host.col(R.color.accent));
        toggle.setOnClickListener(v -> {
            boolean nowEnabled = !t.enabled;
            p.host.db().setScheduledTaskEnabled(t.id, nowEnabled);
            if (nowEnabled) {
                AppDatabase.ScheduledTask fresh = p.host.db().getScheduledTask(t.id);
                TaskScheduler.schedule(p, fresh);
            } else {
                TaskScheduler.cancel(p, t.id);
            }
            dlg.dismiss();
            p.showTaskManager();
            p.host.toast(com.linyuan.app.core.AutoReplyText.taskToggleToast(nowEnabled));
        });
        row.addView(toggle);

        Button edit = p.host.smallButton(CommonLabels.edit());
        edit.setTextColor(p.host.col(R.color.accent));
        edit.setOnClickListener(v -> {
            dlg.dismiss();
            p.showTaskEditor(t);
        });
        row.addView(edit);
        card.addView(row);
    }
}