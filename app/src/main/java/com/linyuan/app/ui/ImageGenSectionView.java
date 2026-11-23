package com.linyuan.app.ui;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;

import java.util.ArrayList;
import java.util.List;

/** 回复气泡里的「图片生成」区块：横向轮播 + 页码 + 点开全屏看。 */
public final class ImageGenSectionView {

    public interface Host {
        Activity activity();

        int dp(int value);

        int col(int colorRes);

        int screenContentWidthPx();

        Bitmap decodeScaled(String path, int maxSide);

        TextView buildModelChip(String modelName);

        void showFullscreenImages(long msgId, String path);

        void scrollToMessage(long msgId);
    }

    private ImageGenSectionView() { }

    public static void add(Host host, LinearLayout parent, final long msgId,
                           List<String> paths, String genModel) {
        final Activity act = host.activity();
        LinearLayout box = buildBox(host, act);
        GenHead head = buildHead(host, act, genModel);
        box.addView(head.row);
        Carousel car = buildCarousel(host, act, msgId, paths);
        final TextView pageIndicator = buildPageIndicator(host, act, car.pages.size());
        wireCarousel(host, car.view, car.pages, pageIndicator, car.pageW);
        box.addView(car.view);
        if (car.pages.size() > 1) box.addView(pageIndicator);
        wireTitle(head.title, car.view, pageIndicator, paths);
        parent.addView(box);
    }

    /** 区块外壳：淡蓝底 + 圆角 + 内边距，整块占满一行。 */
    private static LinearLayout buildBox(Host host, Activity act) {
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(0x142F6BE6);
        bg.setCornerRadius(host.dp(10));
        box.setBackground(bg);
        box.setPadding(host.dp(10), host.dp(6), host.dp(10), host.dp(6));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.setMargins(0, 0, 0, host.dp(8));
        box.setLayoutParams(bp);
        return box;
    }

    /** 标题行：左侧竖条 + 「图片生成（N张）」标题 + 可选模型名小片。 */
    private static GenHead buildHead(Host host, Activity act, String genModel) {
        LinearLayout head = new LinearLayout(act);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        View bar = new View(act);
        bar.setBackgroundColor(host.col(R.color.accentBright));
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(host.dp(3), host.dp(14));
        barLp.setMarginEnd(host.dp(8));
        head.addView(bar, barLp);

        final TextView titleView = new TextView(act);
        titleView.setTextSize(12);
        titleView.setTypeface(null, Typeface.BOLD);
        titleView.setTextColor(host.col(R.color.accentBright));
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);

        head.addView(titleView, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (genModel != null && !genModel.trim().isEmpty()) {
            LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            chipLp.setMarginStart(host.dp(6));
            head.addView(host.buildModelChip(genModel.trim()), chipLp);
        }
        return new GenHead(head, titleView);
    }

    /** 横向轮播：每张图按内容宽度做一页，点开全屏、长按定位到该消息。 */
    private static Carousel buildCarousel(Host host, Activity act, long msgId,
                                          List<String> paths) {
        final HorizontalScrollView carousel = new HorizontalScrollView(act);
        carousel.setHorizontalScrollBarEnabled(false);
        carousel.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout.LayoutParams carLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, host.dp(300));
        carLp.topMargin = host.dp(6);
        carousel.setLayoutParams(carLp);

