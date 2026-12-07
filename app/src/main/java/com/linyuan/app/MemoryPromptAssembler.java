package com.linyuan.app;

import android.content.Context;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AssistantMemory;
import com.linyuan.app.core.ContextBlockText;
import com.linyuan.app.core.KnowledgeBudget;
import com.linyuan.app.perception.MemoryDim;
import com.linyuan.app.core.MemoryStoreBlock;
import com.linyuan.app.core.SystemPromptText;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.data.EmbeddingClient;
import com.linyuan.app.data.KnowledgeSearch;
import com.linyuan.app.data.MemoryConsolidator;
import com.linyuan.app.dsh.DshStore;
import com.linyuan.app.data.PerceptionStore;
import com.linyuan.app.groupchat.PhoneAwareness;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 记忆 / 知识库 / 系统提示词的装配（V3-030 从 MainActivity 外提，判定与文案一行未改）。
 * 只读数据与设置；预览态、注入 id 台账等会话状态经 {@link Host} 注入。
 */
final class MemoryPromptAssembler {

    interface Host {
        Context context();

        AppSettings settings();

        AppDatabase db();

        KnowledgeSearch knowledgeSearch();

        List<Long> lastInjectedMemoryIds();

        boolean previewNoSideEffects();

        String previewPromptOverride();

        int longTermBudget();

        int assistantPartitionBudget();

        String longTermBlockTitle();

        String storeFor(String store, boolean assistant);

        double displayScore(AppDatabase.MemoryItem item);

        int estimateTokens(String s);

        long currentConversationId();

        String dshStateLabel();
    }

    private final Host host;

    MemoryPromptAssembler(Host host) {
        this.host = host;
    }

    List<String> loadMemoryContents(String queryText) {
        List<String> result = new ArrayList<>();
        if (!host.settings().memoryEnabled) {
            return result;
        }

        int budgetMemory = host.longTermBudget();
        int budgetUser = budgetMemory;
        int budgetSelf = host.settings().selfStoreBudgetTokens > 0
                ? host.settings().selfStoreBudgetTokens : 100000;
        List<AppDatabase.MemoryItem> items = host.db().listAllMemoriesWithEmbeddings(1000);

        sortMemoriesForInjection(items, queryText);
        appendMemoryItems(result, items, budgetMemory, budgetUser, budgetSelf);
        appendEntityBlock(result);

        List<String> kb = loadKnowledgeContext(queryText);
        result.addAll(kb);
        return result;
    }

    private void sortMemoriesForInjection(List<AppDatabase.MemoryItem> items, String queryText) {
        float[] queryVec = null;
        if (host.settings().memoryUseVector && queryText != null && !queryText.trim().isEmpty()) {
            try {
                queryVec = EmbeddingClient.embed(host.settings(), queryText.trim());
            } catch (Exception e) {
                android.util.Log.w("VC_EMB",
                        com.linyuan.app.core.EmbeddingLogText.memoryQueryVectorFailed(e.getMessage()));
            }
        }

        final float[] qv = queryVec;
        final double decay = host.settings().memoryTimeDecay > 0 ? host.settings().memoryTimeDecay : 0.95;
        Collections.sort(items, (a, b) -> {
            if (a.pinned != b.pinned) {
                return a.pinned ? -1 : 1;
            }
            boolean aProfile = MemoryDim.isUserDim(a.category);
            boolean bProfile = MemoryDim.isUserDim(b.category);
            if (aProfile != bProfile) {
                return aProfile ? -1 : 1;
            }
            double scoreA = scoreMemory(a, qv, decay);
            double scoreB = scoreMemory(b, qv, decay);
            return Double.compare(scoreB, scoreA);
        });
    }

