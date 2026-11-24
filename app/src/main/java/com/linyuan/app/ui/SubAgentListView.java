package com.linyuan.app.ui;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.data.SubAgentStore;

import java.util.List;

/**
 * 「子智能体」列表面板：空列表提示与每个智能体一张卡（名字 / 日志 / 编辑 / 删除）
 * （L-010 从 SubAgentManagerPanel 外提）。
 */
final class SubAgentListView {

    private final SubAgentManagerPanel p;

    private SubAgentListView(SubAgentManagerPanel p) { this.p = p; }

    static void build(SubAgentManagerPanel p, LinearLayout list, final String agentId,
                      final Runnable refresh, final Runnable onChanged) {
        new SubAgentListView(p).open(list, agentId, refresh, onChanged);
    }

    private void open(LinearLayout list, final String agentId,
                      final Runnable refresh, final Runnable onChanged) {
        list.removeAllViews();
        SubAgentStore.ensureBuiltins(p.act, agentId);
        List<SubAgentStore.Sub> subs = SubAgentStore.list(p.act, agentId);
        if (subs.isEmpty()) {
            addEmptySubList(list);
            return;
        }
        for (SubAgentStore.Sub s : subs) {
            LinearLayout card = buildSubCard(agentId, s, refresh, onChanged);
            list.addView(card);
        }
    }

    void addEmptySubList(LinearLayout list) {
        TextView empty = new TextView(p.act);
        empty.setText(SubAgentManagerText.empty());
        empty.setTextColor(p.host.col(R.color.faint));
        empty.setTextSize(12);
        empty.setPadding(p.host.dp(4), p.host.dp(6), p.host.dp(4), p.host.dp(10));
        list.addView(empty);
    }

    LinearLayout buildSubCard(final String agentId, SubAgentStore.Sub s,
                                      final Runnable refresh, final Runnable onChanged) {
        LinearLayout card = buildSubCardShell();
        addSubName(card, s);
        addSubLogButton(card, agentId, s);
        addSubEditButton(card, agentId, s, refresh);
        addSubDeleteButton(card, s, agentId, refresh, onChanged);
        return card;
    }

    LinearLayout buildSubCardShell() {
        LinearLayout card = new LinearLayout(p.act);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable cb = new GradientDrawable();
        cb.setColor(p.host.col(R.color.bg));
        cb.setCornerRadius(p.host.dp(12));
        cb.setStroke(p.host.dp(1), p.host.col(R.color.border));
        card.setBackground(cb);
        card.setPadding(p.host.dp(10), p.host.dp(8), p.host.dp(6), p.host.dp(8));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.setMargins(0, 0, 0, p.host.dp(6));
        card.setLayoutParams(cp);
        return card;
    }

    void addSubName(LinearLayout card, SubAgentStore.Sub s) {
        LinearLayout body = new LinearLayout(p.act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView name = new TextView(p.act);
        name.setText(SubAgentManagerText.cardName(s.name, s.usable()));
        name.setTextColor(s.usable() ? p.host.col(R.color.text) : p.host.col(R.color.danger));
        name.setTextSize(13);
        name.setTypeface(null, Typeface.BOLD);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        body.addView(name);
        card.addView(body);
    }

    void addSubLogButton(LinearLayout card, final String agentId, SubAgentStore.Sub s) {
        Button log = p.mkRowBtn(SubAgentManagerText.logButton(), p.host.col(R.color.searchAccent));
        log.setOnClickListener(v -> p.showSubAgentLog(agentId, s));
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.setMarginStart(p.host.dp(4));
        card.addView(log, llp);
    }

    void addSubEditButton(LinearLayout card, final String agentId, SubAgentStore.Sub s,
                                  final Runnable refresh) {
        Button edit = p.mkRowBtn(CommonLabels.edit(), p.host.col(R.color.accent));
        edit.setOnClickListener(v -> p.editSubAgent(agentId, s, refresh));
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        elp.setMarginStart(p.host.dp(4));
        card.addView(edit, elp);
    }

    void addSubDeleteButton(LinearLayout card, SubAgentStore.Sub s,
                                    final String agentId, final Runnable refresh,
                                    final Runnable onChanged) {
        Button del = p.mkRowBtn(CommonLabels.delete(), p.host.col(R.color.danger));
        if (s.fixed) {
            del.setVisibility(View.GONE);
        } else {
            del.setOnClickListener(v -> p.host.showStyledConfirm(SubAgentManagerText.deleteTitle(),
                    SubAgentManagerText.deleteMessage(s.name, p.host.agentName(agentId)),
                    CommonLabels.delete(), true, () -> {
                        SubAgentStore.delete(p.act, agentId, s.id);
                        p.host.toast(SubAgentManagerText.deletedToast());
                        refresh.run();
                        if (onChanged != null) onChanged.run();
                    }));
        }
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.setMarginStart(p.host.dp(2));
        card.addView(del, dlp);
    }
}
