package com.example.e_cuti;

import android.app.Application;
import com.google.firebase.database.FirebaseDatabase;

public class MyApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        
        // Menonaktifkan fitur offline persistence untuk Firebase Realtime Database
        // Ini memastikan data selalu disinkronkan secara langsung dari server
        FirebaseDatabase.getInstance().setPersistenceEnabled(false);

        // Inisialisasi Cloudinary
        java.util.Map<String, String> config = new java.util.HashMap<>();
        config.put("cloud_name", "dvuduaznb");
        config.put("api_key", "781411174413716");
        config.put("api_secret", "o76DdfJf_4tsDo5YmMYDI-zMMaw");
        com.cloudinary.android.MediaManager.init(this, config);
    }
}