    private void appendMemoryItems(List<String> result, List<AppDatabase.MemoryItem> items,
                                   int budgetMemory, int budgetUser, int budgetSelf) {
        int usedMemory = 0;
        int usedUser = 0;
        int usedSelf = 0;
        for (AppDatabase.MemoryItem item : items) {
            int t = host.estimateTokens(item.content);
            String store = item.store == null ? "memory" : item.store;
            int used;
            int cap;
            if ("user".equals(store)) {
                used = usedUser;
                cap = budgetUser;
            } else if ("self".equals(store)) {
                used = usedSelf;
                cap = budgetSelf;
            } else {
                used = usedMemory;
                cap = budgetMemory;
            }

            if (used + t > cap && used > 0) {
                continue;
            }
            result.add("[" + item.category + "] " + item.content);
            host.db().touchMemory(item.id);
            if ("user".equals(store)) {
                usedUser += t;
            } else if ("self".equals(store)) {
                usedSelf += t;
            } else {
                usedMemory += t;
            }
        }
    }

    private void appendEntityBlock(List<String> result) {
        if (host.settings().entityEnabled) {
            List<AppDatabase.EntityItem> entities = host.db().listEntities(100);
            for (AppDatabase.EntityItem ent : entities) {
                result.add(ContextBlockText.entityBlock(ent.type, ent.name, ent.attributes));
                host.db().touchEntity(ent.id);
            }
        }
    }

    List<String> loadKnowledgeContext(String queryText) {
        List<String> result = new ArrayList<>();
        try {
            int total = host.db().countKnowledge();
            if (total == 0) {
                return result;
            }
            int budget = knowledgeContextBudget();

            java.util.Set<Long> seen = new java.util.HashSet<>();
            List<AppDatabase.KnowledgeItem> hits = host.knowledgeSearch().collect(queryText, seen);
            host.knowledgeSearch().append(result, hits, budget);
        } catch (Exception e) {
            android.util.Log.w("VC_KB", "loadKnowledgeContext error: " + e.getMessage());
        }
        return result;
    }

    /** 知识库注入预算：记忆存储预算的 1/5，最低 500 token。 */
    int knowledgeContextBudget() {
        return KnowledgeBudget.fromMemoryStore(host.settings().memoryStoreBudgetTokens);
    }

    String buildSystemPromptWithMemory(String queryText) {
        return buildSystemPromptWithMemory(queryText, false, null);
    }

    String buildSystemPromptWithMemory(String queryText, boolean assistant) {
        return buildSystemPromptWithMemory(queryText, assistant, null);
    }

