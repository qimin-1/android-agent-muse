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
 * 锁住第 250 轮对归档弹窗的拆分（L-010 起整体外提到 PerceptionArchiveDialog）：原来 69 行里
 * 「弹窗外壳（22dp 圆角）→ 📦标题 → 滚动列表 → 关闭行 → refresh 闭包（读库/空态/铺卡片/页脚）→ 接线与显示」连写，
 * 现在 refresh 只有一句委托。
 *
 * <p>归档弹窗是感知历史的唯一出口：展示上限从 500 起、刷新要先清空再读总数、空库要明说、
 * 否则逐卡铺设并补页脚（页脚负责「再显示更多」）。任何一处走动都会让用户看不到或重复看到归档。
 */
public class PerceptionViewArchiveStructureTest {

    private static final String REL =
            "src/main/java/com/linyuan/app/perception/PerceptionArchiveDialog.java";

    private static final String SIG = "    void show(Runnable onChanged) {";

    private static final String SIG_BOX = "    private LinearLayout buildArchiveBox() {";

    private static final String SIG_TITLE = "    private TextView buildArchiveTitle() {";

    private static final String SIG_LIST = "    private LinearLayout buildArchiveList(LinearLayout box) {";

    private static final String SIG_ROW = "    private Button buildArchiveButtonRow(LinearLayout box) {";

    private static final String SIG_REFRESH = "    private void refreshArchiveList(LinearLayout list, int[] shownCount, Runnable[] refresh,";

    private static final String[] MAIN = {
            "final Dialog dlg = new Dialog(act);",
            "LinearLayout box = buildArchiveBox();",
            "box.addView(buildArchiveTitle());",
            "LinearLayout list = buildArchiveList(box);",
            "Button closeB = buildArchiveButtonRow(box);",
            "final Runnable[] refresh = new Runnable[1];",
            "final int[] shownCount = {500};",
            "refresh[0] = () -> refreshArchiveList(list, shownCount, refresh, onChanged);",
            "refresh[0].run();",
            "closeB.setOnClickListener(v -> {",
            "dlg.dismiss();",
            "if (onChanged != null) onChanged.run();",
            "});",
            "dlg.setContentView(box);",
            "applyArchiveWindow(dlg);",
            "dlg.show();",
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
        fail("PerceptionArchiveDialog.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyAssemblesAndDelegates() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("showArchive must stay small (was 69 lines): " + b.size(), b.size() <= 22);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void refreshClosureIsJustADelegation() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not read the db", all.contains("listPerceptionArchive("));
        assertFalse("main must not build cards", all.contains("addArchiveCard("));
        assertFalse("main must not build the empty state", all.contains("归档是空的"));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_BOX, SIG_TITLE, SIG_LIST, SIG_ROW, SIG_REFRESH}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void boxKeepsRoundedSurface() {
        String b = bodyText(SIG_BOX);
        assertTrue(b.contains("box.setOrientation(LinearLayout.VERTICAL);"));
        assertTrue(b.contains("bg.setColor(host.col(R.color.surface));"));
        assertTrue(b.contains("bg.setCornerRadius(host.dp(22));"));
        assertTrue(b.contains("bg.setStroke(host.dp(1), host.col(R.color.border));"));
        assertTrue(b.contains("box.setPadding(host.dp(18), host.dp(16), host.dp(18), host.dp(12));"));
        assertTrue(b.contains("return box;"));
    }

    @Test
    public void titleKeepsIconAndSize() {
        String b = bodyText(SIG_TITLE);
        assertTrue(b.contains("h.setText(PerceptionText.archiveTitle());"));
        assertTrue(b.contains("h.setTextColor(host.col(R.color.text));"));
        assertTrue(b.contains("h.setTextSize(16);"));
        assertTrue(b.contains("h.setTypeface(null, Typeface.BOLD);"));
        assertTrue(b.contains("return h;"));
    }

    @Test
    public void listKeepsFlexibleHeight() {
        String b = bodyText(SIG_LIST);
        assertTrue(b.contains("ScrollView sv = new ScrollView(act);"));
        assertTrue(b.contains("list.setOrientation(LinearLayout.VERTICAL);"));
        assertTrue(b.contains("sv.addView(list);"));
        assertTrue(b.contains("ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);"));
        assertTrue(b.contains("svlp.topMargin = host.dp(10);"));
        assertTrue(b.contains("box.addView(sv, svlp);"));
        assertTrue(b.contains("return list;"));
    }

    @Test
    public void buttonRowKeepsSpacerAndGhost() {
        String b = bodyText(SIG_ROW);
        assertTrue(b.contains("btnRow.setGravity(Gravity.CENTER_VERTICAL);"));
        assertTrue(b.contains("brlp.topMargin = host.dp(8);"));
        assertTrue(b.contains("Button closeB = smallBtn(CommonLabels.close());"));
        assertTrue(b.contains("btnRow.addView(new View(act), new LinearLayout.LayoutParams(0, 1, 1f));"));
        assertTrue(b.contains("btnRow.addView(closeB);"));
        assertTrue(b.contains("return closeB;"));
    }

    @Test
    public void refreshKeepsPagingAndFooter() {
        String b = bodyText(SIG_REFRESH);
        assertTrue(b.contains("List<AppDatabase.PerceptionArchiveItem> items = db.listPerceptionArchive(shownCount[0], 0);"));
        assertTrue(b.contains("list.removeAllViews();"));
        assertTrue(b.contains("int total = db.countPerceptionArchive();"));
        assertTrue(b.contains("empty.setText(PerceptionText.archiveEmpty());"));
        assertTrue(b.contains("addArchiveCard(list, a, shownCount, refresh, onChanged);"));
        assertTrue(b.contains("addArchiveFooter(list, items.size(), total, shownCount, refresh);"));
    }

    @Test
    public void pageSizeStaysFiveHundred() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertTrue(all.contains("final int[] shownCount = {500};"));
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
        fail("PerceptionArchiveDialog.java not found");
    }
}