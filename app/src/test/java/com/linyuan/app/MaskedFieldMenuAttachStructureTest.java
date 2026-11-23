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
 * 锁住第 289 轮对 MaskedFieldMenu.attach 的拆分：原来 58 行里同时塞着「匿名 ActionMode.Callback（补齐菜单、
 * 处理点击）」与两行挂载，现在回调由 `buildActionModeCallback` 造，菜单补齐与点击处理各成一个方法。
 *
 * <p>这是密码框自带选择菜单的接管点：非密码态一律不接管（返回 false 让系统自己处理）；密码态下复制必须走
 * 真实值、粘贴走 pasteInto、全选直接选中；菜单里三项按 id 5/6/8 加，已有就不重复加，全选只在密码态出现。
 */
public class MaskedFieldMenuAttachStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/MaskedFieldMenu.java";

    private static final String SIG = "    public static void attach(final EditText et) {        if (et == null) return;";

    private static final String SIG_CB = "    private static ActionMode.Callback buildActionModeCallback(final EditText et) {";

    private static final String SIG_ITEMS = "    private static void addMaskedMenuItems(EditText et, Menu menu) {";

    private static final String SIG_ACTION = "    private static boolean handleMaskedAction(EditText et, ActionMode mode, MenuItem item) {";

    private static final String[] MAIN = {
            "ActionMode.Callback cb = buildActionModeCallback(et);",
            "et.setCustomSelectionActionModeCallback(cb);",
            "et.setCustomInsertionActionModeCallback(cb);",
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
        fail("MaskedFieldMenu.java not found from " + new File("").getAbsolutePath());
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

    private static List<String> bodyFromDeclLine(List<String> lines, int decl) {
        int depth = 0;
        for (int j = decl; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0 && j > decl) return lines.subList(decl + 1, j);
        }
        throw new AssertionError("unterminated method at line " + (decl + 1));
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
    public void mainOnlyInstallsTheCallback() {
        List<String> b = bodyFromDeclLine(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("attach must stay small (was 58 lines): " + b.size(), b.size() <= 8);
        assertEquals("attach statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerHoldsTheCallbackBody() {
        String all = String.join("\n", bodyFromDeclLine(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not check masking", all.contains("isMasked("));
        assertFalse("main must not build menus", all.contains("menu.add("));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_CB, SIG_ITEMS, SIG_ACTION}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void callbackKeepsFourOverrides() {
        String b = bodyText(SIG_CB);
        assertTrue(b.contains("return new ActionMode.Callback() {"));
        assertTrue(b.contains("public boolean onCreateActionMode(ActionMode mode, Menu menu) {"));
        assertTrue(b.contains("addMaskedMenuItems(et, menu);"));
        assertTrue(b.contains("return handleMaskedAction(et, mode, item);"));
        assertTrue(b.contains("public void onDestroyActionMode(ActionMode mode) {"));
    }

    @Test
    public void itemsKeepIdsAndConditions() {
        String b = bodyText(SIG_ITEMS);
        assertTrue(b.contains("boolean masked = isMasked(et);"));
        assertTrue(b.contains("menu.add(Menu.NONE, android.R.id.copy, 5, MaskedFieldText.copy())"));
        assertTrue(b.contains("menu.findItem(android.R.id.paste) == null && clipboardHasText(et.getContext())"));
        assertTrue(b.contains("menu.add(Menu.NONE, android.R.id.paste, 6, MaskedFieldText.paste())"));
        assertTrue(b.contains("if (masked && menu.findItem(android.R.id.selectAll) == null) {"));
        assertTrue(b.contains("menu.add(Menu.NONE, android.R.id.selectAll, 8, MaskedFieldText.selectAll())"));
        assertTrue(b.contains("MenuItem.SHOW_AS_ACTION_IF_ROOM"));
    }

    @Test
    public void actionKeepsMaskGuardAndThreeBranches() {
        String b = bodyText(SIG_ACTION);
        assertTrue(b.contains("if (!isMasked(et)) {"));
        assertTrue(b.contains("et.selectAll();"));
        assertTrue(b.contains("pasteInto(et);"));
        assertTrue(b.contains("copyRealValue(et)"));
        assertTrue(b.contains("mode.finish();"));
        assertTrue(b.contains("return false;"));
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
        fail("MaskedFieldMenu.java not found");
    }
}