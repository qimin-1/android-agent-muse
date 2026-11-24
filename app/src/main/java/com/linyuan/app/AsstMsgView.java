package com.linyuan.app;

import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.ui.MarkdownRenderer;
import com.linyuan.app.ui.MaxWidthLinearLayout;

import java.util.List;

/** 助手面板的消息气泡渲染（r627 从 AssistantPanel 外提，界面不变）。 */
final class AsstMsgView {

    interface Host {
        MainActivity activity();

        int bubbleMaxWidthPx();

        long lastUserMsgIdForEdit();

        void showEditAndResend(AsstMsg m);

        boolean isStreaming(AsstMsg m);

        String model();
    }

    private static final int LONG_REPLY_CHARS = 1500;

    private final Host host;

    TextView liveThinking;
    TextView liveTools;
    TextView liveMemory;
    TextView liveBody;
    TextView liveStatus;

    AsstMsgView(Host host) {
        this.host = host;
    }

    private MainActivity act() { return host.activity(); }

    /** 清空并重画整段对话；画完回调（用于贴底）。 */
    void render(LinearLayout container, List<AsstMsg> msgs, AsstMsg streaming, Runnable onRendered) {
        container.removeAllViews();
        liveThinking = liveTools = liveMemory = liveBody = null;
        liveStatus = null;
        if (msgs.isEmpty()) {

            TextView empty = new TextView(act());
            empty.setText(AssistantText.emptyChat());
            empty.setTextColor(act().col(R.color.faint));
            empty.setTextSize(13);
            empty.setLineSpacing(act().dp(3), 1.2f);
            empty.setPadding(act().dp(8), act().dp(16), act().dp(8), act().dp(16));
            container.addView(empty);
            return;
        }
        for (AsstMsg m : msgs) {
            container.addView(buildMsgView(m));
        }
        if (onRendered != null) {
            onRendered.run();
        }
    }

    private View buildMsgView(AsstMsg m) {
        boolean isUser = "user".equals(m.role);
        boolean live = host.isStreaming(m);

        LinearLayout row = buildMsgRow(isUser);
        MaxWidthLinearLayout bubble = buildMsgBubble(isUser);

        final String tagBase = "asst" + m.seq + "_";
        final boolean hasThinking = notBlank(m.thinking);
        final String timeText = timeTextOf(m);

        LinearLayout headerInfoCard = null;
        if (!isUser && hasThinking) {
            headerInfoCard = act().buildInfoCard(timeText, tokenTextOf(m));
        }

        addMsgSections(bubble, m, tagBase, isUser, live, headerInfoCard);
        addMsgBody(bubble, m, tagBase, isUser, live);

        makeToolLogClickable(bubble, tagBase + "tools");

        if (isUser && m.dbId > 0 && m.dbId == host.lastUserMsgIdForEdit()) {
            bubble.setOnClickListener(v -> host.showEditAndResend(m));
        }

        row.addView(bubble);
        addMsgFooter(bubble, m, isUser, live, hasThinking, timeText);
        return wrapMsgRow(row);
    }

    /** 一条消息的横向行：用户靠右、助手靠左。 */
    private LinearLayout buildMsgRow(boolean isUser) {
        LinearLayout row = new LinearLayout(act());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.setGravity(isUser ? Gravity.END : Gravity.START);
        return row;
    }

    /** 气泡本体：限宽、圆角背景、内边距。 */
    private MaxWidthLinearLayout buildMsgBubble(boolean isUser) {
        MaxWidthLinearLayout bubble = new MaxWidthLinearLayout(act());
        bubble.setMaxWidthPx(host.bubbleMaxWidthPx());
        bubble.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        bubble.setOrientation(LinearLayout.VERTICAL);
        bubble.setBackgroundResource(isUser ? R.drawable.bubble_user : R.drawable.bubble_ai);
        bubble.setElevation(act().dp(1));
        bubble.setPadding(act().dp(15), act().dp(11), act().dp(15), act().dp(11));
        return bubble;
    }

    /** 外层竖向容器：整行下方留 10dp。 */
    private LinearLayout wrapMsgRow(LinearLayout row) {
        LinearLayout wrapper = new LinearLayout(act());
        wrapper.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.setMargins(0, 0, 0, act().dp(10));
        wrapper.setLayoutParams(wlp);
        wrapper.addView(row);
        return wrapper;
    }

