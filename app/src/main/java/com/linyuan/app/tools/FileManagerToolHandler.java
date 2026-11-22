package com.linyuan.app.tools;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** file_manager：列目录 / 读文件 / 写文件 / 删除 / 新建文件夹。 */
public final class FileManagerToolHandler {

    public interface Host {
        /** Android 11+ 需要「所有文件访问」；未开启时只能访问应用私有目录。 */
        boolean hasAllFilesAccess();

        File storageRoot();
    }

    public static final String NAME = "file_manager";

    public static boolean handles(String name) {
        return NAME.equals(name);
    }

    public static String handle(Host host, JSONObject args) throws Exception {
        if (!host.hasAllFilesAccess()) {
            return err("需要所有文件访问权限。请在系统设置里开启：设置-应用-lin渊-权限-所有文件访问（或直接对我说：打开文件权限，我会帮你跳过去）。未开启只能访问应用私有目录。");
        }
        String action = args.optString("action", "");
        String root = host.storageRoot().getPath();
        try {
            switch (action) {
                case "list_dir": return listDir(args, root);
                case "read_file": return readFile(args, root);
                case "write_file": return writeFile(args, root);
                case "delete_file": return deleteFile(args, root);
                case "mkdir": return makeDir(args, root);
                default:
                    return err("未知文件操作");
            }
        } catch (Exception e) {
            return err("文件操作失败：" + (e.getMessage() == null ? e.toString() : e.getMessage()));
        }
    }

    /** 列目录：每项给名称/类型/绝对路径/大小（文件夹为 «-»）。 */
    private static String listDir(JSONObject args, String root) throws Exception {
        String path = normalizePath(args.optString("path", root), root);
        File dir = new File(path);
        if (!dir.exists() || !dir.isDirectory()) return err("路径不存在或不是文件夹：" + path);
        File[] files = dir.listFiles();
        JSONArray out = new JSONArray();
        if (files != null) {
            for (File f : files) {
                boolean isDir = f.isDirectory();
                out.put(new JSONObject()
                        .put("name", f.getName())
                        .put("type", isDir ? "文件夹" : "文件")
                        .put("path", f.getAbsolutePath())
                        .put("size", f.isFile() ? humanSize(f.length()) : "-"));
            }
        }
        return ok("文件夹 " + dir.getPath() + " 内容（" + out.length() + " 项）：\n" + out.toString());
    }

    /** 读文件：上限 200KB，解码失败按二进制处理。 */
    private static String readFile(JSONObject args, String root) {
        String path = normalizePath(args.optString("path", ""), root);
        File f = new File(path);
        if (!f.exists() || !f.isFile()) return err("文件不存在：" + path);
        if (f.length() > 200 * 1024) return err("文件太大（>" + humanSize(200 * 1024) + "），只读前一部分");
        String content = readTextFile(f);
        if (content == null) return err("无法读取（可能是二进制/超大文件）：" + path);
        return ok("文件 " + path + " 内容：\n" + content);
    }

    /** 写文件：new_path 优先，父目录不存在就先建；UTF-8 覆盖写。 */
    private static String writeFile(JSONObject args, String root) throws Exception {
        String path = normalizePath(args.optString("new_path", args.optString("path", "")), root);
        String content = args.optString("content", "");
        if (path.isEmpty()) return err("write_file 需要 new_path 参数");
        File f = new File(path);
        File parent = f.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(content.getBytes(StandardCharsets.UTF_8));
        }
        return ok("已写入 " + f.getPath() + "（" + content.length() + " 字符）");
    }

    /** 删文件：目录则递归删。 */
    private static String deleteFile(JSONObject args, String root) {
        String path = normalizePath(args.optString("path", ""), root);
        File f = new File(path);
        if (!f.exists()) return err("路径不存在：" + path);
        boolean deleted = deleteRecursive(f);
        return deleted ? ok("已删除 " + path) : err("删除失败（可能权限不足）：" + path);
    }

    /** 新建文件夹：mkdirs 一步到位。 */
    private static String makeDir(JSONObject args, String root) {
        String path = normalizePath(args.optString("path", ""), root);
        File f = new File(path);
        boolean created = f.mkdirs();
        return created ? ok("已新建文件夹 " + path) : err("新建文件夹失败（可能已存在或权限不足）：" + path);
    }

    static String normalizePath(String p, String root) {
        if (p == null || p.trim().isEmpty()) return root;
        return p.replace("file://", "").trim();
    }

    static String readTextFile(File f) {
        try {
            byte[] bytes = new byte[(int) Math.min(f.length(), 200 * 1024)];
            try (FileInputStream fis = new FileInputStream(f)) {
                int n = 0;
                while (n < bytes.length) {
                    int r = fis.read(bytes, n, bytes.length - n);
                    if (r < 0) break;
                    n += r;
                }
            }
            String s = new String(bytes, StandardCharsets.UTF_8);
            if (s.indexOf('\u0000') >= 0) return null;
            return s;
        } catch (Exception e) {
            return null;
        }
    }

    static boolean deleteRecursive(File f) {
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null) for (File c : children) deleteRecursive(c);
        }
        return f.delete();
    }

    static String humanSize(long b) {
        if (b < 1024) return b + "B";
        if (b < 1024 * 1024) return String.format(Locale.US, "%.1fKB", b / 1024.0);
        if (b < 1024L * 1024 * 1024) return String.format(Locale.US, "%.1fMB", b / (1024.0 * 1024));
        return String.format(Locale.US, "%.1fGB", b / (1024.0 * 1024 * 1024));
    }

    private static String ok(String msg) { return ToolJson.ok(msg); }

    private static String err(String msg) { return ToolJson.err(msg); }
}
