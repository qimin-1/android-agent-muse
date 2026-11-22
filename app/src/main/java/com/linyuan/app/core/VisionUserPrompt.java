package com.linyuan.app.core;

/** 带图片的用户消息：把视觉模型识别结果拼进发给模型的正文。 */
public final class VisionUserPrompt {

    private static final String VISION_HEADER = "\n\n[用户上传了这张图片，图片识别模型识别出的内容：]\n";

    /** 用户只发图片没打字时的缺省提问。 */
    public static final String DEFAULT_QUESTION = "请看这张图片并回答";

    /** 让辅助视觉模型描述图片的请求（主对话兜底与群聊共用）。 */
    public static final String DESCRIBE_PROMPT = "请详细描述这张图片的内容，用中文回答。";

    private static final String MEMORY_PREFIX = "[图片识别模型描述] ";

    private VisionUserPrompt() {
    }

    /** 图片消息的提问：空串用缺省提问，否则只去首尾空白。 */
    public static String questionOr(String text) {
        return text == null || text.trim().isEmpty() ? DEFAULT_QUESTION : text.trim();
    }

    /** 落库的用户消息正文：有本地图片路径就带 @@IMG 标记，没有就注明「附图片」。 */
    public static String storedContent(String userContent, String imgPath) {
        return userContent + (imgPath != null ? "\n@@IMG:" + imgPath : "（附图片）");
    }

    /** 写进记忆上下文的视觉描述条目。 */
    public static String memoryEntry(String visionText) {
        return MEMORY_PREFIX + visionText;
    }

    /**
     * @param modeHint    输入模式提示（可能为空串）
     * @param userContent 用户原始文字
     * @param visionText  视觉模型描述；null 或空白表示没有识别结果，只发原文
     */
    public static String build(String modeHint, String userContent, String visionText) {
        String head = modeHint == null ? "" : modeHint;
        String body = userContent == null ? "" : userContent;
        if (visionText == null || visionText.trim().isEmpty()) return head + body;
        return head + body + VISION_HEADER + visionText;
    }
}
