package com.linyuan.app.core;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r422：附件选择器文案的行为用例。 */
public class AttachPickerTextTest {

    @Test
    public void titleIsExact() {
        assertEquals("添加附件", AttachPickerText.title());
    }

    @Test
    public void cameraLabelIsExact() {
        assertEquals("📷 拍照", AttachPickerText.camera());
    }

    @Test
    public void galleryLabelIsExact() {
        assertEquals("🖼 上传图片", AttachPickerText.gallery());
    }

    @Test
    public void fileLabelIsExact() {
        assertEquals("📄 上传文件", AttachPickerText.file());
    }

    @Test
    public void cameraHintIsExact() {
        assertEquals("拍一张照片", AttachPickerText.cameraHint());
    }

    @Test
    public void galleryHintIsExact() {
        assertEquals("从相册选一张", AttachPickerText.galleryHint());
    }

    @Test
    public void fileHintIsExact() {
        assertEquals("选一个文档（txt / pdf / word 等）", AttachPickerText.fileHint());
    }

    @Test
    public void labelsKeepCameraGalleryFileOrder() {
        assertArrayEquals(new String[]{"📷 拍照", "🖼 上传图片", "📄 上传文件"},
                AttachPickerText.labels());
    }

    @Test
    public void hintsMatchLabelOrder() {
        assertArrayEquals(new String[]{"拍一张照片", "从相册选一张",
                "选一个文档（txt / pdf / word 等）"}, AttachPickerText.hints());
    }

    @Test
    public void arraysAreFreshOnEveryCall() {
        String[] first = AttachPickerText.labels();
        first[0] = "changed";
        assertEquals("📷 拍照", AttachPickerText.labels()[0]);
    }
}