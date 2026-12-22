package com.gothysoftware.gopet;

import android.app.Activity;
import android.graphics.ImageFormat;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.SurfaceTexture;
import android.hardware.Camera;
import android.os.Handler;
import android.os.HandlerThread;
import android.view.TextureView;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.ReaderException;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

import java.util.Collections;
import java.util.List;

/** Vista previa de la cámara que lee códigos QR. No guarda ninguna imagen. */
@SuppressWarnings("deprecation") // Camera (v1) alcanza para esto y anda igual en todos los celulares
final class Scanner extends FrameLayout implements TextureView.SurfaceTextureListener {
    interface Found { void run(String text); }

    private final Activity activity;
    private final Found found;
    private final Runnable broken;
    private final TextureView preview;
    private final HandlerThread thread = new HandlerThread("gopet-scan");
    private final Handler worker;
    private final QRCodeReader reader = new QRCodeReader();
    private Camera camera;
    private Camera.Size size;
    private int rotation;
    private volatile boolean stopped, paused;

    Scanner(Activity activity, Found found, Runnable broken) {
        super(activity);
        this.activity = activity;
        this.found = found;
        this.broken = broken;
        thread.start();
        worker = new Handler(thread.getLooper());
        preview = new TextureView(activity);
        preview.setSurfaceTextureListener(this);
        addView(preview);
        setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), Ui.dp(28)); }
        });
        setClipToOutline(true);
        setBackgroundColor(0xFF000000);
    }

    @Override public void onSurfaceTextureAvailable(SurfaceTexture surface, int w, int h) {
        worker.post(() -> {
            if (stopped) return;
            try {
                open(surface);
                post(() -> fit(preview.getWidth(), preview.getHeight()));
            } catch (Exception e) { // sin cámara, en uso por otra app o bloqueada por el celular
                close();
                post(broken);
            }
        });
    }

    private void open(SurfaceTexture surface) throws Exception {
        int id = 0;
        Camera.CameraInfo info = new Camera.CameraInfo();
        for (int i = 0; i < Camera.getNumberOfCameras(); i++) {
            Camera.getCameraInfo(i, info);
            if (info.facing == Camera.CameraInfo.CAMERA_FACING_BACK) {
                id = i;
                break;
            }
        }
        Camera.getCameraInfo(id, info);
        camera = Camera.open(id);
        Camera.Parameters p = camera.getParameters();
        // Cerca de 1280x720: alcanza para leer el QR y se procesa rápido.
        for (Camera.Size s : p.getSupportedPreviewSizes()) {
            if (size == null || Math.abs(s.width * s.height - 921600) < Math.abs(size.width * size.height - 921600)) size = s;
        }
        p.setPreviewSize(size.width, size.height);
        p.setPreviewFormat(ImageFormat.NV21);
        List<String> focus = p.getSupportedFocusModes();
        if (focus.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
        else if (focus.contains(Camera.Parameters.FOCUS_MODE_AUTO)) p.setFocusMode(Camera.Parameters.FOCUS_MODE_AUTO);
        camera.setParameters(p);

        int turned = activity.getWindowManager().getDefaultDisplay().getRotation() * 90; // Surface.ROTATION_90 = 1, etc.
        rotation = info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT ? (360 - (info.orientation + turned) % 360) % 360 : (info.orientation - turned + 360) % 360;
        camera.setDisplayOrientation(rotation);
        camera.setPreviewTexture(surface);
        int length = size.width * size.height * ImageFormat.getBitsPerPixel(ImageFormat.NV21) / 8;
        camera.addCallbackBuffer(new byte[length]);
        camera.setPreviewCallbackWithBuffer(this::frame);
        camera.startPreview();
    }

    /** Llega en el hilo de la cámara (el que la abrió): un cuadro por vez. */
    private void frame(byte[] data, Camera c) {
        if (stopped) return;
        if (!paused) {
            try {
                PlanarYUVLuminanceSource source = new PlanarYUVLuminanceSource(data, size.width, size.height, 0, 0, size.width, size.height, false);
                String text = reader.decode(new BinaryBitmap(new HybridBinarizer(source)), Collections.singletonMap(DecodeHintType.TRY_HARDER, true)).getText();
                paused = true;
                post(() -> { if (!stopped) found.run(text); });
            } catch (ReaderException e) {
                // En este cuadro no hay un QR legible.
            } finally {
                reader.reset();
            }
        }
        c.addCallbackBuffer(data);
    }

    /** Sigue buscando después de un QR que no servía. */
    void resume() { postDelayed(() -> paused = false, 1500); }

    void stop() {
        if (stopped) return;
        stopped = true;
        worker.post(() -> {
            close();
            thread.quitSafely();
        });
    }

    private void close() {
        if (camera == null) return;
        camera.setPreviewCallbackWithBuffer(null);
        camera.stopPreview();
        camera.release();
        camera = null;
    }

    /** Recorta los bordes en vez de deformar la imagen. */
    private void fit(int w, int h) {
        if (size == null || w == 0 || h == 0) return;
        boolean upright = rotation % 180 != 0;
        float iw = upright ? size.height : size.width, ih = upright ? size.width : size.height;
        float scale = Math.max(w / iw, h / ih);
        Matrix m = new Matrix();
        m.setScale(iw * scale / w, ih * scale / h, w / 2f, h / 2f);
        preview.setTransform(m);
    }

    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int h) { fit(w, h); }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture s) {}

    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture s) {
        stop();
        return true;
    }
}
