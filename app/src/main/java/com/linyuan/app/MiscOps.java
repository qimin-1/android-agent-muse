package com.linyuan.app;

import android.view.View;
import android.widget.Button;

import java.io.File;

import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.data.MemoryConsolidator;
import com.linyuan.app.voice.WorkSound;

/**
 * V3-030：不属于聊天主链的零散系统动作：预热、完成音/声纹、清空全部、屏幕方向、主题与记忆公告。
 *
 * <p>这些方法原来分散在 MainActivity 各处，彼此没有调用关系，只是都依赖 Activity 本身。
 * 外提后 Activity 保留同名转发，字段直接按包可见访问，行为与顺序不变。
 */
final class MiscOps {

    private final MainActivity a;

    MiscOps(MainActivity activity) {
        this.a = activity;
    }

    void warmUpEngines() {

        try {
            WorkSound.warmUp(a.getApplicationContext());
        } catch (Exception ignored) {
            // 音效预热失败不影响启动
        }

        try {
            ReasoningNegotiator.init(a.getApplicationContext());
        } catch (Exception ignored) {
            // 推理档位表初始化失败时按默认档
        }

        if (new File(a.getFilesDir(), "selftest.flag").exists()) {
            a.bgExecute(() -> {
                final String r = a.voiceprint.selfTest();
                a.runOnUiThread(() -> {
                    a.toast(com.linyuan.app.core.VoiceprintText.selfCheckToast(r));
                    if (a.vrPanel != null) {
                        a.vrPanel.showSelfCheck(r);
                    }
                });
                android.util.Log.i("VoiceprintSelftest", r);
                new File(a.getFilesDir(), "selftest.flag").delete();
            });
        }
        a.voiceInput().initRecognizer();
        a.voiceInput().initTts();

        if (a.settings.voiceprintEnabled || a.settings.voiceprintEnrolled) {
            a.bgExecute(() -> {
                try {
                    long t0 = System.currentTimeMillis();
                    a.voiceprint.warmUp();
                    android.util.Log.i("VC_VOICEPRINT", com.linyuan.app.core.BackgroundRunText.prewarmDone(System.currentTimeMillis() - t0));
                } catch (Throwable t) {
                    android.util.Log.w("VC_VOICEPRINT", com.linyuan.app.core.BackgroundRunText.prewarmFailed(t));
                }
            });
        }
    }

    /**
     * 三个辅助模型（人格蒸馏 / 记忆整理 / 会话压缩）的思考档位按钮。
     *
     * <p>用户 2026-10-13：「记忆整理好像都没有会调节档位的思考档位的按钮」。
     * 档位值与 ReasoningNegotiator 一致（0 关 ~ 4 最高）；选择即时持久化到
     * settings 对应字段 + prefs，三个请求构建处再按各自字段调 applyReasoning。
     * 默认 0（关）——与改动前的行为一致（这几处原本都是 enable_thinking:false）。
     */
    void bindAuxThinkButton(int buttonId, final String prefsKey, final String label) {
        final Button btn = a.findViewById(buttonId);
        if (btn == null) {
            return;
        }
        final java.util.function.IntSupplier cur = () -> {
            switch (prefsKey) {
                case "personaThinkLevel": return a.settings.personaThinkLevel;
                case "compactThinkLevel": return a.settings.compactThinkLevel;
                default: return a.settings.memoryThinkLevel;
            }
        };
        final java.util.function.IntConsumer save = lv -> {
            switch (prefsKey) {
                case "personaThinkLevel":
                    a.settings.personaThinkLevel = lv;
                    break;
                case "compactThinkLevel":
                    a.settings.compactThinkLevel = lv;
                    break;
                default:
                    a.settings.memoryThinkLevel = lv;
                    break;
            }
            a.getSharedPreferences(MainActivity.PREFS, android.content.Context.MODE_PRIVATE)
                    .edit().putInt(prefsKey, lv).apply();
        };
        final Runnable refresh = () -> {
            int lv = ReasoningNegotiator.clampLevel(cur.getAsInt());
            btn.setText(com.linyuan.app.core.ThinkLevelText.button(ReasoningNegotiator.levelName(lv)));
        };
        refresh.run();
        btn.setOnClickListener(v -> a.showStyledListPicker(btn, com.linyuan.app.core.ThinkLevelText.pickerTitle(label),
                ReasoningNegotiator.levelNames(),
                new String[ReasoningNegotiator.LEVEL_COUNT],
                ReasoningNegotiator.clampLevel(cur.getAsInt()), which -> {
                    save.accept(which);
                    refresh.run();
                    a.toast(com.linyuan.app.core.ThinkLevelText.applied(label, ReasoningNegotiator.levelName(which)));
                }));
    }

    void confirmClearAll() {
        a.showStyledConfirm(
                com.linyuan.app.core.DestructiveConfirmText.clearAllTitle(),
                com.linyuan.app.core.DestructiveConfirmText.clearAllBody(),
                com.linyuan.app.core.DestructiveConfirmText.clearAllButton(), true,
                () -> {
                    a.db.clearAll();
                    deleteSavedAudio();
                    a.renderAllMessages();
                    a.loadMemoryUi();
                    a.toast(com.linyuan.app.core.DestructiveConfirmText.clearedAll());
                });
    }

    private void deleteSavedAudio() {
        File[] files = a.getFilesDir().listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (file.getName().startsWith("reply_")) {
                file.delete();
            }
        }
    }

    void applyOrientationPolicy() {
        try {
            if (a.isLargeScreen()) {

                a.setRequestedOrientation(
                        android.content.pm.ActivityInfo.SCREEN_ORIENTATION_USER);
            }
        } catch (Throwable ignored) {
            // 个别 ROM 不允许运行时改方向
        }
    }

    void applyThemeChrome() {
        View decor = a.getWindow().getDecorView();
        int flags = decor.getSystemUiVisibility();
        if (isDarkTheme()) {
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        } else {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        decor.setSystemUiVisibility(flags);
    }

    boolean isDarkTheme() {
        return a.getSharedPreferences(MainActivity.PREFS, android.content.Context.MODE_PRIVATE)
                .getBoolean("darkTheme", true);
    }

    void setDarkTheme(boolean dark) {
        if (dark == isDarkTheme()) {
            return;
        }
        a.getSharedPreferences(MainActivity.PREFS, android.content.Context.MODE_PRIVATE)
                .edit().putBoolean("darkTheme", dark).apply();
        View root = a.findViewById(android.R.id.content);
        if (root != null) {
            root.animate().alpha(0f).setDuration(180).withEndAction(a::recreate).start();
        } else {
            a.recreate();
        }
    }

    /** 记忆整理器的回调只注册一次；它跑在后台线程，回来时主线程弹公告。 */
    void bindMemoryStoreBanner() {
        MemoryConsolidator.setStoreListener((added, updated) ->
                a.ui().showTopBanner(com.linyuan.app.core.MemoryScanText.storeBanner(added, updated)));
    }
}