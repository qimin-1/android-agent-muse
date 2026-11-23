package com.linyuan.app.groupchat;

/**
 * 「已保存方案」面板的条目、详情、保存与分享文案（r550 收口）。
 *
 * <p>方案标题可能为空，四处都要回退成「实施方案」；来源说明按 modelName 分三种
 * （全部对话原文 / 文档 / 大模型提炼）。分片与整句都在这里，改字只改一处。
 */
public final class GmPlanText {

    private GmPlanText() {
    }

    public static String exportNew() {
        return "＋ 导出新方案";
    }

    public static String hint() {
        return "对本群讨论做全量提炼后保存的实施方案。";
    }

    public static String empty() {
        return "还没有导出过方案。";
    }

    public static String cardTitle(String title) {
        return "📄 " + (title == null ? "实施方案" : title);
    }

    public static String rawTranscriptMark() {
        return "全量对话原文";
    }

    public static String cardSub(String time, String model, long chars) {
        return time + (model.isEmpty() ? "" : " · 模型：" + model)
                + " · " + chars + " 字 · 完整内容见 Download 里的 TXT";
    }

    public static String redo() {
        return "重新导出";
    }

    public static String view() {
        return "查看";
    }

    public static String deleteTitle() {
        return "删除这份方案？";
    }

    public static String deleteBody(String title) {
        return (title == null ? "实施方案" : title)
                + "\n删除后无法恢复（手机 Download 里已导出的 TXT 文件不受影响）。";
    }

    public static String deleted() {
        return "已删除";
    }

    public static String kindLine(String modelName) {
        if (rawTranscriptMark().equals(modelName)) {
            return "全部对话原文（不调模型，逐条发言）";
        }
        if (modelName.isEmpty()) {
            return "文档";
        }
        return "大模型提炼的实施方案 · 模型：" + modelName;
    }

    public static String detailMeta(String kind, long chars) {
        return kind + " · " + chars + " 字\n"
                + "已保存为 TXT（手机 Download）。";
    }

    public static String saveTxt() {
        return "保存为 TXT";
    }

    public static String shareFile() {
        return "发送文件";
    }

    public static String saving() {
        return "正在保存…";
    }

    public static String safeTitle(String title) {
        return (title == null ? "实施方案" : title).replaceAll("[\\\\/:*?\"<>|]", "_");
    }

    public static String saveFailed() {
        return "保存失败";
    }

    public static String savedTo(String fileName, int chars) {
        return "已保存到 手机存储/Download/" + fileName + "（" + chars + " 字）";
    }

    public static String chooserTitle() {
        return "发送文件到（微信/QQ/邮箱等）";
    }

    public static String shareFailed(String message) {
        return "分享文件失败：" + message;
    }
}