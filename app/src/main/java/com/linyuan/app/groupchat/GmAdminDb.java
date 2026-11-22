package com.linyuan.app.groupchat;

import com.linyuan.app.data.AppDatabase;

import java.util.List;

/** 把 AppDatabase 适配成管理员工具用的窄接口：只暴露 GmAdminToolHandler 真正调用的那十几个方法。 */
final class GmAdminDb implements GmAdminToolHandler.Db {

   private final AppDatabase db;

   GmAdminDb(AppDatabase db) {
      this.db = db;
   }

   public List<AppDatabase.GmMember> listGmMembers(long roomId) {
      return this.db.listGmMembers(roomId);
   }

   public List<AppDatabase.GmProvider> listGmProviders() {
      return this.db.listGmProviders();
   }

   public List<AppDatabase.GmMessage> listGmMessages(long roomId, int limit) {
      return this.db.listGmMessages(roomId, limit);
   }

   public List<AppDatabase.GmDoc> listGmDocs(long roomId) {
      return this.db.listGmDocs(roomId);
   }

   public String getGmDocContent(long id) {
      return this.db.getGmDocContent(id);
   }

   public List<AppDatabase.GmFeedback> listGmFeedback(long roomId) {
      return this.db.listGmFeedback(roomId);
   }

   public List<AppDatabase.GmInquiry> listGmInquiries(long roomId) {
      return this.db.listGmInquiries(roomId);
   }

   public List<AppDatabase.GmInquiryItem> listGmUnansweredQuestions(long roomId) {
      return this.db.listGmUnansweredQuestions(roomId);
   }

   public List<AppDatabase.GmAnomaly> listGmAnomalies(long roomId, int limit) {
      return this.db.listGmAnomalies(roomId, limit);
   }

   public int countGmAnomalies(long roomId) {
      return this.db.countGmAnomalies(roomId);
   }

   public long insertGmAdminProposal(long roomId, String kind, String payload, String summary) {
      return this.db.insertGmAdminProposal(roomId, kind, payload, summary);
   }

   public AppDatabase.GmRoom getGmRoom(long roomId) {
      return this.db.getGmRoom(roomId);
   }

   public void setGmRoomBlockedUntil(long roomId, long until) {
      this.db.setGmRoomBlockedUntil(roomId, until);
   }

   public void setGmMemberConfirmedRound(long memberId, int round) {
      this.db.setGmMemberConfirmedRound(memberId, round);
   }

   public long insertGmMessage(long roomId, long memberId, String speaker, String avatar, String content,
                               boolean isThought, String kind, int tokens) {
      return this.db.insertGmMessage(roomId, memberId, speaker, avatar, content, isThought, kind, tokens);
   }

   public void insertGmAnomaly(long roomId, int round, long memberId, String memberName, String kind,
                               String detail, String sample) {
      this.db.insertGmAnomaly(roomId, round, memberId, memberName, kind, detail, sample);
   }
}
