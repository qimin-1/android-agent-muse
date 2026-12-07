package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

/**
 * V3-052：data 包各 Store 的写入/读取/更新/删除闭环。
 *
 * <p>用真实 SQLite 逐表验证「写进去的列能原样读回、删除后真的没了、计数跟着变」。
 * 每条都断言值本身，不靠「没抛异常」过关。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DataStoresRobolectricTest {

    private static AppDatabase db() {
        return new AppDatabase(RuntimeEnvironment.getApplication());
    }

    // ---------- 记忆 ----------

    @Test
    public void memoryStoresRoundTripAndFilters() {
        AppDatabase db = db();
        long a = db.insertMemory("喜欢简洁回答", "preference", null, 0.9);
        long b = db.insertMemoryStore("项目用 Java", "fact", "self");
        assertTrue(a > 0 && b > 0);
        assertEquals(2, db.countMemories());

        AppDatabase.MemoryItem item = db.getMemory(a);
        assertNotNull(item);
        assertEquals("喜欢简洁回答", item.content);
        assertEquals("preference", item.category);
        assertEquals(0.9, item.importance, 0.001);

        List<AppDatabase.MemoryItem> byStore = db.listMemoriesByStore("self");
        assertEquals(1, byStore.size());
        assertEquals("项目用 Java", byStore.get(0).content);

        db.updateMemoryContent(a, "喜欢更简洁的回答");
        assertEquals("喜欢更简洁的回答", db.getMemory(a).content);

        db.togglePin(a, true);
        assertTrue(db.getMemory(a).pinned);
        assertTrue(db.listMemoriesFiltered(null, true, null, 50).size() == 1);

        db.setMemoryArchived(a, true);
        assertEquals(1, db.countArchivedMemories());
        assertEquals(1, db.listArchivedMemories(50).size());
        assertEquals(1, db.listMemoriesFiltered(null, false, null, 50).stream()
                .filter(m -> m.id == b).count());

        db.setMemoryArchived(a, false);
        assertEquals(0, db.countArchivedMemories());

        db.deleteMemory(a);
        assertNull(db.getMemory(a));
        assertEquals(1, db.countMemories());
    }

    @Test
    public void memoryEmbeddingAndTouch() {
        AppDatabase db = db();
        long id = db.insertMemory("待嵌入", "fact", null, 0.5);
        assertEquals(1, db.countMemoriesWithoutEmbedding());
        assertEquals(1, db.listMemoriesWithoutEmbedding(10).size());

        db.updateMemoryEmbedding(id, new byte[]{1, 2, 3});
        assertEquals(0, db.countMemoriesWithoutEmbedding());
        assertTrue(db.getMemory(id).embedding != null);

        db.touchMemory(id);
        assertTrue(db.getMemory(id).useCount >= 1);
        assertTrue(db.getMemory(id).lastUsedAt > 0);
    }

    @Test
    public void entityUpsertKeepsOneRowPerNameAndType() {
        AppDatabase db = db();
        long id = db.upsertEntity("张三", "person", "{\"note\":\"同事\"}");
        assertTrue(id > 0);
        db.upsertEntity("张三", "person", "{\"note\":\"前同事\"}");
        List<AppDatabase.EntityItem> all = db.listEntities(50);
        assertEquals(1, all.size());
        assertTrue(all.get(0).attributes.contains("前同事"));
        db.touchEntity(all.get(0).id);
        assertTrue(db.listEntities(50).get(0).useCount >= 1);
    }

    @Test
    public void archiveCandidatesRespectAgeAndUseCount() {
        AppDatabase db = db();
        long old = db.insertMemory("很久没用的", "fact", null, 0.1);
        long fresh = db.insertMemory("刚记下的", "fact", null, 0.9);
        db.touchMemory(old);
        List<AppDatabase.MemoryItem> candidates = db.findArchiveCandidates(0L, 0, 50);
        assertEquals("两条未置顶记忆都进候选", 2, candidates.size());
        boolean hasOld = false;
        for (AppDatabase.MemoryItem m : candidates) if (m.id == old) hasOld = true;
        assertTrue(hasOld);
        db.togglePin(old, true);
        assertEquals("置顶后不再进候选", 1, db.findArchiveCandidates(0L, 0, 50).size());
        assertEquals(fresh, db.findArchiveCandidates(0L, 0, 50).get(0).id);
    }

    // ---------- 知识库 ----------

    @Test
    public void knowledgeChunksSearchAndCount() {
        AppDatabase db = db();
        long a = db.insertKnowledgeChunk("接口文档", "登录接口需要 token", "doc", 0, (byte[]) null);
        long b = db.insertKnowledgeChunk("接口文档", "刷新 token 的接口", "doc", 1, new byte[]{9});
        assertTrue(a > 0 && b > 0);
        assertEquals(2, db.countKnowledge());

        List<AppDatabase.KnowledgeItem> all = db.listKnowledgeChunks(50);
        assertEquals(2, all.size());
        List<AppDatabase.KnowledgeItem> byTitle = db.listKnowledgeByTitle("接口文档");
        assertEquals(2, byTitle.size());
        assertTrue(db.searchKnowledgeLike("刷新", 10).size() >= 1);
        assertTrue(db.listKnowledgeWithEmbeddings(10).size() >= 1);

        assertEquals(2, db.setKnowledgeSentAtByTitle("接口文档", 123456L));
        assertTrue(db.listKnowledgeDocs().size() >= 1);
    }

    // ---------- 日记 ----------

    @Test
    public void diaryEntriesRoundTrip() {
        AppDatabase db = db();
        long id = db.insertDiaryEntry("今天", "写了第一行");
        assertTrue(id > 0);
        assertEquals("写了第一行", db.getDiaryContent(id));
        assertEquals(id, db.findDiaryIdByTitle("今天"));

        assertEquals(1, db.appendDiaryEntry(id, "第二行"));
        assertTrue(db.getDiaryContent(id).contains("第二行"));

        assertEquals(1, db.listDiaryEntries().size());
        assertEquals(1, db.deleteDiaryEntry(id));
        assertEquals(0, db.listDiaryEntries().size());
    }

    // ---------- 网页链接 / 登录 ----------

    @Test
    public void webLinksRoundTrip() {
        AppDatabase db = db();
        long id = db.insertWebLink("示例站", "https://example.com/a");
        assertTrue(id > 0);
        assertEquals(id, db.findWebLinkByUrl("https://example.com/a"));
        assertEquals(1, db.listWebLinks().size());

        assertEquals(1, db.updateWebLink(id, "示例站 v2", "https://example.com/b"));
        assertEquals(0, db.findWebLinkByUrl("https://example.com/a"));
        assertEquals(id, db.findWebLinkByUrl("https://example.com/b"));

        assertEquals(1, db.deleteWebLink(id));
        assertEquals(0, db.listWebLinks().size());
    }

    @Test
    public void webLoginsSaveBumpAndDelete() {
        AppDatabase db = db();
        long id = db.saveWebLogin("example.com", "alice", "pw");
        assertTrue(id > 0);
        AppDatabase.WebLogin login = db.findWebLoginByHost("example.com");
        assertNotNull(login);
        assertEquals("alice", login.username);
        assertEquals("pw", login.password);

        long again = db.saveWebLogin("example.com", "alice2", "pw2");
        assertTrue("再次保存应返回有效 id", again > 0);
        assertEquals("按 host 查询应拿到最新一条", "alice2", db.findWebLoginByHost("example.com").username);
        assertEquals("同一 host 只保留一条", 1, db.listWebLogins().size());

        assertTrue(db.bumpWebLoginUse("example.com") >= 1);
        assertTrue(db.findWebLoginByHost("example.com").useCount >= 1);
        assertEquals(1, db.deleteWebLoginByHost("example.com"));
        assertNull(db.findWebLoginByHost("example.com"));
    }

    // ---------- 脚本 ----------

    @Test
    public void tapScriptsCrudAndFlowFilter() {
        AppDatabase db = db();
        long a = db.insertTapScript("点搜索", "com.example", "Main", "首页", 10, 20,
                0, "流程A", "tap");
        assertTrue(a > 0);
        AppDatabase.TapScript s = db.getTapScript(a);
        assertNotNull(s);
        assertEquals("点搜索", s.label);
        assertEquals(10.0, s.xPercent, 0.001);

        assertEquals(1, db.listTapScripts("com.example", 50).size());
        assertEquals(1, db.listTapScriptsByFlow("流程A").size());

        db.updateTapScript(a, "点搜索框", "改过描述");
        assertEquals("点搜索框", db.getTapScript(a).label);
        db.updateTapScriptPos(a, 33.0, 44.0);
        assertEquals(33.0, db.getTapScript(a).xPercent, 0.001);
        db.touchTapScript(a);
        assertTrue(db.getTapScript(a).usedCount >= 1);

        db.deleteTapScript(a);
        assertNull(db.getTapScript(a));
    }

    // ---------- 定时任务 ----------

    @Test
    public void scheduledTasksCrudAndRunAccounting() {
        AppDatabase db = db();
        long id = db.insertScheduledTask("晨间", "提醒喝水", 0,
                System.currentTimeMillis() + 60_000L, 0, 0L, false, true);
        assertTrue(id > 0);
        assertEquals(1, db.listScheduledTasks(false).size());
        assertEquals(1, db.listScheduledTasks(true).size());

        AppDatabase.ScheduledTask t = db.getScheduledTask(id);
        assertNotNull(t);
        assertEquals("晨间", t.title);
        t.title = "晨间 v2";
        db.updateScheduledTask(t);
        assertEquals("晨间 v2", db.getScheduledTask(id).title);

        db.markScheduledTaskRun(id, true);
        assertTrue(db.getScheduledTask(id).runCount >= 1);
        db.markScheduledTaskRun(id, false);
        assertTrue(db.getScheduledTask(id).failCount >= 1);

        db.setScheduledTaskEnabled(id, false);
        assertEquals(0, db.listScheduledTasks(true).size());
        db.deleteScheduledTask(id);
        assertNull(db.getScheduledTask(id));
    }

    // ---------- 文档 ----------

    @Test
    public void userDocsRoundTrip() {
        AppDatabase db = db();
        long id = db.insertUserDoc("周报", "第一版", "manual");
        assertEquals("第一版", db.getUserDocContent(id));
        assertEquals(1, db.listUserDocs().size());
        assertEquals(1, db.findUserDocsByTitle("周报").size());

        db.updateUserDoc(id, "周报 v2", "第二版");
        assertEquals("第二版", db.getUserDocContent(id));
        db.deleteUserDoc(id);
        assertNull(db.getUserDoc(id));
    }

    // ---------- DSH 任务 ----------

    @Test
    public void dshTaskLifecycle() {
        AppDatabase db = db();
        db.createDshTask("req-1", 1L, "整理文件", "把下载目录归档");
        AppDatabase.DshTask task = db.getDshTask("req-1");
        assertNotNull(task);
        assertEquals("整理文件", task.title);
        assertEquals(1, db.listUnfinishedDshTasks().size());

        db.updateDshTaskAccepted("req-1", "srv-9", "sess-9");
        assertEquals("srv-9", db.getDshTask("req-1").dshTaskId);
        assertEquals("sess-9", db.getDshTask("req-1").sessionId);
        assertNotNull(db.findDshTaskByServerId("srv-9"));

        db.updateDshTaskProgress("req-1", "正在打包");
        assertEquals("正在打包", db.getDshTask("req-1").result);

        db.finishDshTask("req-1", "done", "全部完成");
        assertEquals("done", db.getDshTask("req-1").status);
        assertEquals(0, db.listUnfinishedDshTasks().size());

        db.bindConversation(1L, "sess-9", "整理文件");
        assertNotNull(db.getDshBinding(1L));
        assertEquals("sess-9", db.getDshBinding(1L).sessionId);
        db.deleteDshConversationData(1L);
        assertNull(db.getDshBinding(1L));
    }

    // ---------- 群聊数据 ----------

    @Test
    public void gmRoomMemberAndMessagesRoundTrip() {
        AppDatabase db = db();
        long roomId = db.insertGmRoom("房间", 20000, 200, 30, "全局提示");
        AppDatabase.GmRoom room = db.getGmRoom(roomId);
        assertEquals("房间", room.title);
        assertEquals("全局提示", room.globalPrompt);

        long m1 = db.insertGmMember(roomId, "甲", "🙂", "角色甲", "提示甲",
                "m1", "http://x", "k", true, 20);
        long m2 = db.insertGmMember(roomId, "乙", "🐱", "角色乙", "提示乙",
                "m2", "http://x", "k", false, 10);
        assertEquals(2, db.listGmMembers(roomId).size());
        assertEquals("甲", db.getGmMember(m1).name);

        db.setGmMemberActive(m2, false);
        assertFalse(db.getGmMember(m2).active);
        db.addGmMemberUsage(m1, 2, 300);
        assertEquals(2, db.getGmMember(m1).usedMsgs);
        assertEquals(300L, db.getGmMember(m1).usedTokens);

        long msg = db.insertGmMessage(roomId, m1, "甲", "🙂", "发言内容",
                false, "chat", 42, 1200L, 100, 20, 5000L);
        assertTrue(msg > 0);
        assertEquals(1, db.listGmMessages(roomId, 50).size());
        assertEquals(1, db.countGmSpeechesUpTo(roomId, msg));
        assertTrue(db.sumGmMessageChars(roomId) > 0);
        assertEquals(1, db.listGmMessagesBySpeaker(roomId, "甲").size());

        db.setGmRoomTitle(roomId, "改名后的房间");
        assertEquals("改名后的房间", db.getGmRoom(roomId).title);
        db.setGmRoomStarted(roomId, true);
        assertTrue(db.getGmRoom(roomId).started);
        db.setGmRoomProgress(roomId, 3, m1);
        assertEquals(3, db.getGmRoom(roomId).lastRound);
        db.clearGmRoomProgress(roomId);

        long dup = db.duplicateGmRoom(roomId, "副本");
        assertTrue(dup > 0);
        assertEquals(2, db.listGmMembers(dup).size());

        db.deleteGmRoom(roomId);
        assertNull(db.getGmRoom(roomId));
        assertEquals(1, db.listGmRooms().size());
    }

    @Test
    public void gmDocsQaCitationsAndFeedback() {
        AppDatabase db = db();
        long roomId = db.insertGmRoom("房间", 20000, 200, 30);
        long docId = db.insertGmDoc(roomId, "方案", "正文", "m1");
        assertTrue(docId > 0);
        assertEquals("正文", db.getGmDocContent(docId));
        assertTrue(db.getGmDocPreview(docId, 1).length() <= 1);
        assertEquals(1, db.listGmDocs(roomId).size());
        assertEquals(1, db.listAllGmDocsGrouped().size());

        long qaId = db.insertGmQaArchive(roomId, "房间", "目标", "提问者",
                "问题", java.util.Arrays.asList("A", "B"), "A", 1000L);
        assertTrue(qaId > 0);
        assertTrue(db.gmQaArchiveExists(roomId, "问题"));
        assertEquals(1, db.listGmQaArchiveByRoom(roomId).size());
        assertEquals(1, db.countGmQaArchiveRooms());
        assertEquals(1, db.fetchGmQaPairs(roomId, null, 0, 10).size());
        assertEquals(1, db.countGmQaPairs(roomId, null));

        db.insertGmCitation(roomId, "甲", 0L, "另一房", "目标", qaId,
                "提问者", "问题", "A");
        assertEquals(1, db.listGmCitations(roomId).size());
        assertTrue(db.countUnreadGmCitations(roomId) >= 1);
        db.markGmCitationsRead(roomId);
        assertEquals(0, db.countUnreadGmCitations(roomId));
        assertEquals(1, db.countGmCitationDemands(roomId));

        db.insertGmFeedback(roomId, 1L, "甲", "🙂", "bug", "失败", "详情", "上下文");
        assertEquals(1, db.listGmFeedback(roomId).size());
        assertEquals(1, db.countUnreadGmFeedback(roomId));
        db.markGmFeedbackRead(roomId);
        assertEquals(0, db.countUnreadGmFeedback(roomId));

        db.deleteGmDoc(docId);
        assertEquals(0, db.listGmDocs(roomId).size());
    }

    @Test
    public void gmInquiryTemplatesAndPool() {
        AppDatabase db = db();
        long roomId = db.insertGmRoom("房间", 20000, 200, 30);
        java.util.List<AppDatabase.GmInquiryItem> items = new java.util.ArrayList<>();
        items.add(new AppDatabase.GmInquiryItem("甲", "问题一",
                java.util.Arrays.asList("X", "Y"), false));
        long inquiryId = db.insertGmInquiry(roomId, "确认", items);
        AppDatabase.GmInquiry q = db.getGmInquiry(inquiryId);
        assertEquals("确认", q.title);
        assertEquals(1, q.items.size());
        assertEquals("问题一", q.items.get(0).question);
        assertNotNull(db.latestGmInquiry(roomId));

        items.get(0).answer = "X";
        db.updateGmInquiryAnswers(inquiryId, items, "answered");
        assertEquals("answered", db.getGmInquiry(inquiryId).status);

        long tplId = db.insertCustomTemplate("模板", "🙂", "[]", "提示词");
        assertTrue(tplId > 0);
        assertEquals(1, db.listCustomTemplates().size());
        db.deleteCustomTemplate(tplId);
        assertEquals(0, db.listCustomTemplates().size());

        long poolId = db.insertGmPoolItem(roomId, "甲", "web", "资料正文");
        assertTrue(poolId > 0);
        assertTrue(db.poolStats(roomId)[0] >= 1);
        assertEquals(1, db.searchGmPool(roomId, null, 10).size());
        assertEquals("资料正文", db.fetchGmPoolContent(roomId, poolId, 0, 100));
        assertEquals(4L, db.gmPoolContentLen(roomId, poolId));
    }

    // ---------- 备份 ----------

    @Test
    public void backupExportRestoreRoundTrip() throws Exception {
        AppDatabase db = db();
        db.insertUserDoc("要备份的文档", "内容", "manual");
        db.insertMemory("要备份的记忆", "fact", null, 0.7);
        long roomId = db.insertGmRoom("要备份的房间", 20000, 200, 30);

        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        int[] counts = db.exportBackupTo(out);
        assertTrue("备份应有文档/记忆/房间计数", counts.length >= 3);
        assertTrue(out.size() > 0);

        AppDatabase fresh = db();
        fresh.clearAll();
        int[] restored = fresh.restoreBackupFrom(new java.io.ByteArrayInputStream(out.toByteArray()));
        assertTrue(restored.length >= 3);
        assertTrue(fresh.listUserDocs().size() >= 1);
        assertTrue(fresh.countMemories() >= 1);
        assertNotNull(fresh.getGmRoom(roomId));
    }

    // ---------- 会话列表 ----------

    @Test
    public void conversationListTieBreaksByConversationIdAtEqualTimes() {
        AppDatabase db = db();
        db.insertMessage("user", "较早会话", null, "m", 0, 7L);
        db.insertMessage("user", "较新会话", null, "m", 0, 8L);
        // 把首条消息的时间钉成同一毫秒：排序必须走「时间相同 → 会话号大的在前」的兜底，
        // 否则这条分支只能靠两次插入恰好同毫秒才被执行（覆盖计数会随机抖 1）。
        db.getWritableDatabase().execSQL(
                "UPDATE messages SET created_at = 1700000000000, note = '备注'");

        List<AppDatabase.ConversationSummary> out = db.listConversations();
        assertEquals(2, out.size());
        assertEquals(8L, out.get(0).conversationId);
        assertEquals(7L, out.get(1).conversationId);
        assertEquals("较新会话", out.get(0).preview);
        assertEquals("备注", out.get(0).note);
        assertEquals(1, out.get(0).count);
    }
}