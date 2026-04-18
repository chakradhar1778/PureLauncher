package com.example.purelauncher; // CHANGE THIS

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.RelativeLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

public class ClickerActivity extends AppCompatActivity {

    private int currentClicksRemaining;
    private int startingClicksForThisSession; // Used for analytics
    private String packageName;
    private String vaultType;
    private SharedPreferences vaultPrefs;
    private SharedPreferences purePrefs;

    private TextView tvClickCount;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_clicker);

        tvClickCount = findViewById(R.id.tv_click_count);
        TextView tvCategoryName = findViewById(R.id.tv_category_name);
        RelativeLayout mainLayout = findViewById(R.id.clicker_layout);

        // 1. Get data passed from MainActivity
        packageName = getIntent().getStringExtra("TARGET_PACKAGE");
        vaultType = getIntent().getStringExtra("VAULT_TYPE"); // Tells us if it's +1, x1.5, or x2
        int baseClicks = getIntent().getIntExtra("REQUIRED_CLICKS", 10);

        tvCategoryName.setText("Friction Vault: " + vaultType);

        // 2. Load preferences
        vaultPrefs = getSharedPreferences("VaultPrefs", Context.MODE_PRIVATE);
        purePrefs = getSharedPreferences("PurePrefs", Context.MODE_PRIVATE);

        // 3. Calculate current cost for THIS specific app
        // We look up if this app has an inflated cost already. If not, use the baseClicks.
        currentClicksRemaining = vaultPrefs.getInt(packageName + "_currentCost", baseClicks);
        startingClicksForThisSession = currentClicksRemaining; // Save this for the analytics math later

        tvClickCount.setText(String.valueOf(currentClicksRemaining));

        // 4. Handle Screen Taps
        mainLayout.setOnClickListener(v -> {
            currentClicksRemaining--;
            tvClickCount.setText(String.valueOf(currentClicksRemaining));

            if (currentClicksRemaining <= 0) {
                unlockAppAndCalculateNext();
            }
        });
    }

    private void unlockAppAndCalculateNext() {
        // --- 1. THE MATH ENGINE (Increase the cost for next time) ---
        int nextCost = startingClicksForThisSession;

        if ("+1".equals(vaultType)) {
            nextCost = startingClicksForThisSession + 1;
        } else if ("x1.5".equals(vaultType)) {
            nextCost = (int) Math.floor(startingClicksForThisSession * 1.5);
        } else if ("x2".equals(vaultType)) {
            nextCost = startingClicksForThisSession * 2;
        }

        // Save the new cost so it's harder next time!
        vaultPrefs.edit().putInt(packageName + "_currentCost", nextCost).apply();


        // --- 2. THE ANALYTICS ENGINE (Profile Page Data) ---
        // Add the clicks they just spent to the global total
        int globalClicks = purePrefs.getInt("TOTAL_CLICKS_SPENT", 0);
        purePrefs.edit().putInt("TOTAL_CLICKS_SPENT", globalClicks + startingClicksForThisSession).apply();

        // Add the clicks they just spent to the specific app total
        int appClicks = purePrefs.getInt("clicks_" + packageName, 0);
        purePrefs.edit().putInt("clicks_" + packageName, appClicks + startingClicksForThisSession).apply();


        // --- 3. UNLOCK THE APP ---
        purePrefs.edit().putString("CURRENTLY_UNLOCKED_APP", packageName).apply();
        Intent resultIntent = new Intent();
        resultIntent.putExtra("UNLOCKED_PACKAGE", packageName);
        setResult(RESULT_OK, resultIntent);
        finish();
    }
}