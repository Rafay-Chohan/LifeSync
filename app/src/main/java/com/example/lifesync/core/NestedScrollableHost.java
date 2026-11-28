package com.example.lifesync.core;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewParent;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Wrap a horizontally scrolling child (e.g. a row of chips) that lives inside the tab pager.
 * While the child can still scroll in the swipe's direction it keeps the gesture; at its edge,
 * the pager takes over and changes tab. (Port of the AndroidX ViewPager2 sample.)
 */
public class NestedScrollableHost extends FrameLayout {

    private final int touchSlop;
    private float startX, startY;

    public NestedScrollableHost(@NonNull Context context) {
        this(context, null);
    }

    public NestedScrollableHost(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        View child = getChildCount() > 0 ? getChildAt(0) : null;
        ViewParent parent = getParent();
        if (child == null || parent == null) return super.onInterceptTouchEvent(e);

        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            startX = e.getX();
            startY = e.getY();
            parent.requestDisallowInterceptTouchEvent(true);
        } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
            float dx = e.getX() - startX, dy = e.getY() - startY;
            if (Math.abs(dx) > touchSlop || Math.abs(dy) > touchSlop) {
                boolean horizontal = Math.abs(dx) > Math.abs(dy);
                // Keep the gesture only for horizontal moves the child can still scroll.
                parent.requestDisallowInterceptTouchEvent(horizontal && child.canScrollHorizontally(dx > 0 ? -1 : 1));
            }
        }
        return super.onInterceptTouchEvent(e);
    }
}
