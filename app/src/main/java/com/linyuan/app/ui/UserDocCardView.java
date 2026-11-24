package com.linyuan.app.ui;

import android.app.Activity;
import android.content.Context;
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

/** 「用户文档」卡片（r623 从 DocsPanel 外提）：标题/元信息/预览/四个动作与导出分享。 */
final class UserDocCardView {

    interface Host {
        Context context();

        Activity activity();

        int dp(int v);

        int col(int res);

        AppDatabase db();

        void toast(String msg);

        void showStyledConfirm(String title, String message, String ok, boolean danger, Runnable onOk);

        File saveTextToDownloads(String fileName, String content);

        void showDocContent(String title, String text);

        void refreshList();

        Button ghostButton(String text);

        Button primaryButton(String text, int color);

        void shrinkButton(Button b);
    }

    private final Host host;

    UserDocCardView(Host host) {
        this.host = host;
    }

    View build(final AppDatabase.UserDoc d) {
        LinearLayout card = new LinearLayout(host.context());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.card);
        card.setPadding(host.dp(14), host.dp(12), host.dp(14), host.dp(12));

        addTitle(card, d);
        addMeta(card, d);
        addPreview(card, d);
        addActions(card, d);
        return card;
    }

    private void addTitle(LinearLayout card, AppDatabase.UserDoc d) {
        TextView title = new TextView(host.context());
        title.setText(DocsText.docTitle(isBlank(d.title) ? DocsText.unnamedDoc() : d.title));
        title.setTextColor(host.col(R.color.text));
        title.setTextSize(14.0F);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        card.addView(title);
    }

    private void addMeta(LinearLayout card, AppDatabase.UserDoc d) {
        TextView meta = new TextView(host.context());
        String when = new SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.CHINA)
                .format(new java.util.Date(d.createdAt));
        meta.setText(DocsText.charsMeta(when, d.contentLength));
        meta.setTextColor(host.col(R.color.muted));
        meta.setTextSize(11.0F);
        meta.setPadding(0, host.dp(4), 0, 0);
        card.addView(meta);
    }

    private void addPreview(LinearLayout card, AppDatabase.UserDoc d) {
        String pv = d.preview == null ? "" : d.preview.trim().replace("\n", " ");
        if (pv.length() > 72) {
            pv = pv.substring(0, 72) + "…";
        }
        if (!pv.isEmpty()) {
            TextView preview = new TextView(host.context());
            preview.setText(pv);
            preview.setTextColor(host.col(R.color.text2));
            preview.setTextSize(11.5F);
            preview.setLineSpacing(host.dp(2), 1.0F);
            preview.setPadding(0, host.dp(6), 0, 0);
            card.addView(preview);
        }
    }

    private void addActions(LinearLayout card, final AppDatabase.UserDoc d) {
        LinearLayout row = new LinearLayout(host.context());
        row.setGravity(android.view.Gravity.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(0, host.dp(10), 0, 0);
        row.setLayoutParams(rlp);

        row.addView(deleteButton(d));
        row.addView(peekButton(d), actionParams(host.dp(6)));
        row.addView(saveButton(d), actionParams(host.dp(6)));
        row.addView(shareButton(d), actionParams(host.dp(6)));

        card.addView(row);
    }

    private LinearLayout.LayoutParams actionParams(int marginStart) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginStart(marginStart);
        return lp;
    }

    private Button deleteButton(final AppDatabase.UserDoc d) {
        Button del = host.ghostButton(CommonLabels.delete());
        del.setTextColor(host.col(R.color.danger));
        host.shrinkButton(del);
        del.setOnClickListener(v -> confirmDelete(d));
        return del;
    }

    private Button peekButton(final AppDatabase.UserDoc d) {
        Button peek = host.ghostButton(DocsText.peek());
        peek.setTextColor(host.col(R.color.accent));
        host.shrinkButton(peek);
        peek.setOnClickListener(v -> {
            AppDatabase.UserDoc full = host.db().getUserDoc(d.id);
            host.showDocContent(d.title, full == null ? "" : full.content);
        });
        return peek;
    }

    private Button saveButton(final AppDatabase.UserDoc d) {
        Button save = host.primaryButton(DocsText.export(), host.col(R.color.onAccent));
        host.shrinkButton(save);
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p1.setMarginStart(host.dp(6));
        save.setOnClickListener(v -> saveToDownloads(d));
        return save;
    }

    private Button shareButton(final AppDatabase.UserDoc d) {
        Button share = host.primaryButton(DocsText.share(), host.col(R.color.onAccent));
        share.setBackgroundResource(R.drawable.btn_secondary);
        share.setTextColor(host.col(R.color.accent));
        host.shrinkButton(share);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p2.setMarginStart(host.dp(6));
        share.setOnClickListener(v -> shareFile(d));
        return share;
    }

    private void confirmDelete(final AppDatabase.UserDoc d) {
        String name = isBlank(d.title) ? DocsText.unnamedDoc() : d.title;
        host.showStyledConfirm(DocsText.deleteDocTitle(),
                DocsText.deleteUserDocMessage(name),
                CommonLabels.delete(), true,
                () -> {
                    host.db().deleteUserDoc(d.id);
                    host.refreshList();
                    host.toast(DocsText.deleted());
                });
    }

    private void saveToDownloads(final AppDatabase.UserDoc d) {
        final String title = isBlank(d.title) ? DocsText.unnamedDoc() : d.title;
        host.toast(DocsText.generatingDoc(title));
        final Activity act = host.activity();
        new Thread(() -> {
            try {
                String content = host.db().getUserDocContent(d.id);
                String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.CHINA)
                        .format(new java.util.Date());
                String safe = title.replaceAll("[\\\\/:*?\"<>|#]", "_");
                String fileName = safe + "_" + stamp + ".txt";
                File out = host.saveTextToDownloads(fileName, content);
                act.runOnUiThread(() -> {
                    if (act.isFinishing() || act.isDestroyed()) {
                        return;
                    }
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

    private void shareFile(final AppDatabase.UserDoc d) {
        final String title = isBlank(d.title) ? DocsText.unnamedDoc() : d.title;
        final Activity act = host.activity();
        new Thread(() -> {
            try {
                String content = host.db().getUserDocContent(d.id);
                String stamp = new SimpleDateFormat("yyyyMMdd_HHmm", java.util.Locale.CHINA)
                        .format(new java.util.Date(d.createdAt));
                String safe = title.replaceAll("[\\\\/:*?\"<>|#]", "_");
                final String fileName = safe + "_" + stamp + ".txt";
                File dir = new File(act.getCacheDir(), "shared_plans");
                if (!dir.exists()) {
                    dir.mkdirs();
                }
                File f = new File(dir, fileName);
                java.io.FileOutputStream fos = new java.io.FileOutputStream(f);
                fos.write(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                fos.flush();
                fos.close();
                final android.net.Uri uri = FileProvider.getUriForFile(host.context(), FileProvider.AUTHORITY, f);
                act.runOnUiThread(() -> {
                    if (act.isFinishing() || act.isDestroyed()) {
                        return;
                    }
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

    private static boolean isBlank(String value) { return value == null || value.trim().isEmpty(); }
}