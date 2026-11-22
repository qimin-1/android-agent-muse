package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;

import org.json.JSONObject;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/**
 * 成员群聊工具分派的行为快照：每个工具名的返回文本 + 数据库副作用 + 宿主回调合并后取 SHA-256。
 * 哈希是「handle 还是一整坨」时算出来的，拆成分派器 + 每工具一个方法后必须一模一样。
 */
public class GmGroupToolHandlerTest {

   /** 拆分前算出的快照哈希。 */
   private static final String EXPECTED = "ae17fedc17140813bdcdbcfbe3e32f215c84cdd001c8ee4a034b6f8203ee554e";

   @Test
   public void everyGroupToolKeepsItsExactBehavior() throws Exception {
      StringBuilder all = new StringBuilder();
      for (Scenario sc : scenarios()) {
         FakeDb db = new FakeDb(sc);
         FakeHost host = new FakeHost(db, sc);
         GmGroupToolHandler h = new GmGroupToolHandler(host);
         String out;
         try {
            out = h.handle(903L, sc.name, sc.args, sc.citeOwner);
         } catch (Exception e) {
            out = "THROWN:" + e.getClass().getName() + ":" + e.getMessage();
         }
         all.append("=== ").append(sc.name).append(" #").append(sc.tag).append('\n');
         all.append(out).append('\n');
         all.append("--db--\n").append(db.log).append('\n');
         all.append("--host--\n").append(host.log).append('\n');
      }
      String digest = sha256(all.toString());
      assertEquals("snapshot digest mismatch, actual=" + digest, EXPECTED, digest);
   }

   private static String sha256(String s) throws Exception {
      MessageDigest md = MessageDigest.getInstance("SHA-256");
      byte[] d = md.digest(s.getBytes(StandardCharsets.UTF_8));
      StringBuilder sb = new StringBuilder();
      for (byte b : d) sb.append(String.format("%02x", b));
      return sb.toString();
   }

   private static List<Scenario> scenarios() throws Exception {
      List<Scenario> out = new ArrayList<>();

      out.add(sc("read_questions", "default", args()));

      Scenario convAdmin = sc("confirm_convergence", "admin", args());
      convAdmin.citeOwner = "管理员";
      out.add(convAdmin);
      Scenario convNone = sc("confirm_convergence", "no-speaker", args());
      convNone.speakingMemberId = 0L;
      out.add(convNone);
      out.add(sc("confirm_convergence", "ok", args()));

      out.add(sc("search_user_archive", "null-args", null));
      out.add(sc("search_user_archive", "kw", args("keyword", "登录")));
      Scenario searchLimit = sc("search_user_archive", "limit0", args("limit", 0));
      out.add(searchLimit);

      out.add(sc("fetch_user_archive", "null-args", null));
      out.add(sc("fetch_user_archive", "no-id", args()));
      Scenario fetchEmpty = sc("fetch_user_archive", "no-pairs", args("demand_id", 7));
      fetchEmpty.qaPairs = 0;
      out.add(fetchEmpty);
      out.add(sc("fetch_user_archive", "ok", args("demand_id", 7, "keyword", "登录")));
      Scenario fetchAdmin = sc("fetch_user_archive", "admin-owner", args("demand_id", 7));
      fetchAdmin.citeOwner = "管理员";
      out.add(fetchAdmin);
      Scenario fetchNoSpeaker = sc("fetch_user_archive", "no-speaker-name", args("demand_id", 7));
      fetchNoSpeaker.speakerName = null;
      out.add(fetchNoSpeaker);

      out.add(sc("remember_research", "empty", args()));
      Scenario remNoSpeaker = sc("remember_research", "no-speaker", args("content", "结论内容"));
      remNoSpeaker.speakingMemberId = 0L;
      out.add(remNoSpeaker);
      out.add(sc("remember_research", "ok", args("content", "这是压缩后的结论")));
      out.add(sc("remember_research", "drop-raw", args("content", "这是压缩后的结论", "drop_raw_materials", true)));
      Scenario remPoolFail = sc("remember_research", "pool-fail", args("content", "结论", "drop_raw_materials", true));
      remPoolFail.poolInsertFails = true;
      out.add(remPoolFail);
      Scenario remTooBig = sc("remember_research", "over-cap", args("content", "超额的结论"));
      remTooBig.memoryOk = false;
      out.add(remTooBig);

      out.add(sc("search_material_pool", "null-args", null));
      out.add(sc("search_material_pool", "kw", args("keyword", "资料", "limit", 2)));

      out.add(sc("fetch_material_pool", "no-id", args()));
      Scenario fetchPoolEnd = sc("fetch_material_pool", "at-end", args("pool_id", 5));
      fetchPoolEnd.poolContent = "";
      out.add(fetchPoolEnd);
      out.add(sc("fetch_material_pool", "ok", args("pool_id", 5)));
      out.add(sc("fetch_material_pool", "max-chars", args("pool_id", 5, "max_chars", 999999)));
      Scenario poolMissing = sc("fetch_material_pool", "missing", args("pool_id", 77));
      poolMissing.poolTotal = 0L;
      out.add(poolMissing);

      out.add(sc("web_search", "default", args()));
      Scenario webMissing = sc("web_search", "no-handler", args());
      webMissing.webNull = true;
      out.add(webMissing);
      out.add(sc("不存在的工具", "default", args()));
      return out;
   }

