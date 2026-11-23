package com.linyuan.app.chat;

import android.content.Context;
import android.net.Uri;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.core.DocExtractor;
import com.linyuan.app.core.DocMessageStored;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.data.DocKnowledgeWriter;
import com.linyuan.app.ui.AttachmentSlots;
import com.linyuan.app.voice.WorkSound;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 输入框「发送」这一下的全部落地逻辑：第 343 轮从 MainActivity 原样搬出的发送链路。
 *
 * <p>三支互斥：① 三格附件批次（图片走视觉、文档先抽正文）；② 待发文档（后台读 → 落库 → 交给文档
 * 对话）；③ 纯文本 / 待发图片。每支都在后台读、回主线程落库与渲染，再交给 Activity 的对话入口。
 *
 * <p>本类只持有「还没发出去的」三样东西：{@code pendingImageB64} / {@code pendingDocUri} /
 * {@code pendingDocName}；聊天生成态（isGenerating / wake lock / 停止位）仍由 Activity 持有，
 * 通过 Host 的 beginGenerating / resetGenerating 同步。
 */
public final class ChatSendPipeline {

    public interface Host {
        Context context();
        AppDatabase db();
        AppSettings settings();
        DocKnowledgeWriter.Host knowledgeHost();
        void runInBackground(Runnable task);
        void runOnUi(Runnable task);
        void toast(String message);
        void setStatus(String text);
        boolean isGenerating();
        void beginGenerating();
        void resetGenerating();
        boolean callActive();
        String inputText();
        void clearInputText();
        void handleUserText(String text);
        void handleUserTextWithDoc(String prompt, String docContent, boolean truncated);
        void handleUserTextWithImage(String text, String imageB64);
        long conversationId();
        void setGeneratingConversationId(long id);
        void renderAllMessages();
        boolean hasAttachments();
        List<AttachmentSlots.Attach> takeAttachments();
    }

    private final Host host;

    private String pendingImageB64 = null;
    private Uri pendingDocUri = null;
    private String pendingDocName = null;

    public ChatSendPipeline(Host host) {
        this.host = host;
    }

    public String pendingDocName() { return pendingDocName; }

    public void setPendingDocName(String name) { pendingDocName = name; }

    public void setPendingDocUri(Uri uri) { pendingDocUri = uri; }

    public void setPendingImageB64(String imageB64) { pendingImageB64 = imageB64; }

    public boolean hasPendingImageOrDoc() { return pendingImageB64 != null || pendingDocUri != null; }

    /** 发送键的唯一入口：生成中直接拒绝，四支按 附件 → 文档 → 图片 → 文本 的顺序互斥。 */
    public void sendText() {
        WorkSound.resetThrottle();

        if (host.isGenerating()) {
            host.toast(com.linyuan.app.core.ChatRunText.busyGenerating());
            return;
        }
        String text = host.inputText().trim();
        if (text.isEmpty() && !host.hasAttachments()
                && pendingImageB64 == null && pendingDocUri == null) return;

        host.clearInputText();

        if (host.hasAttachments()) {
            sendPendingAttachmentsBatch(text);
            return;
        }

        if (pendingDocUri != null) {
            sendPendingDoc(text);
            return;
        }

        if (pendingImageB64 != null) {
            host.handleUserTextWithImage(text, pendingImageB64);
            pendingImageB64 = null;
            host.setStatus(com.linyuan.app.core.ChatRunText.recognizingImage());
        } else {
            host.handleUserText(text);
        }
        if (host.callActive()) {
            host.setStatus(com.linyuan.app.core.ChatRunText.callActiveStatus());
        }
    }

    private void sendPendingAttachmentsBatch(String text) {
        final List<AttachmentSlots.Attach> batch = host.takeAttachments();
        sendAttachmentsBatch(text, batch);
    }

    private void sendPendingDoc(String text) {
        final Uri docUri = pendingDocUri;
        final String docName = pendingDocName;
        pendingDocUri = null;
        pendingDocName = null;

        host.beginGenerating();
        host.toast(ChatSendText.readingDoc());
        host.runInBackground(() -> readPendingDocThenSend(text, docUri, docName));
        if (host.callActive()) host.setStatus(com.linyuan.app.core.ChatRunText.callActiveStatus());
    }

