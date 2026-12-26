package com.liskovsoft.smartyoutubetv2.tv.ui.modern.browse;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SettingsCardsPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.SettingsLinksPresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernIcons;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernSearchColumns;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernText;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernTheme;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.dialogs.ModernDialogActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.settingscards.SettingsCardLongPress;
import com.liskovsoft.smartyoutubetv2.tv.ui.settingscards.SettingsPassword;
import com.liskovsoft.smartyoutubetv2.tv.ui.settingscards.SettingsSearchBar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Settings page: title, list of categories on the start side, preview of the focused category on the end side.<br/>
 * Opening a category shows its full SmartTube options in the side panel.<br/>
 * The search bar of the classic Settings under the title (see SettingsSearchBar): Up from the first category.
 */
@SuppressLint("ViewConstructor") // created from code with its presenter, never inflated from a layout
public class ModernSettingsView extends FrameLayout implements ModernSection {
    private final LinearLayout mList;
    private final ImageView mPreviewIcon;
    private final TextView mPreviewTitle;
    private final TextView mPreviewDescription;
    private final View mPreview;
    private final List<SettingsItem> mItems = new ArrayList<>();
    private final int mOffsetTop;
    private final TextView mTitle;
    private int mLastIndex;
    private SettingsSearchBar mSearchBar;

    public ModernSettingsView(Context context, CharSequence title) {
        super(context);
        LayoutInflater.from(context).inflate(R.layout.modern_settings_page, this, true);

        // Content starts below the top bar: compensate the browse content offset
        mOffsetTop = getResources().getDimensionPixelSize(R.dimen.modern_first_shelf_y);
        setTranslationY(-mOffsetTop);

        mTitle = findViewById(R.id.modern_settings_title);
        mTitle.setText(ModernText.sentenceCase(title));
        mList = findViewById(R.id.modern_settings_list);
        mPreview = findViewById(R.id.modern_settings_preview);
        mPreviewIcon = findViewById(R.id.modern_settings_preview_icon);
        mPreviewTitle = findViewById(R.id.modern_settings_preview_title);
        mPreviewDescription = findViewById(R.id.modern_settings_preview_description);
        // The columns and the search bar as on the pages (see ModernDialogPageView)
        ModernSearchColumns.attach(this, mTitle, findViewById(R.id.modern_settings_divider), mPreview);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        // Its listeners are on the window's views
        // A setting found opens as a page, as from its card
        mSearchBar = SettingsSearchBar.attach(this, mTitle, open -> SettingsPassword.run(getContext(), () -> {
            ModernDialogActivity.requestPage();
            open.run();
        }));
    }

    @Override
    protected void onDetachedFromWindow() {
        if (mSearchBar != null) {
            mSearchBar.detach();
            mSearchBar = null;
        }

        super.onDetachedFromWindow();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        // Reach the bottom of the screen despite the translation
        int height = MeasureSpec.getSize(heightMeasureSpec) + mOffsetTop;
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
    }

    public void update(SettingsGroup group) {
        if (group == null || group.getItems() == null) {
            return;
        }

        boolean hadFocus = mList.hasFocus();
        mItems.clear();
        mItems.addAll(group.getItems());
        mList.removeAllViews();

        for (SettingsItem item : mItems) {
            mList.addView(createRow(item));
        }

        // Up from the first category: the search bar
        if (mList.getChildCount() > 0) {
            mList.getChildAt(0).setNextFocusUpId(R.id.settings_search_field);
        }

        if (hadFocus && mList.getChildCount() > 0) {
            focusContent();
        } else if (!mItems.isEmpty()) {
            showPreview(mItems.get(clampIndex(mLastIndex)));
        }
    }

    private View createRow(SettingsItem item) {
        View row = LayoutInflater.from(getContext()).inflate(R.layout.modern_settings_row, mList, false);
        TextView text = row.findViewById(R.id.modern_settings_row_text);
        text.setText(ModernText.sentenceCase(item.title));
        row.setOnClickListener(v -> {
            if (item.onClick != null) {
                // Same protection as the classic settings (see SettingsPassword)
                SettingsPassword.run(getContext(), () -> open(item));
            }
        });
        // The addresses of the category as QR codes, without the settings password: they're public (see SettingsLinksPresenter)
        SettingsCardLongPress.attach(row, () -> {
            if (item.getLinks().isEmpty()) {
                return false;
            }

            open(item, () -> SettingsLinksPresenter.instance(getContext()).show(item));
            return true;
        });
        row.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                mLastIndex = mList.indexOfChild(v);
                showPreview(item);
            }
        });
        row.setOnHoverListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_HOVER_ENTER) {
                mLastIndex = mList.indexOfChild(v);
                showPreview(item);
            }
            return false;
        });
        return row;
    }

    private void open(SettingsItem item) {
        open(item, item.onClick);
    }

    /**
     * @param open what the item opens: its category, its panel, or the panel of its addresses
     */
    private void open(SettingsItem item, Runnable open) {
        // A category opens its cards (SettingsCardsView), their panels as the classic ones: every kind of option works there.
        // The lists inside a panel are titled "<Parent> - <List>", e.g. "About - Changelog", as in the classic grid and from the
        // search (see SettingsGridFragment, SettingsCatalog.open)
        AppDialogPresenter dialogPresenter = AppDialogPresenter.instance(getContext());
        dialogPresenter.enableNestedTitles(true);
        // Where it is, for a page: e.g. "Settings - About"
        String path = SettingsCardsPresenter.getPath(getContext(), Collections.emptyList(), item.title);
        dialogPresenter.setTitlePath(path);
        try {
            // As a page, when it opens a panel (see ModernDialogPageView), where it is even when shown later (e.g. Accounts)
            ModernDialogActivity.requestPage(path);
            open.run();
        } finally {
            dialogPresenter.enableNestedTitles(false);
            dialogPresenter.setTitlePath(null);
        }
    }

    private void showPreview(SettingsItem item) {
        mPreviewTitle.setText(ModernText.sentenceCase(item.title));
        // Emptied for a category without one: its place stays
        mPreviewDescription.setText(item.getDescription());
        int icon = ModernIcons.forSettings(item.imageResId);
        // A category of Electric Eel without a modern icon: its own (white, like the modern ones)
        if (icon == 0) {
            icon = item.imageResId;
        }
        if (icon > 0) {
            mPreviewIcon.setImageResource(icon);
            mPreviewIcon.setVisibility(View.VISIBLE);
        } else {
            mPreviewIcon.setVisibility(View.GONE);
        }
        mPreview.setAlpha(0.6f);
        mPreview.animate().alpha(1f).setDuration(ModernTheme.ANIM_FAST_MS);
    }

    private int clampIndex(int index) {
        return Math.max(0, Math.min(index, mList.getChildCount() - 1));
    }

    @Override
    public View getView() {
        return this;
    }

    @Override
    public void update(VideoGroup group) {
        // NOP
    }

    @Override
    public void clear() {
        mItems.clear();
        mList.removeAllViews();
    }

    @Override
    public boolean isEmpty() {
        return mItems.isEmpty();
    }

    @Override
    public int getPosition() {
        return mLastIndex;
    }

    @Override
    public void setPosition(int index) {
        mLastIndex = index;
        if (index >= 0 && index < mList.getChildCount()) {
            mList.getChildAt(index).requestFocus();
        }
    }

    @Override
    public void selectItem(Video item) {
        // NOP
    }

    @Override
    public boolean focusContent() {
        // Back to the last opened category, like the reference
        return mList.getChildCount() > 0 && mList.getChildAt(clampIndex(mLastIndex)).requestFocus();
    }
}
