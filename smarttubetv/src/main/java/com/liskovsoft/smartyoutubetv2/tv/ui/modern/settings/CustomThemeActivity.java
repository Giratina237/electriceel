package com.liskovsoft.smartyoutubetv2.tv.ui.modern.settings;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Bundle;
import android.os.Process;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.DimenRes;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.core.widget.TextViewCompat;

import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.settings.MainUISettingsPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.CustomThemeView;
import com.liskovsoft.smartyoutubetv2.common.misc.MotherActivity;
import com.liskovsoft.smartyoutubetv2.common.prefs.CustomTheme;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData.ColorScheme;
import com.liskovsoft.smartyoutubetv2.common.utils.DialogLook;
import com.liskovsoft.smartyoutubetv2.common.utils.SimpleEditDialog;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme.Layer;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernGradientDrawable;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.dialogs.ModernDialogActivity;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.dialogs.ModernDialogLook;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Equibop/Discord-style custom gradient theme editor and shareable theme-code screen.
 */
public class CustomThemeActivity extends LeanbackActivity implements CustomThemeView {
    private static final int[] HUE_SPECTRUM = {
            0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000
    };
    private static final int[] QUICK_PRESETS = {
            0xFF5865F2, 0xFFEB459E, 0xFFED4245, 0xFFE67E22, 0xFFF1C40F,
            0xFF2ECC71, 0xFF1ABC9C, 0xFF3498DB, 0xFF9B59B6, 0xFFFFFFFF, 0xFF18191C
    };
    /**
     * The accent grid's (see buildAccentGrid): 16 at 28dp fill the controls' width
     */
    private static final int ACCENTS_PER_ROW = 16;
    /**
     * The least room at either end of Dark/Light and Gradient/Flat (the layout's padding), their check and its name centered
     * (see styleTogglePill)
     */
    private static final float TOGGLE_PADDING_DP = 6f;

    private CustomTheme mTheme;
    /**
     * The edited theme's colors, the theme's once it's applied (see ModernColorScheme.customThemed): made again with each change
     * (see updateColors)
     */
    private int mAccent;
    private int mCardBackground;
    private int mBrand;
    private int mSelectedStop = 0;
    private final float[] mHsv = new float[3];
    private boolean mSyncingControls;

    private View mRoot;
    private View mPanel;
    private View mPreviewFrame;
    private View mPreviewRail;
    private View mPreviewDivider;
    private TextView mPreviewHeading;
    private TextView mPreviewSub;
    private TextView mPreviewRailActive;
    private TextView mPreviewRailItem1;
    private TextView mPreviewRailItem2;
    private TextView mPreviewSearch;
    private View mPreviewCard1;
    private View mPreviewCard2;
    private View mPreviewThumb1;
    private View mPreviewThumb2;
    private View mPreviewProgress;
    private TextView mPreviewCard1Title;
    private TextView mPreviewCard1Sub;
    private TextView mPreviewCard2Title;
    private TextView mPreviewCard2Sub;
    private TextView mCodeBadge;

