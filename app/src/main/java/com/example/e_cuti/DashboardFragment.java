package com.example.e_cuti;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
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
import java.util.List;
import java.util.Locale;

public class DashboardFragment extends Fragment {

    private TextView tvDate, tvGreetingName, tvSisaKuota, tvPeriode, tvNotifBadge;
    private ImageView ivDashboardPhoto;
    private LinearLayout btnAjukanCuti, btnRiwayatCuti, llRecentRequestsContainer;
    private ImageButton ibNotifications;
    private SwipeRefreshLayout swipeRefreshDashboard;

    private String idUser   = "";
    private String namaUser = "";

    private DatabaseReference mDatabase;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.activity_dashboard, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        mDatabase = FirebaseDatabase.getInstance().getReference();

        tvDate                    = view.findViewById(R.id.tvDate);
        tvGreetingName            = view.findViewById(R.id.tvGreetingName);
        ivDashboardPhoto          = view.findViewById(R.id.ivDashboardPhoto);
        tvSisaKuota               = view.findViewById(R.id.tvSisaKuota);
        tvPeriode                 = view.findViewById(R.id.tvPeriode);
        btnAjukanCuti             = view.findViewById(R.id.btnAjukanCuti);
        btnRiwayatCuti            = view.findViewById(R.id.btnRiwayatCuti);
        llRecentRequestsContainer = view.findViewById(R.id.llRecentRequestsContainer);
        ibNotifications           = view.findViewById(R.id.ibNotifications);
        tvNotifBadge              = view.findViewById(R.id.tvNotifBadge);
        swipeRefreshDashboard     = view.findViewById(R.id.swipeRefreshDashboard);

        if (swipeRefreshDashboard != null) {
            swipeRefreshDashboard.setOnRefreshListener(() -> {
                if (idUser != null && !idUser.isEmpty()) {
                    loadDashboardData(idUser);
                } else {
                    swipeRefreshDashboard.setRefreshing(false);
                }
            });
        }

        SharedPreferences prefs = requireActivity().getSharedPreferences("E_CUTI_PREFS", requireActivity().MODE_PRIVATE);
        idUser   = prefs.getString("id_user", "");
        namaUser = prefs.getString("nama", "");

        setTanggalDanSapaan();

        if (btnAjukanCuti != null) {
            btnAjukanCuti.setOnClickListener(v -> {
                Intent intent = new Intent(requireActivity(), FormCutiActivity.class);
                intent.putExtra("id_user", idUser);
                intent.putExtra("nama", namaUser);
                startActivity(intent);
                requireActivity().overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
            });
        }

        if (btnRiwayatCuti != null) {
            btnRiwayatCuti.setOnClickListener(v -> {
                if (getActivity() instanceof MainActivity) {
                    com.google.android.material.bottomnavigation.BottomNavigationView bnv = getActivity().findViewById(R.id.bottom_navigation);
                    if (bnv != null) {
                        bnv.setSelectedItemId(R.id.nav_riwayat);
                    }
                }
            });
        }

        if (ibNotifications != null) {
            ibNotifications.setOnClickListener(v -> {
                Intent intent = new Intent(requireActivity(), NotifikasiActivity.class);
                intent.putExtra("id_user", idUser);
                startActivity(intent);
                requireActivity().overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
            });
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (idUser != null && !idUser.isEmpty()) {
            if (swipeRefreshDashboard != null) swipeRefreshDashboard.setRefreshing(true);
            loadDashboardData(idUser);
        }
    }

    private void setTanggalDanSapaan() {
        if (tvDate == null) return;
        SimpleDateFormat sdf = new SimpleDateFormat("EEEE, dd MMMM yyyy", new Locale("id", "ID"));
        tvDate.setText(sdf.format(Calendar.getInstance().getTime()));

        Calendar c = Calendar.getInstance();
        int jam = c.get(Calendar.HOUR_OF_DAY);
        String sapaan = "Selamat Pagi";
        if (jam >= 12 && jam < 15)      sapaan = "Selamat Siang";
        else if (jam >= 15 && jam < 18) sapaan = "Selamat Sore";
        else if (jam >= 18)             sapaan = "Selamat Malam";

        if (tvGreetingName != null) tvGreetingName.setText(sapaan + ",\n" + (namaUser != null ? namaUser : "Pegawai"));
        if (tvPeriode != null) tvPeriode.setText("Periode: Tahun " + c.get(Calendar.YEAR));
    }

