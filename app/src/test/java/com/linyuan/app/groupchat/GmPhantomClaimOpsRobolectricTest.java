package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.app.Activity;

import com.linyuan.app.data.AppDatabase;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * 假称完成判定的取数层（V3-033 外提）：从本房待确认提案读出「有无/顺序类/成员配置类」，
 * 再交给纯判定。真实 SQLite。
 *
 * <p>为什么会误判：模型在正文里写「已提交」，但提案只在真正调用工具时才入库。这里钉的是
 * 「有没有记录」这一层——提案在别的房、或工具日志里确实调过 propose_，都不该判成假称。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class GmPhantomClaimOpsRobolectricTest {

    private static final String DONE = "我已经把发言顺序调整好并提交了提案。";

    private Activity activity;
    private AppDatabase db;
    private long roomId;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        activity.deleteDatabase("voice_companion.db");
        db = new AppDatabase(activity);
        roomId = db.insertGmRoom("假称测试房", 1000000, 0, 0);
    }

    @After
    public void tearDown() {
        db.close();
        activity.deleteDatabase("voice_companion.db");
    }

    @Test
    public void doneWordsWithoutAnyProposalAreAPhantomClaim() {
        assertEquals("提案", GmPhantomClaimOps.claim(db, "已提交提案。", null, roomId));
        assertEquals("发言顺序", GmPhantomClaimOps.claim(db, "已经调整好发言顺序。", null, roomId));
        assertEquals("服务商/配置", GmPhantomClaimOps.claim(db, "已切换服务商。", null, roomId));
    }

    @Test
    public void answersWithoutDoneWordsAreNeverPhantom() {
        assertNull(GmPhantomClaimOps.claim(db, "我准备先看一下顺序设置。", null, roomId));
        assertNull(GmPhantomClaimOps.claim(db, "", null, roomId));
        assertNull(GmPhantomClaimOps.claim(db, null, null, roomId));
    }

    @Test
    public void aRealToolCallCancelsTheVerdict() {
        assertNull(GmPhantomClaimOps.claim(db, DONE, "🔧 propose_room_order(顺序)", roomId));
    }

    @Test
    public void aPendingOrderProposalStopsAllVerdicts() {
        db.insertGmAdminProposal(roomId, "order", "{}", "调整顺序");

        assertNull("确有记录就不算假称",
                GmPhantomClaimOps.claim(db, DONE, null, roomId));
        assertNull("有顺序类提案时，连配置类的声称也放过（搬出前语义）",
                GmPhantomClaimOps.claim(db, "已切换服务商。", null, roomId));
    }

    @Test
    public void aPendingMemberConfigProposalAlsoStopsAllVerdicts() {
        db.insertGmAdminProposal(roomId, "member_config", "{}", "改成员配置");

        assertNull(GmPhantomClaimOps.claim(db, DONE, null, roomId));
        assertNull(GmPhantomClaimOps.claim(db, "已提交提案。", null, roomId));
    }

    @Test
    public void anUnrelatedPendingKindStillCountsAsPendingButNotAsOrderOrConfig() {
        db.insertGmAdminProposal(roomId, "export", "{}", "导出文档");

        assertNull("已有任何待确认提案时，「提案」类声称不再算假称",
                GmPhantomClaimOps.claim(db, "已提交提案。", null, roomId));
        assertEquals("顺序类仍无记录",
                "发言顺序", GmPhantomClaimOps.claim(db, "已调整好发言顺序。", null, roomId));
    }

    @Test
    public void proposalsInAnotherRoomDoNotCount() {
        long otherRoom = db.insertGmRoom("另一个房", 1000000, 0, 0);
        db.insertGmAdminProposal(otherRoom, "order", "{}", "调整顺序");

        assertEquals("别的房的提案不能当成这间房的记录",
                "发言顺序", GmPhantomClaimOps.claim(db, "已经调整好发言顺序。", null, roomId));
    }
}