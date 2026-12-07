package com.linyuan.app.groupchat;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import com.linyuan.app.data.AppDatabase;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * V3-060：把「换桶落库 + 快照 + 按天汇总 + 清理」这条只有真实使用才会走到的路径
 * 钉成确定性用例。
 *
 * <p>为什么需要它：{@link PhoneAwareness} 的桶游标与内存缓存是静态量，此前是否
 * 触发一次落库取决于同一 JVM 里先跑过哪些测试，jacoco 对
 * {@code doFlush}/{@code insertPhoneSnapshot}/{@code rollupAndPrunePhone} 的覆盖
 * 因此在 39.65% 与 39.94% 之间跳，干净 clone 复跑时 C5 快照对不上。
 *
 * <p>用例把 IO 换成同线程执行器（默认是单线程异步池），于是 flush 的落库与汇总
 * 在断言前同步完成；随后依次跑「空守卫 → 同桶早退 → 换桶强制落库」三条分支，
 * 并断言桶游标写进 prefs、快照与汇总行真的落库。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class PhoneAwarenessFlushRobolectricTest {

    /** 同线程执行器：submit/execute 立即在当前线程跑完，Future 已就绪。 */
    private static final class SameThreadIo extends AbstractExecutorService {
        public void execute(Runnable command) {
            command.run();
        }

        public void shutdown() { }

        public List<Runnable> shutdownNow() {
            return Collections.emptyList();
        }

        public boolean isShutdown() {
            return false;
        }

        public boolean isTerminated() {
            return false;
        }

        public boolean awaitTermination(long timeout, TimeUnit unit) {
            return true;
        }
    }

    @Before
    public void installSameThreadIo() {
        PhoneAwareness.setIoForTest(new SameThreadIo());
    }

    @After
    public void restoreIo() {
        PhoneAwareness.setIoForTest(Executors.newSingleThreadExecutor());
    }

    @Test
    public void flushWritesSnapshotRollsUpAndIsQueryable() {
        Context ctx = RuntimeEnvironment.getApplication();
        PhoneAwareness.setEnabled(ctx, true);
        PhoneAwareness.setLocationOn(ctx, true);
        PhoneAwareness.setCallsOn(ctx, true);

        // 落库实例按 Application 归属：本用例的 ctx 会拿到自己的实例，读同一个库文件
        AppDatabase db = new AppDatabase(ctx);

        // 空上下文守卫（两条都是直接 return）
        PhoneAwareness.flushNow(null);
        PhoneAwareness.maybeFlush(null, System.currentTimeMillis(), true);

        // 攒一点当前桶的用量，再强制落库：走 doFlush 的「等待 IO 完成」分支
        PhoneAwareness.noteForeground(ctx, "com.example.docs");
        PhoneAwareness.noteClick(ctx);
        PhoneAwareness.noteScroll(ctx);
        PhoneAwareness.recordEvent(ctx, "com.example.docs", "click", "detail");
        PhoneAwareness.flushNow(ctx);

        long now = System.currentTimeMillis();
        // 同桶不强制 → 早退；换桶强制 → 再落一桶（覆盖两个分支）
        PhoneAwareness.maybeFlush(ctx, now, false);
        PhoneAwareness.maybeFlush(ctx, now + PhoneAwareness.BUCKET_MS, true);

        long bucket = PhoneAwareness.prefs(ctx).getLong("cur_bucket", 0L);
        assertTrue("落库后桶游标应写进 prefs", bucket > 0L);

        assertTrue("flush 后快照/汇总表应有行", db.countPhoneAwarenessRows() > 0);
        assertFalse("flush 必须落下一张快照",
                db.listPhoneSnapshots(now - PhoneAwareness.BUCKETS_KEEP_MS,
                        now + PhoneAwareness.BUCKET_MS, 10).isEmpty());
    }

    /** 手机提示词整段：桶/通知/常驻媒体/应用内事件/通话各节都由行数据驱动，这里全部喂齐。 */
    @Test
    public void promptBlockRendersSeededSections() {
        Context ctx = RuntimeEnvironment.getApplication();
        PhoneAwareness.setEnabled(ctx, true);
        PhoneAwareness.setNotifOn(ctx, true);
        PhoneAwareness.setCallsOn(ctx, true);
        AppDatabase db = new AppDatabase(ctx);
        long now = System.currentTimeMillis();

        db.upsertPhoneBucket(now - PhoneAwareness.BUCKET_MS, "com.example.docs", 60000L, 3L, 2L, 1L);
        db.insertPhoneNotification(now, "com.example.music", "正在播放", "示例歌手 - 示例曲", "media", true);
        db.insertPhoneEvent(now, "com.example.docs", "inapp", "翻到第 3 页");
        db.insertPhoneCall(now, "联系人甲", "10086", 1, 42L);

        String plain = PhonePrompt.promptBlock(ctx, db, false);
        String assistant = PhonePrompt.promptBlock(ctx, db, true);

        assertTrue("近 1 小时桶应出现", plain.contains("· Last 1 hour (5-min buckets):"));
        assertTrue("最近通知应出现", plain.contains("· Recent notifications (new -> old):"));
        assertTrue("常驻媒体应出现", plain.contains("· Now playing: "));
        assertTrue("应用内事件应出现", plain.contains("· Inside this app (new -> old):"));
        assertTrue("两种收尾都要声明这是事实数据", plain.contains("facts") && assistant.contains("facts"));
    }
}