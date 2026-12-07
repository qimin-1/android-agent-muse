package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * 后台任务台账（BgWorkLedger，V3-048）：唤醒锁只在「第一次 begin」取、「最后一个 end」放。
 *
 * <p>台账是集合不是计数：同名标签重复 begin 只占一个位置；end 的返回值只反映「是否已清空」，
 * 所以「end 一个从未 begin 的标签」在非空集合里是纯粹的无效操作——这正是 r683 修掉的唤醒锁泄漏。
 */
public class BgWorkLedgerTest {

    @Test
    public void firstBeginAcquiresAndLastEndReleases() {
        BgWorkLedger led = new BgWorkLedger();

        assertTrue("从无到有：取锁", led.begin("discuss"));
        assertFalse("已经有活儿：不重复取锁", led.begin("order"));
        assertFalse("还剩一个：不放锁", led.end("order"));
        assertTrue("清空：放锁", led.end("discuss"));
        assertTrue(led.isEmpty());
    }

    @Test
    public void sameTagTwiceIsOneSlot() {
        BgWorkLedger led = new BgWorkLedger();

        assertTrue(led.begin("discuss"));
        assertFalse("同名重复 begin 不涨计数", led.begin("discuss"));
        assertEquals(1, led.size());
        assertTrue("移走一次即清空（集合语义）", led.end("discuss"));
    }

    @Test
    public void endingATagNeverBegunIsANoOp() {
        BgWorkLedger led = new BgWorkLedger();
        led.begin("order");

        assertFalse("end 别人的标签不会清空", led.end("discuss"));
        assertEquals(1, led.size());
        assertTrue("自己的标签还要自己 end", led.end("order"));
    }

    @Test
    public void endingAnEmptyLedgerStaysEmpty() {
        BgWorkLedger led = new BgWorkLedger();

        assertTrue(led.end("discuss"));
        assertTrue(led.isEmpty());
        assertEquals(0, led.size());
    }

    @Test
    public void tagsAreIndependent() {
        BgWorkLedger led = new BgWorkLedger();
        led.begin("discuss");
        led.begin("vision");
        led.begin("clarify");
        assertEquals(3, led.size());

        assertFalse(led.end("vision"));
        assertFalse(led.end("clarify"));
        assertTrue(led.end("discuss"));
    }
}