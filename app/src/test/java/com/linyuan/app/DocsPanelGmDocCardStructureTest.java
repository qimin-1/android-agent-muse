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
 * 锁住第 243 轮对 DocsPanel.buildGmDocCard 的拆分：原来 70 行里「卡片外壳 → 📄标题 → 时间/字数/模型
 * 副标题 → 删除/查看/导出/发送四个按钮 → 入卡」连写，现在主方法只做装配，八个零件各自成方法。
 *
 * <p>这张卡是群聊「方案文档」的入口：删除不可恢复要走二次确认、查看要按 id 重取全文、导出写 Download、
 * 发送走 FileProvider 分享——四个按钮的顺序与颜色是用户既有路径，不能换位或丢挂。
 */
public class DocsPanelGmDocCardStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/DocsExtraViews.java";

    private static final String SIG = "    private View buildGmDocCard(final AppDatabase.GmDoc d) {";

    private static final String SIG_SHELL = "    private LinearLayout buildGmDocCardShell() {";

    private static final String SIG_TITLE = "    private TextView buildGmDocTitle(AppDatabase.GmDoc d) {";

    private static final String SIG_META = "    private TextView buildGmDocMeta(AppDatabase.GmDoc d) {";

    private static final String SIG_ROW = "    private LinearLayout buildGmDocButtonRow() {";

    private static final String SIG_DEL = "    private void addDeleteGmDocButton(LinearLayout row, final AppDatabase.GmDoc d) {";

    private static final String SIG_PEEK = "    private void addPeekGmDocButton(LinearLayout row, final AppDatabase.GmDoc d) {";

    private static final String SIG_SAVE = "    private void addSaveGmDocButton(LinearLayout row, final AppDatabase.GmDoc d) {";

    private static final String SIG_SHARE = "    private void addShareGmDocButton(LinearLayout row, final AppDatabase.GmDoc d) {";

    private static final String[] MAIN = {
            "LinearLayout card = buildGmDocCardShell();",
            "card.addView(buildGmDocTitle(d));",
            "card.addView(buildGmDocMeta(d));",
            "LinearLayout row = buildGmDocButtonRow();",
            "addDeleteGmDocButton(row, d);",
            "addPeekGmDocButton(row, d);",
            "addSaveGmDocButton(row, d);",
            "addShareGmDocButton(row, d);",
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
        assertTrue("buildGmDocCard must stay small (was 70 lines): " + b.size(), b.size() <= 12);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsButtons() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not create buttons", all.contains("ghostBtn("));
        assertFalse("main must not format dates", all.contains("SimpleDateFormat"));
        assertFalse("main must not set colours", all.contains("setTextColor"));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_SHELL, SIG_TITLE, SIG_META, SIG_ROW, SIG_DEL, SIG_PEEK,
                SIG_SAVE, SIG_SHARE}) {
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
        assertTrue(title.contains("title.setText(DocsText.docTitle(DocsPanel.isBlank(d.title) ? DocsText.unnamedPlan() : d.title));"));
        assertTrue(title.contains("title.setTextSize(14.0F);"));
        assertTrue(title.contains("title.setTypeface(null, Typeface.BOLD);"));

        String meta = bodyText(SIG_META);
        assertTrue(meta.contains("new SimpleDateFormat(\"yyyy-MM-dd HH:mm\", Locale.CHINA)"));
        assertTrue(meta.contains("new StringBuilder(DocsText.charsMeta(when, d.contentLength));"));
        assertTrue(meta.contains("if (!DocsPanel.isBlank(d.modelName)) {"));
        assertTrue(meta.contains("mb.append(\" · \").append(d.modelName);"));
        assertTrue(meta.contains("meta.setTextSize(11.0F);"));
        assertTrue(meta.contains("meta.setPadding(0, p.host.dp(4), 0, 0);"));
    }

    @Test
    public void rowKeepsEndGravity() {
        String b = bodyText(SIG_ROW);
        assertTrue(b.contains("row.setGravity(Gravity.END);"));
        assertTrue(b.contains("rlp.setMargins(0, p.host.dp(10), 0, 0);"));
        assertTrue(b.contains("return row;"));
    }

    @Test
    public void deleteAndPeekKeepTargets() {
        String del = bodyText(SIG_DEL);
        assertTrue(del.contains("Button del = p.ghostBtn(CommonLabels.delete());"));
        assertTrue(del.contains("del.setTextColor(p.host.col(R.color.danger));"));
        assertTrue(del.contains("del.setOnClickListener(v -> confirmDeleteGmDoc(d));"));
        assertTrue(del.contains("row.addView(del);"));

        String peek = bodyText(SIG_PEEK);
        assertTrue(peek.contains("Button peek = p.ghostBtn(DocsText.peek());"));
        assertTrue(peek.contains("AppDatabase.GmDoc full = p.host.db().getGmDoc(d.id);"));
        assertTrue(peek.contains("p.showDocContent(d.title, full == null ? \"\" : full.content);"));
        assertTrue(peek.contains("p0.setMarginStart(p.host.dp(6));"));
        assertTrue(peek.contains("row.addView(peek, p0);"));
    }

    @Test
    public void saveAndShareKeepTargets() {
        String save = bodyText(SIG_SAVE);
        assertTrue(save.contains("Button save = p.primaryBtn(DocsText.export(), p.host.col(R.color.onAccent));"));
        assertTrue(save.contains("save.setOnClickListener(v -> saveGmDocToDownloads(d));"));
        assertTrue(save.contains("p1.setMarginStart(p.host.dp(6));"));
        assertTrue(save.contains("row.addView(save, p1);"));

        String share = bodyText(SIG_SHARE);
        assertTrue(share.contains("Button share = p.primaryBtn(DocsText.share(), p.host.col(R.color.onAccent));"));
        assertTrue(share.contains("share.setBackgroundResource(R.drawable.btn_secondary);"));
        assertTrue(share.contains("share.setTextColor(p.host.col(R.color.accent));"));
        assertTrue(share.contains("share.setOnClickListener(v -> shareGmDocFile(d));"));
        assertTrue(share.contains("row.addView(share, p2);"));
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