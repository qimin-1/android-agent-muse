package com.linyuan.app.ui;

/** 「文档库」面板的固定文案：知识库文档、日记、群聊文档与用户文档的标题/按钮/元信息/删除确认/保存分享提示。 */
public final class DocsText {

    private DocsText() { }

    public static String docIcon() {
        return "📄";
    }

    public static String diaryIcon() {
        return "📖";
    }

    public static String expandGlyph() {
        return "▸";
    }

    public static String collapseGlyph() {
        return "▾";
    }

    public static String emptyDocs() {
        return "还没有文档。";
    }

    public static String emptyDiary() {
        return "还没有日记。";
    }

    public static String emptyGroupDocs() {
        return "还没有群聊文档。";
    }

    public static String peek() {
        return "查看内容";
    }

    public static String peekFull() {
        return "查看全文";
    }

    public static String export() {
        return "导出文档";
    }

    public static String share() {
        return "发送文件";
    }

    public static String copyAll() {
        return "复制全文";
    }

    public static String copiedAll() {
        return "已复制全文";
    }

    public static String unnamedDoc() {
        return "未命名文档";
    }

    public static String unnamedPlan() {
        return "未命名方案";
    }

    public static String unnamedRoom() {
        return "未命名群聊";
    }

    public static String docTitle(String name) {
        return docIcon() + " " + name;
    }

    public static String diaryTitle(String name) {
        return diaryIcon() + " " + name;
    }

    public static String groupTitle(String name) {
        return "👥 " + name;
    }

    public static String groupCount(int count) {
        return count + " 份";
    }

    public static String docsSummary(int count) {
        return "共 " + count + " 份文档。这些是你发给我看的原文，"
                + "提问时会按你问的话自动检索相关段落。";
    }

    public static String diarySummary(int count) {
        return "共 " + count + " 篇。你在对话里讲自己的经历、让我整理保存的，都在这儿。";
    }

    public static String groupDocsSummary(int total, int groups) {
        return "共 " + total + " 份方案，分在 " + groups + " 个群里。";
    }

    public static String knowledgeMeta(String when, int chunks) {
        return when + " · 分成 " + chunks + " 块供检索";
    }

    public static String charsMeta(String when, long chars) {
        return when + " · " + chars + " 字";
    }

    public static String generatingDoc(String title) {
        return "正在生成「" + title + "」文档…";
    }

    public static String generating(String title) {
        return "正在生成「" + title + "」…";
    }

    public static String savedTo(String fileName, int chars) {
        return "已保存到 手机存储/Download/" + fileName + "（" + chars + " 字）";
    }

    public static String saveFailedStorage() {
        return "保存失败，请检查存储权限";
    }

    public static String saveFailed(String message) {
        return "保存失败：" + message;
    }

    public static String sendFailed(String message) {
        return "发送失败：" + message;
    }

    public static String shareFailed(String message) {
        return "分享失败：" + message;
    }

    public static String noSendApp() {
        return "没有可用的发送应用";
    }

    public static String sendTitle(String title) {
        return "发送「" + title + "」";
    }

    public static String sendFileTo() {
        return "发送文件到（微信/QQ/邮箱等）";
    }

    public static String deleteDocTitle() {
        return "删除这份文档？";
    }

    public static String deleteDocMessage(String title, int chunks) {
        return title + "\n共 " + chunks + " 块内容\n\n"
                + "删除后我提问时将不再参考它（聊天记录里那条消息还在），且无法恢复。";
    }

    public static String deletedDoc(String title) {
        return "已删除文档：" + title;
    }

    public static String deleteDiaryTitle() {
        return "删除这篇日记？";
    }

    public static String deleteDiaryMessage(String title, int chars) {
        return title + "\n共 " + chars + " 字\n\n删除后无法恢复。";
    }

    public static String deletedDiary(String title) {
        return "已删除日记：" + title;
    }

    public static String deletePlanTitle() {
        return "删除这份方案？";
    }

    public static String deletePlanMessage(String name) {
        return name + "\n删掉之后群里就看不到它了，也**无法恢复**（已导出到 Download 的 TXT 不受影响）。";
    }

    public static String deleteUserDocMessage(String name) {
        return name + "\n删除后无法恢复（已经导出到手机 Download 的 TXT 文件不受影响）。";
    }

    public static String deleted() {
        return "已删除";
    }
}