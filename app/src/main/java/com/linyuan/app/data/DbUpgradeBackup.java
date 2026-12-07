package com.linyuan.app.data;

import android.database.sqlite.SQLiteDatabase;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * 数据库升级前的整库快照（V3-071）。
 *
 * <p>动机：历史版本在 onUpgrade 里写坏过数据（v60 的全表回填把升级事务拖成 ANR），
 * 而 App 的 allowBackup=false、只有手动导出，升级失败时没有回滚点。这里在
 * {@link DbModels#onConfigure} 检测到 user_version 小于当前版本时，把主库与
 * WAL/SHM 边车文件复制到应用私有目录，命名 {@code <db>.bak-before-v<target>}。
 *
 * <p>边界：这是 best-effort 快照，不替代用户自己的导出；复制发生在升级事务之前，
 * 只保留每个目标版本的一份文件，不主动删除任何旧文件。数据库里可能含 API Key
 * （gm_members.api_key），备份落在应用私有目录，不要外传。
 */
final class DbUpgradeBackup {

    static final String SUFFIX_PREFIX = ".bak-before-v";

    /** 超过这个体量就不在 onConfigure 里同步复制，避免启动线程被大库拖成 ANR。 */
    static final long MAX_BACKUP_BYTES = 64L * 1024 * 1024;

    private DbUpgradeBackup() { }

    /** 若当前库版本低于目标版本，复制主库与 WAL/SHM；返回备份文件，跳过或失败返回 null。 */
    static File backupBeforeUpgrade(SQLiteDatabase db, int targetVersion) {
        if (db == null) {
            return null;
        }
        String path = db.getPath();
        if (path == null || path.startsWith(":memory:")) {
            return null;
        }
        File src = new File(path);
        if (!src.isFile()) {
            return null;
        }
        File dst = backupFileFor(src, targetVersion);
        if (dst.isFile() && dst.length() > 0) {
            // 迁移失败重启时保留第一次的升级前快照，不用半迁移的库覆盖它
            return dst;
        }
        long total = src.length() + sidecarLength(path);
        if (total > MAX_BACKUP_BYTES) {
            android.util.Log.w("VC_DB", "数据库超过 64MB，跳过升级前备份: " + total);
            return null;
        }
        try {
            copy(src, dst);
            copyIfPresent(new File(path + "-wal"), new File(dst.getPath() + "-wal"));
            copyIfPresent(new File(path + "-shm"), new File(dst.getPath() + "-shm"));
            android.util.Log.i("VC_DB", "升级前已备份数据库到 " + dst.getName());
            return dst;
        } catch (IOException e) {
            android.util.Log.w("VC_DB", "升级前备份数据库失败: " + e.getMessage());
            return null;
        }
    }

    private static long sidecarLength(String path) {
        long total = 0L;
        File wal = new File(path + "-wal");
        if (wal.isFile()) {
            total += wal.length();
        }
        File shm = new File(path + "-shm");
        if (shm.isFile()) {
            total += shm.length();
        }
        return total;
    }

    static File backupFileFor(File dbFile, int targetVersion) {
        return new File(dbFile.getParentFile(), dbFile.getName() + SUFFIX_PREFIX + targetVersion);
    }

    private static void copyIfPresent(File src, File dst) throws IOException {
        if (src.isFile()) {
            copy(src, dst);
        }
    }

    private static void copy(File src, File dst) throws IOException {
        File parent = dst.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("无法创建备份目录: " + parent);
        }
        FileInputStream in = new FileInputStream(src);
        try {
            FileOutputStream out = new FileOutputStream(dst);
            try {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                }
                out.flush();
            } finally {
                out.close();
            }
        } finally {
            in.close();
        }
    }
}