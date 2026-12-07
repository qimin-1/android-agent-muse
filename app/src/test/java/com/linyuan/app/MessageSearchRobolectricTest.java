package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.data.DbModelTypes.MessageItem;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

/**
 * 聊天记录关键词搜索（MessageSearch，0% → 实测）：真实 SQLite 下的分词、打分与分侧规则。
 *
 * <p>最要紧的一条是 2026-10-17 用户定案「两侧互不相通」：主对话侧只搜 asst=0，助手侧只搜 asst=1，
 * 谁都不能通过搜索读到另一半的对话。其余锁住的是中文分片（整串 + 2~4 字片段）、长片段权重更高、
 * 单字查询不搜（片段最短 2 字）与 limit 截断。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MessageSearchRobolectricTest {

    private AppDatabase db;

    @Before
    public void setUp() {
        db = new AppDatabase(RuntimeEnvironment.getApplication());
    }

    @Test
    public void blankQueryReturnsNothing() {
        db.insertMessage("user", "预算表已经发出", null, "m", 3, 1L);

        assertEquals(0, db.searchMessages(null, 10, false).size());
        assertEquals(0, db.searchMessages("", 10, false).size());
        assertEquals(0, db.searchMessages("   ", 10, false).size());
    }

    @Test
    public void sidesNeverSeeEachOther() {
        db.insertMessage("user", "预算表已经发出", null, "m", 3, 1L);
        db.insertMessage("assistant", "预算表我已经收到", null, "m", 3, 1L, true);

        List<MessageItem> mainSide = db.searchMessages("预算表", 10, false);
        assertEquals("主对话侧只搜到自己那半边", 1, mainSide.size());
        assertEquals("user", mainSide.get(0).role);
        assertEquals("预算表已经发出", mainSide.get(0).content);

        List<MessageItem> asstSide = db.searchMessages("预算表", 10, true);
        assertEquals("助手侧只搜到自己那半边", 1, asstSide.size());
        assertEquals("assistant", asstSide.get(0).role);
        assertEquals("预算表我已经收到", asstSide.get(0).content);
    }

    @Test
    public void longerFragmentOutranksShortOne() {
        db.insertMessage("user", "预算", null, "m", 3, 2L);
        db.insertMessage("user", "项目预算", null, "m", 3, 2L);

        List<MessageItem> hits = db.searchMessages("项目预算", 10, false);
        assertEquals(2, hits.size());
        assertEquals("命中更多片段的排前面", "项目预算", hits.get(0).content);
        assertEquals("预算", hits.get(1).content);
    }

    @Test
    public void fragmentsCrossPunctuation() {
        db.insertMessage("user", "项目预算已确认", null, "m", 3, 3L);

        assertEquals("整串不匹配，但去标点后的片段匹配", 1,
                db.searchMessages("项目，预算", 10, false).size());
    }

    @Test
    public void singleCharacterIsNotSearchable() {
        db.insertMessage("user", "我在看预算", null, "m", 3, 4L);

        assertEquals("片段最短 2 字，单字查询不返回", 0,
                db.searchMessages("我", 10, false).size());
    }

    @Test
    public void limitCapsTheResultCount() {
        db.insertMessage("user", "预算一", null, "m", 3, 5L);
        db.insertMessage("user", "预算二", null, "m", 3, 5L);
        db.insertMessage("user", "预算三", null, "m", 3, 5L);

        assertEquals(1, db.searchMessages("预算", 1, false).size());
        assertEquals(2, db.searchMessages("预算", 2, false).size());
        assertEquals("limit 0 一条都不给", 0, db.searchMessages("预算", 0, false).size());
    }

    @Test
    public void unmatchedQueryReturnsEmpty() {
        db.insertMessage("user", "预算表已经发出", null, "m", 3, 6L);

        assertTrue(db.searchMessages("zzz-no-such-word", 10, false).isEmpty());
    }
}