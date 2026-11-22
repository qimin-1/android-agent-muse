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
 * 锁住第 311 轮对 GmSpeakPrompt.appendQuestionsAndFeedback 的拆分：原来 63 行是一整条超长 append，把「D 提问
 * 规矩」和「E 反馈通道」两段提示词焊在一起，现在各成一个方法，主方法只负责顺序调用。
 *
 * <p>提示词契约：D 段区分「讨论写给专家、要更深」与「要用户拍板的必须走 ask_user」，并规定不许把「【提问】」写进
 * 发言、不许重复别人已问的问题、能列选项就列；E 段说明 report_to_user 是单向、不打断讨论的通道，只报 bug /
 * issue / suggestion / tool 四类且必须具体。文案逐字保留。
 */
public class GmSpeakPromptQuestionsStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ai/GmSpeakPrompt.java";

    private static final String SIG = "   private static void appendQuestionsAndFeedback(StringBuilder sys) {";

    private static final String SIG_ASK = "   private static void appendAskUserRules(StringBuilder sys) {";

    private static final String SIG_FEEDBACK = "   private static void appendFeedbackRules(StringBuilder sys) {";

    private static final String[] MAIN = {
            "appendAskUserRules(sys);",
            "appendFeedbackRules(sys);",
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
        fail("GmSpeakPrompt.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyCallsTheTwoSections() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("appendQuestionsAndFeedback must stay tiny (was 63 lines): " + b.size(), b.size() <= 6);
        assertEquals("prompt section order changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerHoldsPromptText() {
        String all = bodyText(SIG);
        assertFalse("main must not append text itself", all.contains("sys.append("));
        assertFalse("main must not mention ask_user here", all.contains("ask_user"));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_ASK, SIG_FEEDBACK}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void askSectionKeepsCoreRules() {
        String b = bodyText(SIG_ASK);
        assertTrue(b.contains("sys.append(\"D. When something has to be confirmed by the user"));
        assertTrue(b.contains("**Keep two things apart here:**"));
        assertTrue(b.contains("**The discussion itself is written for the other experts, not for the user.**"));
        assertTrue(b.contains("**so this part must stay as thorough, concrete and detailed as ever**"));
        assertTrue(b.contains("**You must call ask_user**"));
        assertTrue(b.contains("**The only way to ask is to call the ask_user tool**"));
        assertTrue(b.contains("【提问】"));
        assertTrue(b.contains("【单独提问】"));
        assertTrue(b.contains("**Do not ask again what another role has already asked.**"));
        assertTrue(b.contains("【我对提问的回复】"));
        assertTrue(b.contains("**Whenever options can be given, give options**"));
        assertTrue(b.contains("选项(多选)："));
    }

    @Test
    public void feedbackSectionKeepsCoreRules() {
        String b = bodyText(SIG_FEEDBACK);
        assertTrue(b.contains("sys.append(\"E. 【Feedback to the user (the report_to_user tool) - non-blocking, available at any time】"));
        assertTrue(b.contains("**one-way feedback**"));
        assertTrue(b.contains("**It does not pause the discussion**"));
        assertTrue(b.contains("bug (a definite fault) / issue (something is off but you are not certain) / suggestion (an improvement) / tool (a capability you want)"));
        assertTrue(b.contains("Feedback must be **specific**"));
        assertTrue(b.contains("Never report the same thing twice."));
    }

    @Test
    public void firstSectionClosesItsAppend() {
        String b = bodyText(SIG_ASK);
        assertTrue("ask section must end with a completed append call", b.trim().endsWith(");"));
        assertFalse("ask section must not leave the feedback section inside", b.contains("appendFeedbackRules"));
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
        fail("GmSpeakPrompt.java not found");
    }
}