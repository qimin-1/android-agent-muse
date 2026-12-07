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
 * 锁住第 244 轮对 DocsPanel.buildDiaryCard 的拆分：原来 70 行里「卡片外壳 → 📖标题 → 时间/字数副标题
 * → 预览（换行压空格、≥140 补省略号）→ 删除/查看全文/导出三个按钮 → 入卡」连写，现在主方法只做装配。
 *
 * <p>日记卡片是用户私人记录的入口：预览必须在 140 字处补省略号、删除要带标题与字数并声明不可恢复、
 * 查看全文按 id 重取正文、导出写 Download。任何一处走动都会让用户误删或看不到全文。
 */
public class DocsPanelDiaryCardStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/DocsExtraViews.java";

    private static final String SIG = "    private View buildDiaryCard(final AppDatabase.DiaryEntry e) {";

    private static final String SIG_SHELL = "    private LinearLayout buildDiaryCardShell() {";

    private static final String SIG_TITLE = "    private TextView buildDiaryTitle(AppDatabase.DiaryEntry e) {";

    private static final String SIG_META = "    private TextView buildDiaryMeta(AppDatabase.DiaryEntry e) {";

    private static final String SIG_PEEK = "    private TextView buildDiaryPeek(AppDatabase.DiaryEntry e) {";

    private static final String SIG_ROW = "    private LinearLayout buildDiaryButtonRow() {";

    private static final String SIG_DEL = "    private void addDeleteDiaryButton(LinearLayout row, final AppDatabase.DiaryEntry e) {";

    private static final String SIG_PEEK_BTN = "    private void addPeekDiaryButton(LinearLayout row, final AppDatabase.DiaryEntry e) {";

    private static final String SIG_EXPORT = "    private void addExportDiaryButton(LinearLayout row, final AppDatabase.DiaryEntry e) {";

    private static final String[] MAIN = {
            "LinearLayout card = buildDiaryCardShell();",
            "card.addView(buildDiaryTitle(e));",
            "card.addView(buildDiaryMeta(e));",
            "card.addView(buildDiaryPeek(e));",
            "LinearLayout row = buildDiaryButtonRow();",
            "addDeleteDiaryButton(row, e);",
            "addPeekDiaryButton(row, e);",
            "addExportDiaryButton(row, e);",
            "card.addView(row);",
            "return card;",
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
        fail("DocsPanel.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyAssemblesParts() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("buildDiaryCard must stay small (was 70 lines): " + b.size(), b.size() <= 12);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsTextsOrButtons() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not format dates", all.contains("SimpleDateFormat"));
        assertFalse("main must not create buttons", all.contains("ghostBtn("));
        assertFalse("main must not trim previews", all.contains("replace('\\n'"));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_SHELL, SIG_TITLE, SIG_META, SIG_PEEK, SIG_ROW, SIG_DEL,
                SIG_PEEK_BTN, SIG_EXPORT}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void shellKeepsCardChrome() {
        String b = bodyText(SIG_SHELL);
        assertTrue(b.contains("card.setOrientation(LinearLayout.VERTICAL);"));
        assertTrue(b.contains("card.setBackgroundResource(R.drawable.card);"));
        assertTrue(b.contains("card.setPadding(p.host.dp(14), p.host.dp(12), p.host.dp(14), p.host.dp(12));"));
        assertTrue(b.contains("return card;"));
    }

    @Test
    public void titleAndMetaKeepCopy() {
        String title = bodyText(SIG_TITLE);
        assertTrue(title.contains("titleView.setText(DocsText.diaryTitle(e.title));"));
        assertTrue(title.contains("titleView.setTextSize(14.0F);"));
        assertTrue(title.contains("titleView.setTypeface(null, Typeface.BOLD);"));

        String meta = bodyText(SIG_META);
        assertTrue(meta.contains("new SimpleDateFormat(\"yyyy-MM-dd HH:mm\", Locale.CHINA)"));
        assertTrue(meta.contains("meta.setText(DocsText.charsMeta(when, e.chars));"));
        assertTrue(meta.contains("meta.setTextSize(11.0F);"));
        assertTrue(meta.contains("meta.setPadding(0, p.host.dp(4), 0, 0);"));
    }

    @Test
    public void peekKeepsFlatteningAndEllipsis() {
        String b = bodyText(SIG_PEEK);
        assertTrue(b.contains("String pv = e.preview == null ? \"\" : e.preview.replace('\\n', ' ').trim();"));
        assertTrue(b.contains("if (pv.length() >= 140) {"));
        assertTrue(b.contains("pv = pv + \"…\";"));
        assertTrue(b.contains("peek.setText(pv);"));
        assertTrue(b.contains("peek.setLineSpacing(p.host.dp(2), 1.1F);"));
        assertTrue(b.contains("peek.setTextSize(12.0F);"));
    }

    @Test
    public void rowKeepsEndGravity() {
        String b = bodyText(SIG_ROW);
        assertTrue(b.contains("row.setGravity(Gravity.END);"));
        assertTrue(b.contains("rlp.setMargins(0, p.host.dp(10), 0, 0);"));
        assertTrue(b.contains("return row;"));
    }

    @Test
    public void deleteKeepsConfirmCopy() {
        String b = bodyText(SIG_DEL);
        assertTrue(b.contains("Button del = p.ghostBtn(CommonLabels.delete());"));
        assertTrue(b.contains("del.setTextColor(p.host.col(R.color.danger));"));
        assertTrue(b.contains("p.host.showStyledConfirm(DocsText.deleteDiaryTitle(),"));
        assertTrue(b.contains("DocsText.deleteDiaryMessage(e.title, e.chars),"));
        assertTrue(b.contains("p.host.db().deleteDiaryEntry(e.id);"));
        assertTrue(b.contains("p.renderDocsUi();"));
        assertTrue(b.contains("p.host.toast(DocsText.deletedDiary(e.title));"));
        assertTrue(b.contains("row.addView(del);"));
    }

    @Test
    public void peekAndExportKeepTargets() {
        String peek = bodyText(SIG_PEEK_BTN);
        assertTrue(peek.contains("Button peekBtn = p.ghostBtn(DocsText.peekFull());"));
        assertTrue(peek.contains("p.showDocContent(DocsText.diaryIcon(), e.title,"));
        assertTrue(peek.contains("p.host.db().getDiaryContent(e.id)));"));
        assertTrue(peek.contains("p0.setMarginStart(p.host.dp(6));"));
        assertTrue(peek.contains("row.addView(peekBtn, p0);"));

        String export = bodyText(SIG_EXPORT);
        assertTrue(export.contains("Button export = p.primaryBtn(DocsText.export(), p.host.col(R.color.onAccent));"));
        assertTrue(export.contains("export.setOnClickListener(v -> saveDiaryToDownloads(e));"));
        assertTrue(export.contains("row.addView(export, p1);"));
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
        fail("DocsPanel.java not found");
    }
}