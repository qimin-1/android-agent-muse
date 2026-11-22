package com.linyuan.app.groupchat;

import com.linyuan.app.data.AppDatabase;

import java.util.List;

/** 把 AppDatabase 适配成群聊工具用的窄接口：只暴露 GmGroupToolHandler 真正调用的那十几个方法。 */
final class GmGroupDb implements GmGroupToolHandler.Db {

   private final AppDatabase db;

   GmGroupDb(AppDatabase db) {
      this.db = db;
   }

   public List<AppDatabase.GmQaRoomBrief> searchGmQaRooms(String keyword, int limit) {
      return this.db.searchGmQaRooms(keyword, limit);
   }

   public int countGmQaArchiveRooms() {
      return this.db.countGmQaArchiveRooms();
   }

   public int countGmQaPairs(long demandId, String keyword) {
      return this.db.countGmQaPairs(demandId, keyword);
   }

   public List<AppDatabase.GmQaPair> fetchGmQaPairs(long demandId, String keyword, int offset, int limit) {
      return this.db.fetchGmQaPairs(demandId, keyword, offset, limit);
   }

   public void insertGmCitation(long roomId, String memberName, long demandRoomId, String demandTitle, String demandGoal,
                                long qaArchiveId, String asker, String question, String answer) {
      this.db.insertGmCitation(roomId, memberName, demandRoomId, demandTitle, demandGoal,
              qaArchiveId, asker, question, answer);
   }

   public AppDatabase.GmMember getGmMember(long memberId) {
      return this.db.getGmMember(memberId);
   }

   public List<AppDatabase.GmMessage> listGmMessagesBySpeaker(long roomId, String speaker) {
      return this.db.listGmMessagesBySpeaker(roomId, speaker);
   }

   public long insertGmPoolItem(long roomId, String owner, String sourceTag, String content) {
      return this.db.insertGmPoolItem(roomId, owner, sourceTag, content);
   }

   public boolean setGmAgentMemory(long roomId, long memberId, String content, boolean dropRaw) {
      return this.db.setGmAgentMemory(roomId, memberId, content, dropRaw);
   }

   public List<AppDatabase.GmPoolItem> searchGmPool(long roomId, String keyword, int limit) {
      return this.db.searchGmPool(roomId, keyword, limit);
   }

   public long[] poolStats(long roomId) {
      return this.db.poolStats(roomId);
   }

   public long gmPoolContentLen(long roomId, long id) {
      return this.db.gmPoolContentLen(roomId, id);
   }

   public String fetchGmPoolContent(long roomId, long id, int offsetChars, int maxChars) {
      return this.db.fetchGmPoolContent(roomId, id, offsetChars, maxChars);
   }
}
