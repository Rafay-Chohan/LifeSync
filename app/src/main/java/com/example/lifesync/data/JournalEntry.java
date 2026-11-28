package com.example.lifesync.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.lifesync.core.Docs;
import com.example.lifesync.core.LegacyDates;
import com.google.firebase.firestore.DocumentSnapshot;

import java.time.LocalDate;
import java.util.Objects;

/** Immutable view of one {@code Logs} (journal) document. */
public final class JournalEntry {
    @NonNull public final String id;
    @NonNull public final String title;
    @NonNull public final String body;
    @Nullable public final LocalDate date;

    public JournalEntry(@NonNull String id, @NonNull String title, @NonNull String body, @Nullable LocalDate date) {
        this.id = id;
        this.title = title;
        this.body = body;
        this.date = date;
    }

    @NonNull
    public static JournalEntry from(@NonNull DocumentSnapshot d) {
        return new JournalEntry(d.getId(), Docs.str(d, "name"), Docs.str(d, "data"),
                LegacyDates.parseDate(Docs.str(d, "date")));
    }

    public boolean matches(@NonNull String query) {
        String q = query.trim().toLowerCase();
        return q.isEmpty() || title.toLowerCase().contains(q) || body.toLowerCase().contains(q);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof JournalEntry)) return false;
        JournalEntry e = (JournalEntry) o;
        return id.equals(e.id) && title.equals(e.title) && body.equals(e.body) && Objects.equals(date, e.date);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, title, body, date);
    }
}
