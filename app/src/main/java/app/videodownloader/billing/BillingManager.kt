package app.videodownloader.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Play Billing (v7) for the one-time "remove_ads" product.
 * Everything degrades gracefully: if Play is unavailable, the product is not
 * configured, or the query returns nothing, the app simply keeps showing ads
 * and hides the remove-ads button. Never crashes, never blocks downloads.
 */
class BillingManager(private val context: Context) {

    companion object {
        const val PRODUCT_REMOVE_ADS = "remove_ads"
        private const val TAG = "BillingManager"
    }

    private val _adsRemoved = MutableStateFlow(false)
    val adsRemoved: StateFlow<Boolean> = _adsRemoved

    private val _productDetails = MutableStateFlow<ProductDetails?>(null)
    val productDetails: StateFlow<ProductDetails?> = _productDetails

    private val _available = MutableStateFlow(false)
    val available: StateFlow<Boolean> = _available

    private val purchasesListener = PurchasesUpdatedListener { result, purchases ->
        if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            handlePurchases(purchases)
        } else {
            Log.i(TAG, "purchase update: ${result.responseCode} ${result.debugMessage}")
        }
    }

    private val billingClient: BillingClient by lazy {
        BillingClient.newBuilder(context)
            .setListener(purchasesListener)
            .enablePendingPurchases()
            .build()
    }

    /** Connect + re-derive the entitlement from Play on every cold start. */
    suspend fun init() {
        val connected = connect()
        if (!connected) {
            _available.value = false
            return
        }
        _available.value = true
        refreshPurchases()
        refreshProductDetails()
    }

    private suspend fun connect(): Boolean = suspendCancellableCoroutine { cont ->
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                cont.resume(result.responseCode == BillingClient.BillingResponseCode.OK)
            }

            override fun onBillingServiceDisconnected() {
                _available.value = false
            }
        })
    }

    suspend fun refreshPurchases() {
        if (!isReady()) return
        val result = billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        )
        if (result.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
            handlePurchases(result.purchasesList)
        }
    }

    private suspend fun refreshProductDetails() {
        if (!isReady()) return
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(PRODUCT_REMOVE_ADS)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                )
            ).build()
        val result = billingClient.queryProductDetailsAsync(params)
        if (result.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
            _productDetails.value = result.productDetailsList.firstOrNull()
            if (_productDetails.value == null) {
                Log.i(TAG, "remove_ads product not configured in Play Console — paywall hidden")
            }
        }
    }

    private fun handlePurchases(purchases: List<Purchase>) {
        var removed = false
        for (purchase in purchases) {
            if (purchase.products.contains(PRODUCT_REMOVE_ADS) &&
                purchase.purchaseState == Purchase.PurchaseState.PURCHASED
            ) {
                removed = true
                if (!purchase.isAcknowledged) {
                    val params = AcknowledgePurchaseParams.newBuilder()
                        .setPurchaseToken(purchase.purchaseToken)
                        .build()
                    billingClient.acknowledgePurchase(params) { result ->
                        Log.i(TAG, "acknowledge: ${result.responseCode}")
                    }
                }
            }
        }
        _adsRemoved.value = removed
    }

    fun launchRemoveAdsFlow(activity: Activity) {
        val details = _productDetails.value ?: return
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .build()
                )
            ).build()
        billingClient.launchBillingFlow(activity, params)
    }

    fun endConnection() {
        runCatching { billingClient.endConnection() }
    }

    private fun isReady(): Boolean = runCatching { billingClient.isReady }.getOrDefault(false)
}
