package com.linyuan.app;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.assistant.AssistAutoRunner;
import com.linyuan.app.assistant.AsstProviderStore;
import com.linyuan.app.assistant.ManageSubAgentTool;
import com.linyuan.app.assistant.SubAgentRunner;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.core.AssistantPromptBlocks;
import com.linyuan.app.core.ContextUsageText;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.data.AssistantMemory;
import com.linyuan.app.data.SubAgentStore;
import com.linyuan.app.tools.SubAgentToolCatalog;

/**
 * V3-030：助手/子智能体的提示词拼装、工具清单与用量报告。
 *
 * <p>这些方法都是给 AssistantPanel 与子智能体编辑弹窗用的公开入口，原来夹在 MainActivity 的
 * 模型选择代码中间。外提后 Activity 只保留同签名转发，预算与分配表口径原样照搬。
 */
final class AssistantSupport {

    interface Host {
        MainActivity activity();

        Context context();

        AppSettings settings();

        AppDatabase db();

        AppSettings loadSettings();

        JSONArray buildAllTools(boolean assistant);

        int estimateTokens(String text);

        int assistantPartitionBudget();
    }

    private final Host host;

    AssistantSupport(Host host) {
        this.host = host;
    }

    AppSettings buildAssistantSettings(String model, String baseUrl, String apiKey, int thinkLevel) {
        AppSettings base = host.loadSettings();
        if (model != null && !model.trim().isEmpty()) {
            base.model = model.trim();
            base.chatModel = model.trim();
            if (baseUrl != null && !baseUrl.trim().isEmpty()) {
                base.baseUrl = baseUrl.trim();
                base.chatBaseUrl = baseUrl.trim();
            }
            if (apiKey != null && !apiKey.trim().isEmpty()) {
                base.apiKey = apiKey.trim();
                base.chatApiKey = apiKey.trim();
            }
        }
        if (thinkLevel >= 0) {
            base.thinkLevel = thinkLevel;
        }
        return base;
    }

    JSONArray buildAssistantTools() {
        return host.buildAllTools(true);
    }

    String buildAssistantSubAgentBlock(String agentId) {
        List<String> names = SubAgentToolCatalog.grantableNames(true);
        List<String> provs = new ArrayList<>();
        for (AsstProviderStore.Prov p : AsstProviderStore.list(host.context())) {
            provs.add(p.name + "（" + SubAgentRunner.joinText(p.modelList()) + "）");
        }
        return SubAgentRunner.promptBlock(SubAgentStore.list(host.context(), agentId), names, provs);
    }

    String handleSubAgentTool(String agentId, JSONObject args) {
        String who = args == null ? "" : args.optString("agent", "").trim();
        String task = args == null ? "" : args.optString("task", "").trim();
        SubAgentStore.Sub sub = SubAgentStore.byName(host.context(), agentId, who);
        if (sub == null) {
            sub = SubAgentStore.byId(host.context(), agentId, who);
        }
        if (sub == null) {
            String names = SubAgentRunner.listText(SubAgentStore.list(host.context(), agentId));
            try {
                return new JSONObject().put("success", false)
                        .put("error", com.linyuan.app.core.GuideText.noSuchSubagent(who, names)).toString();
            } catch (Exception e) {
                return com.linyuan.app.core.GuideText.subagentMissingErrorJson();
            }
        }
        return SubAgentRunner.dispatch(host.context(), host.activity(), sub, task, agentId,
                args.optInt("delay_minutes", 0));
    }

    /** 已经占着屏幕操作工具的那个子智能体（排除 excludeId），没有就返回 null。 */
    String screenToolHolder(String agentId, String excludeId) {
        for (SubAgentStore.Sub s : SubAgentStore.list(host.context(), agentId)) {
            if (s == null) {
                continue;
            }
            if (excludeId != null && excludeId.equals(s.id)) {
                continue;
            }
            if (SubAgentToolCatalog.usesScreenTools(s.toolList())) {
                return s.name;
            }
        }
        return null;
    }

    String handleManageSubAgent(String agentId, JSONObject args) {
        return ManageSubAgentTool.handle(new ManageSubAgentTool.Host() {
            public Context context() { return host.context(); }

            public String screenToolHolder(String agentId, String excludeId) {
                return AssistantSupport.this.screenToolHolder(agentId, excludeId);
            }
        }, agentId, args);
    }

    String buildAssistantPrompt(String queryText, String rolePrompt) {
        return host.activity().buildSystemPromptWithMemory(queryText, true, rolePrompt)
                + AssistantPromptBlocks.work()
                + AssistantPromptBlocks.businessFramework()
                + buildTimerBlock();
    }

    String buildAssistantPrompt(String queryText) {
        return host.activity().buildSystemPromptWithMemory(queryText, true)
                + AssistantPromptBlocks.work()
                + AssistantPromptBlocks.businessFramework()
                + buildTimerBlock();
    }

    /**
     * 定时激活：把「现在排了哪些时间」和这套工具怎么用讲给它听。
     * 措辞用处境式（不给禁令），跟工作块、框架块的风格一致。
     */
    String buildTimerBlock() {
        StringBuilder sb = new StringBuilder(com.linyuan.app.core.TimerPromptText.header());
        try {
            AssistAutoRunner.appendTimerStatePublic(sb, host.context());
        } catch (Throwable ignored) {
            // 定时器读不到就不附这段
        }
        return sb.toString();
    }

    String buildAssistantUsageReport(long convId) {
        int order = 0;
        int episode = 0;
        int judge = 0;
        int self = 0;
        int shortTerm = 0;
        try {
            for (AppDatabase.MemoryItem m : host.db().listMemoriesFiltered(null, false, null, 5000, true)) {
                int t = host.estimateTokens(m.content);
                if (AssistantMemory.STORE_SELF.equals(m.store)) {
                    self += t;
                }
                else if (AssistantMemory.STORE_JUDGE.equals(m.store)) {
                    judge += t;
                }
                else if (AssistantMemory.STORE_EPISODE.equals(m.store)) {
                    episode += t;
                }
                else {
                    order += t;
                }
            }
            // 这个会话里的消息全是 asst=1；默认那个重载只查 asst=0，所以「这段对话」一直是 0
            for (AppDatabase.MessageItem m : host.db().listMessagesInConversation(convId, true)) {
                shortTerm += host.estimateTokens(m.content);
            }
        } catch (Throwable t) {
            return com.linyuan.app.core.GuideText.statsFailed(t.getMessage());
        }
        AppSettings st = host.settings() == null ? new AppSettings() : host.settings();
        int contextLimit = st.contextBudgetTokens > 0 ? st.contextBudgetTokens : 1000000;
        int selfCap = st.selfStoreBudgetTokens > 0 ? st.selfStoreBudgetTokens : 100000;
        int each = host.assistantPartitionBudget();
        int shortCap = st.shortTermBudgetTokens > 0 ? st.shortTermBudgetTokens : 400000;
        int total = order + episode + judge + self + shortTerm;
        int percent = contextLimit > 0 ? (int) Math.min(100L, total * 100L / contextLimit) : 0;

        return ContextUsageText.build(order, each, episode, each,
                judge, each, self, selfCap, shortTerm, shortCap, total, contextLimit, percent);
    }

    int effectiveGlobalThinkLevel() {
        int v = host.settings() != null ? host.settings().thinkLevel : -1;
        if (v >= 0) {
            return ReasoningNegotiator.clampLevel(v);
        }
        return host.settings() != null && host.settings().enableThinking
                ? (host.settings().enableDeepThinking ? 4 : 2)
                : 0;
    }
}