package com.linyuan.app;

import java.io.File;

import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.ui.EditResendDialog;

/**
 * V3-030：消息的「编辑并重发」弹窗。
 *
 * <p>确认后先删掉该条及之后的消息、顺带清掉对应的语音文件，再把新文本当作用户输入重新跑一轮。
 * 生成中禁止编辑（按钮会先挡住一次，回调里再挡一次，防止弹窗开着时状态变化）。
 */
final class ChatEditResend {

    private ChatEditResend() {
    }

    static void show(final MainActivity a, final AppDatabase.MessageItem item) {
        if (item == null) {
            return;
        }
        if (a.isGenerating) {
            a.toast(com.linyuan.app.core.ChatControlText.busyEdit());
            return;
        }

        EditResendDialog.show(new EditResendDialog.Host() {
            @Override public android.app.Activity activity() { return a; }

            @Override public int dp(int value) { return a.dp(value); }

            @Override public int col(int colorRes) { return a.col(colorRes); }

            @Override public int dialogWidthPx(float fraction) {
                return a.dialogWidthPx(fraction);
            }

            @Override public android.widget.Button ghostBtn(String text) { return a.ghostBtn(text); }

            @Override public android.widget.Button primaryBtn(String text, int textColor) {
                return a.primaryBtn(text, textColor);
            }

            @Override public void toast(String text) { a.toast(text); }
        }, item.content, newText -> {
            if (a.isGenerating) {
                a.toast(com.linyuan.app.core.ChatControlText.busyEdit());
                return false;
            }
            try {
                for (AppDatabase.MessageItem m : a.db.listMessagesInConversation(a.currentConversationId)) {
                    if (m.id < item.id) {
                        continue;
                    }
                    if (m.audioPath != null && !m.audioPath.isEmpty()) {
                        File f = new File(m.audioPath);
                        if (f.exists()) {
                            f.delete();
                        }
                    }
                }
                a.db.deleteMessagesInConversationFrom(a.currentConversationId, item.id);
            } catch (Exception e) {
                a.toast(com.linyuan.app.core.ChatControlText.deleteOldFailed(e.getMessage()));
                return false;
            }

            a.chatRunner().handleUserText(newText);
            return true;
        });
    }
}