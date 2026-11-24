package com.linyuan.app.ai;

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
 * 锁住 r632 对 AiClient 的拆分：群聊发言的请求构建、SSE 传输、工具派发与结果装配搬进
 * {@link GmSpeakSupport}；AiClient 只保留公开入口（groupChatSpeak 重载、runSpeakLoop）与
 * 测试仍在用的薄委托（dispatchSpeakTool / appendParsedRound / fillQuestions 等）。
 */
public class GmSpeakSupportSplitStructureTest {

    private static final String CLIENT = "src/main/java/com/linyuan/app/ai/AiClient.java";

    private static final String SUPPORT = "src/main/java/com/linyuan/app/ai/GmSpeakSupport.java";

    private static List<String> lines(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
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
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return null;
    }

    @Test
    public void clientStaysUnderItsBudget() {
        int n = lines(CLIENT).size();
        assertTrue("AiClient is " + n + " lines (budget 2500)", n <= 2500);
    }

    @Test
    public void supportCarriesTheSpeakPipeline() {
        String all = String.join("\n", lines(SUPPORT));
        for (String moved : new String[]{
                "static JSONObject prepareSpeakBody(",
                "static boolean applySpeakToolset(",
                "static void applySpeakUsage(",
                "static String buildSpeakSystemText(",
                "static JSONArray buildSpeakMessages(",
                "static JSONObject buildSpeakRequestBody(",
                "static boolean applySpeakTools(",
                "static AiClient.GmSpeakResult buildSpeakResult(",
                "static AiClient.GmSpeakResult buildEmptySpeakResult(",
                "static GmTurn gmStreamTurn(",
                "private static void pumpGmChunks(",
                "private static void applyGmDelta(",
                "private static void applyGmUsage(",
                "static String dispatchSpeakTool(",
                "private static String handlePullExpert(",
                "private static String handleWebTool("}) {
            assertTrue(moved + " must live in GmSpeakSupport", all.contains(moved));
        }
    }

    @Test
    public void clientOnlyKeepsEntryPointsAndThinDelegates() {
        String all = String.join("\n", lines(CLIENT));
        assertTrue("groupChatSpeak entry stays", all.contains("public static GmSpeakResult groupChatSpeak("));
        assertTrue("loop stays", all.contains("private static GmSpeakResult runSpeakLoop("));
        assertTrue("dispatch delegate stays for tests",
                all.contains("return GmSpeakSupport.dispatchSpeakTool(name, args, st, handler, pullableNames, stopFlag);"));
        assertTrue(all.contains("GmSpeakSupport.appendParsedRound(allSpeech, allThought, rawContent);"));
        assertTrue(all.contains("GmSpeakSupport.fillQuestions(r, questions, numbered);"));
        // 搬走的实现不许回流
        for (String gone : new String[]{
                "private static void pumpGmChunks(",
                "private static void applyGmDelta(",
                "private static String handlePullExpert(",
                "private static JSONObject prepareSpeakBody(",
                "private static GmSpeakResult buildSpeakResult("}) {
            assertFalse(gone + " must not be back in AiClient", all.contains(gone));
        }
    }

    @Test
    public void loopDelegatesToSupport() {
        String all = String.join("\n", lines(CLIENT));
        assertTrue(all.contains("GmSpeakSupport.prepareSpeakBody(model, messages, maxOutputTokens, base, thinkLevel, acc)"));
        assertTrue(all.contains("GmSpeakSupport.applySpeakToolset(body, goalBudgetTokens, pullableNames,"));
        assertTrue(all.contains("GmSpeakSupport.GmTurn turn = GmSpeakSupport.gmStreamTurn("));
        assertTrue(all.contains("GmSpeakSupport.applySpeakUsage(acc, turn);"));
        assertTrue(all.contains("GmSpeakSupport.buildSpeakResult(acc, st, contentBuf, sysText, roomContext, repeatGuard)"));
        assertTrue(all.contains("GmSpeakSupport.buildEmptySpeakResult(acc, st, repeatGuard)"));
    }

    @Test
    public void lineEndingsStayConsistent() {
        for (String rel : new String[]{CLIENT, SUPPORT}) {
            String text = raw(rel);
            int crlf = text.split("\r\n", -1).length - 1;
            int lf = text.split("\n", -1).length - 1;
            if (crlf > 0) assertEquals(rel + ": no bare LF lines when CRLF is used", crlf, lf);
            else assertEquals(rel + ": no stray CR when LF is used", 0,
                    text.split("\r", -1).length - 1);
        }
    }

    private static String raw(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
                try {
                    return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
            dir = dir.getParentFile();
        }
        fail(rel + " not found");
        return "";
    }
}