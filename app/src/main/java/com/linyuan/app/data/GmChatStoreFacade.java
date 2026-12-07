package com.linyuan.app.data;

import java.util.List;

/**
 * V3-033：群聊域（房间/成员/消息/资料池）的门面切片。
 *
 * <p>AppDatabase 仍是唯一入口，这些公开方法通过本接口的默认实现继承进来，
 * 调用点与签名不变；实现只转给对应 Store。
 */
interface GmChatStoreFacade extends DbModelTypesGm {

    GmRoomStore gmRoomStore();

    GmMemberStore gmMemberStore();

    GmMessageStore gmMessageStore();

    GmPoolStore gmPoolStore();

    default GmAgentMemory getGmAgentMemory(long roomId, long memberId) {
        return gmPoolStore().getGmAgentMemory(roomId, memberId);
    }
    default boolean setGmAgentMemory(long roomId, long memberId, String content, boolean dropRaw) {
        return gmPoolStore().setGmAgentMemory(roomId, memberId, content, dropRaw);
    }
    default long insertGmPoolItem(long roomId, String owner, String sourceTag, String content) {
        return gmPoolStore().insertGmPoolItem(roomId, owner, sourceTag, content);
    }
    default long[] poolStats(long roomId) {
        return gmPoolStore().poolStats(roomId);
    }
    default List<GmPoolItem> searchGmPool(long roomId, String keyword, int limit) {
        return gmPoolStore().searchGmPool(roomId, keyword, limit);
    }
    default String fetchGmPoolContent(long roomId, long id, int offsetChars, int maxChars) {
        return gmPoolStore().fetchGmPoolContent(roomId, id, offsetChars, maxChars);
    }
    default long gmPoolContentLen(long roomId, long id) {
        return gmPoolStore().gmPoolContentLen(roomId, id);
    }
    default long insertGmRoom(String title, int contextLimit, int maxTotalMsgs, int speakIntervalSec) {
        return gmRoomStore().insertGmRoom(title, contextLimit, maxTotalMsgs, speakIntervalSec);
    }
    default long insertGmRoom(String title, int contextLimit, int maxTotalMsgs, int speakIntervalSec, String globalPrompt) {
        return gmRoomStore().insertGmRoom(title, contextLimit, maxTotalMsgs, speakIntervalSec, globalPrompt);
    }
    default void setGmRoomGlobalPrompt(long roomId, String globalPrompt) {
        gmRoomStore().setGmRoomGlobalPrompt(roomId, globalPrompt);
    }
    default GmRoom getGmRoom(long roomId) {
        return gmRoomStore().getGmRoom(roomId);
    }
    default void setGmRoomGoalMode(long roomId, boolean on, String goalText) {
        gmRoomStore().setGmRoomGoalMode(roomId, on, goalText);
    }
    default void setGmRoomExportState(long roomId, String state, String note) {
        gmRoomStore().setGmRoomExportState(roomId, state, note);
    }
    default List<GmRoom> listGmRooms() {
        return gmRoomStore().listGmRooms();
    }
    default void updateGmRoomSettings(long roomId, int contextLimit, int maxTotalMsgs, int speakIntervalSec) {
        gmRoomStore().updateGmRoomSettings(roomId, contextLimit, maxTotalMsgs, speakIntervalSec);
    }
    default void updateGmRoomSettings(long roomId, int contextLimit, int maxTotalMsgs, int speakIntervalSec, int maxOutputTokens) {
        gmRoomStore().updateGmRoomSettings(roomId, contextLimit, maxTotalMsgs, speakIntervalSec, maxOutputTokens);
    }
    default void setGmRoomNoInterval(long roomId, boolean on) {
        gmRoomStore().setGmRoomNoInterval(roomId, on);
    }
    default void setGmRoomIntervalRange(long roomId, int minSec, int maxSec) {
        gmRoomStore().setGmRoomIntervalRange(roomId, minSec, maxSec);
    }
    default void setGmRoomBlockedUntil(long roomId, long until) {
        gmRoomStore().setGmRoomBlockedUntil(roomId, until);
    }
    default void setGmRoomLangMode(long roomId, int mode) {
        gmRoomStore().setGmRoomLangMode(roomId, mode);
    }
    default void setGmRoomTitle(long roomId, String title) {
        gmRoomStore().setGmRoomTitle(roomId, title);
    }
    default void setGmRoomStarted(long roomId, boolean started) {
        gmRoomStore().setGmRoomStarted(roomId, started);
    }
    default void setGmRoomProgress(long roomId, int round, long memberId) {
        gmRoomStore().setGmRoomProgress(roomId, round, memberId);
    }
    default void clearGmRoomProgress(long roomId) {
        gmRoomStore().clearGmRoomProgress(roomId);
    }
    default int syncGmMembersToProvider(long roomId, String baseUrl, String apiKey, String model) {
        return gmMemberStore().syncGmMembersToProvider(roomId, baseUrl, apiKey, model);
    }
    default int syncAllGmMembersToProvider(String baseUrl, String apiKey) {
        return gmMemberStore().syncAllGmMembersToProvider(baseUrl, apiKey);
    }
    default int syncGmMembersByBaseUrl(String oldBaseUrl, String newBaseUrl, String newApiKey) {
        return gmMemberStore().syncGmMembersByBaseUrl(oldBaseUrl, newBaseUrl, newApiKey);
    }
    default int countGmMembersByBaseUrl(String baseUrl) {
        return gmMemberStore().countGmMembersByBaseUrl(baseUrl);
    }
    default void setGmMemberActive(long memberId, boolean active) {
        gmMemberStore().setGmMemberActive(memberId, active);
    }
    default void setGmMemberActiveBySystem(long memberId, boolean active) {
        gmMemberStore().setGmMemberActiveBySystem(memberId, active);
    }
    default void setAllGmMembersActive(long roomId, boolean active) {
        gmMemberStore().setAllGmMembersActive(roomId, active);
    }
    default void deleteGmRoom(long roomId) {
        gmRoomStore().deleteGmRoom(roomId);
    }
    default int cleanupOrphanGmData() {
        return gmRoomStore().cleanupOrphanGmData();
    }
    default long duplicateGmRoom(long srcRoomId, String newTitle) {
        return gmRoomStore().duplicateGmRoom(srcRoomId, newTitle);
    }
    default long insertGmMember(long roomId, String name, String avatar, String roleDesc, String prompt, String model, String baseUrl, String apiKey, boolean canSearch, int maxMsgs) {
        return gmMemberStore().insertGmMember(roomId, name, avatar, roleDesc, prompt, model, baseUrl, apiKey, canSearch, maxMsgs);
    }
    default long insertGmMember(long roomId, String name, String avatar, String roleDesc, String prompt, String model, String baseUrl, String apiKey, boolean canSearch, int maxMsgs, boolean isDefault, int phase) {
        return gmMemberStore().insertGmMember(roomId, name, avatar, roleDesc, prompt, model, baseUrl, apiKey, canSearch, maxMsgs, isDefault, phase);
    }
    default long insertGmMember(long roomId, String name, String avatar, String roleDesc, String prompt, String model, String baseUrl, String apiKey, boolean canSearch, int maxMsgs, boolean isDefault) {
        return gmMemberStore().insertGmMember(roomId, name, avatar, roleDesc, prompt, model, baseUrl, apiKey, canSearch, maxMsgs, isDefault);
    }
    default void updateGmMember(GmMember m) {
        gmMemberStore().updateGmMember(m);
    }
    default void setAllGmMembersThinkLevel(long roomId, int thinkLevel) {
        gmMemberStore().setAllGmMembersThinkLevel(roomId, thinkLevel);
    }
    default int enableSearchForAllMembers() {
        return gmMemberStore().enableSearchForAllMembers();
    }
    default void setAllGmMembersMaxMsgs(long roomId, int maxMsgs) {
        gmMemberStore().setAllGmMembersMaxMsgs(roomId, maxMsgs);
    }
    default void markGmMemberInjected(long memberId) {
        gmMemberStore().markGmMemberInjected(memberId);
    }
    default void addGmMemberUsage(long memberId, int msgs, long tokens) {
        gmMemberStore().addGmMemberUsage(memberId, msgs, tokens);
    }
    default void deleteGmMember(long memberId) {
        gmMemberStore().deleteGmMember(memberId);
    }
    default List<GmMember> listGmMembers(long roomId) {
        return gmMemberStore().listGmMembers(roomId);
    }
    default GmMember getGmMember(long memberId) {
        return gmMemberStore().getGmMember(memberId);
    }
    default void setGmMemberConfirmedRound(long memberId, int round) {
        gmMemberStore().setGmMemberConfirmedRound(memberId, round);
    }
    default long insertGmMessage(long roomId, long memberId, String speaker, String avatar, String content, boolean isThought, String kind, int tokens) {
        return gmMessageStore().insertGmMessage(roomId, memberId, speaker, avatar, content, isThought, kind, tokens);
    }
    default long insertGmMessage(long roomId, long memberId, String speaker, String avatar, String content, boolean isThought, String kind, int tokens, long durationMs) {
        return gmMessageStore().insertGmMessage(roomId, memberId, speaker, avatar, content, isThought, kind, tokens, durationMs);
    }
    default long insertGmMessage(long roomId, long memberId, String speaker, String avatar, String content, boolean isThought, String kind, int tokens, long durationMs, int promptTokens) {
        return gmMessageStore().insertGmMessage(roomId, memberId, speaker, avatar, content, isThought, kind, tokens, durationMs, promptTokens);
    }
    default long insertGmMessage(long roomId, long memberId, String speaker, String avatar, String content, boolean isThought, String kind, int tokens, long durationMs, int promptTokens, int completionTokens, long genMs) {
        return gmMessageStore().insertGmMessage(roomId, memberId, speaker, avatar, content, isThought, kind, tokens, durationMs, promptTokens, completionTokens, genMs);
    }
    default List<GmMessage> listGmMessages(long roomId, int limit) {
        return gmMessageStore().listGmMessages(roomId, limit);
    }
    default int countGmSpeechesUpTo(long roomId, long msgId) {
        return gmMessageStore().countGmSpeechesUpTo(roomId, msgId);
    }
    default int countGmMessagesUpTo(long roomId, long msgId) {
        return gmMessageStore().countGmMessagesUpTo(roomId, msgId);
    }
    default List<GmMessage> listGmMessagesBySpeaker(long roomId, String speaker) {
        return gmMessageStore().listGmMessagesBySpeaker(roomId, speaker);
    }
    default long sumGmMessageChars(long roomId) {
        return gmMessageStore().sumGmMessageChars(roomId);
    }
    default long sumGmPublicTokens(long roomId) {
        return gmMessageStore().sumGmPublicTokens(roomId);
    }
    default long sumGmPublicChars(long roomId) {
        return gmMessageStore().sumGmPublicChars(roomId);
    }
    default long sumGmMemberChars(long roomId, long memberId) {
        return gmMessageStore().sumGmMemberChars(roomId, memberId);
    }
    default java.util.HashMap<Long, Integer> mapGmMemberLastPromptTokens(long roomId) {
        return gmMessageStore().mapGmMemberLastPromptTokens(roomId);
    }
    default java.util.HashMap<Long, Long> mapGmMemberToolTokens(long roomId) {
        return gmMessageStore().mapGmMemberToolTokens(roomId);
    }
    default java.util.HashMap<Long, Long> mapGmMemberPrivateTokens(long roomId) {
        return gmMessageStore().mapGmMemberPrivateTokens(roomId);
    }
    default java.util.HashMap<Long, Long> mapGmMemberPrivateChars(long roomId) {
        return gmMessageStore().mapGmMemberPrivateChars(roomId);
    }
    default java.util.HashMap<Long, Long> mapGmMemberOwnTokens(long roomId) {
        return gmMessageStore().mapGmMemberOwnTokens(roomId);
    }
    default void reconcileGmMemberUsage(long roomId) {
        gmMessageStore().reconcileGmMemberUsage(roomId);
    }
    default GmMessage getFirstGmUserMessage(long roomId) {
        return gmMessageStore().getFirstGmUserMessage(roomId);
    }
    default List<GmMessage> listGmUserMessages(long roomId) {
        return gmMessageStore().listGmUserMessages(roomId);
    }
    default long getLastGmUserMessageId(long roomId) {
        return gmMessageStore().getLastGmUserMessageId(roomId);
    }
    default GmMessage getLastGmSpeech(long roomId, long memberId) {
        return gmMessageStore().getLastGmSpeech(roomId, memberId);
    }
    default int countGmTrailingThoughts(long roomId, long memberId) {
        return gmMessageStore().countGmTrailingThoughts(roomId, memberId);
    }
    default void updateGmMessageContent(long msgId, String content) {
        gmMessageStore().updateGmMessageContent(msgId, content);
    }
    default List<Long> listGmMessageIdsWithThinking() {
        return gmMessageStore().listGmMessageIdsWithThinking();
    }
    default String getGmMessageContent(long msgId) {
        return gmMessageStore().getGmMessageContent(msgId);
    }
    default List<GmMessage> listRecentGmMessages(int limit) {
        return gmMessageStore().listRecentGmMessages(limit);
    }
    default int countAllGmMessages() {
        return gmMessageStore().countAllGmMessages();
    }
    default int countGmMessages(long roomId) {
        return gmMessageStore().countGmMessages(roomId);
    }
    default int countGmMemberSpeeches(long roomId, long memberId) {
        return gmMessageStore().countGmMemberSpeeches(roomId, memberId);
    }
    default int countGmSpeeches(long roomId) {
        return gmMessageStore().countGmSpeeches(roomId);
    }
    default long lastGmRoundBoundaryId(long roomId) {
        return gmMessageStore().lastGmRoundBoundaryId(roomId);
    }
    default java.util.Set<Long> gmRoundMemberIds(long roomId, long afterMsgId, boolean isThought) {
        return gmMessageStore().gmRoundMemberIds(roomId, afterMsgId, isThought);
    }
    default int countGmUserMessages(long roomId) {
        return gmMessageStore().countGmUserMessages(roomId);
    }
    default int countGmMemberMessages(long roomId) {
        return gmMessageStore().countGmMemberMessages(roomId);
    }
    default void clearGmMessages(long roomId) {
        gmMessageStore().clearGmMessages(roomId);
    }
}