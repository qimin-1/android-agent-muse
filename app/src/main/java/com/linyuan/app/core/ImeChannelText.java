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
}