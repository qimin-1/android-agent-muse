package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;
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
 * 锁住 DocsPanel 的「知识文档卡片」装配（第 172 轮把 buildKnowledgeDocCard 的 75 行
 * 按零件拆成 7 个私有方法：标题 / 副标题 / 按钮行 / 删除 / 查看 / 导出 / 发送）。
 *
 * <p>这张卡是「设置 → 文档库」里每份文档的入口：四个按钮各自带危险操作（删除不可恢复、
 * 导出写文件、发送走分享），顺序写反或把某个按钮漏挂，用户就点不到对应入口。这里钉的是
 * **主方法只做装配、七个 helper 的声明与调用次数、每段关键落点、语句条数，以及 4 空格缩进**。
 */
public class DocsPanelKnowledgeDocCardStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/DocsPanel.java";
    private static final String SIG =
            "    private View buildKnowledgeDocCard(final String title, final int chunkCount, final long createdAt) {";

    private static final String[] HELPER_SIGS = {
        "    private TextView buildDocTitleView(final String title) {",
        "    private TextView buildDocMetaView(final int chunkCount, final long createdAt) {",
        "    private LinearLayout buildDocButtonRow() {",
        "    private void addDeleteDocButton(LinearLayout row, final String title, final int chunkCount) {",
        "    private void addPeekDocButton(LinearLayout row, final String title) {",
        "    private void addSaveDocButton(LinearLayout row, final String title, final long createdAt) {",
        "    private void addShareDocButton(LinearLayout row, final String title, final long createdAt) {",
    };

    private static final String[] HELPER_NAMES = {
        "buildDocTitleView", "buildDocMetaView", "buildDocButtonRow",
        "addDeleteDocButton", "addPeekDocButton", "addSaveDocButton", "addShareDocButton",
    };

    private static final String[] MAIN_BODY = {
        "LinearLayout card = new LinearLayout(this);",
        "card.setOrientation(LinearLayout.VERTICAL);",
        "card.setBackgroundResource(R.drawable.card);",
        "card.setPadding(host.dp(14), host.dp(12), host.dp(14), host.dp(12));",
        "card.addView(this.buildDocTitleView(title));",
        "card.addView(this.buildDocMetaView(chunkCount, createdAt));",
        "LinearLayout row = this.buildDocButtonRow();",
        "this.addDeleteDocButton(row, title, chunkCount);",
        "this.addPeekDocButton(row, title);",
        "this.addSaveDocButton(row, title, createdAt);",
        "this.addShareDocButton(row, title, createdAt);",
        "card.addView(row);",
        "return card;",
    };

    private static final String[][] REQUIRED = {
        {
            "TextView titleView = new TextView(this);",
            "titleView.setText(DocsText.docTitle(title));",
            "titleView.setTextColor(host.col(R.color.text));",
            "titleView.setTextSize(14.0F);",
            "titleView.setTypeface(null, android.graphics.Typeface.BOLD);",
            "return titleView;",
        },
        {
            "TextView meta = new TextView(this);",
            "String when = new SimpleDateFormat(\"yyyy-MM-dd HH:mm\", java.util.Locale.CHINA)",
            ".format(new java.util.Date(createdAt));",
            "meta.setText(DocsText.knowledgeMeta(when, chunkCount));",
            "meta.setTextColor(host.col(R.color.muted));",
            "meta.setTextSize(11.0F);",
            "meta.setPadding(0, host.dp(4), 0, 0);",
            "return meta;",
        },
        {
            "LinearLayout row = new LinearLayout(this);",
            "row.setGravity(android.view.Gravity.END);",
            "LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(",
            "ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);",
            "rlp.setMargins(0, host.dp(10), 0, 0);",
            "row.setLayoutParams(rlp);",
            "return row;",
        },
        {
            "Button del = ghostBtn(CommonLabels.delete());",
            "del.setTextColor(host.col(R.color.danger));",
            "shrinkDocBtn(del);",
            "del.setOnClickListener(v -> {",
            "host.showStyledConfirm(DocsText.deleteDocTitle(),",
            "DocsText.deleteDocMessage(title, chunkCount),",
            "CommonLabels.delete(), true, () -> {",
            "host.db().deleteKnowledgeByTitle(title);",
            "renderDocsUi();",
            "host.reloadKnowledgeUi();",
            "host.toast(DocsText.deletedDoc(title));",
            "});",
            "row.addView(del);",
        },
        {
            "Button peek = ghostBtn(DocsText.peek());",
            "peek.setTextColor(host.col(R.color.accent));",
            "shrinkDocBtn(peek);",
            "peek.setOnClickListener(v -> showKnowledgeContent(title));",
            "LinearLayout.LayoutParams p0 = new LinearLayout.LayoutParams(",
            "p0.setMarginStart(host.dp(6));",
            "row.addView(peek, p0);",
        },
        {
            "Button save = primaryBtn(DocsText.export(), host.col(R.color.onAccent));",
            "shrinkDocBtn(save);",
            "LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(",
            "p1.setMarginStart(host.dp(6));",
            "save.setOnClickListener(v -> saveKnowledgeDocToDownloads(title, createdAt));",
            "row.addView(save, p1);",
        },
        {
            "Button share = primaryBtn(DocsText.share(), host.col(R.color.onAccent));",
            "share.setBackgroundResource(R.drawable.btn_secondary);",
            "share.setTextColor(host.col(R.color.accent));",
            "shrinkDocBtn(share);",
            "LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(",
            "p2.setMarginStart(host.dp(6));",
            "share.setOnClickListener(v -> shareKnowledgeDocFile(title, createdAt));",
            "row.addView(share, p2);",
        },
    };

    // 非空行数（含 return / 收尾的 });）
    private static final int[] COUNTS = {6, 8, 7, 14, 8, 7, 9};

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return cache = readLines(f);
            File f2 = new File(dir, "app/" + REL);
            if (f2.isFile()) return cache = readLines(f2);
            dir = dir.getParentFile();
        }
        fail("DocsPanel.java not found from " + new File("").getAbsolutePath());
        return new ArrayList<String>();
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

    private static List<String> bodyOf(List<String> lines, String sig) {
        int decl = indexOfSignature(lines, sig);
        assertTrue("method not found: " + sig.trim(), decl >= 0);
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        int depth = 0;
        for (int j = open; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(open + 1, j);
        }
        throw new AssertionError("unterminated method: " + sig.trim());
    }

    private static int indexOfSignature(List<String> lines, String sig) {
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(sig)) return i;
            if (sig.endsWith(",") && lines.get(i).startsWith(sig)
                    && lines.get(i).trim().endsWith(",")) {
                return i;
            }
        }
        return -1;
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

    private static int countCalls(List<String> lines, String needle) {
        int n = 0;
        for (String l : lines) {
            if (l.contains(needle) && !l.trim().startsWith("private ")) n++;
        }
        return n;
    }

    @Test
    public void buildKnowledgeDocCardOnlyAssembles() {
        List<String> b = bodyOf(sourceLines(), SIG);
        assertTrue("buildKnowledgeDocCard must stay small (was 75 lines): " + b.size(), b.size() <= 15);
        List<String> st = new ArrayList<String>();
        for (String l : b) if (!l.trim().isEmpty()) st.add(l.trim());
        List<String> allowed = Arrays.asList(MAIN_BODY);
        for (String s : st) {
            assertTrue("unexpected statement in buildKnowledgeDocCard: " + s, allowed.contains(s));
        }
        assertEquals("buildKnowledgeDocCard statement count changed", 13, st.size());
    }

    @Test
    public void mainKeepsAssemblyOrder() {
        List<String> b = bodyOf(sourceLines(), SIG);
        int from = 0;
        for (String needle : MAIN_BODY) {
            int at = indexOfFrom(b, needle, from);
            assertTrue("statement missing or out of order: " + needle, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void everyHelperIsDeclaredOnceWithOneCall() {
        List<String> lines = sourceLines();
        for (String name : HELPER_NAMES) {
            int decl = 0;
            for (String l : lines) {
                if (l.trim().startsWith("private ") && l.contains(" " + name + "(")) decl++;
            }
            assertEquals("declaration count for " + name, 1, decl);
            assertEquals("call count for " + name, 1, countCalls(lines, name + "("));
        }
    }

    @Test
    public void helpersAreDeclaredInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = indexOfSignature(lines, SIG);
        assertTrue("buildKnowledgeDocCard not found", prev >= 0);
        for (String sig : HELPER_SIGS) {
            int at = indexOfSignature(lines, sig);
            assertTrue("helper not found after buildKnowledgeDocCard: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void eachHelperKeepsItsOriginalStatements() {
        List<String> lines = sourceLines();
        for (int i = 0; i < HELPER_SIGS.length; i++) {
            List<String> helper = bodyOf(lines, HELPER_SIGS[i]);
            int from = 0;
            for (String needle : REQUIRED[i]) {
                int at = indexOfFrom(helper, needle, from);
                assertTrue(HELPER_SIGS[i].trim() + " lost or reordered: " + needle, at >= 0);
                from = at + 1;
            }
        }
    }

    @Test
    public void helpersKeepTheirStatementCount() {
        List<String> lines = sourceLines();
        for (int i = 0; i < HELPER_SIGS.length; i++) {
            List<String> helper = bodyOf(lines, HELPER_SIGS[i]);
            int n = 0;
            for (String l : helper) if (!l.trim().isEmpty()) n++;
            assertEquals("statement count for " + HELPER_NAMES[i], COUNTS[i], n);
        }
    }

    @Test
    public void titleLooksLikeADraggableDocument() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[0]);
        int icon = indexOfFrom(b, "titleView.setText(DocsText.docTitle(title));", 0);
        int color = indexOfFrom(b, "titleView.setTextColor(host.col(R.color.text));", 0);
        int size = indexOfFrom(b, "titleView.setTextSize(14.0F);", 0);
        int bold = indexOfFrom(b, "titleView.setTypeface(null, android.graphics.Typeface.BOLD);", 0);
        assertTrue("标题要带文档图标", icon >= 0);
        assertTrue("图标之后才设颜色", color > icon);
        assertTrue("字号 14", size > color);
        assertTrue("主标题加粗", bold > size);
    }

    @Test
    public void metaShowsChunkCountAndTime() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[1]);
        int fmt = indexOfFrom(b, "new SimpleDateFormat(\"yyyy-MM-dd HH:mm\"", 0);
        int apply = indexOfFrom(b, ".format(new java.util.Date(createdAt));", 0);
        int text = indexOfFrom(b, "meta.setText(DocsText.knowledgeMeta(when, chunkCount));", 0);
        int color = indexOfFrom(b, "meta.setTextColor(host.col(R.color.muted));", 0);
        assertTrue("先格式化时间", fmt >= 0 && apply > fmt);
        assertTrue("文案要同时给出块数", text > apply);
        assertTrue("副标题用弱色", color > text);
    }

    @Test
    public void buttonRowSitsAtTheRightEdge() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[2]);
        int grav = indexOfFrom(b, "row.setGravity(android.view.Gravity.END);", 0);
        int params = indexOfFrom(b, "LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(", 0);
        int margins = indexOfFrom(b, "rlp.setMargins(0, host.dp(10), 0, 0);", 0);
        int attach = indexOfFrom(b, "row.setLayoutParams(rlp);", 0);
        assertTrue("按钮靠右", grav >= 0);
        assertTrue("再建布局参数", params > grav);
        assertTrue("上边距 10", margins > params);
        assertTrue("最后把参数挂上去", attach > margins);
    }

    @Test
    public void deleteAsksBeforeRemovingAnything() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[3]);
        int confirm = indexOfFrom(b, "host.showStyledConfirm(DocsText.deleteDocTitle(),", 0);
        int warn = indexOfFrom(b, "DocsText.deleteDocMessage(title, chunkCount),", 0);
        int wipe = indexOfFrom(b, "host.db().deleteKnowledgeByTitle(title);", 0);
        int render = indexOfFrom(b, "renderDocsUi();", 0);
        int reload = indexOfFrom(b, "host.reloadKnowledgeUi();", 0);
        int toast = indexOfFrom(b, "host.toast(DocsText.deletedDoc(title));", 0);
        int attach = indexOfFrom(b, "row.addView(del);", 0);
        assertTrue("删除必须先弹确认", confirm >= 0);
        assertTrue("确认文案要讲清不可恢复", warn > confirm);
        assertTrue("确认之后才真删", wipe > warn);
        assertTrue("删完刷本页列表", render > wipe);
        assertTrue("再通知外层刷新知识库", reload > render);
        assertTrue("最后给用户回执", toast > reload);
        assertTrue("按钮挂到行上", attach > toast);
    }

    @Test
    public void peekOpensTheContentPreview() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[4]);
        int click = indexOfFrom(b, "peek.setOnClickListener(v -> showKnowledgeContent(title));", 0);
        int margin = indexOfFrom(b, "p0.setMarginStart(host.dp(6));", 0);
        int attach = indexOfFrom(b, "row.addView(peek, p0);", 0);
        assertTrue("查看键直接打开内容预览", click >= 0);
        assertTrue("与删除键隔 6dp", margin > click);
        assertTrue("按钮挂到行上", attach > margin);
    }

    @Test
    public void saveExportsTheDocument() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[5]);
        int label = indexOfFrom(b, "primaryBtn(DocsText.export(), host.col(R.color.onAccent));", 0);
        int click = indexOfFrom(b, "save.setOnClickListener(v -> saveKnowledgeDocToDownloads(title, createdAt));", 0);
        int margin = indexOfFrom(b, "p1.setMarginStart(host.dp(6));", 0);
        int attach = indexOfFrom(b, "row.addView(save, p1);", 0);
        assertTrue("导出键用主按钮样式", label >= 0);
        assertTrue("隔 6dp", margin > label);
        assertTrue("点击走导出链路", click > margin);
        assertTrue("按钮挂到行上", attach > click);
    }

    @Test
    public void shareKeepsSecondaryStyle() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[6]);
        int label = indexOfFrom(b, "primaryBtn(DocsText.share(), host.col(R.color.onAccent));", 0);
        int bg = indexOfFrom(b, "share.setBackgroundResource(R.drawable.btn_secondary);", 0);
        int color = indexOfFrom(b, "share.setTextColor(host.col(R.color.accent));", 0);
        int click = indexOfFrom(b, "share.setOnClickListener(v -> shareKnowledgeDocFile(title, createdAt));", 0);
        int attach = indexOfFrom(b, "row.addView(share, p2);", 0);
        assertTrue("发送键文案", label >= 0);
        assertTrue("发送键是次要按钮底色", bg > label);
        assertTrue("文字用强调色", color > bg);
        assertTrue("点击走分享链路", click > color);
        assertTrue("按钮挂到行上", attach > click);
    }

    @Test
    public void noBareBlockScope() {
        for (String l : bodyOf(sourceLines(), SIG)) {
            assertTrue("bare block scope is back: " + l, !l.trim().equals("{"));
        }
    }

    @Test
    public void methodBodiesSitAtTheirBraceDepth() {
        List<String> lines = sourceLines();
        List<String> names = new ArrayList<String>();
        names.add("buildKnowledgeDocCard");
        names.addAll(Arrays.asList(HELPER_NAMES));
        for (String name : names) {
            List<Integer> bad = indentOffenders(lines, name);
            assertTrue(name + " has lines not at their brace depth: " + bad, bad.isEmpty());
        }
    }

    /**
     * 子块比开块行多 4 格，收块行与开块行同格；跨行续写（上一行以 , + = ( 结尾或以运算符开头）不查。
     * 这样删除键里「确认弹窗 + 内层 lambda」两层嵌套的收尾 }}); 也能被钉住。
     */
    private static List<Integer> indentOffenders(List<String> lines, String name) {
        int decl = -1;
        for (int i = 0; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            if ((t.startsWith("private ") || t.startsWith("public ")) && t.contains(" " + name + "(")) {
                decl = i;
            }
        }
        assertTrue("method not found: " + name, decl >= 0);
        int open = decl;
        while (!lines.get(open).trim().endsWith("{")) open++;
        List<Integer> child = new ArrayList<Integer>();
        List<Integer> opener = new ArrayList<Integer>();
        child.add(8);
        opener.add(4);
        String prev = "";
        List<Integer> bad = new ArrayList<Integer>();
        for (int i = open + 1; i < lines.size(); i++) {
            String l = lines.get(i);
            String t = l.trim();
            int ind = 0;
            while (ind < l.length() && l.charAt(ind) == ' ') ind++;
            if (t.isEmpty()) continue;
            if (t.startsWith("//") || t.startsWith("/*") || t.startsWith("*")) continue;
            boolean cont = isContinuation(prev, t);
            int lead = 0;
            while (lead < t.length() && t.charAt(lead) == '}') lead++;
            int expect = lead > 0 ? opener.get(opener.size() - 1) : child.get(child.size() - 1);
            if (!cont && ind != expect) bad.add(i + 1);
            if (lead > 0 && child.size() == 1) {
                if (ind != 4) bad.add(i + 1);
                return bad;
            }
            String body = t.substring(lead);
            int closes = lead + count(body, '}');
            int opens = count(body, '{');
            for (int k = 0; k < Math.min(closes, child.size() - 1); k++) {
                child.remove(child.size() - 1);
                opener.remove(opener.size() - 1);
            }
            for (int k = 0; k < opens; k++) {
                child.add(ind + 4);
                opener.add(ind);
            }
            prev = t;
        }
        return bad;
    }

    private static boolean isContinuation(String prev, String cur) {
        if (prev.endsWith("+") || prev.endsWith("?") || prev.endsWith(":")
                || prev.endsWith("&&") || prev.endsWith("||") || prev.endsWith("|")
                || prev.endsWith(",") || prev.endsWith("=") || prev.endsWith("(")) {
            return true;
        }
        return cur.startsWith("+") || cur.startsWith("?") || cur.startsWith(":")
                || cur.startsWith("&&") || cur.startsWith("||") || cur.startsWith("|")
                || cur.startsWith(".");
    }
}
