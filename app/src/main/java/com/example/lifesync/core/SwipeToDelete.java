package com.example.lifesync.core;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.HapticFeedbackConstants;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.example.lifesync.R;
import com.google.android.material.color.MaterialColors;

/**
 * Swipe left to delete, shared by every list. Draws a rounded error-coloured background with a
 * delete icon behind the card and ticks once (haptic) when the swipe passes the threshold.
 */
public final class SwipeToDelete extends ItemTouchHelper.SimpleCallback {

    public interface Callbacks {
        boolean canSwipe(int position);
        void onSwiped(int position);
    }

    private final Callbacks callbacks;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Drawable icon;
    private final float radius;
    private boolean passedThreshold;

    private SwipeToDelete(Context context, Callbacks callbacks) {
        super(0, ItemTouchHelper.LEFT);
        this.callbacks = callbacks;
        this.icon = ContextCompat.getDrawable(context, R.drawable.delete_icon);
        this.radius = context.getResources().getDisplayMetrics().density * 20;
    }

    public static void attach(@NonNull RecyclerView list, @NonNull Callbacks callbacks) {
        new ItemTouchHelper(new SwipeToDelete(list.getContext(), callbacks)).attachToRecyclerView(list);
    }

    @Override
    public int getSwipeDirs(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh) {
        return callbacks.canSwipe(vh.getBindingAdapterPosition()) ? super.getSwipeDirs(rv, vh) : 0;
    }

    @Override
    public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder a, @NonNull RecyclerView.ViewHolder b) {
        return false;
    }

    @Override
    public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int direction) {
        passedThreshold = false;
        callbacks.onSwiped(vh.getBindingAdapterPosition());
    }

    @Override
    public void onChildDraw(@NonNull Canvas c, @NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh,
                            float dX, float dY, int actionState, boolean active) {
        View item = vh.itemView;
        if (dX < 0) {
            ViewMargins m = ViewMargins.of(item);
            rect.set(item.getRight() + dX - radius, item.getTop(), item.getRight(), item.getBottom() - m.bottom);
            paint.setColor(MaterialColors.getColor(item, androidx.appcompat.R.attr.colorError));
            c.drawRoundRect(rect, radius, radius, paint);
            if (icon != null) {
                int size = icon.getIntrinsicWidth();
                int cy = (int) ((rect.top + rect.bottom) / 2);
                int right = item.getRight() - (int) (radius * 1.2f);
                icon.setBounds(right - size, cy - size / 2, right, cy + size / 2);
                icon.setTint(MaterialColors.getColor(item, com.google.android.material.R.attr.colorOnError));
                icon.draw(c);
            }
            boolean past = Math.abs(dX) > item.getWidth() * getSwipeThreshold(vh);
            if (active && past != passedThreshold) {
                passedThreshold = past;
                if (past) item.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK);
            }
        }
        super.onChildDraw(c, rv, vh, dX, dY, actionState, active);
    }

    /** Bottom margin of a list card, so the red background matches the card's height. */
    private static final class ViewMargins {
        final int bottom;
        private ViewMargins(int bottom) { this.bottom = bottom; }
        static ViewMargins of(View v) {
            if (v.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams) {
                return new ViewMargins(((android.view.ViewGroup.MarginLayoutParams) v.getLayoutParams()).bottomMargin);
            }
            return new ViewMargins(0);
        }
    }
}
