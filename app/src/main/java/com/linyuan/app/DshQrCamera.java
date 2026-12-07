package com.linyuan.app;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageFormat;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Size;
import android.view.Surface;
import android.view.TextureView;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;

import com.linyuan.app.dsh.DshPairUiText;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;

/** 扫码页的相机管线：预览、YUV 帧解码、图片文件解码（V3-018 从 DshPairActivity 外提，阈值不变）。 */
final class DshQrCamera {

    /** 页面侧的判定与回调；解码成功先在后台线程落状态，再回主线程派发正文。 */
    interface Host {
        boolean shouldDecode();

        void onDecoded();

        void onQrText(String text);

        void onFail(String message);
    }

    private final Activity act;
    private final TextureView textureView;
    private final Host host;
    private final MultiFormatReader zxing = new MultiFormatReader();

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
    private long lastDecodeAt = 0;

    DshQrCamera(Activity act, TextureView textureView, Host host) {
        this.act = act;
        this.textureView = textureView;
        this.host = host;
        HashMap<DecodeHintType, Object> hints = new HashMap<DecodeHintType, Object>();
        hints.put(DecodeHintType.POSSIBLE_FORMATS, EnumSet.of(BarcodeFormat.QR_CODE));
        hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        zxing.setHints(hints);
    }

    void start() {
        if (textureView.isAvailable()) {
            open();
        } else {
            textureView.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
                @Override
                public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
                    open();
                }

                @Override
                public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) {
                    configureTransform();
                }

