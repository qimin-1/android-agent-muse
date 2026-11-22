package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * 锁住 AssistAutoRunner 里「定时激活」这个工具的入口结构（第 164 轮把 86 行的 handleScheduleSelf
 * 拆成 19 行编排 + selfListResult / selfRemove / parseSelfTimes / selfAddRejected / selfAddOk）。
 *
 * <p>这条链路是模型直接调的工具（list / remove / add 三种 action），JVM 里跑不出真排期，
 * 所以这里钉的是**分派与兜底的结构**：三个 action 必须先各自分流；总开关关着必须拦住（否则助手会回一句
 * 「定了」但其实永远不会触发——2026-10-16 用户就是这么被坑的）；时间点要么来自 delay_minutes，
 * 要么来自 date + times（time 是旧字段名，必须还能兜住，且中英文逗号都要认）；
 * 排失败时要把「你现在排了哪些 + 硬限制」一起回给模型；排成功时要先排序再回显。
 */
public class AssistAutoRunnerScheduleSelfStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/assistant/AssistAutoRunner.java";
    private static final String SIG = "    private static String handleScheduleSelf(Context c, JSONObject args) throws Exception {";

    /** 5 个新方法，顺序 = 声明顺序。 */
    private static final String[] HELPER_SIGS = {
        "    private static String selfListResult(Context c) throws Exception {",
        "    private static String selfRemove(Context c, JSONObject args) throws Exception {",
        "    private static List<Long> parseSelfTimes(JSONObject args) {",
        "    private static String selfAddRejected(Context c, AssistTimerStore.AddResult ar) throws Exception {",
        "    private static String selfAddOk(Context c, AssistTimerStore.AddResult ar, List<Long> ats)",
    };

    /** 多行签名的续行数。 */
    private static final int[] SIG_EXTRA_LINES = {0, 0, 0, 0, 1};

    private static final String[][] REQUIRED = {
        {
            "JSONArray arr = new JSONArray();",
            "for (AssistTimerStore.SelfAt a : AssistTimerStore.selfList(c)) {",
            "arr.put(new JSONObject().put(\"id\", a.id)",
            ".put(\"at\", f.format(new java.util.Date(a.at))).put(\"note\", a.note));",
            "return new JSONObject().put(\"success\", true).put(\"entries\", arr)",
            ".put(\"now\", AiClient.nowText()).toString();",
        },
        {
            "long id = args.optLong(\"id\", 0);",
            "if (id <= 0) return err(\"remove needs the id (see action=list)\");",
            "boolean hit = AssistTimerStore.removeSelf(c, id);",
            "AssistTimer.reschedule(c);",
            "return hit ? new JSONObject().put(\"success\", true).put(\"message\", \"removed\").toString()",
            ": err(\"no entry with that id\");",
        },
        {
            "List<Long> ats = new ArrayList<>();",
            "String delay = args.optString(\"delay_minutes\", \"\").trim();",
            "try { ats.add(System.currentTimeMillis() + Long.parseLong(delay) * 60_000L); }",
            "String date = args.optString(\"date\", \"\").trim();",
            "String timesRaw = args.optString(\"times\", \"\").trim();",
            "if (timesRaw.isEmpty()) timesRaw = args.optString(\"time\", \"\").trim();",
            "if (!date.isEmpty() && !timesRaw.isEmpty()) {",
            "for (String one : timesRaw.split(\"[,，]\")) {",
            "String t = AssistTimerStore.norm(one.trim());",
            "java.util.Date d = f.parse(date + \" \" + t);",
            "if (d != null) ats.add(d.getTime());",
            "return ats;",
        },
        {
            "JSONObject o = new JSONObject().put(\"success\", false)",
            ".put(\"error\", ar.why == null ? \"could not schedule that time\" : ar.why)",
            "JSONArray cur = new JSONArray();",
            "o.put(\"your_schedule\", cur);",
            "o.put(\"limits\", new JSONObject()",
            ".put(\"earliest_minutes_ahead\", AssistFireTimes.SELF_MIN_LEAD_MIN)",
            ".put(\"max_days_ahead\", AssistFireTimes.SELF_MAX_DAYS)",
            ".put(\"min_minutes_between_creations\", AssistFireTimes.SELF_CREATE_MIN_INTERVAL_MIN)",
            ".put(\"min_gap_minutes\", AssistFireTimes.SELF_MIN_GAP_MIN));",
            "return o.toString();",
        },
        {
            "AssistTimer.reschedule(c);",
            "JSONArray setAt = new JSONArray();",
            "List<Long> made = new ArrayList<>(ats);",
            "java.util.Collections.sort(made);",
            "for (Long at : made) setAt.put(f.format(new java.util.Date(at)));",
            "return new JSONObject().put(\"success\", true).put(\"id\", ar.id)",
            ".put(\"ids\", new JSONArray(ar.ids == null ? new ArrayList<>() : ar.ids))",
            ".put(\"at\", setAt)",
            ".put(\"message\", \"Set. Each fires once and then disappears.\").toString();",
        },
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
        fail("AssistAutoRunner.java not found from " + new File("").getAbsolutePath());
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

    private static List<String> body(List<String> lines, String sig, int sigExtra) {
        int i = lines.indexOf(sig);
        assertTrue("method not found: " + sig, i >= 0);
        int depth = 0;
        boolean started = false;
        for (int j = i; j < lines.size(); j++) {
            String l = lines.get(j);
            depth += count(l, '{') - count(l, '}');
            if (l.contains("{")) started = true;
            if (started && depth == 0) return lines.subList(i + 1 + sigExtra, j);
        }
        throw new AssertionError("unterminated method: " + sig);
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static int countLines(List<String> lines, String exact) {
        int n = 0;
        for (String l : lines) if (l.equals(exact)) n++;
        return n;
    }

    private static int localCalls(List<String> lines, String name) {
        int n = 0;
        for (String l : lines) {
            String t = l.trim();
            if (t.startsWith("private static ") || t.startsWith("public static ")) continue;
            for (int at = l.indexOf(name + "("); at >= 0; at = l.indexOf(name + "(", at + 1)) {
                if (at == 0 || l.charAt(at - 1) != '.') n++;
            }
        }
        return n;
    }

    private static int indexOfFrom(List<String> lines, String needle, int from) {
        for (int i = from; i < lines.size(); i++) {
            if (lines.get(i).contains(needle)) return i;
        }
        return -1;
    }

    private static String nameOf(String sig) {
        String head = sig.trim();
        head = head.substring(0, head.indexOf('('));
        return head.substring(head.lastIndexOf(' ') + 1);
    }

    @Test
    public void orchestratorIsShortAndDispatchesInOrder() {
        List<String> body = body(sourceLines(), SIG, 0);
        assertTrue("handleScheduleSelf must stay small (was 86 lines): " + body.size(), body.size() <= 22);
        String[] order = {
            "String action = args == null ? \"\" : args.optString(\"action\", \"\").trim();",
            "if (\"list\".equals(action)) return selfListResult(c);",
            "if (\"remove\".equals(action)) return selfRemove(c, args);",
            "if (!AssistTimerStore.enabled(c)) {",
            "List<Long> ats = parseSelfTimes(args);",
            "if (ats.isEmpty()) {",
            "AssistTimerStore.AddResult ar = AssistTimerStore.addSelfMany(",
            "if (ar.id < 0) return selfAddRejected(c, ar);",
            "return selfAddOk(c, ar, ats);",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(body, needle, from);
            assertTrue("out of order or missing in handleScheduleSelf: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void everyStepIsDeclaredOnceAndCalledOnce() {
        List<String> lines = sourceLines();
        List<String> orchestrator = body(lines, SIG, 0);
        for (String sig : HELPER_SIGS) {
            String name = nameOf(sig);
            assertEquals("declaration count for " + name, 1, countLines(lines, sig));
            assertEquals("call count for " + name, 1, localCalls(orchestrator, name));
        }
    }

    @Test
    public void stepsAreDeclaredInCallOrder() {
        List<String> lines = sourceLines();
        int prev = lines.indexOf(SIG);
        assertTrue("handleScheduleSelf not found", prev >= 0);
        for (String sig : HELPER_SIGS) {
            int at = lines.indexOf(sig);
            assertTrue("helper not found after the orchestrator: " + sig, at > prev);
            prev = at;
        }
    }

    @Test
    public void eachStepKeepsItsOriginalStatements() {
        List<String> lines = sourceLines();
        for (int i = 0; i < HELPER_SIGS.length; i++) {
            List<String> helperBody = body(lines, HELPER_SIGS[i], SIG_EXTRA_LINES[i]);
            int from = 0;
            for (String needle : REQUIRED[i]) {
                int at = indexOfFrom(helperBody, needle, from);
                assertTrue(HELPER_SIGS[i].trim() + " lost or reordered: " + needle, at >= 0);
                from = at + 1;
            }
        }
    }

    @Test
    public void timesComeFromEitherDelayOrDatePlusTimes() {
        List<String> b = body(sourceLines(), HELPER_SIGS[2], SIG_EXTRA_LINES[2]);
        // 旧字段 time 必须还能兜住 times；中英文逗号都要认；解析出来的 null 不许直接用
        assertTrue("time fallback lost", indexOfFrom(b, "if (timesRaw.isEmpty()) timesRaw = args.optString(\"time\", \"\").trim();", 0) >= 0);
        assertTrue("chinese comma lost", indexOfFrom(b, "timesRaw.split(\"[,，]\")", 0) >= 0);
        assertTrue("null date guard lost", indexOfFrom(b, "if (d != null) ats.add(d.getTime());", 0) >= 0);
        assertTrue("delay path lost", indexOfFrom(b, "Long.parseLong(delay) * 60_000L", 0) >= 0);
    }

    @Test
    public void rejectedScheduleTellsTheModelWhatIsAlreadyQueued() {
        List<String> b = body(sourceLines(), HELPER_SIGS[3], SIG_EXTRA_LINES[3]);
        int schedule = indexOfFrom(b, "o.put(\"your_schedule\", cur);", 0);
        int limits = indexOfFrom(b, "o.put(\"limits\", new JSONObject()", 0);
        assertTrue("current schedule must go back to the model", schedule >= 0);
        assertTrue("hard limits must go back to the model", limits >= 0 && limits > schedule);
        // 四项硬限制一个都不能少，顺序也别乱（模型靠这些数字自己算下一次能排多早）
        String[] limitOrder = {
            ".put(\"earliest_minutes_ahead\", AssistFireTimes.SELF_MIN_LEAD_MIN)",
            ".put(\"max_days_ahead\", AssistFireTimes.SELF_MAX_DAYS)",
            ".put(\"min_minutes_between_creations\", AssistFireTimes.SELF_CREATE_MIN_INTERVAL_MIN)",
            ".put(\"min_gap_minutes\", AssistFireTimes.SELF_MIN_GAP_MIN));",
        };
        int from = limits;
        for (String needle : limitOrder) {
            int at = indexOfFrom(b, needle, from);
            assertTrue("limit missing or reordered: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void successfulScheduleSortsBeforeEcho() {
        List<String> b = body(sourceLines(), HELPER_SIGS[4], SIG_EXTRA_LINES[4]);
        int sort = indexOfFrom(b, "java.util.Collections.sort(made);", 0);
        int echo = indexOfFrom(b, "for (Long at : made) setAt.put(f.format(new java.util.Date(at)));", 0);
        assertTrue("must sort before echoing", sort >= 0 && echo > sort);
        assertTrue("ids must be echoed back", indexOfFrom(b, ".put(\"ids\", new JSONArray(", 0) >= 0);
    }

    @Test
    public void addStillReschedulesAlarms() {
        // remove 与 add 两条路都必须重排闹钟，否则列表变了但闹钟没变
        List<String> lines = sourceLines();
        assertEquals("remove must reschedule", 1, occurrences(body(lines, HELPER_SIGS[1], 0), "AssistTimer.reschedule(c);"));
        assertEquals("add must reschedule", 1, occurrences(body(lines, HELPER_SIGS[4], 0), "AssistTimer.reschedule(c);"));
    }

    @Test
    public void noBareBlockScope() {
        List<String> body = body(sourceLines(), SIG, 0);
        for (String l : body) {
            assertTrue("bare block scope is back: " + l, !l.trim().equals("{"));
        }
    }

    @Test
    public void methodBodiesSitAtTheirBraceDepth() {
        List<String> lines = sourceLines();
        List<String> names = new ArrayList<String>();
        names.add("handleScheduleSelf");
        for (String sig : HELPER_SIGS) names.add(nameOf(sig));
        for (String name : names) {
            List<Integer> bad = indentOffenders(lines, name);
            assertTrue(name + " has lines not at their brace depth: " + bad, bad.isEmpty());
        }
    }

    private static int occurrences(List<String> lines, String needle) {
        int n = 0;
        for (String l : lines) if (l.contains(needle)) n++;
        return n;
    }

    private static List<Integer> indentOffenders(List<String> lines, String name) {
        int sigLine = -1;
        for (int i = 0; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            if (t.startsWith("private static ") || t.startsWith("public static ")) {
                if (t.contains(" " + name + "(")) sigLine = i;
            }
        }
        assertTrue("method not found: " + name, sigLine >= 0);
        int open = sigLine;
        while (!lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        String prev = "";
        List<Integer> bad = new ArrayList<Integer>();
        for (int i = open + 1; i < lines.size(); i++) {
            String l = lines.get(i);
            String t = l.trim();
            int ind = 0;
            while (ind < l.length() && l.charAt(ind) == ' ') ind++;
            if (t.isEmpty()) continue;
            boolean close = t.startsWith("}");
            if (close) depth--;
            if (depth < 0) {
                if (ind != 4) bad.add(i + 1);
                return bad;
            }
            if (close || (!t.startsWith("//") && !isContinuation(prev, t))) {
                if (ind != 8 + 4 * depth) bad.add(i + 1);
            }
            if (close) depth++;
            depth += count(l, '{') - count(l, '}');
            prev = t;
        }
        return bad;
    }

    private static boolean isContinuation(String prev, String cur) {
        if (prev.endsWith("+") || prev.endsWith("?") || prev.endsWith(":")
                || prev.endsWith("&&") || prev.endsWith("||")
                || prev.endsWith(",") || prev.endsWith("=") || prev.endsWith("(")) {
            return true;
        }
        return cur.startsWith("+") || cur.startsWith("?") || cur.startsWith(":")
                || cur.startsWith("&&") || cur.startsWith("||") || cur.startsWith(".");
    }
}
