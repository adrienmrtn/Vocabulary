package com.vikstudios.bovary.backend

import android.app.Activity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The link to Supabase. Completed in the backend step. */
object Backend {
    enum class Provider { APPLE, GOOGLE }

    class Cancelled : Exception()

    /** Whether the member signed in with Apple or Google (an anonymous account does not count). */
    var hasAccount by mutableStateOf(false)
        private set

    var accountEmail by mutableStateOf<String?>(null)
        private set

    suspend fun signIn(activity: Activity, provider: Provider) {
        throw Cancelled()
    }

    suspend fun signOut() = Unit

    suspend fun deleteAccount() = Unit

    suspend fun deleteMyData() = Unit

    fun isCancellation(error: Throwable) = error is Cancelled
}
