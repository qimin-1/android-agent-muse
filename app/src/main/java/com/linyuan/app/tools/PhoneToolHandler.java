package com.linyuan.app.tools;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.provider.AlarmClock;
import android.provider.CalendarContract;
import android.provider.ContactsContract;
import android.provider.MediaStore;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 相册、音量、亮度、勿扰、闹钟、应用列表、短信、通讯录、日历、系统信息。 */
public final class PhoneToolHandler {

    public interface Host {
        Context context();

        boolean hasPermission(String permission);

        void runOnUi(Runnable r);

        /** 只改本应用界面的亮度（0..1），由宿主操作 Window 属性。 */
        void applyAppBrightness(float value);

        long defaultCalendarId();
    }

    private PhoneToolHandler() { }

    public static boolean handles(String name) {
        if (name == null) return false;
        switch (name) {
            case "read_photos":
            case "set_volume":
            case "set_brightness":
            case "set_dnd":
            case "set_alarm":
            case "list_apps":
            case "read_sms":
            case "list_contacts":
            case "read_calendar":
            case "add_calendar_event":
            case "get_system_info":
                return true;
            default:
                return false;
        }
    }

    public static String handle(Host host, String name, JSONObject args) throws Exception {
        try {
            switch (name) {
                case "read_photos": return readPhotos(host, args);
                case "set_volume": return setVolume(host, args);
                case "set_brightness": return setBrightness(host, args);
                case "set_dnd": return setDnd(host, args);
                case "set_alarm": return setAlarm(host, args);
                case "list_apps": return listApps(host);
                case "read_sms": return readSms(host, args);
                case "list_contacts": return listContacts(host, args);
                case "read_calendar": return readCalendar(host);
                case "add_calendar_event": return addCalendarEvent(host, args);
                case "get_system_info": return systemInfo();
                default: return err("未知手机工具");
            }
        } catch (Exception e) {
            return err(e.getMessage() == null ? "手机工具失败" : e.getMessage());
        }
    }

    private static String readPhotos(Host host, JSONObject args) throws Exception {
        int count = Math.min(10, Math.max(1, args.optInt("count", 5)));
        if (!host.hasPermission(Manifest.permission.READ_MEDIA_IMAGES)
                && !host.hasPermission(Manifest.permission.READ_EXTERNAL_STORAGE)) {
            return err("读取相册需要照片权限，请先在设置里授予（设置→应用→lin渊→权限→照片）");
        }
        JSONArray list = new JSONArray();
        Uri collection = Build.VERSION.SDK_INT >= 29
                ? MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                : MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
        String[] proj = {
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.DATE_TAKEN,
                MediaStore.Images.Media._ID
        };
        Cursor c = resolver(host).query(collection, proj, null, null,
                MediaStore.Images.Media.DATE_TAKEN + " DESC");
        if (c != null) {
            int n = 0;
            while (c.moveToNext() && n < count) {
                String nm = c.getString(0);
                long taken = c.getLong(1);
                JSONObject o = new JSONObject().put("name", nm == null ? "未命名" : nm);
                if (taken > 0) {
                    o.put("time", new SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(new Date(taken)));
                }
                list.put(o);
                n++;
            }
            c.close();
        }
        return ok(list.length() == 0 ? "相册里没有照片" : "最近照片：\n" + list.toString());
    }

    private static String setVolume(Host host, JSONObject args) throws Exception {
        String action = args.optString("action", "");
        AudioManager am = (AudioManager) host.context().getSystemService(Context.AUDIO_SERVICE);
        if (am == null) return err("无法访问音量");
        int stream = AudioManager.STREAM_MUSIC;
        int max = am.getStreamMaxVolume(stream);
        int cur = am.getStreamVolume(stream);
        switch (action) {
            case "up":
                am.setStreamVolume(stream, Math.min(max, cur + 1), 0);
                return ok("音量已调大");
            case "down":
                am.setStreamVolume(stream, Math.max(0, cur - 1), 0);
                return ok("音量已调小");
            case "max":
                am.setStreamVolume(stream, max, 0);
                return ok("音量已调到最大");
            case "mute":
                am.setStreamVolume(stream, 0, 0);
                return ok("已静音");
            case "unmute":
                am.setStreamVolume(stream, Math.max(1, max / 2), 0);
                return ok("已取消静音");
            case "set": {
                int p = clampPercent(args.optInt("percent", 50));
                am.setStreamVolume(stream, volumeIndex(max, p), 0);
                return ok("音量已调到 " + p + "%");
            }
            default:
                return err("未知音量操作");
        }
    }

    private static String setBrightness(Host host, JSONObject args) {
        int p = clampPercent(args.optInt("percent", 50));
        float brightness = p / 100f;
        host.runOnUi(() -> host.applyAppBrightness(brightness));
        return ok("屏幕亮度已调到 " + p + "%（仅本应用界面，系统亮度需手动设置）");
    }

