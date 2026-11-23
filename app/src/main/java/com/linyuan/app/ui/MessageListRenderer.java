package com.linyuan.app.ui;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;

import java.io.File;
import java.util.List;

/**
 * 主对话列表的整屏重绘：第 344 轮从 MainActivity 原样搬出的渲染集群。
 *
 * <p>搬出来的是一条完整的「渲染链」：分页状态（{@code chatRenderOldestId} / {@code chatRenderLimit}）、
 * 记忆缓存、空对话提示、展开更早按钮、单条消息气泡的外壳/附件/思考/工具/记忆/正文/底栏，以及四个
 * 已经独立的视图类的 Host 适配器。Activity 只保留容器、数据库、设置与少量绘制原语，通过 Host 注入。
 *
 * <p>行为与搬家前逐字一致：分页只在「本会话为空但库里有无会话消息」时回填一次；`absorbedIds` 的消息
 * 不再单独成气泡；渲染后清缓存并按 {@code keepScrollOnNextRender} 决定是否滚底。
 */
public final class MessageListRenderer {

    public interface Host {
        Activity activity();
        int dp(int value);
        int col(int colorRes);
        int fade(int color, int alpha);
        AppDatabase db();
        AppSettings settings();
        long conversationId();
        LinearLayout callMessagesContainer();
        LinearLayout messagesContainer();
        boolean isUserListInView();
        void scrollToMessage(long id);
        /** 滚到底：Activity 侧固定用主聊天区的 callScroll。 */
        void scrollToBottom();
        void showEditAndResendDialog(AppDatabase.MessageItem item);
        void addDshTaskCard(LinearLayout container, AppDatabase.MessageItem item);
        int estimateTokens(String text);
        String formatMessageTime(long millis);
        String formatDur(long ms);
        LinearLayout buildInfoCard(String timeText, String tokenText);
        TextView buildModelChip(String modelName);
        void addFoldedSection(LinearLayout parent, String tag, String title, String bodyText,
                              int accentColor, int bgColor, boolean startCollapsed, boolean mono,
                              View titleRowTail);
        CharSequence buildColoredToolLog(String toolLog);
        ScrollView wrapLiveScroll(View body, int maxHeightDp);
        android.graphics.Bitmap decodeScaled(String path, int maxSide);
        void showFullscreenImages(long currentMsgId, String currentPath);
        boolean useShrinkWrapBubble();
        int bubbleMaxWidthPx();
        void addPlayControls(LinearLayout actionRow, LinearLayout progressHost,
                             AppDatabase.MessageItem item, boolean showModelChip);
        /** 清掉一次性标记并跑会话回填（原 reloadRenderMessages 里的两行）。 */
        void repairConversationBackfill();
    }

    private static final int CHAT_PAGE_SIZE = 40;

    private final Host host;

    private long chatRenderOldestId = 0L;

    private int chatRenderLimit = CHAT_PAGE_SIZE;

    private long lastUserMsgIdForEdit = -1L;

    private java.util.Map<Long, AppDatabase.MemoryItem> renderMemoryCache;

    private boolean keepScrollOnNextRender = false;

    public MessageListRenderer(Host host) {
        this.host = host;
    }

    /** 外部（如跳转某条消息）要求下一次重绘不滚到底。 */
    public void setKeepScrollOnNextRender(boolean value) {
        keepScrollOnNextRender = value;
    }

    public void appendMessageBubble(long id) {
        try {
            if (host.callMessagesContainer() == null || !host.isUserListInView()) {
                renderAllMessages();
                host.scrollToMessage(id);
                return;
            }
            AppDatabase.MessageItem item = null;
            for (AppDatabase.MessageItem m : host.db().listMessagesInConversation(host.conversationId())) {
                if (m.id == id) { item = m; break; }
            }
            if (item == null) {
                renderAllMessages();
                return;
            }
            addMessageView(host.callMessagesContainer(), item);
            host.scrollToMessage(id);
        } catch (Throwable t) {
            renderAllMessages();
            host.scrollToMessage(id);
        }
    }

