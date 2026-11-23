package com.linyuan.app.data;

/**
 * 群聊房间仓库（GmRoomStore）的孤儿清理日志（r602 收口）。
 */
public final class GmRoomStoreText {

    private GmRoomStoreText() {
    }

    public static String cleanupDone(int rooms, int rows) {
        return "cleanupOrphanGmData: 清理孤儿房间 " + rooms + " 个，共删除 " + rows + " 行";
    }

    public static String cleanupFailed(String message) {
        return "cleanupOrphanGmData 失败: " + message;
    }
}