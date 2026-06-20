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
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class KajurDashboardFragment extends Fragment {

    private TextView     tvKajurDate, tvKajurGreetingName;
    private ImageView    ivKajurDashboardPhoto;
    private TextView     tvStatPending, tvStatApproved, tvStatRejected;
    private LinearLayout llKajurPendingContainer;
    private ImageButton  btnKajurNotifikasi;
    private TextView     tvKajurNotifBadge;
    private Button       btnKajurAjukanCuti;
    private SwipeRefreshLayout swipeRefreshKajur;

    private String idUser   = "";
    private String namaUser = "";

    private DatabaseReference mDatabase;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.activity_kajur_dashboard, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        mDatabase = FirebaseDatabase.getInstance().getReference();

        tvKajurDate             = view.findViewById(R.id.tvKajurDate);
        tvKajurGreetingName     = view.findViewById(R.id.tvKajurGreetingName);
        ivKajurDashboardPhoto   = view.findViewById(R.id.ivKajurDashboardPhoto);
        tvStatPending           = view.findViewById(R.id.tvStatPending);
        tvStatApproved          = view.findViewById(R.id.tvStatApproved);
        tvStatRejected          = view.findViewById(R.id.tvStatRejected);
        llKajurPendingContainer = view.findViewById(R.id.llKajurPendingContainer);
        btnKajurNotifikasi      = view.findViewById(R.id.btnKajurNotifikasi);
        tvKajurNotifBadge       = view.findViewById(R.id.tvKajurNotifBadge);
        btnKajurAjukanCuti      = view.findViewById(R.id.btnKajurAjukanCuti);
        swipeRefreshKajur       = view.findViewById(R.id.swipeRefreshKajur);

        if (swipeRefreshKajur != null) {
            swipeRefreshKajur.setOnRefreshListener(this::loadKajurData);
        }

        SharedPreferences prefs = requireActivity().getSharedPreferences("E_CUTI_PREFS", requireActivity().MODE_PRIVATE);
        idUser   = prefs.getString("id_user", "");
        namaUser = prefs.getString("nama", "");

        setTanggalDanSapaan();
        loadKajurData();

        btnKajurNotifikasi.setOnClickListener(v -> {
            Intent intentNotif = new Intent(requireActivity(), NotifikasiActivity.class);
            startActivity(intentNotif);
            requireActivity().overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        });

        btnKajurAjukanCuti.setOnClickListener(v -> {
            Intent intent = new Intent(requireActivity(), FormCutiActivity.class);
            intent.putExtra("id_user", idUser);
            intent.putExtra("nama", namaUser);
            startActivity(intent);
            requireActivity().overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (swipeRefreshKajur != null) swipeRefreshKajur.setRefreshing(true);
        loadKajurData();
    }

    private void setTanggalDanSapaan() {
        SimpleDateFormat sdf = new SimpleDateFormat("EEEE, dd MMMM yyyy", new Locale("id", "ID"));
        tvKajurDate.setText(sdf.format(Calendar.getInstance().getTime()));
        Calendar c = Calendar.getInstance();
        int jam = c.get(Calendar.HOUR_OF_DAY);
        String sapaan = "Selamat Pagi";
        if (jam >= 12 && jam < 15)      sapaan = "Selamat Siang";
        else if (jam >= 15 && jam < 18) sapaan = "Selamat Sore";
        else if (jam >= 18)             sapaan = "Selamat Malam";
        tvKajurGreetingName.setText(sapaan + ",\n" + (namaUser != null && !namaUser.isEmpty() ? namaUser : "Kajur"));
    }

    private void loadKajurData() {
        if (idUser != null && !idUser.isEmpty()) {
            mDatabase.child("users").child(idUser).addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    if (!isAdded()) return;
                    String fotoUrl = snapshot.child("foto_profil").getValue(String.class);
                    if (ivKajurDashboardPhoto != null) {
                        if (fotoUrl != null && !fotoUrl.isEmpty()) {
                            ivKajurDashboardPhoto.setPadding(0, 0, 0, 0);
                            ivKajurDashboardPhoto.setImageTintList(null);
                            String bustUrl = fotoUrl + (fotoUrl.contains("?") ? "&" : "?") + "t=" + System.currentTimeMillis();
                            Picasso.get().load(bustUrl).placeholder(R.drawable.ic_person).error(R.drawable.ic_person).into(ivKajurDashboardPhoto);
                        } else {
                            ivKajurDashboardPhoto.setImageResource(R.drawable.ic_person);
                        }
                    }
                }
                @Override public void onCancelled(@NonNull DatabaseError error) {}
            });
        }

        mDatabase.child("cuti_requests").limitToLast(200).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot dataSnapshot) {
                if (!isAdded()) return;
                int pendingCount  = 0, approvedCount = 0, rejectedCount = 0;
                llKajurPendingContainer.removeAllViews();
                LayoutInflater inflater = LayoutInflater.from(requireContext());
                boolean adaPending = false;

                for (DataSnapshot document : dataSnapshot.getChildren()) {
                    String status = document.child("status").getValue(String.class);
                    String userIdInDoc = document.child("id_user").getValue(String.class);
                    if (userIdInDoc == null || userIdInDoc.isEmpty()) { document.getRef().removeValue(); continue; }
                    if (status == null) status = "Menunggu";

                    if ("Menunggu Kajur".equalsIgnoreCase(status)) {
                        pendingCount++; adaPending = true;
                        View cardView = inflater.inflate(R.layout.item_pengajuan_kajur, llKajurPendingContainer, false);
                        String docId    = document.getKey();
                        Object namaObj  = document.child("nama").getValue();
                        Object jenisObj = document.child("jenis_cuti").getValue();
                        Object tglMulaiObj = document.child("tanggal_mulai").getValue();
                        Object tglSelesaiObj = document.child("tanggal_selesai").getValue();
                        Object hariObj  = document.child("jumlah_hari").getValue();
                        Object alasanObj = document.child("alasan").getValue();
                        Object nipObj   = document.child("nip").getValue();

                        String nama     = namaObj != null ? namaObj.toString() : "Pegawai";
                        String jenis    = jenisObj != null ? jenisObj.toString() : "Cuti";
                        String tglMulai = tglMulaiObj != null ? tglMulaiObj.toString() : "";
                        String tglSelesai = tglSelesaiObj != null ? tglSelesaiObj.toString() : "";
                        String hari     = hariObj != null ? hariObj.toString() : "0";
                        String alasan   = alasanObj != null ? alasanObj.toString() : "";
                        String nip      = nipObj != null ? nipObj.toString() : "";

                        TextView tvNama       = cardView.findViewById(R.id.tvNamaPemohon);
                        TextView tvNip        = cardView.findViewById(R.id.tvNipPemohon);
                        TextView tvJenis      = cardView.findViewById(R.id.tvJenisCuti);
                        TextView tvTanggal    = cardView.findViewById(R.id.tvTanggalCuti);
                        TextView tvAlasan     = cardView.findViewById(R.id.tvAlasan);
                        TextView tvLabelMendesak = cardView.findViewById(R.id.tvLabelMendesak);
                        Button   btnLihatLampiran = cardView.findViewById(R.id.btnLihatLampiran);
                        Button   btnTolak     = cardView.findViewById(R.id.btnTolak);
                        Button   btnSetujui   = cardView.findViewById(R.id.btnSetujui);
                        Button   btnVerifikasi = cardView.findViewById(R.id.btnVerifikasi);

                        tvNama.setText(nama);
                        tvNip.setText(!nip.isEmpty() ? "NIP: " + nip : "");
                        tvJenis.setText(jenis);
                        tvTanggal.setText(tglMulai + " s/d " + tglSelesai + " (" + hari + " Hari)");
                        tvAlasan.setText("Alasan: " + (!alasan.isEmpty() ? alasan : "-"));
                        if (tvLabelMendesak != null) tvLabelMendesak.setVisibility(View.GONE);
                        if (btnVerifikasi != null) btnVerifikasi.setVisibility(View.GONE);

                        String fileUrl = document.child("file_url").getValue(String.class);
                        if (fileUrl != null && !fileUrl.isEmpty() && !"null".equals(fileUrl)) {
                            btnLihatLampiran.setVisibility(View.VISIBLE);
                            btnLihatLampiran.setOnClickListener(v -> {
                                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(fileUrl))); }
                                catch (Exception e) { Toast.makeText(requireContext(), "Tidak dapat membuka lampiran.", Toast.LENGTH_SHORT).show(); }
                            });
                        } else { btnLihatLampiran.setVisibility(View.GONE); }

                        btnSetujui.setOnClickListener(v ->
                                new AlertDialog.Builder(requireContext())
                                        .setTitle("Konfirmasi Persetujuan")
                                        .setMessage("Apakah Anda yakin ingin menyetujui cuti ini?")
                                        .setPositiveButton("Ya", (dialog, which) -> prosesKeputusan(docId, "Disetujui Kajur", ""))
                                        .setNegativeButton("Batal", null).show()
                        );
                        btnTolak.setOnClickListener(v -> tampilkanDialogTolak(docId));
                        llKajurPendingContainer.addView(cardView);

                    } else if ("Disetujui Kajur".equalsIgnoreCase(status) || "Disetujui".equalsIgnoreCase(status) || "Diarsipkan".equalsIgnoreCase(status)) {
                        approvedCount++;
                    } else if ("Ditolak".equalsIgnoreCase(status)) {
                        rejectedCount++;
                    }
                }

                tvStatPending.setText(String.valueOf(pendingCount));
                tvStatApproved.setText(String.valueOf(approvedCount));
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
                    tvS.setText("Tidak ada pengajuan cuti\nyang perlu disetujui saat ini.");
                    tvS.setTextColor(Color.parseColor("#72777F")); 
                    tvS.setTextSize(14f);
                    tvS.setGravity(android.view.Gravity.CENTER);

                    emptyLayout.addView(tvT); 
                    emptyLayout.addView(tvS);
                    llKajurPendingContainer.addView(emptyLayout);
                }

                if (tvKajurNotifBadge != null) {
                    if (pendingCount > 0) { tvKajurNotifBadge.setText(String.valueOf(pendingCount)); tvKajurNotifBadge.setVisibility(View.VISIBLE); }
                    else { tvKajurNotifBadge.setVisibility(View.GONE); }
                }
                if (swipeRefreshKajur != null) swipeRefreshKajur.setRefreshing(false);
            }
            @Override
            public void onCancelled(DatabaseError e) {
                if (!isAdded()) return;
                Toast.makeText(requireContext(), "Gagal memuat data cuti.", Toast.LENGTH_SHORT).show();
                if (swipeRefreshKajur != null) swipeRefreshKajur.setRefreshing(false);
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
                if (!alasanTolak.isEmpty()) update.put("alasan_tolak", alasanTolak);
                // Tandai Kajur sebagai approver
                if ("Disetujui Kajur".equals(statusKeputusan)) {
                    update.put("approvedBy", "kajur");
                    update.put("approved_at", System.currentTimeMillis());
                }

                Object jumlahHariVal = cutiSnapshot.child("jumlah_hari").getValue();
                long tmpJumlahHari = 0;
                if (jumlahHariVal != null) { try { tmpJumlahHari = Math.round(Double.parseDouble(String.valueOf(jumlahHariVal))); } catch (NumberFormatException ignored) {} }
                final long jumlahHari = tmpJumlahHari;

                mDatabase.child("cuti_requests").child(docId).updateChildren(update).addOnSuccessListener(aVoid -> {
                    if (!isAdded()) return;
                    if ("Disetujui Kajur".equals(statusKeputusan) && idPemohon != null && jumlahHari > 0) {
                        // Kurangi kuota cuti pemohon
                        mDatabase.child("users").child(idPemohon).child("kuota_cuti").addListenerForSingleValueEvent(new ValueEventListener() {
                            @Override public void onDataChange(DataSnapshot userSnap) {
                                Object kuotaObj = userSnap.getValue();
                                if (kuotaObj != null) { try { long cur = Math.round(Double.parseDouble(String.valueOf(kuotaObj))); long nw = Math.max(0, cur - jumlahHari); mDatabase.child("users").child(idPemohon).child("kuota_cuti").setValue(nw); } catch (NumberFormatException ignored) {} }
                            }
                            @Override public void onCancelled(DatabaseError err) {}
                        });

                        // ─── GENERATE PDF DENGAN QR CODE TANDA TANGAN DIGITAL ───────────
                        // Ambil semua data cuti yang sudah diupdate untuk PDF
                        mDatabase.child("cuti_requests").child(docId).addListenerForSingleValueEvent(new ValueEventListener() {
                            @Override
                            public void onDataChange(DataSnapshot freshSnapshot) {
                                if (!isAdded()) return;
                                try {
                                    org.json.JSONObject cutiJson = new org.json.JSONObject();
                                    cutiJson.put("id",              docId);
                                    cutiJson.put("nama",            safeStr(freshSnapshot, "nama"));
                                    cutiJson.put("nip",             safeStr(freshSnapshot, "nip"));
                                    cutiJson.put("role",            safeStr(freshSnapshot, "role"));
                                    cutiJson.put("jenis_cuti",      safeStr(freshSnapshot, "jenis_cuti"));
                                    cutiJson.put("alasan",          safeStr(freshSnapshot, "alasan"));
                                    cutiJson.put("tanggal_mulai",   safeStr(freshSnapshot, "tanggal_mulai"));
                                    cutiJson.put("tanggal_selesai", safeStr(freshSnapshot, "tanggal_selesai"));
                                    cutiJson.put("status",          "Disetujui Kajur");
                                    cutiJson.put("approvedBy",      safeStr(freshSnapshot, "approvedBy"));
                                    cutiJson.put("bypass_sekjur",   Boolean.TRUE.equals(freshSnapshot.child("bypass_sekjur").getValue(Boolean.class)));
                                    // Generate PDF!
                                    PdfGenerator.generatePdfWithQRCode(requireContext(), cutiJson, docId, false);
                                } catch (Exception e) {
                                    android.util.Log.e("KajurDashboard", "Error build JSON for PDF: " + e.getMessage());
                                }
                            }
                            @Override public void onCancelled(DatabaseError error) {}
                        });
                        // ────────────────────────────────────────────────────────────────
                    }
                    String pesan = "Disetujui Kajur".equals(statusKeputusan) ? "✅ Cuti disetujui! Surat PDF sedang dibuat..." : "Cuti berhasil ditolak.";
                    Toast.makeText(requireContext(), pesan, Toast.LENGTH_LONG).show();
                    if (idPemohon != null && !idPemohon.isEmpty()) kirimNotifikasi(idPemohon, statusKeputusan, jenisCuti, alasanTolak);
                    loadKajurData();
                }).addOnFailureListener(e -> { if (isAdded()) Toast.makeText(requireContext(), "Gagal memperbarui status cuti.", Toast.LENGTH_SHORT).show(); });
            }
            @Override public void onCancelled(DatabaseError e) {}
        });
    }

    /** Helper aman ambil String dari DataSnapshot */
    private String safeStr(DataSnapshot snap, String key) {
        Object val = snap.child(key).getValue();
        return val != null ? val.toString() : "";
    }

    private void kirimNotifikasi(String idPemohon, String statusKeputusan, String jenisCuti, String alasanTolak) {
        boolean disetujui = "Disetujui Kajur".equalsIgnoreCase(statusKeputusan);
        String tipe  = disetujui ? "disetujui" : "ditolak";
        String judul = disetujui ? "✅ Cuti Disetujui" : "❌ Cuti Ditolak";
        String isiCuti = jenisCuti != null ? jenisCuti : "Cuti";
        String pesanNotif = disetujui ? "Pengajuan " + isiCuti + " Anda telah disetujui oleh Ketua Jurusan."
                : "Pengajuan " + isiCuti + " Anda ditolak." + (alasanTolak.isEmpty() ? "" : " Alasan: " + alasanTolak);
        Map<String, Object> notif = new HashMap<>();
        notif.put("id_user", idPemohon); notif.put("judul", judul); notif.put("pesan", pesanNotif);
        notif.put("tipe", tipe); notif.put("is_read", false); notif.put("created_at", System.currentTimeMillis());
        mDatabase.child("notifications").push().setValue(notif);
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