    /** 气泡上半部分：流式状态、思考/工具/记忆折叠区、记忆用量与模型条。 */
    private void addMsgSections(LinearLayout bubble, AsstMsg m, String tagBase,
                              boolean isUser, boolean live, LinearLayout headerInfoCard) {
        final boolean hasThinking = notBlank(m.thinking);
        final boolean hasTools = notBlank(m.toolLog);
        final boolean hasMemory = notBlank(m.memoryLog);
        final boolean hasMemUse = notBlank(m.memUse);

        if (live && !isUser) {
            TextView st = new TextView(act());
            st.setText(AssistantText.preparingStatus());
            st.setTextColor(act().col(R.color.muted));
            st.setTextSize(11);
            st.setPadding(act().dp(2), 0, 0, act().dp(4));
            st.setTag("liveStatus");
            bubble.addView(st);
            liveStatus = st;
        }

        if (!isUser && hasThinking) {
            act().addFoldedSection(bubble, tagBase + "think", AssistantText.thinkingSection(),
                    m.thinking, act().col(R.color.accentBright), 0x0F2F6BE6, true, false,
                    headerInfoCard);
            if (live) {
                liveThinking = bubble.findViewWithTag("sectionBody_" + tagBase + "think");
            }
        }
        if (!isUser && hasTools) {
            act().addFoldedSection(bubble, tagBase + "tools", toolSectionTitle(m.toolLog),
                    m.toolLog, act().col(R.color.searchAccent), 0x14E8791A, true, true);
            if (live) {
                liveTools = bubble.findViewWithTag("sectionBody_" + tagBase + "tools");
            }
        }
        if (!isUser && hasMemory) {
            act().addFoldedSection(bubble, tagBase + "mem", AssistantText.memorySection(),
                    m.memoryLog, act().col(R.color.muted), 0x0F8A8A8A, true, false);
            if (live) {
                liveMemory = bubble.findViewWithTag("sectionBody_" + tagBase + "mem");
            }
        }
        if (!isUser && hasMemUse) {
            TextView mu = new TextView(act());
            mu.setText(AssistantText.memUsed(m.memUse));
            mu.setTextColor(act().col(R.color.muted));
            mu.setTextSize(11);
            mu.setPadding(act().dp(4), act().dp(2), 0, act().dp(2));
            bubble.addView(mu);
        }

        boolean hasUpper = !isUser && (hasThinking || hasTools || hasMemory);
        if (hasUpper) {
            com.linyuan.app.ui.ReplyHeaderView.add(act(), act().dp(1), act().col(R.color.accent),
                    act().buildModelChip(modelNameOf(m)), bubble);
        }
    }

    /** 气泡正文：普通文本、长回复折叠、图片附件与文档折叠区。 */
    private void addMsgBody(LinearLayout bubble, AsstMsg m, String tagBase, boolean isUser, boolean live) {
        final String raw = m.text == null ? "" : m.text;

        TextView body = new TextView(act());
        body.setTextIsSelectable(!isUser);
        if (isUser) {
            addUserBody(bubble, body, raw);
        } else if (raw.isEmpty() && live) {
            addLivePlaceholder(bubble, body);
        } else if (raw.length() > LONG_REPLY_CHARS && !live) {
            addLongReply(bubble, raw);
        } else {
            addAiBody(bubble, body, raw);
        }
        if (live) {
            liveBody = body;
        }

        addInlineImages(bubble, m);

        if (notBlank(m.docBody)) {
            act().addFoldedSection(bubble, tagBase + "doc", AssistantText.docSection(),
                    m.docBody, act().col(R.color.accent), 0x0F2F6BE6, true, true);
        }
    }

    private void addUserBody(LinearLayout bubble, TextView body, String raw) {
            body.setText(raw);
            body.setTextColor(act().col(R.color.userBubbleText));
            body.setTextSize(15);
            body.setLineSpacing(0f, 1.18f);
            bubble.addView(body);
    }

    private void addLivePlaceholder(LinearLayout bubble, TextView body) {
            body.setText("…");
            body.setTextColor(act().col(R.color.muted));
            body.setTextSize(15);
            body.setTag("livePlaceholder");
            bubble.addView(body);
            liveBody = body;
    }

    private void addLongReply(LinearLayout bubble, String raw) {
            LinearLayout head = new LinearLayout(act());
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            final TextView toggle = new TextView(act());
            toggle.setText(AssistantText.longReplyHead(raw.length()));
            toggle.setTextColor(act().col(R.color.accent));
            toggle.setTextSize(12);
            toggle.setTypeface(null, Typeface.BOLD);
            head.addView(toggle);
            bubble.addView(head);

            TextView inner = new TextView(act());
            inner.setTextIsSelectable(true);
            inner.setText(MarkdownRenderer.render(raw,
                    act().col(R.color.aiBubbleText), act().col(R.color.muted),
                    act().col(R.color.accent), false));
            inner.setTextColor(act().col(R.color.aiBubbleText));
            inner.setTextSize(15);
            inner.setLineSpacing(0f, 1.18f);
            inner.setVisibility(View.GONE);
            ScrollView box = act().wrapLiveScroll(inner, 460);
            box.setVisibility(View.GONE);
            bubble.addView(box);
            toggle.setOnClickListener(v -> {
                boolean show = box.getVisibility() != View.VISIBLE;
                box.setVisibility(show ? View.VISIBLE : View.GONE);
                toggle.setText(AssistantText.longReplyHead(raw.length(), show));
            });
    }

