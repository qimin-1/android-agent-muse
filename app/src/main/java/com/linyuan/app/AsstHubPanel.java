package com.linyuan.app;

import android.app.Dialog;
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

import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.data.AssistTimerStore;
import com.linyuan.app.data.SubAgentStore;
import com.linyuan.app.assistant.AsstProviderStore;

import java.util.ArrayList;
import java.util.List;

/** 助手「＋」第二页的智能体卡片网格与「主助手」弹窗（r627 从 AssistantPanel 外提）。 */
final class AsstHubPanel {

    interface Host {
        MainActivity activity();

        String model();

        void model(String m);

        String baseUrl();

        void baseUrl(String b);

        String apiKey();

        void apiKey(String k);

        void saveConfig();

        void refreshThinkLabel();

        void refreshModelLine();

        List<String> mainGrantedTools();

        void showMainToolPicker();

        void showSubAgents(Runnable refresh);

        void showRolePrompt(String agentId, String name, Runnable refresh);

        void showProviders(Runnable refresh);

        void showTimerSheet(Runnable refresh);

        void hidePlusPanel();

        String rolePromptOf(String id);

        String agentName(String id);

        String activeAgent();
    }

    private final Host host;

    AsstHubPanel(Host host) {
        this.host = host;
    }

    private MainActivity act() { return host.activity(); }

