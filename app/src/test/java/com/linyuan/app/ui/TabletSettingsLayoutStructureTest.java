package com.linyuan.app.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** r607：锁定设置页平板两列布局外提后的关键拼装顺序与 MainActivity 的薄委托。 */
public class TabletSettingsLayoutStructureTest {

    private static String read(String path) throws Exception {
        return new String(Files.readAllBytes(Path.of(path)), StandardCharsets.UTF_8);
    }

    @Test
    public void layoutKeepsEntryAndSectionOrder() throws Exception {
        String src = read("src/main/java/com/linyuan/app/ui/TabletSettingsLayout.java");
        assertTrue(src.contains("R.id.memoryEntryButton, R.id.docsEntryButton,"));
        assertTrue(src.contains("R.id.gmEntryButton, R.id.providerEntryButton"));
        assertTrue(src.contains("\"switch\", \"model\", \"param\", \"persona\", \"voiceprint\""));
        assertTrue(src.contains("LinearLayout[] target = {colL, colR, colL, colR, colL};"));
        assertTrue(src.contains(
                "if (entries.size() < 4 || sections.size() < 5 || save == null) {"));
        assertTrue(src.contains("if (phone != null) {\n            colR.addView(phone);"));
    }

    @Test
    public void restoreReplaysOriginalOrder() throws Exception {
        String src = read("src/main/java/com/linyuan/app/ui/TabletSettingsLayout.java");
        assertTrue(src.contains("originalOrder.clear();"));
        assertTrue(src.contains("originalOrder.add(new Object[]{c, c.getLayoutParams()});"));
        assertTrue(src.contains("for (Object[] rec : originalOrder) {"));
        assertTrue(src.contains("if (lp != null) {"));
        assertTrue(src.contains("content.addView(v, lp);"));
        assertTrue(src.contains("} else {"));
        assertTrue(src.contains("content.addView(v);"));
    }

    @Test
    public void hostIsTheOnlyActivityCoupling() throws Exception {
        String src = read("src/main/java/com/linyuan/app/ui/TabletSettingsLayout.java");
        assertFalse(src.contains("import com.linyuan.app.MainActivity"));
        assertFalse(src.contains("MainActivity.this"));
        assertTrue(src.contains("public interface Host {"));
        assertTrue(src.contains("View phoneAwarenessView();"));
    }

    @Test
    public void mainActivityDelegatesAndDropsOldLayoutCode() throws Exception {
        String src = read("src/main/java/com/linyuan/app/MainActivity.java");
        assertTrue(src.contains("tabletSettings.applyForOrientation();"));
        assertFalse(src.contains("tabletSettingsApplied"));
        assertFalse(src.contains("settingsOriginalOrder"));
        assertFalse(src.contains("addTabletEntryRows("));
    }
}