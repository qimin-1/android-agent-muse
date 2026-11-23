package com.linyuan.app.data;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 图片长边 768 的降采样与等比缩放：纯算术，直接按原实现的口径验。 */
public class ImageStoreTest {

    @Test
    public void smallImagesNeedNoSampling() {
        assertEquals(1, ImageStore.sampleSize(768, 768, 768));
        assertEquals(1, ImageStore.sampleSize(100, 1000, 768));
        assertEquals(1, ImageStore.sampleSize(0, 0, 768));
        assertEquals(1, ImageStore.sampleSize(-1, 100, 768));
    }

    @Test
    public void samplingDoublesUntilBothSidesFit() {
        assertEquals(2, ImageStore.sampleSize(1920, 1080, 768));
        assertEquals(2, ImageStore.sampleSize(1536, 1536, 768));
        assertEquals(4, ImageStore.sampleSize(4000, 3000, 768));
        assertEquals(8, ImageStore.sampleSize(8000, 6000, 768));
    }

    @Test
    public void targetSizeKeepsImagesAlreadyInsideTheLimit() {
        assertArrayEquals(new int[]{100, 50}, ImageStore.targetSize(100, 50, 768));
        assertArrayEquals(new int[]{768, 768}, ImageStore.targetSize(768, 768, 768));
    }

    @Test
    public void targetSizeScalesLandscapeByItsLongSide() {
        assertArrayEquals(new int[]{768, 432}, ImageStore.targetSize(1920, 1080, 768));
        assertArrayEquals(new int[]{768, 307}, ImageStore.targetSize(3000, 1200, 768));
    }

    @Test
    public void targetSizeScalesPortraitByItsLongSide() {
        assertArrayEquals(new int[]{432, 768}, ImageStore.targetSize(1080, 1920, 768));
    }

    @Test
    public void targetSizeNeverGoesBelowOnePixel() {
        assertArrayEquals(new int[]{1, 768}, ImageStore.targetSize(1, 10000, 768));
        assertArrayEquals(new int[]{768, 1}, ImageStore.targetSize(10000, 1, 768));
    }
}