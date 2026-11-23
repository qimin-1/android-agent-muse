package com.linyuan.app.tools;

/**
 * 系统工具（设备状态/手电筒/打开应用/拨号）的提示文案（r544 收口）。
 *
 * <p>这些句子会直接回给模型再转述给用户：权限怎么授、号码对不对、网络是否已校验，
 * 都得说清楚；网络标签同时参与判定，改字必须与判定同步。
 */
public final class SystemToolText {

    private SystemToolText() {
    }

    public static String unknownTool() {
        return "未知系统工具";
    }

    public static String toolFailed(String message) {
        return message == null ? "系统工具失败" : message;
    }

    public static String clockPattern() {
        return "yyyy年M月d日 HH:mm:ss EEEE";
    }

    public static String batteryUnknown() {
        return "未知";
    }

    // ==== 手电筒 ====

    public static String torchPermission() {
        return "手电筒需要相机权限，请先在设置里授予（设置→应用→lin渊→权限→相机）";
    }

    public static String torchUnsupported() {
        return "设备不支持手电筒";
    }

    public static String torchOn() {
        return "手电筒已打开";
    }

    public static String torchOff() {
        return "手电筒已关闭";
    }

    public static String torchFailed(String message) {
        return "手电筒操作失败：" + message;
    }

    // ==== 打开应用 / 拨号 ====

    public static String appEmpty() {
        return "app 不能为空";
    }

    public static String contactsPermission() {
        return "查通讯录需要通讯录权限，请先在设置里授予";
    }

    public static String contactNotFound(String contact) {
        return "通讯录里没找到「" + contact + "」，可以直接给号码再试";
    }

    public static String callTargetRequired() {
        return "需要 phone（号码）或 name（通讯录联系人）";
    }

    public static String badNumber() {
        return "号码格式不对";
    }

    public static String dialing(String number) {
        return "已打开拨号，正在呼叫 " + number;
    }

    // ==== 网络标签 ====

    public static String networkNone() {
        return "无网络";
    }

    public static String networkWifi() {
        return "WiFi";
    }

    public static String networkCellular() {
        return "移动数据";
    }

    public static String networkOther() {
        return "其他网络";
    }

    public static String networkUnvalidatedSuffix() {
        return "（已连接，系统尚未完成连通性校验；可正常发起请求）";
    }
}