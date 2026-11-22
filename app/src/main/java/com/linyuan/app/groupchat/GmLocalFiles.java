package com.linyuan.app.groupchat;

import android.app.Activity;
import android.content.ContentValues;
import android.net.Uri;
import android.os.Environment;
import android.os.Build.VERSION;
import android.provider.MediaStore.Downloads;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * 本地文件 / 内置资源读写：第 326 轮从 GroupChatManager 原样搬出的三个方法。
 *
 * <p>三件事：按 devroles/engineers/personas 三目录顺序找内置角色 md；把图片文件读成 Base64（失败返回 null，
 * 不抛）；把文本写进「下载」——API 29+ 先走 MediaStore，失败或无权限回落到公共下载目录。
 *
 * <p>只依赖 Activity（assets 与 contentResolver），不碰群聊状态；读不到时都返回调用方能消化的空值。
 */
final class GmLocalFiles {

   private final Activity activity;

   GmLocalFiles(Activity activity) {
      this.activity = activity;
   }

   String readAssetPrompt(String fileName, String fallbackDesc) {
      if (fileName == null || fileName.trim().isEmpty()) return fallbackDesc == null ? "" : fallbackDesc;
      String[] dirs = new String[]{"devroles/", "engineers/", "personas/"};
      for (String dir : dirs) {
         java.io.InputStream is = null;
         try {
            is = this.activity.getAssets().open(dir + fileName + ".md");
            byte[] buf = new byte[is.available()];
            int n = is.read(buf);
            if (n > 0) return new String(buf, 0, n, java.nio.charset.StandardCharsets.UTF_8);
         } catch (Exception ignored) {
         } finally {
            if (is != null) try { is.close(); } catch (Exception ignored) { }
         }
      }
      android.util.Log.w("VC_GM", "读不到内置角色提示词 assets: " + fileName);
      return fallbackDesc == null ? "" : fallbackDesc;
   }

   String readImageAsBase64(String path) {
      if (path == null || path.trim().isEmpty()) return null;
      try {
         java.io.File f = new java.io.File(path.trim());
         if (!f.exists() || !f.isFile()) return null;
         byte[] bytes = new byte[(int) f.length()];
         java.io.FileInputStream in = new java.io.FileInputStream(f);
         try {
            int off = 0;
            while (off < bytes.length) {
               int n = in.read(bytes, off, bytes.length - off);
               if (n <= 0) break;
               off += n;
            }
         } finally {
            try { in.close(); } catch (Exception ignored) { }
         }
         return android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP);
      } catch (Exception e) {
         return null;
      }
   }

   File saveTextToDownloads(String fileName, String content) {
      byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
      if (VERSION.SDK_INT >= 29) {
         try {
            ContentValues v = new ContentValues();
            v.put("_display_name", fileName);
            v.put("mime_type", "text/plain");
            v.put("relative_path", Environment.DIRECTORY_DOWNLOADS);
            Uri uri = this.activity.getContentResolver().insert(Downloads.EXTERNAL_CONTENT_URI, v);
            if (uri != null) {
               OutputStream os = this.activity.getContentResolver().openOutputStream(uri);
               if (os != null) {
                  os.write(bytes);
                  os.flush();
                  os.close();
                  return new File("/sdcard/Download/" + fileName);
               }
            }
         } catch (Exception e) {
            Log.w("VC_EXPORT", "MediaStore 写入失败，试直接写: " + e.getMessage());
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
         Log.w("VC_EXPORT", "直接写入也失败: " + e.getMessage());
         return null;
      }
   }
}
