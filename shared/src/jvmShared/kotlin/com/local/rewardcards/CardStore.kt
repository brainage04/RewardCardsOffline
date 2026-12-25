package com.local.rewardcards

/** Changes throw [java.io.IOException] and leave the cards as they were when they cannot be stored. */
interface CardStore {
    fun savedCards(): List<LoyaltyCard>

    /** Adds the card at the end of the list, or updates it in place if its ID is already saved. */
    fun save(card: LoyaltyCard)

    fun delete(id: String)
}
