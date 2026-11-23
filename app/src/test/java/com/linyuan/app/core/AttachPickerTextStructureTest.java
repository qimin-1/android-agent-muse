package com.linyuan.app.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r422：附件选择器文案改走 AttachPickerText。 */
public class AttachPickerTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    private static final Path POPUP =
            Path.of("src/main/java/com/linyuan/app/ui/AttachmentPickerPopup.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/AttachPickerText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityDelegatesAttachPickerTexts() throws IOException {
        String src = read(ACTIVITY);
        assertTrue(src.contains("com.linyuan.app.core.AttachPickerText.title(),"));
        assertTrue(src.contains("com.linyuan.app.core.AttachPickerText.labels(),"));
        assertTrue(src.contains("com.linyuan.app.core.AttachPickerText.hints(),"));
        String popup = read(POPUP);
        assertTrue(popup.contains("com.linyuan.app.core.AttachPickerText.camera(), v -> {"));
        assertTrue(popup.contains("com.linyuan.app.core.AttachPickerText.gallery(), v -> {"));
        assertTrue(popup.contains("com.linyuan.app.core.AttachPickerText.file(), v -> {"));

        assertFalse(src.contains("\"添加附件\""));
        assertFalse(src.contains("\"📷 拍照\""));
        assertFalse(src.contains("\"🖼 上传图片\""));
        assertFalse(src.contains("\"📄 上传文件\""));
        assertFalse(src.contains("\"拍一张照片\""));
        assertFalse(src.contains("\"从相册选一张\""));
        assertFalse(src.contains("\"选一个文档（txt / pdf / word 等）\""));
    }

    @Test
    public void helperOwnsAttachPickerTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String title()"));
        assertTrue(src.contains("public static String camera()"));
        assertTrue(src.contains("public static String gallery()"));
        assertTrue(src.contains("public static String file()"));
        assertTrue(src.contains("public static String cameraHint()"));
        assertTrue(src.contains("public static String galleryHint()"));
        assertTrue(src.contains("public static String fileHint()"));
        assertTrue(src.contains("public static String[] labels()"));
        assertTrue(src.contains("public static String[] hints()"));
        assertTrue(src.contains("📷 拍照"));
        assertFalse(src.contains("import android."));
    }
}