package com.local.rewardcards.baselineprofile;

import androidx.benchmark.macro.BaselineProfileMode;
import androidx.benchmark.macro.CompilationMode;
import androidx.benchmark.macro.StartupMode;
import androidx.benchmark.macro.StartupTimingMetric;
import androidx.benchmark.macro.junit4.MacrobenchmarkRule;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.LargeTest;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;

import org.junit.FixMethodOrder;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.MethodSorters;

import java.io.IOException;
import java.util.Collections;

import kotlin.Unit;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
@LargeTest
public final class StartupBenchmark {
    private static final String PACKAGE_NAME = "com.local.rewardcards";
    private static final long UI_TIMEOUT_MILLIS = 5_000L;

    @Rule
    public final MacrobenchmarkRule benchmarkRule = new MacrobenchmarkRule();

    @Test
    public void coldStartNoCompilation() throws IOException {
        prepareSavedCard();
        measureColdStart(new CompilationMode.None());
    }

    @Test
    public void coldStartWithBaselineProfile() throws IOException {
        prepareSavedCard();
        measureColdStart(new CompilationMode.Partial(BaselineProfileMode.Require));
    }

    private void prepareSavedCard() throws IOException {
        UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
        device.executeShellCommand("am force-stop " + PACKAGE_NAME);
        device.executeShellCommand(
                "am start -W -n " + PACKAGE_NAME + "/.MainActivity");
        assertTrue(device.wait(
                Until.hasObject(By.text("Reward cards")),
                UI_TIMEOUT_MILLIS));

        if (!device.hasObject(By.text("Open full screen"))) {
            UiObject2 addCard = device.wait(
                    Until.findObject(By.res(PACKAGE_NAME, "add_card")),
                    UI_TIMEOUT_MILLIS);
            assertNotNull(addCard);
            addCard.click();

            UiObject2 name = device.wait(
                    Until.findObject(By.res(PACKAGE_NAME, "card_name_input")),
                    UI_TIMEOUT_MILLIS);
            assertNotNull(name);
            name.setText("Benchmark");
            UiObject2 input = device.wait(
                    Until.findObject(By.res(PACKAGE_NAME, "card_number_input")),
                    UI_TIMEOUT_MILLIS);
            assertNotNull(input);
            input.setText("9340000000001");

            UiObject2 save = device.wait(
                    Until.findObject(By.res(PACKAGE_NAME, "card_save")),
                    UI_TIMEOUT_MILLIS);
            assertNotNull(save);
            save.click();
            assertTrue(device.wait(
                    Until.hasObject(By.text("Open full screen")),
                    UI_TIMEOUT_MILLIS));
        }
        device.executeShellCommand("am force-stop " + PACKAGE_NAME);
    }

    private void measureColdStart(CompilationMode compilationMode) {
        benchmarkRule.measureRepeated(
                PACKAGE_NAME,
                Collections.singletonList(new StartupTimingMetric()),
                compilationMode,
                StartupMode.COLD,
                10,
                scope -> {
                    scope.pressHome();
                    return Unit.INSTANCE;
                },
                scope -> {
                    scope.startActivityAndWait();
                    return Unit.INSTANCE;
                });
    }
}
