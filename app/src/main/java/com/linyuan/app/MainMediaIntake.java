package com.linyuan.app;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.widget.EditText;

import com.linyuan.app.core.AppSettings;
import com.linyuan.app.core.DocImportSummary;
import com.linyuan.app.core.ImportStatusText;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.data.EmbeddingClient;
import com.linyuan.app.data.ImageStore;
import com.linyuan.app.core.DocExtractor;

import java.util.ArrayList;
import java.util.List;

/**
 * 相机 / 相册 / 文档导入的入口与收尾（V3-030 从 MainActivity 外提，行为一行未改）。
 *
 * <p>只负责「选文件 → 读字节 → 进附件/知识库」这一段；带图/带文档的模型回合仍在
 * MainActivity（要碰生成状态与实时气泡）。所有系统回调经 {@link Host} 注入。
 */
final class MainMediaIntake {

    interface Host {
        Activity activity();

        AppDatabase db();

        AppSettings settings();

        void runInBackground(Runnable task);

        void runOnUi(Runnable task);

        void toast(String message);

        void startForResult(Intent intent, int requestCode);

        void requestPermissions(String[] permissions, int requestCode);

        boolean hasPermission(String permission);

        int reqTakePhoto();

        int reqPickImage();

        int reqDocSend();

        int reqImportDoc();

        int permissionCamera();

        boolean pendingCameraLaunch();

        void setPendingCameraLaunch(boolean value);

        Uri pendingCameraUri();

        void setPendingCameraUri(Uri uri);

        void setAttachmentTarget(EditText target);

        EditText attachmentTarget();

        void addAttachment(String kind, String path, String name);

        void appendToGroupInput(EditText target, String text);

        void setStatusText(String text);

        void loadKnowledgeUi();

        void handleDocSend(Intent data);
    }

    private final Host host;

    MainMediaIntake(Host host) {
        this.host = host;
    }

