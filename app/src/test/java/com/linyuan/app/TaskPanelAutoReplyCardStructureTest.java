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
 * 锁住第 238 轮对 TaskPanel.addAutoReplyCard 的拆分：原来 74 行里「卡片外壳 → 📱标题 → 时段行 →
 * 删除/暂停/编辑按钮行 → 入列」五段连写，现在主方法只剩四步装配与入列，每段一个方法。
 *
 * <p>自动回复时段卡是微信自动回复的开关面板：暂停时边框与字色要变、总开关关着要额外提示、命中时段要
 * 打勾、删除必须二次确认并提示不可恢复、改完要回到来源页（总览或时段管理）。文案与颜色走动会让用户
 * 误判当前是否在自动回复。
 */
public class TaskPanelAutoReplyCardStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/TaskCardViews.java";

    private static final String SIG = "    void addAutoReplyCard(LinearLayout list, final Dialog dlg, final AutoReplyRule r,";

    private static final String SIG_SHELL = "    private LinearLayout buildAutoReplyCardShell(AutoReplyRule r) {";

    private static final String SIG_TITLE = "    private TextView buildAutoReplyTitle(AutoReplyRule r, boolean masterNote) {";

    private static final String SIG_WHEN = "    private TextView buildAutoReplyWhen(AutoReplyRule r) {";

    private static final String SIG_ROW = "    private LinearLayout buildAutoReplyButtonRow(final Dialog dlg, final AutoReplyRule r,";

    private static final String[] MAIN = {
            "LinearLayout card = buildAutoReplyCardShell(r);",
            "card.addView(buildAutoReplyTitle(r, masterNote));",
            "card.addView(buildAutoReplyWhen(r));",
            "card.addView(buildAutoReplyButtonRow(dlg, r, masterNote));",
            "LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(",
            "ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);",
            "clp.setMargins(0, 0, 0, p.host.dp(10));",
            "list.addView(card, clp);",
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
        fail("TaskPanel.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyAssemblesAndAdds() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("addAutoReplyCard must stay small (was 74 lines): " + b.size(), b.size() <= 12);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerStylesOrWires() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build the card background", all.contains("GradientDrawable"));
        assertFalse("main must not wire buttons", all.contains("setOnClickListener"));
        assertFalse("main must not set text sizes", all.contains("setTextSize("));
    }

    @Test
    public void helpersFollowTheMainMethodInVisualOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_SHELL, SIG_TITLE, SIG_WHEN, SIG_ROW}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void shellKeepsRoundedSurfaceAndStateBorder() {
        String b = bodyText(SIG_SHELL);
        assertTrue(b.contains("card.setOrientation(LinearLayout.VERTICAL);"));
        assertTrue(b.contains("cbg.setColor(p.host.col(R.color.surface));"));
        assertTrue(b.contains("cbg.setCornerRadius(p.host.dp(14));"));
        assertTrue(b.contains("cbg.setStroke(p.host.dp(1), r.enabled ? p.host.col(R.color.border) : p.host.col(R.color.borderStrong));"));
        assertTrue(b.contains("card.setPadding(p.host.dp(14), p.host.dp(12), p.host.dp(14), p.host.dp(10));"));
        assertTrue(b.contains("return card;"));
    }

    @Test
    public void titleKeepsIconAndStateSuffixes() {
        String b = bodyText(SIG_TITLE);
        assertTrue(b.contains("String nm = (r.name == null || r.name.isEmpty())"));
        assertTrue(b.contains("? com.linyuan.app.core.TaskFormText.defaultRuleName() : r.name;"));
        assertTrue(b.contains("title.setText(com.linyuan.app.core.AutoReplyText.cardTitle(nm, r.enabled,"));
        assertTrue(b.contains("masterNote && !AutoReply.enabled(p)));"));
        assertTrue(b.contains("title.setTextColor(r.enabled ? p.host.col(R.color.text) : p.host.col(R.color.muted));"));
        assertTrue(b.contains("title.setTextSize(15);"));
        assertTrue(b.contains("title.setTypeface(null, Typeface.BOLD);"));
        assertTrue(b.contains("return title;"));
    }

    @Test
    public void whenKeepsWindowHint() {
        String b = bodyText(SIG_WHEN);
        assertTrue(b.contains("boolean nowIn = AutoReply.inTimeWindow(p, System.currentTimeMillis());"));
        assertTrue(b.contains("when.setText(com.linyuan.app.core.AutoReplyText.whenLine(r.describe(), nowIn, r.enabled));"));
        assertTrue(b.contains("when.setTextColor(nowIn && r.enabled ? p.host.col(R.color.accent) : p.host.col(R.color.text2));"));
        assertTrue(b.contains("when.setTextSize(12);"));
        assertTrue(b.contains("when.setPadding(0, p.host.dp(5), 0, 0);"));
        assertTrue(b.contains("return when;"));
    }

    @Test
    public void rowKeepsThreeActionsAndConfirmCopy() {
        String b = bodyText(SIG_ROW);
        assertTrue(b.contains("row.setGravity(Gravity.END);"));
        assertTrue(b.contains("rlp.setMargins(0, p.host.dp(8), 0, 0);"));
        assertTrue(b.contains("Button del = p.host.smallButton(CommonLabels.delete());"));
        assertTrue(b.contains("p.host.showStyledConfirm("));
        assertTrue(b.contains("com.linyuan.app.core.AutoReplyText.deleteTitle(),"));
        assertTrue(b.contains("com.linyuan.app.core.AutoReplyText.deleteBody("));
        assertTrue(b.contains("AutoReplyRule.delete(p, r.id);"));
        assertTrue(b.contains("Button toggle = p.host.smallButton(com.linyuan.app.core.AutoReplyText.toggleLabel(r.enabled));"));
        assertTrue(b.contains("r.enabled = !r.enabled;"));
        assertTrue(b.contains("AutoReplyRule.upsert(p, r);"));
        assertTrue(b.contains("p.host.toast(com.linyuan.app.core.AutoReplyText.toggleToast(r.enabled));"));
        assertTrue(b.contains("Button edit = p.host.smallButton(CommonLabels.edit());"));
        assertTrue(b.contains("p.showAutoReplyEditor(r);"));
        assertTrue(b.contains("return row;"));
    }

    @Test
    public void rowKeepsReturnToSourcePage() {
        String b = bodyText(SIG_ROW);
        assertEquals("both exits must branch on the source page", 2,
                b.split("if \\(masterNote\\) \\{", -1).length - 1);
        assertEquals("both exits must offer the task manager", 2,
                b.split("p\\.showTaskManager\\(\\);", -1).length - 1);
        assertEquals("both exits must offer the auto-reply manager", 2,
                b.split("p\\.showAutoReplyManager\\(\\);", -1).length - 1);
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
        fail("TaskPanel.java not found");
    }
}