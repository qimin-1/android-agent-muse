package com.linyuan.app.groupchat;

/**
 * 基础信息、问答档案与跨群引用三个弹窗的固定文案（r517 收口）。
 *
 * <p>三块：基础信息管理（标题、按钮、删除确认、编辑器、输入提示）、用户信息库（标题与统计、群分组、问答对）、
 * 引用（标题与统计、需求分组、提问者行、问题与回答、底部提醒）。
 *
 * <p>三处回退名不同：问答里没有提问者叫「成员」，引用里没有提问者叫「成员」、没有被引用角色叫「某角色」；
 * 群标题为空时回退「群聊 #id」，需求标题为空时回退「旧需求 #id」。
 */
public final class GmQaText {

    private GmQaText() {
    }

    // ==== 基础信息 ====

    public static String title() {
        return "\ud83d\udccc 基础信息";
    }

    public static String emptyBasic() {
        return "还没有基础信息。";
    }

    public static String addButton() {
        return "＋ 添加";
    }

    public static String qaButton(int count) {
        return "\ud83d\udcda 用户信息库" + (count > 0 ? "（" + count + "）" : "");
    }

    public static String deleteBasicTitle() {
        return "删除这条基础信息？";
    }

    public static String deleteBasicMessage(String preview) {
        return preview + "\n\n删除后无法恢复（角色们下一轮起就看不到它了）。";
    }

    public static String saveEdits() {
        return "保存修改";
    }

    public static String editorTitle(boolean isNew) {
        return isNew ? "添加基础信息" : "编辑基础信息";
    }

    public static String inputHint() {
        return "例如：我有域名也备案了，营业执照也有，服务器也有；"
                + "主要想卖实物和虚拟两种商品，电脑端也想能管理…";
    }

    public static String needContent() {
        return "还没写内容";
    }

    public static String added() {
        return "已添加";
    }

    public static String saved() {
        return "已保存";
    }

    public static String ellipsis() {
        return "…";
    }

    // ==== 用户信息库 ====

    public static String qaTitle() {
        return "\ud83d\udcda 用户信息库";
    }

    public static String qaEmpty() {
        return "还没有记录。";
    }

    public static String qaSummary(int rooms, int total, int answered) {
        return "共 " + rooms + " 个群的 " + total + " 组问答（已答 " + answered + " 组）。";
    }

    public static String roomHead(String title) {
        return "\ud83d\udcac " + title;
    }

    public static String roomFallback(long roomId) {
        return "群聊 #" + roomId;
    }

    public static String askerFallback() {
        return "成员";
    }

    public static String pairQuestion(String asker, String question) {
        String who = asker == null || asker.trim().isEmpty() ? askerFallback() : asker.trim();
        return "\ud83d\udc64 " + who + " 问：" + (question == null ? "" : question.trim());
    }

    public static String answerMine(String answer) {
        return "\u2705 我的回答：" + (answer == null ? "" : answer.trim());
    }

    public static String answerSkipped() {
        return "\u26aa 我当时跳过了这题（没有回答）";
    }

    public static String emptyMark() {
        return "（空）";
    }

    // ==== 引用 ====

    public static String citationTitle() {
        return "\ud83d\udcce 引用";
    }

    public static String citationEmpty() {
        return "这个群还没有引用过旧问答。";
    }

    public static String citationSummary(int pairs, int demands, int total) {
        return "这个群有 " + pairs + " 组旧问答被角色抓进了上下文（共 " + demands
                + " 套需求、累计 " + total + " 次引用）。";
    }

    public static String demandHead(String title) {
        return "\ud83d\udccc 需求：「" + title + "」";
    }

    public static String demandFallback(long roomId) {
        return "旧需求 #" + roomId;
    }

    public static String roleFallback() {
        return "某角色";
    }

    public static String whoLine(String asker, String memberName) {
        String ask = asker == null || asker.trim().isEmpty() ? askerFallback() : asker.trim();
        String by = memberName == null || memberName.trim().isEmpty() ? roleFallback() : memberName.trim();
        return "\ud83d\udc64 " + ask + " 提问　·　" + by + " 引用了这组";
    }

    public static String questionLine(String question) {
        return "❓ 问题：" + (question == null ? "" : question.trim());
    }

    public static String questionSkipped() {
        return "⚪ 用户当时跳过了这题";
    }

    public static String answerLine(String answer) {
        return "✅ 用户当时的回答：" + answer.trim();
    }

    public static String citationNote() {
        return "\ud83d\udca1 这些是用户在过去某个时间点的回答，只能作为参考，不是当前事实——"
                + "情况会变，是否仍然成立由角色自己判断。";
    }
}