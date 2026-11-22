package com.linyuan.app.groupchat;

import com.linyuan.app.data.AppDatabase;

import java.util.ArrayList;
import java.util.List;

/** 少数派续议阶段的两条系统提示：激活时、以及续议后全员确认时。 */
final class GmMinorityNotice {
   private GmMinorityNotice() { }

   /** 把少数派成员名按顺序取出来（提示里要列名单）。 */
   static List<String> namesOf(List<AppDatabase.GmMember> minority) {
      List<String> names = new ArrayList<>();
      for (AppDatabase.GmMember m : minority) {
         if (m.name != null && !m.name.trim().isEmpty()) names.add(m.name.trim());
      }
      return names;
   }

   static String activated(int confirmed, int active, List<AppDatabase.GmMember> minority) {
      return "已有过半角色（" + confirmed + "/" + active
              + "）确认了当前方案，剩下的 " + minority.size() + " 位（"
              + GmText.joinNames(namesOf(minority), 8) + "）按原顺序继续讨论。"
              + "已确认的角色先不参与（上下文与结论都还留着）；"
              + "他们若觉得需要，可以用 pull_expert 把已确认的人拉回来一起讨论。";
   }

   static String doneAfter(int rounds) {
      return "续议的 " + Math.max(0, rounds) + " 轮内，剩余角色也全部确认，讨论完成。"
              + "导出用底部「\ud83d\udcc4 导出」。";
   }
}