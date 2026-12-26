package com.liskovsoft.smartyoutubetv2.tv.ui.modern.channel;

import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.Layout;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.leanback.widget.SinglePresenterSelector;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.load.resource.bitmap.CircleCrop;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.ChannelPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.ChannelView;
import com.liskovsoft.smartyoutubetv2.common.misc.CrashRestorer;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.utils.SimpleEditDialog;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.presenter.CardHold;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.browse.ModernRowsView;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernSpinner;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernTheme;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.search.ModernVoiceMic;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.search.ModernVoiceSearch;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.widgets.ModernCardPresenter;

/**
 * Channel page: the channel's art in the background (none when it has none), the mic and the search box of the main screen
 * searching inside the channel, header with actions, shelves below. The page shows once its rows, its art, its avatar and the images
 * of its first cards are in, all at once: nothing pops in after it.
 */
public class ModernChannelFragment extends Fragment implements ChannelView {
    private LinearLayout mActions;
    private ChannelPresenter mPresenter;
    private CrashRestorer mCrashRestorer;
    private View mPage;
    private View mHeader;
    private ImageView mArt;
    private View mScrim;
    private ImageView mAvatar;
    private TextView mName;
    private TextView mInfo;
    private ModernRowsView mRows;
    private View mProgress;
    private View mSearchGroup;
    private View mMic;
    private ModernVoiceMic mVoiceMic;
    private TextView mSearchBox;
    private ModernVoiceSearch mVoice;
    private View mSubscribe;
    private TextView mSubscribeText;
    private View mRestoreHeaderPill;
    private boolean mHeaderHidden;
    private Video mFirstVideo;
    private CardHold mCardHold;
    private String mArtUrl;
    private String mAvatarUrl;
    // What the page waits for, so it shows complete at once (see showPageIfLoaded): its rows, its art, its avatar, the images of its
    // first cards
    private boolean mIsLoading;
    private boolean mIsArtLoading;
    private boolean mIsAvatarLoading;
    private boolean mIsCardsLoading;
    private boolean mIsPageShown = true;
    // The art is in: it shows with the page (see showPage)
    private boolean mHasArt;
    // The page the waits are for, not one of a channel opened before (see clear)
    private int mPageId;
    private ViewTreeObserver.OnPreDrawListener mCardsWait;
    private boolean mIsFragmentCreated;
    private final ViewTreeObserver.OnGlobalFocusChangeListener mFocusListener = (oldFocus, newFocus) -> onFocusMoved(newFocus);

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(null);
        mCrashRestorer = new CrashRestorer(getContext(), savedInstanceState);
        mIsFragmentCreated = true;
        mPresenter = ChannelPresenter.instance(getContext());
        mPresenter.setView(this);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.modern_channel, container, false);
        mPage = root.findViewById(R.id.modern_channel_page);
        mHeader = root.findViewById(R.id.modern_channel_header);
        mArt = root.findViewById(R.id.modern_channel_art);
        mScrim = root.findViewById(R.id.modern_channel_scrim);
        mAvatar = root.findViewById(R.id.modern_channel_avatar);
        mName = root.findViewById(R.id.modern_channel_name);
        mInfo = root.findViewById(R.id.modern_channel_info);
        mProgress = root.findViewById(R.id.modern_channel_progress);
        ModernSpinner.apply((ProgressBar) mProgress);

        ModernCardPresenter cardPresenter = new ModernCardPresenter();
        // As the classic screens: the cards bound together show together, with their images (see CardHold). The page with its first ones.
        mCardHold = new CardHold();
        cardPresenter.enableImageHold(mCardHold);
        cardPresenter.setOnItemViewLongPressedListener((viewHolder, item) -> {
            if (item instanceof Video) {
                mPresenter.onVideoItemLongClicked((Video) item);
            }
        });
        mRows = new ModernRowsView(requireContext(), mPresenter, new SinglePresenterSelector(cardPresenter));
        mRows.setContentLeft(getResources().getDimensionPixelSize(R.dimen.modern_channel_left));
        mRows.setEnlargeFocusedShelf(false);
        ((FrameLayout) root.findViewById(R.id.modern_channel_rows)).addView(mRows);
        attachRestoreHeaderAffordance((FrameLayout) root);

        LinearLayout actions = root.findViewById(R.id.modern_channel_actions);
        mActions = actions;
        addAction(inflater, actions, R.drawable.modern_ic_play_arrow_filled, R.string.play_video).setOnClickListener(v -> {
            if (mFirstVideo != null) {
                mPresenter.onVideoItemClicked(mFirstVideo);
            }
        });
        // As YouTube's: Subscribe, or Subscribed, which reads Unsubscribe while it's focused. A press does what it reads.
        mSubscribe = addAction(inflater, actions, R.drawable.modern_ic_notifications, R.string.action_subscribe);
        mSubscribeText = mSubscribe.findViewById(R.id.modern_pill_text);
        reserveSubscribeWidth();
        mSubscribe.setOnClickListener(v -> {
            mPresenter.toggleSubscribe();
            updateSubscribeButton();
        });
        mSubscribe.setOnFocusChangeListener((v, hasFocus) -> updateSubscribeButton());
        // The channel's menu, which a press opened before (e.g. subscription groups, blocking the channel)
        mSubscribe.setOnLongClickListener(v -> {
            if (mPresenter.getChannel() != null) {
                VideoMenuPresenter.instance(getContext()).showMenu(mPresenter.getChannel());
            }
            return true;
        });

        // UI setting: search inside the channel and sort its videos, like the classic channel header. The search is the mic and
        // the search box of the main screen (see modern_channel), its results in place of the rows; the sort an action.
        boolean isSearchEnabled = MainUIData.instance(getContext()).isChannelSearchBarEnabled();
        mSearchGroup = root.findViewById(R.id.modern_channel_search_group);
        mSearchGroup.setVisibility(isSearchEnabled ? View.VISIBLE : View.INVISIBLE);
        mSearchBox = root.findViewById(R.id.modern_top_bar_search);
        mSearchBox.setOnClickListener(v -> showSearchKeyboard());
        mMic = root.findViewById(R.id.modern_top_bar_mic);
        // Listening in the accent of the scheme and throbbing, as the mic of the search screen
        mVoiceMic = new ModernVoiceMic(root.findViewById(R.id.modern_top_bar_mic));
        mMic.setOnClickListener(v -> mVoice.start());
        mVoice = new ModernVoiceSearch(requireContext(), new ModernVoiceSearch.Callback() {
            @Override
            public void onListening(boolean listening) {
                mVoiceMic.setListening(listening);
                mSearchBox.setText(listening ? R.string.lb_search_bar_hint_speech : R.string.settings_search);
            }

            @Override
            public void onPartialResult(String text) {
                mSearchBox.setText(text);
            }

            @Override
            public void onResult(String text) {
                if (!TextUtils.isEmpty(text)) {
                    mPresenter.onSearchSubmit(text);
                }
            }

            @Override
            public void onUnavailable() {
                // As the search screen: the keyboard, with its own voice input where it has one
                showSearchKeyboard();
            }
        });

        if (isSearchEnabled) {
            addAction(inflater, actions, R.drawable.modern_ic_swap_vert, R.string.search_sorting).setOnClickListener(v -> mPresenter.onSearchSettingsClicked());
        }

        return root;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        view.getViewTreeObserver().addOnGlobalFocusChangeListener(mFocusListener);
        mPresenter.onViewInitialized();
        mCrashRestorer.restoreHeader((idx, video) -> setPosition(idx));
        mCrashRestorer.restorePlayback();
        updateHeader();
        updateSubscribeButton();
    }

    @Override
    public void onPause() {
        super.onPause();
        mVoice.stop();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        mCrashRestorer.persistHeaderIndex(outState, mRows.getPosition());
    }

    @Override
    public void onResume() {
        super.onResume();
        if (!mIsFragmentCreated) {
            mPresenter.onViewResumed();
        }
        mIsFragmentCreated = false;
        // Back from the channel's menu, which subscribes too
        updateSubscribeButton();
    }

    @Override
    public void onDestroyView() {
        if (getView() != null) {
            getView().getViewTreeObserver().removeOnGlobalFocusChangeListener(mFocusListener);
        }
        super.onDestroyView();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        // The activity of another skin may have taken its place already (see Skins)
        if (!mPresenter.isReplacedView(this)) {
            mPresenter.onViewDestroyed();
        }
    }

    public void onFinish() {
        mPresenter.onFinish();
    }

    // ChannelView

    @Override
    public void update(VideoGroup videoGroup) {
        mRows.update(videoGroup);

        if (mFirstVideo == null && videoGroup != null && !videoGroup.isEmpty()) {
            mFirstVideo = videoGroup.get(0);
        }

        // The art comes on the rows of the channel's page, not on their next pages or the rows of its search and sorting
        if (mArtUrl == null && videoGroup != null && videoGroup.getMediaGroup() != null) {
            mArtUrl = videoGroup.getMediaGroup().getChannelBannerUrl();

            if (mArtUrl != null) {
                loadArt(mArtUrl);
            }
        }

        updateHeader();
        // Subscribed as the page has it, once it's loaded (see ChannelPresenter.isSubscribed)
        updateSubscribeButton();
    }

    @Override
    public void setPosition(int index) {
        mRows.setPosition(index);
    }

    @Override
    public void showProgressBar(boolean show) {
        mIsLoading = show;

        // The rows are in (or failed): their first cards are bound in the next layout, the page waits for their images
        if (!show && mIsCardsLoading) {
            waitForCards();
        }

        showPageIfLoaded();
    }

    @Override
    public void clear() {
        mFirstVideo = null;
        mPageId++;
        mArtUrl = null;
        mAvatarUrl = null;
        mHasArt = false;
        mIsArtLoading = false;
        mIsAvatarLoading = false;
        mIsCardsLoading = true;
        mCardsWait = null;
        mRows.clear();
        // Nor the images of the channel before, if they're still loading
        Glide.with(this).clear(mArt);
        mArt.setImageDrawable(null);
        Glide.with(this).clear(mAvatar);
        showArt(false);
        // Till all of it is in (see showPageIfLoaded)
        showPage(false);
        updateSubscribeButton();
    }

    // Internal

    /**
     * The page shows once all of it is in, at once: nothing pops in after it. No time limit, as for the cards (see CardHold): an image
     * that failed for good (Glide's timeouts) is left out.
     */
    private void showPageIfLoaded() {
        if (!mIsLoading && !mIsArtLoading && !mIsAvatarLoading && !mIsCardsLoading) {
            showPage(true);
        } else {
            updateProgressBar();
        }
    }

    /**
     * Hidden while it loads, as a held card (see CardHold): transparent, so it keeps its place and its focus. The spinner meanwhile.
     */
    private void showPage(boolean show) {
        if (mPage == null) {
            return;
        }

        mIsPageShown = show;
        float alpha = show ? 1 : 0;
        mPage.setAlpha(alpha);
        mSearchGroup.setAlpha(alpha);
        // The art with the page, not behind the spinner before it
        showArt(show && mHasArt);
        updateProgressBar();
    }

    private void updateProgressBar() {
        if (mProgress != null) {
            mProgress.setVisibility(mIsLoading || !mIsPageShown ? View.VISIBLE : View.GONE);
        }
    }

    /**
     * The cards of the first rows, bound in the layout after the rows came: held till their images are in (see CardHold)
     */
    private void waitForCards() {
        if (mCardsWait != null) {
            return;
        }

        int pageId = mPageId;
        mCardsWait = new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                mRows.getViewTreeObserver().removeOnPreDrawListener(this);

                if (mCardsWait == this) {
                    mCardsWait = null;
                }

                // The images of the cards, then the shelves in place: the ones just inserted fade in
                mCardHold.runWhenShown(() -> mRows.runWhenSettled(() -> {
                    // Not the cards of a channel opened before (see clear)
                    if (pageId == mPageId && mIsCardsLoading) {
                        mIsCardsLoading = false;
                        showPageIfLoaded();
                    }
                }));

                return true;
            }
        };
        mRows.getViewTreeObserver().addOnPreDrawListener(mCardsWait);
        // A frame even when nothing else changes (e.g. no rows came): the spinner animates without one, and the hidden page isn't
        // drawn, so a layout rather than an invalidate
        mRows.requestLayout();
    }

    private void loadArt(String url) {
        mIsArtLoading = true;

        Glide.with(this)
                .load(url)
                .listener(pageImage(isLoaded -> {
                    // Not the art of a channel opened before (see clear)
                    if (mIsArtLoading && url.equals(mArtUrl)) {
                        mIsArtLoading = false;
                        mHasArt = isLoaded;

                        // Otherwise it shows with the page (see showPage)
                        if (mIsPageShown) {
                            showArt(isLoaded);
                        }

                        showPageIfLoaded();
                    }
                }))
                .into(mArt);
    }

    /**
     * Once per channel: the header is updated with each row
     */
    private void loadAvatar(String url) {
        if (url == null || url.equals(mAvatarUrl)) {
            return;
        }

        mAvatarUrl = url;
        mIsAvatarLoading = true;

        Glide.with(this)
                .load(url)
                .transform(new CircleCrop())
                .listener(pageImage(isLoaded -> {
                    // Not the avatar of a channel opened before (see clear)
                    if (mIsAvatarLoading && url.equals(mAvatarUrl)) {
                        mIsAvatarLoading = false;
                        showPageIfLoaded();
                    }
                }))
                .into(mAvatar);
    }

    private interface OnPageImage {
        void onPageImage(boolean isLoaded);
    }

    /**
     * An image the page waits for: in, or failed for good. Called before the image is set on its view, in the same pass: the first
     * frame of the page has it. One in the cache is in at once.
     */
    private static RequestListener<Drawable> pageImage(OnPageImage callback) {
        return new RequestListener<Drawable>() {
            @Override
            public boolean onLoadFailed(@Nullable GlideException e, Object model, Target<Drawable> target, boolean isFirstResource) {
                callback.onPageImage(false);
                return false;
            }

            @Override
            public boolean onResourceReady(Drawable resource, Object model, Target<Drawable> target, DataSource dataSource, boolean isFirstResource) {
                callback.onPageImage(true);
                return false;
            }
        };
    }

    private void updateSubscribeButton() {
        if (mSubscribeText == null) {
            return;
        }

        mSubscribeText.setText(!mPresenter.isSubscribed() ? R.string.action_subscribe :
                mSubscribe.isFocused() ? R.string.action_unsubscribe : R.string.subscribed_to_channel);
    }

    /**
     * The button as wide as the longest of its labels, whichever it shows: the actions after it never move
     */
    private void reserveSubscribeWidth() {
        float textWidth = 0;

        for (int labelResId : new int[] {R.string.action_subscribe, R.string.subscribed_to_channel, R.string.action_unsubscribe}) {
            textWidth = Math.max(textWidth, Layout.getDesiredWidth(getString(labelResId), mSubscribeText.getPaint()));
        }

        ViewGroup.LayoutParams params = mSubscribeText.getLayoutParams();
        params.width = (int) Math.ceil(textWidth) + mSubscribeText.getCompoundPaddingLeft() + mSubscribeText.getCompoundPaddingRight();
        mSubscribeText.setLayoutParams(params);
        mSubscribeText.setGravity(Gravity.CENTER);
    }

    private void showSearchKeyboard() {
        SimpleEditDialog.showSearch(getContext(), getString(R.string.lb_search_bar_hint), null, query -> {
            if (!TextUtils.isEmpty(query)) {
                mPresenter.onSearchSubmit(query);
            }
            return true;
        });
    }

    /**
     * The art and its scrim together: a channel without art keeps the background of the skin as it is (e.g. the hybrid's)
     */
    private void showArt(boolean show) {
        int visibility = show ? View.VISIBLE : View.INVISIBLE;
        mArt.setVisibility(visibility);
        mScrim.setVisibility(visibility);
    }

    private void updateHeader() {
        Video channel = mPresenter.getChannel();

        if (channel == null) {
            String id = mPresenter.getChannelId();
            mName.setText(Helpers.startsWith(id, "@") ? id : null);
            // No subscriber count, as below for a channel without one: the actions on the same pixels whichever way it was opened
            mInfo.setText(null);
            mInfo.setVisibility(View.GONE);
            return;
        }

        mName.setText(Helpers.firstNonNull(channel.getAuthor(), channel.getTitle()));
        mInfo.setText(channel.subscriberCount);
        mInfo.setVisibility(TextUtils.isEmpty(channel.subscriberCount) ? View.GONE : View.VISIBLE);

        loadAvatar(channel.getCardImageUrl());
    }

    private static View addAction(LayoutInflater inflater, LinearLayout parent, int iconResId, int textResId) {
        View pill = inflater.inflate(R.layout.modern_channel_pill, parent, false);
        ((ImageView) pill.findViewById(R.id.modern_pill_icon)).setImageResource(iconResId);
        ((TextView) pill.findViewById(R.id.modern_pill_text)).setText(textResId);
        parent.addView(pill);
        return pill;
    }

    /**
     * Up from the first shelf goes back to the header actions (the shelves don't let the focus out by themselves).
     * @return true if consumed
     */
    public boolean onUpKey() {
        if (mRows == null || mActions == null || !mRows.getView().hasFocus() || mRows.getPosition() > 0) {
            return false;
        }

        for (int i = 0; i < mActions.getChildCount(); i++) {
            View action = mActions.getChildAt(i);
            if (action.getVisibility() == View.VISIBLE && action.requestFocus()) {
                return true;
            }
        }

        return false;
    }

    /**
     * Shelves scroll the page up and the header fades out, like the reference.
     */
    private void onFocusMoved(View focused) {
        if (mPage == null || focused == null) {
            return;
        }

        setHeaderHidden(isInside(focused, mRows));
    }

    private void setHeaderHidden(boolean hidden) {
        if (mPage == null) {
            return;
        }

        mHeaderHidden = hidden;
        float target = hidden ? getResources().getDimension(R.dimen.modern_channel_rows_focused_top)
                - getResources().getDimension(R.dimen.modern_channel_rows_top) : 0;

        if (mPage.getTranslationY() != target) {
            mPage.animate().translationY(target).setDuration(ModernTheme.ANIM_SCROLL_MS).setInterpolator(ModernTheme.scrollInterpolator());
            mHeader.animate().alpha(hidden ? 0f : 1f).setDuration(ModernTheme.ANIM_FAST_MS);
            mArt.animate().alpha(hidden ? 0.4f : 1f).setDuration(ModernTheme.ANIM_SCROLL_MS);
        }

        if (mRestoreHeaderPill != null) {
            mRestoreHeaderPill.setVisibility(hidden ? View.VISIBLE : View.GONE);
        }
    }

    /**
     * Pointer / AirRemote escape hatch: restores the faded channel header via downward drag at top or a compact pill button.
     */
    private void attachRestoreHeaderAffordance(FrameLayout root) {
        ImageView pill = new ImageView(requireContext());
        int size = getResources().getDimensionPixelSize(R.dimen.modern_player_button);
        int padding = (size - getResources().getDimensionPixelSize(R.dimen.modern_player_button_icon)) / 2;
        pill.setPadding(padding, padding, padding, padding);
        pill.setImageResource(R.drawable.modern_ic_chevron_right);
        pill.setRotation(-90f);
        pill.setBackgroundResource(R.drawable.modern_player_button_bg);
        pill.setFocusable(false);
        pill.setClickable(true);
        pill.setContentDescription(getString(R.string.action_previous));
        pill.setVisibility(View.GONE);
        ImageViewCompat.setImageTintList(pill, ContextCompat.getColorStateList(requireContext(), R.color.modern_pill_text));
        pill.setOnClickListener(v -> setHeaderHidden(false));

        FrameLayout.LayoutParams pillParams = new FrameLayout.LayoutParams(size, size, Gravity.TOP | Gravity.END);
        pillParams.topMargin = getResources().getDimensionPixelSize(R.dimen.modern_topbar_top);
        pillParams.setMarginEnd(getResources().getDimensionPixelSize(R.dimen.modern_channel_left));
        root.addView(pill, pillParams);
        mRestoreHeaderPill = pill;

        int slop = ViewConfiguration.get(requireContext()).getScaledTouchSlop();
        mRows.getShelvesView().addOnItemTouchListener(new RecyclerView.SimpleOnItemTouchListener() {
            private float mDownY;
            private boolean mTracking;

            @Override
            public boolean onInterceptTouchEvent(@NonNull RecyclerView rv, @NonNull MotionEvent e) {
                int action = e.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    mDownY = e.getY();
                    mTracking = mHeaderHidden && mRows.isScrolledToTop();
                } else if (action == MotionEvent.ACTION_MOVE && mTracking) {
                    if (e.getY() - mDownY > slop * 2 && mRows.isScrolledToTop()) {
                        mTracking = false;
                        setHeaderHidden(false);
                    }
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    mTracking = false;
                }
                return false;
            }
        });
    }

    private static boolean isInside(View view, View parent) {
        View current = view;
        while (current != null) {
            if (current == parent) {
                return true;
            }
            current = current.getParent() instanceof View ? (View) current.getParent() : null;
        }
        return false;
    }
}
