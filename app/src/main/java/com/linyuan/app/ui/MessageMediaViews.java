package com.linyuan.app.ui;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R;

/** 消息气泡里的附件块：用户发的图片（默认折叠，点按钮展开）和文档（正文默认收起）。 */
public final class MessageMediaViews {

    public interface Host {
        Activity activity();

        int dp(int value);

        int col(int colorRes);

        Bitmap decodeScaled(String path, int maxSide);

        void showFullscreenImages(long msgId, String path);

        void scrollToMessage(long msgId);
    }

    private MessageMediaViews() { }

    /**
     * 图片附件：缩略图默认隐藏，配一个「📷 查看图片」按钮；点图看全屏，长按跳到该消息。
     * 返回 false 表示图片解不出来（调用方不必再占位）。
     */
    public static boolean addImageAttachment(Host host, LinearLayout wrapper,
                                            boolean isUser, final long msgId, String imagePath) {
        final Activity act = host.activity();
        final int dp = host.dp(1);
        final Bitmap fullBmp = host.decodeScaled(imagePath, 600);
        if (fullBmp == null) return false;

        final ImageView imgView = buildImageThumb(act, dp, fullBmp);

        LinearLayout imgRow = new LinearLayout(act);
        imgRow.setOrientation(LinearLayout.HORIZONTAL);
        imgRow.setGravity(isUser ? Gravity.END : Gravity.START);
        imgRow.addView(imgView);
        wrapper.addView(imgRow, 0);

        imgView.setOnClickListener(v -> host.showFullscreenImages(msgId, imagePath));
        imgView.setOnLongClickListener(v -> {
            host.scrollToMessage(msgId);
            return true;
        });

        final Button imgToggle = buildImageToggle(host, dp);
        wrapper.addView(imgToggle, 1);

        imgToggle.setOnClickListener(v -> {
            boolean show = imgView.getVisibility() != View.VISIBLE;
            imgView.setVisibility(show ? View.VISIBLE : View.GONE);
            imgToggle.setText(show ? MessageMediaText.imageCollapse() : MessageMediaText.imageView());
        });
        return true;
    }

    /** 缩略图：黑底圆角、2dp 内距、最大 200dp、默认隐藏。 */
    private static ImageView buildImageThumb(Activity act, int dp, Bitmap fullBmp) {
        final ImageView imgView = new ImageView(act);
        imgView.setImageBitmap(fullBmp);
        imgView.setAdjustViewBounds(true);
        imgView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        GradientDrawable imgBg = new GradientDrawable();
        imgBg.setCornerRadius(dp * 8);
        imgBg.setColor(0xFF000000);
        imgView.setBackground(imgBg);
        imgView.setPadding(dp * 2, dp * 2, dp * 2, dp * 2);
        final int displaySize = dp * 200;
        LinearLayout.LayoutParams imgParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        imgParams.setMargins(0, 0, 0, dp * 6);
        imgView.setLayoutParams(imgParams);
        imgView.setMaxWidth(displaySize);
        imgView.setMaxHeight(displaySize);
        imgView.setVisibility(View.GONE);
        return imgView;
    }

    /** 「📷 查看图片」按钮：ghost 底、11sp、10/4 内距、下留 6dp。 */
    private static Button buildImageToggle(Host host, int dp) {
        final Button imgToggle = new Button(host.activity());
        imgToggle.setText(MessageMediaText.imageView());
        imgToggle.setTextColor(host.col(R.color.text2));
        imgToggle.setTextSize(11);
        imgToggle.setAllCaps(false);
        imgToggle.setBackgroundResource(R.drawable.btn_ghost);
        imgToggle.setMinHeight(0);
        imgToggle.setMinimumHeight(0);
        imgToggle.setPadding(dp * 10, dp * 4, dp * 10, dp * 4);
        LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        toggleParams.setMargins(0, 0, 0, dp * 6);
        imgToggle.setLayoutParams(toggleParams);
        return imgToggle;
    }

    /** 文档附件：一行标题按钮 + 可滚动的正文（默认收起，正文限高）。 */
    public static void addDocAttachment(Host host, LinearLayout bubble, String docName, String docBody) {
        final Activity act = host.activity();
        final int dp = host.dp(1);

        final Button docToggle = new Button(act);
        String docTitle = docName.length() > 30 ? docName.substring(0, 30) + "…" : docName;
        int docCharCount = docBody == null ? 0 : docBody.length();
        docToggle.setText(MessageMediaText.docTitle(docTitle, docCharCount));
        docToggle.setTextColor(host.col(R.color.accent));
        docToggle.setTextSize(11);
        docToggle.setAllCaps(false);
        docToggle.setBackgroundResource(R.drawable.btn_ghost);
        docToggle.setMinHeight(0);
        docToggle.setMinimumHeight(0);
        docToggle.setPadding(dp * 10, dp * 6, dp * 10, dp * 6);
        LinearLayout.LayoutParams docParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        docParams.setMargins(0, 0, 0, dp * 8);
        docToggle.setLayoutParams(docParams);

        final TextView docBodyView = new TextView(act);
        docBodyView.setText(docBody == null ? "" : docBody);
        docBodyView.setTextColor(host.col(R.color.text2));
        docBodyView.setTextSize(12);
        docBodyView.setLineSpacing(0f, 1.2f);
        docBodyView.setTextIsSelectable(true);

        final NestedLimitScrollView docScroll = new NestedLimitScrollView(act);
        docScroll.setMaxHeightPx(dp * 260);
        docScroll.setVisibility(View.GONE);
        LinearLayout.LayoutParams docScrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        docScrollParams.setMargins(0, 0, 0, dp * 8);
        docScroll.setLayoutParams(docScrollParams);
        docScroll.addView(docBodyView, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        bubble.addView(docToggle);
        bubble.addView(docScroll);

        docToggle.setOnClickListener(v -> {
            boolean show = docScroll.getVisibility() == View.GONE;
            docScroll.setVisibility(show ? View.VISIBLE : View.GONE);
            docToggle.setText(show
                    ? MessageMediaText.docCollapsed(docTitle)
                    : MessageMediaText.docTitle(docTitle, docCharCount));
        });
    }
}
