package com.linyuan.app.core;

/**
 * 用户打断朗读后，下一条请求要带上「上一条说到哪了」的上下文。
 *
 * 比例分档很关键：听完了就别重复；只听了一点就别假装"接着"；听了一半要告诉模型从哪断的。
 * 以前这段判断内联在主对话里，改口径容易漏掉某一档。
 */
public final class InterruptedReplyContext {

    /** 低于这个比例视为"刚开始就打断"，不报已听字数。 */
    public static final float HEARD_MIN = 0.02f;
    /** 高于这个比例视为"几乎听完"。 */
    public static final float HEARD_MAX = 0.98f;

    private InterruptedReplyContext() {
    }

    /**
     * 拼出追加给模型的说明；返回 null 表示没有需要接续的内容。
     *
     * @param replyText 被打断的那条回复全文
     * @param ratio     实际朗读到的比例（0~1）
     */
    public static String build(String replyText, float ratio) {
        if (replyText == null || replyText.trim().isEmpty()) return null;
        String body = replyText.trim();
        float r = Math.min(1f, Math.max(0f, ratio));

        String heardNote = "";
        if (r > HEARD_MIN && r < HEARD_MAX) {
            int heardChars = Math.round(body.length() * r);
            heardNote = "【上一条回复朗读到第 " + heardChars + " 个字（约 "
                    + Math.round(r * 100) + "%）就被打断了，用户没有听到后面的内容】";
        } else if (r >= HEARD_MAX) {
            heardNote = "【上一条回复几乎朗读完了才被打断，不用重复】";
        }
        return body + "\n" + heardNote + "（以上是你说到一半被用户打断的内容，请接着这个思路继续回答）";
    }
}
