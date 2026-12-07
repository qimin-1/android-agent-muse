package com.linyuan.app.groupchat;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.assistant.DevRoleLibrary;
import com.linyuan.app.assistant.ExpertLibrary;
import com.linyuan.app.assistant.PersonaLibrary;
import com.linyuan.app.data.AppDatabase;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 群管理员可调用的工具：查角色库/提问账本/进度/异常、提案改配置、重试失败角色等。 */
final class GmAdminToolHandler {

   /** 管理员工具真正用到的那几个数据库方法：收窄成接口后，用假实现就能在 JVM 单测里跑遍所有分支。 */
   interface Db {
      List<AppDatabase.GmMember> listGmMembers(long roomId);
      List<AppDatabase.GmProvider> listGmProviders();
      List<AppDatabase.GmMessage> listGmMessages(long roomId, int limit);
      List<AppDatabase.GmDoc> listGmDocs(long roomId);
      String getGmDocContent(long id);
      List<AppDatabase.GmFeedback> listGmFeedback(long roomId);
      List<AppDatabase.GmInquiry> listGmInquiries(long roomId);
      List<AppDatabase.GmInquiryItem> listGmUnansweredQuestions(long roomId);
      List<AppDatabase.GmAnomaly> listGmAnomalies(long roomId, int limit);
      int countGmAnomalies(long roomId);
      long insertGmAdminProposal(long roomId, String kind, String payload, String summary);
      AppDatabase.GmRoom getGmRoom(long roomId);
      void setGmRoomBlockedUntil(long roomId, long until);
      void setGmMemberConfirmedRound(long memberId, int round);
      long insertGmMessage(long roomId, long memberId, String speaker, String avatar, String content, boolean isThought, String kind, int tokens);
      void insertGmAnomaly(long roomId, int round, long memberId, String memberName, String kind, String detail, String sample);
   }

   interface Host {
      Db db();
      String adminReadBasicInfo(long roomId);
      String adminApplyBasicInfo(long roomId, JSONObject args);
      Set<Long> adminApprovedRetry();
      Convergence computeConvergence(long roomId, RoomRun run);
      long estimateRoomTokens(long roomId);
      String handleGroupTool(long roomId, String name, JSONObject args, String asker) throws Exception;
      boolean isRoomRunning(long roomId);
      String pendingFailureRoleName(long roomId);
      void refreshStartButton();
      Map<Long, RoomRun> roomRuns();
      AiClient.ToolHandler webToolHandler();
      JSONObject buildAddMemberPayloadJson(JSONObject src);
      String[] lookupRoleInLibraries(String name);
      String resolveLibraryPrompt(String nm, String promptOrAsset, String desc);
      void postRenderChat();
      void startDiscussion();
      void postToUi(Runnable r);
      void logInfo(String tag, String msg);
   }

   private final Host h;
   private final GmAdminToolTailHandler tail;

   GmAdminToolHandler(Host h) {
      this.h = h;
      this.tail = new GmAdminToolTailHandler(h);
   }

   String handleAdminTool(long roomId, String name, org.json.JSONObject args) throws Exception {
      if ("web_search".equals(name) || "fetch_url".equals(name)) {
         return handleWebTool(name, args);
      }
      if ("list_experts".equals(name)) {
         return handleListExperts(roomId);
      }
      if ("read_discussion".equals(name)) {
         return handleReadDiscussion(roomId, args);
      }
      if ("read_plans".equals(name)) {
         return handleReadPlans(roomId);
      }
      if ("read_usage".equals(name)) {
         return handleReadUsage(roomId);
      }
      if ("read_feedback".equals(name)) {
         return handleReadFeedback(roomId);
      }
      if ("propose_remove_member".equals(name)) {
         return handleProposeRemoveMember(roomId, args);
      }
      if ("propose_order".equals(name)) {
         return handleProposeOrder(roomId, args);
      }
      if ("propose_member_config".equals(name)) {
         return handleProposeMemberConfig(roomId, args);
      }
      if ("read_role_library".equals(name)) {
         return handleReadRoleLibrary(roomId, args);
      }
      if ("propose_add_member".equals(name)) {
         return handleProposeAddMember(roomId, args);
      }
      String tail = handleAdminTailTool(roomId, name, args);
      if (tail != null) {
         return tail;
      }
      return GmAdminActionText.unknownTool(name);
   }

