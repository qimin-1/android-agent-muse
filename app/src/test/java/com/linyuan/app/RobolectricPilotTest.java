package com.linyuan.app;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

/**
 * L-016 探针：Robolectric 能否在 JVM 里跑通 MainActivity 的完整生命周期。
 * 能跑通才有资格谈「用真行为测试抬覆盖率」，跑不通就换路子，别急着写大批测试。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class RobolectricPilotTest {

    @Test
    public void mainActivitySurvivesFullLifecycle() {
        ActivityController<MainActivity> controller = Robolectric.buildActivity(MainActivity.class);
        MainActivity activity = controller.setup().get();
        assertNotNull(activity);
        View root = activity.getWindow().getDecorView();
        assertNotNull(root);
        assertTrue(root.getWidth() >= 0);
        controller.pause().stop().destroy();
    }
}