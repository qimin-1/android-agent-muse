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
 * 锁住第 316 轮对 GmGroupToolHandler.handleRememberResearch 的拆分：原来 58 行把「取参数与两处早退、把本人
 * 抓回的原始资料搬进共享池、写压缩结论、超预算报错文案、成功回执文案」全放在一个方法里。
 *
 * <p>契约：content 为空或当前无人发言时直接返回 success:false；drop_raw_materials 为真时先把本人发言里的资料
 * 段搬进共享池并计数（单条失败不影响整体）；setGmAgentMemory 失败时回报「超出额度」并提示改小重试；成功回执
 * 里说明结论已存、会随每轮注入，并按 dropRaw 区分「已移出上下文」与「仍留在上下文」两种提示。
 */
public class GmGroupToolHandlerRememberStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmGroupToolHandler.java";

    private static final String SIG =
            "   private String handleRememberResearch(long roomId, org.json.JSONObject args, Db db) throws Exception {";

    private static final String SIG_POOL = "   private int poolOwnMaterials(long roomId, long mid, Db db) {";

    private static final String SIG_ERR = "   private String overBudgetResponse(int tok) throws Exception {";

    private static final String SIG_OK =
            "   private String memorySavedResponse(String content, int tok, boolean dropRaw, int pooled) throws Exception {";

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return cache = readLines(f);
            dir = dir.getParentFile();
        }
        fail("GmGroupToolHandler.java not found from " + new File("").getAbsolutePath());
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

    private static String bodyText(String sig) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void mainStaysSmallAndKeepsOrder() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("handleRememberResearch must stay small (was 58 lines): " + b.size(), b.size() <= 24);
        String compact = String.join("\n", String.join("\n", b).trim().split("\\s*\n\\s*"));
        String[] order = {
                "if (content.isEmpty()) {",
                "long mid = h.speakingMemberId(roomId);",
                "if (mid <= 0L) {",
                "boolean dropRaw = args != null && args.optBoolean(\"drop_raw_materials\", false);",
                "int pooled = dropRaw ? poolOwnMaterials(roomId, mid, db) : 0;",
                "int tok = AiClient.estimateTokensText(content);",
                "boolean ok = db.setGmAgentMemory(roomId, mid, content, dropRaw);",
                "if (!ok) {",
                "return overBudgetResponse(tok);",
                "return memorySavedResponse(content, tok, dropRaw, pooled);",
        };
        int prev = -1;
        for (String step : order) {
            int at = compact.indexOf(step);
            assertTrue("step missing: " + step, at >= 0);
            assertTrue("step out of order: " + step, at > prev);
            prev = at;
        }
    }

    @Test
    public void mainNoLongerScansMessages() {
        String all = bodyText(SIG);
        assertFalse("main must not scan its own messages", all.contains("listGmMessagesBySpeaker"));
        assertFalse("main must not build receipts", all.contains("new JSONObject()"));
        assertFalse("main must not insert pool items", all.contains("insertGmPoolItem"));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_POOL, SIG_ERR, SIG_OK}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void poolHelperKeepsCountingAndSwallow() {
        String b = bodyText(SIG_POOL);
        assertTrue(b.contains("int pooled = 0;"));
        assertTrue(b.contains("try { me = db.getGmMember(mid); } catch (Exception ignored) { }"));
        assertTrue(b.contains("String myName = me == null ? null : me.name;"));
        assertTrue(b.contains("List<AppDatabase.GmMessage> own = db.listGmMessagesBySpeaker(roomId, myName);"));
        assertTrue(b.contains("if (\"system\".equals(m.kind) || m.content == null) continue;"));
        assertTrue(b.contains("String bag = GmToolText.materialBodyOf(m.content);"));
        assertTrue(b.contains("long pid = db.insertGmPoolItem(roomId, myName,"));
        assertTrue(b.contains("if (pid > 0) ++pooled;"));
        assertTrue(b.contains("this.h.logWarn(\"VC_GM\", \"资料入池失败: \" + e.getMessage());"));
        assertTrue(b.contains("return pooled;"));
    }

    @Test
    public void overBudgetKeepsExplanation() {
        String b = bodyText(SIG_ERR);
        assertTrue(b.contains("new JSONObject().put(\"success\", false)"));
        assertTrue(b.contains("\"你压缩出的结论 \" + tok + \" token，超过资料额度 \""));
        assertTrue(b.contains("AiClient.TOOLS_DETAIL_TOKEN_CAP"));
        assertTrue(b.contains("\"资料额度是原文和结论合起来的那一份；\""));
        assertTrue(b.contains("search_material_pool / fetch_material_pool 取回"));
    }

    @Test
    public void savedReceiptKeepsBothBranches() {
        String b = bodyText(SIG_OK);
        assertTrue(b.contains("new JSONObject().put(\"success\", true)"));
        assertTrue(b.contains("\"已存下你的压缩结论（\" + content.length() + \" 字 ≈ \" + tok"));
        assertTrue(b.contains("\"已把 \" + pooled + \" 份原始资料移出你的上下文并放进**共享资料池**\""));
        assertTrue(b.contains("\"原始资料目前仍留在你的上下文里；\""));
        assertTrue(b.contains("drop_raw_materials=true"));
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
        fail("GmGroupToolHandler.java not found");
    }
}