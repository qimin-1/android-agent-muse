package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * 锁住 r609：输入框旁的三个附件入口（拍照 / 相册 / 文件）从 MainActivity 外提到
 * {@code ui/AttachmentPickerPopup}。首次 show 挂遮罩+浮层，再次 show 只切可见性；
 * 三个按钮顺序与 13sp / 幽灵底 / dp 间距保持原样，页面切换只 hide 不销毁。
 */
public class AttachmentPickerPopupStructureTest {

    private static final String REL = "src/main/java/com/linyuan/app/ui/AttachmentPickerPopup.java";

    private static final String MAIN_REL = "src/main/java/com/linyuan/app/MainActivity.java";

    private static final String SHOW = "    public void show() {";

    private static final String HIDE = "    public void hide() {";

    private static final String OPTION = "    private Button option(String text, View.OnClickListener listener) {";

    private static List<String> cache;

    private static synchronized List<String> sourceLines() {
        if (cache != null) return cache;
        return cache = readLines(find(REL));
    }

    private static File find(String rel) {
        File dir = new File("").getAbsoluteFile();
        for (int i = 0; i < 10 && dir != null; i++) {
            File f = new File(dir, rel);
            if (f.isFile()) return f;
            dir = dir.getParentFile();
        }
        fail(rel + " not found from " + new File("").getAbsolutePath());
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

    private static String read(String rel) {
        try {
            return new String(Files.readAllBytes(find(rel).toPath()), StandardCharsets.UTF_8);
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

    private static String bodyText(String sig) {
        List<String> lines = sourceLines();
        return String.join("\n", bodyAt(lines, signatureAt(lines, sig)));
    }

    private static int occurrences(String text, String needle) {
        int n = 0;
        int at = text.indexOf(needle);
        while (at >= 0) {
            n++;
            at = text.indexOf(needle, at + needle.length());
        }
        return n;
    }

    @Test
    public void showBuildsScrimThenPopupThenThreeOptions() {
        String b = bodyText(SHOW);
        assertTrue("must reuse the built popup first", b.indexOf("if (popup != null) {") >= 0);
        assertTrue("scrim must be attached before the popup",
                b.indexOf("rootContent.addView(newScrim);") < b.indexOf("rootContent.addView(box);"));
        int cam = b.indexOf("AttachPickerText.camera()");
        int gallery = b.indexOf("AttachPickerText.gallery()");
        int file = b.indexOf("AttachPickerText.file()");
        assertTrue("three options in camera/gallery/file order", cam >= 0 && cam < gallery && gallery < file);
        assertTrue(b.contains("bg.setColor(host.col(R.color.surface));"));
        assertTrue(b.contains("bg.setCornerRadius(host.dp(14));"));
        assertTrue(b.contains("bg.setStroke(host.dp(1), host.col(R.color.border));"));
        assertTrue(b.contains("params.gravity = Gravity.BOTTOM | Gravity.END;"));
        assertTrue(b.contains("params.bottomMargin = host.dp(120);"));
        assertTrue(b.contains("params.rightMargin = host.dp(14);"));
        assertTrue(b.contains("scrim = newScrim;"));
        assertTrue(b.contains("popup = box;"));
        assertTrue(b.contains("box.setVisibility(View.VISIBLE);"));
        assertTrue(b.contains("newScrim.setVisibility(View.VISIBLE);"));
    }

    @Test
    public void secondShowOnlyTogglesVisibility() {
        String b = bodyText(SHOW);
        assertEquals("view tree must be built once", 1, occurrences(b, "new View(act)"));
        assertTrue(b.contains("popup.setVisibility(View.VISIBLE);"));
        assertTrue(b.contains("scrim.setVisibility(View.VISIBLE);"));
        assertTrue(b.contains("return;"));
        assertTrue("reuse branch must return before building",
                b.indexOf("return;") < b.indexOf("Activity act = host.activity();"));
    }

    @Test
    public void optionsAreGhostButtonsWithDpSpacing() {
        String b = bodyText(OPTION);
        assertTrue(b.contains("btn.setTextSize(13);"));
        assertTrue(b.contains("btn.setAllCaps(false);"));
        assertTrue(b.contains("btn.setBackgroundResource(R.drawable.btn_ghost);"));
        assertTrue(b.contains("btn.setMinHeight(0);"));
        assertTrue(b.contains("host.dp(14), host.dp(8), host.dp(14), host.dp(8)"));
        assertTrue(b.contains("params.setMargins(host.dp(4), 0, host.dp(4), 0);"));
        assertTrue(b.contains("btn.setOnClickListener(listener);"));
    }

    @Test
    public void hideOnlyTogglesVisibility() {
        String b = bodyText(HIDE);
        assertTrue(b.contains("popup.setVisibility(View.GONE);"));
        assertTrue(b.contains("scrim.setVisibility(View.GONE);"));
        assertFalse("hide must keep the view tree", b.contains("removeView"));
    }

    @Test
    public void hostIsTheOnlyActivityCoupling() {
        String src = read(REL);
        assertFalse("must not import MainActivity",
                src.contains("import com.linyuan.app.MainActivity"));
        assertFalse("must not reach into MainActivity.this", src.contains("MainActivity.this"));
        assertTrue(src.contains("public interface Host {"));
        assertTrue(src.contains("Activity activity();"));
        assertTrue(src.contains("void launchCamera();"));
        assertTrue(src.contains("void openGallery();"));
        assertTrue(src.contains("void launchDocSendPicker();"));
    }

    @Test
    public void mainActivityDelegatesAndDropsOldPickerCode() {
        String src = read(MAIN_REL);
        assertTrue(src.contains("private final com.linyuan.app.ui.AttachmentPickerPopup imagePicker ="));
        assertTrue(src.contains("imagePicker.show();"));
        assertTrue(src.contains("imagePicker.hide();"));
        assertFalse(src.contains("private void showImagePickerPopup()"));
        assertFalse(src.contains("private void hideImagePickerPopup()"));
        assertFalse(src.contains("private Button makePickerOption("));
        assertFalse(src.contains("private View imagePickerPopup"));
        assertFalse(src.contains("private View imagePickerScrim"));
    }

    @Test
    public void filesKeepTheirLineEndings() {
        assertTrue("AttachmentPickerPopup.java must stay LF", !read(REL).contains("\r\n"));
        assertTrue("MainActivity.java must stay CRLF", read(MAIN_REL).contains("\r\n"));
    }
}