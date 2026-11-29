// Menghitung password otomatis setiap hari: (Tanggal x Bulan) + Tahun
    private String hitungPasswordHarian() {
        java.util.Calendar calendar = java.util.Calendar.getInstance();
        int tanggal = calendar.get(java.util.Calendar.DAY_OF_MONTH); // 1 - 31
        int bulan = calendar.get(java.util.Calendar.MONTH) + 1;       // 1 - 12 (Januari = 0, jadi +1)
        int tahun = calendar.get(java.util.Calendar.YEAR);            // misal: 2026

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

        com.google.android.material.textfield.TextInputEditText edtPassword =
                dialogView.findViewById(R.id.edtPasswordKeluar);
        com.google.android.material.button.MaterialButton btnBatal =
                dialogView.findViewById(R.id.btnBatalKeluar);
        com.google.android.material.button.MaterialButton btnKonfirmasi =
                dialogView.findViewById(R.id.btnKonfirmasiKeluar);

        btnKonfirmasi.setOnClickListener(v -> {
            String inputPass = edtPassword.getText() != null
                    ? edtPassword.getText().toString().trim() : "";
            String passwordHariIni = hitungPasswordHarian();

            if (passwordHariIni.equals(inputPass)) {
                isAuthorizedExit = true;
                isDialogShowing = false;
                dialog.dismiss();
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
