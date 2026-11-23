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
 * 锁住第 281 轮对 TokenUsagePanel.buildHero 的拆分：原来 56 行里「hero 底板 → 顶行（标签 + 23sp 大数字）
 * → 合计条 → 底行（上限 + 剩余）」连读，现在顶行与底行各成一个方法。
 *
 * <p>合计卡是 token 面板的第一眼：圆角 14、12dp 内距、底边距 14；大数字 23sp/单位 12sp、合计条按
 * total/limit 夹在 0..1（分母至少 1，避免除零）、条高 999 表示胶囊；底行「上限」占满左侧、「剩余」在右，
 * 深色主题下两处都用 0xFFCFE0FF。
 */
public class TokenUsagePanelHeroStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/TokenUsagePanel.java";

    private static final String SIG = "    private static View buildHero(Activity act, float den, Data d, Pal pal, List<TechBarView> bars) {";

    private static final String SIG_TOP = "    private static View buildHeroTopRow(Activity act, float den, Data d, Pal pal) {";

    private static final String SIG_FOOT = "    private static View buildHeroFoot(Activity act, float den, Data d, Pal pal) {";

    private static final String[] MAIN = {
            "LinearLayout hero = new LinearLayout(act);",
            "hero.setOrientation(LinearLayout.VERTICAL);",
            "GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,",
            "new int[]{pal.heroTop, pal.heroBottom});",
            "bg.setCornerRadius(dp(den, 14));",
            "bg.setStroke(Math.max(1, dp(den, 1)), pal.heroStroke);",
            "hero.setBackground(bg);",
            "hero.setPadding(dp(den, 12), dp(den, 12), dp(den, 12), dp(den, 12));",
            "LinearLayout.LayoutParams hlp = lp(-1, -2);",
            "hlp.bottomMargin = dp(den, 14);",
            "hero.setLayoutParams(hlp);",
            "hero.addView(buildHeroTopRow(act, den, d, pal), lp(-1, -2));",
            "TechBarView bar = new TechBarView(act);",
            "bar.configure(pal.colorOf(SYS), pal.heroBarEnd(), pal.track, dp(den, 999));",
            "bar.target = clamp01(d.total / (float) Math.max(1, d.limit));",
            "bars.add(bar);",
            "LinearLayout.LayoutParams blp = lp(-1, dp(den, 8));",
            "blp.topMargin = dp(den, 10);",
            "blp.bottomMargin = dp(den, 8);",
            "hero.addView(bar, blp);",
            "hero.addView(buildHeroFoot(act, den, d, pal), lp(-1, -2));",
            "return hero;",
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
        fail("TokenUsagePanel.java not found from " + new File("").getAbsolutePath());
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
        for (String l : body) if (!l.trim().isEmpty()) out.add(l.trim());
        return out;
    }

    private static String bodyText(String sig) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    @Test
    public void mainOnlyAssemblesTheHeroCard() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("buildHero must stay small (was 56 lines): " + b.size(), b.size() <= 32);
        assertEquals("hero statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsTheRows() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build the label", all.contains("一次请求合计"));
        assertFalse("main must not build the limit caption", all.contains("\"上限 \""));
        assertFalse("main must not build the remaining caption", all.contains("\"剩余 \""));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_TOP, SIG_FOOT}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void topRowKeepsLabelAndBigNumber() {
        String b = bodyText(SIG_TOP);
        assertTrue(b.contains("topRow.setGravity(Gravity.BOTTOM);"));
        assertTrue(b.contains("label.setText(TokenUsagePlanText.requestTotal());"));
        assertTrue(b.contains("label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);"));
        assertTrue(b.contains("new LinearLayout.LayoutParams(0, -2, 1f);"));
        assertTrue(b.contains("llp.bottomMargin = dp(den, 3);"));
        assertTrue(b.contains("figure(\"\", Fmt.num(d.total), \" tok\", 23f, 12f, pal.fg, pal.dim)"));
        assertTrue(b.contains("return topRow;"));
    }

    @Test
    public void footKeepsLimitAndRemaining() {
        String b = bodyText(SIG_FOOT);
        assertTrue(b.contains("figure(TokenUsagePlanText.limitPrefix(), Fmt.num(d.limit), \"\", 11f, 11f,"));
        assertTrue(b.contains("clp.weight = 1f;"));
        assertTrue(b.contains("figure(TokenUsagePlanText.remainingPrefix(), Fmt.num(d.remaining), \" tok\", 11f, 11f,"));
        assertTrue(b.contains("pal.dark ? 0xFFCFE0FF : pal.fg, pal.dim));"));
        assertTrue(b.contains("return foot;"));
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
        fail("TokenUsagePanel.java not found");
    }
}