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
 * 锁住第 192 轮对 MainActivity.handleMiscTool(String, JSONObject, boolean) 的拆分：原来 71 行里
 * 连做「六组执行器轮流认领 → 保存文档 → 记忆三件套 → 感知树 → 未知工具兜底」，现在主方法只做三层
 * 编排，细节分给 handleDelegatedTool / handleMemoryMiscTool。
 *
 * <p>这张分发表决定「模型说出的工具名到底落到哪个执行器」：认领顺序、记忆工具的助手侧守卫、
 * 末尾的未知工具兜底，任何一处变动都会让工具调用悄悄换家或直接失败，因此逐条钉死。
 */
public class MainActivityMiscToolStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ToolDispatchPanel.java";

    private static final String MAIN_FILE = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String SIG_MAIN =
            "    String handleMiscTool(String name, JSONObject args, boolean assistant) throws Exception {";

    private static final String SIG_DELEGATED =
            "    private String handleDelegatedTool(String name, JSONObject args, boolean assistant) throws Exception {";

    private static final String SIG_MEMORY =
            "    private String handleMemoryMiscTool(String name, JSONObject args, boolean assistant) throws Exception {";

    private static final String[] MAIN = {
            "String delegated = handleDelegatedTool(name, args, assistant);",
            "if (delegated != null) return delegated;",
            "if (\"save_document\".equals(name)) {",
            "return DocumentToolHandler.handle(documentTools(), args);",
            "}",
            "String memory = handleMemoryMiscTool(name, args, assistant);",
            "if (memory != null) return memory;",
            "// 感知树（用户 2026-10-13 要求）：手机档案树。两侧都用全套。",
            "if (\"perception\".equals(name)) {",
            "return PerceptionStore.handleTool(db, args);",
            "}",
            "return toolErr(com.linyuan.app.core.ToolReplyText.unknownTool());",
    };

    private static final String[] DELEGATED = {
            "if (IntentToolHandler.handles(name)) {",
            "return IntentToolHandler.handle(intentTools(), name, args);",
            "}",
            "if (BrowserToolHandler.handles(name)) {",
            "return BrowserToolHandler.handle(browserTools(), name, args);",
            "}",
            "if (MapToolHandler.handles(name)) {",
            "return MapToolHandler.handle(mapTools(), name, args);",
            "}",
            "if (PhoneQueryToolHandler.handles(name)) {",
            "return PhoneQueryToolHandler.handle(phoneQueryTools(), name, args);",
            "}",
            "if (HistoryToolHandler.handles(name)) {",
            "return HistoryToolHandler.handle(historyTools(assistant), name, args);",
            "}",
            "if (GroupReadToolHandler.handles(name)) {",
            "return GroupReadToolHandler.handle(groupReadTools(), name, args);",
            "}",
            "return null;",
    };

    private static final String[] MEMORY = {
            "if (\"manage_memory\".equals(name)) {",
            "// 2026-10-13 用户要求：主对话恢复这个工具——查看/修改/删除随时可用，新增只在用户",
            "// 点名要求时用（由工具描述与提示词约束，不靠\"不给工具\"）。通话中的旧禁令也一并去掉：",
            "// 整理模型只读聊天记录、看不到当场从屏幕读到的内容，而用户会当场说\"帮我存下这个号码\"；",
            "// 且写库现在是纯本地插入，不再有额外的模型调用。",
            "// 不能走 storeFor(…, false)：它对非助手侧恒定返回 \"memory\"",
            "//（那是给注入用的语义），主对话侧由 MemoryPlans.manage 按 target 直接定 store。",
            "return MemoryToolHandler.manage(memoryTools(),",
            "MemoryPlans.manage(assistant,",
            "args.optString(\"target\", \"\"),",
            "args.optString(\"category\", \"\"),",
            "longTermBudget(), assistantPartitionBudget(),",
            "settings.selfStoreBudgetTokens),",
            "args);",
            "}",
            "if (\"self_note\".equals(name)) {",
            "// 同 manage_memory：只有助手侧有这本笔记，主对话清单里没有它。",
            "if (!assistant) {",
            "return toolErr(com.linyuan.app.core.ToolReplyText.noteNotInMainChat());",
            "}",
            "return MemoryToolHandler.manage(memoryTools(),",
            "MemoryPlans.selfNote(args.optString(\"category\", \"\").trim(),",
            "settings.selfStoreBudgetTokens),",
            "args);",
            "}",
            "// 记忆库只读查看（助手专属；用户 2026-10-13 定：助手能看用户侧记忆、不能改）。",
            "// 实现上只有\"读\"这一条路——没有任何写分支，只读保证不靠调用方自律。",
            "if (\"read_memory_library\".equals(name)) {",
            "if (!assistant) return toolErr(com.linyuan.app.core.ToolReplyText.memoryLibraryAssistantOnly());",
            "return MemoryToolHandler.readLibrary(memoryTools(), args);",
            "}",
            "return null;",
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return cache = hostless(readLines(f));
            dir = dir.getParentFile();
        }
        fail("MainActivity.java not found from " + new File("").getAbsolutePath());
        return null;
    }

    /** L-011：外提后的宿主前缀 a. 在断言层面还原。 */
    private static List<String> hostless(List<String> lines) {
        List<String> out = new ArrayList<String>();
        for (String l : lines) out.add(l.replaceAll("(?<![\\w])a\\.", ""));
        return out;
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

    @Test
    public void mainKeepsOnlyTheThreeStageDispatch() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG_MAIN));
        assertTrue("handleMiscTool must stay small (was 71 lines): " + b.size(), b.size() <= 20);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerCarriesTheHandlerBodies() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG_MAIN)));
        assertFalse("main must not know handler classes", all.contains("ToolHandler.handles("));
        assertFalse("main must not build memory plans", all.contains("MemoryPlans."));
        assertFalse("main must not register memory tools", all.contains("memoryTools()"));
    }

    @Test
    public void delegatedHandlersKeepTheirClaimOrder() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG_DELEGATED));
        assertEquals("delegation order changed", Arrays.asList(DELEGATED), statements(b));

        String all = String.join("\n", b);
        int last = -1;
        for (String name : new String[]{"IntentToolHandler", "BrowserToolHandler", "MapToolHandler",
                "PhoneQueryToolHandler", "HistoryToolHandler", "GroupReadToolHandler"}) {
            int at = all.indexOf("if (" + name + ".handles(name))");
            assertTrue(name + " must claim tools in order", at > last);
            last = at;
        }
    }

    @Test
    public void memoryToolsKeepTheirAssistantGuards() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG_MEMORY));
        assertEquals("memory dispatch changed", Arrays.asList(MEMORY), statements(b));

        String all = String.join("\n", b);
        int manageAt = all.indexOf("if (\"manage_memory\".equals(name))");
        int selfAt = all.indexOf("if (\"self_note\".equals(name))");
        int libAt = all.indexOf("if (\"read_memory_library\".equals(name))");
        assertTrue(manageAt >= 0 && selfAt > manageAt && libAt > selfAt);

        // manage_memory 两侧都能用（不给守卫），笔记与记忆库只属于助手。
        String manageBlock = all.substring(manageAt, selfAt);
        assertFalse("manage_memory must stay available on both sides",
                manageBlock.contains("if (!assistant)"));
        String selfBlock = all.substring(selfAt, libAt);
        assertTrue(selfBlock.contains("if (!assistant) {"));
        String libBlock = all.substring(libAt);
        assertTrue(libBlock.contains("if (!assistant) return toolErr("));
    }

    @Test
    public void helpersReturnNullSoTheChainCanContinue() {
        List<String> delegated = statements(
                bodyAt(sourceLines(), signatureAt(sourceLines(), SIG_DELEGATED)));
        List<String> memory = statements(
                bodyAt(sourceLines(), signatureAt(sourceLines(), SIG_MEMORY)));
        assertEquals("delegated must fall through with null",
                "return null;", delegated.get(delegated.size() - 1));
        assertEquals("memory must fall through with null",
                "return null;", memory.get(memory.size() - 1));
    }

    @Test
    public void helpersAreDeclaredOnceAndFollowMain() {
        List<String> lines = sourceLines();
        int main = signatureAt(lines, SIG_MAIN);
        int delegated = signatureAt(lines, SIG_DELEGATED);
        int memory = signatureAt(lines, SIG_MEMORY);
        assertTrue("handleDelegatedTool must follow handleMiscTool", delegated > main);
        assertTrue("handleMemoryMiscTool must follow handleDelegatedTool", memory > delegated);

        for (String name : new String[]{"handleDelegatedTool", "handleMemoryMiscTool"}) {
            int decl = 0;
            for (String l : lines) {
                String t = l.trim();
                if (t.startsWith("private ") && t.contains(" " + name + "(")) decl++;
            }
            assertEquals("decl count for " + name, 1, decl);
        }
    }

    @Test
    public void fileStaysCrlf() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, MAIN_FILE);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertTrue("MainActivity.java must stay CRLF", text.contains("\r\n"));
                    assertEquals("no bare LF lines allowed in this file",
                            text.split("\r\n", -1).length - 1, text.split("\n", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("MainActivity.java not found");
    }
}