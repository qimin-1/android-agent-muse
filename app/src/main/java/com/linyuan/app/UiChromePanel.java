package com.linyuan.app;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.ui.PromptPreviewPanel;
import com.linyuan.app.ui.SystemPromptEditorDialog;

import java.util.List;

/**
 * 窗口层：下滑箭头与触摸接管、顶部横幅、消息信息卡、系统提示词预览/全屏、大屏适配与返回导航
 * （L-011 从 MainActivity 外提；控件字段仍由 MainActivity 持有，经 {@code a.*} 访问）。
 */
final class UiChromePanel {

    private final MainActivity a;

    UiChromePanel(MainActivity a) { this.a = a; }

    void initCollapseSections() {
        String[][] sections = com.linyuan.app.core.SettingsSectionText.sections();
        for (String[] sec : sections) {
            String title = sec[0], key = sec[1];
            View header = a.findViewById(a.getResources().getIdentifier("collapseHeader_" + key, "id", a.getPackageName()));
            View content = a.findViewById(a.getResources().getIdentifier("collapseContent_" + key, "id", a.getPackageName()));
            TextView arrow = a.findViewById(a.getResources().getIdentifier("collapseArrow_" + key, "id", a.getPackageName()));
            if (header == null || content == null) continue;

            View wrapped = a.wrapCollapseContent(content);
            a.collapseContents.put(title, wrapped);
            if (arrow != null) a.collapseArrows.put(title, arrow);
            header.setOnClickListener(v -> a.toggleCollapse(title));
        }
    }

    LinearLayout buildInfoCard(String timeText, String tokenText) {
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(a.col(R.color.accentSoft));
        bg.setCornerRadius(a.dp(7));
        bg.setStroke(a.dp(1), a.fade(a.col(R.color.accent), 0x40));
        card.setBackground(bg);
        card.setPadding(a.dp(7), a.dp(2), a.dp(7), a.dp(2));

        TextView tv = new TextView(a);
        tv.setText(timeText);
        tv.setTextColor(a.col(R.color.accent));
        tv.setTextSize(10);
        card.addView(tv);

        if (tokenText == null) return card;

        View dot = new View(a);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(a.dp(3), a.dp(3));
        dotLp.setMargins(a.dp(5), 0, a.dp(5), 0);
        android.graphics.drawable.GradientDrawable dotBg =
                new android.graphics.drawable.GradientDrawable();
        dotBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        dotBg.setColor(a.fade(a.col(R.color.accent), 0x99));
        dot.setBackground(dotBg);
        dot.setLayoutParams(dotLp);
        card.addView(dot);

        TextView tok = new TextView(a);
        tok.setText(tokenText);
        tok.setTextColor(a.col(R.color.accent));
        tok.setTextSize(10);
        card.addView(tok);
        return card;
    }

