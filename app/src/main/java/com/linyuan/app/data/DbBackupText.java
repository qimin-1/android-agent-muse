package com.linyuan.app.data;

/**
 * 数据库备份恢复（DbBackup）的单行恢复失败日志（r605 收口）。
 */
public final class DbBackupText {

    private DbBackupText() {
    }

    public static String restoreRowFailed(String table, String message) {
        return "恢复 " + table + " 一行失败: " + message;
    }
}