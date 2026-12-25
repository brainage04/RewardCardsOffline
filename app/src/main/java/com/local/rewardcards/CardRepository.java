package com.local.rewardcards;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.zxing.BarcodeFormat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Cards live in one private SharedPreferences file:
 * <ul>
 *   <li>{@code card_ids}: the saved card IDs, comma-separated, in display order;</li>
 *   <li>{@code <id>.name}, {@code <id>.color}, {@code <id>.value}, {@code <id>.format}, and
 *       {@code <id>.code} (the short member code, absent when the card has none);</li>
 *   <li>{@code widget.<appWidgetId>}: the card ID a home-screen widget shows.</li>
 * </ul>
 * Version 1 had one fixed slot per {@link CardPreset}, stored as {@code <preset key>.value} and
 * {@code .format} with no list. {@link #migrateFixedSlots()} adopts those slots as cards whose ID
 * is the preset key, so their values and the widgets that point at them stay valid.
 */
public final class CardRepository {
    private static final String PREFERENCES_NAME = "local_reward_cards";
    private static final String CARD_IDS = "card_ids";
    private static final String NAME_SUFFIX = ".name";
    private static final String COLOR_SUFFIX = ".color";
    private static final String VALUE_SUFFIX = ".value";
    private static final String FORMAT_SUFFIX = ".format";
    private static final String CODE_SUFFIX = ".code";
    private static final String WIDGET_PREFIX = "widget.";
    private static final String PENDING_WIDGET_CARD = "pending_widget_card";
    private static final String LEGACY_PENDING_WIDGET_TYPE = "pending_widget_type";
    private static final int DEFAULT_ACCENT = 0xFF37474F;

    private final Context context;
    private final SharedPreferences preferences;

    public CardRepository(Context context) {
        this.context = context.getApplicationContext();
        preferences = this.context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
        if (!preferences.contains(CARD_IDS)) {
            migrateFixedSlots();
        }
    }

    private void migrateFixedSlots() {
        SharedPreferences.Editor editor = preferences.edit();
        StringBuilder ids = new StringBuilder();
        for (CardPreset preset : CardPreset.values()) {
            String value = preferences.getString(preset.storageKey() + VALUE_SUFFIX, null);
            if (value == null || value.isEmpty()) {
                continue;
            }
            if (ids.length() > 0) {
                ids.append(',');
            }
            ids.append(preset.storageKey());
            editor.putString(preset.storageKey() + NAME_SUFFIX, preset.displayName())
                    .putInt(preset.storageKey() + COLOR_SUFFIX, preset.accentColor());
        }
        // commit, not apply: the list is what marks the migration done, and the caller reads it next.
        editor.putString(CARD_IDS, ids.toString())
                .remove(LEGACY_PENDING_WIDGET_TYPE)
                .commit();
    }

    private List<String> cardIds() {
        String stored = preferences.getString(CARD_IDS, "");
        List<String> ids = new ArrayList<>();
        for (String id : stored.split(",")) {
            if (LoyaltyCard.isValidId(id)) {
                ids.add(id);
            }
        }
        return ids;
    }

    public LoyaltyCard get(String id) {
        if (!LoyaltyCard.isValidId(id) || !cardIds().contains(id)) {
            return null;
        }
        String value = preferences.getString(id + VALUE_SUFFIX, null);
        String name = preferences.getString(id + NAME_SUFFIX, null);
        if (value == null || value.isEmpty() || name == null || name.trim().isEmpty()) {
            return null;
        }

        String storedFormat = preferences.getString(id + FORMAT_SUFFIX, BarcodeFormat.CODE_128.name());
        BarcodeFormat format;
        try {
            format = BarcodeFormat.valueOf(storedFormat);
        } catch (IllegalArgumentException ignored) {
            format = BarcodeFormat.CODE_128;
        }
        String memberCode = preferences.getString(id + CODE_SUFFIX, "");
        if (!memberCode.isEmpty() && !LoyaltyCard.isValidMemberCode(memberCode)) {
            memberCode = "";
        }
        return new LoyaltyCard(
                id, name, preferences.getInt(id + COLOR_SUFFIX, DEFAULT_ACCENT), value, format, memberCode);
    }

    public List<LoyaltyCard> savedCards() {
        List<String> ids = cardIds();
        List<LoyaltyCard> cards = new ArrayList<>(ids.size());
        for (String id : ids) {
            LoyaltyCard card = get(id);
            if (card != null) {
                cards.add(card);
            }
        }
        return Collections.unmodifiableList(cards);
    }

    /** Adds the card at the end of the list, or updates it in place if its ID is already saved. */
    public void save(LoyaltyCard card) {
        List<String> ids = cardIds();
        if (!ids.contains(card.id())) {
            ids.add(card.id());
        }
        SharedPreferences.Editor editor = preferences.edit()
                .putString(card.id() + NAME_SUFFIX, card.name())
                .putInt(card.id() + COLOR_SUFFIX, card.accentColor())
                .putString(card.id() + VALUE_SUFFIX, card.value())
                .putString(card.id() + FORMAT_SUFFIX, card.format().name())
                .putString(CARD_IDS, String.join(",", ids));
        if (card.hasMemberCode()) {
            editor.putString(card.id() + CODE_SUFFIX, card.memberCode());
        } else {
            editor.remove(card.id() + CODE_SUFFIX);
        }
        editor.apply();
        RewardCardWidgetProvider.refreshAll(context);
    }

    public void delete(String id) {
        List<String> ids = cardIds();
        ids.remove(id);
        preferences.edit()
                .remove(id + NAME_SUFFIX)
                .remove(id + COLOR_SUFFIX)
                .remove(id + VALUE_SUFFIX)
                .remove(id + FORMAT_SUFFIX)
                .remove(id + CODE_SUFFIX)
                .putString(CARD_IDS, String.join(",", ids))
                .apply();
        RewardCardWidgetProvider.refreshAll(context);
    }

    public void assignWidget(int appWidgetId, String cardId) {
        preferences.edit().putString(WIDGET_PREFIX + appWidgetId, cardId).apply();
    }

    public String widgetCardId(int appWidgetId) {
        return preferences.getString(WIDGET_PREFIX + appWidgetId, null);
    }

    public void deleteWidget(int appWidgetId) {
        preferences.edit().remove(WIDGET_PREFIX + appWidgetId).apply();
    }

    public void setPendingWidgetCard(String cardId) {
        preferences.edit().putString(PENDING_WIDGET_CARD, cardId).apply();
    }

    public String pendingWidgetCard() {
        return preferences.getString(PENDING_WIDGET_CARD, null);
    }

    public void clearPendingWidgetCard() {
        preferences.edit().remove(PENDING_WIDGET_CARD).apply();
    }
}
