package com.linyuan.app;

/**
 * 「主助手」面板的固定文案（r510 收口）。
 *
 * <p>对话历史与气泡、流式状态行、失败人话、加号面板的卡片副标题、定时卡片四态、工具授权与用量回执，
 * 以及感知树/子智能体/角色提示词/子智能体服务商四张卡。改字必须同步改测试。
 */
public final class AssistantText {

    private AssistantText() {
    }

    // ==== 智能体清单 ====

    public static String agentMainName() {
        return "主助手";
    }

    public static String agentMainDesc() {
        return "面板默认助手";
    }

    public static String unknownCaller() {
        return "（未知）";
    }

    // ==== 诊断日志 ====

    public static String loadChatFailed(String t) {
        return "载入助手对话失败: " + t;
    }

    public static String persistFailed(String t) {
        return "助手消息入库失败: " + t;
    }

    public static String chatFailedLog(String t) {
        return "助手对话失败: " + t;
    }

    // ==== 输入 / 对话历史 ====

    public static String inputHint() {
        return "输入消息";
    }

    public static String busyToast() {
        return "助手正在思考…";
    }

    public static String deleteOldFailed(String msg) {
        return "删除旧消息失败：" + msg;
    }

    public static String noteCleared() {
        return "已清空备注";
    }

    public static String noteSaved() {
        return "备注已保存";
    }

    public static String saveFailed(String msg) {
        return "保存失败：" + msg;
    }

    public static String deleteConversationTitle() {
        return "删除对话";
    }

    public static String deleteConversationMessage(int count) {
        return "「对话 " + count + " 条」和它的全部消息都会被删掉，不可恢复。";
    }

    public static String deletedToast() {
        return "已删除";
    }

    public static String deleteFailed(String msg) {
        return "删除失败：" + msg;
    }

    public static String emptyChat() {
        return "还没有对话";
    }

    // ==== 模型 ====

    public static String pickModel() {
        return "选模型";
    }

    public static String assistantWillUse(String model) {
        return "这个助手将使用：" + model;
    }

    public static String pickProviderHint() {
        return "先点输入框右侧的 ＋ 选一个服务商和模型";
    }

    public static String unsetModel() {
        return "未设置";
    }

    // ==== 气泡折叠区 ====

    public static String preparingStatus() {
        return "⏳ 正在准备…";
    }

    public static String thinkingSection() {
        return "💭 思考过程";
    }

    public static String memorySection() {
        return "🧠 记忆";
    }

    public static String memoryStoreSection(int chars) {
        return "💾 存入记忆（" + chars + " 字）";
    }

    public static String memUsed(String count) {
        return "🧠 用了 " + count + " 条记忆";
    }

    public static String docSection() {
        return "📄 文档内容";
    }

    public static String replyHead(int chars) {
        return "💬 回复（" + chars + " 字）";
    }

    public static String longReplyHead(int chars) {
        return replyHead(chars) + "  ▾";
    }

    public static String longReplyHead(int chars, boolean open) {
        return replyHead(chars) + "  " + (open ? "▴" : "▾");
    }

    // ==== 流式状态 ====

    public static String statusPrefix() {
        return "⏳ ";
    }

    public static String generating(int chars) {
        return "正在生成… " + chars + " 字";
    }

    public static String thinkingNow() {
        return "正在思考…";
    }

    public static String preparingNow() {
        return "正在准备…";
    }

    public static String usingTool(String name) {
        return "正在用 " + name + "…";
    }

    public static String roundDiscarded() {
        return "这一轮没拿到可用内容，正在重来…";
    }

    public static String roundRetrying(String reason) {
        return "正在重来：" + reason;
    }

    // ==== 失败人话 ====

    public static String rateLimited() {
        return "这个模型这会儿被限流了（发得太快）。等十几秒再发一次就行。\n\n"
                + "可以点输入框右侧的 ＋ 换一个模型，那边的额度是另一份。";
    }

    public static String timeout() {
        return "等超时了 —— 这个模型一直没返回。可以点输入框右侧的 ＋ 换一个快点的模型再试。";
    }

    public static String badKey() {
        return "这个模型的密钥不对或过期了。点输入框右侧的 ＋ 重新选一次服务商和模型。";
    }

