package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.graphics.Rect;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * V3-079：灵动岛几何的兜底与夹取。
 *
 * <p>Robolectric 默认没有 DisplayCutout，正好验证「取不到挖孔」的三条兜底；
 * lobeWidths 是纯几何，用超大 gap 验证三段宽度一定会回落到 dp30/dpIdle/dpNarrow。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class IslandGeometryRobolectricTest {

    private Activity activity;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
    }

    @Test
    public void noCutoutFallsBackWithoutNegativeValues() {
        assertTrue(IslandGeometry.cutoutBottom(activity) >= 0);
        assertNull(IslandGeometry.cutoutRect(activity));
        assertEquals(0, IslandGeometry.cameraHoleCenterY(activity));
    }

    @Test
    public void oversizedGapClampsToNarrowIdleWorkDefaults() {
        int[] w = IslandGeometry.lobeWidths(100000, activity, 6, 30, 200, 40, 20);
        assertEquals(20, w[0]);
        assertEquals(30, w[1]);
        assertEquals(30, w[2]);
    }

    @Test
    public void lobeWidthsStayMonotonicAndWithinCaps() {
        int[] w = IslandGeometry.lobeWidths(0, activity, 6, 30, 200, 40, 20);
        assertTrue(w[0] >= 0);
        assertTrue(w[0] <= w[1]);
        assertTrue(w[1] <= w[2]);
        assertTrue(w[0] <= 20);
        assertTrue(w[1] <= 40);
        assertTrue(w[2] <= 200);
        assertTrue(w[2] >= 30);
    }

    @Test
    public void zeroGapDoesNotExceedAvailableWidth() {
        int[] w = IslandGeometry.lobeWidths(0, activity, 6, 30, 200, 40, 20);
        Rect cut = IslandGeometry.cutoutRect(activity);
        assertNull(cut);
        assertTrue(w[2] <= activity.getResources().getDisplayMetrics().widthPixels);
    }
}