package com.linyuan.app.groupchat;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;

/**
 * 澄清回合要用到的「谁在答、用哪套凭据、目标是什么」（V3-049 从 GmClarifyOps 外提）。
 *
 * <p>凭据回退链：成员自己填了的优先，否则用主对话的 chat 那套；地址全空时兜底默认站。
 * 目标锚点：群的 goalText 优先，没有才回落到「用户第一句」——取不到就留空，不许抛。
 */
final class GmClarifyTarget {

    final AppDatabase.GmMember member;
    final String base;
    final String key;
    final String model;
    final String goalLine;

    private GmClarifyTarget(AppDatabase.GmMember member, String base, String key, String model,
                            String goalLine) {
        this.member = member;
        this.base = base;
        this.key = key;
        this.model = model;
        this.goalLine = goalLine;
    }

    static GmClarifyTarget resolve(AppDatabase db, AppSettings settings, long roomId, String asker,
                                   String firstAskFallback) {
        AppDatabase.GmMember gm = null;
        for (AppDatabase.GmMember mm : db.listGmMembers(roomId)) {
            if (mm.name != null && mm.name.equals(asker)) {
                gm = mm;
                break;
            }
        }
        String base = gm != null && notBlank(gm.baseUrl) ? gm.baseUrl.trim() : settings.chatBaseUrl;
        String key = gm != null && notBlank(gm.apiKey) ? gm.apiKey : settings.chatApiKey;
        String model = gm != null && notBlank(gm.model) ? gm.model : settings.chatModel;
        if (!notBlank(base)) {
            base = "https://dashscope.aliyuncs.com/compatible-mode/v1";
        }
        return new GmClarifyTarget(gm, base, key, model, goalLine(db, roomId, firstAskFallback));
    }

    private static String goalLine(AppDatabase db, long roomId, String firstAskFallback) {
        try {
            AppDatabase.GmRoom rr = db.getGmRoom(roomId);
            String anchor = rr != null && notBlank(rr.goalText)
                    ? rr.goalText.trim() : firstAskFallback;
            return anchor == null ? "" : anchor;
        } catch (Exception ignored) {
            return "";
        }
    }

    private static boolean notBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }

}