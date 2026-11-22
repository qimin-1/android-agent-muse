package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 媒体入口文案的行为测试。 */
public class MediaEntryTextTest {

    @Test
    public void cameraFileFailedIsExact() {
        assertEquals("无法创建拍照文件", MediaEntryText.cameraFileFailed());
    }

    @Test
    public void cameraOpenFailedKeepsMessage() {
        assertEquals("无法打开相机：boom", MediaEntryText.cameraOpenFailed("boom"));
    }

    @Test
    public void cameraOpenFailedKeepsNullAsText() {
        assertEquals("无法打开相机：null", MediaEntryText.cameraOpenFailed(null));
    }

    @Test
    public void galleryOpenFailedKeepsMessage() {
        assertEquals("无法打开相册：bad", MediaEntryText.galleryOpenFailed("bad"));
    }

    @Test
    public void pickerOpenFailedKeepsMessage() {
        assertEquals("无法打开文件选择器：denied", MediaEntryText.pickerOpenFailed("denied"));
    }

    @Test
    public void pickerOpenFailedKeepsNullAsText() {
        assertEquals("无法打开文件选择器：null", MediaEntryText.pickerOpenFailed(null));
    }

    @Test
    public void imageMissingIsExact() {
        assertEquals("图片已不存在", MediaEntryText.imageMissing());
    }

    @Test
    public void imageUnopenableIsExact() {
        assertEquals("图片打不开", MediaEntryText.imageUnopenable());
    }
}