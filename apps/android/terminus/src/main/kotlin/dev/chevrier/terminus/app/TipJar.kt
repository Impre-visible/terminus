package dev.chevrier.terminus.app

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.consumePurchase
import com.android.billingclient.api.queryProductDetails
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * Donations through consumable in-app purchases (Google Play Billing). Without the Play Store or
 * configured products (sideloaded APK), the list stays empty and the app never offers
 * a donation.
 */
class TipJar(context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    var products by mutableStateOf<List<ProductDetails>>(emptyList())
        private set
    var loaded by mutableStateOf(false)
        private set
    var thanked by mutableStateOf(false)
        private set

    val available: Boolean get() = products.isNotEmpty()

    private val client: BillingClient = BillingClient.newBuilder(context)
        .setListener { result, purchases -> onPurchases(result, purchases) }
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .build()

    suspend fun load() {
        if (loaded) return
        if (!connect()) {
            loaded = true
            return
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                PRODUCT_IDS.map {
                    QueryProductDetailsParams.Product.newBuilder().setProductId(it).setProductType(BillingClient.ProductType.INAPP).build()
                },
            )
            .build()
        val result = client.queryProductDetails(params)
        products = result.productDetailsList.orEmpty()
            .sortedBy { it.oneTimePurchaseOfferDetails?.priceAmountMicros ?: Long.MAX_VALUE }
        loaded = true
    }

    fun buy(activity: Activity, product: ProductDetails) {
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(product).build()))
            .build()
        client.launchBillingFlow(activity, params)
    }

    private fun onPurchases(result: BillingResult, purchases: List<Purchase>?) {
        if (result.responseCode != BillingClient.BillingResponseCode.OK) return
        purchases.orEmpty().filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }.forEach { purchase ->
            scope.launch {
                // Consume the donation so another one can be made later.
                client.consumePurchase(ConsumeParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build())
                thanked = true
            }
        }
    }

    private suspend fun connect(): Boolean = if (client.isReady) {
        true
    } else {
        suspendCoroutine { cont ->
            var resumed = false
            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (!resumed) { resumed = true; cont.resume(result.responseCode == BillingClient.BillingResponseCode.OK) }
                }

                override fun onBillingServiceDisconnected() {
                    if (!resumed) { resumed = true; cont.resume(false) }
                }
            })
        }
    }

    companion object {
        val PRODUCT_IDS = listOf("tip_small", "tip_medium", "tip_large")
    }
}
