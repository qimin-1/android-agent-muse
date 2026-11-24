package com.linyuan.app;

import com.linyuan.app.core.MediaEntryText;
import com.linyuan.app.data.AppDatabase;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * 图片全屏查看（r633 从 MainActivity 外提）：单张查看 + 当前会话的左右翻页相册。
 *
 * <p>相册的数据来自当前会话里「文件还在」的图片消息；起点按「消息 id + 路径」双匹配定位，
 * 长按关掉相册并回跳到那条消息。遮罩挂在内容根视图上，{@code onDestroy} 时由宿主调用
 * {@link #close()} 收干净。
 */
final class ImageGalleryOverlay {

    interface Host {
        Activity activity();

        AppDatabase db();

        long conversationId();

        void toast(String text);

        void scrollToMessage(long msgId);

        Bitmap decodeScaled(String path, int maxSide);

        ViewGroup contentRoot();

        View overlayRoot();

        void setOverlayRoot(View v);
    }

    private final Host host;

    ImageGalleryOverlay(Host host) {
        this.host = host;
    }

    /** 单张查看：黑色全屏，点任意处关闭。 */
    void showSingle(final String path) {
        if (path == null || path.isEmpty()) {
            return;
        }
        File f = new File(path);
        if (!f.exists()) {
            host.toast(MediaEntryText.imageMissing());
            return;
        }

        final Dialog d = new Dialog(host.activity(), android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout box = new FrameLayout(host.activity());
        box.setBackgroundColor(0xFF000000);
        ImageView iv = new ImageView(host.activity());
        Bitmap bm = BitmapFactory.decodeFile(path);
        if (bm == null) {
            host.toast(MediaEntryText.imageUnopenable());
            return;
        }
        iv.setImageBitmap(bm);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        box.addView(iv);
        iv.setOnClickListener(v -> d.dismiss());
        box.setOnClickListener(v -> d.dismiss());
        d.setContentView(box);
        d.show();
    }

    /** 当前会话的图片相册：从 {@code currentPath} 这一张开始，左右滑动翻页。 */
    void show(long currentMsgId, String currentPath) {
        final FullscreenGallery gallery = collect(currentMsgId, currentPath);
        if (gallery == null) {
            return;
        }
        final int screenW = host.activity().getResources().getDisplayMetrics().widthPixels;
        final int screenH = host.activity().getResources().getDisplayMetrics().heightPixels;
        OverlayShell shell = buildOverlay();
        addPages(shell.row, gallery, screenW, screenH);
        attach(shell, gallery.startIndex, screenW);
    }

    /** 拆掉遮罩；宿主销毁时也必须调用，避免泄漏整棵图片树。 */
    void close() {
        View root = host.overlayRoot();
        if (root != null && root.getParent() instanceof ViewGroup) {
            ((ViewGroup) root.getParent()).removeView(root);
        }
        host.setOverlayRoot(null);
    }

    /** 全屏看图的数据：当前会话里所有「文件还在」的图片消息与起始页。 */
    private static final class FullscreenGallery {
        final List<Long> ids;
        final List<String> paths;
        final int startIndex;

        FullscreenGallery(List<Long> ids, List<String> paths, int startIndex) {
            this.ids = ids;
            this.paths = paths;
            this.startIndex = startIndex;
        }
    }

    /** 全屏看图的壳：黑色遮罩 / 横向滚动 / 一行居中。 */
    private static final class OverlayShell {
        final FrameLayout overlay;
        final HorizontalScrollView hsv;
        final LinearLayout row;

        OverlayShell(FrameLayout overlay, HorizontalScrollView hsv,
                     LinearLayout row) {
            this.overlay = overlay;
            this.hsv = hsv;
            this.row = row;
        }
    }

    /** 扫当前会话的图片消息，定位从哪一张开始；一张都没有返回 null。 */
    private FullscreenGallery collect(long currentMsgId, String currentPath) {
        List<AppDatabase.MessageItem> msgs = host.db().listMessagesInConversation(host.conversationId());
        final List<Long> imgMsgIds = new ArrayList<>();
        final List<String> imgPaths = new ArrayList<>();
        for (AppDatabase.MessageItem m : msgs) {
            String p = extractImagePath(m.content);
            if (p != null && new File(p).exists()) {
                imgMsgIds.add(m.id);
                imgPaths.add(p);
            }
        }
        if (imgPaths.isEmpty()) {
            return null;
        }

        int startIdx = 0;
        for (int i = 0; i < imgPaths.size(); i++) {
            if (imgMsgIds.get(i) == currentMsgId && imgPaths.get(i).equals(currentPath)) {
                startIdx = i;
                break;
            }
        }
        return new FullscreenGallery(imgMsgIds, imgPaths, startIdx);
    }

    /** 搭遮罩、横向滚动与一行居中容器。 */
    private OverlayShell buildOverlay() {
        final FrameLayout overlay = new FrameLayout(host.activity());
        overlay.setBackgroundColor(0xFF000000);
        overlay.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        overlay.setClickable(true);
        overlay.setFocusable(true);

        HorizontalScrollView hsv = new HorizontalScrollView(host.activity());
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setBackgroundColor(0xFF000000);
        FrameLayout.LayoutParams hsvParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        hsv.setLayoutParams(hsvParams);
        overlay.addView(hsv);

        LinearLayout row = new LinearLayout(host.activity());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        hsv.addView(row, new HorizontalScrollView.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return new OverlayShell(overlay, hsv, row);
    }

    /** 逐张解码并挂进横向容器；点一下关、长按关并跳回该消息。 */
    private void addPages(LinearLayout row, FullscreenGallery gallery, int screenW, int screenH) {
        final int decodeSide = Math.max(screenW, screenH);
        for (int i = 0; i < gallery.paths.size(); i++) {
            final int idx = i;
            try {
                Bitmap bmp = host.decodeScaled(gallery.paths.get(i), decodeSide);
                if (bmp == null) {
                    continue;
                }
                ImageView iv = new ImageView(host.activity());
                iv.setImageBitmap(bmp);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(screenW, screenH);
                iv.setLayoutParams(lp);
                iv.setOnClickListener(v -> close());
                final long msgId = gallery.ids.get(idx);
                iv.setOnLongClickListener(v -> {
                    close();
                    host.scrollToMessage(msgId);
                    return true;
                });
                row.addView(iv);
            } catch (Exception ignored) {
            }
        }
    }

    /** 挂到内容根视图并滚到起始页。 */
    private void attach(OverlayShell shell, int startIndex, int screenW) {
        ViewGroup rootContent = host.contentRoot();
        rootContent.addView(shell.overlay);
        host.setOverlayRoot(shell.overlay);

        final int startScroll = startIndex * screenW;
        shell.hsv.post(() -> shell.hsv.scrollTo(startScroll, 0));
    }

    private static String extractImagePath(String content) {
        if (content == null) {
            return null;
        }
        int idx = content.indexOf("@@IMG:");
        if (idx < 0) {
            return null;
        }
        String after = content.substring(idx + "@@IMG:".length()).trim();
        int nl = after.indexOf('\n');
        return (nl >= 0 ? after.substring(0, nl) : after).trim();
    }
}