    private void readPendingDocThenSend(String text, Uri docUri, String docName) {
        try {
            InputStream is = host.context().getContentResolver().openInputStream(docUri);
            if (is == null) {
                host.runOnUi(() -> { host.resetGenerating(); host.toast(ChatSendText.readDocFailed()); });
                return;
            }
            String content;

            boolean truncated;
            try {
                DocExtractor.DocResult r = DocExtractor.extract(is, docName);
                content = r.text;
                truncated = r.truncated;
            } finally {
                try { is.close(); } catch (Exception ignored) {}
            }

            String docBlock = content;
            final String docContent = docBlock;
            final boolean wasTruncated = truncated;

            DocKnowledgeWriter.save(host.db(), host.settings(), host.knowledgeHost(), docName, content);
            host.runOnUi(() -> {

                String sentText = DocMessageStored.askText(text);

                final long docConvId = host.conversationId();
                host.setGeneratingConversationId(docConvId);
                host.db().insertMessage("user",
                        DocMessageStored.build(
                                sentText, docName, docContent, wasTruncated),
                        null, null, 0, docConvId);
                host.renderAllMessages();
                host.setStatus(com.linyuan.app.core.ChatRunText.thinking());

                host.resetGenerating();

                host.handleUserTextWithDoc(sentText, docContent, wasTruncated);
            });
        } catch (Exception e) {
            host.runOnUi(() -> { host.resetGenerating(); host.toast(ChatSendText.readDocFailed(e.getMessage())); });
        }
    }

    /**
     * 把三格里的附件一次性发出去：文档先抽正文（拼成一段），图片按顺序标 @@IMG。
     * 第一张图走视觉链路，其余图片与文档正文一起作为文字上下文带进同一条消息。
     */
    private void sendAttachmentsBatch(String prompt, List<AttachmentSlots.Attach> batch) {
        if (host.isGenerating()) { host.toast(com.linyuan.app.core.ChatRunText.busyGenerating()); return; }
        final String base = prompt == null ? "" : prompt.trim();
        host.runInBackground(() -> {
            StringBuilder docPart = new StringBuilder();
            List<String> imgPaths = new ArrayList<>();
            List<String> names = new ArrayList<>();
            for (AttachmentSlots.Attach a : batch) {
                if (a == null) continue;
                if ("img".equals(a.kind)) {
                    imgPaths.add(a.path);
                    names.add(a.name == null ? ChatSendText.imageFallback() : a.name);
                } else {
                    names.add(a.name == null ? ChatSendText.docFallback() : a.name);
                    try {
                        InputStream is = host.context().getContentResolver().openInputStream(
                                Uri.parse(a.path));
                        if (is == null) continue;
                        DocExtractor.DocResult r;
                        try { r = DocExtractor.extract(is, a.name); }
                        finally { try { is.close(); } catch (Exception ignored) {} }
                        String body = r.text == null ? "" : r.text;
                        if (body.length() > 300000) body = body.substring(0, 300000) + "\n（文档过长已截断）";
                        docPart.append("\n\n【文档：").append(a.name).append("】\n").append(body);
                        // 写知识库（2026-10-17 修）：单文档那条路一直在写，这条批量路漏了——
                        // 结果"发出去的文档"只在当轮上下文里活一次，文档库「我发的文档」里看不到。
                        if (r.error == null) DocKnowledgeWriter.save(host.db(), host.settings(), host.knowledgeHost(), a.name, body);
                    } catch (Throwable t) {
                        android.util.Log.w("VC_ATTACH", ChatSendText.docReadLog() + t);
                    }
                }
            }
            final String docs = docPart.toString();
            final String firstName = names.isEmpty() ? ChatSendText.attachmentFallback() : names.get(0);
            final String label = names.size() > 1
                    ? String.join("、", names) : firstName;
            host.runOnUi(() -> {
                String userText = base.isEmpty() ? ("请看" + (names.size() > 1 ? "这些附件" : nameWord(firstName))) : base;
                String composed = userText
                        + (docs.isEmpty() ? "" : "\n@@DOC:" + label + "\n" + docs)
                        + (imgPaths.isEmpty() ? "" : "");
                // 图片：第一张走视觉识别，其余以路径形式一起带上
                if (!imgPaths.isEmpty()) {
                    handleUserTextWithImageMulti(composed, imgPaths);
                } else {
                    host.db().insertMessage("user", composed, null, null, 0, host.conversationId());
                    host.renderAllMessages();
                    host.handleUserTextWithDoc(userText, docs, false);
                }
            });
        });
    }

    private String nameWord(String n) {
        return n == null ? ChatSendText.attachmentFallback() : n;
    }

    private void handleUserTextWithImageMulti(String composed, List<String> imgPaths) {
        if (imgPaths == null || imgPaths.isEmpty()) return;
        // 用第一张图作为视觉输入，其余路径已在 composed 里（作为文本线索）
        String first = imgPaths.get(0);
        StringBuilder extra = new StringBuilder();
        for (int i = 1; i < imgPaths.size(); i++) {
            extra.append("\n@@IMG:").append(imgPaths.get(i));
        }
        String b64 = null;
        try {
            InputStream is = new java.io.FileInputStream(first);
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            is.close();
            b64 = android.util.Base64.encodeToString(bos.toByteArray(), android.util.Base64.NO_WRAP);
        } catch (Throwable t) {
            android.util.Log.w("VC_ATTACH", ChatSendText.imageReadLog() + t);
        }
        String text = composed + extra.toString();
        if (b64 != null) host.handleUserTextWithImage(text, b64);
        else host.handleUserText(text);
    }
}