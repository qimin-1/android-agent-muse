package com.linyuan.app.groupchat;

/**
 * 群聊消息卡片的固定文案（r518 收口）。
 *
 * <p>五块：消息头与三段正文（思考/工具/回复 + 注入的基础信息）、页脚标签（联网/降级/未发言/模型）、
 * 工具折叠卡的标题分段、待回复「问答」卡、图片识别失败卡、请求失败卡。
 *
 * <p>工具标题是拼出来的：先「🔧 工具调用」，再按需追加「🔍 搜索 N 次」「📄 抓取 N 次」「（f/t 条降级）」，
 * 顺序固定；失败原因清洗同时认全角冒号与半角冒号两种前缀。
 */
public final class GmMessageText {

    private GmMessageText() {
    }

    // ==== 消息头与正文 ====

    public static String speakerName(String avatar, String speaker) {
        return (avatar == null ? "\ud83e\udd16" : avatar) + " " + (speaker == null ? "成员" : speaker);
    }

    public static String thoughtTag() {
        return "  \ud83d\udcad 思考";
    }

    public static String thoughtSection() {
        return "\ud83d\udcad 思考过程";
    }

    public static String replySection() {
        return "\ud83d\udcac 回复";
    }

    public static String replyEmpty() {
        return "（本轮没有发言）";
    }

    public static String injectedTitle(int count) {
        return "\ud83d\udccc 基础信息（" + count + " 条）";
    }

    public static String injectedNote() {
        return "\n（这些是本群管理员从「基础信息」库里挑出来注入的，"
                + "已作为系统公告常驻在每位专家的上下文里，他们不会再为这些提问。）";
    }

    // ==== 页脚 ====

    public static String unknownModel() {
        return "未知模型";
    }

    public static String webTag() {
        return "\ud83c\udf10 联网查证";
    }

    public static String toolTag() {
        return "\ud83d\udd27 调用工具";
    }

    public static String silentTag() {
        return "（未发言）";
    }

    // ==== 工具折叠卡 ====

    public static String toolTitleBase() {
        return "\ud83d\udd27 工具调用";
    }

    public static String searchPart(int count) {
        return " · \ud83d\udd0d 搜索 " + count + " 次";
    }

    public static String fetchPart(int count) {
        return " · \ud83d\udcc4 抓取 " + count + " 次";
    }

    public static String fallbackPart(int fallback, int total) {
        return "（" + fallback + "/" + total + " 条降级）";
    }

    public static String fallbackPrefix() {
        return "⚠ 降级 · ";
    }

    // ==== 待回复卡 ====

    public static String inquiryTitle(String title) {
        return "\ud83d\udcdd 等你回复 · "
                + (title == null ? GmDiscussionText.inquiryFallbackTitle() : title);
    }

    public static String inquiryBody(int total, int filled, String who) {
        return "共 " + total + " 个问题"
                + (filled > 0 ? "（已填 " + filled + " 个）" : "")
                + (who.isEmpty() ? "" : "\n提问者：" + who);
    }

    public static String inquiryButton() {
        return "\ud83d\udcdd 问答";
    }

    public static String inquiryLog(String message) {
        return "问答卡片渲染失败: " + message;
    }

    // ==== 图片识别失败卡 ====

    public static String visionTitle(int count) {
        return "\ud83d\udcf7 有 " + count + " 张图片没识别成功";
    }

    public static String visionBody() {
        return "图片内容还没能交给群里的专家（识别模型这次请求失败了）。";
    }

    public static String visionRetry() {
        return "\ud83d\udd04 重新识别";
    }

    // ==== 请求失败卡 ====

    public static String failureLog(String message) {
        return "失败卡片渲染失败: " + message;
    }

    public static String failureMarker() {
        return "请求失败";
    }

    public static String failurePrefixColon(String name) {
        return name + " 请求失败：";
    }

    public static String failurePrefixAscii(String name) {
        return name + " 请求失败:";
    }

    public static String failureTitle(String name) {
        return "\u26a0\ufe0f " + name + " 请求失败";
    }

    public static String failureBodyEmpty() {
        return "模型请求没有成功，讨论停在这里。";
    }

    public static String retryHint(String name) {
        return "点右下角「重试」从 " + name + " 接着继续；成功前这张卡片会一直留着。";
    }

    public static String retryHintCooldown(String duration, String name) {
        return "上游限流，约 " + duration + " 后可再试。" + retryHint(name);
    }

    public static String retryButton() {
        return "\ud83d\udd04 重试";
    }

    public static String ellipsis() {
        return "…";
    }
}