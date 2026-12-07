package com.linyuan.app.ai;

import java.util.List;

/** 群聊发言结果的字段装配：用量/提问/反馈/拉回专家（V3-020 从 GmSpeakSupport 外提）。 */
final class GmSpeakAssembly {

    private GmSpeakAssembly() { }

    /** token 用量、退化与工具失败计数的统一落点（正常收尾与轮次用尽共用）。 */
    static void fillSpeakMeta(AiClient.GmSpeakResult r, int prompt, int completion, int total,
            int context, long genMs, boolean repeatTripped, RepeatGuard repeatGuard,
            int toolFailCount) {
        r.promptTokens = prompt;
        r.completionTokens = completion;
        r.tokens = total;
        r.contextTokens = context;
        r.genMs = genMs;
        r.repeatAborted = repeatTripped;
        r.toolFailCount = toolFailCount;
        if (repeatTripped) {
            r.repeatSample = repeatGuard.hitSample();
            r.repeatCount = repeatGuard.hitCount();
        }
    }

    /** 提问列表 → 结果字段。{@code numbered} 只在正常收尾时为 true（多条时加序号）。 */
    static void fillQuestions(AiClient.GmSpeakResult r, List<AiClient.GmQuestion> questions,
                              boolean numbered) {
        if (questions == null || questions.isEmpty()) {
            return;
        }
        r.questions.clear();
        r.questions.addAll(questions);
        StringBuilder qb = new StringBuilder();
        for (int qi = 0; qi < questions.size(); qi++) {
            if (qi > 0) {
                qb.append("\n");
            }
            if (numbered && questions.size() > 1) {
                qb.append(qi + 1).append(". ");
            }
            qb.append(questions.get(qi).text);
        }
        r.question = qb.toString().trim();
        AiClient.GmQuestion headQ = r.questions.get(0);
        r.questionOptions = new java.util.ArrayList<>(headQ.options);
        r.questionMulti = headQ.multi;
    }

    static void fillFeedback(AiClient.GmSpeakResult r, List<AiClient.GmFeedbackItem> feedback) {
        if (feedback == null || feedback.isEmpty()) {
            return;
        }
        r.feedback.clear();
        r.feedback.addAll(feedback);
    }

    static void fillPulled(AiClient.GmSpeakResult r, java.util.List<String> pulled,
            java.util.Map<String, String> reasons) {
        r.pulledExperts.clear();
        r.pulledExperts.addAll(pulled);
        r.pulledReasons.clear();
        r.pulledReasons.putAll(reasons);
    }
}