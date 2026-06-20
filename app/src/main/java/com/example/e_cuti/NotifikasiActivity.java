package com.example.e_cuti;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

public class NotifikasiActivity extends AppCompatActivity {

    private ImageButton btnBack;
    private TextView    tvTandaiDibaca;
    private LinearLayout llNotifContainer;
    private TextView    tvUnreadCount;

    private String idUser = "";
    private String userRole = "dosen";
    private DatabaseReference mDatabase;
    private ValueEventListener notifListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notifikasi);

        mDatabase = FirebaseDatabase.getInstance().getReference();

        btnBack          = findViewById(R.id.btnBackNotif);
        tvTandaiDibaca   = findViewById(R.id.tvTandaiDibaca);
        llNotifContainer = findViewById(R.id.llNotifContainer);
        tvUnreadCount    = findViewById(R.id.tvUnreadCount);

        SharedPreferences prefs = getSharedPreferences("E_CUTI_PREFS", MODE_PRIVATE);
        idUser = prefs.getString("id_user", "");
        userRole = prefs.getString("role", "dosen");

        btnBack.setOnClickListener(v -> {
            finish();
            overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
        });
        tvTandaiDibaca.setOnClickListener(v -> tandaiSemuaDibaca());

        loadNotifikasi();
    }

    private void loadNotifikasi() {
        // Real-time listener: Otomatis update UI jika ada data berubah di Firebase
        notifListener = mDatabase.child("notifications")
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(DataSnapshot dataSnapshot) {
                        if (!isDestroyed()) {
                            renderNotifikasi(dataSnapshot);
                        }
                    }

                    @Override
                    public void onCancelled(DatabaseError databaseError) {
                        Log.e("RTDB_ERROR", "Error", databaseError.toException());
                    }
                });
    }

    private void renderNotifikasi(DataSnapshot dataSnapshot) {
        llNotifContainer.removeAllViews();
        int unreadCount = 0;
        int totalNotif = 0;

        LayoutInflater inflater = LayoutInflater.from(NotifikasiActivity.this);

        for (DataSnapshot document : dataSnapshot.getChildren()) {
            String notifUserId = document.child("id_user").getValue(String.class);
            // Match by exact id_user OR by role (e.g. "admin", "kajur")
            boolean isForMe = idUser.equals(notifUserId)
                    || (notifUserId != null && notifUserId.equalsIgnoreCase(userRole));
            if (!isForMe) continue;

            totalNotif++;
            String notifId = document.getKey();
            Boolean isRead = document.child("is_read").getValue(Boolean.class);
            if (isRead == null || !isRead) unreadCount++;

            View card = inflater.inflate(R.layout.item_notifikasi, llNotifContainer, false);

            TextView tvJudul   = card.findViewById(R.id.tvNotifJudul);
            TextView tvPesan   = card.findViewById(R.id.tvNotifPesan);
            TextView tvWaktu   = card.findViewById(R.id.tvNotifWaktu);
            View     dotUnread = card.findViewById(R.id.viewUnreadDot);
            ImageButton btnDelete = card.findViewById(R.id.btnDeleteNotif);


            String judul = document.child("judul").getValue(String.class);
            String pesan = document.child("pesan").getValue(String.class);
            Long createdAt = document.child("created_at").getValue(Long.class);

            tvJudul.setText(judul != null ? judul : "Notifikasi");
            tvPesan.setText(pesan != null ? pesan : "");
            
            if (createdAt != null) {
                tvWaktu.setText(DateUtils.getRelativeTimeSpanString(createdAt, 
                        System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS));
            }

            // Styling status baca
            if (isRead != null && isRead) {
                dotUnread.setVisibility(View.GONE);
                card.setBackgroundColor(Color.WHITE);
            } else {
                dotUnread.setVisibility(View.VISIBLE);
                card.setBackgroundColor(Color.parseColor("#E8F0FE"));
            }

            // Warna berdasarkan tipe
            String tipe = document.child("tipe").getValue(String.class);
            if ("disetujui".equals(tipe)) {
                tvJudul.setTextColor(Color.parseColor("#006D3F"));
            } else if ("ditolak".equals(tipe)) {
                tvJudul.setTextColor(Color.parseColor("#BA1A1A"));
            }

            // FITUR HAPUS
            btnDelete.setOnClickListener(v -> {
                new AlertDialog.Builder(NotifikasiActivity.this)
                        .setTitle("Hapus Notifikasi")
                        .setMessage("Apakah Anda yakin ingin menghapus notifikasi ini?")
                        .setPositiveButton("Hapus", (dialog, which) -> hapusNotifikasi(notifId))
                        .setNegativeButton("Batal", null)
                        .show();
            });


            // Klik Card untuk tandai dibaca
            card.setOnClickListener(v -> {
                if (isRead == null || !isRead) {
                    tandaiSatuDibaca(notifId);
                }
            });

            llNotifContainer.addView(card, 0); // Notifikasi terbaru muncul di paling atas
        }

        tvUnreadCount.setText(unreadCount + " belum dibaca");
        if (totalNotif == 0) {
            renderEmptyState();
        }
    }

    private void renderEmptyState() {
        TextView tvEmpty = new TextView(this);
        tvEmpty.setText("Tidak ada notifikasi.");
        tvEmpty.setGravity(android.view.Gravity.CENTER);
        tvEmpty.setPadding(0, 100, 0, 0);
        tvEmpty.setTextColor(Color.parseColor("#72777F"));
        llNotifContainer.addView(tvEmpty);
    }

    private void tandaiSatuDibaca(String notifId) {
        mDatabase.child("notifications").child(notifId).child("is_read").setValue(true);
    }

    private void hapusNotifikasi(String notifId) {
        mDatabase.child("notifications").child(notifId).removeValue()
                .addOnSuccessListener(aVoid -> Toast.makeText(this, "Notifikasi dihapus", Toast.LENGTH_SHORT).show())
                .addOnFailureListener(e -> Toast.makeText(this, "Gagal menghapus", Toast.LENGTH_SHORT).show());
    }

    private void tandaiSemuaDibaca() {
        mDatabase.child("notifications").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot dataSnapshot) {
                Map<String, Object> updates = new HashMap<>();
                for (DataSnapshot document : dataSnapshot.getChildren()) {
                    String notifUserId = document.child("id_user").getValue(String.class);
                    if (idUser.equals(notifUserId)
                            || (notifUserId != null && notifUserId.equalsIgnoreCase(userRole))) {
                        updates.put(document.getKey() + "/is_read", true);
                    }
                }
                if (!updates.isEmpty()) {
                    mDatabase.child("notifications").updateChildren(updates);
                }
            }
            @Override
            public void onCancelled(DatabaseError error) {}
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Penting: Lepas listener agar tidak memory leak
        if (mDatabase != null && notifListener != null) {
            mDatabase.child("notifications").removeEventListener(notifListener);
        }
    }
}
