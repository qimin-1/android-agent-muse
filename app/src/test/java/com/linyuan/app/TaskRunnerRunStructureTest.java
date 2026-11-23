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
 * 锁住 assistant/TaskRunner 里「定时任务跑一轮」的结构（第 163 轮把 86 行的 run 拆成 63 行编排
 * + 6 个取数 helper + handleRunFailure，并把第 141 轮抽方法时残留的深缩进归位之后）。
 *
 * <p>第 263 轮又把 run 里「组历史/亮屏/取主助手/挑模型/拼系统提示/跑一轮」整段搬进 `runAssistantTurn`，
 * 「onlyIfImportant 才问值不值得打扰」搬进 `worthNotifying`，run 只剩配置覆盖与串联；本测试同步改成
 * 「run 保序 + runAssistantTurn 保序」两条，其余断言不变。
 *
 * <p>这条链路整段都是真机行为（读 SharedPreferences、落库、网络、通知），JVM 里跑不出来，
 * 所以这里钉的是**结构与顺序**：模型 / 接口 / key / 思考档位必须「任务自己的优先，其次助手面板的」，
 * 工具轮次上限必须兜底到 500，失败收尾必须「先记失败 → 连续三次停用 → 否则排下一次 → 只有这一轮
 * 还没跑成过才往上抛」。这些顺序或兜底写错了照样编译通过，但会让定时任务在后台悄悄跑空转或者
 * 失败之后再也不重试。
 */
