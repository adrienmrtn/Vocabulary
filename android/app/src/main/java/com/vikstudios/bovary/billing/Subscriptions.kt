package com.vikstudios.bovary.billing

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PackageType
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.PurchasesTransactionException
import com.revenuecat.purchases.awaitCustomerInfo
import com.revenuecat.purchases.awaitLogIn
import com.revenuecat.purchases.awaitLogOut
import com.revenuecat.purchases.awaitOfferings
import com.revenuecat.purchases.awaitPurchase
import com.revenuecat.purchases.awaitRestore
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import com.revenuecat.purchases.models.Period
import com.vikstudios.bovary.BuildConfig
import com.vikstudios.bovary.BovaryApplication
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.analytics.MetaAds
import com.vikstudios.bovary.data.Prefs
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.notify.Notifications
import kotlinx.coroutines.CancellationException
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/**
 * The link to RevenueCat: which plans are on sale, whether the member is
 * subscribed, and the purchase itself, as `Subscriptions` on iOS.
 *
 * What is sold is decided outside the app. Each install gets a version of the
 * paywall from Supabase (PaywallVariant, table `paywall_variants`, drawn by
 * weight): a RevenueCat offering for the paywall and one for the lower price.
 * Without a version, the paywall shows the yearly package of the current
 * offering ("default"), and the discount screen the offering named "discount".
 */
object Subscriptions {
    /** Identifier of the entitlement that every plan unlocks. */
    const val ENTITLEMENT = "premium"

    /** Identifier of the offering shown once when the main paywall is closed. */
    const val DISCOUNT_OFFERING = "discount"

    /** The subscription's product id in Google Play Console. */
    const val PLAY_PRODUCT = "bovary_premium"

    /**
     * Google Play's page for this subscription, where it is changed or cancelled.
     * RevenueCat names Play products "<subscription>:<base plan>"; the page wants the first part.
     */
    fun manageUrl(packageName: String): String {
        val active = Analytics.subscription.product?.substringBefore(':')?.takeIf { it.isNotBlank() }
        return "https://play.google.com/store/account/subscriptions?package=$packageName&sku=${active ?: PLAY_PRODUCT}"
    }

    sealed interface Outcome {
        data object Purchased : Outcome
        data object Cancelled : Outcome
        data class Failed(val reason: String) : Outcome
    }

    var isPremium by mutableStateOf(false)
        private set

    var main by mutableStateOf<Offering?>(null)
        private set

    var discount by mutableStateOf<Offering?>(null)
        private set

    /** When the member's free trial ends and the paid subscription starts (epoch millis), while it is
     *  running and set to renew: the home page says so the day before (TrialEndingBanner). */
    var trialEndsAt by mutableStateOf<Long?>(null)
        private set

    /** Whether the plans have been read from the store (a lapsed subscription is only judged then). */
    var plansKnown by mutableStateOf(false)
        private set

    /** RevenueCat has said whether the member subscribes (kept from the last launch when offline). */
    var statusKnown by mutableStateOf(false)
        private set

    /** A member without Premium, once that is known: the free day has its limits. */
    val gated: Boolean get() = !isPremium && (statusKnown || plansKnown)

    private var configured = false

    /** Whether a lower price exists, for the crown's countdown and the offer shown on closing. */
    val hasDiscount: Boolean get() = discount != null

    /** Always the yearly plan of the current offering. */
    val plan: Package? get() = main?.annual ?: main?.availablePackages?.firstOrNull()

    /**
     * Length of the free trial the member can still have on the yearly plan,
     * or null. Google Play only offers a free phase to those still eligible.
     */
    val trialDays: Int? get() = plan?.trialDays

    /**
     * Whether the member can still have the free trial (`trialEligible` on iOS).
     * Google Play only gives a free phase to those still eligible, so this is
     * whether the yearly plan has one; true while the plans load. On a debug
     * build the trial pages always show, even to a tester who used the trial.
     */
    val trialEligible: Boolean get() = BuildConfig.DEBUG || plan == null || trialDays != null

    fun start(context: Context) {
        if (BuildConfig.REVENUECAT_KEY.isEmpty() || configured) return
        Purchases.logLevel = LogLevel.WARN
        Purchases.configure(PurchasesConfiguration.Builder(context, BuildConfig.REVENUECAT_KEY).build())
        configured = true
        tagInstall()
        // RevenueCat's Meta integration sends the trials and subscriptions to Meta.
        MetaAds.shareIdentifiersWithRevenueCat(context)
        Purchases.sharedInstance.updatedCustomerInfoListener = UpdatedCustomerInfoListener { apply(it) }
    }

