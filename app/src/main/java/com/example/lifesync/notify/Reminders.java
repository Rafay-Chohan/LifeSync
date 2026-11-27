package com.example.lifesync.notify;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.example.lifesync.DailyNotificationReceiver;
import com.example.lifesync.MainActivity;
import com.example.lifesync.R;
import com.example.lifesync.core.AppSettings;
import com.example.lifesync.data.Task;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

/**
 * Daily task reminder.
 *
 * <p>How it works (battery-friendly by design):
 * <ul>
 *   <li>One <b>inexact</b> alarm per day at the chosen time ({@link AlarmManager#setWindow}, 15-minute
 *       window). Android can batch it with other wake-ups, and it needs no "exact alarm" permission.</li>
 *   <li>When it fires, {@link DailyNotificationReceiver} reads the user's tasks once and posts a single
 *       summary — only if something is due today or overdue. Then it arms the next day.</li>
 *   <li>Re-armed after reboot and after an app update; cancelled when turned off in Settings.</li>
 * </ul>
 * The alarm uses the same PendingIntent as v1 (same receiver, no action, request code 0), so updating
 * from v1 replaces the old alarm instead of leaving a duplicate.
 */
public final class Reminders {

    public static final String CHANNEL_ID = "task_reminder_channel"; // same id as v1: updates, not duplicates
    private static final int NOTIFICATION_ID = 1001;
    private static final long WINDOW_MS = 15 * 60 * 1000L;

    private Reminders() {}

    public static void createChannel(@NonNull Context c) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL_ID,
                c.getString(R.string.notif_channel_name), NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription(c.getString(R.string.notif_channel_desc));
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm != null) nm.createNotificationChannel(ch);
    }

    /** Arms (or cancels) the next reminder according to Settings. Safe to call any time. */
    public static void schedule(@NonNull Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        PendingIntent pi = alarmIntent(c);
        if (!AppSettings.reminderOn(c)) {
            am.cancel(pi);
            return;
        }
        LocalTime at = AppSettings.reminderTime(c);
        LocalDateTime next = LocalDate.now().atTime(at);
        if (!next.isAfter(LocalDateTime.now().plusMinutes(1))) next = next.plusDays(1);
        long trigger = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        am.setWindow(AlarmManager.RTC_WAKEUP, trigger, WINDOW_MS, pi);
    }

    private static PendingIntent alarmIntent(Context c) {
        Intent i = new Intent(c, DailyNotificationReceiver.class); // no action: identical to v1's alarm
        return PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static boolean canPost(@NonNull Context c) {
        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        return NotificationManagerCompat.from(c).areNotificationsEnabled();
    }

    /** Builds and posts the daily summary. Does nothing when there's nothing due. */
    public static void postSummary(@NonNull Context c, @NonNull List<Task> tasks) {
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        int dueToday = 0, overdue = 0;
        NotificationCompat.InboxStyle inbox = new NotificationCompat.InboxStyle();
        int lines = 0;
        for (Task t : tasks) {
            if (t.isCompleted()) continue;
            boolean late = t.isOverdue(now);
            boolean today_ = !late && t.deadline != null && t.deadline.date.equals(today);
            if (!late && !today_) continue;
            if (late) overdue++; else dueToday++;
            if (lines < 5) {
                String when = late ? c.getString(R.string.notif_overdue) : c.getString(R.string.notif_today);
                inbox.addLine(t.name + " · " + when);
                lines++;
            }
        }
        if (dueToday + overdue == 0 || !canPost(c)) return;

        String title;
        if (dueToday > 0 && overdue > 0) title = c.getString(R.string.notif_title_both, dueToday, overdue);
        else if (dueToday > 0) title = c.getResources().getQuantityString(R.plurals.notif_title_today, dueToday, dueToday);
        else title = c.getResources().getQuantityString(R.plurals.notif_title_overdue, overdue, overdue);
        if (dueToday + overdue > lines) inbox.setSummaryText(c.getString(R.string.notif_more, dueToday + overdue - lines));

        Intent open = new Intent(c, MainActivity.class)
                .putExtra(MainActivity.EXTRA_OPEN_TAB, "tasks")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent tap = PendingIntent.getActivity(c, 1, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder n = new NotificationCompat.Builder(c, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(ContextCompat.getColor(c, R.color.md_primary))
                .setContentTitle(title)
                .setContentText(c.getString(R.string.notif_text))
                .setStyle(inbox.setBigContentTitle(title))
                .setContentIntent(tap)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT);
        try {
            NotificationManagerCompat.from(c).notify(NOTIFICATION_ID, n.build());
        } catch (SecurityException ignored) {
            // Permission revoked between check and post.
        }
    }
}
