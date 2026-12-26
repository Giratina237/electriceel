package com.liskovsoft.smartyoutubetv2.tv.ui.modern.common;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.view.View;

import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.drawable.DrawableCompat;

import com.liskovsoft.smartyoutubetv2.common.misc.Skins;
import com.liskovsoft.smartyoutubetv2.common.prefs.CustomTheme;
import com.liskovsoft.smartyoutubetv2.common.prefs.GradientThemes;
import com.liskovsoft.smartyoutubetv2.common.prefs.GradientThemes.GradientTheme;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Color scheme of the modern interface (User interface > Theme), see values/modern_schemes.xml.
 * Layouts read the scheme through theme attributes, code through these helpers.
 */
public final class ModernColorScheme {
    /**
     * Discord's opacity mix of its client themes: the gradient's color mix of Appearance, 0.5 the one of its screenshot we took
     * the layers from (from 0.3: the brightest, to 1)
     */
    private static final float LAYER_MIX = 0.5f;
    /**
     * Discord's subtle border (border-subtle, app-frame-border): light grey at 12% on dark themes, black at 12% on light ones
     */
    private static final int BORDER_SUBTLE_DARK = 0x1F97979F;
    private static final int BORDER_SUBTLE_LIGHT = 0x1F000000;

    /**
     * The surfaces of a gradient scheme, as Discord stacks the panels of its client themes: each shows the gradient of the whole
     * window under black (dark themes) or white (light themes), less the higher the surface. Only the scrim differs, the gradient
     * stays one across the screen. Discord's dark client themes: base + mix * 0.4 * factor; light client themes: Discord's
     * light custom-client-theme opacities.<br/>
     * What scrolls (the cards and rows) keeps its colors over them, as Discord's items over its panels.
     */
    public enum Layer {
        /**
         * Discord: the bars over the message box (reply, thread)
         */
        LOWEST(0.54f, 0.9f, 0.51f + LAYER_MIX * 0.4f * 0.85f),
        /**
         * Discord: the header of a channel
         */
        LOWER(0.51f, 0.85f, 0.48f + LAYER_MIX * 0.4f * 0.8f),
        LOW(0.48f, 0.8f, 0.45f + LAYER_MIX * 0.4f * 0.75f),
        /**
         * Behind the screens. Discord: the messages.
         */
        CHAT(0.48f, 0.8f, 0.95f * (0.6f + LAYER_MIX * 0.4f)),
        /**
         * The list of the settings' categories. Discord: the list of channels and conversations.
         */
        HIGH(0.45f, 0.75f, 0.42f + LAYER_MIX * 0.4f * 0.7f),
        /**
         * The open side menu. Discord: the server rail, the top bar (app frame).
         */
        HIGHER(0.42f, 0.7f, 0.325f + LAYER_MIX * 0.5f * 0.65f),
        /**
         * Discord: the message box, the user panel, the floating panels
         */
        HIGHEST(0.39f, 0.65f, 1.0f * (0.8f + LAYER_MIX * 0.2f));

        private final float mOpacity;
        private final float mLightOpacity;

        Layer(float base, float factor, float lightOpacity) {
            mOpacity = base + LAYER_MIX * 0.4f * factor;
            mLightOpacity = lightOpacity;
        }

        /**
         * Of the black (dark) or white (light) scrim over the gradient. A custom theme's at its 50% too, its intensity moving it
         * (see CustomTheme#getScrimOpacity).
         */
        public float getOpacity(boolean light) {
            return light ? mLightOpacity : mOpacity;
        }
    }

    private ModernColorScheme() {
    }

    /**
     * Call right after {@code setTheme()} with one of the modern themes.
     */
    public static void apply(Activity activity) {
        apply(activity, ModernStyle.isHybrid() ? R.style.ThemeOverlay_Modern_Hybrid : R.style.ThemeOverlay_Modern_Window);
    }

    /**
     * The screens over the others, the player and the side panels: the colors of the scheme, the window of their theme
     * in every skin (black behind the video, transparent around a panel so the screen that opened it stays visible).
     * Call right after {@code setTheme()}.
     */
    public static void applyKeepingWindow(Activity activity) {
        apply(activity, 0);
    }

    /**
     * Side panels and settings pages (Theme.Modern.Preferences): scheme colors plus light-theme text/panel attributes when active.
     */
    public static void applyPreferences(Activity activity) {
        applyKeepingWindow(activity);

        if (isLight(activity, MainUIData.instance(activity).getColorScheme().id)) {
            activity.getTheme().applyStyle(R.style.ThemeOverlay_Modern_Light, true);
            activity.getTheme().applyStyle(R.style.ThemeOverlay_Modern_Light_Preferences, true);
        }
    }

