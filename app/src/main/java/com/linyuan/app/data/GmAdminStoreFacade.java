package com.linyuan.app.data;

import java.util.List;

/**
 * V3-033：群聊管理员域（管理消息/问答库/文档/服务商/模板）的门面切片。
 *
 * <p>AppDatabase 仍是唯一入口，这些公开方法通过本接口的默认实现继承进来，
 * 调用点与签名不变；实现只转给对应 Store。
 */
interface GmAdminStoreFacade extends DbModelTypesGm {

    GmAdminStore gmAdminStore();

    GmQaStore gmQaStore();

    GmDocStore gmDocStore();

    GmProviderStore gmProviderStore();

    GmTemplateStore gmTemplateStore();

    default long insertGmDoc(long roomId, String title, String content, String modelName) {
        return gmDocStore().insert(roomId, title, content, modelName);
    }
    default java.util.List<GmDocGroup> listAllGmDocsGrouped() {
        return gmDocStore().listAllGrouped();
    }
    default java.util.List<GmDoc> listGmDocs(long roomId) {
        return gmDocStore().list(roomId);
    }
    default GmDoc getGmDoc(long id) {
        return gmDocStore().get(id);
    }
    default String getGmDocContent(long id) {
        return gmDocStore().getContent(id);
    }
    default String getGmDocPreview(long id, int maxChars) {
        return gmDocStore().getPreview(id, maxChars);
    }
    default void deleteGmDoc(long id) {
        gmDocStore().delete(id);
    }
    default long insertGmProvider(String name, String baseUrl, String apiKey, String models) {
        return gmProviderStore().insert(name, baseUrl, apiKey, models);
    }
    default void updateGmProvider(GmProvider p) {
        gmProviderStore().update(p);
    }
    default void deleteGmProvider(long id) {
        gmProviderStore().delete(id);
    }
    default List<GmProvider> listGmProviders() {
        return gmProviderStore().list();
    }
    default long insertCustomTemplate(String title, String avatar, String membersJson, String roomPrompt) {
        return gmTemplateStore().insert(title, avatar, membersJson, roomPrompt);
    }
    default List<GmCustomTemplate> listCustomTemplates() {
        return gmTemplateStore().list();
    }
    default void deleteCustomTemplate(long id) {
        gmTemplateStore().delete(id);
    }
    default long insertGmInquiry(long roomId, String title, List<GmInquiryItem> items) {
        return gmQaStore().insertGmInquiry(roomId, title, items);
    }
    default GmInquiry latestGmInquiry(long roomId) {
        return gmQaStore().latestGmInquiry(roomId);
    }
    default GmInquiry getGmInquiry(long id) {
        return gmQaStore().getGmInquiry(id);
    }
    default List<GmInquiry> listGmInquiries(long roomId) {
        return gmQaStore().listGmInquiries(roomId);
    }
    default void updateGmInquiryAnswers(long inquiryId, List<GmInquiryItem> items, String status) {
        gmQaStore().updateGmInquiryAnswers(inquiryId, items, status);
    }
    default long insertGmAdminMessage(long roomId, String role, String content, String reasoning) {
        return gmAdminStore().insertGmAdminMessage(roomId, role, content, reasoning);
    }
    default long insertGmAdminMessage(long roomId, String role, String content, String reasoning, boolean unread) {
        return gmAdminStore().insertGmAdminMessage(roomId, role, content, reasoning, unread);
    }
    default long insertGmAdminMessage(long roomId, String role, String content, String reasoning, boolean unread, String toolLog) {
        return gmAdminStore().insertGmAdminMessage(roomId, role, content, reasoning, unread, toolLog);
    }
    default GmAdminConfig getGmAdminConfig(long roomId) {
        return gmAdminStore().getGmAdminConfig(roomId);
    }
    default void setGmAdminConfig(GmAdminConfig cfg) {
        gmAdminStore().setGmAdminConfig(cfg);
    }
    default void insertGmAnomaly(long roomId, int round, long memberId, String memberName, String kind, String detail, String sample) {
        gmAdminStore().insertGmAnomaly(roomId, round, memberId, memberName, kind, detail, sample);
    }
    default List<GmAnomaly> listGmAnomalies(long roomId, int limit) {
        return gmAdminStore().listGmAnomalies(roomId, limit);
    }
    default int countGmAnomalies(long roomId) {
        return gmAdminStore().countGmAnomalies(roomId);
    }
    default int countUnreadGmAdminMessages(long roomId) {
        return gmAdminStore().countUnreadGmAdminMessages(roomId);
    }
    default java.util.HashMap<Long, Integer> mapUnreadGmAdminMessages() {
        return gmAdminStore().mapUnreadGmAdminMessages();
    }
    default void markGmAdminMessagesRead(long roomId) {
        gmAdminStore().markGmAdminMessagesRead(roomId);
    }
    default List<GmAdminMessage> listGmAdminMessages(long roomId, int limit) {
        return gmAdminStore().listGmAdminMessages(roomId, limit);
    }
    default void clearGmAdminMessages(long roomId) {
        gmAdminStore().clearGmAdminMessages(roomId);
    }
    default long insertGmAdminProposal(long roomId, String kind, String payload, String summary) {
        return gmAdminStore().insertGmAdminProposal(roomId, kind, payload, summary);
    }
    default List<GmAdminProposal> listPendingGmAdminProposals(long roomId) {
        return gmAdminStore().listPendingGmAdminProposals(roomId);
    }
    default int countPendingGmAdminProposals(long roomId) {
        return gmAdminStore().countPendingGmAdminProposals(roomId);
    }
    default void setGmAdminProposalStatus(long proposalId, String status) {
        gmAdminStore().setGmAdminProposalStatus(proposalId, status);
    }
    default void setGmMemberSortOrder(long roomId, List<Long> orderedIds) {
        gmAdminStore().setGmMemberSortOrder(roomId, orderedIds);
    }
    default long insertGmFeedback(long roomId, long memberId, String author, String avatar, String category, String title, String detail, String context) {
        return gmAdminStore().insertGmFeedback(roomId, memberId, author, avatar, category, title, detail, context);
    }
    default List<GmFeedback> listGmFeedback(long roomId) {
        return gmAdminStore().listGmFeedback(roomId);
    }
    default int countUnreadGmFeedback(long roomId) {
        return gmAdminStore().countUnreadGmFeedback(roomId);
    }
    default void markGmFeedbackRead(long roomId) {
        gmAdminStore().markGmFeedbackRead(roomId);
    }
    default void addGmPendingQuestion(long roomId, long memberId, String asker, String question, List<String> options, boolean multi) {
        gmAdminStore().addGmPendingQuestion(roomId, memberId, asker, question, options, multi);
    }
    default List<GmInquiryItem> listGmPendingQuestions(long roomId) {
        return gmAdminStore().listGmPendingQuestions(roomId);
    }
    default List<GmInquiryItem> listGmUnansweredQuestions(long roomId) {
        return gmAdminStore().listGmUnansweredQuestions(roomId);
    }
    default int countGmUnansweredQuestions(long roomId) {
        return gmAdminStore().countGmUnansweredQuestions(roomId);
    }
    default long sumGmRoomTokens(long roomId) {
        return gmAdminStore().sumGmRoomTokens(roomId);
    }
    default void markGmPendingQuestionsAsked(long roomId) {
        gmAdminStore().markGmPendingQuestionsAsked(roomId);
    }
    default void markGmQuestionsAnswered(long roomId) {
        gmAdminStore().markGmQuestionsAnswered(roomId);
    }
    default void clearGmPendingQuestions(long roomId) {
        gmAdminStore().clearGmPendingQuestions(roomId);
    }
    default List<GmBasicInfo> listGmBasicInfo() {
        return gmQaStore().listGmBasicInfo();
    }
    default long insertGmBasicInfo(String title, String content, String category) {
        return gmQaStore().insertGmBasicInfo(title, content, category);
    }
    default void updateGmBasicInfo(long id, String title, String content, String category) {
        gmQaStore().updateGmBasicInfo(id, title, content, category);
    }
    default void deleteGmBasicInfo(long id) {
        gmQaStore().deleteGmBasicInfo(id);
    }
    default java.util.Set<Long> getInjectedBasicInfoIds(long roomId) {
        return gmQaStore().getInjectedBasicInfoIds(roomId);
    }
    default void setInjectedBasicInfoIds(long roomId, java.util.Set<Long> ids) {
        gmQaStore().setInjectedBasicInfoIds(roomId, ids);
    }
    default List<GmBasicInfo> listInjectedBasicInfo(long roomId) {
        return gmQaStore().listInjectedBasicInfo(roomId);
    }
    default long insertGmQaArchive(long roomId, String roomTitle, String roomGoal, String asker, String question, List<String> options, String answer, long askedAt) {
        return gmQaStore().insertGmQaArchive(roomId, roomTitle, roomGoal, asker, question, options, answer, askedAt);
    }
    default boolean gmQaArchiveExists(long roomId, String question) {
        return gmQaStore().gmQaArchiveExists(roomId, question);
    }
    default void updateGmQaArchiveAnswer(long roomId, String question, String answer) {
        gmQaStore().updateGmQaArchiveAnswer(roomId, question, answer);
    }
    default List<GmQaPair> listGmQaArchive() {
        return gmQaStore().listGmQaArchive();
    }
    default List<GmQaPair> listGmQaArchiveByRoom(long roomId) {
        return gmQaStore().listGmQaArchiveByRoom(roomId);
    }
    default int countGmQaArchive() {
        return gmQaStore().countGmQaArchive();
    }
    default int countGmQaArchiveRooms() {
        return gmQaStore().countGmQaArchiveRooms();
    }
    default List<GmQaRoomBrief> searchGmQaRooms(String keyword, int limit) {
        return gmQaStore().searchGmQaRooms(keyword, limit);
    }
    default List<GmQaPair> fetchGmQaPairs(long roomId, String keyword, int offset, int limit) {
        return gmQaStore().fetchGmQaPairs(roomId, keyword, offset, limit);
    }
    default int countGmQaPairs(long roomId, String keyword) {
        return gmQaStore().countGmQaPairs(roomId, keyword);
    }
    default String demandTextOfRoom(long roomId) {
        return gmQaStore().demandTextOfRoom(roomId);
    }
    default int backfillGmQaArchiveFromInquiries() {
        return gmQaStore().backfillGmQaArchiveFromInquiries();
    }
    default void insertGmCitation(long roomId, String memberName, long demandRoomId, String demandTitle, String demandGoal, long qaArchiveId, String asker, String question, String answer) {
        gmQaStore().insertGmCitation(roomId, memberName, demandRoomId, demandTitle, demandGoal, qaArchiveId, asker, question, answer);
    }
    default int countUnreadGmCitations(long roomId) {
        return gmQaStore().countUnreadGmCitations(roomId);
    }
    default List<GmCitation> listGmCitations(long roomId) {
        return gmQaStore().listGmCitations(roomId);
    }
    default int countGmCitationDemands(long roomId) {
        return gmQaStore().countGmCitationDemands(roomId);
    }
    default void markGmCitationsRead(long roomId) {
        gmQaStore().markGmCitationsRead(roomId);
    }
}