    String defaultAssistantSystemPrompt() {
        return isBlank(host.settings().systemPrompt)
                ? SystemPromptText.defaultPersonaPrompt()
                : host.settings().systemPrompt.trim();
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    String buildSystemPromptWithMemory(String queryText, boolean assistant, String basePromptOverride) {
        String basePrompt = defaultAssistantSystemPrompt();
        if (host.previewPromptOverride() != null && !host.previewPromptOverride().trim().isEmpty()) {
            basePrompt = host.previewPromptOverride().trim();
        }
        if (basePromptOverride != null && !basePromptOverride.trim().isEmpty()) {
            basePrompt = basePromptOverride.trim();
        }

        SystemPromptText.Input in = new SystemPromptText.Input();
        in.timeLine = AiClient.timeLineForPrompt();
        in.phoneBlock = PhoneAwareness.promptBlock(host.context(), host.db(), assistant);
        in.basePrompt = basePrompt;
        in.memoryEnabled = host.settings().memoryEnabled;
        in.assistant = assistant;
        in.useMemoryTools = host.settings().useMemoryTools;
        in.webSearchEnabled = host.settings().webSearchEnabled;
        if (host.settings().memoryEnabled) {
            if (assistant) {
                fillAssistantBlocks(in);
            } else {
                fillMainBlocks(in);
            }
            in.pinnedNotes = host.settings().memoryPinnedNotes;
            in.knowledgeHits = loadKnowledgeContext(queryText);
            in.phoneAwarenessEnabled = PhoneAwareness.enabled(host.context());
            in.phoneAwarenessLocationOn = PhoneAwareness.locationOn(host.context());
        }
        if (assistant) {
            try {
                in.perceptionSkeleton = PerceptionStore.skeletonBlock(host.db());
            } catch (Throwable ignored) {
                // 感知树读不出来就不注入骨架，不影响其他块
            }
        }
        if (!assistant && DshStore.isPaired(host.context())) {
            in.dshPaired = true;
            in.dshServerLabel = DshStore.serverName(host.context()).isEmpty()
                    ? DshStore.baseUrl(host.context()) : DshStore.serverName(host.context());
            in.dshStateLabel = host.dshStateLabel();
        }
        return SystemPromptText.build(in);
    }

    private void fillAssistantBlocks(SystemPromptText.Input in) {
        in.orderBlock = buildStoreBlock(host.storeFor("order", true),
                "order - preferences / conventions / rules / skills (these hold long-term; read them before starting any job)",
                host.assistantPartitionBudget());
        in.episodeBlock = buildStoreBlock(host.storeFor("episode", true),
                "episode - things you did and how they turned out (look these up when you need them; they are not standing rules)",
                host.assistantPartitionBudget());
        in.judgeBlock = buildStoreBlock(host.storeFor("judge", true),
                "judge - key judgments and the history of rule changes (check here before you change a rule)",
                host.assistantPartitionBudget());
        in.selfBlock = buildStoreBlock(host.storeFor("self", true),
                "self - your private notes; you are the only one who reads these",
                host.settings().selfStoreBudgetTokens > 0
                        ? host.settings().selfStoreBudgetTokens : 100000);
    }

    private void fillMainBlocks(SystemPromptText.Input in) {
        in.longTermBlock = buildStoreBlock("memory", host.longTermBlockTitle(), host.longTermBudget());
        // 这里必须直接传 "self"：storeFor("self", false) 会返回 "memory"，把长期记忆再注入一遍。
        in.selfBlock = buildStoreBlock("self",
                "Your own notes (about yourself; you are the only one who reads these). Filed under ten dimensions: "
                        + java.util.Arrays.toString(MemoryDim.SELF_DIMS).replace("[", "").replace("]", ""),
                host.settings().selfStoreBudgetTokens > 0
                        ? host.settings().selfStoreBudgetTokens : 100000);
    }

    String buildStoreBlock(String store, String title, int budget) {
        List<AppDatabase.MemoryItem> items = host.db().listMemoriesByStore(store);
        List<MemoryStoreBlock.Item> planned = new ArrayList<>();
        for (AppDatabase.MemoryItem it : items) {
            planned.add(new MemoryStoreBlock.Item(
                    it.id, it.content, it.pinned, host.displayScore(it), host.estimateTokens(it.content)));
        }
        MemoryStoreBlock.Plan plan = MemoryStoreBlock.build(title, budget, planned);
        if (!host.previewNoSideEffects() && (AssistantMemory.isAssistantStore(store)
                || "memory".equals(store) || "user".equals(store) || "self".equals(store))) {
            host.lastInjectedMemoryIds().addAll(plan.injectedIds);
        }
        return plan.text;
    }

    private double scoreMemory(AppDatabase.MemoryItem item, float[] queryVec, double decay) {
        double vecScore = 0;
        if (queryVec != null && item.embedding != null) {
            float[] itemVec = EmbeddingClient.bytesToFloats(item.embedding);
            if (itemVec != null) {
                vecScore = EmbeddingClient.cosineSimilarity(queryVec, itemVec);
            }
        }
        return com.linyuan.app.data.MemoryScoring.relevanceScore(item.importance, vecScore,
                item.lastUsedAt, item.createdAt,
                decay, host.settings().memoryWeightImportance, host.settings().memoryWeightVector,
                host.settings().memoryWeightTime, System.currentTimeMillis());
    }

    boolean needsMemoryExtraction(String userText, String reply) {
        if (!host.settings().memoryEnabled) {
            return false;
        }
        MemoryConsolidator.get(host.context(), host.db())
                .noteActivity(host.currentConversationId(), host.settings());
        return false;
    }

    void saveExtractedMemories(String userText, String reply) {
        if (!host.settings().memoryEnabled) {
            return;
        }
        MemoryConsolidator.get(host.context(), host.db())
                .noteActivity(host.currentConversationId(), host.settings());
    }
}