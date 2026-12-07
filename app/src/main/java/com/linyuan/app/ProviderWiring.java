package com.linyuan.app;

import android.content.SharedPreferences;
import android.view.View;
import android.widget.EditText;

import java.util.List;
import java.util.function.IntConsumer;

import com.linyuan.app.assistant.AsstProviderStore;
import com.linyuan.app.core.AppSettings;
import com.linyuan.app.core.ProviderPickerPlans;
import com.linyuan.app.core.SettingsLoader;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.groupchat.GroupChatManager;
import com.linyuan.app.ui.ProviderPicker;

/**
 * V3-030：服务商清单与「先选服务商、再选模型」的两级选择，从 MainActivity 外提。
 *
 * <p>包含全局服务商查找（同地址多服务商时优先模型清单命中的那个）、设置读取、按 key 改设置、
 * 两套 ProviderPicker 入口（加号面板 / 子智能体编辑）以及共享的 Host 适配。
 */
final class ProviderWiring {

    interface Host {
        MainActivity activity();

        AppDatabase db();

        AppSettings settings();

        GroupChatManager groupChat();

        SettingsFormPanel settingsForm();

        SharedPreferences prefs();

        void confirm(String title, String message, String positiveText, boolean danger, Runnable onConfirmed);

        void listPicker(View anchor, String title, String[] items, String[] subs,
                        int currentIndex, IntConsumer onPick);

        void toast(String text);
    }

    private final Host host;

    ProviderWiring(Host host) {
        this.host = host;
    }

    private static String normBaseUrl(String u) {
        return com.linyuan.app.core.BaseUrlText.normalize(u);
    }

    /**
     * 按地址找"当前服务商"：只看设置页的全局服务商（主对话与助手面板同一套清单 ——
     * 用户 2026-10-20 定：「助手服务商」更名「子智能体服务商」后只给子智能体用）。
     * `asstFirst` 是历史参数，当前没有调用方传 true（子智能体走 AsstProviderStore 自己的路）。
     * 同一个地址可能挂着好几个服务商（真机上就有这种：面板 / biji 都在 api.websearch.cn 下），
     * 这时优先要"模型清单里含当前模型"的那个，否则档位卡列出来的会是另一套清单、当前模型也高亮不上。
     * 找不到返回 null（= 地址不是从服务商列表里选的，档位卡就不给清单）。
     */
    MainActivity.ProviderRef providerByBaseUrl(String baseUrl, boolean asstFirst, String preferModel) {
        String want = normBaseUrl(baseUrl);
        if (want.isEmpty()) {
            return null;
        }
        MainActivity.ProviderRef first = null;
        if (asstFirst) {
            for (AsstProviderStore.Prov p : AsstProviderStore.list(host.activity())) {
                if (!normBaseUrl(p.baseUrl).equalsIgnoreCase(want)) {
                    continue;
                }
                MainActivity.ProviderRef r = refOf(p.baseUrl, p.apiKey, p.modelList());
                if (first == null) {
                    first = r;
                }
                if (modelIn(r.models, preferModel)) {
                    return r;
                }
            }
        }
        for (AppDatabase.GmProvider p : host.db().listGmProviders()) {
            if (!normBaseUrl(p.baseUrl).equalsIgnoreCase(want)) {
                continue;
            }
            MainActivity.ProviderRef r = refOf(p.baseUrl, p.apiKey, p.modelList());
            if (first == null) {
                first = r;
            }
            if (modelIn(r.models, preferModel)) {
                return r;
            }
        }
        return first;
    }

    private static MainActivity.ProviderRef refOf(String baseUrl, String apiKey, List<String> models) {
        MainActivity.ProviderRef r = new MainActivity.ProviderRef();
        r.baseUrl = baseUrl == null ? "" : baseUrl.trim();
        r.apiKey = apiKey == null ? "" : apiKey;
        if (models != null) {
            r.models.addAll(models);
        }
        return r;
    }

