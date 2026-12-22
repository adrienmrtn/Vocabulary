package com.vikstudios.bovary.ui.library

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import com.vikstudios.bovary.billing.Subscriptions
import com.vikstudios.bovary.data.GameMode
import com.vikstudios.bovary.data.Topic
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Screen
import com.vikstudios.bovary.ui.ScreenFrame
import com.vikstudios.bovary.ui.components.ListScreen
import com.vikstudios.bovary.ui.components.LockedTopicNotice
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.WordRow

@Composable
fun TopicScreen(slug: String) {
    val topic = Topic.all.firstOrNull { it.slug == slug } ?: return
    if (topic.isLocked(Subscriptions.isPremium)) {
        // However the screen was reached, a topic kept for subscribers stays closed.
        ScreenFrame(topic.name) { LockedTopicNotice() }
        return
    }
    val words = topic.words
    ListScreen(topic.name, words.isEmpty(), "No words in this topic yet.") {
        // No button when there is nothing to ask.
        if (GameMode.canPlay(words)) {
            item {
                PrimaryButton(if (words.size == 1) tr("Practice this word") else tr("Practice these %@ words", "${words.size}")) {
                    Nav.push(Screen.Game(GameMode.SHUFFLE.id, topic.name, words.map { it.text }, topic.slug))
                }
            }
        }
        items(words.size, key = { words[it].text }) { WordRow(words[it]) }
    }
}
