package callout.commcare.org.sendussd.main;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.*;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.face.Face;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import callout.commcare.org.sendussd.R;
import timber.log.Timber;

public class FaceCaptureActivity extends AppCompatActivity implements FaceAnalyzer.Listener {

    private static final int PC = 201;

    // Face detection thresholds — generous to work reliably
    private static final float CT   = 0.25f;  // centre tolerance
    private static final float FMIN = 0.20f;  // min face width
    private static final float FMAX = 0.90f;  // max face width
    private static final float ST   = 0.10f;  // steady movement threshold
    private static final int   SF   = 2;      // steady frames needed

    // Photo validation thresholds
    private static final float BT   = 50f;    // blur threshold
    private static final float BMIN = 15f;    // min brightness
    private static final float BMAX = 240f;   // max brightness

    // Auto-capture: start countdown after face is green for this long
    private static final long AUTO_CAPTURE_DELAY_MS = 3000;

    private String caseId, serverUrl, authToken, domain;

    private PreviewView     previewView;
    private FaceOverlayView overlayView;
    private Button          btnCapture;
    private Button          btnFlip;

    private boolean               usingFrontCamera = true;
    private ProcessCameraProvider cameraProvider;
    private ImageCapture          imageCapture;
    private ExecutorService       executor;

    // Steady detection
    private float lastCX = -1, lastCY = -1;
    private int   steadyCount = 0;

    // Auto-capture timer — fires after face is steady for AUTO_CAPTURE_DELAY_MS
    private final Handler  autoHandler = new Handler(Looper.getMainLooper());
    private Runnable       autoRunnable;
    private boolean        autoScheduled = false;

