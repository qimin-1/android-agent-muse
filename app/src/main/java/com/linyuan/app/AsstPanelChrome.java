package com.linyuan.app;

import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 助手面板的骨架/模型行/消息区（V3-018 从面板外提，尺寸与层级不变）。 */
final class AsstPanelChrome {

    private AsstPanelChrome() { }

    /** 面板骨架：根容器、消息滚动区、模型提示行。 */
    static final class Shell {
        final LinearLayout root;
        final ScrollView scroll;
        final LinearLayout msgContainer;
        final FrameLayout downLayer;
        final TextView modelLine;

        Shell(LinearLayout root, ScrollView scroll, LinearLayout msgContainer,
              FrameLayout downLayer, TextView modelLine) {
            this.root = root;
            this.scroll = scroll;
            this.msgContainer = msgContainer;
            this.downLayer = downLayer;
            this.modelLine = modelLine;
        }
    }

    static Shell build(MainActivity act) {
        LinearLayout root = buildRoot(act);
        TextView modelLine = addModelLine(act, root);
        ScrollView scroll = new ScrollView(act);
        LinearLayout msgContainer = new LinearLayout(act);
        msgContainer.setOrientation(LinearLayout.VERTICAL);
        msgContainer.setPadding(act.dp(4), act.dp(8), act.dp(4), act.dp(8));
        scroll.addView(msgContainer);
        FrameLayout downLayer = new FrameLayout(act);
        downLayer.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(downLayer, slp);
        return new Shell(root, scroll, msgContainer, downLayer, modelLine);
    }

    private static LinearLayout buildRoot(MainActivity act) {
        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(act.col(R.color.bg));
        bg.setCornerRadius(act.dp(20));
        root.setBackground(bg);
        root.setPadding(act.dp(10), act.dp(12), act.dp(10), act.dp(8));
        // 顶部整块不要了：标题对用户没信息量，✕ 也不需要（手机返回键就能关）。
        // 这一整行的高度全部让给下面的对话区。
        return root;
    }

    private static TextView addModelLine(MainActivity act, LinearLayout root) {
        TextView modelLine = new TextView(act);
        modelLine.setTextColor(act.col(R.color.searchAccent));
        modelLine.setTextSize(12);
        modelLine.setPadding(act.dp(4), act.dp(2), 0, act.dp(2));
        modelLine.setVisibility(View.GONE);
        root.addView(modelLine);
        return modelLine;
    }
    static void refreshModelLine(TextView modelLine, String model) {
        if (modelLine == null) {
            return;
        }
        if (model != null && !model.trim().isEmpty()) {
            modelLine.setVisibility(View.GONE);
        } else {
            modelLine.setVisibility(View.VISIBLE);
            modelLine.setText(AssistantText.pickProviderHint());
        }
    }

    static void updateSendBtn(final AssistantPanel p) {
        p.act.runOnUiThread(() -> {
            if (p.sendBtn == null) {
                return;
            }
            if (p.busy) {
                p.sendBtn.setText("");
                p.sendBtn.setRotation(0f);
                p.sendBtn.setBackgroundResource(R.drawable.ic_pause_ring);
                p.sendBtn.setContentDescription(AssistantText.pauseDesc());
            } else if (p.input != null && !p.input.getText().toString().trim().isEmpty()) {
                p.sendBtn.setText("↑");
                p.sendBtn.setRotation(0f);
                p.sendBtn.setBackgroundResource(R.drawable.fab_accent);
                p.sendBtn.setContentDescription(AssistantText.sendDesc());
            } else {
                p.sendBtn.setText("");
                p.sendBtn.setRotation(p.plusPane.visible() ? 45f : 0f);
                p.sendBtn.setBackgroundResource(R.drawable.ic_plus_ring);
                p.sendBtn.setContentDescription(AssistantText.moreDesc());
            }
        });
    }

}
