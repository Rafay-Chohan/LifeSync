package com.example.lifesync.core;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.example.lifesync.R;
import com.google.android.material.color.MaterialColors;

/**
 * Swipe a card left to delete, shared by every list.
 *
 * <p>Look: a card-shaped panel in the theme's error-container colour sits behind the card (same
 * size and corner radius); the card slides off it, revealing a delete icon that fades in. One haptic
 * tick when the swipe passes the point of no return.
 *
 * <p>Gestures: a swipe that starts on a deletable card belongs to the card; anywhere else, the
 * horizontal swipe goes to the tab pager.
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
    private final int iconMargin;
    private boolean passedThreshold;

    private SwipeToDelete(Context context, Callbacks callbacks) {
        super(0, ItemTouchHelper.LEFT);
        this.callbacks = callbacks;
        this.icon = ContextCompat.getDrawable(context, R.drawable.ic_delete);
        float d = context.getResources().getDisplayMetrics().density;
        this.radius = 20 * d;      // matches the card shape (ShapeAppearance.LifeSync.Medium)
        this.iconMargin = (int) (24 * d);
    }

    public static void attach(@NonNull RecyclerView list, @NonNull Callbacks callbacks) {
        new ItemTouchHelper(new SwipeToDelete(list.getContext(), callbacks)).attachToRecyclerView(list);
        // Keep the tab pager from stealing a horizontal swipe that starts on a deletable card.
        list.addOnItemTouchListener(new RecyclerView.SimpleOnItemTouchListener() {
            @Override
            public boolean onInterceptTouchEvent(@NonNull RecyclerView rv, @NonNull MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    View child = rv.findChildViewUnder(e.getX(), e.getY());
                    int pos = child == null ? RecyclerView.NO_POSITION : rv.getChildAdapterPosition(child);
                    ViewParent parent = rv.getParent();
                    if (parent != null && pos != RecyclerView.NO_POSITION && callbacks.canSwipe(pos)) {
                        parent.requestDisallowInterceptTouchEvent(true);
                    }
                }
                return false;
            }
        });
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
            // Same bounds as the card at rest (layout position ignores the swipe translation).
            rect.set(item.getLeft(), item.getTop(), item.getRight(), item.getBottom());
            paint.setColor(MaterialColors.getColor(item, com.google.android.material.R.attr.colorErrorContainer));
            c.drawRoundRect(rect, radius, radius, paint);

            float progress = Math.min(1f, Math.abs(dX) / (item.getWidth() * getSwipeThreshold(vh)));
            if (icon != null) {
                int size = icon.getIntrinsicWidth();
                int cy = (int) rect.centerY();
                int right = item.getRight() - iconMargin;
                icon.setBounds(right - size, cy - size / 2, right, cy + size / 2);
                icon.setTint(MaterialColors.getColor(item, com.google.android.material.R.attr.colorOnErrorContainer));
                icon.setAlpha((int) (255 * Math.max(0.35f, progress)));
                icon.draw(c);
            }
            boolean past = progress >= 1f;
            if (active && past != passedThreshold) {
                passedThreshold = past;
                if (past) item.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK);
            }
        }
        super.onChildDraw(c, rv, vh, dX, dY, actionState, active);
    }
}
