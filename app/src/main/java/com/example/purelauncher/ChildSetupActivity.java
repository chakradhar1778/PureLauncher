package com.example.purelauncher; // CHANGE THIS

import android.app.AppOpsManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.TextView;
import android.widget.ViewFlipper;
import androidx.appcompat.app.AppCompatActivity;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

public class ChildSetupActivity extends AppCompatActivity {

    private ViewFlipper flipper;
    private TextView tvTopApps;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_child_setup);

        flipper = findViewById(R.id.setup_flipper);
        tvTopApps = findViewById(R.id.tv_top_apps);

        Button btnGrantUsage = findViewById(R.id.btn_grant_usage);
        Button btnAcceptFriction = findViewById(R.id.btn_accept_friction);
        Button btnSetDefault = findViewById(R.id.btn_set_default);

        // Step 1: Request Usage Stats
        btnGrantUsage.setOnClickListener(v -> {
            if (!hasUsageStatsPermission()) {
                startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
            } else {
                analyzeUsageAndNext();
            }
        });

        // Step 2: Accept Friction Suggestions
        btnAcceptFriction.setOnClickListener(v -> flipper.showNext());

        // Step 3: Set Default Launcher
        btnSetDefault.setOnClickListener(v -> {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
            // Save that setup is complete, then go to MainActivity
            SharedPreferences prefs = getSharedPreferences("PurePrefs", Context.MODE_PRIVATE);
            prefs.edit().putBoolean("CHILD_SETUP_COMPLETE", true).apply();

            startActivity(new Intent(ChildSetupActivity.this, MainActivity.class));
            finishAffinity();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // If they come back from settings and granted it, automatically move forward
        if (flipper.getDisplayedChild() == 0 && hasUsageStatsPermission()) {
            analyzeUsageAndNext();
        }
    }

    private boolean hasUsageStatsPermission() {
        AppOpsManager appOps = (AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
        int mode = appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), getPackageName());
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    private void analyzeUsageAndNext() {
        UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
        Calendar calendar = Calendar.getInstance();
        long endTime = calendar.getTimeInMillis();
        calendar.add(Calendar.DAY_OF_YEAR, -7); // Look back 7 days
        long startTime = calendar.getTimeInMillis();

        List<UsageStats> usageStatsList = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startTime, endTime);

        if (usageStatsList != null && !usageStatsList.isEmpty()) {
            // Sort by total time in foreground (Descending)
            Collections.sort(usageStatsList, (a, b) -> Long.compare(b.getTotalTimeInForeground(), a.getTotalTimeInForeground()));

            StringBuilder topAppsText = new StringBuilder();
            PackageManager pm = getPackageManager();
            int count = 0;

            for (UsageStats stats : usageStatsList) {
                if (count >= 3) break; // Get top 3 apps
                try {
                    // Filter out system apps and the launcher itself
                    ApplicationInfo appInfo = pm.getApplicationInfo(stats.getPackageName(), 0);
                    if ((appInfo.flags & ApplicationInfo.FLAG_SYSTEM) == 0 && !stats.getPackageName().equals(getPackageName())) {
                        String appName = pm.getApplicationLabel(appInfo).toString();
                        long minutes = stats.getTotalTimeInForeground() / 1000 / 60;
                        if (minutes > 10) { // Only show if used for more than 10 mins
                            topAppsText.append("• ").append(appName).append(" (").append(minutes).append(" mins)\n");
                            count++;
                        }
                    }
                } catch (PackageManager.NameNotFoundException e) {
                    e.printStackTrace();
                }
            }

            if (topAppsText.length() > 0) {
                tvTopApps.setText(topAppsText.toString().trim());
            } else {
                tvTopApps.setText("No excessive usage detected! Great job.");
            }
        } else {
            tvTopApps.setText("Not enough data to generate red alerts yet.");
        }

        flipper.showNext(); // Move to Screen 2
    }
}