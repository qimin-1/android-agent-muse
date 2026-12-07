package com.linyuan.app.ui;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.core.ModelConfigText;
import com.linyuan.app.core.SettingsLogText;
import com.linyuan.app.core.SystemPanelText;
import com.linyuan.app.core.ThinkLevelText;

import java.util.function.Consumer;

/**
 * 设置页辅助区（V3-082 从 MainActivity 原样外提）：六个密钥框打码、高德 SHA1 展示/复制、
 * 向量与视觉两个模型选择按钮、压缩模型保存。所有控件仍由 Activity 的 R.id 找，状态仍写回
 * AppSettings/SharedPreferences；只把「怎么连」从 Activity 里挪走。
 */
public final class AuxSettingsBinder {

    public interface Host {
        Activity activity();

        AppSettings settings();

        SharedPreferences prefs();

        String appSigningSha1();

        String packageName();

        void toast(String text);

        void attachPasswordToggle(EditText field);

        void bindModelButton(Button button, String modelName);

        void pickProviderThenModel(EditText base, EditText apiKey, EditText model);

        void pickProviderThenModel(EditText base, EditText apiKey, EditText model, Consumer<String> keySink);

        void bindAuxThinkButton(int buttonId, String prefsKey, String label);
    }

    private final Host host;

    public AuxSettingsBinder(Host host) {
        this.host = host;
    }

    /** 六个密钥框都必须挂上打码开关；漏一个就会明文常显。 */
    public void attachKeyToggles(EditText... keyFields) {
        try {
            for (EditText ke : keyFields) {
                if (ke != null) {
                    host.attachPasswordToggle(ke);
                }
            }
        } catch (Exception e) {
            android.util.Log.w("VC_SETTINGS", SettingsLogText.secretMaskInitFailed(e.getMessage()));
        }
    }

    /** 高德 SHA1 展示 + 点击复制；文案带包名，读不到签名时用兜底文案。 */
    public void bindAmapSha1() {
        try {
            TextView sha = host.activity().findViewById(R.id.amapSha1Text);
            if (sha != null) {
                String fp = host.appSigningSha1();
                sha.setText(SystemPanelText.sha1Block(fp, host.packageName()));
                final String fpCopy = fp;
                sha.setOnClickListener(v -> {
                    ClipboardManager cm = (ClipboardManager)
                            host.activity().getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("sha1", fpCopy));
                        host.toast(SystemPanelText.sha1Copied());
                    }
                });
            }
        } catch (Exception e) {
            android.util.Log.w("VC_SETTINGS", SettingsLogText.amapSha1Failed(e.getMessage()));
        }
    }

    /** 向量/视觉两个「选择模型」按钮：Provider→Model 二级选择不能串线。 */
    public void bindAuxModelPickers(EditText embeddingBase, EditText embeddingApiKey, EditText embeddingModel,
                                    EditText visionBase, EditText visionApiKey, EditText visionModel) {
        try {
            Button b2 = host.activity().findViewById(R.id.pickEmbeddingProviderButton);
            if (b2 != null) {
                host.bindModelButton(b2, textOf(embeddingModel));
                b2.setOnClickListener(v -> host.pickProviderThenModel(
                        embeddingBase, embeddingApiKey, embeddingModel));
            }
            Button b3 = host.activity().findViewById(R.id.pickVisionProviderButton);
            if (b3 != null) {
                host.bindModelButton(b3, textOf(visionModel));
                b3.setOnClickListener(v -> host.pickProviderThenModel(
                        visionBase, visionApiKey, visionModel));
            }
        } catch (Exception ignored) {
        }
    }

    /** 压缩模型：三个字段 + 打码选择器 + 保存（保存时自动开启压缩）。 */
    public void bindCompactControls() {
        Activity activity = host.activity();
        EditText compactModelEt = activity.findViewById(R.id.compactModelEdit);
        EditText compactBaseEt = activity.findViewById(R.id.compactBaseUrlEdit);
        Button compactSaveBtn = activity.findViewById(R.id.compactSaveModelButton);
        Button pickCompact = activity.findViewById(R.id.pickCompactProviderButton);
        if (pickCompact != null && compactBaseEt != null && compactModelEt != null) {
            final EditText cb = compactBaseEt;
            final EditText cm = compactModelEt;
            host.bindModelButton(pickCompact, host.settings().compactModel);
            pickCompact.setOnClickListener(v -> host.pickProviderThenModel(cb, null, cm, key -> {
                host.settings().compactApiKey = key;
                host.prefs().edit().putString("compactApiKey", key).apply();
            }));
        }
        if (compactModelEt != null) {
            compactModelEt.setText(host.settings().compactModel);
        }
        if (compactBaseEt != null) {
            compactBaseEt.setText(host.settings().compactBaseUrl);
        }
        host.bindAuxThinkButton(R.id.compactThinkButton, "compactThinkLevel", ThinkLevelText.compactLabel());
        if (compactSaveBtn != null) {
            compactSaveBtn.setOnClickListener(v -> {
                host.settings().compactModel = compactModelEt == null ? ""
                        : compactModelEt.getText().toString().trim();
                host.settings().compactBaseUrl = compactBaseEt == null ? ""
                        : compactBaseEt.getText().toString().trim();
                host.settings().compactEnabled = true;
                host.prefs().edit()
                        .putString("compactModel", host.settings().compactModel)
                        .putString("compactBaseUrl", host.settings().compactBaseUrl)
                        .putString("compactApiKey", host.settings().compactApiKey)
                        .putBoolean("compactEnabled", true)
                        .apply();
                host.toast(ModelConfigText.compactSaved());
            });
        }
    }

    private static String textOf(EditText et) {
        return et == null ? "" : et.getText().toString().trim();
    }
}