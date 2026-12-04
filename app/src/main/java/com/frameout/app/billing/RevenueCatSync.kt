package com.frameout.app.billing

import android.content.Context
import com.frameout.app.BuildConfig
import com.frameout.app.security.NativeGuard
import com.frameout.core.pro.ProAccess
import com.frameout.core.util.DiagLog
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.EntitlementVerificationMode
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesAreCompletedBy
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.VerificationResult
import com.revenuecat.purchases.awaitCustomerInfo
import com.revenuecat.purchases.awaitOfferings
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import kotlinx.coroutines.CancellationException

object RevenueCatSync {
    private const val TEST_STORE_PREFIX = "test_"
    private const val MAX_INFO_AGE_MS = 2 * 86_400_000L
    private const val MAX_CLOCK_SKEW_MS = 86_400_000L

    private val entitlementId get() = BuildConfig.REVENUECAT_ENTITLEMENT_ID

    val isActive: Boolean get() = Purchases.isConfigured

    val appUserId: String? get() = if (isActive) Purchases.sharedInstance.appUserID else null

    fun configure(context: Context) {
        val key = BuildConfig.REVENUECAT_API_KEY
        if (key.isBlank()) {
            DiagLog.append("billing", "RevenueCat not configured: missing API key")
            return
        }
        if (strictBuild() && key.startsWith(TEST_STORE_PREFIX)) {
            DiagLog.append("billing", "RevenueCat not configured: Test Store key in a release build")
            return
        }
        if (Purchases.isConfigured) return
        Purchases.logLevel = if (BuildConfig.DEBUG) LogLevel.DEBUG else LogLevel.ERROR
        Purchases.configure(
            PurchasesConfiguration.Builder(context.applicationContext, key)
                .purchasesAreCompletedBy(PurchasesAreCompletedBy.REVENUECAT)
                .entitlementVerificationMode(EntitlementVerificationMode.INFORMATIONAL)
                .build()
        )
        Purchases.sharedInstance.updatedCustomerInfoListener = UpdatedCustomerInfoListener { apply(it) }
    }

    suspend fun refresh(): CustomerInfo? {
        if (!isActive) return null
        return try {
            Purchases.sharedInstance.awaitCustomerInfo().also(::apply)
        } catch (e: CancellationException) {
            throw e
        } catch (e: PurchasesException) {
            DiagLog.append("billing", "RevenueCat customer info failed: ${e.error.message}")
            null
        }
    }

    suspend fun loadOffers(): OfferingLoad {
        if (!isActive) return OfferingLoad.Failed(OffersFailure.StoreFailed, "RevenueCat is not configured")
        return try {
            val offerings = Purchases.sharedInstance.awaitOfferings()
            offersFrom(offerings.all.keys, offerings.current)
        } catch (e: CancellationException) {
            throw e
        } catch (e: PurchasesException) {
            val code = e.error.code.name
            val failure = OffersDiagnosis.classify(code, false, 0, 0) ?: OffersFailure.StoreFailed
            OfferingLoad.Failed(failure, OffersDiagnosis.describeError(code, e.error.message))
        }
    }

    private fun offersFrom(ids: Collection<String>, current: Offering?): OfferingLoad {
        val packages = current?.availablePackages.orEmpty()
        val offers = BillingCatalog.offersOf(current)
        val failure = OffersDiagnosis.classify(null, current != null, packages.size, offers.size)
            ?: return OfferingLoad.Loaded(offers)
        val names = packages.map { it.identifier + ":" + it.packageType + ":" + it.product.id }
        return OfferingLoad.Failed(failure, OffersDiagnosis.describeEmpty(ids, current?.identifier, names, offers.size))
    }

    private fun strictBuild(): Boolean = !BuildConfig.DEBUG || NativeGuard.isStoreBuild()

    fun isEntitled(info: CustomerInfo): Boolean {
        if (strictBuild()) {
            val verification = info.entitlements.verification
            if (verification == VerificationResult.FAILED || verification == VerificationResult.NOT_REQUESTED) return false
        }
        return info.entitlements[entitlementId]?.isActive == true
    }

    fun apply(info: CustomerInfo) {
        val age = System.currentTimeMillis() - info.requestDate.time
        if (age > MAX_INFO_AGE_MS || age < -MAX_CLOCK_SKEW_MS) {
            DiagLog.append("billing", "RevenueCat customer info ignored: ageMs=$age outside the accepted window, check the device clock")
            return
        }
        val entitled = isEntitled(info)
        val plan = when {
            !entitled -> ""
            info.entitlements[entitlementId]?.expirationDate == null -> "lifetime"
            else -> "sub"
        }
        ProAccess.applyVerifiedEntitlement(entitled, plan)
    }
}
