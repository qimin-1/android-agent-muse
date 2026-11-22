package com.linyuan.app.tools;

import com.linyuan.app.data.AppDatabase;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * tap_script 的数据类操作：describe / record_tap / list / run / delete。
 * start_recording / stop_recording 仍由界面层管，因为录制层本身是悬浮窗。
 */
public final class TapScriptToolHandler {

    public interface Host {
        AppDatabase db();

        boolean accessibilityEnabled();

        boolean tap(float xPercent, float yPercent);

        String foregroundPackage();

        String screenTextSnapshot();

        String appLabel(String pkg);

        boolean recording();

        /** 弹出阻断式确认框，返回用户是否点了确认。 */
        boolean confirmDelete(String title, String message);
    }

    public static boolean handles(String action) {
        switch (action) {
            case "describe":
            case "record_tap":
            case "list":
            case "run":
            case "delete":
                return true;
            default:
                return false;
        }
    }

    public static String handle(Host host, JSONObject args) throws Exception {
        String action = args.optString("action", "").trim();
        switch (action) {
            case "describe":
                return describe(host, args);
            case "record_tap":
                return recordTap(host, args);
            case "list":
                return list(host, args);
            case "run":
                return run(host, args);
            case "delete":
                return delete(host, args);
            default:
                return err("未知 action：" + action);
        }
    }

    private static String describe(Host host, JSONObject args) throws Exception {
        AppDatabase db = host.db();
        long id = (long) args.optDouble("id", -1);
        String label = args.optString("label", "").trim();
        String desc = args.optString("description", "").trim();
        if (id <= 0) {
            List<AppDatabase.TapScript> recent = db.listTapScripts(null, 1);
            if (recent.isEmpty()) return err("还没有录过任何点位");
            id = recent.get(0).id;
        }
        AppDatabase.TapScript t = db.getTapScript(id);
        if (t == null) return err("找不到 id=" + id + " 的点位");
        db.updateTapScript(id, label.isEmpty() ? null : label, desc.isEmpty() ? null : desc);
        return ok("已更新点位 " + id + "："
                + (label.isEmpty() ? "" : "名字=" + label + " ")
                + (desc.isEmpty() ? "" : "说明=" + desc));
    }

    private static String recordTap(Host host, JSONObject args) throws Exception {
        AppDatabase db = host.db();
        double x = args.optDouble("x", -1), y = args.optDouble("y", -1);
        if (x < 0 || y < 0 || x > 100 || y > 100) return err("x/y 要在 0-100 之间");
        String pkg = args.optString("package", "").trim();
        if (pkg.isEmpty()) pkg = host.foregroundPackage();
        String label = args.optString("label", "").trim();
        long id = db.insertTapScript(label.isEmpty() ? "点位" : label, pkg, null,
                host.screenTextSnapshot(), x, y, 0, null, args.optString("description", "").trim());
        if (id < 0) return err("保存点位失败");
        return ok("已记下点位 " + id + "（" + Math.round(x) + "%," + Math.round(y) + "%，" + pkg + "）");
    }

    private static String list(Host host, JSONObject args) throws Exception {
        String pkg = args.optString("package", "").trim();
        List<AppDatabase.TapScript> list = host.db().listTapScripts(pkg.isEmpty() ? null : pkg, 60);
        if (list.isEmpty()) {
            return ok(pkg.isEmpty()
                    ? "还没有录过任何点击点位。可以让用户说「进入录制模式」，你调 start_recording。"
                    : "这个应用（" + pkg + "）下还没有录过点位。"
                            + "注意：录制时若没拿到前台包名（比如刚开录制就点），点位会存在**无包名**下，"
                            + "不带 package 再 list 一次能看到。");
        }
        JSONArray arr = new JSONArray();
        for (AppDatabase.TapScript t : list) {
            arr.put(new JSONObject()
                    .put("id", t.id)
                    .put("label", t.label == null ? "" : t.label)
                    .put("package", t.packageName == null ? "" : t.packageName)
                    .put("x", Math.round(t.xPercent))
                    .put("y", Math.round(t.yPercent))
                    .put("step", t.stepIndex)
                    .put("flow", t.flowName == null ? "" : t.flowName)
                    .put("description", t.description == null ? "" : t.description)
                    .put("used", t.usedCount));
        }
        return new JSONObject().put("points", arr)
                .put("note", "x/y 是屏幕百分比坐标。要执行某条用 run（可只给 id，或给 flow 按顺序全走）。"
                        + "package 是录制时的前台应用；为空表示当时没取到（点位仍可用，只是不能按应用筛）。"
                        + "点位只在录制时那个界面/那个应用里可靠，换页面后点了没反应就用 read_screen 看真实状态。").toString();
    }

