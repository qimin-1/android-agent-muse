package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 唤醒锁台账的守卫（V3-048）：begin/end 标签必须成对，不许 end 一个从没 begin 过的标签。
 *
 * <p>r683 之前的 5 处「begin("order"/"repeat"/"takeover"/"vision"/"clarify") + end("discuss")」
 * 会让标签永久留在集合里，唤醒锁再也放不掉——是真实的耗电缺陷，不是洁癖。
 */
public class BgWorkTagPairingStructureTest {

    private static final String[] FILES = {
            "src/main/java/com/linyuan/app/groupchat/GroupChatManager.java",
            "src/main/java/com/linyuan/app/groupchat/GmClarifyOps.java",
            "src/main/java/com/linyuan/app/groupchat/GmDiscussionOps.java",
            "src/main/java/com/linyuan/app/groupchat/GmAdminOps.java",
            "src/main/java/com/linyuan/app/groupchat/GmExportFlow.java",
    };

    /** discuss 是「讨论会话」级标签：begin 在 prepareDiscussionSession，end 分散在正常收尾/崩溃收尾。 */
    private static final String SESSION_TAG = "discuss";

    @Test
    public void everyTagIsEndedAsOftenAsItIsBegun() throws IOException {
        List<String> begins = new ArrayList<>();
        List<String> ends = new ArrayList<>();
        for (String f : FILES) {
            String src = read(f);
            begins.addAll(tags(src, "beginBgWork"));
            ends.addAll(tags(src, "endBgWork"));
        }

        Set<String> begunTags = new LinkedHashSet<>(begins);
        for (String tag : begunTags) {
            if (SESSION_TAG.equals(tag)) {
                continue;
            }
            assertEquals("标签 " + tag + " 的 begin/end 次数必须相等（否则唤醒锁泄漏）",
                    count(begins, tag), count(ends, tag));
        }
    }

    @Test
    public void noTagIsEndedThatWasNeverBegun() throws IOException {
        Set<String> begun = new LinkedHashSet<>();
        Set<String> ended = new LinkedHashSet<>();
        for (String f : FILES) {
            String src = read(f);
            begun.addAll(tags(src, "beginBgWork"));
            ended.addAll(tags(src, "endBgWork"));
        }
        for (String tag : ended) {
            assertTrue("end 了从没 begin 过的标签: " + tag, begun.contains(tag));
        }
    }

    @Test
    public void managerDelegatesToTheLedger() throws IOException {
        String src = read("src/main/java/com/linyuan/app/groupchat/GroupChatManager.java");
        assertTrue(src.contains("new BgWorkLedger()"));
        assertTrue(src.contains("this.bgWork.begin(who)"));
        assertTrue(src.contains("this.bgWork.end(who)"));
        assertFalse("管理器里不许再自己维护标签集合", src.contains("bgWorkActive"));
    }

    private static List<String> tags(String src, String call) {
        List<String> out = new ArrayList<>();
        Matcher m = Pattern.compile(call + "\\(\"([a-z]+)\"\\)").matcher(src);
        while (m.find()) {
            out.add(m.group(1));
        }
        return out;
    }

    private static int count(List<String> list, String tag) {
        int n = 0;
        for (String s : list) {
            if (s.equals(tag)) {
                n++;
            }
        }
        return n;
    }

    private static String read(String rel) throws IOException {
        Path p = Path.of(rel);
        if (!Files.isRegularFile(p)) {
            Path dir = Path.of("").toAbsolutePath();
            for (int i = 0; i < 10 && !Files.isRegularFile(p); i++) {
                dir = dir.getParent();
                if (dir == null) {
                    break;
                }
                p = dir.resolve(rel);
            }
        }
        return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
    }
}