package com.example.e_cuti;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RiwayatFragment extends Fragment {

    private LinearLayout llRiwayatContainer;
    private Button btnFilterSemua, btnFilterTahunan, btnFilterSakit;
    private Button btnFilterMenunggu, btnFilterDisetujui, btnFilterDitolak;
    private SwipeRefreshLayout swipeRefreshRiwayat;

    private String idUser   = "";
    private String namaUser = "";
    private String userRole = "";

    private List<Map<String, Object>> listRiwayatRaw = new ArrayList<>();
    private DatabaseReference mDatabase;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.activity_riwayat_cuti, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        mDatabase = FirebaseDatabase.getInstance().getReference();

        SharedPreferences prefs = requireActivity().getSharedPreferences("E_CUTI_PREFS", requireActivity().MODE_PRIVATE);
        idUser   = prefs.getString("id_user", "");
        namaUser = prefs.getString("nama", "");
        userRole = prefs.getString("role", "");

        TextView tvTitle = view.findViewById(R.id.tvTitleRiwayat);
        if (tvTitle != null) {
            if ("kajur".equalsIgnoreCase(userRole)) {
                tvTitle.setText("Riwayat Persetujuan");
            } else if ("sekjur".equalsIgnoreCase(userRole)) {
                tvTitle.setText("Riwayat Verifikasi");
            } else {
                tvTitle.setText("Riwayat Cuti");
            }
        }

        llRiwayatContainer  = view.findViewById(R.id.llRiwayatContainer);
        btnFilterSemua      = view.findViewById(R.id.btnFilterSemua);
        btnFilterTahunan    = view.findViewById(R.id.btnFilterTahunan);
        btnFilterSakit      = view.findViewById(R.id.btnFilterSakit);
        btnFilterMenunggu   = view.findViewById(R.id.btnFilterMenunggu);
        btnFilterDisetujui  = view.findViewById(R.id.btnFilterDisetujui);
        btnFilterDitolak    = view.findViewById(R.id.btnFilterDitolak);
        swipeRefreshRiwayat = view.findViewById(R.id.swipeRefreshRiwayat);

        if (swipeRefreshRiwayat != null) {
            swipeRefreshRiwayat.setOnRefreshListener(this::loadDataRiwayat);
        }

        Button btnExportCsv = view.findViewById(R.id.btnExportCsv);
        if (btnExportCsv != null) {
            if ("admin".equalsIgnoreCase(userRole)) {
                btnExportCsv.setVisibility(View.VISIBLE);
                btnExportCsv.setOnClickListener(v ->
                        CsvGenerator.generateAndShareCsv(requireActivity(), listRiwayatRaw, "Semua"));
            } else {
                btnExportCsv.setVisibility(View.GONE);
            }
        }

        if (btnFilterSemua     != null) btnFilterSemua.setOnClickListener(v -> saringDanTampilkan("Semua"));
        if (btnFilterTahunan   != null) btnFilterTahunan.setOnClickListener(v -> saringDanTampilkan("Cuti Tahunan"));
        if (btnFilterSakit     != null) btnFilterSakit.setOnClickListener(v -> saringDanTampilkan("Cuti Sakit"));
        if (btnFilterMenunggu  != null) btnFilterMenunggu.setOnClickListener(v -> saringDanTampilkan("Menunggu"));
        if (btnFilterDisetujui != null) btnFilterDisetujui.setOnClickListener(v -> saringDanTampilkan("Disetujui"));
        if (btnFilterDitolak   != null) btnFilterDitolak.setOnClickListener(v -> saringDanTampilkan("Ditolak"));

        loadDataRiwayat();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (swipeRefreshRiwayat != null) swipeRefreshRiwayat.setRefreshing(true);
        loadDataRiwayat();
    }

    private void loadDataRiwayat() {
        mDatabase.child("cuti_requests").limitToLast(200).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot dataSnapshot) {
                if (!isAdded()) return;
                listRiwayatRaw.clear();
                boolean isVerifier = "kajur".equalsIgnoreCase(userRole) || "sekjur".equalsIgnoreCase(userRole) || "admin".equalsIgnoreCase(userRole);

                for (DataSnapshot document : dataSnapshot.getChildren()) {
                    String userIdInDoc = document.child("id_user").getValue(String.class);
                    String status = document.child("status").getValue(String.class);
                    if (status == null) status = "Menunggu";

                    if (!isVerifier && (userIdInDoc == null || !userIdInDoc.equals(idUser))) continue;

                    // Filter riwayat khusus Kajur dan Sekjur
                    if ("kajur".equalsIgnoreCase(userRole)) {
                        if (status.equalsIgnoreCase("Menunggu") || status.equalsIgnoreCase("Menunggu Sekjur") || status.equalsIgnoreCase("Menunggu Kajur")) continue;
                    } else if ("sekjur".equalsIgnoreCase(userRole)) {
                        // Sekjur hanya melihat yang sudah dia verifikasi atau tolak
                        if (status.equalsIgnoreCase("Menunggu") || status.equalsIgnoreCase("Menunggu Sekjur")) continue;
                    }

                    Map<String, Object> data = new HashMap<>();
                    for (DataSnapshot child : document.getChildren()) data.put(child.getKey(), child.getValue());
                    data.put("id", document.getKey());
                    listRiwayatRaw.add(data);
                }

                Collections.sort(listRiwayatRaw, (d1, d2) -> {
                    Object t1Obj = d1.get("created_at");
                    Object t2Obj = d2.get("created_at");
                    String t1 = t1Obj != null ? String.valueOf(t1Obj) : "";
                    String t2 = t2Obj != null ? String.valueOf(t2Obj) : "";
                    return t2.compareTo(t1);
                });

                saringDanTampilkan("Semua");
                if (swipeRefreshRiwayat != null) swipeRefreshRiwayat.setRefreshing(false);
            }
            @Override
            public void onCancelled(DatabaseError e) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(), "Gagal memuat riwayat cuti.", Toast.LENGTH_SHORT).show();
                if (swipeRefreshRiwayat != null) swipeRefreshRiwayat.setRefreshing(false);
            }
        });
    }

    private void saringDanTampilkan(String kategori) {
        if (!isAdded() || llRiwayatContainer == null) return;
        ubahStyleTombolFilter(kategori);
        llRiwayatContainer.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        boolean dataDitemukan = false;

        for (Map<String, Object> cuti : listRiwayatRaw) {
            String jenisCuti = (String) cuti.get("jenis_cuti");
            if (jenisCuti == null) jenisCuti = "";
            String status = (String) cuti.get("status");
            if (status == null) status = "";

            if (!kategori.equals("Semua") && !jenisCuti.equalsIgnoreCase(kategori)) {
                if      (kategori.equals("Disetujui") && status.contains("Disetujui")) { /* match */ }
                else if (kategori.equals("Menunggu")  && status.contains("Menunggu"))  { /* match */ }
                else if (kategori.equals("Ditolak")   && status.contains("Ditolak"))   { /* match */ }
                else continue;
            }

            dataDitemukan = true;
            View cardView = inflater.inflate(R.layout.item_riwayat, llRiwayatContainer, false);

            TextView tvJenis           = cardView.findViewById(R.id.tvJenisCuti);
            TextView tvAlasan          = cardView.findViewById(R.id.tvAlasan);
            TextView tvStatus          = cardView.findViewById(R.id.tvStatus);
            TextView tvTanggal         = cardView.findViewById(R.id.tvTanggalCuti);
            TextView tvKeteranganTolak = cardView.findViewById(R.id.tvKeteranganTolak);
            Button   btnUnduhPDF       = cardView.findViewById(R.id.btnUnduhPDF);
            Button   btnVerifikasi     = cardView.findViewById(R.id.btnVerifikasiCuti);
            Button   btnBatalCuti      = cardView.findViewById(R.id.btnBatalCuti);
            Button   btnPerbaikiCuti   = cardView.findViewById(R.id.btnPerbaikiCuti);

            if (btnVerifikasi   != null) btnVerifikasi.setVisibility(View.GONE);
            if (btnBatalCuti    != null) btnBatalCuti.setVisibility(View.GONE);
            if (btnPerbaikiCuti != null) btnPerbaikiCuti.setVisibility(View.GONE);

            tvJenis.setText(jenisCuti);

            boolean isVerifier = "kajur".equalsIgnoreCase(userRole) || "sekjur".equalsIgnoreCase(userRole) || "admin".equalsIgnoreCase(userRole);
            if (isVerifier) {
                String pemohon = (String) cuti.get("nama");
                tvAlasan.setText("Pemohon: " + (pemohon != null ? pemohon : "-") + "\nAlasan: " + cuti.get("alasan"));
            } else {
                tvAlasan.setText((String) cuti.get("alasan"));
            }

            tvTanggal.setText(cuti.get("tanggal_mulai") + " s/d " + cuti.get("tanggal_selesai"));
            String statusCuti = (String) cuti.get("status");
            if (statusCuti == null) statusCuti = "Menunggu";

            String displayStatus = statusCuti;
            if ("sekjur".equalsIgnoreCase(userRole)) {
                if ("Menunggu Kajur".equalsIgnoreCase(statusCuti)) {
                    displayStatus = "Diteruskan ke Kajur";
                } else if ("Ditolak".equalsIgnoreCase(statusCuti)) {
                    displayStatus = "Ditolak Sekjur";
                }
            }
            tvStatus.setText(displayStatus);

            boolean isKajur = "kajur".equalsIgnoreCase(userRole);
            boolean isSekjur = "sekjur".equalsIgnoreCase(userRole);

            // BUG 1: FITUR "LIHAT BUKTI"
            Button btnLihatLampiran = cardView.findViewById(R.id.btnLihatLampiran);
            if (btnLihatLampiran != null) {
                String fileUrl = (String) cuti.get("file_url");
                if (fileUrl != null && !fileUrl.trim().isEmpty() && !"null".equalsIgnoreCase(fileUrl)) {
                    btnLihatLampiran.setVisibility(View.VISIBLE);
                    btnLihatLampiran.setOnClickListener(v -> {
                        try {
                            Intent intent = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(fileUrl));
                            startActivity(intent);
                        } catch (Exception e) {
                            Toast.makeText(requireContext(), "Tidak dapat membuka tautan bukti lampiran.", Toast.LENGTH_SHORT).show();
                        }
                    });
                } else {
                    btnLihatLampiran.setVisibility(View.GONE);
                }
            }

            if (statusCuti.equalsIgnoreCase("Disetujui") || statusCuti.equalsIgnoreCase("Disetujui Kajur")
                    || statusCuti.equalsIgnoreCase("Disetujui Sekjur") || statusCuti.equalsIgnoreCase("Diarsipkan")) {
                tvStatus.setTextColor(Color.parseColor("#006D3F"));
                
                // BUG 2 & 3: VISIBILITAS TOMBOL UNDUH PDF & FUNGSI KLIK
                if (btnUnduhPDF != null) {
                    if (isKajur || isSekjur) { 
                        // BUG 3: Sembunyikan untuk Kajur & Sekjur
                        btnUnduhPDF.setVisibility(View.GONE); 
                    } else {
                        // BUG 2: Tampilkan untuk Dosen/Admin jika pdf ada
                        String pdfUrl = (String) cuti.get("pdf_url");
                        if (pdfUrl != null && !pdfUrl.trim().isEmpty() && !"null".equalsIgnoreCase(pdfUrl)) {
                            btnUnduhPDF.setVisibility(View.VISIBLE);
                            btnUnduhPDF.setOnClickListener(v -> {
                                try {
                                    Intent intent = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(pdfUrl));
                                    startActivity(intent);
                                } catch (Exception e) { 
                                    Toast.makeText(requireContext(), "Tidak dapat mengunduh/membuka Surat Cuti.", Toast.LENGTH_SHORT).show(); 
                                }
                            });
                        } else {
                            btnUnduhPDF.setVisibility(View.GONE);
                        }
                    }
                }
            } else if (statusCuti.equalsIgnoreCase("Ditolak")) {
                tvStatus.setTextColor(Color.parseColor("#BA1A1A"));
                if (btnUnduhPDF != null) btnUnduhPDF.setVisibility(View.GONE);
                if (tvKeteranganTolak != null) {
                    tvKeteranganTolak.setVisibility(View.VISIBLE);
                    String alasanTolak = (String) cuti.get("alasan_tolak");
                    tvKeteranganTolak.setText("Keterangan: " + (alasanTolak != null ? alasanTolak : "Tidak ada keterangan"));
                }
                if (btnPerbaikiCuti != null && !isVerifier) {
                    btnPerbaikiCuti.setVisibility(View.VISIBLE);
                    btnPerbaikiCuti.setOnClickListener(v -> {
                        Intent intent = new Intent(requireActivity(), FormCutiActivity.class);
                        intent.putExtra("id_user", idUser);
                        intent.putExtra("nama", namaUser);
                        intent.putExtra("is_edit", true);
                        intent.putExtra("cuti_id", (String) cuti.get("id"));
                        intent.putExtra("jenis_cuti", (String) cuti.get("jenis_cuti"));
                        intent.putExtra("tanggal_mulai", (String) cuti.get("tanggal_mulai"));
                        intent.putExtra("tanggal_selesai", (String) cuti.get("tanggal_selesai"));
                        intent.putExtra("alasan", (String) cuti.get("alasan"));
                        intent.putExtra("jumlah_hari", String.valueOf(cuti.get("jumlah_hari")));
                        intent.putExtra("file_url", (String) cuti.get("file_url"));
                        startActivity(intent);
                    });
                }
            } else if (statusCuti.equalsIgnoreCase("Menunggu") || statusCuti.equalsIgnoreCase("Menunggu Sekjur") || statusCuti.equalsIgnoreCase("Menunggu Kajur")) {
                tvStatus.setTextColor(Color.parseColor("#A86C00"));
                if (btnUnduhPDF != null) btnUnduhPDF.setVisibility(View.GONE);
                boolean isRegularUser = !isVerifier;
                if (btnBatalCuti != null && isRegularUser) {
                    btnBatalCuti.setVisibility(View.VISIBLE);
                    String cutiId = (String) cuti.get("id");
                    btnBatalCuti.setOnClickListener(v -> batalkanCuti(cutiId));
                }
            } else {
                tvStatus.setTextColor(Color.parseColor("#A86C00"));
                if (btnUnduhPDF != null) btnUnduhPDF.setVisibility(View.GONE);
            }

            llRiwayatContainer.addView(cardView);
        }

        if (!dataDitemukan) {
            LinearLayout emptyLayout = new LinearLayout(requireContext());
            emptyLayout.setOrientation(LinearLayout.VERTICAL);
            emptyLayout.setGravity(android.view.Gravity.CENTER);
            emptyLayout.setPadding(16, 80, 16, 80);

            TextView tvT = new TextView(requireContext());
            tvT.setText("Tidak Ada Riwayat"); 
            tvT.setTextColor(Color.parseColor("#1A1C1E"));
            tvT.setTextSize(16f); 
            tvT.setTypeface(null, android.graphics.Typeface.BOLD);
            tvT.setGravity(android.view.Gravity.CENTER); 
            tvT.setPadding(0, 0, 0, 8);

            TextView tvS = new TextView(requireContext());
            tvS.setText("Tidak ada riwayat pengajuan\nuntuk kategori yang dipilih.");
            tvS.setTextColor(Color.parseColor("#72777F")); 
            tvS.setTextSize(14f);
            tvS.setGravity(android.view.Gravity.CENTER);

            emptyLayout.addView(tvT); 
            emptyLayout.addView(tvS);
            llRiwayatContainer.addView(emptyLayout);
        }
    }

    private void ubahStyleTombolFilter(String kategoriAktif) {
        Button[] btns = {btnFilterSemua, btnFilterTahunan, btnFilterSakit, btnFilterMenunggu, btnFilterDisetujui, btnFilterDitolak};
        for (Button b : btns) {
            if (b == null) continue;
            b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#E8E8EB")));
            b.setTextColor(Color.parseColor("#42474E"));
        }
        int warnaAktif = Color.parseColor("#002743");
        Button btnAktif = null;
        if      ("Semua".equals(kategoriAktif))       btnAktif = btnFilterSemua;
        else if ("Cuti Tahunan".equals(kategoriAktif)) btnAktif = btnFilterTahunan;
        else if ("Cuti Sakit".equals(kategoriAktif))  btnAktif = btnFilterSakit;
        else if ("Menunggu".equals(kategoriAktif))    btnAktif = btnFilterMenunggu;
        else if ("Disetujui".equals(kategoriAktif))   btnAktif = btnFilterDisetujui;
        else if ("Ditolak".equals(kategoriAktif))     btnAktif = btnFilterDitolak;
        if (btnAktif != null) {
            btnAktif.setBackgroundTintList(android.content.res.ColorStateList.valueOf(warnaAktif));
            btnAktif.setTextColor(Color.WHITE);
        }
    }

    private void batalkanCuti(String cutiId) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Batalkan Cuti")
                .setMessage("Apakah Anda yakin ingin membatalkan pengajuan cuti ini?")
                .setPositiveButton("Ya", (d, w) ->
                        mDatabase.child("cuti_requests").child(cutiId).child("status").setValue("Dibatalkan")
                                .addOnSuccessListener(aVoid -> {
                                    if (isAdded()) Toast.makeText(requireContext(), "Cuti dibatalkan.", Toast.LENGTH_SHORT).show();
                                    loadDataRiwayat();
                                }))
                .setNegativeButton("Tidak", null).show();
    }
}
