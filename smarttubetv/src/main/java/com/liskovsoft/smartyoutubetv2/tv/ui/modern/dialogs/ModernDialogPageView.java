package com.liskovsoft.smartyoutubetv2.tv.ui.modern.dialogs;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.view.OneShotPreDrawListener;
import androidx.core.view.ViewCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.leanback.widget.BaseGridView;
import androidx.leanback.widget.VerticalGridView;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.BusyState;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionCategory;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SettingsCardsPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.AppDialogView;
import com.liskovsoft.smartyoutubetv2.common.utils.QrCodeEncoder;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernRtl;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernSearchColumns;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernText;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernTheme;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.widgets.ModernOptionRow;
import com.liskovsoft.smartyoutubetv2.tv.ui.settingscards.SettingsPassword;
import com.liskovsoft.smartyoutubetv2.tv.ui.settingscards.SettingsSearchBar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

/**
 * Settings rendered as a page: its rows in the end column, beside the search bar of the start one, in their order: switches,
 * buttons, notes, menus, and a row for each list, with its value, that opens the list as a page of its own (see openList). A
 * list's page has its choices there. A page of menus only (rows that open something) has them in the start column, as a screen of
 * the settings' cards (e.g. Settings - Player - General): there's nothing for the end column. Nested dialogs are pushed as new
 * pages.
 */
@SuppressLint("ViewConstructor") // created from code with its presenter, never inflated from a layout
public class ModernDialogPageView extends FrameLayout implements AppDialogView {
    private final Activity mActivity;
    private final CharSequence mRequestedPath;
    private final AppDialogPresenter mPresenter;
    private final List<Page> mPages = new ArrayList<>();
    private static final String TITLE_SEPARATOR = " - ";
    /**
     * Of a greyed out row, as the side panel's (see LeanbackListPreferenceDialogFragment)
     */
    private static final float DISABLED_ALPHA = 0.4f;
    /**
     * No top saved for a page's focused row (see Page#focusedTop)
     */
    private static final int NO_TOP = Integer.MIN_VALUE;
    private final TextView mTitle;
    /**
     * The title's size as laid out: it's made smaller only to fit (see fitTitle)
     */
    private final float mTitleSize;
    /**
     * The start column (a page's menus, see isMenus): under the search bar, as far under it as on a one line title's page
     */
    private final List<View> mStartColumn = new ArrayList<>();
    private final int mStartColumnTop;
    /**
     * The end column (its long text, the divider; its rows, see #fitOptions): beside the search bar, the start column's, from
     * its top
     */
    private final List<View> mEndColumn = new ArrayList<>();
    private final int mEndColumnTop;
    /**
     * A page's rows when they're all menus (see isMenus)
     */
    private final VerticalGridView mMenus;
    private final RowAdapter mMenusAdapter = new RowAdapter(true);
    /**
     * Beside a page's menus: the focused one's title and value, as the focused card's on a settings screen (modern_settings_preview)
     */
    private final View mMenuPreview;
    private final View mMenuPreviewCircle;
    private final TextView mMenuPreviewTitle;
    private final TextView mMenuPreviewDescription;
    /**
     * The page's rows
     */
    private final VerticalGridView mOptions;
    private final View mPreview;
    private final ImageView mPreviewQrCode;
    private final TextView mPreviewCaption;
    private final View mDivider;
    /**
     * A long text's page: its text, scrolled with Up and Down, in place of the rows
     */
    private final ScrollView mText;
    private final TextView mTextContent;
    private final RowAdapter mOptionsAdapter = new RowAdapter(false);
    // Radio lists keep their selection here: the items themselves are never unselected (no callbacks)
    private final Map<OptionCategory, OptionItem> mRadioSelection = new HashMap<>();
    // Reorder lists in their order as moved, and the item picked up to move (see ReorderListPreferenceDialogFragment)
    private final Map<OptionCategory, List<OptionItem>> mReorderItems = new HashMap<>();
    /**
     * Held here: the states of the buttons' work hold it weakly (see BusyState#addListener)
     */
    private final Runnable mOnBusyChange = this::onBusyChange;
    private OptionItem mReorderPicked;
    /**
     * The color scheme tiles: in a row of the list of options (see #isSwatchList)
     */
    private static final int SWATCH_COLUMNS = 5;
    private static final int VIEW_TYPE_ROW = 0;
    private static final int VIEW_TYPE_SWATCH = 1;
    /**
     * The search bar of the settings screens, under the title (see SettingsSearchBar): while the page is on the window
     */
    private SettingsSearchBar mSearchBar;
    private boolean mIsTransparent;
    private boolean mIsOverlay;
    private boolean mIsPaused;
    /**
     * The page's options are color scheme tiles (see #isSwatchList, #fitOptions)
     */
    private boolean mIsSwatchList;
    private boolean mIsSwatchPreviewed;
    /**
     * The tone of the page (light or dark): the one of the scheme previewed while its tile is focused (see #applyTone)
     */
    private boolean mPreviewLight;
    /**
     * The tone of the activity's theme, the one its layouts take their colors in
     */
    private final boolean mThemeLight;
    /**
     * The theme of the other tone, while a tile of a scheme of it is focused (see #toneContext)
     */
    private Context mOtherTone;
    private int mId;

    /**
     * What a page shows, for the same page made again in another theme (see ModernDialogActivity.onThemePickedHere): its pages,
     * focused where they were, and the choices made on it
     */
    public static final class State {
        private final List<Page> mPages;
        private final Map<OptionCategory, OptionItem> mRadioSelection;
        private final Map<OptionCategory, List<OptionItem>> mReorderItems;
        private final boolean mIsTransparent;
        private final boolean mIsOverlay;
        private final int mId;

        private State(ModernDialogPageView page) {
            mPages = new ArrayList<>(page.mPages);
            mRadioSelection = new HashMap<>(page.mRadioSelection);
            mReorderItems = new HashMap<>(page.mReorderItems);
            mIsTransparent = page.mIsTransparent;
            mIsOverlay = page.mIsOverlay;
            mId = page.mId;
        }
    }

    public State saveState() {
        saveFocus();
        return new State(this);
    }

    /**
     * Shows what the same page showed (see saveState), instead of the presenter's dialog
     */
    public void restoreState(State state) {
        mPages.clear();
        mPages.addAll(state.mPages);
        mRadioSelection.clear();
        mRadioSelection.putAll(state.mRadioSelection);
        mReorderItems.clear();
        mReorderItems.putAll(state.mReorderItems);

        mIsTransparent = state.mIsTransparent;
        mIsOverlay = state.mIsOverlay;
        mId = state.mId;
        render();
    }

    public CharSequence getRequestedPath() {
        return mRequestedPath;
    }

    private static final class Page {
        final CharSequence title;
        /**
         * A dialog's categories, a row each (see createRows), or the one list it shows
         */
        final List<OptionCategory> categories;
        /**
         * The one list it shows, its choices as its rows (a list's row opened, or a dialog of a single expandable list), null for
         * a page of categories
         */
        final OptionCategory list;
        /**
         * Opened here from a list's row (see openList), not by the presenter: Back closes it here
         */
        final boolean isOwn;
        /**
         * Where it was opened from (e.g. "Settings - Player - General"), null when it was opened from the page under it
         */
        final CharSequence path;
        /**
         * The row to focus as it's first shown (e.g. a setting found by the search bar, see AppDialogPresenter.setFocusedItem),
         * null for none. Taken once.
         */
        OptionItem focusedItem;
        /**
         * Its row focused as it was left (see saveFocus), -1 for none yet
         */
        int focused = -1;
        /**
         * The top of that row in its column as it was left (see saveFocus), NO_TOP for none: shown again on the same pixels
         */
        int focusedTop = NO_TOP;
        /**
         * Its rows are menus only, in the start column (see isMenus), as last shown
         */
        boolean isMenus;

        Page(CharSequence title, List<OptionCategory> categories, OptionCategory list, boolean isOwn, CharSequence path) {
            this.title = title;
            this.categories = categories;
            this.list = list;
            this.isOwn = isOwn;
            this.path = path;
        }
    }

    private static final class Row {
        CharSequence title;
        CharSequence summary;
        /**
         * Opens something (a list's page, a menu, a QR code): its chevron
         */
        boolean opens;
        /**
         * An icon (e.g. the radio item's check, the chevron), 0 for none. A switch or a checkbox is drawn from the role instead.
         */
        int indicator;
        /**
         * Null if the row isn't a switch, a checkbox or a radio item.
         */
        Boolean checked;
        int role = ModernOptionRow.ROLE_NONE;
        Runnable onClick;
        OptionCategory category;
        /**
         * Its item: the one of a single switch or button, a list's choice. Null for a list's row.
         */
        OptionItem item;
        /**
         * Only a line of text (see OptionItem#isNote): it can't be focused or chosen
         */
        boolean note;
        /**
         * A color scheme shown as a tile of its colors (OptionItem#getSwatchId), -1: a row
         */
        int swatchId = -1;
        /**
         * A heading of the rows under it (see OptionItem#isLabel): a note, in bold
         */
        boolean label;
        /**
         * A line between two groups of rows (see OptionItem#isSeparator): a note without text
         */
        boolean separator;
        /**
         * Greyed out, can't be chosen (see OptionItem#isEnabled, OptionItem#getDisabledBy), as in the side panel
         */
        boolean disabled;
        /**
         * Of the item of a reorder list picked up: moves it a row up (-1) or down (1). Null for the others.
         */
        IntConsumer onMove;
        /**
         * Inline pointer reorder action (always available on reorderable rows, even before picking up with OK).
         */
        IntConsumer onReorderStep;
        /**
         * A button's work running (see OptionItem#getBusyState, e.g. Check for updates), or a radio choice tentative while it runs
         * (e.g. "Subtitles disabled" while subtitles are looked for): a spinner in the place of its icon, or of its check
         */
        boolean busy;
    }

