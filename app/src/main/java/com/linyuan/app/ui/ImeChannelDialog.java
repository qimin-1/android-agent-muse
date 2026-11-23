package com.linyuan.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.provider.Settings;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Toast;

import com.linyuan.app.AssistantAccessibilityService;
import com.linyuan.app.LinYuanImeService;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.core.ImeSwitcher;
import com.linyuan.app.core.StyledDialog;

/**
 * 「打字通道」弹窗：三态摘要、动作表、授权指引、往返切换与自测。
 *
 * <p>只通过 {@link Host} 取 Activity、设置读写、toast 与后台打字入口，不直接依赖 MainActivity；
 * 按钮与文案仍按原顺序拼装，行为与拆分前一致。
 */
public final class ImeChannelDialog {

    /** 宿主只需提供 Activity、dp、自动切回开关、toast 与后台打字入口。 */
    public interface Host {
        Activity activity();

        int dp(int value);

        boolean isRestoreAfterTyping();

        void setRestoreAfterTyping(boolean value);

        void toast(String message);

        void bgExecute(Runnable task);

        String typeViaImeChannel(String input, int speed);
    }

    private final Host host;

    public ImeChannelDialog(Host host) {
        this.host = host;
    }

    public static boolean isIgnoringBatteryOptimizations(Context ctx) {
        try {
            android.os.PowerManager pm =
                    (android.os.PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            if (pm == null) {
                return false;
            }
            return pm.isIgnoringBatteryOptimizations(ctx.getPackageName());
        } catch (Exception e) {
            return false;
        }
    }

    public static void requestIgnoreBatteryOptimizations(Activity act) {
        try {
            Intent intent = new Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + act.getPackageName()));
            act.startActivity(intent);
        } catch (Exception e) {
            try {
                act.startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception e2) {
                Toast.makeText(act, com.linyuan.app.core.GuideText.batteryOptimizationHint(),
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    public void show() {
        Activity act = host.activity();
        boolean enabled = LinYuanImeService.isEnabledInSystem(act);
        boolean canSilent = ImeSwitcher.canSwitchSilently(act);
        boolean isCurrent = LinYuanImeService.isCurrentInSystem(act);

        String summary = buildSummary(enabled, canSilent, isCurrent);

        final java.util.List<String> actions = new java.util.ArrayList<>();
        final java.util.List<Runnable> runnables = new java.util.ArrayList<>();
        buildActions(enabled, canSilent, actions, runnables);

        LinearLayout box = StyledDialog.card(act);
        box.addView(StyledDialog.title(act, com.linyuan.app.core.ImeChannelText.panelTitle()));
        box.addView(StyledDialog.body(act, summary));
        final Dialog[] holder = new Dialog[1];
        addActionButtons(act, box, actions, runnables, holder);
        addCloseButton(act, box, holder);
        holder[0] = StyledDialog.show(act, box);
    }

    private String buildSummary(boolean enabled, boolean canSilent, boolean isCurrent) {
        return com.linyuan.app.core.ImeChannelText.summary(
                enabled, canSilent, isCurrent, host.isRestoreAfterTyping());
    }

    private void buildActions(boolean enabled, boolean canSilent,
                              java.util.List<String> actions, java.util.List<Runnable> runnables) {
        actions.addAll(com.linyuan.app.core.ImeChannelText.actions(
                enabled, canSilent, host.isRestoreAfterTyping()));
        if (!enabled) {
            runnables.add(() -> ImeSwitcher.openImeSettings(host.activity()));
        }
        if (!canSilent) {
            runnables.add(this::retryGrant);
        }
        runnables.add(this::toggleRestore);
        runnables.add(this::switchBackNow);
        runnables.add(this::testChannel);
    }

    private void addActionButtons(Activity act, LinearLayout box, java.util.List<String> actions,
                                  java.util.List<Runnable> runnables, final Dialog[] holder) {
        for (int i = 0; i < actions.size(); i++) {
            final Runnable r = runnables.get(i);
            Button b = StyledDialog.ghostBtn(act, actions.get(i));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.topMargin = host.dp(8);
            b.setLayoutParams(blp);
            b.setOnClickListener(v -> {
                if (holder[0] != null) {
                    holder[0].dismiss();
                }
                if (r != null) {
                    r.run();
                }
            });
            box.addView(b);
        }
    }

    private void addCloseButton(Activity act, LinearLayout box, final Dialog[] holder) {
        Button imeClose = StyledDialog.ghostBtn(
                act, com.linyuan.app.core.ImeChannelText.closeButton());
        LinearLayout.LayoutParams imeCloseLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        imeCloseLp.topMargin = host.dp(12);
        imeClose.setLayoutParams(imeCloseLp);
        imeClose.setOnClickListener(v -> {
            if (holder[0] != null) {
                holder[0].dismiss();
            }
        });
        box.addView(imeClose);
    }

    private void retryGrant() {
        Activity act = host.activity();
        if (ImeSwitcher.canSwitchSilently(act)) {
            host.toast(com.linyuan.app.core.ImeChannelText.grantedRetry());
            show();
            return;
        }
        String cmd = "adb shell pm grant " + act.getPackageName()
                + " android.permission.WRITE_SECURE_SETTINGS";
        StyledDialog.confirm(act, com.linyuan.app.core.ImeChannelText.grantDialogTitle(),
                com.linyuan.app.core.ImeChannelText.grantDialogBody(cmd),
                com.linyuan.app.core.ImeChannelText.copyButton(), false, () -> {
                    AssistantAccessibilityService.copyToClipboard(cmd);
                    host.toast(com.linyuan.app.core.ImeChannelText.copiedCommand());
                });
    }

    private void toggleRestore() {
        boolean next = !host.isRestoreAfterTyping();
        host.setRestoreAfterTyping(next);

        if (next) {
            host.toast(com.linyuan.app.core.ImeChannelText.restoreOn());
        } else {
            host.toast(com.linyuan.app.core.ImeChannelText.restoreOff());
        }
        show();
    }

    private void switchBackNow() {
        Activity act = host.activity();
        LinYuanImeService svc = LinYuanImeService.instance();
        if (svc != null && svc.switchToUserImeNow()) {
            String saved = AppSettings.getSavedUserIme(act);
            host.toast(com.linyuan.app.core.ImeChannelText.switchedBack(saved));
            return;
        }
        String saved = AppSettings.getSavedUserIme(act);
        if (saved == null || saved.isEmpty()) {
            host.toast(com.linyuan.app.core.ImeChannelText.noSavedIme());
        } else {
            host.toast(com.linyuan.app.core.ImeChannelText.switchBackFailed());
        }
    }

    private void testChannel() {
        final Activity act = host.activity();
        if (!LinYuanImeService.isEnabledInSystem(act)) {
            host.toast(com.linyuan.app.core.ImeChannelText.notEnabled());
            return;
        }
        host.toast(com.linyuan.app.core.ImeChannelText.testHint());
        new Handler(act.getMainLooper()).postDelayed(() -> host.bgExecute(() -> {
            String r = host.typeViaImeChannel(
                    com.linyuan.app.core.ImeChannelText.selfTestText(), 40);
            act.runOnUiThread(() -> host.toast(com.linyuan.app.core.ImeChannelText.testResult(r)));
        }), 3000);
    }
}