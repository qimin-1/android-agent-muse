package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r605：锁定备份恢复的单行失败日志。 */
public class DbBackupTextTest {

    @Test
    public void restoreRowFailureCarriesTableAndCause() {
        assertEquals("恢复 gm_members 一行失败: locked",
                DbBackupText.restoreRowFailed("gm_members", "locked"));
    }
}