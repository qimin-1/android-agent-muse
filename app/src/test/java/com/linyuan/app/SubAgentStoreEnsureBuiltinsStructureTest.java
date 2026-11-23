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
 * 锁住第 245 轮对 SubAgentStore.ensureBuiltins 的拆分：原来 72 行里「读全局设置 → 已存在则回填/对齐 →
 * 不存在则新建」三段连写，现在主方法只读设置并二路分派，两条分支各自成方法。
 *
 * <p>内置「屏幕操作员」有两条硬规则：提示词是代码唯一拥有的那一份（无条件对齐，用户只能追加）、
 * 其余用户字段（用途/工具/上下文）一律不覆盖而只在非法时兜底。注释里写明的取舍必须随代码一起留在原处。
 */
public class SubAgentStoreEnsureBuiltinsStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/data/SubAgentStore.java";

    private static final String SIG = "    public static void ensureBuiltins(Context c, String agentId) {";

    private static final String SIG_SYNC = "    private static void syncBuiltin(Context c, String agentId, Sub exist,";

    private static final String SIG_CREATE = "    private static void createBuiltin(Context c, String agentId, String pm, String pb, String pk) {";

    private static final String[] MAIN = {
            "try {",
            "android.content.SharedPreferences pp =",
            "c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);",
            "String pm = pp.getString(\"model\", \"\");",
            "String pb = pp.getString(\"baseUrl\", \"\");",
            "String pk = pp.getString(\"apiKey\", \"\");",
            "Sub exist = byId(c, agentId, SCREEN_AGENT_ID);",
            "if (exist != null) {",
            "syncBuiltin(c, agentId, exist, pm, pb, pk);",
            "return;",
            "}",
            "createBuiltin(c, agentId, pm, pb, pk);",
            "} catch (Throwable t) {",
            "android.util.Log.w(\"VC_SUBAGENT\", SubAgentStoreText.builtinFailed(t.getMessage()));",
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
        fail("SubAgentStore.java not found from " + new File("").getAbsolutePath());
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
        for (String l : body) if (!l.trim().isEmpty() && !l.trim().startsWith("//")) out.add(l.trim());
        return out;
    }

    private static String bodyText(String sig) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void mainOnlyReadsPrefsAndDispatches() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("ensureBuiltins must stay small (was 72 lines): " + b.size(), b.size() <= 20);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerTouchesFields() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not backfill the model", all.contains("exist.model ="));
        assertFalse("main must not sync the prompt", all.contains("ScreenAgentPrompt.text()"));
        assertFalse("main must not build the new agent", all.contains("new Sub()"));
    }

    @Test
    public void helpersFollowTheMainMethodInBranchOrder() {
        List<String> lines = sourceLines();
        int main = signatureAt(lines, SIG);
        int sync = signatureAt(lines, SIG_SYNC);
        int create = signatureAt(lines, SIG_CREATE);
        assertTrue("sync helper must follow ensureBuiltins", sync > main);
        assertTrue("create helper must follow the sync helper", create > sync);
    }

    @Test
    public void syncKeepsModelBackfillOnlyWhenBlank() {
        String b = bodyText(SIG_SYNC);
        assertTrue(b.contains("boolean blank = exist.model == null || exist.model.trim().isEmpty()"));
        assertTrue(b.contains("|| exist.baseUrl == null || exist.baseUrl.trim().isEmpty();"));
        assertTrue(b.contains("if (blank && pm != null && !pm.trim().isEmpty()) {"));
        assertTrue(b.contains("exist.model = pm.trim();"));
        assertTrue(b.contains("exist.baseUrl = pb == null ? \"\" : pb.trim();"));
        assertTrue(b.contains("exist.apiKey = pk == null ? \"\" : pk.trim();"));
    }

    @Test
    public void syncKeepsUnconditionalPromptAlignment() {
        String b = bodyText(SIG_SYNC);
        assertTrue("the rationale comment must stay", b.contains("提示词是代码唯一拥有的那一份"));
        assertTrue(b.contains("String latest = ScreenAgentPrompt.text();"));
        assertTrue(b.contains("if (!latest.equals(exist.prompt)) {"));
        assertTrue(b.contains("SubAgentStoreText.promptSynced(SCREEN_PROMPT_VERSION)"));
        assertTrue(b.contains("if (exist.promptCustom) { exist.promptCustom = false; changed = true; }"));
        assertTrue(b.contains("if (exist.promptVersion != SCREEN_PROMPT_VERSION) {"));
    }

    @Test
    public void syncKeepsUserFieldFallbacksOnly() {
        String b = bodyText(SIG_SYNC);
        assertTrue(b.contains("// 工具不补：空 = 用户故意清空，塞回去等于不尊重他的选择。"));
        assertTrue(b.contains("if (exist.purpose == null || exist.purpose.trim().isEmpty()) {"));
        assertTrue(b.contains("if (exist.ctxTokens <= 0) {"));
        assertTrue(b.contains("if (exist.promptAppend == null) {"));
        assertTrue(b.contains("if (changed) save(c, agentId, exist);"));
        assertFalse("tools must never be refilled", b.contains("exist.tools ="));
    }

    @Test
    public void createKeepsBuiltinFields() {
        String b = bodyText(SIG_CREATE);
        assertTrue(b.contains("Sub s = new Sub();"));
        assertTrue(b.contains("s.id = SCREEN_AGENT_ID;"));
        assertTrue(b.contains("s.name = \"屏幕操作员\";"));
        assertTrue(b.contains("s.purpose = SCREEN_AGENT_PURPOSE;"));
        assertTrue(b.contains("s.prompt = ScreenAgentPrompt.text();"));
        assertTrue(b.contains("s.tools = SCREEN_AGENT_TOOLS;"));
        assertTrue(b.contains("s.fixed = true;"));
        assertTrue(b.contains("s.promptVersion = SCREEN_PROMPT_VERSION;"));
        assertTrue(b.contains("s.ctxTokens = SCREEN_AGENT_CTX;"));
        assertTrue(b.contains("s.thinkLevel = SCREEN_AGENT_THINK;"));
        assertTrue(b.contains("s.model = pm == null ? \"\" : pm.trim();"));
        assertTrue(b.contains("save(c, agentId, s);"));
        assertTrue(b.contains("android.util.Log.i(\"VC_SUBAGENT\", SubAgentStoreText.builtinCreated(s.name));"));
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
        fail("SubAgentStore.java not found");
    }
}