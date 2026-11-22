package com.linyuan.app.core;

import java.util.List;

/** 助手回复落库前的标记拼装（@@ERR / @@MEMUSE / @@THINKING / @@TOOLS / @@IMG / @@IMGMODEL）。 */
public final class AssistantReplyStored {

    /** 空回复时的兜底文案。 */
    public static String emptyReplyFallback(boolean hasToolLog) {
        if (hasToolLog) {
            return "（已完成操作，但没有生成文字说明。可展开「工具调用」查看具体做了什么。）";
        }
        return "（这次没有拿到回复内容，请再说一次或检查模型设置。）";
    }

    public static final class Parts {
        /** 回复正文（已兜底、未加标记）。 */
        public String text;
        /** 被注入记忆的 id，逗号分隔；没有则为空串。 */
        public String memoryIdList = "";
        /** 注入了多少条记忆。 */
        public int memoryCount = 0;
    }

    /**
     * 把回复正文和各段附加信息拼成最终落库内容。
     *
     * @param reply          回复正文（非空）
     * @param failure        失败原因，可空
     * @param memoryIds      被注入的记忆 id，可空
     * @param reasoning      思考过程，可空
     * @param thinkingOn     设置里是否开启思考
     * @param toolLog        工具调用日志，可空
     * @param generatedImages 生成的图片路径，可空
     * @param imageModel     生成图片所用模型，可空
     */
    public static String build(String reply, String failure, List<Long> memoryIds,
                               String reasoning, boolean thinkingOn, String toolLog,
                               List<String> generatedImages, String imageModel) {
        StringBuilder stored = new StringBuilder(reply == null ? "" : reply);

        if (failure != null && !failure.trim().isEmpty()) {
            stored.append("\n@@ERR:").append(failure.replace("\n", " "));
        }

        if (memoryIds != null && !memoryIds.isEmpty()) {
            StringBuilder idsb = new StringBuilder();
            for (Long mid : memoryIds) {
                if (idsb.length() > 0) idsb.append(",");
                idsb.append(mid);
            }
            stored.append("\n@@MEMUSE:").append(memoryIds.size()).append("\n").append(idsb);
        }

        if (reasoning != null && !reasoning.isEmpty() && thinkingOn) {
            stored.append("\n@@THINKING:").append(reasoning);
        }

        if (toolLog != null && !toolLog.trim().isEmpty()) {
            stored.append("\n@@TOOLS:").append(toolLog);
        }

        if (generatedImages != null && !generatedImages.isEmpty()) {
            for (String p : generatedImages) stored.append("\n@@IMG:").append(p);
            if (imageModel != null && !imageModel.isEmpty()) {
                stored.append("\n@@IMGMODEL:").append(imageModel);
            }
        }
        return stored.toString();
    }
}
