package com.linyuan.app.groupchat;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 方案提炼之外的导出文本：全文转写与 token 估算。 */
final class GmExportTranscript {

   private final GmExportFlow.Host h;

   GmExportTranscript(GmExportFlow.Host h) {
      this.h = h;
   }

   long estimateTokens() {
      try {
         long total = 0L;
         for (AppDatabase.GmMessage m : this.h.db().listGmMessages(this.h.currentRoomId(), 1000000)) {
            if ("system".equals(m.kind)) {
               continue;
            }

            String text = AiClient.stripMarkersPublic(m.content).trim();
            if (text.isEmpty()) {
               continue;
            }
            total += AiClient.estimateTokensText(text) + 8L;
         }
         return total;
      } catch (Exception e) {
         return 0L;
      }
   }

   String buildFullTranscript(long roomId) {
      AppDatabase.GmRoom room = this.h.db().getGmRoom(roomId);
      String roomTitle = room == null || room.title == null ? GmExportText.roomFallback() : room.title;
      List<AppDatabase.GmMessage> msgs = this.h.db().listGmMessages(roomId, 100000);
      StringBuilder sb = new StringBuilder(GmExportText.transcriptHeader(roomTitle));
      SimpleDateFormat fmt = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA);
      int n = 0;
      for (AppDatabase.GmMessage m : msgs) {
         String body = AiClient.stripMarkersPublic(m.content).trim();
         if (body.isEmpty()) {
            continue;
         }
         String who = m.speaker == null ? GmExportText.memberFallback() : m.speaker;
         sb.append(GmExportText.transcriptLine(m.seq, who, fmt.format(new Date(m.createdAt))));
         sb.append(body).append("\n\n---\n\n");
         n++;
      }
      return n == 0 ? "" : sb.toString();
   }
}