    public void renderAllMessages() {
        List<AppDatabase.MessageItem> items = reloadRenderMessages();

        final int olderCount = chatRenderOldestId > 0
                ? host.db().countMessagesInConversationBefore(host.conversationId(), chatRenderOldestId) : 0;
        host.callMessagesContainer().removeAllViews();
        host.messagesContainer().removeAllViews();

        if (olderCount > 0) {
            addExpandOlderButton(olderCount);
        }

        refreshRenderMemoryCache(items);

        lastUserMsgIdForEdit = host.db().lastUserMessageIdInConversation(host.conversationId());

        if (items.isEmpty()) addEmptyConversationHint();

        renderMessageItems(items);
        renderMemoryCache = null;

        if (!keepScrollOnNextRender) {
            host.scrollToBottom();
        }
        keepScrollOnNextRender = false;
    }

    private List<AppDatabase.MessageItem> reloadRenderMessages() {
        chatRenderOldestId = 0L;
        List<AppDatabase.MessageItem> items =
                host.db().listMessagesInConversationBefore(host.conversationId(), 0, chatRenderLimit);

        if (items.isEmpty() && host.db().countMessagesWithoutConversation() > 0) {
            host.repairConversationBackfill();
            items = host.db().listMessagesInConversationBefore(host.conversationId(), 0, chatRenderLimit);
        }
        if (!items.isEmpty()) chatRenderOldestId = items.get(0).id;
        return items;
    }

    private void refreshRenderMemoryCache(List<AppDatabase.MessageItem> items) {
        try {
            java.util.Set<Long> memIds = com.linyuan.app.core.MessageRenderPlan.collectMemoryIds(items);
            renderMemoryCache = memIds.isEmpty() ? null : host.db().getMemoriesByIds(memIds);
        } catch (Exception e) {
            renderMemoryCache = null;
        }
    }

    private void addEmptyConversationHint() {
        TextView emptyHint = new TextView(host.activity());
        emptyHint.setText(MessageListText.newChat());
        emptyHint.setTextColor(host.col(R.color.faint));
        emptyHint.setTextSize(14);
        emptyHint.setGravity(android.view.Gravity.CENTER);
        emptyHint.setPadding(0, host.dp(80), 0, 0);
        host.callMessagesContainer().addView(emptyHint);
    }

    private void renderMessageItems(List<AppDatabase.MessageItem> items) {
        com.linyuan.app.core.MessageRenderPlan.BackfillPlan backfill =
                com.linyuan.app.core.MessageRenderPlan.planBackfill(items);
        for (AppDatabase.MessageItem item : items) {
            if (backfill.absorbedIds.contains(item.id)) continue;

            addMessageView(host.callMessagesContainer(), item, backfill.bodyOfBubble.get(item.id));
        }
    }

