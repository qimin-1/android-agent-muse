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
 * 锁住第 201 轮对 MainActivity.handleDocImportResult 的拆分：原来 62 行把「多选/单选收集 →
 * 后台逐个抽文本 → 切片 → 删旧同名片 → 逐片（可选向量）入库 → 汇总提示」全塞在一条方法里，
 * 现在主方法只收集、逐个委托与收尾，单文档与切片入库各成方法。
 *
 * <p>文档导入的关键保证：同名片先删后写（不残留旧分片）、流一定 close、单片向量失败只降级不中断、
 * 汇总消息回主线程。任何一处漏掉，用户会看到「导入重复」「旧内容还搜得到」或「崩在后台线程」。
 */
public class MainActivityDocImportStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String SIG = "    private void handleDocImportResult(Intent data) {";

    private static final String SIG_COLLECT =
            "    private List<android.net.Uri> collectDocImportUris(Intent data) {";

    private static final String SIG_ONE = "    private void importOneDocument(android.net.Uri uri,";

    private static final String SIG_SAVE =
            "    private int saveDocChunks(String title, List<DocExtractor.Chunk> chunks) {";

    private static final String SIG_FINISH =
            "    private void finishDocImport(final com.linyuan.app.core.DocImportSummary.Tally tally) {";

    private static final String[] MAIN = {
            "List<android.net.Uri> uris = collectDocImportUris(data);",
            "if (uris.isEmpty()) { toast(com.linyuan.app.core.ImportStatusText.noneSelected()); return; }",
            "toast(com.linyuan.app.core.ImportStatusText.importing(uris.size()));",
            "bgExecute(() -> {",
            "final com.linyuan.app.core.DocImportSummary.Tally tally =",
            "new com.linyuan.app.core.DocImportSummary.Tally();",
            "for (android.net.Uri uri : uris) {",
            "importOneDocument(uri, tally);",
            "}",
            "finishDocImport(tally);",
            "});",
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return cache = readLines(f);
            dir = dir.getParentFile();
        }
        fail("MainActivity.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyCollectsDelegatesAndFinishes() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("handleDocImportResult must stay small (was 62 lines): " + b.size(), b.size() <= 16);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerParsesOrWrites() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not open streams", all.contains("openInputStream("));
        assertFalse("main must not extract", all.contains("DocExtractor.extract("));
        assertFalse("main must not write chunks", all.contains("insertKnowledgeChunk("));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_COLLECT, SIG_ONE, SIG_SAVE, SIG_FINISH}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void collectorKeepsMultiAndSingleSelection() {
        String b = bodyText(SIG_COLLECT);
        assertTrue(b.contains("if (data.getClipData() != null) {"));
        assertTrue(b.contains("data.getClipData().getItemAt(i).getUri()"));
        assertTrue(b.contains("if (u != null) uris.add(u);"));
        assertTrue(b.contains("} else if (data.getData() != null) {"));
        assertTrue(b.contains("uris.add(data.getData());"));
        assertTrue(b.contains("return uris;"));
    }

    @Test
    public void oneDocumentKeepsTheEarlyExitsAndClose() {
        String b = bodyText(SIG_ONE);
        assertTrue(b.contains("String title = queryDisplayName(uri);"));
        assertTrue(b.contains("java.io.InputStream is = getContentResolver().openInputStream(uri);"));
        assertTrue(b.contains("tally.fail(title, com.linyuan.app.core.DocImportSummary.unreadable());"));
        assertTrue(b.contains("try { is.close(); } catch (Exception ignored) {}"));
        assertTrue(b.contains("if (r.error != null) { tally.fail(title, r.error); return; }"));
        assertTrue(b.contains("if (chunks.isEmpty()) {"));
        assertTrue(b.contains("com.linyuan.app.core.DocImportSummary.emptyContent()"));
        assertTrue(b.contains("db.deleteKnowledgeByTitle(title);"));
        assertTrue(b.contains("int saved = saveDocChunks(title, chunks);"));
        assertTrue(b.contains("tally.ok(saved);"));
        assertTrue(b.contains("e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()"));
        assertFalse("single-doc helper must not continue", b.contains("continue;"));
    }

    @Test
    public void chunksKeepVectorDegradeAndInsertOrder() {
        String b = bodyText(SIG_SAVE);
        assertTrue(b.contains("byte[] emb = null;"));
        assertTrue(b.contains("if (settings.memoryUseVector) {"));
        assertTrue(b.contains("float[] vec = EmbeddingClient.embed(settings, c.text);"));
        assertTrue(b.contains("emb = EmbeddingClient.floatsToBytes(vec);"));
        assertTrue(b.contains(
                "com.linyuan.app.core.EmbeddingLogText.chunkVectorFailed(e.getMessage())"));
        assertTrue(b.indexOf("db.insertKnowledgeChunk(") > b.indexOf("emb = EmbeddingClient.floatsToBytes(vec);"));
        assertTrue(b.contains("saved++;"));
        assertTrue(b.contains("return saved;"));
    }

    @Test
    public void finishReturnsToUiThread() {
        String b = bodyText(SIG_FINISH);
        assertTrue(b.contains("final String msg = tally.message();"));
        assertTrue(b.contains("runOnUiThread(() -> {"));
        assertTrue(b.contains("toast(msg);"));
        assertTrue(b.contains("loadKnowledgeUi();"));
    }

    @Test
    public void fileStaysCrlf() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertTrue("MainActivity.java must stay CRLF", text.contains("\r\n"));
                    assertEquals("no bare LF lines allowed in this file",
                            text.split("\r\n", -1).length - 1, text.split("\n", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("MainActivity.java not found");
    }
}