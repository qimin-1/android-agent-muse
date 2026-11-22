package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.linyuan.app.data.AppDatabase;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 房间上下文是拼给模型看的整段文本：格式、顺序、预算裁剪只要动一点，
 * 所有角色的发言就会跟着变。这里用假数据把四种典型房间的输出全文锁死（SHA-256）。
 */
public class GmContextBuilderSnapshotTest {

    private static final class SnapSource implements GmContextBuilder.Source {
        AppDatabase.GmRoom room;
        final List<AppDatabase.GmMessage> messages = new ArrayList<>();
        final List<AppDatabase.GmMessage> userMessages = new ArrayList<>();
        final List<AppDatabase.GmBasicInfo> injected = new ArrayList<>();
        final List<AppDatabase.GmMember> members = new ArrayList<>();
        AppDatabase.GmMember self;
        AppDatabase.GmAgentMemory memory;
        int qaPairs;
        int qaRooms;
        long[] pool = {0L, 0L};
        long boundaryId;
        Set<Long> spoke = new HashSet<>();
        Set<Long> passed = new HashSet<>();

        public AppDatabase.GmRoom getGmRoom(long roomId) { return this.room; }

        public List<AppDatabase.GmMessage> listGmMessages(long roomId, int limit) { return this.messages; }

        public AppDatabase.GmMember getGmMember(long memberId) { return this.self; }

        public List<AppDatabase.GmMessage> listGmUserMessages(long roomId) { return this.userMessages; }

        public List<AppDatabase.GmBasicInfo> listInjectedBasicInfo(long roomId) { return this.injected; }

        public int countGmQaArchive() { return this.qaPairs; }

        public int countGmQaArchiveRooms() { return this.qaRooms; }

        public long[] poolStats(long roomId) { return this.pool; }

        public List<AppDatabase.GmMember> listGmMembers(long roomId) { return this.members; }

        public long lastGmRoundBoundaryId(long roomId) { return this.boundaryId; }

        public Set<Long> gmRoundMemberIds(long roomId, long afterMsgId, boolean isThought) {
            return isThought ? this.passed : this.spoke;
        }

        public AppDatabase.GmAgentMemory getGmAgentMemory(long roomId, long memberId) { return this.memory; }
    }

    private static final class SnapHost implements GmContextBuilder.Host {
        GmContextBuilder.Source source;
        String questionBoard = "";
        String firstAsk = "";
        List<AppDatabase.GmMember> ordered = new ArrayList<>();
        Map<Long, RoomRun> runs = new LinkedHashMap<>();
        Convergence convergence = new Convergence();
        long roomTokens;
        Map<Long, Long> memStoreTok = new HashMap<>();
        String selfTools = "";

        public GmContextBuilder.Source source() { return this.source; }

        public String firstUserAskFull(long roomId, List<AppDatabase.GmMessage> msgs) { return this.firstAsk; }

        public String buildQuestionBoard(long roomId, boolean forTool) { return this.questionBoard; }

        public List<AppDatabase.GmMember> orderMembersForRound(List<AppDatabase.GmMember> members) {
            return this.ordered;
        }

        public Map<Long, RoomRun> roomRuns() { return this.runs; }

        public Convergence computeConvergence(long roomId, RoomRun run) { return this.convergence; }

        public long estimateRoomTokens(long roomId) { return this.roomTokens; }

        public Map<Long, Long> memStoreTokOf() { return this.memStoreTok; }

        public String selfToolsOnly(long roomId, String name, long stashMemberId, boolean onlyCalls, long memStoreTok) {
            return this.selfTools;
        }
    }

    private static AppDatabase.GmMessage snapMsg(long id, long seq, String speaker, String kind, String content) {
        AppDatabase.GmMessage m = new AppDatabase.GmMessage();
        m.id = id;
        m.seq = (int) seq;
        m.roomId = 903L;
        m.speaker = speaker;
        m.kind = kind;
        m.content = content;
        return m;
    }

    private static AppDatabase.GmMember snapMember(long id, String name, String avatar, String desc) {
        AppDatabase.GmMember m = new AppDatabase.GmMember();
        m.id = id;
        m.roomId = 903L;
        m.name = name;
        m.avatar = avatar;
        m.roleDesc = desc;
        m.active = true;
        m.sortOrder = (int) id;
        return m;
    }

