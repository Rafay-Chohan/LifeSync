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
import com.google.firebase.firestore.FirebaseFirestore;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Journal entries ({@code Logs}) for the signed-in user.
 *
 * <p><b>v1 contract:</b> {@code name}, {@code data}, {@code date} ({@code yyyy-MM-dd}, set on creation),
 * {@code userId}, {@code logID} (""). Edits change only {@code name} and {@code data}, like v1.
 */
public final class JournalRepository {

    private static JournalRepository instance;

    private final Context app;
    private final String uid;
    private final CollectionReference ref = FirebaseFirestore.getInstance().collection("Logs");
    private final LiveDocs<JournalEntry> entries;

    private JournalRepository(Context context, String uid) {
        this.app = context.getApplicationContext();
        this.uid = uid;
        this.entries = new LiveDocs<>(ref.whereEqualTo("userId", uid), JournalEntry::from,
                Comparator.comparing((JournalEntry e) -> e.date == null ? LocalDate.MIN : e.date).reversed()
                        .thenComparing(e -> e.title.toLowerCase()));
    }

    @NonNull
    public static synchronized JournalRepository get(@NonNull Context context) {
        String uid = Auth.uid();
        if (uid == null) throw new IllegalStateException("Not signed in");
        if (instance == null || !instance.uid.equals(uid)) instance = new JournalRepository(context, uid);
        return instance;
    }

    /** Newest first. Live. */
    public LiveData<List<JournalEntry>> entries() { return entries; }

    @Nullable
    public JournalEntry find(@NonNull String id) {
        List<JournalEntry> list = entries.getValue();
        if (list != null) for (JournalEntry e : list) if (e.id.equals(id)) return e;
        return null;
    }

    public void add(@NonNull String title, @NonNull String body) {
        Map<String, Object> doc = new HashMap<>();
        doc.put("name", title);
        doc.put("data", body);
        doc.put("date", LegacyDates.formatDate(LocalDate.now()));
        doc.put("userId", uid);
        doc.put("logID", "");
        ref.add(doc).addOnFailureListener(e -> fail());
    }

    public void update(@NonNull String id, @NonNull String title, @NonNull String body) {
        Map<String, Object> changes = new HashMap<>();
        changes.put("name", title);
        changes.put("data", body);
        ref.document(id).update(changes).addOnFailureListener(e -> fail());
    }

    @Nullable
    public Map<String, Object> delete(@NonNull String id) {
        Map<String, Object> original = entries.rawCopy(id);
        ref.document(id).delete().addOnFailureListener(e -> fail());
        return original;
    }

    public void restore(@NonNull String id, @NonNull Map<String, Object> original) {
        ref.document(id).set(original).addOnFailureListener(e -> fail());
    }

    private void fail() {
        Toast.makeText(app, R.string.write_failed, Toast.LENGTH_LONG).show();
    }
}
