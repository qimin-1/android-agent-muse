package com.linyuan.app.core;

/**
 * Log lines for the typing-channel input method service.
 *
 * <p>Same rationale as {@link ImeServiceText}: the diagnostics carry the useful
 * state (hold reason, readback verdict, residue counts) and are easier to keep
 * accurate when the wording lives next to its unit test.
 */
public final class ImeServiceLog {

    private ImeServiceLog() { }

    public static String holdState(boolean held) {
        return "保持状态: " + (held ? "✅ 用户手动持有（打完不切回）" : "AI 临时使用（打完切回）");
    }

    public static String aiSwitch() {
        return "AI 主动切换（10 秒内不视为用户持有）";
    }

    public static String rememberedIme(String imeId) {
        return "已记住用户输入法: " + imeId;
    }

    public static String ready() {
        return "lin渊输入法已就绪（无界面打字通道）";
    }

    public static String sendNoConnection() {
        return "发送失败：没有输入连接（输入框已失焦？）";
    }

    public static String sendAttempt(String actionName) {
        return "尝试触发发送动作: " + actionName;
    }

    public static String performThrew(Throwable t) {
        return "performEditorAction 抛异常: " + t;
    }

    public static String keyEventFailed(Throwable t) {
        return "sendKeyEvent 失败: " + t;
    }

    public static String actedDispatched(boolean acted) {
        return "动作已投递=" + acted + "，接下来核实是否真的发出去了";
    }

    public static String readback(int length, boolean ok, String justTyped) {
        return "读回能力检测：读到 " + length + " 字 → readback=" + ok
                + (justTyped == null ? "" : " 期望包含「" + justTyped + "」");
    }

    public static String unreadable() {
        return "核实：这个输入框读不回内容，无法判断是否已发出";
    }

    public static String verifyResult(boolean sent) {
        return "核实发送结果: " + (sent ? "已发出" : "没发出去（文字还在输入框里）");
    }

    public static String connectionGone() {
        return "核实：输入连接已消失 → 判定为已发出";
    }

    public static String residue(int total, int before, int after, boolean stillThere) {
        return "核实：输入框残留 " + total + " 字（前 " + before
                + " / 后 " + after + "）→ " + (stillThere ? "没发出去" : "已发出");
    }

    public static String verifyFailed(Throwable t) {
        return "核实发送结果失败: " + t;
    }

    public static String typingResult(int done, int total, String reason, boolean wantSend) {
        return "打字结果: done=" + done + "/" + total + " reason=" + reason
                + " 需要发送=" + wantSend;
    }

    public static String userHoldsNoSwitch() {
        return "用户手动持有输入法 → 打完不切回（要切回请对我说「切回我的输入法」）";
    }

    public static String keepBecauseSetting() {
        return "设置要求保留打字通道输入法，不切回";
    }

    public static String autoSwitchBackFailed() {
        return "未能自动切回（未记录用户输入法）";
    }

    public static String switchedBack(String imeId) {
        return "已切回用户输入法: " + imeId;
    }

    public static String switchBackFailed(Throwable t) {
        return "切回输入法失败: " + t;
    }

    public static String listImeFailed(String reason) {
        return "列出已启用输入法失败: " + reason;
    }

    public static String switchNotEnabled() {
        return "本输入法尚未在系统里启用，无法切换";
    }

    public static String switchedToOurs(boolean ok) {
        return "静默切换到 lin渊输入法: " + ok;
    }

    public static String switchToOursFailed() {
        return "静默切换失败: ";
    }

    public static String restoredToUser(String imeId, boolean ok) {
        return "已切回用户输入法 " + imeId + ": " + ok;
    }

    public static String restoreFailed() {
        return "切回失败: ";
    }

    public static String pickerFailed() {
        return "弹输入法选择器失败: ";
    }

    public static String settingsOpenFailed() {
        return "打开输入法设置失败: ";
    }
}