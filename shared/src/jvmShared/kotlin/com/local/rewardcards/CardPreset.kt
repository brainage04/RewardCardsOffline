package com.local.rewardcards

/**
 * Brands offered as quick picks when adding a card. A preset only supplies a name and an accent colour. Any number of cards,
 * of any brand, can be saved.
 *
 * The storage keys are also the card IDs of the cards saved by the first versions of the app, which had exactly one fixed
 * slot per preset.
 */
enum class CardPreset(
    @get:JvmName("storageKey") val storageKey: String,
    @get:JvmName("displayName") val displayName: String,
    @get:JvmName("accentColor") val accentColor: Int,
) {
    EVERYDAY_REWARDS("everyday_rewards", "Everyday Rewards", 0xFFC73E13.toInt()),
    FLYBUYS("flybuys", "Flybuys", 0xFF5A2A82.toInt()),
    BETTYS_BURGERS("bettys_burgers", "Betty's Burgers", 0xFFE65F50.toInt()),
    GELATISSIMO("gelatissimo", "Gelatissimo", 0xFFE91E63.toInt());

    companion object {
        @JvmStatic
        fun fromDisplayName(name: String): CardPreset? = entries.find { it.displayName.equals(name.trim(), ignoreCase = true) }
    }
}
