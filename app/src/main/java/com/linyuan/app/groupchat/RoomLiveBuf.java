package com.linyuan.app.groupchat;

/** 正在流式输出的一轮：正文、思考、工具行分开缓存，按房间隔离。 */
final class RoomLiveBuf {

    final StringBuilder content = new StringBuilder();
    final StringBuilder thought = new StringBuilder();
    final StringBuilder tool = new StringBuilder();

    String memberName;
}
