package com.linyuan.app.core;

import org.junit.Test;

import java.security.MessageDigest;

import static org.junit.Assert.assertEquals;

/**
 * MessageContentParts.parse 的行为快照：15 组输入 → 全字段 → SHA-256。
 *
 * 哈希是在**拆分前**的旧实现上算出来的；拆分后必须一字不差，
 * 这比「行多重集比对」强：它锁的是解析结果本身（正文/工具日志/思考/图片/文档/模型名）。
 */
public class MessageContentPartsSnapshotTest {

    /** 拆分前的旧实现上算出的黄金哈希（2026-10-28）。 */
    private static final String EXPECTED = "7d6929567cf425a1051347141a09c22a9a3a3e1d045b41fd8993ff7507c0804d";

    private static final String[] SCENARIOS = {
            null,
            "",
            "   ",
            "普通回复正文",
            "@@TOOLS:\uD83D\uDD27 web_search(q) \u2192 ok\n\uD83D\uDD27 fetch_url(u) \u2192 200",
            "正文\n@@THINKING:先想一下\n再答",
            "正文@@MEMUSE:记忆块",
            "@@IMG:/data/user/0/x/files/a.png\n正文",
            "@@IMG:/files/a.png\n@@IMG:/files/b.png\n正文",
            "@@IMGMODEL:gpt-image-1\n正文",
            "@@ERR:IOException boom\n正文",
            "@@MEMORY:记一下\n正文",
            "@@DOC:设计说明\n第一行\n第二行（文档过长已截断）",
            "正文@@DUR:12秒@@UPTO:3",
            "正文\n@@TOOLS:\uD83D\uDD27 web_search(q)\n@@IMG:/files/c.png\n@@IMGMODEL:m2\n@@ERR:e",
    };

    @Test
    public void parseIsStable() throws Exception {
        StringBuilder sb = new StringBuilder();
        for (String raw : SCENARIOS) {
            MessageContentParts p = MessageContentParts.parse(raw);
            sb.append("--- raw=").append(raw == null ? "<null>" : raw).append('\n');
            sb.append("content=").append(p.content).append('\n');
            sb.append("toolLog=").append(p.toolLog).append('\n');
            sb.append("thinking=").append(p.thinkingContent).append('\n');
            sb.append("imagePath=").append(p.imagePath).append('\n');
            sb.append("docName=").append(p.docName).append('\n');
            sb.append("docBody=").append(p.docBody).append('\n');
            sb.append("genImgModel=").append(p.genImgModel).append('\n');
            sb.append("imgPaths=").append(p.imgPaths).append('\n');
        }
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] digest = md.digest(sb.toString().getBytes("UTF-8"));
        StringBuilder hex = new StringBuilder();
        for (byte b : digest) {
            hex.append(String.format("%02x", b));
        }
        assertEquals(EXPECTED, hex.toString());
    }
}
