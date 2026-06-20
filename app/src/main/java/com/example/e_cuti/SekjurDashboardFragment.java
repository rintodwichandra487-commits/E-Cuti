package com.example.e_cuti;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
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
import com.squareup.picasso.Picasso;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class SekjurDashboardFragment extends Fragment {

    private TextView     tvSekjurDate, tvSekjurGreetingName;
    private ImageView    ivSekjurDashboardPhoto;
    private TextView     tvStatPending, tvStatVerified, tvStatRejected;
    private LinearLayout llSekjurPendingContainer;
    private ImageButton  btnSekjurNotifikasi;
    private TextView     tvSekjurNotifBadge;
    private Button       btnSekjurAjukanCuti, btnSekjurUnduhCsv;
    private SwipeRefreshLayout swipeRefreshSekjur;

    private String idUser   = "";
    private String namaUser = "";

    private DatabaseReference mDatabase;
    private boolean isKajurOnLeave = false;
    private List<Map<String, Object>> allCutiList = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.activity_sekjur_dashboard, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        mDatabase = FirebaseDatabase.getInstance().getReference();

        tvSekjurDate             = view.findViewById(R.id.tvSekjurDate);
        tvSekjurGreetingName     = view.findViewById(R.id.tvSekjurGreetingName);
        ivSekjurDashboardPhoto   = view.findViewById(R.id.ivSekjurDashboardPhoto);
        tvStatPending            = view.findViewById(R.id.tvStatPending);
        tvStatVerified           = view.findViewById(R.id.tvStatVerified);
        tvStatRejected           = view.findViewById(R.id.tvStatRejected);
        llSekjurPendingContainer = view.findViewById(R.id.llSekjurPendingContainer);
        btnSekjurNotifikasi      = view.findViewById(R.id.btnSekjurNotifikasi);
        tvSekjurNotifBadge       = view.findViewById(R.id.tvSekjurNotifBadge);
        btnSekjurAjukanCuti      = view.findViewById(R.id.btnSekjurAjukanCuti);
        btnSekjurUnduhCsv        = view.findViewById(R.id.btnSekjurUnduhCsv);
        swipeRefreshSekjur       = view.findViewById(R.id.swipeRefreshSekjur);

        if (swipeRefreshSekjur != null) {
            swipeRefreshSekjur.setOnRefreshListener(this::checkKajurOnLeaveStatus);
        }

        SharedPreferences prefs = requireActivity().getSharedPreferences("E_CUTI_PREFS", requireActivity().MODE_PRIVATE);
        idUser   = prefs.getString("id_user", "");
        namaUser = prefs.getString("nama", "");

        setTanggalDanSapaan();
        checkKajurOnLeaveStatus();

        btnSekjurNotifikasi.setOnClickListener(v -> {
            startActivity(new Intent(requireActivity(), NotifikasiActivity.class));
            requireActivity().overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        });

        btnSekjurAjukanCuti.setOnClickListener(v -> {
            Intent intent = new Intent(requireActivity(), FormCutiActivity.class);
            intent.putExtra("id_user", idUser);
            intent.putExtra("nama", namaUser);
            startActivity(intent);
            requireActivity().overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        });

        btnSekjurUnduhCsv.setOnClickListener(v -> {
            String tahunSekarang = new SimpleDateFormat("yyyy", Locale.getDefault()).format(new Date());
            CsvGenerator.generateAndShareCsv(requireActivity(), allCutiList, tahunSekarang);
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (swipeRefreshSekjur != null) swipeRefreshSekjur.setRefreshing(true);
        checkKajurOnLeaveStatus();
    }

    private void setTanggalDanSapaan() {
        SimpleDateFormat sdf = new SimpleDateFormat("EEEE, dd MMMM yyyy", new Locale("id", "ID"));
        tvSekjurDate.setText(sdf.format(Calendar.getInstance().getTime()));
        Calendar c = Calendar.getInstance();
        int jam = c.get(Calendar.HOUR_OF_DAY);
        String sapaan = "Selamat Pagi";
        if (jam >= 12 && jam < 15)      sapaan = "Selamat Siang";
        else if (jam >= 15 && jam < 18) sapaan = "Selamat Sore";
        else if (jam >= 18)             sapaan = "Selamat Malam";
        tvSekjurGreetingName.setText(sapaan + ",\n" + (namaUser != null && !namaUser.isEmpty() ? namaUser : "Sekretaris Jurusan"));
    }

    private void checkKajurOnLeaveStatus() {
        mDatabase.child("users").orderByChild("role").equalTo("kajur").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot dataSnapshot) {
                String idKajur = null;
                for (DataSnapshot snapshot : dataSnapshot.getChildren()) { idKajur = snapshot.getKey(); break; }
                if (idKajur != null) {
                    final String finalIdKajur = idKajur;
                    mDatabase.child("cuti_requests").orderByChild("id_user").equalTo(finalIdKajur).addListenerForSingleValueEvent(new ValueEventListener() {
                        @Override
                        public void onDataChange(DataSnapshot snapshot) {
                            boolean kajurLeave = false;
                            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH);
                            String todayStr = sdf.format(new Date());
                            for (DataSnapshot cutiDoc : snapshot.getChildren()) {
                                String status = cutiDoc.child("status").getValue(String.class);
                                String tglMulai = cutiDoc.child("tanggal_mulai").getValue(String.class);
                                String tglSelesai = cutiDoc.child("tanggal_selesai").getValue(String.class);
                                if (status != null && (status.equalsIgnoreCase("Disetujui Kajur") || status.equalsIgnoreCase("Disetujui") || status.equalsIgnoreCase("Disetujui Sekjur"))) {
                                    if (tglMulai != null && tglSelesai != null && todayStr.compareTo(tglMulai) >= 0 && todayStr.compareTo(tglSelesai) <= 0) {
                                        kajurLeave = true; break;
                                    }
                                }
                            }
                            isKajurOnLeave = kajurLeave;
                            loadSekjurData();
                        }
                        @Override public void onCancelled(DatabaseError error) { isKajurOnLeave = false; loadSekjurData(); }
                    });
                } else { isKajurOnLeave = false; loadSekjurData(); }
            }
            @Override public void onCancelled(DatabaseError e) { isKajurOnLeave = false; loadSekjurData(); }
        });
    }

    private void loadSekjurData() {
        if (idUser != null && !idUser.isEmpty()) {
            mDatabase.child("users").child(idUser).addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    if (!isAdded()) return;
                    String fotoUrl = snapshot.child("foto_profil").getValue(String.class);
                    if (ivSekjurDashboardPhoto != null) {
                        if (fotoUrl != null && !fotoUrl.isEmpty()) {
                            ivSekjurDashboardPhoto.setPadding(0, 0, 0, 0);
                            ivSekjurDashboardPhoto.setImageTintList(null);
                            String bustUrl = fotoUrl + (fotoUrl.contains("?") ? "&" : "?") + "t=" + System.currentTimeMillis();
                            Picasso.get().load(bustUrl).placeholder(R.drawable.ic_person).error(R.drawable.ic_person).into(ivSekjurDashboardPhoto);
                        } else {
                            ivSekjurDashboardPhoto.setImageResource(R.drawable.ic_person);
                        }
                    }
                }
                @Override public void onCancelled(@NonNull DatabaseError error) {}
            });
        }

        mDatabase.child("cuti_requests").limitToLast(500).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot dataSnapshot) {
                if (!isAdded()) return;
                int pendingCount = 0, verifiedCount = 0, rejectedCount = 0;
                allCutiList.clear();
                llSekjurPendingContainer.removeAllViews();
                LayoutInflater inflater = LayoutInflater.from(requireContext());
                boolean adaPending = false;

                for (DataSnapshot document : dataSnapshot.getChildren()) {
                    String status = document.child("status").getValue(String.class);
                    String userIdInDoc = document.child("id_user").getValue(String.class);
                    if (userIdInDoc == null || userIdInDoc.isEmpty()) continue;
                    if (status == null) status = "Menunggu Sekjur";

                    Map<String, Object> cData = new HashMap<>();
                    for (DataSnapshot ds : document.getChildren()) cData.put(ds.getKey(), ds.getValue());
                    cData.put("id", document.getKey());
                    allCutiList.add(cData);

                    if ("Menunggu Sekjur".equalsIgnoreCase(status)) {
                        pendingCount++; adaPending = true;
                        View cardView = inflater.inflate(R.layout.item_pengajuan_kajur, llSekjurPendingContainer, false);
                        String docId = document.getKey();
                        String nama  = document.child("nama").getValue() != null ? document.child("nama").getValue().toString() : "Pegawai";
                        String jenis = document.child("jenis_cuti").getValue() != null ? document.child("jenis_cuti").getValue().toString() : "Cuti";
                        String tglMulai = document.child("tanggal_mulai").getValue() != null ? document.child("tanggal_mulai").getValue().toString() : "";
                        String tglSelesai = document.child("tanggal_selesai").getValue() != null ? document.child("tanggal_selesai").getValue().toString() : "";
                        String hari  = document.child("jumlah_hari").getValue() != null ? document.child("jumlah_hari").getValue().toString() : "0";
                        String alasan = document.child("alasan").getValue() != null ? document.child("alasan").getValue().toString() : "";
                        String nip   = document.child("nip").getValue() != null ? document.child("nip").getValue().toString() : "";

                        ((TextView) cardView.findViewById(R.id.tvNamaPemohon)).setText(nama);
                        ((TextView) cardView.findViewById(R.id.tvNipPemohon)).setText(!nip.isEmpty() ? "NIP: " + nip : "");
                        ((TextView) cardView.findViewById(R.id.tvJenisCuti)).setText(jenis);
                        ((TextView) cardView.findViewById(R.id.tvTanggalCuti)).setText(tglMulai + " s/d " + tglSelesai + " (" + hari + " Hari)");
                        ((TextView) cardView.findViewById(R.id.tvAlasan)).setText("Alasan: " + (!alasan.isEmpty() ? alasan : "-"));
                        TextView tvLbl = cardView.findViewById(R.id.tvLabelMendesak);
                        if (tvLbl != null) tvLbl.setVisibility(View.GONE);

                        Button btnLihatLampiran = cardView.findViewById(R.id.btnLihatLampiran);
                        String fileUrl = document.child("file_url").getValue(String.class);
                        if (fileUrl != null && !fileUrl.isEmpty() && !"null".equals(fileUrl)) {
                            btnLihatLampiran.setVisibility(View.VISIBLE);
                            btnLihatLampiran.setOnClickListener(v -> {
                                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(fileUrl))); }
                                catch (Exception e) { Toast.makeText(requireContext(), "Tidak dapat membuka lampiran.", Toast.LENGTH_SHORT).show(); }
                            });
                        } else { btnLihatLampiran.setVisibility(View.GONE); }

                        Button btnVerifikasi = cardView.findViewById(R.id.btnVerifikasi);
                        Button btnSetujui    = cardView.findViewById(R.id.btnSetujui);
                        Button btnTolak      = cardView.findViewById(R.id.btnTolak);

                        if (isKajurOnLeave) {
                            btnVerifikasi.setVisibility(View.VISIBLE);
                            btnVerifikasi.setText("Setujui (Kajur Cuti)");
                            btnVerifikasi.setOnClickListener(v -> new AlertDialog.Builder(requireContext())
                                    .setTitle("Konfirmasi Persetujuan Langsung")
                                    .setMessage("Kajur sedang cuti. Anda akan menyetujui langsung cuti ini. Lanjutkan?")
                                    .setPositiveButton("Ya", (dialog, which) -> prosesKeputusan(docId, "Disetujui Sekjur", ""))
                                    .setNegativeButton("Batal", null).show());
                            btnSetujui.setVisibility(View.GONE);
                        } else {
                            btnVerifikasi.setVisibility(View.VISIBLE);
                            btnVerifikasi.setText("Teruskan ke Kajur");
                            btnVerifikasi.setOnClickListener(v -> new AlertDialog.Builder(requireContext())
                                    .setTitle("Verifikasi Cuti")
                                    .setMessage("Apakah Anda yakin ingin memverifikasi dan meneruskan ke Kajur?")
                                    .setPositiveButton("Ya", (dialog, which) -> prosesKeputusan(docId, "Menunggu Kajur", ""))
                                    .setNegativeButton("Batal", null).show());
                            btnSetujui.setVisibility(View.GONE);
                        }
                        btnTolak.setOnClickListener(v -> tampilkanDialogTolak(docId));
                        llSekjurPendingContainer.addView(cardView);

                    } else if ("Menunggu Kajur".equalsIgnoreCase(status) || "Disetujui Kajur".equalsIgnoreCase(status)
                            || "Disetujui".equalsIgnoreCase(status) || "Diarsipkan".equalsIgnoreCase(status)
                            || "Disetujui Sekjur".equalsIgnoreCase(status)) {
                        verifiedCount++;
                    } else if ("Ditolak".equalsIgnoreCase(status)) { rejectedCount++; }
                }

                tvStatPending.setText(String.valueOf(pendingCount));
                tvStatVerified.setText(String.valueOf(verifiedCount));
                tvStatRejected.setText(String.valueOf(rejectedCount));

                if (!adaPending) {
                    LinearLayout emptyLayout = new LinearLayout(requireContext());
                    emptyLayout.setOrientation(LinearLayout.VERTICAL);
                    emptyLayout.setGravity(android.view.Gravity.CENTER);
                    emptyLayout.setPadding(16, 80, 16, 80);

                    TextView tvT = new TextView(requireContext());
                    tvT.setText("Semua Bersih!"); 
                    tvT.setTextColor(Color.parseColor("#006D3F"));
                    tvT.setTextSize(16f); 
                    tvT.setTypeface(null, android.graphics.Typeface.BOLD);
                    tvT.setGravity(android.view.Gravity.CENTER); 
                    tvT.setPadding(0, 0, 0, 8);

                    TextView tvS = new TextView(requireContext());
                    tvS.setText("Tidak ada pengajuan cuti\nyang perlu diverifikasi saat ini.");
                    tvS.setTextColor(Color.parseColor("#72777F")); 
                    tvS.setTextSize(14f);
                    tvS.setGravity(android.view.Gravity.CENTER);

                    emptyLayout.addView(tvT); 
                    emptyLayout.addView(tvS);
                    llSekjurPendingContainer.addView(emptyLayout);
                }

                if (tvSekjurNotifBadge != null) {
                    if (pendingCount > 0) { tvSekjurNotifBadge.setText(String.valueOf(pendingCount)); tvSekjurNotifBadge.setVisibility(View.VISIBLE); }
                    else { tvSekjurNotifBadge.setVisibility(View.GONE); }
                }

                Collections.sort(allCutiList, (a, b) -> {
                    String tA = a.get("created_at") != null ? String.valueOf(a.get("created_at")) : "";
                    String tB = b.get("created_at") != null ? String.valueOf(b.get("created_at")) : "";
                    return tB.compareTo(tA);
                });
                
                if (swipeRefreshSekjur != null) swipeRefreshSekjur.setRefreshing(false);
            }
            @Override public void onCancelled(DatabaseError e) {
                if (isAdded()) Toast.makeText(requireContext(), "Gagal memuat data cuti.", Toast.LENGTH_SHORT).show();
                if (swipeRefreshSekjur != null) swipeRefreshSekjur.setRefreshing(false);
            }
        });
    }

    private void prosesKeputusan(String docId, String statusKeputusan, String alasanTolak) {
        mDatabase.child("cuti_requests").child(docId).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot cutiSnapshot) {
                String idPemohon = cutiSnapshot.child("id_user").getValue(String.class);
                String jenisCuti = cutiSnapshot.child("jenis_cuti").getValue(String.class);
                Map<String, Object> update = new HashMap<>();
                update.put("status", statusKeputusan);
                update.put("updated_at", System.currentTimeMillis());
                if ("Disetujui Sekjur".equals(statusKeputusan)) update.put("approvedBy", "sekjur");
                if (!alasanTolak.isEmpty()) update.put("alasan_tolak", alasanTolak);

                Object jumlahHariVal = cutiSnapshot.child("jumlah_hari").getValue();
                long tmpJumlahHari = 0;
                if (jumlahHariVal != null) { try { tmpJumlahHari = Math.round(Double.parseDouble(String.valueOf(jumlahHariVal))); } catch (NumberFormatException ignored) {} }
                final long jumlahHari = tmpJumlahHari;

                mDatabase.child("cuti_requests").child(docId).updateChildren(update).addOnSuccessListener(aVoid -> {
                    if (!isAdded()) return;
                    if ("Disetujui Sekjur".equals(statusKeputusan) && idPemohon != null && jumlahHari > 0) {
                        mDatabase.child("users").child(idPemohon).child("kuota_cuti").addListenerForSingleValueEvent(new ValueEventListener() {
                            @Override public void onDataChange(DataSnapshot userSnap) {
                                Object kuotaObj = userSnap.getValue();
                                if (kuotaObj != null) { try { long cur = Math.round(Double.parseDouble(String.valueOf(kuotaObj))); mDatabase.child("users").child(idPemohon).child("kuota_cuti").setValue(Math.max(0, cur - jumlahHari)); } catch (NumberFormatException ignored) {} }
                            }
                            @Override public void onCancelled(DatabaseError err) {}
                        });
                    }
                    String pesan = "";
                    if ("Menunggu Kajur".equals(statusKeputusan)) pesan = "Cuti berhasil diverifikasi!";
                    else if ("Disetujui Sekjur".equals(statusKeputusan)) pesan = "Cuti berhasil disetujui oleh Sekjur!";
                    else pesan = "Cuti berhasil ditolak.";
                    Toast.makeText(requireContext(), pesan, Toast.LENGTH_SHORT).show();

                    if ("Disetujui Sekjur".equals(statusKeputusan)) {
                        try {
                            org.json.JSONObject cutiJson = new org.json.JSONObject();
                            for (DataSnapshot child : cutiSnapshot.getChildren()) {
                                cutiJson.put(child.getKey(), child.getValue());
                            }
                            cutiJson.put("status", "Disetujui Sekjur");
                            cutiJson.put("approvedBy", "sekjur");
                            PdfGenerator.generatePdfWithQRCode(requireContext(), cutiJson, docId, false);
                        } catch (Exception ex) {
                            Log.e("SekjurDashboard", "Gagal generate PDF", ex);
                        }
                    }

                    if (idPemohon != null && !idPemohon.isEmpty()) kirimNotifikasi(idPemohon, statusKeputusan, jenisCuti, alasanTolak);
                    loadSekjurData();
                }).addOnFailureListener(e -> { if (isAdded()) Toast.makeText(requireContext(), "Gagal memperbarui status cuti.", Toast.LENGTH_SHORT).show(); });
            }
            @Override public void onCancelled(DatabaseError e) {}
        });
    }

    private void kirimNotifikasi(String idPemohon, String statusKeputusan, String jenisCuti, String alasanTolak) {
        boolean disetujui    = "Disetujui Sekjur".equalsIgnoreCase(statusKeputusan);
        boolean diverifikasi = "Menunggu Kajur".equalsIgnoreCase(statusKeputusan);
        boolean ditolak      = "Ditolak".equalsIgnoreCase(statusKeputusan);
        String tipe  = ditolak ? "ditolak" : "disetujui";
        String judul = disetujui ? "✅ Cuti Disetujui Sekjur" : diverifikasi ? "⏳ Cuti Diverifikasi Sekjur" : "❌ Cuti Ditolak Sekjur";
        String isiCuti = jenisCuti != null ? jenisCuti : "Cuti";
        String pesanNotif = disetujui ? "Pengajuan " + isiCuti + " Anda telah disetujui oleh Sekretaris Jurusan."
                : diverifikasi ? "Pengajuan " + isiCuti + " Anda telah diverifikasi oleh Sekretaris Jurusan dan diteruskan ke Ketua Jurusan."
                : "Pengajuan " + isiCuti + " Anda ditolak oleh Sekretaris Jurusan." + (alasanTolak.isEmpty() ? "" : " Alasan: " + alasanTolak);
        Map<String, Object> notif = new HashMap<>();
        notif.put("id_user", idPemohon); notif.put("judul", judul); notif.put("pesan", pesanNotif);
        notif.put("tipe", tipe); notif.put("is_read", false); notif.put("created_at", System.currentTimeMillis());
        mDatabase.child("notifications").push().setValue(notif);
        if (diverifikasi) {
            Map<String, Object> notifKajur = new HashMap<>();
            notifKajur.put("id_user", "kajur"); notifKajur.put("judul", "📋 Permohonan Cuti Baru");
            notifKajur.put("pesan", "Pengajuan " + isiCuti + " telah diverifikasi Sekjur dan menunggu keputusan Anda.");
            notifKajur.put("tipe", "pengajuan_baru"); notifKajur.put("is_read", false); notifKajur.put("created_at", System.currentTimeMillis());
            mDatabase.child("notifications").push().setValue(notifKajur);
        }
    }

    private void tampilkanDialogTolak(String docId) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setTitle("Alasan Penolakan Cuti");
        final EditText input = new EditText(requireContext());
        input.setHint("Masukkan alasan penolakan..."); input.setPadding(40, 20, 40, 20);
        builder.setView(input);
        builder.setPositiveButton("Kirim", (d, w) -> {
            String alasan = input.getText().toString().trim();
            if (alasan.isEmpty()) Toast.makeText(requireContext(), "Alasan penolakan tidak boleh kosong!", Toast.LENGTH_SHORT).show();
            else prosesKeputusan(docId, "Ditolak", alasan);
        });
        builder.setNegativeButton("Batal", (d, w) -> d.cancel()).show();
    }
}
