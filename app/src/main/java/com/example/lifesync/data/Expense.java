package com.example.lifesync.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.lifesync.core.Docs;
import com.example.lifesync.core.LegacyDates;
import com.google.firebase.firestore.DocumentSnapshot;

import java.time.LocalDate;
import java.util.Objects;

/** Immutable view of one {@code Expenses} document, read tolerantly from any app version. */
public final class Expense {
    @NonNull public final String id;
    @NonNull public final String name;
    public final long amount;
    @Nullable public final LocalDate date;
    /** Raw stored category text (may be a legacy free-text value). */
    @NonNull public final String categoryRaw;
    @NonNull public final Category category;

    public Expense(@NonNull String id, @NonNull String name, long amount, @Nullable LocalDate date,
                   @NonNull String categoryRaw) {
        this.id = id;
        this.name = name;
        this.amount = amount;
        this.date = date;
        this.categoryRaw = categoryRaw;
        this.category = Category.fromStored(categoryRaw);
    }

    @NonNull
    public static Expense from(@NonNull DocumentSnapshot d) {
        return new Expense(d.getId(), Docs.str(d, "name"), Docs.num(d, "amount"),
                LegacyDates.parseDate(Docs.str(d, "date")), Docs.str(d, "category"));
    }

    /** Label to show: the known category name, or the original legacy text. */
    public boolean hasCustomCategory() {
        return Category.fromStoredOrNull(categoryRaw) == null && !categoryRaw.trim().isEmpty();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Expense)) return false;
        Expense e = (Expense) o;
        return amount == e.amount && id.equals(e.id) && name.equals(e.name)
                && Objects.equals(date, e.date) && categoryRaw.equals(e.categoryRaw);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, amount, date, categoryRaw);
    }
}
