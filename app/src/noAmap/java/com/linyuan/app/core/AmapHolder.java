package com.linyuan.app.core;

import android.content.Context;

/**
 * Stub used when the proprietary AMAP SDK is not present.
 *
 * <p>The public build is fully compilable without that SDK; map features
 * report a clear "not enabled" error instead of crashing.
 */
public final class AmapHolder {

    private AmapHolder() { }

    public static synchronized void init(Context ctx, String apiKey) { }

    public static synchronized void ensurePrivacy(Context ctx) { }

    public static boolean isConfigured() {
        return false;
    }

    public static String signingSha1(Context ctx) {
        return null;
    }

    public static String signingHint(Context ctx) {
        return "内置地图未启用（本构建未包含高德 SDK）";
    }
}
