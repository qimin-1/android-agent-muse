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
 * 锁住第 221 轮对 MainActivity.showPersonaProfile 的拆分：原来 58 行里连做「空档案守卫 → 卡片底板 →
 * 标题 → 可选中正文 → 复制行 → 无边框对话框」，现在主方法只守卫与两段调用。
 *
 * <p>人格档案弹窗要满足：没有档案时提示去蒸馏；正文可长按选中；「复制全文」把档案送剪贴板并提示；
 * 对话框 92% 宽、80% 高且背景透明。任何一处走动，用户会看到空白弹窗或复制不到内容。
 */
public class MainActivityPersonaProfileStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/PersonaPanel.java";

    private static final String MAIN_FILE = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String SIG = "    private void showPersonaProfile() {";

    private static final String SIG_CARD = "    private LinearLayout buildPersonaProfileCard() {";

    private static final String SIG_HEADER = "    private TextView buildPersonaProfileHeader() {";

    private static final String SIG_COPY = "    private LinearLayout buildPersonaProfileCopyRow() {";

    private static final String SIG_DIALOG = "    private void showPersonaProfileDialog(LinearLayout box) {";

    private static final String[] MAIN = {
            "if (isBlank(settings.personaProfile)) {",
            "toast(com.linyuan.app.core.PersonaActionText.noProfilePrompt());",
            "return;",
            "}",
            "LinearLayout box = buildPersonaProfileCard();",
            "showPersonaProfileDialog(box);",
    };

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) return cache = hostless(readLines(f));
            dir = dir.getParentFile();
        }
        fail("MainActivity.java not found from " + new File("").getAbsolutePath());
        return null;
    }

    /** L-011：外提后的宿主前缀 a. 在断言层面还原，保持原语句文本不变。 */
    private static List<String> hostless(List<String> lines) {
        List<String> out = new ArrayList<String>();
        for (String l : lines) out.add(l.replaceAll("(?<![\\w])a\\.", ""));
        return out;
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
    public void mainOnlyGuardsAndDelegates() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("showPersonaProfile must stay small (was 58 lines): " + b.size(), b.size() <= 10);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerStylesOrShows() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not build the card", all.contains("new GradientDrawable()"));
        assertFalse("main must not set the profile text", all.contains("setText(settings.personaProfile)"));
        assertFalse("main must not wire copy", all.contains("ClipData.newPlainText"));
        assertFalse("main must not size the dialog", all.contains("dialogWidthPx("));
    }

    @Test
    public void helpersFollowTheMainMethodInBuildOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_CARD, SIG_HEADER, SIG_COPY, SIG_DIALOG}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void cardKeepsSurfaceAndWeightedBody() {
        String b = bodyText(SIG_CARD);
        assertTrue(b.contains("bg.setColor(col(R.color.surface));"));
        assertTrue(b.contains("bg.setCornerRadius(dp(20));"));
        assertTrue(b.contains("bg.setStroke(dp(1), col(R.color.border));"));
        assertTrue(b.contains("box.setPadding(dp(18), dp(18), dp(18), dp(14));"));
        assertTrue(b.contains("box.addView(buildPersonaProfileHeader());"));
        assertTrue(b.contains("body.setText(settings.personaProfile);"));
        assertTrue(b.contains("body.setTextSize(13);"));
        assertTrue(b.contains("body.setLineSpacing(dp(3), 1f);"));
        assertTrue(b.contains("body.setTextIsSelectable(true);"));
        assertTrue(b.contains("ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);"));
        assertTrue(b.contains("slp.setMargins(0, dp(10), 0, 0);"));
        assertTrue(b.contains("box.addView(buildPersonaProfileCopyRow());"));
        assertTrue(b.contains("return box;"));
    }

    @Test
    public void headerKeepsTitleStyle() {
        String b = bodyText(SIG_HEADER);
        assertTrue(b.contains("h.setText(com.linyuan.app.core.PersonaActionText.profileTitle());"));
        assertTrue(b.contains("h.setTextSize(16);"));
        assertTrue(b.contains("h.setTypeface(null, android.graphics.Typeface.BOLD);"));
        assertTrue(b.contains("return h;"));
    }

    @Test
    public void copyRowKeepsClipboardAndToast() {
        String b = bodyText(SIG_COPY);
        assertTrue(b.contains("row.setGravity(android.view.Gravity.END);"));
        assertTrue(b.contains("copy.setText(com.linyuan.app.core.PersonaActionText.copyAllButton());"));
        assertTrue(b.contains("copy.setTextColor(col(R.color.accent));"));
        assertTrue(b.contains("copy.setAllCaps(false);"));
        assertTrue(b.contains("copy.setBackgroundResource(R.drawable.btn_ghost);"));
        assertTrue(b.contains("copy.setMinHeight(0);"));
        assertTrue(b.contains("ClipData.newPlainText(\"persona\", settings.personaProfile)"));
        assertTrue(b.contains("toast(com.linyuan.app.core.PersonaActionText.copiedToClipboard());"));
        assertTrue(b.contains("return row;"));
    }

    @Test
    public void dialogKeepsSizeAndTransparentBackground() {
        String b = bodyText(SIG_DIALOG);
        assertTrue(b.contains("dlg.setContentView(box);"));
        assertTrue(b.contains("new android.graphics.drawable.ColorDrawable(0)"));
        assertTrue(b.contains("lp.width = dialogWidthPx(0.92F);"));
        assertTrue(b.contains("heightPixels * 0.8f"));
        assertTrue(b.contains("dlg.show();"));
    }

    @Test
    public void fileStaysCrlf() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, MAIN_FILE);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertTrue("MainActivity.java must stay CRLF", text.contains("\r\n"));
                    assertEquals("no bare LF lines allowed in this file",
                            text.split("\r\n", -1).length - 1, text.split("\n", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("MainActivity.java not found");
    }
}