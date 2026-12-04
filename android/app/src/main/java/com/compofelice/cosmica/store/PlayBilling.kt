package com.compofelice.cosmica.store

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.consumePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Where purchases land. The app layer applies them to the game (iOS: ShopView + CosmicaApp). */
interface PurchaseSink {
    /** Ownership changed (purchase, restore, refund). Always the full current set. */
    fun onEntitlements(e: Entitlements)
    /** A consumable was paid for and consumed. Apply its effect once per unit. */
    fun onConsumable(id: ProductId, quantity: Int)
}

/**
 * Google Play Billing, port of the iOS IAPManager purchase flow: consumables are granted only after
 * Play confirms the consume (a crash in between can never double-grant); non-consumables are granted
 * and acknowledged; ownership is recomputed from Play on start, on resume and on Restore.
 */
class PlayBilling(context: Context, private val sink: PurchaseSink, private val scope: CoroutineScope) : PurchasesUpdatedListener {
    private val client = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    private val details = mutableStateMapOf<ProductId, ProductDetails>()
    private var inFlight: CompletableDeferred<Boolean>? = null

    var entitlements by mutableStateOf(Entitlements()); private set
    var purchaseInFlight by mutableStateOf(false); private set
    /** One-line message for an alert; the UI clears it after showing. */
    var message: String? by mutableStateOf(null)

    fun start() {
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingResponseCode.OK) scope.launch { loadProducts(); refreshPurchases() }
            }
            override fun onBillingServiceDisconnected() = Unit // auto reconnection is on
        })
    }

    /** Re-checks ownership when the app returns to the foreground (refunds, pending payments). */
    fun refresh() { if (client.isReady) scope.launch { refreshPurchases() } }

    private suspend fun loadProducts() {
        val products = ProductId.entries.map {
            QueryProductDetailsParams.Product.newBuilder().setProductId(it.id).setProductType(ProductType.INAPP).build()
        }
        val result = client.queryProductDetails(QueryProductDetailsParams.newBuilder().setProductList(products).build())
        result.productDetailsList?.forEach { pd -> ProductId.fromId(pd.productId)?.let { details[it] = pd } }
    }

    /** Localized price, or null while the product is not loaded. Never show a price that cannot be bought. */
    fun price(id: ProductId): String? = details[id]?.oneTimePurchaseOfferDetails?.formattedPrice

    /** Price in micros, for sorting and comparisons. */
    fun priceMicros(id: ProductId): Long? = details[id]?.oneTimePurchaseOfferDetails?.priceAmountMicros

    fun isLoaded(id: ProductId) = details.containsKey(id)

    suspend fun purchase(activity: Activity, id: ProductId): Boolean {
        val pd = details[id] ?: run { message = "The store isn’t available right now. Please try again soon."; return false }
        val params = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(pd).build()
        val done = CompletableDeferred<Boolean>().also { inFlight = it }
        purchaseInFlight = true
        val result = client.launchBillingFlow(activity, BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(params)).build())
        if (result.responseCode != BillingResponseCode.OK) {
            finish(false)
            message = describe(result)
            return false
        }
        return done.await()
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingResponseCode.OK -> scope.launch {
                var granted = false
                purchases?.forEach { if (handle(it)) granted = true }
                finish(granted)
            }
            BillingResponseCode.USER_CANCELED -> finish(false)
            BillingResponseCode.ITEM_ALREADY_OWNED -> scope.launch {
                refreshPurchases()
                message = "You already own this, so it’s been restored."
                finish(true)
            }
            else -> { message = describe(result); finish(false) }
        }
    }

    private fun finish(ok: Boolean) {
        purchaseInFlight = false
        inFlight?.complete(ok); inFlight = null
    }

    /** Applies one purchase. Returns true if something was granted now. */
    private suspend fun handle(p: Purchase): Boolean {
        when (p.purchaseState) {
            Purchase.PurchaseState.PENDING -> { message = "Your purchase is pending. It unlocks as soon as the payment completes."; return false }
            Purchase.PurchaseState.PURCHASED -> Unit
            else -> return false
        }
        val ids = p.products.mapNotNull(ProductId::fromId)
        for (id in ids) {
            if (id.consumable) {
                val r = client.consumePurchase(ConsumeParams.newBuilder().setPurchaseToken(p.purchaseToken).build())
                if (r.billingResult.responseCode != BillingResponseCode.OK) return false
                sink.onConsumable(id, p.quantity)
            } else {
                updateEntitlements(entitlements.grant(id))
                if (!p.isAcknowledged) client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build())
            }
        }
        return ids.isNotEmpty()
    }

    private suspend fun refreshPurchases() {
        val inapp = client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(ProductType.INAPP).build())
        if (inapp.billingResult.responseCode != BillingResponseCode.OK) return
        // Recompute ownership from scratch so refunds take things away (iOS does the same from currentEntitlements).
        var e = Entitlements()
        for (p in inapp.purchasesList) {
            if (p.purchaseState != Purchase.PurchaseState.PURCHASED) continue
            for (id in p.products.mapNotNull(ProductId::fromId)) if (!id.consumable) e = e.grant(id)
        }
        updateEntitlements(e)
        // Acknowledge stragglers and finish any consumable interrupted before its consume.
        for (p in inapp.purchasesList) {
            val ids = p.products.mapNotNull(ProductId::fromId)
            if (ids.any { it.consumable } || !p.isAcknowledged) handle(p)
        }
    }

    private fun updateEntitlements(e: Entitlements) {
        entitlements = e
        sink.onEntitlements(e)
    }

    suspend fun restore() {
        if (!client.isReady) { message = "Couldn’t reach Google Play. Check your connection and try again."; return }
        refreshPurchases()
        message = "Purchases restored."
    }

    private fun describe(r: BillingResult) = when (r.responseCode) {
        BillingResponseCode.SERVICE_UNAVAILABLE, BillingResponseCode.SERVICE_DISCONNECTED, BillingResponseCode.NETWORK_ERROR ->
            "Couldn’t reach Google Play. Check your connection and try again."
        BillingResponseCode.BILLING_UNAVAILABLE -> "Purchases aren’t available on this device or account."
        BillingResponseCode.ITEM_UNAVAILABLE -> "That item isn’t available right now."
        else -> "The purchase didn’t go through. You weren’t charged."
    }
}
