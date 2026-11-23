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
 * 锁住第 180 轮对 SubAgentRunner.dispatch 的拆分：原来 85 行的「校验 → 占位 → 起后台线程 →
 * 记结果 → 回执 JSON」现在压成 13 条语句的骨架，细节各归 5 个私有方法 + 1 个持有类。
 *
 * <p>派活是子智能体的入口：占位没做会导致同一子智能体同时跑两个活儿、延迟没等会导致提前动手、
 * 回执字段少一个主助手就汇报不出来。所以这里逐句钉住语句、顺序与关键分支。
 */
public class SubAgentRunnerDispatchStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/assistant/SubAgentRunner.java";

    private static final String[] MAIN_SIG = {
        "    public static String dispatch(final android.content.Context ctx, final SubAgentHost act,",
        "                           final SubAgentStore.Sub sub, final String task, final String caller,",
        "                           final int delayMinutes) {",
    };

    private static final String[] MAIN = {
        "if (sub == null) return err(\"No such sub-agent\");",
        "if (!sub.usable()) return err(\"Sub-agent \\\"\" + sub.name + \"\\\" is not set up yet (needs a provider + model)\");",
        "final String t = task == null ? \"\" : task.trim();",
        "if (t.isEmpty()) return err(\"No task content given\");",
        "final long delayMs = Math.max(0, Math.min(24 * 60, delayMinutes)) * 60_000L;",
        "final DispatchClaim claim = claimJob(sub, caller, t, delayMs);",
        "if (claim.error != null) return claim.error;",
        "final Job job = claim.job;",
        "final String thName = \"vc-sub-\" + (sub.name == null || sub.name.isEmpty() ? \"agent\" : sub.name);",
        "Thread th = new Thread(() -> runDispatchedJob(ctx, act, sub, t, caller, job), thName);",
        "th.setDaemon(true);",
        "th.start();",
        "return dispatchReceipt(sub, job, delayMs, delayMinutes);",
    };

    private static final String[] HELPERS = {
        "claimJob", "runDispatchedJob", "awaitStart", "recordJobOutcome", "dispatchReceipt",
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

    /** dispatch 有两个重载：按三行签名精确定位带 delayMinutes 的那个。 */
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

    private static int indexOfFrom(List<String> body, String needle, int from) {
        for (int i = from; i < body.size(); i++) {
            if (body.get(i).contains(needle)) return i;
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
        assertTrue("dispatch must stay small (was 85 lines): " + b.size(), b.size() <= 20);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainKeepsItsBlankLineLayout() {
        List<String> b = bodyOf(sourceLines(), MAIN_SIG);
        List<Integer> blanks = new ArrayList<Integer>();
        for (int i = 0; i < b.size(); i++) if (b.get(i).trim().isEmpty()) blanks.add(i);
        assertEquals("分段空行的位置变了", new ArrayList<Integer>(), blanks);
        assertEquals("主方法行数变了", 13, b.size());
    }

    @Test
    public void mainNoLongerCarriesTheThreadBody() {
        List<String> b = bodyOf(sourceLines(), MAIN_SIG);
        String joined = String.join("\n", b);
        assertFalse("后台线程体应搬进 runDispatchedJob", joined.contains("new Thread(() -> {"));
        assertFalse("占位表应搬进 claimJob", joined.contains("JOBS.put("));
        assertFalse("回执 JSON 应搬进 dispatchReceipt", joined.contains("\"status\", \"dispatched\""));
        assertFalse("延迟等待应搬进 awaitStart", joined.contains("Thread.sleep"));
    }

    @Test
    public void shortOverloadStillForwards() {
        List<String> lines = sourceLines();
        List<String> b = statements(bodyAt(lines, lines.indexOf(
                "    public static String dispatch(final android.content.Context ctx, final SubAgentHost act,")));
        assertEquals("dispatch(5 参) 仍转调 6 参重载", 1, b.size());
        assertEquals("return dispatch(ctx, act, sub, task, caller, 0);", b.get(0));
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
        int decl = 0;
        for (String l : lines) if (l.trim().startsWith("private static final class DispatchClaim")) decl++;
        assertEquals("DispatchClaim 只能声明一次", 1, decl);
        int news = 0;
        for (String l : lines) news += countOf(l, "new DispatchClaim(");
        assertEquals("DispatchClaim 只能被 new 两次（忙 / 不忙）", 2, news);
    }

    private static int countOf(String s, String sub) {
        int n = 0;
        int from = 0;
        while (true) {
            int at = s.indexOf(sub, from);
            if (at < 0) return n;
            n++;
            from = at + sub.length();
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
    public void claimJobRefusesASecondJobForTheSameAgent() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private static DispatchClaim claimJob(SubAgentStore.Sub sub, String caller, String t, long delayMs) {"});
        assertInOrder(b,
                "synchronized (JOBS) {",
                "for (Job j : JOBS.values()) {",
                "if (j.sub != null && sub.id != null && sub.id.equals(j.sub.id)) {",
                "return new DispatchClaim(null, err(",
                "Job job = new Job(\"job\" + System.currentTimeMillis(), sub, caller, t);",
                "JOBS.put(job.id, job);",
                "return new DispatchClaim(job, null);");
    }

    @Test
    public void claimJobMarksDelayedDispatch() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private static DispatchClaim claimJob(SubAgentStore.Sub sub, String caller, String t, long delayMs) {"});
        assertInOrder(b,
                "if (delayMs > 0) {",
                "job.dueAt = System.currentTimeMillis() + delayMs;",
                "job.state = SubAgentJobText.waiting();");
    }

    @Test
    public void runDispatchedJobWaitsThenRunsThenReports() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private static void runDispatchedJob(final android.content.Context ctx, final SubAgentHost act,"});
        assertInOrder(b,
                "if (!awaitStart(job)) return;",
                "AiClient.bindGenerationToken(job.stop);",
                "String res = run(act, sub, t, caller, job.stop);",
                "recordJobOutcome(job, res);",
                "try { AiClient.clearGenerationToken(); } catch (Throwable ignored) { }",
                "synchronized (JOBS) { JOBS.remove(job.id); }",
                "afterJob(ctx, sub, job);");
    }

    @Test
    public void awaitStartWaitsUntilDueAtAndHonoursStop() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private static boolean awaitStart(Job job) {"});
        assertInOrder(b,
                "if (job.dueAt <= 0) return true;",
                "long left = job.dueAt - System.currentTimeMillis();",
                "while (left > 0 && !job.stop.get()) {",
                "try { Thread.sleep(step); } catch (InterruptedException ie) { return false; }",
                "if (job.stop.get()) { job.state = SubAgentJobText.stopped(); return false; }",
                "job.state = SubAgentJobText.running();",
                "return true;");
    }

    @Test
    public void recordJobOutcomeReadsSuccessAndError() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private static void recordJobOutcome(Job job, String res) {"});
        assertInOrder(b,
                "JSONObject o = new JSONObject(res);",
                "job.result = o.optString(\"content\", o.optString(\"error\", res));",
                "if (!o.optBoolean(\"success\", false)) {",
                "job.state = job.stop.get() ? SubAgentJobText.stopped() : SubAgentJobText.failed();",
                "} else {",
                "job.state = job.stop.get() ? SubAgentJobText.stopped() : SubAgentJobText.done();",
                "job.result = res == null ? \"\" : res;",
                "job.state = SubAgentJobText.done();");
    }

    @Test
    public void dispatchReceiptKeepsJsonShape() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private static String dispatchReceipt(SubAgentStore.Sub sub, Job job, long delayMs, int delayMinutes) {"});
        assertInOrder(b,
                "JSONObject ok = new JSONObject().put(\"success\", true)",
                ".put(\"status\", \"dispatched\")",
                ".put(\"agent\", sub.name)",
                ".put(\"job\", job.id);",
                "if (delayMs > 0) {",
                "ok.put(\"note\", SubAgentJobText.dispatchDueNote(delayMinutes));",
                "} else {",
                "ok.put(\"note\", SubAgentJobText.dispatchNowNote());",
                "return ok.toString();",
                "return \"{\\\"success\\\":true,\\\"status\\\":\\\"dispatched\\\"}\";");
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
        assertTrue("dispatch: " + bad, bad.isEmpty());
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
