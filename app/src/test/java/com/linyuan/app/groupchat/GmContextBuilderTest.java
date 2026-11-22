package com.linyuan.app.groupchat;

import static org.junit.Assert.assertTrue;

import com.linyuan.app.data.AppDatabase;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 角色上下文整段拼装：目标、用户需求、基础信息、顺序板、进度、历史。 */
public class GmContextBuilderTest {

    @Test
    public void assemblesEverySectionInOrder() {
        String ctx = builder(false).buildRoomContext(4L, 1000000, 7L, 2);

        assertTrue(ctx.startsWith("群全局提示\n\n"));
        assertTrue(ctx.contains("【本群讨论目标（始终围绕它，不要跑题）】把 CLI 做出来"));
        assertTrue(ctx.contains("【用户的需求与回答（全部，按时间；这是最高优先级的事实依据）】"));
        assertTrue(ctx.contains("- (#1) 先做个命令行工具"));
        assertTrue(ctx.contains("【用户基础信息（系统公告 · 事实依据）】"));
        assertTrue(ctx.contains("- 用户是独立开发者"));
        assertTrue(ctx.contains("【在场角色 · 本轮发言顺序】"));
        assertTrue(ctx.contains("1. 🤖甲(统筹) ←就是你 —— 现在轮到你"));
        assertTrue(ctx.contains("2. 🎨乙(创意) —— 还没轮到"));
        assertTrue(ctx.contains("【当前进度】第 2 轮 · 阶段："));
        assertTrue(ctx.contains("以下是本群全过程记录"));
        assertTrue(ctx.contains("#3 [乙] 第二条发言"));
        assertTrue(ctx.contains("#2 [甲] 第一条发言"));
    }

    @Test
    public void goalTextWinsOverFirstUserAsk() {
        String ctx = builder(false).buildRoomContext(4L, 1000000, 7L, 0);
        assertTrue(ctx.contains("把 CLI 做出来"));
    }

    @Test
    public void emptyHistoryExplainsItself() {
        GmContextBuilder b = builder(true);
        String ctx = b.buildRoomContext(4L, 1000000, 7L, 0);
        assertTrue(ctx.contains("（群里还没有人发言，你是第一个。）"));
    }

    @Test
    public void archiveAndPoolSectionsAppearWhenNonZero() {
        GmContextBuilder b = builder(false, 3, 2, new long[]{5, 12000});
        String ctx = b.buildRoomContext(4L, 1000000, 7L, 1);
        assertTrue(ctx.contains("【用户信息库】现有 2 个需求、3 组「用户回答过的」问答"));
        assertTrue(ctx.contains("【共享资料池】全群已有 5 份资料被移出各自上下文"));
        assertTrue(ctx.contains("约 12000 token"));
    }

    @Test
    public void withoutSelfOnlyHistoryIsIncluded() {
        String ctx = builder(false).buildRoomContext(4L, 1000000, 0L, 2);
        assertTrue(ctx.contains("#3 [乙] 第二条发言"));
        assertTrue(!ctx.contains("【本群讨论目标"));
    }

    private static GmContextBuilder builder(boolean noHistory) {
        return builder(noHistory, 0, 0, new long[]{0, 0});
    }

    private static GmContextBuilder builder(boolean noHistory, int qaPairs, int qaRooms, long[] pool) {
        final FakeSource src = new FakeSource();
        src.noHistory = noHistory;
        src.qaPairs = qaPairs;
        src.qaRooms = qaRooms;
        src.pool = pool;

        GmContextBuilder.Host host = new GmContextBuilder.Host() {
            public GmContextBuilder.Source source() { return src; }
            public String firstUserAskFull(long roomId, List<AppDatabase.GmMessage> msgs) { return "先做个命令行工具"; }
            public String buildQuestionBoard(long roomId, boolean forTool) { return ""; }
            public List<AppDatabase.GmMember> orderMembersForRound(List<AppDatabase.GmMember> members) { return members; }
            public Map<Long, RoomRun> roomRuns() { return new HashMap<>(); }
            public Convergence computeConvergence(long roomId, RoomRun run) {
                Convergence c = new Convergence();
                c.active = 2;
                c.confirmed = 1;
                c.notConfirmed.add("乙");
                return c;
            }
            public long estimateRoomTokens(long roomId) { return 0L; }
            public Map<Long, Long> memStoreTokOf() { return new HashMap<>(); }
            public String selfToolsOnly(long roomId, String name, long stashMemberId, boolean onlyCalls, long memStoreTok) {
                return "";
            }
        };
        return new GmContextBuilder(host);
    }

    private static final class FakeSource implements GmContextBuilder.Source {
        boolean noHistory;
        int qaPairs;
        int qaRooms;
        long[] pool = new long[]{0, 0};

        private final AppDatabase.GmRoom room = new AppDatabase.GmRoom();
        private final AppDatabase.GmMember self = member(7L, "甲", "统筹");
        private final AppDatabase.GmMember other = member(8L, "乙", "创意");

        FakeSource() {
            room.globalPrompt = "群全局提示";
            room.goalText = "把 CLI 做出来";
            room.contextLimit = 1000000;
        }

        public AppDatabase.GmRoom getGmRoom(long roomId) { return room; }

        public List<AppDatabase.GmMessage> listGmMessages(long roomId, int limit) {
            if (noHistory) return new ArrayList<>();
            return new ArrayList<>(Arrays.asList(
                    msg(2, 7, "甲", "第一条发言"),
                    msg(3, 8, "乙", "第二条发言")));
        }

        public AppDatabase.GmMember getGmMember(long memberId) { return memberId == 7L ? self : other; }

        public List<AppDatabase.GmMessage> listGmUserMessages(long roomId) {
            return Collections.singletonList(msg(1, 0, "我", "先做个命令行工具"));
        }

        public List<AppDatabase.GmBasicInfo> listInjectedBasicInfo(long roomId) {
            AppDatabase.GmBasicInfo b = new AppDatabase.GmBasicInfo();
            b.content = "用户是独立开发者";
            return Collections.singletonList(b);
        }

        public int countGmQaArchive() { return qaPairs; }
        public int countGmQaArchiveRooms() { return qaRooms; }
        public long[] poolStats(long roomId) { return pool; }

        public List<AppDatabase.GmMember> listGmMembers(long roomId) {
            return Arrays.asList(self, other);
        }

        public long lastGmRoundBoundaryId(long roomId) { return 0L; }

        public Set<Long> gmRoundMemberIds(long roomId, long afterMsgId, boolean isThought) {
            return Collections.emptySet();
        }

        public AppDatabase.GmAgentMemory getGmAgentMemory(long roomId, long memberId) { return null; }
    }

    private static AppDatabase.GmMember member(long id, String name, String roleDesc) {
        AppDatabase.GmMember m = new AppDatabase.GmMember();
        m.id = id;
        m.name = name;
        m.avatar = id == 7L ? "🤖" : "🎨";
        m.roleDesc = roleDesc;
        m.active = true;
        return m;
    }

    private static AppDatabase.GmMessage msg(long seq, long memberId, String speaker, String content) {
        AppDatabase.GmMessage m = new AppDatabase.GmMessage();
        m.id = seq;
        m.seq = (int) seq;
        m.memberId = memberId;
        m.speaker = speaker;
        m.kind = memberId == 0 ? "chat" : "chat";
        m.content = content;
        return m;
    }
}