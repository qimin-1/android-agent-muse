package com.linyuan.app.groupchat;

import android.content.Context;

import com.linyuan.app.data.AppDatabase;

/**
 * 房间提醒的投递（V3-035 从 GroupChatManager 外提）：正在看这个房就只响提示音，
 * 否则发一条「有人提问」通知。
 *
 * <p>「是否正在看」由管理器判断后传进来；本类只负责声音/通知的选择与失败吞掉——
 * 提醒失败不能影响提问本身落库。
 */
final class GmRoomNotifyOps {

    private GmRoomNotifyOps() { }

    static void inquiry(Context ctx, AppDatabase db, long roomId, int count, boolean watching) {
        if (watching) {
            try {
                ChatNotifier.playSound(ctx, ChatNotifier.soundUri(ctx, true));
            } catch (Exception ignored) { }
            return;
        }
        try {
            AppDatabase.GmRoom r = db.getGmRoom(roomId);
            String t = GmShellText.roomTitle(r == null ? null : r.title);
            ChatNotifier.notifyGroupDone(ctx, roomId + 100, t, GmShellText.inquiryBody(count));
        } catch (Exception e) {
            android.util.Log.w("VC_GM", GmRunLog.inquiryReminderFailed(e.getMessage()));
        }
    }
}