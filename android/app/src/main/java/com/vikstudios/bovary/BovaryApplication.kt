package com.vikstudios.bovary

import android.app.Application
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.Prefs
import com.vikstudios.bovary.data.ReviewStore
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.UserStore
import com.vikstudios.bovary.ui.Speaker

class BovaryApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        Translations.init(this)
        Catalog.init(this)
        UserStore.load()
        ReviewStore.load()
        Speaker.init(this)
    }
}