        final LinearLayout strip = new LinearLayout(act);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        carousel.addView(strip, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));

        final int pageW = Math.max(1, host.screenContentWidthPx() - host.dp(20));
        final List<ImageView> pages = new ArrayList<>();
        for (final String ip : paths) {
            try {
                Bitmap bm = host.decodeScaled(ip, 900);
                if (bm == null) continue;
                final ImageView iv = new ImageView(act);
                iv.setImageBitmap(bm);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                android.graphics.drawable.GradientDrawable ibg =
                        new android.graphics.drawable.GradientDrawable();
                ibg.setCornerRadius(host.dp(10));
                ibg.setColor(0xFFF3F4F7);
                iv.setBackground(ibg);
                iv.setClipToOutline(true);
                iv.setPadding(host.dp(2), host.dp(2), host.dp(2), host.dp(2));
                iv.setLayoutParams(new LinearLayout.LayoutParams(
                        pageW, ViewGroup.LayoutParams.MATCH_PARENT));
                iv.setOnClickListener(v -> host.showFullscreenImages(msgId, ip));
                iv.setOnLongClickListener(v -> {
                    host.scrollToMessage(msgId);
                    return true;
                });
                strip.addView(iv);
                pages.add(iv);
            } catch (Exception ignored) { }
        }
        return new Carousel(carousel, pages, pageW);
    }

    /** 右下角页码提示「← 第 x / n 张，左右滑动切换 →」。 */
    private static TextView buildPageIndicator(Host host, Activity act, int pageCount) {
        final TextView pageIndicator = new TextView(act);
        pageIndicator.setTextSize(10);
        pageIndicator.setTextColor(host.col(R.color.muted));
        pageIndicator.setPadding(host.dp(2), host.dp(4), host.dp(2), 0);
        if (pageCount > 1) {
            LinearLayout.LayoutParams piLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            piLp.topMargin = host.dp(2);
            pageIndicator.setLayoutParams(piLp);
        }
        return pageIndicator;
    }

    /** 轮播滚动：实时刷新页码，停下后吸附到最近一页。 */
    private static void wireCarousel(Host host, HorizontalScrollView carousel,
                                     List<ImageView> pages, TextView pageIndicator, int pageW) {
        final Runnable updateIndicator = () -> {
            if (pages.size() <= 1) { pageIndicator.setText(""); return; }
            int idx = (carousel.getScrollX() + pageW / 2) / Math.max(1, pageW);
            idx = Math.max(0, Math.min(pages.size() - 1, idx));
            pageIndicator.setText(ImageGenSectionText.indicator(idx + 1, pages.size()));
        };

        final Runnable snapToNearest = () -> {
            if (pages.size() <= 1) return;
            int page = Math.max(0, Math.min(pages.size() - 1,
                    (carousel.getScrollX() + pageW / 2) / Math.max(1, pageW)));
            int target = page * pageW;
            if (Math.abs(carousel.getScrollX() - target) > host.dp(2)) {
                carousel.smoothScrollTo(target, 0);
            }
            pageIndicator.post(updateIndicator);
        };
        carousel.setOnScrollChangeListener((v, sx, sy, osx, osy) -> {
            pageIndicator.post(updateIndicator);
            carousel.removeCallbacks(snapToNearest);
            carousel.postDelayed(snapToNearest, 150);
        });
        updateIndicator.run();
    }

    /** 标题点击：折叠 / 展开轮播与页码。 */
    private static void wireTitle(TextView titleView, HorizontalScrollView carousel,
                                  TextView pageIndicator, List<String> paths) {
        final boolean[] open = {true};
        final String titleBase = ImageGenSectionText.title(paths.size());
        titleView.setText(titleBase);
        titleView.setOnClickListener(v -> {
            open[0] = !open[0];
            carousel.setVisibility(open[0] ? View.VISIBLE : View.GONE);
            pageIndicator.setVisibility(open[0] ? View.VISIBLE : View.GONE);
        });
    }

    /** 标题行的两块视图（整行 + 标题文字，折叠时要用）。 */
    private static final class GenHead {
        final LinearLayout row;
        final TextView title;

        GenHead(LinearLayout row, TextView title) {
            this.row = row;
            this.title = title;
        }
    }

    /** 轮播的三样东西（滚动容器 + 已建好的图页 + 每页宽度）。 */
    private static final class Carousel {
        final HorizontalScrollView view;
        final List<ImageView> pages;
        final int pageW;

        Carousel(HorizontalScrollView view, List<ImageView> pages, int pageW) {
            this.view = view;
            this.pages = pages;
            this.pageW = pageW;
        }
    }
}
