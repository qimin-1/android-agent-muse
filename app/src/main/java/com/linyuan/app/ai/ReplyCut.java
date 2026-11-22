package com.linyuan.app.ai;

/** 流式一轮结束后「要不要接着写」的判定：上游收尾声明不可信，内容像没写完就续写。 */
public final class ReplyCut {

    private ReplyCut() {
    }

    /**
     * @param content          本轮拼出来的正文
     * @param completeConfirmed 上一段续写已确认写完整（模型回了「已写完」标记）
     * @param stopped          用户点了停止
     * @param finishReason     上游给的 finish_reason（"length" 表示被 max_tokens 截断）
     * @param sawDone          是否收到 [DONE]
     * @param sawFinish        是否收到 finish_reason
     */
    public static boolean roundCut(String content, boolean completeConfirmed, boolean stopped,
                                   String finishReason, boolean sawDone, boolean sawFinish) {
        if (content == null || content.isEmpty()) return false;
        if (completeConfirmed || stopped) return false;

        boolean explicitCut = "length".equals(finishReason);
        boolean silentCut = !sawDone && !sawFinish;
        boolean finished = ReplyGuard.looksFinished(content);
        return explicitCut || (silentCut && !finished) || !finished;
    }
}
