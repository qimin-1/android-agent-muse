package com.linyuan.app.data;

import android.content.Context;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.core.AppSettings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 会话上下文切窗：读本会话最近 1000 条、去掉锚点消息、从最新往回按 token 预算保留，
 * 再把压缩摘要（role=summary）重写成 user 角色的「摘要前缀 + 正文」放回最前面。
 *
 * <p>{@code allowCompaction=false} 只读取一次切片，不顺手写库（上下文用量弹窗用）。
 * 只通过 {@link Host} 取库、设置、token 估算与后台执行，不直接依赖 MainActivity。
 */
public final class ContextSlicer {

    public interface Host {
        AppDatabase db();

        Context context();

        AppSettings settings();

        long conversationId();

        int estimateTokens(String text);

        void runBg(Runnable task);
    }

    private final Host host;

    public ContextSlicer(Host host) {
        this.host = host;
    }

    public List<AppDatabase.MessageItem> build(long excludeId) {
        return build(excludeId, true);
    }

    /** @param allowCompaction false = 只读取一次切片（上下文用量弹窗用：量一量不能顺手写用户数据） */
    public List<AppDatabase.MessageItem> build(long excludeId, boolean allowCompaction) {
        List<AppDatabase.MessageItem> recent =
                host.db().listRecentMessagesInConversation(host.conversationId(), 1000);
        for (int i = recent.size() - 1; i >= 0; i--) {
            if (recent.get(i).id == excludeId) {
                recent.remove(i);
                break;
            }
        }

        AppSettings settings = host.settings();
        int budget = settings.shortTermBudgetTokens > 0 ? settings.shortTermBudgetTokens : 400000;
        List<AppDatabase.MessageItem> keptRev = trimToBudget(recent, budget);

        if (allowCompaction && settings.compactEnabled) {
            compactLater(recent, settings);
        }

        return withSummaries(recent, keptRev);
    }

    /** 从最新往回装，装满即停；第一条无论多长都留。 */
    private List<AppDatabase.MessageItem> trimToBudget(List<AppDatabase.MessageItem> recent, int budget) {
        int used = 0;
        List<AppDatabase.MessageItem> keptRev = new ArrayList<>();
        for (int i = recent.size() - 1; i >= 0; i--) {
            int t = host.estimateTokens(recent.get(i).content);
            if (used + t > budget && !keptRev.isEmpty()) {
                break;
            }
            keptRev.add(recent.get(i));
            used += t;
        }
        Collections.reverse(keptRev);
        return keptRev;
    }

    /** 后台压缩不阻塞这一轮；失败静默（压缩只是优化，不该影响回复）。 */
    private void compactLater(List<AppDatabase.MessageItem> recent, AppSettings settings) {
        final List<AppDatabase.MessageItem> forCompact = new ArrayList<>(recent);
        final AppSettings st = settings;
        final long compactConvId = host.conversationId();
        host.runBg(() -> {
            try {
                Compactor.compactIfNeeded(host.context(), st, host.db(), forCompact, 40, compactConvId);
            } catch (Exception ignored) {
            }
        });
    }

    /** 摘要行统一改写成 user 角色放最前，再把保留的普通消息按原顺序接上。 */
    private List<AppDatabase.MessageItem> withSummaries(List<AppDatabase.MessageItem> recent,
                                                       List<AppDatabase.MessageItem> keptRev) {
        List<AppDatabase.MessageItem> result = new ArrayList<>();
        for (AppDatabase.MessageItem m : recent) {
            if (Compactor.ROLE_SUMMARY.equals(m.role)) {
                result.add(new AppDatabase.MessageItem(m.id, "user",
                        CompactionPrompt.summaryPrefix() + AiClient.stripMarkersPublic(m.content),
                        null, m.createdAt));
            }
        }

        int alreadyUsed = 0;
        for (AppDatabase.MessageItem m : result) {
            alreadyUsed += host.estimateTokens(m.content);
        }
        for (AppDatabase.MessageItem m : keptRev) {
            if (Compactor.ROLE_SUMMARY.equals(m.role)) {
                continue;
            }
            alreadyUsed += host.estimateTokens(m.content);
            result.add(m);
        }
        return result;
    }
}