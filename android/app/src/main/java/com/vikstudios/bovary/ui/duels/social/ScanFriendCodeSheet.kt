package com.vikstudios.bovary.ui.duels.social

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.vikstudios.bovary.data.duels.DuelLinks
import com.vikstudios.bovary.data.duels.duelText
import com.vikstudios.bovary.ui.Haptics
import com.vikstudios.bovary.ui.Nav
import com.vikstudios.bovary.ui.Sheet
import com.vikstudios.bovary.ui.components.FitText
import com.vikstudios.bovary.ui.components.wideMargins
import com.vikstudios.bovary.ui.duels.kit.DS
import com.vikstudios.bovary.ui.duels.kit.DSCheckBadge
import com.vikstudios.bovary.ui.duels.kit.DSPrimaryButton
import com.vikstudios.bovary.ui.duels.kit.DSSecondaryButton
import com.vikstudios.bovary.ui.duels.kit.dsPopIn
import com.vikstudios.bovary.ui.sans
import com.vikstudios.bovary.ui.slab
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Camera { CHECKING, READY, DENIED, UNAVAILABLE }

private sealed interface Phase {
    data object Scanning : Phase
    data class Sending(val handle: String) : Phase
    data class Finished(val handle: String, val feedback: RequestFeedback) : Phase
}

private val night = Color(0xFF22262E)

private fun Context.maySeeCamera() =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

/** The camera in a frame, then the friend request and how it went. */
@Composable
fun ScanFriendCodeSheet() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var camera by remember { mutableStateOf(Camera.CHECKING) }
    var phase by remember { mutableStateOf<Phase>(Phase.Scanning) }
    var rejected by remember { mutableStateOf<String?>(null) }
    // Goes up with each code refused, to start the message's time again.
    var refusals by remember { mutableIntStateOf(0) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        camera = if (granted) Camera.READY else Camera.DENIED
    }
    LaunchedEffect(Unit) {
        when {
            !context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) -> camera = Camera.UNAVAILABLE
            context.maySeeCamera() -> camera = Camera.READY
            else -> permission.launch(Manifest.permission.CAMERA)
        }
    }
    // Back from the settings, where the camera may have been allowed.
    LifecycleResumeEffect(Unit) {
        if (camera == Camera.DENIED && context.maySeeCamera()) camera = Camera.READY
        onPauseOrDispose {}
    }
    LaunchedEffect(refusals) {
        if (refusals == 0) return@LaunchedEffect
        Haptics.error()
        delay(2_500)
        rejected = null
    }

    fun handle(text: String) {
        if (phase != Phase.Scanning) return
        val friend = DuelLinks.friendHandle(text)
        if (friend == null) {
            // The camera reads the same code several times a second.
            if (rejected != text) {
                rejected = text
                refusals++
            }
            return
        }
        Haptics.success()
        rejected = null
        phase = Phase.Sending(friend)
        scope.launch {
            val feedback = requestFriend(friend)
            if (!feedback.success) Haptics.error()
            phase = Phase.Finished(friend, feedback)
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).wideMargins().padding(20.dp), Arrangement.spacedBy(20.dp),
        Alignment.CenterHorizontally) {
        SheetHeader(duelText("profile.qr.scan.title"))
        Viewfinder(phase) {
            when (camera) {
                Camera.CHECKING -> CircularProgressIndicator(color = Color.White)
                Camera.READY -> {
                    CameraPreview(Modifier.fillMaxSize(), onUnavailable = { camera = Camera.UNAVAILABLE }, onCode = { handle(it) })
                    Box(Modifier.fillMaxSize().padding(44.dp).border(3.dp, Color.White, RoundedCornerShape(DS.radius)))
                    InvalidCode(rejected != null)
                }
                Camera.DENIED -> CameraMessage(Icons.Filled.VideocamOff, duelText("profile.qr.camera.denied.title"),
                    duelText("profile.qr.camera.denied.body"))
                Camera.UNAVAILABLE -> CameraMessage(Icons.Filled.PhotoCamera, duelText("profile.qr.camera.unavailable"), null)
            }
        }
        when {
            phase is Phase.Finished -> {
                DSPrimaryButton(duelText("common.close")) { Nav.dismiss(Sheet.ScanFriendCode) }
                DSSecondaryButton(duelText("profile.qr.scanAgain")) { phase = Phase.Scanning }
            }
            phase is Phase.Sending || camera == Camera.UNAVAILABLE -> Unit
            camera == Camera.DENIED -> DSPrimaryButton(duelText("tiktokBlocker.notifications.open")) {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
            }
            else -> Text(duelText("profile.qr.scan.hint"), style = sans(15), color = DS.inkSecondary, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp))
        }
    }
}

/** The square frame: dark while the camera looks, then tinted by the verdict. */
@Composable
private fun Viewfinder(phase: Phase, scanning: @Composable BoxScope.() -> Unit) {
    val shape = RoundedCornerShape(DS.radius)
    val (fill, border) = when (phase) {
        Phase.Scanning -> night to DS.hairline
        is Phase.Sending -> DS.accentTint to DS.accent
        is Phase.Finished -> if (phase.feedback.success) DS.successTint to DS.success else DS.dangerTint to DS.danger
    }
    Box(Modifier.widthIn(max = 360.dp).fillMaxWidth().aspectRatio(1f).clip(shape).background(fill).border(1.5.dp, border, shape)
        .semantics { liveRegion = LiveRegionMode.Polite }, contentAlignment = Alignment.Center) {
        when (phase) {
            Phase.Scanning -> scanning()
            is Phase.Sending -> Column(Modifier.padding(24.dp), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = DS.accent)
                FitText(atHandle(phase.handle), slab(20, FontWeight.ExtraBold), DS.ink, minScale = 0.7f)
            }
            is Phase.Finished -> Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                if (phase.feedback.success) DSCheckBadge(size = 56.dp)
                else Icon(Icons.Filled.Error, null, tint = DS.danger, modifier = Modifier.size(58.dp).dsPopIn())
                FitText(atHandle(phase.handle), slab(20, FontWeight.ExtraBold), DS.ink, minScale = 0.7f)
                Text(phase.feedback.message, style = sans(15, FontWeight.SemiBold), color = DS.inkSecondary, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun BoxScope.InvalidCode(shown: Boolean) {
    AnimatedVisibility(shown, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut()) {
        Text(duelText("profile.qr.invalid"), style = sans(13, FontWeight.Bold), color = Color.White, textAlign = TextAlign.Center,
            modifier = Modifier.padding(14.dp).background(Color.Black.copy(alpha = 0.7f), CircleShape)
                .padding(horizontal = 14.dp, vertical = 9.dp))
    }
}

@Composable
private fun CameraMessage(icon: ImageVector, title: String, body: String?) {
    Column(Modifier.padding(24.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(38.dp))
        Text(title, style = sans(17, FontWeight.Bold), color = Color.White, textAlign = TextAlign.Center)
        if (body != null) {
            Text(body, style = sans(15, FontWeight.Medium), color = Color.White.copy(alpha = 0.8f), textAlign = TextAlign.Center)
        }
    }
}
