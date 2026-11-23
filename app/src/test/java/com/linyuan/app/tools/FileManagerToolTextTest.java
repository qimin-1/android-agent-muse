package com.linyuan.app.tools;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class FileManagerToolTextTest {

    @Test
    public void accessAndDispatchCopy() {
        assertEquals("需要所有文件访问权限。请在系统设置里开启：设置-应用-lin渊-权限-所有文件访问"
                        + "（或直接对我说：打开文件权限，我会帮你跳过去）。未开启只能访问应用私有目录。",
                FileManagerToolText.needsAllFilesAccess());
        assertEquals("未知文件操作", FileManagerToolText.unknownAction());
        assertEquals("文件操作失败：permission denied", FileManagerToolText.operationFailed("permission denied"));
    }

    @Test
    public void listCopy() {
        assertEquals("路径不存在或不是文件夹：/sdcard/x", FileManagerToolText.notDirectory("/sdcard/x"));
        assertEquals("文件夹", FileManagerToolText.typeDir());
        assertEquals("文件", FileManagerToolText.typeFile());
        assertEquals("文件夹 /sdcard/Download 内容（2 项）：\n[]",
                FileManagerToolText.dirListing("/sdcard/Download", 2, "[]"));
    }

    @Test
    public void readCopy() {
        assertEquals("文件不存在：/sdcard/a.txt", FileManagerToolText.fileMissing("/sdcard/a.txt"));
        assertEquals("文件太大（>200.0KB），只读前一部分", FileManagerToolText.fileTooLarge("200.0KB"));
        assertEquals("无法读取（可能是二进制/超大文件）：/sdcard/a.bin",
                FileManagerToolText.unreadable("/sdcard/a.bin"));
        assertEquals("文件 /sdcard/a.txt 内容：\nhello",
                FileManagerToolText.fileContent("/sdcard/a.txt", "hello"));
    }

    @Test
    public void writeCopy() {
        assertEquals("write_file 需要 new_path 参数", FileManagerToolText.writeNeedsPath());
        assertEquals("已写入 /sdcard/a.txt（5 字符）", FileManagerToolText.written("/sdcard/a.txt", 5));
    }

    @Test
    public void deleteAndMkdirCopy() {
        assertEquals("路径不存在：/sdcard/gone", FileManagerToolText.pathMissing("/sdcard/gone"));
        assertEquals("已删除 /sdcard/a.txt", FileManagerToolText.deleted("/sdcard/a.txt"));
        assertEquals("删除失败（可能权限不足）：/sdcard/a.txt", FileManagerToolText.deleteFailed("/sdcard/a.txt"));
        assertEquals("已新建文件夹 /sdcard/new", FileManagerToolText.dirCreated("/sdcard/new"));
        assertEquals("新建文件夹失败（可能已存在或权限不足）：/sdcard/new",
                FileManagerToolText.dirCreateFailed("/sdcard/new"));
    }
}