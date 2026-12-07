package com.linyuan.app;

import android.app.Activity;
import android.content.Context;
import android.media.AudioManager;
import android.os.Handler;

import java.util.concurrent.ExecutorService;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.data.MemoryConsolidator;
import com.linyuan.app.dsh.DshControl;
import com.linyuan.app.groupchat.AutoReply;
import com.linyuan.app.groupchat.ChatNotifier;
import com.linyuan.app.groupchat.GroupChatManager;
import com.linyuan.app.ui.AmapMapPanel;
import com.linyuan.app.ui.BrowserIslandView;
import com.linyuan.app.ui.BrowserPanel;
import com.linyuan.app.voice.CallSession;
import com.linyuan.app.voice.SpeechPlayback;
import com.linyuan.app.voice.VoiceInputFlow;
import com.linyuan.app.voice.WorkSound;

/**
 * V3-030：MainActivity 的生命周期与收尾。
 *
 * <p>原文件里 onPause/onResume/onDestroy 与五个 release* 私有方法连成一片，既含系统岛、悬浮球、
 * 电话状态，又含线程池与数据库关闭。外提后 Activity 只保留 super 调用与转发，收尾顺序集中在这里，
 * 任何一块抛错都按原来的容错方式继续往下走。
 */
final class MainLifecycle {

    interface Host {
        Activity activity();

        Context appContext();

        DshControl dshControl();

        VoiceInputFlow voiceInput();

        CallSession callSession();

        SpeechPlayback playback();

        GroupChatManager groupChat();

        VoiceprintPanel vrPanel();

        BrowserPanel browserPanel();

        AmapMapPanel mapPanel();

        BrowserIslandView browserIsland();

        AppSettings settings();

        AppDatabase db();

        AudioManager audioManager();

        Handler mainHandler();

        ExecutorService executor();

        ExecutorService probeExecutor();

        void clearProbeExecutor();

        boolean isGenerating();

        boolean settingsVisible();

        long currentConversationId();

        void setCurrentConversation(long conversationId);

        void renderAllMessages();

        void applySettingsLayout();

        void applyLargeScreenAdaptation();

        void bindMemoryStoreBanner();

        void maybeShowAutoReplyBlockedNotice();

        void buildOrRefreshPhoneAwarenessUi();
    }

    private final Host host;

    MainLifecycle(Host host) {
        this.host = host;
    }

    void onPause() {
        host.dshControl().unregisterDshReceiver();

        AutoReply.setUserInMainChat(false);

        host.setCurrentConversation(host.currentConversationId());

        host.voiceInput().onPause();

        FloatBallService.hideBallForForeground();

        try {
            final Context appCtx = host.appContext();
            SystemIslandService.get(host.activity()).setDesktopPersistent(true, () -> {

                if (!MainActivity.toggleCallFromOutside()) {
                    try {
                        appCtx.startActivity(MainActivity.launchIntent(appCtx));
                    } catch (Throwable ignored) {
                        // 后台拉起失败就算了，桌面常驻本身已生效
                    }
                }
            });
        } catch (Throwable t) {
            android.util.Log.w("VC_ISLAND", com.linyuan.app.core.IslandLogText.backgroundPinFailed(t));
        }

        try {
            if (host.mapPanel() != null) {
                host.mapPanel().onPause();
            }
        } catch (Throwable ignored) {
            // 地图面板可能还没建
        }
    }

    void setCallIslandActive(boolean active) {
        try {
            SystemIslandService sys = SystemIslandService.get(host.activity());

            try {
                BrowserIslandView biv = sys.island();
                if (biv == null) {
                    biv = host.browserIsland();
                }
                if (biv != null) {
                    biv.setInCall(active);
                }
            } catch (Throwable ignored) {
                // 岛视图可能已经销毁
            }
            if (active) {

                sys.enterSticky();
            } else {
                sys.exitStandby();
            }
        } catch (Throwable t) {
            android.util.Log.w("VC_ISLAND", com.linyuan.app.core.IslandLogText.callToggleFailed(t));
        }
    }

