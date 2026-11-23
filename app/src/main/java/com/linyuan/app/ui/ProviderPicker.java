package com.linyuan.app.ui;

import android.widget.EditText;

import com.linyuan.app.core.ProviderPickerPlans;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** 两步弹窗：先选服务商，再选模型。全局服务商、子智能体服务商、设置页输入框共用这套流程。 */
public final class ProviderPicker {

    public interface Host {
        void listPicker(String title, String[] items, String[] subs, int currentIndex, IntConsumer onPick);
        void confirm(String title, String message, String positiveText, Runnable onConfirmed);
        void toast(String text);
    }

    /** 结果写回三个数组：选完模型立刻回调。 */
    public static void pickArrays(Host host, List<ProviderPickerPlans.Choice> choices,
                                  String providerTitle, String[] modelOut, String[] baseOut,
                                  String[] keyOut, Runnable onDone, String emptyModelTip) {
        if (choices == null || choices.isEmpty()) return;
        List<String> names = new ArrayList<>();
        for (ProviderPickerPlans.Choice c : choices) names.add(c.name);
        List<String> bases = ProviderPickerPlans.baseUrls(choices);
        String[] subs = ProviderPickerPlans.providerSubs(bases, ProviderPickerPlans.modelCounts(choices));
        int cur = ProviderPickerPlans.indexOfBase(bases, baseOut[0]);
        host.listPicker(providerTitle, names.toArray(new String[0]), subs, Math.max(0, cur),
                which -> {
                    ProviderPickerPlans.Choice c = choices.get(which);
                    if (c.models.isEmpty()) {
                        host.toast(emptyModelTip);
                        return;
                    }
                    List<String> models = c.models;
                    int selected = models.indexOf(modelOut[0]);
                    host.listPicker(com.linyuan.app.core.TaskModelPickerText.modelPickerTitle(c.name),
                            models.toArray(new String[0]), new String[models.size()],
                            Math.max(0, selected), mi -> {
                                modelOut[0] = models.get(mi);
                                baseOut[0] = c.baseUrl;
                                keyOut[0] = c.apiKey;
                                onDone.run();
                            });
                });
    }

    /** 结果写进输入框；baseEt/keyEt 传 null 表示不改它们（例如只让用户挑模型）。 */
    public static void pickIntoFields(Host host, List<ProviderPickerPlans.Choice> choices,
                                      EditText baseEt, EditText keyEt, EditText modelEt,
                                      Consumer<String> keySink, String emptyModelTip) {
        if (choices == null || choices.isEmpty()) return;
        final Runnable[] showProviderStep = new Runnable[1];
        showProviderStep[0] = () -> {
            String[] names = new String[choices.size()];
            String[] subs = new String[choices.size()];
            for (int i = 0; i < choices.size(); i++) {
                ProviderPickerPlans.Choice c = choices.get(i);
                names[i] = "🏢 " + c.name;
                subs[i] = com.linyuan.app.core.ProviderChoiceText.plainSubtitle(c.baseUrl, c.models.size());
            }
            host.listPicker(com.linyuan.app.core.TaskModelPickerText.providerPickerTitle(), names, subs, -1, which -> {
                ProviderPickerPlans.Choice c = choices.get(which);
                if (baseEt != null) baseEt.setText(c.baseUrl);
                if (keyEt != null) keyEt.setText(c.apiKey);
                else if (keySink != null) keySink.accept(c.apiKey);

                ProviderPickerPlans.Menu menu = ProviderPickerPlans.modelMenu(c.models,
                        modelEt == null ? "" : modelEt.getText().toString().trim());
                if (menu == null) {
                    host.toast(emptyModelTip);
                    return;
                }
                host.listPicker(com.linyuan.app.core.TaskModelPickerText.modelPickerTitle(c.name), menu.items, menu.subs, menu.selected,
                        m -> {
                            if (m == 0) { showProviderStep[0].run(); return; }
                            if (modelEt != null) modelEt.setText(menu.items[m]);
                            host.toast(com.linyuan.app.core.TaskModelPickerText.filled(menu.items[m]));
                        });
            });
        };
        showProviderStep[0].run();
    }
}
