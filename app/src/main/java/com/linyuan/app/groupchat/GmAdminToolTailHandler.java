package com.linyuan.app.groupchat;

import com.linyuan.app.data.AppDatabase;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 管理工具里偏「查询/提案」的一段：提案三类、账本/进度/异常读取与重试。 */
final class GmAdminToolTailHandler {

   private final GmAdminToolHandler.Host h;
   private final GmAdminToolReadHandler reads;

   GmAdminToolTailHandler(GmAdminToolHandler.Host h) {
      this.h = h;
      this.reads = new GmAdminToolReadHandler(h);
   }

   String handleProposeRemoveMember(long roomId, JSONObject args) throws Exception {

      String raw = args.optString("names", "");
      if (raw.trim().isEmpty()) {
         raw = args.optString("name", "");
      }
      List<String> names = splitNames(raw);
      if (names.isEmpty()) {
         return GmAdminActionText.namesRequired();
      }
      List<AppDatabase.GmMember> members = this.h.db().listGmMembers(roomId);
      RemoveBuild rb = buildRemoveEntries(names, members);
      if (rb.arr.length() == 0) {
         return GmAdminActionText.removeError(rb.rejected, rb.missing);
      }
      String summary = args.optString("summary", "").trim();
      String nmList = GmAdminActionText.joinDun(rb.names);
      this.h.db().insertGmAdminProposal(roomId, "remove_member", rb.arr.toString(),
              summary.isEmpty() ? GmAdminActionText.removeSummary(nmList) : summary);
      StringBuilder ok = new StringBuilder(GmAdminActionText.removeOk(rb.arr.length(), nmList));
      if (!rb.rejected.isEmpty()) {
         ok.append(GmAdminActionText.removeBuiltinTail(GmText.joinNames(rb.rejected, 20)));
      }
      if (!rb.missing.isEmpty()) {
         ok.append(GmAdminActionText.removeMissingTail(GmText.joinNames(rb.missing, 20)));
      }
      return ok.toString();
   }

   /** 把一行名字拆成去空白后的列表。 */
   private List<String> splitNames(String raw) {
      List<String> names = new ArrayList<>();
      for (String p : raw.split("[\\n,，、|;；]+")) {
         String s = p.trim();
         if (!s.isEmpty()) {
            names.add(s);
         }
      }
      return names;
   }

   /** 删除提案的匹配结果：可删条目、按名列表与被拒/未找到。 */
   private static final class RemoveBuild {
      final JSONArray arr;
      final List<String> names;
      final List<String> rejected;
      final List<String> missing;

      RemoveBuild(JSONArray arr, List<String> names, List<String> rejected, List<String> missing) {
         this.arr = arr;
         this.names = names;
         this.rejected = rejected;
         this.missing = missing;
      }
   }

   private RemoveBuild buildRemoveEntries(List<String> names, List<AppDatabase.GmMember> members) throws Exception {
      JSONArray arr = new JSONArray();
      List<String> accepted = new ArrayList<>();
      List<String> rejected = new ArrayList<>();
      List<String> missing = new ArrayList<>();
      for (String n : names) {
         AppDatabase.GmMember hit = null;
         for (AppDatabase.GmMember m : members) {
            if (m.name != null && m.name.equals(n)) {
               hit = m;
               break;
            }
         }
         if (hit == null) {
            missing.add(n);
            continue;
         }
         if (hit.isDefault) {
            rejected.add(n);
            continue;
         }
         JSONObject o = new JSONObject();
         o.put("memberId", hit.id);
         o.put("name", hit.name == null ? "" : hit.name);
         arr.put(o);
         accepted.add(o.optString("name"));
      }
      return new RemoveBuild(arr, accepted, rejected, missing);
   }

