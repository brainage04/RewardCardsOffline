package com.local.rewardcards

/** The storage keys are also the IDs of the cards that the first versions of the app saved. */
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
        /** The names that start with what was typed, or have a word that does. */
        fun suggestions(typed: String): List<String> = if (typed.isBlank()) emptyList() else entries.map { it.displayName }.filter { name ->
            name != typed && (name.startsWith(typed, ignoreCase = true) || name.split(' ').any { it.startsWith(typed, ignoreCase = true) })
        }

        @JvmStatic
        fun fromDisplayName(name: String): CardPreset? = entries.find { it.displayName.equals(name.trim(), ignoreCase = true) }
    }
}
