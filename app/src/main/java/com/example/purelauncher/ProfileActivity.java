package com.example.purelauncher; // CHANGE THIS

import android.app.AppOpsManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class ProfileActivity extends AppCompatActivity {

    private SharedPreferences vaultPrefs;
    private SharedPreferences purePrefs;
    private LinearLayout containerSuggestions, containerVaulted, containerUnvaulted;
    private TextView tvNoSuggestions;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        vaultPrefs = getSharedPreferences("VaultPrefs", Context.MODE_PRIVATE);
        purePrefs = getSharedPreferences("PurePrefs", Context.MODE_PRIVATE);

        containerSuggestions = findViewById(R.id.container_suggestions);
        containerVaulted = findViewById(R.id.container_vaulted);
        containerUnvaulted = findViewById(R.id.container_unvaulted);
        tvNoSuggestions = findViewById(R.id.tv_no_suggestions);

        // Header Actions
        findViewById(R.id.btn_back_profile).setOnClickListener(v -> finish());
        findViewById(R.id.btn_link_parent).setOnClickListener(v -> Toast.makeText(this, "Link to Parent feature coming soon!", Toast.LENGTH_SHORT).show());
        findViewById(R.id.btn_change_wallpaper).setOnClickListener(v -> startActivity(Intent.createChooser(new Intent(Intent.ACTION_SET_WALLPAPER), "Select Wallpaper")));
        findViewById(R.id.btn_manage_widgets).setOnClickListener(v -> Toast.makeText(this, "Long-press home screen to add widgets (Coming soon)", Toast.LENGTH_SHORT).show());
        findViewById(R.id.btn_logout).setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            startActivity(new Intent(ProfileActivity.this, WelcomeActivity.class));
            finishAffinity();
        });

        // Global Clicks
        int totalClicks = purePrefs.getInt("TOTAL_CLICKS_SPENT", 0);
        ((TextView) findViewById(R.id.tv_total_clicks)).setText("Total Clicks Overcome: " + totalClicks);

        // Permissions Check
        Button btnGrantUsage = findViewById(R.id.btn_grant_usage_profile);
        if (!hasUsageStatsPermission()) {
            btnGrantUsage.setVisibility(View.VISIBLE);
            btnGrantUsage.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        } else {
            btnGrantUsage.setVisibility(View.GONE);
            loadDashboardData();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (hasUsageStatsPermission()) {
            findViewById(R.id.btn_grant_usage_profile).setVisibility(View.GONE);
            loadDashboardData();
        }
    }

    private boolean hasUsageStatsPermission() {
        AppOpsManager appOps = (AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
        int mode = appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), getPackageName());
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    private void loadDashboardData() {
        containerSuggestions.removeAllViews();
        containerVaulted.removeAllViews();
        containerUnvaulted.removeAllViews();

        UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
        Calendar calendar = Calendar.getInstance();
        long endTime = calendar.getTimeInMillis();
        calendar.set(Calendar.HOUR_OF_DAY, 0); // Start of today
        long startTime = calendar.getTimeInMillis();

        // Use aggregate to combine multiple sessions of the same app into one total
        Map<String, UsageStats> statsMap = usm.queryAndAggregateUsageStats(startTime, endTime);
        List<AppUsage> vaultedList = new ArrayList<>();
        List<AppUsage> unvaultedList = new ArrayList<>();
        PackageManager pm = getPackageManager();

        int suggestionsCount = 0;

        for (UsageStats stats : statsMap.values()) {
            try {
                ApplicationInfo appInfo = pm.getApplicationInfo(stats.getPackageName(), 0);
                if ((appInfo.flags & ApplicationInfo.FLAG_SYSTEM) == 0 && !stats.getPackageName().equals(getPackageName())) {

                    String pkg = stats.getPackageName();
                    String name = pm.getApplicationLabel(appInfo).toString();
                    Drawable icon = pm.getApplicationIcon(appInfo);
                    long mins = stats.getTotalTimeInForeground() / 1000 / 60;

                    // The counters from MainActivity/ClickerActivity
                    int appClicks = purePrefs.getInt("clicks_" + pkg, 0);
                    int appUnlocks = purePrefs.getInt("unlocks_" + pkg, 0);

                    AppUsage usage = new AppUsage(name, pkg, icon, mins, appClicks, appUnlocks);
                    String vault = vaultPrefs.getString(pkg, "");

                    if (!vault.isEmpty()) {
                        vaultedList.add(usage);
                    } else {
                        unvaultedList.add(usage);

                        // --- AI SUGGESTION LOGIC (Only for Unvaulted Apps) ---
                        if (mins > 30) {
                            String suggestedVault = "";
                            if (mins > 120) suggestedVault = "x2";
                            else if (mins > 60) suggestedVault = "x1.5";
                            else suggestedVault = "+1";

                            addSuggestionView(usage, suggestedVault);
                            suggestionsCount++;
                        }
                    }
                }
            } catch (Exception ignored) {}
        }

        tvNoSuggestions.setVisibility(suggestionsCount > 0 ? View.GONE : View.VISIBLE);

        // Sort Vaulted by Clicks (Descending)
        Collections.sort(vaultedList, (a, b) -> Integer.compare(b.clicks, a.clicks));
        for (AppUsage app : vaultedList) {
            addStatView(containerVaulted, app, "Clicks today: " + app.clicks);
        }

        // Sort Unvaulted by Time (Descending)
        Collections.sort(unvaultedList, (a, b) -> Long.compare(b.minutesUsed, a.minutesUsed));
        for (AppUsage app : unvaultedList) {
            addStatView(containerUnvaulted, app, "Usage: " + app.minutesUsed + "m | Unlocks: " + app.unlocks);
        }
    }

    private void addSuggestionView(AppUsage app, String targetVault) {
        View view = LayoutInflater.from(this).inflate(R.layout.item_profile_suggestion, containerSuggestions, false);
        ((ImageView) view.findViewById(R.id.sugg_icon)).setImageDrawable(app.icon);
        ((TextView) view.findViewById(R.id.sugg_name)).setText(app.name);
        ((TextView) view.findViewById(R.id.sugg_text)).setText("Used " + app.minutesUsed + "m. Move to " + targetVault + " Vault?");

        Button btnAccept = view.findViewById(R.id.btn_accept_sugg);
        btnAccept.setOnClickListener(v -> {
            // Setup Vault if empty!
            if (vaultPrefs.getInt(targetVault + "_clicks", -1) == -1) {
                Toast.makeText(this, "Please setup the " + targetVault + " vault on the home screen first!", Toast.LENGTH_LONG).show();
                return;
            }

            // Move app and refresh page
            vaultPrefs.edit().putString(app.packageName, targetVault).apply();
            Toast.makeText(this, app.name + " moved to " + targetVault, Toast.LENGTH_SHORT).show();
            loadDashboardData(); // Refreshes everything instantly
        });

        containerSuggestions.addView(view);
    }

    private void addStatView(LinearLayout container, AppUsage app, String statText) {
        View view = LayoutInflater.from(this).inflate(R.layout.item_profile_stat, container, false);
        ((ImageView) view.findViewById(R.id.stat_icon)).setImageDrawable(app.icon);
        ((TextView) view.findViewById(R.id.stat_name)).setText(app.name);
        ((TextView) view.findViewById(R.id.stat_value)).setText(statText);
        container.addView(view);
    }

    // Helper Class
    static class AppUsage {
        String name;
        String packageName;
        Drawable icon;
        long minutesUsed;
        int clicks;
        int unlocks;

        AppUsage(String name, String pkg, Drawable icon, long mins, int clicks, int unlocks) {
            this.name = name;
            this.packageName = pkg;
            this.icon = icon;
            this.minutesUsed = mins;
            this.clicks = clicks;
            this.unlocks = unlocks;
        }
    }
}