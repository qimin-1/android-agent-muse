package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;

/** 锁住 r404：拍照/相册/选择器与看图失败提示改走 MediaEntryText。 */
public class MediaEntryTextStructureTest {

    private static final Path ACTIVITY = Path.of("src/main/java/com/linyuan/app/MainActivity.java");
    /** V3-030：相机/相册/文件选择器流程外提到 MainMediaIntake。 */
    private static final Path INTAKE = Path.of("src/main/java/com/linyuan/app/MainMediaIntake.java");
    /** r633 起看图失败提示在 ImageGalleryOverlay（仍走 MediaEntryText）。 */
    private static final Path GALLERY = Path.of("src/main/java/com/linyuan/app/ImageGalleryOverlay.java");
    private static final Path BACKUP = Path.of("src/main/java/com/linyuan/app/data/BackupFlow.java");
    private static final Path HELPER = Path.of("src/main/java/com/linyuan/app/core/MediaEntryText.java");

    private static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    @Test
    public void activityAndBackupDelegateMediaEntryTexts() throws IOException {
        String src = read(ACTIVITY) + "\n" + read(INTAKE);
        String gallery = read(GALLERY);
        assertTrue(src.contains("toast(com.linyuan.app.core.MediaEntryText.cameraFileFailed());"));
        assertTrue(src.contains("toast(com.linyuan.app.core.MediaEntryText.cameraOpenFailed(e.getMessage()));"));
        assertTrue(src.contains("toast(com.linyuan.app.core.MediaEntryText.galleryOpenFailed(e.getMessage()));"));
        assertEquals(3, count(src, "toast(com.linyuan.app.core.MediaEntryText.pickerOpenFailed(e.getMessage()));"));
        assertTrue(gallery.contains("host.toast(MediaEntryText.imageMissing());"));
        assertTrue(gallery.contains("host.toast(MediaEntryText.imageUnopenable());"));
        assertFalse(src.contains("toast(\"无法创建拍照文件\");"));
        assertFalse(src.contains("toast(\"无法打开相机：\" + e.getMessage());"));
        assertFalse(src.contains("toast(\"无法打开相册：\" + e.getMessage());"));
        assertFalse(src.contains("toast(\"无法打开文件选择器：\" + e.getMessage());"));
        assertFalse(src.contains("toast(\"图片已不存在\");"));
        assertFalse(src.contains("toast(\"图片打不开\");"));

        String backup = read(BACKUP);
        assertTrue(backup.contains(
                "host.toast(com.linyuan.app.core.MediaEntryText.pickerOpenFailed(e.getMessage()));"));
        assertFalse(backup.contains("host.toast(\"无法打开文件选择器：\" + e.getMessage());"));
    }

    @Test
    public void helperOwnsMediaEntryTexts() throws IOException {
        String src = read(HELPER);
        assertTrue(src.contains("public static String cameraFileFailed()"));
        assertTrue(src.contains("public static String cameraOpenFailed(String message)"));
        assertTrue(src.contains("public static String galleryOpenFailed(String message)"));
        assertTrue(src.contains("public static String pickerOpenFailed(String message)"));
        assertTrue(src.contains("public static String imageMissing()"));
        assertTrue(src.contains("public static String imageUnopenable()"));
        assertTrue(src.contains("无法打开文件选择器"));
        assertTrue(src.contains("图片打不开"));
        assertFalse(src.contains("import android."));
    }

    private static int count(String text, String needle) {
        int n = 0;
        int at = 0;
        while ((at = text.indexOf(needle, at)) >= 0) {
            n++;
            at += needle.length();
        }
        return n;
    }
}