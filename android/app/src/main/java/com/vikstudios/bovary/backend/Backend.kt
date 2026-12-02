package com.vikstudios.bovary.backend

import android.app.Activity

/** The link to Supabase. Completed in the backend step. */
object Backend {
    enum class Provider { APPLE, GOOGLE }

    class Cancelled : Exception()

    suspend fun signIn(activity: Activity, provider: Provider) {
        throw Cancelled()
    }

    fun isCancellation(error: Throwable) = error is Cancelled
}
