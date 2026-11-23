package com.linyuan.app;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 「主助手」面板固定文案的精确值（r510 收口）。 */
public class AssistantTextTest {

    @Test
    public void agentsAndLogsAreExact() {
        assertEquals("主助手", AssistantText.agentMainName());
        assertEquals("面板默认助手", AssistantText.agentMainDesc());
        assertEquals("（未知）", AssistantText.unknownCaller());
        assertEquals("载入助手对话失败: boom", AssistantText.loadChatFailed("boom"));
        assertEquals("助手消息入库失败: boom", AssistantText.persistFailed("boom"));
        assertEquals("助手对话失败: boom", AssistantText.chatFailedLog("boom"));
    }

    @Test
    public void conversationDialogsAreExact() {
        assertEquals("输入消息", AssistantText.inputHint());
        assertEquals("助手正在思考…", AssistantText.busyToast());
        assertEquals("删除旧消息失败：boom", AssistantText.deleteOldFailed("boom"));
        assertEquals("已清空备注", AssistantText.noteCleared());
        assertEquals("备注已保存", AssistantText.noteSaved());
        assertEquals("保存失败：boom", AssistantText.saveFailed("boom"));
        assertEquals("删除对话", AssistantText.deleteConversationTitle());
        assertEquals("「对话 3 条」和它的全部消息都会被删掉，不可恢复。",
                AssistantText.deleteConversationMessage(3));
        assertEquals("已删除", AssistantText.deletedToast());
        assertEquals("删除失败：boom", AssistantText.deleteFailed("boom"));
        assertEquals("还没有对话", AssistantText.emptyChat());
        assertEquals("选模型", AssistantText.pickModel());
        assertEquals("这个助手将使用：gpt-5", AssistantText.assistantWillUse("gpt-5"));
        assertEquals("先点输入框右侧的 ＋ 选一个服务商和模型", AssistantText.pickProviderHint());
        assertEquals("未设置", AssistantText.unsetModel());
    }

    @Test
    public void bubbleSectionsAreExact() {
        assertEquals("⏳ 正在准备…", AssistantText.preparingStatus());
        assertEquals("💭 思考过程", AssistantText.thinkingSection());
        assertEquals("🧠 记忆", AssistantText.memorySection());
        assertEquals("🧠 用了 3 条记忆", AssistantText.memUsed("3"));
        assertEquals("📄 文档内容", AssistantText.docSection());
        assertEquals("💬 回复（12 字）", AssistantText.replyHead(12));
        assertEquals("💬 回复（12 字）  ▾", AssistantText.longReplyHead(12));
        assertEquals("💬 回复（12 字）  ▴", AssistantText.longReplyHead(12, true));
        assertEquals("💬 回复（12 字）  ▾", AssistantText.longReplyHead(12, false));
    }

    @Test
    public void streamStatusIsExact() {
        assertEquals("⏳ ", AssistantText.statusPrefix());
        assertEquals("正在生成… 42 字", AssistantText.generating(42));
        assertEquals("正在思考…", AssistantText.thinkingNow());
        assertEquals("正在准备…", AssistantText.preparingNow());
        assertEquals("正在用 web_search…", AssistantText.usingTool("web_search"));
        assertEquals("这一轮没拿到可用内容，正在重来…", AssistantText.roundDiscarded());
        assertEquals("正在重来：写得不好", AssistantText.roundRetrying("写得不好"));
    }

    @Test
    public void failureCopyIsExact() {
        assertEquals("这个模型这会儿被限流了（发得太快）。等十几秒再发一次就行。\n\n"
                + "可以点输入框右侧的 ＋ 换一个模型，那边的额度是另一份。", AssistantText.rateLimited());
        assertEquals("等超时了 —— 这个模型一直没返回。可以点输入框右侧的 ＋ 换一个快点的模型再试。",
                AssistantText.timeout());
        assertEquals("这个模型的密钥不对或过期了。点输入框右侧的 ＋ 重新选一次服务商和模型。",
                AssistantText.badKey());
        assertEquals("这个模型在服务商那边不存在了。点输入框右侧的 ＋ 换一个。",
                AssistantText.modelMissing());
        assertEquals("出错了：", AssistantText.errorPrefix());
    }

