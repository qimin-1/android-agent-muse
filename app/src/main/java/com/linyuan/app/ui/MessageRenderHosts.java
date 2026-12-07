package com.linyuan.app.ui;

import android.app.Activity;
import android.graphics.Bitmap;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.data.AppDatabase;

import java.util.List;

/** 消息渲染链上的四个子视图 Host 适配与图片生成区。V3-015 从 MessageListRenderer 外提。 */
final class MessageRenderHosts {

    private final MessageListRenderer p;

    MessageRenderHosts(MessageListRenderer p) {
        this.p = p;
    }

    MessageFooterView.Host footer() {
        return new MessageFooterView.Host() {
            @Override public Activity activity() { return p.host.activity(); }

            @Override public int dp(int value) { return p.host.dp(value); }

            @Override public int col(int colorRes) { return p.host.col(colorRes); }

            @Override public int fade(int color, int alpha) { return p.host.fade(color, alpha); }

            @Override public LinearLayout buildInfoCard(String timeText, String tokenText) {
                return p.host.buildInfoCard(timeText, tokenText);
            }
        };
    }

    MessageBodyView.Host body() {
        return new MessageBodyView.Host() {
            @Override public Activity activity() { return p.host.activity(); }

            @Override public int dp(int value) { return p.host.dp(value); }

            @Override public int col(int colorRes) { return p.host.col(colorRes); }

            @Override public int fade(int color, int alpha) { return p.host.fade(color, alpha); }

            @Override public TextView buildModelChip(String modelName) {
                return p.host.buildModelChip(modelName);
            }

            @Override public ScrollView wrapLiveScroll(View body, int maxHeightDp) {
                return p.host.wrapLiveScroll(body, maxHeightDp);
            }
        };
    }

    MessageMediaViews.Host media() {
        return new MessageMediaViews.Host() {
            @Override public Activity activity() { return p.host.activity(); }

            @Override public int dp(int value) { return p.host.dp(value); }

            @Override public int col(int colorRes) { return p.host.col(colorRes); }

            @Override public Bitmap decodeScaled(String path, int maxSide) {
                return p.host.decodeScaled(path, maxSide);
            }

            @Override public void showFullscreenImages(long msgId, String path) {
                p.host.showFullscreenImages(msgId, path);
            }

            @Override public void scrollToMessage(long msgId) {
                p.host.scrollToMessage(msgId);
            }
        };
    }

    void addImageGenSection(LinearLayout parent, AppDatabase.MessageItem item,
                            List<String> paths, String genModel) {
        ImageGenSectionView.add(new ImageGenSectionView.Host() {
            @Override public Activity activity() { return p.host.activity(); }

            @Override public int dp(int value) { return p.host.dp(value); }

            @Override public int col(int colorRes) { return p.host.col(colorRes); }

            @Override public int screenContentWidthPx() {
                return p.screenContentWidthPx();
            }

            @Override public Bitmap decodeScaled(String path, int maxSide) {
                return p.host.decodeScaled(path, maxSide);
            }

            @Override public TextView buildModelChip(String modelName) {
                return p.host.buildModelChip(modelName);
            }

            @Override public void showFullscreenImages(long msgId, String path) {
                p.host.showFullscreenImages(msgId, path);
            }

            @Override public void scrollToMessage(long msgId) {
                p.host.scrollToMessage(msgId);
            }
        }, parent, item.id, paths, genModel);
    }
}