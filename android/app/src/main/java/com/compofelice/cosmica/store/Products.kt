package com.compofelice.cosmica.store

/**
 * Google Play product IDs: the iOS StoreKit suffix after `com.centricfiber.cosmica.`, in snake_case
 * (the iOS tips `tip.small` become `tip_small`). US prices mirror App Store Connect (read 2026-12-04).
 */
enum class ProductId(val id: String, val iosId: String, val usdPrice: String, val consumable: Boolean) {
    REMOVE_ADS("removeads", "removeads", "2.99", false),
    BOOST_24H("boost_2x_24hr", "boost_2x_24hr", "1.99", true),
    OFFLINE_7DAY("offline_7day", "offline_7day", "2.99", true),
    SHARDS_SMALL("shards_pack_small", "shards_pack_small", "1.99", true),
    SHARDS_LARGE("shards_pack_large", "shards_pack_large", "9.99", true),
    SHARDS_HUGE("shards_pack_huge", "shards_pack_huge", "14.99", true),
    AUTOMATION_CORE("automation_core", "automation_core", "3.99", false),
    EVERYTHING_BUNDLE("everything_bundle", "everything_bundle", "4.99", false),
    TIMEWARP_8H("timewarp_8h", "timewarp_8h", "1.99", true),
    TIMEWARP_24H("timewarp_24h", "timewarp_24h", "4.99", true),
    SUPPORTER("supporter", "supporter", "2.99", false),
    STARDUST_DOUBLER("stardust_doubler", "stardust_doubler", "7.99", false),
    ULTIMATE_BUNDLE("ultimate_bundle", "ultimate_bundle", "12.99", false),
    DELUXE_UPGRADE("deluxe_upgrade", "deluxe_upgrade", "9.99", false),
    TIP_SMALL("tip_small", "tip.small", "0.99", true),
    TIP_MEDIUM("tip_medium", "tip.medium", "2.99", true),
    TIP_LARGE("tip_large", "tip.large", "4.99", true);

    val isTip get() = this == TIP_SMALL || this == TIP_MEDIUM || this == TIP_LARGE

    companion object {
        fun fromId(id: String) = entries.firstOrNull { it.id == id }
        val tips get() = listOf(TIP_SMALL, TIP_MEDIUM, TIP_LARGE)
        /** The four permanent pieces, in the order the Complete Your Set card lists them (iOS `setPieceIds`). */
        val setPieces get() = listOf(REMOVE_ADS, AUTOMATION_CORE, STARDUST_DOUBLER, SUPPORTER)
    }
}

/** What the owned non-consumables unlock. Same table as iOS `IAPManager.Entitlements`. */
data class Entitlements(
    val removeAds: Boolean = false,
    val automation: Boolean = false,
    val supporter: Boolean = false,
    val doubler: Boolean = false,
    val premium: Boolean = false,
) {
    fun grant(id: ProductId): Entitlements = when (id) {
        ProductId.REMOVE_ADS -> copy(removeAds = true)
        ProductId.AUTOMATION_CORE -> copy(automation = true)
        ProductId.EVERYTHING_BUNDLE -> copy(removeAds = true, automation = true)
        ProductId.SUPPORTER -> copy(supporter = true)
        ProductId.STARDUST_DOUBLER -> copy(doubler = true)
        ProductId.ULTIMATE_BUNDLE -> copy(removeAds = true, automation = true, supporter = true, doubler = true, premium = true)
        ProductId.DELUXE_UPGRADE -> copy(supporter = true, doubler = true, premium = true)
        else -> this
    }

    fun owns(id: ProductId): Boolean = when (id) {
        ProductId.REMOVE_ADS -> removeAds
        ProductId.AUTOMATION_CORE -> automation
        ProductId.EVERYTHING_BUNDLE -> removeAds && automation
        ProductId.SUPPORTER -> supporter
        ProductId.STARDUST_DOUBLER -> doubler
        ProductId.ULTIMATE_BUNDLE, ProductId.DELUXE_UPGRADE -> premium
        else -> false
    }
}

/** iOS `IAPManager.PremiumOffer`: which premium card the Shop offers, never one that charges for something owned. */
enum class PremiumOffer { ULTIMATE, DELUXE, COMPLETE_SET, NONE }

object Offers {
    fun premiumOffer(e: Entitlements): PremiumOffer {
        if (e.premium) return PremiumOffer.NONE
        if (!e.removeAds && !e.automation && !e.doubler && !e.supporter) return PremiumOffer.ULTIMATE
        if (e.removeAds && e.automation && !e.doubler && !e.supporter) return PremiumOffer.DELUXE
        return if (missingSetPieces(e).isEmpty()) PremiumOffer.NONE else PremiumOffer.COMPLETE_SET
    }

    fun missingSetPieces(e: Entitlements): List<ProductId> = ProductId.setPieces.filter { !e.owns(it) }

    /** When buying one piece would open the Deluxe Upgrade, that piece. */
    fun deluxeUnlockedBy(e: Entitlements): ProductId? {
        if (e.premium || e.doubler || e.supporter || e.removeAds == e.automation) return null
        return if (e.removeAds) ProductId.AUTOMATION_CORE else ProductId.REMOVE_ADS
    }

    /** The standalone Remove Ads card hides while the Complete Your Set card already sells it. */
    fun showsStandaloneRemoveAds(e: Entitlements, removeAdsLoaded: Boolean): Boolean =
        !(premiumOffer(e) == PremiumOffer.COMPLETE_SET && !e.removeAds && removeAdsLoaded)
}
