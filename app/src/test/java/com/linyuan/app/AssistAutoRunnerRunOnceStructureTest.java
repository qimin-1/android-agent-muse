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
 * 锁住第 262 轮对 AssistAutoRunner.runOnce 的拆分：原来 65 行里「读面板配置 → 定会话 → 拼无界面设置
 * → 拉主助手 → 组工具集 → 跑一轮 → 空回复不落库 → 落库」连读，现在定会话/拼设置/拉助手/跑对话各成一个方法。
 *
 * <p>定时激活是「到点自己醒来干活」的入口：模型没选必须明确抛错、baseUrl/apiKey 只在非空时覆盖
 * （否则会把面板里的默认地址清掉）、主助手起不来必须如实失败而不是降级跑残缺版、空回复不能写进会话。
 * 任何一处走动都会变成「到点了但什么都没做还留了条空消息」。
 */
public class AssistAutoRunnerRunOnceStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/assistant/AssistAutoRunner.java";

    private static final String SIG = "    private static String runOnce(Context c, String fireNote) throws Exception {";

    private static final String SIG_CONV = "    private static long resolveConversationId(SharedPreferences pp, AppDatabase db) {";

    private static final String SIG_SETTINGS = "    private static AppSettings buildHeadlessSettings(Context c, String model, String baseUrl, String apiKey,";

    private static final String SIG_ACT = "    private static MainActivity requireMainActivity(Context c) throws Exception {";

    private static final String SIG_ASK = "    private static String askModel(AppSettings s, String sys, List<AppDatabase.MessageItem> hist, String fireNote,";

    private static final String[] MAIN = {
            "SharedPreferences pp = pprefs(c);",
            "String model = pp.getString(\"model\", \"\");",
            "String baseUrl = pp.getString(\"baseUrl\", \"\");",
            "String apiKey = pp.getString(\"apiKey\", \"\");",
            "if (model == null || model.trim().isEmpty()) {",
            "throw new Exception(AssistAutoRunnerText.noProvider());",
            "}",
            "int thinkLevel = ReasoningNegotiator.clampLevel(pp.getInt(\"thinkLevel\", -1));",
            "String agentId = pp.getString(\"activeAgent\", \"main\");",
            "String rolePrompt = pp.getString(\"role_\" + agentId, \"\");",
            "AppDatabase db = new AppDatabase(c);",
            "try {",
            "long convId = resolveConversationId(pp, db);",
            "AppSettings s = buildHeadlessSettings(c, model, baseUrl, apiKey, thinkLevel);",
            "String sys = headlessPrompt(c, db, rolePrompt);",
            "List<AppDatabase.MessageItem> hist = tailOf(db.listMessagesInConversation(convId, true), 40);",
            "MainActivity act = requireMainActivity(c);",
            "JSONArray tools = SubAgentRunner.fullAssistantTools(act, agentId);",
            "AiClient.ToolHandler handler = new AssistantToolHandler(act, agentId);",
            "s = act.buildAssistantSettings(model, baseUrl, apiKey, thinkLevel);",
            "android.util.Log.i(\"VC_ASSIST_T\", AssistAutoRunnerText.fullToolsRun(tools.length()));",
            "String out = askModel(s, sys, hist, fireNote, tools, handler, c, thinkLevel);",
            "if (out == null) return null;",
            "db.insertMessage(\"assistant\", AssistAutoRunnerText.replyHead() + out, null, model.trim(), 0, convId, true);",
            "return out;",
            "} finally {",
            "try { db.close(); } catch (Exception ignored) { }",
            "}",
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
        fail("AssistAutoRunner.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyLoadsConfigThenOrchestrates() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("runOnce must stay small (was 65 lines): " + b.size(), b.size() <= 34);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsSettingsOrStartsActivity() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build AppSettings", all.contains("loadSettingsHeadless("));
        assertFalse("main must not wake the activity", all.contains("MainActivity.wake("));
        assertFalse("main must not call the model", all.contains("AiClient.chatDirect("));
        assertFalse("main must not scan conversations", all.contains("listAssistantConversations()"));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_CONV, SIG_SETTINGS, SIG_ACT, SIG_ASK}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void conversationFallsBackToNewestThenFresh() {
        String b = bodyText(SIG_CONV);
        assertTrue(b.contains("long convId = pp.getLong(\"convId\", 0);"));
        assertTrue(b.contains("List<AppDatabase.ConversationSummary> convs = db.listAssistantConversations();"));
        assertTrue(b.contains("convId = convs.isEmpty() ? db.getFreshAssistantConversationId()"));
        assertTrue(b.contains(": convs.get(0).conversationId;"));
        assertTrue(b.contains("return convId;"));
    }

    @Test
    public void settingsOnlyOverwriteWhenValuesPresent() {
        String b = bodyText(SIG_SETTINGS);
        assertTrue(b.contains("AppSettings s = AutoReplyService.loadSettingsHeadless(c);"));
        assertTrue(b.contains("s.model = model.trim();"));
        assertTrue(b.contains("s.chatModel = model.trim();"));
        assertTrue(b.contains("if (baseUrl != null && !baseUrl.trim().isEmpty()) {"));
        assertTrue(b.contains("s.chatBaseUrl = baseUrl.trim();"));
        assertTrue(b.contains("if (apiKey != null && !apiKey.trim().isEmpty()) {"));
        assertTrue(b.contains("s.chatApiKey = apiKey.trim();"));
        assertTrue(b.contains("if (thinkLevel >= 0) s.thinkLevel = thinkLevel;"));
        assertTrue(b.contains("return s;"));
    }

    @Test
    public void activityHelperFailsHonestlyInsteadOfDegrading() {
        String b = bodyText(SIG_ACT);
        assertTrue(b.contains("MainActivity act = MainActivity.current();"));
        assertTrue(b.contains("android.util.Log.i(\"VC_ASSIST_T\", AssistAutoRunnerText.assistantMissing());"));
        assertTrue(b.contains("act = MainActivity.wake(c);"));
        assertTrue(b.contains("throw new Exception(AssistAutoRunnerText.assistantUnavailable());"));
        assertTrue(b.contains("return act;"));
    }

    @Test
    public void askKeepsTwoOpenersAndEmptyReplyContract() {
        String b = bodyText(SIG_ASK);
        assertTrue(b.contains("AiClient.ChatResult r = AiClient.chatDirect("));
        assertTrue(b.contains("AssistAutoRunnerText.selfActivationPrompt()"));
        assertTrue(b.contains(": AssistAutoRunnerText.timerPromptHead() + fireNote.trim(),"));
        assertTrue(b.contains("tools, maxIters(c), handler, thinkLevel);"));
        assertTrue(b.contains("String out = r == null || r.content == null ? \"\" : r.content.trim();"));
        assertTrue(b.contains("if (out.isEmpty()) return null;"));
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
        fail("AssistAutoRunner.java not found");
    }
}