    void onConfigurationChanged() {
        try {
            host.applyLargeScreenAdaptation();
        } catch (Throwable ignored) {
            // 大屏适配失败不影响其余布局
        }

        try {
            host.applySettingsLayout();
        } catch (Throwable ignored) {
            // 设置页重排失败不影响聊天页
        }
        try {

            boolean generating = host.isGenerating();
            boolean onSettings = host.settingsVisible();
            if (!generating && !onSettings) {
                host.renderAllMessages();
            }
        } catch (Throwable ignored) {
            // 重绘失败留着旧列表
        }
    }

    void onResume() {
        host.dshControl().registerDshReceiver();
        host.bindMemoryStoreBanner();

        AutoReply.setUserInMainChat(true);

        host.maybeShowAutoReplyBlockedNotice();

        FloatBallService.hideBallForForeground();

        try {
            SystemIslandService.get(host.activity()).setDesktopPersistent(false, null);
        } catch (Throwable t) {
            android.util.Log.w("VC_ISLAND", com.linyuan.app.core.IslandLogText.foregroundUnpinFailed(t));
        }

        host.buildOrRefreshPhoneAwarenessUi();

        try {
            if (host.mapPanel() != null) {
                host.mapPanel().onResume();
            }
        } catch (Throwable ignored) {
            // 地图面板可能还没建
        }

        // 回前台就补一轮未整理的（含之前失败的），不用等 2 分钟计时器。
        try {
            MemoryConsolidator.get(host.activity(), host.db()).retrySweep(host.settings());
        } catch (Throwable ignored) {
            // 整理器不可用时下次再说
        }
    }

    void onDestroy() {
        releaseUiPanels();
        stopCallAndCapture();
        restoreAudioAndHandlers();
        releaseServicesAndEngines();
        shutdownExecutorsAndDb();
    }

    /** 面板与系统岛：各自容错销毁，任何一块抛错都不影响后续收尾。 */
    private void releaseUiPanels() {
        host.dshControl().unregisterDshReceiver();

        try {
            if (host.browserPanel() != null) {
                host.browserPanel().destroy();
            }
        } catch (Throwable ignored) {
            // 浏览器面板可能已经销毁
        }

        try {
            if (host.mapPanel() != null) {
                host.mapPanel().onDestroy();
            }
        } catch (Throwable ignored) {
            // 地图面板可能已经销毁
        }

        try {
            SystemIslandService.get(host.activity()).onHostDestroyed();
        } catch (Throwable ignored) {
            // 系统岛不可用时跳过
        }
    }

    /** 通话与声纹采集：关标志、停 VAD、撤超时任务、停采集 VAD。 */
    private void stopCallAndCapture() {
        host.callSession().forceStop();

        if (host.vrPanel() != null) {
            host.vrPanel().cancelForCall();
        }
    }

    /** 音频模式复位（外放关、回 NORMAL）与主线程消息清空。 */
    private void restoreAudioAndHandlers() {
        try {
            if (host.audioManager() != null) {
                host.audioManager().setMode(AudioManager.MODE_NORMAL);
                host.audioManager().setSpeakerphoneOn(false);
            }
        } catch (Exception ignored) {
            // 音频服务可能已释放
        }

        try {
            host.mainHandler().removeCallbacksAndMessages(null);
        } catch (Exception ignored) {
            // 主线程队列清不掉也不该挡住退出
        }
    }

    /** 群聊、提示音、播报、识别器与 TTS 的释放。 */
    private void releaseServicesAndEngines() {
        if (host.groupChat() != null) {
            try {
                host.groupChat().shutdown();
            } catch (Exception ignored) {
                // 群聊可能没能初始化
            }
        }

        try {
            ChatNotifier.releaseTonePlayer();
        } catch (Exception ignored) {
            // 提示音播放器可能从未创建
        }

        try {
            WorkSound.releaseAll();
        } catch (Exception ignored) {
            // 音效池可能从未创建
        }
        host.playback().stopPlayback();

        host.playback().shutdownStreamingSpeech();
        host.voiceInput().shutdown();
    }

    /** 后台线程池与数据库：最后关，前面的收尾可能还要落库。 */
    private void shutdownExecutorsAndDb() {
        if (host.executor() != null) {
            host.executor().shutdownNow();
        }
        if (host.probeExecutor() != null) {
            host.probeExecutor().shutdownNow();
            host.clearProbeExecutor();
        }
        if (host.db() != null) {
            host.db().close();
        }
    }
}