    public static String modelMissing() {
        return "这个模型在服务商那边不存在了。点输入框右侧的 ＋ 换一个。";
    }

    public static String errorPrefix() {
        return "出错了：";
    }

    // ==== 暂停 / 空回复 ====

    public static String pausedToast() {
        return "已暂停";
    }

    public static String pauseDesc() {
        return "暂停生成";
    }

    public static String sendDesc() {
        return "发送";
    }

    public static String moreDesc() {
        return "更多";
    }

    public static String needProvider() {
        return "请先选一个服务商和模型";
    }

    public static String docBlockPrefix() {
        return "\n\n【文档内容】\n";
    }

    public static String pausedNoContent() {
        return "（已暂停，还没有生成内容）";
    }

    public static String noContent() {
        return "（没有返回内容）";
    }

    public static String truncatedSuffix(int rounds) {
        return "\n\n（这段可能没写完——上游把输出掐了，续了 " + rounds + " 次还是断的。说「继续」我再往下写。）";
    }

    public static String pausedShort() {
        return "（已暂停）";
    }

    // ==== 加号面板卡片 ====

    public static String perceptionTitle() {
        return "🗺 感知树";
    }

    public static String openHint() {
        return "点一下打开";
    }

    public static String hubTitle() {
        return "主助手";
    }

    public static String providerCardTitle() {
        return "服务商 / 模型";
    }

    public static String followMain() {
        return "跟随主对话";
    }

    public static String toolCardTitle() {
        return "助手的工具";
    }

    public static String toolCountSub(int count) {
        return count + " 个 · 点一下改";
    }

    public static String subAgentsTitle() {
        return "🧩 子智能体";
    }

    public static String subAgentsSub(int count) {
        return count > 0 ? "已配 " + count + " 个 · 点一下管理" : "还没有 · 点一下创建";
    }

    public static String roleCardTitle() {
        return "🎭 角色提示词";
    }

    public static String roleSub(boolean custom) {
        return custom ? "已自定义 · 点一下改" : "沿用默认 · 点一下改";
    }

    public static String asstProviderTitle() {
        return "🏢 子智能体服务商";
    }

    public static String asstProviderSub(int count) {
        return count > 0 ? count + " 个 · 点一下管理" : "还没有 · 点一下加";
    }

    public static String timerTitle() {
        return "⏰ 定时";
    }

    public static String timerOff() {
        return "已关闭 · 点一下开";
    }

    public static String timerOnNoTime() {
        return "已开启 · 还没设时间";
    }

    public static String timerSelfOnly(int count) {
        return "已开启 · 只有它自己排的 " + count + " 个";
    }

    public static String timerTimes(int count) {
        return count + " 个时间点";
    }

    public static String timerDays(String days) {
        return days == null || days.trim().isEmpty() ? "(每天)" : "(每星期 " + days + ")";
    }

    public static String timerSelfJobs(int count) {
        return "它自己排了 " + count + " 个";
    }

    public static String dotCap() {
        return "99+";
    }

    // ==== 工具 / 角色 / 用量回执 ====

    public static String toolsGranted(int count) {
        return "助手现在能用 " + count + " 个工具";
    }

    public static String roleSaved(String name) {
        return name + " 的角色提示词已保存";
    }

    public static String roleReset(String name) {
        return name + " 用回默认角色（跟主对话同一份）";
    }

    public static String countingToast() {
        return "正在统计…";
    }

    public static String usageTitle() {
        return "📊 用量 / 上下文";
    }

    public static String gotIt() {
        return "知道了";
    }

static String friendlyError(Throwable t) {
    String m = t == null || t.getMessage() == null ? "" : t.getMessage();
    String low = m.toLowerCase();
    if (com.linyuan.app.core.AiErrorText.isRateLimited(m)) {
        return AssistantText.rateLimited();
    }
    if (low.contains("timeout") || low.contains("timed out")) {
        return AssistantText.timeout();
    }
    if (low.contains("401") || low.contains("unauthorized") || low.contains("invalid api key")) {
        return AssistantText.badKey();
    }
    if (low.contains("404") || low.contains("model_not_found")) {
        return AssistantText.modelMissing();
    }
    return AssistantText.errorPrefix() + (m.isEmpty() ? t : m);
}
}