   private static Scenario sc(String name, String tag, JSONObject args) {
      return new Scenario(name, tag, args);
   }

   private static JSONObject args() throws Exception {
      return new JSONObject();
   }

   private static JSONObject args(String k1, Object v1) throws Exception {
      JSONObject o = new JSONObject();
      o.put(k1, v1);
      return o;
   }

   private static JSONObject args(String k1, Object v1, String k2, Object v2) throws Exception {
      JSONObject o = args(k1, v1);
      o.put(k2, v2);
      return o;
   }

   private static final class Scenario {
      final String name;
      final String tag;
      final JSONObject args;
      String citeOwner = null;
      long speakingMemberId = 5L;
      String speakerName = "甲";
      int qaPairs = 2;
      boolean memoryOk = true;
      boolean poolInsertFails = false;
      boolean webNull = false;
      long poolTotal = 1200L;
      String poolContent = "池子正文片段";

      Scenario(String name, String tag, JSONObject args) {
         this.name = name;
         this.tag = tag;
         this.args = args;
      }
   }

   /** 假数据库： canned 数据 + 记录所有写操作。 */
   private static final class FakeDb implements GmGroupToolHandler.Db {
      final StringBuilder log = new StringBuilder();
      final Scenario sc;

      FakeDb(Scenario sc) {
         this.sc = sc;
      }

      public List<AppDatabase.GmQaRoomBrief> searchGmQaRooms(String keyword, int limit) {
         this.log.append("searchGmQaRooms ").append(keyword).append(' ').append(limit).append('\n');
         List<AppDatabase.GmQaRoomBrief> out = new ArrayList<>();
         AppDatabase.GmQaRoomBrief a = new AppDatabase.GmQaRoomBrief();
         a.roomId = 501L;
         a.roomTitle = "老群 A";
         a.roomGoal = "做命令行工具";
         a.pairCount = 3;
         a.answeredCount = 2;
         a.lastAt = 1750000000000L;
         out.add(a);
         AppDatabase.GmQaRoomBrief b = new AppDatabase.GmQaRoomBrief();
         b.roomId = 502L;
         b.roomTitle = "老群 B";
         b.roomGoal = "写文档";
         b.pairCount = 1;
         b.answeredCount = 0;
         b.lastAt = 1750000100000L;
         out.add(b);
         return out;
      }

      public int countGmQaArchiveRooms() {
         return 7;
      }

      public int countGmQaPairs(long demandId, String keyword) {
         return this.sc.qaPairs;
      }

      public List<AppDatabase.GmQaPair> fetchGmQaPairs(long demandId, String keyword, int offset, int limit) {
         this.log.append("fetchGmQaPairs ").append(demandId).append(' ').append(keyword)
               .append(' ').append(offset).append(' ').append(limit).append('\n');
         List<AppDatabase.GmQaPair> out = new ArrayList<>();
         if (this.sc.qaPairs <= 0) return out;
         AppDatabase.GmQaPair p = new AppDatabase.GmQaPair();
         p.id = 9001L;
         p.roomId = demandId;
         p.roomTitle = "老群 A";
         p.roomGoal = "做命令行工具";
         p.asker = "我";
         p.question = "用哪个语言？";
         p.answer = "Rust";
         p.answered = true;
         out.add(p);
         if (this.sc.qaPairs > 1) {
            AppDatabase.GmQaPair q = new AppDatabase.GmQaPair();
            q.id = 9002L;
            q.roomId = demandId;
            q.roomTitle = "老群 A";
            q.roomGoal = "做命令行工具";
            q.asker = "我";
            q.question = "要不要联网搜？";
            q.answer = "要";
            q.answered = true;
            out.add(q);
         }
         return out;
      }

