package com.linyuan.app.tools;

/**
 * 文档库工具的结果文案（r530 收口）。
 *
 * <p>create / list / read / update 四个动作返回给模型的固定文本都在这里；
 * 分隔线、正文起止标记也按原样保留，改字必须同步改测试。
 */
public final class DocumentToolText {

    private DocumentToolText() {
    }

    // ==== list ====

    public static String libraryEmpty() {
        return "文档库里还没有文档。";
    }

    public static String listHeader(int count) {
        return "文档库里有 " + count + " 份：\n";
    }

    public static String lengthNote(long chars) {
        return "（" + chars + " 字）";
    }

    public static String listFooter() {
        return "要看某一份的全文用 action=read + doc_id；要改就用 action=update + doc_id。";
    }

    // ==== create ====

    public static String createEmptyContent() {
        return "content 不能为空——要把整理好的完整正文写进来";
    }

    public static String untitled() {
        return "未命名文档";
    }

    public static String createdByMainChat() {
        return "主对话整理";
    }

    public static String saveFailed() {
        return "存入文档库失败，请重试";
    }

    public static String saved(String title, int chars) {
        return "已存入文档库：「" + title + "」（" + chars + " 字）。";
    }

    public static String savedWhere() {
        return "用户可以在 设置 → 📚 文档库 里查看、导出成 TXT、发送给微信或删除。";
    }

    public static String savedUpdateHint(long id) {
        return "以后要改这一份，用 action=update + doc_id=" + id + "。";
    }

    // ==== read ====

    public static String readNeedId() {
        return "read 要指定读哪一份：传 doc_id，或者用 title 按名字找";
    }

    public static String readNotFound(String title) {
        return "文档库里没有标题含「" + title + "」的文档，先 action=list 看看";
    }

    public static String hitsReadTail() {
        return "请改用 doc_id：";
    }

    public static String idNotFound(long id) {
        return "没有 id=" + id + " 的文档，先 action=list 看看";
    }

    public static String truncatedSuffix() {
        return "\n…（已截断）";
    }

    public static String readHeader(String title, long id, long chars) {
        return "《" + title + "》（id=" + id + "，" + chars + " 字）";
    }

    public static String readBodyIntro() {
        return "全文如下，**下面分隔线之间的内容才是文档正文，更新时不要把它外面的提示文字写进去**：\n";
    }

    public static String bodyStart() {
        return "=== 正文开始 ===\n";
    }

    public static String bodyEnd() {
        return "\n=== 正文结束 ===\n";
    }

    public static String readUpdateHint(long id) {
        return "要改这一份，用 action=update + doc_id=" + id;
    }

    public static String readUpdateTail() {
        return "，content 写改完之后的**全文**（只写正文，不要把本提示或分隔线带上）。";
    }

    // ==== update ====

    public static String updateEmptyContent() {
        return "content 不能为空——update 要把改完之后的**全文**写进来";
    }

    public static String updateNeedId() {
        return "update 要指定是哪一份：传 doc_id，或者用 title 按名字找";
    }

    public static String updateNotFoundTitle(String title) {
        return "文档库里没有标题含「" + title + "」的文档。";
    }

    public static String updateNotFoundTail() {
        return "先 action=list 看看有哪些，或者用 action=create 新建一份";
    }

    public static String hitsUpdateTail() {
        return "请改用 doc_id 指定：";
    }

    public static String updated(String title, int chars) {
        return "已更新文档库里的《" + title + "》（现在 " + chars + " 字）。";
    }

    public static String updatedWhere() {
        return "用户可以在 设置 → 📚 文档库 里看到。";
    }

    // ==== 多份命中 ====

    public static String hitsHeader(String title, int count, String tail) {
        return "标题含「" + title + "」的有 " + count + " 份，" + tail + "\n";
    }
}