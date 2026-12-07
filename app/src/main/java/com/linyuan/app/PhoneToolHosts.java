package com.linyuan.app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;

import com.linyuan.app.core.AppNameResolver;
import com.linyuan.app.tools.PhoneToolHandler;
import com.linyuan.app.tools.SystemToolHandler;

/**
 * V3-030：系统工具与电话工具的两个宿主，连同 App 名解析、联系人查询、拨号、默认日历。
 *
 * <p>这组代码只被工具分发用，但原来把「名字 → 包名」的三层解析和 ContentResolver 查询都堆在
 * Activity 里；外提后 Activity 只保留一个懒加载与三行转发，解析的歧义集合也留在本类里。
 */
final class PhoneToolHosts {

    private final MainActivity activity;

    /** 匹配不唯一时的说明（给模型看，让它改用完整名或包名）。null = 能唯一定位。 */
    private String lastAmbiguousApps = null;

    PhoneToolHosts(MainActivity activity) {
        this.activity = activity;
    }

    SystemToolHandler.Host systemTools() {
        return new SystemToolHandler.Host() {
            public android.content.Context context() { return activity; }

            public boolean hasPermission(String permission) {
                return activity.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
            }

            public String openApp(String app) throws Exception { return openAppByName(app); }

            public String lookupContact(String name) { return lookupContactNumber(name); }

            public void runOnUi(Runnable r) { activity.runOnUiThread(r); }

            public void placeCall(String number) { PhoneToolHosts.this.placeCall(number); }
        };
    }

    PhoneToolHandler.Host phoneTools() {
        return new PhoneToolHandler.Host() {
            public android.content.Context context() { return activity; }

            public boolean hasPermission(String permission) {
                return activity.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
            }

            public void runOnUi(Runnable r) { activity.runOnUiThread(r); }

            public void applyAppBrightness(float value) {
                try {
                    android.view.Window win = activity.getWindow();
                    android.view.WindowManager.LayoutParams lp = win.getAttributes();
                    lp.screenBrightness = value;
                    win.setAttributes(lp);
                } catch (Exception ignored) {
                    // 没有窗口时忽略亮度请求
                }
            }

            public long defaultCalendarId() { return PhoneToolHosts.this.getDefaultCalendarId(); }
        };
    }

    private String openAppByName(String app) throws Exception {
        final String pkg = resolveAppPackage(app);
        if (pkg == null) {
            if (lastAmbiguousApps != null) {
                // 有多个都叫这个名（拼多多 / 拼多多商家版）：不猜，让模型报完整名或包名
                return activity.toolErr(com.linyuan.app.core.ToolReplyText.ambiguousApp(app, lastAmbiguousApps));
            }
            return activity.toolErr(com.linyuan.app.core.ToolReplyText.appNotFound(app));
        }
        activity.runOnUiThread(() -> {
            try {
                Intent launch = activity.getPackageManager().getLaunchIntentForPackage(pkg);
                if (launch == null) {
                    launch = new Intent(Intent.ACTION_MAIN);
                }
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                activity.startActivity(launch);
            } catch (Exception e) {
                activity.toast(com.linyuan.app.core.ExternalActionText.appOpenFailed(e.getMessage()));
            }
        });
        return activity.toolOk(com.linyuan.app.core.ToolReplyText.openingApp(app));
    }

    private String resolveAppPackage(String app) {
        AppNameResolver.Result r = AppNameResolver.resolve(this::installedAppsForResolver, app);
        lastAmbiguousApps = r.ambiguous;
        return r.pkg;
    }

    private java.util.List<String[]> installedAppsForResolver() {
        java.util.List<String[]> list = new java.util.ArrayList<>();
        try {
            Intent mainIntent = new Intent(Intent.ACTION_MAIN, null)
                    .addCategory(Intent.CATEGORY_LAUNCHER);
            java.util.List<android.content.pm.ResolveInfo> infos =
                    activity.getPackageManager().queryIntentActivities(mainIntent, 0);
            for (android.content.pm.ResolveInfo info : infos) {
                list.add(new String[]{
                        info.loadLabel(activity.getPackageManager()).toString(),
                        info.activityInfo.packageName});
            }
        } catch (Exception ignored) {
            // 查询失败时返回空清单，解析器会走「找不到」
        }
        return list;
    }

    private String lookupContactNumber(String name) {
        Cursor cursor = null;
        try {
            android.net.Uri uri = android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_URI;
            String[] projection = {
                    android.provider.ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER
            };
            cursor = activity.getContentResolver().query(uri, projection, null, null, null);
            if (cursor == null) {
                return null;
            }
            String best = null;
            while (cursor.moveToNext()) {
                String n = cursor.getString(0);
                String num = cursor.getString(1);
                if (num == null) {
                    continue;
                }
                if (n != null && n.equals(name)) {
                    return num.trim();
                }
                if (best == null && n != null && n.contains(name)) {
                    best = num.trim();
                }
            }
            return best;
        } catch (Exception e) {
            return null;
        } finally {

            if (cursor != null) {
                try {
                    cursor.close();
                } catch (Exception ignored) {
                    // 已关闭或游标不可用
                }
            }
        }
    }

    private void placeCall(String number) {
        try {
            Intent intent;
            if (activity.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
                intent = new Intent(Intent.ACTION_CALL, android.net.Uri.parse("tel:" + number));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            } else {
                activity.toast(com.linyuan.app.core.ExternalActionText.dialPermissionMissing());
                intent = new Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:" + number));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            }
            activity.startActivity(intent);
        } catch (Exception e) {
            activity.toast(com.linyuan.app.core.ExternalActionText.dialFailed(e.getMessage()));
        }
    }

    private long getDefaultCalendarId() {
        try {
            Cursor c = activity.getContentResolver().query(
                    android.provider.CalendarContract.Calendars.CONTENT_URI,
                    new String[]{android.provider.CalendarContract.Calendars._ID,
                            android.provider.CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL},
                    null, null, null);
            if (c != null) {
                while (c.moveToNext()) {
                    long id = c.getLong(0);
                    int access = c.getInt(1);
                    if (access >= android.provider.CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR) {
                        c.close();
                        return id;
                    }
                }
                c.close();
            }
        } catch (Exception ignored) {
            // 没有日历权限时回退到默认 id
        }
        return 1L;
    }
}