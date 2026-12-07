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

    final Activity act;
    final Host host;
    private final DocsExtraViews extraViews;

    public DocsPanel(Activity act, Host host) {
        super(act);
        this.act = act;
        this.host = host;
        this.extraViews = new DocsExtraViews(this);
    }

    java.util.Set<Long> expandedRooms() {
        return docsExpandedRooms;
    }

    public void open() {
        if (!host.showDocsLibrary()) return;
        wireDocsTabs();
        renderDocsUi();
        View sv = act.findViewById(R.id.docsScroll);
        if (sv instanceof android.widget.ScrollView) ((android.widget.ScrollView) sv).scrollTo(0, 0);
    }

    int docsTab = 0;

    private final java.util.Set<Long> docsExpandedRooms = new java.util.HashSet<>();

    private void wireDocsTabs() {
        DocsShell.wireTabs(this);
    }

    void paintDocsTabs() {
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
    void renderDocsUi() {
        DocsShell.render(this);
    }

    @SuppressWarnings("SetTextI18n")
    void renderKnowledgeDocsUi(ViewGroup container) {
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

    void shrinkDocBtn(Button b) {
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

    void showDocContent(final String title, final String text) {
        showDocContent(DocsText.docIcon(), title, text);
    }

    /** icon 由调用方给（知识库文档=📄，日记=📖），标题行不再写死。 */
    void showDocContent(final String icon, final String title, final String text) {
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

    String knowledgeFullText(String title) {
        StringBuilder sb = new StringBuilder();
        for (AppDatabase.KnowledgeItem k : host.db().listKnowledgeByTitle(title)) {
            sb.append(k.chunk).append("\n");
        }
        return sb.toString().trim();
    }

    private void saveKnowledgeDocToDownloads(final String title, final long createdAt) {
        DocsExport.saveKnowledge(this, title, createdAt);
    }

    private void shareKnowledgeDocFile(final String title, final long createdAt) {
        DocsExport.shareKnowledge(this, title, createdAt);
    }

    @SuppressWarnings("SetTextI18n")
    void renderDiaryUi(ViewGroup container) {
        this.extraViews.renderDiary(container);
    }

    @SuppressWarnings("SetTextI18n")
    void renderGmDocsUi(ViewGroup container) {
        this.extraViews.renderGmDocs(container);
    }

    private final UserDocCardView.Host docCardHost = new UserDocCardView.Host() {
        @Override public android.content.Context context() { return DocsPanel.this; }
        @Override public Activity activity() { return act; }
        @Override public int dp(int v) { return host.dp(v); }
        @Override public int col(int res) { return host.col(res); }
        @Override public AppDatabase db() { return host.db(); }
        @Override public void toast(String msg) { host.toast(msg); }
        @Override public void showStyledConfirm(String title, String message, String ok, boolean danger,
                                                Runnable onOk) {
            host.showStyledConfirm(title, message, ok, danger, onOk);
        }
        @Override public File saveTextToDownloads(String fileName, String content) {
            return host.saveTextToDownloads(fileName, content);
        }
        @Override public void showDocContent(String title, String text) {
            DocsPanel.this.showDocContent(title, text);
        }
        @Override public void refreshList() { renderDocsUi(); }
        @Override public Button ghostButton(String text) { return ghostBtn(text); }
        @Override public Button primaryButton(String text, int color) { return primaryBtn(text, color); }
        @Override public void shrinkButton(Button b) { shrinkDocBtn(b); }
    };

    View buildDocCard(final AppDatabase.UserDoc d) {
        return new UserDocCardView(docCardHost).build(d);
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

    Button primaryBtn(String text, int textColor) {
        Button b = smallButton(text);
        b.setTextColor(textColor);
        b.setBackgroundResource(R.drawable.btn_primary);
        b.setPadding(host.dp(16), host.dp(9), host.dp(16), host.dp(9));
        return b;
    }

    Button ghostBtn(String text) {
        Button b = smallButton(text);
        b.setTextColor(host.col(R.color.muted));
        b.setBackgroundResource(R.drawable.btn_ghost);
        b.setPadding(host.dp(16), host.dp(9), host.dp(16), host.dp(9));
        return b;
    }
    static boolean isBlank(String value) { return value == null || value.trim().isEmpty(); }
}
