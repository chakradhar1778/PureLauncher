package com.example.purelauncher; // CHANGE THIS

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private RecyclerView rvAppList;
    private AppAdapter appAdapter;
    private List<AppInfo> allInstalledApps = new ArrayList<>();
    private SharedPreferences vaultPrefs;

    private final long TWENTY_FOUR_HOURS = 24 * 60 * 60 * 1000L;

    public final androidx.activity.result.ActivityResultLauncher<Intent> clickerLauncher = registerForActivityResult(
            new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    String unlockedPkg = result.getData().getStringExtra("UNLOCKED_PACKAGE");
                    Intent launchIntent = getPackageManager().getLaunchIntentForPackage(unlockedPkg);
                    if (launchIntent != null) {
                        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(launchIntent);
                    }
                }
            }
    );

    // --- PROPERLY PLACED ONRESUME METHOD ---
    @Override
    protected void onResume() {
        super.onResume();

        // Check 1: Do we have Usage Stats?
        if (!hasUsageStatsPermission()) {
            new AlertDialog.Builder(this)
                    .setTitle("Permission Required")
                    .setMessage("PureLauncher requires Usage Access to track your digital wellbeing and enforce friction limits.")
                    .setCancelable(false) // Forces them to interact with it
                    .setPositiveButton("Grant Access", (dialog, which) -> {
                        startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
                    })
                    .show();
            return; // Stop checking further until this is fixed
        }

        // Check 2: Are we the Default Launcher?
        if (!isDefaultLauncher()) {
            new AlertDialog.Builder(this)
                    .setTitle("Set as Default Launcher")
                    .setMessage("To prevent bypassing the lock screen, PureLauncher must be set as your Default Home App.")
                    .setCancelable(false)
                    .setPositiveButton("Set Default", (dialog, which) -> {
                        startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
                    })
                    .show();
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Start the AppLock Background Service
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            startForegroundService(new Intent(this, AppMonitorService.class));
        } else {
            startService(new Intent(this, AppMonitorService.class));
        }

        vaultPrefs = getSharedPreferences("VaultPrefs", Context.MODE_PRIVATE);

        View bottomSheet = findViewById(R.id.app_drawer_sheet);
        BottomSheetBehavior<View> behavior = BottomSheetBehavior.from(bottomSheet);
        behavior.setState(BottomSheetBehavior.STATE_COLLAPSED);

        rvAppList = findViewById(R.id.rv_app_list);
        rvAppList.setLayoutManager(new LinearLayoutManager(this));
        loadApps();

        // --- KEYBOARD & SEARCH FIXES ---
        EditText searchApps = findViewById(R.id.search_apps);

        // 1. Expand drawer immediately when clicking the search bar
        searchApps.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
        });
        searchApps.setOnClickListener(v -> behavior.setState(BottomSheetBehavior.STATE_EXPANDED));

        // 2. Kill keyboard and blinking cursor when drawer is swiped down
        behavior.addBottomSheetCallback(new BottomSheetBehavior.BottomSheetCallback() {
            @Override
            public void onStateChanged(@NonNull View bottomSheet, int newState) {
                if (newState == BottomSheetBehavior.STATE_COLLAPSED || newState == BottomSheetBehavior.STATE_HIDDEN) {
                    searchApps.clearFocus();
                    InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
                    imm.hideSoftInputFromWindow(searchApps.getWindowToken(), 0);
                }
            }
            @Override public void onSlide(@NonNull View bottomSheet, float slideOffset) {}
        });

        searchApps.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                appAdapter.getFilter().filter(s);
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        // --- CLICKS ---
        findViewById(R.id.vault_1).setOnClickListener(v -> handleVaultClick("+1"));
        findViewById(R.id.vault_1_5).setOnClickListener(v -> handleVaultClick("x1.5"));
        findViewById(R.id.vault_2).setOnClickListener(v -> handleVaultClick("x2"));

        RelativeLayout desktopContainer = findViewById(R.id.desktop_container);
        desktopContainer.setOnLongClickListener(v -> {
            startActivity(new Intent(MainActivity.this, ProfileActivity.class));
            return true;
        });

        findViewById(R.id.vault_1).setOnLongClickListener(v -> { showVaultOptions("+1"); return true; });
        findViewById(R.id.vault_1_5).setOnLongClickListener(v -> { showVaultOptions("x1.5"); return true; });
        findViewById(R.id.vault_2).setOnLongClickListener(v -> { showVaultOptions("x2"); return true; });

        // Disable the Back button on the Home Screen so the launcher doesn't close
        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                // Do nothing! A true launcher doesn't close on back press.
            }
        });
    }

    private void handleVaultClick(String vaultType) {
        int clicks = vaultPrefs.getInt(vaultType + "_clicks", -1);
        if (clicks == -1) {
            showVaultSetupDialog(vaultType);
        } else {
            showVaultContents(vaultType);
        }
    }

    private void showVaultSetupDialog(String vaultType) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_vault_setup, null);
        builder.setView(dialogView);
        AlertDialog dialog = builder.create();
        dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

        TextView tvTitle = dialogView.findViewById(R.id.tv_setup_title);
        EditText etClicks = dialogView.findViewById(R.id.et_initial_clicks);
        Button btnCancel = dialogView.findViewById(R.id.btn_cancel_setup);
        Button btnSave = dialogView.findViewById(R.id.btn_save_setup);

        tvTitle.setText("Setup " + vaultType + " Vault");

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnSave.setOnClickListener(v -> {
            String input = etClicks.getText().toString();
            if (input.isEmpty()) {
                Toast.makeText(this, "Enter a number between 10 and 50", Toast.LENGTH_SHORT).show();
                return;
            }
            int clicks = Integer.parseInt(input);
            if (clicks < 10 || clicks > 50) {
                Toast.makeText(this, "Must be between 10 and 50", Toast.LENGTH_SHORT).show();
                return;
            }

            vaultPrefs.edit()
                    .putInt(vaultType + "_clicks", clicks)
                    .putLong(vaultType + "_setup_time", System.currentTimeMillis())
                    .apply();

            Toast.makeText(this, vaultType + " Vault Locked!", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
            showVaultContents(vaultType);
        });
        dialog.show();
    }

    private void showVaultOptions(String vaultType) {
        long setupTime = vaultPrefs.getLong(vaultType + "_setup_time", 0);
        boolean canModify = (System.currentTimeMillis() - setupTime) >= TWENTY_FOUR_HOURS;

        new AlertDialog.Builder(this)
                .setTitle(vaultType + " Vault Settings")
                .setItems(new String[]{"Change Initial Clicks", "Reset Vault Data"}, (dialog, which) -> {
                    if (which == 0) {
                        if (!canModify) {
                            Toast.makeText(this, "Security Lock: Cannot change clicks before 24hrs.", Toast.LENGTH_LONG).show();
                        } else {
                            showVaultSetupDialog(vaultType);
                        }
                    } else if (which == 1) {
                        if (!canModify) {
                            Toast.makeText(this, "Security Lock: Cannot reset vault before 24hrs.", Toast.LENGTH_LONG).show();
                        } else {
                            new AlertDialog.Builder(this)
                                    .setTitle("Confirm Reset")
                                    .setMessage("Do you really want to reset? This removes all apps from the vault.")
                                    .setPositiveButton("Accept", (d, w) -> {
                                        SharedPreferences.Editor editor = vaultPrefs.edit();
                                        for (AppInfo app : allInstalledApps) {
                                            if (vaultType.equals(vaultPrefs.getString(app.packageName, ""))) {
                                                editor.remove(app.packageName);
                                            }
                                        }
                                        editor.remove(vaultType + "_clicks");
                                        editor.remove(vaultType + "_setup_time");
                                        editor.apply();

                                        Toast.makeText(this, "Vault Reset!", Toast.LENGTH_SHORT).show();
                                        loadApps();
                                        showVaultSetupDialog(vaultType);
                                    })
                                    .setNegativeButton("Cancel", null)
                                    .show();
                        }
                    }
                }).show();
    }

    private void showVaultContents(String vaultType) {
        List<AppInfo> appsInThisVault = new ArrayList<>();
        for (AppInfo app : allInstalledApps) {
            if (vaultType.equals(vaultPrefs.getString(app.packageName, ""))) {
                appsInThisVault.add(app);
            }
        }

        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View sheetView = LayoutInflater.from(this).inflate(R.layout.layout_vault_contents, null);
        dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

        TextView title = sheetView.findViewById(R.id.vault_title);
        title.setText(vaultType + " Vault");

        RecyclerView rv = sheetView.findViewById(R.id.rv_vault_apps);
        rv.setLayoutManager(new LinearLayoutManager(this));

        // Passing allInstalledApps here just in case, but it's not searching inside the vault.
        AppAdapter vaultAdapter = new AppAdapter(appsInThisVault, allInstalledApps, true, vaultType, dialog);
        rv.setAdapter(vaultAdapter);

        dialog.setContentView(sheetView);
        dialog.show();
    }

    private void loadApps() {
        allInstalledApps.clear();
        List<AppInfo> drawerApps = new ArrayList<>();

        PackageManager pm = getPackageManager();
        Intent intent = new Intent(Intent.ACTION_MAIN, null);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> activities = pm.queryIntentActivities(intent, 0);
        Collections.sort(activities, new ResolveInfo.DisplayNameComparator(pm));

        for (ResolveInfo info : activities) {
            if (!info.activityInfo.packageName.equals(getPackageName())) {
                AppInfo app = new AppInfo();
                app.name = info.loadLabel(pm).toString();
                app.packageName = info.activityInfo.packageName;
                app.icon = info.loadIcon(pm);

                String pkg = app.packageName.toLowerCase();
                app.isRedAlert = pkg.contains("instagram") || pkg.contains("youtube") || pkg.contains("snapchat") || pkg.contains("tiktok");

                allInstalledApps.add(app);

                // Default drawer ONLY shows unvaulted apps
                if (vaultPrefs.getString(app.packageName, "").isEmpty()) {
                    drawerApps.add(app);
                }
            }
        }

        // Pass both lists to the adapter!
        appAdapter = new AppAdapter(drawerApps, allInstalledApps, false, "", null);
        rvAppList.setAdapter(appAdapter);
    }

    // --- Inner Classes ---

    static class AppInfo {
        String name;
        String packageName;
        Drawable icon;
        boolean isRedAlert;
    }

    class AppAdapter extends RecyclerView.Adapter<AppAdapter.AppViewHolder> {
        List<AppInfo> displayedAppsList;
        List<AppInfo> defaultDrawerList;
        List<AppInfo> allAppsListForSearch; // Contains EVERY app (even vaulted)
        boolean isInsideVault;
        String currentVaultType;
        BottomSheetDialog parentDialog;

        AppAdapter(List<AppInfo> defaultDrawerList, List<AppInfo> allAppsList, boolean isInsideVault, String currentVaultType, BottomSheetDialog parentDialog) {
            this.displayedAppsList = new ArrayList<>(defaultDrawerList);
            this.defaultDrawerList = new ArrayList<>(defaultDrawerList);
            this.allAppsListForSearch = new ArrayList<>(allAppsList);
            this.isInsideVault = isInsideVault;
            this.currentVaultType = currentVaultType;
            this.parentDialog = parentDialog;
        }

        @NonNull @Override
        public AppViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_app_glass, parent, false);
            return new AppViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull AppViewHolder holder, int position) {
            AppInfo currentApp = displayedAppsList.get(position);
            holder.name.setText(currentApp.name);
            holder.icon.setImageDrawable(currentApp.icon);
            holder.alertBadge.setVisibility(currentApp.isRedAlert ? View.VISIBLE : View.GONE);

            // --- VAULT BADGE LOGIC FOR SEARCH RESULTS ---
            String assignedVault = vaultPrefs.getString(currentApp.packageName, "");
            if (!assignedVault.isEmpty() && !isInsideVault) {
                holder.vaultBadge.setVisibility(View.VISIBLE);
                holder.vaultBadge.setText(assignedVault + " Vault");
            } else {
                holder.vaultBadge.setVisibility(View.GONE);
            }

            // --- CLICK LOGIC (Direct vs Friction) ---
            holder.itemView.setOnClickListener(v -> {
                if (assignedVault.isEmpty()) {
                    // NORMAL APP: Open directly!
                    Intent launchIntent = getPackageManager().getLaunchIntentForPackage(currentApp.packageName);
                    if (launchIntent != null) {
                        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(launchIntent);
                    }
                } else {
                    // VAULTED APP: Launch the Wall!
                    Intent frictionIntent = new Intent(MainActivity.this, ClickerActivity.class);
                    frictionIntent.putExtra("TARGET_PACKAGE", currentApp.packageName);
                    frictionIntent.putExtra("VAULT_TYPE", assignedVault);

                    // Pass the custom base clicks they set for this vault
                    int baseClicks = vaultPrefs.getInt(assignedVault + "_clicks", 10);
                    frictionIntent.putExtra("REQUIRED_CLICKS", baseClicks);

                    clickerLauncher.launch(frictionIntent);
                }

                if (parentDialog != null) parentDialog.dismiss();
            });

            holder.itemView.setOnLongClickListener(v -> {
                if (isInsideVault) {
                    showRemoveFromVaultMenu(currentApp);
                } else {
                    showAppOptionsSheet(currentApp);
                }
                return true;
            });
        }

        private void showRemoveFromVaultMenu(AppInfo app) {
            long setupTime = vaultPrefs.getLong(currentVaultType + "_setup_time", 0);
            boolean canModify = (System.currentTimeMillis() - setupTime) >= TWENTY_FOUR_HOURS;

            new AlertDialog.Builder(MainActivity.this)
                    .setTitle("Remove App")
                    .setMessage("Remove " + app.name + " from the vault?")
                    .setPositiveButton("Remove", (d, w) -> {
                        if (!canModify) {
                            Toast.makeText(MainActivity.this, "Security Lock: Cannot remove apps before 24hrs.", Toast.LENGTH_LONG).show();
                        } else {
                            vaultPrefs.edit().remove(app.packageName).apply();
                            Toast.makeText(MainActivity.this, app.name + " removed.", Toast.LENGTH_SHORT).show();
                            if (parentDialog != null) parentDialog.dismiss();
                            loadApps();
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        }

        private void showAppOptionsSheet(AppInfo app) {
            BottomSheetDialog dialog = new BottomSheetDialog(MainActivity.this);
            View sheetView = LayoutInflater.from(MainActivity.this).inflate(R.layout.layout_app_options, null);
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

            TextView title = sheetView.findViewById(R.id.options_app_title);
            title.setText(app.name);

            sheetView.findViewById(R.id.btn_send_vault_1).setOnClickListener(v -> addToVault(app, "+1", dialog));
            sheetView.findViewById(R.id.btn_send_vault_1_5).setOnClickListener(v -> addToVault(app, "x1.5", dialog));
            sheetView.findViewById(R.id.btn_send_vault_2).setOnClickListener(v -> addToVault(app, "x2", dialog));

            sheetView.findViewById(R.id.btn_app_info).setOnClickListener(v -> {
                dialog.dismiss();
                Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                intent.setData(Uri.parse("package:" + app.packageName));
                startActivity(intent);
            });

            dialog.setContentView(sheetView);
            dialog.show();
        }

        private void addToVault(AppInfo app, String vaultType, BottomSheetDialog dialog) {
            if (vaultPrefs.getInt(vaultType + "_clicks", -1) == -1) {
                Toast.makeText(MainActivity.this, "Please click the " + vaultType + " vault to set it up first!", Toast.LENGTH_LONG).show();
                dialog.dismiss();
                return;
            }
            vaultPrefs.edit().putString(app.packageName, vaultType).apply();
            Toast.makeText(MainActivity.this, app.name + " moved to " + vaultType, Toast.LENGTH_SHORT).show();
            loadApps();
            dialog.dismiss();
        }

        @Override public int getItemCount() { return displayedAppsList.size(); }

        public android.widget.Filter getFilter() {
            return new android.widget.Filter() {
                @Override protected FilterResults performFiltering(CharSequence constraint) {
                    List<AppInfo> filteredList = new ArrayList<>();
                    if (constraint == null || constraint.length() == 0) {
                        filteredList.addAll(defaultDrawerList);
                    } else {
                        String filterPattern = constraint.toString().toLowerCase().trim();
                        for (AppInfo item : allAppsListForSearch) {
                            if (item.name.toLowerCase().contains(filterPattern)) {
                                filteredList.add(item);
                            }
                        }
                    }
                    FilterResults results = new FilterResults();
                    results.values = filteredList;
                    return results;
                }
                @Override protected void publishResults(CharSequence constraint, FilterResults results) {
                    displayedAppsList.clear();
                    displayedAppsList.addAll((List) results.values);
                    notifyDataSetChanged();
                }
            };
        }

        class AppViewHolder extends RecyclerView.ViewHolder {
            TextView name, alertBadge, vaultBadge;
            ImageView icon;
            AppViewHolder(View itemView) {
                super(itemView);
                name = itemView.findViewById(R.id.app_name);
                icon = itemView.findViewById(R.id.app_icon);
                alertBadge = itemView.findViewById(R.id.app_alert_badge);
                vaultBadge = itemView.findViewById(R.id.app_vault_badge);
            }
        }
    }

    // --- SECURITY & PERMISSION ENFORCERS ---
    private boolean hasUsageStatsPermission() {
        android.app.AppOpsManager appOps = (android.app.AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
        int mode = appOps.checkOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), getPackageName());
        return mode == android.app.AppOpsManager.MODE_ALLOWED;
    }

    private boolean isDefaultLauncher() {
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_HOME);
        ResolveInfo resolveInfo = getPackageManager().resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY);
        if (resolveInfo != null && resolveInfo.activityInfo != null) {
            return getPackageName().equals(resolveInfo.activityInfo.packageName);
        }
        return false;
    }
}