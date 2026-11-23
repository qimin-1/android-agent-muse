package com.linyuan.app.ui;

import android.app.Activity;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 折叠段下方那句「💬 回复」小标题：左侧竖条 + 标题 + 右侧模型标签。 */
public final class ReplyHeaderView {

    private ReplyHeaderView() { }

    /**
     * @param accentColor 竖条与标题的颜色
     * @param chip        右侧模型标签（调用方用各自的方式构建）
     */
    public static void add(Activity act, int dp, int accentColor, TextView chip, LinearLayout bubble) {
        LinearLayout replyHead = new LinearLayout(act);
        replyHead.setOrientation(LinearLayout.HORIZONTAL);
        replyHead.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rhLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rhLp.setMargins(0, 0, 0, dp * 4);
        replyHead.setLayoutParams(rhLp);

        View bar = new View(act);
        bar.setBackgroundColor(accentColor);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(dp * 3, dp * 14);
        barLp.setMarginEnd(dp * 8);
        replyHead.addView(bar, barLp);

        TextView title = new TextView(act);
        title.setText(com.linyuan.app.groupchat.GmMessageText.replySection());
        title.setTextColor(accentColor);
        title.setTextSize(12);
        title.setTypeface(null, Typeface.BOLD);
        replyHead.addView(title);

        replyHead.addView(new View(act), new LinearLayout.LayoutParams(0, 1, 1f));

        LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chipLp.setMarginStart(dp * 6);
        replyHead.addView(chip, chipLp);

        bubble.addView(replyHead);
    }
}
