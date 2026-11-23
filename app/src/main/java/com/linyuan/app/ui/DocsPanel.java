package com.linyuan.app.ui;

import android.app.Activity;
import android.content.ContextWrapper;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.FileProvider;
import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.data.AppDatabase;

import java.io.File;
import java.text.SimpleDateFormat;

/** 设置页「文档库」：用户文档 / 群聊文档 / 知识库 / 日记。 */
public class DocsPanel extends ContextWrapper {

    public interface Host extends UiHost {
        AppDatabase db();

        File saveTextToDownloads(String fileName, String content);

        boolean showDocsLibrary();

        void reloadKnowledgeUi();
    }

    private final Activity act;
    private final Host host;

    public DocsPanel(Activity act, Host host) {
        super(act);
        this.act = act;
        this.host = host;
    }

    public void open() {
        if (!host.showDocsLibrary()) return;
        wireDocsTabs();
        renderDocsUi();
        View sv = act.findViewById(R.id.docsScroll);
        if (sv instanceof android.widget.ScrollView) ((android.widget.ScrollView) sv).scrollTo(0, 0);
    }

    private int docsTab = 0;

    private final java.util.Set<Long> docsExpandedRooms = new java.util.HashSet<>();

    private void wireDocsTabs() {
        Button tabMain = act.findViewById(R.id.docsTabMain);
        Button tabGroup = act.findViewById(R.id.docsTabGroup);
        Button tabKb = act.findViewById(R.id.docsTabKnowledge);
        if (tabMain != null && tabMain.getTag() == null) {
            tabMain.setTag("wired");
            tabMain.setOnClickListener(v -> { docsTab = 0; paintDocsTabs(); renderDocsUi(); });
        }
        if (tabGroup != null && tabGroup.getTag() == null) {
            tabGroup.setTag("wired");
            tabGroup.setOnClickListener(v -> { docsTab = 1; paintDocsTabs(); renderDocsUi(); });
        }
        if (tabKb != null && tabKb.getTag() == null) {
            tabKb.setTag("wired");
            tabKb.setOnClickListener(v -> { docsTab = 2; paintDocsTabs(); renderDocsUi(); });
        }
        Button tabDiary = act.findViewById(R.id.docsTabDiary);
        if (tabDiary != null && tabDiary.getTag() == null) {
            tabDiary.setTag("wired");
            tabDiary.setOnClickListener(v -> { docsTab = 3; paintDocsTabs(); renderDocsUi(); });
        }
        paintDocsTabs();
    }

    private void paintDocsTabs() {
        Button tabMain = act.findViewById(R.id.docsTabMain);
        Button tabGroup = act.findViewById(R.id.docsTabGroup);
        Button tabKb = act.findViewById(R.id.docsTabKnowledge);
        Button tabDiary = act.findViewById(R.id.docsTabDiary);
        styleDocsTab(tabMain, docsTab == 0);
        styleDocsTab(tabGroup, docsTab == 1);
        styleDocsTab(tabKb, docsTab == 2);
        styleDocsTab(tabDiary, docsTab == 3);
    }

    private void styleDocsTab(Button b, boolean active) {
        if (b == null) return;
        try {
            b.setBackgroundResource(active ? R.drawable.btn_primary : R.drawable.btn_secondary);
        } catch (Throwable ignored) { }
        b.setTextColor(active ? host.col(R.color.onAccent) : host.col(R.color.text));
    }

    @SuppressWarnings("SetTextI18n")
    private void renderDocsUi() {
        ViewGroup container = act.findViewById(R.id.docsListContainer);
        if (container == null) return;
        container.removeAllViews();
        if (docsTab == 1) { renderGmDocsUi(container); return; }
        if (docsTab == 2) { renderKnowledgeDocsUi(container); return; }
        if (docsTab == 3) { renderDiaryUi(container); return; }
        java.util.List<AppDatabase.UserDoc> docs;
        try {
            docs = host.db().listUserDocs();
        } catch (Exception e) {
            docs = new java.util.ArrayList<>();
        }
        if (docs.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(DocsText.emptyDocs());
            empty.setTextColor(host.col(R.color.muted));
            empty.setTextSize(12.5F);
            empty.setLineSpacing(host.dp(3), 1.0F);
            empty.setPadding(host.dp(4), host.dp(20), host.dp(4), host.dp(4));
            container.addView(empty);
            return;
        }
        for (AppDatabase.UserDoc d : docs) {

            View card = buildDocCard(d);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.setMargins(0, 0, 0, host.dp(10));
            card.setLayoutParams(clp);
            container.addView(card);
        }
    }

