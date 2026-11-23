package com.linyuan.app.groupchat;

import android.app.Activity;
import android.util.Log;

import com.linyuan.app.assistant.DevRoleLibrary;
import com.linyuan.app.assistant.ExpertLibrary;
import com.linyuan.app.assistant.PersonaLibrary;
import com.linyuan.app.data.AppDatabase;

import java.util.HashMap;
import java.util.Map;

/**
 * 建群工厂：第 324 轮从 GroupChatManager 原样搬出的「把一间群建出来」这一段职责。
 *
 * <p>这里只负责建群本身：开发群（solo / 全量）、平台群（手机 / PC）、个人自用群，以及内置模板与自定义模板
 * 落库成房间、按 phase 装配专家与名人。建好之后仍然通过 host 回跳：{@code showToast} 提示、
 * {@code openRoom} 打开房间；读取设置走 {@code host.settings}，所以运行中切换模型/接口会即时生效。
 *
 * <p>面板编排（选中模板后弹什么框）留在 GroupChatManager.templates()，不在这里。
 */
final class GmRoomFactory {

   private final GroupChatManager host;
   private final Activity activity;
   private final AppDatabase db;

   GmRoomFactory(GroupChatManager host, Activity activity, AppDatabase db) {
      this.host = host;
      this.activity = activity;
      this.db = db;
   }

   private void createDevRoom() {
      this.createDevRoom(false);
   }

   private void createDevRoom(boolean solo) {
      String title = solo ? GmRoomText.titleSolo() : GmRoomText.titleDev();
      String roomPrompt = devRoomPrompt(solo);
      long rid = this.db.insertGmRoom(title, 1000000, 0, 30, roomPrompt);
      if (rid <= 0L) {
         this.host.showToast(GmRoomText.createFailed());
      } else {
         int[] counts = addDevMembers(rid, solo);
         this.host.showToast(devRoomCreatedToast(title, counts[0], counts[1]));
         this.host.openRoom(rid);
      }
   }

   private String devRoomPrompt(boolean solo) {
      return GmRoomText.devRoomPrompt(solo);
   }

   private int[] addDevMembers(long rid, boolean solo) {
         int core = 0;
         int later = 0;
         java.util.List<String[]> roles = solo
               ? DevRoleLibrary.soloRoles()
               : java.util.Arrays.asList(DevRoleLibrary.DEV_ROLES);

         for(String[] r : roles) {
            String asset = r[3];
            int phase = 0;

            try {
               phase = Integer.parseInt(r[5]);
            } catch (Exception var16) {
            }

            String archive = DevRoleLibrary.loadRole(this.activity, asset);
            String prompt;
            if (archive.isEmpty()) {
               Log.w("VC_DEVROLE", GmRoomText.devRoleLog(asset));
               prompt = r[2];
            } else {
               prompt = DevRoleLibrary.buildDevPrompt(r[0], DevRoleLibrary.phaseName(phase), archive);
            }

            long mid = this.db.insertGmMember(rid, r[0], r[1], r[2], prompt, this.host.settings.chatModel, this.host.settings.chatBaseUrl, this.host.settings.chatApiKey, true, 0, true, phase);

            this.db.setGmMemberActiveBySystem(mid, phase == 0);
            if (phase == 0) {
               ++core;
            } else {
               ++later;
            }
         }
      return new int[]{core, later};
   }

   private String devRoomCreatedToast(String title, int core, int later) {
      return GmRoomText.devRoomCreated(title, core, later);
   }