    /**
     * The webhook in Supabase finds the install by this attribute. Set again
     * whenever RevenueCat changes user, and after the install id was renewed.
     */
    fun tagInstall() {
        if (!configured || Analytics.installId.isEmpty()) return
        runCatching {
            Purchases.sharedInstance.setAttributes(mapOf("install_id" to Analytics.installId))
            Analytics.subscription = Analytics.subscription.copy(appUserId = Purchases.sharedInstance.appUserID)
        }
    }

    /** Tells RevenueCat which Supabase account the member uses, for the webhook (as on iOS). */
    fun identify(userId: String) {
        if (!configured || userId.isEmpty()) return
        runCatching { Purchases.sharedInstance.setAttributes(mapOf("supabase_user_id" to userId)) }
    }

    /** Loads the plans and the member's status. Fails quietly: the paywall copes with no plans. */
    suspend fun refresh() {
        if (!configured) return
        try {
            val offerings = Purchases.sharedInstance.awaitOfferings()
            // The member's status first: screens that wait for the plans to decide
            // what is locked must already know who subscribes.
            runCatching { apply(Purchases.sharedInstance.awaitCustomerInfo()) }
            val (chosen, lower) = choosePlans(offerings)
            main = chosen
            // An offering with nothing to sell is no offer at all.
            discount = lower?.takeIf { it.availablePackages.isNotEmpty() }
            plansKnown = true
        } catch (error: Exception) {
            if (error is CancellationException) throw error
        }
    }

    /**
     * The offerings of this install's version of the paywall (PaywallVariant,
     * set from Supabase). A version with nothing to sell here (a Google Play
     * plan not created yet) falls back to the current offering and the
     * offering "discount", as before the versions.
     */
    private suspend fun choosePlans(offerings: Offerings): Pair<Offering?, Offering?> {
        val row = PaywallVariant.resolve()
        // `current`: RevenueCat chooses (an Experiment or a Targeting rule of the dashboard).
        val current = offerings.current?.takeIf { it.availablePackages.isNotEmpty() }
        if (row != null && row.offering == PaywallVariant.CURRENT_OFFERING && current != null) {
            showVariant(PaywallVariant.revenueCatId(current.identifier), row)
            return current to discount(current, offerings, row.discountOffering)
        }
        val chosen = row?.let { offerings[it.offering] }?.takeIf { it.availablePackages.isNotEmpty() }
        if (row != null && chosen != null) {
            showVariant(row.id, row)
            return chosen to discount(chosen, offerings, row.discountOffering)
        }
        showVariant(PaywallVariant.DEFAULT_ID, row)
        return offerings.current to (offerings.current?.let { discount(it, offerings, DISCOUNT_OFFERING) }
            ?: offerings[DISCOUNT_OFFERING])
    }

    /**
     * The lower price that goes with an offering: the one its metadata names in
     * RevenueCat (`"discount_offering": "discount_1999"`, or `"none"` for no
     * lower price), else [fallback].
     */
    private fun discount(main: Offering, offerings: Offerings, fallback: String?): Offering? {
        val named = (main.metadata[PaywallVariant.DISCOUNT_KEY] as? String) ?: fallback
        if (named.isNullOrEmpty() || named == PaywallVariant.NO_DISCOUNT) return null
        return offerings[named]
    }

    private fun showVariant(id: String, row: PaywallVariant.Row?) {
        PaywallVariant.showing(id, row)
        // RevenueCat keeps the version on the customer, for its own charts.
        runCatching { Purchases.sharedInstance.setAttributes(mapOf("paywall_variant" to id)) }
    }

    suspend fun buy(activity: Activity, item: Package): Outcome {
        if (!configured) return Outcome.Failed("Purchases are not set up yet.")
        return try {
            val result = Purchases.sharedInstance.awaitPurchase(PurchaseParams.Builder(activity, item).build())
            apply(result.customerInfo)
            Outcome.Purchased
        } catch (error: PurchasesTransactionException) {
            if (error.userCancelled) Outcome.Cancelled else Outcome.Failed(error.error.message)
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            Outcome.Failed(error.message ?: "")
        }
    }

    /** Looks for a subscription bought with this Google Account. True when one is active. */
    suspend fun restore(): Boolean {
        if (!configured) return false
        return try {
            val info = Purchases.sharedInstance.awaitRestore()
            apply(info)
            info.entitlements[ENTITLEMENT]?.isActive == true
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            false
        }
    }

    /** Ties the purchases to the Supabase account, so they follow the member to other devices. */
    suspend fun logIn(userId: String?) {
        if (!configured || userId.isNullOrEmpty()) return
        runCatching { apply(Purchases.sharedInstance.awaitLogIn(userId).customerInfo) }
        tagInstall()
        identify(userId)
    }

    /** Back to an anonymous RevenueCat user after signing out or deleting the account. */
    suspend fun logOut() {
        if (!configured) return
        if (!Purchases.sharedInstance.isAnonymous) runCatching { apply(Purchases.sharedInstance.awaitLogOut()) }
        tagInstall()
    }

