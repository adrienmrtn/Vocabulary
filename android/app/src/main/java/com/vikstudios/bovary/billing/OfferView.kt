package com.vikstudios.bovary.billing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

/** The paywall. Completed in the subscription step; for now it moves straight on. */
@Composable
fun OfferView(onContinue: () -> Unit, discountFirst: Boolean = false) {
    LaunchedEffect(Unit) { onContinue() }
}
