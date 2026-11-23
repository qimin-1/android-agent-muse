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
                return err(TapScriptText.unknownAction(action));
        }
    }

    private static String describe(Host host, JSONObject args) throws Exception {
        AppDatabase db = host.db();
        long id = (long) args.optDouble("id", -1);
        String label = args.optString("label", "").trim();
        String desc = args.optString("description", "").trim();
        if (id <= 0) {
            List<AppDatabase.TapScript> recent = db.listTapScripts(null, 1);
            if (recent.isEmpty()) return err(TapScriptText.noPointsYet());
            id = recent.get(0).id;
        }
        AppDatabase.TapScript t = db.getTapScript(id);
        if (t == null) return err(TapScriptText.pointNotFound(id));
        db.updateTapScript(id, label.isEmpty() ? null : label, desc.isEmpty() ? null : desc);
        return ok(TapScriptText.updated(id, label, desc));
    }

    private static String recordTap(Host host, JSONObject args) throws Exception {
        AppDatabase db = host.db();
        double x = args.optDouble("x", -1), y = args.optDouble("y", -1);
        if (x < 0 || y < 0 || x > 100 || y > 100) return err(TapScriptText.coordsOutOfRange());
        String pkg = args.optString("package", "").trim();
        if (pkg.isEmpty()) pkg = host.foregroundPackage();
        String label = args.optString("label", "").trim();
        long id = db.insertTapScript(label.isEmpty() ? TapScriptText.defaultPointLabel() : label, pkg, null,
                host.screenTextSnapshot(), x, y, 0, null, args.optString("description", "").trim());
        if (id < 0) return err(TapScriptText.savePointFailed());
        return ok(TapScriptText.pointRecorded(id, x, y, pkg));
    }

    private static String list(Host host, JSONObject args) throws Exception {
        String pkg = args.optString("package", "").trim();
        List<AppDatabase.TapScript> list = host.db().listTapScripts(pkg.isEmpty() ? null : pkg, 60);
        if (list.isEmpty()) {
            return ok(pkg.isEmpty()
                    ? TapScriptText.noPointsGlobal()
                    : TapScriptText.noPointsInApp(pkg));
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
                .put("note", TapScriptText.listNote()).toString();
    }

    private static String run(Host host, JSONObject args) throws Exception {
        if (!host.accessibilityEnabled()) {
            return err(TapScriptText.accessibilityOff());
        }
        AppDatabase db = host.db();
        String flow = args.optString("flow", "").trim();
        long id = (long) args.optDouble("id", -1);
        if (!flow.isEmpty()) {
            List<AppDatabase.TapScript> steps = db.listTapScriptsByFlow(flow);
            if (steps.isEmpty()) return err(TapScriptText.flowNotFound(flow));
            JSONArray done = new JSONArray();
            for (AppDatabase.TapScript t : steps) {
                boolean tapped = host.tap((float) t.xPercent, (float) t.yPercent);
                if (!tapped) {
                    return new JSONObject().put("ok", false)
                            .put("done", done)
                            .put("error", TapScriptText.stepFailed(t.stepIndex + 1, t.label)).toString();
                }
                db.touchTapScript(t.id);
                done.put(t.label);
                Thread.sleep(900);
            }
            return new JSONObject().put("ok", true).put("clicked", done)
                    .put("note", TapScriptText.flowNote(done.length())).toString();
        }
        if (id <= 0) return err(TapScriptText.needIdOrFlow());
        AppDatabase.TapScript t = db.getTapScript(id);
        if (t == null) return err(TapScriptText.pointNotFound(id));
        boolean tapped = host.tap((float) t.xPercent, (float) t.yPercent);
        if (!tapped) return err(TapScriptText.tapFailed());
        db.touchTapScript(id);
        return ok(TapScriptText.clickedPoint(t.label, t.xPercent, t.yPercent));
    }

    private static String delete(Host host, JSONObject args) throws Exception {
        if (host.recording()) {
            return err(TapScriptText.recordingDeleteBlocked());
        }
        AppDatabase db = host.db();
        String flow = args.optString("flow", "").trim();
        List<AppDatabase.TapScript> targets = new ArrayList<>();
        String targetError = collectDeleteTargets(db, args, flow, targets);
        if (targetError != null) return err(targetError);

        boolean confirmed = host.confirmDelete(TapScriptText.deleteConfirmTitle(), buildDeletePreview(host, flow, targets));
        if (!confirmed) {
            return err(TapScriptText.deleteNotConfirmed());
        }
        int removed = applyDelete(db, flow, targets);
        return ok(TapScriptText.deletedByUser(removed));
    }

    /** 收集要删的点位：给了 flow 就整条流程，否则按 ids/id；返回 null 表示成功，否则是给模型的错误文案。 */
    private static String collectDeleteTargets(AppDatabase db, JSONObject args, String flow,
                                               List<AppDatabase.TapScript> targets) {
        if (!flow.isEmpty()) {
            targets.addAll(db.listTapScriptsByFlow(flow));
            if (targets.isEmpty()) return TapScriptText.flowNotFound(flow);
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
            if (want.isEmpty()) return TapScriptText.needIdIdsOrFlow();
            for (Long tid : want) {
                AppDatabase.TapScript t = db.getTapScript(tid);
                if (t != null) targets.add(t);
            }
            if (targets.isEmpty()) return TapScriptText.pointsGone();
        }
        return null;
    }

    /** 确认框正文：前 10 个点位带应用名，超出补「… 等共 N 个」，末尾一句不可恢复。 */
    private static String buildDeletePreview(Host host, String flow, List<AppDatabase.TapScript> targets) {
        StringBuilder sb = new StringBuilder(TapScriptText.previewHead(flow, targets.size()));
        int showN = Math.min(targets.size(), 10);
        for (int i = 0; i < showN; i++) {
            AppDatabase.TapScript t = targets.get(i);
            sb.append(TapScriptText.previewItemLine(t.label, t.id));
            if (t.packageName != null && !t.packageName.isEmpty()) {
                sb.append(TapScriptText.previewAppSuffix(host.appLabel(t.packageName)));
            }
            sb.append("\n");
        }
        if (targets.size() > showN) sb.append(TapScriptText.previewMore(targets.size()));
        sb.append(TapScriptText.deleteIrreversible());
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
        android.util.Log.i("VC_TAPSCRIPT", TapScriptText.deleteLog(removed, flow));
        return removed;
    }

    private static String ok(String msg) { return ToolJson.ok(msg); }

    private static String err(String msg) { return ToolJson.err(msg); }
}
