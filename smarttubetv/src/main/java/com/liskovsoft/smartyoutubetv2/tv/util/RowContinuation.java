package com.liskovsoft.smartyoutubetv2.tv.util;

import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.smartyoutubetv2.tv.adapter.VideoGroupObjectAdapter;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Tells when a row needs its next page. Moving right, it's loaded well before the end, so it's pulled and filtered
 * while there are still cards to show. At the end it's asked for on each card, as before (e.g. after a failed load).
 */
public class RowContinuation {
    public static final int NONE = 0;
    public static final int NEAR_END = 1;
    public static final int END = 2;
    // Row -> its last card when its next page was asked for near the end. Once per page.
    private final Map<VideoGroupObjectAdapter, Object> mAskedNearEnd = new WeakHashMap<>();
    // Row -> its last card when its next page was asked for by touch/pointer scroll. Once per page.
    private final Map<VideoGroupObjectAdapter, Object> mAskedScrollEnd = new WeakHashMap<>();
    private VideoGroupObjectAdapter mSelectedRow;
    private int mSelectedIndex = -1;

    /**
     * @param index the index of the selected card in the row
     * @return NONE, NEAR_END to load the next page before it's needed or END
     */
    public int onItemSelected(VideoGroupObjectAdapter row, int index) {
        boolean isMovingRight = row == mSelectedRow && index > mSelectedIndex;
        mSelectedRow = row;
        mSelectedIndex = index;

        int size = row.size();

        if (index > size - ViewUtil.ROW_SCROLL_CONTINUE_NUM) {
            return END;
        }

        Object last = row.get(size - 1);

        if (isMovingRight && index > size - ViewUtil.ROW_PRELOAD_NUM && mAskedNearEnd.get(row) != last) {
            mAskedNearEnd.put(row, last);
            return NEAR_END;
        }

        return NONE;
    }

    /**
     * For touch/pointer drag-scrolling without D-pad focus changes: deduplicates once per page.
     */
    public int onScrolledTo(VideoGroupObjectAdapter row, int lastVisibleIndex) {
        int size = row.size();
        if (size <= 0 || lastVisibleIndex < 0) {
            return NONE;
        }

        Object last = row.get(size - 1);

        if (lastVisibleIndex >= size - ViewUtil.ROW_SCROLL_CONTINUE_NUM) {
            if (mAskedScrollEnd.get(row) != last) {
                mAskedScrollEnd.put(row, last);
                return END;
            }
            return NONE;
        }

        if (lastVisibleIndex >= size - ViewUtil.ROW_PRELOAD_NUM && mAskedNearEnd.get(row) != last) {
            mAskedNearEnd.put(row, last);
            return NEAR_END;
        }

        return NONE;
    }

    /**
     * Highest adapter position among currently attached children of a Leanback/RecyclerView grid.
     */
    public static int lastVisiblePosition(RecyclerView recyclerView) {
        int max = RecyclerView.NO_POSITION;
        for (int i = 0; i < recyclerView.getChildCount(); i++) {
            int pos = recyclerView.getChildAdapterPosition(recyclerView.getChildAt(i));
            if (pos > max) {
                max = pos;
            }
        }
        return max;
    }
}
