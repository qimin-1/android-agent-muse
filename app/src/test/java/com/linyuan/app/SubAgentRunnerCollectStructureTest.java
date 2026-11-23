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
 * 锁住第 292 轮对 SubAgentRunner.Collect.collect 的拆分：原来 68 行里同时做「取参数摘要、记一行调用摘要、
 * 再按工具类型把结果截断写进 digest」，现在 collect 只做「守卫 → 取参数 → 记账 → 写 digest」。
 *
 * <p>这是子 Agent 每次工具调用后的汇总入口：空结果直接丢；失败以 `"success":false` 判定，失败要 failed++ 且
 * 摘要行加「没做成：」前缀，失败后不再写 digest；成功则按 web_search（每条标题/日期/URL/600 字摘要）、
 * fetch_url（3000 字）、browser_read（text 或 content，3000 字）、其它（message 或 text，1500 字）四支处理。
 */
public class SubAgentRunnerCollectStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/assistant/SubAgentRunner.java";

    private static final String SIG = "        private void collect(String name, JSONObject args, String result) {";

    private static final String SIG_ARG = "        private String firstArgBrief(JSONObject args) {";

    private static final String SIG_RECORD =
            "        private boolean recordCall(String name, String result, String argText) {";

    private static final String SIG_DIGEST =
            "        private void appendDigest(String name, JSONObject args, String result) {";

    private static final String[] MAIN = {
            "if (result == null || result.isEmpty()) return;",
            "String argText = firstArgBrief(args);",
            "boolean ok = recordCall(name, result, argText);",
            "if (!ok) return;",
            "appendDigest(name, args, result);",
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
        fail("SubAgentRunner.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyRecordsThenDigests() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("collect must stay small (was 68 lines): " + b.size(), b.size() <= 10);
        assertEquals("collect statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerParsesOrAppends() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not parse JSON", all.contains("new JSONObject("));
        assertFalse("main must not write digest", all.contains("digest.append("));
        assertFalse("main must not touch counters", all.contains("failed++"));
        assertFalse("main must not build summary rows", all.contains("searched.add("));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_ARG, SIG_RECORD, SIG_DIGEST}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void firstArgKeepsFirstNonEmptyAndCap() {
        String b = bodyText(SIG_ARG);
        assertTrue(b.contains("String argText = \"\";"));
        assertTrue(b.contains("java.util.Iterator<String> it = args.keys();"));
        assertTrue(b.contains("String v = args.optString(k, \"\");"));
        assertTrue(b.contains("if (v != null && !v.trim().isEmpty()) {"));
        assertTrue(b.contains("argText = brief(v, 40);"));
        assertTrue(b.contains("break;"));
        assertTrue(b.contains("return argText;"));
    }

    @Test
    public void recordKeepsFailureRuleAndSummary() {
        String b = bodyText(SIG_RECORD);
        assertTrue(b.contains("boolean ok = !result.contains(\"\\\"success\\\":false\");"));
        assertTrue(b.contains("if (!ok) failed++;"));
        assertTrue(b.contains("searched.add((ok ? \"\" : SubAgentRunText.failedToolPrefix())"
                + " + SubAgentToolCatalog.toolLabel(name)"));
        assertTrue(b.contains("+ (argText.isEmpty() ? \"\" : \"（\" + argText + \"）\"));"));
        assertTrue(b.contains("return ok;"));
        assertFalse("recordCall must leave the early exit to collect", b.contains("if (!ok) return;"));
    }

    @Test
    public void digestKeepsFourBranchesAndCaps() {
        String b = bodyText(SIG_DIGEST);
        assertTrue(b.contains("if (\"web_search\".equals(name)) {"));
        assertTrue(b.contains("JSONArray arr = o.optJSONArray(\"results\");"));
        assertTrue(b.contains("if (sn.length() > 600) sn = sn.substring(0, 600) + \"…\";"));
        assertTrue(b.contains("digest.append(\"[Search: \").append(q).append(\"]\\n\");"));
        assertTrue(b.contains("} else if (\"fetch_url\".equals(name)) {"));
        assertTrue(b.contains("if (u.isEmpty() && args != null) u = args.optString(\"url\", \"\");"));
        assertTrue(b.contains("if (txt.length() > 3000) txt = txt.substring(0, 3000) + \"…\";"));
        assertTrue(b.contains("} else if (\"browser_read\".equals(name)) {"));
        assertTrue(b.contains("if (txt.isEmpty()) txt = o.optString(\"content\", \"\");"));
        assertTrue(b.contains("if (body.length() > 1500) body = body.substring(0, 1500) + \"…\";"));
        assertTrue(b.contains("digest.append(\"[\").append(SubAgentToolCatalog.toolLabel(name)).append(\"]\\n\")"));
        assertTrue(b.contains("} catch (Exception ignored) { }"));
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
        fail("SubAgentRunner.java not found");
    }
}