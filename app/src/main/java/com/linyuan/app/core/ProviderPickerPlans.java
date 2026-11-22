package com.linyuan.app.core;

import java.util.ArrayList;
import java.util.List;

/** 「先选服务商、再选模型」两步弹窗的纯数据装配：标题下的清单、当前选中项、带回退的模型清单。 */
public final class ProviderPickerPlans {

    private ProviderPickerPlans() {
    }

    public static String[] providerSubs(List<String> baseUrls, List<Integer> modelCounts) {
        int n = Math.min(baseUrls.size(), modelCounts.size());
        String[] subs = new String[n];
        for (int i = 0; i < n; i++) {
            String base = baseUrls.get(i) == null ? "" : baseUrls.get(i);
            int count = modelCounts.get(i) == null ? 0 : modelCounts.get(i);
            subs[i] = base + "　·　" + count + " 个模型";
        }
        return subs;
    }

    public static int indexOfBase(List<String> baseUrls, String current) {
        if (baseUrls == null || current == null || current.isEmpty()) return -1;
        for (int i = 0; i < baseUrls.size(); i++) {
            if (current.equals(baseUrls.get(i))) return i;
        }
        return -1;
    }

    /** 带「返回上一层」的模型清单；没有模型时返回 null（调用方 toast 提示）。 */
    public static Menu modelMenu(List<String> models, String current) {
        if (models == null || models.isEmpty()) return null;
        String[] items = new String[models.size() + 1];
        String[] subs = new String[models.size() + 1];
        items[0] = "← 返回上一层：重新选服务商";
        subs[0] = "";
        int selected = -1;
        String cur = current == null ? "" : current;
        for (int i = 0; i < models.size(); i++) {
            items[i + 1] = models.get(i);
            subs[i + 1] = "";
            if (models.get(i).equals(cur)) selected = i + 1;
        }
        return new Menu(items, subs, selected);
    }

    public static final class Menu {
        public final String[] items;
        public final String[] subs;
        public final int selected;

        Menu(String[] items, String[] subs, int selected) {
            this.items = items;
            this.subs = subs;
            this.selected = selected;
        }
    }

    /** 把「服务商名 + 地址 + 密钥 + 模型清单」压成弹窗要的并行数组。 */
    public static List<String> baseUrls(List<Choice> choices) {
        List<String> out = new ArrayList<>();
        for (Choice c : choices) out.add(c.baseUrl);
        return out;
    }

    public static List<Integer> modelCounts(List<Choice> choices) {
        List<Integer> out = new ArrayList<>();
        for (Choice c : choices) out.add(c.models == null ? 0 : c.models.size());
        return out;
    }

    public static final class Choice {
        public final String name;
        public final String baseUrl;
        public final String apiKey;
        public final List<String> models;

        public Choice(String name, String baseUrl, String apiKey, List<String> models) {
            this.name = name == null ? "" : name;
            this.baseUrl = baseUrl == null ? "" : baseUrl;
            this.apiKey = apiKey == null ? "" : apiKey;
            this.models = models == null ? new ArrayList<>() : models;
        }
    }
}
