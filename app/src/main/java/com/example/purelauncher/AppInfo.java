package com.example.purelauncher; // CHANGE THIS TO YOUR PACKAGE NAME

import android.graphics.drawable.Drawable;

public class AppInfo {
    CharSequence label;
    CharSequence packageName;
    Drawable icon;

    public AppInfo(CharSequence label, CharSequence packageName, Drawable icon) {
        this.label = label;
        this.packageName = packageName;
        this.icon = icon;
    }
}