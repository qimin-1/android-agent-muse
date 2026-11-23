package com.linyuan.app.ui;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class GalleryTextTest {

    @Test
    public void gridCopy() {
        assertEquals("还没有生成的图片", GalleryText.countEmpty());
        assertEquals("共 12 张", GalleryText.countSummary(12));
        assertEquals("还没有图片。", GalleryText.emptyHint());
        assertEquals("🖼 2026-11-23 10:00", GalleryText.fullScreenTitle("2026-11-23 10:00"));
    }

    @Test
    public void fullScreenButtons() {
        assertEquals("💾 保存到相册", GalleryText.saveButton());
        assertEquals("ℹ️ 参数", GalleryText.paramsButton());
        assertEquals("🗑 删除", GalleryText.deleteButton());
        assertEquals("ℹ️ 收起参数", GalleryText.paramsExpanded());
    }

    @Test
    public void paramCards() {
        assertEquals("✍️ 提示词", GalleryText.labelPrompt());
        assertEquals("🤖 模型", GalleryText.labelModel());
        assertEquals("（1:1 方形）", GalleryText.squareSuffix());
        assertEquals("（16:9 横版）", GalleryText.landscapeSuffix());
        assertEquals("（9:16 竖版）", GalleryText.portraitSuffix());
        assertEquals("📐 尺寸", GalleryText.labelSize());
        assertEquals("🕐 生成时间", GalleryText.labelCreatedAt());
        assertEquals("📦 文件", GalleryText.labelFile());
        assertEquals("参数", GalleryText.labelParams());
        assertEquals("读取失败：bad json", GalleryText.readFailed("bad json"));
    }

    @Test
    public void saveToAlbum() {
        assertEquals("lin渊", GalleryText.picturesSubdir());
        assertEquals("保存失败（拿不到相册写入位置）", GalleryText.saveNoLocation());
        assertEquals("保存失败", GalleryText.saveFailedShort());
        assertEquals("已保存到系统相册（图库 → Pictures/lin渊）", GalleryText.savedToGallery());
        assertEquals("保存失败：io", GalleryText.saveFailed("io"));
    }

    @Test
    public void deleteConfirm() {
        assertEquals("删除这张图片？", GalleryText.deleteConfirmTitle());
        assertEquals("从画廊里删掉它（不会影响已保存到系统相册的副本）。",
                GalleryText.deleteConfirmBody());
        assertEquals("已删除", GalleryText.deleted());
        assertEquals("删除失败：io", GalleryText.deleteFailed("io"));
    }
}