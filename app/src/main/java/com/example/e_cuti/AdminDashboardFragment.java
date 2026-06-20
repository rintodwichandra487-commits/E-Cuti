package com.example.e_cuti;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.squareup.picasso.Picasso;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class AdminDashboardFragment extends Fragment {

    // Tab controls
    private Button tabKelolaPengguna, tabSemuaCuti, tabTambahUser;
    private TextView tvAdminTabTitle, tvAdminGreetingName;
    private ImageView ivAdminDashboardPhoto;
    private LinearLayout llAdminUsersContainer, llAdminCutiContainer;
    private View llAdminAddUserForm;
    private LinearLayout llAdminCutiTabRoot;
    private ImageButton btnAdminNotifikasi;
    private TextView tvAdminNotifBadge;
    private SwipeRefreshLayout swipeRefreshAdmin;

    // Pengguna filter & pagination
    private LinearLayout llFilterPengguna;
    private EditText etFilterPengguna;
    private Spinner spFilterRolePengguna;
    private LinearLayout llPaginationPengguna;
    private Button btnPrevUsers, btnNextUsers;
    private TextView tvPageUsers;

    private List<Map<String, Object>> allUsersList      = new ArrayList<>();
    private List<Map<String, Object>> filteredUsersList = new ArrayList<>();
    private int currentUsersPage = 1;
    private static final int USERS_PER_PAGE = 5;

    // Cuti pagination
    private LinearLayout llPaginationCuti;
    private Button btnPrevCuti, btnNextCuti, btnAdminExportCsv;
    private TextView tvPageCuti;
    private int currentCutiPage = 1;
    private static final int CUTI_PER_PAGE = 5;

    // Tambah User form
    private EditText etRegNip, etRegNama, etRegPassword, etRegKuota;
    private Spinner spRegRole;
    private Button btnRegSubmit;

    // Statistik
    private TextView tvStatDisetujui, tvStatDitolak;

    // Filter Cuti
    private EditText etFilterCuti;
    private Spinner spFilterStatus, spFilterBulan;

    private List<Map<String, Object>> allCutiList      = new ArrayList<>();
    private List<Map<String, Object>> filteredCutiList = new ArrayList<>();
    private Set<String>               selectedCutiIds  = new HashSet<>();
    private Map<String, Integer>      userKuotaMap     = new HashMap<>();

    private String currentSearchQuery  = "";
    private String currentStatusFilter = "Semua Status";
    private String currentBulanFilter  = "Semua Bulan";
    private String currentRoleFilter   = "Semua";

    private String idUser   = "";
    private String namaUser = "";

    private DatabaseReference mDatabase;
    private FirebaseAuth auth;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.activity_admin_dashboard, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        mDatabase = FirebaseDatabase.getInstance().getReference();
        auth      = FirebaseAuth.getInstance();

        tvAdminTabTitle       = view.findViewById(R.id.tvAdminTabTitle);
        tvAdminGreetingName   = view.findViewById(R.id.tvAdminGreetingName);
        ivAdminDashboardPhoto = view.findViewById(R.id.ivAdminDashboardPhoto);
        llAdminUsersContainer = view.findViewById(R.id.llAdminUsersContainer);
        llAdminAddUserForm    = view.findViewById(R.id.cvAdminAddUserForm);
        llAdminCutiTabRoot    = view.findViewById(R.id.llAdminCutiTabRoot);
        llAdminCutiContainer  = view.findViewById(R.id.llAdminCutiContainer);

        tabKelolaPengguna = view.findViewById(R.id.tabKelolaPengguna);
        tabSemuaCuti      = view.findViewById(R.id.tabSemuaCuti);
        tabTambahUser     = view.findViewById(R.id.tabTambahUser);

        tabKelolaPengguna.setOnClickListener(v -> switchTab("pengguna"));
        tabSemuaCuti.setOnClickListener(v -> switchTab("cuti"));
        tabTambahUser.setOnClickListener(v -> switchTab("tambah"));

        btnAdminNotifikasi = view.findViewById(R.id.btnAdminNotifikasi);
        tvAdminNotifBadge  = view.findViewById(R.id.tvAdminNotifBadge);
        swipeRefreshAdmin  = view.findViewById(R.id.swipeRefreshAdmin);

        if (swipeRefreshAdmin != null) {
            swipeRefreshAdmin.setOnRefreshListener(() -> {
                if (llAdminUsersContainer.getVisibility() == View.VISIBLE) {
                    loadUsers();
                } else if (llAdminCutiTabRoot.getVisibility() == View.VISIBLE) {
                    loadAllCuti();
                } else {
                    swipeRefreshAdmin.setRefreshing(false);
                }
            });
        }

        llFilterPengguna     = view.findViewById(R.id.llFilterPengguna);
        etFilterPengguna     = view.findViewById(R.id.etFilterPengguna);
        spFilterRolePengguna = view.findViewById(R.id.spFilterRolePengguna);
        llPaginationPengguna = view.findViewById(R.id.llPaginationPengguna);
        btnPrevUsers         = view.findViewById(R.id.btnPrevUsers);
        btnNextUsers         = view.findViewById(R.id.btnNextUsers);
        tvPageUsers          = view.findViewById(R.id.tvPageUsers);

        llPaginationCuti = view.findViewById(R.id.llPaginationCuti);
        btnPrevCuti      = view.findViewById(R.id.btnPrevCuti);
        btnNextCuti      = view.findViewById(R.id.btnNextCuti);
        tvPageCuti       = view.findViewById(R.id.tvPageCuti);
        btnAdminExportCsv = view.findViewById(R.id.btnAdminExportCsv);

        if (btnAdminExportCsv != null) {
            btnAdminExportCsv.setOnClickListener(v -> {
                if (allCutiList.isEmpty()) {
                    Toast.makeText(requireContext(), "Tidak ada data untuk diekspor", Toast.LENGTH_SHORT).show();
                } else {
                    CsvGenerator.generateAndShareCsv(requireActivity(), allCutiList, "Admin_Semua");
                }
            });
        }

        etRegNip      = view.findViewById(R.id.etRegNip);
        etRegNama     = view.findViewById(R.id.etRegNama);
        etRegPassword = view.findViewById(R.id.etRegPassword);
        spRegRole     = view.findViewById(R.id.spRegRole);
        etRegKuota    = view.findViewById(R.id.etRegKuota);
        btnRegSubmit  = view.findViewById(R.id.btnRegSubmit);

        tvStatDisetujui = view.findViewById(R.id.tvStatDisetujui);
        tvStatDitolak   = view.findViewById(R.id.tvStatDitolak);

        etFilterCuti   = view.findViewById(R.id.etFilterCuti);
        spFilterStatus = view.findViewById(R.id.spFilterStatus);
        spFilterBulan  = view.findViewById(R.id.spFilterBulan);

        SharedPreferences prefs = requireActivity().getSharedPreferences("E_CUTI_PREFS", requireActivity().MODE_PRIVATE);
        idUser   = prefs.getString("id_user", "");
        namaUser = prefs.getString("nama", "");

        if (tvAdminGreetingName != null && !namaUser.isEmpty()) {
            tvAdminGreetingName.setText("Selamat Datang,\n" + namaUser);
        }
        loadAdminProfile();

        // Setup Spinner Filter Status
        String[] statusOptions = {"Semua Status", "Disetujui Kajur", "Disetujui Sekjur", "Disetujui", "Ditolak", "Diarsipkan"};
        ArrayAdapter<String> statusAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, statusOptions);
        statusAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        if (spFilterStatus != null) spFilterStatus.setAdapter(statusAdapter);

        // Setup Spinner Filter Bulan
        String[] bulanOptions = {"Semua Bulan", "Januari", "Februari", "Maret", "April",
                "Mei", "Juni", "Juli", "Agustus", "September", "Oktober", "November", "Desember"};
        ArrayAdapter<String> bulanAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, bulanOptions);
        bulanAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        if (spFilterBulan != null) spFilterBulan.setAdapter(bulanAdapter);

        if (btnRegSubmit != null) btnRegSubmit.setOnClickListener(v -> prosesDaftarUser());

        if (etFilterPengguna != null) {
            etFilterPengguna.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    currentUsersPage = 1; applyFilterAndPaginateUsers(s.toString());
                }
                @Override public void afterTextChanged(Editable s) {}
            });
        }

        if (spFilterRolePengguna != null) {
            String[] filterRoles = {"Semua", "Kajur", "Sekjur", "Dosen", "Tendik"};
            spFilterRolePengguna.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, filterRoles));
            spFilterRolePengguna.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                    currentRoleFilter = filterRoles[pos]; currentUsersPage = 1;
                    applyFilterAndPaginateUsers(etFilterPengguna != null ? etFilterPengguna.getText().toString() : "");
                }
                @Override public void onNothingSelected(AdapterView<?> p) {}
            });
        }

        if (btnPrevUsers != null) btnPrevUsers.setOnClickListener(v -> { if (currentUsersPage > 1) { currentUsersPage--; renderUsersPage(); } });
        if (btnNextUsers != null) btnNextUsers.setOnClickListener(v -> {
            int totalPages = (int) Math.ceil((double) filteredUsersList.size() / USERS_PER_PAGE);
            if (currentUsersPage < totalPages) { currentUsersPage++; renderUsersPage(); }
        });
        if (btnPrevCuti != null) btnPrevCuti.setOnClickListener(v -> { if (currentCutiPage > 1) { currentCutiPage--; renderCutiList(); } });
        if (btnNextCuti != null) btnNextCuti.setOnClickListener(v -> {
            int totalPages = (int) Math.ceil((double) filteredCutiList.size() / CUTI_PER_PAGE);
            if (currentCutiPage < totalPages) { currentCutiPage++; renderCutiList(); }
        });

        if (etFilterCuti != null) {
            etFilterCuti.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    currentSearchQuery = s.toString().trim().toLowerCase(); currentCutiPage = 1; applyFilterAndRenderCuti();
                }
                @Override public void afterTextChanged(Editable s) {}
            });
        }

        if (spFilterStatus != null) {
            spFilterStatus.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                    currentStatusFilter = statusOptions[pos]; currentCutiPage = 1; applyFilterAndRenderCuti();
                }
                @Override public void onNothingSelected(AdapterView<?> p) {}
            });
        }

        if (spFilterBulan != null) {
            spFilterBulan.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                    currentBulanFilter = bulanOptions[pos]; currentCutiPage = 1; applyFilterAndRenderCuti();
                }
                @Override public void onNothingSelected(AdapterView<?> p) {}
            });
        }

        if (btnAdminNotifikasi != null) {
            btnAdminNotifikasi.setOnClickListener(v -> {
                startActivity(new Intent(requireActivity(), NotifikasiActivity.class));
                requireActivity().overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
            });
        }

        switchTab("pengguna");
    }

    @Override
    public void onResume() {
        super.onResume();
        if (swipeRefreshAdmin != null) swipeRefreshAdmin.setRefreshing(true);
        if (llAdminCutiTabRoot.getVisibility() == View.VISIBLE) {
            loadAllCuti();
        } else if (llAdminUsersContainer.getVisibility() == View.VISIBLE) {
            loadUsers();
        } else {
            if (swipeRefreshAdmin != null) swipeRefreshAdmin.setRefreshing(false);
        }
    }

    // ── TAB SWITCHING ────────────────────────────────────────────────
    private void switchTab(String tabName) {
        int activeBg   = Color.parseColor("#002743"), activeText  = Color.WHITE;
        int inactiveBg = Color.parseColor("#EEF1F4"), inactiveText = Color.parseColor("#72777F");

        llAdminUsersContainer.setVisibility(View.GONE);
        llAdminCutiTabRoot.setVisibility(View.GONE);
        llAdminAddUserForm.setVisibility(View.GONE);
        if (llFilterPengguna    != null) llFilterPengguna.setVisibility(View.GONE);
        if (llPaginationPengguna != null) llPaginationPengguna.setVisibility(View.GONE);

        for (Button b : new Button[]{tabKelolaPengguna, tabSemuaCuti, tabTambahUser}) {
            b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(inactiveBg));
            b.setTextColor(inactiveText);
        }

        if ("pengguna".equals(tabName)) {
            tabKelolaPengguna.setBackgroundTintList(android.content.res.ColorStateList.valueOf(activeBg));
            tabKelolaPengguna.setTextColor(activeText);
            tvAdminTabTitle.setText("Kelola Pengguna");
            llAdminUsersContainer.setVisibility(View.VISIBLE);
            if (llFilterPengguna    != null) llFilterPengguna.setVisibility(View.VISIBLE);
            if (llPaginationPengguna != null) llPaginationPengguna.setVisibility(View.VISIBLE);
            currentRoleFilter = "Semua";
            if (spFilterRolePengguna != null) spFilterRolePengguna.setSelection(0);
            if (etFilterPengguna    != null) etFilterPengguna.setText("");
            currentUsersPage = 1;
            loadUsers();
        } else if ("cuti".equals(tabName)) {
            tabSemuaCuti.setBackgroundTintList(android.content.res.ColorStateList.valueOf(activeBg));
            tabSemuaCuti.setTextColor(activeText);
            tvAdminTabTitle.setText("Semua Pengajuan Cuti");
            llAdminCutiTabRoot.setVisibility(View.VISIBLE);
            loadAllCuti();
        } else if ("tambah".equals(tabName)) {
            tabTambahUser.setBackgroundTintList(android.content.res.ColorStateList.valueOf(activeBg));
            tabTambahUser.setTextColor(activeText);
            tvAdminTabTitle.setText("Registrasi User Baru");
            llAdminAddUserForm.setVisibility(View.VISIBLE);
            loadRoleSpinnerForAdd();
        }
    }

    // ── KELOLA PENGGUNA ──────────────────────────────────────────────
    private void loadAdminProfile() {
        if (idUser == null || idUser.isEmpty()) return;
        mDatabase.child("users").child(idUser).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!isAdded()) return;
                String fotoUrl = snapshot.child("foto_profil").getValue(String.class);
                if (ivAdminDashboardPhoto != null) {
                    if (fotoUrl != null && !fotoUrl.isEmpty()) {
                        ivAdminDashboardPhoto.setPadding(0, 0, 0, 0);
                        ivAdminDashboardPhoto.setImageTintList(null);
                        String bustUrl = fotoUrl + (fotoUrl.contains("?") ? "&" : "?") + "t=" + System.currentTimeMillis();
                        Picasso.get().load(bustUrl).placeholder(R.drawable.ic_person).error(R.drawable.ic_person).into(ivAdminDashboardPhoto);
                    } else {
                        ivAdminDashboardPhoto.setImageResource(R.drawable.ic_person);
                    }
                }
            }
            @Override public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void loadUsers() {
        mDatabase.child("users").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot dataSnapshot) {
                if (!isAdded()) return;
                allUsersList.clear(); userKuotaMap.clear();
                if (dataSnapshot.exists() && dataSnapshot.hasChildren()) {
                    for (DataSnapshot doc : dataSnapshot.getChildren()) {
                        Map<String, Object> uData = new HashMap<>();
                        for (DataSnapshot ds : doc.getChildren()) uData.put(ds.getKey(), ds.getValue());
                        String role = uData.get("role") != null ? String.valueOf(uData.get("role")).toLowerCase() : "";
                        if ("admin".equals(role)) continue;
                        uData.put("id", doc.getKey());
                        allUsersList.add(uData);
                        int kuota = 12;
                        try { kuota = Integer.parseInt(String.valueOf(doc.child("kuota_cuti").getValue())); } catch (Exception ignored) {}
                        userKuotaMap.put(doc.getKey(), kuota);
                    }
                }
                String q = etFilterPengguna != null && etFilterPengguna.getText() != null ? etFilterPengguna.getText().toString() : "";
                applyFilterAndPaginateUsers(q);
                if (swipeRefreshAdmin != null) swipeRefreshAdmin.setRefreshing(false);
            }
            @Override public void onCancelled(DatabaseError e) {
                if (isAdded()) Toast.makeText(requireContext(), "Gagal memuat data pengguna.", Toast.LENGTH_SHORT).show();
                if (swipeRefreshAdmin != null) swipeRefreshAdmin.setRefreshing(false);
            }
        });
    }

    private void applyFilterAndPaginateUsers(String query) {
        filteredUsersList.clear();
        query = query.toLowerCase().trim();
        for (Map<String, Object> user : allUsersList) {
            String nama = user.get("nama") != null ? String.valueOf(user.get("nama")).toLowerCase() : "";
            String nip  = user.get("nip")  != null ? String.valueOf(user.get("nip")).toLowerCase()  : "";
            String role = user.get("role") != null ? String.valueOf(user.get("role")) : "";
            boolean matchQuery = query.isEmpty() || nama.contains(query) || nip.contains(query);
            boolean matchRole  = currentRoleFilter.equalsIgnoreCase("Semua") || role.equalsIgnoreCase(currentRoleFilter);
            if (matchQuery && matchRole) filteredUsersList.add(user);
        }
        Collections.sort(filteredUsersList, (a, b) -> {
            String rA = a.get("role") != null ? String.valueOf(a.get("role")).toLowerCase() : "";
            String rB = b.get("role") != null ? String.valueOf(b.get("role")).toLowerCase() : "";
            return getRolePriority(rA) - getRolePriority(rB);
        });
        renderUsersPage();
    }

    private int getRolePriority(String role) {
        switch (role) { case "kajur": return 1; case "sekjur": return 2; case "admin": return 3; case "dosen": return 4; case "tendik": return 5; default: return 6; }
    }

    private void renderUsersPage() {
        if (!isAdded()) return;
        llAdminUsersContainer.removeAllViews();
        if (filteredUsersList.isEmpty()) {
            tambahLabelKosong(llAdminUsersContainer, "Tidak ada data pengguna.");
            if (llPaginationPengguna != null) llPaginationPengguna.setVisibility(View.GONE);
            return;
        }
        if (llPaginationPengguna != null) llPaginationPengguna.setVisibility(View.VISIBLE);
        int totalItems = filteredUsersList.size();
        int totalPages = (int) Math.ceil((double) totalItems / USERS_PER_PAGE);
        if (currentUsersPage > totalPages) currentUsersPage = totalPages;
        if (currentUsersPage < 1) currentUsersPage = 1;
        if (tvPageUsers != null) tvPageUsers.setText(currentUsersPage + " / " + totalPages);

        int start = (currentUsersPage - 1) * USERS_PER_PAGE;
        int end   = Math.min(start + USERS_PER_PAGE, totalItems);
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (int i = start; i < end; i++) {
            Map<String, Object> userMap = filteredUsersList.get(i);
            View cardView = inflater.inflate(R.layout.item_user_admin, llAdminUsersContainer, false);
            TextView tvNama    = cardView.findViewById(R.id.tvUserNama);
            TextView tvNip     = cardView.findViewById(R.id.tvUserNip);
            TextView tvRole    = cardView.findViewById(R.id.tvUserRole);
            TextView tvQuota   = cardView.findViewById(R.id.tvUserQuota);
            Button   btnEdit   = cardView.findViewById(R.id.btnEditQuota);
            Button   btnDelete = cardView.findViewById(R.id.btnDeleteUser);

            final String uId   = String.valueOf(userMap.get("id"));
            final String uNama = String.valueOf(userMap.get("nama"));
            String uNip        = String.valueOf(userMap.get("nip"));
            final String uRole = String.valueOf(userMap.get("role"));
            String uEmail      = String.valueOf(userMap.get("email"));
            int uQuota = 12;
            try { uQuota = Integer.parseInt(String.valueOf(userMap.get("kuota_cuti"))); } catch (Exception ignored) {}

            tvNama.setText(!"null".equals(uNama) ? uNama : "Tanpa Nama");
            tvNip.setText("NIP: " + (!"null".equals(uNip) && !uNip.isEmpty() ? uNip : (!"null".equals(uEmail) ? uEmail : "-")));
            tvRole.setText(!"null".equals(uRole) ? uRole : "dosen");
            tvQuota.setText("Email: " + (!"null".equals(uEmail) ? uEmail : "-") + " | Sisa Kuota: " + uQuota + " Hari");

            if (!"null".equals(uRole)) {
                if      (uRole.equalsIgnoreCase("admin"))  tvRole.setTextColor(Color.parseColor("#006D3F"));
                else if (uRole.equalsIgnoreCase("kajur"))  tvRole.setTextColor(Color.parseColor("#593100"));
                else if (uRole.equalsIgnoreCase("sekjur")) tvRole.setTextColor(Color.parseColor("#A86C00"));
                else if (uRole.equalsIgnoreCase("tendik")) tvRole.setTextColor(Color.parseColor("#6A0080"));
                else                                       tvRole.setTextColor(Color.parseColor("#0A3D62"));
            }
            final int finalUQuota = uQuota;
            btnEdit.setOnClickListener(v -> tunjukanDialogUbahPengguna(uId, uNama, uRole, finalUQuota));
            btnDelete.setOnClickListener(v -> tunjukanDialogHapusPengguna(uId, uNama));
            llAdminUsersContainer.addView(cardView);
        }
    }

    private void tunjukanDialogUbahPengguna(String targetUserId, String namaUserArg, String roleSekarang, int kuotaSekarang) {
        mDatabase.child("users").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                if (!isAdded()) return;
                boolean kajurExists = false, sekjurExists = false, adminExists = false;
                for (DataSnapshot userSnap : snapshot.getChildren()) {
                    if (userSnap.getKey() != null && userSnap.getKey().equals(targetUserId)) continue;
                    String r = userSnap.child("role").getValue(String.class);
                    if ("kajur".equalsIgnoreCase(r))  kajurExists  = true;
                    if ("sekjur".equalsIgnoreCase(r)) sekjurExists = true;
                    if ("admin".equalsIgnoreCase(r))  adminExists  = true;
                }
                List<String> availableRoles = new ArrayList<>();
                availableRoles.add("dosen"); availableRoles.add("tendik");
                if (!kajurExists)  availableRoles.add("kajur");
                if (!sekjurExists) availableRoles.add("sekjur");
                if (!adminExists)  availableRoles.add("admin");
                if (!availableRoles.contains(roleSekarang.toLowerCase())) availableRoles.add(0, roleSekarang.toLowerCase());

                AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
                builder.setTitle("Edit Akun: " + (namaUserArg != null ? namaUserArg : "User"));
                LinearLayout layout = new LinearLayout(requireContext());
                layout.setOrientation(LinearLayout.VERTICAL); layout.setPadding(50, 40, 50, 10);
                TextView tvRoleLabel = new TextView(requireContext()); tvRoleLabel.setText("Pilih Role:");
                layout.addView(tvRoleLabel);
                Spinner spinnerRole = new Spinner(requireContext());
                String[] rolesArr = availableRoles.toArray(new String[0]);
                spinnerRole.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, rolesArr));
                int selIndex = 0;
                for (int i = 0; i < rolesArr.length; i++) { if (rolesArr[i].equalsIgnoreCase(roleSekarang)) { selIndex = i; break; } }
                spinnerRole.setSelection(selIndex); layout.addView(spinnerRole);
                TextView tvKuotaLabel = new TextView(requireContext()); tvKuotaLabel.setText("Kuota Cuti Tahunan:"); tvKuotaLabel.setPadding(0, 30, 0, 0);
                layout.addView(tvKuotaLabel);
                EditText etKuota = new EditText(requireContext()); etKuota.setInputType(android.text.InputType.TYPE_CLASS_NUMBER); etKuota.setText(String.valueOf(kuotaSekarang));
                layout.addView(etKuota);
                builder.setView(layout);
                builder.setPositiveButton("Simpan", (dialog, which) -> {
                    String roleBaru = spinnerRole.getSelectedItem().toString();
                    int kuotaBaru = kuotaSekarang;
                    try { kuotaBaru = Integer.parseInt(etKuota.getText().toString()); } catch (Exception ignored) {}
                    Map<String, Object> updates = new HashMap<>();
                    updates.put("role", roleBaru); updates.put("kuota_cuti", kuotaBaru);
                    mDatabase.child("users").child(targetUserId).updateChildren(updates).addOnSuccessListener(aVoid -> {
                        if (isAdded()) Toast.makeText(requireContext(), "Akun berhasil diperbarui!", Toast.LENGTH_SHORT).show();
                        loadUsers();
                    });
                });
                builder.setNegativeButton("Batal", null).show();
            }
            @Override public void onCancelled(DatabaseError error) {
                if (isAdded()) Toast.makeText(requireContext(), "Gagal memuat data role.", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void tunjukanDialogHapusPengguna(String targetUserId, String namaUserArg) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Hapus Akun")
                .setMessage("Apakah Anda yakin ingin menghapus akun " + (namaUserArg != null ? namaUserArg : "ini") + "?\nData tidak dapat dikembalikan.")
                .setPositiveButton("Hapus", (dialog, which) ->
                        mDatabase.child("users").child(targetUserId).removeValue()
                                .addOnSuccessListener(aVoid -> { if (isAdded()) Toast.makeText(requireContext(), "Akun berhasil dihapus", Toast.LENGTH_SHORT).show(); loadUsers(); })
                                .addOnFailureListener(e -> { if (isAdded()) Toast.makeText(requireContext(), "Gagal menghapus akun", Toast.LENGTH_SHORT).show(); }))
                .setNegativeButton("Batal", null).show();
    }

    // ── SEMUA CUTI ───────────────────────────────────────────────────
    private void loadAllCuti() {
        if (!isAdded()) return;
        llAdminCutiContainer.removeAllViews();
        allCutiList.clear(); filteredCutiList.clear(); selectedCutiIds.clear();
        mDatabase.child("cuti_requests").limitToLast(500).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot dataSnapshot) {
                if (!isAdded()) return;
                if (!dataSnapshot.exists() || !dataSnapshot.hasChildren()) {
                    tambahLabelKosong(llAdminCutiContainer, "Tidak ada riwayat pengajuan cuti.");
                    if (llPaginationCuti != null) llPaginationCuti.setVisibility(View.GONE);
                    updateStatistik(); return;
                }
                for (DataSnapshot document : dataSnapshot.getChildren()) {
                    String userIdInDoc = document.child("id_user").getValue(String.class);
                    if (userIdInDoc == null || userIdInDoc.isEmpty()) { document.getRef().removeValue(); continue; }

                    Map<String, Object> cData = new HashMap<>();
                    for (DataSnapshot ds : document.getChildren()) cData.put(ds.getKey(), ds.getValue());

                    // Ensure status is present in the map for CSV export, default to "Menunggu" if missing
                    if (!cData.containsKey("status") || cData.get("status") == null) {
                        cData.put("status", "Menunggu");
                    }

                    cData.put("id", document.getKey());
                    allCutiList.add(cData);
                }
                Collections.sort(allCutiList, (a, b) -> {
                    String tA = a.get("created_at") != null ? String.valueOf(a.get("created_at")) : "";
                    String tB = b.get("created_at") != null ? String.valueOf(b.get("created_at")) : "";
                    return tB.compareTo(tA);
                });
                updateStatistik(); applyFilterAndRenderCuti();
                if (swipeRefreshAdmin != null) swipeRefreshAdmin.setRefreshing(false);
            }
            @Override public void onCancelled(DatabaseError e) {
                if (isAdded()) Toast.makeText(requireContext(), "Gagal memuat data cuti.", Toast.LENGTH_SHORT).show();
                if (swipeRefreshAdmin != null) swipeRefreshAdmin.setRefreshing(false);
            }
        });
    }

    private void updateStatistik() {
        int disetujui = 0, ditolak = 0;
        for (Map<String, Object> c : allCutiList) {
            String s = c.get("status") != null ? String.valueOf(c.get("status")).toLowerCase() : "";
            if (s.contains("disetujui") || s.contains("diarsipkan")) disetujui++;
            else if (s.contains("ditolak")) ditolak++;
        }
        if (tvStatDisetujui != null) tvStatDisetujui.setText(String.valueOf(disetujui));
        if (tvStatDitolak   != null) tvStatDitolak.setText(String.valueOf(ditolak));
    }

    private void applyFilterAndRenderCuti() {
        filteredCutiList.clear(); selectedCutiIds.clear();
        for (Map<String, Object> c : allCutiList) {
            if (!currentSearchQuery.isEmpty()) {
                String nama = c.get("nama") != null ? String.valueOf(c.get("nama")).toLowerCase() : "";
                String nip  = c.get("nip")  != null ? String.valueOf(c.get("nip")).toLowerCase()  : "";
                if (!nama.contains(currentSearchQuery) && !nip.contains(currentSearchQuery)) continue;
            }
            if (!"Semua Status".equals(currentStatusFilter)) {
                String status = c.get("status") != null ? String.valueOf(c.get("status")) : "Menunggu";
                if (!status.equalsIgnoreCase(currentStatusFilter)) continue;
            }
            if (!"Semua Bulan".equals(currentBulanFilter)) {
                String tglMulai = c.get("tanggal_mulai") != null ? String.valueOf(c.get("tanggal_mulai")) : "";
                int bulanIdx = getBulanIndex(currentBulanFilter);
                if (!tglMulai.isEmpty() && bulanIdx > 0) {
                    boolean match = false;
                    try {
                        if (tglMulai.contains("-") && tglMulai.length() >= 7) match = Integer.parseInt(tglMulai.substring(5, 7)) == bulanIdx;
                        else if (tglMulai.contains("/")) { String[] parts = tglMulai.split("/"); match = Integer.parseInt(parts[1]) == bulanIdx; }
                    } catch (Exception ignored) {}
                    if (!match) continue;
                }
            }
            filteredCutiList.add(c);
        }
        renderCutiList();
    }

    private int getBulanIndex(String namaBulan) {
        String[] bulan = {"Januari","Februari","Maret","April","Mei","Juni","Juli","Agustus","September","Oktober","November","Desember"};
        for (int i = 0; i < bulan.length; i++) { if (bulan[i].equalsIgnoreCase(namaBulan)) return i + 1; }
        return 0;
    }

    private void renderCutiList() {
        if (!isAdded()) return;
        llAdminCutiContainer.removeAllViews();
        if (filteredCutiList.isEmpty()) {
            tambahLabelKosong(llAdminCutiContainer, "Tidak ada data yang cocok dengan filter.");
            if (llPaginationCuti != null) llPaginationCuti.setVisibility(View.GONE); return;
        }
        if (llPaginationCuti != null) llPaginationCuti.setVisibility(View.VISIBLE);
        int totalItems = filteredCutiList.size(), totalPages = (int) Math.ceil((double) totalItems / CUTI_PER_PAGE);
        if (currentCutiPage > totalPages) currentCutiPage = totalPages;
        if (currentCutiPage < 1) currentCutiPage = 1;
        if (tvPageCuti != null) tvPageCuti.setText(currentCutiPage + " / " + totalPages);
        int start = (currentCutiPage - 1) * CUTI_PER_PAGE, end = Math.min(start + CUTI_PER_PAGE, totalItems);
        LayoutInflater inflater = LayoutInflater.from(requireContext());

        for (int i = start; i < end; i++) {
            Map<String, Object> cData = filteredCutiList.get(i);
            View cardView = inflater.inflate(R.layout.item_riwayat, llAdminCutiContainer, false);
            CheckBox cbPilih           = cardView.findViewById(R.id.cbPilihCuti);
            TextView tvJenis           = cardView.findViewById(R.id.tvJenisCuti);
            TextView tvAlasan          = cardView.findViewById(R.id.tvAlasan);
            TextView tvStatus          = cardView.findViewById(R.id.tvStatus);
            TextView tvTanggal         = cardView.findViewById(R.id.tvTanggalCuti);
            TextView tvKuota           = cardView.findViewById(R.id.tvKuotaCuti);
            TextView tvKeteranganTolak = cardView.findViewById(R.id.tvKeteranganTolak);
            Button   btnUnduhPDF       = cardView.findViewById(R.id.btnUnduhPDF);
            Button   btnLihatLampiran  = cardView.findViewById(R.id.btnLihatLampiran);
            Button   btnVerifikasi     = cardView.findViewById(R.id.btnVerifikasiCuti);
            Button   btnTolakCuti      = cardView.findViewById(R.id.btnTolakCuti);
            Button   btnBatalCuti      = cardView.findViewById(R.id.btnBatalCuti);

            if (btnBatalCuti  != null) btnBatalCuti.setVisibility(View.GONE);
            if (cbPilih       != null) cbPilih.setVisibility(View.GONE);

            String pemohon    = cData.get("nama")           != null ? String.valueOf(cData.get("nama"))           : "Pegawai";
            String jenisCuti  = cData.get("jenis_cuti")     != null ? String.valueOf(cData.get("jenis_cuti"))     : "Cuti";
            String tglMulai   = cData.get("tanggal_mulai")  != null ? String.valueOf(cData.get("tanggal_mulai"))  : "";
            String tglSelesai = cData.get("tanggal_selesai")!= null ? String.valueOf(cData.get("tanggal_selesai")): "";
            String alasan     = cData.get("alasan")         != null ? String.valueOf(cData.get("alasan"))         : "-";
            String statusCuti = cData.get("status")         != null ? String.valueOf(cData.get("status"))         : "Menunggu";
            String alasanTolak= cData.get("alasan_tolak")   != null ? String.valueOf(cData.get("alasan_tolak"))   : "";
            String lampiranUrl= cData.get("file_url")       != null ? String.valueOf(cData.get("file_url"))       : "";
            String userId     = cData.get("id_user")        != null ? String.valueOf(cData.get("id_user"))        : "";

            tvJenis.setText(pemohon + " — " + jenisCuti);
            tvAlasan.setText("Alasan: " + alasan);
            tvTanggal.setText(tglMulai + " s/d " + tglSelesai);
            if (tvKuota != null && userKuotaMap.containsKey(userId)) {
                tvKuota.setVisibility(View.VISIBLE); tvKuota.setText("Sisa Kuota: " + userKuotaMap.get(userId) + " hari");
            }
            tvStatus.setText(statusCuti);

            if (btnLihatLampiran != null) {
                if (lampiranUrl != null && !lampiranUrl.isEmpty() && !"null".equals(lampiranUrl)) {
                    btnLihatLampiran.setVisibility(View.VISIBLE);
                    btnLihatLampiran.setOnClickListener(v -> { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(lampiranUrl))); } catch (Exception e) { Toast.makeText(requireContext(), "Tidak dapat membuka lampiran.", Toast.LENGTH_SHORT).show(); } });
                } else { btnLihatLampiran.setVisibility(View.GONE); }
            }

            if (statusCuti.equalsIgnoreCase("Disetujui") || statusCuti.equalsIgnoreCase("Disetujui Kajur")
                    || statusCuti.equalsIgnoreCase("Disetujui Sekjur") || statusCuti.equalsIgnoreCase("Diarsipkan")) {
                tvStatus.setTextColor(Color.parseColor("#006D3F"));
                if (btnVerifikasi != null) btnVerifikasi.setVisibility(View.GONE);
                if (btnTolakCuti  != null) btnTolakCuti.setVisibility(View.GONE);
                if (btnUnduhPDF != null) {
                    btnUnduhPDF.setVisibility(View.VISIBLE);
                    final Map<String, Object> dataForPdf = new HashMap<>(cData);
                    btnUnduhPDF.setOnClickListener(v -> { try { PdfGenerator.generateCutiPdf(requireActivity(), new org.json.JSONObject(dataForPdf)); } catch (Exception e) { Toast.makeText(requireContext(), "Gagal membuat PDF.", Toast.LENGTH_SHORT).show(); } });
                }
            } else if (statusCuti.equalsIgnoreCase("Ditolak")) {
                tvStatus.setTextColor(Color.parseColor("#BA1A1A"));
                if (btnVerifikasi != null) btnVerifikasi.setVisibility(View.GONE);
                if (btnTolakCuti  != null) btnTolakCuti.setVisibility(View.GONE);
                if (!alasanTolak.isEmpty() && tvKeteranganTolak != null) { tvKeteranganTolak.setVisibility(View.VISIBLE); tvKeteranganTolak.setText("Keterangan: " + alasanTolak); }
                if (btnUnduhPDF != null) btnUnduhPDF.setVisibility(View.GONE);
            } else {
                tvStatus.setTextColor(Color.parseColor("#A86C00"));
                if (btnVerifikasi != null) btnVerifikasi.setVisibility(View.GONE);
                if (btnTolakCuti  != null) btnTolakCuti.setVisibility(View.GONE);
                if (btnUnduhPDF   != null) btnUnduhPDF.setVisibility(View.GONE);
            }
            llAdminCutiContainer.addView(cardView);
        }
    }

    // ── TAMBAH USER ──────────────────────────────────────────────────
    private void loadRoleSpinnerForAdd() {
        mDatabase.child("users").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                if (!isAdded()) return;
                boolean kajurExists = false, sekjurExists = false, adminExists = false;
                for (DataSnapshot userSnap : snapshot.getChildren()) {
                    String r = userSnap.child("role").getValue(String.class);
                    if ("kajur".equalsIgnoreCase(r))  kajurExists  = true;
                    if ("sekjur".equalsIgnoreCase(r)) sekjurExists = true;
                    if ("admin".equalsIgnoreCase(r))  adminExists  = true;
                }
                List<String> availableRoles = new ArrayList<>();
                availableRoles.add("dosen"); availableRoles.add("tendik");
                if (!kajurExists)  availableRoles.add("kajur");
                if (!sekjurExists) availableRoles.add("sekjur");
                if (!adminExists)  availableRoles.add("admin");
                if (spRegRole != null) {
                    ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, availableRoles.toArray(new String[0]));
                    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                    spRegRole.setAdapter(adapter);
                }
            }
            @Override public void onCancelled(DatabaseError error) {
                if (spRegRole != null && isAdded()) {
                    String[] fallback = {"dosen", "tendik", "kajur", "sekjur", "admin"};
                    spRegRole.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_item, fallback));
                }
            }
        });
    }

    private void prosesDaftarUser() {
        if (!isAdded()) return;
        String nipOrEmail = etRegNip.getText().toString().trim();
        String nama       = etRegNama.getText().toString().trim();
        String password   = etRegPassword.getText().toString().trim();
        String role       = spRegRole.getSelectedItem().toString();
        String kuotaStr   = etRegKuota != null && etRegKuota.getText() != null ? etRegKuota.getText().toString().trim() : "12";
        int kuota = 12;
        try { kuota = Integer.parseInt(kuotaStr); } catch (Exception e) {}

        if (nipOrEmail.isEmpty() || nama.isEmpty() || password.isEmpty()) {
            Toast.makeText(requireContext(), "Form registrasi tidak boleh kosong!", Toast.LENGTH_SHORT).show(); return;
        }
        if (password.length() < 6) {
            Toast.makeText(requireContext(), "Password minimal 6 karakter!", Toast.LENGTH_SHORT).show(); return;
        }

        String email = nipOrEmail.contains("@") ? nipOrEmail : nipOrEmail + "@ecuti.app";
        String nip   = nipOrEmail.contains("@") ? "" : nipOrEmail;
        btnRegSubmit.setEnabled(false); btnRegSubmit.setText("Mendaftarkan...");

        FirebaseApp secondaryApp;
        try { secondaryApp = FirebaseApp.getInstance("Secondary"); }
        catch (IllegalStateException e) {
            FirebaseOptions options = FirebaseApp.getInstance().getOptions();
            secondaryApp = FirebaseApp.initializeApp(requireActivity().getApplicationContext(), options, "Secondary");
        }
        FirebaseAuth auth2 = FirebaseAuth.getInstance(secondaryApp);
        int finalKuota = kuota;

        auth2.createUserWithEmailAndPassword(email, password).addOnSuccessListener(authResult -> {
            FirebaseUser newUser = authResult.getUser();
            if (newUser == null) { resetFormButton(); return; }
            Map<String, Object> userData = new HashMap<>();
            userData.put("uid", newUser.getUid()); userData.put("nama", nama); userData.put("email", email);
            userData.put("nip", nip); userData.put("role", role); userData.put("kuota_cuti", finalKuota);
            mDatabase.child("users").child(newUser.getUid()).setValue(userData)
                    .addOnSuccessListener(aVoid -> {
                        if (!isAdded()) return;
                        resetFormButton();
                        Toast.makeText(requireContext(), "✅ User \"" + nama + "\" berhasil didaftarkan!", Toast.LENGTH_LONG).show();
                        etRegNip.setText(""); etRegNama.setText(""); etRegPassword.setText("");
                        if (etRegKuota != null) etRegKuota.setText("12");
                        currentRoleFilter = "Semua"; currentUsersPage = 1;
                        switchTab("pengguna");
                    })
                    .addOnFailureListener(e -> { if (isAdded()) { resetFormButton(); Toast.makeText(requireContext(), "Akun dibuat, tapi gagal simpan profil.", Toast.LENGTH_LONG).show(); } });
        }).addOnFailureListener(e -> {
            if (isAdded()) { resetFormButton(); Toast.makeText(requireContext(), "Gagal mendaftarkan: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
        });
    }

    private void resetFormButton() {
        if (btnRegSubmit != null) { btnRegSubmit.setEnabled(true); btnRegSubmit.setText("Daftarkan"); }
    }

    // ── HELPER ───────────────────────────────────────────────────────
    private void tambahLabelKosong(LinearLayout container, String pesan) {
        if (!isAdded()) return;
        LinearLayout emptyLayout = new LinearLayout(requireContext());
        emptyLayout.setOrientation(LinearLayout.VERTICAL);
        emptyLayout.setGravity(android.view.Gravity.CENTER);
        emptyLayout.setPadding(16, 80, 16, 80);

        TextView tvT = new TextView(requireContext());
        tvT.setText("Data Kosong");
        tvT.setTextColor(Color.parseColor("#1A1C1E"));
        tvT.setTextSize(16f);
        tvT.setTypeface(null, android.graphics.Typeface.BOLD);
        tvT.setGravity(android.view.Gravity.CENTER);
        tvT.setPadding(0, 0, 0, 8);

        TextView tvS = new TextView(requireContext());
        tvS.setText(pesan);
        tvS.setTextColor(Color.parseColor("#72777F"));
        tvS.setTextSize(14f);
        tvS.setGravity(android.view.Gravity.CENTER);

        emptyLayout.addView(tvT);
        emptyLayout.addView(tvS);
        container.addView(emptyLayout);
    }
}
