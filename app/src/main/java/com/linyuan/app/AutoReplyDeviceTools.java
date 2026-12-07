package com.linyuan.app;

import com.linyuan.app.auto.AutoReplyLog;
import com.linyuan.app.auto.AutoReplyText;
import java.util.List;

import android.content.Intent;

import org.json.JSONObject;

import com.linyuan.app.ai.AiClient;

/** 自动回复的打开应用/截屏/包名解析（V3-018 从 AutoReplyService 外提）。 */
final class AutoReplyDeviceTools {

    private static final String TAG = "VC_AUTOREPLY";

    private AutoReplyDeviceTools() { }

static String openApp(AutoReplyService svc, JSONObject args) {
        String app = args.optString("app", "").trim();
        if (app.isEmpty()) {
            return err("app must not be empty");
        }
        String pkg = resolvePackage(svc, app);
        if (pkg == null) {
            return err("No app found matching \"" + app + "\"");
        }
        try {
            Intent launch = svc.getPackageManager().getLaunchIntentForPackage(pkg);
            if (launch == null) {
                return err("This app has no launchable screen");
            }
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            svc.startActivity(launch);

            Thread.sleep(2200);
            return ok("Opened " + app + " (current foreground: " + AssistantAccessibilityService.foregroundPackage() + ")");
        } catch (Throwable t) {
            return err("Failed to open: " + t.getMessage());
        }
    }

    static String screenshot(AutoReplyService svc, JSONObject args) {
        if (!AssistantAccessibilityService.canScreenshot()) {
            return err("Cannot take a screenshot: the accessibility service is not enabled.");
        }
        try {
            java.io.File dir = svc.getExternalFilesDir("screenshots_temp");
            if (dir == null) {
                dir = new java.io.File(svc.getFilesDir(), "screenshots_temp");
            }
            if (!dir.exists() && !dir.mkdirs()) {
                return err("Cannot create the screenshot directory");
            }
            java.io.File out = new java.io.File(dir, "auto_"
                    + new java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.CHINA)
                    .format(new java.util.Date()) + ".png");
            java.io.File done = AssistantAccessibilityService.screenshotTo(out);
            if (done == null) {
                return err("The system returned no screenshot (the current screen may forbid screen capture)");
            }

            pruneTemp(dir, 20, done);

            return new JSONObject()
                    .put("success", true)
                    .put("path", done.getAbsolutePath())
                    .put(AiClient.KEY_VISION_IMAGE, done.getAbsolutePath())
                    .put("note", "The screen image has been shown to you directly; judge from what you see, do not guess.")
                    .toString();
        } catch (Throwable t) {
            return err("Screenshot failed: " + t.getMessage());
        }
    }

    private static void pruneTemp(java.io.File dir, int maxKeep, java.io.File keep) {
        try {
            java.io.File[] files = dir.listFiles((d, n) -> n != null && n.toLowerCase().endsWith(".png"));
            if (files == null || files.length <= maxKeep) {
                return;
            }

            java.util.Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
            int deleted = 0;
            for (int i = maxKeep; i < files.length; i++) {

                if (keep != null && files[i].equals(keep)) {
                    continue;
                }
                if (files[i].delete()) {
                    deleted++;
                }
            }
            if (deleted > 0) {
                android.util.Log.i(TAG, AutoReplyLog.pruned(deleted, maxKeep));
            }
        } catch (Throwable ignored) { /* 忽略 */ }
    }

    private static String resolvePackage(AutoReplyService svc, String app) {
        String a = app.trim().toLowerCase();
        if (a.contains(".")) {
            return app.trim();
        }
        if (a.contains(AutoReplyText.wechatAlias())
                && !a.contains(AutoReplyText.enterpriseAlias())) {
            return "com.tencent.mm";
        }
        if (a.contains("qq")) {
            return "com.tencent.mobileqq";
        }

        try {
            android.content.pm.PackageManager pm = svc.getPackageManager();
            List<android.content.pm.ApplicationInfo> apps =
                    pm.getInstalledApplications(android.content.pm.PackageManager.GET_META_DATA);
            for (android.content.pm.ApplicationInfo ai : apps) {
                CharSequence label = pm.getApplicationLabel(ai);
                if (label != null && label.toString().equalsIgnoreCase(app.trim())) {
                    return ai.packageName;
                }
            }
        } catch (Throwable ignored) { /* 忽略 */ }
        return null;
    }

    private static String ok(String msg) {
        try {
            return new JSONObject().put("success", true).put("message", msg).toString();
        } catch (Exception e) {
            return "{\"success\":true}";
        }
    }

    private static String err(String msg) {
        try {
            return new JSONObject().put("success", false).put("error", msg).toString();
        } catch (Exception e) {
            return "{\"success\":false}";
        }
    }
}
