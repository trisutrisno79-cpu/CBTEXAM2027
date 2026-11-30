package com.smpn1tualang.cbtexam;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;

import java.util.Calendar;
import java.util.Collections;

public class ExamActivity extends AppCompatActivity {

    private RelativeLayout rootExamLayout;
    private WebView webView;
    private ProgressBar progressBar;
    private TextView txtBattery;
    private ImageView iconBattery, iconNetwork;
    private LinearLayout overlayBlocker;
    private MaterialCardView cardFrontCamera;
    private TextureView textureFrontCamera;

    private CameraDevice cameraDevice;
    private CameraCaptureSession cameraCaptureSession;
    private ToneGenerator toneGen;

    private boolean isAuthorizedExit = false;
    private boolean isDialogShowing = false;
    private boolean isExamUrlLoaded = false;
    private String pendingExamUrl = "";
    private int currentZoom = 100;
    private int previousInterruptionFilter = NotificationManager.INTERRUPTION_FILTER_ALL;

    private float dX, dY;
    private AlertDialog wajibSematDialog;

    private final Handler securityHandler = new Handler(Looper.getMainLooper());
    private final Runnable securityMonitorRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isAuthorizedExit && !isFinishing()) {
                sembunyikanNavigasiSistem();
                verifikasiStatusSematan();
                cekKeamananLayar();
                securityHandler.postDelayed(this, 700);
            }
        }
    };

    private final BroadcastReceiver systemStatusReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || intent.getAction() == null) return;
            String action = intent.getAction();
            if (Intent.ACTION_BATTERY_CHANGED.equals(action)) {
                int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                if (level >= 0 && scale > 0) {
                    int batteryPct = (int) ((level / (float) scale) * 100);
                    txtBattery.setText(batteryPct + "%");
                    if (batteryPct <= 20) {
                        ImageViewCompat.setImageTintList(iconBattery, ColorStateList.valueOf(Color.parseColor("#FF5252")));
                    } else {
                        ImageViewCompat.setImageTintList(iconBattery, ColorStateList.valueOf(Color.parseColor("#A5D6A7")));
                    }
                }
            } else if (ConnectivityManager.CONNECTIVITY_ACTION.equals(action)) {
                updateNetworkStatus();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setFlags(
                WindowManager.LayoutParams.FLAG_SECURE | WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_SECURE | WindowManager.LayoutParams.FLAG_FULLSCREEN
        );
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        cerahkanLayarMaksimal();
        matikanSemuaNotifikasi();
        setContentView(R.layout.activity_exam);
        sembunyikanNavigasiSistem();

        try {
            toneGen = new ToneGenerator(AudioManager.STREAM_MUSIC, 100);
        } catch (Exception ignored) {
            toneGen = null;
        }

        maksimalkanVolume();

        rootExamLayout = findViewById(R.id.rootExamLayout);
        webView = findViewById(R.id.webViewExam);
        progressBar = findViewById(R.id.progressBar);
        txtBattery = findViewById(R.id.txtBattery);
        iconBattery = findViewById(R.id.iconBattery);
        iconNetwork = findViewById(R.id.iconNetwork);
        overlayBlocker = findViewById(R.id.overlayBlocker);
        cardFrontCamera = findViewById(R.id.cardFrontCamera);
        textureFrontCamera = findViewById(R.id.textureFrontCamera);
        ImageButton btnRefresh = findViewById(R.id.btnRefresh);
        Button btnExit = findViewById(R.id.btnExit);
        ImageButton btnZoomIn = findViewById(R.id.btnZoomIn);
        ImageButton btnZoomOut = findViewById(R.id.btnZoomOut);

        webView.setVisibility(View.INVISIBLE);

        konfigurasiWebView();
        updateNetworkStatus();
        siapkanKameraDepan();
        aktifkanGeserKameraPengawas();

        pendingExamUrl = getIntent().getStringExtra("EXAM_URL");

        btnRefresh.setOnClickListener(v -> {
            if (webView != null && isAppPinned()) webView.reload();
        });

        btnExit.setOnClickListener(v -> {
            bunyikanAlarmPeringatan();
            tampilkanDialogKeluar();
        });

        btnZoomIn.setOnClickListener(v -> {
            if (currentZoom < 200 && webView != null) {
                currentZoom += 10;
                webView.getSettings().setTextZoom(currentZoom);
            }
        });

        btnZoomOut.setOnClickListener(v -> {
            if (currentZoom > 60 && webView != null) {
                currentZoom -= 10;
                webView.getSettings().setTextZoom(currentZoom);
            }
        });

        aktifkanSematanLayar();
    }

    // --- MATIKAN SEMUA NOTIFIKASI HP (TOTAL SILENCE / DND) ---
    private void matikanSemuaNotifikasi() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null && nm.isNotificationPolicyAccessGranted()) {
                    previousInterruptionFilter = nm.getCurrentInterruptionFilter();
                    nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE);
                }
            }
            sendBroadcast(new Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS));
        } catch (Exception ignored) {
        }
    }

    private void pulihkanNotifikasi() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null && nm.isNotificationPolicyAccessGranted()) {
                    nm.setInterruptionFilter(previousInterruptionFilter);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private boolean isAppPinned() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            return am != null && am.getLockTaskModeState() != ActivityManager.LOCK_TASK_MODE_NONE;
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            return am != null && am.isInLockTaskMode();
        }
        return true;
    }

    private void aktifkanSematanLayar() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            try {
                startLockTask();
            } catch (Exception ignored) {
            }
        }
    }

    private void verifikasiStatusSematan() {
        if (isAuthorizedExit) return;

        if (isAppPinned()) {
            if (wajibSematDialog != null && wajibSematDialog.isShowing()) {
                wajibSematDialog.dismiss();
            }
            if (webView.getVisibility() != View.VISIBLE) {
                webView.setVisibility(View.VISIBLE);
            }
            if (!isExamUrlLoaded && pendingExamUrl != null && !pendingExamUrl.isEmpty()) {
                isExamUrlLoaded = true;
                webView.loadUrl(pendingExamUrl);
            }
        } else {
            if (webView.getVisibility() == View.VISIBLE) {
                webView.setVisibility(View.INVISIBLE);
            }
            if (hasWindowFocus() && !isDialogShowing) {
                tampilkanDialogWajibSemat();
            }
        }
    }

    private void tampilkanDialogWajibSemat() {
        if (wajibSematDialog != null && wajibSematDialog.isShowing()) return;

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("WAJIB SEMATKAN LAYAR!");
        builder.setMessage("Aplikasi CBT EXAM tidak dapat dibuka jika layar tidak disematkan.\n\n" +
                "Silakan tekan tombol 'SEMATKAN SEKARANG' lalu pilih 'Oke / Mengerti' pada konfirmasi sistem.");
        builder.setCancelable(false);

        builder.setPositiveButton("SEMATKAN SEKARANG", (dialog, which) -> {
            dialog.dismiss();
            aktifkanSematanLayar();
        });

        builder.setNegativeButton("KEMBALI", (dialog, which) -> {
            isAuthorizedExit = true;
            pulihkanNotifikasi();
            dialog.dismiss();
            finish();
        });

        wajibSematDialog = builder.create();
        wajibSematDialog.show();
    }

    private void cerahkanLayarMaksimal() {
        try {
            WindowManager.LayoutParams layoutParams = getWindow().getAttributes();
            layoutParams.screenBrightness = 1.0f;
            getWindow().setAttributes(layoutParams);
        } catch (Exception ignored) {
        }
    }

    private void sembunyikanNavigasiSistem() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowInsetsController controller = getWindow().getInsetsController();
                if (controller != null) {
                    controller.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                    controller.setSystemBarsBehavior(
                            WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    );
                }
            } else {
                View decorView = getWindow().getDecorView();
                decorView.setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_FULLSCREEN
                );
            }
        } catch (Exception ignored) {
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private void aktifkanGeserKameraPengawas() {
        cardFrontCamera.setOnTouchListener((view, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    dX = view.getX() - event.getRawX();
                    dY = view.getY() - event.getRawY();
                    return true;

                case MotionEvent.ACTION_MOVE:
                    float newX = event.getRawX() + dX;
                    float newY = event.getRawY() + dY;

                    int maxWidth = rootExamLayout.getWidth() - view.getWidth();
                    int maxHeight = rootExamLayout.getHeight() - view.getHeight();

                    if (newX < 0) newX = 0;
                    if (newX > maxWidth) newX = maxWidth;
                    if (newY < 0) newY = 0;
                    if (newY > maxHeight) newY = maxHeight;

                    view.setX(newX);
                    view.setY(newY);
                    return true;

                default:
                    return false;
            }
        });
    }

    private void siapkanKameraDepan() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            cardFrontCamera.setVisibility(View.GONE);
            return;
        }

        textureFrontCamera.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override
            public void onSurfaceTextureAvailable(@NonNull SurfaceTexture surface, int width, int height) {
                bukaKameraDepan();
            }

            @Override
            public void onSurfaceTextureSizeChanged(@NonNull SurfaceTexture surface, int width, int height) {
            }

            @Override
            public boolean onSurfaceTextureDestroyed(@NonNull SurfaceTexture surface) {
                tutupKameraDepan();
                return true;
            }

            @Override
            public void onSurfaceTextureUpdated(@NonNull SurfaceTexture surface) {
            }
        });
    }

    private void bukaKameraDepan() {
        try {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    != PackageManager.PERMISSION_GRANTED) {
                return;
            }
            CameraManager manager = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            if (manager == null) return;

            String frontCameraId = null;
            for (String cameraId : manager.getCameraIdList()) {
                CameraCharacteristics characteristics = manager.getCameraCharacteristics(cameraId);
                Integer facing = characteristics.get(CameraCharacteristics.LENS_FACING);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_FRONT) {
                    frontCameraId = cameraId;
                    break;
                }
            }

            if (frontCameraId == null) {
                cardFrontCamera.setVisibility(View.GONE);
                return;
            }

            manager.openCamera(frontCameraId, new CameraDevice.StateCallback() {
                @Override
                public void onOpened(@NonNull CameraDevice camera) {
                    cameraDevice = camera;
                    mulaiPreviewKamera();
                }

                @Override
                public void onDisconnected(@NonNull CameraDevice camera) {
                    tutupKameraDepan();
                }

                @Override
                public void onError(@NonNull CameraDevice camera, int error) {
                    tutupKameraDepan();
                }
            }, securityHandler);
        } catch (Exception e) {
            cardFrontCamera.setVisibility(View.GONE);
        }
    }

    private void mulaiPreviewKamera() {
        try {
            if (cameraDevice == null || !textureFrontCamera.isAvailable()) return;
            SurfaceTexture texture = textureFrontCamera.getSurfaceTexture();
            if (texture == null) return;

            texture.setDefaultBufferSize(320, 240);
            Surface surface = new Surface(texture);

            final CaptureRequest.Builder previewRequestBuilder =
                    cameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            previewRequestBuilder.addTarget(surface);

            cameraDevice.createCaptureSession(Collections.singletonList(surface),
                    new CameraCaptureSession.StateCallback() {
                        @Override
                        public void onConfigured(@NonNull CameraCaptureSession session) {
                            if (cameraDevice == null) return;
                            cameraCaptureSession = session;
                            try {
                                previewRequestBuilder.set(CaptureRequest.CONTROL_AF_MODE,
                                        CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
                                cameraCaptureSession.setRepeatingRequest(previewRequestBuilder.build(), null, securityHandler);
                            } catch (Exception ignored) {
                            }
                        }

                        @Override
                        public void onConfigureFailed(@NonNull CameraCaptureSession session) {
                        }
                    }, securityHandler);
        } catch (Exception ignored) {
        }
    }

    private void tutupKameraDepan() {
        try {
            if (cameraCaptureSession != null) {
                cameraCaptureSession.close();
                cameraCaptureSession = null;
            }
            if (cameraDevice != null) {
                cameraDevice.close();
                cameraDevice = null;
            }
        } catch (Exception ignored) {
        }
    }

    private void cekKeamananLayar() {
        boolean isFloatingOrSplit = false;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            if (isInMultiWindowMode() || isInPictureInPictureMode()) {
                isFloatingOrSplit = true;
            }
        }

        boolean isWajibSematOpen = wajibSematDialog != null && wajibSematDialog.isShowing();
        if (!hasWindowFocus() && !isDialogShowing && !isWajibSematOpen && isAppPinned()) {
            isFloatingOrSplit = true;
        }

        if (isFloatingOrSplit) {
            try {
                sendBroadcast(new Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS));
            } catch (Exception ignored) {
            }

            overlayBlocker.setVisibility(View.VISIBLE);
            bunyikanAlarmPeringatan();

            try {
                ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
                if (am != null) {
                    am.moveTaskToFront(getTaskId(), ActivityManager.MOVE_TASK_WITH_HOME);
                }
            } catch (Exception ignored) {
            }
        } else {
            if (overlayBlocker.getVisibility() == View.VISIBLE) {
                overlayBlocker.setVisibility(View.GONE);
            }
        }
    }

    @Override
    public void onMultiWindowModeChanged(boolean isInMultiWindowMode, Configuration newConfig) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig);
        if (isInMultiWindowMode && !isAuthorizedExit) {
            overlayBlocker.setVisibility(View.VISIBLE);
            bunyikanAlarmPeringatan();
        }
    }

    private void konfigurasiWebView() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        }

        settings.setUserAgentString("10403445@");

        webView.setLongClickable(false);
        webView.setOnLongClickListener(v -> true);
        webView.setHapticFeedbackEnabled(false);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                try {
                    view.evaluateJavascript(
                            "document.documentElement.style.webkitUserSelect='none';" +
                            "document.documentElement.style.userSelect='none';" +
                            "document.addEventListener('copy', function(e){ e.preventDefault(); });",
                            null
                    );
                } catch (Exception ignored) {
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progressBar.setProgress(newProgress);
                progressBar.setVisibility(newProgress == 100 ? View.GONE : View.VISIBLE);
            }
        });
    }

    private void maksimalkanVolume() {
        try {
            AudioManager audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (audioManager != null) {
                int maxMusic = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                int maxAlarm = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM);
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxMusic, 0);
                audioManager.setStreamVolume(AudioManager.STREAM_ALARM, maxAlarm, 0);
            }
        } catch (Exception ignored) {
        }
    }

    private void bunyikanAlarmPeringatan() {
        try {
            maksimalkanVolume();
            if (toneGen != null) {
                toneGen.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 800);
            }
        } catch (Exception ignored) {
        }
    }

    // Password harian: (Tanggal x Bulan) + Tahun
    private String hitungPasswordHarian() {
        Calendar calendar = Calendar.getInstance();
        int tanggal = calendar.get(Calendar.DAY_OF_MONTH);
        int bulan = calendar.get(Calendar.MONTH) + 1;
        int tahun = calendar.get(Calendar.YEAR);

        int hasil = (tanggal * bulan) + tahun;
        return String.valueOf(hasil);
    }

    private void tampilkanDialogKeluar() {
        if (isDialogShowing || isFinishing()) return;
        isDialogShowing = true;

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_keluar, null);
        builder.setView(dialogView);
        builder.setCancelable(false);

        final AlertDialog dialog = builder.create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        TextInputEditText edtPassword = dialogView.findViewById(R.id.edtPasswordKeluar);
        MaterialButton btnBatal = dialogView.findViewById(R.id.btnBatalKeluar);
        MaterialButton btnKonfirmasi = dialogView.findViewById(R.id.btnKonfirmasiKeluar);

        btnKonfirmasi.setOnClickListener(v -> {
            String inputPass = edtPassword.getText() != null
                    ? edtPassword.getText().toString().trim() : "";
            String passwordHariIni = hitungPasswordHarian();

            if (passwordHariIni.equals(inputPass)) {
                isAuthorizedExit = true;
                isDialogShowing = false;
                dialog.dismiss();
                pulihkanNotifikasi();
                tutupKameraDepan();
                securityHandler.removeCallbacks(securityMonitorRunnable);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    try {
                        stopLockTask();
                    } catch (Exception ignored) {
                    }
                }
                finishAffinity();
            } else {
                bunyikanAlarmPeringatan();
                edtPassword.setError("Password salah!");
                edtPassword.setText("");
                Toast.makeText(this, "PASSWORD SALAH! Akses keluar ditolak.", Toast.LENGTH_LONG).show();
            }
        });

        btnBatal.setOnClickListener(v -> {
            isDialogShowing = false;
            sembunyikanNavigasiSistem();
            dialog.dismiss();
        });

        dialog.setOnDismissListener(d -> {
            isDialogShowing = false;
            sembunyikanNavigasiSistem();
        });

        dialog.show();
    }

    private void updateNetworkStatus() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo activeNetwork = cm != null ? cm.getActiveNetworkInfo() : null;
            boolean isConnected = activeNetwork != null && activeNetwork.isConnectedOrConnecting();

            if (isConnected) {
                iconNetwork.setImageResource(R.drawable.ic_network_online);
            } else {
                iconNetwork.setImageResource(R.drawable.ic_network_offline);
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (!isAuthorizedExit) {
            bunyikanAlarmPeringatan();
            Toast.makeText(this, "Dilarang menekan tombol perangkat saat ujian!", Toast.LENGTH_SHORT).show();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public void onBackPressed() {
        bunyikanAlarmPeringatan();
        tampilkanDialogKeluar();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            sembunyikanNavigasiSistem();
            verifikasiStatusSematan();
        }
        cekKeamananLayar();
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (!isAuthorizedExit) {
            bunyikanAlarmPeringatan();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        cerahkanLayarMaksimal();
        matikanSemuaNotifikasi();
        sembunyikanNavigasiSistem();
        maksimalkanVolume();
        updateNetworkStatus();
        securityHandler.post(securityMonitorRunnable);
        if (textureFrontCamera.isAvailable() && cameraDevice == null) {
            bukaKameraDepan();
        }
        try {
            IntentFilter filter = new IntentFilter();
            filter.addAction(Intent.ACTION_BATTERY_CHANGED);
            filter.addAction(ConnectivityManager.CONNECTIVITY_ACTION);
            registerReceiver(systemStatusReceiver, filter);
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        tutupKameraDepan();
        securityHandler.removeCallbacks(securityMonitorRunnable);
        try {
            unregisterReceiver(systemStatusReceiver);
        } catch (Exception ignored) {
        }

        if (!isAuthorizedExit && !isDialogShowing) {
            bunyikanAlarmPeringatan();
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                if (!isAuthorizedExit && !isFinishing()) {
                    try {
                        ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
                        if (am != null) {
                            am.moveTaskToFront(getTaskId(), ActivityManager.MOVE_TASK_WITH_HOME);
                        }
                    } catch (Exception ignored) {
                    }
                }
            }, 300);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        pulihkanNotifikasi();
        tutupKameraDepan();
        securityHandler.removeCallbacks(securityMonitorRunnable);
        if (toneGen != null) {
            try {
                toneGen.release();
            } catch (Exception ignored) {
            }
            toneGen = null;
        }
    }
}
