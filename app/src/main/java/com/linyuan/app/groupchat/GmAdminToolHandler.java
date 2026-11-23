package com.linyuan.app.groupchat;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.assistant.DevRoleLibrary;
import com.linyuan.app.assistant.ExpertLibrary;
import com.linyuan.app.assistant.PersonaLibrary;
import com.linyuan.app.data.AppDatabase;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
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

   GmAdminToolHandler(Host h) {
      this.h = h;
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
      return GmAdminActionText.unknownTool(name);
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

   private String handleProposeRemoveMember(long roomId, org.json.JSONObject args) throws Exception {

      String raw = args.optString("names", "");
      if (raw.trim().isEmpty()) raw = args.optString("name", "");
      List<String> names = new ArrayList<>();
      for (String p : raw.split("[\\n,，、|;；]+")) {
         String s = p.trim();
         if (!s.isEmpty()) names.add(s);
      }
      if (names.isEmpty()) return GmAdminActionText.namesRequired();
      List<AppDatabase.GmMember> members = this.h.db().listGmMembers(roomId);
      org.json.JSONArray arr = new org.json.JSONArray();
      List<String> rejected = new ArrayList<>();
      List<String> missing = new ArrayList<>();
      for (String n : names) {
         AppDatabase.GmMember hit = null;
         for (AppDatabase.GmMember m : members) {
            if (m.name != null && m.name.equals(n)) { hit = m; break; }
         }
         if (hit == null) { missing.add(n); continue; }
         if (hit.isDefault) { rejected.add(n); continue; }
         org.json.JSONObject o = new org.json.JSONObject();
         o.put("memberId", hit.id);
         o.put("name", hit.name == null ? "" : hit.name);
         arr.put(o);
      }
      if (arr.length() == 0) {
         return GmAdminActionText.removeError(rejected, missing);
      }
      String summary = args.optString("summary", "").trim();
      List<String> nmNames = new ArrayList<>();
      for (int i = 0; i < arr.length(); i++) {
         nmNames.add(arr.optJSONObject(i).optString("name"));
      }
      String nmList = GmAdminActionText.joinDun(nmNames);
      this.h.db().insertGmAdminProposal(roomId, "remove_member", arr.toString(),
              summary.isEmpty() ? GmAdminActionText.removeSummary(nmList) : summary);
      StringBuilder ok = new StringBuilder(GmAdminActionText.removeOk(arr.length(), nmList));
      if (!rejected.isEmpty()) {
         ok.append(GmAdminActionText.removeBuiltinTail(GmText.joinNames(rejected, 20)));
      }
      if (!missing.isEmpty()) {
         ok.append(GmAdminActionText.removeMissingTail(GmText.joinNames(missing, 20)));
      }
      return ok.toString();
   }

   private String handleProposeOrder(long roomId, org.json.JSONObject args) {
      String raw = args.optString("order", "");
      String summary = args.optString("summary", "");
      List<String> names = new ArrayList<>();
      for (String p : raw.split("[\\n,，、|;；]+")) {
         String s = p.trim();
         if (!s.isEmpty()) names.add(s);
      }
      if (names.isEmpty()) return GmAdminActionText.orderRequired();
      List<AppDatabase.GmMember> members = this.h.db().listGmMembers(roomId);
      List<String> matched = new ArrayList<>();
      List<String> unmatched = new ArrayList<>();
      for (String n : names) {
         boolean ok = false;
         for (AppDatabase.GmMember m : members) {
            if (m.name != null && m.name.equals(n)) { matched.add(n); ok = true; break; }
         }
         if (!ok) unmatched.add(n);
      }
      if (matched.isEmpty()) {
         return GmAdminActionText.orderNoMatch(raw.replace("\"", ""));
      }
      org.json.JSONArray arr = new org.json.JSONArray(matched);
      this.h.db().insertGmAdminProposal(roomId, "order", arr.toString(),
              summary.isEmpty() ? GmAdminActionText.orderSummary(matched.size()) : summary);
      StringBuilder msg = new StringBuilder(
              GmAdminActionText.orderOk(matched.size(), GmText.joinNames(matched, 40)));
      if (!unmatched.isEmpty()) {
         msg.append(GmAdminActionText.orderIgnored(GmText.joinNames(unmatched, 20)));
      }
      msg.append(GmAdminActionText.allowHint());
      return msg.toString();
   }

   private String handleProposeMemberConfig(long roomId, org.json.JSONObject args) throws Exception {
      String raw = args.optString("changes", "");
      String summary = args.optString("summary", "");
      List<AppDatabase.GmMember> members = this.h.db().listGmMembers(roomId);
      org.json.JSONArray arr = new org.json.JSONArray();
      List<String> human = new ArrayList<>();
      List<String> bad = new ArrayList<>();
      for (String line : raw.split("\\r?\\n")) {
         MemberChange ch = buildMemberChange(line, members, bad);
         if (ch == null) continue;
         arr.put(ch.json);
         human.add(ch.human);
      }
      if (arr.length() == 0) {
         return GmAdminActionText.configNoApply(GmText.joinNames(bad, 10));
      }
      this.h.db().insertGmAdminProposal(roomId, "member_config", arr.toString(),
              summary.isEmpty() ? GmAdminActionText.configSummary(arr.length()) : summary);
      StringBuilder msg = new StringBuilder(
              GmAdminActionText.configOk(GmText.joinNames(human, 20)));
      if (!bad.isEmpty()) {
         msg.append(GmAdminActionText.configSkipped(GmText.joinNames(bad, 10)));
      }
      msg.append(GmAdminActionText.allowHint());
      return msg.toString();
   }

   /** 一条「专家名|字段|新值」的解析结果。 */
   private static final class MemberChange {
      final org.json.JSONObject json;
      final String human;

      MemberChange(org.json.JSONObject json, String human) {
         this.json = json;
         this.human = human;
      }
   }

   /** 解析一行变更：字段名、成员、服务商解析失败都记进 bad 并返回 null。 */
   private MemberChange buildMemberChange(String line, List<AppDatabase.GmMember> members, List<String> bad) throws Exception {
      String s = line.trim();
      if (s.isEmpty()) return null;
      String[] parts = s.split("\\|");
      if (parts.length < 3) { bad.add(s); return null; }
      String nm = parts[0].trim(), field = parts[1].trim().toLowerCase(java.util.Locale.ROOT), val = parts[2].trim();
      AppDatabase.GmMember hit = null;
      for (AppDatabase.GmMember m : members) {
         if (m.name != null && m.name.equals(nm)) { hit = m; break; }
      }
      if (hit == null) { bad.add(nm); return null; }
      String label, value = val;
      if ("provider".equals(field)) {

         String found = lookupProviderValue(val, bad);
         if (found == null) return null;
         value = found;
         label = GmAdminActionText.fieldProvider();
      } else if ("model".equals(field)) {
         label = GmAdminActionText.fieldModel();
      } else if ("think".equals(field)) {
         label = GmAdminActionText.fieldThink();
      } else if ("active".equals(field)) {
         label = GmAdminActionText.fieldActive();
         value = GmAdminActionText.activeValue(val);
      } else {
         bad.add(GmAdminActionText.unknownField(s));
         return null;
      }
      org.json.JSONObject o = new org.json.JSONObject();
      o.put("memberId", hit.id);
      o.put("name", hit.name);
      o.put("field", field);
      o.put("value", value);
      o.put("label", label);
      return new MemberChange(o, GmAdminActionText.changeSummary(hit.name, label, val));
   }

   /** 服务商名 → baseUrl|apiKey；找不到记 bad 并返回 null。 */
   private String lookupProviderValue(String pname, List<String> bad) {
      String found = null;
      for (AppDatabase.GmProvider p : this.h.db().listGmProviders()) {
         if (p.name != null && p.name.equals(pname)) {
            found = p.baseUrl + "|" + (p.apiKey == null ? "" : p.apiKey);
            break;
         }
      }
      if (found == null) { bad.add(GmAdminActionText.providerMissing(pname)); }
      return found;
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

   private String handleProposeAddMember(long roomId, org.json.JSONObject args) {

      org.json.JSONArray arr = new org.json.JSONArray();
      org.json.JSONArray many = args.optJSONArray("members");
      if (many != null && many.length() > 0) {
         for (int i = 0; i < many.length(); i++) {
            org.json.JSONObject src = many.optJSONObject(i);
            if (src == null) continue;
            org.json.JSONObject o = this.h.buildAddMemberPayloadJson(src);
            if (o != null) arr.put(o);
         }
      } else {
         org.json.JSONObject o = this.h.buildAddMemberPayloadJson(args);
         if (o != null) arr.put(o);
      }
      if (arr.length() == 0) {
         return GmAdminActionText.addNone();
      }
      List<String> addNames = new ArrayList<>();
      for (int i = 0; i < arr.length(); i++) {
         addNames.add(arr.optJSONObject(i).optString("name", ""));
      }
      String nm = GmAdminActionText.joinDun(addNames);
      this.h.db().insertGmAdminProposal(roomId, "add_member", arr.toString(),
              GmProposalBuilder.summaryFor(arr.length(), nm, args.optString("summary", "")));

      int celebCnt = 0;
      for (int i = 0; i < arr.length(); i++) {
         org.json.JSONObject io2 = arr.optJSONObject(i);
         if (io2 != null && GmProposalBuilder.isCelebrityRole(io2.optString("name", ""))) ++celebCnt;
      }
      StringBuilder out = new StringBuilder(GmAdminActionText.addOk(arr.length(), nm));
      out.append(arr.length() > 1 ? GmAdminActionText.addMulti() : GmAdminActionText.addSingle());
      if (celebCnt > 0) {
         out.append(GmAdminActionText.celebrityNote(celebCnt));
      }
      return out.toString();
   }

   private String handleReadQuestions(long roomId) {
      StringBuilder sb = new StringBuilder();
      sb.append(GmAdminReadText.questionsHeader());

      List<AppDatabase.GmInquiryItem> unanswered = new ArrayList<>();
      try { unanswered = this.h.db().listGmUnansweredQuestions(roomId); } catch (Exception ignored) { }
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
            if (inq == null || inq.items == null) continue;
            for (AppDatabase.GmInquiryItem it : inq.items) {
               if (it == null || it.answer == null || it.answer.trim().isEmpty()) continue;
               ++answered;
               sb.append(GmAdminReadText.answerLine(answered, it.asker,
                       it.question == null ? "" : it.question.trim(), it.answer.trim()));
            }
         }
      } catch (Exception ignored) { }
      if (answered == 0) sb.append(GmAdminReadText.none());
      sb.append(GmAdminReadText.questionsTotal(unanswered.size(), answered));
      return sb.toString();
   }

   private String handleReadProgress(long roomId) {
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
            if (!m.active) continue;

            sb.append(GmAdminReadText.memberLine(m.name, m.confirmedRound));
         }
      } catch (Exception ignored) { }
      sb.append(GmAdminReadText.progressWarn());
      sb.append(GmAdminReadText.progressResetWarn());
      return sb.toString();
   }

   private String handleReadExpertDetail(long roomId, org.json.JSONObject args) {
      String wantName = args.optString("name", "").trim();
      List<AppDatabase.GmMember> ms = this.h.db().listGmMembers(roomId);
      StringBuilder sb = new StringBuilder();
      if (wantName.isEmpty()) {

         sb.append(GmAdminReadText.usageSummaryHeader());
         List<AppDatabase.GmMember> sorted = new ArrayList<>(ms);
         java.util.Collections.sort(sorted, (a, b) ->
                 Long.compare(b.usedTokens, a.usedTokens));
         for (AppDatabase.GmMember m : sorted) {
            if (m.usedTokens <= 0) continue;
            sb.append(GmAdminReadText.usageSummaryLine(m.name, m.usedMsgs, m.usedTokens, m.active));
         }
         sb.append(GmAdminReadText.detailHint());
         return sb.toString();
      }
      AppDatabase.GmMember target = null;
      for (AppDatabase.GmMember m : ms) {
         if (m.name != null && m.name.equals(wantName)) { target = m; break; }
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
         if (m.memberId != target.id) continue;
         ++idx;
         String body = AiClient.stripMarkersPublic(m.content);
         boolean suspicious = GmText.isLikelyDegenerate(body);
         sb.append(GmAdminReadText.messageLine(m.seq, m.isThought, body.length(),
                 m.tokens, m.durationMs, suspicious));
      }
      if (idx == 0) sb.append(GmAdminReadText.noMessages());
      return sb.toString();
   }

   private String handleReadAnomalies(long roomId, org.json.JSONObject args) {
      int limit = args.optInt("limit", 30);
      if (limit <= 0 || limit > 200) limit = 30;
      List<AppDatabase.GmAnomaly> list = this.h.db().listGmAnomalies(roomId, limit);
      if (list.isEmpty()) return GmAdminReadText.noAnomalies();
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

   private String handleReadBasicInfo(long roomId) {
      return this.h.adminReadBasicInfo(roomId);
   }

   private String handleApplyBasicInfo(long roomId, org.json.JSONObject args) {
      return this.h.adminApplyBasicInfo(roomId, args);
   }

   private String handleUserArchive(long roomId, String name, org.json.JSONObject args) throws Exception {
      return this.h.handleGroupTool(roomId, name, args, GmAdminActionText.adminRole());
   }

   private String handleRetryFailedRole(long roomId) {
      String failed = this.h.pendingFailureRoleName(roomId);
      if (failed == null) {
         return GmAdminActionText.noFailure();
      }
      try {

         this.h.adminApprovedRetry().add(roomId);
         this.h.db().setGmRoomBlockedUntil(roomId, 0L);
         final boolean wasRunning = this.h.isRoomRunning(roomId);
         if (wasRunning) {
            this.h.postToUi(() -> this.h.refreshStartButton());
         } else {
            this.h.adminApprovedRetry().remove(roomId);
            this.h.postToUi(this.h::startDiscussion);
         }
         this.h.logInfo("VC_GM", GmAdminActionText.retryLog(failed, wasRunning));
         this.h.db().insertGmAnomaly(roomId, 0, 0L, GmAdminActionText.adminRole(), "admin_retry",
                 GmAdminActionText.retryAnomaly(failed, wasRunning), null);
         return GmAdminActionText.retryOk(failed);
      } catch (Exception e) {
         this.h.adminApprovedRetry().remove(roomId);
         return GmAdminActionText.retryFailed(e.getMessage());
      }
   }

   private String handleRequestReenroll(long roomId, org.json.JSONObject args) throws Exception {
      String raw = args.optString("names", "");
      String reason = args.optString("reason", "").trim();
      List<AppDatabase.GmMember> pool = this.h.db().listGmMembers(roomId);
      List<String> done = new ArrayList<>();
      List<String> bad = new ArrayList<>();
      List<String> alreadyOpen = new ArrayList<>();
      for (String line : raw.split("[\\r\\n、,，;；]+")) {
         String nm = line.trim();
         if (nm.isEmpty()) continue;
         AppDatabase.GmMember hit = null;
         for (AppDatabase.GmMember m : pool) {
            if (m.name != null && m.name.equals(nm)) { hit = m; break; }
         }
         if (hit == null) { bad.add(nm); continue; }
         if (!hit.active) { bad.add(GmAdminActionText.inactive(nm)); continue; }
         if (hit.confirmedRound <= 0) { alreadyOpen.add(nm); continue; }
         this.h.db().setGmMemberConfirmedRound(hit.id, 0);
         done.add(nm);
      }
      if (!done.isEmpty()) {

         String msg = GmAdminActionText.reenrollMessage(done.size(),
                 GmAdminActionText.joinDun(done), reason);
         this.h.db().insertGmMessage(roomId, 0L, GmShellText.systemRole(), "\ud83d\udd01", msg, false, "system", 0);
         this.h.postRenderChat();
      }
      org.json.JSONObject out = new org.json.JSONObject();
      out.put("success", true);
      out.put("reenrolled", new org.json.JSONArray(done));
      if (!alreadyOpen.isEmpty()) out.put("alreadyUnconfirmed", new org.json.JSONArray(alreadyOpen));
      if (!bad.isEmpty()) out.put("notFound", new org.json.JSONArray(bad));
      out.put("note", done.isEmpty()
              ? GmAdminActionText.reenrollNone()
              : GmAdminActionText.reenrollDone());
      return out.toString();
   }

}
