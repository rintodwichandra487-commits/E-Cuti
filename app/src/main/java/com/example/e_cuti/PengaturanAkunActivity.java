package com.example.e_cuti;

import android.app.ProgressDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.cloudinary.android.MediaManager;
import com.cloudinary.android.callback.ErrorInfo;
import com.cloudinary.android.callback.UploadCallback;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.squareup.picasso.Picasso;

import java.util.HashMap;
import java.util.Map;

public class PengaturanAkunActivity extends AppCompatActivity {

    private TextInputEditText etNama, etNip, etEmail, etJabatan, etUnitKerja, etTelepon;
    private ImageView ivFotoProfil;
    private TextView tvNamaUser, tvNipUser;
    private String idUser = "";
    private String oldEmail = "";
    private DatabaseReference mDatabase;
    private Uri imageUri;
    private ActivityResultLauncher<Intent> imagePickerLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pengaturan_akun);

        mDatabase = FirebaseDatabase.getInstance().getReference();
        SharedPreferences prefs = getSharedPreferences("E_CUTI_PREFS", MODE_PRIVATE);
        idUser = prefs.getString("id_user", "");

        initViews();
        loadProfile();

        imagePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        imageUri = result.getData().getData();
                        uploadFotoProfil();
                    }
                }
        );
    }

    private void initViews() {
        etNama = findViewById(R.id.etNama);
        etNip = findViewById(R.id.etNip);
        etEmail = findViewById(R.id.etEmail);
        etJabatan = findViewById(R.id.etJabatan);
        etUnitKerja = findViewById(R.id.etUnitKerja);
        etTelepon = findViewById(R.id.etTelepon);
        ivFotoProfil = findViewById(R.id.ivFotoProfil);
        tvNamaUser = findViewById(R.id.tvNamaUser);
        tvNipUser = findViewById(R.id.tvNipUser);
        
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.rlFotoProfil).setOnClickListener(v -> pickImage());
        findViewById(R.id.btnSimpanAkun).setOnClickListener(v -> simpanPerubahan());
    }

    private void pickImage() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setType("image/*");
        imagePickerLauncher.launch(intent);
    }

    private void uploadFotoProfil() {
        if (imageUri == null) return;
        ProgressDialog pd = new ProgressDialog(this);
        pd.setMessage("Mengunggah foto...");
        pd.setCancelable(false);
        pd.show();

        MediaManager.get().upload(imageUri)
            .option("folder", "profile_pictures")
            .option("public_id", idUser)
            .option("resource_type", "image")
            .callback(new UploadCallback() {
                @Override
                public void onStart(String requestId) {}

                @Override
                public void onProgress(String requestId, long bytes, long totalBytes) {}

                @Override
                public void onSuccess(String requestId, Map resultData) {
                    String downloadUrl = (String) resultData.get("secure_url");
                    String finalUrl = downloadUrl + "?t=" + System.currentTimeMillis();

                    mDatabase.child("users").child(idUser).child("foto_profil").setValue(finalUrl)
                        .addOnSuccessListener(aVoid -> {
                            pd.dismiss();
                            ivFotoProfil.setPadding(0, 0, 0, 0);
                            ivFotoProfil.setImageTintList(null);
                            Picasso.get().load(finalUrl)
                                    .placeholder(R.drawable.ic_person)
                                    .error(R.drawable.ic_person)
                                    .into(ivFotoProfil);
                            
                            Toast.makeText(PengaturanAkunActivity.this, "Foto berhasil diperbarui", Toast.LENGTH_SHORT).show();
                        });
                }

                @Override
                public void onError(String requestId, ErrorInfo error) {
                    pd.dismiss();
                    Log.e("UPLOAD_FOTO", error.getDescription());
                    Toast.makeText(PengaturanAkunActivity.this, "Gagal unggah foto: " + error.getDescription(), Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onReschedule(String requestId, ErrorInfo error) {}
            })
            .dispatch();
    }

    private void loadProfile() {
        mDatabase.child("users").child(idUser).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    String nama = snapshot.child("nama").getValue(String.class);
                    String nip = String.valueOf(snapshot.child("nip").getValue());
                    oldEmail = snapshot.child("email").getValue(String.class);
                    
                    etNama.setText(nama);
                    etNip.setText(nip);
                    etEmail.setText(oldEmail);
                    etJabatan.setText(snapshot.child("jabatan").getValue(String.class));
                    etUnitKerja.setText(snapshot.child("unit_kerja").getValue(String.class));
                    etTelepon.setText(snapshot.child("telepon").getValue(String.class));

                    if (tvNamaUser != null) tvNamaUser.setText(nama);
                    if (tvNipUser != null) tvNipUser.setText("NIP: " + nip);

                    String fotoUrl = snapshot.child("foto_profil").getValue(String.class);
                    if (fotoUrl != null && !fotoUrl.isEmpty()) {
                        ivFotoProfil.setPadding(0, 0, 0, 0);
                        ivFotoProfil.setImageTintList(null);
                        String bustUrl = fotoUrl + (fotoUrl.contains("?") ? "&" : "?") + "t=" + System.currentTimeMillis();
                        Picasso.get().load(bustUrl).placeholder(R.drawable.ic_person).error(R.drawable.ic_person).into(ivFotoProfil);
                    }
                }
            }
            @Override public void onCancelled(DatabaseError error) {}
        });
    }

    private void simpanPerubahan() {
        String nama = etNama.getText().toString().trim();
        String nip = etNip.getText().toString().trim();
        String emailBaru = etEmail.getText().toString().trim();
        
        if (nama.isEmpty() || emailBaru.isEmpty()) {
            Toast.makeText(this, "Nama dan Email tidak boleh kosong", Toast.LENGTH_SHORT).show();
            return;
        }

        ProgressDialog pd = new ProgressDialog(this);
        pd.setMessage("Menyimpan perubahan...");
        pd.setCancelable(false);
        pd.show();

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) { pd.dismiss(); return; }

        if (!emailBaru.equalsIgnoreCase(oldEmail)) {
            // Flow Re-autentikasi untuk ganti email
            promptReauthenticate(user, password -> {
                pd.setMessage("Mengirim email verifikasi ke alamat baru...");
                user.verifyBeforeUpdateEmail(emailBaru).addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        pd.dismiss();
                        new MaterialAlertDialogBuilder(this)
                                .setTitle("Verifikasi Diperlukan")
                                .setMessage("Link konfirmasi telah dikirim ke " + emailBaru + ". Silakan klik link tersebut untuk mengaktifkan email baru. Data lainnya telah disimpan.")
                                .setPositiveButton("Mengerti", (d, w) -> proceedUpdateDatabase(nama, nip, emailBaru, pd))
                                .show();
                    } else {
                        pd.dismiss();
                        handleAuthError(task.getException());
                    }
                });
            }, pd);
        } else {
            proceedUpdateDatabase(nama, nip, oldEmail, pd);
        }
    }

    private void promptReauthenticate(FirebaseUser user, OnReauthSuccess success, ProgressDialog pd) {
        pd.dismiss();
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this);
        builder.setTitle("Konfirmasi Keamanan");
        builder.setMessage("Masukkan password Anda untuk mengubah email.");

        TextInputLayout layout = new TextInputLayout(this);
        layout.setPadding(45, 20, 45, 0);
        layout.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
        TextInputEditText input = new TextInputEditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        layout.addView(input);
        builder.setView(layout);

        builder.setPositiveButton("Lanjut", (d, w) -> {
            String pass = input.getText().toString();
            if (pass.isEmpty()) return;
            pd.setMessage("Memverifikasi...");
            pd.show();
            AuthCredential credential = EmailAuthProvider.getCredential(user.getEmail(), pass);
            user.reauthenticate(credential).addOnCompleteListener(task -> {
                if (task.isSuccessful()) success.onSuccess(pass);
                else { pd.dismiss(); Toast.makeText(this, "Password salah!", Toast.LENGTH_SHORT).show(); }
            });
        });
        builder.setNegativeButton("Batal", (d, w) -> d.dismiss());
        builder.show();
    }

    private void proceedUpdateDatabase(String nama, String nip, String email, ProgressDialog pd) {
        if (!pd.isShowing()) pd.show();
        pd.setMessage("Sinkronisasi database...");

        Map<String, Object> up = new HashMap<>();
        up.put("nama", nama);
        up.put("nip", nip);
        up.put("email", email);
        up.put("jabatan", etJabatan.getText().toString());
        up.put("unit_kerja", etUnitKerja.getText().toString());
        up.put("telepon", etTelepon.getText().toString());

        mDatabase.child("users").child(idUser).updateChildren(up).addOnSuccessListener(aVoid -> {
            pd.dismiss();
            SharedPreferences.Editor ed = getSharedPreferences("E_CUTI_PREFS", MODE_PRIVATE).edit();
            ed.putString("nama", nama);
            ed.putString("email", email);
            ed.putString("nip", nip);
            ed.apply();
            Toast.makeText(this, "Profil diperbarui!", Toast.LENGTH_SHORT).show();
            finish();
        }).addOnFailureListener(e -> {
            pd.dismiss();
            Toast.makeText(this, "Gagal sinkron DB", Toast.LENGTH_SHORT).show();
        });
    }

    private void handleAuthError(Exception e) {
        String msg = "Terjadi kesalahan";
        if (e instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) e).getErrorCode();
            if (code.equals("ERROR_OPERATION_NOT_ALLOWED")) msg = "Fitur ubah email dibatasi sistem keamanan Firebase.";
            else if (code.equals("ERROR_EMAIL_ALREADY_IN_USE")) msg = "Email sudah digunakan akun lain.";
        }
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    interface OnReauthSuccess { void onSuccess(String password); }
}