    private fun apply(info: CustomerInfo) {
        val entitlement = info.entitlements[ENTITLEMENT]
        val active = entitlement?.isActive == true
        // "trial", "intro" or "normal", as on iOS.
        val period = entitlement?.periodType?.name?.lowercase()?.takeIf { it in setOf("trial", "intro", "normal") }
        Analytics.subscription = Analytics.Subscription(
            isPremium = active,
            period = if (active) period else null,
            product = entitlement?.productIdentifier,
            expiresAt = entitlement?.expirationDate,
            willRenew = entitlement?.willRenew,
            appUserId = runCatching { Purchases.sharedInstance.appUserID }.getOrNull(),
        )
        // Recorded when the status really changes, not at each launch.
        val status = if (active) "premium_${period ?: "unknown"}" else "free"
        val known = Prefs.string(Analytics.PREMIUM_STATUS_KEY)
        if (known != status && (known != null || active)) {
            Analytics.track("premium_status_changed", mapOf(
                "status" to status,
                "before" to known,
                "product" to entitlement?.productIdentifier,
                "expires_at" to entitlement?.expirationDate,
                "will_renew" to entitlement?.willRenew,
            ))
        }
        Prefs.putString(Analytics.PREMIUM_STATUS_KEY, status)
        isPremium = active
        statusKnown = true
        // Named as on iOS ("trial"); read by name, as the period above.
        trialEndsAt = entitlement?.takeIf { active && period == "trial" && it.willRenew }?.expirationDate?.time
        Notifications.planTrialEnd(BovaryApplication.context, trialEndsAt)
    }
}

/** "year", "month" or "week", for sentences such as "per year". */
val Package.periodName: String
    get() = when (packageType) {
        PackageType.ANNUAL -> tr("year")
        PackageType.SIX_MONTH -> tr("6 months")
        PackageType.THREE_MONTH -> tr("3 months")
        PackageType.TWO_MONTH -> tr("2 months")
        PackageType.MONTHLY -> tr("month")
        PackageType.WEEKLY -> tr("week")
        else -> tr("period")
    }

/** "Yearly", "Monthly", "Weekly", or the plan's own name in Google Play. */
val Package.planName: String
    get() = when (packageType) {
        PackageType.ANNUAL -> tr("Yearly")
        PackageType.MONTHLY -> tr("Monthly")
        PackageType.WEEKLY -> tr("Weekly")
        else -> product.title
    }

/**
 * The plan's price spread over its months, formatted like the price itself
 * ("1,67 €" for 19,99 € a year). Null for plans shorter than two months.
 */
val Package.monthlyEquivalent: String?
    get() {
        val months = Trial.months(packageType) ?: return null
        return runCatching {
            NumberFormat.getCurrencyInstance(Locale.getDefault()).apply {
                currency = Currency.getInstance(product.price.currencyCode)
            }.format(Trial.perMonth(product.price.amountMicros, months))
        }.getOrNull()
    }

/** The price as Google Play formats it for the member's country. */
val Package.price: String get() = product.price.formatted

/** Zero in the plan's currency, for "nothing due today". */
val Package.zeroPrice: String
    get() = runCatching {
        NumberFormat.getCurrencyInstance(Translations.language.locale).apply {
            currency = Currency.getInstance(product.price.currencyCode)
        }.format(0)
    }.getOrDefault("0")

/** Length of the free trial in days, when the plan offers one to this member. */
val Package.trialDays: Int?
    get() = product.defaultOption?.freePhase?.billingPeriod?.let { Trial.days(it.unit, it.value) }

/** The price of this plan divided by the regular one, for the discount's percentage. */
fun Package.percentOff(regular: Package?): Int? = Trial.percentOff(product.price.amountMicros, regular?.product?.price?.amountMicros)

/** Pure parts, tested on their own. */
object Trial {
    fun days(unit: Period.Unit, value: Int): Int? = when (unit) {
        Period.Unit.DAY -> value
        Period.Unit.WEEK -> value * 7
        else -> null
    }

    /** How many months a plan lasts, for its monthly price; null below two months. */
    fun months(type: PackageType): Int? = when (type) {
        PackageType.ANNUAL -> 12
        PackageType.SIX_MONTH -> 6
        PackageType.THREE_MONTH -> 3
        PackageType.TWO_MONTH -> 2
        else -> null
    }

    /** A price in micros shared over its months, in the currency's units (the formatter rounds it, as on iOS). */
    fun perMonth(micros: Long, months: Int): java.math.BigDecimal = java.math.BigDecimal.valueOf(micros / months, 6)

    /** How much cheaper the offer is than the regular plan, in percent; null when it is not cheaper. */
    fun percentOff(offer: Long, regular: Long?): Int? {
        if (regular == null || regular <= offer || regular <= 0) return null
        return Math.round((1 - offer.toDouble() / regular) * 100).toInt()
    }
}
