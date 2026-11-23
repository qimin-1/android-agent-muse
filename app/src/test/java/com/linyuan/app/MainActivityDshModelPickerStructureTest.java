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
 * 锁住第 194 轮对电脑模型选择器的拆分（r338 起整块搬进 ui/DshPickers）：原来 67 行在 models.list 的
 * 回调里连做「守卫 → 建卡片/滚动区 → 双层循环铺服务商与模型 → 思考档位摘要 → 点选分发 → 关窗」，
 * 现在主方法只保留守卫与两次接线，细节分给 buildDshScroll / addDshModelGroups / addDshModelRow /
 * attachDshPickerCard。
 *
 * <p>这是电脑模型选择页的数据线：分组标题、模型副标题（服务商 · 思考档位 · 描述）、
 * 有思考档位先选强度、无档位直接应用。任何一处漏掉，用户点模型就会没反应或切错档。
 */
public class MainActivityDshModelPickerStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/DshPickers.java";

    private static final String SIG = "    public void showDshModelPicker() {";

    private static final String SIG_SCROLL = "    private NestedLimitScrollView buildDshScroll(int maxHeightDp) {";

    private static final String SIG_GROUPS =
            "    private void addDshModelGroups(LinearLayout list, JSONArray groups,";

    private static final String SIG_ROW =
            "    private void addDshModelRow(LinearLayout list, JSONObject group, JSONObject m,";

    private static final String SIG_CARD =
            "    private void attachDshPickerCard(LinearLayout card, NestedLimitScrollView scroll,";

    private static final String[] MAIN = {
            "host.dshRpc(\"models.list\", new JSONObject(), (ok, result, error) -> {",
            "if (!ok || result == null) {",
            "host.toast(DshPickerText.modelsFailed(error));",
            "return;",
            "}",
            "LinearLayout card = dshPickerCard(DshPickerText.modelPickerTitle(), DshPickerText.modelPickerHint());",
            "NestedLimitScrollView scroll = buildDshScroll(360);",
            "LinearLayout list = new LinearLayout(host.activity());",
            "list.setOrientation(LinearLayout.VERTICAL);",
            "JSONArray groups = result.optJSONArray(\"groups\");",
            "final android.app.Dialog[] holder = new android.app.Dialog[1];",
            "addDshModelGroups(list, groups, holder);",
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
    public void mainKeepsGuardAndTwoCalls() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("showDshModelPicker must stay small (was 67 lines): " + b.size(), b.size() <= 20);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerLoopsOrShowsTheDialog() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not loop groups", all.contains("for (int i = 0"));
        assertFalse("main must not build rows", all.contains("dshPickRow("));
        assertFalse("main must not show the dialog", all.contains("StyledDialog.show("));
    }

    @Test
    public void everyHelperIsDeclaredOnceAndCalledOnce() {
        List<String> lines = sourceLines();
        String[] names = {"buildDshScroll", "addDshModelGroups", "addDshModelRow", "attachDshPickerCard"};
        for (String name : names) {
            int decl = 0;
            int calls = 0;
            for (String l : lines) {
                String t = l.trim();
                if (t.startsWith("private ") && t.contains(" " + name + "(")) decl++;
                if (t.contains(name + "(") && !t.startsWith("private ")) calls++;
            }
            assertEquals("decl count for " + name, 1, decl);
            assertTrue("call count for " + name, calls >= 1);
        }
    }

    @Test
    public void helpersFollowTheMainMethodInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_SCROLL, SIG_GROUPS, SIG_ROW, SIG_CARD}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void groupsKeepHeadersAndRecurseIntoRows() {
        String b = bodyText(SIG_GROUPS);
        assertTrue(b.contains("if (groups != null) {"));
        assertTrue(b.contains("TextView header = new TextView(host.activity());"));
        assertTrue(b.contains("header.setText(DshPickerText.groupHeader(host.jsonText(group, \"name\"), host.jsonText(group, \"id\")));"));
        assertTrue(b.contains("header.setTextColor(host.col(R.color.muted));"));
        assertTrue(b.contains("header.setTextSize(11);"));
        assertTrue(b.contains("header.setPadding(host.dp(2), host.dp(10), 0, host.dp(2));"));
        assertTrue(b.contains("list.addView(header);"));
        assertTrue(b.contains("if (models == null) continue;"));
        assertTrue(b.contains("addDshModelRow(list, group, m, holder);"));
    }

    @Test
    public void rowKeepsEffortSummaryAndDispatch() {
        String b = bodyText(SIG_ROW);
        assertTrue(b.contains("String provider = host.jsonText(group, \"id\");"));
        assertTrue(b.contains("String modelId = host.jsonText(m, \"id\");"));
        assertTrue(b.contains("JSONObject reasoning = m.optJSONObject(\"reasoning\");"));
        assertTrue(b.contains("sub.append(DshPickerText.thinkingMarker());"));
        assertTrue(b.contains("if (k > 0) sub.append(\"/\");"));
        assertTrue(b.contains("if (!desc.isEmpty()) sub.append(\" · \").append(desc);"));
        assertTrue(b.contains("dshPickRow(list, host.jsonText(m, \"name\"), sub.toString(), () -> {"));
        assertTrue(b.contains("showDshEffortPicker(provider, modelId, reasoning, onApplied);"));
        assertTrue(b.contains("applyDshModel(provider, modelId, null, onApplied);"));
    }

    @Test
    public void scrollAndCardKeepSizes() {
        String scroll = bodyText(SIG_SCROLL);
        assertTrue(scroll.contains("scroll.setMaxHeightPx(host.dp(maxHeightDp));"));
        assertTrue(scroll.contains("return scroll;"));

        String b = bodyText(SIG_CARD);
        assertTrue(b.contains("scroll.addView(list, new FrameLayout.LayoutParams("));
        assertTrue(b.contains("slp.topMargin = host.dp(8);"));
        assertTrue(b.contains("Button close = StyledDialog.ghostBtn(host.activity(), CommonLabels.close());"));
        assertTrue(b.contains("card.addView(StyledDialog.buttonRows(host.activity(), close));"));
        assertTrue(b.contains("holder[0] = StyledDialog.show(host.activity(), card, 0.92f);"));
        assertTrue(b.contains("close.setOnClickListener(v -> holder[0].dismiss());"));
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