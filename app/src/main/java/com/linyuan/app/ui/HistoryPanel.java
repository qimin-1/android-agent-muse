package com.linyuan.app.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.data.MemoryConsolidator;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 历史对话弹窗：列表、切换、备注、删除。 */
public class HistoryPanel {

    public interface Host extends UiHost {
        AppDatabase db();

        long currentConversationId();

        void switchConversation(long cid, int no);

        void onConversationDeleted(long cid);
    }

    private final Activity act;
    private final Host host;

    public HistoryPanel(Activity act, Host host) {
        this.act = act;
        this.host = host;
    }

    public void show() {
        final AlertDialog dialog = new AlertDialog.Builder(act).create();

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(host.dp(16), host.dp(16), host.dp(16), host.dp(16));
        GradientDrawable dlgBg = new GradientDrawable();
        dlgBg.setColor(host.col(R.color.bg));
        dlgBg.setCornerRadius(host.dp(22));
        root.setBackground(dlgBg);

        // 列表加"最高"限制：窗口最大高度一旦比屏幕大（键盘/多窗口/平板横屏都会），
        // 底部那颗「关闭」就会被推到看不见的地方（用户 2026-10-16 报的就是这个）。
        MaxHeightScrollView scroll = new MaxHeightScrollView(act);
        scroll.setMaxHeightPx((int) (act.getResources().getDisplayMetrics().heightPixels * 0.66f));
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout list = new LinearLayout(act);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        root.addView(scroll);

        Button close = new Button(act);
        close.setText(CommonLabels.close());
        close.setTextColor(host.col(R.color.text));
        close.setAllCaps(false);
        close.setBackgroundResource(R.drawable.btn_secondary);
        close.setMinHeight(0);
        close.setMinimumHeight(host.dp(36));   // 不许被压扁：压扁了字就没了
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, host.dp(36));
        clp.setMargins(0, host.dp(12), 0, host.dp(2));
        close.setLayoutParams(clp);
        close.setOnClickListener(v -> dialog.dismiss());
        root.addView(close);

