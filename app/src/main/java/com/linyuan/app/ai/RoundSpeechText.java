package com.linyuan.app.ai;

import com.linyuan.app.core.MarkerStripper;

/**
 * 群聊一轮发言的文本切分：把模型的原始输出拆成「思考」和「发言」。
 *
 * 规则（与线上行为一致，改动前先补测试）：
 * - 先剥掉思考标签与原生工具语法；
 * - 认「思考：」「发言：」两种行内标记，标记可以出现在句号/感叹号/问号/分号之后；
 * - 「思考」段里如果其实是在给结论（【终稿】/选项/回看 #），算发言；
 * - 「思考」段如果前半是计划、后半是小标题开头的成品，从标题处切开，前半进思考、后半进发言；
 * - 没有任何标记时：带工具语法的纯思考进思考，其余进发言。
 */
public final class RoundSpeechText {

    private RoundSpeechText() {
    }

    public static final class Result {
        public String speech = "";
        public String thought = "";
        public boolean privateThinkingOnly;
    }

    public static Result parse(String rawContent) {
        Result out = new Result();
        if (rawContent == null) return out;
        final boolean rawHadToolSyntax = hasNativeToolSyntax(rawContent);

        String content = MarkerStripper.stripNativeToolSyntax(MarkerStripper.stripThinkingTags(rawContent));
        out.privateThinkingOnly = rawHadToolSyntax && looksLikePrivateThinking(rawContent);
        if (content.trim().isEmpty()) return out;

        java.util.List<String> kinds = new java.util.ArrayList<>();
        java.util.List<Integer> starts = new java.util.ArrayList<>();
        java.util.List<Integer> tagAt = new java.util.ArrayList<>();

        java.util.regex.Matcher mTags = java.util.regex.Pattern
                .compile("(?m)(?:^|(?<=[。．.!！?？;；]))[ \t]*(思考|发言)\\s*[:：]")
                .matcher(content);
        while (mTags.find()) {
            kinds.add(mTags.group(1));
            starts.add(mTags.end());
            tagAt.add(mTags.start(1));
        }
        if (kinds.isEmpty()) {
            if (out.privateThinkingOnly) out.thought = content.trim();
            else out.speech = content.trim();
            return out;
        }

        String lead = content.substring(0, tagAt.get(0)).trim();
        if (!lead.isEmpty()) out.thought = lead;
        for (int i = 0; i < kinds.size(); i++) {
            int from = starts.get(i);
            int to = (i + 1 < kinds.size()) ? tagAt.get(i + 1) : content.length();
            String segBody = content.substring(from, Math.max(from, to)).trim();
            if (segBody.isEmpty()) continue;
            boolean isThinkSeg = "思考".equals(kinds.get(i));
            if (isThinkSeg && !looksLikePublicSpeech(segBody)) {
                int cut = deliverableStartIn(segBody);
                if (cut > 0) {
                    String plan = segBody.substring(0, cut).trim();
                    String deliverable = segBody.substring(cut).trim();
                    if (!plan.isEmpty()) {
                        out.thought = out.thought.isEmpty() ? plan : (out.thought + "\n" + plan);
                    }
                    out.speech = out.speech.isEmpty() ? deliverable : (out.speech + "\n" + deliverable);
                } else {
                    out.thought = out.thought.isEmpty() ? segBody : (out.thought + "\n" + segBody);
                }
            } else {
                out.speech = out.speech.isEmpty() ? segBody : (out.speech + "\n" + segBody);
            }
        }
        return out;
    }

    public static boolean hasNativeToolSyntax(String text) {
        if (text == null) return false;
        return text.contains("DSML") || text.contains("<tool_call");
    }

    static boolean looksLikePublicSpeech(String segBody) {
        if (segBody == null || segBody.isEmpty()) return false;
        if (segBody.contains("【终稿") || segBody.contains("【最终确认】")
                || segBody.contains("【讨论可以结束了】")) return true;
        if (segBody.contains("选项：") || segBody.contains("选项(多选)：")
                || segBody.contains("选项（多选）：")) return true;
        return segBody.contains("回看 #");
    }

    static boolean looksLikePrivateThinking(String content) {
        if (content == null) return false;
        String s = content.trim();
        boolean startsWithThinkTag = s.startsWith("思考：") || s.startsWith("思考:");
        if (!startsWithThinkTag) return false;
        if (looksLikePublicSpeech(s)) return false;
        return hasNativeToolSyntax(s);
    }

    static int deliverableStartIn(String segBody) {
        if (segBody == null || segBody.isEmpty()) return -1;
        final int MIN_TAIL = 300;
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(?m)^(?:\\*\\*[^*\\n]{4,}[^*\\n]*\\*\\*|#{1,4}\\s+\\S)")
                .matcher(segBody);
        while (m.find()) {
            if (segBody.length() - m.start() >= MIN_TAIL) return m.start();
        }
        return -1;
    }
}
