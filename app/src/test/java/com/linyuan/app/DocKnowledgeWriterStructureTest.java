package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * 锁住第 337 轮把「文档写知识库 + 两条一次性补录」从 MainActivity 搬进 data/DocKnowledgeWriter：
 * 同标题先删后插、按 DocExtractor 分块、逐块算向量（单块失败不致命）、@@DOC 历史补录、sent_at 回填。
 *
 * <p>契约：写入后 toast 报块数并刷新列表；补录各带 once 标记、成功后写；正文外层「【文档：xxx】」最多剥
 * 50 层；静默写入只落库不出声；UI 反馈收在 Host（runOnUi / toast / refreshKnowledgeUi），不持有 Activity。
 */
public class DocKnowledgeWriterStructureTest {

    private static final String ACT_REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String DOC_REL = "src/main/java/com/linyuan/app/data/DocKnowledgeWriter.java";

    private static final String SEND_REL = "src/main/java/com/linyuan/app/chat/ChatSendPipeline.java";

    private static final String SIG_SAVE5 =
            "    public static void save(AppDatabase db, AppSettings settings, Host host, String title, String fullText) {";

    private static final String SIG_SAVE6 =
            "    public static void save(AppDatabase db, AppSettings settings, Host host, String title, String fullText, long sentAt) {";

    private static final String SIG_REPAIR =
            "    public static void repairOnce(AppDatabase db, AppSettings settings, Host host, SharedPreferences sp, java.util.concurrent.Executor bg) {";

    private static final String SIG_BACKFILL =
            "    public static void backfillSentAtOnce(AppDatabase db, Host host, SharedPreferences sp, java.util.concurrent.Executor bg) {";

    private static final String SIG_STRIP = "    private static String stripDocWrapper(String body) {";

    private static final String SIG_SILENT4 =
            "    private static void saveSilently(AppDatabase db, AppSettings settings, String title, String fullText) {";

    private static final String SIG_SILENT5 =
            "    private static void saveSilently(AppDatabase db, AppSettings settings, String title, String fullText, long sentAt) {";

    private static List<String> cacheAct;

    private static List<String> cacheDoc;

    private static List<String> cacheSend;

    private static synchronized List<String> actLines() {
        if (cacheAct == null) cacheAct = readLines(ACT_REL);
        return cacheAct;
    }

    private static synchronized List<String> docLines() {
        if (cacheDoc == null) cacheDoc = readLines(DOC_REL);
        return cacheDoc;
    }

    private static synchronized List<String> sendLines() {
        if (cacheSend == null) cacheSend = readLines(SEND_REL);
        return cacheSend;
    }

