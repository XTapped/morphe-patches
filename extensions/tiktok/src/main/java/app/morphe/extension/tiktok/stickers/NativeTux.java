package app.morphe.extension.tiktok.stickers;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

/** Small reflective factory for TikTok's native Tux widgets. */
final class NativeTux {
    private static final String TAG = "MorpheStickers";

    private NativeTux() {}

    static View createNavigationBar(Activity activity, String title) throws Exception {
        Class<?> navClass = Class.forName("com.bytedance.tux.navigation.TuxNavBar");
        Constructor<?> constructor = navClass.getConstructor(Context.class);
        View nav = (View) constructor.newInstance(activity);

        Class<?> actionsClass = Class.forName("X.0BZx");
        Object actions = actionsClass.getDeclaredConstructor().newInstance();
        try {
            Class<?> helper = Class.forName("X.0kLi");
            Method configure = helper.getMethod(
                    "LIZ", actionsClass, String.class, Activity.class);
            configure.invoke(null, actions, title, activity);
        } catch (Throwable throwable) {
            Log.w(TAG, "Native nav helper unavailable", throwable);
            throw throwable;
        }
        navClass.getMethod("setNavActions", actionsClass).invoke(nav, actions);
        navClass.getMethod("setNavBackground", int.class).invoke(nav, 0);
        navClass.getMethod("LJIIZILJ", boolean.class).invoke(nav, false);
        return nav;
    }

    static TextView createPrimaryButton(Context context, String label) {
        try {
            Class<?> buttonClass = Class.forName("com.bytedance.tux.button.TuxButton");
            Constructor<?> constructor = buttonClass.getConstructor(Context.class);
            Object button = constructor.newInstance(context);
            buttonClass.getMethod("setButtonSize", int.class).invoke(button, 3); // large
            buttonClass.getMethod("setButtonVariant", int.class).invoke(button, 0); // primary
            TextView text = (TextView) button;
            text.setText(label);
            text.setAllCaps(false);
            text.setMaxLines(2);
            text.setEllipsize(null);
            text.setGravity(Gravity.CENTER);
            text.setSingleLine(false);
            text.setPaddingRelative(dp(context, 16), 0, dp(context, 16), 0);
            return text;
        } catch (Throwable throwable) {
            Log.w(TAG, "Falling back to framework primary button", throwable);
            TextView text = new TextView(context);
            text.setText(label);
            text.setAllCaps(false);
            text.setGravity(Gravity.CENTER);
            text.setTypeface(Typeface.DEFAULT_BOLD);
            text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            text.setMaxLines(2);
            text.setPaddingRelative(dp(context, 16), dp(context, 14), dp(context, 16), dp(context, 14));
            TypedValue color = new TypedValue();
            if (context.getTheme().resolveAttribute(android.R.attr.colorAccent, color, true)) {
                text.setBackgroundColor(color.data);
            }
            return text;
        }
    }

    static LinearLayout createPackRow(Context context, String title, String subtitle, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setClickable(true);
        row.setFocusable(true);
        row.setPaddingRelative(dp(context, 16), dp(context, 14), dp(context, 16), dp(context, 14));
        row.setOnClickListener(click);

        LinearLayout textColumn = new LinearLayout(context);
        textColumn.setOrientation(LinearLayout.VERTICAL);
        textColumn.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView titleView = createText(context, title, 16, true);
        TextView subtitleView = createText(context, subtitle, 13, false);
        subtitleView.setAlpha(0.7f);
        textColumn.addView(titleView);
        textColumn.addView(subtitleView);

        TextView chevron = createText(context, "\u203A", 24, false);
        chevron.setGravity(Gravity.CENTER);
        chevron.setAlpha(0.55f);
        LinearLayout.LayoutParams chevronParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chevronParams.setMarginStart(dp(context, 8));
        chevron.setLayoutParams(chevronParams);

        row.addView(textColumn);
        row.addView(chevron);
        return row;
    }

    private static TextView createText(Context context, String value, int sp, boolean bold) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTextColor(StickersTheme.pageBackground(context) == 0xffffffff ? 0xff161823 : 0xffffffff);
        if (bold) view.setTypeface(Typeface.DEFAULT_BOLD);
        return view;
    }

    static int dp(Context context, int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, context.getResources().getDisplayMetrics()));
    }
}
