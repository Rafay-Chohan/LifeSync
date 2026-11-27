package com.example.lifesync.data;

import android.content.Context;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.example.lifesync.R;
import com.example.lifesync.core.Auth;
import com.example.lifesync.core.LegacyDates;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Expenses + income for the signed-in user.
 *
 * <p><b>Compatibility contract (v1 must keep working):</b> documents are written with exactly v1's
 * fields and types — {@code name} (String), {@code amount} (whole rupees, integer), {@code date}
 * ({@code yyyy-MM-dd}), {@code category} (v1 strings), {@code expPriority} (0), {@code userId},
 * {@code expId} ("") — and edits only touch fields that already exist. No new fields.
 *
 * <p>Writes are fire-and-forget: Firestore applies them to the local cache immediately (so the UI
 * updates even offline) and syncs later; failures are reported with a toast.
 */
public final class BudgetRepository {

    private static BudgetRepository instance;

    private final Context app;
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final String uid;
    private final LiveDocs<Expense> expenses;
    private final IncomeLiveData income;

    private BudgetRepository(Context context, String uid) {
        this.app = context.getApplicationContext();
        this.uid = uid;
        this.expenses = new LiveDocs<>(db.collection("Expenses").whereEqualTo("userId", uid), Expense::from, NEWEST_FIRST)
                .onChange(() -> com.example.lifesync.widget.Widgets.expensesChanged(app));
        this.income = new IncomeLiveData();
    }

    /** Per signed-in user; a different user (after sign-out/in) gets a fresh repository. */
    @NonNull
    public static synchronized BudgetRepository get(@NonNull Context context) {
        String uid = Auth.uid();
        if (uid == null) throw new IllegalStateException("Not signed in");
        if (instance == null || !instance.uid.equals(uid)) instance = new BudgetRepository(context, uid);
        return instance;
    }

    /** All of the user's expenses, newest first. Live. */
    public LiveData<List<Expense>> expenses() { return expenses; }

    /** The user's monthly income (0 if never set). Live. */
    public LiveData<Long> income() { return income; }

    private CollectionReference expensesRef() { return db.collection("Expenses"); }

    public void addExpense(@NonNull String name, long amount, @NonNull LocalDate date, @NonNull String category) {
        Map<String, Object> doc = new HashMap<>();
        doc.put("name", name);
        doc.put("amount", amount);
        doc.put("date", LegacyDates.formatDate(date));
        doc.put("category", category);
        doc.put("expPriority", 0L);
        doc.put("userId", uid);
        doc.put("expId", "");
        expensesRef().add(doc).addOnFailureListener(e -> fail());
    }

    public void updateExpense(@NonNull String id, @NonNull String name, long amount, @NonNull LocalDate date,
                              @NonNull String category) {
        Map<String, Object> changes = new HashMap<>();
        changes.put("name", name);
        changes.put("amount", amount);
        changes.put("date", LegacyDates.formatDate(date));
        changes.put("category", category);
        expensesRef().document(id).update(changes).addOnFailureListener(e -> fail());
    }

    /** Deletes and returns the exact stored document so it can be restored with {@link #restore}. */
    @Nullable
    public Map<String, Object> deleteExpense(@NonNull String id) {
        Map<String, Object> original = expenses.rawCopy(id);
        expensesRef().document(id).delete().addOnFailureListener(e -> fail());
        return original;
    }

    /** Undo for {@link #deleteExpense}: recreates the document with the same ID and identical fields. */
    public void restore(@NonNull String id, @NonNull Map<String, Object> original) {
        expensesRef().document(id).set(original).addOnFailureListener(e -> fail());
    }

    /**
     * Sets the monthly income. Like v1: updates the user's existing income document(s), or creates one
     * ({@code income}, {@code userId}, {@code docId}) if none exists.
     */
    public void setIncome(long value) {
        if (income.docIds.isEmpty()) {
            Map<String, Object> doc = new HashMap<>();
            doc.put("income", value);
            doc.put("userId", uid);
            doc.put("docId", "");
            db.collection("Incomes").add(doc).addOnFailureListener(e -> fail());
        } else {
            for (String id : income.docIds) {
                db.collection("Incomes").document(id).update("income", value).addOnFailureListener(e -> fail());
            }
        }
    }

    private void fail() {
        Toast.makeText(app, R.string.write_failed, Toast.LENGTH_LONG).show();
    }

    private final class IncomeLiveData extends LiveData<Long> {
        private ListenerRegistration reg;
        final List<String> docIds = new ArrayList<>();

        @Override
        protected void onActive() {
            reg = db.collection("Incomes").whereEqualTo("userId", uid).addSnapshotListener((snap, e) -> {
                if (snap == null) return;
                docIds.clear();
                long value = 0;
                for (DocumentSnapshot d : snap.getDocuments()) {
                    docIds.add(d.getId());
                    value = com.example.lifesync.core.Docs.num(d, "income"); // v1: last document wins
                }
                setValue(value);
                com.example.lifesync.widget.Widgets.expensesChanged(app);
            });
        }

        @Override
        protected void onInactive() {
            if (reg != null) reg.remove();
            reg = null;
        }
    }

    static final Comparator<Expense> NEWEST_FIRST = (a, b) -> {
        LocalDate da = a.date, dbb = b.date;
        if (da == null && dbb == null) return a.name.compareToIgnoreCase(b.name);
        if (da == null) return 1;
        if (dbb == null) return -1;
        int c = dbb.compareTo(da);
        return c != 0 ? c : Long.compare(b.amount, a.amount);
    };
}
