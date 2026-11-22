package com.linyuan.app.groupchat;

import com.linyuan.app.data.AppDatabase;

import java.util.ArrayList;
import java.util.List;

/** 阶段切换的提示：哪些待命角色配了这一阶段、提示文案怎么拼。纯计算。 */
final class GmPhaseNotice {

   private GmPhaseNotice() { }

   /** 探索/深化算第 1 段，收敛/定稿算第 2 段。 */
   static int memberPhaseFor(int wantPhase) {
      return wantPhase == 1 ? 1 : 2;
   }

   /** 配了本阶段（含更早阶段）、但当前未参与讨论、且不是手动待命的角色。 */
   static List<String> pendingNames(List<AppDatabase.GmMember> members, int memberPhaseNow) {
      List<String> pending = new ArrayList<>();
      for (AppDatabase.GmMember m : members) {
         if (m.manualStandby) continue;
         if (m.phase != 0 && m.phase <= memberPhaseNow && !m.active) pending.add(m.name);
      }
      return pending;
   }

   static String text(String stageName, int confirmed, int active, List<String> pending) {
      String progress = "已确认 " + confirmed + "/" + active;
      if (pending.isEmpty()) {
         return "\u23f8 已进入「" + stageName + "」阶段（" + progress + "）。";
      }
      return "\u23f8 已进入「" + stageName + "」阶段（" + progress + "）。以下角色配了本阶段、但当前是**待命**状态："
              + GmText.joinNames(pending, 12)
              + "\n（是否参与讨论由你决定：在「成员」里把需要的角色设为「参与讨论」；不设就继续待命。）";
   }

   static String marker(String stageName) {
      return "进入「" + stageName + "」阶段";
   }
}