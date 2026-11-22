package com.linyuan.app.core;

/**
 * Pure interpretation of TextToSpeech utterance ids.
 *
 * <p>The player tags ids as {@code save_<messageId>} when the synthesized audio
 * should be stored, and {@code replay_<messageId>} when it is a replay. Any
 * other id is treated as a plain announcement.
 */
public final class TtsUtterance {

    private static final String SAVE_PREFIX = "save_";
    private static final String REPLAY_PREFIX = "replay_";

    private TtsUtterance() { }

    public static boolean isSave(String utteranceId) {
        return utteranceId != null && utteranceId.startsWith(SAVE_PREFIX);
    }

    public static boolean isReplay(String utteranceId) {
        return utteranceId != null && utteranceId.startsWith(REPLAY_PREFIX);
    }

    public static long messageId(String utteranceId) {
        if (!isSave(utteranceId)) {
            return -1;
        }
        try {
            return Long.parseLong(utteranceId.substring(SAVE_PREFIX.length()));
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}