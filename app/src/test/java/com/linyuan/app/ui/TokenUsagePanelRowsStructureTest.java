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
 * 锁住 TokenUsagePanel 的「用量明细行」装配（第 173 轮把 buildRows 的 74 行按零件拆成 5 个私有方法：
 * 备注行 / 分隔线 / 一整项 / 左边一行文字 / 底下那根条）。
 *
 * <p>这一块是「token 用量」面板里逐行列出「谁用了多少、占多少」的地方：备注行漏了会把说明当成数据行，
 * 分隔线位置错了整列会串行，百分比/条形比例算错会让用户看到的数对不上。这里钉的是
 * **主方法只做分发、五个 helper 的声明与调用次数、每段关键落点、语句条数，以及 4 空格缩进**。
 */
public class TokenUsagePanelRowsStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/TokenUsageDetailView.java";
    private static final String SIG =
            "    private static View buildRows(Activity act, float den, Data d, Pal pal, List<TechBarView> bars) {";

    private static final String[] HELPER_SIGS = {
        "    private static TextView buildNoteRow(Activity act, float den, Pal pal, Item it) {",
        "    private static View buildRowDivider(Activity act, float den, Pal pal) {",
        "    private static LinearLayout buildRowItem(Activity act, float den, Pal pal, Item it, int color,",
        "    private static LinearLayout buildRowLine(Activity act, float den, Pal pal, Item it, int color, int total) {",
        "    private static void addRowBar(LinearLayout wrap, Activity act, float den, Pal pal, Item it, int color,",
    };

    private static final String[] HELPER_NAMES = {
        "buildNoteRow", "buildRowDivider", "buildRowItem", "buildRowLine", "addRowBar",
    };

    private static final String[] MAIN_BODY = {
        "LinearLayout box = new LinearLayout(act);",
        "box.setOrientation(LinearLayout.VERTICAL);",
        "int maxTokens = 0;",
        "for (Item it : d.rows) {",
        "maxTokens = Math.max(maxTokens, it.tokens);",
        "}",
        "for (int i = 0; i < d.rows.size(); i++) {",
        "Item it = d.rows.get(i);",
        "if (it.note) {",
        "box.addView(buildNoteRow(act, den, pal, it), lp(-1, -2));",
        "continue;",
        "}",
        "int color = it.sub ? pal.subColorOf(it.role) : pal.colorOf(it.role);",
        "if (i > 0) {",
        "box.addView(buildRowDivider(act, den, pal), lp(-1, Math.max(2, Math.round(den))));",
        "}",
        "box.addView(buildRowItem(act, den, pal, it, color, d.total, maxTokens, bars), lp(-1, -2));",
        "}",
        "return box;",
    };

    private static final String[][] REQUIRED = {
        {
            "TextView note = new TextView(act);",
            "note.setText(it.name);",
            "note.setTextColor(pal.dim);",
            "note.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);",
            "note.setPadding(0, dp(den, 6), 0, dp(den, 2));",
            "return note;",
        },
        {
            "View line = new View(act);",
            "line.setBackground(new DashedRuleDrawable(pal.dashed, den));",
            "return line;",
        },
        {
            "LinearLayout wrap = new LinearLayout(act);",
            "wrap.setOrientation(LinearLayout.VERTICAL);",
            "wrap.setPadding(0, dp(den, 5), 0, dp(den, 6));",
            "wrap.addView(buildRowLine(act, den, pal, it, color, total), lp(-1, -2));",
            "addRowBar(wrap, act, den, pal, it, color, maxTokens, bars);",
            "return wrap;",
        },
        {
            "LinearLayout row = new LinearLayout(act);",
            "row.setOrientation(LinearLayout.HORIZONTAL);",
            "row.setGravity(Gravity.CENTER_VERTICAL);",
            "View dot = new View(act);",
            "dot.setBackground(round(color, dp(den, 2)));",
            "row.addView(dot, lp(dp(den, 8), dp(den, 8)));",
            "TextView name = new TextView(act);",
            "name.setText(it.name);",
            "name.setTextColor(it.sub ? pal.dim : pal.name);",
            "name.setTextSize(TypedValue.COMPLEX_UNIT_SP, it.sub ? 12 : 13);",
            "name.setSingleLine(true);",
            "name.setEllipsize(TextUtils.TruncateAt.END);",
            "LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, -2, 1f);",
            "nlp.setMarginStart(dp(den, 9));",
            "row.addView(name, nlp);",
            "TextView val = new TextView(act);",
            "val.setText(Fmt.num(it.tokens));",
            "val.setTextColor(it.sub ? pal.dim : pal.fg);",
            "val.setTextSize(TypedValue.COMPLEX_UNIT_SP, it.sub ? 12 : 13);",
            "row.addView(val, lp(-2, -2));",
            "TextView pct = new TextView(act);",
            "pct.setText(percentText(it.tokens, total));",
            "pct.setTextColor(pal.dim);",
            "pct.setTextSize(TypedValue.COMPLEX_UNIT_SP, it.sub ? 11 : 12);",
            "pct.setGravity(Gravity.END);",
            "row.addView(pct, lp(dp(den, 48), -2));",
            "return row;",
        },
        {
            "TechBarView bar = new TechBarView(act);",
            "bar.configure(color, it.sub ? color : lighten(color, pal), pal.track, dp(den, 999));",
            "bar.target = maxTokens > 0 ? clamp01(it.tokens / (float) maxTokens) : 0f;",
            "bars.add(bar);",
            "LinearLayout.LayoutParams blp = lp(-1, dp(den, it.sub ? 3 : 4));",
            "blp.topMargin = dp(den, 7);",
            "blp.setMarginStart(dp(den, it.sub ? 26 : 17));",
            "wrap.addView(bar, blp);",
        },
    };

    private static final int[] COUNTS = {6, 3, 6, 27, 8};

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
        fail("TokenUsagePanel.java not found from " + new File("").getAbsolutePath());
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
    public void buildRowsOnlyRoutes() {
        List<String> b = bodyOf(sourceLines(), SIG);
        assertTrue("buildRows must stay small (was 74 lines): " + b.size(), b.size() <= 20);
        List<String> st = new ArrayList<String>();
        for (String l : b) if (!l.trim().isEmpty()) st.add(l.trim());
        List<String> allowed = Arrays.asList(MAIN_BODY);
        for (String s : st) {
            assertTrue("unexpected statement in buildRows: " + s, allowed.contains(s));
        }
        assertEquals("buildRows statement count changed", 19, st.size());
    }

    @Test
    public void mainKeepsRowOrder() {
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
                if (l.trim().startsWith("private static ") && l.contains(" " + name + "(")) decl++;
            }
            assertEquals("declaration count for " + name, 1, decl);
            assertEquals("call count for " + name, 1, countCalls(lines, name + "("));
        }
    }

    @Test
    public void helpersAreDeclaredInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = indexOfSignature(lines, SIG);
        assertTrue("buildRows not found", prev >= 0);
        for (String sig : HELPER_SIGS) {
            int at = indexOfSignature(lines, sig);
            assertTrue("helper not found after buildRows: " + sig.trim(), at > prev);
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
    public void noteRowIsMutedAndCompact() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[0]);
        int text = indexOfFrom(b, "note.setText(it.name);", 0);
        int color = indexOfFrom(b, "note.setTextColor(pal.dim);", 0);
        int size = indexOfFrom(b, "note.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);", 0);
        int pad = indexOfFrom(b, "note.setPadding(0, dp(den, 6), 0, dp(den, 2));", 0);
        assertTrue("备注行显示自己的名字", text >= 0);
        assertTrue("备注用弱色", color > text);
        assertTrue("备注比正文小", size > color);
        assertTrue("备注上 6 下 2", pad > size);
    }

    @Test
    public void dividerIsADashedRule() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[1]);
        int bg = indexOfFrom(b, "line.setBackground(new DashedRuleDrawable(pal.dashed, den));", 0);
        assertTrue("行间分隔线用虚线", bg >= 0);
        assertTrue("分隔线要返回", indexOfFrom(b, "return line;", 0) > bg);
    }

    @Test
    public void rowItemStacksLineThenBar() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[2]);
        int inner = indexOfFrom(b, "wrap.setPadding(0, dp(den, 5), 0, dp(den, 6));", 0);
        int line = indexOfFrom(b, "wrap.addView(buildRowLine(act, den, pal, it, color, total), lp(-1, -2));", 0);
        int bar = indexOfFrom(b, "addRowBar(wrap, act, den, pal, it, color, maxTokens, bars);", 0);
        assertTrue("先定内边距", inner >= 0);
        assertTrue("再挂文字行", line > inner);
        assertTrue("最后挂条形", bar > line);
    }

    @Test
    public void lineShowsDotThenNameThenValueThenPercent() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[3]);
        int dot = indexOfFrom(b, "row.addView(dot, lp(dp(den, 8), dp(den, 8)));", 0);
        int name = indexOfFrom(b, "row.addView(name, nlp);", 0);
        int val = indexOfFrom(b, "row.addView(val, lp(-2, -2));", 0);
        int pct = indexOfFrom(b, "row.addView(pct, lp(dp(den, 48), -2));", 0);
        assertTrue("圆点最左", dot >= 0);
        assertTrue("名字居中伸展", name > dot);
        assertTrue("数值紧跟", val > name);
        assertTrue("百分比最右", pct > val);
    }

    @Test
    public void nameIsSingleLineAndEllipsized() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[3]);
        int single = indexOfFrom(b, "name.setSingleLine(true);", 0);
        int ellip = indexOfFrom(b, "name.setEllipsize(TextUtils.TruncateAt.END);", 0);
        int weight = indexOfFrom(b, "LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, -2, 1f);", 0);
        int margin = indexOfFrom(b, "nlp.setMarginStart(dp(den, 9));", 0);
        int attach = indexOfFrom(b, "row.addView(name, nlp);", 0);
        assertTrue("名字单行", single >= 0);
        assertTrue("超出用省略号", ellip > single);
        assertTrue("名字吃掉剩余宽度", weight > ellip);
        assertTrue("左边留 9dp", margin > weight);
        assertTrue("最后挂到行上", attach > margin);
    }

    @Test
    public void valueAndPercentUseSubStyles() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[3]);
        int valColor = indexOfFrom(b, "val.setTextColor(it.sub ? pal.dim : pal.fg);", 0);
        int valSize = indexOfFrom(b, "val.setTextSize(TypedValue.COMPLEX_UNIT_SP, it.sub ? 12 : 13);", 0);
        int pctColor = indexOfFrom(b, "pct.setTextColor(pal.dim);", 0);
        int pctSize = indexOfFrom(b, "pct.setTextSize(TypedValue.COMPLEX_UNIT_SP, it.sub ? 11 : 12);", 0);
        int pctGravity = indexOfFrom(b, "pct.setGravity(Gravity.END);", 0);
        assertTrue("子项数值更弱", valColor >= 0 && valSize > valColor);
        assertTrue("百分比最弱", pctColor > valSize);
        assertTrue("百分比更小", pctSize > pctColor);
        assertTrue("百分比右对齐", pctGravity > pctSize);
    }

    @Test
    public void barScalesToTheLargestRow() {
        List<String> b = bodyOf(sourceLines(), HELPER_SIGS[4]);
        int cfg = indexOfFrom(b, "bar.configure(color, it.sub ? color : lighten(color, pal), pal.track, dp(den, 999));", 0);
        int target = indexOfFrom(b, "bar.target = maxTokens > 0 ? clamp01(it.tokens / (float) maxTokens) : 0f;", 0);
        int add = indexOfFrom(b, "bars.add(bar);", 0);
        int params = indexOfFrom(b, "LinearLayout.LayoutParams blp = lp(-1, dp(den, it.sub ? 3 : 4));", 0);
        int attach = indexOfFrom(b, "wrap.addView(bar, blp);", 0);
        assertTrue("先配色（子项不渐变）", cfg >= 0);
        assertTrue("再按最大值算比例", target > cfg);
        assertTrue("条子要进动画列表", add > target);
        assertTrue("子项条更细", params > add);
        assertTrue("最后挂到 wrap", attach > params);
        assertTrue("子项缩进更深", indexOfFrom(b, "blp.setMarginStart(dp(den, it.sub ? 26 : 17));", 0) > params);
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
        names.add("buildRows");
        names.addAll(Arrays.asList(HELPER_NAMES));
        for (String name : names) {
            List<Integer> bad = indentOffenders(lines, name);
            assertTrue(name + " has lines not at their brace depth: " + bad, bad.isEmpty());
        }
    }

    /**
     * 子块比开块行多 4 格，收块行与开块行同格；跨行续写（上一行以 , + = ( 结尾或以运算符/点 开头）不查。
     * TokenUsagePanel 是 **4 空格缩进**（与 groupchat/ 的 3 空格不同）。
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
