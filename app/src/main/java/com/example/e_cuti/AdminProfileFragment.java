package com.example.e_cuti;

/**
 * AdminDashboardFragment - wraps ProfileFragment for Admin role.
 * Full AdminDashboard logic is kept in its own class to preserve
 * all tab/user management/cuti management functionality.
 */
public class AdminProfileFragment extends ProfileFragment {
    @Override
    protected int getLayoutId() {
        return R.layout.activity_profile_admin;
    }
}
