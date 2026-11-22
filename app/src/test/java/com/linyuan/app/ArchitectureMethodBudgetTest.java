package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * 第 350 轮：方法体预算守卫。
 *
 * <p>把 ARCHITECTURE §5.7 的「明确不拆」清单变成可执行断言：扫描
 * {@code app/src/main/java} 下所有 Java 文件（先剥字符串/字符/注释，保留行号），
 * 统计每个方法体（不含签名行与收尾 {@code }}）的行数；任何 ≥55 行的方法都必须在
 * {@link #ALLOWED} 里登记，且清单里不允许有失效条目。这样后续再动代码时，
 * 「新长出的一段长方法」会在单测里立刻暴露，而不是靠人工重扫。
 *
 * <p>口径与 §4.1 一致：文本块、字符串里的花括号不参与配对；匿名类里的方法单独统计。
 */
public class ArchitectureMethodBudgetTest {

    private static final int BUDGET = 55;

    /**
     * §5.7 例外清单（2026-11-22 重扫的 28 处；公开树不含 EdgeTts/EdgeTtsDrm）。键 = 文件名#方法名。
     * 新增条目必须同时改 ARCHITECTURE §5.7 并写明理由。
     */
    private static final String[] ALLOWED = {
            "DbSchema#applyV11ToV41GroupChat",
            "DbSchema#applyV42ToV55Columns",
            "DbSchema#applyRecentVersions",
            "DbSchema#applyV2ToV9Schema",
            "DbSchema#createGroupChatTables",
            "TechCardDrawable#draw",
            "BallWaveView#onDraw",
            "RippleView#onDraw",
            "AutoReplyService#buildAutoReplyTools",
            "ToolRegistry#addBrowserPageTools",
            "ToolRegistry#addMemoryCoreTools",
            "ToolRegistry#addDocImageTools",
            "ToolRegistry#addPhoneStatusTools",
            "ToolRegistry#addAccessibilityTools",
            "AssistantPromptBlocks#businessWorkingLoop",
            "SystemPromptText#appendMemoryToolGuidance",
            "GmAdminToolHandler#handleAdminTool",
            "AiClient#chatWithToolsStream",
            "SubAgentRunner#buildManageTool",
            "GroupChatManager#createRoomPageHost",
            "GroupChatManager#createAdminPageHost",
            "GroupChatManager#speakMemberWithRetries",
            "GroupChatManager#runClarification",
            "GroupChatManager#runAdminFailureTakeover",
            "GroupChatManager#runDiscussionLoop",
            "GroupChatManager#runAdminOrderReview",
            "MainActivity#messageListHost",
            "MainActivity#callSessionHost",
    };

    private static File root;

    private static synchronized File root() {
        if (root != null) return root;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            if (new File(dir, "app/src/main/java").isDirectory()) {
                root = dir;
                return dir;
            }
            dir = dir.getParentFile();
        }
        fail("repo root not found from " + new File("").getAbsolutePath());
        return null;
    }

    @Test
    public void everyMethodOverBudgetIsRegistered() throws Exception {
        List<String> over = new ArrayList<String>();
        for (File f : javaSources(new File(root(), "app/src/main/java"))) {
            String raw = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            over.addAll(overBudget(f.getName().replace(".java", ""), strip(raw)));
        }
        Set<String> allowed = new LinkedHashSet<String>(Arrays.asList(ALLOWED));
        List<String> unexpected = new ArrayList<String>();
        for (String sig : over) if (!allowed.contains(sig)) unexpected.add(sig);
        assertEquals("新出现 ≥" + BUDGET + " 行的方法，要么拆掉，要么登记进 §5.7：" + unexpected,
                0, unexpected.size());
    }

    @Test
    public void allowlistHasNoStaleEntry() throws Exception {
        Set<String> found = new LinkedHashSet<String>();
        for (File f : javaSources(new File(root(), "app/src/main/java"))) {
            String raw = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            found.addAll(overBudget(f.getName().replace(".java", ""), strip(raw)));
        }
        for (String sig : ALLOWED) {
            assertTrue("§5.7 登记已失效（方法变短或改名），请从清单移除：" + sig, found.contains(sig));
        }
        assertEquals("§5.7 当前应有 28 处 ≥" + BUDGET + " 行的方法", 28, ALLOWED.length);
    }

    private static List<File> javaSources(File dir) {
        List<File> out = new ArrayList<File>();
        collect(dir, out);
        return out;
    }

    private static void collect(File dir, List<File> out) {
        File[] kids = dir.listFiles();
        if (kids == null) return;
        Arrays.sort(kids);
        for (File f : kids) {
            if (f.isDirectory()) collect(f, out);
            else if (f.getName().endsWith(".java")) out.add(f);
        }
    }

    /**
     * 把 Java 源码里的字符串、字符与注释替换成空格，但保留换行，避免字面量里的
     * 花括号/方法名干扰统计。
     */
    static String strip(String raw) {
        StringBuilder out = new StringBuilder(raw.length());
        int i = 0;
        int n = raw.length();
        while (i < n) {
            char c = raw.charAt(i);
            if (c == '"') {
                if (raw.startsWith("\"\"\"", i)) {
                    int j = raw.indexOf("\"\"\"", i + 3);
                    j = j < 0 ? n : j + 3;
                    blank(raw, i, j, out);
                    i = j;
                } else {
                    int j = i + 1;
                    while (j < n) {
                        char d = raw.charAt(j);
                        if (d == '\\') {
                            j += 2;
                            continue;
                        }
                        if (d == '"') {
                            j++;
                            break;
                        }
                        j++;
                    }
                    blank(raw, i, Math.min(j, n), out);
                    i = j;
                }
            } else if (c == '\'') {
                int j = i + 1;
                while (j < n) {
                    char d = raw.charAt(j);
                    if (d == '\\') {
                        j += 2;
                        continue;
                    }
                    if (d == '\'') {
                        j++;
                        break;
                    }
                    j++;
                }
                blank(raw, i, Math.min(j, n), out);
                i = j;
            } else if (c == '/' && i + 1 < n && raw.charAt(i + 1) == '/') {
                int j = raw.indexOf('\n', i);
                if (j < 0) j = n;
                blank(raw, i, j, out);
                i = j;
            } else if (c == '/' && i + 1 < n && raw.charAt(i + 1) == '*') {
                int j = raw.indexOf("*/", i + 2);
                j = j < 0 ? n : j + 2;
                blank(raw, i, j, out);
                i = j;
            } else {
                out.append(c);
                i++;
            }
        }
        return out.toString();
    }

    private static void blank(String raw, int from, int to, StringBuilder out) {
        for (int k = from; k < to; k++) {
            out.append(raw.charAt(k) == '\n' ? '\n' : ' ');
        }
    }

    private static final Pattern DECL = Pattern.compile(
            "^([ \\t]*)((?:(?:public|private|protected|static|final|synchronized|native|abstract|strictfp)\\s+)*)"
                    + "([\\w<>\\[\\].?]+)\\s+(\\w+)\\s*\\(",
            Pattern.MULTILINE);

    /** 无修饰符的包内方法也要统计，但 `else if (` 这类关键字组合不是方法声明。 */
    private static final Set<String> NOT_METHODS = new LinkedHashSet<String>(Arrays.asList(
            "if", "for", "while", "switch", "catch", "return", "new", "assert",
            "case", "do", "else", "try", "throw", "synchronized"));

    static List<String> overBudget(String fileName, String clean) {
        List<String> out = new ArrayList<String>();
        int[] lines = lineStarts(clean);
        Matcher m = DECL.matcher(clean);
        while (m.find()) {
            String name = m.group(4);
            String type = m.group(3);
            if (NOT_METHODS.contains(name) || NOT_METHODS.contains(type)) continue;
            int brace = clean.indexOf('{', m.end());
            int semi = clean.indexOf(';', m.end());
            if (brace < 0 || (semi >= 0 && semi < brace)) continue;
            int depth = 0;
            int k = brace;
            while (k < clean.length()) {
                char ch = clean.charAt(k);
                if (ch == '{') depth++;
                else if (ch == '}') {
                    depth--;
                    if (depth == 0) break;
                }
                k++;
            }
            if (depth != 0) continue;
            int body = lineOf(lines, k) - lineOf(lines, brace) - 1;
            if (body >= BUDGET) out.add(fileName + "#" + name);
        }
        return out;
    }

    private static int[] lineStarts(String s) {
        List<Integer> starts = new ArrayList<Integer>();
        starts.add(0);
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == '\n') starts.add(i + 1);
        int[] arr = new int[starts.size()];
        for (int i = 0; i < arr.length; i++) arr[i] = starts.get(i);
        return arr;
    }

    private static int lineOf(int[] starts, int pos) {
        int lo = 0;
        int hi = starts.length - 1;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (starts[mid] <= pos) lo = mid;
            else hi = mid - 1;
        }
        return lo + 1;
    }
}