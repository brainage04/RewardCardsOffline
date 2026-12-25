package com.local.rewardcards;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.google.zxing.BarcodeFormat;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** The app follows the device's dark mode: a night device gets the dark palette, a day device the light one. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public final class SystemDarkModeTest {
    private static final String TITLE = "Reward cards";
    private static final float DARK = 0.2f;
    private static final float LIGHT = 0.8f;
    private static final float MIN_BRAND_TEXT_LUMINANCE = 0.3f;
    private static final String CARD_NAME = "Slate Club";
    private static final int SLATE = 0xFF37474F;

    @Test
    @Config(qualifiers = "night")
    public void nightDeviceShowsDarkPageWithLightText() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();

        assertTrue(Color.luminance(windowBackground(activity)) < DARK);
        assertFalse("light status bar icons would vanish on a dark page", lightStatusBar(activity));
        assertTrue(Color.luminance(title(activity).getCurrentTextColor()) > LIGHT);
    }

    @Test
    @Config(qualifiers = "notnight")
    public void dayDeviceShowsLightPageWithDarkText() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();

        assertTrue(Color.luminance(windowBackground(activity)) > LIGHT);
        assertTrue(lightStatusBar(activity));
        assertTrue(Color.luminance(title(activity).getCurrentTextColor()) < DARK);
    }

    @Test
    @Config(qualifiers = "night")
    public void darkBrandColourStaysReadableOnNightPanel() {
        saveCard();
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();

        assertTrue(Color.luminance(findText(activity.getWindow().getDecorView(), CARD_NAME).getCurrentTextColor())
                > MIN_BRAND_TEXT_LUMINANCE);
    }

    @Test
    @Config(qualifiers = "night")
    public void barcodePageStaysWhiteOnNightDevice() {
        Intent intent = new Intent(RuntimeEnvironment.getApplication(), FullscreenCardActivity.class)
                .putExtra(FullscreenCardActivity.EXTRA_CARD_ID, saveCard().id());
        FullscreenCardActivity activity = Robolectric.buildActivity(FullscreenCardActivity.class, intent).setup().get();

        assertEquals(Color.WHITE, windowBackground(activity));
        assertTrue("dark status bar icons stay visible on the white page", lightStatusBar(activity));
    }

    private static LoyaltyCard saveCard() {
        LoyaltyCard card = new LoyaltyCard("slate", CARD_NAME, SLATE, "0012345678901", BarcodeFormat.CODE_128);
        new CardRepository(RuntimeEnvironment.getApplication()).save(card);
        return card;
    }

    private static boolean lightStatusBar(Activity activity) {
        TypedValue value = new TypedValue();
        assertTrue(activity.getTheme().resolveAttribute(android.R.attr.windowLightStatusBar, value, true));
        return value.data != 0;
    }

    private static int windowBackground(Activity activity) {
        TypedValue value = new TypedValue();
        assertTrue(activity.getTheme().resolveAttribute(android.R.attr.windowBackground, value, true));
        return value.data;
    }

    private static TextView title(Activity activity) {
        TextView found = findText(activity.getWindow().getDecorView(), TITLE);
        assertNotNull("screen shows the '" + TITLE + "' heading", found);
        return found;
    }

    private static TextView findText(View view, String text) {
        if (view instanceof TextView textView && text.contentEquals(textView.getText())) {
            return textView;
        }
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView found = findText(group.getChildAt(i), text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