public class TaskRunnerRunStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/assistant/TaskRunner.java";
    private static final String SIG = "    public static void run(Context ctx, long taskId) throws Exception {";

    /** 7 个新方法，顺序 = 声明顺序。 */
    private static final String[] HELPER_SIGS = {
        "    private static long reportConversation(android.content.SharedPreferences pp,",
        "    private static int maxToolIterations(android.content.SharedPreferences sp) {",
        "    private static String pickModel(android.content.SharedPreferences pp,",
        "    private static String pickBaseUrl(android.content.SharedPreferences pp,",
        "    private static String pickApiKey(android.content.SharedPreferences pp,",
        "    private static int pickThinkLevel(android.content.SharedPreferences pp,",
        "    private static void handleRunFailure(Context ctx, AppDatabase db, long taskId,",
    };

    /** 多行签名的续行数（body() 要从真正的 `{` 之后开始数）。 */
    private static final int[] SIG_EXTRA_LINES = {1, 0, 1, 1, 1, 1, 1};

    /** 每个方法必须留下的语句，一一对应 HELPER_SIGS。 */
    private static final String[][] REQUIRED = {
        {
            "long panelConv = pp.getLong(\"convId\", 0);",
            "return panelConv > 0 ? panelConv : t.conversationStart;",
        },
        {
            "int maxIter = sp.getInt(\"maxToolIterations\", 500);",
            "if (maxIter <= 0) maxIter = 500;",
            "return maxIter;",
        },
        {
            "String panelModel = pp.getString(\"model\", \"\");",
            "(t.model != null && !t.model.trim().isEmpty()) ? t.model.trim()",
            "(panelModel == null || panelModel.trim().isEmpty() ? model : panelModel.trim())",
        },
        {
            "String panelBase = pp.getString(\"baseUrl\", \"\");",
            "(t.baseUrl != null && !t.baseUrl.trim().isEmpty()) ? t.baseUrl.trim()",
            "(panelBase == null ? \"\" : panelBase.trim())",
        },
        {
            "String panelKey = pp.getString(\"apiKey\", \"\");",
            "(t.apiKey != null && !t.apiKey.trim().isEmpty()) ? t.apiKey.trim()",
            "(panelKey == null ? \"\" : panelKey.trim())",
        },
        {
            "return t.thinkLevel >= 0 ? t.thinkLevel : pp.getInt(\"thinkLevel\", -1);",
        },
        {
            "db.markScheduledTaskRun(taskId, false);",
            "AppDatabase.ScheduledTask fresh = db.getScheduledTask(taskId);",
            "if (fresh != null && fresh.failCount >= 3) {",
            "TaskScheduler.schedule(ctx, fresh);",
            "if (!ok) throw e;",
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
        fail("TaskRunner.java not found from " + new File("").getAbsolutePath());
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

    /** 统计对本地方法的调用次数：不算声明，不算 a.b(...)。 */
    private static int localCalls(List<String> lines, String name) {
        int n = 0;
        for (String l : lines) {
            if (l.trim().startsWith("private static ") || l.trim().startsWith("public static ")) continue;
            int from = 0;
            while (true) {
                int at = l.indexOf(name + "(", from);
                if (at < 0) break;
                if (at == 0 || l.charAt(at - 1) != '.') n++;
                from = at + name.length();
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
    public void runStaysShortAndKeepsItsOrder() {
        List<String> body = body(sourceLines(), SIG, 0);
        assertTrue("run must stay small (was 86 then 63, now config + orchestration): " + body.size(),
                body.size() <= 48);
        String[] order = {
            "if (t == null || !t.enabled) return;",
            "if (recentlyRan(ctx, t, taskId)) return;",
            "long targetConv = reportConversation(pp, t);",
            "int maxIter = maxToolIterations(sp);",
            "String reply = runAssistantTurn(ctx, db, pp, t, taskId, targetConv, maxIter, model);",
            "if (reply.isEmpty()) {",
            "boolean worthNotifying = worthNotifying(t, baseUrl, apiKey, model, reply);",
            "recordTaskReply(ctx, db, t, reply, targetConv, worthNotifying);",
            "finishTaskRun(ctx, db, taskId);",
            "handleRunFailure(ctx, db, taskId, e, ok);",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(body, needle, from);
            assertTrue("out of order or missing in run: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void assistantTurnKeepsItsPipelineOrder() {
        // 一条 3 行签名，body() 要从第 3 行的 `{` 之后开始
        String sig = "    private static String runAssistantTurn(Context ctx, AppDatabase db, android.content.SharedPreferences pp,";
        List<String> b = body(sourceLines(), sig, 2);
        String[] order = {
            "List<AppDatabase.MessageItem> history = loadConversationHistory(db, targetConv);",
            "String screenNote = screenNoteFor(ctx);",
            "SubAgentHost act = acquireAssistantHost(ctx, taskId);",
            "String m = pickModel(pp, t, model);",
            "String b = pickBaseUrl(pp, t);",
            "String k = pickApiKey(pp, t);",
            "int lv = pickThinkLevel(pp, t);",
            "String rolePrompt = pp.getString(\"role_main\", \"\");",
            "String sys = buildTaskSystemText(act, t, rolePrompt, screenNote);",
            "JSONArray tools = SubAgentRunner.fullAssistantTools(act, \"main\");",
            "return askAssistant(act, t, history, m, b, k, lv, sys, tools, maxIter, taskId, targetConv);",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(b, needle, from);
            assertTrue("out of order or missing in runAssistantTurn: " + needle, at >= 0);
            from = at + 1;
        }
        String runBody = String.join("\n", body(sourceLines(), SIG, 0));
        assertFalse("run must not touch the screen directly", runBody.contains("screenNoteFor("));
        assertFalse("run must not call the model directly", runBody.contains("askAssistant("));
        assertFalse("run must not build tools directly", runBody.contains("fullAssistantTools("));
    }

    @Test
    public void worthNotifyingKeepsUnconditionalDefault() {
        String sig = "    private static boolean worthNotifying(AppDatabase.ScheduledTask t, String baseUrl, String apiKey,";
        List<String> b = body(sourceLines(), sig, 1);
        assertTrue(indexOfFrom(b, "if (!t.onlyIfImportant) return true;", 0) >= 0);
        assertTrue(indexOfFrom(b, "return judgeWorthNotifying(baseUrl, apiKey, model, t.prompt, reply);", 0) >= 0);
    }

    @Test
    public void everyStepIsDeclaredOnceAndCalledOnce() {
        List<String> lines = sourceLines();
        for (String sig : HELPER_SIGS) {
            String name = nameOf(sig);
            assertEquals("declaration count for " + name, 1, countLines(lines, sig));
            assertEquals("call count for " + name, 1, localCalls(lines, name));
        }
    }

    @Test
    public void stepsAreDeclaredInCallOrder() {
        List<String> lines = sourceLines();
        int prev = lines.indexOf(SIG);
        assertTrue("run not found", prev >= 0);
        for (String sig : HELPER_SIGS) {
            int at = lines.indexOf(sig);
            assertTrue("helper not found after run: " + sig, at > prev);
            prev = at;
        }
    }

    @Test
    public void eachStepKeepsItsOriginalStatements() {
        List<String> lines = sourceLines();
        for (int i = 0; i < HELPER_SIGS.length; i++) {
            List<String> helperBody = body(lines, HELPER_SIGS[i], SIG_EXTRA_LINES[i]);
            for (String needle : REQUIRED[i]) {
                assertTrue(HELPER_SIGS[i].trim() + " lost: " + needle,
                        indexOfFrom(helperBody, needle, 0) >= 0);
            }
        }
    }

    @Test
    public void taskSettingsWinOverThePanelButFallBackToIt() {
        List<String> lines = sourceLines();
        // 三个取数 helper 都必须是「任务自己的非空值优先」，否则改任务配的接口/key 会被面板值盖掉
        for (int i = 2; i <= 4; i++) {
            List<String> b = body(lines, HELPER_SIGS[i], SIG_EXTRA_LINES[i]);
            String sig = HELPER_SIGS[i];
            String field = sig.contains("pickModel") ? "t.model" : (sig.contains("BaseUrl") ? "t.baseUrl" : "t.apiKey");
            int guard = indexOfFrom(b, "(" + field + " != null && !" + field + ".trim().isEmpty())", 0);
            assertTrue("task-first guard missing in " + sig, guard >= 0);
            int panelRead = indexOfFrom(b, "pp.getString(", 0);
            assertTrue("panel read must happen first in " + sig, panelRead >= 0 && panelRead < guard);
        }
    }

    @Test
    public void toolIterationCapFallsBackTo500() {
        List<String> b = body(sourceLines(), HELPER_SIGS[1], SIG_EXTRA_LINES[1]);
        assertTrue(indexOfFrom(b, "sp.getInt(\"maxToolIterations\", 500)", 0) >= 0);
        assertTrue("non-positive cap must be reset: ", indexOfFrom(b, "if (maxIter <= 0) maxIter = 500;", 0) >= 0);
        assertTrue("must return the clamped value", indexOfFrom(b, "return maxIter;", 0) >= 0);
    }

    @Test
    public void failurePathDisablesAfterThreeAndRethrowsOnlyWhenNotDone() {
        List<String> b = body(sourceLines(), HELPER_SIGS[6], SIG_EXTRA_LINES[6]);
        String[] order = {
            "db.markScheduledTaskRun(taskId, false);",
            "android.util.Log.w(\"VC_TASK\", TaskRunnerText.runFailed(",
            "AppDatabase.ScheduledTask fresh = db.getScheduledTask(taskId);",
            "if (fresh != null && fresh.failCount >= 3) {",
            "db.setScheduledTaskEnabled(taskId, false);",
            "} else if (fresh != null && fresh.scheduleType != 0) {",
            "TaskScheduler.schedule(ctx, fresh);",
            "if (!ok) throw e;",
        };
        int from = 0;
        for (String needle : order) {
            int at = indexOfFrom(b, needle, from);
            assertTrue("failure path broken: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void runHasNoBareBlockScope() {
        // 第 141 轮留下的 `{ ... }` 裸块把一屏东西裹在一起，读起来像嵌套了却没有任何语义
        List<String> body = body(sourceLines(), SIG, 0);
        for (String l : body) {
            assertTrue("bare block scope is back: " + l, !l.trim().equals("{"));
        }
    }

    @Test
    public void methodBodiesSitAtTheirBraceDepth() {
        // 第 141 轮抽方法时把整段代码原样搬出来，缩进比新签名深了一层；这里钉住「缩进 == 括号深度」。
        List<String> lines = sourceLines();
        List<String> names = new ArrayList<String>();
        names.add("run");
        for (String sig : HELPER_SIGS) names.add(nameOf(sig));
        names.add("runAssistantTurn");
        names.add("worthNotifying");
        names.add("screenNoteFor");
        names.add("acquireAssistantHost");
        names.add("buildTaskSystemText");
        names.add("askAssistant");
        names.add("handleEmptyReply");
        names.add("recordTaskReply");
        names.add("finishTaskRun");
        for (String name : names) {
            List<Integer> bad = indentOffenders(lines, name);
            assertTrue(name + " has lines not at their brace depth: " + bad, bad.isEmpty());
        }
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
