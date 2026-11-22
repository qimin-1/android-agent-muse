package com.linyuan.app.tools;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.BatteryManager;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 设备状态、手电筒、打开应用、打电话四个系统工具。 */
public final class SystemToolHandler {

    public interface Host {
        Context context();

        boolean hasPermission(String permission);

        String openApp(String app) throws Exception;

        String lookupContact(String name);

        void runOnUi(Runnable r);

        void placeCall(String number);
    }

    private SystemToolHandler() { }

    public static String handle(Host host, String name, JSONObject args) throws Exception {
        try {
            if ("get_device_status".equals(name)) return deviceStatus(host);
            if ("flashlight".equals(name)) return flashlight(host, args);
            if ("open_app".equals(name)) return openApp(host, args);
            if ("make_call".equals(name)) return makeCall(host, args);
            return err("未知系统工具");
        } catch (Exception e) {
            return err(e.getMessage() == null ? "系统工具失败" : e.getMessage());
        }
    }

    private static String deviceStatus(Host host) throws Exception {
        Context ctx = host.context();
        String now = new SimpleDateFormat("yyyy年M月d日 HH:mm:ss EEEE", Locale.CHINA).format(new Date());

        Intent battery = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level = -1, status = -1;
        if (battery != null) {
            level = batteryPercent(battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
                    battery.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
            status = battery.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        }
        boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                || status == BatteryManager.BATTERY_STATUS_FULL;

        boolean wifi = false, cellular = false, other = false, validated = false;
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                Network[] all = cm.getAllNetworks();
                if (all != null) {
                    for (Network n : all) {
                        NetworkCapabilities caps = cm.getNetworkCapabilities(n);
                        if (caps == null) continue;
                        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) continue;
                        if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) validated = true;
                        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) wifi = true;
                        else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) cellular = true;
                        else other = true;
                    }
                }
            }
        } catch (Exception ignored) { }
        return new JSONObject()
                .put("time", now)
                .put("battery_percent", level < 0 ? "未知" : String.valueOf(level) + "%")
                .put("charging", charging)
                .put("network", networkLabel(wifi, cellular, other, validated))
                .toString();
    }

    private static String flashlight(Host host, JSONObject args) throws Exception {
        boolean on = args.optBoolean("on", false);
        if (!host.hasPermission(Manifest.permission.CAMERA)) {
            return err("手电筒需要相机权限，请先在设置里授予（设置→应用→lin渊→权限→相机）");
        }
        try {
            android.hardware.camera2.CameraManager cm = (android.hardware.camera2.CameraManager)
                    host.context().getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) return err("设备不支持手电筒");
            String[] ids = cm.getCameraIdList();
            if (ids.length == 0) return err("设备不支持手电筒");
            cm.setTorchMode(ids[0], on);
            return ok(on ? "手电筒已打开" : "手电筒已关闭");
        } catch (Exception e) {
            return err("手电筒操作失败：" + e.getMessage());
        }
    }

    private static String openApp(Host host, JSONObject args) throws Exception {
        String app = args.optString("app", "").trim();
        if (app.isEmpty()) return err("app 不能为空");
        return host.openApp(app);
    }

    private static String makeCall(Host host, JSONObject args) {
        String phone = args.optString("phone", "").trim();
        String contact = args.optString("name", "").trim();
        if (phone.isEmpty() && !contact.isEmpty()) {
            if (!host.hasPermission(Manifest.permission.READ_CONTACTS)) {
                return err("查通讯录需要通讯录权限，请先在设置里授予");
            }
            String found = host.lookupContact(contact);
            if (found == null) return err("通讯录里没找到「" + contact + "」，可以直接给号码再试");
            phone = found;
        } else if (phone.isEmpty()) {
            return err("需要 phone（号码）或 name（通讯录联系人）");
        }
        String number = sanitizePhone(phone);
        if (number.isEmpty()) return err("号码格式不对");
        final String target = number;
        host.runOnUi(() -> host.placeCall(target));
        return ok("已打开拨号，正在呼叫 " + number);
    }

    /** 原始电量按 scale 折算成百分比；取不到返回 -1。 */
    static int batteryPercent(int raw, int scale) {
        if (raw < 0 || scale <= 0) return -1;
        return raw * 100 / scale;
    }

    /** 已连接但系统尚未完成校验时补一句说明，避免模型误判为断网。 */
    static String networkLabel(boolean wifi, boolean cellular, boolean other, boolean validated) {
        String network = "无网络";
        if (wifi) network = "WiFi";
        else if (cellular) network = "移动数据";
        else if (other) network = "其他网络";
        if (!"无网络".equals(network) && !validated) {
            network += "（已连接，系统尚未完成连通性校验；可正常发起请求）";
        }
        return network;
    }

    static String sanitizePhone(String phone) {
        return phone == null ? "" : phone.replaceAll("[^0-9+]", "");
    }

    private static String ok(String msg) { return ToolJson.ok(msg); }

    private static String err(String msg) { return ToolJson.err(msg); }
}