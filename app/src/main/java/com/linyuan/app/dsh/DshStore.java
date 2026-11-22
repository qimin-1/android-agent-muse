package com.linyuan.app.dsh;

import com.linyuan.app.core.SecretBox;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

/** 手机端保存的电脑配对信息。令牌用 Keystore 加密后落 prefs，不写日志、不进备份。 */
public final class DshStore {

    // 公开版不内置默认服务器：配对二维码里自带服务器地址。
    public static final String DEFAULT_BASE_URL = "";

    private static final String PREFS = "voice_companion";
    private static final String K_BASE = "dshBaseUrl";
    private static final String K_DEVICE_ID = "dshDeviceId";
    private static final String K_TOKEN = "dshToken";
    private static final String K_DEVICE_NAME = "dshDeviceName";
    private static final String K_SERVER_NAME = "dshServerName";
    private static final String K_PAIRED_AT = "dshPairedAt";
    private static final String K_ENABLED = "dshEnabled";

    private DshStore() { }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean isPaired(Context c) {
        return !deviceId(c).isEmpty() && !token(c).isEmpty();
    }

    public static String baseUrl(Context c) {
        String u = sp(c).getString(K_BASE, DEFAULT_BASE_URL);
        if (u == null || u.trim().isEmpty()) u = DEFAULT_BASE_URL;
        u = u.trim();
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        return u;
    }

    public static String deviceId(Context c) {
        String v = sp(c).getString(K_DEVICE_ID, "");
        return v == null ? "" : v;
    }

    public static String token(Context c) {
        String stored = sp(c).getString(K_TOKEN, "");
        if (stored == null || stored.isEmpty()) return "";
        return SecretBox.open(c, stored);
    }

    public static String deviceName(Context c) {
        String v = sp(c).getString(K_DEVICE_NAME, "");
        if (v != null && !v.isEmpty()) return v;
        return defaultDeviceName();
    }

    public static String serverName(Context c) {
        String v = sp(c).getString(K_SERVER_NAME, "");
        return v == null ? "" : v;
    }

    public static long pairedAt(Context c) {
        return sp(c).getLong(K_PAIRED_AT, 0);
    }

    public static boolean enabled(Context c) {
        return sp(c).getBoolean(K_ENABLED, true);
    }

    public static void setEnabled(Context c, boolean enabled) {
        sp(c).edit().putBoolean(K_ENABLED, enabled).apply();
    }

    public static String defaultDeviceName() {
        String maker = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER.trim();
        String model = Build.MODEL == null ? "" : Build.MODEL.trim();
        String name = (maker + " " + model).trim();
        return name.length() > 60 ? name.substring(0, 60) : name;
    }

    public static void savePairing(Context c, String baseUrl, String deviceId, String token,
                                   String serverName, String deviceName) {
        sp(c).edit()
                .putString(K_BASE, baseUrl == null ? DEFAULT_BASE_URL : baseUrl)
                .putString(K_DEVICE_ID, deviceId == null ? "" : deviceId)
                .putString(K_TOKEN, SecretBox.seal(c, token == null ? "" : token))
                .putString(K_SERVER_NAME, serverName == null ? "" : serverName)
                .putString(K_DEVICE_NAME, deviceName == null ? "" : deviceName)
                .putLong(K_PAIRED_AT, System.currentTimeMillis())
                .putBoolean(K_ENABLED, true)
                .apply();
    }

    public static void clearPairing(Context c) {
        sp(c).edit()
                .remove(K_BASE)
                .remove(K_DEVICE_ID)
                .remove(K_TOKEN)
                .remove(K_DEVICE_NAME)
                .remove(K_SERVER_NAME)
                .remove(K_PAIRED_AT)
                .putBoolean(K_ENABLED, false)
                .apply();
    }
}
