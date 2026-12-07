package com.linyuan.app.data;

import java.util.List;

/**
 * V3-033：主对话消息与手机感知数据的门面切片。
 *
 * <p>AppDatabase 仍是唯一入口，这些公开方法通过本接口的默认实现继承进来，
 * 调用点与签名不变；实现只转给对应 Store。
 */
interface MessageStoreFacade extends DbModelTypesGm {

    MessageStore messageStore();

    PhoneStore phoneStore();

    default List<MessageItem> listRecentMessagesSince(long sinceId, int limit) {
        return messageStore().listRecentMessagesSince(sinceId, limit);
    }
    default long insertMessage(String role, String content, String audioPath, String model,
                              int totalTokens, long conversationId) {
        return messageStore().insertMessage(role, content, audioPath, model, totalTokens, conversationId);
    }
    default long insertMessage(String role, String content, String audioPath, String model,
                              int totalTokens, long conversationId, boolean asst) {
        return messageStore().insertMessage(role, content, audioPath, model, totalTokens, conversationId, asst);
    }
    default void updateAudioPath(long id, String path) { messageStore().updateAudioPath(id, path); }
    default void updateMessageContent(long id, String content) {
        messageStore().updateMessageContent(id, content);
    }
    default List<MessageItem> listMessages(int limit) { return messageStore().listMessages(limit); }
    default List<MessageItem> listRecentMessages(int limit) {
        return messageStore().listRecentMessages(limit);
    }
    default long getMaxMessageId() { return messageStore().getMaxMessageId(); }
    default String getMessageRole(long id) { return messageStore().getMessageRole(id); }
    default List<MessageItem> listMessagesInConversation(long conversationId) {
        return messageStore().listMessagesInConversation(conversationId);
    }
    default List<MessageItem> listMessagesInConversation(long conversationId, boolean assistant) {
        return messageStore().listMessagesInConversation(conversationId, assistant);
    }
    default List<MessageItem> listRecentMessagesInConversation(long conversationId, int limit) {
        return messageStore().listRecentMessagesInConversation(conversationId, limit);
    }
    default List<MessageItem> listMessagesInConversationBefore(long conversationId, long beforeId, int limit) {
        return messageStore().listMessagesInConversationBefore(conversationId, beforeId, limit);
    }
    default int countMessagesInConversationBefore(long conversationId, long beforeId) {
        return messageStore().countMessagesInConversationBefore(conversationId, beforeId);
    }
    default long lastUserMessageIdInConversation(long conversationId) {
        return messageStore().lastUserMessageIdInConversation(conversationId);
    }
    default List<ConversationSummary> listConversations() { return messageStore().listConversations(); }
    default List<MessageItem> listUnprocessedMessages(long conversationId, int limit) {
        return messageStore().listUnprocessedMessages(conversationId, limit);
    }
    default void markMessagesProcessed(List<Long> ids) { messageStore().markMessagesProcessed(ids); }
    default boolean isLatestMessageProcessed(long conversationId) {
        return messageStore().isLatestMessageProcessed(conversationId);
    }
    default List<Long> conversationsWithUnprocessed() {
        return messageStore().conversationsWithUnprocessed();
    }
    default void deleteConversation(long conversationId) { messageStore().deleteConversation(conversationId); }
    default List<ConversationSummary> listAssistantConversations() {
        return messageStore().listAssistantConversations();
    }
    default long getFreshAssistantConversationId() {
        return messageStore().getFreshAssistantConversationId();
    }
    default void deleteAssistantConversation(long conversationId) {
        messageStore().deleteAssistantConversation(conversationId);
    }
    default void deleteMessagesInConversationFrom(long conversationId, long fromId) {
        messageStore().deleteMessagesInConversationFrom(conversationId, fromId);
    }
    default void deleteMessagesInConversationFrom(long conversationId, long fromId, boolean assistant) {
        messageStore().deleteMessagesInConversationFrom(conversationId, fromId, assistant);
    }
    default void updateConversationNote(long conversationId, String note) {
        messageStore().updateConversationNote(conversationId, note);
    }
    default void updateConversationNote(long conversationId, String note, boolean assistant) {
        messageStore().updateConversationNote(conversationId, note, assistant);
    }
    default long getFreshConversationId() { return messageStore().getFreshConversationId(); }
    default int backfillConversationIds(List<long[]> ranges) {
        return messageStore().backfillConversationIds(ranges);
    }
    default int countMessagesWithoutConversation() {
        return messageStore().countMessagesWithoutConversation();
    }
    default List<MessageItem> searchMessages(String query, int limit) {
        return messageStore().searchMessages(query, limit);
    }
    default List<MessageItem> searchMessages(String query, int limit, boolean includeAssistantSide) {
        return messageStore().searchMessages(query, limit, includeAssistantSide);
    }
    default void insertPhoneEvent(long ts, String app, String kind, String detail) {
        phoneStore().insertPhoneEvent(ts, app, kind, detail);
    }
    default void prunePhoneEvents(int keep) { phoneStore().prunePhoneEvents(keep); }
    default List<PhoneEvent> listRecentPhoneEvents(int limit) {
        return phoneStore().listRecentPhoneEvents(limit);
    }
    default int[] countPhoneEventsToday() { return phoneStore().countPhoneEventsToday(); }
    default void clearPhoneEvents() { phoneStore().clearPhoneEvents(); }
    default int countPhoneEvents() { return phoneStore().countPhoneEvents(); }
    default void upsertPhoneBucket(long bucketTs, String app, long fgMs, long sw, long cl, long sc) {
        phoneStore().upsertPhoneBucket(bucketTs, app, fgMs, sw, cl, sc);
    }
    default void insertPhoneSnapshot(long bucketTs, int battery, int charging, String foreground,
                                    Double lat, Double lon, String place) {
        phoneStore().insertPhoneSnapshot(bucketTs, battery, charging, foreground, lat, lon, place);
    }
    default String latestPhonePlace() { return phoneStore().latestPhonePlace(); }
    default double[] latestPhoneCoords() { return phoneStore().latestPhoneCoords(); }
    default List<PhoneBucketCell> listPhoneBuckets(long fromTs, long toTs, int limit) {
        return phoneStore().listPhoneBuckets(fromTs, toTs, limit);
    }
    default List<PhoneBucketCell> aggregatePhoneBuckets(long fromTs, long toTs, long chunkMs,
                                                       String appFilter, int limit) {
        return phoneStore().aggregatePhoneBuckets(fromTs, toTs, chunkMs, appFilter, limit);
    }
    default List<PhoneAppTotal> phoneAppTotals(long fromTs, long toTs, String appFilter) {
        return phoneStore().phoneAppTotals(fromTs, toTs, appFilter);
    }
    default List<PhoneSnapshot> listPhoneSnapshots(long fromTs, long toTs, int limit) {
        return phoneStore().listPhoneSnapshots(fromTs, toTs, limit);
    }
    default void insertPhoneCall(long ts, String name, String number, int type, long dur) {
        phoneStore().insertPhoneCall(ts, name, number, type, dur);
    }
    default List<PhoneCall> listPhoneCalls(long fromTs, int limit) {
        return phoneStore().listPhoneCalls(fromTs, limit);
    }
    default void rollupAndPrunePhone(long bucketsKeepMs, long daysKeepMs, long callsKeepMs,
                                    long notifKeepMs, int keepEvents, int notifMaxRows) {
        phoneStore().rollupAndPrunePhone(bucketsKeepMs, daysKeepMs, callsKeepMs,
                notifKeepMs, keepEvents, notifMaxRows);
    }
    default int countPhoneAwarenessRows() { return phoneStore().countPhoneAwarenessRows(); }
    default void clearPhoneAwareness() { phoneStore().clearPhoneAwareness(); }
    default void insertPhoneNotification(long ts, String app, String title, String text,
                                        String category, boolean ongoing) {
        phoneStore().insertPhoneNotification(ts, app, title, text, category, ongoing);
    }
    default List<PhoneNotification> listPhoneNotifications(long fromTs, int limit) {
        return phoneStore().listPhoneNotifications(fromTs, limit);
    }
    default void prunePhoneNotifications(int keep) { phoneStore().prunePhoneNotifications(keep); }
}