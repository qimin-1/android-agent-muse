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
 * 锁住第 305 轮对 GmBatchPanel.addBatchMemberCard 的拆分：原来 70 行里同时做「卡片底、标题行（勾选 + 名字）、
 * 当前模型行、服务商/模型按钮行、外边距」，现在四段各自成方法，主方法只组装。
 *
 * <p>批量成员卡契约：勾选状态联动 checked 集合并立刻重绘；名字行带参与状态；当前模型行显示 pending 或已存值，
 * 有未保存改动时用强调色并标注；两个半宽按钮分别打开服务商/模型选择。
 */
public class GmBatchPanelMemberCardStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/groupchat/GmBatchMemberCard.java";

    private static final String SIG =
            "   private void addBatchMemberCard(LinearLayout list, AppDatabase.GmMember m, Set<Long> checked, Map<Long, String[]> modelChanges, Runnable[] render) {";

    private static final String SIG_FRAME = "   private LinearLayout buildBatchCardFrame(boolean isChecked) {";

    private static final String SIG_TITLE = "   private LinearLayout buildBatchTitleRow(AppDatabase.GmMember m, boolean isChecked, Set<Long> checked,";

    private static final String SIG_CUR = "   private TextView buildBatchCurrentLine(AppDatabase.GmMember m, Map<Long, String[]> modelChanges) {";

    private static final String SIG_BTN = "   private LinearLayout buildBatchButtonsRow(AppDatabase.GmMember m, Map<Long, String[]> modelChanges,";

    private static final String[] MAIN = {
            "boolean isChecked = checked.contains(m.id);",
            "LinearLayout card = buildBatchCardFrame(isChecked);",
            "card.addView(buildBatchTitleRow(m, isChecked, checked, render));",
            "card.addView(buildBatchCurrentLine(m, modelChanges));",
            "card.addView(buildBatchButtonsRow(m, modelChanges, render));",
            "LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);",
            "clp.setMargins(0, this.dp(2), 0, this.dp(6));",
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
        fail("GmBatchPanel.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyAssemblesTheCard() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("addBatchMemberCard must stay small (was 70 lines): " + b.size(), b.size() <= 12);
        assertEquals("batch member card statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsWidgets() {
        String all = bodyText(SIG);
        assertFalse("main must not create views", all.contains("new TextView("));
        assertFalse("main must not wire buttons", all.contains("wireBatchProviderButton("));
        assertFalse("main must not style backgrounds", all.contains("GradientDrawable"));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_FRAME, SIG_TITLE, SIG_CUR, SIG_BTN}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void titleKeepsCheckboxAndStatus() {
        String b = bodyText(SIG_TITLE);
        assertTrue(b.contains("CheckBox cb2 = new CheckBox(this.activity);"));
        assertTrue(b.contains("cb2.setChecked(isChecked);"));
        assertTrue(b.contains("checked.add(m.id);"));
        assertTrue(b.contains("checked.remove(m.id);"));
        assertTrue(b.contains("render[0].run();"));
        assertTrue(b.contains("GmBatchText.memberName("));
        assertTrue(b.contains("return row1;"));
    }

    @Test
    public void currentLineKeepsPendingMarker() {
        String b = bodyText(SIG_CUR);
        assertTrue(b.contains("String[] pending = (String[])modelChanges.get(m.id);"));
        assertTrue(b.contains("String curModel = pending != null ? pending[2] : m.model;"));
        assertTrue(b.contains("GmBatchText.currentModel(curModel, pending != null)"));
        assertTrue(b.contains("cur.setTextSize(10.5F);"));
        assertTrue(b.contains("cur.setPadding(this.dp(30), this.dp(2), 0, 0);"));
        assertTrue(b.contains("return cur;"));
    }

    @Test
    public void buttonsKeepHalfWidthAndWiring() {
        String b = bodyText(SIG_BTN);
        assertTrue(b.contains("wireBatchProviderButton(provBtn, m, modelChanges, render);"));
        assertTrue(b.contains("wireBatchModelButton(modelBtn, m, modelChanges, render);"));
        assertTrue(b.contains("row2.addView(provBtn, new LinearLayout.LayoutParams(0, -2, 1.0F));"));
        assertTrue(b.contains("this.addWithMargin(row2, modelBtn, 12);"));
        assertTrue(b.contains("r2wrap.setMargins(this.dp(30), this.dp(4), 0, this.dp(1));"));
        assertTrue(b.contains("return row2;"));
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
        fail("GmBatchPanel.java not found");
    }
}