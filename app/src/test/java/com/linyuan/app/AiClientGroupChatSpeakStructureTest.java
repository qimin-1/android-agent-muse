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
 * 锁住第 284 / 290 轮对 AiClient.groupChatSpeak 的拆分：先拆出请求体、工具清单、用量累加，再把整个发言循环
 * 搬进 `runSpeakLoop`，限流参数搬进 `buildSpeakGuardParams`；现在 groupChatSpeak 只做「归一配置 → 建消息 →
 * 起循环」。
 *
 * <p>群聊一次发言就是一次带工具的流式请求：每一轮都必须先看 stopFlag/repeatAbort、先关掉「本轮不支持工具」
 * 标记、再按「有目标预算才给求助 / 有搜索器才给网页 / 有人可拉才给点名」挂工具；两个降级重试（去掉 usage、
 * 去掉 tools）必须 `iter--` 后 continue，绝不能把这一轮算进 maxIter；用量必须逐轮累加（含 prompt 非零才更新
 * lastPromptTokens、生成耗时只在有首末 token 时累加）。
 */
public class AiClientGroupChatSpeakStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ai/AiClient.java";

    /** r632 起请求构建/用量累加搬到 GmSpeakSupport。 */
    private static final String REL_SUPPORT = "src/main/java/com/linyuan/app/ai/GmSpeakSupport.java";

    private static final String SIG = "            long memStoreUsedTok) throws Exception {";

    private static final String SIG_GUARD = "    private static RepeatGuard.Params buildSpeakGuardParams(SpeakLimits lim) {";

    private static final String SIG_LOOP = "    private static GmSpeakResult runSpeakLoop(String endpoint, String apiKey, String model, String base,";

    private static final String SIG_BODY = "    static JSONObject prepareSpeakBody(String model, JSONArray messages, int maxOutputTokens,";

    private static final String SIG_TOOLSET = "    static boolean applySpeakToolset(JSONObject body, int goalBudgetTokens, String pullableNames,";

    private static final String SIG_USAGE = "    static void applySpeakUsage(AiClient.SpeakAccum acc, GmTurn turn) {";

    private static final String[] MAIN = {
            "final SpeakLimits lim = limits == null ? SpeakLimits.defaults() : limits;",
            "final RepeatGuard.Params guardParams = buildSpeakGuardParams(lim);",
            "String base = isBlank(baseUrl) ? \"https://dashscope.aliyuncs.com/compatible-mode/v1\" : baseUrl.trim();",
            "String endpoint = endpointFor(base, \"/chat/completions\");",
            "final String sysText = GmSpeakSupport.buildSpeakSystemText(",
            "memberName, memberRoleDesc, memberPrompt, langMode, canSearch,",
            "searchToolHandler != null, minorityPhase, pullableNames, lim.toolMaxIter,",
            "goalBudgetTokens, goalUsedTokens, ownContextTokens, toolMemUsedTok, memStoreUsedTok);",
            "JSONArray messages = GmSpeakSupport.buildSpeakMessages(sysText, roomContext);",
            "final SpeakToolState st = new SpeakToolState();",
            "final int maxIter = Math.max(1, Math.min(100, lim.toolMaxIter));",
            "final int fetchMax = 200;",
            "final RepeatGuard repeatGuard = new RepeatGuard(guardParams);",
            "final SpeakAccum acc = new SpeakAccum();",
            "return runSpeakLoop(endpoint, apiKey, model, base, thinkLevel, maxOutputTokens, messages,",
            "goalBudgetTokens, pullableNames, canSearch, searchToolHandler, listener, stopFlag,",
            "st, acc, maxIter, fetchMax, repeatGuard, sysText, roomContext);",
    };

    private static final String[] LOOP = {
            "for (int iter = 0; iter < maxIter; iter++) {",
            "if ((stopFlag != null && stopFlag.get()) || acc.repeatAbort.get()) break;",
            "acc.toolsUnsupportedThisIter = false;",
            "JSONObject body = GmSpeakSupport.prepareSpeakBody(model, messages, maxOutputTokens, base, thinkLevel, acc);",
            "boolean sendTools = GmSpeakSupport.applySpeakToolset(body, goalBudgetTokens, pullableNames,",
            "canSearch, searchToolHandler, acc);",
            "GmSpeakSupport.GmTurn turn = GmSpeakSupport.gmStreamTurn(endpoint, apiKey, body, acc.reasoningAll, repeatGuard,",
            "acc.repeatAbort, sendTools, acc.usageWanted, listener, stopFlag);",
            "if (turn.retryWithoutUsage) { acc.usageWanted = false; iter--; continue; }",
            "if (turn.retryWithoutTools) { acc.toolsUnsupportedThisIter = true; iter--; continue; }",
            "StringBuilder contentBuf = turn.content;",
            "ToolCallAssembler toolAcc = turn.tools;",
            "GmSpeakSupport.applySpeakUsage(acc, turn);",
            "if (negotiateSpeakReasoning(acc, body, contentBuf, toolAcc, thinkLevel,",
            "base, apiKey, model)) {",
            "continue;",
            "}",
            "if (sendTools && !toolAcc.isEmpty()) {",
            "if (runSpeakToolRound(acc, toolAcc, contentBuf, messages, st, searchToolHandler,",
            "pullableNames, listener, fetchMax, stopFlag)) {",
            "iter -= 1;",
            "}",
            "continue;",
            "}",
            "return GmSpeakSupport.buildSpeakResult(acc, st, contentBuf, sysText, roomContext, repeatGuard);",
            "}",
            "return GmSpeakSupport.buildEmptySpeakResult(acc, st, repeatGuard);",
    };

    private static List<String> cache;

    private static List<String> supportCache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        return cache = readFrom(REL, "AiClient.java");
    }

    private static synchronized List<String> supportLines() {
        if (supportCache != null) return supportCache;
        return supportCache = readFrom(REL_SUPPORT, "GmSpeakSupport.java");
    }

    private static List<String> readFrom(String rel, String name) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) return readLines(f);
            dir = dir.getParentFile();
        }
        fail(name + " not found from " + new File("").getAbsolutePath());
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

    private static String supportBodyText(String sig) {
        List<String> lines = supportLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void mainOnlyPreparesTheRun() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("groupChatSpeak must stay small (was 85 lines): " + b.size(), b.size() <= 36);
        assertEquals("speak setup statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerHoldsTheLoop() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not loop", all.contains("for (int iter"));
        assertFalse("main must not call applySpeakTools directly", all.contains("applySpeakTools("));
        assertFalse("main must not accumulate usage", all.contains("acc.accPromptTokens +="));
    }

    @Test
    public void loopKeepsIterationOrder() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG_LOOP));
        assertTrue("runSpeakLoop must stay under the 55-line bar: " + b.size(), b.size() <= 44);
        assertEquals("speak loop statement list changed", Arrays.asList(LOOP), statements(b));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        // AiClient：主方法 → 限流参数 → 发言循环；GmSpeakSupport：请求体 → 工具集 → 用量累加
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_GUARD, SIG_LOOP}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
        List<String> support = supportLines();
        int prevSupport = signatureAt(support, SIG_BODY);
        for (String sig : new String[]{SIG_TOOLSET, SIG_USAGE}) {
            int at = signatureAt(support, sig);
            assertTrue("support helper must follow the previous step: " + sig.trim(), at > prevSupport);
            prevSupport = at;
        }
    }

    @Test
    public void guardKeepsClampsAndWindow() {
        String b = bodyText(SIG_GUARD);
        assertTrue(b.contains("Math.max(500, Math.min(200000, lim.repeatMinChars)),"));
        assertTrue(b.contains("Math.max(100, Math.min(20000, lim.repeatLen)),"));
        assertTrue(b.contains("Math.max(2, Math.min(100, lim.repeatMax)));"));
        assertTrue(b.contains("guardParams.winChars = Math.max(guardParams.repLen * 3, Math.min(200000, lim.repeatWindow));"));
        assertTrue(b.contains("return guardParams;"));
    }

    @Test
    public void bodyKeepsUsageWantedAndReasoning() {
        String b = supportBodyText(SIG_BODY);
        assertTrue(b.contains("buildSpeakRequestBody(model, messages, maxOutputTokens, acc.usageWanted);"));
        assertTrue(b.contains("ReasoningNegotiator.applyReasoning(body, base, model, thinkLevel, acc.gcAttempt);"));
        assertTrue(b.contains("acc.gcStyle = gcApplied == null ? null : gcApplied.style;"));
        assertTrue(b.contains("acc.gcValueIndex = gcApplied == null ? 0 : gcApplied.valueIndex;"));
        assertTrue(b.contains("return body;"));
    }

    @Test
    public void toolsetKeepsAllThreeConditions() {
        String b = supportBodyText(SIG_TOOLSET);
        assertTrue(b.contains("boolean wantAskUser = goalBudgetTokens > 0;"));
        assertTrue(b.contains("boolean wantPull = pullableNames != null && !pullableNames.trim().isEmpty();"));
        assertTrue(b.contains("boolean wantWeb = canSearch && searchToolHandler != null;"));
        assertTrue(b.contains("return applySpeakTools(body, wantAskUser, wantWeb, wantPull, pullableNames,"));
        assertTrue(b.contains("acc.toolsUnsupportedThisIter);"));
    }

    @Test
    public void usageKeepsAccumulationRules() {
        String b = supportBodyText(SIG_USAGE);
        assertTrue(b.contains("if (turn.sawUsage) {"));
        assertTrue(b.contains("acc.sawUsage = true"));
        assertTrue(b.contains("}"));
        assertTrue(b.contains("if (turn.repeatTripped) {"));
        assertTrue(b.contains("acc.repeatTripped = true"));
        assertTrue(b.contains("}"));
        assertTrue(b.contains("acc.accPromptTokens += turn.promptTokens;"));
        assertTrue(b.contains("acc.accCompletionTokens += turn.completionTokens;"));
        assertTrue(b.contains("acc.accTotalTokens += turn.totalTokens;"));
        assertTrue(b.contains("if (turn.promptTokens > 0) {"));
        assertTrue(b.contains("acc.lastPromptTokens = turn.promptTokens"));
        assertTrue(b.contains("}"));
        assertTrue(b.contains("acc.accGenMs += (turn.lastTokenAt - turn.startedAt);"));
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