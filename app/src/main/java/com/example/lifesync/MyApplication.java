package com.example.lifesync;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ProcessLifecycleOwner;

import com.example.lifesync.core.JournalLock;
import com.example.lifesync.core.ThemeSettings;
import com.example.lifesync.notify.Reminders;

public class MyApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        // The only place the saved theme is applied at startup (see ThemeSettings).
        ThemeSettings.applySaved(this);

        // Daily task reminder: one inexact alarm, re-armed after each run, reboot and app update.
        Reminders.createChannel(this);
        Reminders.schedule(this);

        // Journal lock: leaving the app (all screens in the background) locks it again.
        ProcessLifecycleOwner.get().getLifecycle().addObserver(new DefaultLifecycleObserver() {
            @Override
            public void onStop(@NonNull LifecycleOwner owner) {
                JournalLock.relock();
            }
        });
    }
}