   String handleProposeOrder(long roomId, JSONObject args) {
      String raw = args.optString("order", "");
      String summary = args.optString("summary", "");
      List<String> names = new ArrayList<>();
      for (String p : raw.split("[\\n,，、|;；]+")) {
         String s = p.trim();
         if (!s.isEmpty()) {
            names.add(s);
         }
      }
      if (names.isEmpty()) {
         return GmAdminActionText.orderRequired();
      }
      List<AppDatabase.GmMember> members = this.h.db().listGmMembers(roomId);
      List<String> matched = new ArrayList<>();
      List<String> unmatched = new ArrayList<>();
      for (String n : names) {
         boolean ok = false;
         for (AppDatabase.GmMember m : members) {
            if (m.name != null && m.name.equals(n)) {
               matched.add(n);
               ok = true;
               break;
            }
         }
         if (!ok) {
            unmatched.add(n);
         }
      }
      if (matched.isEmpty()) {
         return GmAdminActionText.orderNoMatch(raw.replace("\"", ""));
      }
      JSONArray arr = new JSONArray(matched);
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

   String handleProposeMemberConfig(long roomId, JSONObject args) throws Exception {
      String raw = args.optString("changes", "");
      String summary = args.optString("summary", "");
      List<AppDatabase.GmMember> members = this.h.db().listGmMembers(roomId);
      JSONArray arr = new JSONArray();
      List<String> human = new ArrayList<>();
      List<String> bad = new ArrayList<>();
      for (String line : raw.split("\\r?\\n")) {
         MemberChange ch = buildMemberChange(line, members, bad);
         if (ch == null) {
            continue;
         }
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
      final JSONObject json;
      final String human;

      MemberChange(JSONObject json, String human) {
         this.json = json;
         this.human = human;
      }
   }

   /** 解析一行变更：字段名、成员、服务商解析失败都记进 bad 并返回 null。 */
   private MemberChange buildMemberChange(String line, List<AppDatabase.GmMember> members, List<String> bad) throws Exception {
      String s = line.trim();
      if (s.isEmpty()) {
         return null;
      }
      String[] parts = s.split("\\|");
      if (parts.length < 3) {
         bad.add(s);
         return null;
      }
      String nm = parts[0].trim();
      String field = parts[1].trim().toLowerCase(java.util.Locale.ROOT);
      String val = parts[2].trim();
      AppDatabase.GmMember hit = null;
      for (AppDatabase.GmMember m : members) {
         if (m.name != null && m.name.equals(nm)) {
            hit = m;
            break;
         }
      }
      if (hit == null) {
         bad.add(nm);
         return null;
      }
      String label;
      String value = val;
      if ("provider".equals(field)) {

         String found = lookupProviderValue(val, bad);
         if (found == null) {
            return null;
         }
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
      JSONObject o = new JSONObject();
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
      if (found == null) {
         bad.add(GmAdminActionText.providerMissing(pname));
      }
      return found;
   }

   String handleProposeAddMember(long roomId, JSONObject args) {

      JSONArray arr = new JSONArray();
      JSONArray many = args.optJSONArray("members");
      if (many != null && many.length() > 0) {
         for (int i = 0; i < many.length(); i++) {
            JSONObject src = many.optJSONObject(i);
            if (src == null) {
               continue;
            }
            JSONObject o = this.h.buildAddMemberPayloadJson(src);
            if (o != null) {
               arr.put(o);
            }
         }
      } else {
         JSONObject o = this.h.buildAddMemberPayloadJson(args);
         if (o != null) {
            arr.put(o);
         }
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
         JSONObject io2 = arr.optJSONObject(i);
         if (io2 != null && GmProposalBuilder.isCelebrityRole(io2.optString("name", ""))) {
            ++celebCnt;
         }
      }
      StringBuilder out = new StringBuilder(GmAdminActionText.addOk(arr.length(), nm));
      out.append(arr.length() > 1 ? GmAdminActionText.addMulti() : GmAdminActionText.addSingle());
      if (celebCnt > 0) {
         out.append(GmAdminActionText.celebrityNote(celebCnt));
      }
      return out.toString();
   }

   String handleReadQuestions(long roomId) {
      return this.reads.handleReadQuestions(roomId);
   }

   String handleReadProgress(long roomId) {
      return this.reads.handleReadProgress(roomId);
   }

   String handleReadExpertDetail(long roomId, JSONObject args) {
      return this.reads.handleReadExpertDetail(roomId, args);
   }

   String handleReadAnomalies(long roomId, JSONObject args) {
      return this.reads.handleReadAnomalies(roomId, args);
   }

   String handleReadBasicInfo(long roomId) {
      return this.h.adminReadBasicInfo(roomId);
   }

   String handleApplyBasicInfo(long roomId, JSONObject args) {
      return this.h.adminApplyBasicInfo(roomId, args);
   }

   String handleUserArchive(long roomId, String name, JSONObject args) throws Exception {
      return this.h.handleGroupTool(roomId, name, args, GmAdminActionText.adminRole());
   }

   String handleRetryFailedRole(long roomId) {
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

   String handleRequestReenroll(long roomId, JSONObject args) throws Exception {
      String raw = args.optString("names", "");
      String reason = args.optString("reason", "").trim();
      List<AppDatabase.GmMember> pool = this.h.db().listGmMembers(roomId);
      List<String> done = new ArrayList<>();
      List<String> bad = new ArrayList<>();
      List<String> alreadyOpen = new ArrayList<>();
      for (String line : raw.split("[\\r\\n、,，;；]+")) {
         String nm = line.trim();
         if (nm.isEmpty()) {
            continue;
         }
         AppDatabase.GmMember hit = null;
         for (AppDatabase.GmMember m : pool) {
            if (m.name != null && m.name.equals(nm)) {
               hit = m;
               break;
            }
         }
         if (hit == null) {
            bad.add(nm);
            continue;
         }
         if (!hit.active) {
            bad.add(GmAdminActionText.inactive(nm));
            continue;
         }
         if (hit.confirmedRound <= 0) {
            alreadyOpen.add(nm);
            continue;
         }
         this.h.db().setGmMemberConfirmedRound(hit.id, 0);
         done.add(nm);
      }
      if (!done.isEmpty()) {

         String msg = GmAdminActionText.reenrollMessage(done.size(),
                 GmAdminActionText.joinDun(done), reason);
         this.h.db().insertGmMessage(roomId, 0L, GmShellText.systemRole(), "\ud83d\udd01", msg, false, "system", 0);
         this.h.postRenderChat();
      }
      JSONObject out = new JSONObject();
      out.put("success", true);
      out.put("reenrolled", new JSONArray(done));
      if (!alreadyOpen.isEmpty()) {
         out.put("alreadyUnconfirmed", new JSONArray(alreadyOpen));
      }
      if (!bad.isEmpty()) {
         out.put("notFound", new JSONArray(bad));
      }
      out.put("note", done.isEmpty()
              ? GmAdminActionText.reenrollNone()
              : GmAdminActionText.reenrollDone());
      return out.toString();
   }
}