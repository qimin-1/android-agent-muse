package com.linyuan.app.tools;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import com.linyuan.app.AssistantAccessibilityService;
import com.linyuan.app.ai.AiClient;

import org.json.JSONObject;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;

/**
 * take_screenshot：keep=true 走系统相册（先在 MediaStore 占位，成功才转正）；
 * 否则只写应用临时目录，并按张数自动轮换。
 */
public final class ScreenshotToolHandler {

    public interface Host {
        Context context();
    }

    static final int TEMP_KEEP_MAX = 20;

    public static boolean handles(String name) {
        return "take_screenshot".equals(name);
    }

    public static String handle(Host host, JSONObject args) throws Exception {
        Context ctx = host.context();
        if (!AssistantAccessibilityService.canScreenshot()) {
            return err(ScreenshotToolText.noAccessibility());
        }
        final boolean keep = args.optBoolean("keep", false);

        final Uri[] pending = new Uri[1];
        File out;
        if (keep) {
            File gallery = createGalleryFile(ctx, pending);
            if (gallery == null) {
                return err(ScreenshotToolText.galleryCreateBlocked());
            }
            out = gallery;
        } else {
            File dir = ctx.getExternalFilesDir("screenshots_temp");
            if (dir == null) dir = new File(ctx.getFilesDir(), "screenshots_temp");
            if (!dir.exists() && !dir.mkdirs()) return err(ScreenshotToolText.tempDirFailed());
            out = new File(dir, "shot_"
                    + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA).format(new Date()) + ".png");
        }
        File done = AssistantAccessibilityService.screenshotTo(out);
        if (done == null) {
            if (keep) {
                finishGallery(ctx, pending[0], false);
                pending[0] = null;
            }
            return err(ScreenshotToolText.screenshotEmpty());
        }
        if (keep) {
            finishGallery(ctx, pending[0], true);
            pending[0] = null;
        } else {
            pruneTemp(done.getParentFile(), TEMP_KEEP_MAX);
        }

        String note = keep ? ScreenshotToolText.keptNote()
                : ScreenshotToolText.tempNote(TEMP_KEEP_MAX);
        return new JSONObject().put("saved", true).put("path", done.getAbsolutePath())
                .put(AiClient.KEY_VISION_IMAGE, done.getAbsolutePath())
                .put("kept", keep)
                .put("in_gallery", keep)
                .put("size_bytes", done.length())
                .put("note", note)
                .toString();
    }

    private static File createGalleryFile(Context ctx, Uri[] pending) {
        try {
            String name = "shot_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA)
                    .format(new Date()) + ".png";
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues v = new ContentValues();
                v.put(MediaStore.Images.Media.DISPLAY_NAME, name);
                v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                v.put(MediaStore.Images.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_PICTURES + "/" + ScreenshotToolText.gallerySubdir());
                v.put(MediaStore.Images.Media.IS_PENDING, 1);
                Uri uri = ctx.getContentResolver().insert(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                if (uri == null) return null;
                pending[0] = uri;

                String path = queryMediaStorePath(ctx, uri);
                if (path != null) return new File(path);

                finishGallery(ctx, uri, false);
                pending[0] = null;
                return null;
            }

            File dir = new File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    ScreenshotToolText.gallerySubdir());
            if (!dir.exists() && !dir.mkdirs()) return null;
            return new File(dir, name);
        } catch (Throwable t) {
            android.util.Log.w("VC_SHOT", ScreenshotToolText.galleryCreateFailed(t.getMessage()));
            return null;
        }
    }

    private static String queryMediaStorePath(Context ctx, Uri uri) {
        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(uri, new String[]{
                    MediaStore.Images.Media.DATA}, null, null, null);
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(MediaStore.Images.Media.DATA);
                if (idx >= 0) return c.getString(idx);
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Throwable ignored) { }
        }
        return null;
    }

    private static void finishGallery(Context ctx, Uri uri, boolean wrote) {
        if (uri == null) return;
        try {
            if (wrote) {
                ContentValues v = new ContentValues();
                v.put(MediaStore.Images.Media.IS_PENDING, 0);
                ctx.getContentResolver().update(uri, v, null, null);
                android.util.Log.i("VC_SHOT", ScreenshotToolText.savedToGallery(uri.toString()));
            } else {
                ctx.getContentResolver().delete(uri, null, null);
                android.util.Log.i("VC_SHOT", ScreenshotToolText.galleryPlaceholderRemoved());
            }
        } catch (Throwable t) {
            android.util.Log.w("VC_SHOT", ScreenshotToolText.galleryFinishFailed(t.getMessage()));
        }
    }

    private static void pruneTemp(File dir, int maxKeep) {
        if (dir == null || maxKeep <= 0) return;
        try {
            File[] files = dir.listFiles((d, n) -> n != null && n.toLowerCase().endsWith(".png"));
            if (files == null || files.length <= maxKeep) return;
            Arrays.sort(files, (a, b) -> a.getName().compareTo(b.getName()));
            int removeCount = files.length - maxKeep;
            int removed = 0;
            for (int i = 0; i < removeCount; i++) {
                if (files[i].delete()) removed++;
            }
            android.util.Log.i("VC_SHOT", ScreenshotToolText.tempPruned(removed, maxKeep));
        } catch (Throwable t) {
            android.util.Log.w("VC_SHOT", ScreenshotToolText.tempPruneFailed(t.getMessage()));
        }
    }

    private static String err(String msg) { return ToolJson.err(msg); }
}
