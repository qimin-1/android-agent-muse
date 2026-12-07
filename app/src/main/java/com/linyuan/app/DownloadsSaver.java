package com.linyuan.app;

import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * V3-030：把文本写进「下载」目录。
 *
 * <p>Android 10 起优先走 MediaStore（不需要存储权限），失败或旧系统再退回公共 Downloads 目录。
 * 两个分支都把异常写进日志并返回 null，调用方据此提示导出失败。
 */
final class DownloadsSaver {

    private DownloadsSaver() {
    }

    static File save(Context context, String fileName, String content) {
        byte[] bytes = (content == null ? "" : content).getBytes(StandardCharsets.UTF_8);
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                ContentValues v = new ContentValues();
                v.put("_display_name", fileName);
                v.put("mime_type", "text/plain");
                v.put("relative_path", Environment.DIRECTORY_DOWNLOADS);
                Uri uri = context.getContentResolver().insert(
                        android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                if (uri != null) {
                    OutputStream os = context.getContentResolver().openOutputStream(uri);
                    if (os != null) {
                        os.write(bytes);
                        os.flush();
                        os.close();
                        return new File("/sdcard/Download/" + fileName);
                    }
                }
            } catch (Exception e) {
                android.util.Log.w("VC_EXPORT", com.linyuan.app.core.PlatformLogText.mediaStoreWriteFailed(e.getMessage()));
            }
        }
        try {
            File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
            if (!dir.exists()) {
                dir.mkdirs();
            }
            File out = new File(dir, fileName);
            FileOutputStream fos = new FileOutputStream(out);
            fos.write(bytes);
            fos.flush();
            fos.close();
            return out;
        } catch (Exception e) {
            android.util.Log.w("VC_EXPORT", com.linyuan.app.core.PlatformLogText.directWriteFailed(e.getMessage()));
            return null;
        }
    }
}