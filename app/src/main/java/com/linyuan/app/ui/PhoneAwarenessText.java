package com.linyuan.app.ui;

/**
 * 「📱 手机感知」设置段的固定文案：标题、开关、权限入口、清空确认与状态行；
 * 另含采集层的应用兜底名、电量状态、通话导入与步数日志（r593 收口）。
 */
public final class PhoneAwarenessText {

    private PhoneAwarenessText() { }

    public static String sectionTitle() {
        return "\ud83d\udcf1 手机感知";
    }

    public static String expandGlyph() {
        return "▸";
    }

    public static String collapseGlyph() {
        return "▾";
    }

    public static String description() {
        return "让主对话的 AI 每一轮都知道手机在发生什么：电量、今天各 App 用了多久、最近 1 小时/"
                + "今天/最近 7 天的分层统计、刚点了什么、本应用内走到了哪一页，另有位置、通话记录、"
                + "其它 App 的通知、今日日程（各自可单独关）。\n"
                + "保存：5 分钟粒度留 7 天，7 天以前自动滚成「每天每 App 一行」归档保留 1 年 ——"
                + "归档只占手机空间，不进每一轮的上下文；要看更早的由 AI 自己调 read_phone_history 查。\n"
                + "隐私：全部只存在本机数据库里（位置/通话/通知正文/操作明细用系统密钥加密存储），"
                + "只随提示词发给你自己配置的模型；只记应用名、动作和控件文字，密码框一律不记，"
                + "你输入的内容永远不记。";
    }

    public static String masterLabel() {
        return "开启手机感知";
    }

    public static String idleLabel() {
        return "后台静默记录";
    }

    public static String locationLabel() {
        return "位置感知";
    }

    public static String callLabel() {
        return "通话记录";
    }

    public static String notificationLabel() {
        return "通知读取";
    }

    public static String[] permissionButtons() {
        return new String[]{
                "使用情况访问", "无障碍设置", "位置权限",
                "通话权限", "通知使用权", "日历权限",
                "联系人权限", "短信权限", "运动权限",
                "应用权限总览", "清空全部记录"
        };
    }

    public static String clearConfirmTitle() {
        return "清空全部记录？";
    }

    public static String clearConfirmMessage(int rows) {
        return "将删除手机感知库里的**全部**记录：\n"
                + "· 操作流水（点按/滑动/切换应用）\n"
                + "· 位置、通话记录、其它 App 的通知\n"
                + "· 按天归档的统计（保留 1 年的那份也会删）\n\n"
                + "共 " + rows + " 行。"
                + "删除后无法恢复（设置开关与权限不受影响）。";
    }

    public static String clearPositive() {
        return "全部清空";
    }

    public static String clearedToast() {
        return "已清空手机感知的全部记录";
    }

    public static String statusHead(boolean on) {
        return "状态：" + (on ? "已开启" : "已关闭");
    }

    public static String batterySegment(String battery) {
        return " · 电量 " + (battery == null ? "读不到" : battery);
    }

    public static String permissionHead(boolean usage) {
        return "\n权限：使用情况访问 " + (usage ? "已授权" : "未授权");
    }

    public static String accessibilitySegment(boolean on) {
        return " · 无障碍服务 " + (on ? "已开启" : "未开启");
    }

    public static String locationSegment(boolean on, boolean granted) {
        return " · 位置 " + (on ? (granted ? "已授权" : "缺权限") : "已关闭");
    }

    public static String callsSegment(boolean on, boolean granted) {
        return " · 通话 " + (on ? (granted ? "已授权" : "缺权限") : "已关闭");
    }

    public static String notificationSegment(boolean active, boolean on) {
        return " · 通知 " + (active ? "已授权" : (on ? "缺授权" : "已关闭"));
    }

    public static String calendarSegment(boolean granted) {
        return " · 日历 " + (granted ? "已授权" : "未授权");
    }

    public static String contactsSegment(boolean granted) {
        return " · 联系人 " + (granted ? "已授权" : "未授权");
    }

    public static String smsSegment(boolean granted) {
        return " · 短信 " + (granted ? "已授权" : "未授权");
    }

    public static String occupancyLine(int rows, int tokens, int cap, boolean encrypted) {
        return "\n占用：库里 " + rows + " 行（5 分钟粒度 7 天 + 每天合计归档 1 年）；"
                + "每轮随提示词注入约 " + tokens + " token（上限 " + cap + "）"
                + " · 加密 " + (encrypted ? "已开启（系统密钥）" : "不可用，明文存储");
    }

    public static String unknownApp() {
        return "未知应用";
    }

    public static String selfApp() {
        return "本应用";
    }

    public static String charging() {
        return "正在充电";
    }

    public static String chargingSuffix() {
        return "（正在充电）";
    }

    public static String callImport(int count, long since) {
        return "通话导入：" + count + " 条（自 " + since + "）";
    }

    public static String callImportFailed() {
        return "通话导入失败: ";
    }

    public static String stepsTotal(float total) {
        return "读到步数总数 = " + total;
    }

    public static String stepsReadFailed() {
        return "读步数失败: ";
    }

    public static String stepPermissionMissing() {
        return "missing the activity permission (运动权限) - this device's step sensor requires it (设置 → 手机感知 → 运动权限)";
    }
}