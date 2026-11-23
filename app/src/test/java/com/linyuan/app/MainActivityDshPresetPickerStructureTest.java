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
 * 锁住第 195 轮对电脑专家角色选择器的拆分（r338 起整块搬进 ui/DshPickers）：原来 63 行在 presets.list
 * 的回调里连做「守卫 → 建卡片/滚动区 →『跟随默认』行 → 逐条专家角色 → 关窗」，现在主方法只留守卫与
 * 三次接线，复用 r194 抽出的 buildDshScroll / attachDshPickerCard，并按行拆成三个 helper。
 *
 * <p>专家角色选择决定「之后新建的电脑会话用谁」。两条 presets.use 的载荷（空 id / 具体 id）、
 * 副标题里的「默认」标记、空名字回落 id、失败提示与刷新状态，都必须逐字保留。
 */
public class MainActivityDshPresetPickerStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/DshPickers.java";

    private static final String SIG = "    public void showDshPresetPicker() {";

    private static final String SIG_DEFAULT_ROW =
            "    private void addDshDefaultPresetRow(LinearLayout list, final android.app.Dialog[] holder) {";

    private static final String SIG_ROWS =
            "    private void addDshPresetRows(LinearLayout list, JSONArray presets,";

    private static final String SIG_ROW =
            "    private void addDshPresetRow(LinearLayout list, JSONObject p, final android.app.Dialog[] holder) {";

    private static final String SIG_ATTACH =
            "    private void attachDshPickerCard(LinearLayout card, NestedLimitScrollView scroll,";

    private static final String[] MAIN = {
            "host.dshRpc(\"presets.list\", new JSONObject(), (ok, result, error) -> {",
            "if (!ok || result == null) {",
            "host.toast(DshPickerText.presetsFailed(error));",
            "return;",
            "}",
            "LinearLayout card = dshPickerCard(DshPickerText.presetPickerTitle(),",
            "DshPickerText.presetPickerHint());",
            "NestedLimitScrollView scroll = buildDshScroll(360);",
            "LinearLayout list = new LinearLayout(host.activity());",
            "list.setOrientation(LinearLayout.VERTICAL);",
            "final android.app.Dialog[] holder = new android.app.Dialog[1];",
            "addDshDefaultPresetRow(list, holder);",
            "addDshPresetRows(list, result.optJSONArray(\"presets\"), holder);",
            "attachDshPickerCard(card, scroll, list, holder);",
            "});",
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
        fail("DshPickers.java not found from " + new File("").getAbsolutePath());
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
    public void mainKeepsGuardAndThreeCalls() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("showDshPresetPicker must stay small (was 63 lines): " + b.size(), b.size() <= 22);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsRowsOrTheDialog() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not loop presets", all.contains("for (int i = 0"));
        assertFalse("main must not build rows", all.contains("dshPickRow("));
        assertFalse("main must not show the dialog", all.contains("StyledDialog.show("));
        assertFalse("main must not wire presets.use", all.contains("presets.use"));
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_DEFAULT_ROW, SIG_ROWS, SIG_ROW}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
        // attachDshPickerCard 与 buildDshScroll 是 r194 抽出的共用尾部，声明在更靠前的位置。
        assertTrue("attachDshPickerCard must be the shared tail declared before the pickers",
                signatureAt(lines, SIG_ATTACH) < signatureAt(lines, SIG));
    }

    @Test
    public void sharedCardHelpersAreReusedByBothPickers() {
        List<String> lines = sourceLines();
        int scrollCalls = 0;
        int attachCalls = 0;
        for (String l : lines) {
            String t = l.trim();
            if (t.equals("NestedLimitScrollView scroll = buildDshScroll(360);")) scrollCalls++;
            if (t.equals("attachDshPickerCard(card, scroll, list, holder);")) attachCalls++;
        }
        assertEquals("both pickers must share buildDshScroll", 2, scrollCalls);
        assertEquals("both pickers must share attachDshPickerCard", 2, attachCalls);
    }

    @Test
    public void defaultRowClearsThePresetAndRefreshes() {
        String b = bodyText(SIG_DEFAULT_ROW);
        assertTrue(b.contains("dshPickRow(list, DshPickerText.followDefault(), DshPickerText.followDefaultSub(), () -> {"));
        assertTrue(b.contains("if (holder[0] != null) holder[0].dismiss();"));
        assertTrue(b.contains("try { args.put(\"id\", \"\"); } catch (Throwable ignored) { }"));
        assertTrue(b.contains("host.dshRpc(\"presets.use\", args, (ok2, result2, error2) -> {"));
        assertTrue(b.contains("host.toast(DshPickerText.presetSetFailed(error2));"));
        assertTrue(b.contains("host.toast(DshPickerText.followDefaultToast());"));
        assertTrue(b.contains("host.refreshStatus();"));
    }

    @Test
    public void rowsKeepNullGuardAndPerRowDelegation() {
        String b = bodyText(SIG_ROWS);
        assertTrue(b.contains("if (presets != null) {"));
        assertTrue(b.contains("for (int i = 0; i < presets.length(); i++) {"));
        assertTrue(b.contains("if (p == null) continue;"));
        assertTrue(b.contains("addDshPresetRow(list, p, holder);"));
    }

    @Test
    public void rowKeepsSubtitleDefaultsAndPayload() {
        String b = bodyText(SIG_ROW);
        assertTrue(b.contains("String id = host.jsonText(p, \"id\");"));
        assertTrue(b.contains("String name = host.jsonText(p, \"name\");"));
        assertTrue(b.contains("boolean isDefault = p.optBoolean(\"isDefault\", false);"));
        assertTrue(b.contains("StringBuilder sub = new StringBuilder(id);"));
        assertTrue(b.contains("if (isDefault) sub.append(DshPickerText.presetDefaultMarker());"));
        assertTrue(b.contains("if (!desc.isEmpty()) sub.append(\" · \").append(desc);"));
        assertTrue(b.contains("dshPickRow(list, name.isEmpty() ? id : name, sub.toString(), () -> {"));
        assertTrue(b.contains("try { args.put(\"id\", id); } catch (Throwable ignored) { }"));
        assertTrue(b.contains("host.toast(DshPickerText.presetAppliedToast(name, id));"));
        assertTrue(b.contains("host.refreshStatus();"));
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
        fail("DshPickers.java not found");
    }
}