    /**
     * @param windowOverlayResId the background of the skin behind the cards (window and shelf), 0 to keep the theme's
     */
    private static void apply(Activity activity, int windowOverlayResId) {
        int schemeId = MainUIData.instance(activity).getColorScheme().id;
        applySchemeOverlays(activity, activity.getTheme(), schemeId);

        // Light-theme text, icon, and pill overrides apply to screens with a light background, not the dark player overlay
        if (windowOverlayResId != 0 && isLight(activity, schemeId)) {
            activity.getTheme().applyStyle(R.style.ThemeOverlay_Modern_Light, true);
        }

        // The hybrid skin: the classic background behind the cards. The modern one: its own, set again (a screen taking a
        // picked skin keeps its theme, with the hybrid values, see MotherActivity.showNewThemeBackground)
        if (windowOverlayResId != 0) {
            activity.getTheme().applyStyle(windowOverlayResId, true);
        }

        // The window reads its style from the manifest theme before setTheme(): set the background of the scheme
        TypedArray window = activity.obtainStyledAttributes(new int[] {android.R.attr.windowBackground});
        activity.getWindow().setBackgroundDrawable(window.getDrawable(0));
        window.recycle();

        // A gradient scheme: behind the screens of both skins, not the player's or around a side panel (kept windows)
        Drawable gradient = windowOverlayResId != 0 ? backgroundDrawable(activity) : null;

        if (gradient != null) {
            activity.getWindow().setBackgroundDrawable(gradient);
        }
    }

    /**
     * A screen only the classic look has (its activity and theme, see ModernSkin): the background of the skin (the classic one
     * for the hybrid skin), in the color scheme. Call right after the classic theme is set.
     */
    public static void applyToClassicScreen(Activity activity) {
        applySchemeOverlays(activity, activity.getTheme(), MainUIData.instance(activity).getColorScheme().id);

        // The hybrid skin: the classic background of the scheme, as its own screens
        activity.getTheme().applyStyle(ModernStyle.isHybrid() ? R.style.ThemeOverlay_Modern_Hybrid : R.style.ThemeOverlay_Modern_ClassicScreen, true);

        TypedArray window = activity.obtainStyledAttributes(new int[] {android.R.attr.windowBackground});
        Drawable gradient = layerDrawable(activity, gradient(activity), Layer.CHAT, true);
        activity.getWindow().setBackgroundDrawable(gradient != null ? gradient : window.getDrawable(0));
        window.recycle();
    }

    /**
     * The overlays of a color scheme on a theme: its own (see getOverlayResId); Custom's, see applyCustomScheme
     */
    public static void applySchemeOverlays(Context context, Resources.Theme theme, int colorSchemeId) {
        if (colorSchemeId == CustomTheme.CUSTOM_SCHEME_ID) {
            applyCustomScheme(context.getResources(), theme, MainUIData.instance(context).getCustomTheme());
            return;
        }

        int overlayResId = getOverlayResId(colorSchemeId);

        if (overlayResId > 0) {
            theme.applyStyle(overlayResId, true);
        }
    }

    /**
     * The overlays of a custom theme on a theme: Custom's, and its colors over it (see applyCustomOverlays). In a flat scheme's
     * colors, the scheme's own instead: it's the scheme, as it is (see flatScheme).
     */
    public static void applyCustomScheme(Resources res, Resources.Theme theme, CustomTheme custom) {
        int flatScheme = flatScheme(res, custom);

        if (flatScheme >= 0) {
            theme.applyStyle(getOverlayResId(flatScheme), true);
            return;
        }

        theme.applyStyle(R.style.ThemeOverlay_Modern_Scheme_Gradient_Custom, true);
        applyCustomOverlays(res, theme, custom);
    }

    /**
     * The colors of a custom theme as the theme's, over Custom's overlay: the background and the cards' text area, and the
     * accent, from the hues of its gradient (see CustomTheme#backgroundHueStep, modern_schemes_custom.xml). What reads the theme
     * (the switches, the checkboxes, the panels) and the code (background, accent...) take the same ones.<br/>
     * In the colors of a gradient scheme, the scheme's own instead (see CustomTheme#preset): as tuned for its gradient.
     */
    public static void applyCustomOverlays(Resources res, Resources.Theme theme, CustomTheme custom) {
        GradientTheme preset = custom.preset();

        if (preset != null) {
            theme.applyStyle(getOverlayResId(preset.id), true);
            return;
        }

        int[] base = custom.light ? CustomSchemeOverlays.LIGHT_BASE : CustomSchemeOverlays.DARK_BASE;

        // Flat: its accent from what sets it (a scheme's overlay, a hue step's), then the background and the cards' text area of
        // its background's hue, for what reads them from the theme (its background, drawn in code, is its own: see
        // customLayerDrawable)
        if (custom.flat) {
            theme.applyStyle(nearestAccent(res, custom.light, custom.colors[CustomTheme.FLAT_ACCENT]).overlayResId, true);
            // The scheme's overlay it's taken from sets its other colors too (its logo, its focused card...): Custom's again
            theme.applyStyle(R.style.ThemeOverlay_Modern_Scheme_Custom_Flat_Restore, true);
            theme.applyStyle(base[custom.backgroundHueStep()], true);
            return;
        }
        int[] accent = custom.light ? CustomSchemeOverlays.LIGHT_ACCENT : CustomSchemeOverlays.DARK_ACCENT;
        theme.applyStyle(base[custom.backgroundHueStep()], true);
        theme.applyStyle(accent[custom.accentHueStep()], true);
    }

    /**
     * The modern theme in the colors of a custom theme that isn't the one applied, e.g. the one being edited (see
     * CustomThemeActivity)
     */
    public static Context customThemed(Context context, CustomTheme custom) {
        ContextThemeWrapper themed = new ContextThemeWrapper(context, R.style.Theme_Modern);
        applyCustomScheme(context.getResources(), themed.getTheme(), custom);
        return themed;
    }

