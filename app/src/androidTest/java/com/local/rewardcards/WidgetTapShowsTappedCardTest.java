package com.local.rewardcards;

import android.app.ActivityManager;
import android.app.UiAutomation;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.Intent;
import android.view.View;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.Until;

import com.google.zxing.BarcodeFormat;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Regression test for "I tap a card widget and sometimes it shows the last shown card instead of
 * the card in the widget I tapped".
 *
 * <p>It binds two real widgets of this app to two different cards, taps each widget's root view
 * through the same RemoteViews click path a launcher uses, and reads what the screen shows. The
 * card screen is left alive in the background between taps, as it is when the user presses Home.
 */
@RunWith(AndroidJUnit4.class)
public final class WidgetTapShowsTappedCardTest {
    private static final String PACKAGE_NAME = "com.local.rewardcards";
    private static final int HOST_ID = 4242;
    private static final long TIMEOUT_MS = 15_000;
    private static final String BIND_APPWIDGET = "android.permission.BIND_APPWIDGET";

    private final LoyaltyCard cardA = card("Widget Tap Alpha", "ALPHA-0001");
    private final LoyaltyCard cardB = card("Widget Tap Bravo", "BRAVO-0002");

    private AppWidgetHost host;
    private AppWidgetHostView viewA;
    private AppWidgetHostView viewB;
    private int widgetA;
    private int widgetB;

    @Before
    public void bindTwoWidgets() throws Exception {
        finishEveryAppTask();

        CardRepository repository = new CardRepository(context());
        repository.save(cardA);
        repository.save(cardB);

        host = new AppWidgetHost(context(), HOST_ID);
        AppWidgetManager manager = AppWidgetManager.getInstance(context());
        AppWidgetProviderInfo info = null;
        for (AppWidgetProviderInfo candidate : manager.getInstalledProviders()) {
            if (candidate.provider.equals(RewardCardWidgetProvider.componentName(context()))) {
                info = candidate;
            }
        }
        assertNotNull("The app's widget provider is not installed", info);

        UiAutomation automation = InstrumentationRegistry.getInstrumentation().getUiAutomation();
        automation.adoptShellPermissionIdentity(BIND_APPWIDGET);
        try {
            widgetA = host.allocateAppWidgetId();
            widgetB = host.allocateAppWidgetId();
            assertTrue(manager.bindAppWidgetIdIfAllowed(widgetA, info.provider));
            assertTrue(manager.bindAppWidgetIdIfAllowed(widgetB, info.provider));
        } finally {
            automation.dropShellPermissionIdentity();
        }
        repository.assignWidget(widgetA, cardA.id());
        repository.assignWidget(widgetB, cardB.id());

        AppWidgetProviderInfo providerInfo = info;
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            host.startListening();
            viewA = host.createView(context(), widgetA, providerInfo);
            viewB = host.createView(context(), widgetB, providerInfo);
        });
        RewardCardWidgetProvider.updateAppWidget(context(), manager, widgetA);
        RewardCardWidgetProvider.updateAppWidget(context(), manager, widgetB);
        waitForWidgetToShow(viewA, cardA);
        waitForWidgetToShow(viewB, cardB);
    }

    @After
    public void cleanUp() {
        if (host != null) {
            host.deleteAppWidgetId(widgetA);
            host.deleteAppWidgetId(widgetB);
            host.stopListening();
            host.deleteHost();
        }
        CardRepository repository = new CardRepository(context());
        repository.deleteWidget(widgetA);
        repository.deleteWidget(widgetB);
        repository.delete(cardA.id());
        repository.delete(cardB.id());
        finishEveryAppTask();
    }

    @Test
    public void tappingAWidgetWhileAnotherCardIsStillOpenShowsTheTappedCard() {
        UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());

        tap(viewA);
        assertShows(device, cardA, cardB, "first tap on widget A");
        goHome(device);

        tap(viewB);
        assertShows(device, cardB, cardA, "tap on widget B after A was left open behind Home");
        goHome(device);

        tap(viewA);
        assertShows(device, cardA, cardB, "tap on widget A again after B was left open behind Home");
    }

    /**
     * Pins the cost of CLEAR_TASK: a widget tap finishes the main screen when it is in the app's
     * task, so closing the card leaves the app instead of returning to the main screen.
     */
    @Test
    public void closingAWidgetCardWhileTheMainScreenWasBehindHomeLeavesTheApp() {
        UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
        context().startActivity(new Intent(context(), MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        assertNotNull("The main screen did not open",
                device.wait(Until.findObject(By.res(PACKAGE_NAME, "add_card")), TIMEOUT_MS));
        goHome(device);

        tap(viewA);
        assertShows(device, cardA, cardB, "tap on widget A with the main screen behind Home");
        device.pressBack();

        assertTrue("Closing the card returned to the app instead of Home",
                device.wait(Until.gone(By.pkg(PACKAGE_NAME)), TIMEOUT_MS));
    }

    /** pressHome can return while the app is still on screen, and the main screen lists both cards. */
    private static void goHome(UiDevice device) {
        device.pressHome();
        assertTrue("Home did not replace the app", device.wait(Until.gone(By.pkg(PACKAGE_NAME)), TIMEOUT_MS));
    }

    private void assertShows(UiDevice device, LoyaltyCard expected, LoyaltyCard other, String step) {
        boolean shown = device.wait(Until.hasObject(By.text(expected.name())), TIMEOUT_MS);
        assertTrue(step + ": expected the screen to show " + expected.name()
                + (device.hasObject(By.text(other.name())) ? " but it shows " + other.name() : ""), shown);
        assertTrue(step + ": the screen also shows " + other.name(), !device.hasObject(By.text(other.name())));
    }

    private void tap(AppWidgetHostView view) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            View root = view.findViewById(R.id.widget_root);
            assertNotNull("The widget has not been drawn", root);
            assertTrue(root.performClick());
        });
    }

    private void waitForWidgetToShow(AppWidgetHostView view, LoyaltyCard card) throws InterruptedException {
        long deadline = System.currentTimeMillis() + TIMEOUT_MS;
        while (System.currentTimeMillis() < deadline) {
            boolean[] ready = {false};
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                android.widget.TextView title = view.findViewById(R.id.widget_title);
                ready[0] = title != null && card.name().contentEquals(title.getText());
            });
            if (ready[0]) {
                return;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("The widget for " + card.name() + " was not populated");
    }

    private static void finishEveryAppTask() {
        ActivityManager manager = context().getSystemService(ActivityManager.class);
        for (ActivityManager.AppTask task : manager.getAppTasks()) {
            task.finishAndRemoveTask();
        }
    }

    private static LoyaltyCard card(String name, String value) {
        return new LoyaltyCard(LoyaltyCard.newId(), name, 0xFF1565C0, value, BarcodeFormat.CODE_128);
    }

    private static Context context() {
        return InstrumentationRegistry.getInstrumentation().getTargetContext();
    }
}
