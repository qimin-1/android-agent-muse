package com.linyuan.app.tools;

/**
 * 手机系统工具（相册/音量/亮度/勿扰/闹钟/应用/短信/通讯录/日历）的固定回执与权限提示（r521 收口）。
 *
 * <p>权限提示统一指到「设置→应用→lin渊→权限→…」；勿扰与写日历是系统页授权，路径写法不同，别抄错。
 * 音量六个动作与勿扰开关都是成对文案；日历回执把「提前 N 分钟提醒」作为可选尾巴。
 */
public final class PhoneToolText {

    private PhoneToolText() {
    }

    // ==== 通用 ====

    public static String unknownTool() {
        return "未知手机工具";
    }

    public static String toolFailed() {
        return "手机工具失败";
    }

    public static String dateShort() {
        return "M月d日 HH:mm";
    }

    public static String ellipsis() {
        return "…";
    }

    // ==== 相册 ====

    public static String photosPermission() {
        return "读取相册需要照片权限，请先在设置里授予（设置→应用→lin渊→权限→照片）";
    }

    public static String unnamed() {
        return "未命名";
    }

    public static String photosEmpty() {
        return "相册里没有照片";
    }

    public static String photosList(String json) {
        return "最近照片：\n" + json;
    }

    // ==== 音量 / 亮度 / 勿扰 ====

    public static String volumeUnavailable() {
        return "无法访问音量";
    }

    public static String volumeUp() {
        return "音量已调大";
    }

    public static String volumeDown() {
        return "音量已调小";
    }

    public static String volumeMax() {
        return "音量已调到最大";
    }

    public static String muted() {
        return "已静音";
    }

    public static String unmuted() {
        return "已取消静音";
    }

    public static String volumeSet(int percent) {
        return "音量已调到 " + percent + "%";
    }

    public static String volumeUnknown() {
        return "未知音量操作";
    }

    public static String brightnessSet(int percent) {
        return "屏幕亮度已调到 " + percent + "%（仅本应用界面，系统亮度需手动设置）";
    }

    public static String notificationUnavailable() {
        return "无法访问通知";
    }

    public static String dndPermission() {
        return "开启勿扰需要「勿扰模式」访问权限，请在 设置→通知→勿扰模式 里授权";
    }

    public static String dnd(boolean on) {
        return on ? "已开启勿扰模式" : "已关闭勿扰模式";
    }

    // ==== 闹钟 ====

    public static String alarmLabel() {
        return "lin渊闹钟";
    }

    public static String alarmUnavailable() {
        return "无法打开系统闹钟应用";
    }

    public static String alarmOpened(int hour, String minute) {
        return "已打开系统闹钟，设置为 " + hour + ":" + minute + "（请在闹钟界面点保存）";
    }

    // ==== 应用 / 短信 / 通讯录 ====

    public static String appsHeader(int total, String json) {
        return "已安装应用（共 " + total + " 个，name=显示名 / package=包名，"
                + "system=true 是系统应用）。要打开哪个就直接用 open_app 传它完整的 name 或 package：\n"
                + json;
    }

    public static String smsPermission() {
        return "读取短信需要短信权限，请先在设置里授予（设置→应用→lin渊→权限→短信）";
    }

    public static String smsUnknownSender() {
        return "未知";
    }

    public static String smsEmpty() {
        return "没有短信";
    }

    public static String smsList(String json) {
        return "最近短信：\n" + json;
    }

    public static String contactsPermission() {
        return "读取通讯录需要通讯录权限，请先在设置里授予（设置→应用→lin渊→权限→通讯录）";
    }

    public static String contactsEmpty() {
        return "没有匹配的联系人";
    }

    public static String contactsList(String json) {
        return "通讯录：\n" + json;
    }

    // ==== 日历 ====

    public static String calendarReadPermission() {
        return "读取日历需要日历权限，请先在设置里授予（设置→应用→lin渊→权限→日历）";
    }

    public static String eventFallback() {
        return "日程";
    }

    public static String calendarEmpty() {
        return "未来 7 天没有日程";
    }

    public static String calendarList(String json) {
        return "近期日程：\n" + json;
    }

    public static String calendarWritePermission() {
        return "写入日历需要日历权限，请先在系统设置里授予本应用的日历权限";
    }

    public static String calendarMissingParams() {
        return "缺少必填参数（title/year/month/day/hour/minute）";
    }

    public static String calendarTimePassed(String time) {
        return "这个时间已经过去了（" + time + "），请确认日期";
    }

    public static String calendarWriteEmpty() {
        return "写入日历失败（返回空）";
    }

    public static String calendarWritten(String title, String when, int remindMinutes) {
        return "已写入日历：" + title + " · " + when
                + (remindMinutes > 0 ? "（提前 " + remindMinutes + " 分钟提醒）" : "");
    }

    public static String calendarWriteFailed(String message) {
        return "写入日历失败：" + message;
    }
}