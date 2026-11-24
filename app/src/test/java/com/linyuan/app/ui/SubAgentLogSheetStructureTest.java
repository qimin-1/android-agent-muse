package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * 锁住 r625：子智能体「任务记录」弹窗从 {@code ui/SubAgentManagerPanel} 外提到
 * {@code ui/SubAgentLogSheet}。界面、尺寸、文案与折叠行为必须逐字不变；面板只留
 * 一个 Host 适配器 + 两处静态调用（管理弹窗与记录弹窗共用同一外壳与显示参数）。
 */
public class SubAgentLogSheetStructureTest {

    private static final String PANEL = "src/main/java/com/linyuan/app/ui/SubAgentManagerPanel.java";

    private static final String SHEET = "src/main/java/com/linyuan/app/ui/SubAgentLogSheet.java";

    private static String read(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) {
                try {
                    return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
        return "";
    }

    private static int lines(String rel) {
        String t = read(rel);
        int n = 0;
        for (String line : t.split("\n", -1)) {
            if (!line.isEmpty()) n++;
        }
        return n;
    }

    private static int count(String hay, String needle) {
        int n = 0;
        int at = hay.indexOf(needle);
        while (at >= 0) {
            n++;
            at = hay.indexOf(needle, at + needle.length());
        }
        return n;
    }

    @Test
    public void panelDropsTheWholeLogCluster() {
        String panel = read(PANEL);
        for (String gone : new String[]{"buildSubAgentSheetRoot", "buildSubAgentLogHead",
                "addSubAgentLogScroll", "buildSubAgentLogCloseRow", "showSubAgentSheetDialog",
                "briefText", "joinNonBlank"}) {
            assertFalse(gone + " must be gone from the panel", panel.contains(gone));
        }
        assertTrue(panel.contains("new SubAgentLogSheet(act, logSheetHost).show(agentId, s);"));
        // 管理弹窗仍复用同一外壳与同一显示参数
        assertTrue(panel.contains("SubAgentLogSheet.buildSheetRoot(act, logSheetHost)"));
        assertTrue(panel.contains("SubAgentLogSheet.showSheetDialog(d, root, logSheetHost);"));
        assertEquals(1, count(panel, "SubAgentLogSheet.buildSheetRoot("));
        assertEquals(1, count(panel, "SubAgentLogSheet.showSheetDialog("));
    }

    @Test
    public void sheetCarriesEveryMovedPiece() {
        String sheet = read(SHEET);
        for (String piece : new String[]{"interface Host", "buildSheetRoot", "buildLogHead",
                "addLogScroll", "buildCloseRow", "showSheetDialog", "buildLog", "emptyLogView",
                "buildLogCard", "buildLogDetail", "notBlank", "joinNonBlank", "briefText"}) {
            assertTrue(piece + " missing from SubAgentLogSheet", sheet.contains(piece + "(")
                    || sheet.contains(piece + " {"));
        }
        assertTrue(sheet.contains("SubAgentLog.clear(act, s.id);"));
        assertTrue(sheet.contains("SubAgentManagerText.clearedToast()"));
        assertTrue(sheet.contains("SubAgentLog.typeName(n.type)"));
    }

    @Test
    public void geometryAndWordingAreFrozen() {
        String sheet = read(SHEET);
        assertTrue(sheet.contains("bg.setCornerRadius(ui.dp(18));"));
        assertTrue(sheet.contains("root.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(10));"));
        assertTrue(sheet.contains("heightPixels * 0.68f"));
        assertTrue(sheet.contains("- host.dp(150));"));
        assertTrue(sheet.contains("lp.width = ui.dialogWidthPx(0.92F);"));
        assertTrue(sheet.contains("cp.setMargins(0, 0, 0, host.dp(6));"));
        assertTrue(sheet.contains("arrow.setText(open ? \"▾\" : \"▸\");"));
        assertTrue(sheet.contains("\"✅\""));
        assertTrue(sheet.contains("\"⚠️\""));
        assertTrue(sheet.contains("\"❌\""));
        assertTrue(sheet.contains("SubAgentManagerText.logNode(i + 1"));
        assertTrue(sheet.contains("joinNonBlank(n.judge, n.action, n.result, n.remark)"));
    }

    @Test
    public void briefTextKeepsItsRules() {
        String sheet = read(SHEET);
        assertTrue(sheet.contains("String t = s.replace('\\n', ' ').trim();"));
        assertTrue(sheet.contains("SubAgentManagerText.ellipsis()"));
        assertTrue(sheet.contains("t.length() <= max"));
        // 摘要判空仍用 notBlank，空摘要不占一行
        assertTrue(sheet.contains("if (notBlank(r.summary)) {"));
        assertTrue(sheet.contains("if (notBlank(r.lesson))"));
    }

    @Test
    public void bothFilesSitUnderTheLimit() {
        assertTrue("panel still too long: " + lines(PANEL), lines(PANEL) <= 1000);
        assertTrue("sheet unexpectedly large: " + lines(SHEET), lines(SHEET) <= 300);
    }
}