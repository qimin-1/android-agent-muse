package com.linyuan.app.groupchat;

/**
 * Pure admission rules for starting or resuming a group discussion.
 *
 * <p>The manager keeps the mutable run registry; this class owns only the
 * thresholds and user-facing text so they can be asserted on the JVM.
 */
final class GmStartGate {

    private static final int MAX_WAIT_TRIES = 20;

    private GmStartGate() { }

    static String busy() {
        return "这个群正在讨论中";
    }

    static boolean shouldWait(int tries) {
        return tries <= MAX_WAIT_TRIES;
    }

    static boolean atLimit(int activeRooms, int maxParallelRooms) {
        return activeRooms >= maxParallelRooms;
    }

    static String limitMessage(int activeRooms, int maxParallelRooms) {
        return "已有 " + activeRooms + " 个群在同时讨论（上限 " + maxParallelRooms + "），请先停一个再开";
    }
}