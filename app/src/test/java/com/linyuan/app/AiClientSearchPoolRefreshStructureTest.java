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
 * 锁住第 226 轮对 AiClient.refreshSearchPool 的拆分：原来 57 行里连做「清池与冷却 → 用户密钥去重 →
 * 内置补齐 → 来源日志 → 空池返回 → 默认 base 归一 → 逐行解析成 PoolKey → 加载日志」，现在主方法只
 * 按顺序调用五个 helper。
 *
 * <p>搜索密钥池决定联网搜索走哪个 Key：去重按「|」后的 Key、注释与空行跳过、用户有 Key 时内置只补缺、
 * 用户没有时打「使用内置池」、每行可带自己的 base 且要去尾斜杠、空池直接返回且不发加载日志。
 */
public class AiClientSearchPoolRefreshStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ai/AiWebSearch.java";

    private static final String SIG = "    public static void refreshSearchPool(AppSettings settings) {";

    private static final String SIG_USER =
            "    private static int appendUserSearchKeys(StringBuilder poolText, java.util.Set<String> seenKeys, String userRaw) {";

    private static final String SIG_BUILTIN =
            "    private static int appendBuiltinSearchKeys(StringBuilder poolText, java.util.Set<String> seenKeys) {";

    private static final String SIG_LOG = "    private static void logSearchPoolSources(int userCount, int added, int total) {";

    private static final String SIG_BASE = "    private static String defaultSearchBase(String configured) {";

    private static final String SIG_LOAD = "    private static void loadSearchPoolEntries(String raw, final String defBase) {";

    private static final String[] MAIN = {
            "searchPool.clear();",
            "if (settings == null) return;",
            "poolCooldownMs = Math.max(0, settings.searchPoolCooldownSec) * 1000L;",
            "StringBuilder poolText = new StringBuilder();",
            "java.util.Set<String> seenKeys = new java.util.HashSet<>();",
            "int userCount = appendUserSearchKeys(poolText, seenKeys, settings.searchKeyPool);",
            "int added = appendBuiltinSearchKeys(poolText, seenKeys);",
            "logSearchPoolSources(userCount, added, seenKeys.size());",
            "String raw = poolText.toString();",
            "if (raw.trim().isEmpty()) return;",
            "loadSearchPoolEntries(raw, defaultSearchBase(settings.searchBaseUrl));",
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
        fail("AiClient.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlySequencesFiveSteps() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("refreshSearchPool must stay small (was 57 lines): " + b.size(), b.size() <= 16);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerParsesOrLogs() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not split lines", all.contains("split(\"\\n\")"));
        assertFalse("main must not build PoolKey", all.contains("new PoolKey("));
        assertFalse("main must not log", all.contains("Log.i("));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_USER, SIG_BUILTIN, SIG_LOG, SIG_BASE, SIG_LOAD}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void userKeysDedupeByKeyAndSkipComments() {
        String b = bodyText(SIG_USER);
        assertTrue(b.contains("int before = seenKeys.size();"));
        assertTrue(b.contains("for (String line : userRaw.split(\"\\n\")) {"));
        assertTrue(b.contains("if (t.isEmpty() || t.startsWith(\"#\")) continue;"));
        assertTrue(b.contains("String key = t.contains(\"|\") ? t.substring(t.indexOf('|') + 1).trim() : t;"));
        assertTrue(b.contains("if (!key.isEmpty() && seenKeys.add(key)) {"));
        assertTrue(b.contains("if (poolText.length() > 0) poolText.append(\"\\n\");"));
        assertTrue(b.contains("return seenKeys.size() - before;"));
    }

    @Test
    public void builtinKeysOnlyFillTheGaps() {
        String b = bodyText(SIG_BUILTIN);
        assertTrue(b.contains("for (String builtin : AppSettings.BUILTIN_SEARCH_KEY_POOL) {"));
        assertTrue(b.contains("if (key.isEmpty() || !seenKeys.add(key)) continue;"));
        assertTrue(b.contains("added++;"));
        assertTrue(b.contains("return added;"));
    }

    @Test
    public void sourceLogKeepsBothBranches() {
        String b = bodyText(SIG_LOG);
        assertTrue(b.contains("if (userCount > 0) {"));
        assertTrue(b.contains("AiWebSearchText.poolSources(userCount, added, total)"));
        assertTrue(b.contains("AiWebSearchText.poolFallback(AppSettings.BUILTIN_SEARCH_KEY_POOL.length)"));
        assertTrue(b.contains("} else {"));
    }

    @Test
    public void defaultBaseFallsBackAndTrimsSlashes() {
        String b = bodyText(SIG_BASE);
        assertTrue(b.contains("AiClient.isBlank(configured) ? \"\" : configured.trim()"));
        assertTrue(b.contains("while (defBase.endsWith(\"/\")) defBase = defBase.substring(0, defBase.length() - 1);"));
        assertTrue(b.contains("return defBase;"));
    }

    @Test
    public void entriesKeepPerLineBaseAndFinalLog() {
        String b = bodyText(SIG_LOAD);
        assertTrue(b.contains("int bar = s.indexOf('|');"));
        assertTrue(b.contains("base = s.substring(0, bar).trim();"));
        assertTrue(b.contains("key = s.substring(bar + 1).trim();"));
        assertTrue(b.contains("if (!key.isEmpty()) searchPool.add(new PoolKey(base, key));"));
        assertTrue(b.contains("AiWebSearchText.poolLoaded(searchPool.size(), poolCooldownMs / 1000)"));
        assertTrue(b.contains("android.util.Log.i(\"VC_SEARCH\","));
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
        fail("AiClient.java not found");
    }
}