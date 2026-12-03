package com.vikstudios.bovary

import android.app.Application
import com.vikstudios.bovary.backend.Backend
import com.vikstudios.bovary.billing.DiscountWindow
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
        Backend.start()
    }
}