    // State
    private boolean captured  = false;
    private volatile boolean faceReady = false;
    private File    capturedFile = null;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_face_capture);

        previewView = findViewById(R.id.camera_preview);
        overlayView = findViewById(R.id.face_overlay);
        btnCapture  = findViewById(R.id.btn_capture_now);
        btnFlip     = findViewById(R.id.btn_flip_camera);

        // Capture button always visible — tap at any time
        btnCapture.setVisibility(View.VISIBLE);
        btnCapture.setOnClickListener(v -> {
            if (!faceReady) {
                Toast.makeText(this, "Wait for oval to turn green", Toast.LENGTH_SHORT).show();
                return;
            }
            takePhoto();
        });

        btnFlip.setOnClickListener(v -> {
            usingFrontCamera = !usingFrontCamera;
            cancelAutoCapture();
            captured = false;
            bindCam();
        });

        // Parse and clean CommCare extras (strip single quotes added by XPath)
        Intent i = getIntent();
        caseId    = clean(i.getStringExtra("case_id"));
        serverUrl = clean(i.getStringExtra("server_url"));
        authToken = clean(i.getStringExtra("auth_token"));
        domain    = clean(i.getStringExtra("domain"));

        if (caseId == null) caseId = "unknown";

        executor = Executors.newSingleThreadExecutor();
        requestCameraOrStart();
    }

    /** Strip surrounding single quotes that CommCare XPath adds to string literals */
    private String clean(String s) {
        if (s == null) return null;
        s = s.trim();
        if (s.startsWith("'") && s.endsWith("'") && s.length() > 1)
            s = s.substring(1, s.length() - 1);
        return s;
    }

    private void requestCameraOrStart() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.CAMERA}, PC);
        }
    }

    @Override
    public void onRequestPermissionsResult(int req, @NonNull String[] p, @NonNull int[] g) {
        super.onRequestPermissionsResult(req, p, g);
        if (req == PC && g.length > 0 && g[0] == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else { setResult(RESULT_CANCELED); finish(); }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> future =
                ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                cameraProvider = future.get();
                bindCam();
            } catch (Exception e) {
                Timber.e(e, "Camera start failed");
                runOnUiThread(() -> { setResult(RESULT_CANCELED); finish(); });
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void bindCam() {
        if (cameraProvider == null) return;
        cameraProvider.unbindAll();

        Preview preview = new Preview.Builder().build();
        preview.setSurfaceProvider(previewView.getSurfaceProvider());

        ImageAnalysis analysis = new ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build();
        analysis.setAnalyzer(executor, new FaceAnalyzer(this));

        imageCapture = new ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .build();

        CameraSelector selector = usingFrontCamera
                ? CameraSelector.DEFAULT_FRONT_CAMERA
                : CameraSelector.DEFAULT_BACK_CAMERA;

        try {
            cameraProvider.bindToLifecycle(this, selector, preview, analysis, imageCapture);
            Timber.d("Camera bound: %s", usingFrontCamera ? "FRONT" : "BACK");
        } catch (Exception e) {
            Timber.e(e, "Front camera failed, using back");
            usingFrontCamera = false;
            cameraProvider.bindToLifecycle(this,
                    CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis, imageCapture);
        }

        overlayView.setState(FaceOverlayView.State.IDLE, null);
    }

    // ── Face detection callback (background thread) ───────────────
    @Override
    public void onFacesDetected(List<Face> faces, int iw, int ih) {
        if (captured) return;

        if (faces.isEmpty()) {
            cancelAutoCapture();
            faceReady = false;
            resetSteady();
            runOnUiThread(() -> overlayView.setState(FaceOverlayView.State.IDLE, null));
            return;
        }

        if (faces.size() > 1) {
            cancelAutoCapture();
            faceReady = false;
            runOnUiThread(() -> overlayView.showError("Only worker should be in view"));
            return;
        }

        Face face = faces.get(0);
        float fw  = (float) face.getBoundingBox().width()   / iw;
        float fcx = (float) face.getBoundingBox().centerX() / iw;
        float fcy = (float) face.getBoundingBox().centerY() / ih;

        if (fw < FMIN || fw > FMAX) {
            cancelAutoCapture();
            faceReady = false;
            resetSteady();
            runOnUiThread(() -> { String msg = fw < FMIN ? "Move closer" : "Move further away";
            overlayView.setState(FaceOverlayView.State.FACE_DETECTED, msg); });
            return;
        }

        if (Math.abs(fcx - 0.5f) > CT || Math.abs(fcy - 0.5f) > CT) {
            cancelAutoCapture();
            faceReady = false;
            resetSteady();
            runOnUiThread(() -> overlayView.setState(
                    FaceOverlayView.State.FACE_DETECTED, "Centre the face in the oval"));
            return;
        }

        if (!isSteady(fcx, fcy)) {
            cancelAutoCapture();
            runOnUiThread(() -> overlayView.setState(FaceOverlayView.State.FACE_CENTRED, null));
            return;
        }

        // Face is centred and steady
        faceReady = true; // set immediately, volatile ensures visibility
        runOnUiThread(() -> {
            overlayView.setState(FaceOverlayView.State.FACE_CENTRED, null);
            if (!autoScheduled && !captured) {
                scheduleAutoCapture();
            }
        });
    }

    private boolean isSteady(float cx, float cy) {
        if (lastCX < 0) { lastCX = cx; lastCY = cy; steadyCount = 1; return false; }
        float dx = Math.abs(cx - lastCX), dy = Math.abs(cy - lastCY);
        lastCX = cx; lastCY = cy;
        steadyCount = (dx < ST && dy < ST) ? steadyCount + 1 : 1;
        return steadyCount >= SF;
    }

    private void resetSteady() { steadyCount = 0; lastCX = -1; lastCY = -1; }

    // ── Auto-capture: simple Handler timer ────────────────────────
    private void scheduleAutoCapture() {
        autoScheduled = true;
        autoRunnable = new Runnable() {
            int seconds = (int)(AUTO_CAPTURE_DELAY_MS / 1000);
            public void run() {
                if (captured) return;
                if (seconds > 0) {
                    overlayView.setState(FaceOverlayView.State.COUNTDOWN, seconds, null);
                    seconds--;
                    autoHandler.postDelayed(this, 1000);
                } else {
                    autoScheduled = false;
                    takePhoto();
                }
            }
        };
        autoHandler.post(autoRunnable);
    }

    private void cancelAutoCapture() {
        if (autoRunnable != null) {
            autoHandler.removeCallbacks(autoRunnable);
            autoRunnable = null;
        }
        autoScheduled = false;
        // NOTE: do NOT call resetSteady() here — that would prevent isSteady() from ever returning true
    }

    // ── Photo capture ─────────────────────────────────────────────
    private void takePhoto() {
        if (captured) return;
        if (imageCapture == null) {
            Timber.e("imageCapture is null!");
            Toast.makeText(this, "Camera not ready, please wait", Toast.LENGTH_SHORT).show();
            return;
        }

        captured = true;
        cancelAutoCapture();
        overlayView.setState(FaceOverlayView.State.SUCCESS, "Taking photo\u2026");

        File f = makeFile();
        if (f == null) {
            captured = false;
            Toast.makeText(this, "Storage error", Toast.LENGTH_SHORT).show();
            return;
        }
        capturedFile = f;

        Timber.d("Taking photo → %s", f.getAbsolutePath());

        imageCapture.takePicture(
            new ImageCapture.OutputFileOptions.Builder(f).build(),
            ContextCompat.getMainExecutor(this),
            new ImageCapture.OnImageSavedCallback() {
                public void onImageSaved(@NonNull ImageCapture.OutputFileResults r) {
                    Timber.d("Photo saved: %d bytes", f.length());
                    validateAndReturn(f);
                }
                public void onError(@NonNull ImageCaptureException e) {
                    Timber.e(e, "Capture error");
                    captured = false;
                    overlayView.showError("Capture failed — tap button to try again");
                }
            });
    }

    // ── Validate then return to CommCare ──────────────────────────
    private void validateAndReturn(File f) {
        overlayView.setState(FaceOverlayView.State.SUCCESS, "Checking photo\u2026");

        executor.execute(() -> {
            Bitmap b = BitmapFactory.decodeFile(f.getAbsolutePath());
            if (b == null) {
                runOnUiThread(() -> retake("Could not read photo.")); return;
            }

            float br = brightness(b);
            if (br < BMIN) { b.recycle();
                runOnUiThread(() -> retake("Too dark — find better lighting")); return; }
            if (br > BMAX) { b.recycle();
                runOnUiThread(() -> retake("Too bright — reduce direct light")); return; }

            float bl = blur(b); b.recycle();
            if (bl < BT) {
                runOnUiThread(() -> retake("Too blurry — hold steady and try again")); return; }

            // Photo is good — return file path to CommCare
            // CommCare will save it to the case on form submission
            runOnUiThread(() -> returnToCommCare(f));
        });
    }

    /**
     * Returns the photo to CommCare via odk_intent_bundle.
     * CommCare handles saving it to the case — no direct API upload needed.
     */
    private void returnToCommCare(File photoFile) {
        Timber.d("Returning photo to CommCare: %s", photoFile.getAbsolutePath());

        try {
            // Insert into MediaStore so CommCare can access via READ_MEDIA_IMAGES
            android.content.ContentValues values = new android.content.ContentValues();
            values.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "worker_face.jpg");
            values.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                values.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/WorkerFaces");
                values.put(android.provider.MediaStore.Images.Media.IS_PENDING, 1);
            }

            android.net.Uri uri = getContentResolver().insert(
                android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);

            if (uri != null) {
                // Copy photo bytes into MediaStore
                try (java.io.OutputStream os = getContentResolver().openOutputStream(uri);
                     java.io.FileInputStream fis = new java.io.FileInputStream(photoFile)) {
                    byte[] buf = new byte[8192]; int n;
                    while ((n = fis.read(buf)) != -1) os.write(buf, 0, n);
                }

                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    values.clear();
                    values.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0);
                    getContentResolver().update(uri, values, null, null);
                }

                // Get the actual file path from MediaStore
                String filePath = null;
                try (android.database.Cursor cursor = getContentResolver().query(
                        uri,
                        new String[]{android.provider.MediaStore.Images.Media.DATA},
                        null, null, null)) {
                    if (cursor != null && cursor.moveToFirst()) {
                        filePath = cursor.getString(0);
                    }
                }

                Timber.d("MediaStore path: %s", filePath);

                // Delete temp file
                photoFile.delete();

                Intent result = new Intent();
                Bundle responses = new Bundle();
                // Return file path if available, otherwise content URI string
                String photoValue = filePath != null ? filePath : uri.toString();
                responses.putString("face_photo_uri", photoValue);
                result.putExtra("odk_intent_bundle", responses);
                result.putExtra("odk_intent_data", photoValue);
                setResult(RESULT_OK, result);
                Toast.makeText(this, "Photo captured successfully ✓", Toast.LENGTH_SHORT).show();
                finish();
                return;
            }
        } catch (Exception e) {
            Timber.e(e, "MediaStore insert failed");
        }

        // Fallback: return original file path
        Intent result = new Intent();
        Bundle responses = new Bundle();
        responses.putString("face_photo_uri", photoFile.getAbsolutePath());
        result.putExtra("odk_intent_bundle", responses);
        result.putExtra("odk_intent_data", photoFile.getAbsolutePath());
        setResult(RESULT_OK, result);
        Toast.makeText(this, "Photo captured successfully ✓", Toast.LENGTH_SHORT).show();
        finish();
    }

    private void retake(String msg) {
        captured = false;
        capturedFile = null;
        new AlertDialog.Builder(this)
            .setTitle("Photo Not Accepted")
            .setMessage(msg)
            .setCancelable(false)
            .setPositiveButton("Try Again", (d, w) -> {
                overlayView.setState(FaceOverlayView.State.IDLE, null);
                resetSteady();
                bindCam();
            }).show();
    }

    public void onCancelClicked(View v) {
        cancelAutoCapture();
        setResult(RESULT_CANCELED);
        finish();
    }

    // ── Image quality helpers ─────────────────────────────────────
    private float blur(Bitmap src) {
        int w = src.getWidth(), h = src.getHeight(), cs = Math.min(300, Math.min(w, h));
        int[] px = new int[cs * cs];
        src.getPixels(px, 0, cs, (w - cs) / 2, (h - cs) / 2, cs, cs);
        float[] g = new float[px.length];
        for (int i = 0; i < px.length; i++) {
            int p = px[i];
            g[i] = 0.299f * ((p >> 16) & 0xFF) + 0.587f * ((p >> 8) & 0xFF) + 0.114f * (p & 0xFF);
        }
        float sum = 0; int cnt = 0;
        for (int r = 1; r < cs - 1; r++) for (int c = 1; c < cs - 1; c++) {
            int idx = r * cs + c;
            float l = g[idx - cs] + g[idx + cs] + g[idx - 1] + g[idx + 1] - 4 * g[idx];
            sum += l * l; cnt++;
        }
        return cnt > 0 ? sum / cnt : 0;
    }

    private float brightness(Bitmap src) {
        int w = src.getWidth(), h = src.getHeight(); long t = 0; int cnt = 0;
        for (int y = 0; y < h; y += 4) for (int x = 0; x < w; x += 4) {
            int p = src.getPixel(x, y);
            t += ((p >> 16 & 0xFF) + (p >> 8 & 0xFF) + (p & 0xFF)) / 3; cnt++;
        }
        return cnt > 0 ? (float) t / cnt : 0;
    }

    @Nullable
    private File makeFile() {
        try {
            // Use private cache dir — always writable, no permissions needed
            File dir = getCacheDir();
            if (!dir.exists()) dir.mkdirs();
            String s = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
            return new File(dir, "FACE_" + caseId + "_" + s + ".jpg");
        } catch (Exception e) { Timber.e(e, "makeFile failed"); return null; }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        cancelAutoCapture();
        if (executor != null) executor.shutdown();
    }
}
