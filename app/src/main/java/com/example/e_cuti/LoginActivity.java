package com.example.e_cuti;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class LoginActivity extends AppCompatActivity {

    private EditText etUsername, etPassword;
    private Button btnLogin;
    private CheckBox cbRemember;
    private TextView tvHubungiAdmin, lupaPassword;

    private FirebaseAuth mAuth;
    private DatabaseReference mDatabase;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        // Inisialisasi Firebase Auth & Realtime Database
        mAuth = FirebaseAuth.getInstance();
        mDatabase = FirebaseDatabase.getInstance().getReference();

        etUsername = findViewById(R.id.etUsername);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        cbRemember = findViewById(R.id.cbRemember);
        lupaPassword = findViewById(R.id.lupaPassword);

        tvHubungiAdmin = findViewById(R.id.tvHubungiAdmin);

        btnLogin.setOnClickListener(v -> prosesLogin());

        lupaPassword.setOnClickListener(v -> showForgotPasswordDialog());

        // Butuh Bantuan → buka BantuanActivity
        tvHubungiAdmin.setOnClickListener(v -> {
            Intent i = new Intent(LoginActivity.this, BantuanActivity.class);
            startActivity(i);
            overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        });
    }

    private void showForgotPasswordDialog() {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(this);
        View view = getLayoutInflater().inflate(R.layout.dialog_forgot_password, null);
        EditText etEmailReset = view.findViewById(R.id.etEmailReset);
        builder.setView(view);

        builder.setPositiveButton("Kirim", (dialog, which) -> {
            String email = etEmailReset.getText().toString().trim();
            if (TextUtils.isEmpty(email)) {
                Toast.makeText(this, "Email tidak boleh kosong!", Toast.LENGTH_SHORT).show();
                return;
            }
            mAuth.sendPasswordResetEmail(email)
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            Toast.makeText(this, "Link reset password telah dikirim ke email Anda.", Toast.LENGTH_LONG).show();
                        } else {
                            Toast.makeText(this, "Gagal mengirim link: " + task.getException().getMessage(), Toast.LENGTH_LONG).show();
                        }
                    });
        });

        builder.setNegativeButton("Batal", (dialog, which) -> dialog.cancel());
        builder.show();
    }

    private void prosesLogin() {
        String inputId = etUsername.getText().toString().trim(); 
        String password = etPassword.getText().toString().trim();

        if (TextUtils.isEmpty(inputId) || TextUtils.isEmpty(password)) {
            Toast.makeText(this, "NIP/Email dan Password tidak boleh kosong!", Toast.LENGTH_SHORT).show();
            return;
        }

        btnLogin.setEnabled(false);
        btnLogin.setText("Memeriksa...");

        if (inputId.contains("@")) {
            // Login langsung dengan Email (khusus admin/pengguna email)
            lakukanLoginAuth(inputId, password);
        } else {
            // Login menggunakan NIP
            mDatabase.child("users").orderByChild("nip").equalTo(inputId).addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(DataSnapshot dataSnapshot) {
                    if (dataSnapshot.exists()) {
                        String email = null;
                        for (DataSnapshot userSnapshot : dataSnapshot.getChildren()) {
                            email = userSnapshot.child("email").getValue(String.class);
                            break; // ambil yang pertama
                        }
                        
                        if (email != null && !email.isEmpty()) {
                            lakukanLoginAuth(email, password);
                        } else {
                            btnLogin.setEnabled(true);
                            btnLogin.setText("Masuk");
                            Toast.makeText(LoginActivity.this, "Email tidak ditemukan untuk NIP ini.", Toast.LENGTH_LONG).show();
                        }
                    } else {
                        btnLogin.setEnabled(true);
                        btnLogin.setText("Masuk");
                        Toast.makeText(LoginActivity.this, "NIP tidak terdaftar.", Toast.LENGTH_LONG).show();
                    }
                }

                @Override
                public void onCancelled(DatabaseError databaseError) {
                    btnLogin.setEnabled(true);
                    btnLogin.setText("Masuk");
                    Toast.makeText(LoginActivity.this, "Gagal memeriksa NIP.", Toast.LENGTH_LONG).show();
                }
            });
        }
    }

    private void lakukanLoginAuth(String email, String password) {
        mAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = mAuth.getCurrentUser();
                        if (user != null) {
                            fetchUserRoleAndLogin(user.getUid());
                        }
                    } else {
                        btnLogin.setEnabled(true);
                        btnLogin.setText("Masuk");
                        Toast.makeText(LoginActivity.this, "Login Gagal: " + task.getException().getMessage(), Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void fetchUserRoleAndLogin(String uid) {
        // 2. Ambil data dari koleksi "users" di Realtime Database
        mDatabase.child("users").child(uid).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot dataSnapshot) {
                btnLogin.setEnabled(true);
                btnLogin.setText("Masuk");

                if (dataSnapshot.exists()) {
                    String nama = dataSnapshot.child("nama").getValue(String.class);
                    String role = dataSnapshot.child("role").getValue(String.class);

                    if (nama == null) nama = "Pengguna";
                    if (role == null) role = "";
                    
                    Object nipObj = dataSnapshot.child("nip").getValue();
                    String nip = nipObj != null ? String.valueOf(nipObj) : "";

                    // 3. Simpan sesi login ke SharedPreferences
                    SharedPreferences prefs = getSharedPreferences("E_CUTI_PREFS", MODE_PRIVATE);
                    SharedPreferences.Editor editor = prefs.edit();
                    editor.putString("id_user", uid);
                    editor.putString("nama", nama);
                    editor.putString("role", role);
                    editor.putString("nip", nip);
                    editor.putBoolean("is_logged_in", cbRemember.isChecked());
                    editor.apply();

                    Toast.makeText(LoginActivity.this, "Selamat datang, " + nama, Toast.LENGTH_SHORT).show();
                    navigateToDashboard(role, uid, nama);
                } else {
                    Toast.makeText(LoginActivity.this, "Data user tidak ditemukan di database.", Toast.LENGTH_LONG).show();
                    mAuth.signOut();
                }
            }

            @Override
            public void onCancelled(DatabaseError databaseError) {
                btnLogin.setEnabled(true);
                btnLogin.setText("Masuk");
                Log.e("RTDB_ERROR", databaseError.getMessage());
                Toast.makeText(LoginActivity.this, "Gagal mengambil data dari server.", Toast.LENGTH_LONG).show();
                mAuth.signOut();
            }
        });
    }

    private void navigateToDashboard(String role, String idUser, String nama) {
        Intent intent = new Intent(this, MainActivity.class);
        startActivity(intent);
        overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        finish();
    }
}
