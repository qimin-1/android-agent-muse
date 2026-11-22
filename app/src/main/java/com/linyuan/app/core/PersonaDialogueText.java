package com.linyuan.app.core;

/**
 * Pure text rules for the persona-distillation dialogue sample.
 *
 * <p>Internal markers (everything from the first {@code @@}) are cut before a
 * message enters the sample, fewer than five collected messages means there is
 * nothing worth distilling, and an oversized sample keeps only its tail.
 */
public final class PersonaDialogueText {

    static final String CAPPED_PREFIX = "（较早的对话已省略）\n";
    static final int MAX_CHARS = 120000;
    static final int MIN_MESSAGES = 5;

    private PersonaDialogueText() { }

    public static String stripInternalMarkers(String content) {
        if (content == null) {
            return "";
        }
        String c = content;
        int i = c.indexOf("@@");
        if (i >= 0) {
            c = c.substring(0, i);
        }
        return c.trim();
    }

    public static boolean hasEnough(int privateCount, int groupCount) {
        return privateCount + groupCount >= MIN_MESSAGES;
    }

    public static String cap(String dialogue) {
        if (dialogue == null) {
            return "";
        }
        if (dialogue.length() <= MAX_CHARS) {
            return dialogue;
        }
        return CAPPED_PREFIX + dialogue.substring(dialogue.length() - MAX_CHARS);
    }
}