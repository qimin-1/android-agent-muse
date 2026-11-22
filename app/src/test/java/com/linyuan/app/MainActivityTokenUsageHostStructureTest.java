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
 * 锁住第 212 轮对 MainActivity.tokenUsageHost 的改造：原来 62 行方法体里直接 `return new
 * TokenUsageDialog.Host() { … }` 匿名实现，现在方法只 `return new ChatTokenUsageHost();`，实现搬成
 * 带名字的私有内部类，预览开关的三个暂存字段跟着类走。
 *
 * <p>用量弹窗的每一项数字都来自这里：自存预算兜底 10 万、上下文上限、自报 token 的内存/偏好双读、
 * 预览前后要保存并恢复三个全局开关、历史用量要走发送预算估算。少一项，弹窗就会显示 0 或把预览开关漏改。
 */
public class MainActivityTokenUsageHostStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String SIG = "    private TokenUsageDialog.Host tokenUsageHost() {";

    private static final String SIG_CLASS =
            "    private final class ChatTokenUsageHost implements TokenUsageDialog.Host {";

    private static final String[] MAIN = {
            "return new ChatTokenUsageHost();",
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
        fail("MainActivity.java not found from " + new File("").getAbsolutePath());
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
        assertTrue("declaration not found: " + sig.trim(), hit >= 0);
        return hit;
    }

    private static List<String> bodyAt(List<String> lines, int decl) {
        int depth = 0;
        for (int j = decl; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(decl + 1, j);
        }
        throw new AssertionError("unterminated block at line " + (decl + 1));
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
    public void accessorOnlyReturnsTheNamedHost() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("tokenUsageHost must stay tiny (was 62 lines): " + b.size(), b.size() <= 4);
        assertEquals("accessor statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void accessorNoLongerHoldsTheAnonymousBody() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("accessor must not declare the host inline", all.contains("new TokenUsageDialog.Host()"));
        assertFalse("accessor must not estimate tokens", all.contains("estimateTokens("));
    }

    @Test
    public void namedHostFollowsTheAccessor() {
        List<String> lines = sourceLines();
        assertTrue("named host must follow the accessor",
                signatureAt(lines, SIG_CLASS) > signatureAt(lines, SIG));
        int decl = 0;
        for (String l : lines) {
            if (l.equals(SIG_CLASS)) decl++;
        }
        assertEquals("decl count", 1, decl);
    }

    @Test
    public void hostKeepsConversationAndBudgets() {
        String b = bodyText(SIG_CLASS);
        assertTrue(b.contains("@Override public Activity activity() { return MainActivity.this; }"));
        assertTrue(b.contains("@Override public boolean darkTheme() { return isDarkTheme(); }"));
        assertTrue(b.contains("@Override public long conversationId() { return currentConversationId; }"));
        assertTrue(b.contains("settings.selfStoreBudgetTokens > 0 ? settings.selfStoreBudgetTokens : 100000"));
        assertTrue(b.contains("@Override public int contextLimit() { return settings.contextBudgetTokens; }"));
    }

    @Test
    public void reportedTokensFallBackToPrefs() {
        String b = bodyText(SIG_CLASS);
        assertTrue(b.contains("lastContextTokens > 0 ? lastContextTokens"));
        assertTrue(b.contains("getSharedPreferences(PREFS, MODE_PRIVATE).getInt(\"lastContextTokens\", 0)"));
    }

    @Test
    public void previewSavesAndRestoresAllThreeFlags() {
        String b = bodyText(SIG_CLASS);
        assertTrue(b.contains("private boolean prevNoSide;"));
        assertTrue(b.contains("private String prevOverride;"));
        assertTrue(b.contains("private boolean prevKw;"));
        assertTrue(b.contains("prevNoSide = previewNoSideEffects;"));
        assertTrue(b.contains("prevOverride = previewPromptOverride;"));
        assertTrue(b.contains("prevKw = previewKnowledgeKeywordOnly;"));
        assertTrue(b.contains("previewNoSideEffects = true;"));
        assertTrue(b.contains("previewPromptOverride = null;"));
        assertTrue(b.contains("previewKnowledgeKeywordOnly = false;"));
        assertTrue(b.contains("previewNoSideEffects = prevNoSide;"));
        assertTrue(b.contains("previewPromptOverride = prevOverride;"));
        assertTrue(b.contains("previewKnowledgeKeywordOnly = prevKw;"));
    }

    @Test
    public void everySegmentEstimatorIsStillWired() {
        String b = bodyText(SIG_CLASS);
        for (String member : new String[]{
                "awarenessTokens", "systemPromptTokens", "keywordOnlyKnowledge", "longTermBlockTokens",
                "selfBlockTokens", "toolDefinitionTokens", "historyTokens", "userMessageTokens",
                "messages(long convId)", "background(Runnable task)", "ui(Runnable task)", "alive()"}) {
            assertTrue("host must keep " + member, b.contains(member));
        }
        assertTrue(b.contains("AiClient.estimateSentHistoryTokens(buildContextByTokenBudget(lastUserId, false))"));
        assertTrue(b.contains("estimateTokens(buildAllTools().toString())"));
    }

    @Test
    public void fileStaysCrlf() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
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