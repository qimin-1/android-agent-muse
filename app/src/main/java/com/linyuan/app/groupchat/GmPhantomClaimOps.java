package com.linyuan.app.groupchat;

import com.linyuan.app.data.AppDatabase;

import java.util.List;

/**
 * 「管理员声称已完成、但库里没有对应提案」的判定入口（V3-033 从 GroupChatManager 外提）。
 *
 * <p>这里只做一件事：把「本房是否还有待确认提案、其中有没有顺序/成员配置类」从库里读成
 * 三个布尔，交给纯判定 {@link GmPhantomClaim#detect}。读库失败时按「没有提案」继续判定，
 * 与搬出前一致——宁可多问一句，也不放任假称完成。
 */
final class GmPhantomClaimOps {

    private GmPhantomClaimOps() { }

    /**
     * @return 假称的对象（提案 / 发言顺序 / 服务商配置）；没有假称或确有记录时返回 null
     */
    static String claim(AppDatabase db, String answer, String toolLog, long roomId) {
        boolean hasPending = false;
        boolean hasOrder = false;
        boolean hasConfig = false;
        try {
            List<AppDatabase.GmAdminProposal> pend = db.listPendingGmAdminProposals(roomId);
            if (pend != null) {
                for (AppDatabase.GmAdminProposal pr : pend) {
                    if (pr == null) {
                        continue;
                    }
                    hasPending = true;
                    if ("order".equals(pr.kind)) {
                        hasOrder = true;
                    }
                    if ("member_config".equals(pr.kind)) {
                        hasConfig = true;
                    }
                }
            }
        } catch (Exception ignored) { }
        return GmPhantomClaim.detect(answer, toolLog, hasPending, hasOrder, hasConfig);
    }
}