    private static boolean modelIn(List<String> models, String m) {
        return com.linyuan.app.core.ModelMatch.contains(models, m);
    }

    /** 主对话当前的服务商地址（助手面板"跟随主对话"时用它找清单）。 */
    String currentChatBaseUrl() {
        return host.settings() == null || host.settings().baseUrl == null ? "" : host.settings().baseUrl.trim();
    }

    AppSettings loadSettings() {
        SharedPreferences sp = host.prefs();
        return SettingsLoader.load(new SettingsLoader.Source() {
            public String getString(String key, String fallback) { return sp.getString(key, fallback); }
            public boolean getBoolean(String key, boolean fallback) { return sp.getBoolean(key, fallback); }
            public int getInt(String key, int fallback) { return sp.getInt(key, fallback); }
            public float getFloat(String key, float fallback) { return sp.getFloat(key, fallback); }
            public long getLong(String key, long fallback) { return sp.getLong(key, fallback); }
            public void putString(String key, String value) { sp.edit().putString(key, value).apply(); }
        });
    }

    boolean applySettingByKey(String key, String value) {
        String k = key.trim().toLowerCase();
        String v = value == null ? "" : value.trim();
        try {
            SharedPreferences.Editor ed = host.prefs().edit();
            SettingsFormPanel.SettingApply r = host.settingsForm().applyChatSetting(k, v, ed);
            if (r == SettingsFormPanel.SettingApply.UNKNOWN) {
                r = host.settingsForm().applyMemorySetting(k, v, ed);
            }
            if (r == SettingsFormPanel.SettingApply.UNKNOWN) {
                r = host.settingsForm().applySearchSetting(k, v, ed);
            }
            if (r == SettingsFormPanel.SettingApply.UNKNOWN) {
                r = host.settingsForm().applyMediaSetting(k, v, ed);
            }
            if (r == SettingsFormPanel.SettingApply.UNKNOWN) {
                r = host.settingsForm().applyOtherSetting(k, v, ed);
            }
            if (r != SettingsFormPanel.SettingApply.DONE) {
                return false;
            }
            ed.apply();
            host.settingsForm().sync(k);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    void pickProviderThenModel(final EditText baseUrlEt, final EditText apiKeyEt, final EditText modelEt) {
        pickProviderThenModel(baseUrlEt, apiKeyEt, modelEt, null);
    }

    /**
     * 同上；apiKeyEt 为 null 时（2026-10-14 起三个辅助模型区块不再显示 API 密钥框）
     * 把服务商自带的密钥交给 keySink，避免落到"回退主对话密钥"的错误路径。
     */
    void pickProviderThenModel(final EditText baseUrlEt, final EditText apiKeyEt, final EditText modelEt,
                               final java.util.function.Consumer<String> keySink) {
        final List<AppDatabase.GmProvider> providers = host.db().listGmProviders();
        if (providers.isEmpty()) {
            host.confirm(com.linyuan.app.core.TaskModelPickerText.noProviderTitle(),
                    com.linyuan.app.core.TaskModelPickerText.noProviderBody(),
                    com.linyuan.app.core.TaskModelPickerText.addProviderButton(), false, () -> {
                        if (host.groupChat() != null) {
                            host.groupChat().showProviderManagerDialog();
                        }
                    });
            return;
        }
        final List<ProviderPickerPlans.Choice> choices = new java.util.ArrayList<>();
        for (AppDatabase.GmProvider p : providers) {
            choices.add(new ProviderPickerPlans.Choice(p.name, p.baseUrl, p.apiKey, p.modelList()));
        }
        ProviderPicker.pickIntoFields(pickerHost(), choices, baseUrlEt, apiKeyEt, modelEt, keySink,
                com.linyuan.app.core.TaskModelPickerText.missingModelsHint());
    }

    private ProviderPicker.Host pickerHost() {
        return new ProviderPicker.Host() {
            @Override public void listPicker(String title, String[] items, String[] subs,
                                             int currentIndex, IntConsumer onPick) {
                host.listPicker(null, title, items, subs, currentIndex, onPick);
            }
            @Override public void confirm(String title, String message, String positiveText, Runnable onConfirmed) {
                host.confirm(title, message, positiveText, false, onConfirmed);
            }
            @Override public void toast(String text) { host.toast(text); }
        };
    }

    void showProviderModelPicker(final String[] modelOut, final String[] baseOut,
                                 final String[] keyOut, final Runnable onDone) {
        List<AppDatabase.GmProvider> provs = host.db().listGmProviders();
        if (provs.isEmpty()) {
            host.confirm(com.linyuan.app.core.TaskModelPickerText.noProviderTitle(),
                    com.linyuan.app.core.TaskModelPickerText.providerModelPickerBody(),
                    com.linyuan.app.core.TaskModelPickerText.acknowledgeButton(), false, null);
            return;
        }
        final List<ProviderPickerPlans.Choice> choices = new java.util.ArrayList<>();
        for (AppDatabase.GmProvider p : provs) {
            choices.add(new ProviderPickerPlans.Choice(
                    com.linyuan.app.core.ProviderChoiceText.name(p.name, p.id),
                    p.baseUrl, p.apiKey, p.modelList()));
        }
        ProviderPicker.pickArrays(pickerHost(), choices, com.linyuan.app.core.TaskModelPickerText.providerPickerTitle(),
                modelOut, baseOut, keyOut, onDone,
                com.linyuan.app.core.TaskModelPickerText.providerMissingModels());
    }

    /**
     * 子智能体编辑弹窗的「服务商 / 模型」：清单来自**子智能体服务商**（原「助手服务商」，
     * 2026-10-20 更名）。这套是给子智能体专用的：主助手建子智能体时从这里挑。
     * 主助手自己用哪个大模型**不走这里** —— 加号面板那个按钮调的是 `showProviderModelPicker`
     * （设置页的全局服务商，用户 2026-10-20 定；此前"助手独立一套"是更早一轮的要求，已反转）。
     */
    void showAsstProviderModelPicker(final String[] modelOut, final String[] baseOut,
                                     final String[] keyOut, final Runnable onDone) {
        List<AsstProviderStore.Prov> provs = AsstProviderStore.list(host.activity());
        if (provs.isEmpty() && baseOut[0] != null && !baseOut[0].trim().isEmpty()) {
            AsstProviderStore.Prov seed = new AsstProviderStore.Prov();
            seed.name = com.linyuan.app.core.ProviderChoiceText.defaultCurrent();
            seed.baseUrl = baseOut[0].trim();
            seed.apiKey = keyOut[0] == null ? "" : keyOut[0];
            seed.models = modelOut[0] == null ? "" : modelOut[0];
            AsstProviderStore.save(host.activity(), seed);
            provs = AsstProviderStore.list(host.activity());
        }
        if (provs.isEmpty()) {
            host.confirm(com.linyuan.app.core.TaskModelPickerText.subagentNotConfiguredTitle(),
                    com.linyuan.app.core.TaskModelPickerText.subagentNotConfiguredBody(),
                    com.linyuan.app.core.TaskModelPickerText.acknowledgeButton(), false, null);
            return;
        }
        final List<ProviderPickerPlans.Choice> choices = new java.util.ArrayList<>();
        for (AsstProviderStore.Prov p : provs) {
            String name = p.name == null || p.name.isEmpty()
                    ? com.linyuan.app.core.ProviderChoiceText.genericName() : p.name;
            choices.add(new ProviderPickerPlans.Choice(name, p.baseUrl, p.apiKey, p.modelList()));
        }
        ProviderPicker.pickArrays(pickerHost(), choices,
                com.linyuan.app.core.TaskModelPickerText.subagentProviderPickerTitle(),
                modelOut, baseOut, keyOut, onDone,
                com.linyuan.app.core.TaskModelPickerText.subagentMissingModels());
    }
}