package com.linyuan.app.tools;

/** 无障碍工具的用户可见文案：动作回执、失败说明、剪贴板与输入通道提示。 */
public final class AccessibilityToolText {

    private AccessibilityToolText() { }

    public static String serviceOff() {
        return "无障碍服务未开启。请到 系统设置-无障碍-已下载的服务-lin渊无障碍控制 里打开开关，之后我就能操作任意应用。"
                + "你也可以直接说：帮我打开无障碍，由我帮你跳到设置页。";
    }

    public static String unknownAction() {
        return "未知无障碍操作";
    }

    public static String tapDone(float x, float y) {
        return "已点击屏幕 " + Math.round(x) + "%," + Math.round(y) + "% 位置";
    }

    public static String tapFailed() {
        return "点击失败";
    }

    public static String swiped() {
        return "已滑动";
    }

    public static String swipeFailed() {
        return "滑动失败";
    }

    public static String clickNeedsText() {
        return "click_text 需要 text 参数";
    }

    public static String clicked(String text) {
        return "已点击「" + text + "」";
    }

    public static String textNotFound(String text) {
        return "屏幕上没找到「" + text + "」，可以先 read_screen 看当前界面文字再点";
    }

    public static String backDone() {
        return "已按返回";
    }

    public static String backFailed() {
        return "返回失败";
    }

    public static String homeDone() {
        return "已回桌面";
    }

    public static String homeFailed() {
        return "回桌面失败";
    }

    public static String notificationsDone() {
        return "已打开通知栏";
    }

    public static String notificationsFailed() {
        return "打开通知栏失败";
    }

    public static String recentsDone() {
        return "已打开最近任务";
    }

    public static String recentsFailed() {
        return "打开最近任务失败";
    }

    public static String secureLock() {
        return "屏幕现在是安全锁屏（要密码/图案/指纹）。系统不允许应用解锁安全锁屏 —— "
                + "我不会去猜密码（连试会触发系统锁定）。请先手动解锁，或告诉我你想做什么，我等你解锁后再操作。";
    }

    public static String screenLit() {
        return "已点亮屏幕；";
    }

    public static String unlockSlid() {
        return "已划开锁屏；";
    }

    public static String alreadyUnlocked() {
        return "屏幕本来就是亮的、没锁";
    }

    public static String unlockReady(String how) {
        return how + "现在可以操作界面了";
    }

    public static String unlockFailed() {
        return "解锁失败：无障碍服务未生效（划动手势注入不出去）。请检查系统的无障碍里本应用是否开启";
    }

    public static String noScreenText() {
        return "当前屏幕没有可读文字";
    }

    public static String screenContent(String text) {
        return "当前屏幕内容：\n" + text;
    }

    public static String clipboardEmpty() {
        return "剪贴板现在是空的";
    }

    public static String clipboardNoText() {
        return "剪贴板里没有文字";
    }

    public static String clipboardContent(String text) {
        return "剪贴板内容：\n" + text;
    }

    public static String clipboardReadFailed(String message) {
        return "读剪贴板失败：" + message;
    }

    public static String copyNeedsValue() {
        return "copy_clipboard 需要 value 参数";
    }

    public static String copied(String value) {
        return "已把「" + value + "」放进剪贴板";
    }

    public static String pasteDone() {
        return "已长按输入框，请在弹出的菜单里点「粘贴」（或输入框已粘贴）";
    }

    public static String pasteFailed() {
        return "粘贴失败：找不到可输入的区域";
    }

    public static String typeNeedsInput() {
        return "type 需要 input 参数";
    }

    public static String typed(String input) {
        return "已逐字打进去：" + input;
    }

    public static String typedNotSent(String input) {
        return "已逐字打进去：" + input
                + "。注意：发送需要走打字通道或点击发送按钮，本次未发送。"
                + "如果这是搜索框/聊天框，可以改用「先点发送按钮」或让我重试带 send。";
    }

    public static String typedPartial(int done, String head) {
        return "只打进去前 " + done + " 个字就停了（「" + head
                + "」）。输入法通道也不可用。可改用 set_text 一次性填入";
    }

    public static String imeDisabled() {
        return "打不进去，且「输入法打字通道」已在设置里关闭。可改用 set_text / paste";
    }

    public static String imeMissing() {
        return "这个输入框读不到（微信等应用会屏蔽无障碍读取），需要开启打字通道："
                + "到 系统设置→系统与更新→输入法 里勾选「lin渊打字通道」再试。";
    }

    public static String typeNeedTap() {
        return "打不进去：请先用 tap/click_text 点一下输入框让光标出现，再试一次";
    }

    public static String setNeedsValue() {
        return "set_text 需要 value 参数";
    }

    public static String setReplaced(String value) {
        return "已把输入框内容整体替换为「" + value + "」";
    }

    public static String setViaIme(String value) {
        return "已填入「" + value + "」（该输入框读不到，改走打字通道）";
    }

    public static String setFailed() {
        return "设置失败：找不到可输入的输入框，可改用 paste 粘贴";
    }

    public static String screenshotSaveFailed(Throwable error) {
        return "保存截图失败: " + error;
    }

    public static String screenshotDenied(int errorCode) {
        return "系统拒绝截图，错误码 " + errorCode;
    }

    public static String screenshotError(Throwable error) {
        return "截图异常: " + error;
    }
}