   private void createDevRoomPlatform(boolean mobile) {
      String title = mobile ? GmRoomText.titleMobile() : GmRoomText.titlePc();
      java.util.List<String[]> roles = mobile ? DevRoleLibrary.mobileRoles() : DevRoleLibrary.pcRoles();
      String roomPrompt = GmRoomText.platformPrompt(mobile);
      long rid = this.db.insertGmRoom(title, 1000000, 0, 30, roomPrompt);
      if (rid <= 0L) {
         this.host.showToast(GmRoomText.createFailed());
         return;
      }
      int n = 0;
      for (String[] r : roles) {
         String archive = DevRoleLibrary.loadRole(this.activity, r[3]);
         String prompt = archive.isEmpty()
               ? r[2]
               : DevRoleLibrary.buildDevPrompt(r[0], DevRoleLibrary.phaseName(0), archive);

         long mid = this.db.insertGmMember(rid, r[0], r[1], r[2], prompt, this.host.settings.chatModel, this.host.settings.chatBaseUrl, this.host.settings.chatApiKey, true, 0, true, 0);
         this.db.setGmMemberActiveBySystem(mid, true);
         ++n;
      }
      this.host.showToast(GmRoomText.platformCreated(title, n));
      this.host.openRoom(rid);
   }

   private void createPersonalRoom() {
      String title = GmRoomText.titlePersonal();
      long rid = this.db.insertGmRoom(title, 1000000, 0, 30, GmGlobalRules.PERSONAL);
      if (rid <= 0L) {
         this.host.showToast(GmRoomText.createFailed());
         return;
      }

      try { this.db.setGmRoomIntervalRange(rid, 30, 60); } catch (Exception ignored) { }

      int n = 0;
      for (String[] r : DevRoleLibrary.personalRoles()) {
         String archive = DevRoleLibrary.loadRole(this.activity, r[3]);
         String prompt = archive.isEmpty()
               ? r[2]
               : DevRoleLibrary.buildDevPrompt(r[0], DevRoleLibrary.phaseName(0), archive);

         long mid = this.db.insertGmMember(rid, r[0], r[1], r[2], prompt,
                 this.host.settings.chatModel, this.host.settings.chatBaseUrl, this.host.settings.chatApiKey, true, 0, true, 0);
         this.db.setGmMemberActiveBySystem(mid, true);
         ++n;
      }

      int want = DevRoleLibrary.personalRoleCount();
      if (n < want) {
         this.host.showToast(GmRoomText.personalMissing(title, want - n));
      } else {
         this.host.showToast(GmRoomText.personalCreated(title, n));
      }
      this.host.openRoom(rid);
   }

   void createRoomFromTemplate(String[] tpl) {
      if (createSpecialTemplateRoom(tpl)) return;
      createCustomTemplateRoom(tpl);
   }

   private boolean createSpecialTemplateRoom(String[] tpl) {
      if ("__DEV_PERSONAL__".equals(tpl[3])) {

         this.createPersonalRoom();
         return true;
      } else if ("__DEV_FULL__".equals(tpl[3])) {
         this.createDevRoom(false);
         return true;
      } else if ("__DEV_SOLO__".equals(tpl[3])) {

         this.createDevRoom(true);
         return true;
      } else if ("__DEV_MOBILE__".equals(tpl[3])) {
         this.createDevRoomPlatform(true);
         return true;
      } else if ("__DEV_PC__".equals(tpl[3])) {
         this.createDevRoomPlatform(false);
         return true;
      }
      return false;
   }

   private void createCustomTemplateRoom(String[] tpl) {
      String title = tpl[0];
      String roleNames = tpl[3];

      long rid = this.db.insertGmRoom(title, 1000000, 0, 30, GmGlobalRules.SCENE);
      if (rid <= 0L) {
         this.host.showToast(GmRoomText.createFailed());
         return;
      }

      Map<String, Integer> phaseByName = parseTemplatePhases(roleNames);
      final TemplateTally tally = new TemplateTally();
      addTemplateExperts(rid, phaseByName, tally);
      addTemplateCelebrities(rid, phaseByName, tally);

      this.host.showToast(GmRoomText.templateCreated(title, tally.added, tally.coreCnt));
      this.host.openRoom(rid);
   }

