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
      return "{\"success\":false,\"error\":\"未知工具 " + name + "\"}";
   }

   private String handleWebTool(String name, org.json.JSONObject args) throws Exception {
      return this.h.webToolHandler() == null
              ? "{\"success\":false,\"error\":\"联网工具未配置\"}"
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
         o.put("currentOrder", m.sortOrder > 0 ? m.sortOrder : "未排（按内置职能规则）");
         o.put("model", m.model == null ? "" : m.model);
         o.put("baseUrl", m.baseUrl == null ? "" : m.baseUrl);
         o.put("thinkLevel", m.thinkLevel + "（0关1轻度2中3高4极高5Ultra）");

         o.put("active", m.active ? "参与讨论" : "未参与");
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
            body = body.substring(0, maxChars) + "…（原文共 " + body.length()
                    + " 字，要看全用 read_discussion(full=true, seq=" + m.seq + ")）";
         }
         sb.append("#").append(m.seq).append(" [").append(m.speaker).append("] ").append(body).append("\n\n");
         ++shown;
      }
      if (shown == 0) {
         return onlySeq > 0L ? ("没有找到编号 #" + onlySeq + " 的发言。") : "（群里还没有发言）";
      }
      return sb.toString();
   }

   private String handleReadPlans(long roomId) {
      List<AppDatabase.GmDoc> docs = this.h.db().listGmDocs(roomId);
      if (docs == null || docs.isEmpty()) return "（还没有导出过方案）";
      StringBuilder sb = new StringBuilder();
      for (AppDatabase.GmDoc d : docs) {
         sb.append("【").append(d.title == null ? "方案" : d.title).append("】");
         if (d.modelName != null && !d.modelName.isEmpty()) sb.append("（模型：").append(d.modelName).append("）");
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
      sb.append("【当前上下文占用】约 ").append(usedNow).append(" token");
      AppDatabase.GmRoom room0 = this.h.db().getGmRoom(roomId);
      if (room0 != null && room0.contextLimit > 0) {
         int pct = (int) ((long) usedNow * 100L / (long) room0.contextLimit);
         sb.append("（占上限 ").append(room0.contextLimit).append(" 的 ").append(pct).append("%）");
      }
      sb.append("\n【历史累计消耗】").append(total).append(" token"
              + "（这是**账单总额**，从讨论开始到现在一共花掉的，"
              + "与「还能装多少」无关；不要拿它去和上限比）\n\n各专家明细（按累计消耗降序）：\n");
      List<AppDatabase.GmMember> ms = this.h.db().listGmMembers(roomId);
      Collections.sort(ms, (a, b) -> Long.compare(b.usedTokens, a.usedTokens));
      for (AppDatabase.GmMember m : ms) {
         sb.append("· ").append(m.name)
                 .append("　发言 ").append(m.usedMsgs).append(" 次")
                 .append("　消耗 ").append(m.usedTokens).append(" tok")
                 .append("　模型 ").append(m.model == null ? "-" : m.model)
                 .append("　").append(m.active ? "参与讨论" : "未参与").append("\n");
      }
      if (room0 != null) {
         sb.append("\n上下文上限 ").append(room0.contextLimit).append(" tok");
      }
      sb.append("\n\n（判断「上下文是不是快满了」只看上面的**当前上下文占用**；"
              + "累计消耗是历史账单。想看某位专家是否在浪费 token，用 read_expert_detail 看逐条明细。）");
      return sb.toString();
   }

   private String handleReadFeedback(long roomId) {
      List<AppDatabase.GmFeedback> fbs = this.h.db().listGmFeedback(roomId);
      if (fbs.isEmpty()) return "（专家还没有提交反馈）";
      StringBuilder sb = new StringBuilder();
      for (AppDatabase.GmFeedback f : fbs) {
         sb.append("[").append(f.category).append("] ").append(f.author)
                 .append(f.context == null || f.context.isEmpty() ? "" : " " + f.context)
                 .append("\n  ").append(f.title);
         if (f.detail != null && !f.detail.isEmpty()) sb.append("\n  ").append(f.detail);
         sb.append("\n\n");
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
      if (names.isEmpty()) return "{\"success\":false,\"error\":\"names 不能为空（要移除的角色名，用 list_experts 的准确名字）\"}";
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
         StringBuilder err = new StringBuilder("{\"success\":false,\"error\":\"没有可移除的角色");
         if (!rejected.isEmpty()) err.append("；").append(GmText.joinNames(rejected, 20)).append(" 是内置角色，不能删除（角色库是固定的）");
         if (!missing.isEmpty()) err.append("；").append(GmText.joinNames(missing, 20)).append(" 不在本群里");
         err.append("。\"}");
         return err.toString();
      }
      String summary = args.optString("summary", "").trim();
      StringBuilder nmList = new StringBuilder();
      for (int i = 0; i < arr.length(); i++) {
         if (i > 0) nmList.append("、");
         nmList.append(arr.optJSONObject(i).optString("name"));
      }
      this.h.db().insertGmAdminProposal(roomId, "remove_member", arr.toString(),
              summary.isEmpty() ? ("移除角色：" + nmList) : summary);
      StringBuilder ok = new StringBuilder("已提交提案（等用户点「✔ 允许」后生效）：移除 "
              + arr.length() + " 位角色 —— " + nmList
              + "。历史发言会保留，角色库不受影响。");
      if (!rejected.isEmpty()) ok.append(" 注意：").append(GmText.joinNames(rejected, 20)).append(" 是内置角色，不能删除。");
      if (!missing.isEmpty()) ok.append(" 另有 ").append(GmText.joinNames(missing, 20)).append(" 不在本群里。");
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
      if (names.isEmpty()) return "{\"success\":false,\"error\":\"order 不能为空\"}";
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
         return "{\"success\":false,\"error\":\"名字一个都没匹配上，请用 list_experts 返回的准确名字。"
                 + "你给的：" + raw.replace("\"", "") + "\"}";
      }
      org.json.JSONArray arr = new org.json.JSONArray(matched);
      this.h.db().insertGmAdminProposal(roomId, "order", arr.toString(),
              summary.isEmpty() ? "调整 " + matched.size() + " 位专家的发言顺序" : summary);
      StringBuilder msg = new StringBuilder("已提交提案（等你确认）：把 ")
              .append(matched.size()).append(" 位专家改为这个顺序：")
              .append(GmText.joinNames(matched, 40));
      if (!unmatched.isEmpty()) {
         msg.append("\n⚠️ 这些名字没匹配上、已忽略：").append(GmText.joinNames(unmatched, 20));
      }
      msg.append("\n请在上面点「✔ 允许」后生效。");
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
         return "{\"success\":false,\"error\":\"没有一条能应用，请检查格式（专家名|字段|新值）。问题行："
                 + GmText.joinNames(bad, 10) + "\"}";
      }
      this.h.db().insertGmAdminProposal(roomId, "member_config", arr.toString(),
              summary.isEmpty() ? "调整 " + arr.length() + " 项专家配置" : summary);
      StringBuilder msg = new StringBuilder("已提交提案（等你确认）：").append(GmText.joinNames(human, 20));
      if (!bad.isEmpty()) msg.append("\n⚠️ 这些没处理：").append(GmText.joinNames(bad, 10));
      msg.append("\n请在上面点「✔ 允许」后生效。");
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
         label = "服务商";
      } else if ("model".equals(field)) {
         label = "模型";
      } else if ("think".equals(field)) {
         label = "思考档位";
      } else if ("active".equals(field)) {
         label = "参与讨论";
         value = ("1".equals(val) || "参与讨论".equals(val)) ? "1" : "0";
      } else {
         bad.add(s + "（字段不认识）");
         return null;
      }
      org.json.JSONObject o = new org.json.JSONObject();
      o.put("memberId", hit.id);
      o.put("name", hit.name);
      o.put("field", field);
      o.put("value", value);
      o.put("label", label);
      return new MemberChange(o, hit.name + "的" + label + "→" + val);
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
      if (found == null) { bad.add(pname + "（服务商不存在）"); }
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
         return "（角色库里没有匹配「" + kw + "」的角色。可以换关键词，或直接用 name+roleDesc+prompt 自定义一个。）";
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
                  return "【" + one + "】（本群成员，非内置库角色）\n"
                          + "定位：" + (m.roleDesc == null ? "" : m.roleDesc) + "\n"
                          + "提示词：\n" + (m.prompt == null ? "（空）" : m.prompt);
               }
            }
            return "（角色库里没有叫「" + one + "」的角色。用 keyword 模糊找，或 list_experts 看本群成员。）";
         }
         String prompt = this.h.resolveLibraryPrompt(one, lib[2], lib[0]);
         return "【" + one + "】头像 " + lib[1] + "\n定位：" + lib[0] + "\n完整提示词：\n" + prompt;
   }

   /** 内置开发角色段：表头 + 逐条（可选带完整提示词）。 */
   private int appendDevRoleSection(StringBuilder sb, String kw, boolean withPrompt) {
      int n = 0;
      sb.append("=== 内置开发角色（").append(DevRoleLibrary.DEV_ROLES.length).append(" 个）===\n");
      for (String[] r : DevRoleLibrary.DEV_ROLES) {
         if (r == null || r.length < 3) continue;
         String nm = r[0] == null ? "" : r[0];
         String desc = r[2] == null ? "" : r[2];
         if (!kw.isEmpty() && !nm.contains(kw) && !desc.contains(kw)) continue;
         sb.append("· ").append(nm).append("：").append(desc).append("\n");
         if (withPrompt) sb.append("  提示词：").append(this.h.resolveLibraryPrompt(nm, "@@ASSET:" + (r.length > 3 ? r[3] : ""), desc)).append("\n");
         ++n;
      }
      return n;
   }

   /** 内置专家段：表头 + 逐条（提示词直接取第 4 列）。 */
   private int appendExpertSection(StringBuilder sb, String kw, boolean withPrompt) {
      int n = 0;
      sb.append("\n=== 内置专家（").append(ExpertLibrary.EXPERTS.length).append(" 个）===\n");
      for (String[] e : ExpertLibrary.EXPERTS) {
         if (e == null || e.length < 3) continue;
         String nm = e[0] == null ? "" : e[0];
         String desc = e[2] == null ? "" : e[2];
         if (!kw.isEmpty() && !nm.contains(kw) && !desc.contains(kw)) continue;
         sb.append("· ").append(nm).append("：").append(desc).append("\n");
         if (withPrompt) sb.append("  提示词：").append(e.length > 3 ? e[3] : "").append("\n");
         ++n;
      }
      return n;
   }

   /** 内置人格段：表头 + 逐条（可选带完整提示词）。 */
   private int appendPersonaSection(StringBuilder sb, String kw, boolean withPrompt) {
      int n = 0;
      sb.append("\n=== 内置人格（").append(PersonaLibrary.CELEBRITY_PERSONAS.length).append(" 个）===\n");
      for (String[] p : PersonaLibrary.CELEBRITY_PERSONAS) {
         if (p == null || p.length < 3) continue;
         String nm = p[0] == null ? "" : p[0];
         String desc = p[2] == null ? "" : p[2];
         if (!kw.isEmpty() && !nm.contains(kw) && !desc.contains(kw)) continue;
         sb.append("· ").append(nm).append("：").append(desc).append("\n");
         if (withPrompt) sb.append("  提示词：").append(this.h.resolveLibraryPrompt(nm, "@@ASSET:" + (p.length > 3 ? p[3] : ""), desc)).append("\n");
         ++n;
      }
      return n;
   }

   /** 无关键词时的收尾：全量说明 + 下一步指令。 */
   private void appendRoleLibraryFooter(StringBuilder sb, int total, boolean withPrompt) {
      if (!withPrompt) {

         sb.append("\n共 ").append(total).append(" 个角色 —— **这就是全量清单**，没有省略任何一位。\n")
           .append("下一步：① 从上面挑出你打算加的人（名字必须一字不差）；")
           .append("② 想看某位的**完整提示词**、判断他会不会干这个活，"
                   + "再调 read_role_library 并传 name=那位角色的名字；")
           .append("③ 看完用 propose_add_member 提交提案。");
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
         return "{\"success\":false,\"error\":\"没有可添加的角色。用 name（单人）或 members（多人数组，每项 {name}）参数。\"}";
      }
      StringBuilder names = new StringBuilder();
      for (int i = 0; i < arr.length(); i++) {
         if (i > 0) names.append("、");
         names.append(arr.optJSONObject(i).optString("name", ""));
      }
      String nm = names.toString();
      this.h.db().insertGmAdminProposal(roomId, "add_member", arr.toString(),
              GmProposalBuilder.summaryFor(arr.length(), nm, args.optString("summary", "")));

      int celebCnt = 0;
      for (int i = 0; i < arr.length(); i++) {
         org.json.JSONObject io2 = arr.optJSONObject(i);
         if (io2 != null && GmProposalBuilder.isCelebrityRole(io2.optString("name", ""))) ++celebCnt;
      }
      return "已提交提案（等用户点「✔ 允许」后一次性生效）：添加 " + arr.length() + " 位角色 —— " + nm + "。"
              + (arr.length() > 1 ? "无需逐个确认，用户点一次即可全部加入。" : "请用户在上方点「✔ 允许」后生效。")
              + (celebCnt > 0 ? "（其中 " + celebCnt + " 位是名人思维，进群后默认待命，需要用户在成员页打开才参与讨论。）" : "");
   }

   private String handleReadQuestions(long roomId) {
      StringBuilder sb = new StringBuilder();
      sb.append("本群提问账本（**权威数据**，与专家自述不符时一律以此为准）：\n\n");

      List<AppDatabase.GmInquiryItem> unanswered = new ArrayList<>();
      try { unanswered = this.h.db().listGmUnansweredQuestions(roomId); } catch (Exception ignored) { }
      sb.append("【还没被用户回答的：").append(unanswered.size()).append(" 条】\n");
      if (unanswered.isEmpty()) {
         sb.append("（无）\n");
      } else {
         for (int i = 0; i < unanswered.size(); i++) {
            AppDatabase.GmInquiryItem q = unanswered.get(i);
            sb.append(i + 1).append(". [").append(q.asker).append("] ")
              .append(q.question == null ? "" : q.question.trim()).append("\n");
         }

      }

      sb.append("\n【已经得到用户回答的】\n");
      int answered = 0;
      try {
         for (AppDatabase.GmInquiry inq : this.h.db().listGmInquiries(roomId)) {
            if (inq == null || inq.items == null) continue;
            for (AppDatabase.GmInquiryItem it : inq.items) {
               if (it == null || it.answer == null || it.answer.trim().isEmpty()) continue;
               ++answered;
               sb.append(answered).append(". [").append(it.asker).append("] ")
                 .append(it.question == null ? "" : it.question.trim()).append("\n")
                 .append("   用户回答：").append(it.answer.trim()).append("\n");
            }
         }
      } catch (Exception ignored) { }
      if (answered == 0) sb.append("（无）\n");
      sb.append("\n合计：待答 ").append(unanswered.size()).append(" 条，已回答 ").append(answered).append(" 条。");
      return sb.toString();
   }

   private String handleReadProgress(long roomId) {
      Convergence c = this.h.computeConvergence(roomId, this.h.roomRuns().get(roomId));
      StringBuilder sb = new StringBuilder();
      sb.append("本群讨论进度（**权威数据**，与用户界面上看到的数字同源）：\n\n");
      sb.append("【汇总】参战 ").append(c.active).append(" 人 · 已确认 ")
        .append(c.confirmed).append(" 人（**全员确认才是讨论结束**）\n");
      if (!c.notConfirmed.isEmpty()) {
         sb.append("还没确认（").append(c.notConfirmed.size()).append(" 人）：")
           .append(GmText.joinNames(c.notConfirmed, 20)).append("\n");
      } else {
         sb.append("还没确认：（无，全员已确认）\n");
      }
      sb.append("\n【逐人明细】\n");
      try {
         for (AppDatabase.GmMember m : this.h.db().listGmMembers(roomId)) {
            if (!m.active) continue;

            sb.append("· ").append(m.name).append("：")
              .append(m.confirmedRound > 0
                      ? ("已确认（第 " + m.confirmedRound + " 轮）")
                      : "未确认").append("\n");
         }
      } catch (Exception ignored) { }
      sb.append("\n⚠️ 判断依据：确认状态取自**系统登记**（由 confirm_convergence 工具写入，用户界面底部的「✅ 确认 N/M」就是它）。专家发言里说「我认可了 / 我已确认」只代表他**自己以为**确认了 —— 若与上面的登记不符，一律以本工具为准。");
      sb.append("\n⚠️ 用户发的群消息**不会**再自动重置任何人的确认状态（旧规则已废除）。"
              + "如果用户发了一条重要消息、希望某些专家重新过一遍，"
              + "用 request_reenroll 把名单写上去（名单以用户说的为准）。");
      return sb.toString();
   }

   private String handleReadExpertDetail(long roomId, org.json.JSONObject args) {
      String wantName = args.optString("name", "").trim();
      List<AppDatabase.GmMember> ms = this.h.db().listGmMembers(roomId);
      StringBuilder sb = new StringBuilder();
      if (wantName.isEmpty()) {

         sb.append("全群用量摘要（按累计 token 降序）：\n");
         List<AppDatabase.GmMember> sorted = new ArrayList<>(ms);
         java.util.Collections.sort(sorted, (a, b) ->
                 Long.compare(b.usedTokens, a.usedTokens));
         for (AppDatabase.GmMember m : sorted) {
            if (m.usedTokens <= 0) continue;
            sb.append("· ").append(m.name).append("：发言 ").append(m.usedMsgs)
              .append(" 条，累计 ").append(m.usedTokens).append(" token")
              .append(m.active ? "" : "（未参与）").append("\n");
         }
         sb.append("\n提示：用 read_expert_detail 传名字可看某人的逐条明细。");
         return sb.toString();
      }
      AppDatabase.GmMember target = null;
      for (AppDatabase.GmMember m : ms) {
         if (m.name != null && m.name.equals(wantName)) { target = m; break; }
      }
      if (target == null) {
         return "{\"success\":false,\"error\":\"没有叫「" + wantName + "」的专家。用 list_experts 查准确名字。\"}";
      }
      sb.append("专家「").append(target.name).append("」的发言明细：\n")
        .append("配置：模型=").append(target.model)
        .append("，思考档位=").append(target.thinkLevel)
        .append("，可联网=").append(target.canSearch ? "是" : "否")
        .append("，状态=").append(target.active ? "参与讨论" : "未参与").append("\n\n");
      List<AppDatabase.GmMessage> msgs = this.h.db().listGmMessages(roomId, 1500);
      int idx = 0;
      for (AppDatabase.GmMessage m : msgs) {
         if (m.memberId != target.id) continue;
         ++idx;
         String body = AiClient.stripMarkersPublic(m.content);
         boolean suspicious = GmText.isLikelyDegenerate(body);
         sb.append("#").append(m.seq)
           .append(m.isThought ? " [仅思考]" : " [发言]")
           .append(" 长度=").append(body.length()).append(" 字")
           .append("，消耗=").append(m.tokens).append(" token");
         if (m.durationMs > 0) sb.append("，耗时=").append(m.durationMs / 1000).append("s");
         if (suspicious) sb.append("  ⚠️ **疑似生成异常（内容有大段自我重复）**");
         sb.append("\n");
      }
      if (idx == 0) sb.append("（这位专家还没有任何发言记录）\n");
      return sb.toString();
   }

   private String handleReadAnomalies(long roomId, org.json.JSONObject args) {
      int limit = args.optInt("limit", 30);
      if (limit <= 0 || limit > 200) limit = 30;
      List<AppDatabase.GmAnomaly> list = this.h.db().listGmAnomalies(roomId, limit);
      if (list.isEmpty()) return "本群暂无异常记录（说明至今没发生过生成循环 / 工具失败 / 调用失败）。";
      StringBuilder sb = new StringBuilder();
      sb.append("本群异常日志（最新在前，共 ").append(this.h.db().countGmAnomalies(roomId))
        .append(" 条，显示最近 ").append(list.size()).append(" 条）：\n\n");
      java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.US);
      for (AppDatabase.GmAnomaly a : list) {
         String kindName;
         if ("repeat".equals(a.kind)) kindName = "生成循环";
         else if ("repeat_retry".equals(a.kind)) kindName = "循环重跑";
         else if ("tool_fail".equals(a.kind)) kindName = "工具失败";
         else if ("api_fail".equals(a.kind)) kindName = "调用失败";
         else kindName = a.kind;
         sb.append("· ").append(fmt.format(new java.util.Date(a.createdAt)))
           .append("　第").append(a.round).append("轮　").append(a.memberName)
           .append("　【").append(kindName).append("】").append(a.detail).append("\n");
         if (a.sample != null && !a.sample.trim().isEmpty()) {
            String s = a.sample.replace("\n", " ");
            sb.append("      重复片段开头：").append(s.length() > 120 ? s.substring(0, 120) + "…" : s).append("\n");
         }
      }
      sb.append("\n（这些只是历史留痕，不代表当前状态。要看某条发言的完整内容用 read_discussion。）");
      return sb.toString();
   }

   private String handleReadBasicInfo(long roomId) {
      return this.h.adminReadBasicInfo(roomId);
   }

   private String handleApplyBasicInfo(long roomId, org.json.JSONObject args) {
      return this.h.adminApplyBasicInfo(roomId, args);
   }

   private String handleUserArchive(long roomId, String name, org.json.JSONObject args) throws Exception {
      return this.h.handleGroupTool(roomId, name, args, "管理员");
   }

   private String handleRetryFailedRole(long roomId) {
      String failed = this.h.pendingFailureRoleName(roomId);
      if (failed == null) {
         return "{\"success\":false,\"error\":\"当前没有待处置的失败——讨论要么在正常跑，"
                 + "要么已经跑完了。不需要重试。（如果你看到的是历史记录里的旧失败，忽略即可。）\"}";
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
         this.h.logInfo("VC_GM", "管理员触发重试：角色=" + failed + " 线程活着=" + wasRunning);
         this.h.db().insertGmAnomaly(roomId, 0, 0L, "管理员", "admin_retry",
                 "管理员判断可以再试，已触发重试「" + failed + "」（线程活着=" + wasRunning + "）", null);
         return "{\"success\":true,\"result\":\"已触发重试：接下来会从「" + failed
                 + "」接着跑。你现在应该给用户写一条消息说明：你为什么要重试、"
                 + "你判断这次失败更像是偶发问题还是配置问题。\"}";
      } catch (Exception e) {
         this.h.adminApprovedRetry().remove(roomId);
         return "{\"success\":false,\"error\":\"触发重试时出错：" + e.getMessage() + "\"}";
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
         if (!hit.active) { bad.add(nm + "（未参与讨论）"); continue; }
         if (hit.confirmedRound <= 0) { alreadyOpen.add(nm); continue; }
         this.h.db().setGmMemberConfirmedRound(hit.id, 0);
         done.add(nm);
      }
      if (!done.isEmpty()) {

         StringBuilder msg = new StringBuilder();
         msg.append("用户通过管理员让 ").append(done.size()).append(" 位专家重新参与讨论：");
         msg.append(String.join("、", done));
         if (!reason.isEmpty()) msg.append("\n原因：").append(reason);
         msg.append("\n（他们的确认状态已重置为「未确认」；请对照当前方案与用户的最新消息，"
                 + "觉得需要调整就直接发言，确认没问题就再确认一次。）");
         this.h.db().insertGmMessage(roomId, 0L, GmShellText.systemRole(), "\ud83d\udd01", msg.toString(), false, "system", 0);
         this.h.postRenderChat();
      }
      org.json.JSONObject out = new org.json.JSONObject();
      out.put("success", true);
      out.put("reenrolled", new org.json.JSONArray(done));
      if (!alreadyOpen.isEmpty()) out.put("alreadyUnconfirmed", new org.json.JSONArray(alreadyOpen));
      if (!bad.isEmpty()) out.put("notFound", new org.json.JSONArray(bad));
      out.put("note", done.isEmpty()
              ? "没有人的状态被改变。若这些专家本来就没确认，直接打开讨论开关让他们继续就行。"
              : "已重置为未确认。请告诉用户：打开「▶ 讨论」后他们会重新看到最新内容并自行判断。");
      return out.toString();
   }

}
