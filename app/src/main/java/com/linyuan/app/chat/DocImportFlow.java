package com.linyuan.app.chat;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.EditText;

import com.linyuan.app.core.DocExtractor;

/**
 * 选完文档后的去向：群聊里读成正文插进输入框，主对话挂成待发送附件。
 *
 * <p>群聊分支：先清掉待发送 URI，状态行显示「正在读取文档」，后台抽文本后回主线程插
 * {@code \n📎【名字】\n正文} 并汇总「已加入输入框」；读失败只提示。主对话分支只登记附件。
 * 只通过 {@link Host} 取凭据、流水线、目标输入框与 UI 回调。
 */
public final class DocImportFlow {

    public interface Host {
        Context context();

        void takePersistablePermission(Uri uri);

        ChatSendPipeline pipeline();

        void updateSendButtonMode();

        String displayName(Uri uri);

        EditText groupTarget();

        void appendGroupInput(EditText target, String text);

        void setStatus(String text);

        void toast(String message);

        void runBg(Runnable task);

        void runUi(Runnable task);

        void addAttachment(String kind, String path, String label);
    }

    private final Host host;

    public DocImportFlow(Host host) {
        this.host = host;
    }

    public void handle(Intent data) {
        try {
            Uri uri = data.getData();
            host.takePersistablePermission(uri);
            host.pipeline().setPendingDocUri(uri);
            host.updateSendButtonMode();
            host.pipeline().setPendingDocName(host.displayName(uri));
            EditText target = host.groupTarget();
            if (target != null) {
                intoGroupInput(uri, target);
            } else {
                asPendingAttachment(uri);
            }
        } catch (Exception e) {
            host.toast(com.linyuan.app.core.ImportStatusText.docPickFailed(e.getMessage()));
        }
    }

    private void intoGroupInput(Uri uri, EditText target) {
        final Uri docUri = uri;
        final String docName = host.pipeline().pendingDocName();
        host.pipeline().setPendingDocUri(null);
        host.setStatus(com.linyuan.app.core.ImportStatusText.reading(
                com.linyuan.app.core.ImportStatusText.documentLabel()));
        host.runBg(() -> readAndAppend(docUri, docName, target));
    }

    private void readAndAppend(Uri docUri, String docName, EditText target) {
        try {
            java.io.InputStream is = host.context().getContentResolver().openInputStream(docUri);
            if (is == null) {
                throw new RuntimeException(com.linyuan.app.core.ImportStatusText.cannotOpenFile());
            }
            DocExtractor.DocResult r;
            try {
                r = DocExtractor.extract(is, docName);
            } finally {
                try {
                    is.close();
                } catch (Exception ignored) {
                }
            }
            String content = r.text == null ? "" : r.text;
            final com.linyuan.app.core.DocImportNote.Imported imp =
                    com.linyuan.app.core.DocImportNote.prepare(content);
            final String trimmed = imp.withNote;
            host.runUi(() -> {
                host.appendGroupInput(target, "\n📎【" + docName + "】\n" + trimmed);
                host.setStatus(com.linyuan.app.core.ImportStatusText.addedToInput(
                        com.linyuan.app.core.ImportStatusText.documentLabel()));
                host.toast(imp.truncated
                        ? com.linyuan.app.core.ImportStatusText.docTruncated(
                                imp.body.length(), imp.rawLength)
                        : com.linyuan.app.core.ImportStatusText.docComplete(imp.rawLength));
            });
        } catch (Exception e) {
            host.runUi(() -> host.toast(
                    com.linyuan.app.core.ImportStatusText.docReadFailed(e.getMessage())));
        }
    }

    private void asPendingAttachment(Uri uri) {
        host.pipeline().setPendingDocUri(null);
        host.addAttachment("doc", uri.toString(), host.pipeline().pendingDocName());
        host.setStatus(com.linyuan.app.core.ImportStatusText.addedPending(
                com.linyuan.app.core.ImportStatusText.documentLabel()));
        host.toast(com.linyuan.app.core.ImportStatusText.addedPending(
                com.linyuan.app.core.ImportStatusText.documentLabel()));
    }
}