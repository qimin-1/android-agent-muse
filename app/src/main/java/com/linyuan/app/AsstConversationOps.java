package com.linyuan.app;

import android.app.Dialog;
import android.widget.EditText;
import android.widget.TextView;

import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.ui.AsstDialogs;
import com.linyuan.app.ui.AsstHistoryDialog;

import java.util.List;

/** 助手面板的对话操作：编辑重发、删除、历史列表、备注（r627 从 AssistantPanel 外提）。 */
final class AsstConversationOps {

    interface Host {
        MainActivity activity();

        boolean busy();

        long conversationId();

        AppDatabase db();

        void setConversation(long id);

        void loadMessages();

        void renderMsgs();

        EditText input();

        void onSend();

        TextView sheetBtn(String text);
    }

    private final Host host;

    AsstConversationOps(Host host) {
        this.host = host;
    }

    private MainActivity act() { return host.activity(); }

    void showEditAndResend(final AsstMsg target) {
        if (target == null) {
            return;
        }
        if (host.busy()) {
            act().toast(AssistantText.busyToast());
            return;
        }
        AsstDialogs.showEditAndResend(dialogUi(), target.text, host::busy,
                newText -> deleteFromAndResend(target, newText));
    }

    AsstDialogs.Ui dialogUi() {
        return new AsstDialogs.Ui() {
            @Override public android.app.Activity activity() { return act(); }

            @Override public int dp(int value) { return act().dp(value); }

            @Override public int col(int colorRes) { return act().col(colorRes); }

            @Override public int dialogWidthPx(float fraction) { return act().dialogWidthPx(fraction); }

            @Override public TextView mkSheetBtn(String text) {
                return host.sheetBtn(text);
            }

            @Override public void toast(String msg) { act().toast(msg); }
        };
    }

    private void deleteFromAndResend(AsstMsg target, String newText) {
        try {
            host.db().deleteMessagesInConversationFrom(host.conversationId(), target.dbId, true);
        } catch (Throwable t) {
            act().toast(AssistantText.deleteOldFailed(String.valueOf(t.getMessage())));
            return;
        }
        host.loadMessages();
        host.renderMsgs();

        EditText input = host.input();
        input.setText(newText);
        input.setSelection(input.getText().length());
        host.onSend();
    }

    void showHistory() {
        AsstHistoryDialog.show(historyHost());
    }

    private AsstHistoryDialog.Host historyHost() {
        return new AsstHistoryDialog.Host() {
            @Override public android.app.Activity activity() { return act(); }

            @Override public int dp(int value) { return act().dp(value); }

            @Override public int col(int colorRes) { return act().col(colorRes); }

            @Override public int dialogWidthPx(float fraction) { return act().dialogWidthPx(fraction); }

            @Override public boolean busy() { return host.busy(); }

            @Override public long currentConversationId() { return host.conversationId(); }

            @Override public List<AppDatabase.ConversationSummary> listConversations() {
                return host.db().listAssistantConversations();
            }

            @Override public void switchConversation(long conversationId) {
                host.setConversation(conversationId);
            }

            @Override public void confirmDelete(AppDatabase.ConversationSummary s,
                                                Runnable refresh, Dialog dlg) {
                confirmDeleteConversation(s, refresh, dlg);
            }

            @Override public void editNote(AppDatabase.ConversationSummary s, Runnable refresh) {
                showEditNoteDialog(s, refresh);
            }

            @Override public void toast(String msg) { act().toast(msg); }
        };
    }

    private void showEditNoteDialog(final AppDatabase.ConversationSummary s, final Runnable onSaved) {
        AsstDialogs.showEditNote(dialogUi(), s.note, note -> {
            try {
                host.db().updateConversationNote(s.conversationId, note, true);
                act().toast(note.isEmpty() ? AssistantText.noteCleared() : AssistantText.noteSaved());
            } catch (Throwable t) {
                act().toast(AssistantText.saveFailed(String.valueOf(t.getMessage())));
            }
        }, onSaved);
    }

    private void confirmDeleteConversation(final AppDatabase.ConversationSummary s,
                                           final Runnable onSaved, final Dialog dlg) {
        act().showStyledConfirm(AssistantText.deleteConversationTitle(),
                AssistantText.deleteConversationMessage(s.count),
                CommonLabels.delete(), true, () -> {
                    try {
                        host.db().deleteAssistantConversation(s.conversationId);
                        act().toast(AssistantText.deletedToast());
                    } catch (Throwable t) {
                        act().toast(AssistantText.deleteFailed(String.valueOf(t.getMessage())));
                        return;
                    }
                    if (s.conversationId == host.conversationId()) {
                        List<AppDatabase.ConversationSummary> rest = host.db().listAssistantConversations();
                        host.setConversation(rest.isEmpty()
                                ? host.db().getFreshAssistantConversationId()
                                : rest.get(0).conversationId);
                    }
                    if (onSaved != null) {
                        onSaved.run();
                    }
                    if (host.db().listAssistantConversations().isEmpty() && dlg != null) {
                        dlg.dismiss();
                    }
                });
    }

    /** ＋ 面板里的拍照 / 相册 / 文件：把当前输入框设为附件目标后转交系统入口。 */
    void pickAttachment(int kind) {
        EditText input = host.input();
        if (input == null) {
            return;
        }

        act().setAttachmentTarget(input);
        if (kind == 0) {
            act().launchCameraForAttachment();
        } else if (kind == 1) {
            act().openGalleryForAttachment();
        } else {
            act().pickDocumentForAttachment();
        }
    }
}