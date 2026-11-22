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
 * 锁住第 327 轮把管理员运行参数四个方法从 GroupChatManager 搬进 GmAdminConfigResolver：
 * adminSettings(roomId)（按房间配置覆盖全局模型并同步 chat*）、adminIters（跟随全局轮数）、
 * adminContextLimit（固定上限）、speakLimitsFor（六项夹取）。
 *
 * <p>这些值直接决定管理员那几轮用哪个模型、能跑多少轮、发言限制是否会把讨论拖死，所以顺序与夹取边界
 * 必须逐项钉死。
 */
public class GmAdminConfigResolverStructureTest {

    private static final String MGR_REL = "src/main/java/com/linyuan/app/groupchat/GroupChatManager.java";

    private static final String RES_REL = "src/main/java/com/linyuan/app/groupchat/GmAdminConfigResolver.java";

    private static final String SIG_SETTINGS = "   private AppSettings adminSettings(long roomId) {";

    private static final String SIG_ITERS = "   private int adminIters(AppSettings st) {";

    private static final String SIG_CTX = "   private int adminContextLimit(long roomId) {";

    private static final String SIG_LIMITS = "   private AiClient.SpeakLimits speakLimitsFor(long roomId) {";

    private static List<String> cacheMgr;

    private static List<String> cacheRes;

    private static synchronized List<String> managerLines() {
        if (cacheMgr == null) cacheMgr = readLines(MGR_REL);
        return cacheMgr;
    }

    private static synchronized List<String> resolverLines() {
        if (cacheRes == null) cacheRes = readLines(RES_REL);
        return cacheRes;
    }

