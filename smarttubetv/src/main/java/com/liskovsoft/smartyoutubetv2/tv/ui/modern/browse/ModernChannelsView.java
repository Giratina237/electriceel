package com.liskovsoft.smartyoutubetv2.tv.ui.modern.browse;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.leanback.widget.BaseGridView;
import androidx.leanback.widget.ItemBridgeAdapter;
import androidx.leanback.widget.OnChildViewHolderSelectedListener;
import androidx.leanback.widget.PresenterSelector;
import androidx.leanback.widget.VerticalGridView;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.tv.adapter.HeaderVideoGroupObjectAdapter;
import com.liskovsoft.smartyoutubetv2.tv.util.RowContinuation;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

/**
 * Channels: subscribed channels on the start side, uploads of the selected channel on the end side.<br/>
 * Groups of the first column are the channels, groups of the second one the uploads.<br/>
 * UI setting: the mic and the search box of the top bar filter the channels by name, like the field of the classic look (see
 * ModernBrowseFragment.isChannelsSearch).
 */
@SuppressLint("ViewConstructor") // created from code with its presenter, never inflated from a layout
public class ModernChannelsView extends ModernSideListView {
    private static final int COLUMN_CHANNELS = 0;
    private static final int COLUMN_UPLOADS = 1;
    /**
     * Fast scrolling through the channels doesn't load every one of them.
     */
    private static final long SELECT_DELAY_MS = 300;
    private final VideoGroupPresenter mPresenter;
    private final VerticalGridView mList;
    private final HeaderVideoGroupObjectAdapter mChannels;
    private String mFilter;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private Video mSelectedChannel;
    private Video mShownChannel;
    private int mPendingPosition = -1;
    private Video mPendingItem;
    private Video mLastScrollEndChannel;
    private final Runnable mLoadSelected = this::loadSelected;

