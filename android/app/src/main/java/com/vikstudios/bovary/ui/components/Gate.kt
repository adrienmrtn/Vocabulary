package com.vikstudios.bovary.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.data.Topic
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.Screen
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.serif

/**
 * The one way into a topic. A topic kept for subscribers opens the offer
 * instead of its destination, and opens normally once the member subscribes.
 */
fun openTopic(topic: Topic, destination: Screen) {
    if (topic.isLocked(Subscriptions.isPremium)) {
        Haptics.tap()
        Nav.present(Sheet.Offer(source = "topic_lock"))
    } else {
        Nav.push(destination)
    }
}

/** What a topic kept for subscribers shows to everyone else, wherever it was opened from. */
@Composable
fun LockedTopicNotice() {
    Column(Modifier.fillMaxSize().background(Palette.cream).wideMargins().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)) {
        Box(Modifier.size(84.dp).clip(CircleShape).background(Palette.blueTint), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Lock, null, tint = Palette.brandBlue, modifier = Modifier.size(34.dp))
        }
        Text(tr("All ten, in your feed, your lists and your games."), style = serif(20, bold = false), color = Palette.muted,
            textAlign = TextAlign.Center)
        PrimaryButton("Unlock all of Bovary") { Nav.present(Sheet.Offer(source = "locked_topic")) }
    }
}

/** Runs the action for a subscriber; opens the offer for anyone else. `source` is for the analytics. */
fun withPremium(source: String, action: () -> Unit) {
    if (Subscriptions.isPremium) action() else {
        Haptics.tap()
        Nav.present(Sheet.Offer(source = source))
    }
}
