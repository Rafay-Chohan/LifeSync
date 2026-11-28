package com.example.lifesync.core;

import android.content.Context;
import android.widget.ArrayAdapter;
import android.widget.Filter;

import androidx.annotation.NonNull;

import java.util.List;

/** Adapter for read-only dropdowns: always shows every option (no type-ahead filtering). */
public class NoFilterAdapter<T> extends ArrayAdapter<T> {

    private final List<T> items;

    public NoFilterAdapter(@NonNull Context context, int layout, @NonNull List<T> items) {
        super(context, layout, items);
        this.items = items;
    }

    @NonNull
    @Override
    public Filter getFilter() {
        return new Filter() {
            @Override
            protected FilterResults performFiltering(CharSequence constraint) {
                FilterResults r = new FilterResults();
                r.values = items;
                r.count = items.size();
                return r;
            }

            @Override
            protected void publishResults(CharSequence constraint, FilterResults results) {
                notifyDataSetChanged();
            }
        };
    }
}