    private static String setDnd(Host host, JSONObject args) throws Exception {
        boolean on = args.optBoolean("on", false);
        android.app.NotificationManager nm =
                (android.app.NotificationManager) host.context().getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return err("无法访问通知");
        if (!nm.isNotificationPolicyAccessGranted()) {
            return err("开启勿扰需要「勿扰模式」访问权限，请在 设置→通知→勿扰模式 里授权");
        }
        nm.setInterruptionFilter(on
                ? android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY
                : android.app.NotificationManager.INTERRUPTION_FILTER_ALL);
        return ok(on ? "已开启勿扰模式" : "已关闭勿扰模式");
    }

    private static String setAlarm(Host host, JSONObject args) {
        int hour = args.optInt("hour", 7);
        int minute = args.optInt("minute", 0);
        String label = args.optString("label", "lin渊闹钟");
        Intent alarm = new Intent(AlarmClock.ACTION_SET_ALARM);
        alarm.putExtra(AlarmClock.EXTRA_HOUR, hour);
        alarm.putExtra(AlarmClock.EXTRA_MINUTES, minute);
        alarm.putExtra(AlarmClock.EXTRA_MESSAGE, label);
        alarm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            host.context().startActivity(alarm);
        } catch (Exception e) {
            return err("无法打开系统闹钟应用");
        }
        return ok("已打开系统闹钟，设置为 " + hour + ":" + String.format(Locale.US, "%02d", minute) + "（请在闹钟界面点保存）");
    }

    private static String listApps(Host host) throws Exception {
        // 全量返回（2026-10-17 改）：原来只给前 30 个，模型看不到"拼多多"
        // 和"拼多多商家版"同时存在，只能靠关键词猜，于是老开错那个。
        // 应用名就是几个字，全量也就几 KB —— 让它按"名字 + 包名"精确指定。
        JSONArray apps = new JSONArray();
        PackageManager pm = host.context().getPackageManager();
        List<ApplicationInfo> infos = pm.getInstalledApplications(0);
        int total = 0;
        for (ApplicationInfo info : infos) {
            String label = info.loadLabel(pm).toString();
            if (label == null || label.trim().isEmpty()) continue;
            boolean sys = (info.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            JSONObject o = new JSONObject().put("name", label.trim()).put("package", info.packageName);
            if (sys) o.put("system", true);
            apps.put(o);
            total++;
        }
        return ok("已安装应用（共 " + total + " 个，name=显示名 / package=包名，"
                + "system=true 是系统应用）。要打开哪个就直接用 open_app 传它完整的 name 或 package：\n"
                + apps.toString());
    }

    private static String readSms(Host host, JSONObject args) throws Exception {
        if (!host.hasPermission(Manifest.permission.READ_SMS)) {
            return err("读取短信需要短信权限，请先在设置里授予（设置→应用→lin渊→权限→短信）");
        }
        int count = Math.min(20, Math.max(1, args.optInt("count", 5)));
        JSONArray list = new JSONArray();
        Cursor c = resolver(host).query(Uri.parse("content://sms/inbox"),
                new String[]{"address", "body", "date"}, null, null, "date DESC");
        if (c != null) {
            int n = 0;
            while (c.moveToNext() && n < count) {
                String addr = c.getString(0);
                String body = c.getString(1);
                long date = c.getLong(2);
                String bodyShort = body == null ? "" : (body.length() > 120 ? body.substring(0, 120) + "…" : body);
                list.put(new JSONObject()
                        .put("from", addr == null ? "未知" : addr)
                        .put("content", bodyShort)
                        .put("time", date > 0
                                ? new SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(new Date(date))
                                : ""));
                n++;
            }
            c.close();
        }
        return ok(list.length() == 0 ? "没有短信" : "最近短信：\n" + list.toString());
    }

    private static String listContacts(Host host, JSONObject args) throws Exception {
        if (!host.hasPermission(Manifest.permission.READ_CONTACTS)) {
            return err("读取通讯录需要通讯录权限，请先在设置里授予（设置→应用→lin渊→权限→通讯录）");
        }
        String kw = args.optString("keyword", "").trim();
        JSONArray list = new JSONArray();
        Uri uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI;
        Cursor c = resolver(host).query(uri,
                new String[]{
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Phone.NUMBER},
                null, null, null);
        if (c != null) {
            try {
                int n = 0;
                while (c.moveToNext() && n < 50) {
                    String nm = c.getString(0);
                    String num = c.getString(1);
                    if (nm == null) continue;
                    if (!kw.isEmpty() && !nm.contains(kw) && (num == null || !num.contains(kw))) continue;
                    list.put(new JSONObject().put("name", nm).put("number", num == null ? "" : num));
                    n++;
                }
            } finally {
                c.close();
            }
        }
        return ok(list.length() == 0 ? "没有匹配的联系人" : "通讯录：\n" + list.toString());
    }

    private static String readCalendar(Host host) throws Exception {
        if (!host.hasPermission(Manifest.permission.READ_CALENDAR)) {
            return err("读取日历需要日历权限，请先在设置里授予（设置→应用→lin渊→权限→日历）");
        }
        JSONArray list = new JSONArray();
        long start = System.currentTimeMillis();
        long end = start + 7L * 24 * 3600 * 1000;
        Uri uri = CalendarContract.Events.CONTENT_URI;
        Cursor c = resolver(host).query(uri,
                new String[]{CalendarContract.Events.TITLE, CalendarContract.Events.DTSTART},
                CalendarContract.Events.DTSTART + ">=? AND " + CalendarContract.Events.DTSTART + "<=?",
                new String[]{String.valueOf(start), String.valueOf(end)},
                CalendarContract.Events.DTSTART + " ASC");
        if (c != null) {
            int n = 0;
            while (c.moveToNext() && n < 20) {
                String title = c.getString(0);
                long dt = c.getLong(1);
                list.put(new JSONObject()
                        .put("title", title == null ? "日程" : title)
                        .put("time", new SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(new Date(dt))));
                n++;
            }
            c.close();
        }
        return ok(list.length() == 0 ? "未来 7 天没有日程" : "近期日程：\n" + list.toString());
    }

    private static String addCalendarEvent(Host host, JSONObject args) throws Exception {
        if (!host.hasPermission(Manifest.permission.WRITE_CALENDAR)) {
            return err("写入日历需要日历权限，请先在系统设置里授予本应用的日历权限");
        }
        String title = args.optString("title", "").trim();
        int year = args.optInt("year", 0);
        int month = args.optInt("month", 0);
        int day = args.optInt("day", 0);
        int hour = args.optInt("hour", -1);
        int minute = args.optInt("minute", 0);
        int duration = args.optInt("duration_minutes", 60);
        String location = args.optString("location", "").trim();
        int remindBefore = args.optInt("remind_minutes", 15);
        if (title.isEmpty() || year <= 0 || month <= 0 || day <= 0 || hour < 0) {
            return err("缺少必填参数（title/year/month/day/hour/minute）");
        }
        java.util.Calendar begin = java.util.Calendar.getInstance();
        begin.set(year, month - 1, day, hour, minute, 0);
        begin.set(java.util.Calendar.MILLISECOND, 0);
        long startMs = begin.getTimeInMillis();
        if (startMs < System.currentTimeMillis() - 60_000L) {
            return err("这个时间已经过去了（" + new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)
                    .format(new Date(startMs)) + "），请确认日期");
        }
        long endMs = startMs + Math.max(5, duration) * 60_000L;
        try {
            ContentValues v = new ContentValues();
            v.put(CalendarContract.Events.TITLE, title);
            v.put(CalendarContract.Events.DTSTART, startMs);
            v.put(CalendarContract.Events.DTEND, endMs);
            if (!location.isEmpty()) v.put(CalendarContract.Events.EVENT_LOCATION, location);
            v.put(CalendarContract.Events.CALENDAR_ID, host.defaultCalendarId());
            Uri uri = resolver(host).insert(CalendarContract.Events.CONTENT_URI, v);
            if (uri == null) return err("写入日历失败（返回空）");
            long eventId = Long.parseLong(uri.getLastPathSegment());

            if (remindBefore > 0) {
                ContentValues rv = new ContentValues();
                rv.put(CalendarContract.Reminders.EVENT_ID, eventId);
                rv.put(CalendarContract.Reminders.MINUTES, remindBefore);
                rv.put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT);
                try {
                    resolver(host).insert(CalendarContract.Reminders.CONTENT_URI, rv);
                } catch (Exception ignored) { }
            }
            String when = new SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(new Date(startMs));
            return new JSONObject().put("ok", true)
                    .put("message", "已写入日历：" + title + " · " + when
                            + (remindBefore > 0 ? "（提前 " + remindBefore + " 分钟提醒）" : ""))
                    .toString();
        } catch (Exception e) {
            return err("写入日历失败：" + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
        }
    }

    private static String systemInfo() throws Exception {
        StatFs stat = new StatFs(Environment.getDataDirectory().getPath());
        long totalBytes = stat.getTotalBytes();
        long availBytes = stat.getAvailableBytes();
        long totalMem = Runtime.getRuntime().totalMemory();
        long maxMem = Runtime.getRuntime().maxMemory();
        Locale l = Locale.CHINA;
        return new JSONObject()
                .put("model", Build.MODEL)
                .put("brand", Build.BRAND)
                .put("android_version", Build.VERSION.RELEASE)
                .put("storage_total", String.format(l, "%.1fGB", totalBytes / 1073741824.0))
                .put("storage_free", String.format(l, "%.1fGB", availBytes / 1073741824.0))
                .put("app_heap_used_mb", String.format(l, "%.0fMB", totalMem / 1048576.0))
                .put("app_heap_max_mb", String.format(l, "%.0fMB", maxMem / 1048576.0))
                .toString();
    }

    private static ContentResolver resolver(Host host) {
        return host.context().getContentResolver();
    }

    static int clampPercent(int p) {
        return Math.max(0, Math.min(100, p));
    }

    /** 百分比 → 音量档位（四舍五入，至少 0，至多 max）。 */
    static int volumeIndex(int max, int percent) {
        if (max <= 0) return 0;
        return Math.round(max * clampPercent(percent) / 100f);
    }

    private static String ok(String msg) { return ToolJson.ok(msg); }

    private static String err(String msg) { return ToolJson.err(msg); }
}