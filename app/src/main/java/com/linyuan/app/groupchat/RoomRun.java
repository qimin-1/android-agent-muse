package com.linyuan.app.groupchat;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/** 一个群聊房间的运行状态（是否叫停、阶段播报、少数派、被拉入的角色）。 */
final class RoomRun {

    final AtomicBoolean stop = new AtomicBoolean(false);

    volatile boolean awaitingInquiry = false;

    final Set<Integer> announcedPhases = java.util.Collections.synchronizedSet(new HashSet<Integer>());

    volatile long lastTurnEndAt = 0L;

    int allSilentRounds = 0;

    volatile boolean minorityPhase = false;

    volatile int minorityStartRound = 0;

    final Set<Long> pulledMemberIds = java.util.Collections.synchronizedSet(new HashSet<Long>());
}