    /** 系统回调的媒体分支；吃掉返回 true（备份/铃声等分支仍留在 Activity）。 */
    boolean handleActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == host.reqTakePhoto() && resultCode == Activity.RESULT_OK
                && host.pendingCameraUri() != null) {
            handleCameraPhotoResult();
            return true;
        }
        if (requestCode == host.reqTakePhoto() && host.pendingCameraUri() != null) {
            try {
                host.activity().getContentResolver().delete(host.pendingCameraUri(), null, null);
            } catch (Exception ignored) {
                // 用户取消拍照：临时文件删不掉也不影响后续
            }
            host.setPendingCameraUri(null);
        }
        if (requestCode == host.reqPickImage() && resultCode == Activity.RESULT_OK
                && data != null && data.getData() != null) {
            deliverPickedImage(data.getData(), ImportStatusText.imageLabel());
            return true;
        }
        if (requestCode == host.reqDocSend() && resultCode == Activity.RESULT_OK
                && data != null && data.getData() != null) {
            host.handleDocSend(data);
            return true;
        }
        if (requestCode == host.reqImportDoc() && resultCode == Activity.RESULT_OK && data != null) {
            handleDocImportResult(data);
            return true;
        }
        return false;
    }

    void launchCamera() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            List<String> need = new ArrayList<>();
            if (!host.hasPermission(android.Manifest.permission.CAMERA)) {
                need.add(android.Manifest.permission.CAMERA);
            }
            if (Build.VERSION.SDK_INT <= 28
                    && !host.hasPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
                need.add(android.Manifest.permission.WRITE_EXTERNAL_STORAGE);
            }
            if (!need.isEmpty()) {
                host.setPendingCameraLaunch(true);
                host.requestPermissions(need.toArray(new String[0]), host.permissionCamera());
                return;
            }
        }
        launchCameraNow();
    }

    void launchCameraNow() {
        try {
            android.content.ContentValues values = new android.content.ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME,
                    "vc_photo_" + System.currentTimeMillis() + ".jpg");
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            Uri uri = host.activity().getContentResolver().insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            host.setPendingCameraUri(uri);
            if (uri == null) {
                host.toast(com.linyuan.app.core.MediaEntryText.cameraFileFailed());
                return;
            }
            Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            intent.putExtra(MediaStore.EXTRA_OUTPUT, uri);
            intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            host.startForResult(intent, host.reqTakePhoto());
        } catch (Exception e) {
            host.toast(com.linyuan.app.core.MediaEntryText.cameraOpenFailed(e.getMessage()));
        }
    }

    void openGallery() {
        try {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("image/*");
            host.startForResult(intent, host.reqPickImage());
        } catch (Exception e) {
            host.toast(com.linyuan.app.core.MediaEntryText.galleryOpenFailed(e.getMessage()));
        }
    }

    void setAttachmentTarget(EditText target) {
        host.setAttachmentTarget(target);
    }

    void launchCameraForAttachment() {
        launchCameraNow();
    }

    void openGalleryForAttachment() {
        openGallery();
    }

    void pickDocumentForAttachment() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            host.startForResult(intent, host.reqDocSend());
        } catch (Exception e) {
            host.toast(com.linyuan.app.core.MediaEntryText.pickerOpenFailed(e.getMessage()));
        }
    }

    void launchDocSendPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            host.startForResult(intent, host.reqDocSend());
        } catch (Exception e) {
            host.toast(com.linyuan.app.core.MediaEntryText.pickerOpenFailed(e.getMessage()));
        }
    }

    /** 相机拍完：先取出待写 Uri，再走和相册一样的投递路径。 */
    private void handleCameraPhotoResult() {
        final Uri photoUri = host.pendingCameraUri();
        host.setPendingCameraUri(null);
        deliverPickedImage(photoUri, ImportStatusText.photoLabel());
    }

    /**
     * 相册/相机拿到的图片统一投递：群聊里往输入框插 @@IMG，主对话加进待发送附件。
     * label 只影响提示文案（照片 / 图片），两条路原来是各抄一份的同一段逻辑。
     */
    private void deliverPickedImage(final Uri uri, final String label) {
        host.setStatusText(ImportStatusText.reading(label));
        host.runInBackground(() -> {
            final String b64 = ImageStore.load(host.activity(), uri);
            host.runOnUi(() -> {
                if (b64 == null) {
                    host.toast(ImportStatusText.readFailed(label));
                    return;
                }
                if (host.attachmentTarget() != null) {
                    String path = ImageStore.save(host.activity(), b64);
                    final String p2 = path;
                    host.runOnUi(() -> {
                        host.appendToGroupInput(host.attachmentTarget(), "\n@@IMG:" + p2);
                        host.setStatusText(ImportStatusText.addedToInput(label));
                        host.toast(ImportStatusText.imported(label));
                    });
                } else {
                    String saved = ImageStore.save(host.activity(), b64);
                    if (saved != null) {
                        host.addAttachment("img", saved, label);
                        host.setStatusText(ImportStatusText.addedPending(label));
                        host.toast(ImportStatusText.addedPending(label));
                    } else {
                        host.toast(ImportStatusText.saveFailed(label));
                    }
                }
            });
        });
    }

    void launchDocPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try {
            host.startForResult(intent, host.reqImportDoc());
        } catch (Exception e) {
            host.toast(com.linyuan.app.core.MediaEntryText.pickerOpenFailed(e.getMessage()));
        }
    }

    private void handleDocImportResult(Intent data) {
        List<Uri> uris = collectDocImportUris(data);
        if (uris.isEmpty()) {
            host.toast(ImportStatusText.noneSelected());
            return;
        }
        host.toast(ImportStatusText.importing(uris.size()));
        host.runInBackground(() -> {
            final DocImportSummary.Tally tally = new DocImportSummary.Tally();
            for (Uri uri : uris) {
                importOneDocument(uri, tally);
            }
            finishDocImport(tally);
        });
    }

    /** 多选与单选两种返回形态都收成一个 Uri 列表。 */
    private List<Uri> collectDocImportUris(Intent data) {
        List<Uri> uris = new ArrayList<>();
        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                Uri u = data.getClipData().getItemAt(i).getUri();
                if (u != null) {
                    uris.add(u);
                }
            }
        } else if (data.getData() != null) {
            uris.add(data.getData());
        }
        return uris;
    }

    /** 单个文档：抽文本 → 切片 → 删旧同名片 → 逐片（可选向量）入库，结果记进 tally。 */
    private void importOneDocument(Uri uri, DocImportSummary.Tally tally) {
        String title = queryDisplayName(uri);
        try {
            java.io.InputStream is = host.activity().getContentResolver().openInputStream(uri);
            if (is == null) {
                tally.fail(title, DocImportSummary.unreadable());
                return;
            }
            DocExtractor.DocResult r;
            try {
                r = DocExtractor.extract(is, title);
            } finally {
                try {
                    is.close();
                } catch (Exception ignored) {
                    // 关流失败不影响已抽出的文本
                }
            }
            if (r.error != null) {
                tally.fail(title, r.error);
                return;
            }
            List<DocExtractor.Chunk> chunks = DocExtractor.chunkText(r.text);
            if (chunks.isEmpty()) {
                tally.fail(title, DocImportSummary.emptyContent());
                return;
            }

            host.db().deleteKnowledgeByTitle(title);
            int saved = saveDocChunks(title, chunks);
            tally.ok(saved);
        } catch (Exception e) {
            tally.fail(title, e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }

    /** 逐片入库：开了向量就先算向量，算失败只记日志、该片降级为纯关键词可搜。 */
    private int saveDocChunks(String title, List<DocExtractor.Chunk> chunks) {
        int saved = 0;
        for (DocExtractor.Chunk c : chunks) {
            byte[] emb = null;
            if (host.settings().memoryUseVector) {
                try {
                    float[] vec = EmbeddingClient.embed(host.settings(), c.text);
                    emb = EmbeddingClient.floatsToBytes(vec);
                } catch (Exception e) {
                    android.util.Log.w("VC_EMB",
                            com.linyuan.app.core.EmbeddingLogText.chunkVectorFailed(e.getMessage()));
                }
            }
            host.db().insertKnowledgeChunk(title, c.text, title, c.index, emb);
            saved++;
        }
        return saved;
    }

    /** 导入收尾：回主线程提示汇总并刷新知识库列表。 */
    private void finishDocImport(final DocImportSummary.Tally tally) {
        final String msg = tally.message();
        host.runOnUi(() -> {
            host.toast(msg);
            host.loadKnowledgeUi();
        });
    }

    String queryDisplayName(Uri uri) {
        try {
            Cursor c = host.activity().getContentResolver().query(uri, new String[]{
                    android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (c != null) {
                try {
                    if (c.moveToFirst()) {
                        int idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                        if (idx >= 0) {
                            return c.getString(idx);
                        }
                    }
                } finally {
                    c.close();
                }
            }
        } catch (Exception ignored) {
            // 取不到显示名就用路径末段兜底
        }
        String last = uri.getLastPathSegment();
        return last == null ? ImportStatusText.unnamedDocument() : last;
    }

}