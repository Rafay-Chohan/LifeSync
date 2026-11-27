package com.example.lifesync.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import com.example.lifesync.MainActivity;
import com.example.lifesync.R;
import com.example.lifesync.TaskWidget;

/** Helpers shared by the home-screen widgets. */
public final class Widgets {

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final long DEBOUNCE_MS = 1500;
    private static Runnable pendingTasks, pendingExpenses;

    private Widgets() {}

    /** Opens the app on a tab, optionally performing an action ("add_task", "add_expense"). */
    @NonNull
    public static PendingIntent open(@NonNull Context c, int requestCode, @NonNull String tab, String action) {
        Intent i = new Intent(c, MainActivity.class)
                .putExtra(MainActivity.EXTRA_OPEN_TAB, tab)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (action != null) i.putExtra(MainActivity.EXTRA_ACTION, action);
        return PendingIntent.getActivity(c, requestCode, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Called when tasks change in the app: refresh the Tasks widget list (debounced). */
    public static void tasksChanged(@NonNull Context context) {
        Context app = context.getApplicationContext();
        if (pendingTasks != null) MAIN.removeCallbacks(pendingTasks);
        pendingTasks = () -> {
            AppWidgetManager m = AppWidgetManager.getInstance(app);
            int[] ids = m.getAppWidgetIds(new ComponentName(app, TaskWidget.class));
            if (ids.length == 0) return;
            TaskWidget.updateAll(app, m, ids);
            m.notifyAppWidgetViewDataChanged(ids, R.id.widgetList);
        };
        MAIN.postDelayed(pendingTasks, DEBOUNCE_MS);
    }

    /** Called when expenses or income change in the app: refresh the Expense widget (debounced). */
    public static void expensesChanged(@NonNull Context context) {
        Context app = context.getApplicationContext();
        if (pendingExpenses != null) MAIN.removeCallbacks(pendingExpenses);
        pendingExpenses = () -> {
            AppWidgetManager m = AppWidgetManager.getInstance(app);
            int[] ids = m.getAppWidgetIds(new ComponentName(app, ExpenseWidget.class));
            if (ids.length == 0) return;
            app.sendBroadcast(new Intent(app, ExpenseWidget.class)
                    .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids));
        };
        MAIN.postDelayed(pendingExpenses, DEBOUNCE_MS);
    }
}
