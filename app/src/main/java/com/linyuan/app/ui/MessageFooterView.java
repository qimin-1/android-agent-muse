package com.linyuan.app.ui;

import android.app.Activity;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;

/** 气泡底部：时间/token/语音时长信息行 + 操作行（播放等）+ 进度行。 */
public final class MessageFooterView {

    public interface Host {
        Activity activity();

        int dp(int value);

        int col(int colorRes);

        int fade(int color, int alpha);

        /** 信息卡（时间 + token 一起的胶囊）。 */
        LinearLayout buildInfoCard(String timeText, String tokenText);
    }

    /** 播放按钮等由调用方往 actionRow / progressHost 里塞。 */
    public interface PlayControlsBinder {
        void bind(LinearLayout actionRow, LinearLayout progressHost, boolean showModelChip);
    }

    private MessageFooterView() { }

    /**
     * @param headerInfoCard 上方思考段已经带过信息卡时传 true，底部就不再重复放一张
     * @param durText        语音时长文案（null/空 = 不显示）
     */
    public static void add(Host host, LinearLayout bubble, boolean isUser,
                           boolean hasHeaderInfoCard, boolean selfBackfill, boolean hasContent,
                           boolean longReply, boolean hasUpperSection,
                           String timeText, String tokenText, String durText,
                           PlayControlsBinder playBinder) {
        final Activity act = host.activity();
        final int dp = host.dp(1);

        LinearLayout footer = new LinearLayout(act);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footerParams.setMargins(0, dp * 8, 0, 0);
        footer.setLayoutParams(footerParams);
        bubble.addView(footer);
        LinearLayout infoRow = footer;
        LinearLayout actionRow = footer;
        LinearLayout progressHost = null;

        if (!isUser) {
            LinearLayout[] out = buildFooterRows(host, footer, dp);
            infoRow = out[0];
            actionRow = out[1];
            progressHost = out[2];
        }

        addInfoLine(host, infoRow, isUser, hasHeaderInfoCard, timeText, tokenText);
        addDurationLabel(host, infoRow, isUser, durText, dp);
        addTokenLabel(host, infoRow, isUser, tokenText, dp);

        if (!isUser && !selfBackfill && hasContent && playBinder != null) {
            boolean chipOnReplyRow = longReply || hasUpperSection;
            playBinder.bind(actionRow, progressHost, !chipOnReplyRow);
        }
    }

    private static LinearLayout[] buildFooterRows(Host host, LinearLayout footer, int dp) {
        final Activity act = host.activity();
        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fLp.setMargins(0, dp * 8, 0, 0);
        footer.setLayoutParams(fLp);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setGravity(Gravity.START);

        LinearLayout infoRow = new LinearLayout(act);
        infoRow.setOrientation(LinearLayout.HORIZONTAL);
        infoRow.setGravity(Gravity.CENTER_VERTICAL);
        footer.addView(infoRow);

        LinearLayout actionRow = new LinearLayout(act);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams arLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        arLp.setMargins(0, dp * 5, 0, 0);
        actionRow.setLayoutParams(arLp);
        footer.addView(actionRow);

        LinearLayout progressHost = new LinearLayout(act);
        progressHost.setOrientation(LinearLayout.HORIZONTAL);
        progressHost.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams phLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        phLp.setMargins(0, dp * 5, 0, 0);
        progressHost.setLayoutParams(phLp);
        footer.addView(progressHost);
        return new LinearLayout[]{infoRow, actionRow, progressHost};
    }

    private static void addInfoLine(Host host, LinearLayout infoRow, boolean isUser,
                                    boolean hasHeaderInfoCard, String timeText, String tokenText) {
        final Activity act = host.activity();
        TextView time = new TextView(act);
        time.setText(timeText);
        time.setTextSize(10);
        if (isUser) {
            time.setTextColor(host.fade(host.col(R.color.userBubbleText), 0xB3));
            time.setTextSize(11);
            infoRow.addView(time);
        } else if (!hasHeaderInfoCard) {
            infoRow.addView(host.buildInfoCard(timeText, tokenText));
        }
    }

    private static void addDurationLabel(Host host, LinearLayout infoRow, boolean isUser,
                                         String durText, int dp) {
        final Activity act = host.activity();
        if (durText != null && !durText.isEmpty() && isUser) {
            TextView durLabel = new TextView(act);
            durLabel.setText("🎤 " + durText);
            durLabel.setTextColor(host.fade(host.col(R.color.userBubbleText), 0x99));
            durLabel.setTextSize(10);
            LinearLayout.LayoutParams durParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            durParams.setMarginStart(dp * 8);
            durLabel.setLayoutParams(durParams);
            infoRow.addView(durLabel);
        }
    }

    private static void addTokenLabel(Host host, LinearLayout infoRow, boolean isUser,
                                      String tokenText, int dp) {
        final Activity act = host.activity();
        if (isUser) {
            TextView tokenLabel = new TextView(act);
            tokenLabel.setText(tokenText);
            tokenLabel.setTextColor(host.fade(host.col(R.color.userBubbleText), 0x99));
            tokenLabel.setTextSize(10);
            LinearLayout.LayoutParams tokParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tokParams.setMarginStart(dp * 8);
            tokenLabel.setLayoutParams(tokParams);
            infoRow.addView(tokenLabel);
        }
    }
}
