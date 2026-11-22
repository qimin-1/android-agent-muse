package com.linyuan.app.core;

/**
 * Pure normalization for the browser island status line.
 *
 * <p>Status text often starts with the emoji the caller used for decoration
 * (hourglass, speech, warning ...). The island already draws its own status
 * marker, so those leading pictographs are removed; an empty result falls back
 * to the generic "processing" text.
 */
public final class IslandStatusText {

    private IslandStatusText() { }

    public static String normalize(String status) {
        String s = status == null ? "" : status.trim();
        int cp;
        while (s.length() > 0 && isStatusEmoji(cp = s.codePointAt(0))) {
            s = s.substring(Character.charCount(cp)).trim();
        }
        return s.isEmpty() ? processing() : s;
    }


    public static String processing() {
        return "正在处理…";
    }

    public static String navigation(String status) {
        return "导航：" + status;
    }

    static boolean isStatusEmoji(int cp) {
        return cp == 0x23F3
                || cp == 0x1F4AD
                || cp == 0x1F527
                || cp == 0x2705
                || cp == 0x1F4DE
                || cp == 0x1F4AC
                || cp == 0x26A0
                || cp == 0xFE0F;
    }
}