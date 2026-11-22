package com.linyuan.app.core;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 人格档案区的状态文案：未蒸馏提示，或条数 + 时间 + 预览。 */
public final class PersonaStatusText {

    public static final int PREVIEW_CHARS = 200;

    private static final String EMPTY =
            "尚未蒸馏。点「立即蒸馏」，模型会分析你的所有对话（单聊 + 群聊），"
                    + "提炼出你的思维方式（表达习惯 / 心智模型 / 决策规则 / 价值观）。";

    private PersonaStatusText() { }

    public static String build(String profile, int distilledCount, long lastDistillAt) {
        if (profile == null || profile.trim().isEmpty()) {
            return EMPTY;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("已蒸馏 ").append(distilledCount).append(" 条对话");
        if (lastDistillAt > 0) {
            sb.append("（")
                    .append(new SimpleDateFormat("M月d日 HH:mm", Locale.CHINA)
                            .format(new Date(lastDistillAt)))
                    .append("）");
        }
        int preview = Math.min(PREVIEW_CHARS, profile.length());
        sb.append("\n\n档案预览：\n").append(profile, 0, preview);
        if (profile.length() > preview) {
            sb.append("…");
        }
        return sb.toString();
    }
}