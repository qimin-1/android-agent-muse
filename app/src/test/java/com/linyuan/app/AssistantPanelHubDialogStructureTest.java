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
 * 锁住第 185 轮对 AssistantPanel.showAsstHubDialog 的拆分：原来 61 行里连做「弹窗外壳 + 两张卡 +
 * 关闭行 + 窗口尺寸」五件事，现在主方法只剩 6 条语句，细节分给 buildAsstHubShell / addAsstProviderRow /
 * addAsstToolRow / addAsstHubCloseRow / showAsstHubWindow。
 *
 * <p>这条弹窗是主助手唯一的总入口（服务商/模型与工具授权都从这里进），标题文案、两张卡的点击回调、
 * 关闭按钮右对齐、窗口 88% 宽这几处错一处，用户就点不进设置。
 */
public class AssistantPanelHubDialogStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/AssistantPanel.java";

    private static final String SIG = "    private void showAsstHubDialog() {";

    private static final String[] MAIN = {
            "final Dialog d = new Dialog(act);",
            "LinearLayout root = buildAsstHubShell();",
            "addAsstProviderRow(root);",
            "addAsstToolRow(root);",
            "addAsstHubCloseRow(d, root);",
            "showAsstHubWindow(d, root);",
    };

    private static final String[] HELPERS = {
            "buildAsstHubShell", "addAsstProviderRow", "addAsstToolRow", "addAsstHubCloseRow",
            "showAsstHubWindow",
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
        fail("AssistantPanel.java not found from " + new File("").getAbsolutePath());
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
        int depth = 0;
        for (int j = decl; j < lines.size(); j++) {
            depth += count(lines.get(j), '{') - count(lines.get(j), '}');
            if (depth == 0) return lines.subList(decl + 1, j);
        }
        throw new AssertionError("unterminated method at line " + (decl + 1));
    }

    private static int declIndex(List<String> lines, String name) {
        int hit = -1;
        for (int i = 0; i < lines.size(); i++) {
            String t = lines.get(i).trim();
            if (t.startsWith("private ") && t.contains(" " + name + "(")) {
                if (hit >= 0) fail("helper declared twice: " + name);
                hit = i;
            }
        }
        assertTrue("helper not found: " + name, hit >= 0);
        return hit;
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

    private static String bodyText(String name) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, declIndex(lines, name)));
    }

    @Test
    public void mainIsAShortSkeleton() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("showAsstHubDialog must stay small (was 61 lines): " + b.size(), b.size() <= 12);
        assertEquals("main statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerBuildsViewsItself() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("main must not create views", all.contains("new LinearLayout("));
        assertFalse("main must not paint the card", all.contains("GradientDrawable"));
        assertFalse("main must not size the window", all.contains("dialogWidthPx("));
    }

    @Test
    public void everyHelperIsDeclaredOnceAndCalledOnce() {
        List<String> lines = sourceLines();
        for (String name : HELPERS) {
            int decl = 0;
            int calls = 0;
            for (String l : lines) {
                String t = l.trim();
                if (t.startsWith("private ") && t.contains(" " + name + "(")) decl++;
                if (t.contains(name + "(") && !t.startsWith("private ")) calls++;
            }
            assertEquals("decl count for " + name, 1, decl);
            assertEquals("call count for " + name, 1, calls);
        }
    }

    @Test
    public void helpersAreDeclaredInPipelineOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String name : HELPERS) {
            int at = declIndex(lines, name);
            assertTrue(name + " must be declared after the previous step", at > prev);
            prev = at;
        }
    }

    @Test
    public void shellKeepsTheCardLookAndTitle() {
        String b = bodyText("buildAsstHubShell");
        assertTrue(b.contains("root.setOrientation(LinearLayout.VERTICAL);"));
        assertTrue(b.contains("bg.setColor(act.col(R.color.surface));"));
        assertTrue(b.contains("bg.setCornerRadius(act.dp(18));"));
        assertTrue(b.contains("bg.setStroke(act.dp(1), act.col(R.color.border));"));
        assertTrue(b.contains("title.setText(AssistantText.hubTitle());"));
        assertTrue(b.contains("title.setTextSize(15);"));
        assertTrue(b.contains("title.setTypeface(null, Typeface.BOLD);"));
    }

    @Test
    public void providerRowKeepsThePickerCallback() {
        String b = bodyText("addAsstProviderRow");
        assertTrue(b.contains("mkAgentCard(AssistantText.providerCardTitle(),"));
        assertTrue(b.contains("act.showProviderModelPicker(mo, bo, ko,"));
        assertTrue(b.contains("model = mo[0]; baseUrl = bo[0]; apiKey = ko[0];"));
        assertTrue(b.contains("saveConfig();"));
        assertTrue(b.contains("refreshThinkLabel();"));
        assertTrue(b.contains("refreshModelLine();"));
        assertTrue(b.contains("act.toast(AssistantText.assistantWillUse(model));"));
    }

    @Test
    public void toolRowKeepsGrantedCountAndPicker() {
        String b = bodyText("addAsstToolRow");
        assertTrue(b.contains("AssistantText.toolCountSub(mainGrantedTools().size())"));
        assertTrue(b.contains("showMainToolPicker(null)"));
    }

    @Test
    public void closeRowIsRightAligned() {
        String b = bodyText("addAsstHubCloseRow");
        assertTrue(b.contains("mkSheetBtn(CommonLabels.close())"));
        assertTrue(b.contains("d.dismiss()"));
        assertTrue(b.contains("clp.gravity = Gravity.END;"));
    }

    @Test
    public void windowIsTransparentAndEightyEightPercent() {
        String b = bodyText("showAsstHubWindow");
        assertTrue(b.contains("d.setContentView(root);"));
        assertTrue(b.contains("new android.graphics.drawable.ColorDrawable(0)"));
        assertTrue(b.contains("lp.width = act.dialogWidthPx(0.88F);"));
        assertTrue(b.contains("d.show();"));
    }

    @Test
    public void fileStaysCrlf() {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, REL);
            if (f.isFile()) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    assertTrue("AssistantPanel.java must stay CRLF", text.contains("\r\n"));
                    assertEquals("no bare LF lines allowed in this file",
                            text.split("\r\n", -1).length - 1, text.split("\n", -1).length - 1);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
                return;
            }
            dir = dir.getParentFile();
        }
        fail("AssistantPanel.java not found");
    }
}