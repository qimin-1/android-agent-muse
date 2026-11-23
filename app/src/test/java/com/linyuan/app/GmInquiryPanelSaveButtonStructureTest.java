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
 * 锁住第 301 轮对 GmInquiryPanel.addInquirySaveButton 的拆分：原来 62 行的「保存并继续」点击里同时做
 * 「抄答案、判空、归档、拼回执、发消息、提示、继续讨论」，现在抄答案 / 归档 / 拼回执各成一个方法。
 *
 * <p>提交语义：一条都没答时只把状态写回 pending 并提示，不推进讨论；有答案才写 answered、标记问题已答、
 * 归档进信息库（归档失败只记日志不影响提交）、拼回执发到聊天（跳过的题写明原因）、最后 resumeAfterInquiry。
 */
public class GmInquiryPanelSaveButtonStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmInquiryPanel.java";

    private static final String SIG =
            "   private void addInquirySaveButton(LinearLayout btnRow, android.app.Dialog dlg, AppDatabase.GmInquiry q, java.util.List<AppDatabase.GmInquiryItem> items, java.util.List<android.widget.EditText> answerInputs) {";

    private static final String SIG_COLLECT = "   private int collectAnswers(java.util.List<AppDatabase.GmInquiryItem> items,";

    private static final String SIG_ARCHIVE = "   private void archiveAnswered(AppDatabase.GmInquiry q, List<AppDatabase.GmInquiryItem> save) {";

    private static final String SIG_TRANSCRIPT = "   private String buildReplyTranscript(List<AppDatabase.GmInquiryItem> save, int[] skipped) {";

    private static final String[] MAIN = {
            "Button saveGo = this.primaryButton(GmInquiryText.saveButton(), this.col(color.onAccent));",
            "LinearLayout.LayoutParams sglp = new LinearLayout.LayoutParams(-2, -2);",
            "sglp.setMarginStart(this.dp(8));",
            "saveGo.setOnClickListener((v) -> {",
            "List<AppDatabase.GmInquiryItem> save = new java.util.ArrayList<>();",
            "int answered = collectAnswers(items, answerInputs, save);",
            "if (answered == 0) {",
            "this.db.updateGmInquiryAnswers(q.id, save, \"pending\");",
            "this.showToast(GmInquiryText.noAnswerToast());",
            "return;",
            "}",
            "this.db.updateGmInquiryAnswers(q.id, save, \"answered\");",
            "this.db.markGmQuestionsAnswered(q.roomId);",
            "archiveAnswered(q, save);",
            "dlg.dismiss();",
            "int[] skipped = new int[1];",
            "String transcript = buildReplyTranscript(save, skipped);",
            "this.db.insertGmMessage(q.roomId, 0L, GmInquiryText.selfLabel(), GmInquiryText.selfAvatar(), transcript, false, \"chat\", 0);",
            "this.showToast(GmInquiryText.submitToast(answered, skipped[0]));",
            "this.h.resumeAfterInquiry(q.roomId);",
            "});",
            "btnRow.addView(saveGo, sglp);",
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
        fail("GmInquiryPanel.java not found from " + new File("").getAbsolutePath());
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
    public void mainKeepsTheSubmitOrder() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("addInquirySaveButton must stay small (was 62 lines): " + b.size(), b.size() <= 30);
        assertEquals("save button statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerArchivesOrBuildsText() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not copy answers", all.contains("x.answer = answerInputs"));
        assertFalse("main must not archive", all.contains("insertGmQaArchive("));
        assertFalse("main must not build the transcript", all.contains("new StringBuilder("));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_COLLECT, SIG_ARCHIVE, SIG_TRANSCRIPT}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void collectKeepsTrimAndCount() {
        String b = bodyText(SIG_COLLECT);
        assertTrue(b.contains("for (int i = 0; i < items.size(); i++) {"));
        assertTrue(b.contains("x.answer = answerInputs.get(i).getText().toString().trim();"));
        assertTrue(b.contains("if (!x.answer.isEmpty()) answered++;"));
        assertTrue(b.contains("save.add(x);"));
        assertTrue(b.contains("return answered;"));
    }

    @Test
    public void archiveKeepsFallbackAndSwallowsErrors() {
        String b = bodyText(SIG_ARCHIVE);
        assertTrue(b.contains("AppDatabase.GmRoom r0 = this.db.getGmRoom(q.roomId);"));
        assertTrue(b.contains("roomGoal = this.db.demandTextOfRoom(q.roomId);"));
        assertTrue(b.contains("this.db.insertGmQaArchive(q.roomId, roomTitle, roomGoal, x.asker,"));
        assertTrue(b.contains("android.util.Log.w(\"VC_GM\", GmInquiryText.archiveFailed(e.getMessage()));"));
    }

    @Test
    public void transcriptKeepsSkipNotice() {
        String b = bodyText(SIG_TRANSCRIPT);
        assertTrue(b.contains("StringBuilder sb = new StringBuilder(GmInquiryText.replyTitle());"));
        assertTrue(b.contains("++skippedCount;"));
        assertTrue(b.contains("sb.append(GmInquiryText.skippedReply(i, x.asker, x.question));"));
        assertTrue(b.contains("sb.append(GmInquiryText.answeredReply(i, x.asker, x.question, x.answer));"));
        assertTrue(b.contains("return sb.toString();"));
    }

    @Test
    public void fileKeepsOneConsistentLineEnding() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    int crlf = text.split("\r\n", -1).length - 1;
                    int lf = text.split("\n", -1).length - 1;
                    if (crlf > 0) assertEquals("no bare LF lines allowed when CRLF is used", crlf, lf);
                    else assertEquals("no stray CR when LF is used", 0, text.split("\r", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("GmInquiryPanel.java not found");
    }
}