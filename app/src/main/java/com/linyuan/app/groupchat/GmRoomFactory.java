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
      String title = solo ? "个人小项目" : "开发全流程";
      String roomPrompt = devRoomPrompt(solo);
      long rid = this.db.insertGmRoom(title, 1000000, 0, 30, roomPrompt);
      if (rid <= 0L) {
         this.host.showToast("创建失败，请重试");
      } else {
         int[] counts = addDevMembers(rid, solo);
         this.host.showToast(devRoomCreatedToast(title, counts[0], counts[1]));
         this.host.openRoom(rid);
      }
   }

   private String devRoomPrompt(boolean solo) {
      return solo
         ? "【本群目的】用户是**一个人（或带一个 AI 助手）做东西**：自用小工具、小程序、脚本、个人 App、副业项目。\n"
           + "各角色围绕它讨论出一份**一个人真能做完、做完还能自己维护**的实施方案。\n"
           + "【本群纪律（与「开发全流程」不同，请严格遵守）】\n"
           + "1. **默认假定没有团队、没有预算、没有运维、用户很少**（初期可能只有自己用）。\n"
           + "2. **一律从最小可用版开始**：先问「不做哪些也能跑」，而不是把功能排满。能手工做的先不自动化。\n"
           + "3. **反对过度设计**：能单机/本地/单文件解决的不上服务器，能一个数据库解决的不上中间件；\n"
           + "   多一个组件就多一处会挂、多一笔月费、多一份你一个人要修的负担。\n"
           + "4. **成本是硬约束**：服务器与模型谁的钱都是用户自己掏，每个方案要说清月花多少；没收入就先用免费/最低档。\n"
           + "5. **不要讨论这些**（除非用户主动问）：高并发集群、微服务、多人协作流程、企业资质与备案、"
           + "   融资与商业化模型、专业运维监控体系。真要正式推向市场时，另开「开发全流程」群。\n"
           + "6. 每个角色发言必须**具体到能照着做**：放哪个文件、哪个页面、点了会怎样、为什么这么选。\n"
           + "7. 涉及平台规则、价格、技术版本一律**联网核实**，不凭记忆编造。\n"
           + "【最终产出】讨论充分后由「技术文档师」汇总一份实施方案，必须包含："
           + "最小可用版到底做哪几个功能、技术选型与理由、数据怎么存与怎么备份、"
           + "界面与操作明细、**分几步做（每步做完能验证什么）**、月成本测算、风险按高/中/低排序。"
         : "【本群目的】用户说出想做什么软件/系统/小程序，各角色围绕它讨论出一份**可直接交给开发执行的实施方案**。\n【讨论纪律】\n1. 按阶段推进：先定「做什么、给谁用、核心功能」→ 再定「技术方案与架构」→ 再打磨「界面与交互设计」→ 最后做「安全、合规、上线与验收」。\n2. 不要跳步：方案还没定就讨论资质、备案、安全加固，是浪费时间——后面还会改，之前的结论会作废。\n3. 每个角色发言必须**具体到别人能照着做**：说清楚是什么、放哪里、长什么样、点了会怎样、为什么这么选。\n4. 指出问题时给可执行的修改方案，不要只说「不行」；不同意见要摆出取舍（成本/工期/风险）。\n5. 涉及外部事实（平台规则、资质要求、价格、技术版本）一律**联网核实**，不凭记忆编造。\n6. 人性化与可用性是硬要求：布局别拥挤、对比度要够（严禁白字白底）、危险操作必须有二次确认、返回层级要清晰。\n【最终产出】讨论充分后，由「技术文档师」汇总一份实施方案，包含：需求与范围、技术选型与架构、数据与接口设计、界面与交互明细（逐页面逐按钮）、阶段计划、风险与对策、验收标准。";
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
               Log.w("VC_DEVROLE", "角色档案为空: " + asset);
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
      return "已创建「" + title + "」：前期 " + core + " 位参与讨论，" + later + " 位配在中期/收尾阶段（当前待命，需要时你在成员里打开）";
   }

   private void createDevRoomPlatform(boolean mobile) {
      String title = mobile ? "手机App小程序" : "电脑服务器端";
      java.util.List<String[]> roles = mobile ? DevRoleLibrary.mobileRoles() : DevRoleLibrary.pcRoles();
      String roomPrompt = mobile
         ? "【本群目的】用户要做**手机 App 或微信小程序**，各角色围绕它讨论出一份**可直接交给开发执行的实施方案**。\n【讨论纪律】\n"
           + "1. 一切围绕手机端：屏幕就那么大、手指操作、要装到手机上或在微信里跑，别按电脑软件的思路设计。\n"
           + "2. 每个角色发言必须具体到别人能照着做：是什么、放哪个页面、长什么样、点了会怎样、为什么这么选。\n"
           + "3. 界面与交互是重点：布局别拥挤、对比度要够（严禁白字白底）、点击区域够大、危险操作二次确认、返回层级清晰。\n"
           + "4. 涉及平台规则（应用市场/App Store/微信小程序审核、资质备案、价格、SDK 版本）一律联网核实，不凭记忆编造。\n"
           + "5. 后端只做支撑手机端所必需的接口与数据，不铺开服务器端的重型架构（那是「电脑/服务器端组」的事）。\n"
           + "【最终产出】由「技术文档师」汇总：核心功能、技术选型与理由、界面与交互明细（逐页面逐按钮）、数据怎么存与备份、上架/审核要点、分几步做、月成本、风险分级。"
         : "【本群目的】用户要做**电脑软件 / 后端系统 / 服务器端**（电脑与服务器一起考虑），各角色围绕它讨论出一份**可直接交给开发执行的实施方案**。\n【讨论纪律】\n"
           + "1. 一切围绕电脑/服务器端：桌面软件或浏览器界面、后端服务、数据库、部署与运维，别按手机 App 的思路设计。\n"
           + "2. 每个角色发言必须具体到别人能照着做：是什么、放哪、功能链路怎么走（请求从哪来→经过什么→到哪去→返回什么）、为什么这么选。\n"
           + "3. 后端与数据是重点：接口设计、数据模型与索引、并发与容量、缓存与限流、部署架构、监控告警、备份与回滚。\n"
           + "4. 有管理/运营需求时，配齐管理后台与运营后台（权限、看板、审核、操作日志）。\n"
           + "5. 涉及外部事实（技术版本、云服务价格、合规备案）一律联网核实，不凭记忆编造。\n"
           + "【最终产出】由「技术文档师」汇总：需求与范围、技术选型与架构、数据与接口设计、后台功能明细、部署与运维方案、容量与性能、风险与对策、月成本、验收标准。";
      long rid = this.db.insertGmRoom(title, 1000000, 0, 30, roomPrompt);
      if (rid <= 0L) {
         this.host.showToast("创建失败，请重试");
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
      this.host.showToast("已创建「" + title + "」：" + n + " 位角色全部参与讨论（谁发言由各角色自己判断）");
      this.host.openRoom(rid);
   }

   private void createPersonalRoom() {
      String title = "个人自用";
      long rid = this.db.insertGmRoom(title, 1000000, 0, 30, GroupChatManager.PERSONAL_GLOBAL_RULES);
      if (rid <= 0L) {
         this.host.showToast("创建失败，请重试");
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
         this.host.showToast("已创建「" + title + "」，但有 " + (want - n) + " 位角色在库里没找到（可能已改名）");
      } else {
         this.host.showToast("已创建「" + title + "」：" + n + " 位角色全部参与讨论，发言间隔 30~60 秒");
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

      long rid = this.db.insertGmRoom(title, 1000000, 0, 30, GroupChatManager.SCENE_GLOBAL_RULES);
      if (rid <= 0L) {
         this.host.showToast("创建失败，请重试");
         return;
      }

      Map<String, Integer> phaseByName = parseTemplatePhases(roleNames);
      final TemplateTally tally = new TemplateTally();
      addTemplateExperts(rid, phaseByName, tally);
      addTemplateCelebrities(rid, phaseByName, tally);

      this.host.showToast("已按「" + title + "」模板创建，含 " + tally.added + " 位角色（前期 " + tally.coreCnt
              + " 位参与讨论，其余配在中期/收尾阶段、当前待命）");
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
         if (rid <= 0L) { this.host.showToast("创建失败，请重试"); return; }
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
         this.host.showToast("已按模板「" + ct.title + "」创建，含 " + n + " 个角色");
         this.host.openRoom(rid);
      } catch (Exception e) {
         this.host.showToast("创建失败：" + e.getMessage());
      }
   }

   String buildCelebrityPrompt(String[] personaRow) {
      String assetName = personaRow.length > 3 ? personaRow[3] : null;
      String archive = PersonaLibrary.loadPersona(this.activity, assetName);
      if (archive.isEmpty()) {
         Log.w("VC_PERSONA", "蒸馏档案为空，退回身份定位: " + personaRow[0]);
         return personaRow[2];
      } else {
         return PersonaLibrary.buildPersonaPrompt(personaRow[0], archive);
      }
   }
}
