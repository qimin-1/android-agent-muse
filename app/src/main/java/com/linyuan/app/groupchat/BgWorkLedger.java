package com.linyuan.app.groupchat;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * 后台任务台账：谁在跑（按用途打标签），用来决定讨论唤醒锁的取/放（V3-048 从 GroupChatManager 外提）。
 *
 * <p>语义是「集合」不是「计数」：同一个标签重复 begin 只算一次；只有**最后一个**标签被移走时
 * 才允许释放锁。调用方必须 end 自己 begin 的那个标签——标签对不上就等于把锁永久留在身上
 * （`endBgWork("discuss")` 去移除 `order` 是无效操作）。
 */
final class BgWorkLedger {

    private final Set<String> active = Collections.synchronizedSet(new HashSet<String>());

    /** @return 是否是「从无到有」的第一次开始（调用方据此取锁）。 */
    boolean begin(String tag) {
        synchronized (this.active) {
            boolean wasEmpty = this.active.isEmpty();
            this.active.add(tag);
            return wasEmpty;
        }
    }

    /** @return 是否已经清空（调用方据此释放锁）。 */
    boolean end(String tag) {
        synchronized (this.active) {
            this.active.remove(tag);
            return this.active.isEmpty();
        }
    }

    boolean isEmpty() {
        synchronized (this.active) {
            return this.active.isEmpty();
        }
    }

    int size() {
        synchronized (this.active) {
            return this.active.size();
        }
    }
}