        buildList(list, dialog);
        dialog.setView(root);
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
        }
    }

    private void buildList(LinearLayout list, AlertDialog dialog) {
        list.removeAllViews();
        List<AppDatabase.ConversationSummary> convs = host.db().listConversations();
        for (int i = 0; i < convs.size(); i++) {
            this.addConversationCard(list, dialog, convs.get(i), i + 1);
        }

        if (convs.isEmpty()) {
            TextView empty = new TextView(act);
            empty.setText(HistoryPanelText.empty());
            empty.setTextColor(host.col(R.color.muted));
            empty.setTextSize(14);
            empty.setPadding(host.dp(4), host.dp(8), host.dp(4), host.dp(16));
            list.addView(empty);
        }
    }

    private void addConversationCard(LinearLayout list, AlertDialog dialog,
                                     AppDatabase.ConversationSummary sum, int no) {
        final long cid = sum.conversationId;
        String preview = historyPreview(sum.preview);

        String time = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(new Date(sum.firstCreatedAt));

        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        boolean current = (cid == host.currentConversationId());
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(host.col(R.color.surface));
        cardBg.setCornerRadius(host.dp(18));
        cardBg.setStroke(host.dp(current ? 2 : 1), host.col(current ? R.color.accent : R.color.border));
        card.setBackground(cardBg);
        card.setPadding(host.dp(14), host.dp(12), host.dp(10), host.dp(12));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.setMargins(0, 0, 0, host.dp(10));
        card.setLayoutParams(cp);

        LinearLayout body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        this.addConversationHead(body, sum, no, current);
        TextView sub = new TextView(act);
        sub.setText(time + "   " + preview);
        sub.setTextColor(host.col(R.color.muted));
        sub.setTextSize(12);
        sub.setPadding(0, host.dp(4), 0, 0);
        body.addView(sub);
        // 「记忆」小徽章：该对话**最后一条**消息已被记忆整理模型处理过才显示。
        // 又聊了新消息 → 自动消失；重新被整理 → 再出现。
        // 做得很小（10sp、浅底），只是给个"这段已经进过记忆"的提示。
        // 整理失败过 → 换成红色「失败 N」（用户 2026-10-19 定：失败要能一眼看见，
        // 而且要自动重试，不能一次失败就不管）。
        this.addHistoryBadges(body, cid);
        card.addView(body);
        card.setOnClickListener(v -> {
            host.switchConversation(cid, no);
            dialog.dismiss();
        });

        this.addCardActionButtons(card, cid, no, list, dialog);

        list.addView(card);
    }

    private void addConversationHead(LinearLayout body, AppDatabase.ConversationSummary sum,
                                     int no, boolean current) {
        String note = sum.note;
        boolean hasNote = note != null && !note.trim().isEmpty();
        LinearLayout headRow = new LinearLayout(act);
        headRow.setOrientation(LinearLayout.HORIZONTAL);
        headRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView head = new TextView(act);

        head.setText(HistoryPanelText.head(no, current, sum.count));
        head.setTextColor(host.col(R.color.text));
        head.setTextSize(13);
        head.setTypeface(null, android.graphics.Typeface.BOLD);
        headRow.addView(head);
        if (hasNote) {
            TextView badge = new TextView(act);
            badge.setText(note.trim());
            badge.setTextColor(host.col(R.color.accent));
            badge.setTextSize(12);
            badge.setTypeface(null, android.graphics.Typeface.BOLD);
            GradientDrawable badgeBg = new GradientDrawable();
            badgeBg.setColor(host.col(R.color.accentSoft));
            badgeBg.setCornerRadius(host.dp(9));
            badge.setBackground(badgeBg);
            badge.setPadding(host.dp(9), host.dp(3), host.dp(9), host.dp(3));
            badge.setMaxLines(1);
            badge.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.setMarginStart(host.dp(8));
            badge.setLayoutParams(blp);
            headRow.addView(badge);
        }
        body.addView(headRow);
    }

    private void addHistoryBadges(LinearLayout body, long cid) {
        int failN = MemoryConsolidator.failCount(act, cid);
        boolean latestDone = host.db().isLatestMessageProcessed(cid);
        if (!latestDone && failN > 0) {
            TextView failBadge = new TextView(act);
            failBadge.setText(HistoryPanelText.failBadge(failN));
            failBadge.setTextColor(host.col(R.color.danger));
            failBadge.setTextSize(10);
            GradientDrawable fbg = new GradientDrawable();
            fbg.setColor(0x22E5484D);   // 淡红底（danger 带透明度）
            fbg.setCornerRadius(host.dp(7));
            failBadge.setBackground(fbg);
            failBadge.setPadding(host.dp(7), host.dp(2), host.dp(7), host.dp(2));
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flp.setMargins(0, host.dp(5), 0, 0);
            failBadge.setLayoutParams(flp);
            body.addView(failBadge);
        } else if (latestDone) {
            TextView memBadge = new TextView(act);
            memBadge.setText(HistoryPanelText.memoryBadge());
            memBadge.setTextColor(host.col(R.color.accent));
            memBadge.setTextSize(10);
            GradientDrawable mbg = new GradientDrawable();
            mbg.setColor(host.col(R.color.accentSoft));
            mbg.setCornerRadius(host.dp(7));
            memBadge.setBackground(mbg);
            memBadge.setPadding(host.dp(7), host.dp(2), host.dp(7), host.dp(2));
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mlp.setMargins(0, host.dp(5), 0, 0);
            memBadge.setLayoutParams(mlp);
            body.addView(memBadge);
        }
    }

    private void addCardActionButtons(LinearLayout card, long cid, int no,
                                      LinearLayout list, AlertDialog dialog) {
        Button del = new Button(act);
        del.setText(CommonLabels.delete());
        del.setTextColor(host.col(R.color.danger));
        del.setTextSize(12);
        del.setAllCaps(false);
        del.setBackgroundResource(R.drawable.btn_ghost);
        del.setMinWidth(0);
        del.setMinHeight(0);
        del.setMinimumWidth(0);
        del.setMinimumHeight(0);
        del.setPadding(host.dp(12), host.dp(6), host.dp(12), host.dp(6));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.setMarginStart(host.dp(8));
        del.setLayoutParams(dlp);
        del.setOnClickListener(v -> confirmDelete(cid, no, list, dialog));
        card.addView(del);

        Button noteBtn = new Button(act);
        noteBtn.setText(HistoryPanelText.noteButton());
        noteBtn.setTextColor(host.col(R.color.accent));
        noteBtn.setTextSize(12);
        noteBtn.setAllCaps(false);
        noteBtn.setBackgroundResource(R.drawable.btn_ghost);
        noteBtn.setMinWidth(0);
        noteBtn.setMinHeight(0);
        noteBtn.setMinimumWidth(0);
        noteBtn.setMinimumHeight(0);
        noteBtn.setPadding(host.dp(12), host.dp(6), host.dp(12), host.dp(6));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.setMarginStart(host.dp(6));
        noteBtn.setLayoutParams(nlp);
        noteBtn.setOnClickListener(v -> showEditNote(cid, no, list, dialog));
        card.addView(noteBtn);
    }

    private static String historyPreview(String raw) {
        String preview = raw == null ? "" : raw;
        int mk = preview.length();
        for (String marker : new String[]{"@@THINKING:", "@@DOC:", "@@IMG:", "@@MEMUSE:", "@@TOOLS:", "@@UPTO:", "@@DUR:"}) {
            int mi = preview.indexOf(marker);
            if (mi >= 0 && mi < mk) mk = mi;
        }
        preview = preview.substring(0, mk).trim();
        if (preview.isEmpty()) preview = HistoryPanelText.previewFallback();
        if (preview.length() > 40) preview = preview.substring(0, 40) + "…";
        return preview;
    }


    private void confirmDelete(long cid, int no, LinearLayout list, AlertDialog dialog) {
        host.showStyledConfirm(HistoryPanelText.deleteTitle(no),
                HistoryPanelText.deleteBody(),
                CommonLabels.delete(), true,
                () -> {
                    deleteAudioCache(cid);
                    host.db().deleteConversation(cid);
                    host.onConversationDeleted(cid);
                    buildList(list, dialog);
                    host.toast(HistoryPanelText.deletedToast(no));
                });
    }

    private void showEditNote(final long cid, final int no, final LinearLayout list, final AlertDialog dialog) {
        List<AppDatabase.MessageItem> msgs = host.db().listMessagesInConversation(cid);
        if (msgs.isEmpty()) return;
        String current = msgs.get(0).note;
        final String cur = (current == null || current.trim().isEmpty()) ? "" : current.trim();

        LinearLayout root = buildNoteRoot();
        addNoteTitle(root);
        addNoteSubtitle(root, no);
        final EditText noteInput = addNoteInput(root, cur);
        LinearLayout btnRow = buildButtonRow();
        Button cancelBtn = addCancelButton(btnRow);
        Button saveBtn = addSaveButton(btnRow);
        root.addView(btnRow);

        AlertDialog dlg = new AlertDialog.Builder(act).setView(root).create();
        applyNoteWindow(dlg);
        cancelBtn.setOnClickListener(v -> dlg.dismiss());
        saveBtn.setOnClickListener(v -> {
            String note = noteInput.getText().toString().trim();
            host.db().updateConversationNote(cid, note);
            buildList(list, dialog);
            host.toast(note.isEmpty() ? HistoryPanelText.noteClearedToast() : HistoryPanelText.noteSavedToast());
            dlg.dismiss();
        });
        dlg.show();
    }

    private LinearLayout buildNoteRoot() {
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable dlgBg = new GradientDrawable();
        dlgBg.setColor(host.col(R.color.surface));
        dlgBg.setCornerRadius(host.dp(22));
        dlgBg.setStroke(host.dp(1), host.col(R.color.border));
        root.setBackground(dlgBg);
        root.setPadding(host.dp(18), host.dp(18), host.dp(18), host.dp(16));
        return root;
    }

    private void addNoteTitle(LinearLayout root) {
        TextView title = new TextView(act);
        title.setText(HistoryPanelText.noteTitle());
        title.setTextColor(host.col(R.color.text));
        title.setTextSize(16);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(title);
    }

    private void addNoteSubtitle(LinearLayout root, int no) {
        TextView subTitle = new TextView(act);
        subTitle.setText(HistoryPanelText.noteSubtitle(no));
        subTitle.setTextColor(host.col(R.color.muted));
        subTitle.setTextSize(12);
        subTitle.setPadding(0, host.dp(4), 0, 0);
        root.addView(subTitle);
    }

    private EditText addNoteInput(LinearLayout root, String cur) {
        final EditText noteInput = new EditText(act);
        noteInput.setText(cur);
        noteInput.setHint(HistoryPanelText.noteHint());
        noteInput.setBackgroundResource(R.drawable.bg_edit);
        noteInput.setPadding(host.dp(12), host.dp(12), host.dp(12), host.dp(12));
        noteInput.setTextColor(host.col(R.color.text));
        noteInput.setHintTextColor(host.col(R.color.muted));
        noteInput.setTextSize(14);
        noteInput.setMaxLines(3);
        LinearLayout.LayoutParams inLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inLp.setMargins(0, host.dp(14), 0, 0);
        root.addView(noteInput, inLp);
        return noteInput;
    }

    private LinearLayout buildButtonRow() {
        LinearLayout btnRow = new LinearLayout(act);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.END);
        LinearLayout.LayoutParams btnRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnRowLp.setMargins(0, host.dp(18), 0, 0);
        btnRow.setLayoutParams(btnRowLp);
        return btnRow;
    }

    private Button addCancelButton(LinearLayout btnRow) {
        Button cancelBtn = new Button(act);
        cancelBtn.setText(CommonLabels.cancel());
        cancelBtn.setTextColor(host.col(R.color.muted));
        cancelBtn.setTextSize(13);
        cancelBtn.setAllCaps(false);
        cancelBtn.setBackgroundResource(R.drawable.btn_ghost);
        cancelBtn.setMinHeight(0);
        cancelBtn.setMinimumHeight(0);
        cancelBtn.setPadding(host.dp(20), host.dp(10), host.dp(20), host.dp(10));
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cancelBtn.setLayoutParams(cancelLp);

        btnRow.addView(cancelBtn);
        return cancelBtn;
    }

    private Button addSaveButton(LinearLayout btnRow) {
        Button saveBtn = new Button(act);
        saveBtn.setText(CommonLabels.save());
        saveBtn.setTextColor(host.col(R.color.onAccent));
        saveBtn.setTextSize(13);
        saveBtn.setTypeface(null, android.graphics.Typeface.BOLD);
        saveBtn.setAllCaps(false);
        saveBtn.setBackgroundResource(R.drawable.btn_primary);
        saveBtn.setMinHeight(0);
        saveBtn.setMinimumHeight(0);
        saveBtn.setPadding(host.dp(24), host.dp(10), host.dp(24), host.dp(10));
        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        saveLp.setMarginStart(host.dp(10));
        saveBtn.setLayoutParams(saveLp);

        btnRow.addView(saveBtn);
        return saveBtn;
    }

    private void applyNoteWindow(AlertDialog dlg) {
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
        }
    }

    private void deleteAudioCache(long cid) {
        try {
            List<AppDatabase.MessageItem> msgs = host.db().listMessagesInConversation(cid);
            for (AppDatabase.MessageItem m : msgs) {
                if (m.audioPath != null && !m.audioPath.isEmpty()) {
                    File f = new File(m.audioPath);
                    if (f.exists()) f.delete();
                }
            }
        } catch (Exception ignored) {
        }
    }
}
