package app.morphe.extension.tiktok.stickers;

import android.app.Activity;
import android.content.Context;
import android.util.Log;
import android.util.TypedValue;

/** Applies TikTok's native settings theme and resolves theme attributes safely. */
final class StickersTheme {
    private static final String TAG = "MorpheStickers";
    static final int STYLE_SETTINGS_PAGE = 2131886536; // @style/of
    static final int ATTR_PAGE_BACKGROUND = 2131100588; // ?a3k
    private static final int ATTR_OVERLAY_MODE = 2131109156;
    private static final int ATTR_CONTRAST_MODE = 2131109157;
    private static final int STYLE_OVERLAY_ACCENT = 2131887387;
    private static final int STYLE_OVERLAY_ACCENT_ALT = 2131887388;
    private static final int STYLE_OVERLAY_CONTRAST_ON = 2131887389;
    private static final int STYLE_OVERLAY_CONTRAST_OFF = 2131887386;

    private StickersTheme() {}

    static void apply(Activity activity) {
        activity.setTheme(STYLE_SETTINGS_PAGE);
        try {
            Class<?> c05Ad = Class.forName("X.05Ad");
            int mode = ((Number) c05Ad.getMethod("LIZ").invoke(null)).intValue();
            if (mode != 0) {
                Class<?> c056N = Class.forName("X.056N");
                java.lang.reflect.Method resolveAttr = c056N.getMethod(
                        "LIZ", int.class, Context.class);
                Integer overlay = (Integer) resolveAttr.invoke(null, ATTR_OVERLAY_MODE, activity);
                Integer contrast = (Integer) resolveAttr.invoke(null, ATTR_CONTRAST_MODE, activity);
                boolean alt = overlay != null && overlay == -1;
                // Matches AdPersonalizationActivity.setTheme's exact attribute/style mapping.
                boolean useCustomPolarity = contrast == null || contrast == 0;
                activity.getTheme().applyStyle(
                        alt ? STYLE_OVERLAY_ACCENT_ALT : STYLE_OVERLAY_ACCENT, true);
                activity.getTheme().applyStyle(
                        useCustomPolarity ? STYLE_OVERLAY_CONTRAST_ON : STYLE_OVERLAY_CONTRAST_OFF, true);
            }
        } catch (Throwable throwable) {
            Log.w(TAG, "Could not apply TikTok accent overlays", throwable);
        }
        try {
            Class<?> c05AM = Class.forName("X.05AM");
            c05AM.getMethod("LIZ", Context.class).invoke(null, activity);
        } catch (Throwable throwable) {
            Log.w(TAG, "Could not apply TikTok dark mode overlay", throwable);
        }
    }

    static int pageBackground(Context context) {
        try {
            Class<?> c056N = Class.forName("X.056N");
            Integer color = (Integer) c056N.getMethod("LIZJ", int.class, Context.class)
                    .invoke(null, ATTR_PAGE_BACKGROUND, context);
            if (color != null) return color;
        } catch (Throwable ignored) {
            // Fall through to a direct theme attribute lookup.
        }
        TypedValue value = new TypedValue();
        if (context.getTheme().resolveAttribute(ATTR_PAGE_BACKGROUND, value, true)) {
            if (value.resourceId != 0) {
                return context.getColor(value.resourceId);
            }
            return value.data;
        }
        return 0xffffffff;
    }

    static int cardBackground(Context context) {
        TypedValue value = new TypedValue();
        if (context.getTheme().resolveAttribute(android.R.attr.colorBackground, value, true)) {
            if (value.resourceId != 0) return context.getColor(value.resourceId);
            if (value.data != 0) return value.data;
        }
        return pageBackground(context);
    }

    static int textColor(Context context) {
        int background = pageBackground(context);
        int r = (background >> 16) & 0xff;
        int g = (background >> 8) & 0xff;
        int b = background & 0xff;
        int luminance = (r * 299 + g * 587 + b * 114) / 1000;
        return luminance > 140 ? 0xff161823 : 0xffffffff;
    }

    static int secondaryTextColor(Context context) {
        TypedValue value = new TypedValue();
        if (context.getTheme().resolveAttribute(android.R.attr.textColorSecondary, value, true)) {
            if (value.resourceId != 0) return context.getColor(value.resourceId);
            if (value.data != 0) return value.data;
        }
        int color = textColor(context);
        return (color & 0x00ffffff) | 0xb3000000;
    }
}