    private static List<String> readLines(String rel) {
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

    private static int at(List<String> lines, String sig) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(sig)) {
                if (hit >= 0) fail("duplicate: " + sig.trim());
                hit = i;
            }
        }
        assertTrue("not found: " + sig.trim(), hit >= 0);
        return hit;
    }

    private static String body(List<String> lines, String sig) {
        int decl = at(lines, sig);
        int depth = 0;
        for (int j = decl; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return j == decl ? lines.get(decl) : String.join("\n", lines.subList(decl + 1, j));
        }
        throw new AssertionError("unterminated: " + sig.trim());
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    @Test
    public void managerKeepsFourDelegatesAndLiveRoomBridge() {
        List<String> m = managerLines();
        assertTrue(body(m, SIG_SETTINGS).contains("return resolver().adminSettings(roomId);"));
        assertTrue(body(m, SIG_ITERS).contains("return resolver().adminIters(st);"));
        assertTrue(body(m, SIG_CTX).contains("return resolver().adminContextLimit(roomId);"));
        assertTrue(body(m, SIG_LIMITS).contains("return resolver().speakLimitsFor(roomId);"));
        assertTrue(m.contains("   private GmAdminConfigResolver adminConfigResolver;"));
        assertTrue(body(m, "   private GmAdminConfigResolver resolver() {")
                .contains("this.adminConfigResolver = new GmAdminConfigResolver(this, this.db);"));
        assertTrue("panel still needs the shared constant", m.contains("   static final int ADMIN_CONTEXT_FIXED = 1000000;"));
    }

    @Test
    public void managerNoLongerOwnsTheClampConstants() {
        String all = String.join("\n", managerLines());
        assertFalse(all.contains("ADMIN_MAX_OUTPUT_FIXED"));
        assertFalse(all.contains("repeatMinChars = Math.max(500"));
    }

    @Test
    public void resolverKeepsOverrideOrder() {
        String b = body(resolverLines(), "   AppSettings adminSettings(long roomId) {");
        String[] order = {
                "AppDatabase.GmAdminConfig cfg = this.db.getGmAdminConfig(roomId);",
                "st.baseUrl = this.host.settings.baseUrl;",
                "st.temperature = \"1.0\";",
                "st.maxTokens = String.valueOf(ADMIN_MAX_OUTPUT_FIXED);",
                "st.enableThinking = true;",
                "st.webSearchEnabled = this.host.settings.webSearchEnabled;",
                "if (cfg.baseUrl != null && !cfg.baseUrl.isEmpty()) st.baseUrl = cfg.baseUrl;",
                "st.chatBaseUrl = st.baseUrl;",
                "st.chatApiKey = st.apiKey;",
                "st.chatModel = st.model;",
                "if (cfg.thinkLevel < 0 && this.host.settings.thinkLevel >= 0) st.thinkLevel = this.host.settings.thinkLevel;",
                "return st;",
        };
        int prev = -1;
        for (String step : order) {
            int p = b.indexOf(step);
            assertTrue("step missing: " + step, p >= 0);
            assertTrue("step out of order: " + step, p > prev);
            prev = p;
        }
    }

    @Test
    public void itersFallsBackToGlobalThenFiveHundred() {
        String b = body(resolverLines(), "   int adminIters(AppSettings st) {");
        assertTrue(b.contains("if (st != null && st.maxToolIterations > 0) return st.maxToolIterations;"));
        assertTrue(b.contains("this.host.settings != null && this.host.settings.maxToolIterations > 0"));
        assertTrue(b.contains("? this.host.settings.maxToolIterations : 500;"));
    }

    @Test
    public void contextLimitStaysPinned() {
        String b = body(resolverLines(), "   int adminContextLimit(long roomId) {");
        assertTrue(b.contains("return GroupChatManager.ADMIN_CONTEXT_FIXED;"));
    }

    @Test
    public void speakLimitsKeepEveryClamp() {
        String b = body(resolverLines(), "   AiClient.SpeakLimits speakLimitsFor(long roomId) {");
        assertTrue(b.contains("AiClient.SpeakLimits lim = AiClient.SpeakLimits.defaults();"));
        assertTrue(b.contains("AppDatabase.GmAdminConfig cfg = this.db.getGmAdminConfig(roomId);"));
        assertTrue(b.contains("lim.repeatMinChars = cfg.repeatMinChars;"));
        assertTrue(b.contains("} catch (Exception ignored) { }"));
        assertTrue(b.contains("lim.repeatMinChars = Math.max(500, Math.min(200000, lim.repeatMinChars));"));
        assertTrue(b.contains("lim.repeatLen = Math.max(100, Math.min(20000, lim.repeatLen));"));
        assertTrue(b.contains("lim.repeatWindow = Math.max(lim.repeatLen * 3, Math.min(200000, lim.repeatWindow));"));
        assertTrue(b.contains("lim.repeatMax = Math.max(2, Math.min(100, lim.repeatMax));"));
        assertTrue(b.contains("lim.toolMaxIter = Math.max(1, Math.min(100, lim.toolMaxIter));"));
        assertTrue(b.contains("lim.repeatRetry = Math.max(0, Math.min(10, lim.repeatRetry));"));
        assertTrue(b.contains("return lim;"));
    }

    @Test
    public void resolverReadsLiveSettingsOnly() {
        String all = String.join("\n", resolverLines());
        assertTrue(all.contains("private final GroupChatManager host;"));
        assertTrue(all.contains("this.host.settings"));
        assertFalse(all.contains("this.settings"));
        assertFalse(all.contains("this.ui"));
        assertFalse(all.contains("this.currentRoomId"));
    }

    @Test
    public void filesKeepOneConsistentLineEnding() {
        for (String rel : new String[]{MGR_REL, RES_REL}) {
            File dir = new File("").getAbsoluteFile();
            boolean found = false;
            for (int i = 0; i < 10 && dir != null; i++) {
                File f = new File(dir, rel);
                if (f.isFile()) {
                    try {
                        String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                        int crlf = text.split("\r\n", -1).length - 1;
                        int lf = text.split("\n", -1).length - 1;
                        if (crlf > 0) assertEquals("no bare LF allowed when CRLF is used: " + rel, crlf, lf);
                        else assertEquals("no stray CR when LF is used: " + rel, 0, text.split("\r", -1).length - 1);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                    found = true;
                    break;
                }
                dir = dir.getParentFile();
            }
            assertTrue(rel + " not found", found);
        }
    }
}