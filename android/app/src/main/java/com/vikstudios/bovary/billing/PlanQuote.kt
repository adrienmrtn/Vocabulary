package com.vikstudios.bovary.billing

import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PackageType
import com.vikstudios.bovary.data.tr

/**
 * What a plan costs, already formatted, as `PlanQuote` on iOS. Built from a
 * RevenueCat package, or made up for previews, where no plan can load.
 *
 * The free days are those Google Play offers this member on the plan: Play
 * only gives a free phase to those still eligible, so a member who had the
 * trial gets a quote without one.
 */
class PlanQuote private constructor(
    val item: Package?,
    val price: String,
    val monthly: String?,
    val zero: String,
    val trialDays: Int?,
    /** The price in millionths of the currency, for the discount's percentage. */
    val amountMicros: Long,
    val periodName: String,
    val planName: String,
) {
    constructor(item: Package) : this(
        item = item,
        price = item.price,
        monthly = item.monthlyEquivalent,
        zero = item.zeroPrice,
        trialDays = item.trialDays,
        amountMicros = item.product.price.amountMicros,
        periodName = item.periodName,
        planName = item.planName,
    )

    /** How much cheaper this plan is than [other], in percent; 0 when it is not. */
    fun discount(against: PlanQuote): Int = Trial.percentOff(amountMicros, against.amountMicros) ?: 0

    companion object {
        private fun preview(price: String, monthly: String, micros: Long) = PlanQuote(
            item = null, price = price, monthly = monthly, zero = "0,00 €", trialDays = 3,
            amountMicros = micros, periodName = tr("year"), planName = tr("Yearly"),
        )

        val previewMain: PlanQuote get() = preview("19,99 €", "1,67 €", 19_990_000)
        val previewDiscount: PlanQuote get() = preview("14,99 €", "1,25 €", 14_990_000)

        /** The yearly plan of the current offering, once the plans are known. */
        val main: PlanQuote? get() = Subscriptions.plan?.let(::PlanQuote)

        /** The lower price, offered once the main offer is closed. */
        val discount: PlanQuote?
            get() = Subscriptions.discount?.let { it.annual ?: it.availablePackages.firstOrNull() }?.let(::PlanQuote)

        /** Every plan of the current offering, the yearly one first. */
        val plans: List<PlanQuote>
            get() {
                val packages = Subscriptions.main?.availablePackages.orEmpty()
                if (packages.isEmpty()) return listOfNotNull(main)
                return packages.sortedBy { if (it.packageType == PackageType.ANNUAL) 0 else 1 }.map(::PlanQuote)
            }
    }
}
