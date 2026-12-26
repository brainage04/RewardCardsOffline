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

import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Gelatissimo's staff type a 4-digit code into the till: the editor refuses any other length, and the
 * saved card opens on that code with the barcode one tap away.
 */
@RunWith(AndroidJUnit4.class)
public final class MemberCodeJourneyTest {
    private static final String PACKAGE_NAME = "com.local.rewardcards";
    private static final String PREFERENCES_NAME = "local_reward_cards";
    private static final String CARD_ID = "gelatissimo";
    private static final long TIMEOUT_MS = 30_000;

    private SharedPreferences preferences;
    private Map<String, ?> savedPreferences;
    private UiDevice device;

    @Before
    public void seedGelatissimoWithoutACode() {
        preferences = context().getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
        savedPreferences = new HashMap<>(preferences.getAll());
        assertTrue(preferences.edit().clear()
                .putString("card_ids", CARD_ID)
                .putString(CARD_ID + ".name", "Gelatissimo")
                .putInt(CARD_ID + ".color", 0xFFE91E63)
                .putString(CARD_ID + ".value", "GLTO0TEST42")
                .putString(CARD_ID + ".format", "CODE_128")
                .commit());
        device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
    }

    @After
    public void restorePreferences() {
        SharedPreferences.Editor editor = preferences.edit().clear();
        for (Map.Entry<String, ?> entry : savedPreferences.entrySet()) {
            if (entry.getValue() instanceof String string) {
                editor.putString(entry.getKey(), string);
            } else if (entry.getValue() instanceof Integer integer) {
                editor.putInt(entry.getKey(), integer);
            }
        }
        editor.commit();
    }

    @Test
    public void onlyAFourDigitCodeIsSavedAndTheCardOpensOnIt() {
        context().startActivity(new Intent(context(), MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));

        for (String rejected : new String[] {"12", "123456789"}) {
            openEditor();
            enterCode(rejected);
            device.findObject(By.res(PACKAGE_NAME, "card_save")).click();
            assertNotNull("The editor closed on the code " + rejected,
                    device.wait(Until.findObject(By.res(PACKAGE_NAME, "card_code_input")), TIMEOUT_MS));
            assertNull("The code " + rejected + " was saved", preferences.getString(CARD_ID + ".code", null));
            device.findObject(By.res(PACKAGE_NAME, "card_cancel")).click();
            assertTrue(device.wait(Until.gone(By.res(PACKAGE_NAME, "card_code_input")), TIMEOUT_MS));
        }

        openEditor();
        enterCode("0007");
        device.findObject(By.res(PACKAGE_NAME, "card_save")).click();
        assertTrue(device.wait(Until.gone(By.res(PACKAGE_NAME, "card_code_input")), TIMEOUT_MS));
        assertEquals("0007", preferences.getString(CARD_ID + ".code", null));
        assertEquals("GLTO0TEST42", preferences.getString(CARD_ID + ".value", null));

        openEditor();
        device.wait(Until.findObject(By.res(PACKAGE_NAME, "card_number_input")), TIMEOUT_MS).setText("GLTO0TEST43");
        device.findObject(By.res(PACKAGE_NAME, "card_save")).click();
        assertTrue(device.wait(Until.gone(By.res(PACKAGE_NAME, "card_code_input")), TIMEOUT_MS));
        assertEquals("GLTO0TEST43", preferences.getString(CARD_ID + ".value", null));
        assertEquals("A new number dropped the member code", "0007", preferences.getString(CARD_ID + ".code", null));

        device.wait(Until.findObject(By.text("Open full screen")), TIMEOUT_MS).click();
        assertNotNull("The card did not open on its member code",
                device.wait(Until.findObject(By.text("0007")), TIMEOUT_MS));
        assertTrue(device.hasObject(By.text("MEMBER CODE")));

        device.findObject(By.text("Show barcode")).click();
        assertNotNull("The barcode is not one tap away",
                device.wait(Until.findObject(By.text("SCAN AT THE REGISTER")), TIMEOUT_MS));
        assertTrue(device.wait(Until.hasObject(By.desc("Gelatissimo barcode")), TIMEOUT_MS));

        device.findObject(By.text("Show member code")).click();
        assertNotNull(device.wait(Until.findObject(By.text("MEMBER CODE")), TIMEOUT_MS));
    }

    private void openEditor() {
        UiObject2 edit = device.wait(Until.findObject(By.text("Edit")), TIMEOUT_MS);
        assertNotNull("The main screen has no Edit button", edit);
        edit.click();
    }

    private void enterCode(String code) {
        UiObject2 field = device.wait(Until.findObject(By.res(PACKAGE_NAME, "card_code_input")), TIMEOUT_MS);
        assertNotNull("The editor has no member code field", field);
        field.setText(code);
    }

    private static Context context() {
        return InstrumentationRegistry.getInstrumentation().getTargetContext();
    }
}
