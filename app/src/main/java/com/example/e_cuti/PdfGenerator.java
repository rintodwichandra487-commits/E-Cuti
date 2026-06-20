package com.example.e_cuti;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;
import android.widget.Toast;

import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class PdfGenerator {

    private static final String TAG = "PdfGenerator";

    // =========================================================================
    // ENTRY POINT UTAMA
    // =========================================================================

    public static void generatePdfWithQRCode(Context context, JSONObject cuti, String cutiId, boolean shouldOpen) {
        if (cuti == null) {
            Toast.makeText(context, "Data cuti tidak valid!", Toast.LENGTH_SHORT).show();
            return;
        }

        // FITUR 3: Cek status cuti Kajur sebelum generate PDF
        DatabaseReference usersRef = FirebaseDatabase.getInstance().getReference().child("users");
        usersRef.orderByChild("role").equalTo("kajur").addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener() {
            @Override
            public void onDataChange(com.google.firebase.database.DataSnapshot snapshot) {
                String idKajur = null;
                for (com.google.firebase.database.DataSnapshot doc : snapshot.getChildren()) { idKajur = doc.getKey(); break; }
                
                if (idKajur != null) {
                    DatabaseReference cutiRef = FirebaseDatabase.getInstance().getReference().child("cuti_requests");
                    cutiRef.orderByChild("id_user").equalTo(idKajur).addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener() {
                        @Override
                        public void onDataChange(com.google.firebase.database.DataSnapshot cutiSnapshot) {
                            boolean isKajurOnLeave = false;
                            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH);
                            String todayStr = sdf.format(new Date());
                            for (com.google.firebase.database.DataSnapshot cutiDoc : cutiSnapshot.getChildren()) {
                                String status = cutiDoc.child("status").getValue(String.class);
                                String tM = cutiDoc.child("tanggal_mulai").getValue(String.class);
                                String tS = cutiDoc.child("tanggal_selesai").getValue(String.class);
                                if (status != null && (status.equalsIgnoreCase("Disetujui Kajur") || status.equalsIgnoreCase("Disetujui") || status.equalsIgnoreCase("Disetujui Sekjur"))) {
                                    if (tM != null && tS != null && todayStr.compareTo(tM) >= 0 && todayStr.compareTo(tS) <= 0) {
                                        isKajurOnLeave = true; break;
                                    }
                                }
                            }
                            prosesGenerate(context, cuti, cutiId, isKajurOnLeave, shouldOpen);
                        }
                        @Override public void onCancelled(com.google.firebase.database.DatabaseError error) { prosesGenerate(context, cuti, cutiId, false, shouldOpen); }
                    });
                } else {
                    prosesGenerate(context, cuti, cutiId, false, shouldOpen);
                }
            }
            @Override public void onCancelled(com.google.firebase.database.DatabaseError error) { prosesGenerate(context, cuti, cutiId, false, shouldOpen); }
        });
    }

    private static void prosesGenerate(Context context, JSONObject cuti, String cutiId, boolean isKajurOnLeave, boolean shouldOpen) {
        try {
            // ─── Ekstrak data ──────────────────────────────────────────────
            String nama       = cuti.optString("nama", "Pegawai");
            String nip        = cuti.optString("nip", "-");
            String role       = formatRole(cuti.optString("role", "dosen"));
            String jenisCuti  = cuti.optString("jenis_cuti", "Cuti");
            String alasan     = cuti.optString("alasan", "-");
            String tglMulai   = cuti.optString("tanggal_mulai", "-");
            String tglSelesai = cuti.optString("tanggal_selesai", "-");
            String status     = cuti.optString("status", "Disetujui");

            // Data penandatangan
            String namaSekjur = "Ir. Sulistiyanto, S.Kom., M.T.I.,IPP";
            String nipSekjur  = "199302232022031000";
            String namaKajur  = "Ir. Sony Oktapriandi, S.Kom., M.Kom.";
            String nipKajur   = "197510272008121000";

            String timestampFormatted = new SimpleDateFormat(
                "dd MMMM yyyy, HH:mm 'WIB'", new Locale("id", "ID")).format(new Date());
            String tanggalSurat = new SimpleDateFormat(
                "dd MMMM yyyy", new Locale("id", "ID")).format(new Date());
            String tahun = new SimpleDateFormat("yyyy", Locale.getDefault()).format(new Date());

            // ─── Setup PdfDocument (A4: 595 × 842 pt) ─────────────────────
            PdfDocument pdfDocument = new PdfDocument();
            PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(595, 842, 1).create();
            PdfDocument.Page page = pdfDocument.startPage(pageInfo);
            Canvas canvas = page.getCanvas();

            // ─── Gambar elemen PDF ─────────────────────────────────────────
            canvas.drawColor(Color.WHITE);
            drawWatermark(canvas);
            drawKopSurat(canvas, context);
            drawTitleSurat(canvas, cutiId, tahun);
            int nextY = drawPengantarSurat(canvas, nama, jenisCuti);
            nextY = drawDetailTable(canvas, nama, nip, role, jenisCuti, alasan, tglMulai, tglSelesai, status, nextY);
            nextY = drawPenutup(canvas, nextY);
            
            // Menggambar signature tunggal sesuai delegasi
            drawSignatureSection(
                canvas, nextY,
                tanggalSurat, timestampFormatted,
                isKajurOnLeave,
                namaSekjur, nipSekjur,
                namaKajur, nipKajur,
                cutiId
            );

            // ─── Finalisasi PDF ────────────────────────────────────────────
            pdfDocument.finishPage(page);

            // Nama file
            String pdfFileName = "SuratCuti_" + nama.replace(" ", "_") + "_" + cutiId + ".pdf";

            // Simpan ke cache untuk share instan
            File cacheFile = new File(context.getCacheDir(), pdfFileName);
            FileOutputStream fos = new FileOutputStream(cacheFile);
            pdfDocument.writeTo(fos);
            fos.close();

            // Simpan ke Downloads/E-Cuti
            saveToPublicDownloads(context, pdfDocument, pdfFileName);
            pdfDocument.close();

            // Upload ke Firebase Storage & simpan URL
            uploadPdfToStorage(context, cacheFile, pdfFileName, cutiId);

            // Buka / Share PDF hanya jika diminta (misal dari tombol Unduh Admin)
            if (shouldOpen) {
                openAndSharePdf(context, cacheFile);
            }

        } catch (Exception e) {
            Log.e(TAG, "Error generating PDF: " + e.getMessage(), e);
            Toast.makeText(context, "Gagal generate PDF: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    // =========================================================================
    // FITUR 3a: MEMBUAT GAMBAR QR CODE (ZXing)
    // =========================================================================


    public static Bitmap buatQRCode(String content, int size) {
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            hints.put(EncodeHintType.MARGIN, 2);        // Quiet zone (0-4)
            hints.put(EncodeHintType.ERROR_CORRECTION,  // Level M: ~15% toleransi error
                com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M);

            BitMatrix bitMatrix = new MultiFormatWriter().encode(
                content, BarcodeFormat.QR_CODE, size, size, hints);

            Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            for (int x = 0; x < size; x++) {
                for (int y = 0; y < size; y++) {
                    // Modul hitam = data, putih = background
                    bitmap.setPixel(x, y, bitMatrix.get(x, y) ? Color.BLACK : Color.WHITE);
                }
            }
            return bitmap;

        } catch (WriterException e) {
            Log.e(TAG, "Gagal membuat QR Code: " + e.getMessage());
            return null;
        }
    }

    // =========================================================================
    // FITUR 3b: SECTION TANDA TANGAN DENGAN QR CODE
    // =========================================================================

    /**
     * Menggambar section tanda tangan digital (SATU QR Code).
     * Jika Kajur cuti, Sekjur menandatangani a.n. Kajur.
     * Jika Kajur aktif, Kajur yang menandatangani.
     */
    private static void drawSignatureSection(
        Canvas canvas, int topY,
        String tanggalSurat, String timestampFormatted,
        boolean isKajurOnLeave,
        String namaSekjur, String nipSekjur,
        String namaKajur, String nipKajur,
        String cutiId
    ) {
        int sigY = topY + 30;

        Paint textPaint = createPaint(10f, false, Color.BLACK, Paint.Align.LEFT);

        // Header section (Palembang, tanggal) diletakkan di KANAN (sesuai tata letak surat resmi)
        int xPos = 340; 
        canvas.drawText("Palembang, " + tanggalSurat, xPos, sigY, textPaint);

        if (isKajurOnLeave) {
            // KONDISI A: Kajur Sedang Cuti -> QR Sekjur a.n. Kajur
            drawSignatureBlock(
                canvas,
                xPos, sigY + 15,
                "a.n. Ketua Jurusan MI,",
                "Sekretaris Jurusan,",
                namaSekjur, nipSekjur,
                timestampFormatted,
                buildQrContent(namaSekjur, nipSekjur, timestampFormatted, cutiId, "Ditandatangani untuk dan atas nama Kajur oleh Sekjur"),
                false
            );
        } else {
            // KONDISI B: Kajur Aktif -> QR Kajur
            drawSignatureBlock(
                canvas,
                xPos, sigY + 15,
                "Ketua Jurusan MI,",
                null,
                namaKajur, nipKajur,
                timestampFormatted,
                buildQrContent(namaKajur, nipKajur, timestampFormatted, cutiId, "Disetujui oleh Kajur"),
                false
            );
        }
    }

    /**
     * Menggambar satu blok tanda tangan (label + QR Code + nama + NIP).
     *
     * @param showVerifiedBadge Tampilkan badge "✓ Terverifikasi" di bawah QR
     */
    private static void drawSignatureBlock(
        Canvas canvas,
        int x, int y,
        String labelLine1, String labelLine2,
        String nama, String nip,
        String timestamp, String qrContent,
        boolean showVerifiedBadge
    ) {
        Paint labelPaint = createPaint(9.5f, false, Color.BLACK, Paint.Align.LEFT);
        Paint namePaint  = createPaint(9.5f, true,  Color.BLACK, Paint.Align.LEFT);
        Paint nipPaint   = createPaint(9f,   false, Color.parseColor("#42474E"), Paint.Align.LEFT);
        Paint qrPaint    = createPaint(8f,   true,  Color.parseColor("#0A3D62"), Paint.Align.CENTER);
        Paint badgePaint = createPaint(7.5f, false, Color.parseColor("#1B5E20"), Paint.Align.LEFT);

        // Label jabatan
        canvas.drawText(labelLine1, x, y, labelPaint);
        if (labelLine2 != null) {
            canvas.drawText(labelLine2, x, y + 13, labelPaint);
        }

        // ── QR Code ──────────────────────────────────────────────────────────
        int qrSize    = 80;  // ukuran QR di PDF (dalam point)
        int qrPixels  = 300; // resolusi bitmap QR
        int qrLeft    = x;
        int qrTop     = y + (labelLine2 != null ? 22 : 15);
        int qrRight   = qrLeft + qrSize;
        int qrBottom  = qrTop + qrSize;

        Bitmap qrBitmap = buatQRCode(qrContent, qrPixels);
        if (qrBitmap != null) {
            // Gambar border QR
            Paint borderPaint = new Paint();
            borderPaint.setColor(Color.parseColor("#0A3D62"));
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(1f);
            canvas.drawRect(qrLeft - 2, qrTop - 2, qrRight + 2, qrBottom + 2, borderPaint);

            // Gambar QR Bitmap ke Canvas
            canvas.drawBitmap(qrBitmap, null,
                new Rect(qrLeft, qrTop, qrRight, qrBottom), null);
            qrBitmap.recycle();
        } else {
            // Fallback: kotak abu-abu jika QR gagal dibuat
            Paint fallback = new Paint();
            fallback.setColor(Color.LTGRAY);
            canvas.drawRect(qrLeft, qrTop, qrRight, qrBottom, fallback);
            canvas.drawText("QR Code", x + qrSize / 2f, qrTop + qrSize / 2f, qrPaint);
        }

        // ── Teks di bawah QR ─────────────────────────────────────────────────
        int textBelowQr = qrBottom + 8;

        if (showVerifiedBadge) {
            canvas.drawText("✓ Terverifikasi Sekjur", x, textBelowQr + 12, badgePaint);
            textBelowQr += 12;
        }

        // Info keterangan kecil
        Paint infoPaint = createPaint(7f, false, Color.GRAY, Paint.Align.LEFT);
        canvas.drawText("Dokumen elektronik sah dari Sistem E-Cuti", x, textBelowQr + 12, infoPaint);
        canvas.drawText("MI Politeknik Negeri Sriwijaya.", x, textBelowQr + 22, infoPaint);

        // Nama & NIP
        canvas.drawText(nama, x, textBelowQr + 38, namePaint);
        canvas.drawText("NIP. " + nip, x, textBelowQr + 52, nipPaint);
    }

    // =========================================================================
    // QR CODE CONTENT BUILDERS
    // =========================================================================

    /**
     * Membangun konten teks untuk QR Code dengan keterangan spesifik.
     */
    private static String buildQrContent(String nama, String nip,
                                         String timestamp, String cutiId, String keteranganTtd) {
        return "E-CUTI POLSRI | TANDA TANGAN DIGITAL\n"
            + keteranganTtd + "\n\n"
            + "Nama: " + nama + "\n"
            + "NIP: " + nip + "\n"
            + "ID Dokumen: " + cutiId + "\n"
            + "Timestamp: " + timestamp + "\n"
            + "Sistem: E-Cuti MI Polsri \n"
            + "Status Dokumen: SAH & DISETUJUI";
    }

    // =========================================================================
    // UPLOAD PDF KE CLOUDINARY + SIMPAN URL KE RTDB
    // =========================================================================

    /**
     * Mengunggah file PDF ke Cloudinary dan menyimpan URL download-nya
     * ke node cuti_requests/{cutiId}/pdf_url di Firebase Realtime Database.
     */
    private static void uploadPdfToStorage(Context context, File pdfFile,
                                           String fileName, String cutiId) {
        if (cutiId == null || cutiId.isEmpty()) {
            Log.w(TAG, "cutiId kosong, skip upload PDF ke Cloudinary.");
            return;
        }

        com.cloudinary.android.MediaManager.get().upload(pdfFile.getAbsolutePath())
            .option("resource_type", "raw") // Gunakan 'raw' untuk file PDF di Cloudinary
            .option("access_mode", "public")
            .option("public_id", "surat_cuti_" + cutiId)
            .callback(new com.cloudinary.android.callback.UploadCallback() {
                @Override
                public void onStart(String requestId) {
                    Log.d(TAG, "Mulai upload PDF ke Cloudinary...");
                }

                @Override
                public void onProgress(String requestId, long bytes, long totalBytes) {
                }

                @Override
                public void onSuccess(String requestId, Map resultData) {
                    String pdfUrl = (String) resultData.get("secure_url");
                    Log.d(TAG, "PDF berhasil diupload ke Cloudinary: " + pdfUrl);

                    // Simpan URL ke Firebase RTDB
                    DatabaseReference dbRef = FirebaseDatabase.getInstance()
                        .getReference()
                        .child("cuti_requests")
                        .child(cutiId);

                    Map<String, Object> update = new HashMap<>();
                    update.put("pdf_url", pdfUrl);
                    update.put("pdf_generated_at", System.currentTimeMillis());

                    dbRef.updateChildren(update)
                        .addOnSuccessListener(aVoid ->
                            Log.d(TAG, "URL PDF berhasil disimpan ke RTDB: " + cutiId))
                        .addOnFailureListener(e ->
                            Log.e(TAG, "Gagal simpan URL PDF ke RTDB: " + e.getMessage()));
                }

                @Override
                public void onError(String requestId, com.cloudinary.android.callback.ErrorInfo error) {
                    Log.e(TAG, "Gagal upload PDF ke Cloudinary: " + error.getDescription());
                }

                @Override
                public void onReschedule(String requestId, com.cloudinary.android.callback.ErrorInfo error) {
                }
            })
            .dispatch();
    }

    // =========================================================================
    // DRAWING HELPERS — KOP SURAT, WATERMARK, TABEL, DSB.
    // =========================================================================

    private static void drawWatermark(Canvas canvas) {
        canvas.save();
        canvas.rotate(-35, 297, 421);
        Paint wm = new Paint();
        wm.setColor(Color.parseColor("#0A3D62"));
        wm.setAlpha(18);
        wm.setTextAlign(Paint.Align.CENTER);
        wm.setAntiAlias(true);
        wm.setTextSize(26); wm.setFakeBoldText(true);
        canvas.drawText("POLITEKNIK NEGERI SRIWIJAYA", 297, 360, wm);
        wm.setTextSize(20); wm.setFakeBoldText(false);
        canvas.drawText("JURUSAN MANAJEMEN INFORMATIKA", 297, 395, wm);
        wm.setTextSize(16);
        canvas.drawText("SISTEM E-CUTI ONLINE MIF", 297, 425, wm);
        canvas.restore();
    }

    private static void drawKopSurat(Canvas canvas, Context context) {
        // Logo Polsri
        Drawable logoPolsri = ContextCompat.getDrawable(context, R.drawable.logo_polsri);
        if (logoPolsri != null) { logoPolsri.setBounds(40, 32, 105, 97); logoPolsri.draw(canvas); }

        // Logo MI
        Drawable logoMi = ContextCompat.getDrawable(context, R.drawable.logo_mi);
        if (logoMi != null) { logoMi.setBounds(490, 32, 555, 97); logoMi.draw(canvas); }

        // Teks header
        Paint hp = createPaint(11f, true, Color.BLACK, Paint.Align.CENTER);
        canvas.drawText("KEMENTERIAN PENDIDIKAN TINGGI, SAINS, DAN TEKNOLOGI", 297, 38, hp);

        hp.setTextSize(13f); hp.setColor(Color.BLACK);
        canvas.drawText("POLITEKNIK NEGERI SRIWIJAYA", 297, 55, hp);

        hp.setTextSize(11f); hp.setColor(Color.BLACK);
        canvas.drawText("JURUSAN MANAJEMEN INFORMATIKA", 297, 72, hp);

        hp.setTextSize(9f); hp.setFakeBoldText(false); hp.setColor(Color.parseColor("#42474E"));
        canvas.drawText("Jalan Srijaya Negara Bukit Besar Palembang 30139", 297, 87, hp);
        canvas.drawText("Telepon: (0711) 353414  |  www.polsri.ac.id", 297, 100, hp);

        // Garis kop ganda
        Paint lp = new Paint();
        lp.setColor(Color.parseColor("#0A3D62"));
        lp.setStrokeWidth(3f);
        canvas.drawLine(35, 112, 560, 112, lp);
        lp.setStrokeWidth(1f);
        canvas.drawLine(35, 117, 560, 117, lp);
    }

    private static void drawTitleSurat(Canvas canvas, String cutiId, String tahun) {
        Paint tp = createPaint(13f, true, Color.BLACK, Paint.Align.CENTER);
        canvas.drawText("SURAT IZIN CUTI PEGAWAI", 297, 155, tp);

        // Garis bawah judul
        Paint lp = new Paint(); lp.setColor(Color.BLACK); lp.setStrokeWidth(1.2f);
        canvas.drawLine(195, 160, 399, 160, lp);

        // Nomor surat
        tp.setTextSize(9.5f); tp.setFakeBoldText(false);
        canvas.drawText("Nomor: 0" + cutiId + "/PL6.3.1/MI/CUTI/" + tahun, 297, 175, tp);
    }

    private static int drawPengantarSurat(Canvas canvas, String nama, String jenisCuti) {
        Paint tp = createPaint(10f, false, Color.BLACK, Paint.Align.LEFT);
        String pengantar = "Berdasarkan pengajuan permohonan cuti online melalui Sistem E-Cuti Jurusan Manajemen "
            + "Informatika Politeknik Negeri Sriwijaya, dengan ini diberikan izin cuti kepada:";
        return drawWrappedText(canvas, pengantar, 35, 210, 525, tp, 14);
    }

    private static int drawDetailTable(Canvas canvas, String nama, String nip, String role,
                                        String jenisCuti, String alasan, String tglMulai,
                                        String tglSelesai, String status, int prevY) {
        int startX   = 50;
        int startY   = prevY + 20;
        int labelW   = 150;
        int rowH     = 26;

        String[][] rows = {
            {"Nama Pegawai",       nama},
            {"NIP / Kode",        nip},
            {"Jabatan / Peran",   role},
            {"Jenis Cuti",        jenisCuti},
            {"Alasan Cuti",       alasan},
            {"Tanggal Pelaksanaan", tglMulai + " s/d " + tglSelesai},
            {"Status Pengajuan",  status + " ✓"}
        };

        Paint cell = new Paint(); cell.setTextSize(10f); cell.setAntiAlias(true);

        for (int i = 0; i < rows.length; i++) {
            int cy = startY + (i * rowH);
            if (rows[i][0].equals("Status Pengajuan")) {
                Paint bg = new Paint();
                bg.setColor(Color.parseColor("#E6F4EA"));
                bg.setAntiAlias(true);
                canvas.drawRect(startX - 5, cy - 17, 550, cy + 8, bg);
                cell.setColor(Color.parseColor("#137333"));
                cell.setFakeBoldText(true);
            } else {
                cell.setColor(Color.BLACK); cell.setFakeBoldText(false);
            }
            Paint lbl = new Paint(cell); lbl.setFakeBoldText(true);
            canvas.drawText(rows[i][0], startX, cy, lbl);
            canvas.drawText(":  " + rows[i][1], startX + labelW, cy, cell);
        }
        return startY + (rows.length * rowH);
    }

    private static int drawPenutup(Canvas canvas, int prevY) {
        Paint tp = createPaint(10f, false, Color.BLACK, Paint.Align.LEFT);
        String penutup = "Demikian surat izin cuti ini diberikan untuk dapat dipergunakan sebagaimana mestinya "
            + "dan dilaksanakan dengan penuh tanggung jawab.";
        return drawWrappedText(canvas, penutup, 35, prevY + 35, 525, tp, 14);
    }

    // =========================================================================
    // SIMPAN & SHARE PDF
    // =========================================================================

    private static void saveToPublicDownloads(Context context, PdfDocument pdf, String fileName) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                values.put(MediaStore.Downloads.MIME_TYPE, "application/pdf");
                values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/E-Cuti");
                Uri uri = context.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (uri != null) {
                    OutputStream os = context.getContentResolver().openOutputStream(uri);
                    if (os != null) { pdf.writeTo(os); os.close(); }
                }
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "E-Cuti");
                if (!dir.exists()) dir.mkdirs();
                FileOutputStream fos = new FileOutputStream(new File(dir, fileName));
                pdf.writeTo(fos); fos.close();
            }
            Log.d(TAG, "PDF disimpan ke Downloads/E-Cuti/" + fileName);
        } catch (Exception e) {
            Log.e(TAG, "Gagal simpan ke Downloads: " + e.getMessage());
        }
    }

    private static void openAndSharePdf(Context context, File pdfFile) {
        try {
            Uri fileUri = FileProvider.getUriForFile(
                context, "com.example.e_cuti.fileprovider", pdfFile);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(fileUri, "application/pdf");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NO_HISTORY);
            context.startActivity(Intent.createChooser(intent, "Lihat / Cetak Surat Cuti"));
        } catch (Exception e) {
            Log.e(TAG, "Gagal membuka PDF: " + e.getMessage());
            Toast.makeText(context, "PDF berhasil disimpan di Downloads/E-Cuti.", Toast.LENGTH_LONG).show();
        }
    }

    // =========================================================================
    // UTILITY METHODS
    // =========================================================================

    private static String formatRole(String role) {
        if (role == null) return "Dosen/Staf";
        switch (role.toLowerCase(Locale.ROOT)) {
            case "dosen":  return "Dosen Jurusan Manajemen Informatika";
            case "tendik": return "Tenaga Kependidikan (Tendik)";
            case "kajur":  return "Ketua Jurusan Manajemen Informatika";
            case "sekjur": return "Sekretaris Jurusan Manajemen Informatika";
            case "admin":  return "Administrator Sistem";
            default:       return role;
        }
    }

    /**
     * Helper untuk menggambar teks dengan auto-wrap (word-wrap sederhana).
     * @return Y position setelah baris terakhir ditulis
     */
    private static int drawWrappedText(Canvas canvas, String text, int x, int y,
                                        int maxWidth, Paint paint, int lineSpacing) {
        String[] words = text.split(" ");
        StringBuilder line = new StringBuilder();
        int currentY = y;
        for (String word : words) {
            String testLine = line + word + " ";
            if (paint.measureText(testLine) > maxWidth) {
                canvas.drawText(line.toString().trim(), x, currentY, paint);
                line = new StringBuilder(word + " ");
                currentY += (int) (paint.getTextSize() + lineSpacing);
            } else {
                line.append(word).append(" ");
            }
        }
        if (line.length() > 0) {
            canvas.drawText(line.toString().trim(), x, currentY, paint);
            currentY += (int) (paint.getTextSize() + lineSpacing);
        }
        return currentY;
    }

    private static Paint createPaint(float textSize, boolean bold, int color, Paint.Align align) {
        Paint p = new Paint();
        p.setTextSize(textSize);
        p.setFakeBoldText(bold);
        p.setColor(color);
        p.setTextAlign(align);
        p.setAntiAlias(true);
        return p;
    }

    // =========================================================================
    // BACKWARD COMPATIBLE — Overload lama untuk KajurDashboardFragment
    // =========================================================================

    /**
     * @deprecated Gunakan {@link #generatePdfWithQRCode(Context, JSONObject, String)} untuk
     *             mendukung QR Code tanda tangan digital dan upload ke Firebase Storage.
     */
    @Deprecated
    public static void generateCutiPdf(Context context, JSONObject cuti) {
        String id = cuti != null ? cuti.optString("id", "000") : "000";
        generatePdfWithQRCode(context, cuti, id, true);
    }
}
