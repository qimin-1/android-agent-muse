package com.linyuan.app;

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
 * 锁住第 452 轮把记忆库单块的排序/预算/标题拼装搬到 core/MemoryStoreBlock：
 * MainActivity 只负责取库、算显示分与 token、把注入 id 交回既有登记逻辑。
 */
public class MemoryStoreBlockStructureTest {

    private static final String MAIN = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String HELPER = "src/main/java/com/linyuan/app/core/MemoryStoreBlock.java";

    private static final String SIG =
            "    private String buildStoreBlock(String store, String title, int budget) {";

    private static File find(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) return f;
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static String read(String rel) {
        try {
            return new String(Files.readAllBytes(find(rel).toPath()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static String bodyText(String sig) {
        String src = read(MAIN).replace("\r\n", "\n");
        List<String> lines = new ArrayList<>();
        for (String line : src.split("\n", -1)) lines.add(line);
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(sig)) {
                if (hit >= 0) fail("signature appears more than once: " + sig.trim());
                hit = i;
            }
        }
        assertTrue("method not found: " + sig.trim(), hit >= 0);
        int depth = 0;
        StringBuilder body = new StringBuilder();
        for (int i = hit; i < lines.size(); i++) {
            String line = lines.get(i);
            depth += count(line, '{') - count(line, '}');
            if (i > hit) body.append(line).append('\n');
            if (depth == 0 && i > hit) break;
        }
        return body.toString();
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    @Test
    public void mainDelegatesSortingBudgetAndHeader() {
        String b = bodyText(SIG);
        assertTrue(b.contains("com.linyuan.app.core.MemoryStoreBlock.Item("));
        assertTrue(b.contains("displayScore(it), estimateTokens(it.content)"));
        assertTrue(b.contains(
                "com.linyuan.app.core.MemoryStoreBlock.build(title, budget, planned)"));
        assertTrue(b.contains("lastInjectedMemoryIds.addAll(plan.injectedIds)"));
        assertTrue(b.contains("return plan.text;"));
        assertFalse(b.contains("pinned != b.pinned"));
        assertFalse(b.contains("tokens used"));
        assertFalse(b.contains("body.append(\"- \")"));
        assertFalse(b.contains("lastInjectedMemoryIds.add(it.id)"));
    }

    @Test
    public void helperStaysPureAndExposesItsApi() {
        String src = read(HELPER);
        assertFalse(src.contains("android."));
        assertFalse(src.contains("AppDatabase"));
        assertFalse(src.contains("MainActivity"));
        assertTrue(src.contains("public static Plan build(String title, int budget, List<Item> items)"));
        assertTrue(src.contains("public final List<Long> injectedIds;"));
        assertTrue(src.contains("public final int used;"));
        assertTrue(src.contains("public final int included;"));
    }
}