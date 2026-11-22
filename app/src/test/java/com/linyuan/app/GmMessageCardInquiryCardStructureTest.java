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
 * 锁住第 291 轮对 GmMessageCard.appendInquiryCard 的拆分：原来 70 行里同时做「统计进度、拼提问者、搭整张卡片、
 * 装按钮行」，现在 appendInquiryCard 只做「取最新提问 → 交给人搭卡片 → 挂进聊天列表」。
 *
 * <p>这是群聊「等你回复」卡片的唯一渲染入口：只认 pending 状态的提问；统计与提问者都从 q.items 现算；卡片底色
 * 保持 0x1A2F6BE6、圆角 dp(14)、描边 accent，正文按「共 N 个问题」+「（已填 K 个）」+「提问者：…」三段拼，
 * 「问答」按钮点开草稿窗，卡片外边距 dp(10)。
 */
public class GmMessageCardInquiryCardStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmMessageCard.java";

    private static final String SIG = "      void appendInquiryCard(long roomId) {";

    private static final String SIG_PROGRESS = "      private int[] inquiryProgress(AppDatabase.GmInquiry q) {";

    private static final String SIG_ASKERS = "      private String inquiryAskers(AppDatabase.GmInquiry q) {";

    private static final String SIG_CARD =
            "      private LinearLayout buildInquiryCard(AppDatabase.GmInquiry q, int total, int filled, String who) {";

    private static final String SIG_ROW = "      private LinearLayout buildInquiryButtonRow(AppDatabase.GmInquiry q) {";

    private static final String[] MAIN = {
            "try {",
            "final AppDatabase.GmInquiry q = this.db.latestGmInquiry(roomId);",
            "if (q == null || !\"pending\".equals(q.status)) return;",
            "int[] progress = inquiryProgress(q);",
            "LinearLayout card = buildInquiryCard(q, progress[0], progress[1], inquiryAskers(q));",
            "this.h.chatList().addView(card);",
            "} catch (Exception e) {",
            "android.util.Log.w(\"VC_GM\", \"问答卡片渲染失败: \" + e.getMessage());",
            "}",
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
        fail("GmMessageCard.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyDelegatesTheCard() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("appendInquiryCard must stay small (was 70 lines): " + b.size(), b.size() <= 14);
        assertEquals("inquiry card statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsViews() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build the card", all.contains("GradientDrawable"));
        assertFalse("main must not fill the body", all.contains("\"共 \""));
        assertFalse("main must not create the button", all.contains("primaryButton("));
        assertFalse("main must not set margins", all.contains("setMargins("));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_PROGRESS, SIG_ASKERS, SIG_CARD, SIG_ROW}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void progressCountsItemsAndAnswered() {
        String b = bodyText(SIG_PROGRESS);
        assertTrue(b.contains("int total = 0, filled = 0;"));
        assertTrue(b.contains("if (q.items != null) {"));
        assertTrue(b.contains("++total;"));
        assertTrue(b.contains("if (it.answer != null && !it.answer.trim().isEmpty()) ++filled;"));
        assertTrue(b.contains("return new int[]{total, filled};"));
    }

    @Test
    public void askersKeepDedupAndSeparator() {
        String b = bodyText(SIG_ASKERS);
        assertTrue(b.contains("String who = \"\";"));
        assertTrue(b.contains("q.items != null && !q.items.isEmpty() && q.items.get(0).asker != null"));
        assertTrue(b.contains("new java.util.LinkedHashSet<>()"));
        assertTrue(b.contains("if (it.asker != null && !it.asker.trim().isEmpty()) askers.add(it.asker.trim());"));
        assertTrue(b.contains("who = String.join(\"、\", askers);"));
        assertTrue(b.contains("return who;"));
    }

    @Test
    public void cardKeepsColorCornersAndThreePartBody() {
        String b = bodyText(SIG_CARD);
        assertTrue(b.contains("bg.setColor(0x1A2F6BE6);"));
        assertTrue(b.contains("bg.setCornerRadius((float) this.dp(14));"));
        assertTrue(b.contains("bg.setStroke(this.dp(1), this.col(color.accent));"));
        assertTrue(b.contains("card.setPadding(this.dp(14), this.dp(12), this.dp(14), this.dp(8));"));
        assertTrue(b.contains("title.setText(\"\\ud83d\\udcdd 等你回复 · \" + (q.title == null ? GmDiscussionText.inquiryFallbackTitle() : q.title));"));
        assertTrue(b.contains("body.setText(\"共 \" + total + \" 个问题\""));
        assertTrue(b.contains("+ (filled > 0 ? \"（已填 \" + filled + \" 个）\" : \"\")"));
        assertTrue(b.contains("+ (who.isEmpty() ? \"\" : \"\\n提问者：\" + who));"));
        assertTrue(b.contains("card.addView(buildInquiryButtonRow(q));"));
        assertTrue(b.contains("LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);"));
        assertTrue(b.contains("clp.setMargins(0, this.dp(10), 0, 0);"));
        assertTrue(b.contains("return card;"));
    }

    @Test
    public void buttonRowKeepsSizeAndDraftAction() {
        String b = bodyText(SIG_ROW);
        assertTrue(b.contains("Button ask = this.primaryButton("));
        assertTrue(b.contains("ask.setMinimumWidth(0);"));
        assertTrue(b.contains("ask.setMinimumHeight(0);"));
        assertTrue(b.contains("row.setGravity(8388613);"));
        assertTrue(b.contains("LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-2, this.dp(32));"));
        assertTrue(b.contains("rlp.setMargins(0, this.dp(10), 0, 0);"));
        assertTrue(b.contains("ask.setOnClickListener((v) -> this.h.showInquiryDraft(q.id));"));
        assertTrue(b.contains("return row;"));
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
        fail("GmMessageCard.java not found");
    }
}