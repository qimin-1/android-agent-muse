package com.linyuan.app.core;

/** 附件选择器（加号面板、空格子与图片浮层）共用的标题、三项标签与说明。 */
public final class AttachPickerText {

    private AttachPickerText() { }

    public static String title() {
        return "添加附件";
    }

    public static String camera() {
        return "📷 拍照";
    }

    public static String gallery() {
        return "🖼 上传图片";
    }

    public static String file() {
        return "📄 上传文件";
    }

    public static String cameraHint() {
        return "拍一张照片";
    }

    public static String galleryHint() {
        return "从相册选一张";
    }

    public static String fileHint() {
        return "选一个文档（txt / pdf / word 等）";
    }

    public static String[] labels() {
        return new String[]{camera(), gallery(), file()};
    }

    public static String[] hints() {
        return new String[]{cameraHint(), galleryHint(), fileHint()};
    }
}