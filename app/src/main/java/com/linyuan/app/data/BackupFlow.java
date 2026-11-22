package com.linyuan.app.data;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;

import com.linyuan.app.FileProvider;
import com.linyuan.app.core.BackupSummary;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 记忆/对话备份的三条路：导出到用户选的文件、从文件恢复、生成到缓存目录并分享。
 *
 * <p>第 346 轮从 MainActivity 原样搬出。读写都在后台线程，结果回主线程 toast；恢复成功后刷新
 * 记忆库与知识库两个列表。Activity 只保留两个请求码的跳转与按钮接线。
 */
public final class BackupFlow {

    public interface Host {
        Activity activity();
        AppDatabase db();
        void runInBackground(Runnable task);
        void runOnUi(Runnable task);
        void toast(String message);
        /** 与 !isFinishing() && !isDestroyed() 等价。 */
        boolean uiAlive();
        void loadMemoryUi();
        void loadKnowledgeUi();
    }

    public static final int REQ_EXPORT = 2006;
    public static final int REQ_IMPORT = 2007;

    private final Host host;

    public BackupFlow(Host host) {
        this.host = host;
    }

    /** 导出备份到用户选的文件。 */
    public void exportTo(Uri uri) {
        host.toast("正在备份…");
        host.runInBackground(() -> {
            int[] counts = null;
            String err = null;
            try {
                OutputStream os = host.activity().getContentResolver().openOutputStream(uri);
                if (os == null) throw new Exception("打开所选文件失败");
                counts = host.db().exportBackupTo(os);
                os.flush();
                os.close();
            } catch (Exception e) {
                err = e.getMessage();
            }
            final int[] c = counts;
            final String e2 = err;
            host.runOnUi(() -> {
                if (!host.uiAlive()) return;
                if (c == null) {
                    host.toast("备份失败：" + e2);
                    return;
                }
                host.toast(BackupSummary.exportMessage(c));
            });
        });
    }

    /** 从用户选的文件恢复备份。 */
    public void restoreFrom(Uri uri) {
        host.toast("正在恢复…");
        host.runInBackground(() -> {
            int[] counts = null;
            String err = null;
            try {
                InputStream is = host.activity().getContentResolver().openInputStream(uri);
                counts = host.db().restoreBackupFrom(is);
                is.close();
            } catch (Exception e) {
                err = e.getMessage();
            }
            final int[] c2 = counts;
            final String e2 = err;
            host.runOnUi(() -> {
                if (!host.uiAlive()) return;
                if (c2 == null) {
                    host.toast("恢复失败：" + e2);
                    return;
                }
                host.toast(BackupSummary.restoreMessage(c2));
                host.loadMemoryUi();
                host.loadKnowledgeUi();
            });
        });
    }

    public void launchExportPicker() {
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.CHINA).format(new Date());
        Intent it = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        it.addCategory(Intent.CATEGORY_OPENABLE);
        it.setType("application/json");
        it.putExtra(Intent.EXTRA_TITLE, "voice_companion_backup_" + stamp + ".json");
        try {

            it.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI,
                    android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI);
        } catch (Exception ignored) {}
        try {
            host.activity().startActivityForResult(it, REQ_EXPORT);
        } catch (Exception e) {
            host.toast("无法打开保存对话框：" + e.getMessage());
        }
    }

    public void launchImportPicker() {
        Intent it = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        it.addCategory(Intent.CATEGORY_OPENABLE);
        it.setType("*/*");
        try {
            it.putExtra(Intent.EXTRA_MIME_TYPES,
                    new String[]{"application/json", "text/plain", "application/octet-stream"});
        } catch (Exception ignored) {}
        try {
            host.activity().startActivityForResult(it, REQ_IMPORT);
        } catch (Exception e) {
            host.toast(com.linyuan.app.core.MediaEntryText.pickerOpenFailed(e.getMessage()));
        }
    }

    public void shareToChat() {
        final String stamp = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.CHINA).format(new Date());
        final String fileName = "voice_companion_backup_" + stamp + ".json";
        host.toast("正在生成备份…");
        host.runInBackground(() -> {
            String err = null;
            try {

                File dir = new File(host.activity().getCacheDir(), "shared_plans");
                if (!dir.exists()) dir.mkdirs();
                File f = new File(dir, fileName);
                OutputStream os = new FileOutputStream(f);
                host.db().exportBackupTo(os);
                os.flush();
                os.close();
            } catch (Exception e) {
                err = e.getMessage();
            }
            final String e2 = err;
            host.runOnUi(() -> {
                if (!host.uiAlive()) return;
                if (e2 != null) {
                    host.toast("生成备份失败：" + e2);
                    return;
                }
                try {
                    File f = new File(new File(host.activity().getCacheDir(), "shared_plans"), fileName);
                    Uri uri = FileProvider.getUriForFile(host.activity(), FileProvider.AUTHORITY, f);
                    Intent it = new Intent(Intent.ACTION_SEND);
                    it.setType("application/json");
                    it.putExtra(Intent.EXTRA_STREAM, uri);
                    it.putExtra(Intent.EXTRA_SUBJECT, fileName);
                    it.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    host.activity().startActivity(Intent.createChooser(it, "发送备份到微信/QQ（微信里发出后长按可收藏）"));
                } catch (Exception e) {
                    host.toast("分享失败：" + e.getMessage());
                }
            });
        });
    }
}