    /**
     * The expanded rail (brand) of a custom theme: 30% of an end of its gradient into its background, as the presets' (see
     * gen_gradients.py). Only drawn in code: nothing reads it from the theme. In the colors of a gradient scheme, the scheme's
     * (see applyCustomOverlays). Flat, its side menu's.
     *
     * @param themed in the custom theme's colors (see customThemed)
     */
    public static int customBrand(Context themed, CustomTheme custom) {
        if (custom.flat) {
            return custom.colors[CustomTheme.FLAT_SIDE_MENU];
        }

        if (custom.preset() != null) {
            return color(themed, R.attr.modernBrand, R.color.modern_bg);
        }

        return ColorUtils.blendARGB(background(themed), custom.brandStop(), 0.3f);
    }

    /**
     * The overlay of a color scheme (MainUIData.ColorScheme.id), 0 for none (the default look). Custom's colors go over it, see
     * applySchemeOverlays.
     */
    public static int getOverlayResId(int colorSchemeId) {
        switch (colorSchemeId) {
            case 0:
                return R.style.ThemeOverlay_Modern_Scheme_Teal;
            case 1:
                return R.style.ThemeOverlay_Modern_Scheme_DarkGrey;
            case 2:
                return R.style.ThemeOverlay_Modern_Scheme_Red;
            case 3:
                return R.style.ThemeOverlay_Modern_Scheme_Oled_DarkGrey;
            case 4:
                return R.style.ThemeOverlay_Modern_Scheme_Oled_Teal;
            case 5:
                return R.style.ThemeOverlay_Modern_Scheme_Monochrome;
            case 6:
                return R.style.ThemeOverlay_Modern_Scheme_Blue;
            case 7:
                return R.style.ThemeOverlay_Modern_Scheme_Oled_Blue;
            case 8:
                return R.style.ThemeOverlay_Modern_Scheme_ElectricBlue;
            // The gradients (GradientThemes, modern_schemes_gradient.xml)
            case 20:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_Sunset;
            case 21:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_ChromaGlow;
            case 22:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_Forest;
            case 23:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_CrimsonMoon;
            case 24:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_MidnightIndigo;
            case 25:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_Mars;
            case 26:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_Dusk;
            case 27:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_UnderTheSea;
            case 28:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_RetroStorm;
            case 29:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_NeonNights;
            case 30:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_StrawberryLemonade;
            case 31:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_Aurora;
            case 32:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_Sepia;
            case 33:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_BlueTwilight;
            case 34:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_Synthwave;
            // Ours: a picture instead of the gradient (GradientTheme#imageResId), Electric Blue's colors as a gradient
            case 35:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_Moon;
            case 46:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_ElectricBlueGradient;
            // Light themes (Discord client themes + Memory Lane)
            case 36:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_MintApple;
            case 37:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_CitrusSherbet;
            case 38:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_RetroRaincloud;
            case 39:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_Hanami;
            case 40:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_Sunrise;
            case 41:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_CottonCandy;
            case 42:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_LofiVibes;
            case 43:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_DesertKhaki;
            case 44:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_MemoryLane;
            case CustomTheme.CUSTOM_SCHEME_ID:
                return R.style.ThemeOverlay_Modern_Scheme_Gradient_Custom;
            default:
                return 0;
        }
    }

    public static int background(Context context) {
        return color(context, R.attr.modernBackground, R.color.modern_bg);
    }

    /**
     * The gradient of the scheme (GradientThemes or CustomTheme) when the skin shows one (modern, hybrid), null for the other schemes
     */
    public static GradientTheme gradient(Context context) {
        if (Skins.getAppliedSkinId() == MainUIData.SKIN_CLASSIC) {
            return null;
        }

        return gradient(context, MainUIData.instance(context).getColorScheme().id);
    }

    public static GradientTheme gradient(Context context, int colorSchemeId) {
        if (colorSchemeId == CustomTheme.CUSTOM_SCHEME_ID) {
            CustomTheme custom = MainUIData.instance(context).getCustomTheme();
            // In a flat scheme's colors, the scheme: no gradient, as it (see applyCustomScheme). Flat in other colors, they're
            // drawn in code as the gradient's layers (see customLayerDrawable).
            return flatScheme(context.getResources(), custom) >= 0 ? null : custom.toGradientTheme(R.string.color_scheme_custom);
        }

        return GradientThemes.find(colorSchemeId);
    }

    public static boolean isLight(Context context) {
        if (Skins.getAppliedSkinId() == MainUIData.SKIN_CLASSIC) {
            return false;
        }

        return isLight(context, MainUIData.instance(context).getColorScheme().id);
    }

    public static boolean isLight(Context context, int colorSchemeId) {
        if (colorSchemeId == CustomTheme.CUSTOM_SCHEME_ID) {
            return MainUIData.instance(context).getCustomTheme().light;
        }

        return isLight(colorSchemeId);
    }

    public static boolean isLight(int colorSchemeId) {
        GradientTheme theme = GradientThemes.find(colorSchemeId);
        return theme != null && theme.light;
    }

    /**
     * Behind the screens of a gradient scheme: its gradient as Discord's messages (Layer#CHAT). Null for the other schemes.
     */
    public static Drawable backgroundDrawable(Context context) {
        return layerDrawable(context, gradient(context), Layer.CHAT, false);
    }

