package com.linyuan.app.groupchat;

import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.data.AppDatabase;

import java.util.ArrayList;
import java.util.List;

/** 管理提案的落地：加人、删人、排序与字段更新。 */
final class GmAdminProposalApplier {

   private final GmAdminPagePanel.Host h;

   GmAdminProposalApplier(GmAdminPagePanel.Host h) {
      this.h = h;
   }

   String apply(AppDatabase.GmAdminProposal p) {
      try {
         if ("add_member".equals(p.kind)) {
            return this.applyAddMemberProposal(p);
         }
         if ("remove_member".equals(p.kind)) {
            return this.applyRemoveMemberProposal(p);
         }
         if ("order".equals(p.kind)) {
            return this.applyOrderProposal(p);
         } else {
            return this.applyUpdateProposal(p);
         }
      } catch (Exception e) {
         return e.getMessage();
      }
   }

   private String applyAddMemberProposal(AppDatabase.GmAdminProposal p) throws Exception {
      org.json.JSONArray arr = new org.json.JSONArray(p.payload == null ? "[]" : p.payload);
      if (arr.length() == 0) {
         return GmAdminPageText.emptyProposal();
      }
      java.util.Set<String> existingNames = this.collectExistingMemberNames(p.roomId);
      int skippedDup = 0;
      int addedCount = 0;
      for (int ai = 0; ai < arr.length(); ai++) {
         org.json.JSONObject o = arr.optJSONObject(ai);
         if (o == null) {
            continue;
         }
         int added = this.addProposalMember(p, o, existingNames);
         if (added == 1) {
            ++skippedDup;
         } else if (added == 2) {
            ++addedCount;
         }
      }
      if (addedCount == 0) {
         return skippedDup > 0
                 ? GmAdminPageText.allDuplicates(skippedDup)
                 : GmAdminPageText.noAddableMembers();
      }
      this.h.postRenderChat();
      return null;
   }

   /** 提案里的一个人：0 = 空名/无效跳过，1 = 重名跳过，2 = 已添加。 */
   private int addProposalMember(AppDatabase.GmAdminProposal p, org.json.JSONObject o,
                                 java.util.Set<String> existingNames) {
      String nm = o.optString("name", "").trim();
      String desc = o.optString("roleDesc", "");
      String prompt = o.optString("prompt", "");
      if (nm.isEmpty()) {
         return 0;
      }
      if (existingNames.contains(nm)) {
         return 1;
      }
      existingNames.add(nm);
      prompt = this.resolveProposalPrompt(nm, desc, prompt);

      String avatar = o.optString("avatar", "").trim();
      if (avatar.isEmpty()) {
         avatar = "\ud83e\udd16";
      }
      int thinkLv = o.has("thinkLevel") ? o.optInt("thinkLevel", 2) : 2;
      thinkLv = ReasoningNegotiator.clampLevel(thinkLv);
      boolean canSearch = o.has("canSearch") ? o.optBoolean("canSearch", true) : true;
      String model = o.optString("model", "").trim();
      ProposalCreds creds = this.resolveProposalProviderCreds(o);
      String baseUrl = creds.baseUrl;
      String apiKey = creds.apiKey;
      if (model.isEmpty()) {
         model = this.h.settings().chatModel;
      }
      if (baseUrl.isEmpty()) {
         baseUrl = this.h.settings().chatBaseUrl;
      }
      if (apiKey.isEmpty()) {
         apiKey = this.h.settings().chatApiKey;
      }
      long id = this.h.db().insertGmMember(p.roomId, nm, avatar, desc, prompt,
              model, baseUrl, apiKey, canSearch, 0, false, 0);
      if (id <= 0) {
         return 0;
      }

      this.h.db().setGmMemberActiveBySystem(id, !GmProposalBuilder.isCelebrityRole(nm));

      this.applyMemberThinkLevel(id, thinkLv);
      this.applyMemberSortOrder(p.roomId, id);
      return 2;
   }

   /** 群里已有的成员名，用来判重。 */
   private java.util.Set<String> collectExistingMemberNames(long roomId) {
      java.util.Set<String> existingNames = new java.util.HashSet<>();
      for (AppDatabase.GmMember em : this.h.db().listGmMembers(roomId)) {
         if (em.name != null) {
            existingNames.add(em.name);
         }
      }
      return existingNames;
   }

   /** 提示词：先读 assets 里的角色卡，读不到就回落到身份描述。 */
   private String resolveProposalPrompt(String nm, String desc, String prompt) {
      if (prompt != null && prompt.startsWith("@@ASSET:")) {
         String file = prompt.substring("@@ASSET:".length()).trim();
         prompt = this.h.readAssetPrompt(file, desc);
      }

      if (prompt == null || prompt.trim().isEmpty()) {
         prompt = desc == null ? "" : desc.trim();
         android.util.Log.w("VC_GM", GmAdminPageText.promptFallbackLog(nm));
      }
      return prompt;
   }

   /** 提案里带了服务商名，就用那个服务商里的地址和密钥。 */
   private ProposalCreds resolveProposalProviderCreds(org.json.JSONObject o) {
      String baseUrl = o.optString("baseUrl", "").trim();
      String apiKey = o.optString("apiKey", "").trim();

      String providerName = o.optString("provider", "").trim();
      if (!providerName.isEmpty()) {
         for (AppDatabase.GmProvider gp : this.h.db().listGmProviders()) {
            if (gp != null && providerName.equals(gp.name)) {
               baseUrl = gp.baseUrl == null ? "" : gp.baseUrl;
               apiKey = gp.apiKey == null ? "" : gp.apiKey;
               break;
            }
         }
      }
      return new ProposalCreds(baseUrl, apiKey);
   }

