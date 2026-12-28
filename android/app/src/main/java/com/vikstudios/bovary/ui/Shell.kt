package com.vikstudios.bovary.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import com.vikstudios.bovary.data.League
import com.vikstudios.bovary.data.Rewards
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.StreakFreeze
import com.vikstudios.bovary.data.duels.DuelLinkInbox
import com.vikstudios.bovary.data.duels.DuelLiveService
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.LocalPanelWidth
import com.vikstudios.bovary.ui.components.MedalBannerHost
import com.vikstudios.bovary.ui.components.PageWidth
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.duels.social.DuelInviteBannerHost
import com.vikstudios.bovary.ui.feed.FeedBars
import com.vikstudios.bovary.ui.onboarding.findActivity
import com.vikstudios.bovary.ui.profile.LeagueOutcomeView
import kotlin.math.roundToInt

private data class TabItem(val title: String, val on: ImageVector, val off: ImageVector)

private val tabs = listOf(
    TabItem("Words", Icons.Filled.Home, Icons.Outlined.Home),
    TabItem("Explore", Icons.Filled.GridView, Icons.Outlined.GridView),
    TabItem("Practice", Icons.Filled.School, Icons.Outlined.School),
    TabItem("Duels", Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents),
    TabItem("Profile", Icons.Filled.Person, Icons.Outlined.Person),
)

/** The room the floating tab bar takes above the system's navigation bar, kept free on every tab but the feed. */
object TabBarLayout {
    val space = 76.dp
}

/** Whether the tab bar shows. A screen that needs the whole height hides it with `HidesTabBar()`. */
object TabBarState {
    private var hiders by mutableIntStateOf(0)
    val visible: Boolean get() = hiders == 0

    fun hide() {
        hiders++
    }

    fun show() {
        hiders = maxOf(0, hiders - 1)
    }
}

/** While on screen, the tab bar steps aside. */
@Composable
fun HidesTabBar() = DisposableEffect(Unit) {
    TabBarState.hide()
    onDispose { TabBarState.show() }
}

/** The five tabs, each with its own stack of screens, and the sheets above them. */
@Composable
fun MainTabs() {
    val tab = Settings.selectedTab.value.coerceIn(0, Nav.TABS - 1)
    val stack = Nav.stacks[tab]
    // The system back closes a sheet, then a screen, then leaves the app.
    BackHandler(enabled = Nav.sheets.isNotEmpty() || stack.isNotEmpty()) { Nav.back() }
    val activity = androidx.compose.ui.platform.LocalContext.current.findActivity()
    LaunchedEffect(Unit) { activity?.let { ReviewPrompt.maybeAsk(it) } }
    val feedRoot = tab == 0 && stack.isEmpty()
    // The feed's pictures run under the status bar, until a sheet covers them: its icons turn
    // light over a dark one. The navigation bar stands on the white tab bar.
    SystemBarIcons(darkContent = !(feedRoot && FeedBars.darkOnTop && Nav.sheets.isEmpty()))
    val whole = stack.lastOrNull() is Screen.Game || !TabBarState.visible

    // What follows the app coming and going: the week's league, the medals, the friends' green dot.
    LifecycleStartEffect(Unit) {
        League.refresh()
        StreakFreeze.refresh()
        Rewards.check()
        DuelLiveService.start()
        onStopOrDispose { DuelLiveService.stop() }
    }
    // A friend link opened from outside: the Duels tab takes it.
    val link = DuelLinkInbox.pending
    LaunchedEffect(link) {
        if (link == null) return@LaunchedEffect
        DuelLinkInbox.pending = null
        Nav.openTab(Nav.DUELS)
        Nav.present(Sheet.FriendLink(link))
    }

    // A list stays where it was left while another screen or tab covers it; a screen popped is forgotten.
    val saved = rememberSaveableStateHolder()
    val alive = Nav.stacks.flatMapIndexed { index, screens -> screens.map { "$index/$it" } }.toSet()
    val known = remember { mutableSetOf<String>() }
    LaunchedEffect(alive) {
        (known - alive).forEach { saved.removeState(it) }
        known.clear()
        known += alive
    }

    Box(Modifier.fillMaxSize().background(Palette.cream)) {
        // A game fills the screen, above the gesture bar. The feed runs under the
        // floating bar, whose room each of its pages keeps free; every other
        // screen stops above it, so nothing is out of reach under it.
        val room = when {
            whole -> Modifier.navigationBarsPadding()
            feedRoot -> Modifier
            else -> Modifier.navigationBarsPadding().padding(bottom = TabBarLayout.space)
        }
        Box(Modifier.fillMaxSize().then(room)) {
            AnimatedContent(
                targetState = tab to stack.lastOrNull(),
                transitionSpec = {
                    if (initialState.first != targetState.first) {
                        fadeIn(tween(160)).togetherWith(fadeOut(tween(120)))
                    } else if (targetState.second != null && (initialState.second == null ||
                            stack.indexOf(initialState.second) < stack.lastIndex)) {
                        slideInHorizontally(tween(280)) { it / 3 } + fadeIn(tween(200)) togetherWith
                            fadeOut(tween(160))
                    } else {
                        fadeIn(tween(200)) togetherWith slideOutHorizontally(tween(260)) { it / 3 } + fadeOut(tween(200))
                    }
                },
                label = "screen",
            ) { (shownTab, screen) ->
                saved.SaveableStateProvider(if (screen == null) "$shownTab" else "$shownTab/$screen") {
                    if (screen == null) TabRoot(shownTab) else ScreenContent(screen)
                }
            }
        }
        // Since 1.0.2 the tabs are switched by a floating bar of Bovary's own.
        // A game fills the screen, as on iOS: the bar comes back with Done.
        AnimatedVisibility(!whole, Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(250)) { it } + fadeIn(tween(250)),
            exit = slideOutVertically(tween(250)) { it } + fadeOut(tween(250))) {
            FloatingTabBar(tab) { index ->
                if (index == tab) {
                    Nav.popToRoot(index)
                } else {
                    Haptics.select()
                    Settings.selectedTab.value = index
                }
            }
        }
        SheetHost()
        League.outcome?.let { outcome ->
            BackHandler { League.outcome = null }
            Cover { LeagueOutcomeView(outcome) { League.outcome = null } }
        }
        MedalBannerHost(Modifier.align(Alignment.TopCenter))
        DuelInviteBannerHost(Modifier.align(Alignment.TopCenter))
    }
}

