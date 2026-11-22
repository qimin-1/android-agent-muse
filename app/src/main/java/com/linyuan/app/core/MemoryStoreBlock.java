package com.linyuan.app.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 记忆库单块的纯拼装：置顶优先、按分数降序、按预算取舍，再拼成
 * 「【标题】[已用/预算 tokens used, N entries]」加条目行。
 *
 * <p>不读库、不算分、不写注入记录：条目由调用方按显示分与 token 估算准备好，
 * 返回的 {@link Plan#injectedIds} 交回调用方决定是否登记。
 */
public final class MemoryStoreBlock {

    private MemoryStoreBlock() { }

    /** 一个待选条目；tokens 由调用方先算好，核心只做排序与预算。 */
    public static final class Item {
        public final long id;
        public final String content;
        public final boolean pinned;
        public final double score;
        public final int tokens;

        public Item(long id, String content, boolean pinned, double score, int tokens) {
            this.id = id;
            this.content = content;
            this.pinned = pinned;
            this.score = score;
            this.tokens = tokens;
        }
    }

    /** 拼好的文本与本次真正放进去的条目 id（按输出顺序）。 */
    public static final class Plan {
        public final String text;
        public final List<Long> injectedIds;
        public final int used;
        public final int included;

        private Plan(String text, List<Long> injectedIds, int used, int included) {
            this.text = text;
            this.injectedIds = injectedIds;
            this.used = used;
            this.included = included;
        }
    }

    public static Plan build(String title, int budget, List<Item> items) {
        List<Item> sorted = new ArrayList<>(items);
        Collections.sort(sorted, new Comparator<Item>() {
            @Override
            public int compare(Item a, Item b) {
                if (a.pinned != b.pinned) {
                    return a.pinned ? -1 : 1;
                }
                return Double.compare(b.score, a.score);
            }
        });

        StringBuilder body = new StringBuilder();
        List<Long> ids = new ArrayList<>();
        int used = 0;
        int included = 0;
        for (Item it : sorted) {
            if (used + it.tokens > budget && included > 0) {
                break;
            }
            body.append("- ").append(it.content.trim()).append("\n");
            used += it.tokens;
            included++;
            ids.add(it.id);
        }

        StringBuilder head = new StringBuilder();
        head.append("【").append(title).append("】[").append(used).append("/").append(budget)
                .append(" tokens used, ").append(items.size()).append(" entries]\n");
        head.append(body.length() == 0 ? "(none yet)\n" : body.toString());
        return new Plan(head.toString(), ids, used, included);
    }
}