package com.linyuan.app.chat;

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
 * 锁住 r614：选完文档的去向从 MainActivity 外提到 {@code chat/DocImportFlow}。
 * 群聊分支必须先清待发 Uri、状态行「正在读取文档」、后台抽文本后回主线程插
 * {@code \n📎【名字】\n正文}；主对话分支只登记附件。两支出错都只提示，不崩。
 */
public class DocImportFlowStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/chat/DocImportFlow.java";

    private static final String MAIN_REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String HANDLE = "    public void handle(Intent data) {";

    private static final String GROUP = "    private void intoGroupInput(Uri uri, EditText target) {";

    private static final String READ = "    private void readAndAppend(Uri docUri, String docName, EditText target) {";

    private static final String PENDING = "    private void asPendingAttachment(Uri uri) {";

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        return cache = readLines(find(REL));
    }

    private static File find(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) return f;
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static List<String> readLines(File f) {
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

    private static String read(String rel) {
        try {
            return new String(Files.readAllBytes(find(rel).toPath()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static int signatureAt(List<String> lines, String sig) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(sig)) {
                if (hit >= 0) fail("signature appears more than once: " + sig.trim());
                hit = i;
            }
        }
        assertTrue("method not found: " + sig.trim(), hit >= 0);
        return hit;
    }

    private static List<String> bodyAt(List<String> lines, int decl) {
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(open + 1, j);
        }
        throw new AssertionError("unterminated method at line " + (decl + 1));
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static List<String> statements(List<String> body) {
        List<String> out = new ArrayList<String>();
        for (String l : body) if (!l.trim().isEmpty()) out.add(l.trim());
        return out;
    }

    private static String bodyText(String sig) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void handleSetsPipelineThenRoutesByTarget() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), HANDLE));
        assertEquals(Arrays.asList(
                "try {",
                "Uri uri = data.getData();",
                "host.takePersistablePermission(uri);",
                "host.pipeline().setPendingDocUri(uri);",
                "host.updateSendButtonMode();",
                "host.pipeline().setPendingDocName(host.displayName(uri));",
                "EditText target = host.groupTarget();",
                "if (target != null) {",
                "intoGroupInput(uri, target);",
                "} else {",
                "asPendingAttachment(uri);",
                "}",
                "} catch (Exception e) {",
                "host.toast(com.linyuan.app.core.ImportStatusText.docPickFailed(e.getMessage()));",
                "}"), statements(b));
    }

    @Test
    public void groupBranchClearsPendingThenReadsInBackground() {
        String b = bodyText(GROUP);
        assertTrue(b.contains("final Uri docUri = uri;"));
        assertTrue(b.contains("final String docName = host.pipeline().pendingDocName();"));
        assertTrue(b.contains("host.pipeline().setPendingDocUri(null);"));
        assertTrue(b.contains("com.linyuan.app.core.ImportStatusText.reading("));
        assertTrue(b.contains("host.runBg(() -> readAndAppend(docUri, docName, target));"));
    }

    @Test
    public void readAndAppendKeepsCloseAndUiThread() {
        String b = bodyText(READ);
        assertTrue(b.contains("java.io.InputStream is = host.context().getContentResolver().openInputStream(docUri);"));
        assertTrue(b.contains("if (is == null) {"));
        assertTrue(b.contains("throw new RuntimeException(com.linyuan.app.core.ImportStatusText.cannotOpenFile());"));
        assertTrue(b.contains("r = DocExtractor.extract(is, docName);"));
        assertTrue(b.contains("is.close();"));
        assertTrue(b.contains("String content = r.text == null ? \"\" : r.text;"));
        assertTrue(b.contains("com.linyuan.app.core.DocImportNote.prepare(content);"));
        assertTrue(b.contains("host.runUi(() -> {"));
        assertTrue(b.contains("host.appendGroupInput(target, \"\\n📎【\" + docName + \"】\\n\" + trimmed);"));
        assertTrue(b.contains("com.linyuan.app.core.ImportStatusText.addedToInput("));
        assertTrue(b.contains("com.linyuan.app.core.ImportStatusText.docTruncated("));
        assertTrue(b.contains("com.linyuan.app.core.ImportStatusText.docComplete(imp.rawLength)"));
        assertTrue(b.contains("com.linyuan.app.core.ImportStatusText.docReadFailed(e.getMessage())"));
    }

    @Test
    public void pendingBranchOnlyRegistersAnAttachment() {
        String b = bodyText(PENDING);
        assertTrue(b.contains("host.pipeline().setPendingDocUri(null);"));
        assertTrue(b.contains("host.addAttachment(\"doc\", uri.toString(), host.pipeline().pendingDocName());"));
        assertEquals(2, occurrences(b, "com.linyuan.app.core.ImportStatusText.addedPending("));
    }

    @Test
    public void hostIsTheOnlyActivityCoupling() {
        String src = read(REL);
        assertFalse(src.contains("import com.linyuan.app.MainActivity"));
        assertFalse(src.contains("MainActivity.this"));
        assertTrue(src.contains("public interface Host {"));
        assertTrue(src.contains("EditText groupTarget();"));
        assertTrue(src.contains("void appendGroupInput(EditText target, String text);"));
        assertTrue(src.contains("void addAttachment(String kind, String path, String label);"));
    }

    @Test
    public void mainActivityOnlyDelegates() {
        String src = read(MAIN_REL);
        assertTrue(src.contains("private final com.linyuan.app.chat.DocImportFlow docImportFlow ="));
        assertTrue(src.contains("docImportFlow.handle(data);"));
        assertFalse(src.contains("private void handleDocSendResult(Intent data)"));
        assertFalse(src.contains("DocExtractor.extract(is, docName)"));
        assertFalse(src.contains("DocImportNote.prepare(content)"));
    }

    @Test
    public void fileStaysLf() {
        assertTrue("DocImportFlow.java must stay LF", !read(REL).contains("\r\n"));
    }

    private static int occurrences(String text, String needle) {
        int n = 0;
        int at = text.indexOf(needle);
        while (at >= 0) {
            n++;
            at = text.indexOf(needle, at + needle.length());
        }
        return n;
    }
}