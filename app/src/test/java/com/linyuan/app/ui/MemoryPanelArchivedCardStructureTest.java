package com.linyuan.app.ui;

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
 * 锁住第 179 轮对 MemoryPanel.buildArchivedCard 的拆分：原来 86 行的「建卡 → 勾选底色/选择器 →
 * 正文/元信息 → 恢复/删除按钮 → 挂进列表」现在压成 20 条语句的骨架，细节各归 5 个私有方法。
 *
 * <p>这条链路决定归档页能否多选与恢复：勾选底色不刷新、点卡片不切换、恢复/删除按钮失效，
 * 用户看到的就是一堆点不动的卡片。所以这里逐段钉住语句内容与顺序。
 */
public class MemoryPanelArchivedCardStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/MemoryArchivedDialog.java";

    private static final String[] MAIN_SIG = {
        "    private void buildCard(LinearLayout list, final android.app.Dialog dlg,",
        "                           final AppDatabase.MemoryItem it, SimpleDateFormat fmt,",
        "                           final java.util.LinkedHashSet<Long> pickedIds,",
        "                           final java.util.List<Long> cardIds,",
        "                           final java.util.List<Consumer<Boolean>> checkSetters,",
        "                           final Runnable[] syncBar) {",
    };

    private static final String[] PAINTER_SIG = {
        "    private Runnable makePainter(final LinearLayout card, final boolean[] checked) {",
    };

    private static final String[] SELECTOR_SIG = {
        "    private Consumer<Boolean> makeSelector(final boolean[] checked,",
        "                                           final AppDatabase.MemoryItem it,",
        "                                           final Runnable paint,",
        "                                           final java.util.LinkedHashSet<Long> pickedIds,",
        "                                           final Runnable[] syncBar) {",
    };

    private static final String[] CONTENT_SIG = {
        "    private void addContent(final LinearLayout card, final AppDatabase.MemoryItem it) {",
    };

    private static final String[] META_SIG = {
        "    private void addMeta(final LinearLayout card, final AppDatabase.MemoryItem it, SimpleDateFormat fmt) {",
    };

    private static final String[] ACTION_SIG = {
        "    private void addActionRow(final LinearLayout card, final AppDatabase.MemoryItem it,",
        "                              final android.app.Dialog dlg) {",
    };

    private static final String[] MAIN = {
        "final boolean[] checked = {false};",
        "LinearLayout card = new LinearLayout(p);",
        "card.setOrientation(LinearLayout.VERTICAL);",
        "card.setPadding(p.host().dp(12), p.host().dp(12), p.host().dp(12), p.host().dp(8));",
        "// 勾选态用底色+描边表示（和群聊那边的可选行一致），不再塞一个复选框：",
        "// 卡片本身可点，少一个要精确命中的小目标。",
        "final Runnable paint = makePainter(card, checked);",
        "// 唯一改勾选的地方：改状态 -> 同步 id 集合 -> 重绘 -> 刷新计数",
        "final Consumer<Boolean> setSel = makeSelector(checked, it, paint, pickedIds, syncBar);",
        "cardIds.add(it.id);",
        "checkSetters.add(setSel);",
        "paint.run();",
        "addContent(card, it);",
        "addMeta(card, it, fmt);",
        "card.setOnClickListener(v -> setSel.accept(!checked[0]));",
        "addActionRow(card, it, dlg);",
        "LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(",
        "ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);",
        "clp.setMargins(0, 0, 0, p.host().dp(10));",
        "list.addView(card, clp);",
    };

    private static final String[] PAINTER = {
        "return () -> {",
        "GradientDrawable cbg = new GradientDrawable();",
        "cbg.setColor(p.host().col(checked[0] ? R.color.accentSoft : R.color.surface));",
        "cbg.setCornerRadius(p.host().dp(14));",
        "cbg.setStroke(p.host().dp(1), p.host().col(checked[0] ? R.color.accent : R.color.border));",
        "card.setBackground(cbg);",
        "};",
    };

    private static final String[] SELECTOR = {
        "return value -> {",
        "checked[0] = value;",
        "if (value) {",
        "pickedIds.add(it.id);",
        "} else {",
        "pickedIds.remove(it.id);",
        "}",
        "paint.run();",
        "if (syncBar[0] != null) {",
        "syncBar[0].run();",
        "}",
        "};",
    };

    private static final String[] CONTENT = {
        "TextView content = new TextView(p);",
        "content.setText(it.content);",
        "content.setTextColor(p.host().col(R.color.text));",
        "content.setTextSize(13);",
        "content.setLineSpacing(0f, 1.2f);",
        "card.addView(content);",
    };

    private static final String[] META = {
        "TextView meta = new TextView(p);",
        "// 既然两侧混列，就逐条标清归属。",
        "boolean isAsstRow = it.store != null && it.store.startsWith(\"asst:\");",
        "meta.setText(MemoryPanelText.archivedMeta(",
        "isAsstRow, it.category, fmt.format(new Date(it.createdAt)), it.useCount));",
        "meta.setTextColor(p.host().col(R.color.faint));",
        "meta.setTextSize(11);",
        "meta.setPadding(0, p.host().dp(6), 0, 0);",
        "card.addView(meta);",
    };

    private static final String[] ACTION = {
        "LinearLayout row = new LinearLayout(p);",
        "row.setGravity(Gravity.END);",
        "LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(",
        "ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);",
        "rlp.setMargins(0, p.host().dp(8), 0, 0);",
        "row.setLayoutParams(rlp);",
        "Button restore = p.host().smallButton(MemoryPanelText.restoreUse());",
        "restore.setTextColor(p.host().col(R.color.accent));",
        "restore.setOnClickListener(v -> {",
        "p.host().db().setMemoryArchived(it.id, false);",
        "dlg.dismiss();",
        "p.showArchived();",
        "p.load();",
        "p.host().toast(MemoryPanelText.restored());",
        "});",
        "row.addView(restore);",
        "Button del = p.host().smallButton(MemoryPanelText.deleteForever());",
        "del.setTextColor(p.host().col(R.color.danger));",
        "final String preview = it.content.length() > 60 ? it.content.substring(0, 60) + \"…\" : it.content;",
        "del.setOnClickListener(v -> p.host().showStyledConfirm(MemoryPanelText.deleteForeverTitle(),",
        "MemoryPanelText.deleteForeverMessage(preview),",
        "CommonLabels.delete(), true, () -> {",
        "p.host().db().deleteMemory(it.id);",
        "dlg.dismiss();",
        "p.showArchived();",
        "}));",
        "row.addView(del);",
        "card.addView(row);",
    };

    private static final String[][] HELPER_SIGS = {PAINTER_SIG, SELECTOR_SIG, CONTENT_SIG, META_SIG, ACTION_SIG};

    private static final String[][] HELPER_BODIES = {PAINTER, SELECTOR, CONTENT, META, ACTION};

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        return cache = readLines(sourceFile());
    }

    private static File sourceFile() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return f;
            File f2 = new File(dir, "app/" + REL);
            if (f2.isFile()) return f2;
            dir = dir.getParentFile();
        }
        fail("MemoryPanel.java not found from " + new File("").getAbsolutePath());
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

    private static int signatureAt(List<String> lines, String[] sig) {
        int hit = -1;
        for (int i = 0; i + sig.length <= lines.size(); i++) {
            boolean same = true;
            for (int k = 0; k < sig.length; k++) {
                if (!lines.get(i + k).equals(sig[k])) {
                    same = false;
                    break;
                }
            }
            if (same) {
                if (hit >= 0) fail("signature appears more than once: " + sig[0].trim());
                hit = i;
            }
        }
        assertTrue("method not found: " + sig[0].trim(), hit >= 0);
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

    private static List<String> bodyOf(List<String> lines, String[] sig) {
        return bodyAt(lines, signatureAt(lines, sig));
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

    private static List<String> statements(List<String> body) {
        List<String> out = new ArrayList<String>();
        for (String l : body) if (!l.trim().isEmpty()) out.add(l.trim());
        return out;
    }

    @Test
    public void mainIsAShortSkeleton() {
        List<String> b = bodyOf(sourceLines(), MAIN_SIG);
        assertTrue("buildArchivedCard must stay small (was 86 lines): " + b.size(), b.size() <= 30);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainKeepsItsBlankLineLayout() {
        List<String> b = bodyOf(sourceLines(), MAIN_SIG);
        List<Integer> blanks = new ArrayList<Integer>();
        for (int i = 0; i < b.size(); i++) if (b.get(i).trim().isEmpty()) blanks.add(i);
        assertEquals("main body size changed", 25, b.size());
        assertEquals("blank line layout changed", Arrays.asList(4, 13, 16, 18, 20), blanks);
    }

    @Test
    public void helpersAreDeclaredAndCalledOnce() {
        List<String> lines = sourceLines();
        String[] names = {"makePainter", "makeSelector", "addContent",
                "addMeta", "addActionRow"};
        for (String h : names) {
            int decl = 0;
            for (String l : lines) {
                if (l.trim().startsWith("private ") && l.contains(" " + h + "(")) decl++;
            }
            assertEquals("declaration count changed for " + h, 1, decl);
            int calls = 0;
            for (String l : lines) {
                if (l.contains(h + "(") && !l.trim().startsWith("private ")) calls++;
            }
            assertEquals("call count changed for " + h, 1, calls);
        }
    }

    @Test
    public void helpersAreDeclaredInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, MAIN_SIG);
        for (String[] sig : HELPER_SIGS) {
            int at = signatureAt(lines, sig);
            assertTrue(sig[0].trim() + " must be after buildArchivedCard and in order", at > prev);
            prev = at;
        }
    }

    @Test
    public void mainCallsHelpersInOrder() {
        List<String> lines = sourceLines();
        String[] order = {"makePainter", "makeSelector", "addContent",
                "addMeta", "addActionRow"};
        int from = signatureAt(lines, MAIN_SIG);
        for (String h : order) {
            int at = indexOfFrom(lines, h + "(", from);
            assertTrue("missing or out of order: " + h, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void painterKeepsColorsCornerAndStroke() {
        assertEquals(Arrays.asList(PAINTER), statements(bodyOf(sourceLines(), PAINTER_SIG)));
    }

    @Test
    public void selectorKeepsIdSyncAndBarRefresh() {
        assertEquals(Arrays.asList(SELECTOR), statements(bodyOf(sourceLines(), SELECTOR_SIG)));
    }

    @Test
    public void contentKeepsTextAndSpacing() {
        assertEquals(Arrays.asList(CONTENT), statements(bodyOf(sourceLines(), CONTENT_SIG)));
    }

    @Test
    public void metaKeepsStoreTagCategoryTimeAndRecalls() {
        assertEquals(Arrays.asList(META), statements(bodyOf(sourceLines(), META_SIG)));
    }

    @Test
    public void actionRowKeepsRestoreAndDeleteFlows() {
        assertEquals(Arrays.asList(ACTION), statements(bodyOf(sourceLines(), ACTION_SIG)));
    }

    @Test
    public void helpersHaveNoBareBlocks() {
        for (String[] sig : HELPER_SIGS) {
            for (String s : bodyOf(sourceLines(), sig)) {
                assertFalse("bare block in " + sig[0].trim(), s.trim().equals("{"));
            }
        }
    }

    @Test
    public void fileStaysCrlf() {
        try {
            String text = new String(Files.readAllBytes(sourceFile().toPath()),
                    StandardCharsets.UTF_8);
            int nl = 0, crlf = 0;
            for (int i = 0; i < text.length(); i++) {
                if (text.charAt(i) == '\n') {
                    nl++;
                    if (i > 0 && text.charAt(i - 1) == '\r') crlf++;
                }
            }
            assertTrue("MemoryPanel.java must stay CRLF", nl > 0 && nl == crlf);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void mainNoLongerBuildsContentMetaOrButtons() {
        List<String> main = statements(bodyOf(sourceLines(), MAIN_SIG));
        for (String moved : new String[]{"new TextView(", "host.smallButton(", "setGravity(",
                "showStyledConfirm("}) {
            for (String s : main) {
                assertFalse("card parts must stay out of main: " + moved, s.contains(moved));
            }
        }
    }
}
