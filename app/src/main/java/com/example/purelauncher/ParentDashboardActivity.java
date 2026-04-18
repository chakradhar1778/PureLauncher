package com.example.purelauncher; // CHANGE THIS

import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.firebase.auth.FirebaseAuth;
import java.util.ArrayList;
import java.util.List;

public class ParentDashboardActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_parent_dashboard);

        // 1. Setup Logout
        findViewById(R.id.btn_parent_logout).setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });

        // 2. Setup Lockdown Button
        Button btnLock = findViewById(R.id.btn_lock_device);
        btnLock.setOnClickListener(v -> {
            Toast.makeText(this, "Device Locked! (Firebase sync coming soon)", Toast.LENGTH_LONG).show();
        });
// Assuming you add a button with this ID to your activity_parent_dashboard.xml
        Button btnRemoveLauncher = findViewById(R.id.btn_remove_launcher);
        btnRemoveLauncher.setOnClickListener(v -> {
            Intent intent = new Intent(Settings.ACTION_HOME_SETTINGS);
            startActivity(intent);
        });
        // 3. Setup the Limits List
        RecyclerView rvLimits = findViewById(R.id.rv_app_limits);
        rvLimits.setLayoutManager(new LinearLayoutManager(this));

        List<LimitItem> dummyData = new ArrayList<>();
        dummyData.add(new LimitItem("Social Media", "Instagram, Snapchat...", "02:00"));
        dummyData.add(new LimitItem("Entertainment", "YouTube, Netflix...", "01:30"));
        dummyData.add(new LimitItem("Education", "Khan Academy, Duolingo", "NO LIMIT"));

        rvLimits.setAdapter(new LimitAdapter(dummyData));
    }

    // --- Simple Adapter & Data Class for the List ---
    static class LimitItem {
        String title, apps, limit;
        LimitItem(String t, String a, String l) { title = t; apps = a; limit = l; }
    }

    class LimitAdapter extends RecyclerView.Adapter<LimitAdapter.ViewHolder> {
        List<LimitItem> items;
        LimitAdapter(List<LimitItem> items) { this.items = items; }

        @NonNull @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_app_limit, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            LimitItem item = items.get(position);
            holder.title.setText(item.title);
            holder.apps.setText(item.apps);
            holder.time.setText(item.limit);

            // If "NO LIMIT", make the badge gray instead of purple
            if (item.limit.equals("NO LIMIT")) {
                holder.time.setBackgroundTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#555555")));
            }
        }

        @Override public int getItemCount() { return items.size(); }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView title, apps, time;
            ViewHolder(View v) {
                super(v);
                title = v.findViewById(R.id.limit_title);
                apps = v.findViewById(R.id.limit_apps);
                time = v.findViewById(R.id.limit_time);
            }
        }
    }
}