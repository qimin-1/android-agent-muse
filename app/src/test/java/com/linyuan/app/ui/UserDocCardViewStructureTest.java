package com.linyuan.app.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

/**
 * 锁住 r623：用户文档卡片从 {@code ui/DocsPanel} 外提到 {@code ui/UserDocCardView}。
 * 关键行为：预览截 72 字、四个动作按钮、删除确认走 StyledConfirm、导出写 Downloads、
 * 分享写 cache/shared_plans 并用 FileProvider 授权。
 */
public class UserDocCardViewStructureTest {

    private static final String PANEL = "src/main/java/com/linyuan/app/ui/DocsPanel.java";

    private static final String CARD = "src/main/java/com/linyuan/app/ui/UserDocCardView.java";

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

    @Test
    public void panelDelegatesToCardView() {
        String panel = read(PANEL);
        assertTrue(panel.contains("new UserDocCardView(docCardHost).build(d)"));
        assertFalse(panel.contains("private void addDocTitle("));
        assertFalse(panel.contains("private Button docDeleteButton("));
        assertFalse(panel.contains("private void saveUserDocToDownloads("));
    }

    @Test
    public void cardKeepsPreviewAndFourActions() {
        String card = read(CARD);
        assertTrue(card.contains("if (pv.length() > 72) {"));
        assertTrue(card.contains("pv = pv.substring(0, 72) + \"…\";"));
        for (String call : new String[]{"row.addView(deleteButton(d));", "row.addView(peekButton(d)",
                "row.addView(saveButton(d)", "row.addView(shareButton(d)"}) {
            assertTrue(call + " missing", card.contains(call));
        }
    }

    @Test
    public void exportAndShareKeepTheirPaths() {
        String card = read(CARD);
        assertTrue(card.contains("host.saveTextToDownloads(fileName, content)"));
        assertTrue(card.contains("new File(act.getCacheDir(), \"shared_plans\")"));
        assertTrue(card.contains("FileProvider.getUriForFile(host.context(), FileProvider.AUTHORITY, f)"));
        assertTrue(card.contains("DocsText.saveFailedStorage()"));
        assertTrue(card.contains("DocsText.shareFailed(msg)"));
    }

    @Test
    public void hostSurfaceStaysNarrow() {
        String card = read(CARD);
        for (String sig : new String[]{"Context context();", "Activity activity();", "int dp(int v);",
                "int col(int res);", "AppDatabase db();", "void toast(String msg);",
                "File saveTextToDownloads(String fileName, String content);",
                "void showDocContent(String title, String text);", "void refreshList();",
                "Button ghostButton(String text);", "Button primaryButton(String text, int color);",
                "void shrinkButton(Button b);"}) {
            assertTrue("Host missing: " + sig, card.contains(sig));
        }
    }
}