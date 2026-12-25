package com.local.rewardcards;

import java.util.Locale;

/**
 * Brands offered as quick picks when adding a card. A preset only supplies a
 * name and an accent colour; any number of cards, of any brand, can be saved.
 *
 * <p>The storage keys are also the card IDs of the cards saved by the first
 * versions of the app, which had exactly one fixed slot per preset.
 */
public enum CardPreset {
    EVERYDAY_REWARDS("everyday_rewards", "Everyday Rewards", 0xFFC73E13),
    FLYBUYS("flybuys", "Flybuys", 0xFF5A2A82),
    BETTYS_BURGERS("bettys_burgers", "Betty's Burgers", 0xFFE65F50),
    GELATISSIMO("gelatissimo", "Gelatissimo", 0xFFE91E63);

    private final String storageKey;
    private final String displayName;
    private final int accentColor;

    CardPreset(String storageKey, String displayName, int accentColor) {
        this.storageKey = storageKey;
        this.displayName = displayName;
        this.accentColor = accentColor;
    }

    public String storageKey() {
        return storageKey;
    }

    public String displayName() {
        return displayName;
    }

    public int accentColor() {
        return accentColor;
    }

    public static CardPreset fromDisplayName(String name) {
        if (name == null) {
            return null;
        }
        String wanted = name.trim().toLowerCase(Locale.ROOT);
        for (CardPreset preset : values()) {
            if (preset.displayName.toLowerCase(Locale.ROOT).equals(wanted)) {
                return preset;
            }
        }
        return null;
    }
}
