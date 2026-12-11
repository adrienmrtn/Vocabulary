package com.vikstudios.bovary

import android.app.Application
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.analytics.MetaAds
import com.vikstudios.bovary.backend.Backend
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.vikstudios.bovary.billing.DiscountWindow
import com.vikstudios.bovary.billing.Subscriptions
import kotlinx.coroutines.launch
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.Prefs
import com.vikstudios.bovary.data.ReviewStore
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.ui.Speaker

class BovaryApplication : Application() {
    companion object {
        /** The application, for the places that need a context and are not on screen. */
        lateinit var context: BovaryApplication
            private set
    }

    override fun onCreate() {
        super.onCreate()
        context = this
        Prefs.init(this)
        Translations.init(this)
        Catalog.init(this)
        UserStore.load()
        ReviewStore.load()
        DiscountWindow.load()
        Speaker.init(this)
        // Before RevenueCat, which is given the install id.
        Analytics.start(this)
        // Meta's SDK, for the ads: before the first events, so the launch counts.
        MetaAds.start(this)
        Subscriptions.start(this)
        Backend.start()
        // The plans and the member's status, again each time the app comes to the front.
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                owner.lifecycleScope.launch { Subscriptions.refresh() }
            }
        })
    }
}
