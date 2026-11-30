package com.smpn1tualang.cbtexam;

import android.Manifest;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.google.android.material.card.MaterialCardView;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import java.util.Arrays;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private int pendingAction = 0;
    private AlertDialog floatingWarningDialog;

    // Khusus kata kunci aplikasi jenis FLOATING (jendela mengambang)
    private final List<String> floatingKeywords = Arrays.asList(
            "floating", "floatapp", "floatingapps", "floatingbrowser",
            "floatingwindow", "floatingnotes", "minibrowser", "multiwindow"
    );

    private final ActivityResultLauncher<ScanOptions> qrLauncher = registerForActivityResult(
            new ScanContract(),
            result -> {
                if (result.getContents() != null) {
                    bukaHalamanUjian(result.getContents());
                } else {
                    Toast.makeText(this, "Scan dibatalkan", Toast.LENGTH_SHORT).show();
                }
            }
    );

    private final ActivityResultLauncher<String> requestCameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    if (pendingAction == 1) {
                        mulaiScanQr();
                    } else if (pendingAction == 2) {
                        tampilkanDialogInputLink();
                    }
                } else {
                    Toast.makeText(this, "Izin kamera wajib diaktifkan untuk pengawasan ujian!", Toast.LENGTH_LONG).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setContentView(R.layout.activity_main);

        ImageView imgLogo = findViewById(R.id.imgLogo);
        try {
            Glide.with(this)
                    .load("https://smpn1tualang.sch.id/images/aplikasi/logo.png")
                    .placeholder(R.drawable.logo_sekolah)
                    .error(R.drawable.logo_sekolah)
                    .into(imgLogo);
        } catch (Exception ignored) {
        }

        MaterialCardView btnScanQr = findViewById(R.id.btnScanQr);
        MaterialCardView btnInputLink = findViewById(R.id.btnInputLink);
        MaterialCardView btnBantuan = findViewById(R.id.btnBantuan);

        btnScanQr.setOnClickListener(v -> {
            if (periksaDanBlokirAplikasiFloating()) return;
            if (!cekIzinMatikanNotifikasi()) return;
            pendingAction = 1;
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED) {
                mulaiScanQr();
            } else {
                requestCameraPermissionLauncher.launch(Manifest.permission.CAMERA);
            }
        });

        btnInputLink.setOnClickListener(v -> {
            if (periksaDanBlokirAplikasiFloating()) return;
            if (!cekIzinMatikanNotifikasi()) return;
            pendingAction = 2;
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED) {
                tampilkanDialogInputLink();
            } else {
                requestCameraPermissionLauncher.launch(Manifest.permission.CAMERA);
            }
        });

        btnBantuan.setOnClickListener(v -> tampilkanDialogBantuan());
    }

    @Override
    protected void onResume() {
        super.onResume();
        periksaDanBlokirAplikasiFloating();
    }

    /**
     * Memeriksa izin Do Not Disturb agar aplikasi bisa mematikan semua notifikasi HP selama ujian.
     */
    private boolean cekIzinMatikanNotifikasi() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && !nm.isNotificationPolicyAccessGranted()) {
                new AlertDialog.Builder(this)
                        .setTitle("IZIN BLOKIR NOTIFIKASI")
                        .setMessage("Aplikasi membutuhkan izin 'Jangan Ganggu' untuk mematikan semua notifikasi HP selama ujian berlangsung.\n\nSilakan aktifkan izin untuk CBT EXAM SMPN 1 TUALANG.")
                        .setCancelable(false)
                        .setPositiveButton("AKTIFKAN SEKARANG", (dialog, which) -> {
                            try {
                                Intent intent = new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);
                                startActivity(intent);
                            } catch (Exception e) {
                                Toast.makeText(this, "Buka pengaturan Jangan Ganggu secara manual", Toast.LENGTH_SHORT).show();
                            }
                        })
                        .setNegativeButton("BATAL", null)
                        .show();
                return false;
            }
        }
        return true;
    }

    /**
     * Memindai HANYA aplikasi jenis FLOATING yang terpasang di HP siswa.
     */
    private boolean periksaDanBlokirAplikasiFloating() {
        PackageManager pm = getPackageManager();
        List<PackageInfo> installedPackages = pm.getInstalledPackages(0);

        String detectedAppName = null;
        String detectedPackageName = null;

        for (PackageInfo pkgInfo : installedPackages) {
            ApplicationInfo appInfo = pkgInfo.applicationInfo;
            if (appInfo == null) continue;

            // Abaikan aplikasi sistem bawaan HP dan aplikasi CBT ini sendiri
            boolean isSystemApp = (appInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            if (isSystemApp || pkgInfo.packageName.equals(getPackageName())) {
                continue;
            }

            String pkgLower = pkgInfo.packageName.toLowerCase();
            String labelLower = pm.getApplicationLabel(appInfo).toString().toLowerCase();

            // Deteksi spesifik hanya aplikasi jenis floating
            for (String kw : floatingKeywords) {
                if (pkgLower.contains(kw) || labelLower.contains(kw)) {
                    detectedAppName = pm.getApplicationLabel(appInfo).toString();
                    detectedPackageName = pkgInfo.packageName;
                    break;
                }
            }

            if (detectedPackageName != null) {
                break;
            }
        }

        if (detectedPackageName != null) {
            tampilkanPeringatanUninstall(detectedAppName, detectedPackageName);
            return true;
        } else {
            if (floatingWarningDialog != null && floatingWarningDialog.isShowing()) {
                floatingWarningDialog.dismiss();
            }
            return false;
        }
    }

    private void tampilkanPeringatanUninstall(String appName, String packageName) {
        if (floatingWarningDialog != null && floatingWarningDialog.isShowing()) {
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("APLIKASI FLOATING TERDETEKSI!");
        builder.setMessage("Ditemukan aplikasi jenis floating di HP Anda:\n\n" +
                "• Nama Aplikasi: " + appName + "\n" +
                "• Paket: " + packageName + "\n\n" +
                "Harap UNINSTALL aplikasi floating tersebut terlebih dahulu agar aplikasi CBT EXAM dapat dibuka.");
        builder.setCancelable(false);

        builder.setPositiveButton("UNINSTALL SEKARANG", (dialog, which) -> {
            Intent intent = new Intent(Intent.ACTION_DELETE);
            intent.setData(Uri.parse("package:" + packageName));
            startActivity(intent);
        });

        builder.setNegativeButton("KELUAR APLIKASI", (dialog, which) -> finishAffinity());

        floatingWarningDialog = builder.create();
        floatingWarningDialog.show();
    }

    private void mulaiScanQr() {
        try {
            ScanOptions options = new ScanOptions();
            options.setPrompt("Arahkan kamera ke QR Code Ujian dari Guru Pengawas");
            options.setBeepEnabled(true);
            options.setOrientationLocked(true);
            options.setCaptureActivity(QrScannerActivity.class);
            qrLauncher.launch(options);
        } catch (Exception e) {
            Toast.makeText(this, "Gagal membuka kamera: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void tampilkanDialogInputLink() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Masukkan Link Ujian");

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 12);

        final EditText inputUrl = new EditText(this);
        inputUrl.setHint("https://...");
        inputUrl.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_URI
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        inputUrl.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        inputUrl.setSaveEnabled(false);
        inputUrl.setText("");

        layout.addView(inputUrl);
        builder.setView(layout);

        builder.setPositiveButton("MASUK UJIAN", (dialog, which) -> {
            String url = inputUrl.getText().toString().trim();
            inputUrl.setText("");
            if (!url.isEmpty()) {
                if (!url.startsWith("http://") && !url.startsWith("https://")) {
                    url = "https://" + url;
                }
                bukaHalamanUjian(url);
            } else {
                Toast.makeText(this, "Link ujian tidak boleh kosong!", Toast.LENGTH_SHORT).show();
            }
        });

        builder.setNegativeButton("BATAL", (dialog, which) -> {
            inputUrl.setText("");
            dialog.cancel();
        });

        builder.show();
    }

    private void tampilkanDialogBantuan() {
        String infoPembuat = "CBT EXAM BROWSER dibuat untuk tujuan mempermudah dalam melaksanakan sistem ujian yang transparan dan jujur.\n\n" +
                "Aplikasi ini dibuat oleh :\n" +
                "TRI SUTRISNO, S.Kom\n" +
                "Guru SMP Negeri 1 Tualang\n" +
                "trisutrisno79@guru.smp.belajar.id\n" +
                "+6281276534734";

        new AlertDialog.Builder(this)
                .setTitle("Tentang Aplikasi & Bantuan")
                .setIcon(R.drawable.logo_sekolah)
                .setMessage(infoPembuat)
                .setPositiveButton("TUTUP", null)
                .show();
    }

    private void bukaHalamanUjian(String url) {
        if (periksaDanBlokirAplikasiFloating()) return;
        if (!cekIzinMatikanNotifikasi()) return;
        Intent intent = new Intent(MainActivity.this, ExamActivity.class);
        intent.putExtra("EXAM_URL", url);
        startActivity(intent);
    }
}
