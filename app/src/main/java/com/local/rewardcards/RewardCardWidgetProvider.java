package com.local.rewardcards;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.widget.RemoteViews;

public final class RewardCardWidgetProvider extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int appWidgetId : appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId);
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(
            Context context,
            AppWidgetManager appWidgetManager,
            int appWidgetId,
            Bundle newOptions) {
        updateAppWidget(context, appWidgetManager, appWidgetId);
    }

    @Override
    public void onDeleted(Context context, int[] appWidgetIds) {
        CardRepository repository = new CardRepository(context);
        for (int appWidgetId : appWidgetIds) {
            repository.deleteWidget(appWidgetId);
        }
    }

    public static ComponentName componentName(Context context) {
        return new ComponentName(context, RewardCardWidgetProvider.class);
    }

    public static void refreshAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] widgetIds = manager.getAppWidgetIds(componentName(context));
        for (int widgetId : widgetIds) {
            updateAppWidget(context, manager, widgetId);
        }
    }

    public static void updateAppWidget(Context context, AppWidgetManager manager, int appWidgetId) {
        CardRepository repository = new CardRepository(context);
        String cardId = repository.widgetCardId(appWidgetId);
        LoyaltyCard card = cardId == null ? null : repository.get(cardId);
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_reward_card);

        if (cardId == null) {
            views.setTextViewText(R.id.widget_title, "Reward card");
            views.setTextViewText(R.id.widget_number, "Tap to choose a saved card");
            views.setImageViewResource(R.id.widget_barcode, R.drawable.ic_reward_cards);
            views.setOnClickPendingIntent(R.id.widget_root, configurationIntent(context, appWidgetId));
        } else if (card == null) {
            views.setTextViewText(R.id.widget_title, "Reward card");
            views.setTextViewText(R.id.widget_number, "Card removed • tap to choose another");
            views.setImageViewResource(R.id.widget_barcode, R.drawable.ic_reward_cards);
            views.setOnClickPendingIntent(R.id.widget_root, configurationIntent(context, appWidgetId));
        } else {
            views.setTextViewText(R.id.widget_title, card.name());
            views.setTextColor(R.id.widget_title, card.accentColor());
            views.setTextViewText(R.id.widget_number, card.displayValue());
            try {
                Bitmap barcode = BarcodeRenderer.render(card, 620, 170);
                views.setImageViewBitmap(R.id.widget_barcode, barcode);
            } catch (IllegalArgumentException exception) {
                views.setImageViewResource(R.id.widget_barcode, R.drawable.ic_reward_cards);
                views.setTextViewText(R.id.widget_number, "Could not render • tap to reopen app");
            }
            views.setOnClickPendingIntent(R.id.widget_root, fullscreenIntent(context, appWidgetId, card.id()));
        }

        manager.updateAppWidget(appWidgetId, views);
    }

    private static PendingIntent fullscreenIntent(Context context, int appWidgetId, String cardId) {
        Intent intent = new Intent(context, FullscreenCardActivity.class);
        intent.putExtra(FullscreenCardActivity.EXTRA_CARD_ID, cardId);
        // When the card screen is the root of the app's task, a tap on another widget finds that task (the
        // extras are not part of the intent's identity) and only brings it to the front, so the card from the
        // earlier tap stays on screen. CLEAR_TASK starts a new instance instead. It also finishes MainActivity
        // when that is in the same task, so closing the card then returns to Home.
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return PendingIntent.getActivity(
                context,
                appWidgetId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent configurationIntent(Context context, int appWidgetId) {
        Intent intent = new Intent(context, WidgetConfigActivity.class);
        intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        return PendingIntent.getActivity(
                context,
                appWidgetId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