    /**
     * @param requestedPath where it was opened from (see ModernDialogActivity.requestPage), for a first dialog shown without one
     */
    public ModernDialogPageView(Activity activity, CharSequence requestedPath) {
        super(activity);
        mActivity = activity;
        mRequestedPath = requestedPath;
        mPresenter = AppDialogPresenter.instance(activity);
        mThemeLight = ModernColorScheme.isLight(activity);
        mPreviewLight = mThemeLight;
        applyPageBackground();
        LayoutInflater.from(activity).inflate(R.layout.modern_dialog_page, this, true);

        mTitle = findViewById(R.id.modern_dialog_page_title);
        mMenus = findViewById(R.id.modern_dialog_page_menus);
        mMenuPreview = findViewById(R.id.modern_settings_preview);
        mMenuPreviewCircle = findViewById(R.id.modern_settings_preview_circle);
        mMenuPreviewTitle = findViewById(R.id.modern_settings_preview_title);
        mMenuPreviewDescription = findViewById(R.id.modern_settings_preview_description);
        mOptions = findViewById(R.id.modern_dialog_page_options);
        mDivider = findViewById(R.id.modern_dialog_page_divider);
        mPreview = findViewById(R.id.modern_dialog_page_preview);
        mPreviewQrCode = findViewById(R.id.modern_dialog_page_preview_qr_code);
        mPreviewCaption = findViewById(R.id.modern_dialog_page_preview_caption);
        mText = findViewById(R.id.modern_dialog_page_text);
        mTextContent = findViewById(R.id.modern_dialog_page_text_content);
        mTitleSize = mTitle.getTextSize();
        // A line made smaller (see fitTitle) keeps the height of a line at its size, its text at the bottom: the search bar under
        // it stays on the same pixels on every page
        mTitle.setMinHeight(ModernSearchColumns.lineHeight(mTitle));
        mTitle.setGravity(Gravity.BOTTOM | Gravity.START);
        // Its height as laid out: the content follows it after this layout
        mTitle.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (bottom - top != oldBottom - oldTop) {
                post(this::followTitle);
            }
        });
        // Where the search bar starts: under the title, as far as the bar is (see SettingsSearchBar.alignWithTitle)
        mStartColumnTop = getResources().getDimensionPixelSize(R.dimen.modern_settings_list_top_under_search);
        mStartColumn.add(mMenus);
        mEndColumnTop = ModernSearchColumns.endColumnTop(mTitle);
        mEndColumn.add(findViewById(R.id.modern_dialog_page_divider));
        mEndColumn.add(mText);

        // The search bar as on every settings screen: in the start column, as wide as its own while it's in use, over the end one
        new ModernSearchColumns(this, Arrays.asList(findViewById(R.id.modern_dialog_page_divider), mOptions, mPreview, mText,
                mMenuPreview));
        // Up from its top: the search bar, as from a first row. Left and Right go nowhere, as from a row.
        mText.setOnKeyListener((v, keyCode, event) -> {
            if (keyCode == KeyEvent.KEYCODE_DPAD_UP && !mText.canScrollVertically(-1)) {
                return mSearchBar != null && mSearchBar.onGridKey(event, true);
            }
            return keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT;
        });
        followTitle();

        setupGrid(mMenus, mMenusAdapter);
        // As a settings screen's cards: they overlap by their own gap (modern_settings_row_gap)
        mMenus.setVerticalSpacing(0);
        setupGrid(mOptions, mOptionsAdapter);
    }

    /**
     * Down from the search bar: to the rows, beside it
     */
    @Override
    public View focusSearch(View focused, int direction) {
        if (direction == FOCUS_DOWN && focused != null && isInSearchBar(focused)) {
            if (mText.getVisibility() == View.VISIBLE) {
                return mText;
            }

            if (hasFocusable(adapter())) {
                return grid();
            }
        }

        return super.focusSearch(focused, direction);
    }

    private boolean isInSearchBar(View view) {
        for (View current = view; current != null && current != this; current = current.getParent() instanceof View ?
                (View) current.getParent() : null) {
            if (current.getId() == R.id.settings_search_field || current.getId() == R.id.settings_search_history_button) {
                return true;
            }
        }

        return false;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        // Its listeners are on the window's views
        mSearchBar = SettingsSearchBar.attach(this, mTitle, open -> SettingsPassword.run(mActivity, () -> {
            int pages = mPages.size();
            String section = SettingsCardsPresenter.instance(mActivity).getPath();
            open.run();

            // A section of cards opened on the settings screen under the page: that screen shows. Not when nothing opened (e.g.
            // the setting is gone, the bar tells it).
            if (mPages.size() == pages && !TextUtils.equals(section, SettingsCardsPresenter.instance(mActivity).getPath())) {
                finish();
            }
        }));
        // In the page's tone, as its title: the bar takes the one of the scheme in use as it's attached
        mSearchBar.applyTone(toneContext(mPreviewLight), mPreviewLight);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        // Its width is known now: fitted after this layout. Not over a focused tile's name (see previewSwatch), e.g. on a page made
        // again in the theme picked on it, whose size comes after its tile is focused: fitted as the preview ends
        post(() -> {
            if (!mIsSwatchPreviewed) {
                fitTitle();
            }
        });
    }

    /**
     * The title in one line, its text smaller until it fits. Two lines only when one would be too small (e.g. the deepest pages
     * in Armenian), broken between its sections (" - "), never inside one; never cut. The search bar follows its last line (see
     * SettingsSearchBar), and the content follows the bar.
     */
    private void fitTitle() {
        MarginLayoutParams params = (MarginLayoutParams) mTitle.getLayoutParams();
        int width = getWidth() - params.getMarginStart() - params.getMarginEnd();
        List<CharSequence> sections = titleSections();

        if (width <= 0 || sections.isEmpty()) {
            return;
        }

        // In one line: a pixel smaller at a time until it fits, to two thirds of its size at the least
        float size = mTitleSize;
        List<CharSequence> lines = titleLines(sections, size, width);

        while ((lines == null || lines.size() > 1) && size > mTitleSize * 2 / 3) {
            size--;
            lines = titleLines(sections, size, width);
        }

        // Too long for one even then (e.g. the deepest pages in Armenian): two lines broken between sections, smaller from there
        // until they fit, to half its size at the least
        while (lines == null && size > mTitleSize / 2) {
            size--;
            lines = titleLines(sections, size, width);
        }

        // Even then too long: as it wraps, in more lines
        CharSequence text = lines != null ? TextUtils.join("\n", lines) : TextUtils.join(TITLE_SEPARATOR, sections);

        if (!TextUtils.equals(mTitle.getText(), text)) {
            mTitle.setText(text);
        }

        if (mTitle.getTextSize() != size) {
            mTitle.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
        }

    }

    /**
     * The title as laid out taller than a line (two lines): the content goes down as much as the search bar does
     */
    private void followTitle() {
        setTop(mStartColumn, mStartColumnTop + titleExtra());
        setTop(mEndColumn, mEndColumnTop + titleExtra());
        fitOptions();
    }

    private int titleExtra() {
        return Math.max(0, mTitle.getHeight() - mTitle.getMinHeight());
    }

    /**
     * The rows in the end column, from its top, as wide as the rows of a settings screen. The color scheme tiles (see
     * isSwatchList) cover all of the end column instead, to the title's margin at its end (as a QR code's page): in a grid
     * larger than them by some room on each side (out of sight, they're where the rows would be), for the focused one, larger,
     * and the check of the one picked, out of its corner (see SwatchHolder). The grid's edges cut what's out of it.
     */
    private void fitOptions() {
        int room = mIsSwatchList ? getResources().getDimensionPixelSize(R.dimen.modern_swatch_room) : 0;
        int width = mIsSwatchList ? ViewGroup.LayoutParams.MATCH_PARENT : getResources().getDimensionPixelSize(R.dimen.modern_dialog_page_options_width);
        int start = getResources().getDimensionPixelSize(R.dimen.modern_dialog_page_details_x) - room;
        int end = mIsSwatchList ? getResources().getDimensionPixelSize(R.dimen.modern_settings_title_x) - room : 0;
        int top = mEndColumnTop + titleExtra() - room;
        MarginLayoutParams params = (MarginLayoutParams) mOptions.getLayoutParams();

        if (params.width != width || params.getMarginStart() != start || params.getMarginEnd() != end || params.topMargin != top) {
            params.width = width;
            params.setMarginStart(start);
            params.setMarginEnd(end);
            params.topMargin = top;
            mOptions.setLayoutParams(params);
        }

        mOptions.setPaddingRelative(room, room, room, mOptions.getPaddingBottom());
        // The check stands out of its tile: not cut at the tile's edges (rows draw in theirs)
        mOptions.setClipChildren(!mIsSwatchList);
    }

    private static void setTop(List<View> views, int top) {
        for (View view : views) {
            MarginLayoutParams params = (MarginLayoutParams) view.getLayoutParams();

            if (params.topMargin != top) {
                params.topMargin = top;
                view.setLayoutParams(params);
            }
        }
    }

    /**
     * @return the lines of the title at this size, a section never cut between two (the line before ends with the separator),
     * null when they aren't two at most
     */
    private List<CharSequence> titleLines(List<CharSequence> sections, float size, int width) {
        List<CharSequence> lines = new ArrayList<>();
        String line = null;

        for (CharSequence section : sections) {
            if (line == null) {
                line = section.toString();
                continue;
            }

            String joined = line + TITLE_SEPARATOR + section;

            if (titleLayout(joined, size, width).getLineCount() == 1) {
                line = joined;
            } else {
                lines.add(line + TITLE_SEPARATOR.substring(0, TITLE_SEPARATOR.length() - 1));
                line = section.toString();
            }
        }

        lines.add(line);

        // Each one on one line, as the title lays them out
        return lines.size() <= 2 && titleLayout(TextUtils.join("\n", lines), size, width).getLineCount() == lines.size() ?
                lines : null;
    }

    /**
     * As the title lays out its text: same breaks, same padding
     */
    private StaticLayout titleLayout(CharSequence text, float size, int width) {
        TextPaint paint = new TextPaint(mTitle.getPaint());
        paint.setTextSize(size);

        return StaticLayout.Builder.obtain(text, 0, text.length(), paint, width)
                .setBreakStrategy(mTitle.getBreakStrategy())
                .setHyphenationFrequency(mTitle.getHyphenationFrequency())
                .setLineSpacing(mTitle.getLineSpacingExtra(), mTitle.getLineSpacingMultiplier())
                .setIncludePad(mTitle.getIncludeFontPadding())
                .build();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (mSearchBar != null) {
            mSearchBar.detach();
            mSearchBar = null;
        }

        super.onDetachedFromWindow();
    }

    /**
     * Up from the first row of a list: to the search bar
     *
     * @return taken
     */
    private boolean toSearchBar(KeyEvent event, RowAdapter adapter, int position) {
        return mSearchBar != null && position == focusable(adapter, 0) && mSearchBar.onGridKey(event, true);
    }

    private static void setupGrid(VerticalGridView grid, RowAdapter adapter) {
        grid.setAdapter(adapter);
        grid.setItemAnimator(null);
        grid.setWindowAlignment(BaseGridView.WINDOW_ALIGN_BOTH_EDGE);
        grid.setWindowAlignmentOffsetPercent(35);
        // Scrolled only for a row out of sight: every page opens with its first row at the top when its focused one is in sight
        // (e.g. 80% of Screen dimming amount), not with it cut off to bring the focused one to a third of the height
        grid.setFocusScrollStrategy(BaseGridView.FOCUS_SCROLL_ITEM);
        grid.setVerticalSpacing(grid.getResources().getDimensionPixelSize(R.dimen.modern_dialog_page_row_gap));
    }

    // AppDialogView

    @Override
    public void show(List<OptionCategory> categories, CharSequence title, boolean isExpandable, boolean isTransparent, boolean isOverlay, int id) {
        mIsTransparent = isTransparent;
        mIsOverlay = isOverlay;
        mId = id;

        if (categories == null) {
            categories = Collections.emptyList();
        }

        boolean flat = isExpandable && categories.size() == 1;

        // Same as the side panel: an expandable single button runs at once
        if (flat && categories.get(0).type == OptionCategory.TYPE_SINGLE_BUTTON) {
            if (categories.get(0).options != null && !categories.get(0).options.isEmpty()) {
                categories.get(0).options.get(0).onSelect(true);
            }
            if (mPages.isEmpty()) {
                finish();
            }
            return;
        }

        CharSequence path = mPresenter.getTitlePath();

        // Shown later than its opener set where it is (e.g. Accounts, once the accounts are loaded): where the page was asked from
        if (path == null && mPages.isEmpty()) {
            path = mRequestedPath;
        }

        saveFocus();
        // The page it replaces, and the lists opened on it (see openList): opened again on the new one, focused where they were
        Page replaced = null;
        List<Page> reopened = new ArrayList<>();

        // As the side panel: a list built again (e.g. after a change in it) takes the place of the pages shown, Back's included,
        // where they were opened from too
        if (!flat && mPresenter.isReplaceEnabled() && !mPages.isEmpty()) {
            if (path == null) {
                path = mPages.get(0).path;
            }

            int i = mPages.size() - 1;

            for (; i >= 0 && mPages.get(i).isOwn; i--) {
                reopened.add(0, mPages.get(i));
            }

            replaced = i >= 0 ? mPages.get(i) : null;
            mPages.clear();
        }

        CharSequence pageTitle = flat && categories.get(0).title != null ? categories.get(0).title : title;
        // A single list, or a single QR code (e.g. About's Donation): its choices, or its code, are the page's
        OptionCategory list = (flat && opensPage(categories.get(0)))
                || (categories.size() == 1 && categories.get(0).type == OptionCategory.TYPE_QR_CODE) ? categories.get(0) : null;
        Page page = new Page(pageTitle, categories, list, false, path);

        if (replaced != null) {
            page.focused = replaced.focused;
            page.focusedTop = replaced.focusedTop;
        }

        mPages.add(page);

        if (!reopen(page, reopened)) {
            focus(page, mPresenter.getFocusedItem());
        }

        render();
    }

    /**
     * The lists opened on the page replaced, opened again on the new one: the ones of the same title, with their rows focused
     *
     * @return any opened
     */
    private boolean reopen(Page page, List<Page> reopened) {
        Page under = page;

        for (Page old : reopened) {
            OptionCategory list = findList(under, old.list);

            if (list == null) {
                break;
            }

            Page listPage = listPage(list);
            listPage.focused = old.focused;
            listPage.focusedTop = old.focusedTop;
            mPages.add(listPage);
            under = listPage;
        }

        return under != page;
    }

    private static OptionCategory findList(Page page, OptionCategory old) {
        if (old == null || page.list != null) {
            return null;
        }

        for (OptionCategory category : page.categories) {
            if (category.type == old.type && opensPage(category)
                    && TextUtils.equals(String.valueOf(categoryTitle(category)), String.valueOf(categoryTitle(old)))) {
                return category;
            }
        }

        return null;
    }

    /**
     * The row asked for focused as the page shows: a choice of one of its lists on that list's page, opened over it
     */
    private void focus(Page page, OptionItem item) {
        if (item == null) {
            return;
        }

        if (page.list == null) {
            int row = 0;

            for (OptionCategory category : page.categories) {
                if (category.options == null) {
                    // No row (see createRows)
                    continue;
                }

                if (opensPage(category) && category.options.contains(item)) {
                    // Back goes to the list's row
                    if (page.focused != row) {
                        page.focused = row;
                        page.focusedTop = NO_TOP;
                    }

                    Page listPage = listPage(category);
                    listPage.focusedItem = item;
                    mPages.add(listPage);
                    return;
                }

                row++;
            }
        }

        page.focusedItem = item;
    }

    /**
     * A list's own page, over the page of its row: its title is the list's (e.g. "Settings - System - Network - DNS - DNS server")
     */
    private void openList(OptionCategory list) {
        saveFocus();
        mPages.add(listPage(list));
        render();
    }

    private static Page listPage(OptionCategory list) {
        return new Page(categoryTitle(list), Collections.singletonList(list), list, true, null);
    }

    /**
     * A list or a QR code: shown on a page of its own, from its row
     */
    private static boolean opensPage(OptionCategory category) {
        return hasOptionsList(category) || category.type == OptionCategory.TYPE_QR_CODE;
    }

    /**
     * Where the page shown is focused: shown again the same (see openList, Back)
     */
    private void saveFocus() {
        Page page = top();

        if (page == null) {
            return;
        }

        page.focused = grid().getSelectedPosition();
        RecyclerView.ViewHolder holder = grid().findViewHolderForAdapterPosition(page.focused);
        page.focusedTop = holder != null ? holder.itemView.getTop() : NO_TOP;
    }

    /**
     * The column of the page shown: the start one for menus only (see isMenus)
     */
    private VerticalGridView grid() {
        Page page = top();
        return page != null && page.isMenus ? mMenus : mOptions;
    }

    private RowAdapter adapter() {
        Page page = top();
        return page != null && page.isMenus ? mMenusAdapter : mOptionsAdapter;
    }

    /**
     * Rows that all open something (menus, lists, QR codes), nothing else to choose there: in the start column, as the cards of a
     * section's screen (e.g. Settings - Player - General)
     */
    private static boolean isMenus(List<Row> rows) {
        boolean hasMenu = false;

        for (Row row : rows) {
            if (row.note) {
                continue;
            }

            if (!row.opens) {
                return false;
            }

            hasMenu = true;
        }

        return hasMenu;
    }

    @Override
    public void finish() {
        mActivity.finish();
    }

    /**
     * The presenter's dialog shown closes, with the lists opened on it here
     */
    @Override
    public void goBack() {
        endSwatchPreview();
        while (!mPages.isEmpty() && top().isOwn) {
            mPages.remove(mPages.size() - 1);
        }

        if (mPages.size() > 1) {
            mPages.remove(mPages.size() - 1);
            render();
        } else {
            finish();
        }
    }

    @Override
    public void clearBackstack() {
        // The presenter's dialog shown and the lists opened on it stay
        int last = mPages.size() - 1;

        while (last > 0 && mPages.get(last).isOwn) {
            last--;
        }

        for (int i = 0; i < last; i++) {
            mPages.remove(0);
        }
    }

    /**
     * A presenter's dialog under the one shown (the lists opened here are closed here, see onBackKey)
     */
    @Override
    public boolean canGoBack() {
        int dialogs = 0;

        for (Page page : mPages) {
            if (!page.isOwn) {
                dialogs++;
            }
        }

        return dialogs > 1;
    }

    @Override
    public boolean isShown() {
        return ViewCompat.isAttachedToWindow(this) && getVisibility() == View.VISIBLE;
    }

    @Override
    public boolean isTransparent() {
        return mIsTransparent;
    }

    @Override
    public boolean isOverlay() {
        return mIsOverlay;
    }

    @Override
    public boolean isPaused() {
        return mIsPaused;
    }

    @Override
    public boolean isPage() {
        return true;
    }

    @Override
    public int getViewId() {
        return mId;
    }

    /**
     * The items' states changed under the rows (see AppDialogPresenter.onSettingsSynced): the rows of the page shown take them,
     * in place. The pages under it take them when they're shown again.
     */
    @Override
    public void refreshStates() {
        // The radio choices made here: the items have the newer states now (see radioSelected)
        mRadioSelection.clear();
        refresh();
    }

    public void setPaused(boolean paused) {
        mIsPaused = paused;
    }

    /**
     * Back from a list's page opened here (see openList) returns to the page of its row. The presenter's dialogs are left to it.
     * @return true if consumed
     */
    public boolean onBackKey(KeyEvent event) {
        Page page = top();

        if (page == null || !page.isOwn) {
            return false;
        }

        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            endSwatchPreview();
            mPages.remove(mPages.size() - 1);
            render();
        }

        return true;
    }

    @Override
    public boolean isListShown(OptionCategory category) {
        Page page = top();

        return page != null && page.list == category;
    }

    // Rendering

    private Page top() {
        return mPages.isEmpty() ? null : mPages.get(mPages.size() - 1);
    }

    private void render() {
        Page page = top();

        if (page == null) {
            return;
        }

        mTitle.setText(TextUtils.join(TITLE_SEPARATOR, titleSections()));
        fitTitle();
        List<Row> rows = createRows(page);
        page.isMenus = isMenus(rows);
        mMenusAdapter.setRows(page.isMenus ? rows : Collections.emptyList());
        mMenuPreview.setVisibility(page.isMenus ? View.VISIBLE : View.GONE);
        boolean swatchList = !page.isMenus && page.list != null && isSwatchList(page.list);
        mIsSwatchList = swatchList;
        fitOptions();
        mOptions.setNumColumns(swatchList ? SWATCH_COLUMNS : 1);
        mOptions.setHorizontalSpacing(swatchList ? getResources().getDimensionPixelSize(R.dimen.modern_swatch_gap) : 0);
        mOptions.setVerticalSpacing(getResources().getDimensionPixelSize(swatchList ? R.dimen.modern_swatch_gap : R.dimen.modern_dialog_page_row_gap));
        if (!swatchList) {
            endSwatchPreview();
        }
        mOptionsAdapter.setRows(page.isMenus ? Collections.emptyList() : rows);
        showQrCode(page);

        if (showText(page)) {
            return;
        }

        // The row asked for, else the one focused as it was left, else the first (its choice on a list's page)
        int found = page.focusedItem != null ? findRow(rows, page.focusedItem) : -1;
        page.focusedItem = null;
        int position;

        if (found >= 0) {
            position = found;
        } else if (page.focused >= 0) {
            position = page.focused;
        } else {
            position = page.list != null && page.list.options != null ? Math.max(0, findRow(rows, firstSelectedItem(page.list))) : 0;
        }

        // None (e.g. a QR code's page): the history button, not the field, whose focus widens the bar over the code (see ModernSearchColumns)
        VerticalGridView grid = grid();
        RowAdapter adapter = adapter();

        if (!hasFocusable(adapter)) {
            findViewById(R.id.settings_search_history_button).requestFocus();
            return;
        }

        int selected = focusable(adapter, clamp(position, adapter));
        // The row as it was left (not one asked for): on the same pixels, the column scrolled as it was (see restoreTop)
        int top = found < 0 && selected == page.focused ? page.focusedTop : NO_TOP;
        // A grid laid out anew (e.g. the page made again in a theme picked on it) starts from its top: a row out of sight from
        // there (e.g. a light scheme's tile) is never laid out, nor focused (FOCUS_SCROLL_ITEM, see setupGrid). Laid out from the
        // row then, aligned, and put where it was before the frame is drawn (see restoreTop).
        if (top != NO_TOP) {
            grid.setFocusScrollStrategy(BaseGridView.FOCUS_SCROLL_ALIGNED);
        }
        // The row itself focused, once it's laid out: the focus given to the grid goes to its first row in sight instead, not to
        // the one selected (FOCUS_SCROLL_ITEM, see setupGrid), e.g. Customize theme when Theme opens again after it
        grid.setSelectedPosition(selected, holder -> holder.itemView.requestFocus());

        // Its row may take the focus before it's bound: the preview of a page of menus is filled now
        if (page.isMenus) {
            showMenuPreview(adapter.getRow(selected));
        }
        // Its rows are laid out before the next frame (none yet on a page shown as the activity starts): focused then
        OneShotPreDrawListener.add(grid, () -> {
            // Laid out: only scrolled for a row out of sight from now on, as every page
            grid.setFocusScrollStrategy(BaseGridView.FOCUS_SCROLL_ITEM);

            if (top() != page) {
                return;
            }

            restoreTop(grid, selected, top);

            if (!grid.hasFocus()) {
                grid.requestFocus();
            }
        });
    }

    /**
     * Scrolls the column so its row is where it was (see saveFocus): a page shown again (Back, a theme picked on it, its dialog
     * built again) isn't shown from where its column happens to be, e.g. from the top. The selection alone would only bring the
     * row into sight (FOCUS_SCROLL_ITEM, see setupGrid), which keeps the scroll from now on.
     */
    private static void restoreTop(VerticalGridView grid, int position, int top) {
        if (top == NO_TOP) {
            return;
        }

        RecyclerView.ViewHolder holder = grid.findViewHolderForAdapterPosition(position);

        if (holder != null && holder.itemView.getTop() != top) {
            grid.scrollBy(0, holder.itemView.getTop() - top);
        }
    }

    private static int clamp(int position, RowAdapter adapter) {
        return Math.max(0, Math.min(position, adapter.getItemCount() - 1));
    }

    private static int findRow(List<Row> rows, OptionItem item) {
        if (item == null) {
            return -1;
        }

        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).item == item) {
                return i;
            }
        }

        return -1;
    }

    /**
     * The whole way to the page, e.g. "Settings - Player - General - Misc options": where the first page was opened from, then
     * the title of each page
     */
    private List<CharSequence> titleSections() {
        // From the last page opened from elsewhere (e.g. a setting found by the search bar): the ones under it aren't on its way
        int first = 0;

        for (int i = mPages.size() - 1; i >= 0; i--) {
            if (!TextUtils.isEmpty(mPages.get(i).path)) {
                first = i;
                break;
            }
        }

        List<CharSequence> titles = new ArrayList<>();

        if (first < mPages.size() && !TextUtils.isEmpty(mPages.get(first).path)) {
            // E.g. "Settings - Player - General" (see SettingsCardsPresenter.getPath): a section each
            titles.addAll(Arrays.asList(mPages.get(first).path.toString().split(TITLE_SEPARATOR)));
        }

        for (int i = first; i < mPages.size(); i++) {
            // Without the spaces around it: an icon's place (e.g. the account's avatar) is a space whose image the text drops
            String title = mPages.get(i).title != null ? ModernText.sentenceCase(mPages.get(i).title.toString().trim()) : null;

            if (TextUtils.isEmpty(title)) {
                continue;
            }

            String last = titles.isEmpty() ? null : ModernText.sentenceCase(titles.get(titles.size() - 1));

            if (last != null && title.equalsIgnoreCase(last)) {
                // Not twice: a panel titled as its card (e.g. Misc options)
                continue;
            }

            if (last != null && (startsWithIgnoreCase(title, last + TITLE_SEPARATOR) || startsWithIgnoreCase(title, last + " ("))) {
                // Titled as the row it's opened from, and more (e.g. "Android channels - <account>", "Country (Default - ...)"):
                // in its place. Not a row of its own named after it (e.g. Screen dimming amount, in Screen dimming).
                titles.set(titles.size() - 1, title);
            } else {
                titles.add(title);
            }
        }

        return titles;
    }

    private static boolean startsWithIgnoreCase(String text, String prefix) {
        return text.regionMatches(true, 0, prefix, 0, prefix.length());
    }

    /**
     * The page's rows, in their order. A list's page: its choices. A page of categories: a row each, a list's with its value,
     * opening the list's own page.
     */
    private List<Row> createRows(Page page) {
        // A long text: its text, not rows (see showText)
        if (page.list != null && page.list.type == OptionCategory.TYPE_LONG_TEXT) {
            return new ArrayList<>();
        }

        if (page.list != null) {
            return createOptionRows(page.list, this::refresh);
        }

        List<Row> rows = new ArrayList<>();

        for (OptionCategory category : page.categories) {
            if (category.options == null) {
                continue;
            }

            Row row = new Row();
            row.category = category;
            row.title = categoryTitle(category);

            if (opensPage(category)) {
                row.summary = summary(category);
                row.opens = true;
                row.indicator = R.drawable.modern_ic_chevron_right;
                row.onClick = () -> openList(category);
                row.disabled = category.isLocked();
            } else if (category.type == OptionCategory.TYPE_SINGLE_SWITCH && !category.options.isEmpty()) {
                OptionItem item = category.options.get(0);
                row.item = item;
                row.summary = item.getDescription();
                row.disabled = isDisabled(item);
                row.checked = item.isSelected();
                row.role = ModernOptionRow.ROLE_SWITCH;
                row.onClick = () -> {
                    item.onSelect(!item.isSelected());
                    onOptionsChanged(this::refresh);
                };
            } else if (category.type == OptionCategory.TYPE_SINGLE_BUTTON && !category.options.isEmpty()) {
                OptionItem item = category.options.get(0);
                row.item = item;
                row.summary = item.getDescription();
                row.note = item.isNote();
                row.disabled = isDisabled(item);
                // Opens a menu (e.g. Order of the Home rows)
                row.opens = item.isMenu();
                row.indicator = item.isMenu() ? R.drawable.modern_ic_chevron_right : 0;
                row.onClick = item.isNote() ? null : () -> item.onSelect(true);
                // Its work running (e.g. Check for updates): the page is told when it starts and ends
                BusyState busyState = item.getBusyState();

                if (busyState != null) {
                    busyState.addListener(mOnBusyChange);
                    row.busy = busyState.isBusy();
                }
            }

            rows.add(row);
        }

        return rows;
    }

    private List<Row> createOptionRows(OptionCategory category, Runnable onChanged) {
        List<Row> rows = new ArrayList<>();

        if (category.options == null) {
            return rows;
        }

        if (category.type == OptionCategory.TYPE_LONG_TEXT) {
            for (OptionItem item : category.options) {
                Row row = new Row();
                row.item = item;
                row.title = item.getTitle();
                rows.add(row);
            }
            return rows;
        }

        List<OptionItem> items = category.type == OptionCategory.TYPE_REORDER_LIST ? reorderItems(category) : category.options;

        for (OptionItem item : items) {
            Row row = new Row();
            row.item = item;
            row.title = item.getTitle();
            row.summary = item.getDescription();

            if (item.isNote()) {
                row.note = true;
                rows.add(row);
                continue;
            }

            if (item.isSeparator()) {
                row.title = null;
                row.summary = null;
                row.note = true;
                row.separator = true;
                rows.add(row);
                continue;
            }

            if (item.isLabel()) {
                row.summary = null;
                row.note = true;
                row.label = true;
                rows.add(row);
                continue;
            }

            row.disabled = isDisabled(item);

            // Opens a menu of its own: never checked (see DependentListPreference.setMenu)
            if (item.isMenu()) {
                row.opens = true;
                row.indicator = R.drawable.modern_ic_chevron_right;
                row.onClick = () -> item.onSelect(false);
                rows.add(row);
                continue;
            }

            switch (category.type) {
                case OptionCategory.TYPE_RADIO_LIST:
                    row.indicator = item == radioSelected(category) ? R.drawable.modern_ic_check : 0;
                    row.checked = item == radioSelected(category);
                    row.role = ModernOptionRow.ROLE_RADIO;
                    row.swatchId = item.getSwatchId();
                    // Tentative while it runs (e.g. "Subtitles disabled" while subtitles are looked for): the spinner in the place
                    // of its check
                    BusyState radioBusy = item.getBusyState();

                    if (radioBusy != null) {
                        radioBusy.addListener(mOnBusyChange);
                        row.busy = radioBusy.isBusy();
                    }
                    row.onClick = () -> {
                        mRadioSelection.put(category, item);
                        item.onSelect(true);
                        onOptionsChanged(onChanged);
                    };
                    break;
                case OptionCategory.TYPE_CHECKBOX_LIST:
                    if (item.getRadio() != null) {
                        // One of a group in the list: checked, it unchecks the others (see toggle)
                        row.role = ModernOptionRow.ROLE_RADIO;
                        row.indicator = item.isSelected() ? R.drawable.modern_ic_check : 0;
                    } else {
                        // An item that's a setting of its own is a switch (see OptionItem.setToggle)
                        row.role = item.isToggle() ? ModernOptionRow.ROLE_SWITCH : ModernOptionRow.ROLE_CHECKBOX;
                    }
                    row.checked = item.isSelected();
                    row.onClick = () -> {
                        toggle(item, category.options);
                        onOptionsChanged(onChanged);
                    };
                    break;
                case OptionCategory.TYPE_REORDER_LIST:
                    // Picked up with OK, moved with Up and Down, put down with OK (plus inline Up/Down buttons for pointer)
                    boolean isPicked = item == mReorderPicked;
                    row.indicator = isPicked ? R.drawable.dialog_list_preference_item_reorder_move
                            : R.drawable.dialog_list_preference_item_reorder_handle;
                    row.onClick = () -> {
                        mReorderPicked = isPicked ? null : item;
                        onOptionsChanged(onChanged);
                    };
                    row.onMove = isPicked ? step -> moveReordered(category, item, step, onChanged) : null;
                    row.onReorderStep = step -> moveReordered(category, item, step, onChanged);
                    break;
                default: // strings, buttons
                    row.onClick = () -> {
                        toggle(item, category.options);
                        onOptionsChanged(onChanged);
                    };
                    break;
            }

            rows.add(row);
        }

        return rows;
    }

    /**
     * Same rules as the side panel checkbox lists: required items warning, radio groups.
     */
    private void toggle(OptionItem item, List<OptionItem> options) {
        boolean selected = !item.isSelected();

        if (selected) {
            OptionItem[] requiredItems = item.getRequired();

            if (requiredItems != null) {
                for (OptionItem requiredItem : requiredItems) {
                    if (!requiredItem.isSelected()) {
                        MessageHelpers.showMessage(getContext(), getContext().getString(R.string.require_checked, requiredItem.getTitle()));
                    }
                }
            }

            OptionItem[] radioItems = item.getRadio();

            if (radioItems != null) {
                for (OptionItem radioItem : radioItems) {
                    radioItem.onSelect(false);
                }
            }
        }

        item.onSelect(selected);

        // An "All" row checks or unchecks its rows with it, and it's checked while they all are (see OptionItem.setSelectAll)
        if (item.getSelectAll() != null) {
            for (OptionItem other : item.getSelectAll()) {
                if (other.isSelected() != selected) {
                    other.onSelect(selected);
                }
            }
        } else if (options != null) {
            for (OptionItem all : options) {
                OptionItem[] allItems = all.getSelectAll();

                if (allItems == null || !Arrays.asList(allItems).contains(item)) {
                    continue;
                }

                boolean isAllSelected = true;

                for (OptionItem other : allItems) {
                    isAllSelected &= other.isSelected();
                }

                if (all.isSelected() != isAllSelected) {
                    all.onSelect(isAllSelected);
                }
            }
        }
    }

    /**
     * Greyed out as in the side panel: not enabled, or its master checked (see DependentListPreference.isDisabled)
     */
    private static boolean isDisabled(OptionItem item) {
        return !item.isEnabled() || (item.getDisabledBy() != null && item.getDisabledBy().isSelected());
    }

    /**
     * The items of a reorder list in their order as moved here
     */
    private List<OptionItem> reorderItems(OptionCategory category) {
        List<OptionItem> items = mReorderItems.get(category);

        if (items == null) {
            items = new ArrayList<>(category.options);
            mReorderItems.put(category, items);
        }

        return items;
    }

    /**
     * The item picked up a row up or down: the list is told of its new order at once, as the side panel's
     * (see ReorderListPreferenceDialogFragment), and the focus goes with it
     */
    private void moveReordered(OptionCategory category, OptionItem item, int step, Runnable onChanged) {
        List<OptionItem> items = reorderItems(category);
        int from = items.indexOf(item);
        int to = from + step;

        if (from < 0 || to < 0 || to >= items.size()) {
            return;
        }

        Collections.swap(items, from, to);

        if (category.onReorder != null) {
            category.onReorder.onReorder(new ArrayList<>(items));
        }

        onOptionsChanged(onChanged);
        grid().setSelectedPosition(to);
    }

    private void onOptionsChanged(Runnable onChanged) {
        // A callback may have pushed or popped a page
        if (!ViewCompat.isAttachedToWindow(this)) {
            return;
        }

        onChanged.run();
    }

    /**
     * The work of a button shown started or ended (see Row.busy): its row shows it, in place
     */
    private void onBusyChange() {
        if (ViewCompat.isAttachedToWindow(this)) {
            refresh();
        }
    }

    /**
     * The rows of the page shown take their items' states, in place
     */
    private void refresh() {
        Page page = top();

        if (page == null) {
            return;
        }

        List<Row> rows = createRows(page);

        // Menus only no more, or now (e.g. a switch gone): laid out again, where the focus is
        if (isMenus(rows) != page.isMenus) {
            saveFocus();
            render();
            return;
        }

        RowAdapter adapter = adapter();

        if (rows.size() == adapter.getItemCount()) {
            adapter.updateRows(rows);
        } else {
            adapter.setRows(rows);
        }
    }

    /**
     * The focused menu of a page of menus only: its title, and its value or what it's about, as a card's (see
     * ModernSettingsCardsFragment.showPreview). No icon: its place stays, the texts are where a card's are.
     */
    private void showMenuPreview(Row row) {
        if (row == null) {
            return;
        }

        mMenuPreviewCircle.setVisibility(View.INVISIBLE);
        mMenuPreviewTitle.setText(row.title != null ? ModernText.sentenceCase(row.title) : null);
        mMenuPreviewDescription.setText(row.summary);
        mMenuPreview.setAlpha(0.6f);
        mMenuPreview.animate().alpha(1f).setDuration(ModernTheme.ANIM_FAST_MS);
    }

    /**
     * A QR code's page: its code in place of the end column, as the side panel shows it (see QrCodePreference), its own title under
     * it unless the page is titled with it (e.g. Donation)
     */
    private void showQrCode(Page page) {
        boolean isQrCode = page.list != null && page.list.type == OptionCategory.TYPE_QR_CODE;
        Bitmap code = isQrCode ? QrCodeEncoder.toBitmap(page.list.qrCodeText, getResources().getDimensionPixelSize(R.dimen.qr_code_size)) : null;
        mOptions.setVisibility(isQrCode ? View.GONE : View.VISIBLE);
        mPreviewQrCode.setImageBitmap(code);
        mPreview.setVisibility(code != null ? View.VISIBLE : View.GONE);
        CharSequence caption = isQrCode && page.list.title != null && !TextUtils.equals(page.list.title, page.title) ? page.list.title : null;
        mPreviewCaption.setText(caption);
        mPreviewCaption.setVisibility(caption != null ? View.VISIBLE : View.GONE);
    }

    /**
     * A long text's page (e.g. Preview data): its text, in place of the rows, focused at its top
     *
     * @return it's one
     */
    private boolean showText(Page page) {
        boolean isText = page.list != null && page.list.type == OptionCategory.TYPE_LONG_TEXT && page.list.options != null;
        mText.setVisibility(isText ? View.VISIBLE : View.GONE);

        if (!isText) {
            mTextContent.setText(null);
            return false;
        }

        List<CharSequence> lines = new ArrayList<>();

        for (OptionItem item : page.list.options) {
            if (item.getTitle() != null) {
                lines.add(item.getTitle());
            }
        }

        mTextContent.setText(joinLines(lines));
        mText.scrollTo(0, 0);
        mText.requestFocus();
        return true;
    }

    /**
     * Its lines, their spans kept (e.g. the colors of the JSON of Preview data)
     */
    private static CharSequence joinLines(List<CharSequence> lines) {
        CharSequence text = null;

        for (CharSequence line : lines) {
            text = text == null ? line : TextUtils.concat(text, "\n", line);
        }

        return text;
    }

    private static boolean hasFocusable(RowAdapter adapter) {
        for (Row row : adapter.mRows) {
            if (!row.note) {
                return true;
            }
        }

        return false;
    }

    /**
     * The position, or the first one after it a row can be focused at: a note can't (e.g. the line above the video formats
     * when their HDR ones are hidden)
     */
    private static int focusable(RowAdapter adapter, int position) {
        for (int i = position; i < adapter.getItemCount(); i++) {
            Row row = adapter.getRow(i);

            if (row != null && !row.note) {
                return i;
            }
        }

        return position;
    }

    /**
     * A radio list of color schemes (each with its swatch, see MainUISettingsPresenter): shown as tiles
     */
    private static boolean isSwatchList(OptionCategory category) {
        if (category.type != OptionCategory.TYPE_RADIO_LIST || category.options == null || category.options.isEmpty()) {
            return false;
        }

        for (OptionItem item : category.options) {
            if (item.getSwatchId() == -1) {
                return false;
            }
        }

        return true;
    }

    /**
     * Behind the page: the color scheme's gradient or the hybrid shelf background
     */
    private void applyPageBackground() {
        Drawable gradient = ModernColorScheme.backgroundDrawable(mActivity);
        if (gradient != null) {
            setBackground(gradient);
        } else {
            // As the screens behind it: the classic background of the scheme in the hybrid skin (see ThemeOverlay.Modern.Hybrid)
            setBackgroundColor(ModernColorScheme.shelfBackground(mActivity));
        }
    }

    /**
     * The focused tile's scheme behind the page and its name in the title, until the tiles are left
     */
    private void previewSwatch(Row row) {
        mIsSwatchPreviewed = true;
        setBackground(ModernColorScheme.backgroundDrawable(mActivity, row.swatchId));
        mTitle.setText(row.title);
        mTitle.setTextSize(TypedValue.COMPLEX_UNIT_PX, mTitleSize);
        applyTone(ModernColorScheme.isLight(mActivity, row.swatchId));
    }

    private void endSwatchPreview() {
        if (!mIsSwatchPreviewed) {
            return;
        }

        mIsSwatchPreviewed = false;
        applyPageBackground();
        applyTone(ModernColorScheme.isLight(mActivity));

        Page page = top();
        if (page != null) {
            mTitle.setText(TextUtils.join(TITLE_SEPARATOR, titleSections()));
            fitTitle();
        }
    }

    /**
     * The page and its rows in the colors of a light or a dark scheme, as the scheme previewed (see #previewSwatch): the colors
     * of its layouts, from the theme of that tone
     */
    private void applyTone(boolean light) {
        if (mPreviewLight == light) {
            return;
        }

        mPreviewLight = light;
        Context tone = toneContext(light);
        int primary = ModernColorScheme.textPrimary(tone);
        int secondary = ModernColorScheme.textSecondary(tone);

        mTitle.setTextColor(primary);
        mMenuPreviewTitle.setTextColor(primary);
        mMenuPreviewDescription.setTextColor(secondary);
        mTextContent.setTextColor(primary);
        mPreviewCaption.setTextColor(secondary);
        mDivider.setBackgroundColor(ModernColorScheme.surface10(tone));

        if (mSearchBar != null) {
            mSearchBar.applyTone(tone, light);
        }

        applyToneToGrid(mMenus, light);
        applyToneToGrid(mOptions, light);
    }

    /**
     * The colors of the light or the dark tone: the activity's own for the tone of its theme, a theme of the other one (see
     * ModernColorScheme.panelTone) while a tile of a scheme of that tone is focused
     */
    private Context toneContext(boolean light) {
        if (light == mThemeLight) {
            return mActivity;
        }

        if (mOtherTone == null) {
            mOtherTone = ModernColorScheme.panelTone(mActivity, light);
        }

        return mOtherTone;
    }

    private void applyToneToGrid(VerticalGridView grid, boolean light) {
        for (int i = 0; i < grid.getChildCount(); i++) {
            RecyclerView.ViewHolder holder = grid.getChildViewHolder(grid.getChildAt(i));
            if (holder instanceof RowHolder) {
                ((RowHolder) holder).applyTone(light);
            } else if (holder instanceof SwatchHolder) {
                SwatchHolder swatch = (SwatchHolder) holder;
                swatch.updateRing(swatch.itemView.hasFocus() || swatch.itemView.isHovered(), swatch.mChecked);
            }
        }
    }

    private static boolean hasOptionsList(OptionCategory category) {
        return category.type == OptionCategory.TYPE_RADIO_LIST
                || category.type == OptionCategory.TYPE_CHECKBOX_LIST
                || category.type == OptionCategory.TYPE_STRING_LIST
                || category.type == OptionCategory.TYPE_REORDER_LIST
                || category.type == OptionCategory.TYPE_LONG_TEXT;
    }

    private OptionItem radioSelected(OptionCategory category) {
        if (mRadioSelection.containsKey(category)) {
            return mRadioSelection.get(category);
        }

        for (OptionItem item : category.options) {
            if (item.isSelected()) {
                return item;
            }
        }

        return null;
    }

    private int firstSelected(OptionCategory category) {
        if (category.type == OptionCategory.TYPE_RADIO_LIST) {
            return category.options.indexOf(radioSelected(category));
        }

        for (int i = 0; i < category.options.size(); i++) {
            if (category.options.get(i).isSelected()) {
                return i;
            }
        }
        return -1;
    }

    /**
     * The choice a list's page shows first: its radio choice, or its first item checked
     */
    private OptionItem firstSelectedItem(OptionCategory category) {
        int selected = category.options != null && !category.options.isEmpty() ? firstSelected(category) : -1;
        return selected >= 0 ? category.options.get(selected) : null;
    }

    private static CharSequence categoryTitle(OptionCategory category) {
        if (category.title != null) {
            return category.title;
        }
        return category.options != null && !category.options.isEmpty() ? category.options.get(0).getTitle() : null;
    }

    private CharSequence summary(OptionCategory category) {
        if (category.options == null || category.options.isEmpty()) {
            return null;
        }

        switch (category.type) {
            case OptionCategory.TYPE_RADIO_LIST:
                int selected = firstSelected(category);
                return selected != -1 ? category.options.get(selected).getTitle() : null;
            case OptionCategory.TYPE_CHECKBOX_LIST:
                // Of the rows with a check only: a list of menus (e.g. Hide content) has no value
                List<CharSequence> titles = new ArrayList<>();
                boolean hasChecks = false;
                for (OptionItem item : category.options) {
                    if (item.isNote() || item.isSeparator() || item.isLabel() || item.isMenu()) {
                        continue;
                    }
                    hasChecks = true;
                    if (item.isSelected()) {
                        titles.add(item.getTitle());
                    }
                }
                return !hasChecks ? null : titles.isEmpty() ? getContext().getString(R.string.modern_off) : TextUtils.join(", ", titles);
            case OptionCategory.TYPE_SINGLE_BUTTON:
                // Its description under it, as in the side panel
                return category.options.get(0).getDescription();
            default:
                return null;
        }
    }

    // Rows

    private final class RowAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private final List<Row> mRows = new ArrayList<>();
        /**
         * Its rows are a settings screen's cards (modern_settings_row): a page's menus only
         */
        private final boolean mIsCard;

        RowAdapter(boolean isCard) {
            mIsCard = isCard;
        }

        @SuppressLint("NotifyDataSetChanged") // a new page: every row changes
        void setRows(List<Row> rows) {
            mRows.clear();
            mRows.addAll(rows);
            notifyDataSetChanged();
        }

        /**
         * Same items, new state: rebind in place so the focus stays.
         */
        void updateRows(List<Row> rows) {
            mRows.clear();
            mRows.addAll(rows);
            notifyItemRangeChanged(0, rows.size());
        }

        Row getRow(int position) {
            return position >= 0 && position < mRows.size() ? mRows.get(position) : null;
        }

        @Override
        public int getItemViewType(int position) {
            return mRows.get(position).swatchId != -1 ? VIEW_TYPE_SWATCH : VIEW_TYPE_ROW;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            if (!mIsCard && viewType == VIEW_TYPE_SWATCH) {
                return new SwatchHolder(new SwatchTile(parent.getContext()), this);
            }

            int layout = mIsCard ? R.layout.modern_settings_row : R.layout.modern_dialog_page_row;
            return new RowHolder(LayoutInflater.from(parent.getContext()).inflate(layout, parent, false), this);
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            if (holder instanceof SwatchHolder) {
                ((SwatchHolder) holder).bind(mRows.get(position));
            } else {
                ((RowHolder) holder).bind(mRows.get(position));
            }
        }

        @Override
        public int getItemCount() {
            return mRows.size();
        }
    }

    private final class RowHolder extends RecyclerView.ViewHolder {
        /**
         * A card (modern_settings_row): its title only, the other views null
         */
        private final boolean mIsCard;
        private final TextView mTitle;
        private final TextView mSummary;
        private final ImageView mIndicator;
        private final ProgressBar mBusy;
        private final CompoundButton mSwitch;
        private final CompoundButton mCheckBox;
        private final View mSeparator;
        private final View mMark;
        private final View mReorderActions;
        private final ImageView mMoveUp;
        private final ImageView mMoveDown;
        private final int mMinHeight;
        private final Typeface mTitleTypeface;
        /**
         * The tone its colors are of (see #applyTone): the theme's, as inflated
         */
        private boolean mLight = mThemeLight;

        RowHolder(View view, RowAdapter adapter) {
            super(view);
            mIsCard = adapter.mIsCard;
            mTitle = view.findViewById(mIsCard ? R.id.modern_settings_row_text : R.id.modern_dialog_page_row_title);
            mTitleTypeface = mTitle.getTypeface();
            mSummary = view.findViewById(R.id.modern_dialog_page_row_summary);
            mIndicator = view.findViewById(R.id.modern_dialog_page_row_indicator);
            mBusy = view.findViewById(R.id.modern_dialog_page_row_busy);
            mSwitch = view.findViewById(R.id.modern_dialog_page_row_switch);
            mCheckBox = view.findViewById(R.id.modern_dialog_page_row_checkbox);
            mSeparator = view.findViewById(R.id.modern_dialog_page_row_separator);
            mMark = view.findViewById(R.id.modern_dialog_page_row_mark);
            mReorderActions = view.findViewById(R.id.modern_dialog_page_row_reorder_actions);
            mMoveUp = view.findViewById(R.id.modern_dialog_page_row_move_up);
            mMoveDown = view.findViewById(R.id.modern_dialog_page_row_move_down);
            mMinHeight = view.getMinimumHeight();

            ColorStateList pillText = ContextCompat.getColorStateList(view.getContext(), R.color.modern_pill_text);
            if (mIndicator != null) {
                ImageViewCompat.setImageTintList(mIndicator, pillText);
            }
            if (mMoveUp != null) {
                ImageViewCompat.setImageTintList(mMoveUp, pillText);
                mMoveUp.setOnClickListener(v -> {
                    Row row = adapter.getRow(getAdapterPosition());
                    if (row != null && row.onReorderStep != null) {
                        row.onReorderStep.accept(-1);
                    }
                });
            }
            if (mMoveDown != null) {
                ImageViewCompat.setImageTintList(mMoveDown, pillText);
                mMoveDown.setOnClickListener(v -> {
                    Row row = adapter.getRow(getAdapterPosition());
                    if (row != null && row.onReorderStep != null) {
                        row.onReorderStep.accept(1);
                    }
                });
            }

            // As the icon: dark on the white pill of the focused row
            if (mBusy != null) {
                mBusy.setIndeterminateTintList(pillText);
            }

            // A card: its title and value beside, as a settings screen's focused card's
            if (mIsCard) {
                view.setOnFocusChangeListener((v, hasFocus) -> {
                    if (hasFocus) {
                        showMenuPreview(adapter.getRow(getAdapterPosition()));
                    }
                });
                view.setOnHoverListener((v, event) -> {
                    if (event.getActionMasked() == MotionEvent.ACTION_HOVER_ENTER) {
                        showMenuPreview(adapter.getRow(getAdapterPosition()));
                    }
                    return false;
                });
            }

            view.setOnClickListener(v -> {
                Row row = adapter.getRow(getAdapterPosition());
                if (row != null && row.onClick != null && !row.disabled) {
                    row.onClick.run();
                }
            });

            // Up from the first row: the search bar. Left and Right go nowhere: the rows are the page's only column.
            view.setOnKeyListener((v, keyCode, event) -> {
                if (onReorderKey(adapter, keyCode, event)) {
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                    return toSearchBar(event, adapter, getAdapterPosition());
                }
                return keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT;
            });
        }

        /**
         * Up and Down move the item of a reorder list picked up (see Row.onMove)
         *
         * @return taken
         */
        private boolean onReorderKey(RowAdapter adapter, int keyCode, KeyEvent event) {
            if (keyCode != KeyEvent.KEYCODE_DPAD_UP && keyCode != KeyEvent.KEYCODE_DPAD_DOWN) {
                return false;
            }

            Row row = adapter.getRow(getAdapterPosition());

            if (row == null || row.onMove == null) {
                return false;
            }

            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                row.onMove.accept(keyCode == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1);
            }

            return true;
        }

        void bind(Row row) {
            if (mIsCard) {
                // Its title only, as a card's: its value is beside it (see showMenuPreview)
                itemView.setFocusable(!row.note);
                itemView.setAlpha(row.disabled ? DISABLED_ALPHA : 1f);
                mTitle.setText(row.title);
                return;
            }

            ((ModernOptionRow) itemView).setCheckedState(row.role, Boolean.TRUE.equals(row.checked));
            // A note's in italics, as in the classic skin (see dialog_list_preference_item_note), and the D-pad goes past it
            itemView.setFocusable(!row.note);
            mTitle.setTypeface(mTitleTypeface, row.label ? Typeface.BOLD : row.note ? Typeface.ITALIC : Typeface.NORMAL);
            mTitle.setText(row.title);
            mTitle.setVisibility(row.separator ? View.GONE : View.VISIBLE);
            mSeparator.setVisibility(row.separator ? View.VISIBLE : View.GONE);
            mMark.setVisibility(row.separator ? View.GONE : View.VISIBLE);
            if (mReorderActions != null) {
                mReorderActions.setVisibility(row.onReorderStep != null ? View.VISIBLE : View.GONE);
            }
            itemView.setMinimumHeight(row.separator ? 0 : mMinHeight);
            itemView.setAlpha(row.disabled ? DISABLED_ALPHA : 1f);
            mSummary.setText(row.summary);
            mSummary.setVisibility(TextUtils.isEmpty(row.summary) ? View.GONE : View.VISIBLE);
            // The switch and the checkbox of the panels (see dialog_list_preference_item_switch), the icon for the others. Hidden
            // ones keep their room: the slot is as wide in every row, so the titles wrap alike and the marks share one center.
            boolean isSwitch = row.role == ModernOptionRow.ROLE_SWITCH;
            boolean isCheckBox = row.role == ModernOptionRow.ROLE_CHECKBOX;
            boolean isChecked = Boolean.TRUE.equals(row.checked);
            mSwitch.setChecked(isSwitch && isChecked);
            mSwitch.setVisibility(isSwitch ? View.VISIBLE : View.INVISIBLE);
            mCheckBox.setChecked(isCheckBox && isChecked);
            mCheckBox.setVisibility(isCheckBox ? View.VISIBLE : View.INVISIBLE);
            // The spinner of a button's work in the icon's place while it runs
            boolean hasIcon = !isSwitch && !isCheckBox && row.indicator != 0 && !row.busy;
            mIndicator.setImageResource(hasIcon ? row.indicator : 0);
            mIndicator.setVisibility(hasIcon ? View.VISIBLE : View.INVISIBLE);
            mBusy.setVisibility(row.busy ? View.VISIBLE : View.INVISIBLE);
            applyTone(mPreviewLight);
        }

        /**
         * In the colors of the light or the dark tone (see ModernDialogPageView#applyTone): its layout's, from the theme of that
         * tone. Only when the tone changes: a row of the theme's tone keeps the ones it was inflated with.
         */
        void applyTone(boolean light) {
            if (mLight == light) {
                return;
            }

            mLight = light;
            Context tone = toneContext(light);
            itemView.setBackground(ContextCompat.getDrawable(tone,
                    mIsCard ? R.drawable.modern_settings_row_bg : R.drawable.modern_dialog_page_row_bg));
            ColorStateList pillText = ContextCompat.getColorStateList(tone, R.color.modern_pill_text);
            mTitle.setTextColor(pillText);

            if (mIndicator != null) {
                ImageViewCompat.setImageTintList(mIndicator, pillText);
            }

            if (mMoveUp != null) {
                mMoveUp.setBackground(ContextCompat.getDrawable(tone, R.drawable.modern_player_button_bg_grouped));
                ImageViewCompat.setImageTintList(mMoveUp, pillText);
            }

            if (mMoveDown != null) {
                mMoveDown.setBackground(ContextCompat.getDrawable(tone, R.drawable.modern_player_button_bg_grouped));
                ImageViewCompat.setImageTintList(mMoveDown, pillText);
            }

            if (mBusy != null) {
                mBusy.setIndeterminateTintList(pillText);
            }

            if (mSummary != null) {
                mSummary.setTextColor(ContextCompat.getColorStateList(tone, R.color.modern_pref_summary));
            }

            if (mSeparator != null) {
                mSeparator.setBackgroundColor(ModernColorScheme.surface10(tone));
            }
        }
    }

    /**
     * A color scheme's tile (see #isSwatchList): its colors with round corners, a ring in the accent of the scheme picked and
     * a check on it, white and larger while focused. Its scheme is behind the page while it's focused.
     */
    private final class SwatchHolder extends RecyclerView.ViewHolder {
        private final ImageView mCheck;
        private final View mRing;
        private int mBoundSwatchId = -1;
        private boolean mChecked;

        SwatchHolder(FrameLayout view, RowAdapter adapter) {
            super(view);
            // As wide as a column of the grid, as tall (see SwatchTile). Not RecyclerView's params: the grid's layout manager
            // (leanback's) takes only its own, made from these (generateLayoutParams).
            view.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            view.setFocusable(true);

            mRing = new View(view.getContext());
            view.addView(mRing, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            int badge = getResources().getDimensionPixelSize(R.dimen.modern_swatch_check_size);
            mCheck = new ImageView(view.getContext());
            mCheck.setImageResource(R.drawable.modern_ic_check);
            ImageViewCompat.setImageTintList(mCheck, ColorStateList.valueOf(Color.WHITE));
            int padding = badge / 6;
            mCheck.setPadding(padding, padding, padding, padding);
            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(ModernColorScheme.accent(mActivity));
            mCheck.setBackground(circle);
            FrameLayout.LayoutParams checkParams = new FrameLayout.LayoutParams(badge, badge, Gravity.TOP | Gravity.END);
            int offset = -badge / 4;
            checkParams.topMargin = offset;
            checkParams.setMarginEnd(offset);
            view.addView(mCheck, checkParams);

            view.setOnClickListener(v -> {
                Row row = adapter.getRow(getAdapterPosition());
                if (row != null && row.onClick != null) {
                    row.onClick.run();
                }
            });

            view.setOnFocusChangeListener((v, hasFocus) -> {
                boolean active = hasFocus || v.isHovered();
                float scale = active ? 1.08f : 1f;
                v.animate().scaleX(scale).scaleY(scale).setDuration(120).start();
                updateRing(active, mChecked);

                Row row = adapter.getRow(getAdapterPosition());
                if (hasFocus && row != null) {
                    previewSwatch(row);
                }
            });

            view.setOnHoverListener((v, event) -> {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_HOVER_ENTER) {
                    v.animate().scaleX(1.08f).scaleY(1.08f).setDuration(120).start();
                    updateRing(true, mChecked);
                    Row row = adapter.getRow(getAdapterPosition());
                    if (row != null) {
                        previewSwatch(row);
                    }
                } else if (action == MotionEvent.ACTION_HOVER_EXIT) {
                    boolean active = v.hasFocus();
                    float scale = active ? 1.08f : 1f;
                    v.animate().scaleX(scale).scaleY(scale).setDuration(120).start();
                    updateRing(active, mChecked);
                }
                return false;
            });

            view.setOnKeyListener((v, keyCode, event) -> {
                int position = getAdapterPosition();
                int column = position % SWATCH_COLUMNS;

                if (keyCode == KeyEvent.KEYCODE_DPAD_UP && position < SWATCH_COLUMNS) {
                    if (mSearchBar != null && mSearchBar.onGridKey(event, true)) {
                        // As the focus goes up to the bar, on the key's down: its up also comes to a tile Up has just focused
                        // from the row under it (the bar swallows both), whose preview stays
                        if (event.getAction() == KeyEvent.ACTION_DOWN) {
                            endSwatchPreview();
                        }
                        return true;
                    }
                    return false;
                }

                if (keyCode == ModernRtl.startKey(v) && column == 0) {
                    return true;
                }

                return keyCode == ModernRtl.endKey(v) && (column == SWATCH_COLUMNS - 1 || position == adapter.getItemCount() - 1);
            });
        }

        void bind(Row row) {
            mChecked = Boolean.TRUE.equals(row.checked);
            float radius = getResources().getDimension(R.dimen.modern_swatch_radius);

            if (row.swatchId != mBoundSwatchId) {
                mBoundSwatchId = row.swatchId;
                itemView.setBackground(ModernColorScheme.swatch(mActivity, row.swatchId, radius));
            }

            itemView.setContentDescription(row.title);
            mCheck.setVisibility(mChecked ? View.VISIBLE : View.GONE);
            updateRing(itemView.hasFocus() || itemView.isHovered(), mChecked);
        }

        /**
         * The focused pill's color while focused (white, dark on a light page), the accent around the scheme picked, none otherwise
         */
        private void updateRing(boolean focused, boolean checked) {
            if (!focused && !checked) {
                mRing.setBackground(null);
                return;
            }

            GradientDrawable ring = new GradientDrawable();
            ring.setCornerRadius(getResources().getDimension(R.dimen.modern_swatch_radius));
            ring.setColor(Color.TRANSPARENT);
            ring.setStroke(getResources().getDimensionPixelSize(R.dimen.modern_focus_ring_width),
                    focused ? ModernColorScheme.focusedPill(toneContext(mPreviewLight)) : ModernColorScheme.accent(mActivity));
            mRing.setBackground(ring);
        }
    }

    /**
     * A color scheme's tile: as tall as the grid makes it wide, its columns sharing the end column (see fitOptions)
     */
    private static final class SwatchTile extends FrameLayout {
        SwatchTile(Context context) {
            super(context);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, widthMeasureSpec);
        }
    }
}
