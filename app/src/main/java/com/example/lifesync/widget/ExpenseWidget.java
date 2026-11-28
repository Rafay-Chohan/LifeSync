package com.example.lifesync.widget;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.widget.RemoteViews;

import com.example.lifesync.MainActivity;
import com.example.lifesync.R;
import com.example.lifesync.core.Auth;
import com.example.lifesync.core.BudgetColors;
import com.example.lifesync.core.Docs;
import com.example.lifesync.core.LegacyDates;
import com.example.lifesync.core.Money;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.time.LocalDate;
import java.time.YearMonth;

/** "This month" widget: spent vs income with a progress bar, + to log an expense. Read-only. */
public class ExpenseWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        Context app = context.getApplicationContext();
        for (int id : ids) manager.updateAppWidget(id, base(app)); // tap targets work immediately

        String uid = Auth.uid();
        if (uid == null) {
            RemoteViews v = base(app);
            v.setTextViewText(R.id.expSpent, "—");
            v.setTextViewText(R.id.expLabel, app.getString(R.string.widget_sign_in));
            for (int id : ids) manager.updateAppWidget(id, v);
            return;
        }

        PendingResult pending = goAsync();
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        Task<QuerySnapshot> expenses = db.collection("Expenses").whereEqualTo("userId", uid).get();
        Task<QuerySnapshot> incomes = db.collection("Incomes").whereEqualTo("userId", uid).get();
        Tasks.whenAllComplete(expenses, incomes).addOnCompleteListener(all -> {
            try {
                long spent = 0, income = 0;
                YearMonth now = YearMonth.now();
                if (expenses.isSuccessful()) {
                    for (DocumentSnapshot d : expenses.getResult().getDocuments()) {
                        LocalDate date = LegacyDates.parseDate(Docs.str(d, "date"));
                        if (date != null && YearMonth.from(date).equals(now)) spent += Docs.num(d, "amount");
                    }
                }
                if (incomes.isSuccessful()) {
                    for (DocumentSnapshot d : incomes.getResult().getDocuments()) income = Docs.num(d, "income");
                }
                RemoteViews v = base(app);
                v.setTextViewText(R.id.expSpent, Money.format(spent));
                if (income > 0) {
                    v.setTextViewText(R.id.expDetail, app.getString(R.string.widget_of_income, Money.format(income)));
                    v.setProgressBar(R.id.expProgress, 1000, (int) Math.min(1000, spent * 1000 / income), false);
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                        v.setColorStateList(R.id.expProgress, "setProgressTintList",
                                android.content.res.ColorStateList.valueOf(BudgetColors.forUsage(app, spent, income)));
                    }
                } else {
                    v.setTextViewText(R.id.expDetail, "");
                    v.setTextViewText(R.id.expLabel, app.getString(R.string.widget_no_income));
                    v.setProgressBar(R.id.expProgress, 1000, 0, false);
                }
                for (int id : ids) manager.updateAppWidget(id, v);
            } finally {
                pending.finish();
            }
        });
    }

    private static RemoteViews base(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.expense_widget);
        v.setOnClickPendingIntent(R.id.expRoot, Widgets.open(c, 20, "budget", null));
        v.setOnClickPendingIntent(R.id.expAdd, Widgets.open(c, 21, "budget", MainActivity.ACTION_ADD_EXPENSE));
        return v;
    }
}
