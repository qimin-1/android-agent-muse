package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/**
 * 提示词资产引用的选择与兜底（V3-035 外提）：正文直给、`@@ASSET:` 引用、读不到回落描述。
 *
 * <p>这条路径错了的后果很具体：成员拿到空提示词，或者拿到文件名本身当提示词。
 */
public class GmLibraryPromptOpsTest {

    @Test
    public void nullPromptFallsBackToTheDescription() {
        assertEquals("默认描述", GmLibraryPromptOps.resolve("甲", null, "默认描述", unused()));
        assertEquals("没有描述时给空串", "", GmLibraryPromptOps.resolve("甲", null, null, unused()));
    }

    @Test
    public void plainTextIsReturnedUnchanged() {
        assertEquals("你是产品经理。",
                GmLibraryPromptOps.resolve("甲", "你是产品经理。", "描述", unused()));
    }

    @Test
    public void assetReferenceIsResolvedThroughTheReader() {
        final List<String> asked = new ArrayList<String>();
        String out = GmLibraryPromptOps.resolve("甲", "@@ASSET:roles/pm.txt", "描述", (file, fb) -> {
            asked.add(file);
            return "  资产里的提示词  ";
        });
        assertEquals("roles/pm.txt", asked.get(0));
        assertEquals("资产正文原样返回（含两端空白）", "  资产里的提示词  ", out);
    }

    @Test
    public void assetNameIsTrimmedBeforeReading() {
        final List<String> asked = new ArrayList<String>();
        GmLibraryPromptOps.resolve("甲", "@@ASSET:  roles/pm.txt  ", "描述", (file, fb) -> {
            asked.add(file);
            return "body";
        });
        assertEquals("roles/pm.txt", asked.get(0));
    }

    @Test
    public void missingAssetFallsBackToTheDescription() {
        assertEquals("描述",
                GmLibraryPromptOps.resolve("甲", "@@ASSET:missing.txt", "描述", (file, fb) -> null));
        assertEquals("描述",
                GmLibraryPromptOps.resolve("甲", "@@ASSET:blank.txt", "描述", (file, fb) -> "   "));
        assertEquals("",
                GmLibraryPromptOps.resolve("甲", "@@ASSET:missing.txt", null, (file, fb) -> null));
    }

    @Test
    public void readerIsNotCalledForPlainTextOrNull() {
        GmLibraryPromptOps.resolve("甲", null, "d", (file, fb) -> {
            throw new AssertionError("不该读资产");
        });
        GmLibraryPromptOps.resolve("甲", "正文", "d", (file, fb) -> {
            throw new AssertionError("不该读资产");
        });
    }

    private static GmLibraryPromptOps.AssetReader unused() {
        return (file, fb) -> {
            throw new AssertionError("不该读资产");
        };
    }
}