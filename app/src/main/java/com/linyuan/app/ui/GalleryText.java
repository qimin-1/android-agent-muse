package com.linyuan.app.ui;

/**
 * 画廊面板的计数、按钮、参数卡与提示文案（r541 收口）。
 *
 * <p>缩略图网格、全屏参数抽屉与保存/删除确认共用这一套说法；`Pictures/lin渊` 是保存到系统相册
 * 时用的子目录名，改它会让老用户找不到之前导出的图片。
 */
public final class GalleryText {

    private GalleryText() {
    }

    // ==== 网格计数与空态 ====

    public static String countEmpty() {
        return "还没有生成的图片";
    }

    public static String countSummary(int count) {
        return "共 " + count + " 张";
    }

    public static String emptyHint() {
        return "还没有图片。";
    }

    public static String fullScreenTitle(String time) {
        return "🖼 " + time;
    }

    // ==== 全屏按钮 ====

    public static String saveButton() {
        return "💾 保存到相册";
    }

    public static String paramsButton() {
        return "ℹ️ 参数";
    }

    public static String deleteButton() {
        return "🗑 删除";
    }

    public static String paramsExpanded() {
        return "ℹ️ 收起参数";
    }

    // ==== 参数卡 ====

    public static String labelPrompt() {
        return "✍️ 提示词";
    }

    public static String labelModel() {
        return "🤖 模型";
    }

    public static String squareSuffix() {
        return "（1:1 方形）";
    }

    public static String landscapeSuffix() {
        return "（16:9 横版）";
    }

    public static String portraitSuffix() {
        return "（9:16 竖版）";
    }

    public static String labelSize() {
        return "📐 尺寸";
    }

    public static String labelCreatedAt() {
        return "🕐 生成时间";
    }

    public static String labelFile() {
        return "📦 文件";
    }

    public static String labelParams() {
        return "参数";
    }

    public static String readFailed(String message) {
        return "读取失败：" + message;
    }

    // ==== 保存到相册 ====

    public static String picturesSubdir() {
        return "lin渊";
    }

    public static String saveNoLocation() {
        return "保存失败（拿不到相册写入位置）";
    }

    public static String saveFailedShort() {
        return "保存失败";
    }

    public static String savedToGallery() {
        return "已保存到系统相册（图库 → Pictures/" + picturesSubdir() + "）";
    }

    public static String saveFailed(String message) {
        return "保存失败：" + message;
    }

    // ==== 删除确认 ====

    public static String deleteConfirmTitle() {
        return "删除这张图片？";
    }

    public static String deleteConfirmBody() {
        return "从画廊里删掉它（不会影响已保存到系统相册的副本）。";
    }

    public static String deleted() {
        return "已删除";
    }

    public static String deleteFailed(String message) {
        return "删除失败：" + message;
    }
}