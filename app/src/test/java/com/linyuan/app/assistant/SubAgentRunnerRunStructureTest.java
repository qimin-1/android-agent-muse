package com.linyuan.app.assistant;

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
 * 锁住第 176 轮对 SubAgentRunner.run 的拆分：原来 105 行的「校验 → 建日志 → 跑第一轮 → 只查不写就
 * 撤工具重试 → 判碎碎念 → 收尾/返回 JSON → 异常兜底」现在压成 38 条语句的骨架，细节各归 8 个私有方法。
 *
 * <p>这条链路决定子智能体「派出去 → 拿回结论」的成败：任务没 trim、工具没带上、重试没撤工具、
 * 碎碎念被当结论、失败不回执，用户只会看到子智能体"装死"或谎报完成。所以这里逐段钉住语句与顺序。
 */
public class SubAgentRunnerRunStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/assistant/SubAgentRunner.java";

    private static final String[] MAIN_SIG = {
        "    public static String run(SubAgentHost act, SubAgentStore.Sub sub, String task, String caller,",
        "                             java.util.concurrent.atomic.AtomicBoolean stop) {",
    };

    private static final String[] MAIN = {
        "if (stop != null && stop.get()) return err(\"Stopped before it started\");",
        "if (sub == null) return err(\"No such sub-agent\");",
        "if (!sub.usable()) return err(\"Sub-agent \\\"\" + sub.name + \"\\\" is not set up yet (needs a provider + model)\");",
        "String t = task == null ? \"\" : task.trim();",
        "if (t.isEmpty()) return err(\"No task content given\");",
        "int ctxBudget = sub.ctxTokens > 0 ? sub.ctxTokens : DEFAULT_CTX_TOKENS;",
        "int digestCap = Math.max(4000, ctxBudget * 2);",
        "List<String> granted = sub.toolList();",
        "if (granted.isEmpty()) granted = SubAgentStore.subList(SubAgentStore.DEFAULT_TOOLS);",
        "long startAt = System.currentTimeMillis();",
        "SubAgentLog.Run log = startRunLog(sub, caller, t, granted, startAt);",
        "try {",
        "AppSettings s = act.buildAssistantSettings(sub.model, sub.baseUrl, sub.apiKey, sub.thinkLevel);",
        "String sys = buildSystemPrompt(sub, granted);",
        "AgentToolHandler handler = new AgentToolHandler(act);",
        "handler.digestCap = digestCap;",
        "AiClient.ChatResult r = firstPass(act, s, sys, t, granted, handler, stop);",
        "String out = r == null || r.content == null ? \"\" : r.content.trim();",
        "int toolCalls = countLines(r == null ? null : r.toolLog);",
        "appendToolNodes(log, handler, r);",
        "if (out.isEmpty()) {",
        "android.util.Log.w(\"VC_SUBAGENT\", SubAgentRunText.toolOnlyLog(sub.name,",
        "r == null ? null : String.valueOf(r.toolLog == null ? 0 : r.toolLog.length())));",
        "String digest = handler.digest();",
        "if (digest.isEmpty()) return digestEmptyFailure(act, sub, log, startAt);",
        "log.steps.add(node(\"DECIDE\", SubAgentRunText.judgeOnlyResearch(),",
        "SubAgentRunText.actionRetryWithoutTools(), SubAgentRunText.resultRetried(), \"\"));",
        "out = retryWithoutTools(s, sys, t, digest, stop);",
        "}",
        "if (out.isEmpty()) return noContentFailure(act, sub, log, startAt);",
        "boolean cut = r != null && r.truncated;",
        "out = recordOutcome(log, out, cut, toolCalls);",
        "finish(act, sub, log, startAt, out, cut);",
        "return successPayload(sub, out, cut);",
        "} catch (Throwable e) {",
        "return failurePayload(act, sub, log, startAt, e);",
        "}",
    };

    private static final String[] HELPERS = {
        "startRunLog", "firstPass", "retryWithoutTools", "digestEmptyFailure",
        "noContentFailure", "recordOutcome", "successPayload", "failurePayload",
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        return cache = readLines(sourceFile());
    }

    private static File sourceFile() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return f;
            File f2 = new File(dir, "app/" + REL);
            if (f2.isFile()) return f2;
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

    /** run 有三个重载：按「首行 + 第二行」精确定位 5 参那个。 */
    private static int signatureAt(List<String> lines, String[] sig) {
        int hit = -1;
        for (int i = 0; i + sig.length <= lines.size(); i++) {
            boolean same = true;
            for (int k = 0; k < sig.length; k++) {
                if (!lines.get(i + k).equals(sig[k])) {
                    same = false;
                    break;
                }
            }
            if (same) {
                if (hit >= 0) fail("signature appears more than once: " + sig[0].trim());
                hit = i;
            }
        }
        assertTrue("method not found: " + sig[0].trim(), hit >= 0);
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

    private static List<String> bodyOf(List<String> lines, String[] sig) {
        return bodyAt(lines, signatureAt(lines, sig));
    }

    private static int declIndex(List<String> lines, String name) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            if (t.startsWith("private static ") && t.contains(" " + name + "(")) {
                if (hit >= 0) fail("helper declared twice: " + name);
                hit = i;
            }
        }
        assertTrue("helper not found: " + name, hit >= 0);
        return hit;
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

    private static List<String> statements(List<String> body) {
        List<String> out = new ArrayList<String>();
        for (String l : body) if (!l.trim().isEmpty()) out.add(l.trim());
        return out;
    }

    private static void assertInOrder(List<String> body, String... needles) {
        int from = 0;
        for (String needle : needles) {
            int at = indexOfFrom(body, needle, from);
            assertTrue("missing or out of order: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void mainIsAShortSkeleton() {
        List<String> b = bodyOf(sourceLines(), MAIN_SIG);
        assertTrue("run must stay small (was 105 lines): " + b.size(), b.size() <= 48);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainKeepsItsBlankLineLayout() {
        List<String> b = bodyOf(sourceLines(), MAIN_SIG);
        List<Integer> blanks = new ArrayList<Integer>();
        for (int i = 0; i < b.size(); i++) if (b.get(i).trim().isEmpty()) blanks.add(i);
        assertEquals("分段空行的位置变了", Arrays.asList(5, 8, 11, 14, 24, 34, 36), blanks);
        assertEquals("主方法行数变了", 44, b.size());
    }

    @Test
    public void shortOverloadStillForwards() {
        List<String> lines = sourceLines();
        List<String> b = statements(bodyAt(lines, lines.indexOf(
                "    public static String run(SubAgentHost act, SubAgentStore.Sub sub, String task) {")));
        assertEquals("run(act, sub, task) 仍转调 4 参重载", 1, b.size());
        assertEquals("return run(act, sub, task, \"\");", b.get(0));
    }

    @Test
    public void everyHelperIsDeclaredOnceAndCalledOnce() {
        List<String> lines = sourceLines();
        for (String name : HELPERS) {
            declIndex(lines, name);
            int calls = 0;
            for (String l : lines) {
                String t = l.trim();
                if (t.contains(name + "(") && !t.startsWith("private ")) calls++;
            }
            assertEquals("call count for " + name, 1, calls);
        }
    }

    @Test
    public void helpersAreDeclaredInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, MAIN_SIG);
        for (String name : HELPERS) {
            int at = declIndex(lines, name);
            assertTrue(name + " must be declared after the previous step", at > prev);
            prev = at;
        }
    }

    @Test
    public void logOpensWithDecideAndObserve() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private static SubAgentLog.Run startRunLog(SubAgentStore.Sub sub, String caller, String t,"});
        assertInOrder(b,
                "SubAgentLog.Run log = new SubAgentLog.Run();",
                "log.at = startAt;",
                "log.caller = caller == null ? \"\" : caller.trim();",
                "log.task = t;",
                "log.steps.add(node(\"DECIDE\", SubAgentRunText.judgeReceived(),",
                "String toolNames = SubAgentToolCatalog.toolsText(granted);",
                "if (!toolNames.isEmpty()) {",
                "log.steps.add(node(\"OBSERVE\",",
                "return log;");
    }

    @Test
    public void firstPassWiresAWholeToolRound() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private static AiClient.ChatResult firstPass(SubAgentHost act, AppSettings s, String sys, String t,"});
        assertInOrder(b,
                "return AiClient.chatWithToolsStream(",
                "s, sys, new ArrayList<AppDatabase.MessageItem>(), t,",
                "buildTools(act, granted), handler, maxIters(act.context()), null, stop, null);");
    }

    @Test
    public void retryPassDropsToolsAndSendsDigest() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private static String retryWithoutTools(AppSettings s, String sys, String t, String digest,"});
        assertInOrder(b,
                "String wrapTask = \"[Original task]\\n\" + t",
                "Do no further research. Write the task result now, based solely on the data above.",
                "AiClient.ChatResult r2 = AiClient.chatWithToolsStream(",
                "null, null, 1, null, stop, null);",
                "return r2 == null || r2.content == null ? \"\" : r2.content.trim();");
    }

    @Test
    public void emptyDigestIsTerminalFailure() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private static String digestEmptyFailure(SubAgentHost act, SubAgentStore.Sub sub,"});
        assertInOrder(b,
                "log.outcome = \"fail\";",
                "log.summary = SubAgentRunText.summaryNoConclusion();",
                "log.steps.add(node(\"EXCEPTION\", SubAgentRunText.judgeNoMoreResearch(),",
                "finish(act, sub, log, startAt, \"\" , false);",
                "return err(\"Sub-agent");
    }

    @Test
    public void emptyContentIsTerminalFailure() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private static String noContentFailure(SubAgentHost act, SubAgentStore.Sub sub,"});
        assertInOrder(b,
                "log.outcome = \"fail\";",
                "log.summary = SubAgentRunText.summaryNoContent();",
                "log.steps.add(node(\"EXCEPTION\", SubAgentRunText.judgeNoBodyTwice(),",
                "finish(act, sub, log, startAt, \"\", false);",
                "return err(\"Sub-agent");
    }

    @Test
    public void outcomeMarksNarrationAndToolUse() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private static String recordOutcome(SubAgentLog.Run log, String out, boolean cut, int toolCalls) {"});
        assertInOrder(b,
                "boolean narr = looksLikeNarration(out);",
                "log.steps.add(node(narr ? \"EXCEPTION\" : \"OUTPUT\",",
                "log.outcome = (cut || narr) ? \"part\" : \"ok\";",
                "if (narr) {",
                "log.lesson = SubAgentRunText.lessonNarration();",
                "out = SubAgentRunText.narrationPrefix() + out;",
                "log.summary = brief(out, 160);",
                "if (!narr && toolCalls == 0) {",
                "return out;");
    }

    @Test
    public void successPayloadKeepsJsonShape() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private static String successPayload(SubAgentStore.Sub sub, String out, boolean cut) throws Exception {"});
        assertInOrder(b,
                "JSONObject o = new JSONObject();",
                "o.put(\"success\", true);",
                "o.put(\"agent\", sub.name);",
                "o.put(\"content\", out);",
                "if (cut) o.put(\"truncated\", true);",
                "return o.toString();");
    }

    @Test
    public void failurePayloadReportsThrowable() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private static String failurePayload(SubAgentHost act, SubAgentStore.Sub sub, SubAgentLog.Run log,"});
        assertInOrder(b,
                "String m = e.getMessage();",
                "log.outcome = \"fail\";",
                "log.summary = SubAgentRunText.summaryError(brief(m, 100));",
                "log.steps.add(node(\"EXCEPTION\", SubAgentRunText.judgeUpstreamError(),",
                "finish(act, sub, log, startAt, \"\", false);",
                "return err(\"Sub-agent");
    }

    @Test
    public void noBareBlockScope() {
        for (String l : bodyOf(sourceLines(), MAIN_SIG)) {
            assertFalse("bare block scope is back", l.trim().equals("{"));
        }
    }

    @Test
    public void fileStaysLfOnly() {
        try {
            String text = new String(Files.readAllBytes(sourceFile().toPath()), StandardCharsets.UTF_8);
            assertFalse("SubAgentRunner.java must stay LF-only", text.indexOf('\r') >= 0);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void methodBodiesSitAtTheirBraceDepth() {
        List<String> lines = sourceLines();
        List<Integer> bad = indentOffenders(lines, signatureAt(lines, MAIN_SIG));
        assertTrue("run: " + bad, bad.isEmpty());
        for (String name : HELPERS) {
            bad = indentOffenders(lines, declIndex(lines, name));
            assertTrue(name + ": " + bad, bad.isEmpty());
        }
    }

    /** 4 空格一档，子块 = 语句首行 + 4，收块行 = 开块行；跨行续写不查缩进。 */
    private static List<Integer> indentOffenders(List<String> lines, int decl) {
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        List<Integer> child = new ArrayList<Integer>();
        List<Integer> opener = new ArrayList<Integer>();
        child.add(8);
        opener.add(4);
        String prev = "";
        int stmtInd = 4;
        List<Integer> bad = new ArrayList<Integer>();
        for (int i = open + 1; i < lines.size(); i++) {
            String l = lines.get(i);
            String t = l.trim();
            int ind = 0;
            while (ind < l.length() && l.charAt(ind) == ' ') ind++;
            if (t.isEmpty()) continue;
            if (t.startsWith("//") || t.startsWith("/*") || t.startsWith("*")) continue;
            boolean cont = isContinuation(prev, t);
            if (!cont) stmtInd = ind;
            int lead = 0;
            while (lead < t.length() && t.charAt(lead) == '}') lead++;
            int expect = lead > 0 ? opener.get(opener.size() - 1) : child.get(child.size() - 1);
            if (!cont && ind != expect) bad.add(i + 1);
            if (lead > 0 && child.size() == 1) {
                if (ind != 4) bad.add(i + 1);
                return bad;
            }
            String body = t.substring(lead);
            for (int k = 0; k < Math.min(lead, child.size() - 1); k++) {
                child.remove(child.size() - 1);
                opener.remove(opener.size() - 1);
            }
            int net = count(body, '{') - count(body, '}');
            if (net > 0) {
                for (int k = 0; k < net; k++) {
                    child.add(stmtInd + 4);
                    opener.add(stmtInd);
                }
            } else if (net < 0) {
                for (int k = 0; k < Math.min(-net, child.size() - 1); k++) {
                    child.remove(child.size() - 1);
                    opener.remove(opener.size() - 1);
                }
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
