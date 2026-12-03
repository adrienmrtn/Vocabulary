package com.vikstudios.bovary.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.vikstudios.bovary.analytics.Analytics
import com.vikstudios.bovary.data.IconOptions

/**
 * Switches the real Home Screen icon. Each character and background pair is
 * an activity-alias of the main activity, named "Icon_<character>_<background>"
 * (see the manifest); exactly one is enabled at a time.
 */
object AppIcon {
    fun alias(character: Int, background: Int) = "com.vikstudios.bovary.Icon_${character}_$background"

    fun apply(context: Context, character: Int, background: Int) {
        val chosenCharacter = character.coerceIn(0, IconOptions.characters.size - 1)
        val chosenBackground = background.coerceIn(0, IconOptions.backgrounds.size - 1)
        val wanted = alias(chosenCharacter, chosenBackground)
        val manager = context.packageManager
        val current = currentAlias(context)
        if (current == wanted) return
        val ok = runCatching {
            // The new icon first, so the app always has one on the Home Screen.
            manager.setComponentEnabledSetting(ComponentName(context, wanted),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            for (c in IconOptions.characters.indices) {
                for (b in IconOptions.backgrounds.indices) {
                    val name = alias(c, b)
                    if (name == wanted) continue
                    manager.setComponentEnabledSetting(ComponentName(context, name),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
                }
            }
        }.isSuccess
        Analytics.track("app_icon_applied", mapOf(
            "icon" to if (chosenCharacter == 0 && chosenBackground == 0) "default" else "${chosenCharacter}_$chosenBackground",
            "character" to chosenCharacter, "background" to chosenBackground, "ok" to ok,
        ))
    }

    private fun currentAlias(context: Context): String? {
        val manager = context.packageManager
        for (c in IconOptions.characters.indices) {
            for (b in IconOptions.backgrounds.indices) {
                val name = alias(c, b)
                val state = manager.getComponentEnabledSetting(ComponentName(context, name))
                val enabled = state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                    (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && c == 0 && b == 0)
                if (enabled) return name
            }
        }
        return null
    }
}
