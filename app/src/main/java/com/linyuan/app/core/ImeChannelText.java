package com.linyuan.app.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Text for the keyboard-channel status dialog.
 *
 * <p>Kept out of MainActivity so the four status lines and the readiness
 * summary can be asserted on the JVM, and so a wording change is a one-file
 * diff instead of an Activity edit.
 */
public final class ImeChannelText {

    private ImeChannelText() { }

    /** 动作按钮文案；顺序与 MainActivity 侧的 runnables 一一对应。 */
    public static List<String> actions(boolean enabled, boolean canSilent, boolean restoreAfterTyping) {
        List<String> out = new ArrayList<>();
        if (!enabled) {
            out.add("去开启打字通道");
        }
        if (!canSilent) {
            out.add("重新尝试自动切换授权");
        }
        out.add(restoreAfterTyping ? "改成：打完不切回" : "改成：打完自动切回");
        out.add("立即切回我的输入法");
        out.add("测试一下能不能打进去");
        return out;
    }

    /** Builds the four status lines plus the "all ready" footer when applicable. */
    public static String summary(boolean enabled, boolean canSilent,
                                 boolean isCurrent, boolean restoreAfterTyping) {
        StringBuilder sb = new StringBuilder();
        sb.append("系统里已启用：").append(enabled ? "✅" : "❌");
        sb.append("\n能全自动切换输入法：").append(canSilent ? "✅" : "❌");
        sb.append("\n现在是当前输入法：").append(isCurrent ? "是" : "否");
        sb.append("\n打完自动切回：").append(restoreAfterTyping ? "是" : "否");
        if (enabled && canSilent) {
            sb.append("\n\n一切就绪 ✅");
        }
        return sb.toString();
    }

    public static String grantedRetry() {
        return "✅ 已拿到权限，现在可以全自动切换输入法了";
    }

    public static String grantDialogTitle() {
        return "还缺一个系统级权限";
    }

    /** 授权弹窗正文；命令由调用方拼好（内容随包名变化）。 */
    public static String grantDialogBody(String command) {
        return "自动切换输入法需要下面这条命令，用电脑执行一次：\n\n" + command
                + "\n\n执行完点「重新尝试自动切换授权」。\n\n"
                + "如果提示 SecurityException，先在 开发者选项 打开「USB 调试（安全设置）」，再执行一次。";
    }

    public static String copyButton() {
        return "复制命令";
    }

    public static String copiedCommand() {
        return "已复制，粘到电脑终端执行";
    }

    public static String restoreOn() {
        return "已设为：打完自动切回你的输入法";
    }

    public static String restoreOff() {
        return "已设为：打完保留打字通道（你自己打字时需手动切回，面板里有「立即切回」）";
    }

    /** 切回原输入法成功；记住的名字为空时不带括号。 */
    public static String switchedBack(String savedIme) {
        return "已切回你的输入法"
                + (savedIme == null || savedIme.isEmpty() ? "" : "（" + savedIme + "）");
    }

    public static String noSavedIme() {
        return "没记录过你原来的输入法，请到系统设置里手动切换";
    }

    public static String switchBackFailed() {
        return "自动切回没成功（打字通道服务没在运行），请到系统设置里手动切换";
    }

    public static String notEnabled() {
        return "打字通道还没启用，请先点「去开启」在系统里勾选它";
    }

    public static String testHint() {
        return "3 秒内请点到任意输入框（微信/备忘录都行），让光标出现…";
    }

    /** 测试打字通道的返回结果；只有 success:true 算成功。 */
    public static String testResult(String rawResult) {
        if (rawResult != null && rawResult.contains("\"success\":true")) {
            return "测试成功：字已经打进那个输入框了 ✅";
        }
        return "没打进去：" + (rawResult == null ? "通道不可用" : rawResult);
    }

    public static String panelTitle() {
        return "⌨️ 打字通道";
    }

    public static String closeButton() {
        return CommonLabels.close();
    }

    public static String selfTestText() {
        return "lin渊打字通道测试";
    }
}
