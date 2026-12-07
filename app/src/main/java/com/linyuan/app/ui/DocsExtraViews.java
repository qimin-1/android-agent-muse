package com.linyuan.app.ui;

import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.data.AppDatabase;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** 文档页的日记与群方案两组卡片：外壳、标题/摘要、按钮行与折叠分组。 */
final class DocsExtraViews {

    private final DocsPanel p;

    DocsExtraViews(DocsPanel p) {
        this.p = p;
    }

    void renderDiary(ViewGroup container) {
        List<AppDatabase.DiaryEntry> list;
        try {
            list = p.host.db().listDiaryEntries();
        } catch (Exception e) {
            list = new ArrayList<>();
        }
        if (list.isEmpty()) {
            TextView empty = new TextView(p);
            empty.setText(DocsText.emptyDiary());
            empty.setTextColor(p.host.col(R.color.muted));
            empty.setTextSize(12.5F);
            empty.setLineSpacing(p.host.dp(3), 1.0F);
            empty.setPadding(p.host.dp(4), p.host.dp(20), p.host.dp(4), p.host.dp(4));
            container.addView(empty);
            return;
        }
        TextView sum = new TextView(p);
        sum.setText(DocsText.diarySummary(list.size()));
        sum.setTextColor(p.host.col(R.color.muted));
        sum.setTextSize(11.5F);
        sum.setPadding(p.host.dp(4), p.host.dp(2), p.host.dp(4), p.host.dp(10));
        container.addView(sum);
        for (AppDatabase.DiaryEntry e : list) {
            View card = buildDiaryCard(e);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.setMargins(0, 0, 0, p.host.dp(10));
            card.setLayoutParams(clp);
            container.addView(card);
        }
    }

    private View buildDiaryCard(final AppDatabase.DiaryEntry e) {
        LinearLayout card = buildDiaryCardShell();
        card.addView(buildDiaryTitle(e));
        card.addView(buildDiaryMeta(e));
        card.addView(buildDiaryPeek(e));
        LinearLayout row = buildDiaryButtonRow();
        addDeleteDiaryButton(row, e);
        addPeekDiaryButton(row, e);
        addExportDiaryButton(row, e);
        card.addView(row);
        return card;
    }

