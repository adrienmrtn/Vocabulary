package com.vikstudios.bovary.analytics

import android.app.Application
import android.content.Context
import android.os.Bundle
import android.util.Log
import com.facebook.FacebookSdk
import com.facebook.appevents.AppEventsConstants
import com.facebook.appevents.AppEventsLogger
import com.revenuecat.purchases.Purchases
import com.vikstudios.bovary.R

/**
 * Meta (Facebook and Instagram ads): the SDK that tells Meta which ads bring
 * installs, trials and subscriptions, so the campaigns can be measured and optimised.
 * The same as MetaAds.swift on iOS.
 *
 * The app's Meta identifiers come from META_APP_ID and META_CLIENT_TOKEN
 * (build.gradle.kts). Left empty, the SDK is never started and every call here
 * does nothing.
 *
 * The events Meta receives are chosen in one place, [forward], from the events
 * the app already records for Supabase: nothing else in the app talks to Meta.
 */
object MetaAds {
    /** Also sends the trials and the subscriptions bought in the app. Off: RevenueCat's
     *  Meta integration sends them from its servers, so the SDK's automatic logging is off
     *  too (set in [start], and "Log in-app events automatically" = No at Meta), or Meta
     *  would count each purchase twice. */
    private const val SENDS_PURCHASES = false

    private var logger: AppEventsLogger? = null

    /** At launch, from the application. */
    fun start(app: Application) {
        val id = app.getString(R.string.facebook_app_id)
        val token = app.getString(R.string.facebook_client_token)
        if (id.isBlank() || token.isBlank()) return
        try {
            FacebookSdk.setApplicationId(id)
            FacebookSdk.setClientToken(token)
            FacebookSdk.setAutoInitEnabled(true)
            // Purchases reach Meta only through RevenueCat (see SENDS_PURCHASES): the SDK
            // must not log Google Play purchases on its own. Set before the SDK starts,
            // it wins over the manifest's AutoLogAppEventsEnabled.
            FacebookSdk.setAutoLogAppEventsEnabled(false)
            if (!FacebookSdk.isInitialized()) initialize(app)
            FacebookSdk.fullyInitialize()
            // With automatic logging off, this is what tells Meta about the install and each
            // launch: it follows the activities, so every return to the front counts
            // (`MetaAds.activate()` on iOS, called each time the app becomes active).
            AppEventsLogger.activateApp(app)
            logger = AppEventsLogger.newLogger(app)
        } catch (error: Exception) {
            Log.w("MetaAds", "Meta's SDK did not start", error)
        }
    }

    /**
     * RevenueCat's Meta integration sends the trials, conversions and renewals from
     * its servers; it matches them to the install by Meta's anonymous ID and the
     * advertising identifier. Called once RevenueCat is configured.
     */
    fun shareIdentifiersWithRevenueCat(context: Context) {
        if (logger == null || !Purchases.isConfigured) return
        try {
            Purchases.sharedInstance.setFBAnonymousID(AppEventsLogger.getAnonymousAppDeviceGUID(context))
            Purchases.sharedInstance.collectDeviceIdentifiers()
        } catch (error: Exception) {
            Log.w("MetaAds", "RevenueCat did not take Meta's identifiers", error)
        }
    }

    /** The SDK reads the manifest once here; its own start-up was turned off (AutoInitEnabled). */
    @Suppress("DEPRECATION")
    private fun initialize(app: Application) = FacebookSdk.sdkInitialize(app)

    /**
     * Called by Analytics for every event: the few that matter to the ads go on to Meta,
     * under Meta's standard names so its campaigns can optimise for them.
     */
    fun forward(name: String, props: Map<String, Any?>) {
        val logger = logger ?: return
        val value = (props["price"] as? Number)?.toDouble()
        val parameters = Bundle().apply {
            (props["currency"] as? String)?.let { putString(AppEventsConstants.EVENT_PARAM_CURRENCY, it) }
            (props["product"] as? String)?.let { putString(AppEventsConstants.EVENT_PARAM_CONTENT_ID, it) }
        }
        fun log(event: String, bundle: Bundle = parameters) {
            if (value != null) logger.logEvent(event, value, bundle) else logger.logEvent(event, bundle)
        }
        try {
            when (name) {
                "onboarding_completed" -> logger.logEvent(AppEventsConstants.EVENT_NAME_COMPLETED_REGISTRATION,
                    Bundle().apply { putString(AppEventsConstants.EVENT_PARAM_REGISTRATION_METHOD, "onboarding") })
                "account_connected" -> logger.logEvent("AccountConnected", Bundle().apply {
                    putString(AppEventsConstants.EVENT_PARAM_REGISTRATION_METHOD, props["provider"] as? String ?: "unknown")
                })
                "paywall_viewed" -> {
                    parameters.putString(AppEventsConstants.EVENT_PARAM_CONTENT_TYPE, "paywall")
                    logger.logEvent(AppEventsConstants.EVENT_NAME_VIEWED_CONTENT, parameters)
                }
                "purchase_started" -> log(AppEventsConstants.EVENT_NAME_INITIATED_CHECKOUT)
                "purchase_completed" -> if (SENDS_PURCHASES) {
                    val trial = (props["trial_days"] as? Number)?.toInt() ?: 0
                    log(if (trial > 0) AppEventsConstants.EVENT_NAME_START_TRIAL else AppEventsConstants.EVENT_NAME_SUBSCRIBE)
                }
                "level_finished" -> {
                    val level = (props["level"] as? Number)?.toInt()
                    if (props["passed"] == true && props["replay"] != true && level != null) {
                        logger.logEvent(AppEventsConstants.EVENT_NAME_ACHIEVED_LEVEL,
                            Bundle().apply { putString(AppEventsConstants.EVENT_PARAM_LEVEL, "$level") })
                    }
                }
                "acquisition_source" -> logger.logEvent("AcquisitionSource",
                    Bundle().apply { putString("source", props["source"] as? String ?: "unknown") })
            }
        } catch (error: Exception) {
            Log.w("MetaAds", "Meta did not take $name", error)
        }
    }
}
