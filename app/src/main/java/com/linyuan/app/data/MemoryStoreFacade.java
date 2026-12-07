package com.linyuan.app.data;

import java.util.List;

/**
 * V3-033：长期记忆/知识库/日记/网页登录的门面切片。
 *
 * <p>AppDatabase 仍是唯一入口，这些公开方法通过本接口的默认实现继承进来，
 * 调用点与签名不变；实现只转给对应 Store。
 */
interface MemoryStoreFacade extends DbModelTypesGm {

    MemoryStore memoryStore();

    KnowledgeStore knowledgeStore();

    DiaryStore diaryStore();

    WebLoginStore webLoginStore();

    default java.util.Map<Long, MemoryItem> getMemoriesByIds(java.util.Collection<Long> ids) {
        return memoryStore().getMemoriesByIds(ids);
    }
    default long insertMemory(String content, String category) {
        return memoryStore().insertMemory(content, category);
    }
    default long insertMemory(String content, String category, byte[] embedding, double importance) {
        return memoryStore().insertMemory(content, category, embedding, importance);
    }
    default long insertMemory(String content, String category, byte[] embedding, double importance, String store) {
        return memoryStore().insertMemory(content, category, embedding, importance, store);
    }
    default void updateMemoryEmbedding(long id, byte[] embedding) {
        memoryStore().updateMemoryEmbedding(id, embedding);
    }
    default List<MemoryItem> listMemoriesWithoutEmbedding(int limit) {
        return memoryStore().listMemoriesWithoutEmbedding(limit);
    }
    default int countMemoriesWithoutEmbedding() { return memoryStore().countMemoriesWithoutEmbedding(); }
    default List<MemoryItem> listMemories(String query, boolean pinnedOnly, int limit) {
        return memoryStore().listMemories(query, pinnedOnly, limit);
    }
    default int migrateUserDimToLongTerm() { return memoryStore().migrateUserDimToLongTerm(); }
    default int migrateSelfDim() { return memoryStore().migrateSelfDim(); }
    default int migrateMisstoredSelfMemories() { return memoryStore().migrateMisstoredSelfMemories(); }
    default List<MemoryItem> listMemoriesFiltered(String query, boolean pinnedOnly, String store, int limit) {
        return memoryStore().listMemoriesFiltered(query, pinnedOnly, store, limit);
    }
    default List<MemoryItem> listMemoriesFiltered(String query, boolean pinnedOnly, String store,
                                                 int limit, boolean assistantOnly) {
        return memoryStore().listMemoriesFiltered(query, pinnedOnly, store, limit, assistantOnly);
    }
    default List<MemoryItem> listMemoriesFiltered(String query, boolean pinnedOnly, String store,
                                                 String category, int limit, boolean assistantOnly) {
        return memoryStore().listMemoriesFiltered(query, pinnedOnly, store, category, limit, assistantOnly);
    }
    default List<MemoryItem> listAllMemoriesWithEmbeddings(int limit) {
        return memoryStore().listAllMemoriesWithEmbeddings(limit);
    }
    default List<MemoryItem> listAllMemoriesWithEmbeddings(int limit, boolean assistantOnly) {
        return memoryStore().listAllMemoriesWithEmbeddings(limit, assistantOnly);
    }
    default MemoryItem getMemory(long id) { return memoryStore().getMemory(id); }
    default void touchMemory(long id) { memoryStore().touchMemory(id); }
    default List<MemoryItem> listOldestMemories(int count) { return memoryStore().listOldestMemories(count); }
    default int countMemories() { return memoryStore().countMemories(); }
    default void togglePin(long id, boolean pinned) { memoryStore().togglePin(id, pinned); }
    default void deleteMemory(long id) { memoryStore().deleteMemory(id); }
    default long upsertEntity(String name, String type, String attributes) {
        return memoryStore().upsertEntity(name, type, attributes);
    }
    default List<EntityItem> listEntities(int limit) { return memoryStore().listEntities(limit); }
    default void touchEntity(long id) { memoryStore().touchEntity(id); }
    default List<MemoryItem> listMemoriesByStore(String store) {
        return memoryStore().listMemoriesByStore(store);
    }
    default void setMemoryArchived(long id, boolean archived) {
        memoryStore().setMemoryArchived(id, archived);
    }
    default void reassignMemoryStore(long id, String store, String category) {
        memoryStore().reassignMemoryStore(id, store, category);
    }
    default int restoreRecentlyArchived(long newerThanMs) {
        return memoryStore().restoreRecentlyArchived(newerThanMs);
    }
    default List<MemoryItem> listArchivedMemories(int limit) {
        return memoryStore().listArchivedMemories(limit);
    }
    default List<MemoryItem> listArchivedMemories(int limit, boolean assistantOnly) {
        return memoryStore().listArchivedMemories(limit, assistantOnly);
    }
    default int countArchivedMemories() { return memoryStore().countArchivedMemories(); }
    default int countArchivedMemories(boolean assistantOnly) {
        return memoryStore().countArchivedMemories(assistantOnly);
    }
    default List<MemoryItem> findArchiveCandidates(long olderThanMs, int minUseCount, int limit) {
        return memoryStore().findArchiveCandidates(olderThanMs, minUseCount, limit);
    }
    default List<MemoryItem> findArchiveCandidates(long olderThanMs, int minUseCount, int limit,
                                                  boolean assistantOnly) {
        return memoryStore().findArchiveCandidates(olderThanMs, minUseCount, limit, assistantOnly);
    }
    default long insertMemoryStore(String content, String category, String store) {
        return memoryStore().insertMemoryStore(content, category, store);
    }
    default List<Long> findMemoryIdsBySubstring(String store, String sub) {
        return memoryStore().findMemoryIdsBySubstring(store, sub);
    }
    default void updateMemoryContent(long id, String content) {
        memoryStore().updateMemoryContent(id, content);
    }
    default long insertKnowledgeChunk(String title, String chunk, String source, int chunkIndex, byte[] embedding) {
        return knowledgeStore().insertKnowledgeChunk(title, chunk, source, chunkIndex, embedding);
    }
    default long insertKnowledgeChunk(String title, String chunk, String source, int chunkIndex,
                                     byte[] embedding, long sentAt) {
        return knowledgeStore().insertKnowledgeChunk(title, chunk, source, chunkIndex, embedding, sentAt);
    }
    default int setKnowledgeSentAtByTitle(String title, long sentAt) {
        return knowledgeStore().setKnowledgeSentAtByTitle(title, sentAt);
    }
    default List<KnowledgeItem> listKnowledgeChunks(int limit) {
        return knowledgeStore().listKnowledgeChunks(limit);
    }
    default List<DiaryEntry> listDiaryEntries() { return diaryStore().listDiaryEntries(); }
    default long findDiaryIdByTitle(String title) { return diaryStore().findDiaryIdByTitle(title); }
    default long insertDiaryEntry(String title, String content) {
        return diaryStore().insertDiaryEntry(title, content);
    }
    default int appendDiaryEntry(long id, String extra) { return diaryStore().appendDiaryEntry(id, extra); }
    default String getDiaryContent(long id) { return diaryStore().getDiaryContent(id); }
    default int deleteDiaryEntry(long id) { return diaryStore().deleteDiaryEntry(id); }
    default WebLogin findWebLoginByHost(String host) { return webLoginStore().findByHost(host); }
    default List<WebLogin> listWebLogins() { return webLoginStore().list(); }
    default long saveWebLogin(String host, String username, String password) {
        return webLoginStore().save(host, username, password);
    }
    default int bumpWebLoginUse(String host) { return webLoginStore().bumpUse(host); }
    default int deleteWebLogin(long id) { return webLoginStore().delete(id); }
    default int deleteWebLoginByHost(String host) { return webLoginStore().deleteByHost(host); }
    default List<KnowledgeDocMeta> listKnowledgeDocs() { return knowledgeStore().listKnowledgeDocs(); }
    default List<KnowledgeItem> listKnowledgeByTitle(String title) {
        return knowledgeStore().listKnowledgeByTitle(title);
    }
    default List<KnowledgeItem> listKnowledgeWithEmbeddings(int limit) {
        return knowledgeStore().listKnowledgeWithEmbeddings(limit);
    }
    default List<KnowledgeItem> searchKnowledgeLike(String query, int limit) {
        return knowledgeStore().searchKnowledgeLike(query, limit);
    }
    default int countKnowledge() { return knowledgeStore().countKnowledge(); }
    default List<MessageItem> listMessagesWithDocMarker(int limit) {
        return knowledgeStore().listMessagesWithDocMarker(limit);
    }
    default int countKnowledgeTitles() { return knowledgeStore().countKnowledgeTitles(); }
    default void deleteKnowledgeByTitle(String title) { knowledgeStore().deleteKnowledgeByTitle(title); }
    default void clearKnowledge() { knowledgeStore().clearKnowledge(); }
}