    public ModernChannelsView(Context context, String title, VideoGroupPresenter presenter, PresenterSelector cardPresenter) {
        super(context, title, presenter, cardPresenter);
        mPresenter = presenter;

        mChannels = new HeaderVideoGroupObjectAdapter(new ModernChannelItemPresenter());
        mList = new VerticalGridView(context);
        mList.setNumColumns(1);
        mList.setVerticalScrollBarEnabled(false);
        mList.setWindowAlignment(BaseGridView.WINDOW_ALIGN_BOTH_EDGE);
        mList.setFocusScrollStrategy(BaseGridView.FOCUS_SCROLL_ALIGNED);

        ItemBridgeAdapter bridge = new ItemBridgeAdapter(mChannels);
        bridge.setAdapterListener(new ItemBridgeAdapter.AdapterListener() {
            @Override
            public void onBind(ItemBridgeAdapter.ViewHolder viewHolder) {
                Video channel = (Video) viewHolder.getItem();
                View view = viewHolder.itemView;
                view.setActivated(isSame(channel, mShownChannel));
                view.setOnClickListener(v -> onChannelClicked(channel));
                view.setOnLongClickListener(v -> {
                    mPresenter.onVideoItemLongClicked(channel);
                    return true;
                });
            }
        });
        mList.setAdapter(bridge);
        mList.setOnChildViewHolderSelectedListener(new OnChildViewHolderSelectedListener() {
            @Override
            public void onChildViewHolderSelected(RecyclerView parent, RecyclerView.ViewHolder child, int position, int subposition) {
                onChannelSelected(position);
            }
        });
        mList.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                if (dy > 0 && TextUtils.isEmpty(mFilter)) {
                    int size = mChannels.size();
                    int lastVisible = RowContinuation.lastVisiblePosition(recyclerView);
                    if (size > 0 && lastVisible >= size - ViewUtil.GRID_SCROLL_CONTINUE_NUM) {
                        Video last = channelAt(size - 1);
                        if (last != null && last != mLastScrollEndChannel) {
                            mLastScrollEndChannel = last;
                            mPresenter.onScrollEnd(last);
                        }
                    }
                }
            }
        });
        setColumn(mList);
    }

    @Override
    public void update(VideoGroup group) {
        if (group.getPosition() == COLUMN_UPLOADS) {
            mGrid.update(group);
            return;
        }

        if (group.getPosition() != COLUMN_CHANNELS) {
            return;
        }

        int action = group.getAction();

        if (action == VideoGroup.ACTION_REPLACE) {
            // The uploads depend on the channels
            mChannels.clear();
            mGrid.clear();
            mShownChannel = null;
        } else if (action == VideoGroup.ACTION_REMOVE) {
            mChannels.remove(group);
            return;
        } else if (action == VideoGroup.ACTION_SYNC) {
            mChannels.sync(group);
            return;
        }

        if (group.isEmpty()) {
            return;
        }

        boolean first = isEmpty();
        mChannels.add(group);

        restorePosition();

        if (first) {
            showColumn();
            // The uploads of the first channel, like the classic look
            mSelectedChannel = channelAt(Math.max(mList.getSelectedPosition(), 0));
            mHandler.post(mLoadSelected);
        }
    }

    @Override
    public void clear() {
        mHandler.removeCallbacks(mLoadSelected);
        mChannels.clear();
        mShownChannel = null;
        mLastScrollEndChannel = null;
        super.clear();
    }

    @Override
    public boolean isEmpty() {
        return mChannels.getAll().isEmpty();
    }

    @Override
    public int getPosition() {
        return mList.getSelectedPosition();
    }

    @Override
    public void setPosition(int index) {
        mPendingPosition = index;
        mPendingItem = null;
        restorePosition();
    }

    @Override
    public void selectItem(Video item) {
        mPendingItem = item;
        mPendingPosition = -1;
        restorePosition();
    }

    @Override
    public boolean focusContent() {
        return !isEmpty() ? mList.requestFocus() : mGrid.focusContent();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        mHandler.removeCallbacks(mLoadSelected);
    }

    private void restorePosition() {
        if (mPendingItem != null) {
            int index = mChannels.indexOfAlt(mPendingItem);
            if (index != -1) {
                mList.setSelectedPosition(index);
                mPendingItem = null;
            }
        } else if (mPendingPosition >= 0 && mPendingPosition < mChannels.size()) {
            mList.setSelectedPosition(mPendingPosition);
            mPendingPosition = -1;
        }
    }

    private void onChannelSelected(int position) {
        if (position < 0 || position >= mChannels.size() || !mList.hasFocus()) {
            return;
        }

        Video channel = channelAt(position);

        if (channel == null) {
            return;
        }

        mSelectedChannel = channel;
        mHandler.removeCallbacks(mLoadSelected);
        mHandler.postDelayed(mLoadSelected, SELECT_DELAY_MS);

        if (position > mChannels.size() - ViewUtil.GRID_SCROLL_CONTINUE_NUM && TextUtils.isEmpty(mFilter)) {
            mPresenter.onScrollEnd(channelAt(mChannels.size() - 1));
        }
    }

    private void onChannelClicked(Video channel) {
        mHandler.removeCallbacks(mLoadSelected);

        // Opens the channel with auto load, loads its uploads without
        if (!isAutoLoad()) {
            setShownChannel(channel);
        }

        mPresenter.onVideoItemClicked(channel);
    }

    private void loadSelected() {
        if (mSelectedChannel == null || isSame(mSelectedChannel, mShownChannel)) {
            return;
        }

        // Loads the uploads with auto load, clears them without
        setShownChannel(isAutoLoad() ? mSelectedChannel : null);
        mPresenter.onVideoItemSelected(mSelectedChannel);
    }

    @Override
    public void reloadShown() {
        if (mShownChannel == null) {
            return;
        }

        if (isAutoLoad()) {
            mPresenter.onVideoItemSelected(mShownChannel);
        } else {
            mPresenter.onVideoItemClicked(mShownChannel);
        }
    }

    private boolean isAutoLoad() {
        return MainUIData.instance(getContext()).isUploadsAutoLoadEnabled();
    }

    @Override
    protected boolean focusColumn() {
        return !isEmpty() && mList.requestFocus();
    }

    @Nullable
    private Video channelAt(int position) {
        Object item = position >= 0 && position < mChannels.size() ? mChannels.get(position) : null;
        return item instanceof Video ? (Video) item : null;
    }

    /**
     * The text the channels are filtered by, null or empty while they're all shown
     */
    @Nullable
    public String getFilter() {
        return mFilter;
    }

    /**
     * Only the channels whose name has the text (empty: all of them). The first of them is selected and its uploads load, as the
     * first channel's do: the list takes the focus on it.
     */
    public void setFilter(@Nullable String text) {
        mFilter = text;
        mChannels.filter(text);

        if (mChannels.size() > 0) {
            mList.setSelectedPosition(0);
            mSelectedChannel = channelAt(0);
            mHandler.removeCallbacks(mLoadSelected);
            mHandler.postDelayed(mLoadSelected, SELECT_DELAY_MS);
        }
    }

    private void setShownChannel(Video channel) {
        mShownChannel = channel;

        for (int i = 0; i < mList.getChildCount(); i++) {
            View child = mList.getChildAt(i);
            RecyclerView.ViewHolder holder = mList.getChildViewHolder(child);
            if (holder instanceof ItemBridgeAdapter.ViewHolder && ((ItemBridgeAdapter.ViewHolder) holder).getItem() instanceof Video) {
                child.setActivated(isSame((Video) ((ItemBridgeAdapter.ViewHolder) holder).getItem(), channel));
            }
        }
    }

    private static boolean isSame(Video first, Video second) {
        return first != null && second != null && first.equals(second);
    }
}