                @Override
                public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
                    return true;
                }

                @Override
                public void onSurfaceTextureUpdated(SurfaceTexture st) {
                    /* 每帧刷新，无需额外处理 */
                }
            });
        }
    }

    private void open() {
        try {
            cameraManager = (CameraManager) act.getSystemService(Activity.CAMERA_SERVICE);
            if (cameraManager == null) {
                host.onFail(DshPairUiText.cameraUnavailable());
                return;
            }
            if (!pickSizes()) {
                return;
            }
            bgThread = new HandlerThread("dsh-qr-camera");
            bgThread.start();
            bgHandler = new Handler(bgThread.getLooper());
            reader = ImageReader.newInstance(analyzeSize.getWidth(), analyzeSize.getHeight(),
                    ImageFormat.YUV_420_888, 2);
            reader.setOnImageAvailableListener(r -> onImage(r.acquireLatestImage()), bgHandler);
            cameraManager.openCamera(cameraId, new CameraDevice.StateCallback() {
                @Override
                public void onOpened(CameraDevice c) {
                    camera = c;
                    if (textureView.isAvailable()) {
                        startPreview();
                    }
                }

                @Override
                public void onDisconnected(CameraDevice c) {
                    c.close();
                    camera = null;
                }

                @Override
                public void onError(CameraDevice c, int error) {
                    c.close();
                    camera = null;
                    act.runOnUiThread(() -> host.onFail(DshPairUiText.cameraOpenFailed(error)));
                }
            }, bgHandler);
        } catch (SecurityException se) {
            host.onFail(DshPairUiText.noCameraPermission());
        } catch (Throwable t) {
            host.onFail(DshPairUiText.cameraInitFailed(t.getMessage()));
        }
    }

    /** 选后置相机与两档尺寸；取不到时已回报并返回 false。 */
    private boolean pickSizes() throws Exception {
        for (String id : cameraManager.getCameraIdList()) {
            CameraCharacteristics ch = cameraManager.getCameraCharacteristics(id);
            Integer facing = ch.get(CameraCharacteristics.LENS_FACING);
            if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                cameraId = id;
                sensorOrientation = ch.get(CameraCharacteristics.SENSOR_ORIENTATION) == null
                        ? 90 : ch.get(CameraCharacteristics.SENSOR_ORIENTATION);
                StreamConfigurationMap map =
                        ch.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
                if (map != null) {
                    previewSize = choose(map.getOutputSizes(SurfaceTexture.class), 1280, 720);
                    analyzeSize = chooseAnalyze(map.getOutputSizes(ImageFormat.YUV_420_888));
                }
                break;
            }
        }
        if (cameraId == null) {
            host.onFail(DshPairUiText.noBackCamera());
            return false;
        }
        if (previewSize == null) {
            previewSize = new Size(1280, 720);
        }
        if (analyzeSize == null) {
            analyzeSize = new Size(640, 480);
        }
        return true;
    }

    private static Size choose(Size[] sizes, int wantW, int wantH) {
        if (sizes == null || sizes.length == 0) {
            return new Size(wantW, wantH);
        }
        Size best = sizes[0];
        double want = Math.abs((double) wantW / wantH - 16.0 / 9.0);
        double bestScore = Double.MAX_VALUE;
        for (Size s : sizes) {
            double score = Math.abs((double) s.getWidth() / s.getHeight() - 16.0 / 9.0) + want * 0.5
                    + Math.abs(s.getWidth() - wantW) / (double) wantW;
            if (score < bestScore) {
                bestScore = score;
                best = s;
            }
        }
        return best;
    }

    private static Size chooseAnalyze(Size[] sizes) {
        if (sizes == null || sizes.length == 0) {
            return null;
        }
        for (int wantW : new int[]{1280, 960, 800, 640}) {
            for (Size s : sizes) {
                if (s.getWidth() == wantW && s.getHeight() >= wantW * 9 / 16 - 4
                        && s.getHeight() <= wantW * 9 / 16 + 4) {
                    return s;
                }
            }
        }
        Size best = sizes[0];
        for (Size s : sizes) {
            if (s.getWidth() <= 1280 && s.getWidth() > best.getWidth()) {
                best = s;
            }
        }
        return best;
    }

    private void startPreview() {
        try {
            SurfaceTexture st = textureView.getSurfaceTexture();
            if (st == null || camera == null) {
                return;
            }
            st.setDefaultBufferSize(previewSize.getWidth(), previewSize.getHeight());
            Surface surface = new Surface(st);
            List<Surface> surfaces = new ArrayList<>();
            surfaces.add(surface);
            surfaces.add(reader.getSurface());
            camera.createCaptureSession(surfaces, new CameraCaptureSession.StateCallback() {
                @Override
                public void onConfigured(CameraCaptureSession s) {
                    session = s;
                    try {
                        CaptureRequest.Builder b =
                                camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
                        b.addTarget(surface);
                        b.addTarget(reader.getSurface());
                        b.set(CaptureRequest.CONTROL_AF_MODE,
                                CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
                        b.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON);
                        s.setRepeatingRequest(b.build(), null, bgHandler);
                        act.runOnUiThread(DshQrCamera.this::configureTransform);
                    } catch (Throwable t) {
                        act.runOnUiThread(() -> host.onFail(
                                DshPairUiText.previewStartFailed(t.getMessage())));
                    }
                }

                @Override
                public void onConfigureFailed(CameraCaptureSession s) {
                    act.runOnUiThread(() -> host.onFail(DshPairUiText.cameraConfigFailed()));
                }
            }, bgHandler);
        } catch (Throwable t) {
            host.onFail(DshPairUiText.previewStartFailed(t.getMessage()));
        }
    }

    void configureTransform() {
        if (previewSize == null || textureView.getWidth() == 0 || textureView.getHeight() == 0) {
            return;
        }
        int viewW = textureView.getWidth();
        int viewH = textureView.getHeight();
        int previewW = previewSize.getWidth();
        int previewH = previewSize.getHeight();
        int displayDeg = 0;
        try {
            int r = act.getWindowManager().getDefaultDisplay().getRotation();
            if (r == Surface.ROTATION_90) {
                displayDeg = 90;
            } else if (r == Surface.ROTATION_180) {
                displayDeg = 180;
            } else if (r == Surface.ROTATION_270) {
                displayDeg = 270;
            }
        } catch (Throwable ignored) {
            /* 取不到方向时按 0 处理 */
        }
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
        if (image == null) {
            return;
        }
        try {
            long now = System.currentTimeMillis();
            if (!host.shouldDecode() || now - lastDecodeAt < 220) {
                return;
            }
            lastDecodeAt = now;
            String text = decodeFrame(image);
            if (text != null) {
                host.onDecoded();
                host.onQrText(text);
            }
        } catch (Throwable ignored) {
            /* 单帧解码失败忽略，等下一帧 */
        } finally {
            try {
                image.close();
            } catch (Throwable ignored) {
                /* 已关闭则忽略 */
            }
        }
    }

    private String decodeFrame(Image image) {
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
                    if (idx < buf.limit()) {
                        data[y * w + x] = buf.get(idx);
                    }
                }
            }
        }
        PlanarYUVLuminanceSource source = new PlanarYUVLuminanceSource(
                data, w, h, 0, 0, w, h, false);
        Result r = decode(new BinaryBitmap(new HybridBinarizer(source)));
        return r == null ? null : r.getText();
    }

    void decodeImageFile(String path) {
        try {
            Bitmap bmp = BitmapFactory.decodeFile(path);
            if (bmp == null) {
                host.onFail(DshPairUiText.testImageUnreadable());
                return;
            }
            int w = bmp.getWidth();
            int h = bmp.getHeight();
            int[] pixels = new int[w * h];
            bmp.getPixels(pixels, 0, w, 0, 0, w, h);
            RGBLuminanceSource source = new RGBLuminanceSource(w, h, pixels);
            Result r = decode(new BinaryBitmap(new HybridBinarizer(source)));
            host.onQrText(r.getText());
        } catch (Throwable t) {
            host.onFail(DshPairUiText.testImageDecodeFailed(t.getMessage()));
        }
    }

    private Result decode(BinaryBitmap bitmap) {
        try {
            return zxing.decodeWithState(bitmap);
        } catch (Throwable t) {
            return null;
        } finally {
            zxing.reset();
        }
    }

    void close() {
        try {
            if (session != null) {
                session.close();
            }
        } catch (Throwable ignored) {
            /* 已关闭则忽略 */
        }
        session = null;
        try {
            if (camera != null) {
                camera.close();
            }
        } catch (Throwable ignored) {
            /* 已关闭则忽略 */
        }
        camera = null;
        try {
            if (reader != null) {
                reader.close();
            }
        } catch (Throwable ignored) {
            /* 已关闭则忽略 */
        }
        reader = null;
    }

    void destroy() {
        close();
        try {
            if (bgThread != null) {
                bgThread.quitSafely();
            }
        } catch (Throwable ignored) {
            /* 线程已退出则忽略 */
        }
    }
}