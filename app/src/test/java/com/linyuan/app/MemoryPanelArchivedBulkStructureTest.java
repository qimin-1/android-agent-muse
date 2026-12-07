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
 * 锁住第 269 轮对 MemoryPanel.wireArchivedBulk 的拆分：原来 61 行里「计数条回调 + 全选/全不选/反选
 * + 恢复选中 + 删除选中」四段接线挤在一条方法里。
 *
 * <p>归档页的批量操作是不可逆的：恢复要「逐条取消归档 → 清空选择 → 关弹窗 → 重载 → 报条数」，
 * 删除要「逐条真删（红色按钮、危险项默认不聚焦）」；反选必须先算目标集合再统一应用，
 * 否则边遍历边翻转会读到中间状态、勾选错位。这些顺序或文案走动都会让用户删错条目。
 */
public class MemoryPanelArchivedBulkStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/MemoryArchivedDialog.java";

    private static final String SIG = "    private void wireBulk(final Button btnAll, final Button btnInv, final Button btnNone,";

    private static final String SIG_PICK = "    private void wirePickBar(final Button btnAll, final Button btnInv, final Button btnNone,";

    private static final String SIG_RESTORE = "    private void wireRestoreSelected(final Button btnRestoreSel,";

    private static final String SIG_DELETE = "    private void wireDeleteSelected(final Button btnDeleteSel,";

    private static final String[] MAIN = {
            "syncBar[0] = () -> {",
            "pickCount.setText(MemoryPanelText.pickCount(pickedIds.size(), items.size()));",
            "btnRestoreSel.setEnabled(!pickedIds.isEmpty());",
            "btnDeleteSel.setEnabled(!pickedIds.isEmpty());",
            "};",
            "wirePickBar(btnAll, btnInv, btnNone, pickedIds, cardIds, checkSetters);",
            "wireRestoreSelected(btnRestoreSel, pickedIds, dlg);",
            "wireDeleteSelected(btnDeleteSel, pickedIds, dlg);",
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
    public void mainKeepsCounterAndDelegatesThreeGroups() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("wireArchivedBulk must stay small (was 61 lines): " + b.size(), b.size() <= 12);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerConfirmsOrMutates() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not confirm", all.contains("showStyledConfirm("));
        assertFalse("main must not unarchive", all.contains("setMemoryArchived("));
        assertFalse("main must not delete", all.contains("deleteMemory("));
        assertFalse("main must not dismiss", all.contains("dlg.dismiss()"));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_PICK, SIG_RESTORE, SIG_DELETE}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void pickBarKeepsInverseSnapshot() {
        String b = bodyText(SIG_PICK);
        assertTrue(b.contains("for (Consumer<Boolean> s : checkSetters) {"));
        assertTrue(b.contains("s.accept(true);"));
        assertTrue(b.contains("s.accept(false);"));
        assertTrue(b.contains("// 先算出目标集合再统一应用：边遍历边翻转会读到中间状态。"));
        assertTrue(b.contains("for (Long id : cardIds) {"));
        assertTrue(b.contains("if (!pickedIds.contains(id)) {"));
        assertTrue(b.contains("target.add(id);"));
        assertTrue(b.contains("checkSetters.get(i).accept(target.contains(cardIds.get(i)));"));
    }

    @Test
    public void restoreKeepsConfirmWordingAndCleanup() {
        String b = bodyText(SIG_RESTORE);
        assertTrue(b.contains("btnRestoreSel.setTextColor(p.host().col(R.color.accent));"));
        assertTrue(b.contains("btnRestoreSel.setEnabled(false);"));
        assertTrue(b.contains("if (pickedIds.isEmpty()) {"));
        assertTrue(b.contains("p.host().showStyledConfirm(MemoryPanelText.restoreSelectedTitle(n),"));
        assertTrue(b.contains("MemoryPanelText.restoreSelectedMessage(), MemoryPanelText.restoreConfirm(), false, () -> {"));
        assertTrue(b.contains("p.host().db().setMemoryArchived(id, false);"));
        assertTrue(b.contains("p.host().toast(MemoryPanelText.restoredCount(n));"));
    }

    @Test
    public void deleteKeepsDangerFlagAndWording() {
        String b = bodyText(SIG_DELETE);
        assertTrue(b.contains("btnDeleteSel.setTextColor(p.host().col(R.color.danger));"));
        assertTrue(b.contains("p.host().showStyledConfirm(MemoryPanelText.deleteSelectedTitle(n),"));
        assertTrue(b.contains("MemoryPanelText.deleteSelectedMessage(), CommonLabels.delete(), true, () -> {"));
        assertTrue(b.contains("p.host().db().deleteMemory(id);"));
        assertTrue(b.contains("pickedIds.clear();"));
        assertTrue(b.contains("dlg.dismiss();"));
        assertTrue(b.contains("p.showArchived();"));
        assertTrue(b.contains("p.load();"));
        assertTrue(b.contains("p.host().toast(MemoryPanelText.deletedCount(n));"));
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
        fail("MemoryPanel.java not found");
    }
}