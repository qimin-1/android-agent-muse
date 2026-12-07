package com.linyuan.app.groupchat;

import com.linyuan.app.data.AppDatabase;

/**
 * 删除房间的收尾顺序（V3-036 从 GroupChatManager 外提）：先停讨论/清缓冲/收卡片，
 * 再删库，最后关弹窗并回列表。
 *
 * <p>顺序是契约：先删库会让仍在跑的讨论往已删除的房里写消息；反过来先停再删才不会留下
 * 孤儿记录。before/after 由宿主提供，本类只保证「删库夹在中间」。
 */
final class GmRoomDeleteOps {

    private GmRoomDeleteOps() { }

    static void cascade(AppDatabase db, long roomId, Runnable before, Runnable after) {
        if (before != null) {
            before.run();
        }
        db.deleteGmRoom(roomId);
        if (after != null) {
            after.run();
        }
    }
}