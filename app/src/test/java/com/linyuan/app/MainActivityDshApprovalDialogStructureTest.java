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
 * 锁住第 215 轮对 MainActivity.showDshApprovalDialog 的拆分：原来 61 行里连做「解析与去重 →
 * 卡片文案 → 参数代码块 → 两个按钮与回调」，现在主方法只留解析/去重/排版与两处调用。
 *
 * <p>这是电脑端危险操作的审批入口：同一个 approvalId 重复推送必须只显示一个弹窗、旧弹窗要先关掉、
 * 参数超 3000 字要截断、允许只发 allowed-once、拒绝发 rejected、弹窗关闭后必须清掉两个静态引用，
 * 否则下一次审批会被旧 id 挡掉或者泄漏 Dialog。
 */
public class MainActivityDshApprovalDialogStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/dsh/DshControl.java";

    private static final String SIG = "    private void showDshApprovalDialog(String raw) {";

    private static final String SIG_ACTIONS =
            "    private void bindDshApprovalActions(final android.app.Dialog dlg, final String approvalId,";

    private static final String SIG_ARGS = "    private void addDshApprovalArgsBlock(LinearLayout card, String args) {";

    private static final String[] MAIN = {
            "JSONObject a;",
            "try { a = new JSONObject(raw); } catch (Throwable t) { return; }",
            "String id = a.optString(\"approvalId\");",
            "if (id.isEmpty()) return;",
            "if (dshApprovalDialog != null && dshApprovalDialog.isShowing() && id.equals(dshApprovalDialogId)) return;",
            "if (dshApprovalDialog != null) {",
            "try { dshApprovalDialog.dismiss(); } catch (Throwable ignored) { }",
            "}",
            "dshApprovalDialogId = id;",
            "final String approvalId = id;",
            "String tool = a.optString(\"toolName\", DshControlText.approvalUnknownTool());",
            "String reason = DshClient.approvalReason(a);",
            "JSONObject detail = a.optJSONObject(\"detail\");",
            "String args = detail == null ? \"\" : detail.optString(\"arguments\", \"\");",
            "LinearLayout card = StyledDialog.card(this);",
            "card.addView(StyledDialog.title(this, DshControlText.approvalTitle()));",
            "card.addView(StyledDialog.body(this, DshControlText.approvalBody(tool, reason)));",
            "if (!args.isEmpty()) addDshApprovalArgsBlock(card, args);",
            "Button allow = StyledDialog.primaryBtn(this, DshControlText.allowOnce());",
            "Button deny = StyledDialog.dangerBtn(this, DshControlText.deny());",
            "card.addView(StyledDialog.buttonRows(this, allow, deny));",
            "android.app.Dialog dlg = StyledDialog.show(this, card, 0.92f);",
            "dshApprovalDialog = dlg;",
            "dlg.setOnDismissListener(d -> {",
            "if (dshApprovalDialog == dlg) {",
            "dshApprovalDialog = null;",
            "dshApprovalDialogId = null;",
            "}",
            "});",
            "bindDshApprovalActions(dlg, approvalId, allow, deny);",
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
        fail("DshControl.java not found from " + new File("").getAbsolutePath());
        return null;
    }

    private static List<String> readLines(File f) {
        try {
            String text = DshSourceView.denorm(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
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
    public void mainOnlyGuardsLayoutAndDelegates() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("showDshApprovalDialog must stay small (was 61 lines): " + b.size(), b.size() <= 40);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsArgsOrAnswersInline() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build the args TextView", all.contains("new TextView(this)"));
        assertFalse("main must not know the scroll max height", all.contains("NestedLimitScrollView"));
        assertFalse("main must not send approvals itself", all.contains("answerDshApproval("));
        assertFalse("main must not spell the decisions", all.contains("allowed-once"));
    }

    @Test
    public void helpersFollowTheMainMethod() {
        List<String> lines = sourceLines();
        int main = signatureAt(lines, SIG);
        int actions = signatureAt(lines, SIG_ACTIONS);
        int args = signatureAt(lines, SIG_ARGS);
        assertTrue("bindDshApprovalActions must follow the main method", actions > main);
        assertTrue("addDshApprovalArgsBlock must follow bindDshApprovalActions", args > actions);
    }

    @Test
    public void dedupeAndTeardownStayIntact() {
        String b = bodyText(SIG);
        assertTrue("same id must not stack dialogs",
                b.contains("dshApprovalDialog.isShowing() && id.equals(dshApprovalDialogId)) return;"));
        assertTrue("previous dialog must be dismissed", b.contains("try { dshApprovalDialog.dismiss(); }"));
        assertTrue("dismiss must clear the dialog ref", b.contains("dshApprovalDialog = null;"));
        assertTrue("dismiss must clear the id", b.contains("dshApprovalDialogId = null;"));
        assertTrue("tool title fallback", b.contains("a.optString(\"toolName\", DshControlText.approvalUnknownTool())"));
        assertTrue("approval window copy", b.contains("DshControlText.approvalBody(tool, reason)"));
    }

    @Test
    public void actionsKeepDecisionStrings() {
        String b = bodyText(SIG_ACTIONS);
        assertTrue(b.contains("answerDshApproval(approvalId, \"allowed-once\");"));
        assertTrue(b.contains("answerDshApproval(approvalId, \"rejected\");"));
        assertEquals("both buttons must dismiss", 2, b.split("dlg.dismiss\\(\\);", -1).length - 1);
        assertTrue(b.contains("allow.setOnClickListener(v -> {"));
        assertTrue(b.contains("deny.setOnClickListener(v -> {"));
    }

    @Test
    public void argsBlockKeepsTruncationAndStyle() {
        String b = bodyText(SIG_ARGS);
        assertTrue(b.contains("args.length() > 3000 ? args.substring(0, 3000) + DshControlText.ellipsis() : args"));
        assertTrue(b.contains("body.setTextSize(11);"));
        assertTrue(b.contains("body.setTypeface(android.graphics.Typeface.MONOSPACE);"));
        assertTrue(b.contains("body.setTextIsSelectable(true);"));
        assertTrue(b.contains("body.setLineSpacing(dp(1), 1f);"));
        assertTrue(b.contains("codeBg.setColor(col(R.color.surfaceInput));"));
        assertTrue(b.contains("codeBg.setCornerRadius(dp(8));"));
        assertTrue(b.contains("scroll.setMaxHeightPx(dp(220));"));
        assertTrue(b.contains("slp.topMargin = dp(10);"));
        assertTrue(b.contains("card.addView(scroll, slp);"));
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
                    if (crlf > 0) assertEquals("no bare LF allowed when CRLF is used", crlf, lf);
                    else assertEquals("no stray CR when LF is used", 0, text.split("\r", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("DshControl.java not found");
    }
}