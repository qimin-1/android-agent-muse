package com.linyuan.app;

/** 助手面板的一条消息（r627 从 AssistantPanel 内部类提升为包内顶层类，供消息视图复用）。 */
final class AsstMsg {

    String role;
    String text;
    String thinking;
    String toolLog;
    String memoryLog;
    String memUse;
    String docBody;
    java.util.List<String> imgPaths;
    int seq;
    long dbId = -1L;
    long createdAt = 0L;
    String model;
    int totalTokens;
    String audioPath;

    AsstMsg(String role, String text) {
        this.role = role;
        this.text = text;
    }
}