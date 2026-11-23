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
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Vibrator;
import android.text.InputType;
import android.util.Size;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;

import org.json.JSONObject;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/** 扫电脑设置页的二维码，领取一次性配对令牌。只接受 https 的 dsh1:// 载荷。 */
public class DshPairActivity extends Activity {

    private static final int REQ_CAMERA = 8801;
    private static final int REQ_NOTIFY = 8802;

    private TextureView textureView;
    private ScanOverlay overlay;
    private TextView statusView;
    private FrameLayout root;

    private CameraManager cameraManager;
    private CameraDevice camera;
    private CameraCaptureSession session;
    private ImageReader reader;
    private HandlerThread bgThread;
    private Handler bgHandler;
    private String cameraId;
    private Size previewSize;
    private Size analyzeSize;
    private int sensorOrientation;

    private final MultiFormatReader zxing = new MultiFormatReader();
    private volatile boolean scanning = true;
    private volatile long lastDecodeAt = 0;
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

        zxing.setHints(new java.util.HashMap<DecodeHintType, Object>() {{
            put(DecodeHintType.POSSIBLE_FORMATS, EnumSet.of(BarcodeFormat.QR_CODE));
            put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        }});

        // 调试/自动化入口：整串 dsh1://...；真机扫码走 camera。
        String payload = getIntent() == null ? null : getIntent().getStringExtra("dsh_pair_payload");
        if (payload != null && !payload.trim().isEmpty()) {
            onQrText(payload.trim());
            return;
        }
        String testImage = getIntent() == null ? null : getIntent().getStringExtra("dsh_test_image");
        if (testImage != null) {
            decodeImageFile(testImage);
            return;
        }
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
        } else {
            startCamera();
        }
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
        if (textureView.isAvailable()) openCamera();
        else textureView.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) { openCamera(); }
            @Override public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) { configureTransform(); }
            @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture st) { return true; }
            @Override public void onSurfaceTextureUpdated(SurfaceTexture st) { }
        });
    }

    private void openCamera() {
        try {
            cameraManager = (CameraManager) getSystemService(CAMERA_SERVICE);
            if (cameraManager == null) { fail(DshPairUiText.cameraUnavailable()); return; }
            for (String id : cameraManager.getCameraIdList()) {
                CameraCharacteristics ch = cameraManager.getCameraCharacteristics(id);
                Integer facing = ch.get(CameraCharacteristics.LENS_FACING);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    cameraId = id;
                    sensorOrientation = ch.get(CameraCharacteristics.SENSOR_ORIENTATION) == null
                            ? 90 : ch.get(CameraCharacteristics.SENSOR_ORIENTATION);
                    StreamConfigurationMap map = ch.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
                    if (map != null) {
                        previewSize = choose(map.getOutputSizes(SurfaceTexture.class), 1280, 720);
                        analyzeSize = chooseAnalyze(map.getOutputSizes(android.graphics.ImageFormat.YUV_420_888));
                    }
                    break;
                }
            }
            if (cameraId == null) { fail(DshPairUiText.noBackCamera()); return; }
            if (previewSize == null) previewSize = new Size(1280, 720);
            if (analyzeSize == null) analyzeSize = new Size(640, 480);
            bgThread = new HandlerThread("dsh-qr-camera");
            bgThread.start();
            bgHandler = new Handler(bgThread.getLooper());
            reader = ImageReader.newInstance(analyzeSize.getWidth(), analyzeSize.getHeight(),
                    android.graphics.ImageFormat.YUV_420_888, 2);
            reader.setOnImageAvailableListener(r -> onImage(r.acquireLatestImage()), bgHandler);
            cameraManager.openCamera(cameraId, new CameraDevice.StateCallback() {
                @Override public void onOpened(CameraDevice c) {
                    camera = c;
                    if (textureView.isAvailable()) startPreview();
                }
                @Override public void onDisconnected(CameraDevice c) { c.close(); camera = null; }
                @Override public void onError(CameraDevice c, int error) {
                    c.close();
                    camera = null;
                    runOnUiThread(() -> fail(DshPairUiText.cameraOpenFailed(error)));
                }
            }, bgHandler);
        } catch (SecurityException se) {
            fail(DshPairUiText.noCameraPermission());
        } catch (Throwable t) {
            fail(DshPairUiText.cameraInitFailed(t.getMessage()));
        }
    }

    private static Size choose(Size[] sizes, int wantW, int wantH) {
        if (sizes == null || sizes.length == 0) return new Size(wantW, wantH);
        Size best = sizes[0];
        double want = Math.abs((double) wantW / wantH - 16.0 / 9.0);
        double bestScore = Double.MAX_VALUE;
        for (Size s : sizes) {
            double score = Math.abs((double) s.getWidth() / s.getHeight() - 16.0 / 9.0) + want * 0.5
                    + Math.abs(s.getWidth() - wantW) / (double) wantW;
            if (score < bestScore) { bestScore = score; best = s; }
        }
        return best;
    }

    private static Size chooseAnalyze(Size[] sizes) {
        if (sizes == null || sizes.length == 0) return null;
        for (int wantW : new int[]{1280, 960, 800, 640}) {
            for (Size s : sizes) {
                if (s.getWidth() == wantW && s.getHeight() >= wantW * 9 / 16 - 4
                        && s.getHeight() <= wantW * 9 / 16 + 4) return s;
            }
        }
        Size best = sizes[0];
        for (Size s : sizes) {
            if (s.getWidth() <= 1280 && s.getWidth() > best.getWidth()) best = s;
        }
        return best;
    }

    private void startPreview() {
        try {
            SurfaceTexture st = textureView.getSurfaceTexture();
            if (st == null || camera == null) return;
            st.setDefaultBufferSize(previewSize.getWidth(), previewSize.getHeight());
            Surface surface = new Surface(st);
            List<Surface> surfaces = new ArrayList<>();
            surfaces.add(surface);
            surfaces.add(reader.getSurface());
            camera.createCaptureSession(surfaces, new CameraCaptureSession.StateCallback() {
                @Override public void onConfigured(CameraCaptureSession s) {
                    session = s;
                    try {
                        CaptureRequest.Builder b = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
                        b.addTarget(surface);
                        b.addTarget(reader.getSurface());
                        b.set(CaptureRequest.CONTROL_AF_MODE,
                                CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
                        b.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON);
                        s.setRepeatingRequest(b.build(), null, bgHandler);
                        runOnUiThread(DshPairActivity.this::configureTransform);
                    } catch (Throwable t) {
                        runOnUiThread(() -> fail(DshPairUiText.previewStartFailed(t.getMessage())));
                    }
                }
                @Override public void onConfigureFailed(CameraCaptureSession s) {
                    runOnUiThread(() -> fail(DshPairUiText.cameraConfigFailed()));
                }
            }, bgHandler);
        } catch (Throwable t) {
            fail(DshPairUiText.previewStartFailed(t.getMessage()));
        }
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // 清单声明了 configChanges，旋转不会重建 Activity；尺寸变化回调之外再补一次，
        // 保证屏幕方向一变预览矩阵立刻跟上（2026-10-20）。
        if (textureView != null) textureView.post(this::configureTransform);
    }

    private void configureTransform() {
        if (previewSize == null || textureView.getWidth() == 0 || textureView.getHeight() == 0) return;
        int viewW = textureView.getWidth();
        int viewH = textureView.getHeight();
        int previewW = previewSize.getWidth();
        int previewH = previewSize.getHeight();
        int displayDeg = 0;
        try {
            int r = getWindowManager().getDefaultDisplay().getRotation();
            if (r == Surface.ROTATION_90) displayDeg = 90;
            else if (r == Surface.ROTATION_180) displayDeg = 180;
            else if (r == Surface.ROTATION_270) displayDeg = 270;
        } catch (Throwable ignored) { }
        // 2026-10-20 实测：这台机器的相机预览流带 SurfaceTexture transform hint，
        // 画面方向已经按屏幕摆正（竖屏再手动转 90/270 都会歪）。这里不再手动旋转，
        // 只按“竖屏时宽高对调”把有效画面等比放大填满视图，避免拉变形。
        // 但仍记录传感器/屏幕角度，出问题时能看出底层状态。
        int rotate = ((displayDeg - sensorOrientation) % 360 + 360) % 360;
        android.util.Log.i("VC_SCAN", "sensor=" + sensorOrientation + " display=" + displayDeg
                + " rotate=" + rotate + " view=" + viewW + "x" + viewH
                + " preview=" + previewW + "x" + previewH);
        boolean portraitView = viewH > viewW;
        float contentW = portraitView ? previewH : previewW;
        float contentH = portraitView ? previewW : previewH;
        // 等比放大到填满视图（多出的边裁掉），不再把 16:9 拉伸成竖屏比例。
        float scale = Math.max(viewW / contentW, viewH / contentH);
        Matrix m = new Matrix();
        // TextureView 默认把有效画面拉伸到视图大小；先反向映射回有效画面坐标，
        // 再等比缩放，最后挪到视图中心。
        m.setScale(contentW / (float) viewW, contentH / (float) viewH);
        m.postTranslate(-contentW / 2f, -contentH / 2f);
        m.postScale(scale, scale);
        m.postTranslate(viewW / 2f, viewH / 2f);
        textureView.setTransform(m);
    }

    private void onImage(Image image) {
        if (image == null) return;
        try {
            long now = System.currentTimeMillis();
            if (!scanning || claiming || now - lastDecodeAt < 220) return;
            lastDecodeAt = now;
            Image.Plane plane = image.getPlanes()[0];
            ByteBuffer buf = plane.getBuffer();
            int w = image.getWidth();
            int h = image.getHeight();
            int rowStride = plane.getRowStride();
            int pixelStride = plane.getPixelStride();
            byte[] data = new byte[w * h];
            if (pixelStride == 1 && rowStride == w) {
                buf.get(data, 0, w * h);
            } else {
                for (int y = 0; y < h; y++) {
                    int base = y * rowStride;
                    for (int x = 0; x < w; x++) {
                        int idx = base + x * pixelStride;
                        if (idx < buf.limit()) data[y * w + x] = buf.get(idx);
                    }
                }
            }
            PlanarYUVLuminanceSource source = new PlanarYUVLuminanceSource(
                    data, w, h, 0, 0, w, h, false);
            BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(source));
            Result r;
            try {
                r = zxing.decodeWithState(bitmap);
            } catch (Throwable t) {
                r = null;
            } finally {
                zxing.reset();
            }
            if (r != null && r.getText() != null) {
                final String text = r.getText();
                scanning = false;
                runOnUiThread(() -> onQrText(text));
            }
        } catch (Throwable ignored) {
        } finally {
            try { image.close(); } catch (Throwable ignored) { }
        }
    }

    private void decodeImageFile(String path) {
        try {
            Bitmap bmp = BitmapFactory.decodeFile(path);
            if (bmp == null) { fail(DshPairUiText.testImageUnreadable()); return; }
            int w = bmp.getWidth();
            int h = bmp.getHeight();
            int[] pixels = new int[w * h];
            bmp.getPixels(pixels, 0, w, 0, 0, w, h);
            RGBLuminanceSource source = new RGBLuminanceSource(w, h, pixels);
            Result r = zxing.decodeWithState(new BinaryBitmap(new HybridBinarizer(source)));
            zxing.reset();
            onQrText(r.getText());
        } catch (Throwable t) {
            fail(DshPairUiText.testImageDecodeFailed(t.getMessage()));
        }
    }

    private void onQrText(String text) {
        if (claiming) return;
        final String raw = text == null ? "" : text;
        // 同一个码已经失败过就别再自动重试：摄像头一直对着它，等于每 220ms 发一次请求，
        // 服务端配对接口按 IP 限速 10 次/分，几下就撞上（用户 2026-10-21 反馈的现象）。
        if (!raw.isEmpty() && raw.equals(lastFailedPayload)) return;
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
                    .setOnDismissListener(d -> { scanning = true; })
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
            Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (v != null) v.vibrate(40);
        } catch (Throwable ignored) { }
        DshPairing.claim(this, p, (ok, error, result) -> {
            if (isFinishing() || isDestroyed()) return;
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
                        .setOnDismissListener(d -> { claiming = false; scanning = true; })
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
        if (server != null) serverName = server.optString("name", "");
        if (serverName.isEmpty()) serverName = p.serverName == null ? "" : p.serverName;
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
        if (c != null) c.reconnectNow();
        DshCompanionService.start(this);
        toast(DshPairUiText.connected(serverName));
        setResult(RESULT_OK);
        finish();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == REQ_CAMERA) {
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) startCamera();
            else fail(DshPairUiText.noCameraPermissionManual());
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
        if (statusView != null) statusView.setText(text);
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
        closeCamera();
    }

    @Override
    protected void onDestroy() {
        closeCamera();
        try { if (bgThread != null) bgThread.quitSafely(); } catch (Throwable ignored) { }
        super.onDestroy();
    }

    private void closeCamera() {
        try { if (session != null) session.close(); } catch (Throwable ignored) { }
        session = null;
        try { if (camera != null) camera.close(); } catch (Throwable ignored) { }
        camera = null;
        try { if (reader != null) reader.close(); } catch (Throwable ignored) { }
        reader = null;
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    /** 取景框：四周压暗 + 中央方框四角。 */
    private static class ScanOverlay extends View {
        private final Paint dim = new Paint();
        private final Paint line = new Paint();
        private final Paint text = new Paint();
        private final RectF box = new RectF();

        ScanOverlay(Activity a) {
            super(a);
            dim.setColor(0x99000000);
            line.setColor(0xFF6AA4FF);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(dp(a, 3));
            line.setStrokeCap(Paint.Cap.ROUND);
            text.setColor(0xFFB9C3D4);
            text.setTextSize(dp(a, 12));
            text.setAntiAlias(true);
        }

        private static float dp(Activity a, float v) {
            return v * a.getResources().getDisplayMetrics().density;
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            int w = getWidth();
            int h = getHeight();
            float size = Math.min(w, h) * 0.62f;
            float left = (w - size) / 2f;
            float top = h * 0.42f - size / 2f;
            box.set(left, top, left + size, top + size);

            c.drawRect(0, 0, w, box.top, dim);
            c.drawRect(0, box.bottom, w, h, dim);
            c.drawRect(0, box.top, box.left, box.bottom, dim);
            c.drawRect(box.right, box.top, w, box.bottom, dim);

            float len = size * 0.12f;
            c.drawLine(box.left, box.top, box.left + len, box.top, line);
            c.drawLine(box.left, box.top, box.left, box.top + len, line);
            c.drawLine(box.right, box.top, box.right - len, box.top, line);
            c.drawLine(box.right, box.top, box.right, box.top + len, line);
            c.drawLine(box.left, box.bottom, box.left + len, box.bottom, line);
            c.drawLine(box.left, box.bottom, box.left, box.bottom - len, line);
            c.drawLine(box.right, box.bottom, box.right - len, box.bottom, line);
            c.drawLine(box.right, box.bottom, box.right, box.bottom - len, line);

            String tip = DshPairUiText.scanTip();
            float tw = text.measureText(tip);
            c.drawText(tip, (w - tw) / 2f, box.top - dp((Activity) getContext(), 18), text);
        }
    }
}
