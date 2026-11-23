package com.linyuan.app.data;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * 图片进出的两条落地路径：Uri → 缩到 768 长边再压 JPEG 82 → Base64；
 * Base64 → {@code files/imgs/img_<时间戳>.jpg}。
 *
 * <p>采样与缩放拆成两个纯函数，JVM 单测直接覆盖；IO 部分只依赖 Context。
 */
public final class ImageStore {

    public static final int MAX_SIDE = 768;

    public static final int JPEG_QUALITY = 82;

    private ImageStore() {
    }

    /** 只读图头拿到原图尺寸，换算成取样倍数；探测失败按原逻辑向上抛出（整条读取失败）。 */
    private static int probeSampleSize(Context ctx, Uri uri) throws Exception {
        BitmapFactory.Options probe = new BitmapFactory.Options();
        probe.inJustDecodeBounds = true;
        InputStream pis = ctx.getContentResolver().openInputStream(uri);
        if (pis != null) {
            try {
                BitmapFactory.decodeStream(pis, null, probe);
            } finally {
                pis.close();
            }
        }
        return sampleSize(probe.outWidth, probe.outHeight, MAX_SIDE);
    }

    /** 读 Uri、按需降采样、超长边再等比缩到 {@link #MAX_SIDE}，最后压成 JPEG Base64。 */
    public static String load(Context ctx, Uri uri) {
        Bitmap bitmap = null;
        Bitmap scaled = null;
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = probeSampleSize(ctx, uri);
            InputStream is = ctx.getContentResolver().openInputStream(uri);
            if (is == null) {
                return null;
            }
            try {
                bitmap = BitmapFactory.decodeStream(is, null, opts);
            } finally {
                is.close();
            }
            if (bitmap == null) {
                return null;
            }
            scaled = bitmap;
            int w = bitmap.getWidth();
            int h = bitmap.getHeight();
            if (w > MAX_SIDE || h > MAX_SIDE) {
                int[] target = targetSize(w, h, MAX_SIDE);
                scaled = Bitmap.createScaledBitmap(bitmap, target[0], target[1], true);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out);
            Log.i("VC_IMG", "compressed to " + out.size() + " bytes, size "
                    + scaled.getWidth() + "x" + scaled.getHeight());
            return java.util.Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (Exception e) {
            return null;
        } finally {
            if (scaled != null && scaled != bitmap) {
                try {
                    scaled.recycle();
                } catch (Exception ignored) {
                }
            }
            if (bitmap != null) {
                try {
                    bitmap.recycle();
                } catch (Exception ignored) {
                }
            }
        }
    }

    /** 把 Base64 写进 {@code files/imgs/}，返回绝对路径；空输入或写失败返回 null。 */
    public static String save(Context ctx, String b64) {
        if (b64 == null || b64.isEmpty()) {
            return null;
        }
        try {
            File dir = new File(ctx.getFilesDir(), "imgs");
            if (!dir.exists()) {
                dir.mkdirs();
            }
            File f = new File(dir, "img_" + System.currentTimeMillis() + ".jpg");
            byte[] bytes = java.util.Base64.getDecoder().decode(b64);
            FileOutputStream out = new FileOutputStream(f);
            try {
                out.write(bytes);
            } finally {
                try {
                    out.close();
                } catch (Exception ignored) {
                }
            }
            return f.getAbsolutePath();
        } catch (Exception e) {
            return null;
        }
    }

    /** 原逻辑的降采样：长边每翻倍一次取样，直到两边都落进 {@code maxSide}。 */
    public static int sampleSize(int width, int height, int maxSide) {
        int sample = 1;
        if (width > 0 && height > 0) {
            while (width / (sample * 2) >= maxSide || height / (sample * 2) >= maxSide) {
                sample *= 2;
            }
        }
        return sample;
    }

    /** 等比缩到 {@code maxSide} 以内；本来就不超则原样返回，最小 1 像素。 */
    public static int[] targetSize(int width, int height, int maxSide) {
        if (width <= maxSide && height <= maxSide) {
            return new int[]{width, height};
        }
        float scale = Math.min((float) maxSide / width, (float) maxSide / height);
        return new int[]{Math.max(1, (int) (width * scale)), Math.max(1, (int) (height * scale))};
    }
}