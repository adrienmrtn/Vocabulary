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
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.vikstudios.bovary.billing.OfferView
import com.vikstudios.bovary.data.Settings
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.feed.ExpressionStoryView
import com.vikstudios.bovary.ui.feed.FitText
import com.vikstudios.bovary.ui.onboarding.findActivity
import com.vikstudios.bovary.ui.screens.AddWordSheet
import com.vikstudios.bovary.ui.screens.FeedSheet
import com.vikstudios.bovary.ui.screens.SaveToCollectionSheet
import com.vikstudios.bovary.ui.screens.ScreenContent
import com.vikstudios.bovary.ui.screens.TabRoot
import com.vikstudios.bovary.ui.screens.WordDetailView
import kotlin.math.roundToInt

private data class TabItem(val title: String, val on: ImageVector, val off: ImageVector)

private val tabs = listOf(
    TabItem("Words", Icons.Filled.Home, Icons.Outlined.Home),
    TabItem("Topics", Icons.Filled.GridView, Icons.Outlined.GridView),
    TabItem("Practice", Icons.Filled.School, Icons.Outlined.School),
    TabItem("Stats", Icons.Filled.BarChart, Icons.Outlined.BarChart),
    TabItem("Profile", Icons.Filled.Person, Icons.Outlined.Person),
)

/** The room the floating tab bar takes above the system's navigation bar, kept free on every tab but the feed. */
object TabBarLayout {
    val space = 76.dp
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
    // The word feed is drawn on its theme's colour, often a dark one: the
    // system bars' icons turn light over it, dark everywhere else.
    val feedRoot = tab == 0 && stack.isEmpty()
    val darkGround = feedRoot && AppTheme.at(Settings.theme.value).ground.luminance() < 0.5f
    SystemBarIcons(darkContent = !darkGround, darkNavigation = !darkGround)
    val game = stack.lastOrNull() is Screen.Game

    Box(Modifier.fillMaxSize().background(Palette.cream)) {
        // A game fills the screen, above the gesture bar. The feed runs under the
        // floating bar, whose room each of its pages keeps free; every other
        // screen stops above it, so nothing is out of reach under it.
        val room = when {
            game -> Modifier.navigationBarsPadding()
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
                if (screen == null) TabRoot(shownTab) else ScreenContent(screen)
            }
        }
        // Since 1.0.2 the tabs are switched by a floating bar of Bovary's own.
        // A game fills the screen, as on iOS: the bar comes back with Done.
        AnimatedVisibility(!game, Modifier.align(Alignment.BottomCenter),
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
    }
}

/**
 * The five tabs on a white pill that floats above the page, the current one
 * on a mint ground. On the feed, the bar takes the colours of the feed's
 * theme, so it never sits as a white slab on a coloured page.
 */
@Composable
private fun FloatingTabBar(selection: Int, onSelect: (Int) -> Unit) {
    val themeIndex = Settings.theme.value
    val theme = if (selection == 0 && themeIndex != 0) AppTheme.at(themeIndex) else null
    val motion = tween<Color>(250)
    val ground by animateColorAsState(theme?.ground ?: Color.White, motion, label = "ground")
    val wash by animateColorAsState(theme?.text?.copy(alpha = 0.07f) ?: Color.Transparent, motion, label = "wash")
    val edge by animateColorAsState(theme?.text?.copy(alpha = 0.12f) ?: Palette.line, motion, label = "edge")
    val shadow = (if (theme == null) Palette.deepTeal else Color.Black).copy(alpha = 0.14f)
    Row(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 14.dp, bottom = 8.dp)
            .shadow(14.dp, CircleShape, ambientColor = shadow, spotColor = shadow)
            .clip(CircleShape)
            .background(ground)
            .background(wash)
            .border(1.dp, edge, CircleShape)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        tabs.forEachIndexed { index, item ->
            val on = index == selection
            val tint by animateColorAsState(
                when {
                    on -> theme?.text ?: Palette.deepTeal
                    else -> theme?.text?.copy(alpha = 0.65f) ?: Palette.muted
                }, motion, label = "tint")
            val fill by animateColorAsState(
                if (on) theme?.text?.copy(alpha = 0.14f) ?: Palette.mint else Color.Transparent, motion, label = "fill")
            Column(
                Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(fill)
                    .semantics { selected = on }
                    .pressable { onSelect(index) }
                    .padding(vertical = 7.dp),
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
        AnimatedVisibility(appear, Modifier.align(Alignment.BottomCenter).statusBarsPadding().padding(top = 8.dp),
            enter = slideInVertically(tween(320)) { it }, exit = fadeOut()) {
            val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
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
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    CompositionLocalProvider(LocalInSheet provides true) {
                        val screen = entry.stack.lastOrNull()
                        if (screen != null) ScreenContent(screen) else SheetContent(entry.sheet)
                    }
                }
            }
        }
    }
}

/** A sheet that covers everything, as a `.fullScreenCover` does on iOS: the expression stories. */
@Composable
private fun FullScreenPanel(entry: Nav.SheetEntry) {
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
            CompositionLocalProvider(LocalInSheet provides true) {
                SheetContent(entry.sheet)
            }
        }
    }
}

@Composable
private fun SheetContent(sheet: Sheet) {
    when (sheet) {
        is Sheet.WordDetail -> WordDetailView(sheet.word)
        is Sheet.SaveToCollection -> SaveToCollectionSheet(sheet.lemma)
        is Sheet.Offer -> OfferView(onContinue = { Nav.dismiss(sheet) }, discountFirst = sheet.discountFirst,
            source = sheet.source)
        Sheet.FeedOptions -> FeedSheet()
        Sheet.AddWord -> AddWordSheet()
        is Sheet.ExpressionStory -> ExpressionStoryView(sheet.idiom) { Nav.dismiss(sheet) }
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
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    Column(modifier.fillMaxSize().background(Palette.cream)) {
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
        Box(Modifier.weight(1f).fillMaxWidth(), content = content)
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
