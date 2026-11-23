package com.linyuan.app.tools;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 手机系统工具固定回执与权限提示的精确值（r521 收口）。 */
public class PhoneToolTextTest {

    @Test
    public void genericCopyIsExact() {
        assertEquals("未知手机工具", PhoneToolText.unknownTool());
        assertEquals("手机工具失败", PhoneToolText.toolFailed());
        assertEquals("…", PhoneToolText.ellipsis());
        assertEquals("M月d日 HH:mm", PhoneToolText.dateShort());
    }

    @Test
    public void photosCopyIsExact() {
        assertEquals("读取相册需要照片权限，请先在设置里授予（设置→应用→lin渊→权限→照片）",
                PhoneToolText.photosPermission());
        assertEquals("未命名", PhoneToolText.unnamed());
        assertEquals("相册里没有照片", PhoneToolText.photosEmpty());
        assertEquals("最近照片：\n[]", PhoneToolText.photosList("[]"));
    }

    @Test
    public void volumeCopyIsExact() {
        assertEquals("无法访问音量", PhoneToolText.volumeUnavailable());
        assertEquals("音量已调大", PhoneToolText.volumeUp());
        assertEquals("音量已调小", PhoneToolText.volumeDown());
        assertEquals("音量已调到最大", PhoneToolText.volumeMax());
        assertEquals("已静音", PhoneToolText.muted());
        assertEquals("已取消静音", PhoneToolText.unmuted());
        assertEquals("音量已调到 35%", PhoneToolText.volumeSet(35));
        assertEquals("未知音量操作", PhoneToolText.volumeUnknown());
        assertEquals("屏幕亮度已调到 35%（仅本应用界面，系统亮度需手动设置）",
                PhoneToolText.brightnessSet(35));
    }

    @Test
    public void dndAndAlarmCopyIsExact() {
        assertEquals("无法访问通知", PhoneToolText.notificationUnavailable());
        assertEquals("开启勿扰需要「勿扰模式」访问权限，请在 设置→通知→勿扰模式 里授权",
                PhoneToolText.dndPermission());
        assertEquals("已开启勿扰模式", PhoneToolText.dnd(true));
        assertEquals("已关闭勿扰模式", PhoneToolText.dnd(false));
        assertEquals("lin渊闹钟", PhoneToolText.alarmLabel());
        assertEquals("无法打开系统闹钟应用", PhoneToolText.alarmUnavailable());
        assertEquals("已打开系统闹钟，设置为 7:05（请在闹钟界面点保存）",
                PhoneToolText.alarmOpened(7, "05"));
    }

    @Test
    public void appsAndSmsCopyIsExact() {
        assertEquals("已安装应用（共 2 个，name=显示名 / package=包名，system=true 是系统应用）。"
                + "要打开哪个就直接用 open_app 传它完整的 name 或 package：\n[]",
                PhoneToolText.appsHeader(2, "[]"));
        assertEquals("读取短信需要短信权限，请先在设置里授予（设置→应用→lin渊→权限→短信）",
                PhoneToolText.smsPermission());
        assertEquals("未知", PhoneToolText.smsUnknownSender());
        assertEquals("没有短信", PhoneToolText.smsEmpty());
        assertEquals("最近短信：\n[]", PhoneToolText.smsList("[]"));
    }

    @Test
    public void contactsAndCalendarCopyIsExact() {
        assertEquals("读取通讯录需要通讯录权限，请先在设置里授予（设置→应用→lin渊→权限→通讯录）",
                PhoneToolText.contactsPermission());
        assertEquals("没有匹配的联系人", PhoneToolText.contactsEmpty());
        assertEquals("通讯录：\n[]", PhoneToolText.contactsList("[]"));
        assertEquals("读取日历需要日历权限，请先在设置里授予（设置→应用→lin渊→权限→日历）",
                PhoneToolText.calendarReadPermission());
        assertEquals("日程", PhoneToolText.eventFallback());
        assertEquals("未来 7 天没有日程", PhoneToolText.calendarEmpty());
        assertEquals("近期日程：\n[]", PhoneToolText.calendarList("[]"));
    }

    @Test
    public void calendarWriteCopyIsExact() {
        assertEquals("写入日历需要日历权限，请先在系统设置里授予本应用的日历权限",
                PhoneToolText.calendarWritePermission());
        assertEquals("缺少必填参数（title/year/month/day/hour/minute）", PhoneToolText.calendarMissingParams());
        assertEquals("这个时间已经过去了（2026-11-20 10:00），请确认日期",
                PhoneToolText.calendarTimePassed("2026-11-20 10:00"));
        assertEquals("写入日历失败（返回空）", PhoneToolText.calendarWriteEmpty());
        assertEquals("已写入日历：评审 · 11月23日 10:00（提前 15 分钟提醒）",
                PhoneToolText.calendarWritten("评审", "11月23日 10:00", 15));
        assertEquals("已写入日历：评审 · 11月23日 10:00",
                PhoneToolText.calendarWritten("评审", "11月23日 10:00", 0));
        assertEquals("写入日历失败：boom", PhoneToolText.calendarWriteFailed("boom"));
    }
}