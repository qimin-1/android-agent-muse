package com.linyuan.app.groupchat;

import com.linyuan.app.data.AppDatabase;

import java.util.List;

/** 断点续跑的锚点推断：从失败通知里取角色名、判断是否已恢复、算出该从谁之后继续。纯计算。 */
final class GmResumeAnchor {

   private GmResumeAnchor() { }

   /** "⚠️ 测试角色 请求失败：..." → "测试角色"；取不到返回 null。 */
   static String roleNameFromFailureNotice(String content) {
      if (content == null) return null;
      int idx = content.indexOf("请求失败");
      if (idx <= 0) return null;
      String head = content.substring(0, idx).trim();
      head = head.replace("\u26a0\ufe0f", "").replace("\u26a0", "").trim();
      return head.isEmpty() ? null : head;
   }

   /** 最后一条真正发言（非系统、有 memberId）的消息的成员 id；没有返回 -1。 */
   static long lastSpeakingMemberId(List<AppDatabase.GmMessage> msgs) {
      for (int i = msgs.size() - 1; i >= 0; --i) {
         AppDatabase.GmMessage m = msgs.get(i);
         String kind = m.kind == null ? "" : m.kind;
         if (m.memberId > 0L && !"system".equals(kind)) return m.memberId;
      }
      return -1L;
   }

   /** 该成员在 msgId 之后是否已经发过言（说明那次失败已经恢复）。 */
   static boolean memberSpokeAfter(List<AppDatabase.GmMessage> msgs, long msgId, long memberId) {
      for (AppDatabase.GmMessage m : msgs) {
         if (m.id > msgId && m.memberId == memberId) return true;
      }
      return false;
   }

   /**
    * 最近一条尚未恢复的失败通知对应的角色名：从末尾往前只扫连续的 system 消息，
    * 找到「请求失败」且能解析角色、成员存在、之后没有非思考发言的那条即返回。
    */
   static String pendingFailureRole(List<AppDatabase.GmMessage> msgs,
                                    List<AppDatabase.GmMember> members) {
      if (msgs == null) {
         return null;
      }
      for (int i = msgs.size() - 1; i >= 0; --i) {
         AppDatabase.GmMessage m = msgs.get(i);
         String kind = m.kind == null ? "" : m.kind;
         if (!"system".equals(kind)) {
            break;
         }
         String c = m.content == null ? "" : m.content;
         if (!c.contains("请求失败")) {
            continue;
         }
         String name = roleNameFromFailureNotice(c);
         if (name == null) {
            continue;
         }
         AppDatabase.GmMember failed = memberNamed(members, name);
         if (failed == null) {
            continue;
         }
         return spokeAfterIgnoringThought(msgs, m.id, failed.id) ? null : failed.name;
      }
      return null;
   }

   private static AppDatabase.GmMember memberNamed(List<AppDatabase.GmMember> members, String name) {
      if (members == null) {
         return null;
      }
      for (AppDatabase.GmMember m : members) {
         if (name.equals(m.name)) {
            return m;
         }
      }
      return null;
   }

   /**
    * 续跑锚点用：从末尾往前扫连续 system 消息，返回最近一个「失败后还没再发言」的成员；
    * 已恢复的失败继续往前找。
    */
   static AppDatabase.GmMember unrecoveredFailureMember(List<AppDatabase.GmMessage> msgs,
                                                        List<AppDatabase.GmMember> members) {
      if (msgs == null) {
         return null;
      }
      for (int i = msgs.size() - 1; i >= 0; --i) {
         AppDatabase.GmMessage m = msgs.get(i);
         String kind = m.kind == null ? "" : m.kind;
         if (!"system".equals(kind)) {
            break;
         }
         String c = m.content == null ? "" : m.content;
         if (!c.contains("请求失败")) {
            continue;
         }
         String name = roleNameFromFailureNotice(c);
         if (name == null) {
            continue;
         }
         AppDatabase.GmMember failed = memberNamed(members, name);
         if (failed == null) {
            continue;
         }
         if (memberSpokeAfter(msgs, m.id, failed.id)) {
            continue;
         }
         return failed;
      }
      return null;
   }

   private static boolean spokeAfterIgnoringThought(List<AppDatabase.GmMessage> msgs,
                                                    long msgId, long memberId) {
      for (AppDatabase.GmMessage m : msgs) {
         if (m.id > msgId && m.memberId == memberId && !m.isThought) {
            return true;
         }
      }
      return false;
   }

   /** 目标成员在发言顺序里的前一位；目标不在列表里时返回最后一位（与原实现一致）。 */
   static long anchorBefore(List<AppDatabase.GmMember> ordered, long memberId) {
      long anchor = 0L;
      for (AppDatabase.GmMember m : ordered) {
         if (m.id == memberId) break;
         anchor = m.id;
      }
      return anchor;
   }

   /** 锚点在列表中的下标；不在列表里返回 -1。 */
   static int skipUntilIndex(List<AppDatabase.GmMember> ordered, long anchorMemberId) {
      if (anchorMemberId <= 0L) return -1;
      for (int i = 0; i < ordered.size(); i++) {
         if (ordered.get(i).id == anchorMemberId) return i;
      }
      return -1;
   }

   /** 一次讨论的起跑点：从第几轮开始、跳过到谁为止、是不是续跑。 */
   static final class Resume {
      /** 断点轮次；0 表示没有断点。 */
      final int round;
      /** 实际从第几轮开始跑（没有断点时是第 1 轮）。 */
      final int startRound;
      /** 续跑时第一轮跳过到这位成员为止（含）。 */
      final long afterMemberId;
      final boolean resumed;

      Resume(int round, long afterMemberId) {
         this.round = round;
         this.afterMemberId = afterMemberId;
         this.resumed = round > 0;
         this.startRound = round > 0 ? round : 1;
      }
   }

   /**
    * 断点解析：优先用房间里的断点字段；没有就按消息历史推断（老数据没有这两个字段）。
    * 轮次上限在这里一并夹紧，调用方不用再判。
    *
    * @param inferredAnchor inferResumeAnchor 的结果，没推断过传 -1
    */
   static Resume resolve(int lastRound, long lastMemberId, long inferredAnchor, int maxRounds) {
      int round = lastRound;
      long after = lastMemberId;
      if (round <= 0 && inferredAnchor >= 0L) {
         round = 1;
         after = inferredAnchor;
      }
      if (round > maxRounds) round = maxRounds;
      return new Resume(round, after);
   }

   /** 续跑第一轮是否跳过这一位：找到锚点就按位置，找不到就按 id 大小。 */
   static boolean skipForResume(int index, long memberId, int skipUntilIndex, long anchorMemberId) {
      if (anchorMemberId <= 0L) return false;
      return skipUntilIndex >= 0 ? index <= skipUntilIndex : memberId <= anchorMemberId;
   }
}