    private static String sha(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /** 信息齐全的普通房间：目标、用户消息、基础信息、信息库、资料池、提问板、发言板、进度、记忆、工具记录、历史。 */
    private static String richContext() {
        SnapSource src = new SnapSource();
        AppDatabase.GmRoom room = new AppDatabase.GmRoom();
        room.id = 903L;
        room.title = "REFACTOR-probe";
        room.contextLimit = 300;
        room.globalPrompt = "全局提示：保持中文。";
        room.goalMode = true;
        room.goalText = "把工程化拆干净";
        src.room = room;

        AppDatabase.GmMember self = snapMember(84L, "林渊", "🧭", "架构师");
        AppDatabase.GmMember other = snapMember(85L, "墨白", "🖋", "批评者");
        src.self = self;
        src.members.add(self);
        src.members.add(other);

        src.messages.add(snapMsg(1L, 1L, "我", "user", "先把结构整理清楚"));
        src.messages.add(snapMsg(2L, 2L, "林渊", "speech", "我先看目录。"));
        src.messages.add(snapMsg(3L, 3L, "墨白", "speech", "反对，先定接口。"));
        src.messages.add(snapMsg(4L, 4L, "system", "system", "（本轮不发言）"));

        src.userMessages.add(snapMsg(1L, 1L, "我", "user", "先把结构整理清楚"));
        src.userMessages.add(snapMsg(5L, 5L, "我", "user", "别动数据库。"));

        AppDatabase.GmBasicInfo info = new AppDatabase.GmBasicInfo();
        info.title = "偏好";
        info.content = "不要改 applicationId";
        src.injected.add(info);

        src.qaPairs = 5;
        src.qaRooms = 2;
        src.pool = new long[]{3L, 1200L};
        src.boundaryId = 100L;
        src.spoke.add(84L);
        src.passed.add(85L);

        AppDatabase.GmAgentMemory mem = new AppDatabase.GmAgentMemory();
        mem.content = "结论：入口只有一个";
        mem.dropRaw = true;
        src.memory = mem;

        SnapHost host = new SnapHost();
        host.source = src;
        host.questionBoard = "【提问板】\nQ1 未回答\n";
        host.firstAsk = "先把结构整理清楚";
        host.ordered = src.members;
        host.roomTokens = 120L;
        host.selfTools = "[web_search] 查过目录\n";
        RoomRun run = new RoomRun();
        host.runs.put(903L, run);
        host.convergence.active = 2;
        host.convergence.confirmed = 1;
        host.convergence.notConfirmed.add("墨白");

        return new GmContextBuilder(host).buildRoomContext(903L, 300, 84L, 2);
    }

    /** 旁观者视角（forMemberId=0）：没有「你自己」那一大段，只剩全局提示与历史。 */
    private static String outsiderContext() {
        SnapSource src = new SnapSource();
        AppDatabase.GmRoom room = new AppDatabase.GmRoom();
        room.id = 903L;
        room.contextLimit = 300;
        room.globalPrompt = "全局提示：保持中文。";
        src.room = room;
        src.messages.add(snapMsg(2L, 2L, "林渊", "speech", "我先看目录。"));

        SnapHost host = new SnapHost();
        host.source = src;
        return new GmContextBuilder(host).buildRoomContext(903L, 300, 0L, 0);
    }

    /** 空房间：没有任何发言，走「你是第一个」的空态提示。 */
    private static String emptyContext() {
        SnapSource src = new SnapSource();
        SnapHost host = new SnapHost();
        host.source = src;
        return new GmContextBuilder(host).buildRoomContext(903L, 300, 0L, 0);
    }

    /** 少数派阶段：自己被拉回过，进度行要带上「被拉回」。 */
    private static String minorityContext() {
        SnapSource src = new SnapSource();
        AppDatabase.GmRoom room = new AppDatabase.GmRoom();
        room.id = 903L;
        room.contextLimit = 300;
        room.goalText = "把工程化拆干净";
        src.room = room;
        AppDatabase.GmMember self = snapMember(84L, "林渊", "🧭", "架构师");
        src.self = self;
        src.members.add(self);
        src.messages.add(snapMsg(2L, 2L, "林渊", "speech", "我先看目录。"));

        SnapHost host = new SnapHost();
        host.source = src;
        host.ordered = src.members;
        host.roomTokens = 290L;
        host.convergence.active = 1;
        host.convergence.confirmed = 1;
        RoomRun run = new RoomRun();
        run.minorityPhase = true;
        run.pulledMemberIds.add(84L);
        host.runs.put(903L, run);
        return new GmContextBuilder(host).buildRoomContext(903L, 300, 84L, 3);
    }

    @Test
    public void richRoomContextIsStable() {
        String ctx = richContext();
        assertTrue(ctx, ctx.contains("【本群讨论目标（始终围绕它，不要跑题）】"));
        assertTrue(ctx, ctx.contains("【用户的需求与回答（全部，按时间；这是最高优先级的事实依据）】"));
        assertTrue(ctx, ctx.contains("【用户基础信息（系统公告 · 事实依据）】"));
        assertTrue(ctx, ctx.contains("【用户信息库】"));
        assertTrue(ctx, ctx.contains("【共享资料池】"));
        assertTrue(ctx, ctx.contains("【提问板】"));
        assertTrue(ctx, ctx.contains("───── 以下是本群全过程记录（所有人的发言，含你自己的）─────"));
        assertTrue(ctx, ctx.contains("【你自己整理的资料结论（你压缩后存下来的）】"));
        assertEquals("2e9962c8cf73baf7f8e009e0f31142f16c3efaef2fce50c8fae158b28a08633c", sha(ctx));
    }

    @Test
    public void outsiderContextIsStable() {
        String ctx = outsiderContext();
        assertTrue(ctx, ctx.contains("全局提示：保持中文。"));
        assertTrue(ctx, !ctx.contains("【本群讨论目标"));
        assertEquals("f30cff9a521a9956c9fb135f0b36d97a836571b07bb420edc59fec169a111466", sha(ctx));
    }

    @Test
    public void emptyContextIsStable() {
        String ctx = emptyContext();
        assertTrue(ctx, ctx.contains("（群里还没有人发言，你是第一个。）"));
        assertEquals("2218cd2f23b17e28fdbf84f106acbf21cd3ad6f4e19f0628d39e5c3ba4be8e19", sha(ctx));
    }

    @Test
    public void minorityContextIsStable() {
        String ctx = minorityContext();
        assertTrue(ctx, ctx.contains("←就是你"));
        assertEquals("9b4557cdfb114aa14c9bd109860db166d0b36b18e3b4227fa61769292a099118", sha(ctx));
    }
}
