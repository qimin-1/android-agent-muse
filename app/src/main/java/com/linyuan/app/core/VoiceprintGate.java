package com.linyuan.app.core;

/** 通话转写前的声纹闸门：相似度低于阈值才拦。 */
public final class VoiceprintGate {

    private VoiceprintGate() { }

    /** 与原判定 sim &lt; threshold 一致（阈值是 double，比较时自动提升）；NaN 视为不拦。 */
    public static boolean rejects(float similarity, double threshold) {
        return similarity < threshold;
    }

    /** 被拦下时给用户看的提示。 */
    public static String rejectMessage(float similarity) {
        return VoiceprintText.rejected(Math.round(similarity * 100));
    }
}
