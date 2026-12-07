package com.linyuan.app;

import android.content.Context;
import android.graphics.Rect;
import android.os.Build;
import android.view.WindowManager;

/** 灵动岛的挖孔/状态栏几何（V3-019 从 SystemIslandService 外提，数值与兜底不变）。 */
final class IslandGeometry {

    private IslandGeometry() { }

    static int cutoutBottom(Context ctx) {
        int fallback = statusBarHeight(ctx);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WindowManager wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
                if (wm != null) {
                    android.view.Display d = wm.getDefaultDisplay();
                    if (d != null) {
                        android.view.DisplayCutout cut = d.getCutout();
                        if (cut != null) {
                            java.util.List<Rect> rects = cut.getBoundingRects();
                            if (rects != null && !rects.isEmpty()) {
                                int bottom = 0;
                                for (Rect r : rects) {
                                    if (r != null && r.bottom > bottom) {
                                        bottom = r.bottom;
                                    }
                                }
                                if (bottom > 0) {
                                    return bottom;
                                }
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
            /* 取不到挖孔时走状态栏兜底 */
        }
        return fallback;
    }

    static int[] cameraHoleRect(Context ctx) {
        try {
            String[] files = {"/my_product/build.prop", "/odm/etc/build.prop",
                    "/vendor/build.prop", "/system/build.prop"};
            for (String path : files) {
                java.io.File f = new java.io.File(path);
                if (!f.canRead()) {
                    continue;
                }
                java.io.BufferedReader br = null;
                try {
                    br = new java.io.BufferedReader(new java.io.InputStreamReader(
                            new java.io.FileInputStream(f), "UTF-8"));
                    String line;
                    while ((line = br.readLine()) != null) {
                        if (!line.startsWith("ro.oplus.display.screenhole.positon=")) {
                            continue;
                        }
                        String v = line.substring(line.indexOf('=') + 1).trim();

                        int colon = v.indexOf(':');
                        if (colon <= 0) {
                            continue;
                        }
                        String[] a = v.substring(0, colon).split(",");
                        String[] b = v.substring(colon + 1).split(",");
                        if (a.length < 2 || b.length < 2) {
                            continue;
                        }
                        int left = Integer.parseInt(a[0].trim());
                        int top = Integer.parseInt(a[1].trim());
                        int right = Integer.parseInt(b[0].trim());
                        int bottom = Integer.parseInt(b[1].trim());
                        if (right > left && bottom > top) {
                            return new int[]{left, top, right, bottom};
                        }
                    }
                } finally {
                    if (br != null) {
                        try {
                            br.close();
                        } catch (Throwable ignored) {
                            /* 关闭失败不影响结果 */
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
            /* 读不到属性文件时走 DisplayCutout */
        }
        Rect cr = cutoutRect(ctx);
        if (cr != null && cr.height() > 0) {
            return new int[]{cr.left, cr.top, cr.right, cr.bottom};
        }
        return null;
    }

    static int cameraHoleCenterY(Context ctx) {
        int[] r = cameraHoleRect(ctx);
        if (r != null) {
            return (r[1] + r[3]) / 2;
        }
        return 0;
    }

    static Rect cutoutRect(Context ctx) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WindowManager wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
                if (wm != null) {
                    android.view.Display d = wm.getDefaultDisplay();
                    if (d != null) {
                        android.view.DisplayCutout cut = d.getCutout();
                        if (cut != null) {
                            java.util.List<Rect> rects = cut.getBoundingRects();
                            if (rects != null) {
                                Rect best = null;
                                for (Rect r : rects) {
                                    if (r != null && r.width() > 0 && r.height() > 0) {
                                        if (best == null || (long) r.width() * r.height()
                                                > (long) best.width() * best.height()) {
                                            best = r;
                                        }
                                    }
                                }
                                if (best != null) {
                                    return best;
                                }
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
            /* 取不到挖孔时按无挖孔处理 */
        }
        return null;
    }

    private static int statusBarHeight(Context ctx) {
        try {
            int id = ctx.getResources().getIdentifier("status_bar_height", "dimen", "android");
            if (id > 0) {
                int h = ctx.getResources().getDimensionPixelSize(id);
                if (h > 0) {
                    return h;
                }
            }
        } catch (Throwable ignored) {
            /* 读不到系统资源时用固定兜底 */
        }
        return 110;
    }

    /** 挖孔两侧能放下的三段宽度：narrow / idle / work。 */
    static int[] lobeWidths(int gapW, Context ctx, int dp6, int dp30, int dpWork,
                            int dpIdle, int dpNarrow) {
        int w = screenWidthPx(ctx);
        int centerL = w / 2 - gapW / 2;
        int centerR = w / 2 + gapW / 2;

        int leftLimit = (int) (w * 0.157f);
        int rightLimit = (int) (w * 0.696f);
        int freeL = Math.max(0, centerL - leftLimit) - dp6;
        int freeR = Math.max(0, rightLimit - centerR) - dp6;
        int maxLobe = Math.min(freeL, freeR);
        int work = Math.min(dpWork, Math.max(dp30, maxLobe));
        int idle = Math.min(dpIdle, work);
        int narrow = Math.min(dpNarrow, idle);
        return new int[]{narrow, idle, work};
    }

    private static int screenWidthPx(Context ctx) {
        try {
            android.util.DisplayMetrics dm = new android.util.DisplayMetrics();
            WindowManager wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
            if (wm != null && wm.getDefaultDisplay() != null) {
                wm.getDefaultDisplay().getRealMetrics(dm);
                if (dm.widthPixels > 0) {
                    return dm.widthPixels;
                }
            }
        } catch (Throwable ignored) {
            /* 取不到真实宽度时退回资源宽度 */
        }
        return ctx.getResources().getDisplayMetrics().widthPixels;
    }
}