/**
 * The five tabs, the same on every tab: a white bar with a thin line above
 * it, flush with the bottom edge of the screen.
 */
@Composable
private fun FloatingTabBar(selection: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color.White)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.line))
        Row(Modifier.fillMaxWidth().navigationBarsPadding().wideMargins().padding(horizontal = 6.dp)) {
            tabs.forEachIndexed { index, item ->
                val on = index == selection
                val tint by animateColorAsState(if (on) Palette.ink else Color(0xFF6B6661), tween(250), label = "tint")
                Column(
                    Modifier
                        .weight(1f)
                        .semantics { selected = on }
                        .pressable { onSelect(index) }
                        .padding(top = 9.dp, bottom = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(if (on) item.on else item.off, null, tint = tint, modifier = Modifier.size(22.dp))
                    FitText(tr(item.title), sans(11, if (on) FontWeight.Bold else FontWeight.Medium), tint, minScale = 0.7f,
                        modifier = Modifier.padding(horizontal = 2.dp))
                }
            }
        }
    }
}

/** Every open sheet, the last one on top. */
@Composable
fun SheetHost() {
    Nav.sheets.forEach { entry ->
        key(entry) { SheetPanel(entry) }
    }
}

@Composable
private fun SheetPanel(entry: Nav.SheetEntry) {
    if (entry.sheet.fullScreen) {
        FullScreenPanel(entry)
        return
    }
    val appear = remember { MutableTransitionState(false) }.apply { targetState = true }
    var drag by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val scrim by animateFloatAsState(if (appear.currentState) 0.35f else 0f, tween(250), label = "scrim")
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = scrim)).semantics { contentDescription = tr("Close") }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                Nav.sheets.remove(entry)
            })
        // Never under the status bar, whatever the screen's height.
        AnimatedVisibility(appear, Modifier.align(Alignment.BottomCenter).statusBarsPadding().padding(top = 8.dp).widthIn(max = PageWidth),
            enter = slideInVertically(tween(320)) { it }, exit = fadeOut()) {
            val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .then(if (entry.sheet.compact) Modifier else Modifier.fillMaxHeight())
                    .offset { IntOffset(0, drag.roundToInt()) }
                    .clip(shape)
                    .background(Palette.cream)
                    // Catches taps, so they do not reach the scrim.
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                // The handle: dragging it down far enough closes the sheet.
                Box(
                    Modifier.fillMaxWidth().height(22.dp).draggable(
                        rememberDraggableState { delta -> drag = (drag + delta).coerceAtLeast(0f) },
                        Orientation.Vertical,
                        onDragStopped = {
                            if (drag > with(density) { 120.dp.toPx() }) Nav.sheets.remove(entry) else drag = 0f
                        },
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(36.dp, 5.dp).clip(CircleShape).background(Palette.line))
                }
                Box(Modifier.weight(1f, fill = !entry.sheet.compact).fillMaxWidth()) {
                    CompositionLocalProvider(LocalInSheet provides true, LocalPanelWidth provides PageWidth) {
                        val screen = entry.stack.lastOrNull()
                        if (screen != null) ScreenContent(screen) else SheetContent(entry.sheet)
                    }
                }
            }
        }
    }
}

