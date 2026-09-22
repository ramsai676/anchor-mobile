package com.ramsai.anchor

import android.app.Activity
import android.content.Context
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.interfaces.PurchaseCallback
import com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback
import com.revenuecat.purchases.interfaces.ReceiveOfferingsCallback
import com.revenuecat.purchases.models.StoreTransaction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

// RevenueCat owns the entitlement. This file never decides who has paid, it
// reads CustomerInfo.
const val PRO_ENTITLEMENT = "pro"

sealed interface BillingState {
    data object Unconfigured : BillingState
    data object Loading : BillingState
    data class Ready(val packages: List<Package>) : BillingState
    data class Failed(val message: String) : BillingState
}

object Billing {

    private val _isPro = MutableStateFlow(false)
    val isPro: StateFlow<Boolean> = _isPro

    private val _state = MutableStateFlow<BillingState>(BillingState.Unconfigured)
    val state: StateFlow<BillingState> = _state

    var configured: Boolean = false
        private set

    // No key means no purchases. Everything else still works.
    fun start(context: Context) {
        val key = BuildConfig.REVENUECAT_KEY
        if (key.isBlank()) {
            _state.value = BillingState.Unconfigured
            return
        }
        Purchases.logLevel = LogLevel.WARN
        Purchases.configure(PurchasesConfiguration.Builder(context, key).build())
        configured = true
        refresh()
        loadOfferings()
    }

    fun refresh() {
        if (!configured) return
        Purchases.sharedInstance.getCustomerInfo(object : ReceiveCustomerInfoCallback {
            override fun onReceived(customerInfo: CustomerInfo) {
                _isPro.value = customerInfo.entitlements[PRO_ENTITLEMENT]?.isActive == true
            }

            override fun onError(error: PurchasesError) {
                // Keep the last known value. A dropped connection is not a refund.
            }
        })
    }

    private fun loadOfferings() {
        if (!configured) return
        _state.value = BillingState.Loading
        Purchases.sharedInstance.getOfferings(object : ReceiveOfferingsCallback {
            override fun onReceived(offerings: com.revenuecat.purchases.Offerings) {
                val packages = offerings.current?.availablePackages.orEmpty()
                _state.value = if (packages.isEmpty()) {
                    BillingState.Failed("No packages configured in RevenueCat")
                } else {
                    BillingState.Ready(packages)
                }
            }

            override fun onError(error: PurchasesError) {
                _state.value = BillingState.Failed(error.message)
            }
        })
    }

    fun purchase(activity: Activity, pkg: Package, onDone: (Boolean, String?) -> Unit) {
        if (!configured) {
            onDone(false, "Billing is not configured in this build")
            return
        }
        Purchases.sharedInstance.purchase(
            com.revenuecat.purchases.PurchaseParams.Builder(activity, pkg).build(),
            object : PurchaseCallback {
                override fun onCompleted(storeTransaction: StoreTransaction, customerInfo: CustomerInfo) {
                    _isPro.value = customerInfo.entitlements[PRO_ENTITLEMENT]?.isActive == true
                    onDone(_isPro.value, null)
                }

                override fun onError(error: PurchasesError, userCancelled: Boolean) {
                    onDone(false, if (userCancelled) null else error.message)
                }
            }
        )
    }

    fun restore(onDone: (Boolean, String?) -> Unit) {
        if (!configured) {
            onDone(false, "Billing is not configured in this build")
            return
        }
        Purchases.sharedInstance.restorePurchases(object : ReceiveCustomerInfoCallback {
            override fun onReceived(customerInfo: CustomerInfo) {
                _isPro.value = customerInfo.entitlements[PRO_ENTITLEMENT]?.isActive == true
                onDone(_isPro.value, null)
            }

            override fun onError(error: PurchasesError) {
                onDone(false, error.message)
            }
        })
    }
}
