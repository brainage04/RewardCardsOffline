package com.local.rewardcards.baselineprofile;

import androidx.benchmark.macro.BaselineProfileConfig;
import androidx.benchmark.macro.MacrobenchmarkScope;
import androidx.benchmark.macro.junit4.BaselineProfileRule;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.LargeTest;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;

import org.junit.FixMethodOrder;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.MethodSorters;

import kotlin.Unit;
import kotlin.jvm.functions.Function1;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
@LargeTest
public final class BaselineProfileGenerator {
    private static final String PACKAGE_NAME = "com.local.rewardcards";
    private static final long UI_TIMEOUT_MILLIS = 5_000L;

    @Rule
    public final BaselineProfileRule baselineProfileRule = new BaselineProfileRule();

    @Test
    public void aGenerateCriticalUserJourneys() {
        collect(false, scope -> {
            scope.pressHome();
            scope.startActivityAndWait();

            UiDevice device = scope.getDevice();
            if (!device.wait(Until.hasObject(By.text("Open full screen")), UI_TIMEOUT_MILLIS)) {
                UiObject2 addCard = device.wait(
                        Until.findObject(By.res(PACKAGE_NAME, "add_card")),
                        UI_TIMEOUT_MILLIS);
                assertNotNull(addCard);
                addCard.click();
                UiObject2 name = device.wait(
                        Until.findObject(By.res(PACKAGE_NAME, "card_name_input")),
                        UI_TIMEOUT_MILLIS);
                assertNotNull(name);
                name.setText("Baseline");
                UiObject2 number = device.wait(
                        Until.findObject(By.res(PACKAGE_NAME, "card_number_input")),
                        UI_TIMEOUT_MILLIS);
                assertNotNull(number);
                number.setText("9340000000001");

                UiObject2 save = device.wait(
                        Until.findObject(By.res(PACKAGE_NAME, "card_save")),
                        UI_TIMEOUT_MILLIS);
                assertNotNull(save);
                save.click();
            }

            UiObject2 openFullscreen = device.wait(
                    Until.findObject(By.text("Open full screen")),
                    UI_TIMEOUT_MILLIS);
            assertNotNull(openFullscreen);
            openFullscreen.click();
            assertTrue(device.wait(
                    Until.hasObject(By.textContains("Maximum brightness")),
                    UI_TIMEOUT_MILLIS));
            device.pressBack();
            return Unit.INSTANCE;
        });
    }

    @Test
    public void bGenerateStartup() {
        collect(true, scope -> {
            scope.pressHome();
            scope.startActivityAndWait();
            return Unit.INSTANCE;
        });
    }

    private void collect(
            boolean includeInStartupProfile,
            Function1<MacrobenchmarkScope, Unit> profileBlock) {
        BaselineProfileConfig config = new BaselineProfileConfig.Builder(PACKAGE_NAME, profileBlock)
                .setIncludeInStartupProfile(includeInStartupProfile)
                .setMaxIterations(15)
                .setStableIterations(3)
                .build();
        baselineProfileRule.collectWithResults(config);
    }
}
