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
 * 锁住第 320 轮对 MemoryConsolidatePrompt.build 的拆分：原来 70 行是一条超长拼接，把「已有记忆块 + 新对话 +
 * 增改并三种操作 + 禁止项 + 维度解释 + 归属判别 + 写法 + 实体卡 + 输出格式」全焊在一个 return 里。
 *
 * <p>提示词契约：已有记忆为空时写 (empty at the moment)，否则逐条换行；主体按「开场与素材 → 操作与禁止项 →
 * 用户 13 维解释 → 自己 10 维解释 → 归属判别 → 写法与实体卡 → 输出 JSON 格式」七段顺序拼接，字面量逐字不变。
 */
public class MemoryConsolidatePromptBuildStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ai/MemoryConsolidatePrompt.java";

    private static final String SIG = "   public static String build(List<String> existingLines, String conversationDump) {";

    private static final String SIG_MEM = "   private static String buildMemoryBlock(List<String> existingLines) {";

    private static final String SIG_HEADER = "   private static String buildHeader(String memBlock, String conversationDump) {";

    private static final String SIG_RULES = "   private static String buildRules() {";

    private static final String SIG_USER = "   private static String buildUserDims() {";

    private static final String SIG_SELF = "   private static String buildSelfDims() {";

    private static final String SIG_OWNER = "   private static String buildOwnership() {";

    private static final String SIG_WRITE = "   private static String buildWritingAndEntities() {";

    private static final String SIG_OUT = "   private static String buildOutputFormat() {";

    private static final String[] MAIN = {
            "String memBlock = buildMemoryBlock(existingLines);",
            "return buildHeader(memBlock, conversationDump)",
            "+ buildRules()",
            "+ buildUserDims()",
            "+ buildSelfDims()",
            "+ buildOwnership()",
            "+ buildWritingAndEntities()",
            "+ buildOutputFormat();",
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
        fail("MemoryConsolidatePrompt.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyJoinsTheSections() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("build must stay tiny (was 70 lines): " + b.size(), b.size() <= 12);
        assertEquals("prompt section order changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerHoldsPromptText() {
        String all = bodyText(SIG);
        assertFalse("main must not hold long literals", all.contains("The existing long-term memory"));
        assertFalse("main must not mention dimensions", all.contains("Memory dimensions"));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_MEM, SIG_HEADER, SIG_RULES, SIG_USER, SIG_SELF, SIG_OWNER,
                SIG_WRITE, SIG_OUT}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void memoryBlockKeepsEmptyFallback() {
        String b = bodyText(SIG_MEM);
        assertTrue(b.contains("StringBuilder memBlock = new StringBuilder();"));
        assertTrue(b.contains("if (existingLines == null || existingLines.isEmpty()) {"));
        assertTrue(b.contains("memBlock.append(\"(empty at the moment)\");"));
        assertTrue(b.contains("for (String line : existingLines) memBlock.append(line).append(\"\\n\");"));
        assertTrue(b.contains("return memBlock.toString();"));
    }

    @Test
    public void headerKeepsSources() {
        String b = bodyText(SIG_HEADER);
        assertTrue(b.contains("You are the keeper of the long-term memory."));
        assertTrue(b.contains("【The existing long-term memory, in full - this is your only ground truth】"));
        assertTrue(b.contains("+ memBlock + \"\\n\""));
        assertTrue(b.contains("【The new conversation to be filed】"));
        assertTrue(b.contains("+ conversationDump + \"\\n\\n\""));
        assertTrue(b.contains("Three operations are open to you:"));
    }

    @Test
    public void rulesKeepForbidsAndMergeAdvice() {
        String b = bodyText(SIG_RULES);
        assertTrue(b.contains("What you may not do:"));
        assertTrue(b.contains("Never delete a memory."));
        assertTrue(b.contains("Never invent anything."));
        assertTrue(b.contains("Never store the one-off"));
        assertTrue(b.contains("Same meaning, close in time"));
        assertTrue(b.contains("lean towards a new entry"));
        assertTrue(b.contains("When you cannot tell, start a new entry."));
    }

    @Test
    public void dimensionSectionsKeepBothClasses() {
        String u = bodyText(SIG_USER);
        assertTrue(u.contains("Memory dimensions:"));
        assertTrue(u.contains("About the user (13 kinds): "));
        assertTrue(u.contains("java.util.Arrays.toString(MemoryDim.USER_DIMS)"));
        assertTrue(u.contains("称呼 = what to call him"));
        assertTrue(u.contains("笔记 = conclusions you wrote down on his behalf"));
        String s = bodyText(SIG_SELF);
        String bs = "\\";
        String q = "\"";
        assertTrue(s.contains("About **yourself** (10 kinds, store is " + bs + q + "self" + bs + q + "): "));
        assertTrue(s.contains("java.util.Arrays.toString(MemoryDim.SELF_DIMS)"));
        assertTrue(s.contains("Everything in this class is written in the first person (I / me / my)"));
        assertTrue(s.contains("存在 = your thinking about " + bs + q + "what I am" + bs + q));
    }

    @Test
    public void ownershipAndWritingKeepRules() {
        String o = bodyText(SIG_OWNER);
        assertTrue(o.contains("How to tell whose entry it is (important - do not mix them up)"));
        assertTrue(o.contains("About the **user** → store=memory."));
        assertTrue(o.contains("About **yourself** → store=self."));
        assertTrue(o.contains("The test is the **subject**, not the topic."));
        assertTrue(o.contains("When both are present, split them into two entries; never blend them into one."));
        String w = bodyText(SIG_WRITE);
        assertTrue(w.contains("How to write them:"));
        assertTrue(w.contains("Write in English (it saves tokens)."));
        assertTrue(w.contains("Poetry, set phrases, classical lines and allusions stay in Chinese as they are"));
        assertTrue(w.contains("the \\\"things\\\" the conversation mentions as entity cards"));
        assertTrue(w.contains("人物、地点、项目、任务、技术、结论、失败经验"));
        assertTrue(w.contains("**Failures are especially worth keeping**"));
    }

    @Test
    public void outputKeepsJsonShape() {
        String b = bodyText(SIG_OUT);
        String bs = "\\";
        String q = "\"";
        assertTrue(b.contains("Output (return JSON only, nothing else):"));
        assertTrue(b.contains(bs + q + "ops" + bs + q + ":["));
        assertTrue(b.contains(bs + q + "op" + bs + q + ":" + bs + q + "add" + bs + q));
        assertTrue(b.contains(bs + q + "op" + bs + q + ":" + bs + q + "update" + bs + q));
        assertTrue(b.contains(bs + q + "op" + bs + q + ":" + bs + q + "merge" + bs + q));
        assertTrue(b.contains(bs + q + "entities" + bs + q + ":["));
        assertTrue(b.contains("store is either memory (about the user) or self (about you)."));
        assertTrue(b.contains("If there is nothing to file, return {" + bs + q + "ops" + bs + q + ":[]," + bs + q + "entities" + bs + q + ":[]}"));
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
        fail("MemoryConsolidatePrompt.java not found");
    }
}