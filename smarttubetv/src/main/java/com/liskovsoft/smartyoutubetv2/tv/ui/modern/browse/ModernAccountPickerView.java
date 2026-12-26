package com.liskovsoft.smartyoutubetv2.tv.ui.modern.browse;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.FocusFinder;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.bumptech.glide.RequestBuilder;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.load.resource.bitmap.CircleCrop;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.smartyoutubetv2.common.utils.ImageRefresh;
import com.liskovsoft.smartyoutubetv2.common.utils.NetworkReturn;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.widgets.ModernRingFrame;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Profile picker: one round tile per account, an "add account" tile and the guest button.
 */
public class ModernAccountPickerView extends FrameLayout {
    private HorizontalScrollView mScroll;
    private LinearLayout mAccounts;
    private View mGuest;
    private float mRingExtent;
    private Listener mListener;
    // The avatars that failed to load, with their urls
    private final Map<ImageView, String> mFailedAvatars = new HashMap<>();
    private final NetworkReturn.Listener mNetworkListener = this::onNetworkReturned;

    public interface Listener {
        void onAccountSelected(@Nullable Account account);
        void onAccountSettings();
        void onAddAccount();
    }

    public ModernAccountPickerView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setWillNotDraw(false);
    }

    public static ModernAccountPickerView inflate(ViewGroup parent) {
        return (ModernAccountPickerView) LayoutInflater.from(parent.getContext()).inflate(R.layout.modern_account_picker, parent, false);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        Drawable gradient = ModernColorScheme.backgroundDrawable(getContext());
        if (gradient != null) {
            setBackground(gradient);
        }
        mScroll = findViewById(R.id.modern_picker_scroll);
        mAccounts = findViewById(R.id.modern_picker_accounts);
        mScroll.setOnScrollChangeListener((v, scrollX, scrollY, oldScrollX, oldScrollY) -> invalidate());
        // How far the focus ring reaches out of a tile
        mRingExtent = getResources().getDimension(R.dimen.modern_focus_ring_inset) + getResources().getDimension(R.dimen.modern_focus_ring_width);
        mGuest = findViewById(R.id.modern_picker_guest);
        mGuest.setOnClickListener(v -> mListener.onAccountSelected(null));
    }

    /**
     * The picker covers the content: the keys move the focus among its own buttons only, never to the cards under it
     */
    @Override
    public View focusSearch(View focused, int direction) {
        View next = FocusFinder.getInstance().findNextFocus(this, focused, direction);
        return next != null ? next : focused;
    }

    public void setListener(Listener listener) {
        mListener = listener;
    }

    public void setAccounts(List<Account> accounts) {
        mAccounts.removeAllViews();
        mFailedAvatars.clear();
        NetworkReturn.removeListener(mNetworkListener);
        int gap = getResources().getDimensionPixelSize(R.dimen.modern_picker_gap);
        View focus = null;

        if (accounts != null) {
            for (Account account : accounts) {
                View tile = addTile(gap);
                bindAccount(tile, account);
                if (account.isSelected() || focus == null) {
                    focus = tile.findViewById(R.id.modern_account_avatar_frame);
                }
            }
        }

        View add = addTile(gap);
        bindAdd(add);

        if (focus == null) {
            focus = add.findViewById(R.id.modern_account_avatar_frame);
        }

        // Shown over the content, which has the focus: take it once laid out, so the keys never reach the cards under the picker
        View target = focus;
        target.requestFocus();
        post(() -> {
            if (!target.hasFocus()) {
                target.requestFocus();
            }
        });
    }

    private View addTile(int gap) {
        View tile = LayoutInflater.from(getContext()).inflate(R.layout.modern_account_tile, mAccounts, false);
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) tile.getLayoutParams();
        if (mAccounts.getChildCount() > 0) {
            params.setMarginStart(gap);
        }
        mAccounts.addView(tile, params);
        return tile;
    }

    private void bindAccount(View tile, Account account) {
        ModernRingFrame frame = tile.findViewById(R.id.modern_account_avatar_frame);
        ImageView avatar = tile.findViewById(R.id.modern_account_avatar);
        TextView name = tile.findViewById(R.id.modern_account_name);
        TextView handle = tile.findViewById(R.id.modern_account_handle);
        View settings = tile.findViewById(R.id.modern_account_settings);

        name.setText(account.getName() != null ? account.getName() : account.getEmail());
        handle.setText(account.getName() != null ? account.getEmail() : null);
        handle.setVisibility(handle.getText().length() > 0 ? View.VISIBLE : View.GONE);
        loadAvatar(avatar, account.getAvatarImageUrl(), false);

        frame.setOnClickListener(v -> mListener.onAccountSelected(account));
        settings.setOnClickListener(v -> mListener.onAccountSettings());

        OnFocusChangeListener focusListener = (v, hasFocus) -> updateTile(tile);
        frame.setExtraFocusListener(focusListener);
        settings.setOnFocusChangeListener(focusListener);
        OnHoverListener hoverListener = (v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_HOVER_ENTER || action == MotionEvent.ACTION_HOVER_EXIT) {
                post(() -> updateTile(tile));
            }
            return false;
        };
        tile.setOnHoverListener(hoverListener);
        frame.setOnHoverListener(hoverListener);
        settings.setOnHoverListener(hoverListener);
        updateTile(tile);
    }

    /**
     * The account icon in the avatar's place while it loads, and if it fails or the account has none. A failed one is loaded again
     * when the network comes back, while the picker is shown.
     *
     * @param keepShown the avatar shown stays till the new one is in (it changed at its url, see ImageRefresh)
     */
    private void loadAvatar(ImageView avatar, @Nullable String url, boolean keepShown) {
        Drawable shown = keepShown ? ViewUtil.copyOfImage(avatar) : null;
        long version = ImageRefresh.getVersion(getContext(), url);
        RequestBuilder<Drawable> request = Glide.with(getContext())
                .load(url)
                .signature(ImageRefresh.getSignature(version))
                .transform(new CircleCrop());
        request = shown != null ? request.placeholder(shown) : request.placeholder(R.drawable.modern_ic_account_circle);
        request.error(R.drawable.modern_ic_account_circle)
                .listener(new RequestListener<Drawable>() {
                    @Override
                    public boolean onLoadFailed(@Nullable GlideException e, Object model, Target<Drawable> target, boolean isFirstResource) {
                        // Not a tile of the accounts set before (see setAccounts)
                        if (url != null && isCurrentTile(avatar)) {
                            mFailedAvatars.put(avatar, url);
                            if (isAttachedToWindow()) {
                                NetworkReturn.addListener(getContext(), mNetworkListener);
                            }
                        }

                        return false;
                    }

                    @Override
                    public boolean onResourceReady(Drawable resource, Object model, Target<Drawable> target, DataSource dataSource, boolean isFirstResource) {
                        // Kept through the retries, till each loads, so a return during one isn't missed
                        if (mFailedAvatars.remove(avatar) != null && mFailedAvatars.isEmpty()) {
                            NetworkReturn.removeListener(mNetworkListener);
                        }

                        ImageRefresh.onShown(getContext(), model, version, dataSource, () -> {
                            if (isAttachedToWindow() && isCurrentTile(avatar)) {
                                loadAvatar(avatar, url, true);
                            }
                        });

                        return false;
                    }
                })
                .into(avatar);
    }

    /**
     * The avatar is in its ring frame, in its tile, in the row of accounts
     */
    private boolean isCurrentTile(ImageView avatar) {
        ViewParent frame = avatar.getParent();
        ViewParent tile = frame != null ? frame.getParent() : null;
        return tile != null && tile.getParent() == mAccounts;
    }

    private void onNetworkReturned() {
        for (Map.Entry<ImageView, String> failed : new ArrayList<>(mFailedAvatars.entrySet())) {
            loadAvatar(failed.getKey(), failed.getValue(), false);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();

        if (!mFailedAvatars.isEmpty()) {
            NetworkReturn.addListener(getContext(), mNetworkListener);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        NetworkReturn.removeListener(mNetworkListener);
    }

    private void bindAdd(View tile) {
        ModernRingFrame frame = tile.findViewById(R.id.modern_account_avatar_frame);
        tile.findViewById(R.id.modern_account_add).setVisibility(View.VISIBLE);
        ((TextView) tile.findViewById(R.id.modern_account_name)).setText(R.string.modern_add_account);
        tile.findViewById(R.id.modern_account_handle).setVisibility(View.GONE);
        tile.findViewById(R.id.modern_account_settings).setVisibility(View.GONE);
        frame.setOnClickListener(v -> mListener.onAddAccount());
        frame.setExtraFocusListener((v, hasFocus) -> updateTile(tile));
        OnHoverListener hoverListener = (v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_HOVER_ENTER || action == MotionEvent.ACTION_HOVER_EXIT) {
                post(() -> updateTile(tile));
            }
            return false;
        };
        tile.setOnHoverListener(hoverListener);
        frame.setOnHoverListener(hoverListener);
        updateTile(tile);
    }

    /**
     * Focused or hovered account: primary name color and settings button below.
     */
    private void updateTile(View tile) {
        View frame = tile.findViewById(R.id.modern_account_avatar_frame);
        View settings = tile.findViewById(R.id.modern_account_settings);
        boolean active = frame.hasFocus() || settings.hasFocus()
                || tile.isHovered() || frame.isHovered() || settings.isHovered();

        ((TextView) tile.findViewById(R.id.modern_account_name)).setTextColor(
                active ? ModernColorScheme.textPrimary(getContext()) : ModernColorScheme.textSecondary(getContext()));

        if (settings.getVisibility() != View.GONE) {
            settings.setVisibility(active ? View.VISIBLE : View.INVISIBLE);
        }

        mAccounts.invalidate();
        invalidate();
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);

        // Focus ring of the round tiles, outside of their circular clip, where the scrolled row shows them
        canvas.save();
        canvas.clipRect(mScroll.getLeft(), mScroll.getTop() - mRingExtent, mScroll.getRight(), mScroll.getBottom() + mRingExtent);

        for (int i = 0; i < mAccounts.getChildCount(); i++) {
            ViewGroup tile = (ViewGroup) mAccounts.getChildAt(i);
            ModernRingFrame frame = tile.findViewById(R.id.modern_account_avatar_frame);
            canvas.save();
            canvas.translate(mScroll.getLeft() - mScroll.getScrollX() + mAccounts.getLeft() + tile.getLeft(),
                    mScroll.getTop() + mAccounts.getTop() + tile.getTop());
            frame.drawRing(canvas);
            canvas.restore();
        }

        canvas.restore();
    }
}
