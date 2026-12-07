package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * V3-078：折叠块骨架的真实 View 行为。
 *
 * <p>Host 用真实 dp（×2）/固定颜色/真实 ScrollView，断言头、正文、tag、初始显隐、
 * ▴/▾ 点击翻转和可选尾巴都真的挂上，而不是只读源码文本。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class FoldedSectionBuilderRobolectricTest {

    private static final int ACCENT = 0xFF112233;
    private static final int BG = 0xFF445566;

    private Activity activity;
    private FoldedSectionBuilder builder;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        builder = new FoldedSectionBuilder(activity, new FoldedSectionBuilder.Host() {
            @Override public int dp(int value) { return value * 2; }

            @Override public int col(int colorRes) { return 0xFF123456; }

            @Override public ScrollView wrapLiveScroll(View body, int maxHeightDp) {
                ScrollView sv = new ScrollView(activity);
                sv.addView(body);
                return sv;
            }
        });
    }

    @Test
    public void collapsedSectionShowsTitleAndHidesBody() {
        LinearLayout parent = new LinearLayout(activity);
        builder.add(parent, "tag", "标题", "正文", ACCENT, BG, true, false);

        assertEquals(1, parent.getChildCount());
        LinearLayout box = (LinearLayout) parent.getChildAt(0);
        assertEquals(2, box.getChildCount());

        LinearLayout head = (LinearLayout) box.getChildAt(0);
        TextView title = (TextView) head.getChildAt(1);
        assertEquals("标题  ▾", title.getText().toString());
        assertEquals(ACCENT, title.getCurrentTextColor());

        ScrollView scroll = (ScrollView) box.getChildAt(1);
        TextView body = (TextView) scroll.getChildAt(0);
        assertEquals("sectionBody_tag", body.getTag());
        assertEquals("正文", body.getText().toString());
        assertEquals(View.GONE, body.getVisibility());
        assertEquals(0xFF123456, body.getCurrentTextColor());
    }

    @Test
    public void clickingTitleFlipsVisibilityAndGlyph() {
        LinearLayout parent = new LinearLayout(activity);
        builder.add(parent, "tag", "标题", "正文", ACCENT, BG, true, false);

        LinearLayout box = (LinearLayout) parent.getChildAt(0);
        LinearLayout head = (LinearLayout) box.getChildAt(0);
        TextView title = (TextView) head.getChildAt(1);
        TextView body = (TextView) ((ScrollView) box.getChildAt(1)).getChildAt(0);

        title.performClick();
        assertEquals(View.VISIBLE, body.getVisibility());
        assertEquals("标题  ▴", title.getText().toString());

        title.performClick();
        assertEquals(View.GONE, body.getVisibility());
        assertEquals("标题  ▾", title.getText().toString());
    }

    @Test
    public void expandedSectionStartsVisibleAndMonoUsesSmallerText() {
        LinearLayout parent = new LinearLayout(activity);
        builder.add(parent, "tag", "标题", "正文", ACCENT, BG, false, true);

        LinearLayout box = (LinearLayout) parent.getChildAt(0);
        TextView body = (TextView) ((ScrollView) box.getChildAt(1)).getChildAt(0);
        assertEquals(View.VISIBLE, body.getVisibility());

        TextView twelve = new TextView(activity);
        twelve.setTextSize(12);
        assertTrue("mono body should be 11sp", body.getTextSize() < twelve.getTextSize());
    }

    @Test
    public void titleRowTailIsPlacedAfterASpacer() {
        LinearLayout parent = new LinearLayout(activity);
        View tail = new View(activity);
        tail.setTag("tail");
        builder.add(parent, "tag", "标题", "正文", ACCENT, BG, true, false, tail);

        LinearLayout box = (LinearLayout) parent.getChildAt(0);
        LinearLayout head = (LinearLayout) box.getChildAt(0);
        assertEquals(4, head.getChildCount());
        assertNotNull(head.getChildAt(3));
        assertEquals("tail", head.getChildAt(3).getTag());
    }
}