    private TextView mTitle;
    private TextView mModeDark;
    private TextView mModeLight;
    private TextView mKindGradient;
    private TextView mKindFlat;
    private View mGradientColors;
    private View mFlatColors;
    /**
     * A flat theme's background, side menu and accent (CustomTheme.FLAT_BACKGROUND...), which mSelectedStop picks too
     */
    private TextView[] mFlatSlots;
    private View mPicker;
    private LinearLayout mAccentGrid;
    /**
     * The tone of the accents in mAccentGrid: each tone has its own (see ModernColorScheme.accents)
     */
    private boolean mAccentGridLight;
    /**
     * A flat theme before and after its last switch of tone (see setLight): switched back with no change since, it's itself again,
     * exactly
     */
    private CustomTheme mBeforeToneSwitch;
    private CustomTheme mAfterToneSwitch;
    private TextView mColorsLabel;
    private LinearLayout mStopsRow;
    private TextView mAddStop;
    private TextView mRemoveStop;
    private TextView mHexBtn;
    private ColorPickerBoxView mColorBox;
    private TextView mHueLabel;
    private GradientSliderView mHueSlider;
    private TextView mSatLabel;
    private GradientSliderView mSatSlider;
    private TextView mValLabel;
    private GradientSliderView mValSlider;
    private LinearLayout mPresetsRow;
    private TextView mAngleLabel;
    private GradientSliderView mAngleSlider;
    private TextView mAngleValue;
    private TextView mIntensityLabel;
    private GradientSliderView mIntensitySlider;
    private TextView mIntensityValue;
    private TextView mSurpriseBtn;
    private TextView mEnterCodeBtn;
    private TextView mCopyCodeBtn;
    private TextView mResetBtn;
    private TextView mApplyBtn;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_custom_theme);

        // The scheme in use, exactly: a gradient one's gradient, a flat one flat in its colors, Custom its theme (see schemeTheme)
        mTheme = schemeTheme();
        layOutAccentGrids();
        updateColors();
        bindViews();
        initControls();
        loadSelectedStopIntoEditor();
        renderAll();
    }

    /**
     * The accent grid of each tone laid out off this thread, the theme's tone first (ModernColorScheme.accentGrid): a moment's
     * work on a TV, done by the time the accent is picked (the editor opens on the background)
     */
    private void layOutAccentGrids() {
        Resources res = getResources();
        boolean light = mTheme.light;
        Thread thread = new Thread(() -> {
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
            ModernColorScheme.accentGrid(res, light, ACCENTS_PER_ROW);
            ModernColorScheme.accentGrid(res, !light, ACCENTS_PER_ROW);
        }, "AccentGrid");
        thread.start();
    }

    @Override
    protected void initTheme() {
        setTheme(R.style.Theme_Modern);
        ModernColorScheme.apply(this);
    }

    @Override
    protected boolean isRecreatedOnThemeOrLocaleChange() {
        return false;
    }

    /**
     * Back to the page it was opened from (Theme): opened again over the screen it was on, as its card opens it,
     * once that screen is back (it's started as this one finishes, later than now at the root of a task: see
     * Activity.onBackPressed)
     */
    @Override
    public void onBackPressed() {
        Runnable opener = MainUISettingsPresenter.takeColorsOpener();

        if (opener != null) {
            MotherActivity.runWhenScreenBack(() -> {
                ModernDialogActivity.requestPage();
                opener.run();
            });
        }

        super.onBackPressed();
    }

    private void bindViews() {
        mRoot = findViewById(R.id.custom_theme_root);
        mPanel = findViewById(R.id.custom_theme_panel);
        mPreviewFrame = findViewById(R.id.custom_theme_preview_frame);
        mPreviewRail = findViewById(R.id.custom_theme_preview_rail);
        mPreviewDivider = findViewById(R.id.custom_theme_preview_divider);
        mPreviewHeading = findViewById(R.id.custom_theme_preview_heading);
        mPreviewSub = findViewById(R.id.custom_theme_preview_sub);
        mPreviewRailActive = findViewById(R.id.custom_theme_preview_rail_active);
        mPreviewRailItem1 = findViewById(R.id.custom_theme_preview_rail_item1);
        mPreviewRailItem2 = findViewById(R.id.custom_theme_preview_rail_item2);
        mPreviewSearch = findViewById(R.id.custom_theme_preview_search);
        mPreviewCard1 = findViewById(R.id.custom_theme_preview_card1);
        mPreviewCard2 = findViewById(R.id.custom_theme_preview_card2);
        mPreviewThumb1 = findViewById(R.id.custom_theme_preview_thumb1);
        mPreviewThumb2 = findViewById(R.id.custom_theme_preview_thumb2);
        mPreviewProgress = findViewById(R.id.custom_theme_preview_progress);
        mPreviewCard1Title = findViewById(R.id.custom_theme_preview_card1_title);
        mPreviewCard1Sub = findViewById(R.id.custom_theme_preview_card1_sub);
        mPreviewCard2Title = findViewById(R.id.custom_theme_preview_card2_title);
        mPreviewCard2Sub = findViewById(R.id.custom_theme_preview_card2_sub);
        mCodeBadge = findViewById(R.id.custom_theme_code_badge);

        mTitle = findViewById(R.id.custom_theme_title);
        mModeDark = findViewById(R.id.custom_theme_mode_dark);
        mModeLight = findViewById(R.id.custom_theme_mode_light);
        mKindGradient = findViewById(R.id.custom_theme_kind_gradient);
        mKindFlat = findViewById(R.id.custom_theme_kind_flat);
        mGradientColors = findViewById(R.id.custom_theme_gradient_colors);
        mFlatColors = findViewById(R.id.custom_theme_flat_colors);
        mFlatSlots = new TextView[] {findViewById(R.id.custom_theme_flat_background), findViewById(R.id.custom_theme_flat_side_menu),
                findViewById(R.id.custom_theme_flat_accent)};
        mPicker = findViewById(R.id.custom_theme_picker);
        mAccentGrid = findViewById(R.id.custom_theme_accent_grid);
        mColorsLabel = findViewById(R.id.custom_theme_colors_label);
        mStopsRow = findViewById(R.id.custom_theme_stops_row);
        mAddStop = findViewById(R.id.custom_theme_add_stop);
        mRemoveStop = findViewById(R.id.custom_theme_remove_stop);
        mHexBtn = findViewById(R.id.custom_theme_hex_btn);
        mColorBox = findViewById(R.id.custom_theme_color_box);
        mHueLabel = findViewById(R.id.custom_theme_hue_label);
        mHueSlider = findViewById(R.id.custom_theme_hue_slider);
        mSatLabel = findViewById(R.id.custom_theme_sat_label);
        mSatSlider = findViewById(R.id.custom_theme_sat_slider);
        mValLabel = findViewById(R.id.custom_theme_val_label);
        mValSlider = findViewById(R.id.custom_theme_val_slider);
        mPresetsRow = findViewById(R.id.custom_theme_presets_row);
        mAngleLabel = findViewById(R.id.custom_theme_angle_label);
        mAngleSlider = findViewById(R.id.custom_theme_angle_slider);
        mAngleValue = findViewById(R.id.custom_theme_angle_value);
        mIntensityLabel = findViewById(R.id.custom_theme_intensity_label);
        mIntensitySlider = findViewById(R.id.custom_theme_intensity_slider);
        mIntensityValue = findViewById(R.id.custom_theme_intensity_value);
        mSurpriseBtn = findViewById(R.id.custom_theme_surprise_btn);
        mEnterCodeBtn = findViewById(R.id.custom_theme_enter_code_btn);
        mCopyCodeBtn = findViewById(R.id.custom_theme_copy_code_btn);
        mResetBtn = findViewById(R.id.custom_theme_reset_btn);
        mApplyBtn = findViewById(R.id.custom_theme_apply_btn);
    }

    private void initControls() {
        mModeDark.setOnClickListener(v -> setLight(false));
        mModeLight.setOnClickListener(v -> setLight(true));
        mKindGradient.setOnClickListener(v -> {
            if (mTheme.flat) {
                // Its background, side menu and accent, as a gradient
                mTheme = mTheme.withFlat(false, mTheme.colors);
                mSelectedStop = 0;
                loadSelectedStopIntoEditor();
                renderAll();
            }
        });
        mKindFlat.setOnClickListener(v -> {
            if (!mTheme.flat) {
                mTheme = asFlat(mTheme);
                mSelectedStop = 0;
                loadSelectedStopIntoEditor();
                renderAll();
            }
        });

        for (TextView toggle : new TextView[] {mModeDark, mModeLight, mKindGradient, mKindFlat}) {
            toggle.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) ->
                    centerWithCheck((TextView) v));
        }

        for (int i = 0; i < mFlatSlots.length; i++) {
            final int slot = i;
            mFlatSlots[i].setOnClickListener(v -> {
                mSelectedStop = slot;
                loadSelectedStopIntoEditor();
                renderAll();
            });
        }

        mAddStop.setOnClickListener(v -> addColorStop());
        mRemoveStop.setOnClickListener(v -> removeSelectedStop());
        mHexBtn.setOnClickListener(v -> openHexDialog());

        mHueSlider.setRange(0, 360, 5);
        mHueSlider.setGradientColors(HUE_SPECTRUM);
        mSatSlider.setRange(0, 100, 5);
        mValSlider.setRange(0, 100, 5);
        // To 345: 360 is 0 again (see CustomTheme), the thumb would jump back to the start
        mAngleSlider.setRange(0, 345, 15);
        mIntensitySlider.setRange(0, 100, 5);

        mColorBox.setOnSatValChangedListener((sat, val) -> {
            mHsv[1] = sat;
            mHsv[2] = val;
            syncColorSliders();
            commitActiveStopColor();
        });

        mHueSlider.setOnValueChangedListener((value, fromUser) -> {
            if (!fromUser || mSyncingControls) {
                return;
            }
            mHsv[0] = value;
            mColorBox.setHsv(mHsv[0], mHsv[1], mHsv[2]);
            updateSatValSliderGradients();
            commitActiveStopColor();
        });
        mSatSlider.setOnValueChangedListener((value, fromUser) -> {
            if (!fromUser || mSyncingControls) {
                return;
            }
            mHsv[1] = value / 100f;
            mColorBox.setHsv(mHsv[0], mHsv[1], mHsv[2]);
            updateSatValSliderGradients();
            commitActiveStopColor();
        });
        mValSlider.setOnValueChangedListener((value, fromUser) -> {
            if (!fromUser || mSyncingControls) {
                return;
            }
            mHsv[2] = value / 100f;
            mColorBox.setHsv(mHsv[0], mHsv[1], mHsv[2]);
            updateSatValSliderGradients();
            commitActiveStopColor();
        });

        mAngleSlider.setOnValueChangedListener((value, fromUser) -> {
            if (!fromUser) {
                return;
            }
            mTheme = mTheme.withAngle(value);
            renderAll();
        });

        mIntensitySlider.setOnValueChangedListener((value, fromUser) -> {
            if (!fromUser) {
                return;
            }
            mTheme = mTheme.withIntensity(value);
            renderAll();
        });

        buildQuickPresetSwatches();

        mSurpriseBtn.setOnClickListener(v -> {
            mTheme = mTheme.flat ? surpriseFlat(mTheme.light) : CustomTheme.surpriseMe(mTheme.light);
            mSelectedStop = 0;
            loadSelectedStopIntoEditor();
            renderAll();
        });
        mEnterCodeBtn.setOnClickListener(v -> openCodeDialog());
        mCopyCodeBtn.setOnClickListener(v -> copyCurrentCode());
        mCodeBadge.setFocusable(true);
        mCodeBadge.setOnClickListener(v -> copyCurrentCode());
        mCodeBadge.setOnFocusChangeListener((v, hasFocus) -> renderAll());
        mResetBtn.setOnClickListener(v -> {
            mTheme = schemeTheme();
            mSelectedStop = 0;
            loadSelectedStopIntoEditor();
            renderAll();
        });
        mApplyBtn.setOnClickListener(v -> applyAndClose());

        View.OnFocusChangeListener refreshOnFocus = (v, hasFocus) -> renderButtonStates();
        for (View button : new View[] {
                mModeDark, mModeLight, mKindGradient, mKindFlat, mFlatSlots[0], mFlatSlots[1], mFlatSlots[2], mAddStop, mRemoveStop,
                mHexBtn, mSurpriseBtn, mEnterCodeBtn, mCopyCodeBtn, mResetBtn, mApplyBtn
        }) {
            button.setOnFocusChangeListener(refreshOnFocus);
        }

        mApplyBtn.requestFocus();
    }

    private void buildQuickPresetSwatches() {
        mPresetsRow.removeAllViews();
        float dp = getResources().getDisplayMetrics().density;
        int size = Math.round(22 * dp);
        int gap = Math.round(6 * dp);

        for (int color : QUICK_PRESETS) {
            View dot = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMarginEnd(gap);
            dot.setLayoutParams(lp);
            dot.setFocusable(true);
            dot.setTag(color);
            dot.setOnClickListener(v -> applyStopColor(color));
            dot.setOnFocusChangeListener((v, hasFocus) -> stylePresetDot(v, color, hasFocus));
            stylePresetDot(dot, color, false);
            mPresetsRow.addView(dot);
        }
    }

    /**
     * A quick swatch: a color to take, never picked
     */
    private void stylePresetDot(View dot, int color, boolean focused) {
        styleDot(dot, color, focused, false);
    }

    /**
     * A color dot (a gradient's color, a quick swatch, an accent), as the Theme page's tiles, in the scheme in use's marks
     * (see Chrome): focused, larger, in a ring of the focused pill's color (white, dark in a light scheme); the one picked with a
     * check, which stays when it has the focus (see ColorDotDrawable). Never the accent: an accent ring could vanish on the dot or
     * on the background.
     */
    private void styleDot(View dot, int color, boolean focused, boolean picked) {
        Chrome c = chrome();
        int ring = focused ? c.pill : (c.light ? 0x33000000 : 0x33FFFFFF);
        float ringWidth = (focused ? 2.5f : 1f) * c.dp;
        dot.setBackground(new ColorDotDrawable(this, color, ring, Math.round(ringWidth), picked ? c.checkBadge : 0, c.badgeEdge,
                12f * c.dp));
        float scale = focused ? 1.15f : 1f;
        dot.setScaleX(scale);
        dot.setScaleY(scale);
    }

    private void rebuildStopsRow() {
        float dp = getResources().getDisplayMetrics().density;
        int size = Math.round(28 * dp);
        int gap = Math.round(8 * dp);

        if (mStopsRow.getChildCount() != mTheme.colors.length) {
            mStopsRow.removeAllViews();
            for (int i = 0; i < mTheme.colors.length; i++) {
                final int idx = i;
                TextView pill = new TextView(this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
                lp.setMarginEnd(gap);
                pill.setLayoutParams(lp);
                pill.setFocusable(true);
                pill.setGravity(Gravity.CENTER);
                pill.setText(String.valueOf(i + 1));
                pill.setTextSize(11);
                pill.setOnClickListener(v -> {
                    mSelectedStop = idx;
                    loadSelectedStopIntoEditor();
                    renderAll();
                });
                pill.setOnFocusChangeListener((v, hasFocus) -> styleStopDot((TextView) v, idx, hasFocus));
                mStopsRow.addView(pill);
            }
        }

        for (int i = 0; i < mTheme.colors.length; i++) {
            TextView pill = (TextView) mStopsRow.getChildAt(i);
            pill.setTextColor(ColorUtils.calculateLuminance(mTheme.colors[i]) > 0.45 ? 0xFF0F0F0F : Color.WHITE);
            styleStopDot(pill, i, pill.hasFocus());
        }

        boolean canAdd = mTheme.colors.length < CustomTheme.MAX_STOPS;
        boolean canRemove = mTheme.colors.length > CustomTheme.MIN_STOPS;
        if (!canAdd && mAddStop.hasFocus()) {
            mRemoveStop.requestFocus();
        }
        if (!canRemove && mRemoveStop.hasFocus()) {
            mAddStop.requestFocus();
        }
        // Their room kept: the other one (with the focus as one goes) stays where it is
        mAddStop.setVisibility(canAdd ? View.VISIBLE : View.INVISIBLE);
        mRemoveStop.setVisibility(canRemove ? View.VISIBLE : View.INVISIBLE);
    }

    /**
     * A gradient's color: the one picked is the one edited (see styleDot)
     */
    private void styleStopDot(TextView dot, int index, boolean focused) {
        styleDot(dot, mTheme.colors[index], focused, index == mSelectedStop);
    }

    private void addColorStop() {
        if (mTheme.colors.length >= CustomTheme.MAX_STOPS) {
            return;
        }
        int[] next = Arrays.copyOf(mTheme.colors, mTheme.colors.length + 1);
        float[] shifted = new float[3];
        Color.colorToHSV(mTheme.colors[mTheme.colors.length - 1], shifted);
        shifted[0] = (shifted[0] + 45f) % 360f;
        next[next.length - 1] = Color.HSVToColor(shifted);
        mTheme = mTheme.withColors(next);
        mSelectedStop = next.length - 1;
        loadSelectedStopIntoEditor();
        renderAll();
    }

    private void removeSelectedStop() {
        if (mTheme.colors.length <= CustomTheme.MIN_STOPS) {
            return;
        }
        int[] next = new int[mTheme.colors.length - 1];
        int out = 0;
        for (int i = 0; i < mTheme.colors.length; i++) {
            if (i != mSelectedStop) {
                next[out++] = mTheme.colors[i];
            }
        }
        mTheme = mTheme.withColors(next);
        mSelectedStop = Math.min(mSelectedStop, next.length - 1);
        loadSelectedStopIntoEditor();
        renderAll();
    }

    private void applyStopColor(int color) {
        Color.colorToHSV(color | 0xFF000000, mHsv);
        syncColorSliders();
        mColorBox.setHsv(mHsv[0], mHsv[1], mHsv[2]);
        commitActiveStopColor();
    }

    private void loadSelectedStopIntoEditor() {
        mSelectedStop = Math.max(0, Math.min(mSelectedStop, mTheme.colors.length - 1));
        Color.colorToHSV(mTheme.colors[mSelectedStop], mHsv);
        syncColorSliders();
        mColorBox.setHsv(mHsv[0], mHsv[1], mHsv[2]);
    }

    private void syncColorSliders() {
        mSyncingControls = true;
        mHueSlider.setValue(Math.round(mHsv[0]));
        mSatSlider.setValue(Math.round(mHsv[1] * 100f));
        mValSlider.setValue(Math.round(mHsv[2] * 100f));
        updateSatValSliderGradients();
        mSyncingControls = false;
    }

    private void updateSatValSliderGradients() {
        int pureHue = Color.HSVToColor(new float[] {mHsv[0], 1f, 1f});
        mSatSlider.setGradientColors(new int[] {Color.WHITE, pureHue});
        int brightTop = Color.HSVToColor(new float[] {mHsv[0], mHsv[1], 1f});
        mValSlider.setGradientColors(new int[] {Color.BLACK, brightTop});
    }

    private void commitActiveStopColor() {
        // A flat theme's accent is only one of the grid's (see setAccent)
        if (isAccentSlot()) {
            return;
        }

        int[] updated = Arrays.copyOf(mTheme.colors, mTheme.colors.length);
        updated[mSelectedStop] = Color.HSVToColor(mHsv) | 0xFF000000;
        mTheme = mTheme.withColors(updated);
        renderAll();
    }

    private void openHexDialog() {
        String currentHex = String.format(Locale.US, "#%06X", mTheme.colors[mSelectedStop] & 0xFFFFFF);
        SimpleEditDialog.showUrl(this, getString(R.string.custom_theme_hex), getString(R.string.custom_theme_hex_hint), currentHex, value -> {
            if (value == null) {
                return true;
            }
            String hex = value.trim();
            if (!hex.startsWith("#")) {
                hex = "#" + hex;
            }
            try {
                int parsed = Color.parseColor(hex);
                applyStopColor(parsed);
                return true;
            } catch (IllegalArgumentException e) {
                MessageHelpers.showMessage(this, R.string.custom_theme_hex_invalid);
                return false;
            }
        }, dialogLook(R.dimen.custom_theme_dialog_hex_width, false, false));
    }

    private void openCodeDialog() {
        SimpleEditDialog.showUrl(this, getString(R.string.custom_theme_enter_code),
                getString(R.string.custom_theme_code_hint), mTheme.encode(), value -> {
                    if (value == null || value.trim().isEmpty()) {
                        return true;
                    }
                    CustomTheme parsed = CustomTheme.decode(value);
                    if (parsed == null) {
                        MessageHelpers.showMessage(this, R.string.custom_theme_code_invalid);
                        return false;
                    }
                    mTheme = parsed.flat ? withAccent(parsed, parsed.light) : parsed;
                    mSelectedStop = 0;
                    loadSelectedStopIntoEditor();
                    renderAll();
                    return true;
                }, dialogLook(R.dimen.custom_theme_dialog_code_width, true, true));
    }

    /**
     * Its text dialogs in its look, in the colors of the theme edited (see CustomThemeDialogLook)
     *
     * @param showsCodeParts what a code is, under the field
     * @param opensKeyboard the keyboard is up as it opens
     */
    private DialogLook dialogLook(@DimenRes int width, boolean showsCodeParts, boolean opensKeyboard) {
        return new CustomThemeDialogLook(this, width, showsCodeParts, opensKeyboard);
    }

    private void copyCurrentCode() {
        String code = mTheme.encode();
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("theme_code", code));
        }
        MessageHelpers.showMessage(this, getString(R.string.custom_theme_code_copied, code));
    }

    private void applyAndClose() {
        MainUIData ui = MainUIData.instance(this);

        // The scheme in use, unchanged (where the editor starts, what Reset goes back to): it stays the one picked, the custom
        // theme saved stays too. Nothing to apply: back to the page, as Back.
        if (ui.getColorScheme().id != CustomTheme.CUSTOM_SCHEME_ID && mTheme.equals(schemeTheme())) {
            onBackPressed();
            return;
        }

        // Applied: to the screen under the page it was opened from, not to the page (see onBackPressed)
        MainUISettingsPresenter.takeColorsOpener();
        ui.setCustomTheme(mTheme);
        for (ColorScheme scheme : ui.getColorSchemes()) {
            if (scheme.id == CustomTheme.CUSTOM_SCHEME_ID) {
                ui.setColorScheme(scheme);
                break;
            }
        }
        MotherActivity.onThemePicked(this);
        finish();
    }

    /**
     * The scheme in use as a custom theme (see ModernColorScheme#customTheme): where the editor starts, what Reset goes back to.
     * A gradient scheme's looks as the scheme, its stops, colors and picture (see CustomTheme#preset); a flat scheme's is flat,
     * the scheme itself (see ModernColorScheme#flatScheme).
     */
    private CustomTheme schemeTheme() {
        return ModernColorScheme.customTheme(this, MainUIData.instance(this).getColorScheme().id);
    }

    /**
     * Dark or light. Flat, its accent the nearest of those of the tone: each tone has its own (see ModernColorScheme.accents).
     */
    private void setLight(boolean light) {
        if (light == mTheme.light) {
            return;
        }

        if (!mTheme.flat) {
            mTheme = mTheme.withLight(light);
        } else if (mTheme.equals(mAfterToneSwitch) && mBeforeToneSwitch.light == light) {
            // Switched back: as it was (the lightness mirrored twice could be a shade off)
            mTheme = mBeforeToneSwitch;
        } else {
            // Its background and side menu in the tone (see toTone): no dark text on a dark background, nor light on light
            int[] colors = Arrays.copyOf(mTheme.colors, mTheme.colors.length);
            colors[CustomTheme.FLAT_BACKGROUND] = toTone(colors[CustomTheme.FLAT_BACKGROUND], light);
            colors[CustomTheme.FLAT_SIDE_MENU] = toTone(colors[CustomTheme.FLAT_SIDE_MENU], light);
            // Its accent of the tone by its hue, not the nearest by RGB (Dark Grey (monochrome)'s light grey came out yellow)
            colors[CustomTheme.FLAT_ACCENT] = ModernColorScheme.toneAccent(getResources(), light, colors[CustomTheme.FLAT_ACCENT]).color;
            mBeforeToneSwitch = mTheme;
            mTheme = mTheme.withLight(light).withColors(colors);
            mAfterToneSwitch = mTheme;
        }

        renderAll();
    }

    /**
     * A color of a flat theme in a tone: its hue and saturation, its lightness mirrored when it's the other tone's (dark in a
     * light theme, light in a dark one), so near-black navy turns pale blue
     */
    private static int toTone(int color, boolean light) {
        float[] hsl = new float[3];
        ColorUtils.colorToHSL(color, hsl);

        if (light ? hsl[2] < 0.5f : hsl[2] > 0.5f) {
            hsl[2] = 1f - hsl[2];
        }

        return ColorUtils.HSLToColor(hsl);
    }

    /**
     * A flat theme with its accent one it can take, of the tone: the nearest
     */
    private CustomTheme withAccent(CustomTheme flat, boolean light) {
        int[] colors = Arrays.copyOf(flat.colors, flat.colors.length);
        colors[CustomTheme.FLAT_ACCENT] = ModernColorScheme.nearestAccent(getResources(), light, colors[CustomTheme.FLAT_ACCENT]).color;
        return flat.withColors(colors);
    }

    /**
     * A gradient as a flat theme, in the colors it gives the screens: its background, its side menu, its accent (one a flat theme
     * can take: the same overlays)
     */
    private CustomTheme asFlat(CustomTheme gradient) {
        Context themed = ModernColorScheme.customThemed(this, gradient);
        CustomTheme flat = gradient.withFlat(true, new int[] {ModernColorScheme.background(themed),
                ModernColorScheme.customBrand(themed, gradient), ModernColorScheme.accent(themed)});
        return withAccent(flat, flat.light);
    }

    /**
     * Surprise Me, flat: a background and a side menu of one hue, readable as the flat schemes (dark: a dark background, a deeper
     * side menu; light: near white, a pale side menu), an accent of a hue near it
     */
    private CustomTheme surpriseFlat(boolean light) {
        Random rng = new Random();
        float hue = rng.nextFloat() * 360f;
        int background = Color.HSVToColor(light ? new float[] {hue, 0.04f + rng.nextFloat() * 0.12f, 0.95f + rng.nextFloat() * 0.05f}
                : new float[] {hue, 0.35f + rng.nextFloat() * 0.30f, 0.07f + rng.nextFloat() * 0.06f});
        int sideMenu = Color.HSVToColor(light ? new float[] {hue, 0.18f + rng.nextFloat() * 0.15f, 0.82f + rng.nextFloat() * 0.10f}
                : new float[] {hue, 0.55f + rng.nextFloat() * 0.25f, 0.22f + rng.nextFloat() * 0.14f});
        float accentHue = (hue + (rng.nextBoolean() ? 1f : -1f) * (20f + rng.nextFloat() * 40f) + 360f) % 360f;
        int accent = ModernColorScheme.toneAccent(getResources(), light,
                Color.HSVToColor(new float[] {accentHue, 0.8f, light ? 0.75f : 0.9f})).color;
        return CustomTheme.flat(light, new int[] {background, sideMenu, accent}, mTheme.angle, mTheme.intensity);
    }

    /**
     * A flat theme's accent picked: its color only one of the grid's
     */
    private boolean isAccentSlot() {
        return mTheme.flat && mSelectedStop == CustomTheme.FLAT_ACCENT;
    }

    private void setAccent(int color) {
        int[] colors = Arrays.copyOf(mTheme.colors, mTheme.colors.length);
        colors[CustomTheme.FLAT_ACCENT] = color;
        mTheme = mTheme.withColors(colors);
        renderAll();
    }

    /**
     * The accents a flat theme of the tone can take, sorted across and down (ModernColorScheme.accentGrid), in rows of
     * ACCENTS_PER_ROW in the picker's place, as the quick swatches (22dp, 6dp apart): 4 rows fill its 112dp
     */
    private void buildAccentGrid() {
        boolean light = mTheme.light;

        if (mAccentGrid.getChildCount() > 0 && mAccentGridLight == light) {
            return;
        }

        mAccentGridLight = light;
        mAccentGrid.removeAllViews();
        float dp = getResources().getDisplayMetrics().density;
        int size = Math.round(22 * dp);
        int gap = Math.round(6 * dp);
        List<ModernColorScheme.Accent> accents = ModernColorScheme.accentGrid(getResources(), light, ACCENTS_PER_ROW);
        LinearLayout row = null;

        for (int i = 0; i < accents.size(); i++) {
            if (i % ACCENTS_PER_ROW == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setClipChildren(false);
                row.setClipToPadding(false);
                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
                rowLp.bottomMargin = gap;
                mAccentGrid.addView(row, rowLp);
            }

            int color = accents.get(i).color;
            View dot = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMarginEnd(gap);
            dot.setFocusable(true);
            dot.setTag(color);
            dot.setOnClickListener(v -> setAccent(color));
            dot.setOnFocusChangeListener((v, hasFocus) -> styleAccentDot(v, color, hasFocus));
            row.addView(dot, lp);
        }
    }

    /**
     * An accent a flat theme can take: the one picked is the theme's (see styleDot). Its ring is the dot's own color, its check
     * shows it.
     */
    private void styleAccentDot(View dot, int color, boolean focused) {
        // Flat only: a gradient may have fewer colors (the grid is kept, hidden, once built)
        styleDot(dot, color, focused, mTheme.flat && color == mTheme.colors[CustomTheme.FLAT_ACCENT]);
    }

    /**
     * Greyed out and out of the focus' way when it doesn't apply, in place
     */
    private static void setUsable(View view, boolean usable) {
        view.setAlpha(usable ? 1f : 0.38f);
        view.setEnabled(usable);

        // What takes the focus: the sliders, the Hex button (clickable), not the labels
        if (view.isClickable() || view instanceof GradientSliderView) {
            view.setFocusable(usable);
        }
    }

    /**
     * The colors of the edited theme, as the theme's
     */
    private void updateColors() {
        Context themed = ModernColorScheme.customThemed(this, mTheme);
        mAccent = ModernColorScheme.accent(themed);
        mCardBackground = ModernColorScheme.cardBackground(themed, false);
        mBrand = ModernColorScheme.customBrand(themed, mTheme);
    }

    private void renderAll() {
        updateColors();
        boolean light = mTheme.light;
        float dp = getResources().getDisplayMetrics().density;
        Chrome c = chrome();

        // The page: the scheme in use's background (the window's, see ModernColorScheme.apply), as its controls (see Chrome). The
        // theme edited is the preview's.
        mRoot.setBackground(null);

        // The controls on the screen's background itself, no panel of their own
        mPanel.setBackground(null);

        // Flat: its background, side menu and accent in place of the stops, the accents it can take in place of the color picker
        // when it's the accent's turn, no angle or intensity (greyed out, kept in place)
        boolean flat = mTheme.flat;
        boolean accentSlot = isAccentSlot();
        mGradientColors.setVisibility(flat ? View.INVISIBLE : View.VISIBLE);
        mFlatColors.setVisibility(flat ? View.VISIBLE : View.INVISIBLE);
        mPicker.setVisibility(accentSlot ? View.INVISIBLE : View.VISIBLE);
        mAccentGrid.setVisibility(accentSlot ? View.VISIBLE : View.INVISIBLE);
        mPresetsRow.setVisibility(accentSlot ? View.INVISIBLE : View.VISIBLE);

        if (accentSlot) {
            buildAccentGrid();
        }

        for (View view : new View[] {mAngleLabel, mAngleSlider, mAngleValue, mIntensityLabel, mIntensitySlider, mIntensityValue}) {
            setUsable(view, !flat);
        }

        setUsable(mHexBtn, !accentSlot);

        // Preview card stage: a screen in miniature, the whole gradient across it as behind the screens (Layer#CHAT), its side
        // menu over it (Layer#HIGHER) spanning it too. Its edge on the page, in the page's tone.
        int borderColor = ModernColorScheme.borderSubtle(light);
        float frameRadius = 14f * dp;
        GradientDrawable frameEdge = new GradientDrawable();
        frameEdge.setCornerRadius(frameRadius);
        frameEdge.setColor(Color.TRANSPARENT);
        frameEdge.setStroke(Math.round(1f * dp), c.border);
        mPreviewFrame.setBackground(new LayerDrawable(new Drawable[] {
                ModernColorScheme.customLayerDrawable(this, mTheme, Layer.CHAT, frameRadius), frameEdge
        }));

        ModernGradientDrawable railBg = ModernColorScheme.customLayerDrawable(this, mTheme, Layer.HIGHER);
        railBg.setBounds(0, 0, Math.max(1, mPreviewRail.getWidth()), Math.max(1, mPreviewRail.getHeight()));
        mPreviewRail.setBackground(railBg);
        ModernGradientDrawable.anchorTo(mPreviewRail, mPreviewFrame);

        // The preview's colors: the theme edited's tone, as its screens would have them
        int primary = ContextCompat.getColor(this, light ? R.color.modern_on_light : R.color.modern_text_primary);
        int secondary = ContextCompat.getColor(this, light ? R.color.modern_text_secondary_light : R.color.modern_text_secondary);
        int surface10 = ContextCompat.getColor(this, light ? R.color.modern_black_10 : R.color.modern_white_10);
        int pillBg = ContextCompat.getColor(this, light ? R.color.modern_on_light : R.color.modern_rail_selected_pill);
        int onPill = ContextCompat.getColor(this, light ? R.color.modern_text_primary : R.color.modern_on_light);

        // The page's text, the scheme in use's (see Chrome)
        mPreviewHeading.setTextColor(c.primary);
        mPreviewSub.setTextColor(c.secondary);
        mTitle.setTextColor(c.primary);
        mColorsLabel.setTextColor(c.primary);
        mHueLabel.setTextColor(c.secondary);
        mSatLabel.setTextColor(c.secondary);
        mValLabel.setTextColor(c.secondary);
        mAngleLabel.setTextColor(c.secondary);
        mAngleValue.setTextColor(c.primary);
        mIntensityLabel.setTextColor(c.secondary);
        mIntensityValue.setTextColor(c.primary);

        // The preview's, the theme edited's
        mPreviewDivider.setBackgroundColor(borderColor);

        mPreviewRailActive.setBackground(roundedRect(pillBg, 13f * dp, 0, 0));
        mPreviewRailActive.setTextColor(onPill);
        mPreviewRailItem1.setTextColor(secondary);
        mPreviewRailItem2.setTextColor(secondary);

        mPreviewSearch.setBackground(roundedRect(surface10, 12f * dp, 0, 0));
        mPreviewSearch.setTextColor(secondary);

        mPreviewCard1.setBackground(roundedRect(mCardBackground, 8f * dp, Math.round(2f * dp), pillBg));
        mPreviewCard2.setBackground(roundedRect(mCardBackground, 8f * dp, 0, 0));
        mPreviewThumb1.setBackground(roundedRect(mBrand, 6f * dp, 0, 0));
        mPreviewThumb2.setBackground(roundedRect(surface10, 6f * dp, 0, 0));
        mPreviewProgress.setBackgroundColor(mAccent);
        mPreviewCard1Title.setTextColor(light ? primary : Color.WHITE);
        mPreviewCard1Sub.setTextColor(secondary);
        mPreviewCard2Title.setTextColor(light ? primary : Color.WHITE);
        mPreviewCard2Sub.setTextColor(secondary);

        // Too long for a line (with its stops), it wraps at a comma, not in a color: a break allowed after each (zero width)
        mCodeBadge.setText(mTheme.encode().replace(",", ",​"));
        boolean badgeFocused = mCodeBadge.hasFocus();
        mCodeBadge.setTextColor(badgeFocused ? c.onPill : c.primary);
        // A control of the page: focused, the focused pill as every button; at rest its edge
        mCodeBadge.setBackground(roundedRect(badgeFocused ? c.pill : c.surface10, 8f * dp, badgeFocused ? 0 : Math.round(1f * dp),
                c.border));

        mHexBtn.setText(String.format(Locale.US, "#%06X", mTheme.colors[mSelectedStop] & 0xFFFFFF));

        mAngleSlider.setValue(Math.round(mTheme.angle));
        mAngleValue.setText(Math.round(mTheme.angle) + "°");
        mIntensitySlider.setValue(mTheme.intensity);
        mIntensityValue.setText(mTheme.intensity + "%");

        // Their thumb and fill in the text's color, not the accent (as dark as the background in some schemes)
        for (GradientSliderView slider : new GradientSliderView[] {
                mHueSlider, mSatSlider, mValSlider, mAngleSlider, mIntensitySlider
        }) {
            slider.setAccentColor(c.primary);
            slider.setLightMode(c.light);
        }
        mColorBox.setBorderColor(c.border);

        for (int i = 0; i < mPresetsRow.getChildCount(); i++) {
            View child = mPresetsRow.getChildAt(i);
            Object tag = child.getTag();
            if (tag instanceof Integer) {
                stylePresetDot(child, (Integer) tag, child.hasFocus());
            }
        }

        // Shown only: hidden, it's kept as built (up to 64 dots), not styled again at each step of a slider
        for (int r = 0; accentSlot && r < mAccentGrid.getChildCount(); r++) {
            LinearLayout row = (LinearLayout) mAccentGrid.getChildAt(r);
            for (int i = 0; i < row.getChildCount(); i++) {
                View dot = row.getChildAt(i);
                styleAccentDot(dot, (Integer) dot.getTag(), dot.hasFocus());
            }
        }

        rebuildStopsRow();
        renderButtonStates();
    }

    private void renderButtonStates() {
        Chrome c = chrome();

        styleTogglePill(mModeDark, !mTheme.light, mModeDark.hasFocus(), c);
        styleTogglePill(mModeLight, mTheme.light, mModeLight.hasFocus(), c);
        styleTogglePill(mKindGradient, !mTheme.flat, mKindGradient.hasFocus(), c);
        styleTogglePill(mKindFlat, mTheme.flat, mKindFlat.hasFocus(), c);

        // A flat theme's colors, as its buttons: its swatch, its name, and at the end the check of the one edited (the color box and
        // Hex act on it), as Dark or Light's (see styleTogglePill), clear of the swatch. Its room kept when it isn't the one.
        int swatchSize = Math.round(14f * c.dp);
        int checkSize = Math.round(ModernDialogLook.CHECK_SIZE_DP * c.dp);
        for (int i = 0; i < mFlatSlots.length; i++) {
            TextView slot = mFlatSlots[i];
            boolean focused = slot.hasFocus();
            int fg = focused ? c.onPill : c.primary;
            slot.setBackground(roundedRect(focused ? c.pill : c.surface10, 8f * c.dp, 0, 0));
            slot.setTextColor(fg);
            Drawable swatch = new ColorDotDrawable(this, mTheme.colors[Math.min(i, mTheme.colors.length - 1)],
                    ModernColorScheme.borderSubtle(focused != c.light), Math.round(c.dp), 0, 0, 0);
            swatch.setBounds(0, 0, swatchSize, swatchSize);
            Drawable check = ContextCompat.getDrawable(this, R.drawable.modern_ic_check);

            if (check != null) {
                check = DrawableCompat.wrap(check.mutate());
                DrawableCompat.setTint(check, i == mSelectedStop ? fg : Color.TRANSPARENT);
                check.setBounds(0, 0, checkSize, checkSize);
            }

            TextViewCompat.setCompoundDrawablesRelative(slot, swatch, null, check, null);
            slot.setCompoundDrawablePadding(Math.round(ModernDialogLook.CHECK_GAP_DP * c.dp));
        }

        // Apply among them: an ordinary button, filled only when it has the focus (in the accent, it was as white as the focus
        // in some schemes, e.g. Dark Grey (monochrome)'s light grey)
        for (TextView btn : new TextView[] {mAddStop, mRemoveStop, mHexBtn, mSurpriseBtn, mEnterCodeBtn, mCopyCodeBtn, mResetBtn,
                mApplyBtn}) {
            boolean focused = btn.hasFocus();
            int fg = focused ? c.onPill : c.primary;
            btn.setBackground(roundedRect(focused ? c.pill : c.surface10, 8f * c.dp, 0, 0));
            btn.setTextColor(fg);
            if (btn == mSurpriseBtn) {
                TextViewCompat.setCompoundDrawableTintList(btn, ColorStateList.valueOf(fg));
            }
        }
    }

    /**
     * The editor's own controls: in the look of the scheme in use (its tone, its focus), whatever the theme edited, which only
     * the preview shows. Picking Light, or a near-black background, doesn't restyle or hide what's being used. Their marks are
     * the tone's neutral colors, never the accent, which in some schemes is as light as the focus (Dark Grey (monochrome)) or as
     * dark as the background (Aurora): the focus is the focused pill (white, dark in a light scheme, as in the settings), what's
     * picked has a check.
     */
    private static final class Chrome {
        boolean light;
        float dp;
        int primary;
        int secondary;
        int surface10;
        int pill;
        int onPill;
        int border;
        /**
         * The check of what's picked: the text's color, a circle with a check of the background's tone in it (see ColorDotDrawable)
         */
        int checkBadge;
        int badgeEdge;
    }

    private Chrome chrome() {
        Chrome c = new Chrome();
        c.light = ModernColorScheme.isLight(this, MainUIData.instance(this).getColorScheme().id);
        c.dp = getResources().getDisplayMetrics().density;
        c.primary = ModernColorScheme.textPrimary(this);
        c.secondary = ModernColorScheme.textSecondary(this);
        c.surface10 = ModernColorScheme.surface10(this);
        c.pill = ModernColorScheme.focusedPill(this);
        c.onPill = ModernColorScheme.onFocusedPill(this);
        c.border = ModernColorScheme.borderSubtle(c.light);
        c.checkBadge = c.primary;
        c.badgeEdge = c.light ? Color.WHITE : 0xFF141414;
        return c;
    }

    /**
     * One of a group, one of them picked (Dark or Light, Gradient or Flat): the focused pill when focused (see Chrome), the check
     * before its name when picked, as the settings' radio rows. The check's room is kept when it isn't picked (an invisible one),
     * and the check and the name are centered together (see centerWithCheck), so the name stays where it is.
     */
    private void styleTogglePill(TextView btn, boolean selected, boolean focused, Chrome c) {
        int fg = focused ? c.onPill : c.primary;
        btn.setBackground(roundedRect(focused ? c.pill : c.surface10, 8f * c.dp, 0, 0));
        btn.setTextColor(fg);
        Drawable check = ContextCompat.getDrawable(this, R.drawable.modern_ic_check);

        if (check != null) {
            check = DrawableCompat.wrap(check.mutate());
            DrawableCompat.setTint(check, selected ? fg : Color.TRANSPARENT);
            int size = Math.round(ModernDialogLook.CHECK_SIZE_DP * c.dp);
            check.setBounds(0, 0, size, size);
        }

        TextViewCompat.setCompoundDrawablesRelative(btn, check, null, null, null);
        btn.setCompoundDrawablePadding(Math.round(ModernDialogLook.CHECK_GAP_DP * c.dp));
        centerWithCheck(btn);
    }

    /**
     * The check and the name centered together (see ModernDialogLook.centerWithStartIcon)
     */
    private static void centerWithCheck(TextView btn) {
        float dp = btn.getResources().getDisplayMetrics().density;
        ModernDialogLook.centerWithStartIcon(btn, Math.round((ModernDialogLook.CHECK_SIZE_DP + ModernDialogLook.CHECK_GAP_DP) * dp),
                Math.round(TOGGLE_PADDING_DP * dp));
    }

    private static GradientDrawable roundedRect(int fill, float radius, int strokeWidth, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(radius);
        d.setColor(fill);
        if (strokeWidth > 0 && strokeColor != 0) {
            d.setStroke(strokeWidth, strokeColor);
        }
        return d;
    }
}
