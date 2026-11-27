package com.example.lifesync;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.widget.RemoteViews;

import com.example.lifesync.widget.Widgets;

/**
 * Tasks home-screen widget (class name kept from v1 so widgets already placed keep working).
 * The list itself comes from {@link TaskRemoteViewsFactory}; the header shows the count.
 */
public class TaskWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        updateAll(context, manager, ids);
        manager.notifyAppWidgetViewDataChanged(ids, R.id.widgetList);
    }

    public static void updateAll(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) manager.updateAppWidget(id, build(context, id));
    }

    static RemoteViews build(Context context, int widgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.task_widget);

        Intent service = new Intent(context, TaskRemoteViewsService.class)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        service.setData(Uri.parse(service.toUri(Intent.URI_INTENT_SCHEME))); // unique per widget
        views.setRemoteAdapter(R.id.widgetList, service);
        views.setEmptyView(R.id.widgetList, R.id.widgetEmpty);

        // Tapping a task or the header opens the Tasks tab; + opens a new task.
        int mutable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? PendingIntent.FLAG_MUTABLE : 0;
        Intent template = new Intent(context, MainActivity.class)
                .putExtra(MainActivity.EXTRA_OPEN_TAB, "tasks")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        views.setPendingIntentTemplate(R.id.widgetList,
                PendingIntent.getActivity(context, 10, template, PendingIntent.FLAG_UPDATE_CURRENT | mutable));
        views.setOnClickPendingIntent(R.id.widgetHeader, Widgets.open(context, 11, "tasks", null));
        views.setOnClickPendingIntent(R.id.widgetAdd, Widgets.open(context, 12, "tasks", MainActivity.ACTION_ADD_TASK));

        views.setTextViewText(R.id.widgetSubtitle, TaskRemoteViewsFactory.lastSubtitle(context));
        return views;
    }
}