    void buildAgentGrid(LinearLayout grid, final Runnable refresh) {
        grid.removeAllViews();
        List<View> cells = new ArrayList<>();
        // 「主助手」卡搬去第一页那个按钮了（用户 2026-10-20 定），这个位置让给「感知树」
        // （感知树原来在第三页）；「助手的工具」并进「主助手」弹窗，不再单独一张卡。
        cells.add(perceptionCell());
        cells.add(subAgentsCell(refresh));
        cells.add(rolePromptCell(refresh));
        cells.add(asstProviderCell(refresh));
        cells.add(timerCell(refresh));

        final int cols = 2;
        final int cardH = act().dp(44);
        for (int i = 0; i < cells.size(); i += cols) {
            int n = Math.min(cols, cells.size() - i);
            LinearLayout row = new LinearLayout(act());
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = 0; j < n; j++) {
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                        0, cardH, 1f);
                if (j < n - 1) {
                    clp.setMarginEnd(act().dp(6));
                }
                row.addView(cells.get(i + j), clp);
            }
            if (n < cols) {
                row.addView(new View(act()), new LinearLayout.LayoutParams(
                        0, cardH, 1f));
            }
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, cardH);
            rlp.setMargins(0, 0, 0, act().dp(6));
            grid.addView(row, rlp);
        }
    }

    /** 感知树（原来在第三页的按钮；用户 2026-10-20 让挪到第二页原来「主助手」卡的位置）。 */
    private View perceptionCell() {
        View card = mkAgentCard(AssistantText.perceptionTitle(), AssistantText.openHint(), false, true);
        card.setOnClickListener(v -> {
            host.hidePlusPanel();
            act().openPerceptionRecords();
        });
        return card;
    }

    /**
     * 「主助手」弹窗（用户 2026-10-20 定）：点第一页那个按钮弹出来，里面两件事 ——
     * 「服务商 / 模型」和「助手的工具授权」。点哪一行再弹它自己的弹窗，
     * 返回时只退一层（都是 Dialog，系统天然一层一层退）。
     */
    void showHub() {
        final Dialog d = new Dialog(act());
        LinearLayout root = buildHubShell();
        addProviderRow(root);
        addToolRow(root);
        addCloseRow(d, root);
        showWindow(d, root);
    }

    /** 弹窗外壳：竖向卡片 + 标题「主助手」。 */
    private LinearLayout buildHubShell() {
        LinearLayout root = new LinearLayout(act());
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(act().col(R.color.surface));
        bg.setCornerRadius(act().dp(18));
        bg.setStroke(act().dp(1), act().col(R.color.border));
        root.setBackground(bg);
        root.setPadding(act().dp(14), act().dp(12), act().dp(14), act().dp(10));

        TextView title = new TextView(act());
        title.setText(AssistantText.hubTitle());                       // 不带机器人表情（用户 2026-10-20 定）
        title.setTextColor(act().col(R.color.text));
        title.setTextSize(15);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);
        return root;
    }

    /** ① 服务商 / 模型（从第一页那个位置搬进来）。 */
    private void addProviderRow(LinearLayout root) {
        final String[] mo = {host.model()};
        final String[] bo = {host.baseUrl()};
        final String[] ko = {host.apiKey()};
        View provCard = mkAgentCard(AssistantText.providerCardTitle(),
                notBlank(host.model()) ? shortModel(host.model()) : AssistantText.followMain(), false, true);
        provCard.setOnClickListener(v -> act().showProviderModelPicker(mo, bo, ko, () -> {
            host.model(mo[0]);
            host.baseUrl(bo[0]);
            host.apiKey(ko[0]);
            host.saveConfig();
            host.refreshThinkLabel();
            host.refreshModelLine();
            act().toast(AssistantText.assistantWillUse(host.model()));
        }));
        LinearLayout.LayoutParams c1 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, act().dp(48));
        c1.setMargins(0, act().dp(10), 0, 0);
        root.addView(provCard, c1);
    }

    /** ② 助手的工具授权（原来第二页那张单独的卡，并进来）。 */
    private void addToolRow(LinearLayout root) {
        View toolCard = mkAgentCard(AssistantText.toolCardTitle(),
                AssistantText.toolCountSub(host.mainGrantedTools().size()), false, true);
        toolCard.setOnClickListener(v -> host.showMainToolPicker());
        LinearLayout.LayoutParams c2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, act().dp(48));
        c2.setMargins(0, act().dp(6), 0, 0);
        root.addView(toolCard, c2);
    }

    /** 底部「关闭」按钮（右对齐）。 */
    private void addCloseRow(Dialog d, LinearLayout root) {
        TextView close = sheetBtn(CommonLabels.close());
        close.setOnClickListener(v -> d.dismiss());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, act().dp(10), 0, 0);
        clp.gravity = Gravity.END;
        root.addView(close, clp);
    }

    /** 透明底、固定宽度、按内容高，然后弹出。 */
    private void showWindow(Dialog d, LinearLayout root) {
        d.setContentView(root);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = d.getWindow().getAttributes();
            lp.width = act().dialogWidthPx(0.88F);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            d.getWindow().setAttributes(lp);
        }
        d.show();
    }

    View mkAgentCard(String title, String sub, boolean current, boolean action) {
        LinearLayout card = new LinearLayout(act());
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cb = new GradientDrawable();
        cb.setColor(act().col(R.color.bg));
        cb.setCornerRadius(act().dp(14));
        cb.setStroke(act().dp(current ? 2 : 1),
                act().col(current ? R.color.accent : R.color.border));
        card.setBackground(cb);
        card.setPadding(act().dp(9), act().dp(6), act().dp(9), act().dp(6));
        card.setMinimumHeight(act().dp(44));

        TextView t = new TextView(act());
        t.setText(title);
        t.setTextColor(act().col(current || action ? R.color.accent : R.color.text));
        t.setTextSize(13);
        t.setTypeface(null, Typeface.BOLD);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        card.addView(t);

        TextView s = new TextView(act());
        s.setText(sub);
        s.setTextColor(act().col(R.color.muted));
        s.setTextSize(10);
        s.setPadding(0, act().dp(2), 0, 0);
        s.setMaxLines(1);
        s.setEllipsize(android.text.TextUtils.TruncateAt.END);
        card.addView(s);
        return card;
    }

    private View subAgentsCell(final Runnable refresh) {
        int n = SubAgentStore.list(act(), host.activeAgent()).size();
        String sub = AssistantText.subAgentsSub(n);
        View card = mkAgentCard(AssistantText.subAgentsTitle(), sub, false, true);
        card.setOnClickListener(v -> host.showSubAgents(refresh));
        return card;
    }

    private View rolePromptCell(final Runnable refresh) {
        final String rp = host.rolePromptOf(host.activeAgent());
        String sub = AssistantText.roleSub(notBlank(rp));
        View card = mkAgentCard(AssistantText.roleCardTitle(), sub, false, true);
        card.setOnClickListener(v ->
                host.showRolePrompt(host.activeAgent(), host.agentName(host.activeAgent()), refresh));
        return card;
    }

    private View asstProviderCell(final Runnable refresh) {
        int n = AsstProviderStore.list(act()).size();
        String sub = AssistantText.asstProviderSub(n);
        View card = mkAgentCard(AssistantText.asstProviderTitle(), sub, false, true);
        card.setOnClickListener(v -> host.showProviders(refresh));
        return card;
    }

    /**
     * 「定时」卡片：主助手自己按时醒来干活。
     * 右边挂一个红色小气泡显示"没看过的失败次数"（跟微信那个一个意思）。
     */
    private View timerCell(final Runnable refresh) {
        View card = mkAgentCard(AssistantText.timerTitle(), timerSubtitle(), false, true);
        final FrameLayout wrap = new FrameLayout(act());
        wrap.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        attachTimerUnseenDot(wrap);
        wrap.setOnClickListener(v -> host.showTimerSheet(refresh));
        return wrap;
    }

    /** 卡片副标题：开关状态 + 时间点/自排数量。 */
    private String timerSubtitle() {
        boolean on = AssistTimerStore.enabled(act());
        List<String> times = AssistTimerStore.times(act());
        int selfN = AssistTimerStore.selfList(act()).size();
        String sub;
        if (!on) {
            sub = AssistantText.timerOff();
        } else if (times.isEmpty() && selfN == 0) {
            sub = AssistantText.timerOnNoTime();
        } else if (times.isEmpty()) {
            sub = AssistantText.timerSelfOnly(selfN);
        } else {
            StringBuilder s = new StringBuilder();
            if (!times.isEmpty()) {
                s.append(AssistantText.timerTimes(times.size()));
                String days = AssistTimerStore.daysRaw(act());
                s.append(AssistantText.timerDays(days));
            }
            if (selfN > 0) {
                if (s.length() > 0) {
                    s.append(" · ");
                }
                s.append(AssistantText.timerSelfJobs(selfN));
            }
            sub = s.toString();
        }
        return sub;
    }

    /** 没看过的失败次数红点，叠在卡片右上角。 */
    private void attachTimerUnseenDot(FrameLayout wrap) {
        int unseen = AssistTimerStore.failUnseen(act());
        if (unseen > 0) {
            TextView dot = new TextView(act());
            dot.setText(unseen > 99 ? AssistantText.dotCap() : String.valueOf(unseen));
            dot.setTextColor(act().col(R.color.onAccent));
            dot.setTextSize(9);
            dot.setTypeface(null, Typeface.BOLD);
            dot.setGravity(Gravity.CENTER);
            GradientDrawable db = new GradientDrawable();
            db.setColor(act().col(R.color.danger));
            db.setCornerRadius(act().dp(999));
            dot.setBackground(db);
            int w = act().dp(16);
            dot.setMinWidth(w);
            dot.setMinimumWidth(w);
            dot.setPadding(act().dp(4), 0, act().dp(4), 0);
            FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, w);
            dlp.gravity = Gravity.END | Gravity.TOP;
            dlp.setMargins(0, act().dp(-4), act().dp(2), 0);
            wrap.addView(dot, dlp);
        }
    }

    private TextView sheetBtn(String text) {
        TextView b = new TextView(act());
        b.setText(text);
        b.setTextColor(act().col(R.color.text));
        b.setTextSize(12);
        b.setBackgroundResource(R.drawable.btn_secondary);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setEllipsize(android.text.TextUtils.TruncateAt.END);
        b.setPadding(act().dp(10), act().dp(6), act().dp(10), act().dp(6));
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        return b;
    }

    private static boolean notBlank(String s) { return s != null && !s.trim().isEmpty(); }

    static String shortModel(String m) {
        if (m == null) {
            return "";
        }
        String s = m.trim();
        int i = s.lastIndexOf('/');
        if (i >= 0 && i < s.length() - 1) {
            s = s.substring(i + 1);
        }
        return s.length() > 18 ? s.substring(0, 18) + "…" : s;
    }
}