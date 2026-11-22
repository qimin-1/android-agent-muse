package com.linyuan.app.core;

/** 拍照、相册、文件选择器与看图失败的用户提示。 */
public final class MediaEntryText {

    private MediaEntryText() { }

    public static String cameraFileFailed() {
        return "无法创建拍照文件";
    }

    public static String cameraOpenFailed(String message) {
        return "无法打开相机：" + message;
    }

    public static String galleryOpenFailed(String message) {
        return "无法打开相册：" + message;
    }

    public static String pickerOpenFailed(String message) {
        return "无法打开文件选择器：" + message;
    }

    public static String imageMissing() {
        return "图片已不存在";
    }

    public static String imageUnopenable() {
        return "图片打不开";
    }
}