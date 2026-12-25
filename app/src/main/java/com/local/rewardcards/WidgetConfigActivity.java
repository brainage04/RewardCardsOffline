package com.local.rewardcards;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class WidgetConfigActivity extends Activity {
    private final Map<Integer, String> choices = new HashMap<>();
    private CardRepository repository;
    private int appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        UiUtils.maximizeBrightness(this);
        setResult(RESULT_CANCELED);
        repository = new CardRepository(this);

        Bundle extras = getIntent().getExtras();
        if (extras != null) {
            appWidgetId = extras.getInt(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID);
        }
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish();
            return;
        }

        List<LoyaltyCard> cards = repository.savedCards();
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int padding = UiUtils.dp(this, 24);
        root.setPadding(padding, padding, padding, padding);

        TextView title = UiUtils.text(this, "Choose a card", 24f, getColor(R.color.ink), true);
        title.setId(R.id.widget_config_title);
        root.addView(title, matchWrap());

        if (cards.isEmpty()) {
            TextView message = UiUtils.text(
                    this,
                    "Save a card in Reward Cards Offline before adding its widget.",
                    15f,
                    getColor(R.color.ink_soft),
                    false);
            message.setId(R.id.widget_config_message);
            LinearLayout.LayoutParams messageParams = matchWrap();
            messageParams.topMargin = UiUtils.dp(this, 12);
            messageParams.bottomMargin = UiUtils.dp(this, 16);
            root.addView(message, messageParams);

            Button openApp = UiUtils.button(this, "Open app", getColor(R.color.button_primary), getColor(R.color.on_button_primary));
            openApp.setOnClickListener(view -> {
                startActivity(new Intent(this, MainActivity.class));
                finish();
            });
            root.addView(openApp, matchWrap());
            setContentView(root);
            return;
        }

        TextView description = UiUtils.text(
                this,
                "The widget renders this barcode directly from local storage.",
                14f,
                getColor(R.color.ink_soft),
                false);
        LinearLayout.LayoutParams descriptionParams = matchWrap();
        descriptionParams.topMargin = UiUtils.dp(this, 6);
        descriptionParams.bottomMargin = UiUtils.dp(this, 12);
        root.addView(description, descriptionParams);

        RadioGroup group = new RadioGroup(this);
        group.setOrientation(RadioGroup.VERTICAL);
        String preferred = repository.pendingWidgetCard();
        if (preferred == null) {
            preferred = repository.widgetCardId(appWidgetId);
        }
        int checkedId = View.NO_ID;
        for (LoyaltyCard card : cards) {
            RadioButton option = new RadioButton(this);
            int id = View.generateViewId();
            option.setId(id);
            option.setText(card.name() + "\n" + card.displayValue());
            option.setTextSize(16f);
            option.setTextColor(getColor(R.color.ink_body));
            option.setPadding(0, UiUtils.dp(this, 8), 0, UiUtils.dp(this, 8));
            choices.put(id, card.id());
            group.addView(option, matchWrap());
            if (card.id().equals(preferred) || (checkedId == View.NO_ID && preferred == null)) {
                checkedId = id;
            }
        }
        if (checkedId == View.NO_ID) {
            checkedId = group.getChildAt(0).getId();
        }
        group.check(checkedId);
        root.addView(group, matchWrap());

        Button save = UiUtils.button(this, "Add widget", getColor(R.color.button_primary), getColor(R.color.on_button_primary));
        save.setOnClickListener(view -> {
            String selected = choices.get(group.getCheckedRadioButtonId());
            if (selected == null) {
                return;
            }
            repository.assignWidget(appWidgetId, selected);
            repository.clearPendingWidgetCard();
            RewardCardWidgetProvider.updateAppWidget(
                    this,
                    AppWidgetManager.getInstance(this),
                    appWidgetId);

            Intent result = new Intent();
            result.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
            setResult(RESULT_OK, result);
            finish();
        });
        LinearLayout.LayoutParams saveParams = matchWrap();
        saveParams.topMargin = UiUtils.dp(this, 18);
        root.addView(save, saveParams);

        setContentView(root);
    }

    @Override
    protected void onDestroy() {
        if (isFinishing() && repository != null) {
            repository.clearPendingWidgetCard();
        }
        super.onDestroy();
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }
}
