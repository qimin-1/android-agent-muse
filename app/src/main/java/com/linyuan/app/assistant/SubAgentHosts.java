package com.linyuan.app.assistant;

import android.content.Context;

/**
 * 后台线程拿当前宿主（主助手界面）的入口。由 MainActivity 在 onCreate/onDestroy 安装与卸载。
 */
public final class SubAgentHosts {

    public interface Provider {
        SubAgentHost current();

        SubAgentHost wake(Context c);
    }

    private static volatile Provider provider;

    private SubAgentHosts() { }

    public static void install(Provider p) {
        provider = p;
    }

    public static void uninstall(Provider p) {
        if (provider == p) provider = null;
    }

    public static SubAgentHost current() {
        Provider p = provider;
        return p == null ? null : p.current();
    }

    public static SubAgentHost wake(Context c) {
        Provider p = provider;
        return p == null ? null : p.wake(c);
    }
}