    private static List<String> readLines(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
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
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static int at(List<String> lines, String sig) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(sig)) {
                if (hit >= 0) fail("duplicate: " + sig.trim());
                hit = i;
            }
        }
        assertTrue("not found: " + sig.trim(), hit >= 0);
        return hit;
    }

    private static String body(List<String> lines, String sig) {
        int open = at(lines, sig);
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return String.join("\n", lines.subList(open + 1, j));
        }
        throw new AssertionError("unterminated: " + sig.trim());
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    @Test
    public void mainActivityDelegatesWritesAndRepairs() {
        String all = String.join("\n", actLines());
        assertEquals(0, countOccurrences(all, "DocKnowledgeWriter.save(db, settings, knowledgeHost(), "));
        String send = String.join("\n", sendLines());
        assertEquals("两条写库调用应整体跟着发送链路搬进 ChatSendPipeline",
                2, countOccurrences(send, "DocKnowledgeWriter.save(host.db(), host.settings(), host.knowledgeHost(), "));
        assertTrue(all.contains("DocKnowledgeWriter.repairOnce(db, settings, knowledgeHost(), getSharedPreferences(PREFS, MODE_PRIVATE), executor);"));
        assertTrue(all.contains("DocKnowledgeWriter.backfillSentAtOnce(db, knowledgeHost(), getSharedPreferences(PREFS, MODE_PRIVATE), executor);"));
        assertTrue(all.contains("private DocKnowledgeWriter.Host knowledgeHost() {"));
        assertTrue(all.contains("import com.linyuan.app.data.DocKnowledgeWriter;"));
        for (String gone : new String[]{"private void saveDocToKnowledge(", "private void repairDocKnowledgeOnce()",
                "private void backfillKnowledgeSentAtOnce()", "private void saveDocToKnowledgeSilently("}) {
            assertFalse(gone, all.contains(gone));
        }
    }

    @Test
    public void writerKeepsDeclarationOrder() {
        List<String> d = docLines();
        int prev = -1;
        for (String sig : new String[]{SIG_SAVE5, SIG_SAVE6, SIG_REPAIR, SIG_BACKFILL, SIG_STRIP, SIG_SILENT4, SIG_SILENT5}) {
            int p = at(d, sig);
            assertTrue("order changed at: " + sig.trim(), p > prev);
            prev = p;
        }
        assertTrue(String.join("\n", d).contains("public final class DocKnowledgeWriter {"));
    }

    @Test
    public void saveKeepsGuardsChunkingAndVectorFallback() {
        String b = body(docLines(), SIG_SAVE6);
        assertTrue(b.contains("if (title == null || title.trim().isEmpty() || fullText == null || fullText.trim().isEmpty()) return;"));
        assertTrue(b.contains("java.util.List<DocExtractor.Chunk> chunks = DocExtractor.chunkText(fullText);"));
        assertTrue(b.contains("if (chunks.isEmpty()) return;"));
        assertTrue(b.contains("db.deleteKnowledgeByTitle(title);"));
        assertTrue(b.contains("if (settings.memoryUseVector) {"));
        assertTrue(b.contains("float[] vec = EmbeddingClient.embed(settings, c.text);"));
        assertTrue(b.contains("emb = EmbeddingClient.floatsToBytes(vec);"));
        assertTrue(b.contains("DocKnowledgeWriterText.embedFailLog(e.getMessage())"));
        assertTrue(b.contains("db.insertKnowledgeChunk(title, c.text, title, c.index, emb, sentAt);"));
        assertTrue(b.contains("host.toast(DocKnowledgeWriterText.savedToast(title, n));"));
        assertTrue(b.contains("host.refreshKnowledgeUi();"));
    }

    @Test
    public void repairParsesDocMarkerAndStripsWrapper() {
        String b = body(docLines(), SIG_REPAIR);
        assertTrue(b.contains("final String FLAG = \"doc_kb_repaired_v1\";"));
        assertTrue(b.contains("if (sp.getBoolean(FLAG, false)) return;"));
        assertTrue(b.contains("bg.execute(() -> {"));
        assertTrue(b.contains("List<AppDatabase.MessageItem> docs = db.listMessagesWithDocMarker(50);"));
        assertTrue(b.contains("int di = c.indexOf(\"@@DOC:\");"));
        assertTrue(b.contains("String title = after.substring(0, nl).trim();"));
        assertTrue(b.contains("body = stripDocWrapper(body);"));
        assertTrue(b.contains("body = body.replace(DocKnowledgeWriterText.truncatedMark(), \"\").trim();"));
        assertTrue(b.contains("saveSilently(db, settings, title, body, m.createdAt);"));
        assertTrue(b.contains("sp.edit().putBoolean(FLAG, true).apply();"));
        assertTrue(b.contains("host.toast(DocKnowledgeWriterText.repairToast(cnt));"));
    }

    @Test
    public void backfillOnlyUpdatesSentAt() {
        String b = body(docLines(), SIG_BACKFILL);
        assertTrue(b.contains("final String FLAG = \"doc_sentat_backfilled_v1\";"));
        assertTrue(b.contains("n += db.setKnowledgeSentAtByTitle(title, m.createdAt);"));
        assertTrue(b.contains("sp.edit().putBoolean(FLAG, true).apply();"));
        assertTrue(b.contains("if (n > 0) host.runOnUi(host::refreshKnowledgeUi);"));
        assertFalse("must not rewrite chunks", b.contains("insertKnowledgeChunk"));
        assertFalse(b.contains("deleteKnowledgeByTitle"));
    }

    @Test
    public void wrapperStripperKeepsLoopGuard() {
        String b = body(docLines(), SIG_STRIP);
        assertTrue(b.contains("if (body == null) return \"\";"));
        assertTrue(b.contains("while (guard++ < 50) {"));
        assertTrue(b.contains("int i = b.indexOf(DocKnowledgeWriterText.wrapperOpen());"));
        assertTrue(b.contains("int j = b.indexOf(\"】\", i);"));
        assertTrue(b.contains("if (!before.isEmpty()) out.append(before).append(\"\\n\\n\");"));
        assertTrue(b.contains("return (out.length() == 0 ? b : out.append(b).toString()).trim();"));
    }

    @Test
    public void silentWriterKeepsNoUi() {
        String b = body(docLines(), SIG_SILENT5);
        assertTrue(b.contains("java.util.List<DocExtractor.Chunk> chunks = DocExtractor.chunkText(fullText);"));
        assertTrue(b.contains("db.deleteKnowledgeByTitle(title);"));
        assertTrue(b.contains("db.insertKnowledgeChunk(title, c.text, title, c.index, emb, sentAt);"));
        assertTrue(b.contains("DocKnowledgeWriterText.silentFailLog(e.getMessage())"));
        assertFalse(b.contains("host."));
        assertFalse(b.contains("toast"));
    }

    @Test
    public void hostIsMinimalAndWriterHasNoActivity() {
        String all = String.join("\n", docLines());
        assertTrue(all.contains("public interface Host {"));
        assertTrue(all.contains("void runOnUi(Runnable task);"));
        assertTrue(all.contains("void toast(String message);"));
        assertTrue(all.contains("void refreshKnowledgeUi();"));
        assertTrue(all.contains("private DocKnowledgeWriter() { }"));
        assertFalse(all.contains("extends Activity"));
        assertFalse(all.contains("Activity activity"));
        assertFalse(all.contains("runOnUiThread("));
    }

    @Test
    public void filesKeepOneConsistentLineEnding() {
        for (String rel : new String[]{ACT_REL, DOC_REL}) {
            File dir = new File("").getAbsoluteFile();
            boolean found = false;
            for (int i = 0; i < 10 && dir != null; i++) {
                File f = new File(dir, rel);
                if (f.isFile()) {
                    try {
                        String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                        int crlf = text.split("\r\n", -1).length - 1;
                        int lf = text.split("\n", -1).length - 1;
                        if (crlf > 0) assertEquals("no bare LF allowed when CRLF is used: " + rel, crlf, lf);
                        else assertEquals("no stray CR when LF is used: " + rel, 0, text.split("\r", -1).length - 1);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                    found = true;
                    break;
                }
                dir = dir.getParentFile();
            }
            assertTrue(rel + " not found", found);
        }
    }

    private static int countOccurrences(String haystack, String needle) {
        int n = 0;
        int i = 0;
        while ((i = haystack.indexOf(needle, i)) >= 0) {
            n++;
            i += needle.length();
        }
        return n;
    }
}