    /**
     * Behind the screens of any scheme (e.g. the one focused in the settings, see ModernDialogPageView): its gradient
     * (Layer#CHAT), or the background of its screens in the skin (see shelfBackground): in the hybrid skin the scheme's classic
     * one, e.g. Electric Blue's navy, not the modern background. The scheme in use looks as the screens behind the page do.
     */
    public static Drawable backgroundDrawable(Context context, int colorSchemeId) {
        Drawable layer = layerDrawable(context, gradient(context, colorSchemeId), Layer.CHAT, false);
        return layer != null ? layer : new ColorDrawable(shelfBackground(themed(context, colorSchemeId)));
    }

    /**
     * A surface of a gradient scheme over the screen (e.g. the open side menu): the layer as its background, the gradient
     * spanning the window, so it stays still under the view (see Layer).
     *
     * @return false for the other schemes: the view is left as it is
     */
    public static boolean setLayerBackground(View view, Layer layer) {
        return setLayerBackground(view, gradient(view.getContext()), layer);
    }

    /**
     * As {@link #setLayerBackground(View, Layer)} for any scheme (e.g. the one focused in the settings): the other schemes
     * clear the view's background
     */
    public static boolean setLayerBackground(View view, int colorSchemeId, Layer layer) {
        if (!setLayerBackground(view, gradient(view.getContext(), colorSchemeId), layer)) {
            view.setBackground(null);
            return false;
        }

        return true;
    }

    private static boolean setLayerBackground(View view, GradientTheme gradient, Layer layer) {
        Drawable drawable = layerDrawable(view.getContext(), gradient, layer, false);

        if (drawable == null) {
            return false;
        }

        view.setBackground(drawable);
        ModernGradientDrawable.anchorToWindow(view);
        return true;
    }

    /**
     * Live preview drawable for an unsaved {@link CustomTheme} (e.g. inside the custom theme editor).
     */
    public static ModernGradientDrawable customLayerDrawable(Context context, CustomTheme customTheme, Layer layer) {
        return customLayerDrawable(context, customTheme, layer, 0);
    }

    /**
     * As {@link #customLayerDrawable(Context, CustomTheme, Layer)}, with round corners (e.g. a floating panel of the editor)
     */
    public static ModernGradientDrawable customLayerDrawable(Context context, CustomTheme customTheme, Layer layer, float cornerRadius) {
        return customLayerDrawable(context, customTheme.toGradientTheme(R.string.color_scheme_custom), customTheme, layer, false,
                cornerRadius);
    }

    /**
     * A floating panel of a gradient scheme (e.g. a dialog, see ModernDialogLook): the layer, with round corners, the gradient
     * spanning the panel. Null for the other schemes.
     */
    public static Drawable layerDrawable(Context context, Layer layer, float cornerRadius) {
        return layerDrawable(context, gradient(context), layer, false, cornerRadius);
    }

    /**
     * The edge of a panel over another of a gradient scheme, as Discord's
     */
    public static int borderSubtle(Context context) {
        return borderSubtle(isLight(context));
    }

    /**
     * As {@link #borderSubtle(Context)}, in a tone that may not be the scheme's (e.g. of the custom theme edited)
     */
    public static int borderSubtle(boolean light) {
        return light ? BORDER_SUBTLE_LIGHT : BORDER_SUBTLE_DARK;
    }

    private static ModernGradientDrawable layerDrawable(Context context, GradientTheme gradient, Layer layer, boolean forceDark) {
        return layerDrawable(context, gradient, layer, forceDark, 0);
    }

    private static ModernGradientDrawable layerDrawable(Context context, GradientTheme gradient, Layer layer, boolean forceDark,
                                                        float cornerRadius) {
        if (gradient == null) {
            return null;
        }

        if (gradient.id == CustomTheme.CUSTOM_SCHEME_ID) {
            return customLayerDrawable(context, gradient, MainUIData.instance(context).getCustomTheme(), layer, forceDark, cornerRadius);
        }

        boolean light = gradient.light && !forceDark;
        int scrim = light ? Color.WHITE : Color.BLACK;
        return new ModernGradientDrawable(context.getResources(), gradient,
                Color.argb(Math.round(255 * layer.getOpacity(light)), Color.red(scrim), Color.green(scrim), Color.blue(scrim)),
                cornerRadius);
    }

    private static ModernGradientDrawable customLayerDrawable(Context context, GradientTheme gradient, CustomTheme custom, Layer layer, boolean forceDark,
                                                              float cornerRadius) {
        if (custom.flat) {
            return flatLayerDrawable(context, gradient, custom, layer, forceDark, cornerRadius);
        }

        boolean light = custom.light && !forceDark;
        float opacity = forceDark ? layer.getOpacity(false) : custom.getScrimOpacity(layer.getOpacity(light));
        int scrim = light ? Color.WHITE : Color.BLACK;
        int scrimColor = opacity <= 0f ? 0
                : Color.argb(Math.round(255 * opacity), Color.red(scrim), Color.green(scrim), Color.blue(scrim));
        return new ModernGradientDrawable(context.getResources(), gradient, scrimColor, cornerRadius);
    }