    private static String run(Host host, JSONObject args) throws Exception {
        if (!host.accessibilityEnabled()) {
            return err("无障碍服务当前没开启，点位点击没法执行。"
                    + "请让用户到 系统设置 → 无障碍 → 已下载的服务 → lin渊无障碍控制 打开开关"
                    + "（有些系统在 App 更新/被清理后台后会自己把开关关掉，需要重新打开一次）。"
                    + "开好了再让我点。");
        }
        AppDatabase db = host.db();
        String flow = args.optString("flow", "").trim();
        long id = (long) args.optDouble("id", -1);
        if (!flow.isEmpty()) {
            List<AppDatabase.TapScript> steps = db.listTapScriptsByFlow(flow);
            if (steps.isEmpty()) return err("没有叫「" + flow + "」的流程");
            JSONArray done = new JSONArray();
            for (AppDatabase.TapScript t : steps) {
                boolean tapped = host.tap((float) t.xPercent, (float) t.yPercent);
                if (!tapped) {
                    return new JSONObject().put("ok", false)
                            .put("done", done)
                            .put("error", "第 " + (t.stepIndex + 1) + " 步（" + t.label + "）点击失败，已停住。"
                                    + "当前界面可能不是录制时那个页面，先用 read_screen 看一下再决定。").toString();
                }
                db.touchTapScript(t.id);
                done.put(t.label);
                Thread.sleep(900);
            }
            return new JSONObject().put("ok", true).put("clicked", done)
                    .put("note", "已按顺序点完 " + done.length() + " 步。每步之间停了约 0.9 秒等页面响应；"
                            + "点完用 read_screen 或 take_screenshot 确认结果。").toString();
        }
        if (id <= 0) return err("要给 id 或 flow");
        AppDatabase.TapScript t = db.getTapScript(id);
        if (t == null) return err("找不到 id=" + id + " 的点位");
        boolean tapped = host.tap((float) t.xPercent, (float) t.yPercent);
        if (!tapped) return err("点击失败（无障碍服务可能没开）");
        db.touchTapScript(id);
        return ok("已点击「" + t.label + "」（" + Math.round(t.xPercent) + "%," + Math.round(t.yPercent) + "%）"
                + "。要我确认结果的话，用 read_screen 看当前屏幕。");
    }

    private static String delete(Host host, JSONObject args) throws Exception {
        if (host.recording()) {
            return err("现在正在录制中，删点位会跟屏幕上的录制层打架（确认框会被挡住点不到）。"
                    + "请让用户先点「完成录制」或说一声结束录制，然后再删。");
        }
        AppDatabase db = host.db();
        String flow = args.optString("flow", "").trim();
        List<AppDatabase.TapScript> targets = new ArrayList<>();
        String targetError = collectDeleteTargets(db, args, flow, targets);
        if (targetError != null) return err(targetError);

        boolean confirmed = host.confirmDelete("删除已保存的点击点位？", buildDeletePreview(host, flow, targets));
        if (!confirmed) {
            return err("用户没有点确认（取消或没回应），**一个点位都没删**。"
                    + "不要跟用户说删好了；他要是还想删，你再说一次我来弹框。");
        }
        int removed = applyDelete(db, flow, targets);
        return ok("用户点了确认，已删除 " + removed + " 个点位。");
    }

    /** 收集要删的点位：给了 flow 就整条流程，否则按 ids/id；返回 null 表示成功，否则是给模型的错误文案。 */
    private static String collectDeleteTargets(AppDatabase db, JSONObject args, String flow,
                                               List<AppDatabase.TapScript> targets) {
        if (!flow.isEmpty()) {
            targets.addAll(db.listTapScriptsByFlow(flow));
            if (targets.isEmpty()) return "没有叫「" + flow + "」的流程";
        } else {
            LinkedHashSet<Long> want = new LinkedHashSet<>();
            JSONArray idsArr = args.optJSONArray("ids");
            if (idsArr != null) {
                for (int i = 0; i < idsArr.length(); i++) {
                    long v = (long) idsArr.optDouble(i, -1);
                    if (v > 0) want.add(v);
                }
            }
            long single = (long) args.optDouble("id", -1);
            if (single > 0) want.add(single);
            if (want.isEmpty()) return "要给 id、ids 或 flow";
            for (Long tid : want) {
                AppDatabase.TapScript t = db.getTapScript(tid);
                if (t != null) targets.add(t);
            }
            if (targets.isEmpty()) return "这些点位都不存在了（可能之前已经删过）";
        }
        return null;
    }

    /** 确认框正文：前 10 个点位带应用名，超出补「… 等共 N 个」，末尾一句不可恢复。 */
    private static String buildDeletePreview(Host host, String flow, List<AppDatabase.TapScript> targets) {
        StringBuilder sb = new StringBuilder("将删除");
        sb.append(flow.isEmpty() ? (targets.size() + " 个点位")
                : ("整条流程的 " + targets.size() + " 个点位"));
        sb.append("：\n");
        int showN = Math.min(targets.size(), 10);
        for (int i = 0; i < showN; i++) {
            AppDatabase.TapScript t = targets.get(i);
            sb.append("· ");
            sb.append(t.label == null || t.label.isEmpty() ? ("点位 " + t.id) : t.label);
            if (t.packageName != null && !t.packageName.isEmpty()) {
                sb.append("（").append(host.appLabel(t.packageName)).append("）");
            }
            sb.append("\n");
        }
        if (targets.size() > showN) sb.append("… 等共 ").append(targets.size()).append(" 个\n");
        sb.append("\n删除后无法恢复。");
        return sb.toString();
    }

    /** 真正执行删除并记一条日志，返回删除条数。 */
    private static int applyDelete(AppDatabase db, String flow, List<AppDatabase.TapScript> targets) {
        int removed = 0;
        if (!flow.isEmpty()) {
            db.deleteTapScriptFlow(flow);
            removed = targets.size();
        } else {
            for (AppDatabase.TapScript t : targets) {
                db.deleteTapScript(t.id);
                removed++;
            }
        }
        android.util.Log.i("VC_TAPSCRIPT", "用户确认后删除 " + removed + " 个点位"
                + (flow.isEmpty() ? "" : "（流程 " + flow + "）"));
        return removed;
    }

    private static String ok(String msg) { return ToolJson.ok(msg); }

    private static String err(String msg) { return ToolJson.err(msg); }
}
