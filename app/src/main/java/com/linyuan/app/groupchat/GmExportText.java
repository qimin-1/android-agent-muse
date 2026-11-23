package com.linyuan.app.groupchat;

/**
 * 「导出实施方案」流程的固定文案（r519 收口）。
 *
 * <p>五块：保存到下载目录的三条回执、选模型（空服务商/无 Key/选项副标题/选择器标题）、导出确认弹窗
 * （标题、两段警告、提示正文、保留原文勾选、思考档位、开始按钮）、后台提炼的进度/失败/日志与流式工具行、
 * 结果落库后的系统消息与全文导出（标题、文件名、正文头部与每行格式、导出方式选择）。
 *
 * <p>两段警告是条件拼接：只有重新导出才有「替换旧方案」警告，只有 token 超 20 万才有大小警告；
 * 两者都由调用方决定是否传入，本类只负责文字。
 */
public final class GmExportText {

    private GmExportText() {
    }

    // ==== 保存到下载目录 ====

    public static String generating(String what) {
        return "正在生成「" + what + "」文档…";
    }

    public static String exportFallback() {
        return "导出";
    }

    public static String saveFailed() {
        return "保存失败（可到「设置 → 实施方案」里再试一次）";
    }

    public static String savedTo(String fileName, int chars) {
        return "已保存到 手机存储/Download/" + fileName + "（" + chars + " 字）";
    }

    // ==== 选模型 ====

    public static String noApiKey() {
        return "没有可用的 API Key：请到「服务商」添加，或在角色上填一个";
    }

    public static String defaultModel() {
        return "默认模型";
    }

    public static String noModelsInProviders() {
        return "服务商里还没有模型，请先到「服务商」添加";
    }

    public static String modelOptionName(String label) {
        return "\ud83e\udd16 " + label;
    }

    public static String modelOptionSub() {
        return "用这个模型对全部讨论做高质量提炼";
    }

    public static String pickerTitle() {
        return "选择提炼用的模型";
    }

    public static String providerKeyMissing() {
        return "这个服务商没有可用的 API Key：请到「服务商」补上，或在任意角色上填一个同地址的 Key";
    }

    // ==== 确认弹窗 ====

    public static String dialogTitle(boolean reExport) {
        return reExport ? "重新导出实施方案" : "导出实施方案";
    }

    public static String sizeWarn(long tenThousandTokens) {
        return "\n\n⚠️ 本次讨论约 " + tenThousandTokens + " 万 token，只选上下文足够大的模型。"
                + "若失败提示「prompt is too long / 输入超长」，就是这个模型装不下，换上下文更大的模型。";
    }

    public static String replaceWarn() {
        return "\n\n⚠️ 这是**重新导出**：提炼成功后会**替换掉原来那份方案**（旧的会被删除，无法恢复）。"
                + "想保留旧的请先取消，用「导出」另存一份新的。";
    }

    public static String tip(String model, String replaceWarn, String sizeWarn) {
        return "用「" + model + "」把本群全部讨论提炼成一份实施方案"
                + "（保留需求、技术方案、界面与交互明细、风险、验收标准等核心内容，去掉寒暄与重复）。\n\n"
                + "方案会保存到本群设置里，可随时查看、删除或重新导出。"
                + replaceWarn + sizeWarn;
    }

    public static String keepRawLabel() {
        return "文档末尾附上完整讨论原文（默认不附，只留提炼结果）";
    }

    public static String thinkLabel() {
        return "提炼思考档位";
    }

    public static String startButton() {
        return "开始提炼";
    }

    // ==== 运行 ====

    public static String noDiscussion() {
        return "群里还没有讨论内容";
    }

    public static String roomFallback() {
        return "群聊";
    }

    public static String busyMessage(String roomTitle) {
        return "「" + (roomTitle == null ? "其他群" : roomTitle) + "」正在提炼，等它完成后再导出";
    }

    public static String running(String model) {
        return "正在提炼（模型：" + model + "）…可在本群底部看到进度";
    }

    public static String exportFailed(String error) {
        return "导出失败：" + error;
    }

    public static String refineFailed(String error) {
        return "提炼失败：" + error;
    }

    public static String refineLog(String message) {
        return "提炼失败: " + message;
    }

    public static String docRoleName() {
        return "技术文档师";
    }

    public static String memberFallback() {
        return "成员";
    }

    public static String toolCall(String name) {
        return "\n\ud83d\udd27 调用 " + name + "\n";
    }

    public static String toolReturn(String name) {
        return "\u2705 " + name + " 返回\n";
    }

    // ==== 结果 ====

    public static String planFileSuffix() {
        return "_实施方案_";
    }

    public static String planTitle(String roomTitle) {
        return roomTitle + " 实施方案";
    }

    public static String docCreated(String model, int chars, String savedName) {
        return "已生成实施方案（" + model + "，约 " + chars + " 字）"
                + (savedName == null
                ? "，在「设置 → 实施方案」里查看/导出。"
                : "，已保存到 手机存储/Download/" + savedName);
    }

    // ==== 全文导出 ====

    public static String noTranscript() {
        return "还没有对话内容";
    }

    public static String transcriptTitle(String roomTitle) {
        return roomTitle + " 全部对话";
    }

    public static String transcriptModel() {
        return "全量对话原文";
    }

    public static String transcriptFileBase(String roomTitle) {
        return roomTitle + "_全部对话";
    }

    public static String transcriptFileName() {
        return "全部对话原文";
    }

    public static String transcriptHeader(String roomTitle) {
        return "# " + roomTitle + " · 全部对话记录\n\n";
    }

    public static String transcriptLine(int seq, String who, String time) {
        return "**#" + seq + " " + who + "** 〔" + time + "〕\n\n";
    }

    // ==== 入口选择 ====

    public static String actionTitle() {
        return "导出哪种？";
    }

    public static String[] options() {
        return new String[]{
                "\ud83e\udd16 大模型提炼实施方案（选模型把全部讨论提炼成一份方案）",
                "\ud83d\udcac 全部对话原文（所有发言存成文档文件，不调模型）"};
    }
}