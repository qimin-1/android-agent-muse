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
 * 锁住第 300 轮对 GmInquiryPanel.addInquiryClarifyAsk 的拆分：原来 71 行里同时做「反问按钮、隐藏面板、
 * 展开切换、发送反问（含回调回填）」，现在面板与两个点击各自成方法，主方法只组装。
 *
 * <p>反问的行为契约：按钮默认收起面板、展开时聚焦输入框；发送前空输入要拦；发送时禁用按钮与输入框并显示
 * 「正在请 X 解释…」；回调里先恢复控件，出错显示「反问失败：」，成功则拼 clarifyLog（[反问]/[回应]）、
 * 按当前状态回写答案、刷新历史区。
 */
public class GmInquiryPanelClarifyAskStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmInquiryPanel.java";

    private static final String SIG =
            "   private void addInquiryClarifyAsk(LinearLayout box, AppDatabase.GmInquiry q, java.util.List<AppDatabase.GmInquiryItem> items, AppDatabase.GmInquiryItem itemRef, String askerName, String questionText, TextView historyView) {";

    private static final String SIG_BUILD = "   private ClarifyAsk buildClarifyAskPanel(LinearLayout box) {";

    private static final String SIG_TOGGLE = "   private void wireClarifyToggle(Button clarifyBtn, final ClarifyAsk ask) {";

    private static final String SIG_SEND = "   private void wireClarifySend(final ClarifyAsk clarify, AppDatabase.GmInquiry q,";

    private static final String[] MAIN = {
            "Button clarifyBtn = this.ghostButton(\"\\u2753 \\u770b\\u4e0d\\u61c2 / \\u53cd\\u95ee\");",
            "clarifyBtn.setTextColor(this.col(color.accent));",
            "clarifyBtn.setTextSize(11.0F);",
            "LinearLayout.LayoutParams cblp2 = new LinearLayout.LayoutParams(-2, -2);",
            "cblp2.setMargins(0, this.dp(6), 0, 0);",
            "ClarifyAsk ask = buildClarifyAskPanel(box);",
            "wireClarifyToggle(clarifyBtn, ask);",
            "box.addView(clarifyBtn, cblp2);",
            "wireClarifySend(ask, q, items, itemRef, askerName, questionText, historyView);",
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
        fail("GmInquiryPanel.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyAssemblesTheClarifyUi() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("addInquiryClarifyAsk must stay small (was 71 lines): " + b.size(), b.size() <= 16);
        assertEquals("clarify ask statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsOrSends() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build the panel", all.contains("new EditText("));
        assertFalse("main must not call clarification", all.contains("runClarification("));
        assertFalse("main must not touch clarify log", all.contains("clarifyLog"));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_BUILD, SIG_TOGGLE, SIG_SEND}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void panelKeepsHiddenDefaults() {
        String b = bodyText(SIG_BUILD);
        assertTrue(b.contains("askPanel.setVisibility(8);"));
        assertTrue(b.contains("askInput.setHint(\"写下你看不懂的地方 / 你的反问…\");"));
        assertTrue(b.contains("askInput.setMinLines(2);"));
        assertTrue(b.contains("askInput.setGravity(android.view.Gravity.TOP);"));
        assertTrue(b.contains("askStatus.setVisibility(8);"));
        assertTrue(b.contains("salp.topMargin = this.dp(8);"));
        assertTrue(b.contains("salp.gravity = 5;"));
        assertTrue(b.contains("box.addView(askPanel, palp);"));
        assertTrue(b.contains("return new ClarifyAsk(askPanel, askInput, askStatus, sendAsk);"));
    }

    @Test
    public void toggleKeepsExpandAndFocus() {
        String b = bodyText(SIG_TOGGLE);
        assertTrue(b.contains("boolean show = ask.panel.getVisibility() != 0;"));
        assertTrue(b.contains("ask.panel.setVisibility(show ? 0 : 8);"));
        assertTrue(b.contains("if (show) ask.input.requestFocus();"));
    }

    @Test
    public void sendKeepsGuardAndCallbacks() {
        String b = bodyText(SIG_SEND);
        assertTrue(b.contains("final String ask = clarify.input.getText().toString().trim();"));
        assertTrue(b.contains("if (ask.isEmpty()) { this.showToast(\"先写点什么再发\"); return; }"));
        assertTrue(b.contains("clarify.send.setEnabled(false);"));
        assertTrue(b.contains("clarify.input.setEnabled(false);"));
        assertTrue(b.contains("clarify.status.setText(\"\\u23f3 \\u6b63\\u5728\\u8bf7 \" + (askerName == null ? \"\\u5bf9\\u65b9\" : askerName) + \" \\u89e3\\u91ca\\u2026\");"));
        assertTrue(b.contains("this.h.runClarification(q.roomId, askerName, questionText, prior, ask, (reply, err) -> {"));
        assertTrue(b.contains("itemRef.clarifyLog = (itemRef.clarifyLog == null ? \"\" : itemRef.clarifyLog)"));
        assertTrue(b.contains("this.db.updateGmInquiryAnswers(q.id, items, st);"));
        assertTrue(b.contains("historyView.setText(this.formatClarifyLog(itemRef.clarifyLog, askerName));"));
        assertTrue(b.contains("historyView.setVisibility(0);"));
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
        fail("GmInquiryPanel.java not found");
    }
}