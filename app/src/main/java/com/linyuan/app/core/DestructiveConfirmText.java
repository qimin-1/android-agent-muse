package com.linyuan.app.core;

/** 破坏性操作确认弹窗的标题、说明与完成提示。 */
public final class DestructiveConfirmText {

    private DestructiveConfirmText() { }

    public static String clearAllTitle() {
        return "清空数据";
    }

    public static String clearAllBody() {
        return "将删除全部通话记录、长期记忆、感知树（含归档）和已保存语音，无法恢复。";
    }

    public static String clearAllButton() {
        return "清空";
    }

    public static String clearedAll() {
        return "已清空";
    }

    public static String voiceprintClearTitle() {
        return "清除声纹？";
    }

    public static String voiceprintClearBody() {
        return "清除后，通话里的「只认你的声音」会立即失效（任何人的声音都会被识别）。\n\n"
                + "重新使用需要再录制 3 句样本重新注册。清除后无法恢复。";
    }

    public static String personaClearTitle() {
        return "清除人格档案";
    }

    public static String personaClearBody() {
        return "将清除已蒸馏出的人格档案和进度，下次会从零开始重新学习。";
    }

    public static String clearButton() {
        return "清除";
    }

    public static String deleteButton() {
        return CommonLabels.delete();
    }

    public static String cancelButton() {
        return CommonLabels.cancel();
    }

    public static String deleteRoomTitle() {
        return "删除群聊";
    }

    public static String deleteRoomBody(String title) {
        return "将删除「" + title + "」及其全部成员和消息，无法恢复。";
    }
}