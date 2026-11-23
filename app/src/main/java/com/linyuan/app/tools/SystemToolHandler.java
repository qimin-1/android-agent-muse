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
            return err(SystemToolText.unknownTool());
        } catch (Exception e) {
            return err(SystemToolText.toolFailed(e.getMessage()));
        }
    }

    private static String deviceStatus(Host host) throws Exception {
        Context ctx = host.context();
        String now = new SimpleDateFormat(SystemToolText.clockPattern(), Locale.CHINA).format(new Date());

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
                .put("battery_percent", level < 0 ? SystemToolText.batteryUnknown() : String.valueOf(level) + "%")
                .put("charging", charging)
                .put("network", networkLabel(wifi, cellular, other, validated))
                .toString();
    }

    private static String flashlight(Host host, JSONObject args) throws Exception {
        boolean on = args.optBoolean("on", false);
        if (!host.hasPermission(Manifest.permission.CAMERA)) {
            return err(SystemToolText.torchPermission());
        }
        try {
            android.hardware.camera2.CameraManager cm = (android.hardware.camera2.CameraManager)
                    host.context().getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) return err(SystemToolText.torchUnsupported());
            String[] ids = cm.getCameraIdList();
            if (ids.length == 0) return err(SystemToolText.torchUnsupported());
            cm.setTorchMode(ids[0], on);
            return ok(on ? SystemToolText.torchOn() : SystemToolText.torchOff());
        } catch (Exception e) {
            return err(SystemToolText.torchFailed(e.getMessage()));
        }
    }

    private static String openApp(Host host, JSONObject args) throws Exception {
        String app = args.optString("app", "").trim();
        if (app.isEmpty()) return err(SystemToolText.appEmpty());
        return host.openApp(app);
    }

    private static String makeCall(Host host, JSONObject args) {
        String phone = args.optString("phone", "").trim();
        String contact = args.optString("name", "").trim();
        if (phone.isEmpty() && !contact.isEmpty()) {
            if (!host.hasPermission(Manifest.permission.READ_CONTACTS)) {
                return err(SystemToolText.contactsPermission());
            }
            String found = host.lookupContact(contact);
            if (found == null) return err(SystemToolText.contactNotFound(contact));
            phone = found;
        } else if (phone.isEmpty()) {
            return err(SystemToolText.callTargetRequired());
        }
        String number = sanitizePhone(phone);
        if (number.isEmpty()) return err(SystemToolText.badNumber());
        final String target = number;
        host.runOnUi(() -> host.placeCall(target));
        return ok(SystemToolText.dialing(number));
    }

    /** 原始电量按 scale 折算成百分比；取不到返回 -1。 */
    static int batteryPercent(int raw, int scale) {
        if (raw < 0 || scale <= 0) return -1;
        return raw * 100 / scale;
    }

    /** 已连接但系统尚未完成校验时补一句说明，避免模型误判为断网。 */
    static String networkLabel(boolean wifi, boolean cellular, boolean other, boolean validated) {
        String network = SystemToolText.networkNone();
        if (wifi) network = SystemToolText.networkWifi();
        else if (cellular) network = SystemToolText.networkCellular();
        else if (other) network = SystemToolText.networkOther();
        if (!SystemToolText.networkNone().equals(network) && !validated) {
            network += SystemToolText.networkUnvalidatedSuffix();
        }
        return network;
    }

    static String sanitizePhone(String phone) {
        return phone == null ? "" : phone.replaceAll("[^0-9+]", "");
    }

    private static String ok(String msg) { return ToolJson.ok(msg); }

    private static String err(String msg) { return ToolJson.err(msg); }
}