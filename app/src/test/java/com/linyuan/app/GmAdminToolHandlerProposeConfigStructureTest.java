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
 * 锁住第 303 轮对 GmAdminToolHandler.handleProposeMemberConfig 的拆分：原来 61 行的循环里同时做「拆行、
 * 找成员、解析字段、查服务商、拼 JSON」，现在一行变更由 `buildMemberChange` 造，服务商查询单独一个方法。
 *
 * <p>提案语义：一行「专家名|字段|新值」；字段只认 provider/model/think/active；provider 必须能在服务商表里
 * 按名字找到（换成 baseUrl|apiKey），active 归一成 1/0；任何一行解析失败只进 bad 不阻断其他行；一条都不成时
 * 返回 success:false 并列出问题行；成则写提案并把「谁改了什么」与未处理项一起回报。
 */
public class GmAdminToolHandlerProposeConfigStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmAdminToolTailHandler.java";

    private static final String SIG =
            "   String handleProposeMemberConfig(long roomId, JSONObject args) throws Exception {";

    private static final String SIG_BUILD =
            "   private MemberChange buildMemberChange(String line, List<AppDatabase.GmMember> members, List<String> bad) throws Exception {";

    private static final String SIG_PROVIDER = "   private String lookupProviderValue(String pname, List<String> bad) {";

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

    private static String bodyText(String sig) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void mainStaysSmallAndKeepsTheFlow() {
        String b = bodyText(SIG);
        int lines = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)).size();
        assertTrue("handleProposeMemberConfig must stay small (was 61 lines): " + lines, lines <= 30);
        String compact = String.join("\n", b.trim().split("\\s*\n\\s*"));
        String[] order = {
                "MemberChange ch = buildMemberChange(line, members, bad);",
                "if (ch == null) {",
                "arr.put(ch.json);",
                "human.add(ch.human);",
                "if (arr.length() == 0) {",
                "this.h.db().insertGmAdminProposal(roomId, \"member_config\", arr.toString(),",
                "GmAdminActionText.configOk(GmText.joinNames(human, 20))",
                "msg.append(GmAdminActionText.configSkipped(GmText.joinNames(bad, 10)))",
                "return msg.toString();",
        };
        int prev = -1;
        for (String step : order) {
            int at = compact.indexOf(step);
            assertTrue("step missing: " + step, at >= 0);
            assertTrue("step out of order: " + step, at > prev);
            prev = at;
        }
    }

    @Test
    public void mainNoLongerParsesFields() {
        String all = bodyText(SIG);
        assertFalse("main must not split fields", all.contains("parts["));
        assertFalse("main must not build proposal json", all.contains("o.put("));
        assertFalse("main must not map providers", all.contains("listGmProviders()"));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_BUILD, SIG_PROVIDER}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void changeKeepsFieldRules() {
        String b = bodyText(SIG_BUILD);
        assertTrue(b.contains("if (parts.length < 3) {"));
        assertTrue(b.contains("bad.add(s);"));
        assertTrue(b.contains("if (hit == null) {"));
        assertTrue(b.contains("bad.add(nm);"));
        assertTrue(b.contains("if (\"provider\".equals(field)) {"));
        assertTrue(b.contains("String found = lookupProviderValue(val, bad);"));
        assertTrue(b.contains("} else if (\"model\".equals(field)) {"));
        assertTrue(b.contains("} else if (\"think\".equals(field)) {"));
        assertTrue(b.contains("} else if (\"active\".equals(field)) {"));
        assertTrue(b.contains("value = GmAdminActionText.activeValue(val);"));
        assertTrue(b.contains("bad.add(GmAdminActionText.unknownField(s));"));
        assertTrue(b.contains("GmAdminActionText.changeSummary(hit.name, label, val)"));
    }

    @Test
    public void providerLookupKeepsNameAndPayload() {
        String b = bodyText(SIG_PROVIDER);
        assertTrue(b.contains("for (AppDatabase.GmProvider p : this.h.db().listGmProviders()) {"));
        assertTrue(b.contains("if (p.name != null && p.name.equals(pname)) {"));
        assertTrue(b.contains("found = p.baseUrl + \"|\" + (p.apiKey == null ? \"\" : p.apiKey);"));
        assertTrue(b.contains("bad.add(GmAdminActionText.providerMissing(pname));"));
        assertTrue(b.contains("return found;"));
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