    @Test
    public void pauseAndEmptyCopyIsExact() {
        assertEquals("已暂停", AssistantText.pausedToast());
        assertEquals("暂停生成", AssistantText.pauseDesc());
        assertEquals("发送", AssistantText.sendDesc());
        assertEquals("更多", AssistantText.moreDesc());
        assertEquals("请先选一个服务商和模型", AssistantText.needProvider());
        assertEquals("\n\n【文档内容】\n", AssistantText.docBlockPrefix());
        assertEquals("（已暂停，还没有生成内容）", AssistantText.pausedNoContent());
        assertEquals("（没有返回内容）", AssistantText.noContent());
        assertEquals("\n\n（这段可能没写完——上游把输出掐了，续了 2 次还是断的。说「继续」我再往下写。）",
                AssistantText.truncatedSuffix(2));
        assertEquals("（已暂停）", AssistantText.pausedShort());
    }

    @Test
    public void cardsAndTimerCopyIsExact() {
        assertEquals("🗺 感知树", AssistantText.perceptionTitle());
        assertEquals("点一下打开", AssistantText.openHint());
        assertEquals("主助手", AssistantText.hubTitle());
        assertEquals("服务商 / 模型", AssistantText.providerCardTitle());
        assertEquals("跟随主对话", AssistantText.followMain());
        assertEquals("助手的工具", AssistantText.toolCardTitle());
        assertEquals("4 个 · 点一下改", AssistantText.toolCountSub(4));
        assertEquals("🧩 子智能体", AssistantText.subAgentsTitle());
        assertEquals("已配 2 个 · 点一下管理", AssistantText.subAgentsSub(2));
        assertEquals("还没有 · 点一下创建", AssistantText.subAgentsSub(0));
        assertEquals("🎭 角色提示词", AssistantText.roleCardTitle());
        assertEquals("已自定义 · 点一下改", AssistantText.roleSub(true));
        assertEquals("沿用默认 · 点一下改", AssistantText.roleSub(false));
        assertEquals("🏢 子智能体服务商", AssistantText.asstProviderTitle());
        assertEquals("3 个 · 点一下管理", AssistantText.asstProviderSub(3));
        assertEquals("还没有 · 点一下加", AssistantText.asstProviderSub(0));
        assertEquals("⏰ 定时", AssistantText.timerTitle());
        assertEquals("已关闭 · 点一下开", AssistantText.timerOff());
        assertEquals("已开启 · 还没设时间", AssistantText.timerOnNoTime());
        assertEquals("已开启 · 只有它自己排的 2 个", AssistantText.timerSelfOnly(2));
        assertEquals("3 个时间点", AssistantText.timerTimes(3));
        assertEquals("(每天)", AssistantText.timerDays(""));
        assertEquals("(每天)", AssistantText.timerDays(null));
        assertEquals("(每星期 1,3)", AssistantText.timerDays("1,3"));
        assertEquals("它自己排了 2 个", AssistantText.timerSelfJobs(2));
        assertEquals("99+", AssistantText.dotCap());
    }

    @Test
    public void toolsAndUsageCopyIsExact() {
        assertEquals("助手现在能用 5 个工具", AssistantText.toolsGranted(5));
        assertEquals("主助手 的角色提示词已保存", AssistantText.roleSaved("主助手"));
        assertEquals("主助手 用回默认角色（跟主对话同一份）", AssistantText.roleReset("主助手"));
        assertEquals("正在统计…", AssistantText.countingToast());
        assertEquals("📊 用量 / 上下文", AssistantText.usageTitle());
        assertEquals("知道了", AssistantText.gotIt());
    }

    @Test
    public void bubbleSectionTitlesAreExact() {
        assertEquals("💭 思考过程", AssistantText.thinkingSection());
        assertEquals("💾 存入记忆（9 字）", AssistantText.memoryStoreSection(9));
        assertEquals("🧠 用了 3 条记忆", AssistantText.memUsed("3"));
    }
}