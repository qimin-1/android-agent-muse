package com.linyuan.app.ui;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.DshTaskText;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.dsh.DshControlText;

/** 主对话/通话里那条「💻 电脑任务」卡片：状态、结果预览、取消/详情/重发。 */
public final class DshTaskCard {

    public interface Host {
        Activity activity();

        int dp(int value);

        int col(int colorRes);

        AppDatabase.DshTask task(String taskId);

        String statusLabel(String status);

        String shortSession(String sessionId);

        Button smallGhost(String text);

        boolean cancelTask(String requestId);

        void showDetail(AppDatabase.DshTask task);

        String resend(String title, String prompt);

        void toast(String msg);
    }

    private DshTaskCard() { }

    public static void add(final Host host, LinearLayout container, long msgId, String taskId) {
        AppDatabase.DshTask t = host.task(taskId);
        String status = t == null ? "error" : t.status;

        LinearLayout wrapper = buildWrapper(host, msgId);
        LinearLayout card = buildCard(host);
        wrapper.addView(card);

        addHead(host, card, status);
        addTitle(host, card, t);

        String body = resolveBody(t, status);
        addPreview(host, card, status, body);
        addSessionLine(host, card, t);
        addActions(host, card, t, status);

        container.addView(wrapper);
    }

    private static LinearLayout buildWrapper(Host host, long msgId) {
        Activity act = host.activity();
        LinearLayout wrapper = new LinearLayout(act);
        wrapper.setTag("msg_" + msgId);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.setMargins(host.dp(2), host.dp(2), host.dp(2), host.dp(12));
        wrapper.setLayoutParams(wlp);
        return wrapper;
    }

    private static LinearLayout buildCard(Host host) {
        LinearLayout card = new LinearLayout(host.activity());
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(host.col(R.color.surface));
        bg.setCornerRadius(host.dp(14));
        bg.setStroke(host.dp(1), host.col(R.color.accentLine));
        card.setBackground(bg);
        card.setPadding(host.dp(14), host.dp(12), host.dp(14), host.dp(12));
        return card;
    }

    private static void addHead(Host host, LinearLayout card, String status) {
        Activity act = host.activity();
        LinearLayout head = new LinearLayout(act);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView icon = new TextView(act);
        icon.setText(DshControlText.taskDetailTitle(null));
        icon.setTextColor(host.col(R.color.accent));
        icon.setTextSize(13);
        icon.setTypeface(null, Typeface.BOLD);
        head.addView(icon);
        View spacer = new View(act);
        head.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        TextView chip = new TextView(act);
        chip.setText(host.statusLabel(status));
        chip.setTextSize(10.5f);
        chip.setPadding(host.dp(8), host.dp(3), host.dp(8), host.dp(3));
        GradientDrawable chipBg = new GradientDrawable();
        boolean bad = "error".equals(status);
        boolean ok = "done".equals(status);
        chipBg.setColor(bad ? host.col(R.color.dangerSoft)
                : (ok ? 0x1422C55E : host.col(R.color.accentSoft)));
        chipBg.setCornerRadius(host.dp(8));
        chip.setTextColor(bad ? host.col(R.color.danger)
                : (ok ? 0xFF22C55E : host.col(R.color.accent)));
        chip.setBackground(chipBg);
        head.addView(chip);
        card.addView(head);
    }

    private static void addTitle(Host host, LinearLayout card, AppDatabase.DshTask t) {
        TextView title = new TextView(host.activity());
        title.setText(t == null ? DshTaskCardText.missingInfo()
                : (t.title == null || t.title.isEmpty() ? DshTaskCardText.untitled() : t.title));
        title.setTextColor(host.col(R.color.text));
        title.setTextSize(14.5f);
        title.setTypeface(null, Typeface.BOLD);
        title.setPadding(0, host.dp(8), 0, 0);
        card.addView(title);
    }

    /** 结果区正文：失败显示错误，成功显示结果；还没跑完时给一句占位话。 */
    private static String resolveBody(AppDatabase.DshTask t, String status) {
        String body = "";
        if (t != null) {
            if ("error".equals(status)) body = t.error;
            else if (t.result != null && !t.result.trim().isEmpty()) body = t.result.trim();
        }
        if (body.isEmpty()) {
            if ("queued".equals(status)) body = DshTaskCardText.handingOver();
            else if ("running".equals(status)) body = DshTaskCardText.runningOnPc();
        }
        return body;
    }

    private static void addPreview(Host host, LinearLayout card, String status, String body) {
        if (body.isEmpty()) return;
        Activity act = host.activity();
        TextView preview = new TextView(act);
        String shown = body.length() > 900 ? body.substring(0, 900) + "…" : body;
        preview.setText("error".equals(status) ? shown
                : MarkdownRenderer.render(shown, host.col(R.color.text2),
                        host.col(R.color.muted), host.col(R.color.accent), false));
        preview.setTextColor(host.col(R.color.text2));
        preview.setTextSize(12.5f);
        preview.setLineSpacing(0f, 1.18f);
        preview.setTextIsSelectable(true);
        preview.setPadding(0, host.dp(7), 0, 0);
        card.addView(preview);
    }

    private static void addSessionLine(Host host, LinearLayout card, AppDatabase.DshTask t) {
        if (t == null || t.sessionId == null || t.sessionId.isEmpty()) return;
        TextView session = new TextView(host.activity());
        session.setText(DshTaskCardText.sessionPrefix() + host.shortSession(t.sessionId)
                + (t.dshTaskId == null ? "" : " · " + host.shortSession(t.dshTaskId)));
        session.setTextColor(host.col(R.color.faint));
        session.setTextSize(10);
        session.setPadding(0, host.dp(7), 0, 0);
        card.addView(session);
    }

    /** 取消 / 任务详情 / 重发：按状态挂按钮，一个都没挂上就不加这一行。 */
    private static void addActions(Host host, LinearLayout card, AppDatabase.DshTask t, String status) {
        Activity act = host.activity();
        LinearLayout actions = new LinearLayout(act);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END);
        actions.setPadding(0, host.dp(8), 0, 0);
        if (t != null) {
            if (("queued".equals(status) || "running".equals(status)) && t.dshTaskId != null) {
                Button cancel = host.smallGhost(DshTaskCardText.cancel());
                cancel.setOnClickListener(v -> {
                    if (host.cancelTask(t.requestId)) host.toast(DshTaskCardText.cancelSent());
                    else host.toast(DshTaskCardText.cancelFailed());
                });
                actions.addView(cancel);
            }
            if ("done".equals(status) || "error".equals(status) || "cancelled".equals(status)) {
                Button detail = host.smallGhost(DshTaskCardText.detail());
                final AppDatabase.DshTask ft = t;
                detail.setOnClickListener(v -> host.showDetail(ft));
                actions.addView(detail);
            }
            if ("error".equals(status) || "cancelled".equals(status)) {
                Button retry = host.smallGhost(DshTaskCardText.resend());
                final AppDatabase.DshTask ft = t;
                retry.setOnClickListener(v -> {
                    String r = host.resend(ft.title, ft.prompt);
                    host.toast(DshTaskText.deliveredOk(r) ? DshTaskCardText.resent() : r);
                });
                actions.addView(retry);
            }
        }
        if (actions.getChildCount() > 0) card.addView(actions);
    }
}