    /**
     * A layer of a flat custom theme, as the flat schemes draw it, its colors as they are: the open side menu its side menu's,
     * a floating panel (a dialog) its background under the surface's white (black when light, see ModernDialogLook), the others
     * its background. Over a classic screen (forceDark), a light one under the dark layers' black, as a gradient.
     */
    private static ModernGradientDrawable flatLayerDrawable(Context context, GradientTheme gradient, CustomTheme custom, Layer layer,
                                                            boolean forceDark, float cornerRadius) {
        int background = custom.colors[CustomTheme.FLAT_BACKGROUND];
        int color = layer == Layer.HIGHER ? custom.colors[CustomTheme.FLAT_SIDE_MENU]
                : layer == Layer.HIGHEST ? ColorUtils.compositeColors(ContextCompat.getColor(context, custom.light
                ? R.color.modern_black_10 : R.color.modern_white_10), background) : background;
        GradientTheme solid = new GradientTheme(gradient.id, gradient.nameResId, custom.light, gradient.angle,
                new int[] {color, color}, new float[] {0f, 1f}, 0);
        int scrimColor = forceDark && custom.light ? Color.argb(Math.round(255 * layer.getOpacity(false)), 0, 0, 0) : 0;
        return new ModernGradientDrawable(context.getResources(), solid, scrimColor, cornerRadius);
    }

    /**
     * The tile of a scheme in the settings (see ModernDialogPageView): its bare gradient (or picture), or its colors on a diagonal (the
     * background into the brand, then the accent)
     */
    public static Drawable swatch(Context context, int colorSchemeId, float cornerRadius) {
        return new ModernGradientDrawable(context.getResources(), tileGradient(context, colorSchemeId), 0, cornerRadius);
    }

    /**
     * A custom theme that's a scheme, exactly (the one picked: where the custom theme editor starts until one is saved, what its
     * Reset goes back to): a gradient scheme's gradient, at its stops and angle and the presets' intensity, which looks as the
     * scheme (see CustomTheme#preset); a flat scheme flat, in its background, side menu and accent, which is the scheme (see
     * flatScheme). Custom: its own theme (the default one until one is saved).
     */
    public static CustomTheme customTheme(Context context, int colorSchemeId) {
        if (colorSchemeId == CustomTheme.CUSTOM_SCHEME_ID) {
            return MainUIData.instance(context).getCustomTheme();
        }

        GradientTheme gradient = gradient(context, colorSchemeId);

        if (gradient != null) {
            return new CustomTheme(gradient.light, gradient.colors, gradient.positions, gradient.angle, CustomTheme.DEFAULT_INTENSITY);
        }

        return CustomTheme.flat(isLight(colorSchemeId), schemeFlatColors(context.getResources(), colorSchemeId),
                CustomTheme.DEFAULT_ANGLE, CustomTheme.DEFAULT_INTENSITY);
    }

    /**
     * A scheme's gradient, or the colors of a flat one (a flat custom theme's too) on a diagonal (the background into the side
     * menu, then the accent)
     */
    private static GradientTheme tileGradient(Context context, int colorSchemeId) {
        CustomTheme custom = colorSchemeId == CustomTheme.CUSTOM_SCHEME_ID ? MainUIData.instance(context).getCustomTheme() : null;
        GradientTheme gradient = gradient(context, colorSchemeId);

        if (gradient != null && (custom == null || !custom.flat)) {
            return gradient;
        }

        int[] colors = custom != null ? custom.colors : schemeFlatColors(context.getResources(), colorSchemeId);
        return new GradientTheme(colorSchemeId, 0, 135, colors, new float[] {0, 0.5f, 1});
    }

    /**
     * An accent a flat custom theme can take: its color, and the overlay that sets it (see #accents)
     */
    public static final class Accent {
        public final int color;
        final int overlayResId;

        Accent(int color, int overlayResId) {
            this.color = color;
            this.overlayResId = overlayResId;
        }
    }

    /**
     * The flat schemes (MainUIData.ColorScheme ids, their order in the settings)
     */
    private static final int[] FLAT_SCHEMES = {8, 0, 4, 2, 1, 3, 5, 6, 7};
    /**
     * The hue where red begins, the rainbow's start (see rainbowOrder): between the pink of the 340° hue step and the red of
     * the 350° one
     */
    private static final float RAINBOW_START = 345f;
    private static List<Accent> sDarkAccents;
    private static List<Accent> sLightAccents;
    private static List<Accent> sDarkAccentGrid;
    private static List<Accent> sLightAccentGrid;
    private static int sAccentGridColumns;
    /**
     * Of each skin, the modern one and the hybrid one (see flatSchemeColors)
     */
    private static final int[][][] sFlatSchemeColors = new int[2][][];