    @SuppressWarnings("SetTextI18n")
    private void renderKnowledgeDocsUi(ViewGroup container) {
        // 按标题聚合（2026-10-17 修）：
        // ① 原来 listKnowledgeChunks(1000) 是 SELECT 所有列（含 4KB 向量），1077 块 ≈ 4.4MB > CursorWindow 2MB
        //    → 抛异常被吞成空列表 → 页签永远"还没有文档"；
        // ② 就算不超限，"只取最近 1000 块"也会把最早的文档整份切掉（实测 9-25 那份没了）。
        java.util.List<AppDatabase.KnowledgeDocMeta> metas = host.db().listKnowledgeDocs();
        java.util.LinkedHashMap<String, Integer> titleChunks = new java.util.LinkedHashMap<>();
        java.util.LinkedHashMap<String, Long> titleTime = new java.util.LinkedHashMap<>();
        for (AppDatabase.KnowledgeDocMeta m : metas) {
            titleChunks.put(m.title, m.chunks);
            // 卡片显示"你发送的时间"（存在文档自己身上，删对话也不受影响）
            titleTime.put(m.title, m.sentAt > 0 ? m.sentAt : m.createdAt);
        }
        if (titleChunks.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(DocsText.emptyDocs());
            empty.setTextColor(host.col(R.color.muted));
            empty.setTextSize(12.5F);
            empty.setLineSpacing(host.dp(3), 1.0F);
            empty.setPadding(host.dp(4), host.dp(20), host.dp(4), host.dp(4));
            container.addView(empty);
            return;
        }
        TextView sum = new TextView(this);
        sum.setText(DocsText.docsSummary(titleChunks.size()));
        sum.setTextColor(host.col(R.color.muted));
        sum.setTextSize(11.5F);
        sum.setPadding(host.dp(4), host.dp(2), host.dp(4), host.dp(10));
        container.addView(sum);
        for (String t : titleChunks.keySet()) {

            View card = buildKnowledgeDocCard(t, titleChunks.get(t), titleTime.get(t));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.setMargins(0, 0, 0, host.dp(10));
            card.setLayoutParams(clp);
            container.addView(card);
        }
    }

