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
 * 锁住第 272 轮对 PhoneAwarenessSection.addPermissionRows 的拆分：原来 60 行里「11 条文案 + 11 个点击行为
 * （最后一个是长确认框）+ 三列网格排版」连读；现在文案、行为、单格排版各成一个方法。
 *
 * <p>这十一个入口是用户「把手机感知打开」的唯一路径：顺序与动作必须一一对应（错一位就会点「位置权限」
 * 跳到无障碍）；网格必须每行三个、不足补位、列间距 8dp、行间距 8dp；「清空全部记录」必须弹确认并写清
 * 「按天归档的统计也会删」。
 */
public class PhoneAwarenessSectionPermissionRowsStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/PhoneAwarenessSection.java";

    private static final String SIG = "    private static void addPermissionRows(Activity act, Host host, PhoneAwarenessSection self, LinearLayout box) {";

    private static final String SIG_TEXTS = "    private static String[] permissionButtonTexts() {";

    private static final String SIG_ACTIONS = "    private static View.OnClickListener[] permissionButtonActions(Activity act, Host host, PhoneAwarenessSection self) {";

    private static final String SIG_CELL = "    private static void addPermissionCell(Activity act, Host host, PhoneAwarenessSection self, LinearLayout row,";

    private static final String[] MAIN = {
            "final String[] btnTexts = permissionButtonTexts();",
            "final View.OnClickListener[] btnActions = permissionButtonActions(act, host, self);",
            "for (int i = 0; i < btnTexts.length; i += 3) {",
            "LinearLayout row = new LinearLayout(act);",
            "row.setOrientation(LinearLayout.HORIZONTAL);",
            "LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(",
            "ViewGroup.LayoutParams.MATCH_PARENT,",
            "ViewGroup.LayoutParams.WRAP_CONTENT);",
            "if (i > 0) rlp.topMargin = host.dp(8);",
            "row.setLayoutParams(rlp);",
            "for (int j = 0; j < 3; j++) {",
            "addPermissionCell(act, host, self, row, btnTexts, btnActions, i + j, j);",
            "}",
            "box.addView(row);",
            "}",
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
        fail("PhoneAwarenessSection.java not found from " + new File("").getAbsolutePath());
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
    public void mainOnlyLaysOutRows() {
        List<String> b = bodyAt(sourceLines(), signatureAt(sourceLines(), SIG));
        assertTrue("addPermissionRows must stay small (was 60 lines): " + b.size(), b.size() <= 22);
        assertEquals("layout statement list changed", Arrays.asList(MAIN), statements(b));
    }

    @Test
    public void mainNoLongerCarriesLabelsOrActions() {
        String all = String.join("\n", bodyAt(sourceLines(), signatureAt(sourceLines(), SIG)));
        assertFalse("labels must live in their own helper", all.contains("使用情况访问"));
        assertFalse("actions must live in their own helper", all.contains("openUsageAccessSettings("));
        assertFalse("confirm text must live in the action helper", all.contains("清空全部记录？"));
    }

    @Test
    public void helpersFollowTheMainMethodInOrder() {
        List<String> lines = sourceLines();
        int prev = signatureAt(lines, SIG);
        for (String sig : new String[]{SIG_TEXTS, SIG_ACTIONS, SIG_CELL}) {
            int at = signatureAt(lines, sig);
            assertTrue("helper must follow the previous step: " + sig.trim(), at > prev);
            prev = at;
        }
    }

    @Test
    public void labelsKeepOrderAndCount() {
        String b = bodyText(SIG_TEXTS);
        String[] expected = {"使用情况访问", "无障碍设置", "位置权限", "通话权限", "通知使用权", "日历权限",
                "联系人权限", "短信权限", "运动权限", "应用权限总览", "清空全部记录"};
        int from = 0;
        for (String label : expected) {
            int at = b.indexOf("\"" + label + "\"", from);
            assertTrue("label missing or out of order: " + label, at >= 0);
            from = at + 1;
        }
    }

    @Test
    public void actionsKeepPairingWithLabels() {
        String b = bodyText(SIG_ACTIONS);
        String[] expected = {"PhoneAwareness.openUsageAccessSettings(act)",
                "PhoneAwareness.openAccessibilitySettings(act)", "host.requestLocationPermission()",
                "host.requestCallLogPermission()", "PhoneAwareness.openNotificationSettings(act)",
                "host.requestCalendarPermission()", "host.requestContactsPermissions()",
                "host.requestSmsPermission()", "host.requestActivityPermission()",
                "PhoneAwareness.openAppDetailSettings(act)"};
        int from = 0;
        for (String call : expected) {
            int at = b.indexOf(call, from);
            assertTrue("action missing or out of order: " + call, at >= 0);
            from = at + 1;
        }
        assertTrue(b.contains("host.showConfirm(\"清空全部记录？\","));
        assertTrue(b.contains("+ \"· 按天归档的统计（保留 1 年的那份也会删）\\n\\n\""));
        assertTrue(b.contains("+ \"删除后无法恢复（设置开关与权限不受影响）。\","));
        assertTrue(b.contains("host.clearPhoneRows();"));
        assertTrue(b.contains("self.refresh();"));
        assertTrue(b.contains("host.toast(\"已清空手机感知的全部记录\");"));
    }

    @Test
    public void cellKeepsPlaceholderAndEqualWidth() {
        String b = bodyText(SIG_CELL);
        assertTrue(b.contains("if (idx >= btnTexts.length) {"));
        assertTrue(b.contains("LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, 1, 1f);"));
        assertTrue(b.contains("if (j > 0) plp.setMarginStart(host.dp(8));"));
        assertTrue(b.contains("return;"));
        assertTrue(b.contains("Button b = self.phoneBtn(btnTexts[idx], btnActions[idx]);"));
        assertTrue(b.contains("0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);"));
        assertTrue(b.contains("if (j > 0) blp2.setMarginStart(host.dp(8));"));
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
        fail("PhoneAwarenessSection.java not found");
    }
}