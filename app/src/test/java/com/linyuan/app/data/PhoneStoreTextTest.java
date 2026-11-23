package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r576：锁定手机感知各表失败日志的固定前缀与应用名兜底。 */
public class PhoneStoreTextTest {

    @Test
    public void writeAndReadLogs() {
        assertEquals("写 phone_events 失败: disk full", PhoneStoreText.writeEventsFailed("disk full"));
        assertEquals("写 phone_buckets 失败: disk full", PhoneStoreText.writeBucketsFailed("disk full"));
        assertEquals("读 phone_calls 失败: timeout", PhoneStoreText.readCallsFailed("timeout"));
        assertEquals("读 phone_notifications 失败: timeout",
                PhoneStoreText.readNotificationsFailed("timeout"));
    }

    @Test
    public void aggregateAndMaintenanceLogs() {
        assertEquals("聚合 phone_buckets 失败: bad row",
                PhoneStoreText.aggregateBucketsFailed("bad row"));
        assertEquals("统计 App 合计失败: timeout", PhoneStoreText.appTotalsFailed("timeout"));
        assertEquals("归档/清理手机感知失败: locked", PhoneStoreText.rollupFailed("locked"));
        assertEquals("清空手机感知失败: busy", PhoneStoreText.clearFailed("busy"));
    }

    @Test
    public void unknownAppFallback() {
        assertEquals("未知应用", PhoneStoreText.unknownApp());
    }
}