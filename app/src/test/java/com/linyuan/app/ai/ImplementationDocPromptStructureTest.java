package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

/**
 * 锁住「实施方案文档」系统提示词（第 174 轮把 build 的 74 行按段落拆成 6 个拼装方法 +
 * 草案段方法，主方法只剩按顺序 append）。
 *
 * <p>这段文字直接决定群聊产出的方案文档长什么样：语言段没了会输出中文、硬规则少了会出现
 * 「大概 / 可以考虑」这类含糊话、转写正文标记丢了模型就不知道后面是对话原文。所以除了结构，
 * 这里还用 **SHA-256 把三组入参拼出来的全文逐字节冻住**（值取自拆分前的实现）。
 */
public class ImplementationDocPromptStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ai/ImplementationDocPrompt.java";
    private static final String SIG =
            "   public static String build(String timeLine, String roomTitle, String docRoleSpeech) {";

    private static final String[] BLOCK_SIGS = {
        "   private static String languageBlock() {",
        "   private static String distillerBlock() {",
        "   private static String typeBlock() {",
        "   private static String templateBlock(String roomTitle) {",
        "   private static String translationBlock() {",
        "   private static String hardRulesBlock() {",
        "   private static String draftBlock(String docRoleSpeech) {",
    };

    private static final String[] BLOCK_NAMES = {
        "languageBlock", "distillerBlock", "typeBlock", "templateBlock",
        "translationBlock", "hardRulesBlock", "draftBlock",
    };

    private static final String[] MAIN_BODY = {
        "StringBuilder sys = new StringBuilder();",
        "sys.append(timeLine);",
        "sys.append(languageBlock());",
        "sys.append(distillerBlock());",
        "sys.append(typeBlock());",
        "sys.append(templateBlock(roomTitle));",
        "sys.append(translationBlock());",
        "sys.append(hardRulesBlock());",
        "if (docRoleSpeech != null && !docRoleSpeech.trim().isEmpty()) {",
        "sys.append(draftBlock(docRoleSpeech));",
        "}",
        "sys.append(\"[Full discussion transcript]\\n\");",
        "return sys.toString();",
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return cache = readLines(f);
            File f2 = new File(dir, "app/" + REL);
            if (f2.isFile()) return cache = readLines(f2);
            dir = dir.getParentFile();
        }
        fail("ImplementationDocPrompt.java not found from " + new File("").getAbsolutePath());
        return new ArrayList<String>();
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

    private static List<String> bodyOf(List<String> lines, String sig) {
        int decl = indexOfSignature(lines, sig);
        assertTrue("method not found: " + sig.trim(), decl >= 0);
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(open + 1, j);
        }
        throw new AssertionError("unterminated method: " + sig.trim());
    }

    private static int indexOfSignature(List<String> lines, String sig) {
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(sig)) return i;
            if (sig.endsWith(",") && lines.get(i).startsWith(sig)
                    && lines.get(i).trim().endsWith(",")) {
                return i;
            }
        }
        return -1;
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

    private static int countCalls(List<String> lines, String needle) {
        int n = 0;
        for (String l : lines) {
            if (l.contains(needle) && !l.trim().startsWith("private ")) n++;
        }
        return n;
    }

    private static String sha256(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(s.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void buildOnlyAppendsBlocksInOrder() {
        List<String> b = bodyOf(sourceLines(), SIG);
        assertTrue("build must stay small (was 74 lines): " + b.size(), b.size() <= 16);
        List<String> st = new ArrayList<String>();
        for (String l : b) if (!l.trim().isEmpty()) st.add(l.trim());
        List<String> allowed = Arrays.asList(MAIN_BODY);
        for (String s : st) {
            assertTrue("unexpected statement in build: " + s, allowed.contains(s));
        }
        assertEquals("build statement count changed", 13, st.size());
    }

    @Test
    public void mainKeepsBlockOrder() {
        List<String> b = bodyOf(sourceLines(), SIG);
        int from = 0;
        for (String needle : MAIN_BODY) {
            int at = indexOfFrom(b, needle, from);
            assertTrue("statement missing or out of order: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void everyBlockIsDeclaredOnceWithOneCall() {
        List<String> lines = sourceLines();
        for (String name : BLOCK_NAMES) {
            int decl = 0;
            for (String l : lines) {
                if (l.trim().startsWith("private static ") && l.contains(" " + name + "(")) decl++;
            }
            assertEquals("declaration count for " + name, 1, decl);
            assertEquals("call count for " + name, 1, countCalls(lines, "sys.append(" + name + "("));
        }
    }

    @Test
    public void blocksAreDeclaredInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = indexOfSignature(lines, SIG);
        assertTrue("build not found", prev >= 0);
        for (String sig : BLOCK_SIGS) {
            int at = indexOfSignature(lines, sig);
            assertTrue("block not found after build: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    /**
     * 三组入参拼出来的全文与拆分前**逐字节相同**（哈希来自 74 行版本跑出来的基准）。
     */
    @Test
    public void frozenPromptHashes() {
        String a = ImplementationDocPrompt.build("TIME-LINE\n", "产品讨论", null);
        String b = ImplementationDocPrompt.build("T2\n", null, "  角色草案内容  \n");
        String c = ImplementationDocPrompt.build("", "Plan", "");
        assertEquals("A 的长度变了", 6292, a.length());
        assertEquals("A 的全文变了",
                "bda07642eefdd5679c1cfb758f87d27499e4230501a270c5f6cd8bfcb4def2b5", sha256(a));
        assertEquals("B 的长度变了", 6429, b.length());
        assertEquals("B 的全文变了",
                "9b9fc2b6bc23b3d1d9790064032c3d47115037ab94c541f1c47c11e4949f6590", sha256(b));
        assertEquals("C 的长度变了", 6282, c.length());
        assertEquals("C 的全文变了",
                "a1fded25131759fe40ef42ccd8bf684b8abc5ee4e439c6d1832134e79d187d97", sha256(c));
    }

    @Test
    public void outputStartsWithTimeLineAndEndsWithTranscriptMarker() {
        String out = ImplementationDocPrompt.build("HEAD\n", "标题", null);
        assertTrue("必须以时间行开头", out.startsWith("HEAD\n"));
        assertTrue("必须以转写正文标记结尾", out.endsWith("[Full discussion transcript]\n"));
    }

    @Test
    public void nullTitleFallsBackToPlan() {
        assertTrue("标题为空时用 Plan",
                ImplementationDocPrompt.build("", null, null).contains("# Plan · Delivery Plan\n"));
        assertTrue("标题存在时用它",
                ImplementationDocPrompt.build("", "我的方案", null).contains("# 我的方案 · Delivery Plan\n"));
    }

    @Test
    public void englishRuleComesFirst() {
        List<String> b = bodyOf(sourceLines(), BLOCK_SIGS[0]);
        assertTrue("语言段第一句就是英文要求",
                indexOfFrom(b, "【Output language: ENGLISH (most important — read this first)】", 0) == 1);
        assertTrue("语言段被 build 第一个挂上",
                bodyOf(sourceLines(), SIG).get(2).contains("sys.append(languageBlock());"));
    }

    @Test
    public void hardRulesKeepAllSevenItems() {
        List<String> b = bodyOf(sourceLines(), BLOCK_SIGS[5]);
        for (int i = 1; i <= 7; i++) {
            assertTrue("硬规则第 " + i + " 条丢了",
                    indexOfFrom(b, "sys.append(\"" + i + ". ", 0) >= 0);
        }
    }

    @Test
    public void draftIsTrimmedAndFenced() {
        List<String> b = bodyOf(sourceLines(), BLOCK_SIGS[6]);
        int fence = indexOfFrom(b, "[A draft summary already given by a role in the discussion", 0);
        int body = indexOfFrom(b, "sys.append(docRoleSpeech.trim()).append(\"\\n\\n\");", 0);
        assertTrue("草案要先给一行说明", fence >= 0);
        assertTrue("草案去掉首尾空白并空一行", body > fence);
    }

    @Test
    public void blocksReturnTheirOwnBuilder() {
        List<String> lines = sourceLines();
        int n = 0;
        for (String l : lines) {
            if (l.trim().equals("return sys.toString();")) n++;
        }
        assertEquals("7 个段落方法都用自己的 StringBuilder 返回", 8, n);   // 7 段 + build
    }

    @Test
    public void noBareBlockScope() {
        for (String l : bodyOf(sourceLines(), SIG)) {
            assertTrue("bare block scope is back: " + l, !l.trim().equals("{"));
        }
    }

    @Test
    public void methodBodiesSitAtTheirBraceDepth() {
        List<String> lines = sourceLines();
        List<String> names = new ArrayList<String>();
        names.add("build");
        names.addAll(Arrays.asList(BLOCK_NAMES));
        for (String name : names) {
            List<Integer> bad = indentOffenders(lines, name);
            assertTrue(name + " has lines not at their brace depth: " + bad, bad.isEmpty());
        }
    }

    /** 3 空格一档（ai/ 下这个文件），子块 = 开块行 + 3，收块行 = 开块行，续行不查。 */
    private static List<Integer> indentOffenders(List<String> lines, String name) {
        int decl = -1;
        for (int i = 0; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            if ((t.startsWith("private ") || t.startsWith("public ")) && t.contains(" " + name + "(")) {
                decl = i;
            }
        }
        assertTrue("method not found: " + name, decl >= 0);
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        List<Integer> child = new ArrayList<Integer>();
        List<Integer> opener = new ArrayList<Integer>();
        child.add(6);
        opener.add(3);
        String prev = "";
        List<Integer> bad = new ArrayList<Integer>();
        for (int i = open + 1; i < lines.size(); i++) {
            String l = lines.get(i);
            String t = l.trim();
            int ind = 0;
            while (ind < l.length() && l.charAt(ind) == ' ') ind++;
            if (t.isEmpty()) continue;
            if (t.startsWith("//") || t.startsWith("/*") || t.startsWith("*")) continue;
            boolean cont = isContinuation(prev, t);
            int lead = 0;
            while (lead < t.length() && t.charAt(lead) == '}') lead++;
            int expect = lead > 0 ? opener.get(opener.size() - 1) : child.get(child.size() - 1);
            if (!cont && ind != expect) bad.add(i + 1);
            if (lead > 0 && child.size() == 1) {
                if (ind != 3) bad.add(i + 1);
                return bad;
            }
            String body = t.substring(lead);
            int closes = lead + count(body, '}');
            int opens = count(body, '{');
            for (int k = 0; k < Math.min(closes, child.size() - 1); k++) {
                child.remove(child.size() - 1);
                opener.remove(opener.size() - 1);
            }
            for (int k = 0; k < opens; k++) {
                child.add(ind + 3);
                opener.add(ind);
            }
            prev = t;
        }
        return bad;
    }

    private static boolean isContinuation(String prev, String cur) {
        if (prev.endsWith("+") || prev.endsWith("?") || prev.endsWith(":")
                || prev.endsWith("&&") || prev.endsWith("||") || prev.endsWith("|")
                || prev.endsWith(",") || prev.endsWith("=") || prev.endsWith("(")) {
            return true;
        }
        return cur.startsWith("+") || cur.startsWith("?") || cur.startsWith(":")
                || cur.startsWith("&&") || cur.startsWith("||") || cur.startsWith("|")
                || cur.startsWith(".");
    }
}
