package com.linyuan.app.core;

/**
 * Text for the keyboard-channel status dialog.
 *
 * <p>Kept out of MainActivity so the four status lines and the readiness
 * summary can be asserted on the JVM, and so a wording change is a one-file
 * diff instead of an Activity edit.
 */
public final class ImeChannelText {

    private ImeChannelText() { }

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
}