    private void addExpandOlderButton(final int olderCount) {
        Button expand = new Button(host.activity());
        expand.setText(MessageListText.expandEarlier(olderCount));
        expand.setTextSize(12);
        expand.setAllCaps(false);
        expand.setTextColor(host.col(R.color.accent));
        expand.setBackgroundResource(R.drawable.btn_ghost);
        expand.setMinWidth(0);
        expand.setMinimumWidth(0);
        expand.setMinHeight(0);
        expand.setMinimumHeight(0);
        expand.setPadding(host.dp(14), host.dp(8), host.dp(14), host.dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.setMargins(0, host.dp(6), 0, host.dp(10));
        expand.setLayoutParams(lp);
        expand.setOnClickListener(v -> {

            final long anchorId = chatRenderOldestId;
            chatRenderLimit += CHAT_PAGE_SIZE;
            keepScrollOnNextRender = true;
            renderAllMessages();
            if (anchorId > 0) host.scrollToMessage(anchorId);
        });
        host.callMessagesContainer().addView(expand);
    }

    private static boolean isBackfillMessage(AppDatabase.MessageItem it) {
        return com.linyuan.app.core.MessageRenderPlan.isBackfillMessage(it);
    }

    private static String backfillBodyOf(AppDatabase.MessageItem it) {
        return com.linyuan.app.core.MessageRenderPlan.backfillBodyOf(it);
    }

    private void addMessageView(LinearLayout container, AppDatabase.MessageItem item) {
        addMessageView(container, item, null);
    }

    private void addMessageView(LinearLayout container, AppDatabase.MessageItem item, String backfillText) {
        if (item.kind == AppDatabase.MSG_KIND_DSH_TASK) {
            host.addDshTaskCard(container, item);
            return;
        }
        final MessageBubble shell = createMessageBubble(container, item);
        final com.linyuan.app.core.MessageContentParts parts =
                com.linyuan.app.core.MessageContentParts.parse(item.content);

        final boolean realTokens = !shell.isUser && item.totalTokens > 0;
        final String tokenText = realTokens
                ? item.totalTokens + " tok"
                : host.estimateTokens(parts.content) + " tok";
        final boolean hasThinkingSection = !parts.thinkingContent.isEmpty() && host.settings().enableThinking;
        final LinearLayout headerInfoCard = (!shell.isUser && hasThinkingSection)
                ? host.buildInfoCard(host.formatMessageTime(item.createdAt), tokenText) : null;

        final boolean hasUpperSection = addMessageSections(shell, item, parts, backfillText, headerInfoCard);
        addMessageBodyAndFooter(shell, item, parts, tokenText, headerInfoCard != null, hasUpperSection);
    }

    /** 一条消息的外壳：wrapper 承载气泡上方的图片附件，bubble 是气泡本体。 */
    private static final class MessageBubble {
        final LinearLayout wrapper;
        final LinearLayout bubble;
        final boolean isUser;

        MessageBubble(LinearLayout wrapper, LinearLayout bubble, boolean isUser) {
            this.wrapper = wrapper;
            this.bubble = bubble;
            this.isUser = isUser;
        }
    }

    private MessageBubble createMessageBubble(LinearLayout container, AppDatabase.MessageItem item) {
        LinearLayout wrapper = new LinearLayout(host.activity());
        wrapper.setTag("msg_" + item.id);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams wrapperParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wrapperParams.setMargins(0, 0, 0, host.dp(10));
        wrapper.setLayoutParams(wrapperParams);

        LinearLayout row = new LinearLayout(host.activity());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        boolean isUser = "user".equals(item.role);
        row.setGravity(isUser ? Gravity.END : Gravity.START);
        wrapper.addView(row);

        LinearLayout bubble;
        if (host.useShrinkWrapBubble()) {
            MaxWidthLinearLayout mw = new MaxWidthLinearLayout(host.activity());
            mw.setMaxWidthPx(host.bubbleMaxWidthPx());
            mw.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            bubble = mw;
        } else {
            bubble = new LinearLayout(host.activity());
            bubble.setLayoutParams(new LinearLayout.LayoutParams(
                    host.bubbleMaxWidthPx(), ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        bubble.setOrientation(LinearLayout.VERTICAL);
        bubble.setBackgroundResource(isUser ? R.drawable.bubble_user : R.drawable.bubble_ai);
        bubble.setElevation(host.dp(1));
        bubble.setPadding(host.dp(15), host.dp(11), host.dp(15), host.dp(11));

        if (isUser && item.id == lastUserMsgIdForEdit) {
            bubble.setOnClickListener(v -> host.showEditAndResendDialog(item));
        }
        row.addView(bubble);
        container.addView(wrapper);
        return new MessageBubble(wrapper, bubble, isUser);
    }

    /** 图片/文档附件与思考、工具、记忆折叠区。返回气泡正文上方是否已有内容。 */
    private boolean addMessageSections(MessageBubble shell, AppDatabase.MessageItem item,
                                       com.linyuan.app.core.MessageContentParts parts,
                                       String backfillText, LinearLayout headerInfoCard) {
        final boolean isUser = shell.isUser;
        final LinearLayout bubble = shell.bubble;
        String toolLog = parts.toolLog;
        String imagePath = parts.imagePath;
        String docName = parts.docName;
        String docBody = parts.docBody;
        String genImgModel = parts.genImgModel;

        if (imagePath != null) {
            android.util.Log.i("VC_IMG", "parsed imagePath=" + imagePath + " exists=" + new File(imagePath).exists() + " content=[" + item.content.replace("\n", "\\n") + "]");
        }

        java.util.List<String> imgPaths = new java.util.ArrayList<>();
        for (String pp : parts.imgPaths) {
            if (new File(pp).exists()) imgPaths.add(pp);
        }

        final boolean isImageGenMsg = !isUser && !imgPaths.isEmpty();

        toolLog = cleanMessageToolLog(toolLog);

        addMessageAttachments(shell, item, isUser, imagePath, docName, docBody, isImageGenMsg);
        final boolean hasThinkingSection =
                addThinkingAndToolSections(shell, item, parts, toolLog, headerInfoCard);
        if (isImageGenMsg) {
            addImageGenSection(bubble, item, imgPaths, genImgModel);
        }
        boolean hasMemoryReceipt = addMessageMemorySections(shell, item, isUser, backfillText);

        return hasThinkingSection || !toolLog.isEmpty() || hasMemoryReceipt;
    }

    private String cleanMessageToolLog(String toolLog) {
        if (!toolLog.isEmpty()) {
            StringBuilder cleanLog = new StringBuilder();
            for (String ln : toolLog.split("\n", -1)) {
                String t = ln.trim();
                if (t.startsWith("@@IMG:") || t.startsWith("@@IMGMODEL:")) continue;
                if (cleanLog.length() > 0) cleanLog.append("\n");
                cleanLog.append(ln);
            }
            toolLog = cleanLog.toString().trim();
        }
        return toolLog;
    }

    private void addMessageAttachments(MessageBubble shell, AppDatabase.MessageItem item,
                                       boolean isUser, String imagePath, String docName,
                                       String docBody, boolean isImageGenMsg) {
        final LinearLayout bubble = shell.bubble;
        if (imagePath != null && new File(imagePath).exists() && !isImageGenMsg) {
            MessageMediaViews.addImageAttachment(mediaViewsHost(), shell.wrapper, isUser, item.id, imagePath);
        }

        if (docName != null) {
            MessageMediaViews.addDocAttachment(mediaViewsHost(), bubble, docName, docBody);
        }
    }

    private boolean addThinkingAndToolSections(MessageBubble shell, AppDatabase.MessageItem item,
                                               com.linyuan.app.core.MessageContentParts parts,
                                               String toolLog, LinearLayout headerInfoCard) {
        final LinearLayout bubble = shell.bubble;
        final boolean hasThinkingSection = !parts.thinkingContent.isEmpty() && host.settings().enableThinking;

        if (hasThinkingSection) {
            MessageSectionsView.addThinking(messageSectionsHost(), bubble, item.id, parts.thinkingContent, headerInfoCard);
        }
        if (!toolLog.isEmpty()) {
            MessageSectionsView.addToolLog(messageSectionsHost(), bubble, item.id, toolLog);
        }
        return hasThinkingSection;
    }

    private boolean addMessageMemorySections(MessageBubble shell, AppDatabase.MessageItem item,
                                             boolean isUser, String backfillText) {
        final LinearLayout bubble = shell.bubble;
        boolean selfBackfill = isBackfillMessage(item);
        String memStoreBody = null;
        if (!isUser) {
            if (backfillText != null && !backfillText.isEmpty()) memStoreBody = backfillText;
            else if (selfBackfill) memStoreBody = backfillBodyOf(item);
        }
        if (memStoreBody != null && !memStoreBody.isEmpty()) {
            MessageSectionsView.addMemoryStore(messageSectionsHost(), bubble, item.id, memStoreBody);
        }

        boolean hasMemoryReceipt = false;
        if (!isUser) {
            hasMemoryReceipt = MessageSectionsView.addMemoryReceipt(
                    messageSectionsHost(), bubble, item.id, item.content);
        }
        return hasMemoryReceipt;
    }

    /** 正文与底部信息行/操作行。 */
    private void addMessageBodyAndFooter(MessageBubble shell, AppDatabase.MessageItem item,
                                         com.linyuan.app.core.MessageContentParts parts,
                                         String tokenText, boolean hasHeaderInfo, boolean hasUpperSection) {
        final boolean isUser = shell.isUser;
        final String displayContent = parts.content;
        final boolean selfBackfill = isBackfillMessage(item);
        final String modelNameFinal = (item.model == null || item.model.trim().isEmpty())
                ? com.linyuan.app.core.ModelLabel.unknownModel() : item.model.trim();

        final int REPLY_FOLD_CHARS = 1500;

        boolean longReply = !isUser && displayContent != null
                && displayContent.length() > REPLY_FOLD_CHARS;

        MessageBodyView.add(messageBodyHost(), shell.bubble, item.id, isUser, selfBackfill,
                hasUpperSection, longReply, displayContent, modelNameFinal);

        long durMs = com.linyuan.app.core.DurationMarker.durationMs(item.content);

        final AppDatabase.MessageItem footerItem = item;
        MessageFooterView.add(messageFooterHost(), shell.bubble, isUser, hasHeaderInfo,
                selfBackfill, !item.content.trim().isEmpty(), longReply, hasUpperSection,
                host.formatMessageTime(item.createdAt), tokenText,
                durMs > 0 ? host.formatDur(durMs) : null,
                (actionRow, progressHost, showChip) ->
                        host.addPlayControls(actionRow, progressHost, footerItem, showChip));
    }

    private MessageFooterView.Host messageFooterHost() {
        return new MessageFooterView.Host() {
            @Override public Activity activity() { return host.activity(); }

            @Override public int dp(int value) { return host.dp(value); }

            @Override public int col(int colorRes) { return host.col(colorRes); }

            @Override public int fade(int color, int alpha) { return host.fade(color, alpha); }

            @Override public LinearLayout buildInfoCard(String timeText, String tokenText) {
                return host.buildInfoCard(timeText, tokenText);
            }
        };
    }

    private MessageBodyView.Host messageBodyHost() {
        return new MessageBodyView.Host() {
            @Override public Activity activity() { return host.activity(); }

            @Override public int dp(int value) { return host.dp(value); }

            @Override public int col(int colorRes) { return host.col(colorRes); }

            @Override public int fade(int color, int alpha) { return host.fade(color, alpha); }

            @Override public TextView buildModelChip(String modelName) {
                return host.buildModelChip(modelName);
            }

            @Override public ScrollView wrapLiveScroll(View body, int maxHeightDp) {
                return host.wrapLiveScroll(body, maxHeightDp);
            }
        };
    }

    private MessageSectionsView.Host messageSectionsHost() {
        return new MessageSectionsView.Host() {
            @Override public Activity activity() { return host.activity(); }

            @Override public int dp(int value) { return host.dp(value); }

            @Override public int col(int colorRes) { return host.col(colorRes); }

            @Override public void addFoldedSection(LinearLayout parent, String tag, String title,
                                                   String bodyText, int accentColor, int bgColor,
                                                   boolean startCollapsed, boolean mono, View titleRowTail) {
                host.addFoldedSection(parent, tag, title, bodyText,
                        accentColor, bgColor, startCollapsed, mono, titleRowTail);
            }

            @Override public CharSequence buildColoredToolLog(String toolLog) {
                return host.buildColoredToolLog(toolLog);
            }

            @Override public AppDatabase.MemoryItem memoryById(long id) {
                AppDatabase.MemoryItem mi = renderMemoryCache != null ? renderMemoryCache.get(id) : null;
                return mi != null ? mi : host.db().getMemory(id);
            }
        };
    }

    private MessageMediaViews.Host mediaViewsHost() {
        return new MessageMediaViews.Host() {
            @Override public Activity activity() { return host.activity(); }

            @Override public int dp(int value) { return host.dp(value); }

            @Override public int col(int colorRes) { return host.col(colorRes); }

            @Override public android.graphics.Bitmap decodeScaled(String path, int maxSide) {
                return host.decodeScaled(path, maxSide);
            }

            @Override public void showFullscreenImages(long msgId, String path) {
                host.showFullscreenImages(msgId, path);
            }

            @Override public void scrollToMessage(long msgId) {
                host.scrollToMessage(msgId);
            }
        };
    }

    private void addImageGenSection(LinearLayout parent, AppDatabase.MessageItem item,
                                    java.util.List<String> paths, String genModel) {
        ImageGenSectionView.add(new ImageGenSectionView.Host() {
            @Override public Activity activity() { return host.activity(); }

            @Override public int dp(int value) { return host.dp(value); }

            @Override public int col(int colorRes) { return host.col(colorRes); }

            @Override public int screenContentWidthPx() {
                return MessageListRenderer.this.screenContentWidthPx();
            }

            @Override public android.graphics.Bitmap decodeScaled(String path, int maxSide) {
                return host.decodeScaled(path, maxSide);
            }

            @Override public TextView buildModelChip(String modelName) {
                return host.buildModelChip(modelName);
            }

            @Override public void showFullscreenImages(long msgId, String path) {
                host.showFullscreenImages(msgId, path);
            }

            @Override public void scrollToMessage(long msgId) {
                host.scrollToMessage(msgId);
            }
        }, parent, item.id, paths, genModel);
    }

    private int screenContentWidthPx() {
        try {
            View c = host.callMessagesContainer() != null ? host.callMessagesContainer() : host.messagesContainer();
            if (c != null && c.getWidth() > 0) return c.getWidth();
        } catch (Throwable ignored) { }
        return host.activity().getResources().getDisplayMetrics().widthPixels;
    }
}