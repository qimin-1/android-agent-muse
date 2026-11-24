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
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.data.SubAgentStore;

import java.util.List;

/** 子智能体的「任务记录」弹窗（r625 从 SubAgentManagerPanel 外提，界面与文案不变）。 */
final class SubAgentLogSheet {

    interface Host {
        int dp(int v);

        int col(int res);

        void toast(String msg);

        void showStyledConfirm(String title, String message, String ok, boolean danger, Runnable onOk);

        int dialogWidthPx(float ratio);

        String callerName(String id);

        TextView makeSheetButton(String text);

        TextView makeLogLine(String label, String body);
    }

    private final Activity act;
    private final Host host;

    SubAgentLogSheet(Activity act, Host host) {
        this.act = act;
        this.host = host;
    }

    void show(final String agentId, final SubAgentStore.Sub s) {
        final Dialog d = new Dialog(act);
        LinearLayout root = buildSheetRoot(act, host);
        root.addView(buildLogHead(d, agentId, s));
        addLogScroll(root, s);
        root.addView(buildCloseRow(d));
        showSheetDialog(d, root, host);
    }

    /** 子智能体相关弹窗共用的外壳：竖排、18dp 圆角、1dp 描边、16/12/16/10 内边距。 */
    static LinearLayout buildSheetRoot(Activity act, Host ui) {
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ui.col(R.color.surface));
        bg.setCornerRadius(ui.dp(18));
        bg.setStroke(ui.dp(1), ui.col(R.color.border));
        root.setBackground(bg);
        root.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(10));
        return root;
    }

    /** 头部：📒 + 子智能体名（吃满剩余宽度，单行截断）+ 清空（二次确认后清库并重开本弹窗）。 */
    private LinearLayout buildLogHead(final Dialog d, final String agentId,
                                      final SubAgentStore.Sub s) {
        LinearLayout head = new LinearLayout(act);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = new TextView(act);
        t.setText(SubAgentManagerText.logTitle(s.name));
        t.setTextColor(host.col(R.color.text));
        t.setTextSize(15);
        t.setTypeface(null, Typeface.BOLD);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        head.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView clear = host.makeSheetButton(SubAgentManagerText.clearButton());
        clear.setTextColor(host.col(R.color.danger));
        clear.setOnClickListener(v -> host.showStyledConfirm(SubAgentManagerText.clearTitle(),
                SubAgentManagerText.clearMessage(s.name), SubAgentManagerText.clearButton(), true, () -> {
                    SubAgentLog.clear(act, s.id);
                    host.toast(SubAgentManagerText.clearedToast());
                    d.dismiss();
                    show(agentId, s);
                }));
        head.addView(clear);
        return head;
    }

    /** 记录列表：限高 68% 屏高再减 150dp 的滚动区，挂进 root 后填条目。 */
    private void addLogScroll(LinearLayout root, SubAgentStore.Sub s) {
        final LinearLayout listBox = new LinearLayout(act);
        listBox.setOrientation(LinearLayout.VERTICAL);
        MaxHeightScrollView sc = new MaxHeightScrollView(act);
        sc.setMaxHeightPx((int) (act.getResources().getDisplayMetrics().heightPixels * 0.68f)
                - host.dp(150));
        sc.addView(listBox);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMargins(0, host.dp(8), 0, 0);
        root.addView(sc, slp);

        buildLog(listBox, s);
    }

    /** 底部关闭行：右对齐、上方 8dp、ghost 底。 */
    private LinearLayout buildCloseRow(final Dialog d) {
        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, host.dp(8), 0, 0);
        row.setLayoutParams(rlp);
        TextView close = host.makeSheetButton(CommonLabels.close());
        close.setTextColor(host.col(R.color.muted));
        close.setBackgroundResource(R.drawable.btn_ghost);
        close.setOnClickListener(v -> d.dismiss());
        row.addView(close);
        return row;
    }

    /** 透明底、宽度 92%、高度自适应，然后显示。 */
    static void showSheetDialog(Dialog d, LinearLayout root, Host ui) {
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

    private void buildLog(LinearLayout list, SubAgentStore.Sub s) {
        list.removeAllViews();
        List<SubAgentLog.Run> runs = SubAgentLog.list(act, s.id);
        if (runs.isEmpty()) {
            list.addView(emptyLogView());
            return;
        }
        for (SubAgentLog.Run r : runs) {
            list.addView(buildLogCard(r));
        }
    }

    private TextView emptyLogView() {
        TextView empty = new TextView(act);
        empty.setText(SubAgentManagerText.empty());
        empty.setTextColor(host.col(R.color.faint));
        empty.setTextSize(12);
        empty.setPadding(host.dp(4), host.dp(6), host.dp(4), host.dp(10));
        return empty;
    }

    private LinearLayout buildLogCard(SubAgentLog.Run r) {
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cb = new GradientDrawable();
        cb.setColor(host.col(R.color.bg));
        cb.setCornerRadius(host.dp(12));
        cb.setStroke(host.dp(1), r.ok() ? host.col(R.color.border) : host.col(R.color.danger));
        card.setBackground(cb);
        card.setPadding(host.dp(10), host.dp(8), host.dp(10), host.dp(8));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.setMargins(0, 0, 0, host.dp(6));
        card.setLayoutParams(cp);

        final TextView arrow = new TextView(act);
        card.addView(buildLogHead(r, arrow));
        final LinearLayout detail = buildLogDetail(r);
        card.addView(detail);

        card.setOnClickListener(v -> {
            boolean open = detail.getVisibility() != View.VISIBLE;
            detail.setVisibility(open ? View.VISIBLE : View.GONE);
            arrow.setText(open ? "▾" : "▸");
        });
        return card;
    }

    @android.annotation.SuppressLint("SetTextI18n")
    private LinearLayout buildLogHead(SubAgentLog.Run r, TextView arrow) {
        LinearLayout head = new LinearLayout(act);
        head.setGravity(Gravity.CENTER_VERTICAL);

        arrow.setText("▸");
        arrow.setTextColor(host.col(R.color.muted));
        arrow.setTextSize(11);
        arrow.setPadding(0, 0, host.dp(5), 0);
        head.addView(arrow);

        String mark = "ok".equals(r.outcome) ? "✅" : ("part".equals(r.outcome) ? "⚠️" : "❌");
        TextView title = new TextView(act);
        title.setText(mark + " " + briefText(r.task, 30));
        title.setTextColor(host.col(R.color.text));
        title.setTextSize(12);
        title.setTypeface(null, Typeface.BOLD);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        head.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView when = new TextView(act);
        when.setText(SubAgentLog.fmtTime(r.at)
                + (SubAgentLog.fmtCost(r.costMs).isEmpty() ? "" : " · " + SubAgentLog.fmtCost(r.costMs)));
        when.setTextColor(host.col(R.color.faint));
        when.setTextSize(10);
        when.setPadding(host.dp(6), 0, 0, 0);
        head.addView(when);
        return head;
    }

    private LinearLayout buildLogDetail(SubAgentLog.Run r) {
        final LinearLayout detail = new LinearLayout(act);
        detail.setOrientation(LinearLayout.VERTICAL);
        detail.setVisibility(View.GONE);

        TextView taskLine = host.makeLogLine(SubAgentManagerText.logCaller(), host.callerName(r.caller));
        detail.addView(taskLine);
        detail.addView(host.makeLogLine(SubAgentManagerText.logTask(), r.task));
        detail.addView(host.makeLogLine(SubAgentManagerText.logResult(), SubAgentManagerText.outcome(r.outcome)));
        if (notBlank(r.summary)) {
            detail.addView(host.makeLogLine(SubAgentManagerText.logSummary(), r.summary));
        }
        for (int i = 0; i < r.steps.size(); i++) {
            SubAgentLog.Node n = r.steps.get(i);
            detail.addView(host.makeLogLine(SubAgentManagerText.logNode(i + 1, SubAgentLog.typeName(n.type)),
                    joinNonBlank(n.judge, n.action, n.result, n.remark)));
        }
        if (notBlank(r.lesson)) {
            detail.addView(host.makeLogLine(SubAgentManagerText.logLesson(), r.lesson));
        }
        return detail;
    }

    private static boolean notBlank(String s) { return s != null && !s.trim().isEmpty(); }

    private static String joinNonBlank(String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (!notBlank(p)) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append(p.trim());
        }
        return sb.toString();
    }

    private static String briefText(String s, int max) {
        if (s == null) {
            return "";
        }
        String t = s.replace('\n', ' ').trim();
        return t.length() <= max ? t : t.substring(0, max) + SubAgentManagerText.ellipsis();
    }
}