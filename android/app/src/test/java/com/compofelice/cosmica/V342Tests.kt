package com.compofelice.cosmica

import com.compofelice.cosmica.store.Entitlements
import com.compofelice.cosmica.store.Offers
import com.compofelice.cosmica.store.PremiumOffer
import com.compofelice.cosmica.store.ProductId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v3.4.2 — Complete Your Set. Port of V342Tests.swift, run against the store package's
 * `Offers` / `Entitlements` (the Kotlin home of iOS `IAPManager`'s offer rules).
 */
class V342Tests {
    private fun E(
        removeAds: Boolean = false, automation: Boolean = false, supporter: Boolean = false,
        doubler: Boolean = false, premium: Boolean = false,
    ) = Entitlements(removeAds = removeAds, automation = automation, supporter = supporter, doubler = doubler, premium = premium)

    @Test
    fun missingPieces_listOnlyWhatIsNotOwned_inShopOrder() {
        assertEquals(
            listOf(ProductId.REMOVE_ADS, ProductId.STARDUST_DOUBLER, ProductId.SUPPORTER),
            Offers.missingSetPieces(E(automation = true)),
        )
        assertEquals(listOf(ProductId.SUPPORTER), Offers.missingSetPieces(E(removeAds = true, automation = true, doubler = true)))
        assertTrue(Offers.missingSetPieces(E(removeAds = true, automation = true, supporter = true, doubler = true)).isEmpty())
    }

    @Test
    fun deluxeHint_onlyWhenOnePieceOpensIt() {
        assertEquals(ProductId.REMOVE_ADS, Offers.deluxeUnlockedBy(E(automation = true)))
        assertEquals(ProductId.AUTOMATION_CORE, Offers.deluxeUnlockedBy(E(removeAds = true)))
        assertNull(Offers.deluxeUnlockedBy(E()))                                         // Ultimate's case
        assertNull(Offers.deluxeUnlockedBy(E(removeAds = true, automation = true)))      // already Deluxe
        assertNull(Offers.deluxeUnlockedBy(E(automation = true, doubler = true)))        // would re-sell the Doubler
        assertNull(Offers.deluxeUnlockedBy(E(automation = true, premium = true)))
    }

    // v3.4.3 — no duplicate Remove Ads card while the set card lists it.
    @Test
    fun standaloneRemoveAds_hiddenOnlyWhileSetCardSellsIt() {
        val automationOnly = E(automation = true)
        assertFalse(Offers.showsStandaloneRemoveAds(automationOnly, removeAdsLoaded = true))
        assertTrue(Offers.showsStandaloneRemoveAds(automationOnly, removeAdsLoaded = false))
        assertTrue(Offers.showsStandaloneRemoveAds(E(), removeAdsLoaded = true))
        assertTrue(Offers.showsStandaloneRemoveAds(E(removeAds = true, doubler = true), removeAdsLoaded = true))
        assertTrue(Offers.showsStandaloneRemoveAds(E(removeAds = true, automation = true), removeAdsLoaded = true))
    }

    @Test
    fun everyOwnershipMix_getsExactlyOneOffer_andNeverResellsAPiece() {
        for (mask in 0 until 16) {
            val e = E(
                removeAds = mask and 1 != 0, automation = mask and 2 != 0,
                supporter = mask and 4 != 0, doubler = mask and 8 != 0,
            )
            val offer = Offers.premiumOffer(e)
            if (mask == 15) {
                assertEquals("everything owned", PremiumOffer.NONE, offer)
            } else {
                assertNotEquals("mask $mask had nothing to buy", PremiumOffer.NONE, offer)
            }
            if (offer == PremiumOffer.COMPLETE_SET) {
                for (id in Offers.missingSetPieces(e)) {
                    val after = e.grant(id)
                    assertNotEquals("$id was already owned (mask $mask)", e, after)
                }
            }
        }
    }
}
