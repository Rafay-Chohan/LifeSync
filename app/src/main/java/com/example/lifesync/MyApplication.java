package com.example.lifesync;

import android.app.Application;

import com.example.lifesync.core.ThemeSettings;

public class MyApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        // The only place the saved theme is applied at startup (see ThemeSettings).
        ThemeSettings.applySaved(this);

        // Daily task reminder (reworked in the Background phase). Reboots are handled by the
        // manifest-registered DailyNotificationReceiver.
        new NotificationHelper(this).createNotificationChannel();
        AlarmUtils.setDailyNotificationAlarm(this);
    }
}
