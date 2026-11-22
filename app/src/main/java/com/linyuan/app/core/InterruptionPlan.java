package com.linyuan.app.core;

/**
 * 通话中被打断时的续读计划：已经读到哪、剩下的从哪开始。
 *
 * <p>原实现写在 VAD 的 onSpeechStart 里，混着播放器取时长/取进度；
 * 这里只算「比例 + 剩余文本」，播放器状态由调用方读好后传进来。
 */
public final class InterruptionPlan {

    /** 被打断时正在朗读的原文；null 表示当时没有正文。 */
    public final String text;
    /** 原文是否为 null（为 null 时不覆盖已有的 pendingResumeText）。 */
    public final boolean hasText;
    /** 已播放比例，0~1；拿不到时长时为 0。 */
    public final float playedRatio;
    /** 按已播比例切出来的剩余文本；空白时为 null。 */
    public final String rest;

    private InterruptionPlan(String text, boolean hasText, float playedRatio, String rest) {
        this.text = text;
        this.hasText = hasText;
        this.playedRatio = playedRatio;
        this.rest = rest;
    }

    public static InterruptionPlan of(String text, int durationMs, int positionMs) {
        float ratio = durationMs > 0
                ? Math.min(1f, Math.max(0f, (float) positionMs / durationMs))
                : 0f;
        if (text == null) return new InterruptionPlan(null, false, ratio, null);
        int ratioChars = (int) (text.length() * ratio);
        String rest = text.substring(Math.min(ratioChars, text.length())).trim();
        return new InterruptionPlan(text, true, ratio, rest.isEmpty() ? null : rest);
    }
}
