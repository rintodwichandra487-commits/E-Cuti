package com.example.e_cuti;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.MenuItem;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.material.bottomnavigation.BottomNavigationView;

public class MainActivity extends AppCompatActivity {

    private String userRole = "";
    private BottomNavigationView bottomNavigationView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        SharedPreferences prefs = getSharedPreferences("E_CUTI_PREFS", MODE_PRIVATE);
        userRole = prefs.getString("role", "");
        String idUser = prefs.getString("id_user", "");

        if (idUser.isEmpty()) {
            Toast.makeText(this, "Sesi berakhir, silakan login kembali.", Toast.LENGTH_SHORT).show();
            Intent loginIntent = new Intent(this, LoginActivity.class);
            loginIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(loginIntent);
            finish();
            return;
        }

        bottomNavigationView = findViewById(R.id.bottom_navigation);

        // Modify menu item title based on role
        if ("admin".equalsIgnoreCase(userRole)) {
            bottomNavigationView.getMenu().findItem(R.id.nav_dashboard).setTitle("Admin Panel");
        }

        bottomNavigationView.setOnItemSelectedListener(new BottomNavigationView.OnItemSelectedListener() {
            @Override
            public boolean onNavigationItemSelected(@NonNull MenuItem item) {
                int itemId = item.getItemId();
                if (itemId == R.id.nav_dashboard) {
                    loadDashboardFragment();
                    return true;
                } else if (itemId == R.id.nav_riwayat) {
                    loadFragment(new RiwayatFragment());
                    return true;
                } else if (itemId == R.id.nav_profile) {
                    loadProfileFragment();
                    return true;
                }
                return false;
            }
        });

        // Default to Dashboard
        if (savedInstanceState == null) {
            bottomNavigationView.setSelectedItemId(R.id.nav_dashboard);
        }
    }

    private void loadDashboardFragment() {
        Fragment dashboardFragment;
        if ("admin".equalsIgnoreCase(userRole)) {
            dashboardFragment = new AdminDashboardFragment();
        } else if ("kajur".equalsIgnoreCase(userRole)) {
            dashboardFragment = new KajurDashboardFragment();
        } else if ("sekjur".equalsIgnoreCase(userRole)) {
            dashboardFragment = new SekjurDashboardFragment();
        } else {
            dashboardFragment = new DashboardFragment();
        }
        loadFragment(dashboardFragment);
    }

    private void loadProfileFragment() {
        Fragment profileFragment;
        if ("admin".equalsIgnoreCase(userRole)) {
            profileFragment = new AdminProfileFragment();
        } else if ("kajur".equalsIgnoreCase(userRole)) {
            profileFragment = new KajurProfileFragment();
        } else if ("sekjur".equalsIgnoreCase(userRole)) {
            profileFragment = new SekjurProfileFragment();
        } else {
            profileFragment = new ProfileFragment();
        }
        loadFragment(profileFragment);
    }

    private void loadFragment(Fragment fragment) {
        FragmentManager fragmentManager = getSupportFragmentManager();
        FragmentTransaction transaction = fragmentManager.beginTransaction();
        transaction.replace(R.id.fragment_container, fragment);
        transaction.commit();
    }
}
