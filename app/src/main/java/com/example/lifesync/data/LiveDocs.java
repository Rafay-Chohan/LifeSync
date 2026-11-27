package com.example.lifesync.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * A live, sorted list of the user's documents. The Firestore listener is attached only while observed.
 * Also keeps each document's exact stored fields, so a delete can be undone byte-for-byte.
 */
public final class LiveDocs<T> extends LiveData<List<T>> {

    private final Query query;
    private final Function<DocumentSnapshot, T> mapper;
    private final Comparator<T> order;
    private final Map<String, Map<String, Object>> raw = new HashMap<>();
    private ListenerRegistration reg;
    @Nullable private Runnable onChange;

    public LiveDocs(@NonNull Query query, @NonNull Function<DocumentSnapshot, T> mapper, @NonNull Comparator<T> order) {
        this.query = query;
        this.mapper = mapper;
        this.order = order;
    }

    /** Extra callback after each change (e.g. refresh home-screen widgets). */
    public LiveDocs<T> onChange(@Nullable Runnable r) {
        this.onChange = r;
        return this;
    }

    /** Exact stored fields of a document from the latest snapshot (null if unknown). */
    @Nullable
    public Map<String, Object> rawCopy(@NonNull String id) {
        Map<String, Object> m = raw.get(id);
        return m == null ? null : new HashMap<>(m);
    }

    @Override
    protected void onActive() {
        reg = query.addSnapshotListener((snap, e) -> {
            if (snap == null) return;
            List<T> list = new ArrayList<>();
            raw.clear();
            for (DocumentSnapshot d : snap.getDocuments()) {
                list.add(mapper.apply(d));
                if (d.getData() != null) raw.put(d.getId(), d.getData());
            }
            Collections.sort(list, order);
            setValue(Collections.unmodifiableList(list));
            if (onChange != null && !snap.getMetadata().hasPendingWrites()) onChange.run();
        });
    }

    @Override
    protected void onInactive() {
        if (reg != null) reg.remove();
        reg = null;
    }
}