   private Map<String, Integer> parseTemplatePhases(String roleNames) {
      Map<String, Integer> phaseByName = new HashMap<>();
      for(String tok : roleNames.split(",")) {
         String t = tok.trim();
         if (t.isEmpty()) continue;
         int ph = 0;
         int at = t.indexOf('@');
         if (at > 0) {
            try { ph = Integer.parseInt(t.substring(at + 1).trim()); } catch (Exception ignored) { }
            t = t.substring(0, at).trim();
         }
         phaseByName.put(t, ph);
      }
      return phaseByName;
   }

   private void addTemplateExperts(long rid, Map<String, Integer> phaseByName, TemplateTally tally) {
      for(String[] e : ExpertLibrary.EXPERTS) {
         if (phaseByName.containsKey(e[0])) {
            int ph = phaseByName.get(e[0]);
            long mid = this.db.insertGmMember(rid, e[0], e[1], e[2], e[3], this.host.settings.chatModel, this.host.settings.chatBaseUrl, this.host.settings.chatApiKey, true, 0, true, ph);
            this.db.setGmMemberActiveBySystem(mid, ph == 0);
            if (ph == 0) ++tally.coreCnt;
            ++tally.added;
         }
      }
   }

   /** 名人角色：提示词走 buildCelebrityPrompt，其余同内置专家。 */
   private void addTemplateCelebrities(long rid, Map<String, Integer> phaseByName, TemplateTally tally) {
      for(String[] p : PersonaLibrary.CELEBRITY_PERSONAS) {
         if (phaseByName.containsKey(p[0])) {
            int ph = phaseByName.get(p[0]);
            long mid = this.db.insertGmMember(rid, p[0], p[1], p[2], this.buildCelebrityPrompt(p), this.host.settings.chatModel, this.host.settings.chatBaseUrl, this.host.settings.chatApiKey, true, 0, true, ph);
            this.db.setGmMemberActiveBySystem(mid, ph == 0);
            if (ph == 0) ++tally.coreCnt;
            ++tally.added;
         }
      }
   }

   /** 建群过程中要同时累计的两个计数：总角色数与参与前期讨论的核心角色数。 */
   private static final class TemplateTally {
      int added;
      int coreCnt;
   }

   void createRoomFromCustomTemplate(AppDatabase.GmCustomTemplate ct) {
      try {
         long rid = this.db.insertGmRoom(ct.title, 1000000, 0, 30, ct.roomPrompt == null ? "" : ct.roomPrompt);
         if (rid <= 0L) { this.host.showToast(GmRoomText.createFailed()); return; }
         org.json.JSONArray arr = new org.json.JSONArray(ct.membersJson == null ? "[]" : ct.membersJson);
         int n = 0;
         for (int i = 0; i < arr.length(); i++) {
            org.json.JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String name = o.optString("name", "");
            if (name.isEmpty()) continue;
            String avatar = o.optString("avatar", "");
            String roleDesc = o.optString("roleDesc", "");
            String prompt = o.optString("prompt", "");
            boolean canSearch = o.optBoolean("canSearch", true);
            int phase = o.optInt("phase", 0);
            boolean active = o.optBoolean("active", true);
            long mid = this.db.insertGmMember(rid, name, avatar, roleDesc, prompt,
                    this.host.settings.chatModel, this.host.settings.chatBaseUrl, this.host.settings.chatApiKey,
                    canSearch, 0, false, phase);
            this.db.setGmMemberActiveBySystem(mid, active);
            ++n;
         }
         this.host.showToast(GmRoomText.customTemplateCreated(ct.title, n));
         this.host.openRoom(rid);
      } catch (Exception e) {
         this.host.showToast(GmRoomText.customFailed(e.getMessage()));
      }
   }

   String buildCelebrityPrompt(String[] personaRow) {
      String assetName = personaRow.length > 3 ? personaRow[3] : null;
      String archive = PersonaLibrary.loadPersona(this.activity, assetName);
      if (archive.isEmpty()) {
         Log.w("VC_PERSONA", GmRoomText.personaLog(personaRow[0]));
         return personaRow[2];
      } else {
         return PersonaLibrary.buildPersonaPrompt(personaRow[0], archive);
      }
   }
}
