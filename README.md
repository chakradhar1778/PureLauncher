# 🚀 PureLauncher

**PureLauncher** is a custom Android Launcher and Digital Wellbeing application designed to help users reclaim their screen time. Instead of using traditional "hard blocks" that users easily bypass or delete, PureLauncher utilizes a **Psychological Friction Engine**.

By placing distracting apps into escalating "Friction Vaults," users must physically overcome a tapping barrier (costing time and effort) to access their social media or games, effectively breaking the subconscious habit loop.

## ✨ Key Features

* **Custom Home Environment:** Fully replaces the default Android launcher, preventing easy circumvention.
* **Role-Based Architecture:**
    * **Child Mode (Launcher):** The active locking environment with a sleek, glassmorphic UI.
    * **Parent Mode (Dashboard):** A remote control center for managing limits and monitoring usage (Firebase synced).
* **The Friction Engine (Vaults):**
    * Users assign apps to specific vaults (`+1`, `x1.5`, `x2`).
    * Opening an app requires the user to tap the screen a specific number of times.
    * *Escalating Cost:* Every time the app is unlocked, the math multiplier increases the required taps for the next session.
* **Bulletproof App Monitoring:** Utilizes an Android Foreground Service to monitor screen states every 1 second, instantly re-locking apps if the user attempts to bypass the lock screen via the Android "Recent Apps" multitasking menu.
* **Digital Wellbeing Dashboard:** Tracks actual app usage time (via Android `UsageStatsManager`), total unlocks, and the total amount of "friction clicks" the user has overcome.
* **AI Smart Suggestions:** Automatically detects if an unvaulted app is being heavily used (>30 mins, 1 hr, 2 hrs) and suggests moving it to an appropriate Friction Vault.

## 🛠️ Technical Stack

* **Language:** Java
* **Platform:** Android SDK (Minimum API 26, Target API 34)
* **Backend / Auth:** Firebase Authentication & Firestore (NoSQL)
* **Core APIs Utilized:**
    * `UsageStatsManager` (Screen time tracking)
    * `Foreground Service` (Unkillable background monitoring)
    * `PackageManager` & `ResolveInfo` (App indexing and launching)
    * `SharedPreferences` (Local state management & cache)

## 🔒 Security & Architecture

1. **Role Enforcement:** Firebase Authentication combined with Firestore role-checking ensures a child cannot log into the Parent Dashboard, even if they know the credentials.
2. **True Verification:** Employs Firebase Native Email Verification to ensure secure account creation.
3. **The 24-Hour Lock:** Vaults are locked to a 24-hour timestamp via `SharedPreferences`. Users cannot reset their tap counts or remove apps from vaults during moments of weakness.

## 🚀 Installation & Setup

1. Clone the repository:
   ```bash
   git clone [https://github.com/YourUsername/PureLauncher.git](https://github.com/YourUsername/PureLauncher.git)