    private void addAiBody(LinearLayout bubble, TextView body, String raw) {
            body.setText(MarkdownRenderer.render(raw,
                    act().col(R.color.aiBubbleText), act().col(R.color.muted),
                    act().col(R.color.accent), false));
            body.setTextColor(act().col(R.color.aiBubbleText));
            body.setTextSize(15);
            body.setLineSpacing(0f, 1.18f);
            bubble.addView(body);
    }

    private void addInlineImages(LinearLayout bubble, AsstMsg m) {
        if (m.imgPaths != null && !m.imgPaths.isEmpty()) {
            for (String p : m.imgPaths) {
                final String path = p;
                java.io.File f = new java.io.File(path);
                if (!f.exists()) {
                    continue;
                }
                android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeFile(path);
                if (bm == null) {
                    continue;
                }
                android.widget.ImageView iv = new android.widget.ImageView(act());
                iv.setImageBitmap(bm);
                iv.setAdjustViewBounds(true);
                iv.setScaleType(android.widget.ImageView.ScaleType.FIT_START);
                LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                ip.topMargin = act().dp(6);
                iv.setLayoutParams(ip);
                iv.setOnClickListener(v -> act().showFullscreenImage(path));
                bubble.addView(iv);
            }
        }
    }

    /** 气泡底部：用户消息时间、AI 消息的时间/token 信息卡。 */
    private void addMsgFooter(LinearLayout bubble, AsstMsg m, boolean isUser, boolean live,
                              boolean hasThinking, String timeText) {
        LinearLayout infoRow = new LinearLayout(act());
        infoRow.setOrientation(LinearLayout.HORIZONTAL);
        infoRow.setGravity(Gravity.CENTER_VERTICAL);
        infoRow.setPadding(act().dp(6), act().dp(4), act().dp(6), 0);
        if (isUser) {
            TextView time = new TextView(act());
            time.setText(timeText);
            time.setTextColor(act().fade(act().col(R.color.userBubbleText), 0xB3));
            time.setTextSize(11);
            infoRow.addView(time);
        } else if (!hasThinking && !live) {
            infoRow.addView(act().buildInfoCard(timeText, tokenTextOf(m)));
        }
        if (infoRow.getChildCount() > 0) {
            bubble.addView(infoRow);
        }
    }

    private String toolSectionTitle(String toolLog) {
        return com.linyuan.app.core.ToolCallSummary.title(toolLog);
    }

    private void makeToolLogClickable(View bubble, String tag) {
        View body = bubble.findViewWithTag("sectionBody_" + tag);
        if (!(body instanceof TextView)) {
            return;
        }
        TextView tv = (TextView) body;
        CharSequence cs = act().buildColoredToolLog(tv.getText() == null ? "" : tv.getText().toString());
        tv.setText(cs);
        tv.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
        tv.setClickable(true);
        tv.setFocusable(true);
    }

    private String timeTextOf(AsstMsg m) {
        if (m.createdAt > 0) {
            return nowTimeText(m.createdAt);
        }
        return nowTimeText();
    }

    private String modelNameOf(AsstMsg m) {
        return notBlank(m.model) ? m.model : effectiveModelName();
    }

    private static boolean notBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }

    private String tokenTextOf(AsstMsg m) {
        if (m.totalTokens > 0) {
            return m.totalTokens + " tok";
        }
        return act().estimateTokens(m.text == null ? "" : m.text) + " tok";
    }

    private String nowTimeText() {
        return nowTimeText(System.currentTimeMillis());
    }

    private String nowTimeText(long millis) {
        return com.linyuan.app.core.RelativeTime.clock(millis);
    }

    private String effectiveModelName() {
        return notBlank(host.model()) ? host.model() : AssistantText.unsetModel();
    }

    /** 流式状态行：优先显示阶段文案，其次按已有正文/思考降级，最后是"准备中"；超过 1 秒带秒数。 */
    @android.annotation.SuppressLint("SetTextI18n")
    void paintLiveStatus(AsstMsg streaming, String phase, long streamStartMs) {
        TextView v = liveStatus;
        if (v == null) {
            return;
        }
        AsstMsg am = streaming;
        String s;
        if (phase != null) {
            s = phase;
        } else if (am != null && notBlank(am.text)) {
            s = AssistantText.generating(am.text.length());
        } else if (am != null && notBlank(am.thinking)) {
            s = AssistantText.thinkingNow();
        } else {
            s = AssistantText.preparingNow();
        }
        long sec = streamStartMs <= 0 ? 0
                : (System.currentTimeMillis() - streamStartMs) / 1000;
        if (sec > 0) {
            s += " · " + sec + "s";
        }
        v.setText(AssistantText.statusPrefix() + s);
    }
}