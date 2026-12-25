package com.local.rewardcards;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Regression test for "can't add any more cards": version 1 stored one card per fixed brand slot,
 * so once all four slots were filled the main screen offered no way to add another card.
 *
 * <p>The test seeds the preferences file with the exact layout of that state (four filled slots
 * and a widget assignment), drives the real UI, and checks that a fifth card is saved without
 * touching the existing four. It deliberately uses only raw preference keys and view resource
 * names, so it also compiles against the fixed-slot version, where it fails.
 */
@RunWith(AndroidJUnit4.class)
public final class AddCardRegressionTest {
    private static final String PACKAGE_NAME = "com.local.rewardcards";
    private static final String PREFERENCES_NAME = "local_reward_cards";
    private static final long TIMEOUT_MS = 30_000;
    private static final List<String> LEGACY_SLOTS =
            Arrays.asList("everyday_rewards", "flybuys", "bettys_burgers", "gelatissimo");

    private SharedPreferences preferences;
    private Map<String, ?> savedPreferences;

    @Before
    public void seedFourFilledSlots() {
        preferences = context().getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
        savedPreferences = new HashMap<>(preferences.getAll());
        SharedPreferences.Editor editor = preferences.edit().clear();
        for (int index = 0; index < LEGACY_SLOTS.size(); index++) {
            editor.putString(LEGACY_SLOTS.get(index) + ".value", "93400000000" + index + "1");
            editor.putString(LEGACY_SLOTS.get(index) + ".format", "CODE_128");
        }
        editor.putString("widget.14", "flybuys");
        assertTrue(editor.commit());
    }

    @After
    @SuppressWarnings("unchecked")
    public void restorePreferences() {
        SharedPreferences.Editor editor = preferences.edit().clear();
        for (Map.Entry<String, ?> entry : savedPreferences.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof String string) {
                editor.putString(entry.getKey(), string);
            } else if (value instanceof Integer integer) {
                editor.putInt(entry.getKey(), integer);
            } else if (value instanceof Boolean bool) {
                editor.putBoolean(entry.getKey(), bool);
            } else if (value instanceof Long number) {
                editor.putLong(entry.getKey(), number);
            } else if (value instanceof Float number) {
                editor.putFloat(entry.getKey(), number);
            } else if (value instanceof Set<?> set) {
                editor.putStringSet(entry.getKey(), (Set<String>) set);
            }
        }
        editor.commit();
    }

    @Test
    public void aFifthCardCanBeAddedWhenEveryPresetSlotIsFilled() {
        UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
        Intent launch = new Intent(context(), MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        context().startActivity(launch);

        UiObject2 addCard = device.wait(Until.findObject(By.res(PACKAGE_NAME, "add_card")), TIMEOUT_MS);
        assertNotNull("The main screen offers no way to add a card beyond the filled slots", addCard);
        addCard.click();

        UiObject2 name = device.wait(Until.findObject(By.res(PACKAGE_NAME, "card_name_input")), TIMEOUT_MS);
        assertNotNull("The add-card dialog did not open", name);
        name.setText("Regression Bowling");
        UiObject2 number = device.wait(Until.findObject(By.res(PACKAGE_NAME, "card_number_input")), TIMEOUT_MS);
        assertNotNull(number);
        number.setText("5550001234");
        device.wait(Until.findObject(By.res(PACKAGE_NAME, "card_save")), TIMEOUT_MS).click();
        assertTrue("The add-card dialog did not close after saving",
                device.wait(Until.gone(By.res(PACKAGE_NAME, "card_number_input")), TIMEOUT_MS));

        List<String> ids = Arrays.asList(preferences.getString("card_ids", "").split(","));
        assertEquals("Expected the four existing cards plus the new one: " + ids, 5, ids.size());
        assertEquals(new HashSet<>(LEGACY_SLOTS), new HashSet<>(ids.subList(0, 4)));
        for (int index = 0; index < LEGACY_SLOTS.size(); index++) {
            assertEquals("93400000000" + index + "1", preferences.getString(LEGACY_SLOTS.get(index) + ".value", null));
        }
        String newId = ids.get(4);
        assertEquals("Regression Bowling", preferences.getString(newId + ".name", null));
        assertEquals("5550001234", preferences.getString(newId + ".value", null));
        assertEquals("CODE_128", preferences.getString(newId + ".format", null));
        assertEquals("flybuys", preferences.getString("widget.14", null));
    }

    private static Context context() {
        return InstrumentationRegistry.getInstrumentation().getTargetContext();
    }
}
