package com.example.e_cuti;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.squareup.picasso.Picasso;

public class ProfileFragment extends Fragment {

    private TextView tvProfileName, tvProfileNip, tvProfileRole;
    private ImageView ivProfilePhoto;
    private LinearLayout btnLogout, btnPengaturanAkun, btnBantuan, btnUbahPassword;
    private View dividerUbahPassword;

    private String idUser = "";
    private String userRole = "";

    private DatabaseReference mDatabase;

    protected int getLayoutId() {
        return R.layout.activity_profile;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(getLayoutId(), container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        mDatabase = FirebaseDatabase.getInstance().getReference();

        SharedPreferences sharedPreferences = requireActivity().getSharedPreferences("E_CUTI_PREFS", requireActivity().MODE_PRIVATE);
        idUser   = sharedPreferences.getString("id_user", "");
        userRole = sharedPreferences.getString("role", "");

        if (idUser.isEmpty()) { keluarSesi(); return; }

        tvProfileName     = view.findViewById(R.id.tvProfileName);
        tvProfileNip      = view.findViewById(R.id.tvProfileNip);
        tvProfileRole     = view.findViewById(R.id.tvProfileRole);
        ivProfilePhoto    = view.findViewById(R.id.ivProfilePhoto);
        btnLogout         = view.findViewById(R.id.btnLogout);
        btnPengaturanAkun = view.findViewById(R.id.btnPengaturanAkun);
        btnBantuan        = view.findViewById(R.id.btnBantuan);
        btnUbahPassword   = view.findViewById(R.id.btnUbahPassword);
        dividerUbahPassword = view.findViewById(R.id.dividerUbahPassword);

        // Ubah Password diaktifkan untuk semua role sesuai instruksi terbaru
        if (btnUbahPassword != null) {
            btnUbahPassword.setOnClickListener(v -> {
                showChangePasswordDialog();
            });
        }

        if (btnPengaturanAkun != null) {
            btnPengaturanAkun.setOnClickListener(v -> {
                startActivity(new Intent(requireActivity(), PengaturanAkunActivity.class));
                requireActivity().overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
            });
        }
        if (btnBantuan != null) {
            btnBantuan.setOnClickListener(v -> {
                startActivity(new Intent(requireActivity(), BantuanActivity.class));
                requireActivity().overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
            });
        }
        if (btnLogout != null) btnLogout.setOnClickListener(v -> keluarSesi());

        loadProfileData();
    }

    @Override
    public void onResume() {
        super.onResume();
        loadProfileData();
    }

    private void loadProfileData() {
        if (tvProfileName != null) tvProfileName.setText("Memuat Data...");
        mDatabase.child("users").child(idUser).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot documentSnapshot) {
                if (!isAdded()) return;
                if (documentSnapshot.exists()) {
                    String nama  = documentSnapshot.child("nama").getValue(String.class);
                    Object nipObj = documentSnapshot.child("nip").getValue();
                    String nip   = nipObj != null ? String.valueOf(nipObj) : null;
                    String role  = documentSnapshot.child("role").getValue(String.class);
                    String email = documentSnapshot.child("email").getValue(String.class);
                    if (tvProfileName != null) tvProfileName.setText(nama != null ? nama : "Tanpa Nama");
                    if (tvProfileNip  != null) tvProfileNip.setText("NIP: " + (nip != null && !nip.isEmpty() ? nip : (email != null ? email : "-")));
                    if (tvProfileRole != null) tvProfileRole.setText(role != null && !role.isEmpty() ? role : "Dosen / Staf Pengajar");

                    String fotoUrl = documentSnapshot.child("foto_profil").getValue(String.class);
                    if (ivProfilePhoto != null) {
                        if (fotoUrl != null && !fotoUrl.isEmpty()) {
                            ivProfilePhoto.setPadding(0, 0, 0, 0);
                            ivProfilePhoto.setImageTintList(null);
                            String bustUrl = fotoUrl + (fotoUrl.contains("?") ? "&" : "?") + "t=" + System.currentTimeMillis();
                            Picasso.get().load(bustUrl).placeholder(R.drawable.ic_person).error(R.drawable.ic_person).into(ivProfilePhoto);
                        } else {
                            ivProfilePhoto.setImageResource(R.drawable.ic_person);
                        }
                    }
                } else {
                    if (tvProfileName != null) tvProfileName.setText("Profil tidak ditemukan");
                    Toast.makeText(requireContext(), "Data profil tidak ada di database.", Toast.LENGTH_SHORT).show();
                }
            }
            @Override
            public void onCancelled(DatabaseError databaseError) {
                if (!isAdded()) return;
                if (tvProfileName != null) tvProfileName.setText("Gagal memuat profil");
                Toast.makeText(requireContext(), "Gagal memuat data profil.", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showChangePasswordDialog() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || user.getEmail() == null) return;

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext());
        builder.setTitle("Ubah Password");

        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(45, 20, 45, 0);

        TextInputLayout tilOld = new TextInputLayout(requireContext());
        tilOld.setHint("Password Lama");
        tilOld.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
        TextInputEditText etOld = new TextInputEditText(requireContext());
        etOld.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        tilOld.addView(etOld);
        layout.addView(tilOld);

        TextInputLayout tilNew = new TextInputLayout(requireContext());
        tilNew.setHint("Password Baru");
        tilNew.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
        TextInputEditText etNew = new TextInputEditText(requireContext());
        etNew.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        tilNew.addView(etNew);
        layout.addView(tilNew);

        TextInputLayout tilConfirm = new TextInputLayout(requireContext());
        tilConfirm.setHint("Konfirmasi Password Baru");
        tilConfirm.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
        TextInputEditText etConfirm = new TextInputEditText(requireContext());
        etConfirm.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        tilConfirm.addView(etConfirm);
        layout.addView(tilConfirm);

        builder.setView(layout);

        builder.setPositiveButton("Simpan", (dialogInterface, i) -> {
            String oldPass = etOld.getText().toString().trim();
            String newPass = etNew.getText().toString().trim();
            String confirmPass = etConfirm.getText().toString().trim();

            if (oldPass.isEmpty() || newPass.isEmpty() || confirmPass.isEmpty()) {
                Toast.makeText(requireContext(), "Semua field harus diisi", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!newPass.equals(confirmPass)) {
                Toast.makeText(requireContext(), "Password baru tidak cocok", Toast.LENGTH_SHORT).show();
                return;
            }
            if (newPass.length() < 6) {
                Toast.makeText(requireContext(), "Password minimal 6 karakter", Toast.LENGTH_SHORT).show();
                return;
            }

            AuthCredential credential = EmailAuthProvider.getCredential(user.getEmail(), oldPass);
            user.reauthenticate(credential).addOnCompleteListener(task -> {
                if (task.isSuccessful()) {
                    user.updatePassword(newPass).addOnCompleteListener(task1 -> {
                        if (task1.isSuccessful()) {
                            Toast.makeText(requireContext(), "Password berhasil diubah", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(requireContext(), "Gagal: " + task1.getException().getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    });
                } else {
                    Toast.makeText(requireContext(), "Password lama salah", Toast.LENGTH_SHORT).show();
                }
            });
        });
        builder.setNegativeButton("Batal", (dialog, which) -> dialog.dismiss());
        builder.show();
    }

    private void keluarSesi() {
        if (!isAdded()) return;
        FirebaseAuth.getInstance().signOut();
        requireActivity().getSharedPreferences("E_CUTI_PREFS", requireActivity().MODE_PRIVATE).edit().clear().apply();
        Toast.makeText(requireContext(), "Berhasil keluar dari akun", Toast.LENGTH_SHORT).show();
        Intent intent = new Intent(requireActivity(), LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        requireActivity().overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
    }
}
