package com.linyuan.app.groupchat;

import com.linyuan.app.data.AppDatabase;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 每轮发言的排程规则：成员排序、少数派筛选、重复提问判定。纯计算，不碰数据库。 */
final class GmRoundPlan {

   static final int MINORITY_MAJORITY_PERCENT = 50;

   private GmRoundPlan() { }

   /** 显式 sortOrder 优先（>0 才算设置过），其次按角色分组，最后按 id。 */
   static List<AppDatabase.GmMember> orderMembers(List<AppDatabase.GmMember> members) {
      List<AppDatabase.GmMember> out = new ArrayList<>(members);
      Collections.sort(out, (a, b) -> {
         boolean aSet = a.sortOrder > 0, bSet = b.sortOrder > 0;
         if (aSet && bSet) return Integer.compare(a.sortOrder, b.sortOrder);
         if (aSet != bSet) return aSet ? -1 : 1;
         int ga = GroupChatRules.roleGroupOf(a.name), gb = GroupChatRules.roleGroupOf(b.name);
         if (ga != gb) return ga - gb;
         return Long.compare(a.id, b.id);
      });
      return out;
   }

   /**
    * 已确认过半时，返回尚未确认的活跃成员（按给定顺序）；否则返回空表。
    */
   static List<AppDatabase.GmMember> minority(List<AppDatabase.GmMember> orderedMembers,
                                              int confirmed,
                                              List<String> notConfirmed) {
      List<AppDatabase.GmMember> active = new ArrayList<>();
      for (AppDatabase.GmMember m : orderedMembers) {
         if (m.active) active.add(m);
      }
      if (active.size() < 2) return new ArrayList<>();
      if (confirmed * 100 <= active.size() * MINORITY_MAJORITY_PERCENT) return new ArrayList<>();
      List<AppDatabase.GmMember> left = new ArrayList<>();
      for (AppDatabase.GmMember m : active) {
         if (notConfirmed.indexOf(m.name) >= 0) left.add(m);
      }
      return left;
   }

   /** 少数派阶段只留未确认者和被拉回的人；不活跃的成员原样保留。 */
   static List<AppDatabase.GmMember> narrowToMinority(List<AppDatabase.GmMember> members,
                                                      List<String> notConfirmed,
                                                      java.util.Set<Long> pulledIds) {
      List<AppDatabase.GmMember> out = new ArrayList<>();
      for (AppDatabase.GmMember m : members) {
         if (!m.active) { out.add(m); continue; }
         if (notConfirmed.indexOf(m.name) < 0 && !pulledIds.contains(m.id)) continue;
         out.add(m);
      }
      return out;
   }

   /** 少数派阶段还能被拉的成员名（换行分隔）；一个都没有时返回 null。 */
   static String pullableNames(List<AppDatabase.GmMember> orderedMembers,
                               List<String> notConfirmed,
                               java.util.Set<Long> pulledIds) {
      StringBuilder sb = new StringBuilder();
      for (AppDatabase.GmMember m : orderedMembers) {
         if (!m.active) {
            continue;
         }
         if (notConfirmed.indexOf(m.name) >= 0) {
            continue;
         }
         if (pulledIds.contains(m.id)) {
            continue;
         }
         sb.append(m.name).append("\n");
      }
      return sb.length() == 0 ? null : sb.toString();
   }

   /** 太短、重复、或一者是另一者的子串（且较短者≥6字）都算重复提问。 */
   static boolean shouldSkipQuestion(List<AppDatabase.GmInquiryItem> existing, String q) {
      String key = GroupChatRules.normalizeQuestion(q);
      if (key.length() < 4) return true;
      for (AppDatabase.GmInquiryItem it : existing) {
         String k2 = GroupChatRules.normalizeQuestion(it.question);
         if (k2.length() < 4) continue;
         if (k2.equals(key)) return true;

         String shorter = k2.length() <= key.length() ? k2 : key;
         String longer = k2.length() <= key.length() ? key : k2;
         if (shorter.length() >= 6 && longer.contains(shorter)) return true;
      }
      return false;
   }
}