    /**
     * The accents a flat custom theme can take, of its tone: the theme's colors can only come from the app's styles. Each
     * scheme's own (the flat ones are dark), then each hue step's (modern_schemes_custom.xml), each once, in hue order (see
     * rainbowOrder). The editor lays them out in its grid by accentGrid.
     */
    public static synchronized List<Accent> accents(Resources res, boolean light) {
        List<Accent> cached = light ? sLightAccents : sDarkAccents;

        if (cached != null) {
            return cached;
        }

        List<Integer> overlays = new ArrayList<>();

        if (!light) {
            // The accent of the flat schemes without their own (Dark Grey...), the modern theme's, then theirs
            overlays.add(R.style.ThemeOverlay_Modern_Scheme_Custom_Flat_Accent_Default);

            for (int id : FLAT_SCHEMES) {
                overlays.add(getOverlayResId(id));
            }
        } else {
            // A grey of the light tone, as Dark Grey (monochrome)'s light grey is the dark tone's: its accent when switched to
            // light (see toneAccent)
            overlays.add(R.style.ThemeOverlay_Modern_Scheme_Custom_Flat_Accent_LightNeutral);
        }

        for (GradientTheme preset : GradientThemes.getAll()) {
            if (preset.light == light) {
                overlays.add(getOverlayResId(preset.id));
            }
        }

        for (int overlay : light ? CustomSchemeOverlays.LIGHT_ACCENT : CustomSchemeOverlays.DARK_ACCENT) {
            overlays.add(overlay);
        }

        List<Accent> accents = new ArrayList<>();
        Set<Integer> colors = new HashSet<>();

        for (int overlay : overlays) {
            int color = resolveColor(res, overlay, R.attr.modernAccent);

            if (colors.add(color)) {
                accents.add(new Accent(color, overlay));
            }
        }

        Collections.sort(accents, (a, b) -> Float.compare(rainbowOrder(a.color), rainbowOrder(b.color)));
        cached = Collections.unmodifiableList(accents);

        if (light) {
            sLightAccents = cached;
        } else {
            sDarkAccents = cached;
        }

        return cached;
    }

    /**
     * The accents of a tone (see #accents) as the editor's grid of the columns shows them, row by row: sorted across and down,
     * each beside the ones it looks most like (ColorGrid), the app's red first. Laid out once, not as the app starts (the
     * accents themselves are on that path, for a flat custom theme): the editor has it laid out as it opens (see
     * CustomThemeActivity.onCreate). The layout takes a moment, so it's done outside the lock the theme's other calls take; two
     * calls at once lay it out alike, the first kept.
     */
    public static List<Accent> accentGrid(Resources res, boolean light, int columns) {
        synchronized (ModernColorScheme.class) {
            List<Accent> cached = light ? sLightAccentGrid : sDarkAccentGrid;

            if (cached != null && sAccentGridColumns == columns) {
                return cached;
            }
        }

        List<Accent> accents = accents(res, light);
        int[] colors = new int[accents.size()];

        for (int i = 0; i < colors.length; i++) {
            colors[i] = accents.get(i).color;
        }

        List<Accent> grid = new ArrayList<>();

        for (int index : ColorGrid.layout(colors, columns)) {
            grid.add(accents.get(index));
        }

        synchronized (ModernColorScheme.class) {
            if (sAccentGridColumns != columns) {
                sDarkAccentGrid = null;
                sLightAccentGrid = null;
                sAccentGridColumns = columns;
            }

            List<Accent> cached = light ? sLightAccentGrid : sDarkAccentGrid;

            if (cached != null) {
                return cached;
            }

            cached = Collections.unmodifiableList(grid);

            if (light) {
                sLightAccentGrid = cached;
            } else {
                sDarkAccentGrid = cached;
            }

            return cached;
        }
    }

    /**
     * The accent of the tone nearest a color, itself when it's one (see #accents)
     */
    public static Accent nearestAccent(Resources res, boolean light, int color) {
        Accent nearest = null;
        int nearestDistance = Integer.MAX_VALUE;

        for (Accent accent : accents(res, light)) {
            int dr = Color.red(accent.color) - Color.red(color);
            int dg = Color.green(accent.color) - Color.green(color);
            int db = Color.blue(accent.color) - Color.blue(color);
            int distance = dr * dr + dg * dg + db * db;

            if (distance < nearestDistance) {
                nearest = accent;
                nearestDistance = distance;
            }
        }

        return nearest;
    }

    /**
     * The accent of a tone for an accent of the other (a flat theme switched to light or dark, see CustomThemeActivity.setLight):
     * by its hue, not the nearest by RGB (Dark Grey (monochrome)'s light grey came out yellow, the light accent nearest in RGB).
     * Itself when the tone has it; a grey one, the tone's grey; else the tone's of its hue step (modern_schemes_custom.xml).
     */
    public static Accent toneAccent(Resources res, boolean light, int color) {
        List<Accent> accents = accents(res, light);

        for (Accent accent : accents) {
            if (accent.color == color) {
                return accent;
            }
        }

        if (isGrey(color)) {
            for (Accent accent : accents) {
                if (isGrey(accent.color)) {
                    return accent;
                }
            }
        }

        float[] hsl = new float[3];
        ColorUtils.colorToHSL(color, hsl);
        int step = Math.round(hsl[0] / CustomTheme.HUE_STEP) % CustomTheme.HUE_STEPS;
        int overlay = (light ? CustomSchemeOverlays.LIGHT_ACCENT : CustomSchemeOverlays.DARK_ACCENT)[step];
        return nearestAccent(res, light, resolveColor(res, overlay, R.attr.modernAccent));
    }

    /**
     * Without a hue to speak of (see rainbowOrder)
     */
    private static boolean isGrey(int color) {
        float[] hsl = new float[3];
        ColorUtils.colorToHSL(color, hsl);
        return hsl[1] < 0.1f;
    }

    /**
     * The flat scheme a flat custom theme is, in its background, side menu and accent (dark), -1 for none: it looks as the
     * scheme, exactly, its own overlay applied (see applyCustomScheme)
     */
    public static int flatScheme(Resources res, CustomTheme custom) {
        if (!custom.flat || custom.light) {
            return -1;
        }

        int[][] schemes = flatSchemeColors(res);

        for (int i = 0; i < FLAT_SCHEMES.length; i++) {
            if (Arrays.equals(schemes[i], custom.colors)) {
                return FLAT_SCHEMES[i];
            }
        }

        return -1;
    }

