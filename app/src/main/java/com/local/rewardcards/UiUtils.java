package com.local.rewardcards;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;

import com.google.zxing.BarcodeFormat;

public final class UiUtils {
    private UiUtils() {
    }

    public static void maximizeBrightness(Activity activity) {
        WindowManager.LayoutParams attributes = activity.getWindow().getAttributes();
        attributes.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL;
        activity.getWindow().setAttributes(attributes);
    }

    public static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    public static TextView text(Context context, String value, float sizeSp, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        view.setTypeface(Typeface.create("sans", bold ? Typeface.BOLD : Typeface.NORMAL));
        view.setLineSpacing(0f, 1.12f);
        return view;
    }

    private static final int BUTTON_MIN_HEIGHT_DP = 48;
    private static final int BUTTON_RADIUS_DP = 12;
    private static final int BUTTON_RIPPLE_ALPHA = 60;
    private static final float PRESS_SCALE = 0.97f;
    private static final long PRESS_MS = 100L;

    /**
     * A rounded button that fills its slot edge to edge, so it lines up with the text and panels around it (the platform
     * button background leaves a 4 dp margin on its left and right). It scales to {@link #PRESS_SCALE} while pressed,
     * and does not scale at all when the system animator duration scale is 0 (reduced motion).
     */
    @SuppressLint("ClickableViewAccessibility") // the touch listener only animates the press and returns false, so clicks and accessibility still work
    public static Button button(Context context, String label, int backgroundColor, int textColor) {
        Button button = new Button(context);
        button.setText(label);
        button.setTextColor(textColor);
        button.setTextSize(14f);
        button.setAllCaps(false);
        button.setTypeface(Typeface.create("sans", Typeface.BOLD));
        button.setStateListAnimator(null);
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(backgroundColor);
        fill.setCornerRadius(dp(context, BUTTON_RADIUS_DP));
        button.setBackground(new RippleDrawable(
                ColorStateList.valueOf(withAlpha(textColor, BUTTON_RIPPLE_ALPHA)), fill, null));
        button.setMinHeight(dp(context, BUTTON_MIN_HEIGHT_DP));
        if (reducedMotion(context)) {
            return button;
        }
        button.setOnTouchListener((view, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN ->
                        view.animate().scaleX(PRESS_SCALE).scaleY(PRESS_SCALE).setDuration(PRESS_MS).start();
                case MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        view.animate().scaleX(1f).scaleY(1f).setDuration(PRESS_MS).start();
                default -> { }
            }
            return false;
        });
        return button;
    }

    private static boolean reducedMotion(Context context) {
        return Settings.Global.getFloat(context.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;
    }

    public static GradientDrawable panelBackground(int fillColor, int strokeColor, float density) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fillColor);
        drawable.setCornerRadius(20f * density);
        drawable.setStroke(Math.max(1, Math.round(density)), strokeColor);
        return drawable;
    }

    /** Accent colours offered when adding or editing a card. */
    public static final int[] ACCENT_CHOICES = {
            0xFFC73E13, 0xFFE65F50, 0xFFE91E63, 0xFF5A2A82,
            0xFF1565C0, 0xFF00796B, 0xFF2E7D32, 0xFFEF6C00,
            0xFF6D4C41, 0xFF37474F,
    };

    public static String formatLabel(BarcodeFormat format) {
        return switch (format) {
            case QR_CODE -> "QR code";
            case EAN_13 -> "EAN-13";
            case EAN_8 -> "EAN-8";
            case UPC_A -> "UPC-A";
            case UPC_E -> "UPC-E";
            case PDF_417 -> "PDF417";
            case DATA_MATRIX -> "Data Matrix";
            case AZTEC -> "Aztec";
            case CODABAR -> "Codabar";
            default -> format.name().replace('_', ' ').replace("CODE", "Code");
        };
    }

    private static final float DARK_BACKGROUND_LUMINANCE = 0.5f;
    private static final float MIN_TEXT_LUMINANCE_ON_DARK = 0.35f;
    private static final float LIGHTEN_STEP = 0.1f;
    private static final int MAX_CHANNEL = 255;

    /** Lightens a dark brand colour until it reads on a dark background; light backgrounds keep it as is. */
    public static int legibleOn(int color, int background) {
        if (Color.luminance(background) >= DARK_BACKGROUND_LUMINANCE) {
            return color;
        }
        int result = color;
        for (float amount = LIGHTEN_STEP; Color.luminance(result) < MIN_TEXT_LUMINANCE_ON_DARK && amount <= 1f;
                amount += LIGHTEN_STEP) {
            result = Color.rgb(
                    towardWhite(Color.red(color), amount),
                    towardWhite(Color.green(color), amount),
                    towardWhite(Color.blue(color), amount));
        }
        return result;
    }

    private static int towardWhite(int channel, float amount) {
        return Math.round(channel + (MAX_CHANNEL - channel) * amount);
    }

    public static int withAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }
}
