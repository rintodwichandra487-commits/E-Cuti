package com.example.e_cuti;

import android.app.DatePickerDialog;
import android.app.ProgressDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.util.Log;
import android.view.View;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import com.google.firebase.storage.UploadTask;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;


public class FormCutiActivity extends AppCompatActivity {

    private static final String TAG = "FormCutiActivity";

    // ===== UI VIEWS =====
    private Spinner spJenisCuti;
    private EditText etTanggalMulai, etTanggalSelesai, etAlasan;
    private TextView tvTotalHari, tvFileName, tvFileSize, tvBatasMaksimal, tvBadgeDokumen, tvUploadPct;
    private Button btnBatal, btnKirim;
    private LinearLayout llUploadDokumen, llPilihFile, llFilePreview, llUploadProgress;
    private ImageView btnHapusDokumen, ivFileTypeIcon;
    private ProgressBar pbUpload;

    // ===== STATE =====
    private int maxHariCuti = 12;
    private final SimpleDateFormat uiFormat = new SimpleDateFormat("dd-MM-yyyy", new Locale("id", "ID"));
    private final SimpleDateFormat apiFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH);

    private String tglMulaiAPI = "";
    private String tglSelesaiAPI = "";
    private Uri fileUri = null;
    private String fileName = "";
    private String userRole = "";
    private String idUser = "";
    private String namaUser = "";
    private String nipUser = "";
    private int sisaKuotaAktual = 0;

    // Edit Mode
    private boolean isEditMode = false;
    private String editCutiId = "";
    private String existingFileUrl = "";

    // History untuk cek konflik tanggal
    private final List<Map<String, Date>> listCutiSaya = new ArrayList<>();

    // ===== FIREBASE =====
    private DatabaseReference mDatabase;

    // ===== LAUNCHERS =====
    private ActivityResultLauncher<Intent> filePickerLauncher;
    private ProgressDialog progressDialog;

    // ===== LIFECYCLE =====

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_form_cuti);

        // Firebase
        mDatabase = FirebaseDatabase.getInstance().getReference();

        // Session
        SharedPreferences prefs = getSharedPreferences("E_CUTI_PREFS", MODE_PRIVATE);
        idUser   = getIntent().getStringExtra("id_user");
        namaUser = getIntent().getStringExtra("nama");
        nipUser  = prefs.getString("nip", "");
        userRole = prefs.getString("role", "");

        if (idUser == null || idUser.isEmpty()) {
            Toast.makeText(this, "Sesi habis, silakan login kembali.", Toast.LENGTH_SHORT).show();
            redirectToLogin();
            return;
        }

        bindViews();
        setupProgressDialog();
        setupFilePicker();
        setupSpinner();
        setupDatePickers();
        setupButtons();
        loadEditModeData();

        // Fetch data kuota & history
        fetchUserQuota();
        fetchUserCutiHistory();
    }

    // ===== BIND VIEWS =====

    private void bindViews() {
        spJenisCuti       = findViewById(R.id.spJenisCuti);
        etTanggalMulai    = findViewById(R.id.etTanggalMulai);
        etTanggalSelesai  = findViewById(R.id.etTanggalSelesai);
        etAlasan          = findViewById(R.id.etAlasan);
        tvTotalHari       = findViewById(R.id.tvTotalHari);
        tvFileName        = findViewById(R.id.tvFileName);
        tvFileSize        = findViewById(R.id.tvFileSize);
        tvBatasMaksimal   = findViewById(R.id.tvBatasMaksimal);
        tvBadgeDokumen    = findViewById(R.id.tvBadgeDokumen);
        tvUploadPct       = findViewById(R.id.tvUploadPct);
        btnBatal          = findViewById(R.id.btnBatal);
        btnKirim          = findViewById(R.id.btnKirim);
        llUploadDokumen   = findViewById(R.id.llUploadDokumen);
        llPilihFile       = findViewById(R.id.llPilihFile);
        llFilePreview     = findViewById(R.id.llFilePreview);
        llUploadProgress  = findViewById(R.id.llUploadProgress);
        btnHapusDokumen   = findViewById(R.id.btnHapusDokumen);
        ivFileTypeIcon    = findViewById(R.id.ivFileTypeIcon);
        pbUpload          = findViewById(R.id.pbUpload);

        btnHapusDokumen.setOnClickListener(v -> hapusDokumen());
        llPilihFile.setOnClickListener(v -> pickFile());
    }

    private void setupProgressDialog() {
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage("Sedang mengirim pengajuan...");
        progressDialog.setCancelable(false);
    }

    // ===== FILE PICKER =====

    /**
     * Mendaftarkan launcher file picker.
     * Mendukung PDF, JPG, PNG.
     */
    private void setupFilePicker() {
        filePickerLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri selectedUri = result.getData().getData();
                    if (selectedUri != null) {
                        fileUri = selectedUri;
                        prosesFileTerpilih(fileUri);
                    }
                }
            }
        );
    }

    private void pickFile() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/pdf", "image/jpeg", "image/png"});
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        filePickerLauncher.launch(Intent.createChooser(intent, "Pilih Dokumen Pendukung"));
    }

    /**
     * Memproses file yang dipilih: ambil nama, ukuran, dan tampilkan preview card.
     */
    private void prosesFileTerpilih(Uri uri) {
        String displayName = "lampiran_" + System.currentTimeMillis();
        long fileSize = 0;

        Cursor cursor = getContentResolver().query(uri, null, null, null, null);
        if (cursor != null && cursor.moveToFirst()) {
            int nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
            int sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE);
            if (nameIndex != -1) displayName = cursor.getString(nameIndex);
            if (sizeIndex != -1) fileSize = cursor.getLong(sizeIndex);
            cursor.close();
        }

        // Validasi ukuran 5MB
        if (fileSize > 5 * 1024 * 1024) {
            Toast.makeText(this, "Ukuran file melebihi batas 5 MB!", Toast.LENGTH_LONG).show();
            fileUri = null;
            return;
        }

        fileName = displayName;

        // Tampilkan info file di preview card
        tvFileName.setText(fileName);
        tvFileSize.setText(formatFileSize(fileSize) + " · Siap diunggah");

        // Pilih icon berdasarkan tipe file
        String mimeType = getContentResolver().getType(uri);
        if (mimeType != null && mimeType.startsWith("image/")) {
            ivFileTypeIcon.setImageResource(android.R.drawable.ic_menu_gallery);
            ivFileTypeIcon.setColorFilter(Color.parseColor("#0A7B3E"));
        } else {
            ivFileTypeIcon.setImageResource(android.R.drawable.ic_input_get);
            ivFileTypeIcon.setColorFilter(Color.parseColor("#C62828"));
        }

        // Animasi transisi: sembunyikan drop zone, tampilkan preview
        llPilihFile.setVisibility(View.GONE);
        animateReveal(llFilePreview);
    }

    private void hapusDokumen() {
        fileUri = null;
        fileName = "";
        existingFileUrl = "";

        // Reset UI
        llFilePreview.setVisibility(View.GONE);
        animateReveal(llPilihFile);
    }

    private void animateReveal(View view) {
        AlphaAnimation anim = new AlphaAnimation(0f, 1f);
        anim.setDuration(250);
        view.setVisibility(View.VISIBLE);
        view.startAnimation(anim);
    }

    private String formatFileSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.getDefault(), "%.1f KB", bytes / 1024.0);
        return String.format(Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    /**
     * Mengunggah file ke Cloudinary, lalu memanggil callback dengan URL download-nya (secure_url).
     */
    private void uploadFileKeStorage(Uri fileUri, OnUploadCompleteListener callback) {
        // Tampilkan progress bar
        llUploadProgress.setVisibility(View.VISIBLE);
        pbUpload.setProgress(0);
        tvUploadPct.setText("0%");

        com.cloudinary.android.MediaManager.get().upload(fileUri)
            .option("resource_type", "auto")
            .option("access_mode", "public")
            .callback(new com.cloudinary.android.callback.UploadCallback() {
                @Override
                public void onStart(String requestId) {
                    Log.d(TAG, "Cloudinary upload mulai...");
                }

                @Override
                public void onProgress(String requestId, long bytes, long totalBytes) {
                    double progress = (100.0 * bytes) / totalBytes;
                    int pct = (int) progress;
                    pbUpload.setProgress(pct);
                    tvUploadPct.setText(pct + "%");
                }

                @Override
                public void onSuccess(String requestId, Map resultData) {
                    llUploadProgress.setVisibility(View.GONE);
                    String url = (String) resultData.get("secure_url");
                    Log.d(TAG, "Upload Cloudinary berhasil: " + url);
                    callback.onSuccess(url);
                }

                @Override
                public void onError(String requestId, com.cloudinary.android.callback.ErrorInfo error) {
                    llUploadProgress.setVisibility(View.GONE);
                    Log.e(TAG, "Upload Cloudinary gagal: " + error.getDescription());
                    callback.onFailure("Gagal mengunggah file: " + error.getDescription());
                }

                @Override
                public void onReschedule(String requestId, com.cloudinary.android.callback.ErrorInfo error) {
                }
            })
            .dispatch();
    }

    /** Callback interface untuk upload async */
    interface OnUploadCompleteListener {
        void onSuccess(String downloadUrl);
        void onFailure(String errorMessage);
    }

    // ===== SUBMIT PENGAJUAN =====

    /**
     * Entry point validasi sebelum pengajuan dikirim.
     * Setelah validasi lolos, cek apakah ada file yang perlu diupload.
     */
    private void submitPengajuan() {
        String jenisCuti = spJenisCuti.getSelectedItem() != null
            ? spJenisCuti.getSelectedItem().toString() : "";
        String alasan = etAlasan.getText().toString().trim();

        // --- Validasi Dasar ---
        if (tglMulaiAPI.isEmpty() || tglSelesaiAPI.isEmpty() || alasan.isEmpty()) {
            Toast.makeText(this, "Harap lengkapi tanggal dan alasan cuti!", Toast.LENGTH_SHORT).show();
            return;
        }

        long diffInDays;
        try {
            Date dateMulai   = apiFormat.parse(tglMulaiAPI);
            Date dateSelesai = apiFormat.parse(tglSelesaiAPI);

            if (dateMulai == null || dateSelesai == null) {
                Toast.makeText(this, "Format tanggal tidak valid!", Toast.LENGTH_SHORT).show();
                return;
            }
            if (dateSelesai.before(dateMulai)) {
                Toast.makeText(this, "Tanggal Selesai harus setelah Tanggal Mulai!", Toast.LENGTH_SHORT).show();
                return;
            }

            // Cek konflik tanggal dengan cuti lain
            for (Map<String, Date> range : listCutiSaya) {
                Date rs = range.get("start");
                Date re = range.get("end");
                if (rs != null && re != null &&
                    dateMulai.compareTo(re) <= 0 && dateSelesai.compareTo(rs) >= 0) {
                    Toast.makeText(this, "Tanggal berbenturan dengan pengajuan cuti yang lain!", Toast.LENGTH_LONG).show();
                    return;
                }
            }

            diffInDays = hitungHariKerja(dateMulai, dateSelesai);

            if (diffInDays == 0) {
                Toast.makeText(this, "Tidak ada hari kerja di rentang tanggal tersebut!", Toast.LENGTH_SHORT).show();
                return;
            }
            if (diffInDays > maxHariCuti) {
                new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("Melebihi Batas")
                    .setMessage("Pengajuan gagal! Melebihi batas maksimal " + maxHariCuti + " hari.")
                    .setPositiveButton("OK", null).show();
                return;
            }
            if ("Cuti Tahunan".equalsIgnoreCase(jenisCuti) && diffInDays > sisaKuotaAktual) {
                new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("Kuota Tidak Mencukupi")
                    .setMessage("Sisa kuota Anda " + sisaKuotaAktual + " hari. Tidak dapat mengajukan " + diffInDays + " hari.")
                    .setPositiveButton("OK", null).show();
                return;
            }

        } catch (ParseException e) {
            Toast.makeText(this, "Gagal memproses tanggal!", Toast.LENGTH_SHORT).show();
            return;
        }

        // Cuti Sakit wajib lampiran
        if ("Cuti Sakit".equalsIgnoreCase(jenisCuti)) {
            boolean adaFile = fileUri != null || (isEditMode && existingFileUrl != null && !existingFileUrl.isEmpty());
            if (!adaFile) {
                Toast.makeText(this, "Cuti Sakit wajib melampirkan surat dokter!", Toast.LENGTH_LONG).show();
                return;
            }
        }

        // --- Proses Kirim ---
        setLoadingState(true);

        final long finalDiffInDays = diffInDays;
        final String finalJenisCuti = jenisCuti;
        final String finalAlasan = alasan;

        if (fileUri != null) {
            // Ada file baru → upload dulu ke Firebase Storage
            uploadFileKeStorage(fileUri, new OnUploadCompleteListener() {
                @Override
                public void onSuccess(String downloadUrl) {
                    ajukanCuti(finalJenisCuti, finalAlasan, finalDiffInDays, downloadUrl);
                }
                @Override
                public void onFailure(String errorMessage) {
                    setLoadingState(false);
                    Toast.makeText(FormCutiActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                }
            });
        } else {
            // Tidak ada file baru → langsung ajukan
            String urlToUse = isEditMode ? existingFileUrl : "";
            ajukanCuti(finalJenisCuti, finalAlasan, finalDiffInDays, urlToUse);
        }
    }

    // ===== FITUR 1: LOGIKA RUTE BYPASS DINAMIS =====

    /**
     * Method utama pengajuan cuti.
     * Menentukan status awal berdasarkan role pemohon & kondisi Sekjur:
     *
     *  ┌─────────────────────────────────────────────────────────────┐
     *  │ KAJUR    → Auto-Approve: status = "Disetujui"               │
     *  │ SEKJUR   → Bypass diri sendiri: status = "Menunggu Kajur"   │
     *  │ DOSEN    → Cek apakah Sekjur sedang cuti:                   │
     *  │            • Sekjur CUTI   → Bypass: "Menunggu Kajur"       │
     *  │            • Sekjur AKTIF  → Normal: "Menunggu Sekjur"      │
     *  └─────────────────────────────────────────────────────────────┘
     */
    private void ajukanCuti(String jenisCuti, String alasan, long diffInDays, String fileUrl) {

        // === KASUS 1: Pemohon adalah Kajur → Auto-Approve ===
        if ("kajur".equalsIgnoreCase(userRole)) {
            Log.d(TAG, "Pemohon adalah Kajur → Auto-Approve");
            saveDataToDatabase(jenisCuti, alasan, diffInDays, fileUrl, "Disetujui", true, false);
            return;
        }

        // === KASUS 2: Pemohon adalah Sekjur → Bypass verifikasi diri → langsung ke Kajur ===
        if ("sekjur".equalsIgnoreCase(userRole)) {
            Log.d(TAG, "Pemohon adalah Sekjur → Bypass Sekjur, langsung ke Kajur");
            saveDataToDatabase(jenisCuti, alasan, diffInDays, fileUrl, "Menunggu Kajur", false, false);
            return;
        }

        // === KASUS 3: Pemohon adalah Dosen/Tendik → Cek status Sekjur ===
        Log.d(TAG, "Pemohon adalah Dosen/Tendik → Mengecek status Sekjur...");
        cekStatusSekjurDanAjukan(jenisCuti, alasan, diffInDays, fileUrl);
    }

    /**
     * Mengecek apakah Sekjur sedang cuti aktif hari ini.
     * Jika ya → bypass Sekjur (langsung ke Kajur).
     * Jika tidak → alur normal (ke Sekjur dulu).
     */
    private void cekStatusSekjurDanAjukan(String jenisCuti, String alasan, long diffInDays, String fileUrl) {
        // Ambil user dengan role "sekjur"
        mDatabase.child("users").orderByChild("role").equalTo("sekjur")
            .addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(DataSnapshot dataSnapshot) {
                    String idSekjur = null;
                    for (DataSnapshot snap : dataSnapshot.getChildren()) {
                        idSekjur = snap.getKey();
                        break; // Ambil yang pertama ditemukan
                    }

                    if (idSekjur == null) {
                        // Sekjur tidak ditemukan di DB → alur normal ke Sekjur
                        Log.w(TAG, "Data Sekjur tidak ditemukan. Gunakan alur normal.");
                        saveDataToDatabase(jenisCuti, alasan, diffInDays, fileUrl, "Menunggu Sekjur", false, false);
                        return;
                    }

                    final String finalIdSekjur = idSekjur;

                    // Cek cuti aktif Sekjur hari ini
                    mDatabase.child("cuti_requests")
                        .orderByChild("id_user").equalTo(finalIdSekjur)
                        .addListenerForSingleValueEvent(new ValueEventListener() {
                            @Override
                            public void onDataChange(DataSnapshot snapshot) {
                                boolean sekjurSedangCuti = isSedangCutiHariIni(snapshot);

                                if (sekjurSedangCuti) {
                                    // BYPASS Sekjur → langsung ke Kajur
                                    Log.d(TAG, "Sekjur sedang cuti → Bypass, langsung ke Kajur");
                                    saveDataToDatabase(jenisCuti, alasan, diffInDays, fileUrl,
                                        "Menunggu Kajur", false, true);
                                } else {
                                    // Alur NORMAL → masuk ke Sekjur dulu
                                    Log.d(TAG, "Sekjur aktif → Alur normal ke Sekjur");
                                    saveDataToDatabase(jenisCuti, alasan, diffInDays, fileUrl,
                                        "Menunggu Sekjur", false, false);
                                }
                            }

                            @Override
                            public void onCancelled(DatabaseError error) {
                                Log.e(TAG, "Gagal cek status cuti Sekjur: " + error.getMessage());
                                // Fallback ke alur normal
                                saveDataToDatabase(jenisCuti, alasan, diffInDays, fileUrl,
                                    "Menunggu Sekjur", false, false);
                            }
                        });
                }

                @Override
                public void onCancelled(DatabaseError error) {
                    Log.e(TAG, "Gagal mengambil data Sekjur: " + error.getMessage());
                    saveDataToDatabase(jenisCuti, alasan, diffInDays, fileUrl, "Menunggu Sekjur", false, false);
                }
            });
    }

    /**
     * Memeriksa snapshot cuti seorang user, apakah ada cuti yang:
     * 1. Statusnya "Disetujui" / "Disetujui Kajur" / "Disetujui Sekjur"
     * 2. Tanggalnya mencakup hari ini
     *
     * @param cutiSnapshot semua cuti milik user yang diperiksa
     * @return true jika user sedang cuti hari ini
     */
    private boolean isSedangCutiHariIni(DataSnapshot cutiSnapshot) {
        String todayStr = apiFormat.format(new Date());

        for (DataSnapshot cutiDoc : cutiSnapshot.getChildren()) {
            String status     = cutiDoc.child("status").getValue(String.class);
            String tglMulai   = cutiDoc.child("tanggal_mulai").getValue(String.class);
            String tglSelesai = cutiDoc.child("tanggal_selesai").getValue(String.class);

            boolean statusDisetujui = status != null && (
                status.equalsIgnoreCase("Disetujui") ||
                status.equalsIgnoreCase("Disetujui Kajur") ||
                status.equalsIgnoreCase("Disetujui Sekjur")
            );

            if (statusDisetujui && tglMulai != null && tglSelesai != null) {
                // Cek apakah hari ini berada dalam rentang cuti
                // String comparison bekerja karena format "yyyy-MM-dd" bersifat lexicographically sortable
                if (todayStr.compareTo(tglMulai) >= 0 && todayStr.compareTo(tglSelesai) <= 0) {
                    return true;
                }
            }
        }
        return false;
    }

    // ===== SIMPAN DATA KE FIREBASE RTDB =====

    /**
     * Menyimpan data pengajuan cuti ke Firebase Realtime Database.
     *
     * @param statusAwal          Status yang sudah ditentukan oleh logika routing
     * @param isAutoApproveKajur  true jika kajur mengajukan sendiri (kurangi kuota langsung)
     * @param isBypassSekjur      true jika Sekjur dilewati (untuk logging / audit trail)
     */
    private void saveDataToDatabase(String jenisCuti, String alasan, long diffInDays,
                                    String fileUrl, String statusAwal,
                                    boolean isAutoApproveKajur, boolean isBypassSekjur) {
        DatabaseReference requestRef;
        if (isEditMode && editCutiId != null && !editCutiId.isEmpty()) {
            requestRef = mDatabase.child("cuti_requests").child(editCutiId);
        } else {
            requestRef = mDatabase.child("cuti_requests").push();
        }

        Map<String, Object> data = new HashMap<>();
        data.put("id_user",        idUser);
        data.put("nama",           namaUser);
        data.put("nip",            nipUser);
        data.put("role",           userRole);
        data.put("jenis_cuti",     jenisCuti);
        data.put("tanggal_mulai",  tglMulaiAPI);
        data.put("tanggal_selesai",tglSelesaiAPI);
        data.put("jumlah_hari",    diffInDays);
        data.put("alasan",         alasan);
        data.put("status",         statusAwal);
        data.put("created_at",     System.currentTimeMillis());
        data.put("alasan_tolak",   null);

        // Audit trail bypass
        if (isBypassSekjur) {
            data.put("bypass_sekjur", true);
            data.put("bypass_reason", "Sekjur sedang cuti pada saat pengajuan");
        } else {
            data.put("bypass_sekjur", false);
        }

        // Jika kajur auto-approve, tandai approvedBy
        if (isAutoApproveKajur) {
            data.put("approvedBy", "kajur_self");
        }

        // File URL
        if (fileUrl != null && !fileUrl.isEmpty()) {
            data.put("file_url", fileUrl);
        } else if (isEditMode) {
            data.put("file_url", existingFileUrl != null ? existingFileUrl : "");
        } else {
            data.put("file_url", "");
        }

        requestRef.setValue(data)
            .addOnSuccessListener(aVoid -> {
                onPengajuanBerhasil(requestRef.getKey(), jenisCuti, diffInDays, statusAwal, isAutoApproveKajur);
            })
            .addOnFailureListener(e -> {
                setLoadingState(false);
                Log.e(TAG, "Gagal simpan ke DB: " + e.toString());
                Toast.makeText(this, "Gagal menyimpan pengajuan ke database!", Toast.LENGTH_SHORT).show();
            });
    }

    /**
     * Dipanggil setelah data berhasil disimpan.
     * Menangani side-effects: kuota, notifikasi, dsb.
     */
    private void onPengajuanBerhasil(String docId, String jenisCuti, long diffInDays,
                                     String statusAwal, boolean isAutoApproveKajur) {
        progressDialog.dismiss();
        setLoadingState(false);

        if (isAutoApproveKajur) {
            // Langsung kurangi kuota Kajur
            kurangiKuotaUser(idUser, diffInDays);
        }

        // Kirim notifikasi yang sesuai berdasarkan status awal
        switch (statusAwal) {
            case "Disetujui":
                // Tidak perlu notifikasi ke siapapun
                break;
            case "Menunggu Kajur":
                kirimNotifikasiKeKajur(namaUser, jenisCuti);
                break;
            case "Menunggu Sekjur":
            default:
                kirimNotifikasiKeSekjur(namaUser, jenisCuti);
                break;
        }

        String pesanStatus;
        switch (statusAwal) {
            case "Disetujui":    pesanStatus = "Cuti Anda telah disetujui otomatis!"; break;
            case "Menunggu Kajur": pesanStatus = "Pengajuan diteruskan langsung ke Kajur!"; break;
            default:             pesanStatus = "Pengajuan berhasil dikirim ke Sekjur!"; break;
        }

        Toast.makeText(this, "✅ " + pesanStatus, Toast.LENGTH_LONG).show();
        finish();
        overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
    }

    // ===== NOTIFIKASI =====

    private void kirimNotifikasiKeSekjur(String namaPemohon, String jenisCuti) {
        Map<String, Object> notif = new HashMap<>();
        notif.put("id_user",    "sekjur");
        notif.put("judul",      "📋 Pengajuan Cuti Baru");
        notif.put("pesan",      namaPemohon + " mengajukan " + jenisCuti + ". Harap segera diverifikasi.");
        notif.put("tipe",       "pengajuan_baru");
        notif.put("is_read",    false);
        notif.put("created_at", System.currentTimeMillis());
        mDatabase.child("notifications").push().setValue(notif);
    }

    private void kirimNotifikasiKeKajur(String namaPemohon, String jenisCuti) {
        Map<String, Object> notif = new HashMap<>();
        notif.put("id_user",    "kajur");
        notif.put("judul",      "📋 Permohonan Cuti (Langsung)");
        notif.put("pesan",      namaPemohon + " mengajukan " + jenisCuti + " dan langsung menunggu keputusan Anda.");
        notif.put("tipe",       "pengajuan_baru");
        notif.put("is_read",    false);
        notif.put("created_at", System.currentTimeMillis());
        mDatabase.child("notifications").push().setValue(notif);
    }

    // ===== KUOTA =====

    private void kurangiKuotaUser(String userId, long jumlahHari) {
        if (!"Cuti Tahunan".equalsIgnoreCase(spJenisCuti.getSelectedItem() != null
            ? spJenisCuti.getSelectedItem().toString() : "")) return;

        mDatabase.child("users").child(userId).child("kuota_cuti")
            .addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(DataSnapshot snapshot) {
                    int kuota = 12;
                    if (snapshot.getValue() != null) {
                        try { kuota = Integer.parseInt(snapshot.getValue().toString()); }
                        catch (Exception ignored) {}
                    }
                    int sisa = Math.max(0, (int)(kuota - jumlahHari));
                    mDatabase.child("users").child(userId).child("kuota_cuti").setValue(sisa);
                }
                @Override public void onCancelled(DatabaseError error) {}
            });
    }

    // ===== FETCH DATA =====

    private void fetchUserQuota() {
        mDatabase.child("users").child(idUser).child("kuota_cuti")
            .addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(DataSnapshot snapshot) {
                    if (snapshot.exists()) {
                        try { sisaKuotaAktual = Integer.parseInt(snapshot.getValue().toString()); }
                        catch (Exception e) { sisaKuotaAktual = 0; }
                    }
                }
                @Override public void onCancelled(DatabaseError error) {}
            });
    }

    private void fetchUserCutiHistory() {
        mDatabase.child("cuti_requests").orderByChild("id_user").equalTo(idUser)
            .addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(DataSnapshot snapshot) {
                    listCutiSaya.clear();
                    for (DataSnapshot doc : snapshot.getChildren()) {
                        // Skip dokumen yang sedang diedit
                        if (isEditMode && doc.getKey() != null && doc.getKey().equals(editCutiId)) continue;

                        String status = doc.child("status").getValue(String.class);
                        if (status != null && !status.equalsIgnoreCase("Ditolak")
                            && !status.equalsIgnoreCase("Dibatalkan")) {
                            String tM = doc.child("tanggal_mulai").getValue(String.class);
                            String tS = doc.child("tanggal_selesai").getValue(String.class);
                            if (tM != null && tS != null) {
                                try {
                                    Map<String, Date> range = new HashMap<>();
                                    range.put("start", apiFormat.parse(tM));
                                    range.put("end",   apiFormat.parse(tS));
                                    listCutiSaya.add(range);
                                } catch (ParseException ignored) {}
                            }
                        }
                    }
                }
                @Override public void onCancelled(DatabaseError error) {}
            });
    }

    // ===== SETUP UI =====

    private void setupSpinner() {
        String[] jenisCuti = {
            "Cuti Tahunan", "Cuti Sakit", "Cuti Alasan Penting",
            "Cuti Melahirkan", "Cuti Besar"
        };
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
            this, android.R.layout.simple_spinner_dropdown_item, jenisCuti);
        spJenisCuti.setAdapter(adapter);

        spJenisCuti.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                String selected = parent.getItemAtPosition(position).toString();
                switch (selected) {
                    case "Cuti Tahunan":        maxHariCuti = 12;  break;
                    case "Cuti Sakit":          maxHariCuti = 14;  break;
                    case "Cuti Alasan Penting": maxHariCuti = 30;  break;
                    case "Cuti Melahirkan":     maxHariCuti = 90;  break;
                    case "Cuti Besar":          maxHariCuti = 90;  break;
                    default:                    maxHariCuti = 0;   break;
                }
                if (tvBatasMaksimal != null) {
                    tvBatasMaksimal.setText("Batas maksimal: " + maxHariCuti + " hari");
                }

                // Update badge dokumen: "WAJIB" untuk Cuti Sakit
                if (tvBadgeDokumen != null) {
                    if ("Cuti Sakit".equalsIgnoreCase(selected)) {
                        tvBadgeDokumen.setText("WAJIB");
                        tvBadgeDokumen.setTextColor(Color.parseColor("#C62828"));
                        tvBadgeDokumen.setBackgroundColor(Color.parseColor("#FFCDD2"));
                    } else {
                        tvBadgeDokumen.setText("OPSIONAL");
                        tvBadgeDokumen.setTextColor(Color.parseColor("#72777F"));
                        tvBadgeDokumen.setBackgroundColor(Color.parseColor("#EEF1F4"));
                    }
                }

                hitungTotalHari();
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
    }

    private void setupDatePickers() {
        etTanggalMulai.setOnClickListener(v -> showDatePicker(true));
        etTanggalSelesai.setOnClickListener(v -> showDatePicker(false));
    }

    private void setupButtons() {
        btnBatal.setOnClickListener(v -> {
            finish();
            overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
        });
        btnKirim.setOnClickListener(v -> submitPengajuan());
    }

    private void loadEditModeData() {
        isEditMode = getIntent().getBooleanExtra("is_edit", false);
        if (!isEditMode) return;

        editCutiId        = getIntent().getStringExtra("cuti_id");
        String jCuti      = getIntent().getStringExtra("jenis_cuti");
        String tglM       = getIntent().getStringExtra("tanggal_mulai");
        String tglS       = getIntent().getStringExtra("tanggal_selesai");
        String alsn       = getIntent().getStringExtra("alasan");
        existingFileUrl   = getIntent().getStringExtra("file_url");

        etAlasan.setText(alsn);
        etTanggalMulai.setText(tglM);
        etTanggalSelesai.setText(tglS);
        tglMulaiAPI   = tglM != null ? tglM : "";
        tglSelesaiAPI = tglS != null ? tglS : "";

        if (jCuti != null) {
            ArrayAdapter adapter = (ArrayAdapter) spJenisCuti.getAdapter();
            int pos = adapter.getPosition(jCuti);
            if (pos >= 0) spJenisCuti.setSelection(pos);
        }

        if (existingFileUrl != null && !existingFileUrl.isEmpty()) {
            llPilihFile.setVisibility(View.GONE);
            tvFileName.setText("File sebelumnya tersedia");
            tvFileSize.setText("Sudah diunggah");
            llFilePreview.setVisibility(View.VISIBLE);
        }

        btnKirim.setText("Perbarui Pengajuan");
        progressDialog.setMessage("Sedang memperbarui...");
    }

    // ===== DATEPICKER =====

    private void showDatePicker(final boolean isStartDate) {
        final Calendar c = Calendar.getInstance();
        new DatePickerDialog(this,
            (view, year, month, day) -> {
                Calendar selected = Calendar.getInstance();
                selected.set(year, month, day);
                if (isStartDate) {
                    tglMulaiAPI = apiFormat.format(selected.getTime());
                    etTanggalMulai.setText(uiFormat.format(selected.getTime()));
                } else {
                    tglSelesaiAPI = apiFormat.format(selected.getTime());
                    etTanggalSelesai.setText(uiFormat.format(selected.getTime()));
                }
                hitungTotalHari();
            },
            c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)
        ).show();
    }

    private void hitungTotalHari() {
        if (tglMulaiAPI.isEmpty() || tglSelesaiAPI.isEmpty()) return;
        try {
            Date dateMulai   = apiFormat.parse(tglMulaiAPI);
            Date dateSelesai = apiFormat.parse(tglSelesaiAPI);
            if (dateMulai == null || dateSelesai == null) return;

            if (dateSelesai.before(dateMulai)) {
                tvTotalHari.setText("Error: Tanggal Selesai salah!");
                tvTotalHari.setTextColor(Color.parseColor("#BA1A1A"));
            } else {
                long days = hitungHariKerja(dateMulai, dateSelesai);
                tvTotalHari.setText("Total: " + days + " Hari Kerja");
                tvTotalHari.setTextColor(Color.parseColor("#002743"));
            }
        } catch (ParseException e) {
            Log.e(TAG, "Error parsing date: " + e.getMessage());
        }
    }

    private long hitungHariKerja(Date start, Date end) {
        Calendar cal = Calendar.getInstance();
        cal.setTime(start);
        Calendar endCal = Calendar.getInstance();
        endCal.setTime(end);
        long workDays = 0;
        while (!cal.after(endCal)) {
            int dow = cal.get(Calendar.DAY_OF_WEEK);
            if (dow != Calendar.SUNDAY) workDays++; // Sabtu termasuk hari kerja
            cal.add(Calendar.DAY_OF_MONTH, 1);
        }
        return workDays;
    }

    // ===== STATE =====

    private void setLoadingState(boolean loading) {
        btnKirim.setEnabled(!loading);
        btnKirim.setText(loading ? "Mengirim..." : (isEditMode ? "Perbarui Pengajuan" : "Kirim Pengajuan"));
        if (loading) progressDialog.show();
        else progressDialog.dismiss();
    }

    private void redirectToLogin() {
        Intent i = new Intent(this, LoginActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }
}