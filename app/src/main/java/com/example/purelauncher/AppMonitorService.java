package com.example.purelauncher; // CHANGE THIS

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import androidx.core.app.NotificationCompat;

public class AppMonitorService extends Service {

    private Handler handler;
    private Runnable monitorRunnable;
    private SharedPreferences vaultPrefs;
    private SharedPreferences purePrefs;
    private UsageStatsManager usageStatsManager;

    @Override
    public void onCreate() {
        super.onCreate();
        vaultPrefs = getSharedPreferences("VaultPrefs", Context.MODE_PRIVATE);
        purePrefs = getSharedPreferences("PurePrefs", Context.MODE_PRIVATE);
        usageStatsManager = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);

        // 1. Keep the service alive with a Foreground Notification
        startForeground(1, createNotification());

        // 2. The Polling Engine (Checks the screen every 1 second)
        handler = new Handler(Looper.getMainLooper());
        monitorRunnable = new Runnable() {
            @Override
            public void run() {
                checkForegroundApp();
                handler.postDelayed(this, 1000); // Loop every 1 second
            }
        };
        handler.post(monitorRunnable);
    }

    private void checkForegroundApp() {
        long endTime = System.currentTimeMillis();
        long startTime = endTime - 2000; // Look at the last 2 seconds

        UsageEvents events = usageStatsManager.queryEvents(startTime, endTime);
        UsageEvents.Event event = new UsageEvents.Event();
        String currentForegroundApp = "";

        while (events.hasNextEvent()) {
            events.getNextEvent(event);
            if (event.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED) {
                currentForegroundApp = event.getPackageName();
            }
        }

        if (currentForegroundApp.isEmpty()) return;

        // --- THE LOGIC ---

        // 1. If the user goes back to our Launcher, reset the "unlocked" state so apps lock again!
        if (currentForegroundApp.equals(getPackageName())) {
            purePrefs.edit().remove("CURRENTLY_UNLOCKED_APP").apply();
            return;
        }

        // 2. Is the app on the screen in a vault?
        String assignedVault = vaultPrefs.getString(currentForegroundApp, "");
        if (!assignedVault.isEmpty()) {

            // 3. Did they just legally unlock it via the Clicker?
            String legallyUnlockedApp = purePrefs.getString("CURRENTLY_UNLOCKED_APP", "");

            if (!currentForegroundApp.equals(legallyUnlockedApp)) {
                // ILLEGAL BYPASS DETECTED! (They used the Recents menu)
                // Throw the wall up immediately!
                int requiredClicks = vaultPrefs.getInt(assignedVault + "_clicks", 10);

                Intent lockIntent = new Intent(this, ClickerActivity.class);
                lockIntent.putExtra("TARGET_PACKAGE", currentForegroundApp);
                lockIntent.putExtra("VAULT_TYPE", assignedVault);
                lockIntent.putExtra("REQUIRED_CLICKS", requiredClicks);
                lockIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
                startActivity(lockIntent);
            }
        }
    }

    private Notification createNotification() {
        String channelId = "pure_launcher_channel";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(channelId, "App Monitor", NotificationManager.IMPORTANCE_LOW);
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
        return new NotificationCompat.Builder(this, channelId)
                .setContentTitle("PureLauncher Active")
                .setContentText("Protecting your digital wellbeing.")
                .setSmallIcon(android.R.drawable.ic_lock_lock) // You can change this icon later
                .build();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY; // Restarts automatically if killed by Android
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (handler != null) handler.removeCallbacks(monitorRunnable);
    }
}