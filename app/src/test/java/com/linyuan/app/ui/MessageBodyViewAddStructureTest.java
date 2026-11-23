package com.linyuan.app.ui;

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
 * 锁住第 182 轮对 MessageBodyView.add 的拆分：原来 76 行里塞着「正文 TextView + 长回复折叠框
 * （外壳 / 标题行 / 展开收起）」三件事，现在主方法只剩 13 条语句，细节分给 buildContent /
 * buildLongReplyBox / buildLongReplyShell / buildLongReplyHeadRow。
 *
 * <p>这条链路决定每条消息长什么样：正文要不要走 Markdown、要不要可选择、标签名对不对，
 * 长回复折起来以后标题的字数、框的颜色、点一下能不能展开 —— 改坏了就是「回复不显示」或
 * 「折叠框点不开」，所以这里逐段钉住语句与顺序。
 */
public class MessageBodyViewAddStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/MessageBodyView.java";

    private static final String[] MAIN_SIG = {
        "    public static void add(Host host, LinearLayout bubble, long msgId, boolean isUser,",
        "                           boolean selfBackfill, boolean hasUpperSection, boolean longReply,",
        "                           String displayContent, String modelName) {",
    };

    private static final String[] HELPERS = {
        "buildContent", "buildLongReplyBox", "buildLongReplyShell", "buildLongReplyHeadRow",
    };


    private static final String[] MAIN = {
            "final Activity act = host.activity();",
            "final int dp = host.dp(1);",
            "if (hasUpperSection && !isUser && !selfBackfill && !longReply) {",
            "ReplyHeaderView.add(act, dp, host.col(R.color.accent),",
            "host.buildModelChip(modelName), bubble);",
            "}",
            "if (selfBackfill) return;",
            "final TextView content = buildContent(host, act, msgId, isUser, displayContent);",
            "if (!longReply) {",
            "bubble.addView(content);",
            "return;",
            "}",
            "bubble.addView(buildLongReplyBox(host, act, dp, content, displayContent, modelName));",
    };

    private static final String[][] HELPER_BODY = {
            {
                    "TextView content = new TextView(act);",
                    "content.setText(isUser ? displayContent",
                    ": MarkdownRenderer.render(displayContent, host.col(R.color.aiBubbleText),",
                    "host.col(R.color.muted), host.col(R.color.accent), false));",
                    "content.setTextColor(isUser ? host.col(R.color.userBubbleText) : host.col(R.color.aiBubbleText));",
                    "content.setTextSize(15);",
                    "content.setLineSpacing(0f, 1.18f);",
                    "content.setTextIsSelectable(!isUser);",
                    "content.setTag(\"msgText_\" + msgId);",
                    "return content;",
            },
            {
                    "final String headTitle = com.linyuan.app.AssistantText.replyHead(displayContent.length());",
                    "final LinearLayout box = buildLongReplyShell(host, act, dp);",
                    "final TextView head = new TextView(act);",
                    "head.setText(headTitle + \"  ▾\");",
                    "head.setTextColor(host.col(R.color.accent));",
                    "head.setTextSize(12);",
                    "head.setTypeface(null, Typeface.BOLD);",
                    "head.setPadding(0, dp * 2, 0, dp * 2);",
                    "box.addView(buildLongReplyHeadRow(host, act, dp, head, modelName));",
                    "final View scroller = host.wrapLiveScroll(content, 460);",
                    "box.addView(scroller);",
                    "final boolean[] open = {true};",
                    "head.setOnClickListener(v -> {",
                    "open[0] = !open[0];",
                    "scroller.setVisibility(open[0] ? View.VISIBLE : View.GONE);",
                    "head.setText(headTitle + (open[0] ? \"  ▴\" : \"  ▾\"));",
                    "});",
                    "return box;",
            },
            {
                    "LinearLayout box = new LinearLayout(act);",
                    "box.setOrientation(LinearLayout.VERTICAL);",
                    "GradientDrawable boxBg = new GradientDrawable();",
                    "boxBg.setColor(0x0A2F6BE6);",
                    "boxBg.setCornerRadius(dp * 10);",
                    "boxBg.setStroke(dp, host.fade(host.col(R.color.border), 0xFF));",
                    "box.setBackground(boxBg);",
                    "box.setPadding(dp * 10, dp * 6, dp * 10, dp * 6);",
                    "LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(",
                    "ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);",
                    "boxLp.setMargins(0, 0, 0, dp * 6);",
                    "box.setLayoutParams(boxLp);",
                    "return box;",
            },
            {
                    "LinearLayout headRow = new LinearLayout(act);",
                    "headRow.setOrientation(LinearLayout.HORIZONTAL);",
                    "headRow.setGravity(Gravity.CENTER_VERTICAL);",
                    "headRow.setLayoutParams(new LinearLayout.LayoutParams(",
                    "ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));",
                    "headRow.addView(head);",
                    "View hspacer = new View(act);",
                    "headRow.addView(hspacer, new LinearLayout.LayoutParams(0, 1, 1f));",
                    "LinearLayout.LayoutParams hChipLp = new LinearLayout.LayoutParams(",
                    "ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);",
                    "hChipLp.setMarginStart(dp * 6);",
                    "headRow.addView(host.buildModelChip(modelName), hChipLp);",
                    "return headRow;",
            },
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        return cache = readLines(sourceFile());
    }

    private static File sourceFile() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return f;
            File f2 = new File(dir, "app/" + REL);
            if (f2.isFile()) return f2;
            dir = dir.getParentFile();
        }
        fail("MessageBodyView.java not found from " + new File("").getAbsolutePath());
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

    private static int signatureAt(List<String> lines, String[] sig) {
        int hit = -1;
        for (int i = 0; i + sig.length <= lines.size(); i++) {
            boolean same = true;
            for (int k = 0; k < sig.length; k++) {
                if (!lines.get(i + k).equals(sig[k])) {
                    same = false;
                    break;
                }
            }
            if (same) {
                if (hit >= 0) fail("signature appears more than once: " + sig[0].trim());
                hit = i;
            }
        }
        assertTrue("method not found: " + sig[0].trim(), hit >= 0);
        return hit;
    }

    /** 方法体：不含方法自己的收尾 }。 */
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

    private static List<String> bodyOf(List<String> lines, String[] sig) {
        return bodyAt(lines, signatureAt(lines, sig));
    }

    private static int declIndex(List<String> lines, String name) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            if (t.startsWith("private static ") && t.contains(" " + name + "(")) {
                if (hit >= 0) fail("helper declared twice: " + name);
                hit = i;
            }
        }
        assertTrue("helper not found: " + name, hit >= 0);
        return hit;
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == c) n++;
        return n;
    }

    private static int indexOfFrom(List<String> lines, String needle, int from) {
        for (int i = from; i < lines.size(); i++) {
            if (lines.get(i).contains(needle)) return i;
        }
        return -1;
    }

    private static List<String> statements(List<String> body) {
        List<String> out = new ArrayList<String>();
        for (String l : body) if (!l.trim().isEmpty()) out.add(l.trim());
        return out;
    }

    private static void assertInOrder(List<String> body, String... needles) {
        int from = 0;
        for (String needle : needles) {
            int at = indexOfFrom(body, needle, from);
            assertTrue("missing or out of order: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void mainIsAShortSkeleton() {
        List<String> b = bodyOf(sourceLines(), MAIN_SIG);
        assertTrue("add must stay small (was 76 lines): " + b.size(), b.size() <= 20);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainKeepsItsBlankLineLayout() {
        List<String> b = bodyOf(sourceLines(), MAIN_SIG);
        List<Integer> blanks = new ArrayList<Integer>();
        for (int i = 0; i < b.size(); i++) if (b.get(i).trim().isEmpty()) blanks.add(i);
        assertEquals("分段空行的位置变了", Arrays.asList(2, 7, 9), blanks);
    }

    @Test
    public void mainNoLongerBuildsTheBubbleItself() {
        String all = String.join("\n", bodyOf(sourceLines(), MAIN_SIG));
        assertFalse("main must not create views", all.contains("new TextView("));
        assertFalse("main must not paint the fold box", all.contains("GradientDrawable"));
        assertFalse("main must not wire the toggle", all.contains("setOnClickListener"));
        assertFalse("main must not paint the fold box", all.contains("0x0A2F6BE6"));
        assertFalse("main must not build the fold head row", all.contains("buildLongReplyHeadRow("));
    }

    @Test
    public void mainStillDecidesHeaderAndFold() {
        List<String> b = statements(bodyOf(sourceLines(), MAIN_SIG));
        assertInOrder(b,
                "if (hasUpperSection && !isUser && !selfBackfill && !longReply) {",
                "ReplyHeaderView.add(act, dp, host.col(R.color.accent),",
                "if (selfBackfill) return;",
                "final TextView content = buildContent(host, act, msgId, isUser, displayContent);",
                "if (!longReply) {",
                "bubble.addView(content);",
                "bubble.addView(buildLongReplyBox(host, act, dp, content, displayContent, modelName));");
    }

    @Test
    public void everyHelperIsDeclaredOnceAndCalledOnce() {
        List<String> lines = sourceLines();
        for (int h = 0; h < HELPERS.length; h++) {
            String name = HELPERS[h];
            int decl = 0;
            int calls = 0;
            for (String l : lines) {
                String t = l.trim();
                if (t.startsWith("private static ") && t.contains(" " + name + "(")) decl++;
                if (t.contains(name + "(") && !t.startsWith("private static ")) calls++;
            }
            assertEquals("decl count for " + name, 1, decl);
            assertEquals("call count for " + name, 1, calls);
        }
    }

    @Test
    public void helperBodiesArePinned() {
        List<String> lines = sourceLines();
        for (int h = 0; h < HELPERS.length; h++) {
            String name = HELPERS[h];
            List<String> got = statements(bodyAt(lines, declIndex(lines, name)));
            assertEquals("body of " + name + " changed", Arrays.asList(HELPER_BODY[h]), got);
        }
    }

    @Test
    public void helpersAreDeclaredInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, MAIN_SIG);
        for (String name : HELPERS) {
            int at = declIndex(lines, name);
            assertTrue(name + " must be declared after the previous step", at > prev);
            prev = at;
        }
    }

    @Test
    public void contentKeepsMarkdownAndTag() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private static TextView buildContent(Host host, Activity act, long msgId, boolean isUser,"});
        assertInOrder(b,
                "TextView content = new TextView(act);",
                "content.setText(isUser ? displayContent",
                ": MarkdownRenderer.render(displayContent, host.col(R.color.aiBubbleText),",
                "content.setTextColor(isUser ? host.col(R.color.userBubbleText) : host.col(R.color.aiBubbleText));",
                "content.setTextSize(15);",
                "content.setLineSpacing(0f, 1.18f);",
                "content.setTextIsSelectable(!isUser);",
                "content.setTag(\"msgText_\" + msgId);",
                "return content;");
    }

    @Test
    public void foldBoxKeepsItsTitleAndToggle() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private static LinearLayout buildLongReplyBox(Host host, Activity act, int dp, TextView content,"});
        assertInOrder(b,
                "final String headTitle = com.linyuan.app.AssistantText.replyHead(displayContent.length());",
                "final TextView head = new TextView(act);",
                "head.setText(headTitle + \"  ▾\");",
                "final View scroller = host.wrapLiveScroll(content, 460);",
                "final boolean[] open = {true};",
                "open[0] = !open[0];",
                "scroller.setVisibility(open[0] ? View.VISIBLE : View.GONE);",
                "head.setText(headTitle + (open[0] ? \"  ▴\" : \"  ▾\"));",
                "return box;");
    }

    @Test
    public void foldShellKeepsItsColors() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private static LinearLayout buildLongReplyShell(Host host, Activity act, int dp) {"});
        assertInOrder(b,
                "box.setOrientation(LinearLayout.VERTICAL);",
                "boxBg.setColor(0x0A2F6BE6);",
                "boxBg.setCornerRadius(dp * 10);",
                "boxBg.setStroke(dp, host.fade(host.col(R.color.border), 0xFF));",
                "box.setPadding(dp * 10, dp * 6, dp * 10, dp * 6);",
                "boxLp.setMargins(0, 0, 0, dp * 6);",
                "return box;");
    }

    @Test
    public void headRowKeepsTheModelChip() {
        List<String> b = bodyOf(sourceLines(), new String[]{
            "    private static LinearLayout buildLongReplyHeadRow(Host host, Activity act, int dp,"});
        assertInOrder(b,
                "headRow.setOrientation(LinearLayout.HORIZONTAL);",
                "headRow.setGravity(Gravity.CENTER_VERTICAL);",
                "headRow.addView(head);",
                "headRow.addView(hspacer, new LinearLayout.LayoutParams(0, 1, 1f));",
                "hChipLp.setMarginStart(dp * 6);",
                "headRow.addView(host.buildModelChip(modelName), hChipLp);",
                "return headRow;");
    }

    @Test
    public void noBareBlockScope() {
        for (String l : bodyOf(sourceLines(), MAIN_SIG)) {
            assertFalse("bare block scope is back", l.trim().equals("{"));
        }
    }

    @Test
    public void fileStaysLfOnly() {
        try {
            String text = new String(Files.readAllBytes(sourceFile().toPath()), StandardCharsets.UTF_8);
            assertFalse("MessageBodyView.java must stay LF-only", text.indexOf('\r') >= 0);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void methodBodiesSitAtTheirBraceDepth() {
        List<String> lines = sourceLines();
        List<Integer> bad = indentOffenders(lines, signatureAt(lines, MAIN_SIG));
        assertTrue("add: " + bad, bad.isEmpty());
        for (String name : HELPERS) {
            bad = indentOffenders(lines, declIndex(lines, name));
            assertTrue(name + ": " + bad, bad.isEmpty());
        }
    }

    /** 4 空格一档，子块 = 语句首行 + 4，收块行 = 开块行；跨行续写不查缩进。 */
    private static List<Integer> indentOffenders(List<String> lines, int decl) {
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        List<Integer> child = new ArrayList<Integer>();
        List<Integer> opener = new ArrayList<Integer>();
        child.add(8);
        opener.add(4);
        String prev = "";
        int stmtInd = 8;
        List<Integer> bad = new ArrayList<Integer>();
        for (int i = open + 1; i < lines.size(); i++) {
            String l = lines.get(i);
            String t = l.trim();
            int ind = 0;
            while (ind < l.length() && l.charAt(ind) == ' ') ind++;
            if (t.isEmpty()) continue;
            boolean comment = t.startsWith("//") || t.startsWith("/*") || t.startsWith("*");
            boolean cont = !comment && prev != "" && !prev.endsWith(";")
                    && !prev.endsWith("{") && !prev.endsWith("}");
            if (!cont) stmtInd = ind;
            int lead = 0;
            while (lead < t.length() && t.charAt(lead) == '}') lead++;
            int expect = lead > 0 ? opener.get(opener.size() - 1) : child.get(child.size() - 1);
            if (!cont && ind != expect) bad.add(i + 1);
            if (lead > 0 && child.size() == 1) {
                if (ind != 4) bad.add(i + 1);
                return bad;
            }
            String body = t.substring(lead);
            for (int k = 0; k < Math.min(lead, child.size() - 1); k++) {
                child.remove(child.size() - 1);
                opener.remove(opener.size() - 1);
            }
            int net = count(body, '{') - count(body, '}');
            if (net > 0) {
                for (int k = 0; k < net; k++) {
                    child.add(stmtInd + 4);
                    opener.add(stmtInd);
                }
            } else if (net < 0) {
                for (int k = 0; k < Math.min(-net, child.size() - 1); k++) {
                    child.remove(child.size() - 1);
                    opener.remove(opener.size() - 1);
                }
            }
            prev = comment ? "" : t;
        }
        return bad;
    }
}