    void createScrollDownArrow() {
        ViewGroup rootContent = (ViewGroup) a.findViewById(android.R.id.content);
        a.scrollDownArrow = new android.widget.FrameLayout(a);
        android.widget.FrameLayout.LayoutParams params = new android.widget.FrameLayout.LayoutParams(a.dp(44), a.dp(44));
        params.gravity = android.view.Gravity.BOTTOM | android.view.Gravity.END;

        params.bottomMargin = a.dp(150);
        params.rightMargin = a.dp(14);
        a.scrollDownArrow.setLayoutParams(params);

        TextView icon = new TextView(a);
        icon.setText("↓");
        icon.setTextColor(a.col(R.color.onAccent));
        icon.setTextSize(20);
        icon.setTypeface(null, android.graphics.Typeface.BOLD);
        icon.setGravity(android.view.Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(a.col(R.color.accentBright));
        bg.setShape(GradientDrawable.OVAL);
        icon.setBackground(bg);
        icon.setElevation(a.dp(4));
        ((android.widget.FrameLayout) a.scrollDownArrow).addView(icon);

        a.scrollDownArrow.setOnClickListener(v -> {
            a.userScrolling = false;

            a.scrollToBottom(a.callScroll, true);
            a.scrollToBottom(a.messageScroll, true);
            if (a.scrollDownArrow != null) a.scrollDownArrow.setVisibility(View.GONE);
        });
        a.scrollDownArrow.setVisibility(View.GONE);
        rootContent.addView(a.scrollDownArrow);
    }

    void updateScrollArrow(ScrollView scrollView) {
        if (a.scrollDownArrow == null || scrollView == null) return;
        if (a.inputPlusPanel != null && a.inputPlusPanel.getVisibility() == View.VISIBLE) {
            a.scrollDownArrow.setVisibility(View.GONE);
            return;
        }

        if (a.callPanel == null || a.callPanel.getVisibility() != View.VISIBLE
                || (a.settingsPanel != null && a.settingsPanel.getVisibility() == View.VISIBLE)
                || (a.groupChat != null && a.groupChat.isVisible())) {
            a.scrollDownArrow.setVisibility(View.GONE);
            return;
        }
        View child = scrollView.getChildAt(0);
        if (child == null) return;
        boolean nearBottom = child.getHeight() - (scrollView.getScrollY() + scrollView.getHeight()) < a.dp(120);
        a.scrollDownArrow.setVisibility(nearBottom ? View.GONE : View.VISIBLE);
    }

    void attachScrollTouchListeners() {
        View.OnTouchListener touch = new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                    case MotionEvent.ACTION_MOVE:
                        a.userScrolling = true;
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:

                        a.userScrolling = true;
                        a.mainHandler.postDelayed(() -> {
                            a.userScrolling = false;
                            if (a.callSession().isActive()) {

                                View child = a.callScroll.getChildAt(0);
                                boolean nearBottom = child != null && (child.getHeight() - (a.callScroll.getScrollY() + a.callScroll.getHeight()) < a.dp(120));
                                if (nearBottom) {
                                    a.scrollToBottom(a.callScroll);
                                }
                            }
                        }, 1200);
                        break;
                }
                return false;
            }
        };
        if (a.callScroll != null) {
            a.callScroll.setOnTouchListener(touch);

            a.callScroll.setOnScrollChangeListener((v, scrollX, scrollY, oldScrollX, oldScrollY) -> updateScrollArrow(a.callScroll));
        }
        if (a.messageScroll != null) {
            a.messageScroll.setOnTouchListener(touch);
            a.messageScroll.setOnScrollChangeListener((v, scrollX, scrollY, oldScrollX, oldScrollY) -> updateScrollArrow(a.messageScroll));
        }
    }

    void navigateBackOneLevel() {

        if (a.groupChat != null && a.groupChat.isVisible() && a.groupChat.handleBack()) return;

        if (a.memoryPanel != null && a.memoryPanel.getVisibility() == View.VISIBLE) {
            a.switchTab(1);
            return;
        }
        if (a.docsPanel != null && a.docsPanel.getVisibility() == View.VISIBLE) {
            a.switchTab(1);
            return;
        }

        if (a.galleryPanel != null && a.galleryPanel.getVisibility() == View.VISIBLE) {
            a.switchTab(a.galleryReturnTab);
            return;
        }

        if (a.settingsPanel != null && a.settingsPanel.getVisibility() == View.VISIBLE) {
            a.switchTab(0);
            return;
        }

        a.moveTaskToBack(true);
    }

    void showSystemPromptFullScreen() {
        final String cur = a.settingsSystemPrompt == null ? "" : a.settingsSystemPrompt.getText().toString();
        SystemPromptEditorDialog.show(new SystemPromptEditorDialog.Host() {
            @Override public Activity activity() { return a; }

            @Override public int dp(int value) { return a.dp(value); }

            @Override public int col(int colorRes) { return a.col(colorRes); }
        }, cur, text -> {
            if (a.settingsSystemPrompt != null) a.settingsSystemPrompt.setText(text);
            a.toast(com.linyuan.app.core.SettingsFeedbackText.promptUpdated());
        });
    }

    void showSystemPromptPreview() {
        PromptPreviewPanel.show(new PromptPreviewPanel.Host() {
            public android.content.Context context() { return a; }

            public String currentPrompt() {
                return a.settingsSystemPrompt == null ? "" : a.settingsSystemPrompt.getText().toString();
            }

            public String lastUserMessage() {
                try {
                    List<AppDatabase.MessageItem> recentAll = a.db.listRecentMessages(20);
                    if (recentAll != null) {
                        for (AppDatabase.MessageItem m : recentAll) {
                            if ("user".equals(m.role) && m.content != null && !m.content.trim().isEmpty()) {
                                return m.content.trim();
                            }
                        }
                    }
                } catch (Exception ignored) { }
                return "";
            }

            public String buildPreview(String query, String override, boolean[] keywordOnlyOut) {
                try {
                    a.previewNoSideEffects = true;
                    a.previewPromptOverride = override;
                    a.previewKnowledgeKeywordOnly = false;
                    String text = a.buildSystemPromptWithMemory(query);
                    keywordOnlyOut[0] = a.previewKnowledgeKeywordOnly;
                    return text;
                } catch (Exception e) {
                    return com.linyuan.app.core.GuideText.previewFailed(e.getMessage());
                } finally {
                    a.previewNoSideEffects = false;
                    a.previewPromptOverride = null;
                    a.previewKnowledgeKeywordOnly = false;
                }
            }

            public int estimateTokens(String text) { return a.estimateTokens(text); }

            public void runBg(Runnable r) { a.bgExecute(r); }

            public void runUi(Runnable r) { a.runOnUiThread(r); }

            public void toast(String msg) { a.toast(msg); }

            public int color(int resId) { return a.col(resId); }

            public int dp(int value) { return a.dp(value); }
        });
    }

    void applyLargeScreenAdaptation() {
        View rootColumn = a.findViewById(R.id.rootColumn);
        if (rootColumn != null) {
            ViewGroup.LayoutParams lp = rootColumn.getLayoutParams();
            if (lp instanceof android.widget.FrameLayout.LayoutParams) {
                android.widget.FrameLayout.LayoutParams flp = (android.widget.FrameLayout.LayoutParams) lp;
                flp.width = a.isLargeScreen()
                        ? a.contentMaxWidthPx()
                        : ViewGroup.LayoutParams.MATCH_PARENT;
                flp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
                rootColumn.setLayoutParams(flp);
            }
        }

        View headerColumn = a.findViewById(R.id.headerColumn);
        if (headerColumn != null) {
            ViewGroup.LayoutParams hp = headerColumn.getLayoutParams();
            if (hp instanceof android.widget.FrameLayout.LayoutParams) {
                android.widget.FrameLayout.LayoutParams hflp = (android.widget.FrameLayout.LayoutParams) hp;
                if (a.isLargeScreen()) {
                    hflp.width = a.contentMaxWidthPx();
                    hflp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
                    headerColumn.setLayoutParams(hflp);
                } else {

                    hflp.width = ViewGroup.LayoutParams.WRAP_CONTENT;
                    hflp.gravity = android.view.Gravity.TOP | android.view.Gravity.START;
                    headerColumn.setLayoutParams(hflp);
                }
            }
        }
    }

    void showTopBanner(String text) {
        try {
            if (a.isFinishing() || a.isDestroyed()) return;
            ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
            if (decor == null) return;

            final TextView tv = new TextView(a);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xF21E2433);
            bg.setCornerRadius(a.dp(14));
            tv.setBackground(bg);
            tv.setTextColor(0xFFFFFFFF);
            tv.setTextSize(13);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(a.dp(16), a.dp(10), a.dp(16), a.dp(10));
            tv.setText(text);

            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            lp.topMargin = a.dp(64);

            tv.setAlpha(0f);
            tv.setTranslationY(-a.dp(18));
            decor.addView(tv, lp);
            tv.animate().alpha(1f).translationY(0f).setDuration(180).start();

            tv.postDelayed(() -> tv.animate().alpha(0f).translationY(-a.dp(18))
                    .setDuration(220)
                    .withEndAction(() -> {
                        try { decor.removeView(tv); } catch (Throwable ignored) { }
                    }).start(), 2600);
        } catch (Throwable t) {
            android.util.Log.w("VC_MEMCONS", com.linyuan.app.core.PlatformLogText.topNoticeFailed(t.getMessage()));
        }
    }

}