      public void insertGmCitation(long roomId, String memberName, long demandRoomId, String demandTitle,
                                   String demandGoal, long qaArchiveId, String asker, String question, String answer) {
         this.log.append("citation ").append(roomId).append(' ').append(memberName).append(' ')
               .append(demandRoomId).append(' ').append(qaArchiveId).append(' ').append(question).append('\n');
      }

      public AppDatabase.GmMember getGmMember(long memberId) {
         AppDatabase.GmMember m = new AppDatabase.GmMember();
         m.id = memberId;
         m.name = "甲";
         m.roleDesc = "创意";
         return m;
      }

      public List<AppDatabase.GmMessage> listGmMessagesBySpeaker(long roomId, String speaker) {
         this.log.append("listGmMessagesBySpeaker ").append(roomId).append(' ').append(speaker).append('\n');
         List<AppDatabase.GmMessage> out = new ArrayList<>();
         out.add(msg(11L, "chat", "发言正文\n@@TOOLS:└ 资料内容：第一份原始资料"));
         out.add(msg(12L, "system", "系统提示，不入池"));
         AppDatabase.GmMessage none = msg(13L, "chat", null);
         out.add(none);
         out.add(msg(14L, "chat", "没有工具段的发言"));
         return out;
      }

      public long insertGmPoolItem(long roomId, String owner, String sourceTag, String content) {
         if (this.sc.poolInsertFails) {
            throw new IllegalStateException("池子写不进去");
         }
         this.log.append("poolItem ").append(roomId).append(' ').append(owner).append(' ')
               .append(sourceTag).append(' ').append(content).append('\n');
         return 77L;
      }

      public boolean setGmAgentMemory(long roomId, long memberId, String content, boolean dropRaw) {
         this.log.append("memory ").append(roomId).append(' ').append(memberId).append(' ')
               .append(dropRaw).append(' ').append(content).append('\n');
         return this.sc.memoryOk;
      }

      public List<AppDatabase.GmPoolItem> searchGmPool(long roomId, String keyword, int limit) {
         this.log.append("searchGmPool ").append(keyword).append(' ').append(limit).append('\n');
         List<AppDatabase.GmPoolItem> out = new ArrayList<>();
         AppDatabase.GmPoolItem a = new AppDatabase.GmPoolItem();
         a.id = 5L;
         a.roomId = roomId;
         a.owner = "甲";
         a.sourceTag = "#11 的资料";
         a.content = "第一份原始资料";
         a.contentLen = 6L;
         a.tokens = 4;
         out.add(a);
         return out;
      }

      public long[] poolStats(long roomId) {
         return new long[]{3L, 450L};
      }

      public long gmPoolContentLen(long roomId, long id) {
         return this.sc.poolTotal;
      }

      public String fetchGmPoolContent(long roomId, long id, int offsetChars, int maxChars) {
         this.log.append("fetchGmPoolContent ").append(id).append(' ').append(offsetChars)
               .append(' ').append(maxChars).append('\n');
         return this.sc.poolContent;
      }

      private static AppDatabase.GmMessage msg(long seq, String kind, String content) {
         AppDatabase.GmMessage m = new AppDatabase.GmMessage();
         m.id = seq;
         m.seq = (int) seq;
         m.memberId = 1L;
         m.speaker = "甲";
         m.kind = kind;
         m.content = content;
         return m;
      }
   }

   /** 假宿主：记录所有回调，顺带提供提问板/发言人等 canned 返回。 */
   private static final class FakeHost implements GmGroupToolHandler.Host {
      final FakeDb db;
      final StringBuilder log = new StringBuilder();
      final Scenario sc;

      FakeHost(FakeDb db, Scenario sc) {
         this.db = db;
         this.sc = sc;
      }

      public GmGroupToolHandler.Db db() {
         return this.db;
      }

      public long speakingMemberId(long roomId) {
         return this.sc.speakingMemberId;
      }

      public String currentSpeakerName(long roomId) {
         return this.sc.speakerName;
      }

      public String buildQuestionBoard(long roomId, boolean includeAnswered) {
         return "BOARD:" + roomId + ":" + includeAnswered;
      }

      public AiClient.ToolHandler webToolHandler() {
         if (this.sc.webNull) return null;
         return new AiClient.ToolHandler() {
            public String handle(String name, JSONObject arguments) {
               return "WEB:" + name;
            }
         };
      }

      public void logWarn(String tag, String msg) {
         this.log.append("warn ").append(tag).append(' ').append(msg).append('\n');
      }
   }
}