    @SuppressWarnings("SetTextI18n")
    private View buildKnowledgeDocCard(final String title, final int chunkCount, final long createdAt) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.card);
        card.setPadding(host.dp(14), host.dp(12), host.dp(14), host.dp(12));
        card.addView(this.buildDocTitleView(title));
        card.addView(this.buildDocMetaView(chunkCount, createdAt));
        LinearLayout row = this.buildDocButtonRow();
        this.addDeleteDocButton(row, title, chunkCount);
        this.addPeekDocButton(row, title);
        this.addSaveDocButton(row, title, createdAt);
        this.addShareDocButton(row, title, createdAt);
        card.addView(row);
        return card;
    }

    private TextView buildDocTitleView(final String title) {
        TextView titleView = new TextView(this);
        titleView.setText(DocsText.docTitle(title));
        titleView.setTextColor(host.col(R.color.text));
        titleView.setTextSize(14.0F);
        titleView.setTypeface(null, android.graphics.Typeface.BOLD);
        return titleView;
    }

    private TextView buildDocMetaView(final int chunkCount, final long createdAt) {
        TextView meta = new TextView(this);
        String when = new SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.CHINA)
                .format(new java.util.Date(createdAt));
        meta.setText(DocsText.knowledgeMeta(when, chunkCount));
        meta.setTextColor(host.col(R.color.muted));
        meta.setTextSize(11.0F);
        meta.setPadding(0, host.dp(4), 0, 0);
        return meta;
    }

    private LinearLayout buildDocButtonRow() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(android.view.Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, host.dp(10), 0, 0);
        row.setLayoutParams(rlp);
        return row;
    }

    private void addDeleteDocButton(LinearLayout row, final String title, final int chunkCount) {
        Button del = ghostBtn(CommonLabels.delete());
        del.setTextColor(host.col(R.color.danger));
        shrinkDocBtn(del);
        del.setOnClickListener(v -> {
            host.showStyledConfirm(DocsText.deleteDocTitle(),
                    DocsText.deleteDocMessage(title, chunkCount),
                    CommonLabels.delete(), true, () -> {
                        host.db().deleteKnowledgeByTitle(title);
                        renderDocsUi();
                        host.reloadKnowledgeUi();
                        host.toast(DocsText.deletedDoc(title));
                    });
        });
        row.addView(del);
    }

    private void addPeekDocButton(LinearLayout row, final String title) {
        Button peek = ghostBtn(DocsText.peek());
        peek.setTextColor(host.col(R.color.accent));
        shrinkDocBtn(peek);
        peek.setOnClickListener(v -> showKnowledgeContent(title));
        LinearLayout.LayoutParams p0 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p0.setMarginStart(host.dp(6));
        row.addView(peek, p0);
    }

    private void addSaveDocButton(LinearLayout row, final String title, final long createdAt) {
        Button save = primaryBtn(DocsText.export(), host.col(R.color.onAccent));
        shrinkDocBtn(save);
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p1.setMarginStart(host.dp(6));
        save.setOnClickListener(v -> saveKnowledgeDocToDownloads(title, createdAt));
        row.addView(save, p1);
    }

    private void addShareDocButton(LinearLayout row, final String title, final long createdAt) {
        Button share = primaryBtn(DocsText.share(), host.col(R.color.onAccent));
        share.setBackgroundResource(R.drawable.btn_secondary);
        share.setTextColor(host.col(R.color.accent));
        shrinkDocBtn(share);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p2.setMarginStart(host.dp(6));
        share.setOnClickListener(v -> shareKnowledgeDocFile(title, createdAt));
        row.addView(share, p2);
    }

    private void shrinkDocBtn(Button b) {
        if (b == null) return;
        b.setTextSize(10);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(host.dp(8), host.dp(4), host.dp(8), host.dp(4));
        LinearLayout.LayoutParams lp = b.getLayoutParams() instanceof LinearLayout.LayoutParams
                ? (LinearLayout.LayoutParams) b.getLayoutParams()
                : new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.width = ViewGroup.LayoutParams.WRAP_CONTENT;
        lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        b.setLayoutParams(lp);
    }

    private void showKnowledgeContent(final String title) {
        showDocContent(title, knowledgeFullText(title));
    }

    private void showDocContent(final String title, final String text) {
        showDocContent(DocsText.docIcon(), title, text);
    }

    /** icon 由调用方给（知识库文档=📄，日记=📖），标题行不再写死。 */
    private void showDocContent(final String icon, final String title, final String text) {
        final android.app.Dialog d = new android.app.Dialog(this);
        LinearLayout root = buildDocDialogRoot();
        root.addView(buildDocTitle(icon, title));
        root.addView(buildDocScrollBody(text));
        root.addView(buildDocDialogButtonRow(d, text));
        showDocDialog(d, root);
    }

    /** 文档弹窗外壳：竖排、18dp 圆角、1dp 描边、16/12/16/10 内边距。 */
    private LinearLayout buildDocDialogRoot() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(host.col(R.color.surface));
        bg.setCornerRadius(host.dp(18));
        bg.setStroke(host.dp(1), host.col(R.color.border));
        root.setBackground(bg);
        root.setPadding(host.dp(16), host.dp(12), host.dp(16), host.dp(10));
        return root;
    }

    /** 标题行：图标 + 标题，单行截断、加粗 15sp。 */
    private TextView buildDocTitle(String icon, String title) {
        TextView t = new TextView(this);
        t.setText(icon + " " + title);
        t.setTextColor(host.col(R.color.text));
        t.setTextSize(15);
        t.setTypeface(null, android.graphics.Typeface.BOLD);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return t;
    }

    /** 正文滚动区：可选中、行距 1.15、编辑框底，固定占屏高 62%。 */
    private android.widget.ScrollView buildDocScrollBody(String text) {
        final TextView body = new TextView(this);
        body.setText(text == null ? "" : text);
        body.setTextColor(host.col(R.color.text2));
        body.setTextSize(13);
        body.setLineSpacing(host.dp(3), 1.15f);
        body.setTextIsSelectable(true);
        body.setPadding(host.dp(12), host.dp(12), host.dp(12), host.dp(12));
        body.setBackgroundResource(R.drawable.bg_edit);

        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.addView(body, new android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        float h = act.getResources().getDisplayMetrics().heightPixels;
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) (h * 0.62f));
        slp.setMargins(0, host.dp(8), 0, 0);
        sv.setLayoutParams(slp);
        return sv;
    }

    /** 底部按钮行：复制全文（写入剪贴板并提示）+ 弹性占位 + 关闭。 */
    private LinearLayout buildDocDialogButtonRow(final android.app.Dialog d, final String text) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(android.view.Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, host.dp(10), 0, 0);
        row.setLayoutParams(rlp);
        Button copy = ghostBtn(DocsText.copyAll());
        copy.setTextColor(host.col(R.color.accent));
        shrinkDocBtn(copy);
        copy.setOnClickListener(v -> {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(android.content.ClipData.newPlainText("doc",
                        text == null ? "" : text));
                host.toast(DocsText.copiedAll());
            }
        });
        row.addView(copy);
        row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        Button close = ghostBtn(CommonLabels.close());
        shrinkDocBtn(close);
        close.setOnClickListener(v -> d.dismiss());
        row.addView(close);
        return row;
    }

    /** 透明底、宽度 92%、高度自适应，然后显示。 */
    private void showDocDialog(android.app.Dialog d, LinearLayout root) {
        d.setContentView(root);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            android.view.WindowManager.LayoutParams lp = d.getWindow().getAttributes();
            lp.width = host.dialogWidthPx(0.92F);
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            d.getWindow().setAttributes(lp);
        }
        d.show();
    }

    private String knowledgeFullText(String title) {
        StringBuilder sb = new StringBuilder();
        for (AppDatabase.KnowledgeItem k : host.db().listKnowledgeByTitle(title)) {
            sb.append(k.chunk).append("\n");
        }
        return sb.toString().trim();
    }

    private void saveKnowledgeDocToDownloads(final String title, final long createdAt) {
        host.toast(DocsText.generatingDoc(title));
        new Thread(() -> {
            try {
                String content = knowledgeFullText(title);
                String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.CHINA)
                        .format(new java.util.Date());
                String safe = title.replaceAll("[\\\\/:*?\"<>|#]", "_");
                String fileName = safe + "_" + stamp + ".txt";
                File out = host.saveTextToDownloads(fileName, content);
                act.runOnUiThread(() -> {
                    if (act.isFinishing() || act.isDestroyed()) return;
                    if (out == null) {
                        host.toast(DocsText.saveFailedStorage());
                    } else {
                        host.toast(DocsText.savedTo(fileName, content.length()));
                    }
                });
            } catch (Exception e) {
                final String msg = e.getMessage();
                act.runOnUiThread(() -> host.toast(DocsText.saveFailed(msg)));
            }
        }).start();
    }

    private void shareKnowledgeDocFile(final String title, final long createdAt) {
        new Thread(() -> {
            try {
                String content = knowledgeFullText(title);
                String stamp = new SimpleDateFormat("yyyyMMdd_HHmm", java.util.Locale.CHINA)
                        .format(new java.util.Date(createdAt));
                String safe = title.replaceAll("[\\\\/:*?\"<>|#]", "_");
                final String fileName = safe + "_" + stamp + ".txt";
                File dir = new File(act.getCacheDir(), "shared_plans");
                if (!dir.exists()) dir.mkdirs();
                File f = new File(dir, fileName);
                java.io.FileOutputStream fos = new java.io.FileOutputStream(f);
                fos.write(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                fos.flush();
                fos.close();
                final android.net.Uri uri = FileProvider.getUriForFile(this, FileProvider.AUTHORITY, f);
                act.runOnUiThread(() -> {
                    if (act.isFinishing() || act.isDestroyed()) return;
                    android.content.Intent it = new android.content.Intent(android.content.Intent.ACTION_SEND);
                    it.setType("text/plain");
                    it.putExtra(android.content.Intent.EXTRA_STREAM, uri);
                    it.putExtra(android.content.Intent.EXTRA_SUBJECT, title);
                    it.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    try {
                        act.startActivity(android.content.Intent.createChooser(it, DocsText.sendTitle(title)));
                    } catch (Exception e) {
                        host.toast(DocsText.noSendApp());
                    }
                });
            } catch (Exception e) {
                final String msg = e.getMessage();
                act.runOnUiThread(() -> host.toast(DocsText.sendFailed(msg)));
            }
        }).start();
    }

    @SuppressWarnings("SetTextI18n")
    private void renderDiaryUi(ViewGroup container) {
        java.util.List<AppDatabase.DiaryEntry> list;
        try {
            list = host.db().listDiaryEntries();
        } catch (Exception e) {
            list = new java.util.ArrayList<>();
        }
        if (list.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(DocsText.emptyDiary());
            empty.setTextColor(host.col(R.color.muted));
            empty.setTextSize(12.5F);
            empty.setLineSpacing(host.dp(3), 1.0F);
            empty.setPadding(host.dp(4), host.dp(20), host.dp(4), host.dp(4));
            container.addView(empty);
            return;
        }
        TextView sum = new TextView(this);
        sum.setText(DocsText.diarySummary(list.size()));
        sum.setTextColor(host.col(R.color.muted));
        sum.setTextSize(11.5F);
        sum.setPadding(host.dp(4), host.dp(2), host.dp(4), host.dp(10));
        container.addView(sum);
        for (AppDatabase.DiaryEntry e : list) {
            View card = buildDiaryCard(e);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.setMargins(0, 0, 0, host.dp(10));
            card.setLayoutParams(clp);
            container.addView(card);
        }
    }

    @SuppressWarnings("SetTextI18n")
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

    /** 日记卡片外壳：竖排、卡片底、14/12 内边距。 */
    private LinearLayout buildDiaryCardShell() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.card);
        card.setPadding(host.dp(14), host.dp(12), host.dp(14), host.dp(12));
        return card;
    }

    /** 标题：📖 + 日记标题，加粗 14sp。 */
    @SuppressWarnings("SetTextI18n")
    private TextView buildDiaryTitle(AppDatabase.DiaryEntry e) {
        TextView titleView = new TextView(this);
        titleView.setText(DocsText.diaryTitle(e.title));
        titleView.setTextColor(host.col(R.color.text));
        titleView.setTextSize(14.0F);
        titleView.setTypeface(null, android.graphics.Typeface.BOLD);
        return titleView;
    }

    /** 副标题：创建时间 · 字数。 */
    @SuppressWarnings("SetTextI18n")
    private TextView buildDiaryMeta(AppDatabase.DiaryEntry e) {
        TextView meta = new TextView(this);
        String when = new SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.CHINA)
                .format(new java.util.Date(e.createdAt));
        meta.setText(DocsText.charsMeta(when, e.chars));
        meta.setTextColor(host.col(R.color.muted));
        meta.setTextSize(11.0F);
        meta.setPadding(0, host.dp(4), 0, 0);
        return meta;
    }

    /** 预览：换行压成空格，≥140 字补省略号，行距 1.1。 */
    @SuppressWarnings("SetTextI18n")
    private TextView buildDiaryPeek(AppDatabase.DiaryEntry e) {
        TextView peek = new TextView(this);
        String pv = e.preview == null ? "" : e.preview.replace('\n', ' ').trim();
        if (pv.length() >= 140) pv = pv + "…";
        peek.setText(pv);
        peek.setTextColor(host.col(R.color.text2));
        peek.setTextSize(12.0F);
        peek.setLineSpacing(host.dp(2), 1.1F);
        peek.setPadding(0, host.dp(6), 0, 0);
        return peek;
    }

    /** 按钮行容器：右对齐、上方 10dp。 */
    private LinearLayout buildDiaryButtonRow() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(android.view.Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, host.dp(10), 0, 0);
        row.setLayoutParams(rlp);
        return row;
    }

    /** 「删除」：危险色，二次确认里带标题与字数并声明不可恢复。 */
    @SuppressWarnings("SetTextI18n")
    private void addDeleteDiaryButton(LinearLayout row, final AppDatabase.DiaryEntry e) {
        Button del = ghostBtn(CommonLabels.delete());
        del.setTextColor(host.col(R.color.danger));
        shrinkDocBtn(del);
        del.setOnClickListener(v -> host.showStyledConfirm(DocsText.deleteDiaryTitle(),
                DocsText.deleteDiaryMessage(e.title, e.chars),
                CommonLabels.delete(), true, () -> {
                    host.db().deleteDiaryEntry(e.id);
                    renderDocsUi();
                    host.toast(DocsText.deletedDiary(e.title));
                }));
        row.addView(del);
    }

    /** 「查看全文」：按 id 取正文后走文档弹窗。 */
    private void addPeekDiaryButton(LinearLayout row, final AppDatabase.DiaryEntry e) {
        Button peekBtn = ghostBtn(DocsText.peekFull());
        peekBtn.setTextColor(host.col(R.color.accent));
        shrinkDocBtn(peekBtn);
        peekBtn.setOnClickListener(v -> showDocContent(DocsText.diaryIcon(), e.title, host.db().getDiaryContent(e.id)));
        LinearLayout.LayoutParams p0 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p0.setMarginStart(host.dp(6));
        row.addView(peekBtn, p0);
    }

    /** 「导出文档」：写 Download 目录。 */
    private void addExportDiaryButton(LinearLayout row, final AppDatabase.DiaryEntry e) {
        Button export = primaryBtn(DocsText.export(), host.col(R.color.onAccent));
        shrinkDocBtn(export);
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p1.setMarginStart(host.dp(6));
        export.setOnClickListener(v -> saveDiaryToDownloads(e));
        row.addView(export, p1);
    }

    private void saveDiaryToDownloads(final AppDatabase.DiaryEntry e) {
        host.toast(DocsText.generating(e.title));
        new Thread(() -> {
            try {
                String body = host.db().getDiaryContent(e.id);
                String head = e.title + "\n"
                        + new SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.CHINA)
                        .format(new java.util.Date(e.createdAt)) + "\n\n";
                String content = head + (body == null ? "" : body);
                String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.CHINA)
                        .format(new java.util.Date());
                String safe = e.title.replaceAll("[\\\\/:*?\"<>|#]", "_");
                String fileName = safe + "_" + stamp + ".txt";
                File out = host.saveTextToDownloads(fileName, content);
                act.runOnUiThread(() -> {
                    if (act.isFinishing() || act.isDestroyed()) return;
                    if (out == null) {
                        host.toast(DocsText.saveFailedStorage());
                    } else {
                        host.toast(DocsText.savedTo(fileName, content.length()));
                    }
                });
            } catch (Exception ex) {
                final String msg = ex.getMessage();
                act.runOnUiThread(() -> host.toast(DocsText.saveFailed(msg)));
            }
        }).start();
    }

    @SuppressWarnings("SetTextI18n")
    private void renderGmDocsUi(ViewGroup container) {
        java.util.List<AppDatabase.GmDocGroup> groups;
        try {
            groups = host.db().listAllGmDocsGrouped();
        } catch (Exception e) {
            groups = new java.util.ArrayList<>();
        }
        if (groups.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(DocsText.emptyGroupDocs());
            empty.setTextColor(host.col(R.color.muted));
            empty.setTextSize(12.5F);
            empty.setLineSpacing(host.dp(3), 1.0F);
            empty.setPadding(host.dp(4), host.dp(20), host.dp(4), host.dp(4));
            container.addView(empty);
            return;
        }
        int total = 0;
        for (AppDatabase.GmDocGroup g : groups) total += g.docs.size();
        TextView sum = new TextView(this);
        sum.setText(DocsText.groupDocsSummary(total, groups.size()));
        sum.setTextColor(host.col(R.color.muted));
        sum.setTextSize(11.5F);
        sum.setPadding(host.dp(4), host.dp(2), host.dp(4), host.dp(10));
        container.addView(sum);

        for (AppDatabase.GmDocGroup g : groups) {
            container.addView(buildGmDocGroup(g));
        }
    }

    @SuppressWarnings("SetTextI18n")
    private View buildGmDocGroup(final AppDatabase.GmDocGroup g) {
        final boolean expanded = docsExpandedRooms.contains(g.roomId);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.setMargins(0, 0, 0, host.dp(10));
        box.setLayoutParams(blp);

        box.addView(buildGmDocGroupHead(g, expanded), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (!expanded) return box;

        addGmDocCards(box, g);
        return box;
    }

    /** 分组头：箭头 + 群名 + 份数，整行可点（点一下折叠/展开并重绘）。 */
    @SuppressWarnings("SetTextI18n")
    private View buildGmDocGroupHead(final AppDatabase.GmDocGroup g, boolean expanded) {
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(android.view.Gravity.CENTER_VERTICAL);
        head.setBackgroundResource(R.drawable.bg_panel);
        head.setPadding(host.dp(12), host.dp(11), host.dp(12), host.dp(11));
        head.setClickable(true);
        head.setOnClickListener(v -> {
            if (docsExpandedRooms.contains(g.roomId)) docsExpandedRooms.remove(g.roomId);
            else docsExpandedRooms.add(g.roomId);
            renderDocsUi();
        });

        TextView arrow = new TextView(this);
        arrow.setText(expanded ? DocsText.collapseGlyph() : DocsText.expandGlyph());
        arrow.setTextColor(host.col(R.color.accent));
        arrow.setTextSize(14.0F);
        head.addView(arrow);

        TextView name = new TextView(this);
        name.setText(DocsText.groupTitle(isBlank(g.roomTitle) ? DocsText.unnamedRoom() : g.roomTitle));
        name.setTextColor(host.col(R.color.text));
        name.setTextSize(14.0F);
        name.setTypeface(null, android.graphics.Typeface.BOLD);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nlp.setMargins(host.dp(8), 0, host.dp(8), 0);
        head.addView(name, nlp);

        TextView count = new TextView(this);
        count.setText(DocsText.groupCount(g.docs.size()));
        count.setTextColor(host.col(R.color.accent));
        count.setTextSize(12.0F);
        head.addView(count);
        return head;
    }

    /** 展开后的文档卡片：每张左缩 10dp、上留 8dp。 */
    private void addGmDocCards(LinearLayout box, AppDatabase.GmDocGroup g) {
        for (AppDatabase.GmDoc d : g.docs) {
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.setMargins(host.dp(10), host.dp(8), 0, 0);
            View c = buildGmDocCard(d);
            c.setLayoutParams(dlp);
            box.addView(c);
        }
    }

    @SuppressWarnings("SetTextI18n")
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

    /** 群文档卡片外壳：竖排、卡片底、14/12 内边距。 */
    private LinearLayout buildGmDocCardShell() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.card);
        card.setPadding(host.dp(14), host.dp(12), host.dp(14), host.dp(12));
        return card;
    }

    /** 标题：📄 + 方案名（空名回落「未命名方案」），加粗 14sp。 */
    private TextView buildGmDocTitle(AppDatabase.GmDoc d) {
        TextView title = new TextView(this);
        title.setText(DocsText.docTitle(isBlank(d.title) ? DocsText.unnamedPlan() : d.title));
        title.setTextColor(host.col(R.color.text));
        title.setTextSize(14.0F);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        return title;
    }

    /** 副标题：生成时间 · 字数 ·（可选）模型名。 */
    private TextView buildGmDocMeta(AppDatabase.GmDoc d) {
        TextView meta = new TextView(this);
        String when = new SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.CHINA)
                .format(new java.util.Date(d.createdAt));
        StringBuilder mb = new StringBuilder(DocsText.charsMeta(when, d.contentLength));
        if (!isBlank(d.modelName)) mb.append(" · ").append(d.modelName);
        meta.setText(mb.toString());
        meta.setTextColor(host.col(R.color.muted));
        meta.setTextSize(11.0F);
        meta.setPadding(0, host.dp(4), 0, 0);
        return meta;
    }

    /** 按钮行容器：右对齐、上方 10dp。 */
    private LinearLayout buildGmDocButtonRow() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(android.view.Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, host.dp(10), 0, 0);
        row.setLayoutParams(rlp);
        return row;
    }

    /** 「删除」：危险色，点击走二次确认。 */
    private void addDeleteGmDocButton(LinearLayout row, final AppDatabase.GmDoc d) {
        Button del = ghostBtn(CommonLabels.delete());
        del.setTextColor(host.col(R.color.danger));
        shrinkDocBtn(del);
        del.setOnClickListener(v -> confirmDeleteGmDoc(d));
        row.addView(del);
    }

    /** 「查看内容」：按 id 重新取全文，空则给空串。 */
    private void addPeekGmDocButton(LinearLayout row, final AppDatabase.GmDoc d) {
        Button peek = ghostBtn(DocsText.peek());
        peek.setTextColor(host.col(R.color.accent));
        shrinkDocBtn(peek);
        peek.setOnClickListener(v -> {
            AppDatabase.GmDoc full = host.db().getGmDoc(d.id);
            showDocContent(d.title, full == null ? "" : full.content);
        });
        LinearLayout.LayoutParams p0 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p0.setMarginStart(host.dp(6));
        row.addView(peek, p0);
    }

    /** 「导出文档」：写 Download 目录。 */
    private void addSaveGmDocButton(LinearLayout row, final AppDatabase.GmDoc d) {
        Button save = primaryBtn(DocsText.export(), host.col(R.color.onAccent));
        shrinkDocBtn(save);
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p1.setMarginStart(host.dp(6));
        save.setOnClickListener(v -> saveGmDocToDownloads(d));
        row.addView(save, p1);
    }

    /** 「发送文件」：次要底 + 强调字，走 FileProvider 分享。 */
    private void addShareGmDocButton(LinearLayout row, final AppDatabase.GmDoc d) {
        Button share = primaryBtn(DocsText.share(), host.col(R.color.onAccent));
        share.setBackgroundResource(R.drawable.btn_secondary);
        share.setTextColor(host.col(R.color.accent));
        shrinkDocBtn(share);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p2.setMarginStart(host.dp(6));
        share.setOnClickListener(v -> shareGmDocFile(d));
        row.addView(share, p2);
    }

    private void confirmDeleteGmDoc(final AppDatabase.GmDoc d) {
        String name = isBlank(d.title) ? DocsText.unnamedPlan() : d.title;
        host.showStyledConfirm(DocsText.deletePlanTitle(),
                DocsText.deletePlanMessage(name),
                CommonLabels.delete(), true,
                () -> {
                    host.db().deleteGmDoc(d.id);
                    renderDocsUi();
                    host.toast(DocsText.deleted());
                });
    }

    private void saveGmDocToDownloads(final AppDatabase.GmDoc d) {
        final String title = isBlank(d.title) ? DocsText.unnamedPlan() : d.title;
        host.toast(DocsText.generating(title));
        new Thread(() -> {
            try {
                String content = host.db().getGmDocContent(d.id);
                String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.CHINA)
                        .format(new java.util.Date());
                String safe = title.replaceAll("[\\\\/:*?\"<>|#]", "_");
                String fileName = safe + "_" + stamp + ".txt";
                File out = host.saveTextToDownloads(fileName, content);
                act.runOnUiThread(() -> {
                    if (act.isFinishing() || act.isDestroyed()) return;
                    if (out == null) host.toast(DocsText.saveFailedStorage());
                    else host.toast(DocsText.savedTo(fileName, content.length()));
                });
            } catch (Exception e) {
                final String msg = e.getMessage();
                act.runOnUiThread(() -> host.toast(DocsText.saveFailed(msg)));
            }
        }).start();
    }

    private void shareGmDocFile(final AppDatabase.GmDoc d) {
        final String title = isBlank(d.title) ? DocsText.unnamedPlan() : d.title;
        new Thread(() -> {
            try {
                String content = host.db().getGmDocContent(d.id);
                String stamp = new SimpleDateFormat("yyyyMMdd_HHmm", java.util.Locale.CHINA)
                        .format(new java.util.Date(d.createdAt));
                String safe = title.replaceAll("[\\\\/:*?\"<>|#]", "_");
                final String fileName = safe + "_" + stamp + ".txt";
                File dir = new File(act.getCacheDir(), "shared_plans");
                if (!dir.exists()) dir.mkdirs();
                File f = new File(dir, fileName);
                java.io.FileOutputStream fos = new java.io.FileOutputStream(f);
                fos.write(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                fos.flush();
                fos.close();
                final android.net.Uri uri = FileProvider.getUriForFile(this, FileProvider.AUTHORITY, f);
                act.runOnUiThread(() -> {
                    if (act.isFinishing() || act.isDestroyed()) return;
                    android.content.Intent it = new android.content.Intent(android.content.Intent.ACTION_SEND);
                    it.setType("text/plain");
                    it.putExtra(android.content.Intent.EXTRA_STREAM, uri);
                    it.putExtra(android.content.Intent.EXTRA_SUBJECT, title);
                    it.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    try {
                        act.startActivity(android.content.Intent.createChooser(it, DocsText.sendTitle(title)));
                    } catch (Exception e) {
                        host.toast(DocsText.noSendApp());
                    }
                });
            } catch (Exception e) {
                final String msg = e.getMessage();
                act.runOnUiThread(() -> host.toast(DocsText.sendFailed(msg)));
            }
        }).start();
    }

    @SuppressWarnings("SetTextI18n")
    private View buildDocCard(final AppDatabase.UserDoc d) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.card);
        card.setPadding(host.dp(14), host.dp(12), host.dp(14), host.dp(12));

        addDocTitle(card, d);
        addDocMeta(card, d);
        addDocPreview(card, d);
        addDocActions(card, d);
        return card;
    }

    private void addDocTitle(LinearLayout card, AppDatabase.UserDoc d) {
        TextView title = new TextView(this);
        title.setText(DocsText.docTitle(isBlank(d.title) ? DocsText.unnamedDoc() : d.title));
        title.setTextColor(host.col(R.color.text));
        title.setTextSize(14.0F);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        card.addView(title);
    }

    private void addDocMeta(LinearLayout card, AppDatabase.UserDoc d) {
        TextView meta = new TextView(this);
        String when = new SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.CHINA)
                .format(new java.util.Date(d.createdAt));
        meta.setText(DocsText.charsMeta(when, d.contentLength));
        meta.setTextColor(host.col(R.color.muted));
        meta.setTextSize(11.0F);
        meta.setPadding(0, host.dp(4), 0, 0);
        card.addView(meta);
    }

    private void addDocPreview(LinearLayout card, AppDatabase.UserDoc d) {
        String pv = d.preview == null ? "" : d.preview.trim().replace("\n", " ");
        if (pv.length() > 72) pv = pv.substring(0, 72) + "…";
        if (!pv.isEmpty()) {
            TextView preview = new TextView(this);
            preview.setText(pv);
            preview.setTextColor(host.col(R.color.text2));
            preview.setTextSize(11.5F);
            preview.setLineSpacing(host.dp(2), 1.0F);
            preview.setPadding(0, host.dp(6), 0, 0);
            card.addView(preview);
        }
    }

    private void addDocActions(LinearLayout card, final AppDatabase.UserDoc d) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(android.view.Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, host.dp(10), 0, 0);
        row.setLayoutParams(rlp);

        row.addView(docDeleteButton(d));
        row.addView(docPeekButton(d), docActionParams(host.dp(6)));
        row.addView(docSaveButton(d), docActionParams(host.dp(6)));
        row.addView(docShareButton(d), docActionParams(host.dp(6)));

        card.addView(row);
    }

    private LinearLayout.LayoutParams docActionParams(int marginStart) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginStart(marginStart);
        return lp;
    }

    private Button docDeleteButton(final AppDatabase.UserDoc d) {
        Button del = ghostBtn(CommonLabels.delete());
        del.setTextColor(host.col(R.color.danger));
        shrinkDocBtn(del);
        del.setOnClickListener(v -> confirmDeleteUserDoc(d));
        return del;
    }

    private Button docPeekButton(final AppDatabase.UserDoc d) {
        Button peek = ghostBtn(DocsText.peek());
        peek.setTextColor(host.col(R.color.accent));
        shrinkDocBtn(peek);
        peek.setOnClickListener(v -> {
            AppDatabase.UserDoc full = host.db().getUserDoc(d.id);
            showDocContent(d.title, full == null ? "" : full.content);
        });
        return peek;
    }

    private Button docSaveButton(final AppDatabase.UserDoc d) {
        Button save = primaryBtn(DocsText.export(), host.col(R.color.onAccent));
        shrinkDocBtn(save);
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p1.setMarginStart(host.dp(6));
        save.setOnClickListener(v -> saveUserDocToDownloads(d));
        return save;
    }

    private Button docShareButton(final AppDatabase.UserDoc d) {
        Button share = primaryBtn(DocsText.share(), host.col(R.color.onAccent));
        share.setBackgroundResource(R.drawable.btn_secondary);
        share.setTextColor(host.col(R.color.accent));
        shrinkDocBtn(share);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p2.setMarginStart(host.dp(6));
        share.setOnClickListener(v -> shareUserDocFile(d));
        return share;
    }

    private void confirmDeleteUserDoc(final AppDatabase.UserDoc d) {
        String name = isBlank(d.title) ? DocsText.unnamedDoc() : d.title;
        host.showStyledConfirm(DocsText.deleteDocTitle(),
                DocsText.deleteUserDocMessage(name),
                CommonLabels.delete(), true,
                () -> {
                    host.db().deleteUserDoc(d.id);
                    renderDocsUi();
                    host.toast(DocsText.deleted());
                });
    }

    private void saveUserDocToDownloads(final AppDatabase.UserDoc d) {
        final String title = isBlank(d.title) ? DocsText.unnamedDoc() : d.title;
        host.toast(DocsText.generatingDoc(title));
        new Thread(() -> {
            try {
                String content = host.db().getUserDocContent(d.id);
                String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.CHINA)
                        .format(new java.util.Date());
                String safe = title.replaceAll("[\\\\/:*?\"<>|#]", "_");
                String fileName = safe + "_" + stamp + ".txt";
                File out = host.saveTextToDownloads(fileName, content);
                act.runOnUiThread(() -> {
                    if (act.isFinishing() || act.isDestroyed()) return;
                    if (out == null) {
                        host.toast(DocsText.saveFailedStorage());
                    } else {
                        host.toast(DocsText.savedTo(fileName, content.length()));
                    }
                });
            } catch (Exception e) {
                final String msg = e.getMessage();
                act.runOnUiThread(() -> host.toast(DocsText.saveFailed(msg)));
            }
        }).start();
    }

    private void shareUserDocFile(final AppDatabase.UserDoc d) {
        final String title = isBlank(d.title) ? DocsText.unnamedDoc() : d.title;
        new Thread(() -> {
            try {
                String content = host.db().getUserDocContent(d.id);
                String stamp = new SimpleDateFormat("yyyyMMdd_HHmm", java.util.Locale.CHINA)
                        .format(new java.util.Date(d.createdAt));
                String safe = title.replaceAll("[\\\\/:*?\"<>|#]", "_");
                final String fileName = safe + "_" + stamp + ".txt";
                File dir = new File(act.getCacheDir(), "shared_plans");
                if (!dir.exists()) dir.mkdirs();
                File f = new File(dir, fileName);
                java.io.FileOutputStream fos = new java.io.FileOutputStream(f);
                fos.write(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                fos.flush();
                fos.close();
                final android.net.Uri uri = FileProvider.getUriForFile(this, FileProvider.AUTHORITY, f);
                act.runOnUiThread(() -> {
                    if (act.isFinishing() || act.isDestroyed()) return;
                    Intent it = new Intent(Intent.ACTION_SEND);
                    it.setType("text/plain");
                    it.putExtra(Intent.EXTRA_STREAM, uri);
                    it.putExtra(Intent.EXTRA_SUBJECT, fileName);
                    it.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    try {
                        act.startActivity(Intent.createChooser(it, DocsText.sendFileTo()));
                    } catch (Exception e2) {
                        host.toast(DocsText.shareFailed(e2.getMessage()));
                    }
                });
            } catch (Exception e) {
                final String msg = e.getMessage();
                act.runOnUiThread(() -> host.toast(DocsText.shareFailed(msg)));
            }
        }).start();
    }

    private Button smallButton(String text) {
        Button button = new Button(act);
        button.setText(text);
        button.setTextColor(host.col(R.color.text2));
        button.setTextSize(11);
        button.setAllCaps(false);
        button.setBackgroundResource(R.drawable.btn_ghost);
        button.setMinHeight(0);
        button.setMinimumHeight(0);
        button.setPadding(host.dp(10), host.dp(5), host.dp(10), host.dp(5));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(host.dp(6), 0, 0, 0);
        button.setLayoutParams(params);
        return button;
    }

    private Button primaryBtn(String text, int textColor) {
        Button b = smallButton(text);
        b.setTextColor(textColor);
        b.setBackgroundResource(R.drawable.btn_primary);
        b.setPadding(host.dp(16), host.dp(9), host.dp(16), host.dp(9));
        return b;
    }

    private Button ghostBtn(String text) {
        Button b = smallButton(text);
        b.setTextColor(host.col(R.color.muted));
        b.setBackgroundResource(R.drawable.btn_ghost);
        b.setPadding(host.dp(16), host.dp(9), host.dp(16), host.dp(9));
        return b;
    }

    private static boolean isBlank(String value) { return value == null || value.trim().isEmpty(); }
}