/** A sheet that covers everything, as a `.fullScreenCover` does on iOS: the stories, the lessons, the games. */
@Composable
private fun FullScreenPanel(entry: Nav.SheetEntry) = Cover {
    val screen = entry.stack.lastOrNull()
    if (screen != null) ScreenContent(screen) else SheetContent(entry.sheet)
}

@Composable
private fun Cover(content: @Composable () -> Unit) {
    val appear = remember { MutableTransitionState(false) }.apply { targetState = true }
    AnimatedVisibility(appear, enter = slideInVertically(tween(320)) { it } + fadeIn(tween(200)), exit = fadeOut()) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Palette.cream)
                // Catches taps, so they do not reach the screen under it.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            CompositionLocalProvider(LocalInSheet provides true, content = content)
        }
    }
}

/**
 * The frame of a pushed screen, as a Material top app bar: the back arrow,
 * the title next to it, room for buttons at the end, and the cream ground.
 */
@Composable
fun ScreenFrame(
    title: String,
    modifier: Modifier = Modifier,
    showBack: Boolean = true,
    /** As tall as its content, for a sheet that is (`Sheet.compact`). */
    compact: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    Column(modifier.then(if (compact) Modifier.fillMaxWidth() else Modifier.fillMaxSize()).background(Palette.cream)) {
        Row(Modifier.fillMaxWidth().statusBarsPaddingIfRoot().heightIn(min = 64.dp)
            .padding(start = if (showBack) 4.dp else 20.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (showBack) {
                val label = tr("Back")
                IconButton(onClick = { Nav.back() }, modifier = Modifier.semantics { contentDescription = label }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Palette.ink, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(4.dp))
            }
            Text(tr(title), style = sans(20, FontWeight.SemiBold), color = Palette.ink, maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(vertical = 8.dp).semantics { heading() })
            Row(horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically, content = actions)
        }
        Box(Modifier.weight(1f, fill = !compact).fillMaxWidth(), content = content)
    }
}

/** A text button for a frame's toolbar ("Done", "Save"). The key is translated here. */
@Composable
fun ToolbarButton(title: String, enabled: Boolean = true, bold: Boolean = true, onClick: () -> Unit) {
    Text(tr(title), style = sans(17, if (bold) FontWeight.SemiBold else FontWeight.Normal),
        color = if (enabled) Palette.brandBlue else Palette.muted.copy(alpha = 0.5f), maxLines = 1,
        modifier = Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp))
            .clickable(enabled = enabled) { onClick() }.padding(horizontal = 12.dp, vertical = 12.dp))
}

/** True inside a sheet, where the status bar is already out of the way. */
val LocalInSheet = staticCompositionLocalOf { false }

/** Pushed screens sit under the status bar; inside a sheet they do not need to. */
@Composable
private fun Modifier.statusBarsPaddingIfRoot(): Modifier =
    if (LocalInSheet.current) this else this.statusBarsPadding()

/**
 * Light or dark icons in the status and navigation bars. The app keeps its
 * own light palette whatever the system theme, so the icons follow what is
 * drawn under them, not the system.
 */
@Composable
fun SystemBarIcons(darkContent: Boolean, darkNavigation: Boolean = true) {
    val view = LocalView.current
    if (view.isInEditMode) return
    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = darkContent
        controller.isAppearanceLightNavigationBars = darkNavigation
    }
}
