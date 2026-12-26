package com.liskovsoft.smartyoutubetv2.tv.ui.modern.browse;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.leanback.widget.PresenterSelector;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernRtl;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernSpinner;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernStatePage;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernText;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernTheme;

/**
 * Page with a title, a list on the start side and a videos grid on the end side (channels).<br/>
 * The list is shown only when it's ready, the spinner covers the grid area only and the tiles fade in.
 */
abstract class ModernSideListView extends FrameLayout implements ModernSection, ModernSection.LoadingHost {
    /**
     * Short loads don't show the spinner at all.
     */
    private static final long SPINNER_DELAY_MS = 500;
    // Replaced by one of the other kind's tiles (see setShorts)
    protected ModernGridView mGrid;
    private final FrameLayout mColumn;
    private final View mDivider;
    private final ProgressBar mSpinner;
    private final TextView mTitleView;
    private final LinearLayout mExpandButton;
    private final View mEdgeHotspot;
    private final int mGridShift;
    private final int mColumnShift;
    private final int mGridLeft;
    private final int mGridTop;
    private final VideoGroupPresenter mGridPresenter;
    private final PresenterSelector mGridCardPresenter;
    // The width of the grid's columns, of the kind of its tiles (see setShorts)
    private int mColumnsWidth;
    private boolean mIsShorts;
    private View mState;
    private boolean mColumnReady;
    private boolean mCollapsed;
    private final Runnable mShowSpinner = this::showSpinner;

