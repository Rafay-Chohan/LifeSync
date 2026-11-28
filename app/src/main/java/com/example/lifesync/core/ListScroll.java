package com.example.lifesync.core;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

/**
 * When items are inserted at the very top while the user is already at the top, RecyclerView keeps
 * the old first item in place, so the new item ends up just above the screen and looks "missing".
 * This scrolls it into view instead (only if the user hadn't scrolled down).
 */
public final class ListScroll {
    private ListScroll() {}

    public static void keepNewItemsVisible(@NonNull RecyclerView list, @NonNull RecyclerView.Adapter<?> adapter) {
        adapter.registerAdapterDataObserver(new RecyclerView.AdapterDataObserver() {
            @Override
            public void onItemRangeInserted(int positionStart, int itemCount) {
                if (!(list.getLayoutManager() instanceof LinearLayoutManager)) return;
                LinearLayoutManager lm = (LinearLayoutManager) list.getLayoutManager();
                int first = lm.findFirstVisibleItemPosition();
                // "At the top" = the first visible item is right after the inserted block.
                if (positionStart <= first && first <= positionStart + itemCount) {
                    list.scrollToPosition(positionStart);
                }
            }
        });
    }
}
