package com.example.lifesync.ui.budget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Filter;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.lifesync.R;
import com.example.lifesync.data.Category;

import java.util.List;

/** Dropdown rows with the category's icon. Never filters (the field isn't typed into). */
class CategoryAdapter extends ArrayAdapter<CategoryAdapter.Option> {

    /** A picker option: a known category, or a legacy free-text value kept as-is. */
    static final class Option {
        @NonNull final String stored;
        @NonNull final String label;
        @NonNull final Category category;

        Option(@NonNull String stored, @NonNull String label, @NonNull Category category) {
            this.stored = stored;
            this.label = label;
            this.category = category;
        }

        @NonNull
        @Override
        public String toString() { return label; } // what the field shows once picked
    }

    private final List<Option> options;

    CategoryAdapter(@NonNull Context context, @NonNull List<Option> options) {
        super(context, R.layout.item_category_option, options);
        this.options = options;
    }

    @NonNull
    @Override
    public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
        View v = convertView != null ? convertView
                : LayoutInflater.from(getContext()).inflate(R.layout.item_category_option, parent, false);
        Option o = options.get(position);
        ImageView icon = v.findViewById(R.id.icon);
        icon.setImageResource(o.category.icon);
        icon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(getContext(), o.category.color)));
        ((TextView) v.findViewById(R.id.label)).setText(o.label);
        return v;
    }

    @NonNull
    @Override
    public Filter getFilter() {
        return new Filter() {
            @Override
            protected FilterResults performFiltering(CharSequence constraint) {
                FilterResults r = new FilterResults();
                r.values = options;
                r.count = options.size();
                return r;
            }

            @Override
            protected void publishResults(CharSequence constraint, FilterResults results) {
                notifyDataSetChanged();
            }
        };
    }
}
