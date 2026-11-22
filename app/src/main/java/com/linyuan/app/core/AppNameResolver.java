package com.linyuan.app.core;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 把用户/AI 说的应用名解析成包名；多个同名候选时不猜。纯 Java，便于单测。 */
public final class AppNameResolver {

    private AppNameResolver() { }

    public interface Host {
        /** 已安装的桌面应用，按 queryIntentActivities 顺序；每项 {label, package}。 */
        List<String[]> installedApps();
    }

    public static final class Result {
        public final String pkg;
        /** 匹配到多个应用时的候选说明（给模型看）；null = 不歧义。 */
        public final String ambiguous;

        Result(String pkg, String ambiguous) {
            this.pkg = pkg;
            this.ambiguous = ambiguous;
        }

        static Result ofPkg(String pkg) {
            return new Result(pkg, null);
        }
    }

    private static final String[][] COMMON_APPS = {
            {"微信", "com.tencent.mm"},
            {"qq", "com.tencent.mobileqq"},
            {"支付宝", "com.eg.android.AlipayGphone"},
            {"淘宝", "com.taobao.taobao"},
            {"京东", "com.jingdong.app.mall"},
            {"抖音", "com.ss.android.ugc.aweme"},
            {"哔哩哔哩", "tv.danmaku.bili"},
            {"b站", "tv.danmaku.bili"},
            {"微博", "com.sina.weibo"},
            {"快手", "com.smile.gifmaker"},
            {"小红书", "com.xingin.xhs"},
            {"地图", "com.autonavi.minimap"},
            {"高德", "com.autonavi.minimap"},
            {"打车", "com.sdu.didi.psnger"},
            {"滴滴", "com.sdu.didi.psnger"},
            {"网易云音乐", "com.netease.cloudmusic"},
            {"qq音乐", "com.tencent.qqmusic"},
            {"酷狗音乐", "com.kugou.android"},
            {"相机", "com.android.camera2"},
            {"图库", "com.android.gallery3d"},
            {"相册", "com.android.gallery3d"},
            {"计算器", "com.android.calculator2"},
            {"时钟", "com.android.deskclock"},
            {"日历", "com.android.calendar"},
    };

    /**
     * 2026-10-17 重写。旧版只有一句 {@code label.contains(app)}，谁先返回用谁 ——
     * 装了两个都含「拼多多」的 App（拼多多 / 拼多多商家版）时就会开错那个，
     * 而且没有任何提示。现在的顺序：
     * <ol>
     *   <li>COMMON_APPS 精确命中 → 直接用（老路径保留）；</li>
     *   <li>包名（含点号）→ 直接用；</li>
     *   <li>显示名**完全相等** → 唯一命中就用它（这是最准的一档）；</li>
     *   <li>显示名包含 → 收集**全部**候选：如果只有一个，用它；多个则返回 null
     *       并把候选清单放进 {@link Result#ambiguous}，由调用方如实告诉模型。</li>
     * </ol>
     */
    public static Result resolve(Host host, String app) {
        if (app == null) return new Result(null, null);

        for (String[] pair : COMMON_APPS) {
            if (pair[0].equalsIgnoreCase(app.trim())) {
                return Result.ofPkg(pair[1]);
            }
        }

        String lower = app.toLowerCase().trim();
        if (lower.matches("[a-z0-9._]+") && lower.contains(".")) {
            return Result.ofPkg(lower);
        }

        List<String[]> infos = host.installedApps();
        if (infos == null) return new Result(null, null);

        // 第一档：显示名完全相等（trim + 忽略大小写）
        for (String[] info : infos) {
            String label = info[0];
            if (label != null && label.trim().equalsIgnoreCase(app.trim())) {
                return Result.ofPkg(info[1]);
            }
        }

        // 第二档：显示名包含 —— 收全部候选，不猜
        Map<String, String> hits = new LinkedHashMap<>();
        for (String[] info : infos) {
            String label = info[0];
            if (label != null && label.contains(app)) {
                hits.put(info[1], label.trim());
            }
        }
        if (hits.size() == 1) {
            return Result.ofPkg(hits.keySet().iterator().next());
        }
        if (hits.size() > 1) {
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<String, String> e : hits.entrySet()) {
                if (sb.length() > 0) sb.append("、");
                sb.append("「").append(e.getValue()).append("」(").append(e.getKey()).append(")");
            }
            return new Result(null, sb.toString());
        }
        return new Result(null, null);
    }
}
