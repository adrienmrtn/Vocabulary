package com.vikstudios.bovary.billing

import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.backend.Backend
import com.vikstudios.bovary.data.Prefs
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.random.Random

/**
 * Which version of the paywall this install sees, set from Supabase (table
 * `paywall_variants`) without an app update, as `PaywallVariant` on iOS.
 *
 * Each version names a RevenueCat offering for the paywall (the paywall sells
 * its yearly plan only) and, maybe, the
 * offering of the lower price shown once the paywall is closed. Each install
 * draws its version once, by weight, among the versions whose weight is above
 * 0, and keeps it: a new weight only changes what the next installs draw. A
 * version deleted from the table sends its installs to a new draw.
 *
 * A version whose offering is `current` hands the choice to RevenueCat: the
 * paywall shows the customer's current offering, so an Experiment (A/B/C test
 * of prices, with or without trial) or a Targeting rule set in the RevenueCat
 * dashboard decides, with no app update. The lower price is then the offering
 * named by the metadata `discount_offering` of that offering.
 *
 * Without any version (no weight above 0, or Supabase never reached), the
 * paywall shows RevenueCat's current offering and the offering "discount".
 */
object PaywallVariant {
    @Serializable
    data class Row(
        val id: String,
        val weight: Int = 0,
        val offering: String,
        @SerialName("discount_offering") val discountOffering: String? = null,
    )

    /** The name recorded when the paywall shows the current offering. */
    const val DEFAULT_ID = "default"

    /** The offering of a version that lets RevenueCat choose (Experiments, Targeting): the customer's current offering. */
    const val CURRENT_OFFERING = "current"
    /** The key of an offering's metadata, in RevenueCat, that names its lower price. */
    const val DISCOUNT_KEY = "discount_offering"
    /** That metadata's value for no lower price. */
    const val NO_DISCOUNT = "none"

    /** The name recorded for an offering RevenueCat chose: `rc_` and its identifier, in the letters the database keeps. */
    fun revenueCatId(offering: String): String =
        ("rc_" + offering.lowercase().map { if (it in 'a'..'z' || it in '0'..'9' || it == '_') it else '_' }.joinToString(""))
            .take(40)

    private const val ASSIGNED_KEY = "paywallVariant"
    private const val REPORTED_KEY = "paywallVariantReported"

    private val json = Json { ignoreUnknownKeys = true }

    /** The version drawn for this install, kept between launches. */
    var assigned: Row?
        get() = Prefs.string(ASSIGNED_KEY)?.let { runCatching { json.decodeFromString<Row>(it) }.getOrNull() }
        set(value) = Prefs.putString(ASSIGNED_KEY, value?.let { json.encodeToString(Row.serializer(), it) })

    /**
     * The version the paywall shows now: the one drawn, or "default" when the
     * paywall shows the current offering. Every paywall and purchase event carries it.
     */
    @Volatile
    var current: String = DEFAULT_ID
        private set

    /** The versions in Supabase, read once per launch. */
    private var rows: List<Row>? = null
    private val lock = Mutex()

    /** The version of this install: drawn now if it has none yet. Null means the current offering. */
    suspend fun resolve(): Row? {
        val table = lock.withLock { rows ?: fetch()?.also { rows = it } }
            // Supabase out of reach: the version drawn on an earlier launch, if any. The next paywall asks again.
            ?: return assigned
        val chosen = choose(table, assigned, Random.nextDouble())
        assigned = chosen
        return chosen
    }

    /**
     * Keeps the version already drawn while it is in the table (with its
     * offerings as they are now), or draws one by weight.
     */
    fun choose(rows: List<Row>, kept: Row?, roll: Double): Row? {
        if (kept != null) rows.firstOrNull { it.id == kept.id }?.let { return it }
        return draw(rows, roll)
    }

    /** One version, each with a chance proportional to its weight. [roll] is in [0, 1). */
    fun draw(rows: List<Row>, roll: Double): Row? {
        val candidates = rows.filter { it.weight > 0 }.sortedBy { it.id }
        val total = candidates.sumOf { it.weight }
        if (total <= 0) return null
        var point = roll * total
        for (row in candidates) {
            point -= row.weight
            if (point < 0) return row
        }
        return candidates.last()
    }

    /** Records the version the paywall shows, once each time it changes. */
    fun showing(id: String, assigned: Row?) {
        current = id
        if (Prefs.string(REPORTED_KEY) == id) return
        Prefs.putString(REPORTED_KEY, id)
        Analytics.track("paywall_variant", mapOf(
            "variant" to id, "assigned" to assigned?.id,
            "offering" to assigned?.offering, "discount_offering" to assigned?.discountOffering,
        ))
    }

    /** The events that say which version they come from. */
    fun concerns(event: String): Boolean =
        event.startsWith("paywall_") || event.startsWith("purchase_") || event.startsWith("restore_") ||
            event.startsWith("trial_") || event == "onboarding_trial_step" || event == "premium_status_changed" ||
            event == "premium_crown_tapped"

    /** The table, or null when it doesn't answer within five seconds: the plans can't wait longer. */
    private suspend fun fetch(): List<Row>? = try {
        withTimeoutOrNull(5_000) {
            val text = Backend.client.from("paywall_variants")
                .select(Columns.list("id", "weight", "offering", "discount_offering")).data
            json.decodeFromString<List<Row>>(text)
        }
    } catch (error: Exception) {
        if (error is CancellationException && error !is kotlinx.coroutines.TimeoutCancellationException) throw error
        null
    }
}
