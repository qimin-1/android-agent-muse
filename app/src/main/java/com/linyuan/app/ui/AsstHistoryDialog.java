package com.linyuan.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.data.AppDatabase;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 主动式助手的历史对话列表：切换、删除、编辑备注。 */
public final class AsstHistoryDialog {

    public interface Host {
        Activity activity();

        int dp(int value);

        int col(int colorRes);

        int dialogWidthPx(float fraction);

        boolean busy();

        long currentConversationId();

        List<AppDatabase.ConversationSummary> listConversations();

        void switchConversation(long conversationId);

        void confirmDelete(AppDatabase.ConversationSummary s, Runnable refresh, Dialog dlg);

        void editNote(AppDatabase.ConversationSummary s, Runnable refresh);

        void toast(String msg);
    }

    private AsstHistoryDialog() { }

    public static void show(final Host host) {
        final Activity act = host.activity();
        final Dialog d = new Dialog(act);
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(host.col(R.color.surface));
        bg.setCornerRadius(host.dp(20));
        bg.setStroke(host.dp(1), host.col(R.color.border));
        root.setBackground(bg);
        root.setPadding(host.dp(16), host.dp(16), host.dp(16), host.dp(12));

        final LinearLayout listBox = new LinearLayout(act);
        listBox.setOrientation(LinearLayout.VERTICAL);
        MaxHeightScrollView sc = new MaxHeightScrollView(act);
        sc.setMaxHeightPx((int) (act.getResources().getDisplayMetrics().heightPixels * 0.72f)
                - host.dp(120));
        sc.addView(listBox);
        root.addView(sc, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout row = new LinearLayout(act);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, host.dp(10), 0, 0);
        row.setLayoutParams(rlp);
        TextView close = mkSheetBtn(host, CommonLabels.close());
        close.setTextColor(host.col(R.color.muted));
        close.setBackgroundResource(R.drawable.btn_ghost);
        close.setMinimumHeight(host.dp(34));   // 不许被压扁（主对话那张历史弹窗同一处坑）
        close.setOnClickListener(v -> d.dismiss());
        row.addView(close);
        root.addView(row);

        final Runnable[] refresh = new Runnable[1];
        refresh[0] = () -> build(host, listBox, refresh[0], d);
        refresh[0].run();

        d.setContentView(root);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
            WindowManager.LayoutParams lp = d.getWindow().getAttributes();
            lp.width = host.dialogWidthPx(0.92F);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            d.getWindow().setAttributes(lp);
        }
        d.show();
    }

    private static void build(final Host host, final LinearLayout list,
                              final Runnable refresh, final Dialog dlg) {
        list.removeAllViews();
        final List<AppDatabase.ConversationSummary> convs;
        try {
            convs = host.listConversations();
        } catch (Throwable t) {
            host.toast(AsstHistoryText.readFailed(t.getMessage()));
            return;
        }

        addHistoryTitle(host, list);
        if (convs.isEmpty()) {
            addEmptyHistory(host, list);
            return;
        }

        SimpleDateFormat fmt = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA);
        for (int i = 0; i < convs.size(); i++) {
            list.addView(buildHistoryCard(host, convs.get(i), i + 1, fmt, dlg, refresh));
        }
    }

    private static void addHistoryTitle(Host host, LinearLayout list) {
        final Activity act = host.activity();
        TextView title = new TextView(act);
        title.setText(AsstHistoryText.title());
        title.setTextColor(host.col(R.color.text));
        title.setTextSize(17);
        title.setTypeface(null, Typeface.BOLD);
        title.setPadding(host.dp(4), 0, 0, host.dp(10));
        list.addView(title);
    }

    private static void addEmptyHistory(Host host, LinearLayout list) {
        final Activity act = host.activity();
        TextView empty = new TextView(act);
        empty.setText(AsstHistoryText.empty());
        empty.setTextColor(host.col(R.color.faint));
        empty.setTextSize(13);
        empty.setPadding(host.dp(4), host.dp(8), host.dp(4), host.dp(12));
        list.addView(empty);
    }

    private static LinearLayout buildHistoryCard(final Host host,
                                                 final AppDatabase.ConversationSummary sum,
                                                 final int no, SimpleDateFormat fmt,
                                                 final Dialog dlg, final Runnable refresh) {
        final Activity act = host.activity();
        final long cid = sum.conversationId;
        boolean current = (cid == host.currentConversationId());

        String preview = previewOf(sum.preview == null ? "" : sum.preview);
        String time = sum.firstCreatedAt > 0
                ? fmt.format(new Date(sum.firstCreatedAt)) : "";

        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(host.col(R.color.bg));
        cardBg.setCornerRadius(host.dp(16));
        cardBg.setStroke(host.dp(current ? 2 : 1),
                host.col(current ? R.color.accent : R.color.border));
        card.setBackground(cardBg);
        card.setPadding(host.dp(12), host.dp(10), host.dp(8), host.dp(10));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.setMargins(0, 0, 0, host.dp(8));
        card.setLayoutParams(cp);

        LinearLayout body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout headRow = new LinearLayout(act);
        headRow.setGravity(Gravity.CENTER_VERTICAL);
        addHistoryHead(host, headRow, sum, no, current);
        body.addView(headRow);

        TextView sub = new TextView(act);
        sub.setText(time + "   " + preview);
        sub.setTextColor(host.col(R.color.muted));
        sub.setTextSize(11);
        sub.setPadding(0, host.dp(3), 0, 0);
        body.addView(sub);
        card.addView(body);
        card.setOnClickListener(v -> {
            if (host.busy()) { host.toast(AsstHistoryText.busySwitch()); return; }
            host.switchConversation(cid);
            host.toast(AsstHistoryText.switched(no));
            dlg.dismiss();
        });
        addHistoryActions(host, card, sum, refresh, dlg);

        return card;
    }

    private static String previewOf(String preview) {
        int mk = preview.length();
        for (String marker : new String[]{"@@THINKING:", "@@DOC:", "@@IMG:", "@@MEMUSE:",
                "@@TOOLS:", "@@MEMORY:", "@@UPTO:", "@@DUR:", "@@ERR:"}) {
            int mi = preview.indexOf(marker);
            if (mi >= 0 && mi < mk) mk = mi;
        }
        preview = preview.substring(0, mk).replace("\n", " ").trim();
        if (preview.isEmpty()) preview = HistoryPanelText.previewFallback();
        if (preview.length() > 40) preview = preview.substring(0, 40) + "…";
        return preview;
    }

    private static void addHistoryHead(Host host, LinearLayout headRow,
                                       AppDatabase.ConversationSummary sum, int no, boolean current) {
        final Activity act = host.activity();
        TextView head = new TextView(act);
        head.setText(HistoryPanelText.head(no, current, sum.count));
        head.setTextColor(host.col(R.color.text));
        head.setTextSize(13);
        head.setTypeface(null, Typeface.BOLD);
        headRow.addView(head);
        if (notBlank(sum.note)) {
            TextView badge = new TextView(act);
            badge.setText(sum.note.trim());
            badge.setTextColor(host.col(R.color.accent));
            badge.setTextSize(11);
            badge.setTypeface(null, Typeface.BOLD);
            GradientDrawable badgeBg = new GradientDrawable();
            badgeBg.setColor(host.col(R.color.accentSoft));
            badgeBg.setCornerRadius(host.dp(9));
            badge.setBackground(badgeBg);
            badge.setPadding(host.dp(8), host.dp(2), host.dp(8), host.dp(2));
            badge.setMaxLines(1);
            badge.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.setMarginStart(host.dp(6));
            badge.setLayoutParams(blp);
            headRow.addView(badge);
        }
    }

    private static void addHistoryActions(final Host host, LinearLayout card,
                                          final AppDatabase.ConversationSummary sum,
                                          final Runnable refresh, final Dialog dlg) {
        Button del = mkRowBtn(host, CommonLabels.delete(), host.col(R.color.danger));
        del.setOnClickListener(v -> host.confirmDelete(sum, refresh, dlg));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.setMarginStart(host.dp(6));
        card.addView(del, dlp);

        Button noteBtn = mkRowBtn(host, HistoryPanelText.noteButton(), host.col(R.color.accent));
        noteBtn.setOnClickListener(v -> host.editNote(sum, refresh));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.setMarginStart(host.dp(4));
        card.addView(noteBtn, nlp);
    }

    private static Button mkRowBtn(Host host, String text, int color) {
        Button b = new Button(host.activity());
        b.setText(text);
        b.setTextColor(color);
        b.setTextSize(12);
        b.setAllCaps(false);
        b.setBackgroundResource(R.drawable.btn_ghost);
        b.setMinWidth(0);
        b.setMinHeight(0);
        b.setMinimumWidth(0);
        b.setMinimumHeight(0);
        b.setPadding(host.dp(10), host.dp(6), host.dp(10), host.dp(6));
        return b;
    }

    private static TextView mkSheetBtn(Host host, String text) {
        TextView b = new TextView(host.activity());
        b.setText(text);
        b.setTextColor(host.col(R.color.text));
        b.setTextSize(12);
        b.setBackgroundResource(R.drawable.btn_secondary);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setEllipsize(TextUtils.TruncateAt.END);
        b.setPadding(host.dp(10), host.dp(6), host.dp(10), host.dp(6));
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        return b;
    }

    private static boolean notBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }
}