    private LinearLayout buildDiaryCardShell() {
        LinearLayout card = new LinearLayout(p);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.card);
        card.setPadding(p.host.dp(14), p.host.dp(12), p.host.dp(14), p.host.dp(12));
        return card;
    }

    private TextView buildDiaryTitle(AppDatabase.DiaryEntry e) {
        TextView titleView = new TextView(p);
        titleView.setText(DocsText.diaryTitle(e.title));
        titleView.setTextColor(p.host.col(R.color.text));
        titleView.setTextSize(14.0F);
        titleView.setTypeface(null, Typeface.BOLD);
        return titleView;
    }

    private TextView buildDiaryMeta(AppDatabase.DiaryEntry e) {
        TextView meta = new TextView(p);
        String when = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)
                .format(new Date(e.createdAt));
        meta.setText(DocsText.charsMeta(when, e.chars));
        meta.setTextColor(p.host.col(R.color.muted));
        meta.setTextSize(11.0F);
        meta.setPadding(0, p.host.dp(4), 0, 0);
        return meta;
    }

    private TextView buildDiaryPeek(AppDatabase.DiaryEntry e) {
        TextView peek = new TextView(p);
        String pv = e.preview == null ? "" : e.preview.replace('\n', ' ').trim();
        if (pv.length() >= 140) {
            pv = pv + "…";
        }
        peek.setText(pv);
        peek.setTextColor(p.host.col(R.color.text2));
        peek.setTextSize(12.0F);
        peek.setLineSpacing(p.host.dp(2), 1.1F);
        peek.setPadding(0, p.host.dp(6), 0, 0);
        return peek;
    }

    private LinearLayout buildDiaryButtonRow() {
        LinearLayout row = new LinearLayout(p);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, p.host.dp(10), 0, 0);
        row.setLayoutParams(rlp);
        return row;
    }

    private void addDeleteDiaryButton(LinearLayout row, final AppDatabase.DiaryEntry e) {
        Button del = p.ghostBtn(CommonLabels.delete());
        del.setTextColor(p.host.col(R.color.danger));
        p.shrinkDocBtn(del);
        del.setOnClickListener(v -> p.host.showStyledConfirm(DocsText.deleteDiaryTitle(),
                DocsText.deleteDiaryMessage(e.title, e.chars),
                CommonLabels.delete(), true, () -> {
                    p.host.db().deleteDiaryEntry(e.id);
                    p.renderDocsUi();
                    p.host.toast(DocsText.deletedDiary(e.title));
                }));
        row.addView(del);
    }

    private void addPeekDiaryButton(LinearLayout row, final AppDatabase.DiaryEntry e) {
        Button peekBtn = p.ghostBtn(DocsText.peekFull());
        peekBtn.setTextColor(p.host.col(R.color.accent));
        p.shrinkDocBtn(peekBtn);
        peekBtn.setOnClickListener(v -> p.showDocContent(DocsText.diaryIcon(), e.title,
                p.host.db().getDiaryContent(e.id)));
        LinearLayout.LayoutParams p0 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p0.setMarginStart(p.host.dp(6));
        row.addView(peekBtn, p0);
    }

    private void addExportDiaryButton(LinearLayout row, final AppDatabase.DiaryEntry e) {
        Button export = p.primaryBtn(DocsText.export(), p.host.col(R.color.onAccent));
        p.shrinkDocBtn(export);
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p1.setMarginStart(p.host.dp(6));
        export.setOnClickListener(v -> saveDiaryToDownloads(e));
        row.addView(export, p1);
    }

    private void saveDiaryToDownloads(final AppDatabase.DiaryEntry e) {
        DocsExport.saveDiary(p, e);
    }

    void renderGmDocs(ViewGroup container) {
        List<AppDatabase.GmDocGroup> groups;
        try {
            groups = p.host.db().listAllGmDocsGrouped();
        } catch (Exception e) {
            groups = new ArrayList<>();
        }
        if (groups.isEmpty()) {
            TextView empty = new TextView(p);
            empty.setText(DocsText.emptyGroupDocs());
            empty.setTextColor(p.host.col(R.color.muted));
            empty.setTextSize(12.5F);
            empty.setLineSpacing(p.host.dp(3), 1.0F);
            empty.setPadding(p.host.dp(4), p.host.dp(20), p.host.dp(4), p.host.dp(4));
            container.addView(empty);
            return;
        }
        int total = 0;
        for (AppDatabase.GmDocGroup g : groups) {
            total += g.docs.size();
        }
        TextView sum = new TextView(p);
        sum.setText(DocsText.groupDocsSummary(total, groups.size()));
        sum.setTextColor(p.host.col(R.color.muted));
        sum.setTextSize(11.5F);
        sum.setPadding(p.host.dp(4), p.host.dp(2), p.host.dp(4), p.host.dp(10));
        container.addView(sum);

        for (AppDatabase.GmDocGroup g : groups) {
            container.addView(buildGmDocGroup(g));
        }
    }

    private View buildGmDocGroup(final AppDatabase.GmDocGroup g) {
        final boolean expanded = p.expandedRooms().contains(g.roomId);
        LinearLayout box = new LinearLayout(p);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.setMargins(0, 0, 0, p.host.dp(10));
        box.setLayoutParams(blp);

        box.addView(buildGmDocGroupHead(g, expanded), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (!expanded) {
            return box;
        }

        addGmDocCards(box, g);
        return box;
    }

    private View buildGmDocGroupHead(final AppDatabase.GmDocGroup g, boolean expanded) {
        LinearLayout head = new LinearLayout(p);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setBackgroundResource(R.drawable.bg_panel);
        head.setPadding(p.host.dp(12), p.host.dp(11), p.host.dp(12), p.host.dp(11));
        head.setClickable(true);
        head.setOnClickListener(v -> {
            Set<Long> expandedRooms = p.expandedRooms();
            if (expandedRooms.contains(g.roomId)) {
                expandedRooms.remove(g.roomId);
            } else {
                expandedRooms.add(g.roomId);
            }
            p.renderDocsUi();
        });

        TextView arrow = new TextView(p);
        arrow.setText(expanded ? DocsText.collapseGlyph() : DocsText.expandGlyph());
        arrow.setTextColor(p.host.col(R.color.accent));
        arrow.setTextSize(14.0F);
        head.addView(arrow);

        TextView name = new TextView(p);
        name.setText(DocsText.groupTitle(DocsPanel.isBlank(g.roomTitle) ? DocsText.unnamedRoom() : g.roomTitle));
        name.setTextColor(p.host.col(R.color.text));
        name.setTextSize(14.0F);
        name.setTypeface(null, Typeface.BOLD);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nlp.setMargins(p.host.dp(8), 0, p.host.dp(8), 0);
        head.addView(name, nlp);

        TextView count = new TextView(p);
        count.setText(DocsText.groupCount(g.docs.size()));
        count.setTextColor(p.host.col(R.color.accent));
        count.setTextSize(12.0F);
        head.addView(count);
        return head;
    }

    private void addGmDocCards(LinearLayout box, AppDatabase.GmDocGroup g) {
        for (AppDatabase.GmDoc d : g.docs) {
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.setMargins(p.host.dp(10), p.host.dp(8), 0, 0);
            View c = buildGmDocCard(d);
            c.setLayoutParams(dlp);
            box.addView(c);
        }
    }

    private View buildGmDocCard(final AppDatabase.GmDoc d) {
        LinearLayout card = buildGmDocCardShell();
        card.addView(buildGmDocTitle(d));
        card.addView(buildGmDocMeta(d));
        LinearLayout row = buildGmDocButtonRow();
        addDeleteGmDocButton(row, d);
        addPeekGmDocButton(row, d);
        addSaveGmDocButton(row, d);
        addShareGmDocButton(row, d);
        card.addView(row);
        return card;
    }

    private LinearLayout buildGmDocCardShell() {
        LinearLayout card = new LinearLayout(p);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.card);
        card.setPadding(p.host.dp(14), p.host.dp(12), p.host.dp(14), p.host.dp(12));
        return card;
    }

    private TextView buildGmDocTitle(AppDatabase.GmDoc d) {
        TextView title = new TextView(p);
        title.setText(DocsText.docTitle(DocsPanel.isBlank(d.title) ? DocsText.unnamedPlan() : d.title));
        title.setTextColor(p.host.col(R.color.text));
        title.setTextSize(14.0F);
        title.setTypeface(null, Typeface.BOLD);
        return title;
    }

    private TextView buildGmDocMeta(AppDatabase.GmDoc d) {
        TextView meta = new TextView(p);
        String when = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)
                .format(new Date(d.createdAt));
        StringBuilder mb = new StringBuilder(DocsText.charsMeta(when, d.contentLength));
        if (!DocsPanel.isBlank(d.modelName)) {
            mb.append(" · ").append(d.modelName);
        }
        meta.setText(mb.toString());
        meta.setTextColor(p.host.col(R.color.muted));
        meta.setTextSize(11.0F);
        meta.setPadding(0, p.host.dp(4), 0, 0);
        return meta;
    }

    private LinearLayout buildGmDocButtonRow() {
        LinearLayout row = new LinearLayout(p);
        row.setGravity(Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, p.host.dp(10), 0, 0);
        row.setLayoutParams(rlp);
        return row;
    }

    private void addDeleteGmDocButton(LinearLayout row, final AppDatabase.GmDoc d) {
        Button del = p.ghostBtn(CommonLabels.delete());
        del.setTextColor(p.host.col(R.color.danger));
        p.shrinkDocBtn(del);
        del.setOnClickListener(v -> confirmDeleteGmDoc(d));
        row.addView(del);
    }

    private void addPeekGmDocButton(LinearLayout row, final AppDatabase.GmDoc d) {
        Button peek = p.ghostBtn(DocsText.peek());
        peek.setTextColor(p.host.col(R.color.accent));
        p.shrinkDocBtn(peek);
        peek.setOnClickListener(v -> {
            AppDatabase.GmDoc full = p.host.db().getGmDoc(d.id);
            p.showDocContent(d.title, full == null ? "" : full.content);
        });
        LinearLayout.LayoutParams p0 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p0.setMarginStart(p.host.dp(6));
        row.addView(peek, p0);
    }

    private void addSaveGmDocButton(LinearLayout row, final AppDatabase.GmDoc d) {
        Button save = p.primaryBtn(DocsText.export(), p.host.col(R.color.onAccent));
        p.shrinkDocBtn(save);
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p1.setMarginStart(p.host.dp(6));
        save.setOnClickListener(v -> saveGmDocToDownloads(d));
        row.addView(save, p1);
    }

    private void addShareGmDocButton(LinearLayout row, final AppDatabase.GmDoc d) {
        Button share = p.primaryBtn(DocsText.share(), p.host.col(R.color.onAccent));
        share.setBackgroundResource(R.drawable.btn_secondary);
        share.setTextColor(p.host.col(R.color.accent));
        p.shrinkDocBtn(share);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p2.setMarginStart(p.host.dp(6));
        share.setOnClickListener(v -> shareGmDocFile(d));
        row.addView(share, p2);
    }

    private void confirmDeleteGmDoc(final AppDatabase.GmDoc d) {
        String name = DocsPanel.isBlank(d.title) ? DocsText.unnamedPlan() : d.title;
        p.host.showStyledConfirm(DocsText.deletePlanTitle(),
                DocsText.deletePlanMessage(name),
                CommonLabels.delete(), true,
                () -> {
                    p.host.db().deleteGmDoc(d.id);
                    p.renderDocsUi();
                    p.host.toast(DocsText.deleted());
                });
    }

    private void saveGmDocToDownloads(final AppDatabase.GmDoc d) {
        DocsExport.saveGmDoc(p, d);
    }

    private void shareGmDocFile(final AppDatabase.GmDoc d) {
        DocsExport.shareGmDoc(p, d);
    }
}