package com.linyuan.app.groupchat;

import com.linyuan.app.data.AppDatabase;

/**
 * 房间视图要用到的三处取数（V3-034 从 GroupChatManager 外提）：导出是否完成、待答问题数、
 * 当前发言成员的名字。三者都只读库、失败一律降级为「没有」，不做业务判断。
 *
 * <p>「是否正在跑 / 是否已交付」仍由管理器自己算——那是运行态，不属于取数层。
 */
final class GmRoomViewOps {

    private GmRoomViewOps() { }

    /** 导出状态为 done 才算完成；库里没有这个房或读失败都按「未完成」。 */
    static boolean exportDone(AppDatabase db, long roomId) {
        try {
            AppDatabase.GmRoom r = db.getGmRoom(roomId);
            return r != null && "done".equals(r.exportState);
        } catch (Exception ignored) {
            return false;
        }
    }

    /** 本房待答问题数；读失败按 0。 */
    static int unanswered(AppDatabase db, long roomId) {
        try {
            return db.countGmUnansweredQuestions(roomId);
        } catch (Exception ignored) {
            return 0;
        }
    }

    /**
     * 当前发言成员的名字；成员已不在本房或读失败时返回「成员」占位。
     * 调用方保证 memberId > 0。
     */
    static String speakerName(AppDatabase db, long roomId, long memberId) {
        try {
            for (AppDatabase.GmMember m : db.listGmMembers(roomId)) {
                if (m.id == memberId) {
                    return GmShellText.memberName(m.name);
                }
            }
        } catch (Exception ignored) { }
        return GmShellText.memberName(null);
    }
}