package com.linyuan.app.ui;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R;

/** AI 回复正文：上方「💬 回复」小标题（带模型标签），超长回复折成可展开的框。 */
public final class MessageBodyView {

    public interface Host {
        Activity activity();

        int dp(int value);

        int col(int colorRes);

        int fade(int color, int alpha);

        TextView buildModelChip(String modelName);

        ScrollView wrapLiveScroll(View body, int maxHeightDp);
    }

    private MessageBodyView() { }

    /**
     * @param hasUpperSection 上方已有折叠段（思考/工具/记忆）时才需要「💬 回复」分隔标题
     * @param longReply       正文超长，折成带标题的框
     * @param selfBackfill    这是自动回填的记账消息，正文不显示
     */
    public static void add(Host host, LinearLayout bubble, long msgId, boolean isUser,
                           boolean selfBackfill, boolean hasUpperSection, boolean longReply,
                           String displayContent, String modelName) {
        final Activity act = host.activity();
        final int dp = host.dp(1);

        if (hasUpperSection && !isUser && !selfBackfill && !longReply) {
            ReplyHeaderView.add(act, dp, host.col(R.color.accent),
                    host.buildModelChip(modelName), bubble);
        }

        if (selfBackfill) return;

        final TextView content = buildContent(host, act, msgId, isUser, displayContent);
        if (!longReply) {
            bubble.addView(content);
            return;
        }
        bubble.addView(buildLongReplyBox(host, act, dp, content, displayContent, modelName));
    }

    /** 正文那行 TextView：用户消息原样显示，助手消息走 Markdown 渲染。 */
    private static TextView buildContent(Host host, Activity act, long msgId, boolean isUser,
                                         String displayContent) {
        TextView content = new TextView(act);
        content.setText(isUser ? displayContent
                : MarkdownRenderer.render(displayContent, host.col(R.color.aiBubbleText),
                        host.col(R.color.muted), host.col(R.color.accent), false));
        content.setTextColor(isUser ? host.col(R.color.userBubbleText) : host.col(R.color.aiBubbleText));
        content.setTextSize(15);
        content.setLineSpacing(0f, 1.18f);
        content.setTextIsSelectable(!isUser);
        content.setTag("msgText_" + msgId);
        return content;
    }

    /** 超长回复折成带标题的框：点标题展开/收起。 */
    private static LinearLayout buildLongReplyBox(Host host, Activity act, int dp, TextView content,
                                                   String displayContent, String modelName) {
        final String headTitle = com.linyuan.app.AssistantText.replyHead(displayContent.length());
        final LinearLayout box = buildLongReplyShell(host, act, dp);
        final TextView head = new TextView(act);
        head.setText(headTitle + "  ▾");
        head.setTextColor(host.col(R.color.accent));
        head.setTextSize(12);
        head.setTypeface(null, Typeface.BOLD);
        head.setPadding(0, dp * 2, 0, dp * 2);
        box.addView(buildLongReplyHeadRow(host, act, dp, head, modelName));

        final View scroller = host.wrapLiveScroll(content, 460);
        box.addView(scroller);

        final boolean[] open = {true};
        head.setOnClickListener(v -> {
            open[0] = !open[0];
            scroller.setVisibility(open[0] ? View.VISIBLE : View.GONE);
            head.setText(headTitle + (open[0] ? "  ▴" : "  ▾"));
        });
        return box;
    }

    /** 长回复框的外壳：淡蓝底、圆角、描边。 */
    private static LinearLayout buildLongReplyShell(Host host, Activity act, int dp) {
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable boxBg = new GradientDrawable();
        boxBg.setColor(0x0A2F6BE6);
        boxBg.setCornerRadius(dp * 10);
        boxBg.setStroke(dp, host.fade(host.col(R.color.border), 0xFF));
        box.setBackground(boxBg);
        box.setPadding(dp * 10, dp * 6, dp * 10, dp * 6);
        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        boxLp.setMargins(0, 0, 0, dp * 6);
        box.setLayoutParams(boxLp);
        return box;
    }

    /** 长回复框的标题行：标题 + 弹性空隙 + 模型标签。 */
    private static LinearLayout buildLongReplyHeadRow(Host host, Activity act, int dp,
                                                       TextView head, String modelName) {
        LinearLayout headRow = new LinearLayout(act);
        headRow.setOrientation(LinearLayout.HORIZONTAL);
        headRow.setGravity(Gravity.CENTER_VERTICAL);
        headRow.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        headRow.addView(head);

        View hspacer = new View(act);
        headRow.addView(hspacer, new LinearLayout.LayoutParams(0, 1, 1f));

        LinearLayout.LayoutParams hChipLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hChipLp.setMarginStart(dp * 6);
        headRow.addView(host.buildModelChip(modelName), hChipLp);
        return headRow;
    }
}