   /** 后 10 个管理工具分支；名字不在这里时返回 null。 */
   private String handleAdminTailTool(long roomId, String name, org.json.JSONObject args) throws Exception {
      if ("read_questions".equals(name)) {
         return handleReadQuestions(roomId);
      }
      if ("read_progress".equals(name)) {
         return handleReadProgress(roomId);
      }
      if ("read_expert_detail".equals(name)) {
         return handleReadExpertDetail(roomId, args);
      }
      if ("read_anomalies".equals(name)) {
         return handleReadAnomalies(roomId, args);
      }
      if ("read_basic_info".equals(name)) {
         return handleReadBasicInfo(roomId);
      }
      if ("apply_basic_info".equals(name)) {
         return handleApplyBasicInfo(roomId, args);
      }
      if ("search_user_archive".equals(name) || "fetch_user_archive".equals(name)) {
         return handleUserArchive(roomId, name, args);
      }
      if ("retry_failed_role".equals(name)) {
         return handleRetryFailedRole(roomId);
      }
      if ("request_reenroll".equals(name)) {
         return handleRequestReenroll(roomId, args);
      }
      return null;
   }

   private String handleWebTool(String name, org.json.JSONObject args) throws Exception {
      return this.h.webToolHandler() == null
              ? GmAdminActionText.webToolMissing()
              : this.h.webToolHandler().handle(name, args);
   }

   private String handleListExperts(long roomId) throws Exception {
      List<AppDatabase.GmMember> members = this.h.db().listGmMembers(roomId);
      org.json.JSONArray arr = new org.json.JSONArray();
      int order = 0;
      for (AppDatabase.GmMember m : members) {
         order++;
         org.json.JSONObject o = new org.json.JSONObject();
         o.put("name", m.name == null ? "" : m.name);
         o.put("roleDesc", m.roleDesc == null ? "" : m.roleDesc);
         o.put("currentOrder", m.sortOrder > 0 ? m.sortOrder : GmAdminReadText.unranked());
         o.put("model", m.model == null ? "" : m.model);
         o.put("baseUrl", m.baseUrl == null ? "" : m.baseUrl);
         o.put("thinkLevel", GmAdminReadText.thinkLevel(m.thinkLevel));

         o.put("active", GmAdminReadText.active(m.active));
         o.put("usedMsgs", m.usedMsgs);
         o.put("usedTokens", m.usedTokens);
         o.put("canSearch", m.canSearch);
         arr.put(o);
      }

      org.json.JSONArray provs = new org.json.JSONArray();
      for (AppDatabase.GmProvider p : this.h.db().listGmProviders()) {
         org.json.JSONObject po = new org.json.JSONObject();
         po.put("name", p.name);
         po.put("baseUrl", p.baseUrl);
         po.put("models", p.models);
         provs.put(po);
      }
      org.json.JSONObject out = new org.json.JSONObject();
      out.put("experts", arr);
      out.put("providers", provs);
      out.put("total", members.size());
      return out.toString();
   }

   private String handleReadDiscussion(long roomId, org.json.JSONObject args) {
      int limit = args.optInt("limit", 60);
      if (limit <= 0 || limit > 300) limit = 60;

      boolean full = args.optBoolean("full", true);
      int maxChars = args.optInt("maxChars", 0);
      if (maxChars > 0 && maxChars < 200) maxChars = 200;
      if (maxChars > 100000) maxChars = 100000;
      long onlySeq = args.optLong("seq", 0L);
      List<AppDatabase.GmMessage> msgs = this.h.db().listGmMessages(roomId, limit);
      StringBuilder sb = new StringBuilder();
      int shown = 0;
      for (AppDatabase.GmMessage m : msgs) {
         if ("system".equals(m.kind)) continue;
         if (onlySeq > 0L && m.seq != onlySeq) continue;
         String body = AiClient.stripMarkersPublic(m.content).trim();
         if (body.isEmpty()) continue;
         if (!full && maxChars > 0 && body.length() > maxChars) {
            body = body.substring(0, maxChars) + GmAdminReadText.truncated(body.length(), m.seq);
         }
         sb.append("#").append(m.seq).append(" [").append(m.speaker).append("] ").append(body).append("\n\n");
         ++shown;
      }
      if (shown == 0) {
         return onlySeq > 0L ? GmAdminReadText.noSeq(onlySeq) : GmAdminReadText.noDiscussion();
      }
      return sb.toString();
   }

