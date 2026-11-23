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

import com.linyuan.app.auto.AutoReplyPrompts;

/**
 * 锁住第 259 轮对 AutoReplyService 两处长方法的拆分：
 * <ul>
 *   <li>{@code buildAutoReplyPrompt} 66 行 → 五段提示词各一个方法（身份/流程/打字/别打转/铁律），主方法只串联；</li>
 *   <li>{@code injectLongTermMemoryImpl} 77 行 → 两个记忆库 / 实体记忆 / 知识库摘录三段，主方法只留开关与兜底。</li>
 * </ul>
 *
 * <p>前者的每一句都是自动回复的行为边界（不替用户答应、宁可不回、发消息必须截图确认），
 * 后者的预算是模型能记住多少用户的唯一旋钮（350000/100000、实体 12000、知识 6 段 × 300 字）。
 * 少一句铁律就会多一次乱回，少一段预算就会「忘了用户是谁」。
 */
public class AutoReplyServicePromptStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/AutoReplyService.java";

    private static final String SIG_PROMPT = "    private static String buildAutoReplyPrompt(Context ctx, AppDatabase db, AppSettings settings) {";

    private static final String SIG_MEM = "    private static void injectLongTermMemoryImpl(StringBuilder sb, AppDatabase db, AppSettings settings) {";

    private static final String[] PROMPT_HELPERS = {
            "    private static void appendAutoReplyRole(StringBuilder sb) {",
            "    private static void appendAutoReplyWorkSteps(StringBuilder sb) {",
            "    private static void appendAutoReplyTypingGuide(StringBuilder sb) {",
            "    private static void appendAutoReplyFrugality(StringBuilder sb) {",
            "    private static void appendAutoReplyIronRules(StringBuilder sb) {",
    };

    private static final String[] MEM_HELPERS = {
            "    private static void appendMemoryStores(StringBuilder sb, AppDatabase db, AppSettings settings) {",
            "    private static void appendEntityMemory(StringBuilder sb, AppDatabase db, AppSettings settings) {",
            "    private static void appendKnowledgeExcerpts(StringBuilder sb, AppDatabase db) {",
    };

    private static final String[] PROMPT_MAIN = {
            "StringBuilder sb = new StringBuilder();",
            "appendAutoReplyRole(sb);",
            "appendAutoReplyWorkSteps(sb);",
            "appendAutoReplyTypingGuide(sb);",
            "appendAutoReplyFrugality(sb);",
            "appendAutoReplyIronRules(sb);",
            "injectLongTermMemory(sb, db, settings);",
            "sb.append(AutoReplyPrompts.currentTimeNote());",
            "return sb.toString();",
    };

    private static final String[] MEM_MAIN = {
            "if (!settings.memoryEnabled) return;",
            "try {",
            "appendMemoryStores(sb, db, settings);",
            "appendEntityMemory(sb, db, settings);",
            "appendKnowledgeExcerpts(sb, db);",
            "} catch (Throwable t) {",
            "android.util.Log.w(TAG, AutoReplyLog.injectMemoryFailed(t));",
            "}",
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
        fail("AutoReplyService.java not found from " + new File("").getAbsolutePath());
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
    public void promptMainOnlyChainsFiveSections() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG_PROMPT));
        assertTrue("buildAutoReplyPrompt must stay small (was 66 lines): " + b.size(), b.size() <= 16);
        assertEquals("prompt main statement list changed", Arrays.asList(PROMPT_MAIN), statements(b));
    }

    @Test
    public void promptMainNoLongerCarriesRules() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG_PROMPT)));
        assertFalse("main must not inline the role", all.contains("[Who you are right now]"));
        assertFalse("main must not inline work steps", all.contains("[How to work]"));
        assertFalse("main must not inline typing guide", all.contains("[How to type and send]"));
        assertFalse("main must not inline iron rules", all.contains("[Iron rules]"));
    }

    @Test
    public void promptHelpersFollowTheMainMethodInSectionOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG_PROMPT);
        for (String sig : PROMPT_HELPERS) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous section: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void roleSectionKeepsTimelineAndScope() {
        String b = bodyText(PROMPT_HELPERS[0]);
        assertTrue(b.contains("sb.append(AiClient.timeLineForPrompt());"));
        assertTrue(b.contains("sb.append(AutoReplyPrompts.roleBlock());"));
        String copy = AutoReplyPrompts.roleBlock();
        assertTrue(copy.contains("**running automatically in the background**"));
        assertTrue(copy.contains("The only reason you were woken up: **a new 微信 message arrived**.\n\n"));
        assertTrue(copy.contains("then **decide for yourself** whether to reply and what to say"));
    }

    @Test
    public void workStepsKeepSixStepsAndSearchMemoryRule() {
        String b = bodyText(PROMPT_HELPERS[1]);
        assertTrue(b.contains("sb.append(AutoReplyPrompts.workStepsBlock());"));
        String copy = AutoReplyPrompts.workStepsBlock();
        assertTrue(copy.contains("1. Open 微信 first: open_app (微信)."));
        assertTrue(copy.contains("**After you understand the message and before you reply, call search_memory first**"));
        assertTrue(copy.contains("☠️ Do not skip this step"));
        assertTrue(copy.contains("- Uncertain or sensitive (money, promises, meeting plans, privacy, arguments)"));
        assertTrue(copy.contains("6. When everything that needs handling is handled"));
    }

    @Test
    public void typingGuideKeepsSendButtonAndScreenshotProof() {
        String b = bodyText(PROMPT_HELPERS[2]);
        assertTrue(b.contains("sb.append(AutoReplyPrompts.typingGuideBlock());"));
        String copy = AutoReplyPrompts.typingGuideBlock();
        assertTrue(copy.contains("**Sending: after typing, tap the on-screen 发送 (Send) button**"));
        assertTrue(copy.contains("**Verified on a real device**: on 2026-10-07"));
        assertTrue(copy.contains("A message counts as sent only when you see it in the screenshot"));
    }

    @Test
    public void frugalityAndIronRulesKeepLimits() {
        String fr = bodyText(PROMPT_HELPERS[3]);
        assertTrue(fr.contains("sb.append(AutoReplyPrompts.frugalityBlock());"));
        String frCopy = AutoReplyPrompts.frugalityBlock();
        assertTrue(frCopy.contains("**Never repeat the same action more than 3 times**"));
        assertTrue(frCopy.contains("One wake-up should take **10 steps or fewer**"));
        String ir = bodyText(PROMPT_HELPERS[4]);
        assertTrue(ir.contains("sb.append(AutoReplyPrompts.ironRulesBlock());"));
        String irCopy = AutoReplyPrompts.ironRulesBlock();
        assertTrue(irCopy.contains("**Missing one reply is fine; one wrong reply is serious.**"));
        assertTrue(irCopy.contains("but **never make promises for the user**"));
        assertTrue(irCopy.contains("☠️ Always speak **in Chinese**"));
    }

    @Test
    public void memoryMainOnlyGuardsAndFallsBack() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG_MEM));
        assertTrue("injectLongTermMemoryImpl must stay small (was 77 lines): " + b.size(), b.size() <= 12);
        assertEquals("memory main statement list changed", Arrays.asList(MEM_MAIN), statements(b));
    }

    @Test
    public void memoryHelpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG_MEM);
        for (String sig : MEM_HELPERS) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void storesKeepBothDefaultBudgets() {
        String b = bodyText(MEM_HELPERS[0]);
        assertTrue(b.contains("int ltBudget = settings.memoryStoreBudgetTokens > 0 ? settings.memoryStoreBudgetTokens : 350000;"));
        assertTrue(b.contains("String dims = java.util.Arrays.toString(MemoryDim.USER_DIMS).replace(\"[\", \"\").replace(\"]\", \"\");"));
        assertTrue(b.contains("appendStore(sb, db, \"memory\", AutoReplyPrompts.longTermTitle(dims),"));
        assertTrue(b.contains("appendStore(sb, db, \"self\", AutoReplyPrompts.selfTitle(),"));
        assertTrue(b.contains("settings.selfStoreBudgetTokens > 0 ? settings.selfStoreBudgetTokens : 100000);"));
    }

    @Test
    public void entityMemoryKeepsCapAndLog() {
        String b = bodyText(MEM_HELPERS[1]);
        assertTrue(b.contains("if (settings.entityEnabled) {"));
        assertTrue(b.contains("List<AppDatabase.EntityItem> entities = db.listEntities(80);"));
        assertTrue(b.contains("if (used + t > 12000 && used > 0) break;"));
        assertTrue(b.contains("String attrs = (e.attributes != null && !e.attributes.isEmpty()"));
        assertTrue(b.contains("android.util.Log.w(TAG, AutoReplyLog.injectEntityFailed(t));"));
    }

    @Test
    public void knowledgeExcerptsKeepSixByThreeHundred() {
        String b = bodyText(MEM_HELPERS[2]);
        assertTrue(b.contains("int total = db.countKnowledge();"));
        assertTrue(b.contains("List<AppDatabase.KnowledgeItem> docs = db.listKnowledgeChunks(6);"));
        assertTrue(b.contains("if (txt.length() > 300) txt = txt.substring(0, 300) + \"…\";"));
        assertTrue(b.contains("android.util.Log.w(TAG, AutoReplyLog.injectKnowledgeFailed(t));"));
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
        fail("AutoReplyService.java not found");
    }
}