    private static synchronized int[][] flatSchemeColors(Resources res) {
        // Of the skin in use: its background differs (see flatColors)
        int skin = ModernStyle.isHybrid() ? 1 : 0;

        if (sFlatSchemeColors[skin] == null) {
            int[][] colors = new int[FLAT_SCHEMES.length][];

            for (int i = 0; i < FLAT_SCHEMES.length; i++) {
                colors[i] = flatColors(res, getOverlayResId(FLAT_SCHEMES[i]));
            }

            sFlatSchemeColors[skin] = colors;
        }

        return sFlatSchemeColors[skin];
    }

    /**
     * A flat scheme's colors (see flatColors), from those made once for the skin in use (its tile is made at each bind)
     */
    private static int[] schemeFlatColors(Resources res, int colorSchemeId) {
        for (int i = 0; i < FLAT_SCHEMES.length; i++) {
            if (FLAT_SCHEMES[i] == colorSchemeId) {
                return Arrays.copyOf(flatSchemeColors(res)[i], CustomTheme.FLAT_COLORS);
            }
        }

        return flatColors(res, getOverlayResId(colorSchemeId));
    }

    /**
     * A flat scheme's background, side menu (brand) and accent, as its screens take them in the skin in use: the modern theme, its
     * overlay over it. The background behind the screens: the modern skin's (modernBackground), the hybrid skin's its classic
     * one (modernShelfBackground, e.g. Electric Blue's navy, see ThemeOverlay.Modern.Hybrid).
     */
    private static int[] flatColors(Resources res, int overlayResId) {
        int background = ModernStyle.isHybrid() ? R.attr.modernShelfBackground : R.attr.modernBackground;
        return new int[] {resolveColor(res, overlayResId, background), resolveColor(res, overlayResId, R.attr.modernBrand),
                resolveColor(res, overlayResId, R.attr.modernAccent)};
    }

    /**
     * A color of the modern theme with an overlay over it
     */
    private static int resolveColor(Resources res, int overlayResId, int attr) {
        Resources.Theme theme = res.newTheme();
        theme.applyStyle(R.style.Theme_Modern, true);

        if (overlayResId != 0) {
            theme.applyStyle(overlayResId, true);
        }

        TypedValue value = new TypedValue();
        theme.resolveAttribute(attr, value, true);

        if (value.type >= TypedValue.TYPE_FIRST_COLOR_INT && value.type <= TypedValue.TYPE_LAST_COLOR_INT) {
            return value.data;
        }

        return ResourcesCompat.getColor(res, value.resourceId, theme);
    }

    /**
     * The order of the accents by the hue of their color, the one ColorGrid starts from: red, orange, yellow, green, cyan, blue,
     * violet, then pink; greys last, darker first. The reds from RAINBOW_START on lead it with those from 0° (#FF0033 at 348° is
     * a red, not a pink).
     */
    private static float rainbowOrder(int color) {
        float[] hsl = new float[3];
        ColorUtils.colorToHSL(color, hsl);

        if (isGrey(color)) {
            return 1000f + hsl[2];
        }

        return hsl[0] >= RAINBOW_START ? hsl[0] - 360f : hsl[0];
    }

    private static CustomTheme activeCustomTheme(Context context) {
        if (Skins.getAppliedSkinId() == MainUIData.SKIN_CLASSIC) {
            return null;
        }

        MainUIData data = MainUIData.instance(context);
        return data.getColorScheme().id == CustomTheme.CUSTOM_SCHEME_ID ? data.getCustomTheme() : null;
    }

    /**
     * The modern theme in the colors of the scheme applied, whatever the context's theme (e.g. a dialog's over a classic
     * screen, see ModernDialogLook)
     */
    public static Context schemeThemed(Context context) {
        return themed(context, MainUIData.instance(context).getColorScheme().id);
    }

    /**
     * The modern theme with the scheme's colors
     */
    private static Context themed(Context context, int colorSchemeId) {
        ContextThemeWrapper themed = new ContextThemeWrapper(context, R.style.Theme_Modern);
        applySchemeOverlays(context, themed.getTheme(), colorSchemeId);
        return themed;
    }

    /**
     * The side panels' theme in the light or the dark tone, whatever the scheme (e.g. a scheme of the other tone previewed on
     * the settings page, see ModernDialogPageView): its text, pill and surface colors, as ModernDialogActivity sets them
     */
    public static Context panelTone(Context context, boolean light) {
        ContextThemeWrapper themed = new ContextThemeWrapper(context, R.style.Theme_Modern_Preferences);

        if (light) {
            themed.getTheme().applyStyle(R.style.ThemeOverlay_Modern_Light, true);
            themed.getTheme().applyStyle(R.style.ThemeOverlay_Modern_Light_Preferences, true);
        }

        return themed;
    }

    /**
     * The text area of a card (hybrid skin): the info field of the classic cards in the scheme.
     */
    public static int cardBackground(Context context, boolean focused) {
        return focused ? color(context, R.attr.cardSelectedBackground, R.color.card_selected_background_white)
                : color(context, R.attr.cardDefaultBackground, R.color.card_default_background_dark);
    }

