package com.linyuan.app.data;

import com.linyuan.app.perception.MemoryDim;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MemoryExtractor {

    public static class MemoryCandidate {
        public String content;
        public String category;

        public MemoryCandidate(String content, String category) {
            this.content = content;
            this.category = category;
        }
    }

    public static List<MemoryCandidate> extract(String userText, String aiReply) {
        List<MemoryCandidate> result = new ArrayList<>();
        String user = userText == null ? "" : userText;

        matchAndAdd(result, user, MemoryRules.PATTERN_NAME, MemoryRules.CAT_NAME, MemoryRules.PREFIX_NAME);
        matchAndAdd(result, user, MemoryRules.PATTERN_CALL_ME, MemoryRules.CAT_NAME, MemoryRules.PREFIX_NAME);

        matchAndAdd(result, user, MemoryRules.PATTERN_IDENTITY, MemoryRules.CAT_IDENTITY, MemoryRules.PREFIX_IDENTITY);
        matchAndAdd(result, user, MemoryRules.PATTERN_LIKE, MemoryRules.CAT_PREFERENCE, MemoryRules.PREFIX_LIKE);
        matchAndAdd(result, user, MemoryRules.PATTERN_DISLIKE, MemoryRules.CAT_PREFERENCE, MemoryRules.PREFIX_DISLIKE);
        matchAndAdd(result, user, MemoryRules.PATTERN_HATE, MemoryRules.CAT_PREFERENCE, MemoryRules.PREFIX_DISLIKE);
        matchAndAdd(result, user, MemoryRules.PATTERN_WANT_LEARN, MemoryRules.CAT_LEARNING, MemoryRules.PREFIX_LEARN_GOAL);
        matchAndAdd(result, user, MemoryRules.PATTERN_RECENT_LEARN, MemoryRules.CAT_LEARNING, MemoryRules.PREFIX_RECENT_LEARN);
        matchAndAdd(result, user, MemoryRules.PATTERN_GOAL, MemoryRules.CAT_GOAL, MemoryRules.PREFIX_GOAL);
        matchAndAdd(result, user, MemoryRules.PATTERN_WORK, MemoryRules.CAT_WORK, MemoryRules.PREFIX_WORK);
        matchAndAdd(result, user, MemoryRules.PATTERN_DONT_FORGET, MemoryRules.CAT_IMPORTANT, MemoryRules.PREFIX_IMPORTANT);
        matchAndAdd(result, user, MemoryRules.PATTERN_REMEMBER, MemoryRules.CAT_IMPORTANT, MemoryRules.PREFIX_IMPORTANT);

        return result;
    }

    private static void matchAndAdd(List<MemoryCandidate> result, String text, String regex,
                                    String category, String prefix) {
        Matcher matcher = Pattern.compile(regex).matcher(text);
        while (matcher.find()) {
            String value = matcher.group(1).trim();
            if (value.length() >= 2) {
                addIfNew(result, prefix + value, MemoryDim.normalizeUser(category));
            }
        }
    }

    private static void addIfNew(List<MemoryCandidate> result, String content, String category) {
        String clean = content.trim();
        if (clean.length() < 2) return;
        for (MemoryCandidate candidate : result) {
            if (candidate.content.equals(clean)) return;
        }
        result.add(new MemoryCandidate(clean, category));
    }

    public static String mockReply(String userText, List<String> memories) {
        String text = userText == null ? "" : userText.toLowerCase(Locale.ROOT);
        if (text.contains(MemoryRules.SAY_NAME) || text.contains(MemoryRules.CALL_ME)) {
            return MemoryRules.replyNameRemembered();
        }
        if (text.contains(MemoryRules.KEY_LIKE) || text.contains(MemoryRules.KEY_DISLIKE)
                || text.contains(MemoryRules.KEY_HATE) || text.contains(MemoryRules.KEY_WANT_LEARN)) {
            return MemoryRules.replyPreferenceRemembered();
        }
        if (text.contains(MemoryRules.KEY_TEACH) || text.contains(MemoryRules.KEY_HOW_LEARN)
                || text.contains(MemoryRules.KEY_HELP)) {
            return MemoryRules.replyLearningOffered();
        }
        if (memories != null && !memories.isEmpty()) {
            return MemoryRules.replyContinueMemory(memories.get(0));
        }
        return MemoryRules.replyListening();
    }
}
