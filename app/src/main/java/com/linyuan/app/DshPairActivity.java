package com.linyuan.app;

import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.dsh.DshClient;
import com.linyuan.app.dsh.DshPairing;
import com.linyuan.app.dsh.DshPairUiText;
import com.linyuan.app.dsh.DshStore;
import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.TextureView;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

/** 扫电脑设置页的二维码，领取一次性配对令牌。只接受 https 的 dsh1:// 载荷。 */
public class DshPairActivity extends Activity {

    private static final int REQ_CAMERA = 8801;
    private static final int REQ_NOTIFY = 8802;

    private TextureView textureView;
    private ScanOverlay overlay;
    private TextView statusView;
    private FrameLayout root;
    private DshQrCamera qrCamera;

    private volatile boolean scanning = true;
    /** 正在尝试的那串二维码内容（失败后要拿它去挡自动重试）。 */
    private volatile String pendingText = "";
    /** 刚刚失败过的那串内容：同一个码不再自动重试，得用户点「重试」才放行。 */
    private volatile String lastFailedPayload = "";
    private volatile long lastBadToastAt = 0;
    private boolean claiming;
    private boolean pendingFinish;
    private DshPairing.Payload pendingPayload;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        buildUi();

        // 调试/自动化入口：整串 dsh1://...；真机扫码走 camera。
        String payload = getIntent() == null ? null : getIntent().getStringExtra("dsh_pair_payload");
        if (payload != null && !payload.trim().isEmpty()) {
            onQrText(payload.trim());
            return;
        }
        String testImage = getIntent() == null ? null : getIntent().getStringExtra("dsh_test_image");
        if (testImage != null) {
            camera().decodeImageFile(testImage);
            return;
        }
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
        } else {
            startCamera();
        }
    }

    /** 相机管线的懒加载入口：扫码、测试图片解码共用同一套滤镜与提示语。 */
    private DshQrCamera camera() {
        if (qrCamera == null) {
            qrCamera = new DshQrCamera(this, textureView, new DshQrCamera.Host() {
                @Override
                public boolean shouldDecode() {
                    return scanning && !claiming;
                }

                @Override
                public void onDecoded() {
                    scanning = false;
                }

                @Override
                public void onQrText(String text) {
                    runOnUiThread(() -> DshPairActivity.this.onQrText(text));
                }

                @Override
                public void onFail(String message) {
                    runOnUiThread(() -> fail(message));
                }
            });
        }
        return qrCamera;
    }

    private void buildUi() {
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        textureView = new TextureView(this);
        root.addView(textureView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        overlay = new ScanOverlay(this);
        root.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        root.addView(buildTopBar(), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(buildBottomBar(), new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM));

        setContentView(root);
    }

    /** 顶栏：返回「←」+ 标题 + 右侧「手动输入」。 */
    private LinearLayout buildTopBar() {
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(12), dp(34), dp(12), dp(8));
        TextView back = new TextView(this);
        back.setText("←");
        back.setTextColor(Color.WHITE);
        back.setTextSize(26);
        back.setPadding(dp(10), 0, dp(14), dp(4));
        back.setOnClickListener(v -> finish());
        top.addView(back);
        TextView title = new TextView(this);
        title.setText(DshPairUiText.titleScan());
        title.setTextColor(Color.WHITE);
        title.setTextSize(17);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        top.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView manual = new TextView(this);
        manual.setText(DshPairUiText.manualInput());
        manual.setTextColor(Color.parseColor("#6AA4FF"));
        manual.setTextSize(13);
        manual.setPadding(dp(12), dp(8), dp(6), dp(8));
        manual.setOnClickListener(v -> showManualInput());
        top.addView(manual);
        return top;
    }

    /** 底栏：状态行（statusView）+ 两行操作提示。 */
    private LinearLayout buildBottomBar() {
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setGravity(Gravity.CENTER_HORIZONTAL);
        bottom.setPadding(dp(24), dp(12), dp(24), dp(40));
        statusView = new TextView(this);
        statusView.setText(DshPairUiText.statusAlignQr());
        statusView.setTextColor(Color.WHITE);
        statusView.setTextSize(14);
        statusView.setGravity(Gravity.CENTER);
        bottom.addView(statusView);
        TextView hint = new TextView(this);
        hint.setText(DshPairUiText.hintScan());
        hint.setTextColor(Color.parseColor("#B9C3D4"));
        hint.setTextSize(11.5f);
        hint.setGravity(Gravity.CENTER);
        hint.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = dp(8);
        bottom.addView(hint, hlp);
        return bottom;
    }

    private void startCamera() {
        camera().start();
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // 清单声明了 configChanges，旋转不会重建 Activity；尺寸变化回调之外再补一次，
        // 保证屏幕方向一变预览矩阵立刻跟上（2026-10-20）。
        if (textureView != null) {
            textureView.post(() -> {
                if (qrCamera != null) {
                    qrCamera.configureTransform();
                }
            });
        }
    }

    private void onQrText(String text) {
        if (claiming) {
            return;
        }
        final String raw = text == null ? "" : text;
        // 同一个码已经失败过就别再自动重试：摄像头一直对着它，等于每 220ms 发一次请求，
        // 服务端配对接口按 IP 限速 10 次/分，几下就撞上（用户 2026-10-21 反馈的现象）。
        if (!raw.isEmpty() && raw.equals(lastFailedPayload)) {
            return;
        }
        // 用 App 扫了「CA 证书」那个码：它是证书下载地址，不是配对码。
        // 以前会被当成裸配对码发出去，换来一句「二维码已过期或已被使用」（用户 2026-10-21 反馈）。
        // App 自己装不了系统证书，所以这里只负责用浏览器把地址打开。
        if (DshPairing.isCaDownloadUrl(raw)) {
            scanning = false;
            lastFailedPayload = raw;
            setStatus(DshPairUiText.certDownloadStatus());
            new AlertDialog.Builder(this)
                    .setTitle(DshPairUiText.certDownloadTitle())
                    .setMessage(DshPairUiText.certDownloadMessage())
                    .setPositiveButton(DshPairUiText.openInBrowser(), (d, w) -> {
                        try {
                            startActivity(new android.content.Intent(
                                    android.content.Intent.ACTION_VIEW, android.net.Uri.parse(raw)));
                        } catch (Throwable t) {
                            toast(DshPairUiText.noBrowserApp());
                        }
                        scanning = true;
                    })
                    .setNegativeButton(DshPairUiText.continueScan(), (d, w) -> {
                        lastFailedPayload = "";
                        scanning = true;
                        setStatus(DshPairUiText.statusAlignQr());
                    })
                    .setCancelable(true)
                    .setOnDismissListener(d -> {
                        scanning = true;
                    })
                    .show();
            return;
        }
        DshPairing.Payload p = DshPairing.parse(raw);
        if (p == null) {
            // 认不出来的码不发请求，可以继续扫；但别每 220ms 弹一次提示
            long now = System.currentTimeMillis();
            if (now - lastBadToastAt > 2000) {
                lastBadToastAt = now;
                toast(DshPairUiText.notPairingQr());
            }
            return;
        }
        pendingText = raw;
        startClaim(p);
    }

    private void startClaim(DshPairing.Payload p) {
        claiming = true;
        pendingPayload = p;
        scanning = false;
        setStatus(DshPairUiText.waitingAllow());
        try {
            android.os.Vibrator v = (android.os.Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (v != null) {
                v.vibrate(40);
            }
        } catch (Throwable ignored) {
            /* 没有振动马达时忽略 */
        }
        DshPairing.claim(this, p, (ok, error, result) -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            if (!ok) {
                // 弹窗期间不再扫：以前这里立刻把 scanning 打开，摄像头还对着那个码就会
                // 220ms 后再发一次请求，形成死循环（并撞上频率限制）。要重试得点弹窗按钮。
                claiming = false;
                scanning = false;
                lastFailedPayload = pendingText;
                setStatus(DshPairUiText.pairFailedStatus());
                new AlertDialog.Builder(this)
                        .setTitle(DshPairUiText.pairFailedTitle())
                        .setMessage(error == null ? DshPairUiText.unknownError() : error)
                        .setPositiveButton(DshPairUiText.retry(), (d, w) -> {
                            lastFailedPayload = "";
                            claiming = false;
                            scanning = true;
                            setStatus(DshPairUiText.statusAlignQr());
                        })
                        .setNegativeButton(DshPairUiText.manualInput(), (d, w) -> showManualInput())
                        .setCancelable(true)
                        .setOnDismissListener(d -> {
                            claiming = false;
                            scanning = true;
                        })
                        .show();
                return;
            }
            finishPairSuccess(p, result);
        });
    }

    private void finishPairSuccess(DshPairing.Payload p, JSONObject result) {
        String base = result.optString("baseUrl", p.baseUrl);
        String deviceId = result.optString("deviceId");
        String token = result.optString("deviceToken");
        String deviceName = result.optString("deviceName", DshStore.deviceName(this));
        String serverName = "";
        JSONObject server = result.optJSONObject("server");
        if (server != null) {
            serverName = server.optString("name", "");
        }
        if (serverName.isEmpty()) {
            serverName = p.serverName == null ? "" : p.serverName;
        }
        DshStore.savePairing(this, base, deviceId, token, serverName, deviceName);
        pendingFinish = true;
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFY);
        } else {
            completeAndFinish(base, serverName);
        }
    }

    private void completeAndFinish(String base, String serverName) {
        DshClient c = DshClient.peek();
        if (c != null) {
            c.reconnectNow();
        }
        DshCompanionService.start(this);
        toast(DshPairUiText.connected(serverName));
        setResult(RESULT_OK);
        finish();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == REQ_CAMERA) {
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
                startCamera();
            } else {
                fail(DshPairUiText.noCameraPermissionManual());
            }
            return;
        }
        if (requestCode == REQ_NOTIFY) {
            if (pendingFinish && pendingPayload != null) {
                completeAndFinish(DshStore.baseUrl(this), DshStore.serverName(this));
            }
        }
    }

    private void showManualInput() {
        EditText et = new EditText(this);
        et.setHint(DshPairUiText.manualHint());
        et.setTextSize(13);
        et.setSingleLine(false);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        et.setPadding(dp(18), dp(12), dp(18), dp(12));
        new AlertDialog.Builder(this)
                .setTitle(DshPairUiText.manualTitle())
                .setView(et)
                .setPositiveButton(DshPairUiText.connectAction(), (d, w) -> {
                    DshPairing.Payload p = DshPairing.parse(et.getText().toString());
                    if (p == null) {
                        toast(DshPairUiText.badManualFormat());
                        return;
                    }
                    startClaim(p);
                })
                .setNegativeButton(CommonLabels.cancel(), null)
                .show();
    }

    private void setStatus(String text) {
        if (statusView != null) {
            statusView.setText(text);
        }
    }

    private void fail(String message) {
        setStatus(message);
        toast(message);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (qrCamera != null) {
            qrCamera.close();
        }
    }

    @Override
    protected void onDestroy() {
        if (qrCamera != null) {
            qrCamera.destroy();
        }
        super.onDestroy();
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}