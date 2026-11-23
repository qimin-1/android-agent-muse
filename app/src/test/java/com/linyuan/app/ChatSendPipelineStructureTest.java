package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

/**
 * 锁住第 343 轮把「发送键这一下」整条链路搬到 {@code chat/ChatSendPipeline} 之后的结构。
 *
 * <p>四支互斥的顺序是硬要求：生成中直接拒绝 → 三格附件 → 待发文档 → 待发图片 → 纯文本。
 * 任何一支提前/落后都会造成「附件还没读就发了文字」「文档读一半生成态没关」这类只在真机上
 * 出现的问题，所以这里钉：类形状、Host 22 口、主类零残留、四支顺序、文档后台链、
 * 批次 @@DOC/@@IMG 拼装、首图 Base64、Host 适配器的生成态四步。
 */
public class ChatSendPipelineStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/chat/ChatSendPipeline.java";

    private static final String MAIN_REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String[] HOST_SIGS = {
        "        Context context();",
        "        AppDatabase db();",
        "        AppSettings settings();",
        "        DocKnowledgeWriter.Host knowledgeHost();",
        "        void runInBackground(Runnable task);",
        "        void runOnUi(Runnable task);",
        "        void toast(String message);",
        "        void setStatus(String text);",
        "        boolean isGenerating();",
        "        void beginGenerating();",
        "        void resetGenerating();",
        "        boolean callActive();",
        "        String inputText();",
        "        void clearInputText();",
        "        void handleUserText(String text);",
        "        void handleUserTextWithDoc(String prompt, String docContent, boolean truncated);",
        "        void handleUserTextWithImage(String text, String imageB64);",
        "        long conversationId();",
        "        void setGeneratingConversationId(long id);",
        "        void renderAllMessages();",
        "        boolean hasAttachments();",
        "        List<AttachmentSlots.Attach> takeAttachments();",
    };

    private static List<String> cache;
    private static List<String> mainCache;

    private static synchronized List<String> sourceLines() {
        if (cache == null) cache = read(REL);
        return cache;
    }

    private static synchronized List<String> mainLines() {
        if (mainCache == null) mainCache = read(MAIN_REL);
        return mainCache;
    }

    private static List<String> read(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) return linesOf(f);
            File f2 = new File(dir, "app/" + rel);
            if (f2.isFile()) return linesOf(f2);
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return new ArrayList<String>();
    }

    private static List<String> linesOf(File f) {
        try {
            String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            List<String> out = new ArrayList<String>();
            for (String line : text.split("\n", -1)) {
                out.add(line.endsWith("\r") ? line.substring(0, line.length() - 1) : line);
            }
            return out;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static int at(List<String> lines, String exact) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(exact)) {
                if (hit >= 0) fail("duplicate declaration: " + exact.trim());
                hit = i;
            }
        }
        assertTrue("not found: " + exact.trim(), hit >= 0);
        return hit;
    }

    private static List<String> bodyAt(List<String> lines, String exactSig) {
        int decl = at(lines, exactSig);
        int depth = 0;
        for (int j = decl; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(decl + 1, j);
        }
        throw new AssertionError("unterminated: " + exactSig.trim());
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static int indexOfFrom(List<String> lines, String needle, int from) {
        for (int i = from; i < lines.size(); i++) {
            if (lines.get(i).contains(needle)) return i;
        }
        return -1;
    }

    private static void expectOrder(List<String> body, String[] order, String label) {
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(body, needle, from);
            assertTrue(label + " out of order or missing: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void classShapeIsTheSendPipeline() {
        List<String> l = sourceLines();
        assertEquals("package com.linyuan.app.chat;", l.get(0));
        assertTrue(l.contains("public final class ChatSendPipeline {"));
        assertTrue(l.contains("    public ChatSendPipeline(Host host) {"));
        assertTrue(l.contains("    private final Host host;"));
        String code = codeOnly(l);
        assertFalse("no Activity reference allowed", code.contains("MainActivity"));
        assertFalse("no Activity import", code.contains("android.app.Activity"));
    }

    @Test
    public void hostContractIsExactlyTwentyTwoMembersInOrder() {
        List<String> host = bodyAt(sourceLines(), "    public interface Host {");
        List<String> members = new ArrayList<String>();
        for (String s : host) {
            if (s.trim().isEmpty() || s.trim().startsWith("//")) continue;
            members.add(s);
        }
        assertEquals("Host member count changed", 22, members.size());
        assertEquals("Host signature order changed", Arrays.asList(HOST_SIGS), members);
    }

    @Test
    public void pendingStateLivesOnlyHere() {
        List<String> l = sourceLines();
        assertTrue(l.contains("    private String pendingImageB64 = null;"));
        assertTrue(l.contains("    private Uri pendingDocUri = null;"));
        assertTrue(l.contains("    private String pendingDocName = null;"));
        assertTrue(l.contains("    public void setPendingImageB64(String imageB64) { pendingImageB64 = imageB64; }"));
        assertTrue(l.contains("    public void setPendingDocUri(Uri uri) { pendingDocUri = uri; }"));
        assertTrue(l.contains("    public void setPendingDocName(String name) { pendingDocName = name; }"));
        assertTrue(l.contains("    public String pendingDocName() { return pendingDocName; }"));
        assertTrue(l.contains("    public boolean hasPendingImageOrDoc() { return pendingImageB64 != null || pendingDocUri != null; }"));
    }

    @Test
    public void sendTextKeepsFourExclusiveBranchesInOrder() {
        List<String> b = bodyAt(sourceLines(), "    public void sendText() {");
        String[] order = {
            "WorkSound.resetThrottle();",
            "if (host.isGenerating()) {",
            "host.toast(com.linyuan.app.core.ChatRunText.busyGenerating());",
            "String text = host.inputText().trim();",
            "if (text.isEmpty() && !host.hasAttachments()",
            "&& pendingImageB64 == null && pendingDocUri == null) return;",
            "host.clearInputText();",
            "if (host.hasAttachments()) {",
            "sendPendingAttachmentsBatch(text);",
            "if (pendingDocUri != null) {",
            "sendPendingDoc(text);",
            "if (pendingImageB64 != null) {",
            "host.handleUserTextWithImage(text, pendingImageB64);",
            "pendingImageB64 = null;",
            "host.setStatus(com.linyuan.app.core.ChatRunText.recognizingImage());",
            "host.handleUserText(text);",
            "if (host.callActive()) {",
            "host.setStatus(com.linyuan.app.core.ChatRunText.callActiveStatus());",
        };
        expectOrder(b, order, "sendText");
        assertEquals("only one voice-call status line", 1, occurrences(b, "ChatRunText.callActiveStatus()"));
    }

    @Test
    public void attachmentBatchTakesAllBeforeSending() {
        List<String> b = bodyAt(sourceLines(), "    private void sendPendingAttachmentsBatch(String text) {");
        expectOrder(b, new String[]{
            "final List<AttachmentSlots.Attach> batch = host.takeAttachments();",
            "sendAttachmentsBatch(text, batch);",
        }, "sendPendingAttachmentsBatch");
    }

    @Test
    public void pendingDocClearsStateThenStartsGenerating() {
        List<String> b = bodyAt(sourceLines(), "    private void sendPendingDoc(String text) {");
        expectOrder(b, new String[]{
            "final Uri docUri = pendingDocUri;",
            "final String docName = pendingDocName;",
            "pendingDocUri = null;",
            "pendingDocName = null;",
            "host.beginGenerating();",
            "host.toast(ChatSendText.readingDoc());",
            "host.runInBackground(() -> readPendingDocThenSend(text, docUri, docName));",
            "if (host.callActive()) host.setStatus(com.linyuan.app.core.ChatRunText.callActiveStatus());",
        }, "sendPendingDoc");
    }

    @Test
    public void docReadStoresThenHandsOffOnTheUiThread() {
        List<String> b = bodyAt(sourceLines(),
                "    private void readPendingDocThenSend(String text, Uri docUri, String docName) {");
        String[] order = {
            "host.context().getContentResolver().openInputStream(docUri);",
            "if (is == null) {",
            "host.resetGenerating(); host.toast(ChatSendText.readDocFailed());",
            "DocExtractor.DocResult r = DocExtractor.extract(is, docName);",
            "DocKnowledgeWriter.save(host.db(), host.settings(), host.knowledgeHost(), docName, content);",
            "String sentText = DocMessageStored.askText(text);",
            "final long docConvId = host.conversationId();",
            "host.setGeneratingConversationId(docConvId);",
            "host.db().insertMessage(\"user\",",
            "host.renderAllMessages();",
            "host.setStatus(com.linyuan.app.core.ChatRunText.thinking());",
            "host.resetGenerating();",
            "host.handleUserTextWithDoc(sentText, docContent, wasTruncated);",
            "host.toast(ChatSendText.readDocFailed(e.getMessage()));",
        };
        expectOrder(b, order, "readPendingDocThenSend");
        assertTrue("doc block must be trimmed before saving", b.toString().contains("wasTruncated"));
    }

    @Test
    public void batchSendBuildsDocAndImagePartsInBackground() {
        List<String> b = bodyAt(sourceLines(),
                "    private void sendAttachmentsBatch(String prompt, List<AttachmentSlots.Attach> batch) {");
        String[] order = {
            "if (host.isGenerating()) { host.toast(com.linyuan.app.core.ChatRunText.busyGenerating()); return; }",
            "final String base = prompt == null ? \"\" : prompt.trim();",
            "host.runInBackground(() -> {",
            "if (\"img\".equals(a.kind)) {",
            "imgPaths.add(a.path);",
            "host.context().getContentResolver().openInputStream(",
            "DocExtractor.DocResult r;",
            "body = body.substring(0, 300000) + \"\\n（文档过长已截断）\";",
            "docPart.append(\"\\n\\n【文档：\").append(a.name).append(\"】\\n\").append(body);",
            "DocKnowledgeWriter.save(host.db(), host.settings(), host.knowledgeHost(), a.name, body);",
            "host.runOnUi(() -> {",
            "String composed = userText",
            "+ (docs.isEmpty() ? \"\" : \"\\n@@DOC:\" + label + \"\\n\" + docs)",
            "if (!imgPaths.isEmpty()) {",
            "handleUserTextWithImageMulti(composed, imgPaths);",
            "host.db().insertMessage(\"user\", composed, null, null, 0, host.conversationId());",
            "host.renderAllMessages();",
            "host.handleUserTextWithDoc(userText, docs, false);",
        };
        expectOrder(b, order, "sendAttachmentsBatch");
    }

    @Test
    public void multiImageUsesFirstAsVisionAndRestAsMarkers() {
        List<String> b = bodyAt(sourceLines(),
                "    private void handleUserTextWithImageMulti(String composed, List<String> imgPaths) {");
        String[] order = {
            "if (imgPaths == null || imgPaths.isEmpty()) return;",
            "String first = imgPaths.get(0);",
            "for (int i = 1; i < imgPaths.size(); i++) {",
            "extra.append(\"\\n@@IMG:\").append(imgPaths.get(i));",
            "InputStream is = new java.io.FileInputStream(first);",
            "android.util.Base64.encodeToString(bos.toByteArray(), android.util.Base64.NO_WRAP);",
            "String text = composed + extra.toString();",
            "if (b64 != null) host.handleUserTextWithImage(text, b64);",
            "else host.handleUserText(text);",
        };
        expectOrder(b, order, "handleUserTextWithImageMulti");
        assertTrue("read failure must fall back to text", b.toString().contains("ChatSendText.imageReadLog() + t"));
    }

    @Test
    public void mainActivityKeepsOnlyThinWiring() {
        List<String> l = mainLines();
        String all = String.join("\n", l);
        for (String old : new String[]{
            "private String pendingImageB64",
            "private android.net.Uri pendingDocUri",
            "private String pendingDocName",
            "private void sendPendingDoc(String text) {",
            "private void readPendingDocThenSend(",
            "private void sendAttachmentsBatch(",
            "private void handleUserTextWithImageMulti(",
        }) {
            assertFalse("moved member is back: " + old, all.contains(old));
        }
        assertTrue("sendText must stay a delegation", l.contains("    private void sendText() {"));
        assertTrue("lazy accessor missing", all.contains("sendPipeline = new ChatSendPipeline(chatSendHost());"));
        assertTrue("sendText delegation body missing", all.contains("        sendPipeline().sendText();"));
        assertTrue("picker must hand the Uri to the flow", all.contains("docImportFlow.handle(data);"));
        String flow = String.join("\n", read("src/main/java/com/linyuan/app/chat/DocImportFlow.java"));
        assertTrue("picker must feed the pipeline", flow.contains("host.pipeline().setPendingDocUri(uri);"));
        assertTrue("picker must read the name back", flow.contains("host.pipeline().pendingDocName()"));
        assertTrue("hasSendableContent must ask the pipeline", all.contains("!slots().isEmpty() || sendPipeline().hasPendingImageOrDoc()"));
    }

    @Test
    public void hostAdapterKeepsGeneratingStateInFourSteps() {
        List<String> adapter = bodyAt(mainLines(), "    private ChatSendPipeline.Host chatSendHost() {");
        int overrides = 0;
        for (String s : adapter) if (s.trim().startsWith("@Override")) overrides++;
        assertEquals("adapter must implement every Host member", 22, overrides);
        List<String> begin = new ArrayList<String>();
        boolean inBegin = false;
        for (String s : adapter) {
            if (s.contains("public void beginGenerating()")) inBegin = true;
            if (inBegin) begin.add(s.trim());
            if (inBegin && s.trim().equals("}")) break;
        }
        assertEquals("beginGenerating statement list changed", Arrays.asList(
                "@Override public void beginGenerating() {",
                "isGenerating = true;",
                "acquireChatWakeLock();",
                "generatingStop = new java.util.concurrent.atomic.AtomicBoolean(false);",
                "updateSendButtonMode();",
                "}"), begin);
        String all = String.join("\n", adapter);
        assertTrue("reset must clear the stop flag", all.contains("isGenerating = false;"));
        assertTrue("reset must drop the stop token", all.contains("generatingStop = null;"));
        assertTrue("input must be read live", all.contains("return textInput.getText().toString();"));
        assertTrue("attachments must come from the slots list", all.contains("return slots().takeAll();"));
    }

    @Test
    public void sendButtonCallSitesAreUnchanged() {
        List<String> l = mainLines();
        int calls = 0;
        for (String s : l) {
            if (s.trim().equals("sendText();") && !s.trim().startsWith("private")) calls++;
        }
        assertTrue("send button / IME must still call sendText()", calls >= 2);
    }

    @Test
    public void newFileIsLfOnly() {
        assertTrue("class must stay real, not a stub", sourceLines().size() > 240);
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertFalse("ChatSendPipeline.java must stay LF", text.contains("\r\n"));
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("ChatSendPipeline.java not found");
    }

    private static int occurrences(List<String> lines, String needle) {
        int n = 0;
        for (String l : lines) {
            int from = 0;
            while ((from = l.indexOf(needle, from)) >= 0) {
                n++;
                from += needle.length();
            }
        }
        return n;
    }

    private static String codeOnly(List<String> lines) {
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            String t = line.trim();
            if (t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") || t.startsWith("*/")) continue;
            sb.append(line).append('\n');
        }
        return sb.toString();
    }
}