    ModernSideListView(Context context, String title, VideoGroupPresenter presenter, PresenterSelector cardPresenter) {
        super(context);
        setClipChildren(false);
        Resources res = getResources();

        // Content starts below the top bar: compensate the browse content offset. The title is below the search group of the
        // top bar too, shown or not (see ModernBrowseFragment.updateSearchGroup)
        int offsetTop = -res.getDimensionPixelSize(R.dimen.modern_first_shelf_y);

        TextView titleView = new TextView(context);
        titleView.setText(ModernText.sentenceCase(title));
        titleView.setTextColor(ModernColorScheme.textPrimary(context));
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.modern_subs_title_size));
        titleView.setTypeface(titleView.getTypeface(), Typeface.BOLD);
        titleView.setIncludeFontPadding(false);
        LayoutParams titleParams = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        titleParams.setMarginStart(res.getDimensionPixelSize(R.dimen.modern_subs_title_left));
        titleParams.topMargin = offsetTop + res.getDimensionPixelSize(R.dimen.modern_subs_title_top);
        addView(titleView, titleParams);
        mTitleView = titleView;

        // Clickable pill shown in place of the static title while the channel column is collapsed (AirRemote / pointer access)
        mExpandButton = new LinearLayout(context);
        mExpandButton.setOrientation(LinearLayout.HORIZONTAL);
        mExpandButton.setGravity(Gravity.CENTER_VERTICAL);
        mExpandButton.setBackgroundResource(R.drawable.modern_player_pill_bg);
        int pillPadH = res.getDimensionPixelSize(R.dimen.modern_badge_padding_h) * 4;
        int pillPadV = res.getDimensionPixelSize(R.dimen.modern_badge_padding_h) * 2;
        mExpandButton.setPadding(pillPadH, pillPadV, pillPadH, pillPadV);
        mExpandButton.setFocusable(false);
        mExpandButton.setClickable(true);
        mExpandButton.setVisibility(View.GONE);
        ImageView expandIcon = new ImageView(context);
        int iconSize = res.getDimensionPixelSize(R.dimen.modern_rail_icon_size);
        expandIcon.setImageResource(R.drawable.modern_ic_chevron_right);
        ImageViewCompat.setImageTintList(expandIcon, ContextCompat.getColorStateList(context, R.color.modern_pill_text));
        mExpandButton.addView(expandIcon, new LinearLayout.LayoutParams(iconSize, iconSize));
        TextView expandLabel = new TextView(context);
        expandLabel.setText(ModernText.sentenceCase(title));
        expandLabel.setTextColor(ContextCompat.getColorStateList(context, R.color.modern_pill_text));
        expandLabel.setTextSize(TypedValue.COMPLEX_UNIT_PX, res.getDimension(R.dimen.modern_rail_label_size));
        expandLabel.setTypeface(expandLabel.getTypeface(), Typeface.BOLD);
        expandLabel.setDuplicateParentStateEnabled(true);
        expandIcon.setDuplicateParentStateEnabled(true);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        labelParams.setMarginStart(res.getDimensionPixelSize(R.dimen.modern_channel_pill_icon_gap));
        mExpandButton.addView(expandLabel, labelParams);
        mExpandButton.setOnClickListener(v -> setCollapsed(false));
        LayoutParams expandParams = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        expandParams.setMarginStart(res.getDimensionPixelSize(R.dimen.modern_subs_title_left));
        expandParams.topMargin = offsetTop + res.getDimensionPixelSize(R.dimen.modern_subs_title_top);
        addView(mExpandButton, expandParams);

        mColumn = new FrameLayout(context);
        mColumn.setAlpha(0f);
        LayoutParams columnParams = new LayoutParams(res.getDimensionPixelSize(R.dimen.modern_subs_column_width), LayoutParams.MATCH_PARENT);
        columnParams.setMarginStart(res.getDimensionPixelSize(R.dimen.modern_subs_column_left));
        columnParams.topMargin = offsetTop + res.getDimensionPixelSize(R.dimen.modern_subs_column_top);
        addView(mColumn, columnParams);

        mDivider = new View(context);
        mDivider.setBackgroundColor(ModernColorScheme.surface10(context));
        mDivider.setAlpha(0f);
        LayoutParams dividerParams = new LayoutParams(res.getDimensionPixelSize(R.dimen.modern_rail_divider), LayoutParams.MATCH_PARENT);
        dividerParams.setMarginStart(res.getDimensionPixelSize(R.dimen.modern_subs_divider_left));
        dividerParams.topMargin = columnParams.topMargin;
        addView(mDivider, dividerParams);

        int gridLeft = res.getDimensionPixelSize(R.dimen.modern_subs_grid_left);
        int gridTop = offsetTop + res.getDimensionPixelSize(R.dimen.modern_subs_grid_top);
        mGridLeft = gridLeft;
        mGridTop = gridTop;
        mGridPresenter = presenter;
        mGridCardPresenter = cardPresenter;

        mGrid = createGrid(false);
        // While the grid has the focus the list slides out and the grid takes the content start: every column is fully visible
        mGridShift = res.getDimensionPixelSize(R.dimen.modern_content_left) - gridLeft;
        mColumnShift = -res.getDimensionPixelSize(R.dimen.modern_subs_divider_left);
        mColumnsWidth = mGrid.getColumnsWidth();
        LayoutParams gridParams = new LayoutParams(getGridWidth(), LayoutParams.MATCH_PARENT);
        gridParams.topMargin = gridTop;
        addView(mGrid, gridParams);

        // Centered on the grid columns
        mSpinner = ModernSpinner.create(context);
        mSpinner.setVisibility(View.GONE);
        int spinnerSize = res.getDimensionPixelSize(R.dimen.modern_spinner_size);
        LayoutParams spinnerParams = new LayoutParams(spinnerSize, spinnerSize, Gravity.CENTER_VERTICAL | Gravity.START);
        spinnerParams.setMarginStart(getSpinnerStart());
        addView(mSpinner, spinnerParams);

        // Subtle start-edge hotspot (active only when column is collapsed) so hovering or clicking the edge re-opens channels
        mEdgeHotspot = new View(context);
        mEdgeHotspot.setFocusable(false);
        mEdgeHotspot.setClickable(true);
        mEdgeHotspot.setVisibility(View.GONE);
        mEdgeHotspot.setOnClickListener(v -> setCollapsed(false));
        mEdgeHotspot.setOnHoverListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_HOVER_ENTER) {
                setCollapsed(false);
                return true;
            }
            return false;
        });
        int hotspotWidth = Math.round(20 * res.getDisplayMetrics().density);
        LayoutParams hotspotParams = new LayoutParams(hotspotWidth, LayoutParams.MATCH_PARENT, Gravity.START);
        hotspotParams.setMarginStart(res.getDimensionPixelSize(R.dimen.modern_subs_column_left));
        hotspotParams.topMargin = gridTop;
        addView(mEdgeHotspot, hotspotParams);
    }

    /**
     * The grid of the videos, its tiles of shorts as the Shorts section has them, or of videos
     */
    private ModernGridView createGrid(boolean isShorts) {
        ModernGridView grid = new ModernGridView(getContext(), mGridPresenter, mGridCardPresenter);
        grid.setShorts(isShorts);
        grid.setContentLeft(mGridLeft);
        grid.setSoftReplace(true);

        return grid;
    }

    /**
     * From the page's start to the end of the grid's columns, the space after them: the grid's start stays at the grid left
     */
    private int getGridWidth() {
        return mGridLeft + mColumnsWidth + getResources().getDimensionPixelSize(R.dimen.modern_tile_gap);
    }

    /**
     * The spinner centered on the grid's columns
     */
    private int getSpinnerStart() {
        return mGridLeft + (mColumnsWidth - getResources().getDimensionPixelSize(R.dimen.modern_spinner_size)) / 2;
    }

    /**
     * The tiles of the grid of videos are shorts, as the Shorts section has them, or videos, from now on (e.g. the Videos/Shorts toggle
     * of Channels, see BrowsePresenter.toggleKind): an empty grid of their size takes its place, its start, its top and its shift where
     * they were. The title and the list stay as they are. The empty or error state of the other kind goes.
     */
    public void setShorts(boolean isShorts) {
        if (isShorts == mIsShorts) {
            return;
        }

        mIsShorts = isShorts;
        boolean hadFocus = mGrid.hasFocus();
        clearState();
        showLoading(false);

        ModernGridView old = mGrid;
        int index = indexOfChild(old);
        LayoutParams params = (LayoutParams) old.getLayoutParams();
        old.animate().cancel();
        removeView(old);

        mGrid = createGrid(isShorts);
        mColumnsWidth = mGrid.getColumnsWidth();
        // Where the shift of the list's state puts it (see setCollapsed)
        mGrid.setTranslationX(ModernRtl.towardEnd(this, mCollapsed ? mGridShift : 0));
        params.width = getGridWidth();
        addView(mGrid, index, params);

        LayoutParams spinnerParams = (LayoutParams) mSpinner.getLayoutParams();
        spinnerParams.setMarginStart(getSpinnerStart());
        mSpinner.setLayoutParams(spinnerParams);

        if (hadFocus) {
            focusColumn();
        }
    }

    /**
     * Empty or error state of the shown item (e.g. a channel without videos) in place of the videos: the list stays.
     */
    public void showState(View state) {
        boolean hadFocus = mGrid.hasFocus() || (mState != null && mState.hasFocus());
        clearState();
        mState = state;
        mState.setPadding(0, 0, 0, 0);
        LayoutParams params = new LayoutParams(mColumnsWidth, LayoutParams.MATCH_PARENT);
        params.setMarginStart(mGridLeft);
        params.topMargin = mGridTop;
        addView(mState, params);
        mGrid.setVisibility(View.INVISIBLE);

        if (hadFocus && !ModernStatePage.focus(mState)) {
            focusColumn();
        }
    }

    public void clearState() {
        if (mState != null) {
            removeView(mState);
            mState = null;
            mGrid.setVisibility(View.VISIBLE);
        }
    }

    public boolean hasState() {
        return mState != null;
    }

    /**
     * Loads again the item shown in the grid ("Try again" of the state).
     */
    public abstract void reloadShown();

    @Override
    public void requestChildFocus(View child, View focused) {
        super.requestChildFocus(child, focused);
        setCollapsed(child == mGrid);
    }

    /**
     * Grid focused: the list slides out to the start and the grid moves to the content start.
     */
    private void setCollapsed(boolean collapsed) {
        if (mCollapsed == collapsed) {
            return;
        }

        mCollapsed = collapsed;
        float columnAlpha = collapsed || !mColumnReady ? 0f : 1f;
        // The shifts are toward the start: to the right in a right-to-left language
        float columnShift = ModernRtl.towardEnd(this, collapsed ? mColumnShift : 0);
        float gridShift = ModernRtl.towardEnd(this, collapsed ? mGridShift : 0);
        animateTo(mColumn, columnShift, columnAlpha);
        animateTo(mDivider, columnShift, columnAlpha);
        animateTo(mGrid, gridShift, 1f);
        animateTo(mSpinner, gridShift, 1f);
        updateExpandAffordance();
    }

    private void updateExpandAffordance() {
        boolean showExpand = mCollapsed && mColumnReady;
        mExpandButton.setVisibility(showExpand ? View.VISIBLE : View.GONE);
        mTitleView.setVisibility(showExpand ? View.INVISIBLE : View.VISIBLE);
        mEdgeHotspot.setVisibility(showExpand ? View.VISIBLE : View.GONE);
    }

    private static void animateTo(View view, float translationX, float alpha) {
        view.animate().translationX(translationX).alpha(alpha)
                .setDuration(ModernTheme.ANIM_SCROLL_MS).setInterpolator(ModernTheme.scrollInterpolator());
    }

    /**
     * The view of the start side list.
     */
    protected void setColumn(View column) {
        mColumn.addView(column, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    /**
     * The list is complete: show it.
     */
    protected void showColumn() {
        if (mColumnReady) {
            return;
        }

        mColumnReady = true;
        updateExpandAffordance();

        if (!mCollapsed) {
            mColumn.animate().alpha(1f).setDuration(ModernTheme.ANIM_FAST_MS).setInterpolator(ModernTheme.fadeInterpolator());
            mDivider.animate().alpha(1f).setDuration(ModernTheme.ANIM_FAST_MS).setInterpolator(ModernTheme.fadeInterpolator());
        }
    }

    /**
     * The start key from the first grid column goes to the list, not to the rail.
     * @return true if the focus moved
     */
    public boolean onStartEdge() {
        return mGrid.hasFocus() && isColumnShown() && focusColumn();
    }

    protected abstract boolean focusColumn();

    public boolean isColumnShown() {
        return mColumnReady;
    }

    @Override
    public void showLoading(boolean show) {
        removeCallbacks(mShowSpinner);

        if (show) {
            postDelayed(mShowSpinner, SPINNER_DELAY_MS);
        } else {
            mSpinner.setVisibility(View.GONE);
            mGrid.onLoadFinished();
        }
    }

    private void showSpinner() {
        mSpinner.setVisibility(View.VISIBLE);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(mShowSpinner);
    }

    @Override
    public View getView() {
        return this;
    }

    @Override
    public void clear() {
        clearState();
        mGrid.clear();
    }

    @Override
    public boolean isEmpty() {
        return mGrid.isEmpty();
    }

    @Override
    public int getPosition() {
        return mGrid.getPosition();
    }

    @Override
    public void setPosition(int index) {
        mGrid.setPosition(index);
    }

    @Override
    public void selectItem(Video item) {
        mGrid.selectItem(item);
    }
}
