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
 * 锁住第 302 轮对 GmAdminToolHandler.handleReadRoleLibrary 的拆分：原来 66 行里同时做「按名字查一位」与
 * 「三段内置库清单」；三段循环只是库不同，各自成段方法，主方法只负责累加与收尾。
 *
 * <p>工具输出契约：传 name 时优先内置库（头像/定位/完整提示词），库里没有则回退本群成员（并说明非内置），
 * 再没有就给出可行动提示；不传 name 时按 keyword 过滤三段并计数，0 命中要提示换关键词；只有不传 keyword 且
 * 未要求提示词时才追加「全量清单 + 下一步」的收尾。
 */
public class GmAdminToolHandlerRoleLibraryStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmAdminToolHandler.java";

    private static final String SIG = "   private String handleReadRoleLibrary(long roomId, org.json.JSONObject args) {";

    private static final String SIG_ONE = "   private String describeSingleRole(long roomId, String one) {";

    private static final String SIG_DEV = "   private int appendDevRoleSection(StringBuilder sb, String kw, boolean withPrompt) {";

    private static final String SIG_EXPERT = "   private int appendExpertSection(StringBuilder sb, String kw, boolean withPrompt) {";

    private static final String SIG_PERSONA = "   private int appendPersonaSection(StringBuilder sb, String kw, boolean withPrompt) {";

    private static final String SIG_FOOT = "   private void appendRoleLibraryFooter(StringBuilder sb, int total, boolean withPrompt) {";

    private static final String[] MAIN = {
            "String kw = args.optString(\"keyword\", \"\").trim();",
            "String one = args.optString(\"name\", \"\").trim();",
            "boolean withPrompt = args.optBoolean(\"withPrompt\", false) || !one.isEmpty() || !kw.isEmpty();",
            "if (!one.isEmpty()) return describeSingleRole(roomId, one);",
            "StringBuilder sb = new StringBuilder();",
            "int total = appendDevRoleSection(sb, kw, withPrompt);",
            "total += appendExpertSection(sb, kw, withPrompt);",
            "total += appendPersonaSection(sb, kw, withPrompt);",
            "if (total == 0) {",
            "return GmAdminReadText.libraryEmpty(kw);",
            "}",
            "appendRoleLibraryFooter(sb, total, withPrompt);",
            "return sb.toString();",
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
        fail("GmAdminToolHandler.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyAccumulatesSections() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("handleReadRoleLibrary must stay small (was 66 lines): " + b.size(), b.size() <= 18);
        assertEquals("role library statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerLoopsLibraries() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not loop dev roles", all.contains("DevRoleLibrary.DEV_ROLES) {"));
        assertFalse("main must not loop experts", all.contains("ExpertLibrary.EXPERTS) {"));
        assertFalse("main must not loop personas", all.contains("PersonaLibrary.CELEBRITY_PERSONAS) {"));
        assertFalse("main must not build the footer", all.contains("下一步："));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_ONE, SIG_DEV, SIG_EXPERT, SIG_PERSONA, SIG_FOOT}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void singleRoleKeepsFallbackChain() {
        String b = bodyText(SIG_ONE);
        assertTrue(b.contains("String[] lib = this.h.lookupRoleInLibraries(one);"));
        assertTrue(b.contains("for (AppDatabase.GmMember m : this.h.db().listGmMembers(roomId)) {"));
        assertTrue(b.contains("GmAdminReadText.memberRole(one, m.roleDesc, m.prompt)"));
        assertTrue(b.contains("this.h.resolveLibraryPrompt(one, lib[2], lib[0]);"));
        assertTrue(b.contains("GmAdminReadText.roleDetail(one, lib[1], lib[0], prompt)"));
        assertTrue(b.contains("GmAdminReadText.roleNotFound(one)"));
    }

    @Test
    public void sectionsKeepHeadersAndPromptRules() {
        String dev = bodyText(SIG_DEV);
        assertTrue(dev.contains("GmAdminReadText.devHeader(DevRoleLibrary.DEV_ROLES.length)"));
        assertTrue(dev.contains("if (r == null || r.length < 3) continue;"));
        assertTrue(dev.contains("this.h.resolveLibraryPrompt(nm, \"@@ASSET:\" + (r.length > 3 ? r[3] : \"\"), desc)"));
        assertTrue(dev.contains("return n;"));
        String expert = bodyText(SIG_EXPERT);
        assertTrue(expert.contains("GmAdminReadText.expertHeader(ExpertLibrary.EXPERTS.length)"));
        assertTrue(expert.contains("GmAdminReadText.promptLine(e.length > 3 ? e[3] : \"\")"));
        String persona = bodyText(SIG_PERSONA);
        assertTrue(persona.contains("GmAdminReadText.personaHeader(PersonaLibrary.CELEBRITY_PERSONAS.length)"));
        assertTrue(persona.contains("\"@@ASSET:\" + (p.length > 3 ? p[3] : \"\")"));
        for (String s : new String[]{dev, expert, persona}) {
            assertTrue(s.contains("if (!kw.isEmpty() && !nm.contains(kw) && !desc.contains(kw)) continue;"));
        }
    }

    @Test
    public void footerKeepsNextSteps() {
        String b = bodyText(SIG_FOOT);
        assertTrue(b.contains("if (!withPrompt) {"));
        assertTrue(b.contains("GmAdminReadText.libraryFooter(total)"));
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
        fail("GmAdminToolHandler.java not found");
    }
}