    /**
     * Behind the cards: the background of the skin, the one of the classic screens in the scheme for the hybrid skin.
     */
    public static int shelfBackground(Context context) {
        return ModernStyle.isHybrid() ? color(context, R.attr.modernShelfBackground, R.color.shelf_background_dark) : background(context);
    }

    /**
     * Expanded rail, like the headers of the classic interface.
     */
    public static int brand(Context context) {
        CustomTheme custom = activeCustomTheme(context);
        return custom != null ? customBrand(context, custom) : color(context, R.attr.modernBrand, R.color.modern_bg);
    }

    /**
     * Watch progress, seek bar, live badge, voice search.
     */
    public static int accent(Context context) {
        return color(context, R.attr.modernAccent, R.color.modern_progress);
    }

    /**
     * Logo of the top bar, 0 when the scheme hides it (OLED).
     */
    public static int logo(Context context) {
        TypedValue value = new TypedValue();

        if (context.getTheme().resolveAttribute(R.attr.modernLogo, value, true)) {
            return value.resourceId;
        }

        return R.mipmap.app_logo_semi_red;
    }

    public static int drawable(Context context, int attr, int defaultResId) {
        TypedValue value = new TypedValue();

        if (context.getTheme().resolveAttribute(attr, value, true) && value.resourceId != 0) {
            return value.resourceId;
        }

        return defaultResId;
    }

    /**
     * Live badge of the tiles (also upcoming and new content): dark red as the classic cards (VideoCardPresenter), in every
     * color scheme.
     */
    public static Drawable liveBackground(Context context) {
        Drawable background = DrawableCompat.wrap(ContextCompat.getDrawable(context, R.drawable.modern_live_bg).mutate());
        DrawableCompat.setTint(background, ContextCompat.getColor(context, R.color.dark_red));
        return background;
    }

    /**
     * Voice search button: the accent while listening, focused or not (it keeps the focus while it listens, see
     * ModernVoiceMic), the focused pill when focused.
     */
    public static Drawable micBackground(Context context) {
        StateListDrawable background = new StateListDrawable();
        background.addState(new int[] {android.R.attr.state_activated}, oval(accent(context)));
        background.addState(new int[] {android.R.attr.state_focused}, oval(focusedPill(context)));
        background.addState(new int[] {}, oval(surface10(context)));
        return background;
    }

    /**
     * Icon of the voice search button (see micBackground): dark or white on the accent while listening, as on the color dots
     * (ColorDotDrawable), the colors of the top bar otherwise (color/modern_top_bar_content).
     */
    public static ColorStateList micTint(Context context) {
        int onAccent = ColorUtils.calculateLuminance(accent(context)) > 0.45 ? 0xFF0F0F0F : Color.WHITE;
        return new ColorStateList(
                new int[][] {{android.R.attr.state_activated}, {android.R.attr.state_focused}, {}},
                new int[] {onAccent, onFocusedPill(context), iconInactive(context)});
    }

    /**
     * Round button that is on or off, of the look of the voice search button (the search filters, on while any is set): the
     * focused pill when focused, the accent while on.
     */
    public static Drawable toggleBackground(Context context) {
        StateListDrawable background = new StateListDrawable();
        background.addState(new int[] {android.R.attr.state_focused}, oval(focusedPill(context)));
        background.addState(new int[] {android.R.attr.state_hovered}, oval(focusedPill(context)));
        background.addState(new int[] {android.R.attr.state_activated}, oval(accent(context)));
        background.addState(new int[] {}, oval(surface10(context)));
        return background;
    }

    public static int textPrimary(Context context) {
        return color(context, R.attr.modernTextPrimary, R.color.modern_text_primary);
    }

    public static int textSecondary(Context context) {
        return color(context, R.attr.modernTextSecondary, R.color.modern_text_secondary);
    }

    public static int textHeaderUnfocused(Context context) {
        return color(context, R.attr.modernTextHeaderUnfocused, R.color.modern_text_header_unfocused);
    }

    public static int iconInactive(Context context) {
        return color(context, R.attr.modernIconInactive, R.color.modern_icon_inactive);
    }

    public static int focusedPill(Context context) {
        return color(context, R.attr.modernFocusedPill, R.color.modern_rail_selected_pill);
    }

    public static int onFocusedPill(Context context) {
        return color(context, R.attr.modernOnFocusedPill, R.color.modern_on_light);
    }

    public static int surface10(Context context) {
        return color(context, R.attr.modernSurface10, R.color.modern_white_10);
    }

    public static int surface20(Context context) {
        return color(context, R.attr.modernSurface20, R.color.modern_white_20);
    }

    public static int focusRing(Context context) {
        return color(context, R.attr.modernFocusRing, R.color.modern_focus_ring);
    }

    private static Drawable oval(int color) {
        GradientDrawable oval = new GradientDrawable();
        oval.setShape(GradientDrawable.OVAL);
        oval.setColor(color);
        return oval;
    }

    private static int color(Context context, int attr, int defaultResId) {
        TypedValue value = new TypedValue();

        if (!context.getTheme().resolveAttribute(attr, value, true)) {
            return ContextCompat.getColor(context, defaultResId);
        }

        if (value.type >= TypedValue.TYPE_FIRST_COLOR_INT && value.type <= TypedValue.TYPE_LAST_COLOR_INT) {
            return value.data;
        }

        return ContextCompat.getColor(context, value.resourceId != 0 ? value.resourceId : defaultResId);
    }
}