    private void loadDashboardData(String userId) {
        setTanggalDanSapaan();

        mDatabase.child("users").child(userId).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot userSnapshot) {
                int maxKuota = 12;
                if (userSnapshot.exists() && userSnapshot.hasChild("kuota_cuti")) {
                    Object quotaObj = userSnapshot.child("kuota_cuti").getValue();
                    if (quotaObj != null) {
                        try { maxKuota = (int) Math.round(Double.parseDouble(quotaObj.toString())); }
                        catch (NumberFormatException ignored) {}
                    }
                }
                hitungSisaKuota(userId, maxKuota);
                
                String fotoUrl = userSnapshot.child("foto_profil").getValue(String.class);
                if (ivDashboardPhoto != null) {
                    if (fotoUrl != null && !fotoUrl.isEmpty()) {
                        ivDashboardPhoto.setPadding(0, 0, 0, 0);
                        ivDashboardPhoto.setImageTintList(null);
                        String bustUrl = fotoUrl + (fotoUrl.contains("?") ? "&" : "?") + "t=" + System.currentTimeMillis();
                        Picasso.get().load(bustUrl).placeholder(R.drawable.ic_person).error(R.drawable.ic_person).into(ivDashboardPhoto);
                    } else {
                        ivDashboardPhoto.setImageResource(R.drawable.ic_person);
                    }
                }
            }
            @Override public void onCancelled(DatabaseError e) { hitungSisaKuota(userId, 12); }
        });

        if (tvNotifBadge != null) {
            mDatabase.child("notifications").orderByChild("id_user").equalTo(userId)
                    .addValueEventListener(new ValueEventListener() {
                        @Override
                        public void onDataChange(DataSnapshot dataSnapshot) {
                            if (!isAdded()) return;
                            int unread = 0;
                            for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                                Boolean isRead = snapshot.child("is_read").getValue(Boolean.class);
                                if (isRead != null && !isRead) unread++;
                            }
                            if (unread > 0) { tvNotifBadge.setVisibility(View.VISIBLE); tvNotifBadge.setText(unread > 9 ? "9+" : String.valueOf(unread)); }
                            else { tvNotifBadge.setVisibility(View.GONE); }
                        }
                        @Override public void onCancelled(DatabaseError e) {}
                    });
        }
    }

    private void hitungSisaKuota(String userId, int finalMaxKuota) {
        mDatabase.child("cuti_requests").limitToLast(100).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot dataSnapshot) {
                if (!isAdded()) return;
                int totalCutiTahunan = 0;
                List<DataSnapshot> requests = new ArrayList<>();

                for (DataSnapshot document : dataSnapshot.getChildren()) {
                    String userIdInDoc = document.child("id_user").getValue(String.class);
                    if (userIdInDoc == null || !userIdInDoc.equals(userId)) continue;
                    requests.add(document);
                    Object statusObj = document.child("status").getValue();
                    Object jenisObj  = document.child("jenis_cuti").getValue();
                    String status = statusObj != null ? statusObj.toString() : "";
                    String jenis  = jenisObj  != null ? jenisObj.toString()  : "";
                    if ("Cuti Tahunan".equals(jenis) && ("Disetujui".equals(status) || "Disetujui Kajur".equals(status))) {
                        Object hariObj = document.child("jumlah_hari").getValue();
                        if (hariObj != null) { try { totalCutiTahunan += (int) Double.parseDouble(hariObj.toString()); } catch (NumberFormatException ignored) {} }
                    }
                }

                int sisaKuota = Math.max(0, finalMaxKuota - totalCutiTahunan);
                if (tvSisaKuota != null) tvSisaKuota.setText(String.valueOf(sisaKuota));

                Collections.sort(requests, (d1, d2) -> {
                    Object c1Obj = d1.child("created_at").getValue();
                    Object c2Obj = d2.child("created_at").getValue();
                    if (c1Obj != null && c2Obj != null) {
                        try { return Long.compare(Long.parseLong(c2Obj.toString()), Long.parseLong(c1Obj.toString())); }
                        catch (NumberFormatException ignored) {}
                    }
                    String t1 = d1.child("tanggal_mulai").getValue() != null ? d1.child("tanggal_mulai").getValue().toString() : "";
                    String t2 = d2.child("tanggal_mulai").getValue() != null ? d2.child("tanggal_mulai").getValue().toString() : "";
                    return t2.compareTo(t1);
                });

                if (llRecentRequestsContainer == null) return;
                llRecentRequestsContainer.removeAllViews();

                if (requests.isEmpty()) {
                    LinearLayout emptyLayout = new LinearLayout(requireContext());
                    emptyLayout.setOrientation(LinearLayout.VERTICAL);
                    emptyLayout.setGravity(android.view.Gravity.CENTER);
                    emptyLayout.setPadding(0, 80, 0, 80);

                    TextView tvT = new TextView(requireContext());
                    tvT.setText("Belum Ada Permohonan"); 
                    tvT.setTextColor(Color.parseColor("#1A1C1E"));
                    tvT.setTextSize(16f); 
                    tvT.setTypeface(null, android.graphics.Typeface.BOLD);
                    tvT.setGravity(android.view.Gravity.CENTER); 
                    tvT.setPadding(0, 0, 0, 8);

                    TextView tvS = new TextView(requireContext());
                    tvS.setText("Anda belum memiliki permohonan cuti.\nKlik 'Ajukan Cuti' untuk mulai.");
                    tvS.setTextColor(Color.parseColor("#72777F")); 
                    tvS.setTextSize(14f);
                    tvS.setGravity(android.view.Gravity.CENTER);

                    emptyLayout.addView(tvT); 
                    emptyLayout.addView(tvS);
                    llRecentRequestsContainer.addView(emptyLayout);
                } else {
                    int limit = Math.min(requests.size(), 5);
                    for (int i = 0; i < limit; i++) {
                        DataSnapshot cuti = requests.get(i);
                        String jenis  = cuti.child("jenis_cuti").getValue() != null ? cuti.child("jenis_cuti").getValue().toString() : "Cuti";
                        String tgl    = cuti.child("tanggal_mulai").getValue() != null ? cuti.child("tanggal_mulai").getValue().toString() : "-";
                        String hr     = cuti.child("jumlah_hari").getValue() != null ? cuti.child("jumlah_hari").getValue().toString() : "0";
                        String status = cuti.child("status").getValue() != null ? cuti.child("status").getValue().toString() : "Menunggu";
                        tambahCardRiwayat(jenis, tgl + " (" + hr + " Hari)", status);
                    }
                }
                if (swipeRefreshDashboard != null) swipeRefreshDashboard.setRefreshing(false);
            }
            @Override public void onCancelled(DatabaseError e) {
                if (isAdded()) Toast.makeText(requireContext(), "Gagal memuat data dashboard.", Toast.LENGTH_SHORT).show();
                if (swipeRefreshDashboard != null) swipeRefreshDashboard.setRefreshing(false);
            }
        });
    }

    private void tambahCardRiwayat(String jenis, String tanggal, String statusCuti) {
        if (!isAdded()) return;
        View cardView = LayoutInflater.from(requireContext()).inflate(R.layout.item_riwayat, llRecentRequestsContainer, false);
        TextView tvJenis   = cardView.findViewById(R.id.tvJenisCuti);
        TextView tvTanggal = cardView.findViewById(R.id.tvTanggalCuti);
        TextView tvStatus  = cardView.findViewById(R.id.tvStatus);
        TextView tvAlasan  = cardView.findViewById(R.id.tvAlasan);

        tvJenis.setText(jenis);
        tvTanggal.setText(tanggal);
        tvStatus.setText(statusCuti);
        if (tvAlasan != null) tvAlasan.setVisibility(View.GONE);

        if (statusCuti.contains("Disetujui")) tvStatus.setTextColor(Color.parseColor("#006D3F"));
        else if (statusCuti.equalsIgnoreCase("Ditolak")) tvStatus.setTextColor(Color.parseColor("#BA1A1A"));
        else tvStatus.setTextColor(Color.parseColor("#A86C00"));

        llRecentRequestsContainer.addView(cardView);
    }
}
