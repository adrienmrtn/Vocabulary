package com.vikstudios.bovary.ui.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.vikstudios.bovary.R
import com.vikstudios.bovary.data.AppLanguage
import com.vikstudios.bovary.data.LanguageStore
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.data.tr
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Palette
import com.vikstudios.bovary.ui.components.ChoiceMark
import com.vikstudios.bovary.ui.components.ChoicePill
import com.vikstudios.bovary.ui.components.OnboardingLayout
import com.vikstudios.bovary.ui.components.PrimaryButton
import com.vikstudios.bovary.ui.components.pressable
import com.vikstudios.bovary.ui.components.rise
import com.vikstudios.bovary.ui.onboarding.kit.FitText
import com.vikstudios.bovary.ui.onboarding.kit.Mascot
import com.vikstudios.bovary.ui.onboarding.kit.MascotDisc
import com.vikstudios.bovary.ui.onboarding.kit.OnboardingPage
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.serif
import com.vikstudios.bovary.ui.slab
import kotlinx.coroutines.delay

// Welcome

/**
 * The first page: Bovary sets off with her book, the name, the promise, and
 * two ways in: start the onboarding, or log in to an account made before.
 * The mint wash behind it is drawn by OnboardingView, up to the top of the screen.
 */
@Composable
internal fun WelcomePage(next: () -> Unit, login: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(start = OnboardingLayout.side, end = OnboardingLayout.side,
        bottom = OnboardingLayout.bottom), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.heightIn(min = 8.dp).weight(1f))
        Image(painterResource(R.drawable.mascot_explore), null, contentScale = ContentScale.Fit,
            modifier = Modifier.size(300.dp, 288.dp).rise(0.05))
        Box(Modifier.offset(y = (-10).dp).size(220.dp, 16.dp).clip(CircleShape)
            .background(Palette.deepTeal.copy(alpha = 0.08f)))
        Text("Bovary", style = slab(56, FontWeight.ExtraBold), color = Palette.ink,
            modifier = Modifier.padding(top = 16.dp).rise(0.15))
        Text(buildAnnotatedString {
            append(tr("Your path"))
            append("\n")
            withStyle(SpanStyle(color = Palette.brandBlue)) { append(tr("to a richer vocabulary.")) }
        }, style = sans(25, FontWeight.Bold).copy(lineHeight = 32.sp), color = Palette.ink, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 14.dp).rise(0.25))
        Spacer(Modifier.heightIn(min = 12.dp).weight(1f))
        PrimaryButton("Get started", Modifier.rise(0.4), haptic = false, onClick = next)
        Box(Modifier.padding(top = 8.dp).rise(0.45).fillMaxWidth().height(48.dp).clip(CircleShape)
            .pressable { Haptics.tap(); login() }, contentAlignment = Alignment.Center) {
            Text(tr("Log in"), style = sans(16, FontWeight.Bold), color = Palette.ink)
        }
    }
}

// Language

/** Which language the member wants to enrich. Choosing one switches the catalogue and the interface straight away. */
@Composable
internal fun LanguagePage(next: () -> Unit) {
    val current = Translations.language
    val list = rememberLazyListState(initialFirstVisibleItemIndex = maxOf(AppLanguage.entries.indexOf(current) - 2, 0))
    // Arabic and Hebrew would mirror the page under the finger.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(Modifier.fillMaxSize().padding(start = OnboardingLayout.side, end = OnboardingLayout.side,
            bottom = OnboardingLayout.bottom)) {
            // The title and the line under it each keep a fixed place, outside the
            // list: a new language changes their length, and nothing else moves.
            Box(Modifier.fillMaxWidth().height(100.dp).padding(horizontal = 12.dp).padding(top = 4.dp),
                contentAlignment = Alignment.Center) {
                FitText(tr("Which language do you want to enrich?"), serif(28), Palette.ink, maxLines = 3,
                    textAlign = TextAlign.Center)
            }
            Box(Modifier.fillMaxWidth().height(40.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.TopCenter) {
                FitText(tr("Your words and the app will be in this language."), sans(15), Palette.ink, smallest = 0.7f,
                    maxLines = 2, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(Modifier.weight(1f).rise(0.1), state = list, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(AppLanguage.entries) { _, language ->
                    val on = current == language
                    ChoicePill(language.displayName, Modifier.semantics { selected = on }.pressable {
                        Haptics.select()
                        LanguageStore.choose(language)
                    }, image = language.flagImage, fill = if (on) Palette.blueTint else Palette.mist,
                        stroke = if (on) Palette.brandBlue else Color.Transparent,
                        strokeWidth = if (on) 2.dp else 1.5.dp) { ChoiceMark(on) }
                }
            }
            PrimaryButton("Continue", Modifier.padding(top = 8.dp), haptic = false, onClick = next)
        }
    }
}

// Name

@Composable
internal fun NamePage(name: String, setName: (String) -> Unit, valid: Boolean, next: () -> Unit) {
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // Once the page has settled, so the keyboard does not fight the transition.
        delay(550)
        runCatching { focus.requestFocus() }
    }
    OnboardingPage(cta = "Continue", next = next, title = tr("What do you want to be called?"),
        subtitle = tr("Your first name is all I need."), enabled = valid) {
        Column(Modifier.fillMaxWidth().padding(top = 6.dp).rise(0.15), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Your name"), style = sans(14, FontWeight.Bold), color = Palette.deepTeal)
            val shape = RoundedCornerShape(16.dp)
            BasicTextField(
                value = name,
                onValueChange = setName,
                singleLine = true,
                textStyle = sans(20, FontWeight.Medium).copy(color = Palette.ink),
                cursorBrush = SolidColor(Palette.brandBlue),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, autoCorrectEnabled = false,
                    imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (valid) next() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .focusRequester(focus)
                    .onFocusChanged { focused = it.isFocused },
                decorationBox = { field ->
                    Box(Modifier.fillMaxSize().clip(shape).background(if (focused) Palette.blueTint else Palette.mist)
                        .border(2.dp, if (focused) Palette.brandBlue else Color.Transparent, shape)
                        .padding(horizontal = 18.dp), contentAlignment = Alignment.CenterStart) {
                        if (name.isEmpty()) {
                            Text(tr("Your name"), style = sans(20, FontWeight.Medium), color = Palette.muted.copy(alpha = 0.6f))
                        }
                        field()
                    }
                },
            )
            Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                MascotDisc("peek", 170.dp)
            }
        }
    }
}

// Splash

/** The last page: Bovary and a welcome, for a moment, before the app opens. */
@Composable
internal fun SplashPage(next: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(1500)
        next()
    }
    Column(Modifier.fillMaxSize().padding(horizontal = OnboardingLayout.side), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterVertically)) {
        Mascot(112.dp)
        Text(tr("Welcome to Bovary"), style = serif(32), color = Palette.ink, textAlign = TextAlign.Center,
            modifier = Modifier.rise(0.15))
    }
}
