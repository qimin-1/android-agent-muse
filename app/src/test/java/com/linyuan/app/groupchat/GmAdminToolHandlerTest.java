package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;

import org.json.JSONObject;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 管理员工具分派的行为快照：每个工具名的返回文本 + 数据库副作用 + 宿主回调合并后取 SHA-256。
 * 哈希是「handleAdminTool 还是一整坨」时算出来的，拆成分派器 + 每工具一个方法后必须一模一样。
 */
public class GmAdminToolHandlerTest {

   /** 拆分前算出的快照哈希。 */
   private static final String EXPECTED = "02a10d824c17a0cd72f5d2125951dd7ef9d0ad10983fc04e9d152d3ea531ac42";

   @Test
   public void everyAdminToolKeepsItsExactBehavior() throws Exception {
      StringBuilder all = new StringBuilder();
      for (Scenario sc : scenarios()) {
         FakeDb db = new FakeDb();
         FakeHost host = new FakeHost(db);
         host.pendingFailure = sc.pendingFailure;
         host.running = sc.running;
         host.webNull = sc.webNull;
         GmAdminToolHandler h = new GmAdminToolHandler(host);
         String out;
         try {
            out = h.handleAdminTool(4L, sc.name, sc.args);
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
      out.add(sc("web_search", "default", args()));
      out.add(sc("web_search", "no-handler", args(), "甲", false, true));
      out.add(sc("fetch_url", "url", args("url", "https://example.com")));
      out.add(sc("list_experts", "default", args()));
      out.add(sc("read_discussion", "default", args()));
      out.add(sc("read_discussion", "limit1", args("limit", 1)));
      out.add(sc("read_discussion", "trim", args("full", false, "maxChars", 200)));
      out.add(sc("read_discussion", "seq", args("seq", 2)));
      out.add(sc("read_plans", "default", args()));
      out.add(sc("read_usage", "default", args()));
      out.add(sc("read_feedback", "default", args()));
      out.add(sc("propose_remove_member", "ok", args("names", "甲")));
      out.add(sc("propose_remove_member", "builtin", args("names", "内置乙")));
      out.add(sc("propose_remove_member", "missing", args("names", "查无此人")));
      out.add(sc("propose_remove_member", "empty", args()));
      out.add(sc("propose_order", "ok", args("order", "丙、甲")));
      out.add(sc("propose_order", "unmatched", args("order", "查无此人")));
      out.add(sc("propose_order", "empty", args()));
      out.add(sc("propose_member_config", "ok", args("changes", "甲|model|新模型\n丙|think|3")));
      out.add(sc("propose_member_config", "provider", args("changes", "甲|provider|OpenAI")));
      out.add(sc("propose_member_config", "bad", args("changes", "格式不对")));
      out.add(sc("read_role_library", "keyword", args("keyword", "架构")));
      out.add(sc("read_role_library", "lib-name", args("name", "库角色")));
      out.add(sc("read_role_library", "member-name", args("name", "甲")));
      out.add(sc("read_role_library", "not-in-lib", args("name", "查无此人")));
      out.add(sc("propose_add_member", "single", args("name", "新角色", "roleDesc", "测试位", "prompt", "你是新角色")));
      out.add(sc("propose_add_member", "celebrity", args("name", "马斯克式思维")));
      out.add(sc("propose_add_member", "many", args("members", manyMembers())));
      out.add(sc("propose_add_member", "empty", args()));
      out.add(sc("read_questions", "default", args()));
      out.add(sc("read_progress", "default", args()));
      out.add(sc("read_expert_detail", "summary", args()));
      out.add(sc("read_expert_detail", "one", args("name", "甲")));
      out.add(sc("read_expert_detail", "missing", args("name", "查无此人")));
      out.add(sc("read_anomalies", "default", args()));
      out.add(sc("read_anomalies", "limit1", args("limit", 1)));
      out.add(sc("read_basic_info", "default", args()));
      out.add(sc("apply_basic_info", "default", args("content", "新基础信息")));
      out.add(sc("search_user_archive", "default", args("q", "历史")));
      out.add(sc("fetch_user_archive", "default", args("q", "历史")));
      out.add(sc("retry_failed_role", "pending", args()));
      out.add(sc("retry_failed_role", "running", args(), "甲", true, false));
      out.add(sc("retry_failed_role", "none", args(), null, false, false));
      out.add(sc("request_reenroll", "default", args("names", "甲,丙,内置乙,查无此人", "reason", "用户要求重想")));
      out.add(sc("request_reenroll", "empty", args("names", "")));
      out.add(sc("不存在的工具", "default", args()));
      return out;
   }

   private static org.json.JSONArray manyMembers() throws Exception {
      org.json.JSONArray many = new org.json.JSONArray();
      many.put(new JSONObject().put("name", "甲"));
      many.put(new JSONObject().put("name", "丙"));
      return many;
   }

   private static Scenario sc(String name, String tag, JSONObject args) throws Exception {
      return new Scenario(name, tag, args, "甲", false, false);
   }

   private static Scenario sc(String name, String tag, JSONObject args, String pendingFailure, boolean running, boolean webNull) throws Exception {
      return new Scenario(name, tag, args, pendingFailure, running, webNull);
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

   private static JSONObject args(String k1, Object v1, String k2, Object v2, String k3, Object v3) throws Exception {
      JSONObject o = args(k1, v1, k2, v2);
      o.put(k3, v3);
      return o;
   }

   private static final class Scenario {
      final String name;
      final String tag;
      final JSONObject args;
      final String pendingFailure;
      final boolean running;
      final boolean webNull;

      Scenario(String name, String tag, JSONObject args, String pendingFailure, boolean running, boolean webNull) {
         this.name = name;
         this.tag = tag;
         this.args = args;
         this.pendingFailure = pendingFailure;
         this.running = running;
         this.webNull = webNull;
      }
   }

   /** 假数据库： canned 数据 + 记录所有写操作。 */
   private static final class FakeDb implements GmAdminToolHandler.Db {
      final StringBuilder log = new StringBuilder();

      public List<AppDatabase.GmMember> listGmMembers(long roomId) {
         List<AppDatabase.GmMember> out = new ArrayList<>();
         AppDatabase.GmMember a = new AppDatabase.GmMember();
         a.id = 1L;
         a.name = "甲";
         a.avatar = "🤖";
         a.roleDesc = "统筹";
         a.prompt = "你是甲";
         a.model = "模型A";
         a.baseUrl = "http://a";
         a.thinkLevel = 2;
         a.active = true;
         a.usedMsgs = 3;
         a.usedTokens = 300L;
         a.canSearch = true;
         a.confirmedRound = 1;
         a.sortOrder = 2;
         out.add(a);

         AppDatabase.GmMember b = new AppDatabase.GmMember();
         b.id = 2L;
         b.name = "内置乙";
         b.avatar = "🎨";
         b.roleDesc = "内置职能";
         b.prompt = "你是内置乙";
         b.model = "模型B";
         b.baseUrl = "http://b";
         b.thinkLevel = 0;
         b.active = false;
         b.isDefault = true;
         b.usedMsgs = 0;
         b.usedTokens = 0L;
         b.confirmedRound = 0;
         b.sortOrder = 0;
         out.add(b);

         AppDatabase.GmMember c = new AppDatabase.GmMember();
         c.id = 3L;
         c.name = "丙";
         c.avatar = "🧩";
         c.roleDesc = "创意";
         c.prompt = "你是丙";
         c.model = "模型C";
         c.baseUrl = "http://c";
         c.thinkLevel = 1;
         c.active = true;
         c.usedMsgs = 1;
         c.usedTokens = 100L;
         c.canSearch = false;
         c.confirmedRound = 0;
         c.sortOrder = 1;
         out.add(c);
         return out;
      }

      public List<AppDatabase.GmProvider> listGmProviders() {
         List<AppDatabase.GmProvider> out = new ArrayList<>();
         AppDatabase.GmProvider p = new AppDatabase.GmProvider();
         p.id = 1L;
         p.name = "OpenAI";
         p.baseUrl = "http://o";
         p.apiKey = "sk-fake";
         p.models = "gpt-4,gpt-5";
         out.add(p);
         return out;
      }

      public List<AppDatabase.GmMessage> listGmMessages(long roomId, int limit) {
         List<AppDatabase.GmMessage> all = new ArrayList<>();
         all.add(msg(1L, 0L, "我", "chat", "先做个命令行工具", 0, 0L, false));
         all.add(msg(2L, 1L, "甲", "chat", "**甲**：好的，我来写。", 10, 1200L, false));
         all.add(msg(3L, 2L, "内置乙", "system", "系统提示：保持简短", 0, 0L, false));
         all.add(msg(4L, 3L, "丙", "thought", "<think>让我想想</think>先给个方案", 5, 300L, true));
         all.add(msg(5L, 1L, "甲", "chat", degenerate(), 20, 0L, false));
         int from = 0;
         if (limit > 0 && all.size() > limit) from = all.size() - limit;
         return new ArrayList<>(all.subList(from, all.size()));
      }

      public List<AppDatabase.GmDoc> listGmDocs(long roomId) {
         List<AppDatabase.GmDoc> out = new ArrayList<>();
         AppDatabase.GmDoc d = new AppDatabase.GmDoc();
         d.id = 7L;
         d.roomId = roomId;
         d.title = "方案A";
         d.modelName = "模型A";
         out.add(d);
         return out;
      }

      public String getGmDocContent(long id) {
         return "方案A正文";
      }

      public List<AppDatabase.GmFeedback> listGmFeedback(long roomId) {
         List<AppDatabase.GmFeedback> out = new ArrayList<>();
         AppDatabase.GmFeedback f = new AppDatabase.GmFeedback();
         f.id = 1L;
         f.roomId = roomId;
         f.author = "甲";
         f.category = "性能";
         f.title = "有点卡";
         f.detail = "第二次发言开始变慢";
         f.context = "讨论中";
         out.add(f);
         return out;
      }

      public List<AppDatabase.GmInquiry> listGmInquiries(long roomId) {
         List<AppDatabase.GmInquiry> out = new ArrayList<>();
         AppDatabase.GmInquiry inq = new AppDatabase.GmInquiry();
         inq.id = 1L;
         inq.roomId = roomId;
         inq.title = "澄清";
         AppDatabase.GmInquiryItem answered = new AppDatabase.GmInquiryItem("我", "用哪个语言？");
         answered.answer = "Rust";
         inq.items.add(answered);
         out.add(inq);
         return out;
      }

      public List<AppDatabase.GmInquiryItem> listGmUnansweredQuestions(long roomId) {
         List<AppDatabase.GmInquiryItem> out = new ArrayList<>();
         out.add(new AppDatabase.GmInquiryItem("我", "用哪个语言？"));
         return out;
      }

      public List<AppDatabase.GmAnomaly> listGmAnomalies(long roomId, int limit) {
         List<AppDatabase.GmAnomaly> out = new ArrayList<>();
         AppDatabase.GmAnomaly a = new AppDatabase.GmAnomaly();
         a.id = 1L;
         a.roomId = roomId;
         a.round = 2;
         a.memberName = "甲";
         a.kind = "repeat";
         a.detail = "内容重复";
         a.sample = "重复片段重复片段";
         a.createdAt = 1750000000000L;
         out.add(a);
         AppDatabase.GmAnomaly b = new AppDatabase.GmAnomaly();
         b.id = 2L;
         b.roomId = roomId;
         b.round = 3;
         b.memberName = "丙";
         b.kind = "api_fail";
         b.detail = "上游超时";
         b.createdAt = 1750000100000L;
         out.add(b);
         if (limit > 0 && out.size() > limit) return new ArrayList<>(out.subList(0, limit));
         return out;
      }

      public int countGmAnomalies(long roomId) {
         return 7;
      }

      public long insertGmAdminProposal(long roomId, String kind, String payload, String summary) {
         this.log.append("proposal ").append(kind).append(' ').append(payload).append(' ').append(summary).append('\n');
         return 5L;
      }

      public AppDatabase.GmRoom getGmRoom(long roomId) {
         AppDatabase.GmRoom r = new AppDatabase.GmRoom();
         r.id = roomId;
         r.title = "测试群";
         r.contextLimit = 10000;
         r.goalText = "把 CLI 做出来";
         r.globalPrompt = "群全局提示";
         return r;
      }

      public void setGmRoomBlockedUntil(long roomId, long until) {
         this.log.append("blockedUntil ").append(roomId).append(' ').append(until).append('\n');
      }

      public void setGmMemberConfirmedRound(long memberId, int round) {
         this.log.append("confirmed ").append(memberId).append(' ').append(round).append('\n');
      }

      public long insertGmMessage(long roomId, long memberId, String speaker, String avatar, String content,
                                  boolean isThought, String kind, int tokens) {
         this.log.append("message ").append(kind).append(' ').append(content).append('\n');
         return 9L;
      }

      public void insertGmAnomaly(long roomId, int round, long memberId, String memberName, String kind,
                                  String detail, String sample) {
         this.log.append("anomaly ").append(kind).append(' ').append(detail).append('\n');
      }

      private static AppDatabase.GmMessage msg(long seq, long memberId, String speaker, String kind, String content,
                                               int tokens, long durationMs, boolean isThought) {
         AppDatabase.GmMessage m = new AppDatabase.GmMessage();
         m.id = seq;
         m.seq = (int) seq;
         m.memberId = memberId;
         m.speaker = speaker;
         m.kind = kind;
         m.content = content;
         m.tokens = tokens;
         m.durationMs = durationMs;
         m.isThought = isThought;
         return m;
      }

      /** 造一段「自我重复」的正文，用来命中生成异常检测。 */
      private static String degenerate() {
         StringBuilder sb = new StringBuilder();
         String unit = "甲在重复同一段话。";
         while (sb.length() < 100) sb.append(unit);
         String block = sb.toString();
         StringBuilder all = new StringBuilder();
         for (int i = 0; i < 40; i++) all.append(block);
         return all.toString();
      }
   }

   /** 假宿主：记录所有回调，顺带提供角色库/收敛等 canned 返回。 */
   private static final class FakeHost implements GmAdminToolHandler.Host {
      final FakeDb db;
      final StringBuilder log = new StringBuilder();
      final Set<Long> approvedRetry = new HashSet<>();
      String pendingFailure = "甲";
      boolean running = false;
      boolean webNull = false;

      FakeHost(FakeDb db) {
         this.db = db;
      }

      public GmAdminToolHandler.Db db() {
         return this.db;
      }

      public String adminReadBasicInfo(long roomId) {
         return "基础信息:" + roomId;
      }

      public String adminApplyBasicInfo(long roomId, JSONObject args) {
         return "已应用:" + args.optString("content", "");
      }

      public Set<Long> adminApprovedRetry() {
         return this.approvedRetry;
      }

      public Convergence computeConvergence(long roomId, RoomRun run) {
         Convergence c = new Convergence();
         c.active = 2;
         c.confirmed = 1;
         c.notConfirmed.add("丙");
         return c;
      }

      public long estimateRoomTokens(long roomId) {
         return 1234L;
      }

      public String handleGroupTool(long roomId, String name, JSONObject args, String asker) throws Exception {
         return "GROUP:" + name + ":" + asker + ":" + args.optString("q", "");
      }

      public boolean isRoomRunning(long roomId) {
         return this.running;
      }

      public String pendingFailureRoleName(long roomId) {
         return this.pendingFailure;
      }

      public void refreshStartButton() {
         this.log.append("refreshStartButton\n");
      }

      public Map<Long, RoomRun> roomRuns() {
         Map<Long, RoomRun> m = new HashMap<>();
         m.put(4L, new RoomRun());
         return m;
      }

      public AiClient.ToolHandler webToolHandler() {
         if (this.webNull) return null;
         return new AiClient.ToolHandler() {
            public String handle(String name, JSONObject arguments) {
               return "WEB:" + name;
            }
         };
      }

      public JSONObject buildAddMemberPayloadJson(JSONObject src) {
         String name = src.optString("name", "").trim();
         if (name.isEmpty()) return null;
         JSONObject o = new JSONObject();
         try {
            o.put("name", name);
            o.put("roleDesc", src.optString("roleDesc", ""));
            o.put("prompt", src.optString("prompt", ""));
            o.put("avatar", src.optString("avatar", "🤖"));
            o.put("model", src.optString("model", ""));
         } catch (Exception ignored) { }
         return o;
      }

      public String[] lookupRoleInLibraries(String name) {
         if ("库角色".equals(name)) return new String[]{"库里的定位", "🗿", "@@ASSET:lib.txt"};
         return null;
      }

      public String resolveLibraryPrompt(String nm, String promptOrAsset, String desc) {
         return "PROMPT(" + nm + "|" + promptOrAsset + "|" + desc + ")";
      }

      public void postRenderChat() {
         this.log.append("postRenderChat\n");
      }

      public void startDiscussion() {
         this.log.append("startDiscussion\n");
      }

      public void postToUi(Runnable r) {
         this.log.append("postToUi\n");
         r.run();
      }

      public void logInfo(String tag, String msg) {
         this.log.append("log ").append(tag).append(' ').append(msg).append('\n');
      }
   }
}
