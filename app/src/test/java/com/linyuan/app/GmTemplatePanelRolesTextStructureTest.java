package com.linyuan.app;

import static org.junit.Assert.assertEquals;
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
 * 锁住第 307 轮对 GmTemplatePanel.templateRolesText 的拆分：原来 65 行是「手填角色串 / 内置开发角色串」两个
 * 大分支各自数阶段、拼名字，现在各成一个方法，主方法只剩一行三元判断。
 *
 * <p>摘要契约：手填串按逗号切、「名字@阶段」里的阶段 0/1/其他分别记前期/中期/收尾，名字用「 · 」连接；
 * 内置串按 __DEV_* 选库（personal/solo/mobile/pc/全部），flat 模板说「全部参与讨论」，其余按阶段进场。
 */
public class GmTemplatePanelRolesTextStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmTemplatePanel.java";

    private static final String SIG = "   private String templateRolesText(String[] tpl) {";

    private static final String SIG_TOKEN = "   private String summarizeTokenRoles(String[] tpl) {";

    private static final String SIG_DEV = "   private String summarizeDevRoles(String[] tpl) {";

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return cache = readLines(f);
            dir = dir.getParentFile();
        }
        fail("GmTemplatePanel.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyChoosesTheBranch() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("templateRolesText must stay tiny (was 65 lines): " + b.size(), b.size() <= 4);
        assertEquals(
                "templateRolesText statement list changed",
                Arrays.asList("return (tpl[3] == null || !tpl[3].startsWith(\"__DEV_\")) ? summarizeTokenRoles(tpl) : summarizeDevRoles(tpl);"),
                statements(b));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_TOKEN, SIG_DEV}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void tokenBranchKeepsPhaseParsing() {
        String b = bodyText(SIG_TOKEN);
        assertTrue(b.contains("String[] toks = tpl[3].split(\",\");"));
        assertTrue(b.contains("String tk = tok.trim();"));
        assertTrue(b.contains("int at = tk.indexOf('@');"));
        assertTrue(b.contains("ph = Integer.parseInt(tk.substring(at + 1).trim());"));
        assertTrue(b.contains("if (ph == 0) { ++core; } else if (ph == 1) { ++mid; } else { ++fin; }"));
        assertTrue(b.contains("if (names.length() > 0) { names.append(\" · \"); }"));
        assertTrue(b.contains("GmTemplateText.tokenRoles(toks.length, core, mid, fin, names.toString())"));
    }

    @Test
    public void devBranchKeepsLibrarySelection() {
        String b = bodyText(SIG_DEV);
        assertTrue(b.contains("\"__DEV_PERSONAL__\".equals(tpl[3]) ? DevRoleLibrary.personalRoles()"));
        assertTrue(b.contains(": \"__DEV_SOLO__\".equals(tpl[3]) ? DevRoleLibrary.soloRoles()"));
        assertTrue(b.contains(": \"__DEV_MOBILE__\".equals(tpl[3]) ? DevRoleLibrary.mobileRoles()"));
        assertTrue(b.contains(": \"__DEV_PC__\".equals(tpl[3]) ? DevRoleLibrary.pcRoles()"));
        assertTrue(b.contains("boolean flatTpl = \"__DEV_MOBILE__\".equals(tpl[3]) || \"__DEV_PC__\".equals(tpl[3])"));
        assertTrue(b.contains("ph = Integer.parseInt(dr[5]);"));
        assertTrue(b.contains("names.append(dr[0]);"));
        assertTrue(b.contains("GmTemplateText.devRolesFlat(devList.size(), names.toString())"));
        assertTrue(b.contains("GmTemplateText.devRolesStaged(devList.size(), core, mid, fin, names.toString())"));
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
        fail("GmTemplatePanel.java not found");
    }
}