package com.linyuan.app.tools;

import com.linyuan.app.data.AssistantMemory;
import com.linyuan.app.perception.MemoryDim;

/**
 * manage_memory / self_note 的「写到哪本、预算多少、提示语怎么说」。
 *
 * <p>主对话只有 memory / self 两本，助手侧有 order / episode / judge / self；
 * 两侧的 target 与 category 归一规则不同，集中在 {@link #normalizeTarget} /
 * {@link #categoryFor}，避免调用方各自实现一套。
 */
public final class MemoryPlans {

    private MemoryPlans() { }

    static final String FULL_ERROR_FMT =
            "本区记忆已满（%d/%d token），请先用 replace 合并相近条目或 remove 删除不重要的旧条目，再重试本次 add。";
    static final String SELF_FULL_ERROR_FMT =
            "你自己的笔记写满了（%d/%d token）。用 replace 合并、或 remove 删掉你不再需要的，再重试。";

    public static MemoryToolHandler.Plan manage(boolean assistant, String targetRaw, String catRaw,
                                                int longTermBudget, int assistantBudget, int selfBudget) {
        String target = normalizeTarget(assistant, targetRaw);
        String store = assistant ? storeFor(target)
                : ("self".equals(target) ? "self" : "memory");
        int budget = assistant ? assistantBudget
                : ("self".equals(target) ? normalizeSelfBudget(selfBudget) : longTermBudget);
        String catOf = categoryFor(assistant, target, catRaw);
        return new MemoryToolHandler.Plan(store, target, catOf, budget,
                "已保存到「" + target + "」区", FULL_ERROR_FMT);
    }

    public static MemoryToolHandler.Plan selfNote(String catRaw, int selfBudget) {
        String cat = catRaw == null || catRaw.isEmpty() ? "身份" : MemoryDim.normalizeSelf(catRaw);
        return new MemoryToolHandler.Plan(AssistantMemory.STORE_SELF, "self", cat,
                normalizeSelfBudget(selfBudget),
                "已写入你自己的笔记（" + cat + "）", SELF_FULL_ERROR_FMT);
    }

    static String normalizeTarget(boolean assistant, String raw) {
        String target = raw == null ? "" : raw.trim();
        if (assistant) {
            if (!"order".equals(target) && !"judge".equals(target) && !"episode".equals(target)) {
                target = "episode";
            }
        } else if (!"self".equals(target)) {
            target = "memory";
        }
        return target;
    }

    static String categoryFor(boolean assistant, String target, String catRaw) {
        String cat = catRaw == null ? "" : catRaw.trim();
        if (assistant) {
            return "order".equals(target) ? "序" : ("judge".equals(target) ? "判" : "事");
        }
        if ("self".equals(target)) {
            return cat.isEmpty() ? "身份" : MemoryDim.normalizeSelf(cat);
        }
        return cat.isEmpty() ? "笔记" : MemoryDim.normalizeUser(cat);
    }

    /** 仅助手侧的 store 映射；主对话侧由 manage() 直接按 target 定。 */
    static String storeFor(String mainStore) {
        if ("order".equals(mainStore) || "user".equals(mainStore)) return AssistantMemory.STORE_ORDER;
        if ("episode".equals(mainStore) || "memory".equals(mainStore)) return AssistantMemory.STORE_EPISODE;
        if ("judge".equals(mainStore)) return AssistantMemory.STORE_JUDGE;
        if ("self".equals(mainStore)) return AssistantMemory.STORE_SELF;
        return mainStore;
    }

    static int normalizeSelfBudget(int v) {
        return v > 0 ? v : 100000;
    }
}
