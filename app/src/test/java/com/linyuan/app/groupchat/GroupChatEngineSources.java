package com.linyuan.app.groupchat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * V3-031/V3-032：讨论引擎已拆成「管理器 + Ops 文件组」，结构测试按整组读源码。
 *
 * <p>拆分的目的是让单个文件回到可维护规模，文案/日志的委派契约没有变；因此
 * 「管理器是否还在内联文案」这类断言改为对整组源码生效——搬走之后仍然不许内联。
 */
public final class GroupChatEngineSources {

    private GroupChatEngineSources() { }

    private static final String[] FILES = {
            "src/main/java/com/linyuan/app/groupchat/GroupChatManager.java",
            "src/main/java/com/linyuan/app/groupchat/GmBasicInfoOps.java",
            "src/main/java/com/linyuan/app/groupchat/GmPhantomClaimOps.java",
            "src/main/java/com/linyuan/app/groupchat/GmRoomViewOps.java",
            "src/main/java/com/linyuan/app/groupchat/GmRoomNotifyOps.java",
            "src/main/java/com/linyuan/app/groupchat/GmLibraryPromptOps.java",
            "src/main/java/com/linyuan/app/groupchat/GmConfirmListOps.java",
            "src/main/java/com/linyuan/app/groupchat/GmRoomDeleteOps.java",
            "src/main/java/com/linyuan/app/groupchat/GmClarifyOps.java",
            "src/main/java/com/linyuan/app/groupchat/GmClarifyTarget.java",
            "src/main/java/com/linyuan/app/groupchat/GmAdminOps.java",
            "src/main/java/com/linyuan/app/groupchat/GmDiscussionOps.java",
    };

    public static String readAll() throws IOException {
        StringBuilder out = new StringBuilder();
        for (String file : FILES) {
            out.append(new String(Files.readAllBytes(Path.of(file)), StandardCharsets.UTF_8));
            out.append('\n');
        }
        return out.toString();
    }
}