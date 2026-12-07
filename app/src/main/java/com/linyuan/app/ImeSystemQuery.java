package com.linyuan.app;

import android.content.Context;
import android.util.Log;

import com.linyuan.app.core.ImeServiceLog;

/** 系统输入法查询：启用/当前/组件名/另一个可用输入法（V3-019 从 LinYuanImeService 外提）。 */
final class ImeSystemQuery {

    private static final String TAG = "VC_IME";

    private ImeSystemQuery() { }

    static boolean isEnabledInSystem(Context ctx) {
        try {
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager)
                            ctx.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm == null) {
                return false;
            }
            java.util.List<android.view.inputmethod.InputMethodInfo> list =
                    imm.getEnabledInputMethodList();
            if (list == null) {
                return false;
            }
            for (android.view.inputmethod.InputMethodInfo info : list) {
                if (info != null && info.getId() != null
                        && info.getId().startsWith(ctx.getPackageName())) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
            /* 查询失败时按未启用处理 */
        }
        return false;
    }

    static boolean isCurrentInSystem(Context ctx) {
        try {
            String cur = android.provider.Settings.Secure.getString(
                    ctx.getContentResolver(), android.provider.Settings.Secure.DEFAULT_INPUT_METHOD);
            return cur != null && cur.startsWith(ctx.getPackageName());
        } catch (Throwable t) {
            return false;
        }
    }

    static String componentName(Context ctx) {
        return ctx.getPackageName() + "/" + LinYuanImeService.class.getName();
    }

    static String pickOtherEnabledIme(Context ctx) {
        try {
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager)
                            ctx.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm == null) {
                return null;
            }
            java.util.List<android.view.inputmethod.InputMethodInfo> list =
                    imm.getEnabledInputMethodList();
            if (list == null) {
                return null;
            }
            for (android.view.inputmethod.InputMethodInfo info : list) {
                if (info == null) {
                    continue;
                }
                String id = info.getId();
                if (id == null || id.isEmpty()) {
                    continue;
                }
                if (id.startsWith(ctx.getPackageName())) {
                    continue;
                }
                return id;
            }
        } catch (Throwable t) {
            Log.w(TAG, ImeServiceLog.listImeFailed(t.getMessage()));
        }
        return null;
    }
}