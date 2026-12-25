package com.local.rewardcards;

import android.appwidget.AppWidgetManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class WidgetPinnedReceiver extends BroadcastReceiver {
    public static final String EXTRA_CARD_ID = "card_id";

    @Override
    public void onReceive(Context context, Intent intent) {
        int appWidgetId = intent.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID);
        String cardId = intent.getStringExtra(EXTRA_CARD_ID);
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID || cardId == null) {
            return;
        }

        CardRepository repository = new CardRepository(context);
        if (repository.get(cardId) == null) {
            return;
        }
        if (repository.widgetCardId(appWidgetId) == null) {
            repository.assignWidget(appWidgetId, cardId);
        }
        repository.clearPendingWidgetCard();
        RewardCardWidgetProvider.updateAppWidget(
                context,
                AppWidgetManager.getInstance(context),
                appWidgetId);
    }
}