   private String handleReadPlans(long roomId) {
      List<AppDatabase.GmDoc> docs = this.h.db().listGmDocs(roomId);
      if (docs == null || docs.isEmpty()) return GmAdminReadText.noPlans();
      StringBuilder sb = new StringBuilder();
      for (AppDatabase.GmDoc d : docs) {
         sb.append(GmAdminReadText.planTitle(d.title));
         if (d.modelName != null && !d.modelName.isEmpty()) sb.append(GmAdminReadText.planModel(d.modelName));
         sb.append("\n");

         String c = this.h.db().getGmDocContent(d.id);
         sb.append(c).append("\n\n");
      }
      return sb.toString();
   }

   private String handleReadUsage(long roomId) {
      StringBuilder sb = new StringBuilder();
      long total = 0;
      for (AppDatabase.GmMember m : this.h.db().listGmMembers(roomId)) {
         total += m.usedTokens;
      }

      int usedNow = 0;
      try { usedNow = (int) this.h.estimateRoomTokens(roomId); } catch (Exception ignored) { }
      sb.append(GmAdminReadText.usageCurrent(usedNow));
      AppDatabase.GmRoom room0 = this.h.db().getGmRoom(roomId);
      if (room0 != null && room0.contextLimit > 0) {
         int pct = (int) ((long) usedNow * 100L / (long) room0.contextLimit);
         sb.append(GmAdminReadText.usageLimit(room0.contextLimit, pct));
      }
      sb.append(GmAdminReadText.usageHistory(total));
      List<AppDatabase.GmMember> ms = this.h.db().listGmMembers(roomId);
      Collections.sort(ms, (a, b) -> Long.compare(b.usedTokens, a.usedTokens));
      for (AppDatabase.GmMember m : ms) {
         sb.append(GmAdminReadText.usageMember(m.name, m.usedMsgs, m.usedTokens, m.model, m.active));
      }
      if (room0 != null) {
         sb.append(GmAdminReadText.usageLimitLine(room0.contextLimit));
      }
      sb.append(GmAdminReadText.usageFooter());
      return sb.toString();
   }

   private String handleReadFeedback(long roomId) {
      List<AppDatabase.GmFeedback> fbs = this.h.db().listGmFeedback(roomId);
      if (fbs.isEmpty()) return GmAdminReadText.noFeedback();
      StringBuilder sb = new StringBuilder();
      for (AppDatabase.GmFeedback f : fbs) {
         sb.append(GmAdminReadText.feedbackLine(f.category, f.author, f.context, f.title, f.detail));
      }
      return sb.toString();
   }

   private String handleProposeRemoveMember(long roomId, JSONObject args) throws Exception {
      return this.tail.handleProposeRemoveMember(roomId, args);
   }

   private String handleProposeOrder(long roomId, JSONObject args) {
      return this.tail.handleProposeOrder(roomId, args);
   }

   private String handleProposeMemberConfig(long roomId, JSONObject args) throws Exception {
      return this.tail.handleProposeMemberConfig(roomId, args);
   }

   private String handleReadRoleLibrary(long roomId, org.json.JSONObject args) {

      String kw = args.optString("keyword", "").trim();
      String one = args.optString("name", "").trim();
      boolean withPrompt = args.optBoolean("withPrompt", false) || !one.isEmpty() || !kw.isEmpty();
      if (!one.isEmpty()) return describeSingleRole(roomId, one);

      StringBuilder sb = new StringBuilder();
      int total = appendDevRoleSection(sb, kw, withPrompt);
      total += appendExpertSection(sb, kw, withPrompt);
      total += appendPersonaSection(sb, kw, withPrompt);
      if (total == 0) {
         return GmAdminReadText.libraryEmpty(kw);
      }
      appendRoleLibraryFooter(sb, total, withPrompt);
      return sb.toString();
   }

   /** 按名字查一位角色：内置库优先，其次本群成员。 */
   private String describeSingleRole(long roomId, String one) {
         String[] lib = this.h.lookupRoleInLibraries(one);
         if (lib == null) {

            for (AppDatabase.GmMember m : this.h.db().listGmMembers(roomId)) {
               if (m.name != null && m.name.equals(one)) {
                  return GmAdminReadText.memberRole(one, m.roleDesc, m.prompt);
               }
            }
            return GmAdminReadText.roleNotFound(one);
         }
         String prompt = this.h.resolveLibraryPrompt(one, lib[2], lib[0]);
         return GmAdminReadText.roleDetail(one, lib[1], lib[0], prompt);
   }

