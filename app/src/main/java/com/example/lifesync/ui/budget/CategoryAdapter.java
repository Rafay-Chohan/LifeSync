package com.example.lifesync.ui.budget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.lifesync.R;
import com.example.lifesync.core.NoFilterAdapter;
import com.example.lifesync.data.CategoryRef;
import com.google.android.material.color.MaterialColors;

import java.util.List;

/** Dropdown rows with each category's icon and colour, plus a final "+ Add category…" row. */
class CategoryAdapter extends NoFilterAdapter<CategoryAdapter.Option> {

    /** A category to pick, or (category == null) the "add a new one" action. */
    static final class Option {
        @Nullable final CategoryRef category;
        @NonNull final String label;

        Option(@Nullable CategoryRef category, @NonNull String label) {
            this.category = category;
            this.label = label;
        }

        boolean isAddAction() {
            return category == null;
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
        TextView label = v.findViewById(R.id.label);
        label.setText(o.label);
        if (o.isAddAction()) {
            int primary = MaterialColors.getColor(v, androidx.appcompat.R.attr.colorPrimary);
            icon.setImageResource(R.drawable.ic_add_outline);
            icon.setImageTintList(ColorStateList.valueOf(primary));
            label.setTextColor(primary);
        } else {
            icon.setImageResource(o.category.icon());
            icon.setImageTintList(ColorStateList.valueOf(o.category.color(getContext())));
            label.setTextColor(MaterialColors.getColor(v, com.google.android.material.R.attr.colorOnSurface));
        }
        return v;
    }
}
