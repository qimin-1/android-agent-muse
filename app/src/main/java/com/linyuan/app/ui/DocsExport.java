package com.linyuan.app.ui;

import android.app.Activity;

import com.linyuan.app.FileProvider;
import com.linyuan.app.data.AppDatabase;

import java.io.File;
import java.text.SimpleDateFormat;

import static com.linyuan.app.ui.DocsPanel.isBlank;

/**
 * 文档库的「导出到下载 / 分享文件」（L-010 从 DocsPanel 外提）。
 *
 * <p>后台线程生成文本、回主线程 toast 或拉起分享；文件名去非法字符的规则与拆分前一致。
 */
final class DocsExport {

    private DocsExport() { }

    static void saveKnowledge(DocsPanel p, final String title, final long createdAt) {
        p.host.toast(DocsText.generatingDoc(title));
        new Thread(() -> {
            try {
                String content = p.knowledgeFullText(title);
                String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.CHINA)
                        .format(new java.util.Date());
                String safe = title.replaceAll("[\\\\/:*?\"<>|#]", "_");
                String fileName = safe + "_" + stamp + ".txt";
                File out = p.host.saveTextToDownloads(fileName, content);
                p.act.runOnUiThread(() -> {
                    if (p.act.isFinishing() || p.act.isDestroyed()) return;
                    if (out == null) {
                        p.host.toast(DocsText.saveFailedStorage());
                    } else {
                        p.host.toast(DocsText.savedTo(fileName, content.length()));
                    }
                });
            } catch (Exception e) {
                final String msg = e.getMessage();
                p.act.runOnUiThread(() -> p.host.toast(DocsText.saveFailed(msg)));
            }
        }).start();
    }
    static void shareKnowledge(DocsPanel p, final String title, final long createdAt) {
        new Thread(() -> {
            try {
                String content = p.knowledgeFullText(title);
                String stamp = new SimpleDateFormat("yyyyMMdd_HHmm", java.util.Locale.CHINA)
                        .format(new java.util.Date(createdAt));
                String safe = title.replaceAll("[\\\\/:*?\"<>|#]", "_");
                final String fileName = safe + "_" + stamp + ".txt";
                File dir = new File(p.act.getCacheDir(), "shared_plans");
                if (!dir.exists()) dir.mkdirs();
                File f = new File(dir, fileName);
                java.io.FileOutputStream fos = new java.io.FileOutputStream(f);
                fos.write(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                fos.flush();
                fos.close();
                final android.net.Uri uri = FileProvider.getUriForFile(p.act, FileProvider.AUTHORITY, f);
                p.act.runOnUiThread(() -> {
                    if (p.act.isFinishing() || p.act.isDestroyed()) return;
                    android.content.Intent it = new android.content.Intent(android.content.Intent.ACTION_SEND);
                    it.setType("text/plain");
                    it.putExtra(android.content.Intent.EXTRA_STREAM, uri);
                    it.putExtra(android.content.Intent.EXTRA_SUBJECT, title);
                    it.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    try {
                        p.act.startActivity(android.content.Intent.createChooser(it, DocsText.sendTitle(title)));
                    } catch (Exception e) {
                        p.host.toast(DocsText.noSendApp());
                    }
                });
            } catch (Exception e) {
                final String msg = e.getMessage();
                p.act.runOnUiThread(() -> p.host.toast(DocsText.sendFailed(msg)));
            }
        }).start();
    }
    static void saveDiary(DocsPanel p, final AppDatabase.DiaryEntry e) {
        p.host.toast(DocsText.generating(e.title));
        new Thread(() -> {
            try {
                String body = p.host.db().getDiaryContent(e.id);
                String head = e.title + "\n"
                        + new SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.CHINA)
                        .format(new java.util.Date(e.createdAt)) + "\n\n";
                String content = head + (body == null ? "" : body);
                String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.CHINA)
                        .format(new java.util.Date());
                String safe = e.title.replaceAll("[\\\\/:*?\"<>|#]", "_");
                String fileName = safe + "_" + stamp + ".txt";
                File out = p.host.saveTextToDownloads(fileName, content);
                p.act.runOnUiThread(() -> {
                    if (p.act.isFinishing() || p.act.isDestroyed()) return;
                    if (out == null) {
                        p.host.toast(DocsText.saveFailedStorage());
                    } else {
                        p.host.toast(DocsText.savedTo(fileName, content.length()));
                    }
                });
            } catch (Exception ex) {
                final String msg = ex.getMessage();
                p.act.runOnUiThread(() -> p.host.toast(DocsText.saveFailed(msg)));
            }
        }).start();
    }
    static void saveGmDoc(DocsPanel p, final AppDatabase.GmDoc d) {
        final String title = isBlank(d.title) ? DocsText.unnamedPlan() : d.title;
        p.host.toast(DocsText.generating(title));
        new Thread(() -> {
            try {
                String content = p.host.db().getGmDocContent(d.id);
                String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.CHINA)
                        .format(new java.util.Date());
                String safe = title.replaceAll("[\\\\/:*?\"<>|#]", "_");
                String fileName = safe + "_" + stamp + ".txt";
                File out = p.host.saveTextToDownloads(fileName, content);
                p.act.runOnUiThread(() -> {
                    if (p.act.isFinishing() || p.act.isDestroyed()) return;
                    if (out == null) p.host.toast(DocsText.saveFailedStorage());
                    else p.host.toast(DocsText.savedTo(fileName, content.length()));
                });
            } catch (Exception e) {
                final String msg = e.getMessage();
                p.act.runOnUiThread(() -> p.host.toast(DocsText.saveFailed(msg)));
            }
        }).start();
    }
    static void shareGmDoc(DocsPanel p, final AppDatabase.GmDoc d) {
        final String title = isBlank(d.title) ? DocsText.unnamedPlan() : d.title;
        new Thread(() -> {
            try {
                String content = p.host.db().getGmDocContent(d.id);
                String stamp = new SimpleDateFormat("yyyyMMdd_HHmm", java.util.Locale.CHINA)
                        .format(new java.util.Date(d.createdAt));
                String safe = title.replaceAll("[\\\\/:*?\"<>|#]", "_");
                final String fileName = safe + "_" + stamp + ".txt";
                File dir = new File(p.act.getCacheDir(), "shared_plans");
                if (!dir.exists()) dir.mkdirs();
                File f = new File(dir, fileName);
                java.io.FileOutputStream fos = new java.io.FileOutputStream(f);
                fos.write(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                fos.flush();
                fos.close();
                final android.net.Uri uri = FileProvider.getUriForFile(p.act, FileProvider.AUTHORITY, f);
                p.act.runOnUiThread(() -> {
                    if (p.act.isFinishing() || p.act.isDestroyed()) return;
                    android.content.Intent it = new android.content.Intent(android.content.Intent.ACTION_SEND);
                    it.setType("text/plain");
                    it.putExtra(android.content.Intent.EXTRA_STREAM, uri);
                    it.putExtra(android.content.Intent.EXTRA_SUBJECT, title);
                    it.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    try {
                        p.act.startActivity(android.content.Intent.createChooser(it, DocsText.sendTitle(title)));
                    } catch (Exception e) {
                        p.host.toast(DocsText.noSendApp());
                    }
                });
            } catch (Exception e) {
                final String msg = e.getMessage();
                p.act.runOnUiThread(() -> p.host.toast(DocsText.sendFailed(msg)));
            }
        }).start();
    }
}