   /** 思考档位不是默认 2 时，才单独回写一次。 */
   private void applyMemberThinkLevel(long id, int thinkLv) {
      if (thinkLv != 2) {
         AppDatabase.GmMember tmp = this.h.db().getGmMember(id);
         if (tmp != null) {
            tmp.thinkLevel = thinkLv;
            this.h.db().updateGmMember(tmp);
         }
      }
   }

   /** 新成员排到当前最大 sortOrder 之后。 */
   private void applyMemberSortOrder(long roomId, long id) {
      int max = 0;
      for (AppDatabase.GmMember m : this.h.db().listGmMembers(roomId)) {
         max = Math.max(max, m.sortOrder);
      }
      AppDatabase.GmMember nm2 = this.h.db().getGmMember(id);
      if (nm2 != null) {
         nm2.sortOrder = max + 1;
         this.h.db().updateGmMember(nm2);
      }
   }

   private static final class ProposalCreds {
      final String baseUrl;
      final String apiKey;

      ProposalCreds(String baseUrl, String apiKey) {
         this.baseUrl = baseUrl;
         this.apiKey = apiKey;
      }
   }

   private String applyRemoveMemberProposal(AppDatabase.GmAdminProposal p) throws Exception {
      org.json.JSONArray arr = new org.json.JSONArray(p.payload == null ? "[]" : p.payload);
      int delCount = 0;
      for (int i = 0; i < arr.length(); i++) {
         org.json.JSONObject o = arr.optJSONObject(i);
         long mid = o == null ? 0L : o.optLong("memberId", 0L);
         if (mid <= 0L) {
            continue;
         }
         AppDatabase.GmMember m = this.h.db().getGmMember(mid);
         if (m == null || m.isDefault) {
            continue;
         }
         this.h.db().deleteGmMember(mid);
         ++delCount;
      }
      if (delCount == 0) {
         return GmAdminPageText.noRemovableMembers();
      }

      this.h.postRenderChat();
      return null;
   }

   private String applyOrderProposal(AppDatabase.GmAdminProposal p) throws Exception {
      org.json.JSONArray arr = new org.json.JSONArray(p.payload == null ? "[]" : p.payload);
      List<AppDatabase.GmMember> members = this.h.db().listGmMembers(p.roomId);
      List<Long> ordered = new ArrayList<>();
      for (int i = 0; i < arr.length(); i++) {
         String name = arr.getString(i);
         for (AppDatabase.GmMember m : members) {
            if (m.name != null && m.name.equals(name)) {
               ordered.add(m.id);
               break;
            }
         }
      }
      if (ordered.isEmpty()) {
         return GmAdminPageText.noMatchingExperts();
      }
      this.h.db().setGmMemberSortOrder(p.roomId, ordered);

      this.h.postRenderChat();
      return null;
   }

   private String applyUpdateProposal(AppDatabase.GmAdminProposal p) throws Exception {
      org.json.JSONArray arr = new org.json.JSONArray(p.payload == null ? "[]" : p.payload);
      int applied = 0;
      for (int i = 0; i < arr.length(); i++) {
         org.json.JSONObject o = arr.getJSONObject(i);
         long mid = o.optLong("memberId", 0L);
         String field = o.optString("field", "");
         String value = o.optString("value", "");
         if (mid <= 0L || field.isEmpty()) {
            continue;
         }
         AppDatabase.GmMember m = this.h.db().getGmMember(mid);
         if (m == null) {
            continue;
         }
         if (this.applyOneField(m, mid, field, value)) {
            applied++;
         }
      }
      if (applied == 0) {
         return GmAdminPageText.noApplicableChanges();
      }

      this.h.postRenderChat();
      return null;
   }

   /** 单条字段更新：返回是否真的落库。 */
   private boolean applyOneField(AppDatabase.GmMember m, long mid, String field, String value) {
      switch (field) {
         case "model":
            return this.applyModelField(m, value);
         case "think":
            return this.applyThinkField(m, value);
         case "active":
            return this.applyActiveField(mid, value);
         case "provider":
            return this.applyProviderField(m, value);
         default:
            return false;
      }
   }

   private boolean applyModelField(AppDatabase.GmMember m, String value) {
      m.model = value;
      this.h.db().updateGmMember(m);
      return true;
   }

   private boolean applyThinkField(AppDatabase.GmMember m, String value) {
      try {
         m.thinkLevel = ReasoningNegotiator.clampLevel(Integer.parseInt(value.trim()));
      } catch (Exception ignored) {
         return false;
      }
      this.h.db().updateGmMember(m);
      return true;
   }

   private boolean applyActiveField(long mid, String value) {
      this.h.db().setGmMemberActiveBySystem(mid, "1".equals(value.trim()));
      return true;
   }

   private boolean applyProviderField(AppDatabase.GmMember m, String value) {
      String[] parts = value.split("\\|");
      if (parts.length < 2) {
         return false;
      }
      m.baseUrl = parts[0].trim();
      m.apiKey = parts[1].trim();
      if (parts.length >= 3 && !parts[2].trim().isEmpty()) {
         m.model = parts[2].trim();
      }
      this.h.db().updateGmMember(m);
      return true;
   }
}