   /** 内置开发角色段：表头 + 逐条（可选带完整提示词）。 */
   private int appendDevRoleSection(StringBuilder sb, String kw, boolean withPrompt) {
      int n = 0;
      sb.append(GmAdminReadText.devHeader(DevRoleLibrary.DEV_ROLES.length));
      for (String[] r : DevRoleLibrary.DEV_ROLES) {
         if (r == null || r.length < 3) continue;
         String nm = r[0] == null ? "" : r[0];
         String desc = r[2] == null ? "" : r[2];
         if (!kw.isEmpty() && !nm.contains(kw) && !desc.contains(kw)) continue;
         sb.append(GmAdminReadText.roleLine(nm, desc));
         if (withPrompt) sb.append(GmAdminReadText.promptLine(
                 this.h.resolveLibraryPrompt(nm, "@@ASSET:" + (r.length > 3 ? r[3] : ""), desc)));
         ++n;
      }
      return n;
   }

   /** 内置专家段：表头 + 逐条（提示词直接取第 4 列）。 */
   private int appendExpertSection(StringBuilder sb, String kw, boolean withPrompt) {
      int n = 0;
      sb.append(GmAdminReadText.expertHeader(ExpertLibrary.EXPERTS.length));
      for (String[] e : ExpertLibrary.EXPERTS) {
         if (e == null || e.length < 3) continue;
         String nm = e[0] == null ? "" : e[0];
         String desc = e[2] == null ? "" : e[2];
         if (!kw.isEmpty() && !nm.contains(kw) && !desc.contains(kw)) continue;
         sb.append(GmAdminReadText.roleLine(nm, desc));
         if (withPrompt) sb.append(GmAdminReadText.promptLine(e.length > 3 ? e[3] : ""));
         ++n;
      }
      return n;
   }

   /** 内置人格段：表头 + 逐条（可选带完整提示词）。 */
   private int appendPersonaSection(StringBuilder sb, String kw, boolean withPrompt) {
      int n = 0;
      sb.append(GmAdminReadText.personaHeader(PersonaLibrary.CELEBRITY_PERSONAS.length));
      for (String[] p : PersonaLibrary.CELEBRITY_PERSONAS) {
         if (p == null || p.length < 3) continue;
         String nm = p[0] == null ? "" : p[0];
         String desc = p[2] == null ? "" : p[2];
         if (!kw.isEmpty() && !nm.contains(kw) && !desc.contains(kw)) continue;
         sb.append(GmAdminReadText.roleLine(nm, desc));
         if (withPrompt) sb.append(GmAdminReadText.promptLine(
                 this.h.resolveLibraryPrompt(nm, "@@ASSET:" + (p.length > 3 ? p[3] : ""), desc)));
         ++n;
      }
      return n;
   }

   /** 无关键词时的收尾：全量说明 + 下一步指令。 */
   private void appendRoleLibraryFooter(StringBuilder sb, int total, boolean withPrompt) {
      if (!withPrompt) {

         sb.append(GmAdminReadText.libraryFooter(total));
      }
   }

   private String handleProposeAddMember(long roomId, JSONObject args) {
      return this.tail.handleProposeAddMember(roomId, args);
   }

   private String handleReadQuestions(long roomId) {
      return this.tail.handleReadQuestions(roomId);
   }

   private String handleReadProgress(long roomId) {
      return this.tail.handleReadProgress(roomId);
   }

   private String handleReadExpertDetail(long roomId, JSONObject args) {
      return this.tail.handleReadExpertDetail(roomId, args);
   }

   private String handleReadAnomalies(long roomId, JSONObject args) {
      return this.tail.handleReadAnomalies(roomId, args);
   }

   private String handleReadBasicInfo(long roomId) {
      return this.tail.handleReadBasicInfo(roomId);
   }

   private String handleApplyBasicInfo(long roomId, JSONObject args) {
      return this.tail.handleApplyBasicInfo(roomId, args);
   }

   private String handleUserArchive(long roomId, String name, JSONObject args) throws Exception {
      return this.tail.handleUserArchive(roomId, name, args);
   }

   private String handleRetryFailedRole(long roomId) {
      return this.tail.handleRetryFailedRole(roomId);
   }

   private String handleRequestReenroll(long roomId, JSONObject args) throws Exception {
      return this.tail.handleRequestReenroll(roomId, args);
   }

}
