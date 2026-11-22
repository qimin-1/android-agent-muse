package com.linyuan.app.core;

/** 对话切换与面板打开失败的用户提示。 */
public final class NavigationText {

    private NavigationText() { }

    public static String conversationStatus(int conversationNo) {
        return "对话" + conversationNo;
    }

    public static String switchedConversation(int conversationNo) {
        return "已切换到对话" + conversationNo;
    }

    public static String docsOpenFailed() {
        return "文档库界面打开失败";
    }

    public static String galleryOpenFailed() {
        return "画廊界面打开失败";
    }

    public static String perceptionOpenFailed(String message) {
        return "感知树打开失败：" + message;
    }

    public static String homeTitle() {
        return "lin渊";
    }

    public static String settingsTitle() {
        return "设置";
    }

    public static String tabTitle(int tab) {
        return tab == 0 ? homeTitle() : settingsTitle();
    }

    public static String docsLibraryTitle() {
        return "文档库";
    }

    public static String memoryLibraryTitle() {
        return "记忆库";
    }

    public static String galleryTitle() {
        return "画廊";
    }

    public static String perceptionTitle() {
        return "感知树";
    }

    public static String settingsPageLabel() {
        return "设置页";
    }

    public static String chatPageLabel() {
        return "对话页";
    }

    public static String webOpenStep() {
        return "打开网页";
    }

    public static String assistantStep() {
        return "主动式助手";
    }
}