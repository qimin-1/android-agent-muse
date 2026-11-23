package com.linyuan.app.ui;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import com.linyuan.app.R;

/**
 * 输入框旁的三个附件入口（拍照 / 相册 / 文件）。
 *
 * <p>首次 {@link #show()} 时把半透明遮罩与浮层挂到 Activity 内容根上，之后只切可见性；
 * 页面切换时调用 {@link #hide()}，视图不销毁。文案走 {@code core/AttachPickerText}。
 */
public final class AttachmentPickerPopup {

    /** 宿主只需给 Activity、尺寸/取色与三个选择器入口。 */
    public interface Host {
        Activity activity();

        int dp(int value);

        int col(int resId);

        void launchCamera();

        void openGallery();

        void launchDocSendPicker();
    }

    private final Host host;
    private View popup;
    private View scrim;

    public AttachmentPickerPopup(Host host) {
        this.host = host;
    }

    public void show() {
        if (popup != null) {
            popup.setVisibility(View.VISIBLE);
            if (scrim != null) {
                scrim.setVisibility(View.VISIBLE);
            }
            return;
        }
        Activity act = host.activity();
        ViewGroup rootContent = (ViewGroup) act.findViewById(android.R.id.content);

        final View newScrim = new View(act);
        newScrim.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        newScrim.setBackgroundColor(0x22000000);
        newScrim.setVisibility(View.GONE);
        newScrim.setOnClickListener(v -> hide());
        rootContent.addView(newScrim);
        scrim = newScrim;

        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(host.col(R.color.surface));
        bg.setCornerRadius(host.dp(14));
        bg.setStroke(host.dp(1), host.col(R.color.border));
        box.setBackground(bg);
        box.setElevation(host.dp(10));
        box.setPadding(host.dp(10), host.dp(8), host.dp(10), host.dp(8));
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.BOTTOM | Gravity.END;
        params.bottomMargin = host.dp(120);
        params.rightMargin = host.dp(14);
        box.setLayoutParams(params);
        box.setVisibility(View.GONE);
        rootContent.addView(box);

        box.addView(option(com.linyuan.app.core.AttachPickerText.camera(), v -> {
            hide();
            host.launchCamera();
        }));
        box.addView(option(com.linyuan.app.core.AttachPickerText.gallery(), v -> {
            hide();
            host.openGallery();
        }));
        box.addView(option(com.linyuan.app.core.AttachPickerText.file(), v -> {
            hide();
            host.launchDocSendPicker();
        }));

        popup = box;
        box.setVisibility(View.VISIBLE);
        newScrim.setVisibility(View.VISIBLE);
    }

    public void hide() {
        if (popup != null) {
            popup.setVisibility(View.GONE);
        }
        if (scrim != null) {
            scrim.setVisibility(View.GONE);
        }
    }

    private Button option(String text, View.OnClickListener listener) {
        Activity act = host.activity();
        Button btn = new Button(act);
        btn.setText(text);
        btn.setTextColor(host.col(R.color.text));
        btn.setTextSize(13);
        btn.setAllCaps(false);
        btn.setBackgroundResource(R.drawable.btn_ghost);
        btn.setMinHeight(0);
        btn.setMinimumHeight(0);
        btn.setPadding(host.dp(14), host.dp(8), host.dp(14), host.dp(8));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(host.dp(4), 0, host.dp(4), 0);
        btn.setLayoutParams(params);
        btn.setOnClickListener(listener);
        return btn;
    }
}