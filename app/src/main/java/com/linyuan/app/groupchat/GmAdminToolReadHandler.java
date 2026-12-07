package com.linyuan.app.groupchat;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 管理工具里的账本/进度/专家明细/异常读取。 */
final class GmAdminToolReadHandler {

   private final GmAdminToolHandler.Host h;

   GmAdminToolReadHandler(GmAdminToolHandler.Host h) {
      this.h = h;
   }

   String handleReadQuestions(long roomId) {
      StringBuilder sb = new StringBuilder();
      sb.append(GmAdminReadText.questionsHeader());

      List<AppDatabase.GmInquiryItem> unanswered = new ArrayList<>();
      try {
         unanswered = this.h.db().listGmUnansweredQuestions(roomId);
      } catch (Exception ignored) {
      }
      sb.append(GmAdminReadText.unansweredHeader(unanswered.size()));
      if (unanswered.isEmpty()) {
         sb.append(GmAdminReadText.none());
      } else {
         for (int i = 0; i < unanswered.size(); i++) {
            AppDatabase.GmInquiryItem q = unanswered.get(i);
            sb.append(GmAdminReadText.questionLine(i + 1, q.asker,
                    q.question == null ? "" : q.question.trim()));
         }

      }

      sb.append(GmAdminReadText.answeredHeader());
      int answered = 0;
      try {
         for (AppDatabase.GmInquiry inq : this.h.db().listGmInquiries(roomId)) {
            if (inq == null || inq.items == null) {
               continue;
            }
            for (AppDatabase.GmInquiryItem it : inq.items) {
               if (it == null || it.answer == null || it.answer.trim().isEmpty()) {
                  continue;
               }
               ++answered;
               sb.append(GmAdminReadText.answerLine(answered, it.asker,
                       it.question == null ? "" : it.question.trim(), it.answer.trim()));
            }
         }
      } catch (Exception ignored) {
      }
      if (answered == 0) {
         sb.append(GmAdminReadText.none());
      }
      sb.append(GmAdminReadText.questionsTotal(unanswered.size(), answered));
      return sb.toString();
   }

   String handleReadProgress(long roomId) {
      Convergence c = this.h.computeConvergence(roomId, this.h.roomRuns().get(roomId));
      StringBuilder sb = new StringBuilder();
      sb.append(GmAdminReadText.progressHeader());
      sb.append(GmAdminReadText.progressSummary(c.active, c.confirmed));
      if (!c.notConfirmed.isEmpty()) {
         sb.append(GmAdminReadText.notConfirmedHeader(c.notConfirmed.size()))
           .append(GmText.joinNames(c.notConfirmed, 20)).append("\n");
      } else {
         sb.append(GmAdminReadText.allConfirmed());
      }
      sb.append(GmAdminReadText.detailHeader());
      try {
         for (AppDatabase.GmMember m : this.h.db().listGmMembers(roomId)) {
            if (!m.active) {
               continue;
            }

            sb.append(GmAdminReadText.memberLine(m.name, m.confirmedRound));
         }
      } catch (Exception ignored) {
      }
      sb.append(GmAdminReadText.progressWarn());
      sb.append(GmAdminReadText.progressResetWarn());
      return sb.toString();
   }

   String handleReadExpertDetail(long roomId, JSONObject args) {
      String wantName = args.optString("name", "").trim();
      List<AppDatabase.GmMember> ms = this.h.db().listGmMembers(roomId);
      StringBuilder sb = new StringBuilder();
      if (wantName.isEmpty()) {

         sb.append(GmAdminReadText.usageSummaryHeader());
         List<AppDatabase.GmMember> sorted = new ArrayList<>(ms);
         java.util.Collections.sort(sorted, (a, b) ->
                 Long.compare(b.usedTokens, a.usedTokens));
         for (AppDatabase.GmMember m : sorted) {
            if (m.usedTokens <= 0) {
               continue;
            }
            sb.append(GmAdminReadText.usageSummaryLine(m.name, m.usedMsgs, m.usedTokens, m.active));
         }
         sb.append(GmAdminReadText.detailHint());
         return sb.toString();
      }
      AppDatabase.GmMember target = null;
      for (AppDatabase.GmMember m : ms) {
         if (m.name != null && m.name.equals(wantName)) {
            target = m;
            break;
         }
      }
      if (target == null) {
         return "{\"success\":false,\"error\":\"" + GmAdminReadText.expertNotFound(wantName) + "\"}";
      }
      sb.append(GmAdminReadText.expertDetailHeader(target.name))
        .append(GmAdminReadText.expertConfig(target.model, target.thinkLevel,
                target.canSearch, target.active));
      List<AppDatabase.GmMessage> msgs = this.h.db().listGmMessages(roomId, 1500);
      int idx = 0;
      for (AppDatabase.GmMessage m : msgs) {
         if (m.memberId != target.id) {
            continue;
         }
         ++idx;
         String body = AiClient.stripMarkersPublic(m.content);
         boolean suspicious = GmText.isLikelyDegenerate(body);
         sb.append(GmAdminReadText.messageLine(m.seq, m.isThought, body.length(),
                 m.tokens, m.durationMs, suspicious));
      }
      if (idx == 0) {
         sb.append(GmAdminReadText.noMessages());
      }
      return sb.toString();
   }

   String handleReadAnomalies(long roomId, JSONObject args) {
      int limit = args.optInt("limit", 30);
      if (limit <= 0 || limit > 200) {
         limit = 30;
      }
      List<AppDatabase.GmAnomaly> list = this.h.db().listGmAnomalies(roomId, limit);
      if (list.isEmpty()) {
         return GmAdminReadText.noAnomalies();
      }
      StringBuilder sb = new StringBuilder();
      sb.append(GmAdminReadText.anomaliesHeader(
              this.h.db().countGmAnomalies(roomId), list.size()));
      java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.US);
      for (AppDatabase.GmAnomaly a : list) {
         String kindName = GmAdminReadText.kindOf(a.kind);
         sb.append(GmAdminReadText.anomalyLine(fmt.format(new java.util.Date(a.createdAt)),
                 a.round, a.memberName, kindName, a.detail));
         if (a.sample != null && !a.sample.trim().isEmpty()) {
            String s = a.sample.replace("\n", " ");
            sb.append(GmAdminReadText.sampleLine(s.length() > 120 ? s.substring(0, 120) + "…" : s));
         }
      }
      sb.append(GmAdminReadText.anomaliesFooter());
      return sb.toString();
   }
}